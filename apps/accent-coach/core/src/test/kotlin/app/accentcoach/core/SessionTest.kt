package app.accentcoach.core

import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionTest {

    private val today = LocalDate.of(2026, 12, 6)
    private val think = Word("think", listOf("θ", "ɪ", "ŋ", "k"))
    private val sink = Word("sink", listOf("s", "ɪ", "ŋ", "k"))
    private val th = Lesson("th", "TH as in think", "θ", "", "", listOf(think), listOf(think to sink, Word("thin", listOf("θ", "ɪ", "n")) to Word("tin", listOf("t", "ɪ", "n"))))
    private val r = Lesson("r", "American R", "ɹ", "", "", listOf(Word("red", listOf("ɹ", "ɛ", "d"))), emptyList())
    private val lessons = listOf(th, r)
    private val sentences = listOf(
        Sentence("s1", "", "I think.", listOf(Word("I", listOf("aɪ")), think)),
        Sentence("s2", "", "Red.", listOf(Word("Red.", listOf("ɹ", "ɛ", "d")))),
        Sentence("s3", "", "Think thin.", listOf(think, Word("thin.", listOf("θ", "ɪ", "n")))),
    )

    private fun tries(sound: String, vararg heard: String?) = heard.map { PhonemeResult(sound, it, if (it == sound) Verdict.OK else if (it == null) Verdict.MISSING else Verdict.WRONG) }

    @Test
    fun aSoundIsReportedOnceItHasComeUpOftenEnough() {
        var practice = Practice().heard(tries("θ", "θ", "s", "s", null))
        assertTrue(practice.report().isEmpty())
        practice = practice.heard(tries("θ", "θ", "s"))
        val report = practice.report().single()
        assertEquals(SoundReport("θ", 6, 2, "s"), report)
        assertTrue(report.weak)
    }

    @Test
    fun theSoundsGoingWorstComeFirstAndOnlyTheLastTriesCount() {
        var practice = Practice().heard(tries("ɹ", "ɹ", "ɹ", "ɹ", "ɹ", "r")).heard(tries("θ", "s", "s", "s", "s", "θ"))
        assertEquals(listOf("θ", "ɹ"), practice.report().map { it.sound })
        assertFalse(practice.report().last().weak)
        // Thirty native ones later the bad start is forgotten.
        repeat(Practice.KEEP) { practice = practice.heard(tries("θ", "θ")) }
        assertEquals(SoundReport("θ", Practice.KEEP, Practice.KEEP, null), practice.report().first { it.sound == "θ" })
    }

    @Test
    fun aSoundLeftOutMostOftenSaysSo() {
        assertEquals("", Practice().heard(tries("h", null, null, null, "x", "h")).report().single().slip)
    }

    @Test
    fun theSessionIsOnTheSoundGoingWorst() {
        val practice = Practice().heard(tries("ɹ", "r", "r", "r", "ɹ", "ɹ")).heard(tries("θ", "θ", "θ", "θ", "θ", "s"))
        val session = assertNotNull(Sessions.plan(today, lessons, sentences, practice, emptyList()))
        assertEquals("r", session.lesson)
        assertEquals(Session.Why.WEAK, session.why)
        // No pairs to tell apart by ear, and one sentence with an R.
        assertEquals(listOf(Session.DRILL, "s:s2", Session.TALK), session.steps)
    }

    @Test
    fun withNothingGoingBadlyItIsTheNextLessonNotLearned() {
        val session = assertNotNull(Sessions.plan(today, lessons, sentences, Practice(), emptyList()))
        assertEquals("th", session.lesson)
        assertEquals(Session.Why.NEXT, session.why)
        assertEquals(listOf(Session.LISTEN, Session.DRILL), session.steps.take(2))
        // Both sentences with a TH, in an order that changes from day to day; the one without isn't asked for.
        assertEquals(setOf("s:s1", "s:s3"), session.steps.drop(2).dropLast(1).toSet())
        assertEquals(session.steps.drop(2).dropLast(1).reversed(), Sessions.plan(today.plusDays(1), lessons, sentences, Practice(), emptyList())?.steps?.drop(2)?.dropLast(1))
        // Every session ends on talking without a script.
        assertEquals(Session.TALK, session.steps.last())
        assertNull(session.word)
    }

    @Test
    fun theLessonOfTheSessionBeforeIsNotTakenAgainWhileThereIsAnother() {
        val before = Practice(session = Session(today.minusDays(1), "th", Session.Why.NEXT, listOf(Session.DRILL)))
        assertEquals("r", Sessions.plan(today, lessons, sentences, before, emptyList())?.lesson)
        // Once every lesson is learned they come round in turn.
        val learned = before.drilled("th", 3).drilled("r", 1)
        val session = assertNotNull(Sessions.plan(today, lessons, sentences, learned, emptyList()))
        assertEquals("r", session.lesson)
        assertEquals(Session.Why.AGAIN, session.why)
    }

    @Test
    fun theSessionEndsOnTheLearnersWordThatHasGoneWorst() {
        val words = listOf(MyWord("squirrel", emptyList(), false, 62), MyWord("rural", emptyList(), false, 40), MyWord("thorough", emptyList(), false))
        val session = assertNotNull(Sessions.plan(today, lessons, sentences, Practice(), words, minutes = Sessions.LONG))
        assertTrue(Session.WORD in session.steps)
        // The usual session has no word of its own in it.
        assertNull(Sessions.plan(today, lessons, sentences, Practice(), words)?.word)
        // One never tried comes before any that has been.
        assertEquals("thorough", session.word)
    }

    @Test
    fun aSessionIsFinishedOnceEachOfItsStepsIsDone() {
        var practice = Practice(session = Session(today, "th", Session.Why.NEXT, listOf(Session.LISTEN, Session.DRILL)))
        practice = practice.did(Session.LISTEN).did("s:other")
        assertEquals(setOf(Session.LISTEN), practice.session?.done)
        assertFalse(practice.session!!.finished)
        assertTrue(practice.did(Session.DRILL).session!!.finished)
    }

    @Test
    fun aListeningRoundPlaysEachWordOfEachPair() {
        val round = Listening.round(th, Random(1))
        assertEquals(Listening.QUESTIONS, round.size)
        assertEquals(setOf("think", "sink", "thin", "tin"), round.map { it.said.text }.toSet())
        assertTrue(round.all { it.said in it.options })
        assertTrue(Listening.round(r).isEmpty())
    }

    @Test
    fun aListeningRoundIsPassedWithAtMostOneWrong() {
        val round = Listening.round(th, Random(1))
        var run = ListenRun(th, round)
        // Every answer right but the first.
        round.forEachIndexed { i, q -> run = run.copy(at = i + 1, answers = run.answers + (i to if (i == 0) q.options.first { it != q.said } else q.said)) }
        assertTrue(run.finished)
        assertEquals(7, run.right)
        assertTrue(Listening.passed(run.right, round.size))
        assertFalse(Listening.passed(6, round.size))
        assertEquals(8, Practice().listened("th", 6).listened("th", 8).listened("th", 7).listens["th"])
    }
}
