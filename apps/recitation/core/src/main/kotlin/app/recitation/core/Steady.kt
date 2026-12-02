package app.recitation.core

import java.util.concurrent.CancellationException

/**
 * A recording read through whatever goes wrong with reading it. A phone's sound decoder can
 * stop in the middle of a recording: the phone took it back for something else, it choked
 * on a damaged spot in the file, or it won't carry on after a jump. Listening to a long
 * surah is an hour's work, and none of that is a reason to give the recording up.
 *
 * So when reading fails, what was reading is let go of and the recording is opened afresh
 * ([open]), at the sample the reading had got to: what comes before it in the first block
 * is dropped, so what is read carries on exactly where it left off. If it fails again
 * without anything having been read, the spot itself can't be read: the reading starts a
 * little further on each time, and the gap is filled with silence, so everything after it
 * is still where it is in the recording. Only when that hasn't helped a few times running,
 * or has had to be done very often, is the recording said to be unreadable ([Unread]).
 */
class Steady(
    private val open: () -> Samples,
    private val note: (String) -> Unit = {},
    private val pause: (Long) -> Unit = { Thread.sleep(it) },
) : Samples, AutoCloseable {

    /** The recording's sound couldn't be read at sample [at], however it was tried; [cause] is what the phone said last. */
    class Unread(val at: Long, override val cause: Exception) : Exception(cause.message, cause)

    private var inner: Samples? = null
    private var at = 0L // where the next block starts, once nothing is waiting to be jumped to
    private var asked = -1L // a jump asked for and not read from yet
    private var resume = -1L // after a failure: the sample the next block is to start at
    private var ahead = 0L // and how far past it the reading starts, when the spot itself can't be read
    private var recovered = 0

    init {
        // Opening can fail for a moment too (no decoder to be had just then).
        var tries = 0
        while (inner == null) {
            try {
                inner = open()
            } catch (e: Exception) {
                if (passes(e)) throw e
                if (++tries >= OPENS) throw Unread(0, e)
                pause(WAIT_MS * tries)
            }
        }
    }

    override val total: Long get() = inner?.total ?: 0

    override val position: Long get() = at

    /** Nothing is done until the next block is read, so a jump that fails is dealt with as a read that does. */
    override fun seekTo(sample: Long) {
        asked = sample
        resume = -1
    }

    override fun read(): FloatArray? {
        var running = 0 // failures since the last block that could be read
        while (true) {
            try {
                val source = inner ?: open().also { inner = it }
                if (asked >= 0) {
                    // A jump lands on or before the sample asked for; whoever asked finds out where from the position.
                    source.seekTo(asked + ahead)
                    val block = source.read()
                    asked = -1
                    ahead = 0
                    if (block != null) at = source.position
                    return block
                }
                if (resume < 0) return source.read()?.also { at = source.position }
                if (resume + ahead > 0) source.seekTo(resume + ahead)
                while (true) {
                    val block = source.read() ?: run {
                        resume = -1
                        return null
                    }
                    val landed = source.position - block.size
                    if (source.position <= resume) continue // all of it was read before
                    val carried = when {
                        landed < resume -> block.copyOfRange((resume - landed).toInt(), block.size)
                        // What couldn't be read is silence, as long as it was.
                        landed > resume -> FloatArray((landed - resume).toInt() + block.size).also { System.arraycopy(block, 0, it, it.size - block.size, block.size) }
                        else -> block
                    }
                    at = source.position
                    resume = -1
                    ahead = 0
                    return carried
                }
            } catch (e: Exception) {
                if (passes(e)) throw e
                (inner as? AutoCloseable)?.let { runCatching { it.close() } }
                inner = null
                val place = if (asked >= 0) asked else if (resume >= 0) resume else at
                if (++running > IN_A_ROW || ++recovered > MOST) throw Unread(place, e)
                note("its sound stopped being read at ${place / Hearing.SAMPLE_RATE} s (${e.javaClass.simpleName}: ${e.message}); opened again, try $running")
                if (asked < 0 && resume < 0) resume = at
                // The first time from the very spot; after that from further and further past it.
                ahead = if (running == 1) 0 else STEP shl (running - 2)
                pause(WAIT_MS * running)
            }
        }
    }

    override fun close() {
        (inner as? AutoCloseable)?.close()
        inner = null
    }

    /** What is not a failure of the reading: the work being stopped. */
    private fun passes(e: Exception) = e is InterruptedException || e is CancellationException

    private companion object {
        /** How many times opening the recording is tried before it is given up. */
        const val OPENS = 3

        /** How many failures running, with nothing read in between, before it is given up. */
        const val IN_A_ROW = 4

        /** And how many in all, for one recording. */
        const val MOST = 40

        /** How far past a spot that can't be read the reading starts, doubled each time: half a second. */
        const val STEP = Hearing.SAMPLE_RATE / 2L

        const val WAIT_MS = 200L
    }
}
