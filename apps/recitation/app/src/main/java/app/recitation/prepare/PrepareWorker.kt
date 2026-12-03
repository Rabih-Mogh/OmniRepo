package app.recitation.prepare

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodec
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.recitation.MainActivity
import app.recitation.R
import app.recitation.core.Heard
import app.recitation.core.Hearing
import app.recitation.core.LiveAlignment
import app.recitation.core.Recital
import app.recitation.core.Repeat
import app.recitation.core.Sketch
import app.recitation.core.Steady
import app.recitation.core.Stretch
import app.recitation.data.Extras
import app.recitation.data.Fetching
import app.recitation.data.IndoPakFont
import app.recitation.data.Pack
import app.recitation.core.inPassages
import app.recitation.core.Passages
import app.recitation.core.SURAHS
import app.recitation.speech.Arriving
import app.recitation.speech.AudioDecoder
import app.recitation.speech.TajweedStore
import app.recitation.core.Timings
import app.recitation.data.Journal
import app.recitation.data.Library
import app.recitation.data.NoRoom
import app.recitation.data.QuranStore
import app.recitation.data.Settings
import app.recitation.data.Track
import app.recitation.data.isNoRoom
import app.recitation.data.writeWhole
import app.recitation.speech.Listener
import app.recitation.speech.Mic
import app.recitation.speech.EngineStore
import app.recitation.speech.Tuning
import app.recitation.yt.YouTube
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin

/** What is being done to a recording right now. */
enum class Step { MODEL_DOWNLOAD, ENGINE, TUNE, DOWNLOAD, VERSES, LISTEN, ALIGN, RETRY, TAJWEED }

/** A recording's word timings while, and just after, it is listened to. */
class Live(val trackId: String, val surah: Int, val timings: Timings)

/** Where a recording is being played, in ms. */
class Playing(val trackId: String, val ms: Int)

/**
 * [trackId] is null while the speech model, which every recording needs, is being fetched.
 * While a recording is listened to, [speed] is how many times as fast as it plays that
 * goes, and [atMs] the place in it being heard right now; -1 when that isn't known.
 */
data class Progress(val trackId: String?, val step: Step, val fraction: Float, val speed: Float = 0f, val atMs: Int = -1)

/** Where a recording's sound is fetched from. */
internal interface Sounds {
    /** How long is left between one recording's sound and the next, in ms: YouTube refuses a phone that asks for too much at once. */
    val gapMs: Long

    /** Where the sound of the recording [id] can be had. */
    fun audio(id: String): YouTube.Audio

    /** Saves [audio] to [part], carrying on from what is there (see [YouTube.download]). */
    fun download(audio: YouTube.Audio, part: File, sizeNote: File, stillWanted: () -> Boolean, onProgress: (Float) -> Unit)
}

/**
 * Gets every recording the user asked for ready to read along with: downloads its sound,
 * fetches the surah's words, has the speech model listen to it, and lines the words up
 * with what was heard. It runs as a foreground task with its progress in a notification,
 * so it carries on when the app is closed or the screen is off, and each step picks up
 * where it stopped if it is paused, the phone restarts or the connection drops.
 *
 * The sounds are fetched beside the listening, not in its way (see [Lanes]): one after
 * another, each with its surah's words and a rough idea of where its verses begin, so it
 * can be played before it has been listened to.
 *
 * The listening is live. A recording is listened to when the reader has it open, from
 * where they are playing it, and it may begin while the sound is still arriving; or when
 * they ask for it by name (to be listened to again). The recordings that are merely on the
 * phone are not worked through by themselves: the model hears a recitation several times
 * faster than it is recited, so it keeps ahead of the reader, and the phone is left alone
 * the rest of the time.
 *
 * Only the fetching needs a connection. Without one, the recordings that have everything
 * they need on the phone are still listened to; the rest wait for the connection to come back.
 * The same goes when YouTube won't answer for a while: what is on the phone is worked on,
 * and the downloads are tried again later.
 *
 * The listening is the heavy part: it keeps the phone's processor busy for as long as it
 * goes on. So it goes on only while the app is on the screen ([seen]), and holds still
 * while the reader recites to the phone. With the app closed, or the recording closed, it
 * stops at the end of the piece it is at, keeping what it has heard, and the run ends
 * once the sounds are in. It is taken up from there when the recording is opened again.
 */
class PrepareWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val library = Library.get(context)
    private val quran = QuranStore(context)
    private val model = TajweedStore(context)

    /** Whether the listening may go on now: someone has the app open. */
    private fun mayListen() = attended()
    private val engine = EngineStore(context)
    private val journal = Journal.get(context)
    private var listener: Listener? = null
    private var shown = ""

    /** What each lane last put in the notification: the listening's line, and the fetching's under it. */
    private val lines = arrayOfNulls<String>(3)

    /** What the reader has chosen for the page and isn't on the phone yet (see [Extras]). */
    private val extras = Extras.get(context)

    /** What they chose couldn't be fetched in this run though there was a connection: it is given a while before the next try. */
    @Volatile private var extrasFailed = false

    /** Whether there is more of it to fetch that this run can fetch. */
    private fun extrasToFetch() = extras.wanted.value.isNotEmpty() && !extrasFailed && online()

    /** YouTube has refused this phone during this run: no more is asked of it until a later one. */
    @Volatile private var refused = false

    /** The recording whose sound is being fetched right now: the listening leaves it alone until that is done with it, unless it can hear it as it arrives. */
    @Volatile private var fetchingId: String? = null

    /**
     * A recording's sound on its way: where it is being written ([part]) and what it will be
     * called once it is all here ([whole]). [over] is set when the download has ended and the
     * file, if it got all of it, has its name; [failed] if it didn't get all of it.
     */
    private class Coming(val id: String, val part: File, val whole: File) {
        @Volatile var over = false
        @Volatile var failed = false
    }

    /** The sound arriving right now, which the listening may begin on before it is all here. */
    @Volatile private var coming: Coming? = null

    /** The engine is being tried for speed on this phone, which is timed: the fetching holds still meanwhile. */
    @Volatile private var trying = false

    /** The tajweed model couldn't be had in this run though there was a connection: it is given a while before the next try. */
    private var tajweedFailed = false

    // A paused or cancelled run can still be finishing a step; the next run waits for it
    // rather than writing to the same files.
    override suspend fun doWork(): Result = oneAtATime.withLock { work() }

    private suspend fun work(): Result {
        createChannel(applicationContext)
        // Android can refuse this when the work restarts while the app is closed; the work still runs.
        val foreground = runCatching { setForeground(foregroundInfo(applicationContext.getString(R.string.preparing))) }
        journal.note("work started" + (foreground.exceptionOrNull()?.let { ", not in the foreground: ${it.javaClass.simpleName}: ${it.message}" } ?: ""))
        // Listening is an hour of work for a long surah; don't let the phone doze off in the middle.
        val awake = applicationContext.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "recitation:prepare")
        awake.acquire(6 * 60 * 60 * 1000L)
        try {
            fetchTajweed()
            val ended = coroutineScope {
                val fetching = launch(Dispatchers.IO) { fetchSounds() }
                val choosing = launch(Dispatchers.IO) { fetchExtras() }
                try {
                    listenToAll()
                } finally {
                    fetching.cancel()
                    choosing.cancel()
                }
            }
            if (ended != null) return ended
            // With the recordings paused, the run was for what the reader chose for the page alone.
            // What is left is what still wants its sound: the listening doesn't wait for a run, it goes with the reader.
            val left = if (paused()) 0 else library.playlists.value.sumOf { p -> p.tracks.count { waits(it) && library.audio(it.id) == null } }
            val tajweedLeft = Settings.tajweedWanted(applicationContext)
            // What the reader chose for the page and couldn't be fetched waits for a connection too,
            // or a while if there was one and it didn't help.
            val chosenLeft = extras.wanted.value.isNotEmpty()
            if (chosenLeft) journal.note("${extras.wanted.value.size} of what was chosen for the page still to fetch")
            val wait = if ((left > 0 && refused) || tajweedFailed || extrasFailed) REFUSED_WAIT_MINUTES else 0L
            // What is left needs something fetched: it is taken up when there is a connection
            // again, and, if YouTube was refusing, not before it has had a while to relent.
            journal.note("work done" + (if (left > 0) ", $left left waiting" + (if (refused) " on YouTube" else " for a connection") else "") + if (tajweedLeft) ", the tajweed model still to fetch" else "")
            if (left > 0 || tajweedLeft || chosenLeft) whenOnline(applicationContext, wait, byYouTube = left > 0 && refused)
            return Result.success()
        } finally {
            _progress.value = null
            _fetching.value = null
            listener?.close()
            if (awake.isHeld) awake.release()
            // Where Android didn't let the work run in the foreground, the notification is the
            // app's own to take down.
            notifications.cancel(NOTIFICATION_ID)
        }
    }

    /**
     * The system's own words for what went wrong, and the line of the app it went wrong
     * at: the only clue there is from a phone. A sound decoder's failure comes with a
     * code of its own, which says more than its words do.
     */
    private fun detail(e: Exception): String {
        val what = e.message?.takeIf { it.isNotBlank() }?.let { "${e.javaClass.simpleName}: $it" } ?: e.javaClass.simpleName
        val code = (e as? MediaCodec.CodecException)?.let { ", ${it.diagnosticInfo.substringAfterLast('.')}" + if (it.isTransient) ", passing" else if (it.isRecoverable) ", recoverable" else "" }.orEmpty()
        return what + code + (at(e)?.let { ", at $it" } ?: "")
    }

    /** The line of the app's own that [e] came through first, as "File.kt:123"; null if none of them is the app's. */
    private fun at(e: Throwable): String? = e.stackTrace.firstOrNull { it.className.startsWith("app.recitation.") && it.fileName != null }?.let { "${it.fileName}:${it.lineNumber}" }

    /** A failure nothing was expected of: said to the reader, and written down with the way it came, for the report. */
    private fun unexpected(track: Track, e: Exception): String {
        val through = e.stackTrace.take(6).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        journal.note("surah ${track.surah}: ${e.javaClass.name} through $through")
        e.cause?.let { journal.note("surah ${track.surah}: caused by ${it.javaClass.name}: ${it.message}") }
        return applicationContext.getString(R.string.error_other, detail(e))
    }

    /**
     * The listening: every recording whose sound is on the phone, one at a time, until none
     * is left to listen to and no more sound is on its way. Null when it got that far;
     * otherwise what the run is to end with.
     */
    private suspend fun listenToAll(): Result? {
        while (true) {
            val track = next()
            if (track == null) {
                // Nothing is being fetched or can be, and nothing arrived while that was looked into: that is all for this run.
                if (fetchingId == null && nextToFetch() == null && next() == null && !extrasToFetch()) return null
                // A sound is on its way: its recording is taken up when it is here.
                _progress.value = null
                notify(HEARING, null)
                delay(IDLE_MS)
                continue
            }
            val forgotten = library.timesForgotten(track.id)
            var attempt = 0
            journal.note("surah ${track.surah}: taken up")
            try {
                while (true) {
                    try {
                        withContext(Dispatchers.IO) { prepare(track, forgotten) }
                        break
                    } catch (e: CancellationException) {
                        journal.note("work stopped" + if (Build.VERSION.SDK_INT >= 31) ", reason $stopReason" else "")
                        throw e
                    } catch (e: IOException) {
                        if (isStopped) return Result.retry()
                        // Nothing more can be written to the phone: trying again won't help.
                        if (isNoRoom(e) || applicationContext.filesDir.usableSpace < FULL_BELOW_BYTES) {
                            fail(track, applicationContext.getString(R.string.error_storage))
                            break
                        }
                        // No connection at all: nothing is wrong with the recording. It waits,
                        // and one that needs nothing fetched gets its turn meanwhile.
                        if (!online() && needsConnection(track)) {
                            journal.note("surah ${track.surah}: no connection, left waiting")
                            delay(2_000)
                            break
                        }
                        journal.note("surah ${track.surah}: ${detail(e)}; try ${attempt + 1}")
                        // The connection dropped, or a server hiccuped. Try again shortly, in
                        // plain sight; after a few goes, say what went wrong and move on.
                        if (++attempt >= ATTEMPTS) {
                            fail(track, applicationContext.getString(R.string.error_network, detail(e)))
                            break
                        }
                        _progress.value = Progress(track.id, Step.RETRY, 0f)
                        show(track, Step.RETRY, 0f)
                        delay(attempt * 5_000L)
                    } catch (e: NoRoom) {
                        fail(track, applicationContext.getString(R.string.error_storage))
                        break
                    } catch (e: Stopped) {
                        // Paused or cancelled by the user, or Android is stopping the work.
                        if (isStopped) return Result.retry()
                        break
                    } catch (e: TooShort) {
                        fail(track, applicationContext.getString(R.string.error_too_short))
                        break
                    } catch (e: EngineStore.WontStart) {
                        fail(track, applicationContext.getString(R.string.error_engine, e.detail))
                        break
                    } catch (e: Steady.Unread) {
                        // The phone couldn't read the sound, however it was tried: said as that, with where in the recording.
                        fail(track, applicationContext.getString(R.string.error_sound, clock(e.at), detail(e.cause)))
                        break
                    } catch (e: Exception) {
                        fail(track, unexpected(track, e))
                        break
                    }
                }
            } finally {
                // Its files were deleted while it was being worked on: what was written since goes too.
                if (library.timesForgotten(track.id) != forgotten) library.clear(track.id)
            }
        }
    }

    /**
     * What the reader chose for the page (a script, word meanings in a language, a
     * translation, an exegesis) and isn't on the phone: fetched a surah at a time, the one
     * being read first, beside everything else and with a line of its own. Without a
     * connection it waits; after a few failures with one, it is left for a later run.
     */
    private suspend fun fetchExtras() {
        var attempt = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val pack = extras.wanted.value.firstOrNull()
            if (pack == null || !extrasToFetch()) {
                extras.progress.value = null
                notify(CHOSEN, null)
                delay(IDLE_MS)
                continue
            }
            try {
                val surah = extras.missing(pack, Extras.reading)
                if (surah == null) {
                    // Every surah is here. A script's font is the last of it.
                    if (pack == Pack.INDOPAK && !extras.complete(pack)) {
                        IndoPakFont.load(applicationContext)
                        if (!extras.complete(pack)) throw IOException("the script's font couldn't be fetched")
                    }
                    extras.drop(pack)
                    journal.note("${pack.key}: all on the phone")
                    attempt = 0
                    continue
                }
                val fraction = extras.count(pack).toFloat() / SURAHS.size
                extras.progress.value = Fetching(pack, fraction)
                notify(CHOSEN, applicationContext.getString(R.string.step_chosen, (fraction * 100).toInt()))
                extras.fetch(pack, surah)
                attempt = 0
                // One surah after another, not all at once: the service is asked no faster than a reader would.
                delay(CHOSEN_GAP_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isStopped) return
                if (!online()) continue
                journal.note("${pack.key}: ${detail(e)}; try ${attempt + 1}")
                if (++attempt >= ATTEMPTS || e !is IOException || isNoRoom(e)) {
                    extrasFailed = true
                    attempt = 0
                } else {
                    delay(attempt * 3_000L)
                }
            }
        }
    }

    /**
     * The fetching: the sound of every recording that waits for it, one after another, for
     * as long as the listening goes on. It has its own line on the screens and in the
     * notification, and what goes wrong with a recording is dealt with as in the listening.
     */
    private suspend fun fetchSounds() {
        val tries = HashMap<String, Int>()
        while (true) {
            currentCoroutineContext().ensureActive()
            val track = nextToFetch()
            if (track == null) {
                delay(IDLE_MS)
                continue
            }
            val forgotten = library.timesForgotten(track.id)
            var fetched = false
            fetchingId = track.id
            journal.note("surah ${track.surah}: its sound taken up")
            try {
                fetch(track, forgotten)
                fetched = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: YouTube.Refused) {
                // Asking again only makes YouTube refuse for longer. The recording stays in
                // the queue with the others that need their sound fetched, and those that
                // have theirs are listened to meanwhile.
                journal.note("surah ${track.surah}: YouTube refused (${e.cause?.javaClass?.simpleName ?: "429"})")
                refused = true
            } catch (e: IOException) {
                if (isStopped) return
                when {
                    // Nothing more can be written to the phone: trying again won't help.
                    isNoRoom(e) || applicationContext.filesDir.usableSpace < FULL_BELOW_BYTES -> fail(track, applicationContext.getString(R.string.error_storage))
                    // No connection at all: nothing is wrong with the recording. It waits.
                    !online() -> {
                        journal.note("surah ${track.surah}: no connection, left waiting")
                        delay(2_000)
                    }
                    else -> {
                        val attempt = (tries[track.id] ?: 0) + 1
                        tries[track.id] = attempt
                        journal.note("surah ${track.surah}: ${detail(e)}; try $attempt")
                        // The connection dropped, or a server hiccuped. Try again shortly, in
                        // plain sight; after a few goes, say what went wrong and move on.
                        if (attempt >= ATTEMPTS) fail(track, applicationContext.getString(R.string.error_network, detail(e))) else {
                            _fetching.value = Progress(track.id, Step.RETRY, 0f)
                            show(track, Step.RETRY, 0f, FETCHING)
                            delay(attempt * 5_000L)
                        }
                    }
                }
            } catch (e: NoRoom) {
                fail(track, applicationContext.getString(R.string.error_storage))
            } catch (e: Stopped) {
                // Paused or cancelled by the user, Android is stopping the work, or the open recording goes first.
                if (isStopped) return
                // Whatever made it step aside, YouTube isn't asked again in the same breath.
                delay(ASIDE_MS)
            } catch (e: Exception) {
                fail(track, unexpected(track, e))
            } finally {
                // Its files were deleted while it was being fetched: what was written since goes too.
                if (library.timesForgotten(track.id) != forgotten) library.clear(track.id)
                fetchingId = null
                _fetching.value = null
                notify(FETCHING, null)
            }
            // YouTube refuses a phone that asks for too much at once: a short while is left
            // before the next, unless that is the one the reader has open and is waiting for.
            if (fetched) {
                val until = SystemClock.elapsedRealtime() + sounds.gapMs
                while (SystemClock.elapsedRealtime() < until && nextToFetch()?.id.let { it != null && it != preferred }) delay(IDLE_MS)
            }
        }
    }

    /** The recordings that still have something to be done to them, as the two lanes see them. */
    private fun waiting(): List<Lanes.Waiting> {
        // The speech model and the engine are for every recording.
        val shared = !engine.isReady || !model.isReady
        val arriving = coming?.takeIf { !it.over }?.id
        return library.playlists.value.flatMap { it.tracks }.filter(::waits)
            .map { Lanes.Waiting(it.id, library.audio(it.id) != null, shared || !quran.onPhone(it.surah), it.id == arriving, it.id in asked || it.againFrom >= 0) }
    }

    /** The recording to listen to next: the one the reader has open, if its sound is here or arriving; otherwise one they asked for. Nothing else. */
    private fun next(): Track? = if (!mayListen() || paused()) null else Lanes.toHear(waiting(), preferred, online(), fetchingId)?.let(library::track)

    /** The reader paused the recordings' work; a run started since is for what they chose for the page, and leaves the recordings be. */
    private fun paused() = Settings.paused(applicationContext)

    /** The recording whose sound is to be fetched next: the one the reader has open, if it has none; otherwise the first in line without. */
    private fun nextToFetch(): Track? = if (paused()) null else Lanes.toFetch(waiting(), preferred, online(), refused)?.let(library::track)

    private fun waits(track: Track) = track.wanted && (!track.ready || track.againFrom >= 0 || track.refresh) && track.error == null && track.surah > 0

    /** Whether the phone has a connection to fetch over. */
    private fun online(): Boolean {
        val manager = applicationContext.getSystemService(ConnectivityManager::class.java)
        val network = manager.activeNetwork ?: return false
        return manager.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    /** Whether something [track] needs is still to be fetched: its sound, its surah's words, the speech model or the engine. */
    private fun needsConnection(track: Track) =
        library.audio(track.id) == null || !quran.onPhone(track.surah) || !engine.isReady || !model.isReady

    /**
     * Whether the recording the reader has open would be the next a lane takes up ([next]),
     * in which case the one that lane is at steps aside for it.
     */
    private class OpenFirst(private val next: () -> Track?) {
        private var askedFor: String? = null
        private var askedAt = 0L
        private var goesFirst = false

        /** Whether [id] is to step aside. */
        @Synchronized
        fun over(id: String): Boolean {
            val open = preferred ?: return false
            if (open == id) return false
            // Asked between every block of sound, so the answer is kept for a moment.
            val now = SystemClock.elapsedRealtime()
            if (open != askedFor || now - askedAt > 2_000) {
                goesFirst = next()?.id == open
                askedFor = open
                askedAt = now
            }
            return goesFirst
        }

        /** The lane has taken up another recording: what was answered about the last one says nothing of this one. */
        @Synchronized
        fun forget() {
            askedFor = null
        }
    }

    private val heardFirst = OpenFirst(::next)
    private val fetchedFirst = OpenFirst(::nextToFetch)

    /** Unless it has been given another surah since: then what went wrong was to do with the old one. */
    private fun fail(track: Track, message: String) {
        journal.note("surah ${track.surah}: failed: $message")
        asked -= track.id
        library.update(track.id) {
            when {
                it.surah != track.surah -> it
                // Listening again to one that was ready, unasked: it is as good as it was, and isn't tried again by itself.
                it.ready && it.refresh && it.againFrom < 0 -> it.copy(wanted = false, refresh = false, aside = true)
                else -> it.copy(wanted = false, error = message, againFrom = -1, againTo = -1)
            }
        }
    }

    private class Stopped : Exception()

    /** A surah with fewer hamzas than this says nothing of how its reciter says them. */
    private val HAMZAS_TO_TELL = 30

    /** Sample [sample] of a recording as the time it is at: 1:02:03, or 2:03. */
    private fun clock(sample: Long): String {
        val seconds = sample / Hearing.SAMPLE_RATE
        return if (seconds >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        else String.format(java.util.Locale.US, "%d:%02d", seconds / 60, seconds % 60)
    }

    private class TooShort : Exception()

    /** [forgotten]: how many times the recording's files had been deleted when it was taken up (see [Library.timesForgotten]). */
    private suspend fun prepare(track: Track, forgotten: Int): Unit = coroutineScope {
        val id = track.id
        // Not if it was taken out of the queue, forgotten, or given another surah: what is being done is for this one.
        // Nor with the app closed, or the recording closed, unless it was asked for by name: the listening goes with the reader.
        val byName = id in asked || track.againFrom >= 0
        fun wanted() = !isStopped && mayListen() && (byName || preferred == id) && library.timesForgotten(id) == forgotten &&
            library.track(id)?.let { it.wanted && it.surah == track.surah } == true && !heardFirst.over(id)
        // The reader reciting to the phone is listened to with the same engine, and comes first:
        // the recording waits, between two of its pieces, until the microphone is let go of.
        fun afterTheReader() {
            while (Mic.open && !isStopped) Thread.sleep(MIC_WAIT_MS)
        }
        fun mark(change: (Track) -> Track) = library.update(id) { if (it.surah == track.surah) change(it) else it }
        heardFirst.forget()
        // Nothing of what follows can be kept on a phone that is full.
        if (applicationContext.filesDir.usableSpace < SPARE_BYTES) throw NoRoom()
        var speed = 0f // how many times faster than it plays the recording is being listened to
        var hearingAt = -1 // the place in the recording being heard right now, in ms
        fun report(step: Step, fraction: Float, forModel: Boolean = false) {
            // In half-percent steps: a download says how far it is with every few bytes, and
            // every change here redraws the screens that show it.
            val shown = (fraction * 200).toInt() / 200f
            _progress.value = Progress(if (forModel) null else id, step, shown, if (step == Step.LISTEN) (speed * 10).toInt() / 10f else 0f, if (step == Step.LISTEN) hearingAt else -1)
            show(track, step, shown)
        }
        // The engine with the model in it, run the way found fastest on this phone: found
        // by trying, the first time, with a few seconds of sound each way.
        fun listener(): Listener = listener ?: run {
            val tuning = Tuning.kept(applicationContext) ?: run {
                val sound = FloatArray(TRIAL_SAMPLES) { sin(it * 0.05f) * 0.1f }
                var tried = 0
                // Timed with nothing else at work on the phone: the fetching holds still meanwhile.
                trying = true
                try {
                    Tuning.find(
                        Runtime.getRuntime().availableProcessors(),
                        time = { way ->
                            if (!wanted()) throw Stopped()
                            report(Step.TUNE, tried++ / 4f, forModel = true)
                            runCatching {
                                Listener(model.file, way).use {
                                    it.run(sound) // the first run sets the engine up; the second is the one timed
                                    val from = System.nanoTime()
                                    it.run(sound)
                                    (System.nanoTime() - from) / 1e9f
                                }
                            }.getOrNull()
                        },
                        note = journal::note,
                    ).also { Tuning.keep(applicationContext, it) }
                } finally {
                    trying = false
                }
            }
            Listener(model.file, tuning).also { listener = it }
        }

        val timingsFile = library.timings(id, track.surah)
        // A recording that was ready, listened to once more by itself: the reader keeps the
        // timings it has, whole, until the new ones are whole too.
        val quiet = track.ready && track.refresh && track.againFrom < 0
        // Roughly where each verse begins (see pausesOf) is added to the timings that are
        // shown and kept, whenever it turns up.
        val starts = object {
            private var sketch: IntArray? = null
            private var shown: Timings? = null
            private var kept: Timings? = null
            private var settled = false

            /** Shows [timings] to the reader, and keeps [keep] on the phone. */
            @Synchronized fun show(timings: Timings, keep: Timings? = null) {
                if (quiet) return
                shown = timings
                _live.value = Live(id, track.surah, timings.sketched(sketch))
                if (keep != null) {
                    kept = keep
                    timingsFile.writeWhole(keep.sketched(sketch).encode())
                }
            }

            @Synchronized fun found(sketch: IntArray) {
                if (settled) return
                this.sketch = sketch
                shown?.let { _live.value = Live(id, track.surah, it.sketched(sketch)) }
                kept?.let { timingsFile.writeWhole(it.sketched(sketch).encode()) }
            }

            /** Every word has its place now: nothing more is added. */
            @Synchronized fun settle() {
                settled = true
            }
        }

        // The sound was put on the phone by the fetching, or is being put there this moment: then
        // the listening begins on what has arrived. Gone, there is nothing to listen to.
        val arriving = coming?.takeIf { it.id == id && !it.over }
        val here = library.audio(id)
        if (here == null && arriving == null) throw Stopped()
        /** The whole sound, once it is all on the phone; null if the download ended without it. */
        suspend fun allOfIt(): File? {
            while (arriving != null && !arriving.over && wanted()) delay(IDLE_MS)
            return library.audio(id)
        }
        // Roughly where each verse begins, as the fetching found it or as it is found now
        // (see pausesOf): by the side, waiting for nothing and holding nothing up.
        val text = CompletableDeferred<Recital>()
        // A text said passage by passage, in an order of the reciter's own (the adhkar), is
        // not placed as a surah is: nothing says where its passages are until all of it has
        // been heard, so there are no rough starts to find and no words to place meanwhile.
        val passages = inPassages(track.surah)
        val looking: Job? = if (track.ready || passages) null else launch(Dispatchers.Default) {
            // The fetching looks the sound over as it arrives, and keeps what it finds: that is waited for a little.
            val audio = allOfIt() ?: return@launch
            if (arriving != null) repeat(PAUSES_WAITS) { if (!library.pauses(id).exists() && isActive) delay(IDLE_MS) }
            val (pauses, total) = pausesOf(track, null, { audio }) { isActive && wanted() } ?: return@launch
            try {
                starts.found(text.await().sketch(pauses, total))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No rough verse starts for this recording, then. Nothing else depends on them.
            }
        }

        report(Step.VERSES, 0f)
        val verses = quran.surah(track.surah)
        val recital = Recital(track.surah, verses.map { verse -> verse.words.map { it.arabic } })
        text.complete(recital)

        // With the sound and the words on the phone it can already be played: words light up
        // as far as the listening has got, and the listening carries on meanwhile.
        if (library.track(id)?.ready != true) {
            val soFar = timingsIn(timingsFile) ?: Timings(emptyList(), 1f, heardMs = 0)
            if (!soFar.complete) starts.show(soFar, keep = soFar)
            mark { it.copy(playable = true) }
        }

        // The speech model, small enough to be fetched in a moment, once.
        model.obtain { report(Step.MODEL_DOWNLOAD, it, forModel = true) }
        // The engine that runs it isn't shipped inside the app: it is put on the phone once.
        if (!engine.isReady) engine.obtain { report(Step.ENGINE, it, forModel = true) }

        // Only some verses are to be heard again: that stretch of the sound is listened to, its
        // words placed afresh, and put into the timings the recording already has.
        val old = if (track.ready && track.againFrom >= 0 && !passages) timingsIn(timingsFile) else null
        if (old != null) {
            val audio = allOfIt() ?: throw Stopped()
            val first = track.againFrom.coerceIn(0, verses.size - 1)
            val last = track.againTo.coerceIn(first, verses.size - 1)
            val span = old.spanOf(first, last) ?: throw TooShort()
            engine.start()
            val listener = listener()
            report(Step.LISTEN, 0f)
            val notes = File(library.heard(id).path + ".$first-$last")
            val heard = listener.listen(
                audio, notes, ::wanted, onPiece = { _, _, _ -> }, onProgress = { report(Step.LISTEN, it) },
                fromMs = span.first, untilMs = span.last,
                next = { afterTheReader(); null },
                note = { journal.note("surah ${track.surah}: $it") },
            ) ?: throw Stopped()
            report(Step.ALIGN, 0f)
            val words = verses.subList(first, last + 1).map { verse -> verse.words.map { it.arabic } }
            val part = Recital(track.surah, words, withOpening = false).place(heard.rows, heard.frames) ?: throw TooShort()
            val timings = old.with(first, part, span.first)
            timingsFile.writeWhole(timings.encode())
            notes.delete()
            _live.value = Live(id, track.surah, timings)
            mark { it.copy(wanted = false, againFrom = -1, againTo = -1, error = null) }
            asked -= id
            return@coroutineScope
        }
        // Timings that can't be read have nothing to put some verses back into: all of it is placed again.
        if (track.againFrom >= 0) mark { it.copy(ready = false, againFrom = -1, againTo = -1) }

        // What the model heard is kept, so choosing another surah for a recording doesn't mean listening again.
        val notes = library.heard(id)
        val done = File(notes.path + ".done")
        val heard = if (done.exists() && notes.exists()) {
            Hearing.read(notes)
        } else {
            done.delete()
            engine.start()
            val listener = listener()
            report(Step.LISTEN, 0f)
            // The words are placed as the listening goes, a few seconds behind it, for the reader to follow meanwhile.
            val live = LiveAlignment(recital)
            // The recording is heard in ten-second pieces, in order from the start, except that
            // the listening goes to where the reader is playing it, if that is further on. What
            // has been heard in order is placed as it comes; every stretch heard out of turn is
            // found in the surah by its sounds (see Stretch) and shown until the rest catches up.
            val pieces = java.util.TreeMap<Int, Heard>(listener.resume(notes))
            var inOrder = 0 // pieces before this one have been handed on in order
            fun handOn() {
                while (true) {
                    val piece = pieces[inOrder] ?: break
                    if (!passages) live.add(piece.frames, piece.rows)
                    inOrder++
                }
            }
            handOn()
            var published = 0
            val stretches = HashMap<Int, Stretch>() // by the piece a stretch heard out of turn begins at
            fun publish() {
                if (passages) {
                    // Only how far the listening has got: which passage is said where is found at the end.
                    starts.show(Timings(emptyList(), 1f, heardMs = inOrder * Hearing.PIECE_MS))
                    return
                }
                val soFar = live.advance()
                // Every run of pieces past those heard in order: wherever the reader has been.
                val words = ArrayList<Repeat>()
                val ahead = ArrayList<IntRange>()
                var first = pieces.ceilingKey(inOrder)
                while (first != null) {
                    val found = stretches.getOrPut(first) { Stretch(recital, track.seconds * 1000) }.words(pieces, first)
                    words += found.words
                    for (run in found.pieces) ahead += run.first * Hearing.PIECE_MS until (run.last + 1) * Hearing.PIECE_MS
                    var end: Int = first
                    while (end + 1 in pieces) end++
                    first = pieces.higherKey(end)
                }
                stretches.keys.retainAll { it >= inOrder && it in pieces && it - 1 !in pieces }
                val shown = if (ahead.isEmpty()) soFar else Timings(soFar.verses, soFar.clarity, soFar.heardMs, soFar.repeats + words, ahead)
                // Kept on the phone too, every half minute of recitation, in case the app is closed meanwhile.
                starts.show(shown, keep = shown.takeIf { published++ % 3 == 0 })
            }
            publish()
            var last = System.nanoTime()
            // For the journal: how fast each ten minutes of recitation was listened to, which is
            // where a phone slowing itself down as it warms up shows.
            var lapPieces = 0
            var lapFrom = last
            fun lap() {
                if (lapPieces > 0) journal.note("surah ${track.surah}: $lapPieces pieces at ${String.format(java.util.Locale.US, "%.2f", lapPieces * Hearing.PIECE_MS / 1000f / ((System.nanoTime() - lapFrom) / 1e9f))}x")
                lapPieces = 0
                lapFrom = System.nanoTime()
            }
            val onPiece = { piece: Int, frames: IntArray, rows: FloatArray ->
                // The piece after the one just heard is, as a rule, the one being heard now.
                hearingAt = (piece + 1) * Hearing.PIECE_MS
                pieces[piece] = Heard(frames, rows)
                handOn()
                // Ten seconds of recitation in however long that took, evened out over the last few pieces.
                val now = System.nanoTime()
                val took = (now - last) / 1e9f
                last = now
                if (took > 0.05f) speed = if (speed == 0f) Hearing.PIECE_MS / 1000f / took else speed * 0.7f + 0.3f * Hearing.PIECE_MS / 1000f / took
                if (++lapPieces >= LAP_PIECES) lap()
                publish()
            }
            val next = { done: Set<Int> ->
                afterTheReader()
                val at = playing?.takeIf { it.trackId == id }?.ms?.div(Hearing.PIECE_MS)
                // Nothing is being played, or what is has been heard in order already: on in
                // order. Otherwise on from where the reader is, for as long as they stay:
                // only with five minutes in hand is there time for the pieces in order.
                if (at == null || at < inOrder) null else (at..at + AHEAD_PIECES).firstOrNull { it !in done }
            }
            val whole = try {
                // While the sound is still arriving it is listened to as it comes, from its start:
                // by the time it is all here the listening is already under way. Whatever goes
                // wrong with that (a sound that can't be read before it is whole) costs nothing:
                // what was heard is in the notes, and the whole sound is listened to from there.
                if (here == null && arriving != null) {
                    journal.note("surah ${track.surah}: listening as its sound arrives")
                    try {
                        listener.listen(Arriving(arriving.part, arriving.whole, { arriving.over }) { wanted() }, notes, ::wanted, onPiece, { report(Step.LISTEN, it) }) ?: throw Stopped()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Stopped) {
                        throw e
                    } catch (e: Exception) {
                        journal.note("surah ${track.surah}: couldn't be listened to as it arrived (${detail(e)}); waiting for all of it")
                    }
                }
                // All of it: what the first pass heard is not heard again, and what it missed is.
                val audio = allOfIt() ?: throw Stopped()
                listener.listen(audio, notes, ::wanted, onPiece = onPiece, onProgress = { report(Step.LISTEN, it) }, next = next, note = { journal.note("surah ${track.surah}: $it") })
            } finally {
                lap()
            } ?: throw Stopped()
            whole.also { done.createNewFile() }
        }

        // Now that all of it has been heard, every word is placed again against the whole recording.
        starts.settle()
        looking?.cancel()
        report(Step.ALIGN, 0f)
        // How many of the text's hamzas were heard as hamzas: what tells a reading that eases them from Hafs (see readingOf).
        var hamzas = -1f
        val timings = if (passages) {
            // Each passage is found wherever the reciter says it, and the recording's verses are the ones it says, in its order.
            Passages.timings(verses.map { verse -> verse.words.map { it.arabic } }, heard.rows, heard.frames)
        } else {
            recital.place(heard.rows, heard.frames) { due, said -> if (due >= HAMZAS_TO_TELL) hamzas = said.toFloat() / due } ?: throw TooShort()
        }
        // Listened to again unasked, and it came out worse than what it has: what it has stays.
        if (quiet && !timings.matches) {
            journal.note("surah ${track.surah}: listened to again, kept as it was")
            notes.delete()
            done.delete()
            mark { it.copy(wanted = false, refresh = false, aside = true) }
            return@coroutineScope
        }
        timingsFile.writeWhole(timings.encode())
        // Given another surah while its words were being placed: what was heard is kept, for that one's words.
        if (library.track(id)?.surah != track.surah) throw Stopped()
        _live.value = Live(id, track.surah, timings)
        if (timings.matches) {
            notes.delete()
            done.delete()
        }
        mark { it.copy(ready = true, playable = true, wanted = false, clarity = timings.clarity, error = null, refresh = false, hamzas = hamzas) }
        asked -= id
    }

    /**
     * Puts [track]'s sound on the phone, and with it what lets the recording be played
     * before it has been listened to: its surah's words, and roughly where each verse
     * begins. [forgotten] is as in [prepare].
     */
    private suspend fun fetch(track: Track, forgotten: Int): Unit = coroutineScope {
        val id = track.id
        fun wanted(): Boolean {
            while (trying && isActive) Thread.sleep(50)
            return isActive && !isStopped && library.timesForgotten(id) == forgotten &&
                library.track(id)?.let { it.wanted && it.surah == track.surah } == true && !fetchedFirst.over(id)
        }
        fun report(step: Step, fraction: Float) {
            // In half-percent steps, as in the listening.
            val shown = (fraction * 200).toInt() / 200f
            _fetching.value = Progress(id, step, shown)
            show(track, step, shown, FETCHING)
        }
        fetchedFirst.forget()
        // Nothing of what follows can be kept on a phone that is full.
        if (applicationContext.filesDir.usableSpace < SPARE_BYTES) throw NoRoom()
        report(Step.DOWNLOAD, 0f)
        val source = sounds.audio(id)
        val part = library.audioPart(id, source.extension)
        // The start of a download in another form, from an earlier try, is of no use now.
        library.dropPartial(id, keep = part)
        // Found out now rather than most of the way through it.
        if (applicationContext.filesDir.usableSpace < (track.seconds * BYTES_A_SECOND - part.length()).coerceAtLeast(0) + SPARE_BYTES) throw NoRoom()
        val whole = File(part.path.removeSuffix(".part"))
        // The sound is looked over for the reciter's pauses as it arrives, while it is still being downloaded.
        val arrived = CompletableDeferred<File>()
        var looking: Deferred<Pair<List<IntRange>, Int>?>? = null
        val arriving = Arriving(part, whole) { wanted() && looking?.isActive != false }
        // (Not for the adhkar: where a reciter pauses doesn't say which dhikr comes where.)
        if (!track.ready && !inPassages(track.surah)) looking = async(Dispatchers.Default) { pausesOf(track, arriving, arrived::await) { isActive && wanted() } }
        // The listening may begin on it as it arrives, if it is the one the reader has open.
        val onItsWay = Coming(id, part, whole).also { coming = it }
        try {
            try {
                sounds.download(source, part, library.sizeNote(part), ::wanted) { report(Step.DOWNLOAD, it) }
            } catch (_: InterruptedException) {
                throw Stopped()
            } finally {
                arriving.over = true
            }
            if (!part.renameTo(whole)) throw IOException("couldn't keep the download")
        } catch (e: Throwable) {
            onItsWay.failed = true
            throw e
        } finally {
            onItsWay.over = true
        }
        library.sizeNote(part).delete()
        arrived.complete(whole)
        journal.note("surah ${track.surah}: its sound is on the phone")

        report(Step.VERSES, 0f)
        val verses = quran.surah(track.surah)
        // With the sound and the words on the phone it can already be played. No word lights
        // up before the listening has been there, but a verse can be gone to.
        if (library.track(id)?.ready != true) {
            val recital = Recital(track.surah, verses.map { verse -> verse.words.map { it.arabic } })
            val sketch = looking?.await()?.let { (pauses, total) -> runCatching { recital.sketch(pauses, total) }.getOrNull() }
            val file = library.timings(id, track.surah)
            val soFar = timingsIn(file) ?: Timings(emptyList(), 1f, heardMs = 0)
            if (!soFar.complete) file.writeWhole(soFar.sketched(sketch).encode())
            // It can be played now. It is listened to when the reader opens it, not before: unless
            // it is open already, or was asked for by name, nothing more is wanted of it.
            library.update(id) { if (it.surah == track.surah) it.copy(playable = true, wanted = it.wanted && (id == preferred || id in asked)) else it }
        }
    }

    /**
     * Where the reciter pauses in [track]'s recording, and how long that is in ms: it says
     * roughly where each verse begins, before anything has been listened to and without
     * the speech model, which is enough to go to a verse and to show which one is playing.
     * Taken from what was kept of an earlier look; otherwise found in the sound as it
     * arrives ([arriving], while it is being downloaded) or, failing that, in the whole of
     * it once [whole] has it. The pauses are kept; which surah the recording is doesn't
     * change them. Null if they couldn't be found: nothing else depends on them.
     */
    private suspend fun pausesOf(track: Track, arriving: Arriving?, whole: suspend () -> File, still: () -> Boolean): Pair<List<IntRange>, Int>? = try {
        val kept = library.pauses(track.id)
        readPauses(kept) ?: run {
            var levels = arriving?.use { source -> runCatching { AudioDecoder(source).use { Sketch.levels(it, still) } }.getOrNull() }
            val sound = whole()
            // What was read as it arrived counts only if it turned out to be all of it.
            if (levels != null && !isAllOf(sound, levels.size * 20, track)) levels = null
            if (levels == null) levels = AudioDecoder(sound).use { Sketch.levels(it, still) }
            levels?.let { all -> (Sketch.pauses(all) to all.size * 20).also { writePauses(kept, it.first, it.second) } }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** The timings kept in [file]; null if there are none, or none that can be read. */
    private fun timingsIn(file: File): Timings? = if (!file.exists()) null else runCatching { Timings.decode(file.readText()) }.getOrNull()

    /** Whether [ms] of sound, read from a recording as it arrived, is all of [whole]. */
    private fun isAllOf(whole: File, ms: Int, track: Track): Boolean {
        val length = runCatching { AudioDecoder(whole).use { it.total } }.getOrDefault(0L) * 1000 / Hearing.SAMPLE_RATE
        val expected = if (length > 0) length else track.seconds * 1000
        return expected > 0 && abs(ms - expected) <= maxOf(2_000L, expected / 500)
    }

    /** The pauses kept in [file], and how long the recording is in ms; null if there are none kept. */
    private fun readPauses(file: File): Pair<List<IntRange>, Int>? {
        if (!file.exists()) return null
        val lines = file.readLines()
        val total = lines.firstOrNull()?.toIntOrNull() ?: return null
        return lines.drop(1).mapNotNull { line ->
            val from = line.substringBefore('-').toIntOrNull() ?: return@mapNotNull null
            val until = line.substringAfter('-').toIntOrNull() ?: return@mapNotNull null
            from until until
        } to total
    }

    private fun writePauses(file: File, pauses: List<IntRange>, total: Int) {
        file.writeWhole(buildString {
            append(total).append('\n')
            for (pause in pauses) append(pause.first).append('-').append(pause.last + 1).append('\n')
        })
    }

    /**
     * Fetches the speech model when it has been asked for to check the reader's own
     * recitation with, and the engine it runs on if that isn't here yet: before any
     * recording, as it is small and is being waited for. Without a connection, or if it can't be had after a
     * few tries, it is left for the next run.
     */
    private suspend fun fetchTajweed() {
        val context = applicationContext
        if (!Settings.tajweedWanted(context)) return
        val store = model
        var attempt = 0
        // Until the file the app fetches now is here: a phone that has the one before it is given this one too.
        while (!(store.isCurrent && engine.isReady)) {
            if (!online()) return
            try {
                withContext(Dispatchers.IO) {
                    engine.obtain { tell(Step.ENGINE, it) }
                    store.obtain { tell(Step.TAJWEED, it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                journal.note("tajweed model: ${detail(e)}; try ${attempt + 1}")
                if (isStopped) return
                if (++attempt >= ATTEMPTS) {
                    tajweedFailed = true
                    _progress.value = null
                    return
                }
                tell(Step.RETRY, 0f)
                delay(attempt * 5_000L)
            }
        }
        Settings.setTajweedWanted(context, false)
        journal.note("tajweed model: on the phone")
        _progress.value = null
    }

    /** Says how far something that isn't for any one recording has got: on the screens and in the notification. */
    private fun tell(step: Step, fraction: Float) {
        val shownAs = (fraction * 200).toInt() / 200f
        _progress.value = Progress(null, step, shownAs)
        notify(HEARING, applicationContext.getString(stepLabel(step), (shownAs * 100).toInt()))
    }

    private fun show(track: Track, step: Step, fraction: Float, lane: Int = HEARING) {
        val text = applicationContext.getString(stepLabel(step), (fraction * 100).toInt())
        notify(lane, if (step == Step.MODEL_DOWNLOAD || step == Step.ENGINE || step == Step.TUNE) text else "${track.title}\n$text")
    }

    /** Puts what a lane is at ([line]; null for nothing) in the notification: the listening's first, the fetching's under it. */
    @Synchronized
    private fun notify(lane: Int, line: String?) {
        lines[lane] = line
        val text = lines.filterNotNull().joinToString("\n")
        if (text.isEmpty() || text == shown) return
        shown = text
        notifications.notify(NOTIFICATION_ID, notification(text, brief = lines.firstNotNullOf { it }.substringAfterLast('\n')))
    }

    private fun foregroundInfo(text: String): ForegroundInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification(text), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification(text))
        }

    /** [brief] is the line that shows while the notification is folded. */
    private fun notification(text: String, brief: String = text.substringAfterLast('\n')) =
        NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.preparing))
            .setContentText(brief)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(applicationContext))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    companion object {
        const val WORK_NAME = "prepare-now"

        /** The run that waits for a connection. It keeps the name the work had when all of it waited for one. */
        const val WAITING_NAME = "prepare"

        /** The run that waits for the phone to be charging and not in use. */
        const val UNUSED_NAME = "prepare-unused"
        private const val CHANNEL = "prepare"
        private const val NOTIFICATION_ID = 1
        private const val ATTEMPTS = 3

        /** Marks the run that waits for YouTube to stop refusing. */
        const val REFUSED_TAG = "refused"
        private const val REFUSED_WAIT_MINUTES = 15L

        /** Room a recording's sound is reckoned to take for each second of it: a little over what YouTube's best sound does. */
        private const val BYTES_A_SECOND = 20_000L

        /** Room left over for what is kept beside the sound: what was heard, and the timings. */
        private const val SPARE_BYTES = 16L shl 20

        /** With less room than this, a failure to write is the phone being full. */
        private const val FULL_BELOW_BYTES = 1L shl 20

        /** How much sound the engine is tried on, each way of running it: as much as it is given at a time of a recording. */
        private const val TRIAL_SAMPLES = 11 * Hearing.SAMPLE_RATE

        /** How many pieces go into each line of the journal about the listening's speed: ten minutes of recitation. */
        private const val LAP_PIECES = 60

        private val oneAtATime = Mutex()

        /** The two lanes' places in the notification. */
        private const val HEARING = 0
        private const val FETCHING = 1
                /** The line of the notification for what the reader chose for the page. */
        private const val CHOSEN = 2

        /** How long is left between one surah of it and the next, in ms. */
        private const val CHOSEN_GAP_MS = 150L

        /** How often a lane with nothing to do looks for something, in ms. */
        private const val IDLE_MS = 1_000L

        /** How long the fetching leaves after a download that stepped aside, in ms. */
        private const val ASIDE_MS = 250L

        /** Where the sound comes from: YouTube, but for the tests. */
        @Volatile internal var sounds: Sounds = object : Sounds {
            override val gapMs get() = 10_000L
            override fun audio(id: String) = YouTube.audio(id)
            override fun download(audio: YouTube.Audio, part: File, sizeNote: File, stillWanted: () -> Boolean, onProgress: (Float) -> Unit) =
                YouTube.download(audio, part, sizeNote, stillWanted, onProgress)
        }

        private val _progress = MutableStateFlow<Progress?>(null)

        /**
         * What the listening is at, or the work that is for every recording (the speech model,
         * the engine), for the screens; null when there is none of that just now.
         */
        val progress: StateFlow<Progress?> = _progress.asStateFlow()

        private val _fetching = MutableStateFlow<Progress?>(null)

        /** The recording whose sound is being fetched, beside whatever [progress] says, and how far that is; null when none is. */
        val fetching: StateFlow<Progress?> = _fetching.asStateFlow()

        private val _live = MutableStateFlow<Live?>(null)

        /** The word timings of the recording being listened to, as far as they have got; then its final ones. */
        val live: StateFlow<Live?> = _live.asStateFlow()

        /**
         * The recording the reader has open. If it is waiting to be prepared it goes first,
         * ahead of whatever is being worked on.
         */
        @Volatile var preferred: String? = null

        /** Where a recording is being played: the listening goes there when it hasn't got that far. */
        @Volatile var playing: Playing? = null

        /** Whether the app is on the screen. */
        @Volatile var watched = false
            private set

        /** When the app last left the screen, by the phone's clock since it was started. */
        @Volatile private var leftAt = Long.MIN_VALUE / 2

        /**
         * Says whether the app is on the screen: the listening goes on only while it is (see
         * the class). Leaving it for a moment (a glance at another app, the phone turned on
         * its side) doesn't stop the listening: only staying away does.
         */
        fun seen(onScreen: Boolean) {
            if (watched && !onScreen) leftAt = SystemClock.elapsedRealtime()
            watched = onScreen
        }

        private fun attended() = watched || SystemClock.elapsedRealtime() - leftAt < AWAY_MS

        /** How long the app may be off the screen before the listening stops, in ms. */
        private const val AWAY_MS = 10_000L

        /** How often, while the reader recites to the phone, it is asked whether they are done, in ms. */
        private const val MIC_WAIT_MS = 200L

        /**
         * The recordings the reader asked by name to have listened to, whether or not they
         * have them open: listened to after the open one. Forgotten when the app is.
         */
        val asked: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

        /** How many times the pauses the fetching finds in a sound are waited for, a moment each, before they are looked for afresh. */
        private const val PAUSES_WAITS = 20

        /** How many ten-second pieces ahead of where it is being played a recording is listened to before the rest gets its turn: the reader comes first. */
        private const val AHEAD_PIECES = 30


        fun stepLabel(step: Step): Int = when (step) {
            Step.MODEL_DOWNLOAD -> R.string.step_model_download
            Step.ENGINE -> R.string.step_engine
            Step.TUNE -> R.string.step_tune
            Step.DOWNLOAD -> R.string.step_download
            Step.VERSES -> R.string.step_verses
            Step.LISTEN -> R.string.step_listen
            Step.ALIGN -> R.string.step_align
            Step.RETRY -> R.string.step_retry
            Step.TAJWEED -> R.string.recite_getting_model
        }

        /**
         * Starts preparing what's wanted, or leaves a run that's already under way to pick the
         * new work up. It runs with or without a connection, and does what it can.
         */
        fun start(context: Context) {
            val request = OneTimeWorkRequestBuilder<PrepareWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
            // An earlier version left a run waiting for the phone to be charging and unused, to
            // listen to whatever was on it. Nothing is listened to that way now.
            WorkManager.getInstance(context).cancelUniqueWork(UNUSED_NAME)
        }

        /**
         * Has the work start again once the phone has a connection, for what couldn't be
         * fetched without one; and not before [waitMinutes] have passed, when it was YouTube
         * that wouldn't be fetched from.
         */
        private fun whenOnline(context: Context, waitMinutes: Long = 0, byYouTube: Boolean = waitMinutes > 0) {
            val request = OneTimeWorkRequestBuilder<PrepareWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .apply { if (waitMinutes > 0) setInitialDelay(waitMinutes, TimeUnit.MINUTES) }
                .apply { if (byYouTube) addTag(REFUSED_TAG) }
                .build()
            // In place of a run already waiting, rather than left to it: that run may be the very one asking, about to end.
            WorkManager.getInstance(context).enqueueUniqueWork(WAITING_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            WorkManager.getInstance(context).cancelUniqueWork(WAITING_NAME)
            WorkManager.getInstance(context).cancelUniqueWork(UNUSED_NAME)
        }

        private fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.preparing), NotificationManager.IMPORTANCE_LOW),
            )
        }

        private fun openApp(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
