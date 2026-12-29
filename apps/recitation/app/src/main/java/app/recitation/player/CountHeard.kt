package app.recitation.player

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import app.recitation.core.PlayedThrough
import app.recitation.core.Timings
import java.util.concurrent.Executor

/** A recording as the listening is counted by it: the surah it is of, and where its words are, as far as they have been placed. */
class Placed(val surah: Int, val timings: Timings)

/**
 * Counts what is listened to as [player] plays it: the verses heard, each once the
 * recitation has played through it from its first word to its end (see [PlayedThrough]),
 * and the time sound was coming out. The player's owner keeps this, not a screen, so it is
 * counted with the app off the screen, on another screen of the app, and for every
 * recording the player goes on to, not only the one whose surah was open. (Until 1.172 the
 * surah's page counted it, and a page off the screen isn't drawn again: a surah the
 * recitation went on to there was not counted until the app was opened.)
 *
 * While sound comes out the player is asked where it is a few times a second, and once
 * more where it stops; that a recording ran out is told by the player the moment it
 * happens. [placed] gives a recording's surah and timings, null where there are none; it
 * may take a while, as may [onListened], which is given the surah, the verses of it now
 * heard (counted from 0) and the time listened that it hasn't been given yet, in ms: both
 * are called through [worker], which is to run them one at a time, in order, and off the
 * thread the player is used from.
 */
@OptIn(markerClass = [UnstableApi::class]) // the player's own clock is asked for, so the asking keeps the player's time
class CountHeard(
    private val player: ExoPlayer,
    private val worker: Executor,
    private val placed: (id: String) -> Placed?,
    private val onListened: (surah: Int, verses: List<Int>, ms: Long) -> Unit,
) {
    /** The recording being played: which of its verses have been played through, and what is known of it. */
    private class Now(val id: String) {
        val through = PlayedThrough()
        var placed: Placed? = null
    }

    private val clock = player.clock
    private val handler = clock.createHandler(player.applicationLooper) {
        if (sounding) {
            ask()
            later()
        }
        true
    }
    private var now: Now? = null
    private var sounding = false
    private var released = false

    // When the player was last asked where it is, by its clock; how much listening hasn't been told of yet; and when the timings were last looked for.
    private var askedAt = 0L
    private var untold = 0L
    private var lookedAt = 0L

    private val listener = object : Player.Listener {
        // The recording ran out, each way it can: the player goes on to the next one or says this one again, stops for
        // good, or pauses at the end to go back or to stay (see [StopAt]).
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ranOut = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            if (ranOut) ranOut()
            // Recordings queued around the one being played leave it as it is: the stretch played so far still stands.
            if (ranOut || mediaItem?.mediaId != now?.id) take(mediaItem?.mediaId)
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) ranOut()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) ranOut()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) = sounds(isPlaying)
    }

    init {
        player.addListener(listener)
        take(player.currentMediaItem?.mediaId)
        sounds(player.isPlaying)
    }

    /** Nothing more is counted. */
    fun release() {
        released = true
        sounding = false
        player.removeListener(listener)
        handler.removeCallbacksAndMessages(null)
    }

    private fun sounds(isPlaying: Boolean) {
        if (released || isPlaying == sounding) return
        sounding = isPlaying
        handler.removeMessages(ASK)
        if (isPlaying) {
            askedAt = clock.elapsedRealtime()
            ask()
            later()
        } else {
            // Where it stopped is as far as it got: a verse it was stopped at the end of has been heard.
            ask()
            now?.through?.paused()
        }
    }

    private fun later() {
        handler.sendEmptyMessageDelayed(ASK, EVERY_MS.toInt())
    }

    /** Recording [id] is the one in the player now: what is played of it is a stretch of its own. */
    private fun take(id: String?) {
        now = id?.let(::Now)
        look()
    }

    /** The timings of the recording being played are read: for the first time, or again while it is still being listened to and more of its words are placed. */
    private fun look() {
        val of = now ?: return
        lookedAt = clock.elapsedRealtime()
        worker.execute {
            val found = placed(of.id)
            if (found != null) handler.post { if (!released) of.placed = found }
        }
    }

    private fun ask() {
        val id = player.currentMediaItem?.mediaId
        if (id != now?.id) take(id)
        val of = now ?: return
        val at = clock.elapsedRealtime()
        val since = (at - askedAt).coerceAtLeast(0)
        askedAt = at
        val known = of.placed
        val whole = player.duration.coerceIn(-1L, Int.MAX_VALUE.toLong()).toInt()
        // Asked even before the timings are there, so where the stretch began is known by the time they are.
        val verses = of.through.at(player.currentPosition.toInt(), since, player.playbackParameters.speed, known?.timings ?: UNKNOWN, whole)
        if ((known == null || !known.timings.complete) && at - lookedAt >= LOOK_EVERY_MS) look()
        if (known == null) return
        // The time is told of every few seconds; a verse heard, at once.
        untold += since.coerceAtMost(2 * EVERY_MS)
        val ms = if (untold >= NOTE_EVERY_MS) untold else 0L
        untold -= ms
        if (verses.isNotEmpty() || ms > 0) worker.execute { onListened(known.surah, verses, ms) }
    }

    /** The recording being played ran out, of itself: its last verse has been heard, if it was played through. */
    private fun ranOut() {
        val of = now ?: return
        val known = of.placed ?: return
        val verses = of.through.ranOut(known.timings)
        if (verses.isNotEmpty()) worker.execute { onListened(known.surah, verses, 0L) }
    }

    companion object {
        /** How often the player is asked where it is while it sounds, in ms. */
        const val EVERY_MS = 250L

        /** How much listening is told of at a time, at least, in ms. */
        const val NOTE_EVERY_MS = 4_000L

        /** How often the timings of a recording still being listened to are read again, in ms. */
        const val LOOK_EVERY_MS = 4_000L

        private const val ASK = 1
        private val UNKNOWN = Timings(emptyList(), 0f, heardMs = 0)
    }
}
