package app.accentcoach.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StressTest {

    private val about = Sentence("a", "", "about", listOf(Word("about", listOf("ɐ", "b", "aʊ", "t"), 2)))
    private val said = listOf(HeardPhoneme("ɐ", 100), HeardPhoneme("b", 200), HeardPhoneme("aʊ", 300), HeardPhoneme("t", 450))

    /** Loudness over [ms], quiet but for each of [loud]: from, to (ms) and how loud. */
    private fun loudness(ms: Int, vararg loud: Triple<Int, Int, Float>) = Loudness(
        FloatArray(ms / 10) { f -> loud.firstOrNull { f * 10 in it.first until it.second }?.third ?: -70f },
    )

    private fun note(loud: Loudness) = Stress.note(Assessor.assessTimed(about, said).words.single(), loud)

    @Test
    fun theSyllableSaidLouderAndLongerIsTheStressedOne() {
        val note = assertNotNull(note(loudness(600, Triple(80, 130, -30f), Triple(220, 430, -20f))))
        assertEquals(listOf("ɐ", "baʊt"), note.syllables)
        assertEquals(1, note.expected)
        assertEquals(1, note.heard)
        assertFalse(note.wrong)
        assertEquals(listOf(50, 210), note.beats.map { it.lengthMs })
    }

    @Test
    fun leaningOnAnotherSyllableIsTheWrongStress() {
        val note = assertNotNull(note(loudness(600, Triple(40, 190, -15f), Triple(280, 330, -28f))))
        assertEquals(0, note.heard)
        assertTrue(note.wrong)
    }

    @Test
    fun syllablesTooAlikeToCallAreLeftUnsaid() {
        val note = assertNotNull(note(loudness(600, Triple(60, 150, -20f), Triple(260, 350, -21f))))
        assertNull(note.heard)
        assertFalse(note.wrong)
    }

    @Test
    fun aWordOfOneSyllableOrWithNoKnownStressIsNotWeighed() {
        val loud = loudness(600, Triple(0, 600, -20f))
        val cat = Sentence("c", "", "cat", listOf(Word("cat", listOf("k", "æ", "t"), 1)))
        assertNull(Stress.note(Assessor.assessTimed(cat, listOf(HeardPhoneme("k", 0), HeardPhoneme("æ", 80), HeardPhoneme("t", 160))).words.single(), loud))
        val unmarked = Sentence("a", "", "about", listOf(Word("about", listOf("ɐ", "b", "aʊ", "t"))))
        assertNull(Stress.note(Assessor.assessTimed(unmarked, said).words.single(), loud))
        // Nor one whose stressed vowel wasn't heard at all.
        assertNull(Stress.note(Assessor.assessTimed(about, listOf(HeardPhoneme("ɐ", 100), HeardPhoneme("b", 200), HeardPhoneme("t", 450))).words.single(), loud))
    }

    private val line = Sentence(
        "s", "", "I think, there are three of them.",
        listOf(
            Word("I", listOf("aɪ")), Word("think,", listOf("θ", "ɪ", "ŋ", "k")), Word("there", listOf("ð", "ɛ", "ɹ")),
            Word("are", listOf("ɑː", "ɹ")), Word("three", listOf("θ", "ɹ", "iː")), Word("of", listOf("ʌ", "v")), Word("them.", listOf("ð", "ɛ", "m")),
        ),
    )

    /** The line's native sounds 80 ms apart, in three runs starting at [starts]: "I think,", "there are three", "of them." */
    private fun spoken(vararg starts: Int): List<HeardPhoneme> {
        val runs = listOf(line.words.take(2), line.words.subList(2, 5), line.words.drop(5))
        return runs.flatMapIndexed { r, words -> words.flatMap { it.phonemes }.mapIndexed { i, p -> HeardPhoneme(p, starts[r] + i * 80) } }
    }

    @Test
    fun aStopInMidPhraseIsAPauseAndOneAtACommaIsNot() {
        val assessment = Assessor.assessTimed(line, spoken(0, 800, 1940))
        val loud = loudness(2340, Triple(0, 400, -20f), Triple(800, 1440, -20f), Triple(1940, 2340, -20f))
        val flow = assertNotNull(Fluency.of(assessment, loud))
        assertEquals(7, flow.syllables)
        assertEquals(listOf(Pause(1440, 500, "three")), flow.pauses)
        // Neither stop counts as time spent speaking.
        assertEquals(1440, flow.speakingMs)
        assertEquals(Pace.NATURAL, flow.pace)
    }

    @Test
    fun wordsSaidOneByOneAreSlow() {
        val assessment = Assessor.assessTimed(line, spoken(0, 1000, 2400).map { it.copy(timeMs = it.timeMs * 2) })
        val flow = assertNotNull(Fluency.of(assessment, loudness(6400, Triple(0, 6400, -20f))))
        assertEquals(Pace.SLOW, flow.pace)
        assertTrue(flow.pauses.isEmpty())
    }

    @Test
    fun aWordOrTwoIsTooLittleToTellAPaceBy() {
        assertNull(Fluency.of(Assessor.assessTimed(about, said), loudness(600, Triple(0, 600, -20f))))
    }

    @Test
    fun loudnessIsMeasuredEveryHundredthOfASecond() {
        // Half a second of silence, then half a second of a steady tone.
        val audio = FloatArray(16_000) { if (it < 8_000) 0f else if (it % 2 == 0) 0.5f else -0.5f }
        val loud = Loudness.of(audio)
        assertEquals(100, loud.db.size)
        assertTrue(loud.at(250) < -80f)
        assertEquals(-6f, loud.at(750), 0.1f)
        assertEquals(-6f, loud.peak, 0.1f)
    }

    @Test
    fun aLongRecordingIsCutWhereItIsQuietest() {
        // Twenty seconds of sound with a tenth of a second of silence at ten seconds.
        val audio = FloatArray(20 * 16_000) { if (it in 160_000 until 161_600) 0f else 0.3f }
        assertEquals(listOf(160_800), Pieces.cuts(audio))
        assertTrue(Pieces.cuts(FloatArray(12 * 16_000)).isEmpty())
    }
}
