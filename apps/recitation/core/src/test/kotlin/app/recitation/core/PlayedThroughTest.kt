package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** A verse is heard once it has been played through, and not before. */
class PlayedThroughTest {
    /** Four verses of one word each, beginning at 1, 5, 9 and 14 seconds; the last one's last sound begins at 16. */
    private fun timings(placed: Int = 4, complete: Boolean = true) = Timings(
        listOf(1_000, 5_000, 9_000, 14_000).mapIndexed { v, start -> if (v < placed) listOf(WordTiming(start, if (v == 3) intArrayOf(2, 14_000, 5, 16_000) else IntArray(0))) else emptyList() },
        clarity = 0.9f, heardMs = if (complete) Timings.COMPLETE else 9_500,
    )

    /** Plays on from [from] to [to], asked every quarter of a second, and gives every verse told of on the way. */
    private fun PlayedThrough.play(from: Int, to: Int, timings: Timings = timings(), speed: Float = 1f, whole: Int = -1): List<Int> {
        val out = ArrayList<Int>()
        var ms = from
        while (ms <= to) {
            out += at(ms, 250, speed, timings, whole)
            ms += (250 * speed).toInt()
        }
        return out
    }

    @Test
    fun `a verse is heard when playing passes its end, and not while it is in it`() {
        val played = PlayedThrough()
        // From the recording's start into the second verse: nothing has been heard to its end until the first is passed.
        assertEquals(emptyList(), played.play(0, 4_000))
        assertEquals(listOf(0), played.play(4_250, 8_000))
        // On through the rest, each as it ends; the last once its last sound has begun.
        assertEquals(listOf(1, 2), played.play(8_250, 15_000))
        assertEquals(listOf(3), played.play(15_250, 17_000))
    }

    @Test
    fun `a verse begun in the middle, or left before its end, is not heard`() {
        val played = PlayedThrough()
        // Begun two seconds into the second verse and played to the fourth: the third is heard, the second is not.
        assertEquals(listOf(2), played.play(7_000, 14_500))
        // Begun at the first word of the first and stopped a second before its end.
        played.moved()
        assertEquals(emptyList(), played.play(1_000, 4_000))
        // Begun within a moment of a verse's first word, as a press on the verse does: heard.
        played.moved()
        assertEquals(listOf(1), played.play(5_400, 9_000))
    }

    @Test
    fun `a verse jumped over is not heard, and playing begins again from where it was moved to`() {
        val played = PlayedThrough()
        played.play(0, 2_000)
        // Moved on to the third verse's first word without a word of it being told: the jump is seen by itself.
        assertEquals(listOf(2), played.play(9_000, 14_000))
        // Moved back to the first: it is heard again, once, when it has been played through again.
        assertEquals(listOf(0), played.play(1_000, 5_000))
    }

    @Test
    fun `paused and taken up where it stopped, a verse is still heard, but not taken up somewhere else`() {
        val played = PlayedThrough()
        played.play(1_000, 3_000)
        played.paused()
        // Ten minutes later, from the same place.
        assertEquals(emptyList(), played.at(3_000, 600_000, 1f, timings()))
        assertEquals(listOf(0), played.play(3_250, 5_000))
        // Paused in the second verse and taken up further on in it, however long after.
        played.paused()
        played.at(8_000, 600_000, 1f, timings())
        assertEquals(emptyList(), played.play(8_250, 9_500))
    }

    @Test
    fun `a verse stopped at its end to be said again is heard each time`() {
        val played = PlayedThrough()
        // The second verse, said over: the player stops at its end (9 s) and goes back to its start, between two askings.
        // The last asking before that is within a moment of the end, and that is when the verse is told of.
        assertEquals(emptyList(), played.play(5_000, 8_250))
        assertEquals(listOf(1), played.play(8_500, 8_750))
        assertEquals(emptyList(), played.at(5_100, 250, 1f, timings()))
        assertEquals(emptyList(), played.play(5_350, 8_250))
        assertEquals(listOf(1), played.play(8_500, 8_750))
        // The last time it stops there and stays: where it stopped is asked of once more, and the verse is not told of twice.
        played.paused()
        assertEquals(emptyList(), played.at(9_000, 250, 1f, timings()))
    }

    @Test
    fun `at twice the pace a verse is heard as it is at once`() {
        assertEquals(listOf(0, 1), PlayedThrough().play(0, 9_500, speed = 2f))
    }

    @Test
    fun `a verse the listening has not got past is told of when it has`() {
        val played = PlayedThrough()
        // Only the first two verses' words are placed: the second has no end to go by.
        assertEquals(listOf(0), played.play(0, 10_000, timings(placed = 2, complete = false)))
        // The third is placed while playing goes on: the second is heard after all.
        assertEquals(listOf(1), played.play(10_250, 11_000, timings(placed = 3, complete = false)))
        // And the last placed verse of a recording still being listened to is not taken for the surah's last.
        assertEquals(emptyList(), played.play(11_250, 13_000, timings(placed = 3, complete = false)))
    }

    @Test
    fun `the last verse ends with the recording where that is sooner`() {
        val played = PlayedThrough()
        played.play(13_000, 15_750)
        assertEquals(listOf(3), played.at(16_000, 250, 1f, timings(), whole = 16_500))
    }

    @Test
    fun `the last verse is heard when the recording runs out between two askings`() {
        // The recording is said to be longer than it is: it runs out at 15.8 s, before its last sound is reached.
        val played = PlayedThrough()
        assertEquals(listOf(0, 1, 2), played.play(0, 15_750, whole = 18_000))
        assertEquals(listOf(3), played.ranOut(timings()))
        // Told of once only.
        assertEquals(emptyList(), played.ranOut(timings()))
    }

    @Test
    fun `a recording that runs out is not its last verse heard, unless that verse was played from its first word`() {
        // Begun in the middle of the last verse.
        val middle = PlayedThrough()
        middle.play(15_000, 15_750)
        assertEquals(emptyList(), middle.ranOut(timings()))
        // Left while still in the verse before the last.
        val before = PlayedThrough()
        before.play(9_000, 13_000)
        assertEquals(emptyList(), before.ranOut(timings()))
        // Nothing played at all, and a recording still being listened to, whose last placed verse is not the surah's last.
        assertEquals(emptyList(), PlayedThrough().ranOut(timings()))
        val unfinished = PlayedThrough()
        unfinished.play(0, 9_400, timings(placed = 3, complete = false))
        assertEquals(emptyList(), unfinished.ranOut(timings(placed = 3, complete = false)))
    }
}
