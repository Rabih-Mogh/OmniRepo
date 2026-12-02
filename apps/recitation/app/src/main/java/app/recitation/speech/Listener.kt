package app.recitation.speech

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.os.Process
import app.recitation.core.Heard
import app.recitation.core.Hearing
import app.recitation.core.Span
import app.recitation.core.SpeechModel
import app.recitation.core.Steady
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/**
 * The speech model listening to a recording, run with ONNX Runtime: the same small model
 * that checks a reader's own recitation (see [TajweedStore]). It writes down the sounds
 * actually made, in the Quran phonetic script, rather than guessing words, which is what
 * lining a known text up with a recording needs. [tuning] says how the engine is run.
 *
 * It is run gently. The engine is opened and run on a thread of this class's own, set
 * just short of the priority Android gives background work; the threads the engine makes
 * for itself are made by that one and take after it. So whatever else the phone is doing
 * (the app's own screens, the playing, another app) gets the processor first, and the
 * listening takes what is left: all of it on a phone lying idle.
 */
class Listener(model: File, tuning: Tuning = Tuning.USUAL) : SpeechModel, AutoCloseable {

    private val env = OrtEnvironment.getEnvironment()
    private val options = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(tuning.threads)
        // Threads with nothing to do wait rather than spin, when that was found to be no slower.
        if (!tuning.spin) addConfigEntry("session.intra_op.allow_spinning", "0")
        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
    }
    private val gently = Executors.newSingleThreadExecutor { work ->
        Thread({
            // In tests off a phone there is no such thing to set.
            runCatching { Process.setThreadPriority(GENTLE) }
            work.run()
        }, "listener")
    }
    private val session: OrtSession = onItsThread { env.createSession(model.path, options) }
    private val hearing = Hearing(this)

    /** The model's scores for every 20 ms of [samples], from their start: a stretch of a recording as it is, with nothing put before or after it. */
    override fun run(samples: FloatArray): FloatArray = onItsThread { session.scores(env, samples) }

    private fun <T> onItsThread(work: () -> T): T = try {
        gently.submit(work).get()
    } catch (e: ExecutionException) {
        throw e.cause ?: e
    }

    /** Listens to a downloaded recording; see [Hearing.listen]. */
    fun listen(
        audio: File,
        notes: File,
        stillWanted: () -> Boolean,
        onPiece: (piece: Int, frames: IntArray, rows: FloatArray) -> Unit,
        onProgress: (Float) -> Unit,
        fromMs: Int = 0,
        untilMs: Int = Int.MAX_VALUE,
        next: (done: Set<Int>) -> Int? = { null },
        note: (String) -> Unit = {},
    ): Heard? = Steady({ AudioDecoder(audio) }, note).use { whole ->
        // Only a stretch of it, when some verses are being listened to again by themselves.
        val source = if (fromMs == 0 && untilMs == Int.MAX_VALUE) whole else Span(whole, fromMs.toLong() * hearing.samplesPerMs, untilMs.toLong() * hearing.samplesPerMs)
        hearing.listen(source, notes, stillWanted, onPiece, onProgress, next)
    }

    /**
     * Listens to a recording as it is read from [source]: one still being downloaded (see
     * [Arriving]), from its start. What is heard is kept in [notes] as for any listening,
     * so the whole recording, once it is here, is carried on with from there.
     */
    fun listen(
        source: android.media.MediaDataSource,
        notes: File,
        stillWanted: () -> Boolean,
        onPiece: (piece: Int, frames: IntArray, rows: FloatArray) -> Unit,
        onProgress: (Float) -> Unit,
        next: (done: Set<Int>) -> Int? = { null },
    ): Heard? = AudioDecoder(source).use { whole -> hearing.listen(whole, notes, stillWanted, onPiece, onProgress, next) }

    /** What an earlier, unfinished listening left in [notes]; see [Hearing.resume]. */
    fun resume(notes: File): Map<Int, Heard> = hearing.resume(notes)

    override fun close() {
        session.close()
        options.close()
        gently.shutdown()
    }

    private companion object {
        /** One step above background work: low enough to give way to everything on the screen, without being kept to the phone's slow cores as background work is. */
        const val GENTLE = Process.THREAD_PRIORITY_BACKGROUND + Process.THREAD_PRIORITY_MORE_FAVORABLE
    }
}
