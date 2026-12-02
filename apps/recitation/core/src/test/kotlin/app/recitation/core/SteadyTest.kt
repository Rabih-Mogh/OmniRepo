package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A recording whose reading fails in the middle is opened again and carried on with, exactly where it left off. */
class SteadyTest {

    /** Sample n of the recording is n + 1, so a silence put in is told from it. */
    private fun sound(n: Long) = (n + 1).toFloat()

    /**
     * A recording of [length] samples read in blocks of [block]. A jump lands at the start
     * of the block the sample asked for is in, as a decoder's does. [fails] is asked before
     * every read, with which opening this is and the sample the block begins at.
     */
    private inner class Fake(val length: Long, val block: Int, val opening: Int, val fails: (opening: Int, at: Long) -> Boolean) : Samples, AutoCloseable {
        var closed = false
        private var next = 0L
        override val total = length
        override var position = 0L
        override fun seekTo(sample: Long) {
            next = sample / block * block
        }
        override fun read(): FloatArray? {
            if (fails(opening, next)) throw IllegalStateException("decoder stopped")
            if (next >= length) return null
            val n = minOf(block.toLong(), length - next).toInt()
            val out = FloatArray(n) { sound(next + it) }
            next += n
            position = next
            return out
        }
        override fun close() {
            closed = true
        }
    }

    private class Opened(val fakes: ArrayList<Fake> = ArrayList(), val notes: ArrayList<String> = ArrayList())

    private fun steady(length: Long, block: Int, opened: Opened = Opened(), fails: (Int, Long) -> Boolean) =
        Steady({ Fake(length, block, opened.fakes.size, fails).also { opened.fakes += it } }, { opened.notes += it }, pause = {})

    private fun all(source: Samples): FloatArray {
        val out = ArrayList<Float>()
        while (true) out += (source.read() ?: break).toList()
        return out.toFloatArray()
    }

    @Test
    fun aRecordingThatReadsWellIsReadAsItIs() {
        val opened = Opened()
        val source = steady(1000, 64, opened) { _, _ -> false }
        assertEquals(1000, source.total)
        assertContentEquals(FloatArray(1000) { sound(it.toLong()) }, all(source))
        assertEquals(1000, source.position)
        assertEquals(1, opened.fakes.size)
        source.close()
        assertTrue(opened.fakes[0].closed)
    }

    @Test
    fun aFailureInTheMiddleIsReadThroughWithNothingLostOrSaidTwice() {
        val opened = Opened()
        // The first opening fails once it has read 300 samples; the second reads on.
        val source = steady(1000, 100, opened) { opening, at -> opening == 0 && at >= 300 }
        assertContentEquals(FloatArray(1000) { sound(it.toLong()) }, all(source))
        assertEquals(2, opened.fakes.size)
        assertTrue(opened.fakes[0].closed)
        assertEquals(1, opened.notes.size)
    }

    @Test
    fun whatIsReadAfterAFailureBeginsAtTheSampleItStoppedAtThoughTheJumpLandsBeforeIt() {
        // Blocks of 64: the second opening's jump to sample 300 lands at 256, and what lies before 300 is dropped.
        var failed = false
        val source = steady(1000, 64) { _, at -> (at >= 320 && !failed).also { if (it) failed = true } }
        assertContentEquals(FloatArray(1000) { sound(it.toLong()) }, all(source))
    }

    @Test
    fun aSpotThatCantBeReadIsPassedOverAsSilenceAndTheRestStaysInItsPlace() {
        // Whatever is asked of the samples from 16,000 up to 20,000 fails, in every opening.
        val bad = 16_000L until 20_000L
        val source = steady(48_000, 1000) { _, at -> at in bad }
        val read = all(source)
        assertEquals(48_000, read.size)
        for (n in read.indices) {
            val expected = if (n < 16_000 || n >= 24_000) sound(n.toLong()) else null
            if (expected != null) assertEquals(expected, read[n], "sample $n")
        }
        // What stands in for the spot is silence, not sound from somewhere else.
        assertTrue((16_000 until 20_000).all { read[it] == 0f })
    }

    @Test
    fun aJumpThatFailsIsMadeAgainOnAFreshOpening() {
        var failed = false
        val source = steady(1000, 100) { _, at -> (at == 500L && !failed).also { if (it) failed = true } }
        source.seekTo(520)
        val block = source.read()!!
        // It landed where a jump lands, and the position says so, as a decoder's does.
        assertEquals(500, source.position - block.size)
        assertEquals(sound(500), block[0])
    }

    @Test
    fun aRecordingThatCantBeReadAtAllIsSaidToBeUnreadableWithWhereItStopped() {
        val opened = Opened()
        val source = steady(1_000_000, 1000, opened) { _, at -> at >= 32_000 }
        val e = assertFailsWith<Steady.Unread> { all(source) }
        assertEquals(32_000, e.at)
        assertTrue(e.cause is IllegalStateException)
        // Every opening that failed was let go of.
        assertTrue(opened.fakes.dropLast(1).all { it.closed })
    }

    @Test
    fun aRecordingThatCantBeOpenedIsUnreadableAndTheWorkBeingStoppedIsNotAFailure() {
        var tries = 0
        assertFailsWith<Steady.Unread> { Steady({ tries++; throw IllegalStateException("no decoder") }, pause = {}) }
        assertEquals(3, tries)
        // Opened at the second try.
        var again = 0
        val source = Steady({ if (again++ == 0) throw IllegalStateException("busy") else Fake(10, 4, 0) { _, _ -> false } }, pause = {})
        assertEquals(10, all(source).size)
        // Being interrupted is passed on as it is.
        val stopped = Steady({ Fake(10, 4, 0) { _, _ -> throw InterruptedException() } }, pause = {})
        assertFailsWith<InterruptedException> { stopped.read() }
        assertNull(Steady({ Fake(0, 4, 0) { _, _ -> false } }, pause = {}).read())
    }
}
