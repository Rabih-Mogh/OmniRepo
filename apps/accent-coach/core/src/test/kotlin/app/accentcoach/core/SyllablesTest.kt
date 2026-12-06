package app.accentcoach.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyllablesTest {

    private fun syllables(vararg p: String) = Syllables.split(p.toList()).map { it.joinToString("") }

    private val undisablable = Word("undisablable", listOf("ʌ", "n", "d", "ɪ", "s", "æ", "b", "ə", "l", "ə", "b", "ə", "l"), 5)

    @Test
    fun aConsonantBetweenVowelsStartsTheSecondSyllable() {
        assertEquals(listOf("ɐ", "baʊt"), syllables("ɐ", "b", "aʊ", "t"))
        assertEquals(listOf("wɔː", "ɾəɹ"), syllables("w", "ɔː", "ɾ", "ə", "ɹ"))
    }

    @Test
    fun consonantsGoToTheNextSyllableAsFarAsTheyCanStartOne() {
        assertEquals(listOf("ɛk", "stɹə"), syllables("ɛ", "k", "s", "t", "ɹ", "ə"))
        assertEquals(listOf("ʌn", "dɪ", "sæ", "bə", "lə", "bəl"), Syllables.split(undisablable.phonemes).map { it.joinToString("") })
        // NG never starts a syllable.
        assertEquals(listOf("sɪŋ", "ɪŋ"), syllables("s", "ɪ", "ŋ", "ɪ", "ŋ"))
    }

    @Test
    fun aWordOfOneSyllableIsOnePiece() {
        assertEquals(listOf("stɹiːt"), syllables("s", "t", "ɹ", "iː", "t"))
        assertEquals(1, Syllables.count(listOf("s", "t", "ɹ", "iː", "t")))
    }

    @Test
    fun theStressedSyllableIsMarkedInALongerWord() {
        assertEquals("ʌn·dɪ·ˈsæ·bə·lə·bəl", Stress.marked(undisablable))
        assertEquals("kæt", Stress.marked(Word("cat", listOf("k", "æ", "t"), 1)))
        // Without a known stress the sounds are left as they are.
        assertEquals("ɐbaʊt", Stress.marked(Word("about", listOf("ɐ", "b", "aʊ", "t"))))
    }

    @Test
    fun aLongWordIsBuiltUpFromItsLastSyllable() {
        val words = listOf(undisablable)
        assertEquals(listOf(10, 8, 6, 4, 2, 0), BuildUp.steps(words))
        assertTrue(BuildUp.worthIt(words))
        assertEquals(listOf("b", "ə", "l"), BuildUp.piece(words, 10).phonemes)
        assertEquals("ləbəl", BuildUp.piece(words, 8).text)
        assertFalse(BuildUp.worthIt(listOf(Word("about", listOf("ɐ", "b", "aʊ", "t")))))
    }

    @Test
    fun aPhraseIsBuiltUpWordByWord() {
        val phrase = listOf(Word("rural", listOf("ɹ", "ʊ", "ɹ", "ɹ", "ə", "l")), Word("juror", listOf("dʒ", "j", "ʊ", "ɹ", "ɹ", "ə", "ɹ")))
        // A syllable never runs over from one word into the next.
        assertEquals(listOf(10, 6, 3, 0), BuildUp.steps(phrase))
    }

    @Test
    fun aPieceIsCutHalfWayBetweenItsFirstSoundAndTheOneBefore() {
        val times = listOf(100, 180, 260, null, 400, 500)
        assertEquals(0, BuildUp.cutMs(times, 0))
        assertEquals(220, BuildUp.cutMs(times, 2))
        // A sound that wasn't heard takes the time of the next one that was.
        assertEquals(330, BuildUp.cutMs(times, 3))
    }
}
