package app.accentcoach.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScoringTest {

    private val vocab = listOf("<pad>", "s", "θ", "ɪ")
    private val thin = Sentence("t", "", "thin", listOf(Word("thin", listOf("θ", "ɪ"))))

    /** A frame's scores: [scores] by symbol, everything else far below. */
    private fun frame(vararg scores: Pair<String, Float>) = FloatArray(vocab.size) { v -> scores.toMap()[vocab[v]] ?: -20f }

    private fun decode(vararg frames: FloatArray) = CtcDecoder(vocab).decode(frames.flatMap { it.toList() }.toFloatArray(), frames.size)

    @Test
    fun aSoundHeardClearlyCarriesNoDoubt() {
        val heard = decode(frame("s" to 10f), frame("<pad>" to 10f), frame("ɪ" to 10f))
        assertEquals(listOf("s", "ɪ"), heard.map { it.symbol })
        assertEquals(listOf(0, 40), heard.map { it.timeMs })
        assertTrue(heard[0].sure > 0.99f)
        assertNull(heard[0].doubt)
    }

    @Test
    fun aSoundNearlyAsLikelyIsKeptAsADoubt() {
        // "s" wins, but "θ" was not far behind.
        val heard = decode(frame("s" to 2f, "θ" to 1.5f), frame("ɪ" to 10f))
        assertEquals("s", heard[0].symbol)
        assertEquals("θ", heard[0].doubt)
        assertTrue(heard[0].sure in 0.55f..0.7f)
    }

    @Test
    fun theStrongestDoubtOfASoundThatCarriesOnIsTheOneKept() {
        val heard = decode(frame("s" to 10f), frame("s" to 2f, "θ" to 1.5f), frame("s" to 10f))
        assertEquals(1, heard.size)
        assertEquals("θ", heard[0].doubt)
    }

    @Test
    fun anotherSoundWrittenInDoubtWithTheNativeOneIsOnlyClose() {
        val sure = Assessor.assessTimed(thin, listOf(HeardPhoneme("s", 0), HeardPhoneme("ɪ", 80)))
        assertEquals(Verdict.WRONG, sure.words[0].phonemes[0].verdict)
        assertFalse(sure.words[0].phonemes[0].unsure)

        val unsure = Assessor.assessTimed(thin, listOf(HeardPhoneme("s", 0, 0.6f, "θ", 0.38f), HeardPhoneme("ɪ", 80)))
        val first = unsure.words[0].phonemes[0]
        assertEquals(Verdict.CLOSE, first.verdict)
        assertTrue(first.unsure)
        assertEquals("s", first.heard)
        assertTrue(unsure.score > sure.score)
    }

    @Test
    fun aDoubtWithSomeOtherSoundChangesNothing() {
        val result = Assessor.assessTimed(thin, listOf(HeardPhoneme("s", 0, 0.6f, "ɪ", 0.38f), HeardPhoneme("ɪ", 80)))
        assertEquals(Verdict.WRONG, result.words[0].phonemes[0].verdict)
    }

    @Test
    fun eachSoundKeepsTheTimeItWasHeardAt() {
        val result = Assessor.assessTimed(thin, listOf(HeardPhoneme("θ", 120), HeardPhoneme("ɪ", 200)))
        assertEquals(listOf(120, 200), result.words[0].phonemes.map { it.timeMs })
        // Sounds given without times have none.
        assertEquals(listOf(null, null), Assessor.assess(thin, listOf("θ", "ɪ")).words[0].phonemes.map { it.timeMs })
    }

    @Test
    fun theTsOfEnglishIsATAndAnS() {
        val its = Sentence("i", "", "its", listOf(Word("its", listOf("ɪ", "t", "s"))))
        assertEquals(100, Assessor.assess(its, listOf("ɪ", "ts")).score)
    }

    @Test
    fun aResultIsWrittenOutInFull() {
        val heard = listOf(HeardPhoneme("s", 0, 0.6f, "θ", 0.38f), HeardPhoneme("ɪ", 80))
        val text = Report.text("1.90", "sentence", Assessor.assessTimed(thin, heard), heard, emptyList(), null)
        assertTrue(text.startsWith("Accent Coach 1.90 result (sentence)"))
        assertTrue("s@0(0.60|θ 0.38)" in text, text)
        assertTrue("thin: θ>s:close? ɪ>ɪ:ok" in text, text)
    }
}
