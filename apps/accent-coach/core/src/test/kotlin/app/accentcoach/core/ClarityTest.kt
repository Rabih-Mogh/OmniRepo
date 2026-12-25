package app.accentcoach.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClarityTest {

    private val think = Sentence("t", "", "think", listOf(Word("think", listOf("θ", "ɪ", "ŋ", "k"))))
    private val very = Sentence("v", "", "very late", listOf(Word("very", listOf("v", "ɛ", "ɹ", "i")), Word("late", listOf("l", "eɪ", "t"))))

    @Test
    fun aSoundThatIsUnderstoodAllTheSameIsOnlyAMatterOfAccent() {
        assertEquals(Slip.NONE, Clarity.slip("θ", "θ", Verdict.OK))
        // A near miss, the two THs however they come out, and an R however it is made.
        assertEquals(Slip.ACCENT, Clarity.slip("eɪ", "e", Verdict.CLOSE))
        assertEquals(Slip.ACCENT, Clarity.slip("θ", "s", Verdict.WRONG))
        assertEquals(Slip.ACCENT, Clarity.slip("ð", "d", Verdict.WRONG))
        assertEquals(Slip.ACCENT, Clarity.slip("ɹ", "r", Verdict.WRONG))
    }

    @Test
    fun aSoundDroppedAddedOrTurnedIntoAnotherIsUnclear() {
        assertEquals(Slip.CLARITY, Clarity.slip("k", null, Verdict.MISSING))
        assertEquals(Slip.CLARITY, Clarity.slip("v", "w", Verdict.WRONG))
        // A vowel slipped in after a consonant has no native sound it stands for.
        assertEquals(Slip.CLARITY, Clarity.slip(null, "ə", Verdict.WRONG))
    }

    @Test
    fun speechCanBeClearWithoutBeingNative() {
        val said = Assessor.assess(think, listOf("s", "ɪ", "ŋ", "k"))
        assertEquals(100, said.clarity)
        assertTrue(said.score < 100)
        // The tip about the TH is there, marked as one about accent only.
        assertFalse(said.tips.single().clarity)
    }

    @Test
    fun aDroppedSoundCostsClarity() {
        val said = Assessor.assess(think, listOf("θ", "ɪ", "ŋ"))
        assertEquals(75, said.clarity)
        assertTrue(said.tips.single().clarity)
    }

    @Test
    fun whatMadeItUnclearComesBeforeWhatOnlySoundedForeign() {
        // "wery let": a W for the V, and a flat "e" for the glide.
        val said = Assessor.assess(very, listOf("w", "ɛ", "ɹ", "i", "l", "e", "t"))
        assertEquals(listOf(true, false), said.tips.map { it.clarity })
        assertEquals("/v/", said.tips.first().sound)
        assertEquals(85, said.clarity)
    }

    @Test
    fun aSoundIsWeakByClarityOnlyWhenItIsDroppedOrChanged() {
        val tries = List(5) { PhonemeResult("θ", "s", Verdict.WRONG) } + PhonemeResult("θ", null, Verdict.MISSING)
        val practice = Practice().heard(tries)
        // By accent none of the six was native; by clarity only the dropped one counts against it.
        assertEquals(SoundReport("θ", 6, 0, "s"), practice.report(accent = true).single())
        assertEquals(SoundReport("θ", 6, 5, ""), practice.report(accent = false).single())
        assertFalse(practice.report(accent = false).single().weak)
    }

    private fun end(vararg levels: Pair<Float, Int>, quietMs: Int = 900): Int? {
        val pointer = EndPointer(quietMs)
        var step = 0
        for ((level, times) in levels) repeat(times) {
            step++
            if (pointer.heard(level)) return step
        }
        return null
    }

    @Test
    fun aRecordingEndsOnceTheVoiceHasFallenQuiet() {
        // Half a second of quiet, half a second of speech, then quiet: over 900 ms into it, at 50 ms a step.
        assertEquals(38, end(0.01f to 10, 0.3f to 10, 0.01f to 40))
        // A sentence waits longer, so a breath in the middle of it isn't the end.
        assertEquals(null, end(0.01f to 10, 0.3f to 10, 0.01f to 20, 0.3f to 10, quietMs = 1_600))
    }

    @Test
    fun quietBeforeAnythingIsSaidEndsNothing() {
        assertEquals(null, end(0.01f to 100))
    }

    @Test
    fun aNoisyRoomIsToldFromAVoiceByHowMuchLouderTheVoiceIs() {
        assertEquals(38, end(0.06f to 10, 0.5f to 10, 0.07f to 40))
    }

    private val today = LocalDate.of(2026, 12, 25)
    private val word = Word("think", listOf("θ", "ɪ", "ŋ", "k"))
    private val th = Lesson("th", "TH as in think", "θ", "", "", List(6) { word }, List(3) { word to Word("sink", listOf("s", "ɪ", "ŋ", "k")) })
    private val sentences = listOf(
        Sentence("s1", "", "I think.", listOf(word)),
        Sentence("s2", "", "Think thin.", listOf(word, word)),
    )
    private val passage = Sentence("p1", "Passages", "Think it through.", listOf(word))
    private val mine = listOf(MyWord("thorough", emptyList(), false))

    private fun plan(minutes: Int, keep: Session? = null) =
        Sessions.plan(today, listOf(th), sentences, Practice(), mine, minutes, keep = keep, passages = listOf(passage))!!

    @Test
    fun aShortSessionIsAShortDrillAndOneSentence() {
        val short = plan(Sessions.SHORT)
        assertEquals(listOf(Session.DRILL, Session.TALK), short.steps)
        assertTrue(short.shortDrill)
        assertEquals(null, short.word)
    }

    @Test
    fun theUsualSessionIsWhatItWasAndALongOneEndsOnAPassage() {
        val usual = plan(Sessions.USUAL)
        assertEquals(listOf(Session.LISTEN, Session.DRILL), usual.steps.take(2))
        assertEquals(Session.TALK, usual.steps.last())
        assertFalse(usual.shortDrill)
        assertEquals(usual.steps.dropLast(1) + listOf(Session.WORD, "s:p1", Session.TALK), plan(Sessions.LONG).steps)
    }

    @Test
    fun aSessionMadeLongerOrShorterKeepsItsLessonAndWhatWasDone() {
        val usual = plan(Sessions.USUAL).let { it.copy(done = setOf(Session.LISTEN, Session.DRILL)) }
        val short = plan(Sessions.SHORT, keep = usual)
        assertEquals("th", short.lesson)
        // The listening round isn't part of a short session, so only the drill is still ticked.
        assertEquals(setOf(Session.DRILL), short.done)
        assertEquals(Sessions.SHORT, short.minutes)
    }
}
