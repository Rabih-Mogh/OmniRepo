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
    fun `where a passage is said again is kept, for a player that plays each once`() {
        val real = fatihah()
        val width = SoundColumns.WIDTH
        val ms = SoundColumns.FRAME_MS
        // The whole recitation three times over; looked for: its fifth verse and its second.
        val later = real.frames.last() + 100
        val thrice = Passages.timings(
            listOf(real.verses[4], real.verses[1]),
            real.rows + real.rows + real.rows,
            real.frames + IntArray(real.frames.size) { real.frames[it] + later } + IntArray(real.frames.size) { real.frames[it] + 2 * later },
        )
        // Each is said three times, with the other between: four sayings again, each jumped by itself, and none in the first time through.
        assertEquals(4, thrice.skips.size)
        assertTrue(thrice.skips.all { it.first >= later * ms - 200 }, "none before the second time through: ${thrice.skips}")
        for ((n, verse) in listOf(1, 4, 1, 4).withIndex()) {
            val begins = real.starts[verse][0] + (1 + n / 2) * later * ms
            assertTrue(abs(thrice.skips[n].first - begins) < 700, "the jump over saying ${n + 1} begins at ${thrice.skips[n].first}, the verse at $begins")
            assertTrue(thrice.skips[n].last - thrice.skips[n].first in 1_500..12_000, "as long as a verse: ${thrice.skips[n]}")
        }
        // Said again right after itself, twice: the fifth verse's own rows put after the recitation's end, a second apart.
        val once = Passages.find(listOf(real.verses[4]), real.rows, real.frames).single()
        val its = real.rows.copyOfRange(once.from * width, once.until * width)
        val at = real.frames.copyOfRange(once.from, once.until)
        fun after(start: Int) = IntArray(at.size) { start + at[it] - at[0] }
        val second = real.frames.last() + 50
        val third = second + (at.last() - at[0]) + 50
        val timings = Passages.timings(listOf(real.verses[4]), real.rows + its + its, real.frames + after(second) + after(third))
        assertEquals(2, timings.repeats.size)
        // The second saying comes long after the first (two verses lie between): jumped from where it begins. The third follows it at once: one stretch with it.
        assertEquals(1, timings.skips.size)
        val jump = timings.skips.single()
        assertTrue(abs(jump.first - second * ms) < 400, "from where the second begins: ${jump.first} for ${second * ms}")
        assertTrue(abs(jump.last - (third + at.last() - at[0]) * ms) < 600, "to where the third ends: ${jump.last}")
        // What lies between the first saying and the second is not jumped: it is something else.
        assertTrue(jump.first > real.starts[6][0])
        // Kept and read back; and a recording that says nothing twice has nothing to jump.
        assertEquals(timings.skips, Timings.decode(timings.encode()).skips)
        assertEquals(emptyList(), Passages.timings(listOf(real.verses[4], real.verses[1]), real.rows, real.frames).skips)
    }

    @Test
    fun `placing a surah's words says how many of its hamzas were heard as hamzas`() {
        val real = fatihah()
        var due = -1
        var heard = -1
        val timings = Recital(1, real.verses).place(real.rows, real.frames) { d, h -> due = d; heard = h }
        assertTrue(timings != null)
        // Al-Fatihah has three (إِيَّاكَ twice, أَنْعَمْتَ), and a reciter of Hafs says all three. The hamza of the opening «أَعُوذُ» is not one of the surah's.
        assertEquals(3, due)
        assertEquals(3, heard)
        // Asked for nothing, it says nothing, and places the words the same.
        assertEquals(timings!!.verses.size, Recital(1, real.verses).place(real.rows, real.frames)!!.verses.size)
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
