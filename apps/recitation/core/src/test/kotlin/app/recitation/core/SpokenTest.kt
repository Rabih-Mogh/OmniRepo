package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** Which letter of a word is being said, by how far through its sounds the reciter is. */
class SpokenTest {
    private fun letter(word: String, part: Float) = Spoken.letter(word, part)?.let { word.substring(it.first, it.last + 1) }

    @Test
    fun `the letter being said is found with the signs on it`() {
        // «بِسْمِ»: a ب with its kasra, a س with its sukun, a م with its kasra.
        assertEquals("بِ", letter("بِسْمِ", 0f))
        assertEquals("سْ", letter("بِسْمِ", 0.5f))
        assertEquals("مِ", letter("بِسْمِ", 0.9f))
        assertEquals("مِ", letter("بِسْمِ", 1f))
        // A long vowel takes twice the time of the sounds beside it: half way through «قَالَ» it is still the alif.
        assertEquals("قَ", letter("قَالَ", 0.1f))
        assertEquals("ا", letter("قَالَ", 0.5f))
        assertEquals("لَ", letter("قَالَ", 0.95f))
        // A word with no sounds has no letter being said.
        assertEquals(null, Spoken.letter("", 0.5f))
    }
}
