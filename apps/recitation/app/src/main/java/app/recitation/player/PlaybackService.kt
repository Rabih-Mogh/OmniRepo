package app.recitation.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaButtonReceiver
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.recitation.MainActivity
import app.recitation.R
import app.recitation.core.surahOf
import app.recitation.core.SURAHS
import app.recitation.core.Timings
import app.recitation.data.Library
import app.recitation.data.Settings
import app.recitation.data.Stats
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executors

/**
 * Plays the recitation. It is a service so the sound carries on with the screen off, in
 * another app, or after this app is closed, with play and pause in the notification and on
 * the lock screen. The screens talk to it through a media controller.
 */
@OptIn(markerClass = [UnstableApi::class]) // the notification's icon and the stop at a verse's end go through parts of Media3 still marked unstable
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var stop: StopAt? = null
    private var heard: CountHeard? = null

    // What is listened to is kept on the phone as it is counted, and the timings it is counted by are read, here and not on the thread the player is on.
    private val keeping = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        // If the phone's first decoder for a recording can't be started, its next one is tried instead of giving the recording up.
        val player = ExoPlayer.Builder(this, DefaultRenderersFactory(this).setEnableDecoderFallback(true))
            // Pause for calls and other apps' sound, and when headphones are pulled out.
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .setHandleAudioBecomingNoisy(true)
            // Keep the phone's processor awake while reciting; otherwise the sound can stall
            // some time after the screen turns off or the app is left.
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        // How many times the stretch being said over has been said is told to the screens, which show it; and whether the
        // recitation stops at a surah's end is kept on the phone, so it holds with no screen there to say so.
        stop = StopAt(player) { track, times -> session?.setSessionExtras(said(track, times)) }.apply { atEnd = Settings.stopAtEnd(this@PlaybackService) }
        // What is listened to is counted here, by the player's owner, so it is counted with the app off the screen as well.
        heard = CountHeard(player, keeping, ::placedOf) { surah, verses, ms -> Stats.get(this).listened(surah, verses, ms) }
        // Tapping the notification opens the surah being recited, not just the app.
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java).setAction(OPEN_RECITING).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Next and previous, on a headset, in a car or in the notification, go by verse.
        session = MediaSession.Builder(this, ByVerse(player, ::versesOf)).setSessionActivity(open).setCallback(Asked()).build()
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_notification) })
    }

    /** What the screens can ask of the player beyond playing and pausing. */
    private inner class Asked : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(STOP_AT).build())
                .build()

        /**
         * Play pressed on a headset or in a car with the app closed: the recitation
         * listened to last is taken up where it was left.
         */
        override fun onPlaybackResumption(session: MediaSession, controller: MediaSession.ControllerInfo): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val (item, ms) = leftOff(this@PlaybackService) ?: return Futures.immediateFailedFuture(UnsupportedOperationException("nothing to take up"))
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(listOf(item), 0, ms))
        }

        override fun onCustomCommand(session: MediaSession, controller: MediaSession.ControllerInfo, command: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            if (command.customAction != STOP_AT.customAction) return super.onCustomCommand(session, controller, command, args)
            stop?.atEnd = args.getBoolean(END, Settings.stopAtEnd(this@PlaybackService))
            stop?.set(args.getString(TRACK), args.getLong(MS, -1), args.getLong(BACK, -1), args.getInt(TIMES, 1), args.getBoolean(THEN_STOP, false))
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    private var verses: Triple<String, Long, IntArray>? = null // of which recording, as its timings stood when, and where its verses begin

    /**
     * Where the verses of recording [id] begin, in ms, as its timings on the phone have
     * them: the first at the very start, so the opening formulas are heard with it. Read
     * when asked for, so it is right with the screen off and for whichever recording the
     * player has moved on to; empty when nothing is known.
     */
    private fun versesOf(id: String): IntArray {
        val library = Library.get(this)
        val track = library.track(id) ?: return IntArray(0)
        val file = library.timings(id, track.surah)
        verses?.let { (of, asOf, starts) -> if (of == id && asOf == file.lastModified()) return starts }
        val timings = runCatching { Timings.decode(file.readText()) }.getOrNull() ?: return IntArray(0)
        val count = surahOf(track.surah)?.verses ?: return IntArray(0)
        val starts = (0 until count).mapNotNull { if (it == 0) 0 else timings.startOfVerse(it) }.distinct().sorted().toIntArray()
        verses = Triple(id, file.lastModified(), starts)
        return starts
    }

    private var placed: Triple<String, Long, Placed>? = null // of which recording, as its timings stood when, and what they were: only [keeping] reads and sets it

    /**
     * The surah recording [id] is of and where its words are, as its timings on the phone have them; null where it
     * has none. Read again only when they have changed, as they do while a recording is still being listened to.
     */
    private fun placedOf(id: String): Placed? {
        val library = Library.get(this)
        val track = library.track(id) ?: return null
        val file = library.timings(id, track.surah)
        val asOf = file.lastModified()
        placed?.let { (of, at, known) -> if (of == id && at == asOf) return known }
        val timings = runCatching { Timings.decode(file.readText()) }.getOrNull() ?: return null
        return Placed(track.surah, timings).also { placed = Triple(id, asOf, it) }
    }

    /** Swiping the app away stops it, unless it is in the middle of reciting. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        heard?.release()
        heard = null
        keeping.shutdown() // what it was already given to keep is still kept
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        /**
         * Asks for the recitation to pause when recording [TRACK] reaches [MS]: the end of
         * the last verse chosen to be recited. A negative [MS] is the end of the recording itself:
         * nothing stops there unless the verses are to be said again ([TIMES]) or the recitation
         * is to stop at a surah's end ([END]).
         */
        val STOP_AT = SessionCommand("app.recitation.STOP_AT", Bundle.EMPTY)
        const val TRACK = "track"
        const val MS = "ms"

        /** Where the verses chosen begin, to go back to when they are to be said again; and how many times they are said in all (0: until stopped). */
        const val BACK = "back"
        const val TIMES = "times"

        /** Whether the recitation stops when a recording ends, rather than going on to the playlist's next. */
        const val END = "end"

        /** Whether the recitation stops once this stretch has been said for the last time, though it runs to the recording's end: verses chosen, not a whole surah. */
        const val THEN_STOP = "then_stop"

        fun stopAt(track: String, ms: Long, back: Long = -1, times: Int = 1, atEnd: Boolean = false, thenStop: Boolean = false) = Bundle().apply {
            putString(TRACK, track)
            putLong(MS, ms)
            putLong(BACK, back)
            putInt(TIMES, times)
            putBoolean(END, atEnd)
            putBoolean(THEN_STOP, thenStop)
        }

        /** What the session tells the screens of a stretch being said over: of which recording ([TRACK]), and how many times it has been said through so far. */
        const val SAID = "said"

        fun said(track: String?, said: Int) = Bundle().apply {
            putString(TRACK, track)
            putInt(SAID, said)
        }

        /** Asks the app, from the notification, to show the surah being recited. */
        const val OPEN_RECITING = "app.recitation.OPEN_RECITING"

        /** Whether there is a recitation that was left part of the way through, with its sound still on the phone. */
        fun canTakeUp(context: Context): Boolean = Settings.lastRead(context)?.let { Library.get(context).audio(it.trackId) } != null

        /** The recording listened to last, ready for the player, and how far into it it was left; null if there is none on the phone. */
        fun leftOff(context: Context): Pair<MediaItem, Long>? {
            val place = Settings.lastRead(context) ?: return null
            val file = Library.get(context).audio(place.trackId) ?: return null
            val surah = surahOf(place.surah) ?: return null
            val metadata = MediaMetadata.Builder().setTitle(surah.arabic)
                .setArtworkData(Artwork.of(context, surah), MediaMetadata.PICTURE_TYPE_FRONT_COVER).build()
            return MediaItem.Builder().setMediaId(place.trackId).setUri(Uri.fromFile(file)).setMediaMetadata(metadata).build() to place.ms.toLong()
        }
    }
}

/**
 * [player] with next and previous going by verse rather than by recording: what a button
 * on a headset or a car's wheel is for, when a recording is a surah an hour long.
 * [versesOf] says where the verses of a recording begin, in ms; where it knows nothing,
 * and past the last verse, next and previous are the player's own.
 */
@OptIn(markerClass = [UnstableApi::class])
class ByVerse(player: Player, private val versesOf: (String) -> IntArray) : ForwardingPlayer(player) {

    private fun verses(): IntArray = currentMediaItem?.mediaId?.let(versesOf) ?: IntArray(0)

    override fun seekToNext() {
        val at = currentPosition
        val next = verses().firstOrNull { it > at + NEARLY_THERE_MS }
        if (next != null) seekTo(next.toLong()) else super.seekToNext()
    }

    override fun seekToPrevious() {
        val at = currentPosition
        val verses = verses()
        val here = verses.lastOrNull { it <= at }
        // Well into a verse: back to its start. At its start: to the verse before.
        val to = if (here == null || at - here > BACK_TO_START_MS) here else verses.lastOrNull { it < here }
        if (to != null) seekTo(to.toLong()) else super.seekToPrevious()
    }

    override fun seekToNextMediaItem() = seekToNext()

    override fun seekToPreviousMediaItem() = seekToPrevious()

    // On offer whatever the player has queued: within a recording there are still verses to go to.
    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon().addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM).build()

    override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

    private companion object {
        /** A verse this close ahead is the one being gone to already. */
        const val NEARLY_THERE_MS = 300

        /** Further into a verse than this, previous goes to its start, as a music player's does. */
        const val BACK_TO_START_MS = 3_000
    }
}

/**
 * A play button pressed while the app is closed. When there is a recitation to take up,
 * Media3's own receiver starts the playback service for it; when there is none, nothing
 * is started, since a service started for a button has to begin playing something.
 */
@OptIn(markerClass = [UnstableApi::class])
class ResumeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (PlaybackService.canTakeUp(context)) MediaButtonReceiver().onReceive(context, intent)
    }
}

/**
 * Pauses [player] when a recording reaches a given place, or sends it back to say the
 * stretch before that place again. The place may be the recording's own end: a whole surah
 * said some times over, or verses that run to its last. And with [atEnd] the recitation
 * stops at the end of every recording, where it would go on to the playlist's next. The
 * player itself keeps all this, so it is acted on with the screen off or the app closed,
 * when no screen is there to watch how far the recitation has got. [onSaid] is told how
 * many times the stretch of a recording has been said through so far.
 */
@OptIn(markerClass = [UnstableApi::class])
class StopAt(private val player: ExoPlayer, private val onSaid: (track: String?, said: Int) -> Unit = { _, _ -> }) {
    private var waiting: PlayerMessage? = null

    // What was asked for last: of which recording, where it stops (negative: at its end), where it goes back to, and how many times in all.
    private var asked: Asked? = null

    private data class Asked(val track: String?, val ms: Long, val backTo: Long, val times: Int, val thenStop: Boolean)

    // How many times the stretch has been said through since it was asked for, or since it last stopped.
    private var said = 0
        set(value) {
            if (field != value) onSaid(asked?.track, value)
            field = value
        }

    /** Whether the recitation stops when a recording ends, rather than going on to the next one queued. */
    var atEnd = false
        set(value) {
            field = value
            arm()
        }

    init {
        player.addListener(object : Player.Listener {
            // The player has paused itself at the end of a recording (see [arm]): what happens there is decided here.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) ended()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = arm()
        })
    }

    /**
     * Pause when recording [track] gets to [ms]; with a recording the player doesn't have,
     * don't. Where the stretch is to be said more than once ([times], 0 for until it is
     * stopped by hand), the player goes back to [backTo] each time it gets there, and pauses
     * only after the last. A negative [ms] is the recording's end: said once, the recitation
     * goes on from there as ever (or stops, with [atEnd]); said more than once, it goes back
     * to [backTo] from the end, and after the last time goes on or stops likewise. Verses
     * chosen that happen to run to the recording's end stop there whatever [atEnd] says
     * ([thenStop]): they were asked for, not the next surah. Asked for again just as it
     * stands, the count of times said so far is kept.
     */
    fun set(track: String?, ms: Long, backTo: Long = -1, times: Int = 1, thenStop: Boolean = false) {
        val now = Asked(track, ms, backTo, times, thenStop)
        waiting?.cancel()
        waiting = null
        if (now != asked) said = 0
        asked = now
        arm()
        if (ms < 0) return
        val item = (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).mediaId == track } ?: return
        // Kept after it is acted on: the reader may go back and recite the same verses again.
        waiting = player.createMessage { _, _ ->
            if (saidAgain(times, said + 1) && backTo in 0 until ms) {
                said++
                player.seekTo(backTo)
            } else {
                said = 0
                player.pause()
            }
        }
            .setLooper(Looper.getMainLooper())
            .setPosition(item, ms)
            .setDeleteAfterDelivery(false)
            .send()
    }

    // What was asked for, where it is of the recording being played and runs to that recording's end.
    private fun toTheEnd(): Asked? = asked?.takeIf { it.ms < 0 && it.backTo >= 0 && player.currentMediaItem?.mediaId == it.track }

    /**
     * Has the player pause at the end of the recording it is playing where something is to
     * be done there: going back to say it again, or stopping. Otherwise it runs on into the
     * next recording without a break, as it always did.
     */
    private fun arm() {
        val pause = atEnd || toTheEnd()?.let { it.times != 1 || it.thenStop } == true
        if (player.pauseAtEndOfMediaItems != pause) player.pauseAtEndOfMediaItems = pause
    }

    private fun ended() {
        val stretch = toTheEnd()
        if (stretch != null) {
            if (stretch.times != 1 && saidAgain(stretch.times, said + 1)) {
                said++
                player.seekTo(stretch.backTo)
                player.play()
                return
            }
            said = 0
            if (stretch.thenStop) return
        }
        // Said for the last time: the recitation stops here if it is to, and otherwise goes on to the next recording.
        if (!atEnd && player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        }
    }

    companion object {
        /** Whether a stretch said [said] times so far is to be said again, of [times] in all (0: until stopped). */
        fun saidAgain(times: Int, said: Int): Boolean = times == 0 || said < times
    }
}
