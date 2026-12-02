package app.recitation.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** On real recitations as the model heard them, looked for in the whole Quran. */
class VerseFinderTest {
    private class Said(val surah: Int, val verse: Int, val heard: String)

    private val said: List<Said> = javaClass.getResourceAsStream("/follow.txt")!!.bufferedReader().readText().trim().split("\n\n").map { block ->
        val lines = block.split('\n')
        fun of(key: Char) = lines.first { it.startsWith("$key ") }.drop(2)
        val at = of('C').substringAfter(' ')
        Said(at.substringBefore(':').toInt(), at.substringAfter(':').toInt(), of('H'))
    }

    // The reference that comes with the app: every word of the Quran as it sounds.
    private val finder: VerseFinder by lazy {
        val all = File("../app/src/main/assets/tajweed_reference.bin").inputStream().use { TajweedReference.surahs(it, (1..114).toSet()) }
        VerseFinder(all)
    }

    @Test
    fun `it knows every verse of the Quran`() {
        assertEquals(6236, finder.verses)
    }

    @Test
    fun `a verse recited is found among all the verses of the Quran`() {
        var found = 0
        val missed = ArrayList<String>()
        for (verse in said) {
            val at = finder.find(verse.heard)
            if (at == VerseFinder.Found(verse.surah, verse.verse)) found++ else missed += "${verse.surah}:${verse.verse} -> $at"
        }
        // All but the odd one: a verse that stands elsewhere too, word for word, is found where it first stands.
        assertTrue(found >= said.size - 2, "found $found of ${said.size}; not: $missed")
    }

    @Test
    fun `a verse is found from its first words, and after the basmala`() {
        val mulk2 = said.first { it.surah == 67 && it.verse == 2 }
        assertEquals(VerseFinder.Found(67, 2), finder.find(mulk2.heard.take(mulk2.heard.length / 2)))
        // The basmala is the first verse of Al-Fatihah; said before a verse of another surah it is not where the reader is.
        val basmala = said.first { it.surah == 1 && it.verse == 1 }
        val naba1 = said.first { it.surah == 78 && it.verse == 1 }
        assertEquals(VerseFinder.Found(78, 1), finder.find(basmala.heard + naba1.heard))
        assertEquals(VerseFinder.Found(1, 1), finder.find(basmala.heard))
    }

    @Test
    fun `what sounds like no verse is not taken for one`() {
        assertNull(finder.find("بَتَثَجَحَخَدَذَرَزَسَشَصَضَطَظَعَغَفَقَكَلَمَنَهَوَيَ"))
        assertNull(finder.find("قُل"))
    }
}
