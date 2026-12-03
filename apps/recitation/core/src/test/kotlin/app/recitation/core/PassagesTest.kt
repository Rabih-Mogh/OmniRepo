package app.recitation.core

import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** On a real recitation of Al-Fatihah as the model heard it, with the word timings published for it. */
class PassagesTest {

    private class Real(val frames: IntArray, val rows: FloatArray, val verses: List<List<String>>, val starts: List<List<Int>>)

    private fun fatihah(): Real {
        val width = SoundColumns.WIDTH
        val data = ByteBuffer.wrap(javaClass.getResourceAsStream("/fatihah.rows")!!.use { DataInputStream(it).readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        val kept = data.int
        val frames = IntArray(kept)
        val rows = FloatArray(kept * width)
        for (t in 0 until kept) {
            frames[t] = data.int
            for (c in 0 until width) rows[t * width + c] = data.float
        }
        val lines = javaClass.getResourceAsStream("/fatihah.txt")!!.bufferedReader().readLines()
        return Real(frames, rows, lines.map { l -> l.split(' ').map { it.substringBefore('|') } }, lines.map { l -> l.split(' ').map { it.substringAfter('|').toInt() } })
    }

    private val ikhlas = listOf("قُلْ", "هُوَ", "ٱللَّهُ", "أَحَدٌ", "ٱللَّهُ", "ٱلصَّمَدُ")

    @Test
    fun `each passage is found where it is said, whatever order they are given in`() {
        val real = fatihah()
        // The seventh verse, the second and the fourth: given out of order, found in the order they are said.
        val given = listOf(6, 1, 3)
        val said = Passages.find(given.map { real.verses[it] }, real.rows, real.frames)
        assertEquals(listOf(1, 3, 6), said.map { given[it.passage] })
        for (s in said) {
            val verse = given[s.passage]
            assertEquals(real.verses[verse].size, s.words.size)
            assertTrue(s.clarity > 0.8f, "verse ${verse + 1} heard clearly: ${s.clarity}")
            for ((word, start) in s.words.zip(real.starts[verse])) assertTrue(abs(word.startMs - start) < 400, "verse ${verse + 1}: ${word.startMs} for $start")
        }
    }

    @Test
    fun `a passage said in other words is found by its words, and said to be so`() {
        val real = fatihah()
        // The seventh verse as a text might have it with its two halves the other way round: the reciter says the first half first.
        val verse = real.verses[6]
        assertEquals(9, verse.size)
        val otherwise = verse.drop(4) + verse.take(4)
        val said = Passages.find(listOf(otherwise), real.rows, real.frames)
        assertEquals(1, said.size)
        assertTrue(said[0].varied)
        assertEquals(otherwise.size, said[0].words.size)
        // It is found where the verse is said: from about its first word to the recording's end.
        assertTrue(abs(said[0].words.first().startMs - real.starts[6][0]) < 1_500, "found at the seventh verse: ${said[0].words.first().startMs} for ${real.starts[6][0]}")
        // The same text as the reciter says it is found as it is, and not said to be in other words.
        assertTrue(Passages.find(listOf(verse), real.rows, real.frames).single().let { !it.varied })
        // And the timings say which of the text's passages were said so: here the second given, the first being said as it is.
        val timings = Passages.timings(listOf(real.verses[1], otherwise), real.rows, real.frames)
        assertEquals(listOf(0, 1), timings.order!!.toList())
        assertEquals(listOf(1), timings.varied!!.toList())
        // How clearly the recording was heard goes by what it says as the text has it.
        assertTrue(timings.clarity > 0.8f, "clarity ${timings.clarity}")
        // Kept and read back.
        assertEquals(listOf(1), Timings.decode(timings.encode()).varied!!.toList())
        assertEquals(null, Timings.decode(Passages.timings(listOf(real.verses[1]), real.rows, real.frames).encode()).varied)
    }

    @Test
    fun `a text that shares only a few words with what is said is not found in other words`() {
        val real = fatihah()
        // Three words of the seventh verse among six that are said nowhere in the recording.
        val mostlyOther = real.verses[6].take(3) + ikhlas
        assertEquals(emptyList(), Passages.find(listOf(mostlyOther), real.rows, real.frames).map { it.passage })
        // Too short to be told by its words: two of the fifth verse's four, the other way round.
        assertEquals(emptyList(), Passages.find(listOf(real.verses[4].takeLast(2) + ikhlas.take(2)), real.rows, real.frames).map { it.passage })
    }

    @Test
    fun `a passage that isn't said isn't found`() {
        val real = fatihah()
        val said = Passages.find(listOf(ikhlas, real.verses[1]), real.rows, real.frames)
        assertEquals(listOf(1), said.map { it.passage })
    }

    @Test
    fun `a passage said twice is found twice`() {
        val real = fatihah()
        val later = real.frames.last() + 100
        val said = Passages.find(listOf(real.verses[4]), real.rows + real.rows, real.frames + IntArray(real.frames.size) { real.frames[it] + later })
        assertEquals(2, said.size)
        val apart = said[1].words.first().startMs - said[0].words.first().startMs
        assertTrue(abs(apart - later * SoundColumns.FRAME_MS) < 100, "the second a recording's length after the first: $apart")
    }

    @Test
    fun `a short passage is not taken from inside a longer one that holds it`() {
        val real = fatihah()
        // The third verse's two words are also the last two of the first.
        val said = Passages.find(listOf(real.verses[2], real.verses[0]), real.rows, real.frames)
        assertEquals(listOf(1, 0), said.map { it.passage })
        assertTrue(abs(said[1].words.first().startMs - real.starts[2][0]) < 400, "found at the third verse: ${said[1].words.first().startMs}")
    }

    @Test
    fun `a recording's verses are the passages it says, in the order it first says each`() {
        val real = fatihah()
        // The whole recitation twice over. Given: the fifth verse, one that isn't said, the second, and the second once more under another number.
        val later = real.frames.last() + 100
        val timings = Passages.timings(
            listOf(real.verses[4], ikhlas, real.verses[1], real.verses[1]),
            real.rows + real.rows, real.frames + IntArray(real.frames.size) { real.frames[it] + later },
        )
        // The second verse comes first in the recording, then the fifth; the one not said has no place.
        assertEquals(listOf(2, 0), timings.order?.toList())
        assertEquals(listOf(real.verses[1].size, real.verses[4].size), timings.verses.map { it.size })
        // Each said again in the second half: a passage gone back over, at its first word.
        assertEquals(listOf(0, real.verses[1].size), timings.repeats.map { it.first }.sorted())
        assertTrue(timings.complete && timings.matches)
        // And it comes back from the phone as it went.
        val kept = Timings.decode(timings.encode())
        assertEquals(timings.order?.toList(), kept.order?.toList())
        assertEquals(timings.verses.map { v -> v.map { it.startMs } }, kept.verses.map { v -> v.map { it.startMs } })
        assertEquals(2, kept.repeats.size)
    }

    @Test
    fun `a recording that says none of the passages matches nothing`() {
        val real = fatihah()
        val timings = Passages.timings(listOf(ikhlas), real.rows, real.frames)
        assertEquals(0, timings.verses.size)
        assertEquals(emptyList(), timings.order?.toList())
        assertTrue(!timings.matches)
        assertEquals(emptyList(), Timings.decode(timings.encode()).order?.toList())
    }
}
