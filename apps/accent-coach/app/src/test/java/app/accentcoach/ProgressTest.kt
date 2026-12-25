package app.accentcoach

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.accentcoach.core.Lesson
import app.accentcoach.core.PhonemeResult
import app.accentcoach.core.Sentence
import app.accentcoach.core.Session
import app.accentcoach.core.Sessions
import app.accentcoach.core.SoundReport
import app.accentcoach.core.Streak
import app.accentcoach.core.Verdict
import app.accentcoach.core.Word
import app.accentcoach.data.Progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ProgressTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File get() = File(folder.root, "progress.json")
    private var today = LocalDate.of(2026, 11, 25)
    private fun progress() = Progress(file) { today }

    @Test
    fun whatWasPractisedIsStillThereTheNextTimeTheAppOpens() {
        val first = progress()
        repeat(Streak.GOAL) { first.recorded() }
        first.drilled("th", 7)

        val reopened = progress()
        assertEquals(Streak.GOAL, reopened.streak.today)
        assertEquals(1, reopened.streak.days)
        assertEquals(7, reopened.practice.drills["th"])
    }

    @Test
    fun theStreakGrowsByADayAndEndsWhenOneIsMissed() {
        val progress = progress()
        repeat(Streak.GOAL) { progress.recorded() }
        today = today.plusDays(1)
        assertEquals(1, progress.streak.days)
        assertFalse(progress.streak.todayDone)
        repeat(Streak.GOAL) { progress.recorded() }
        assertEquals(2, progress.streak.days)

        // One missed day is the week's day off; a second in a row ends the run.
        today = today.plusDays(2)
        assertEquals(2, progress.streak.days)
        today = today.plusDays(1)
        assertEquals(0, progress.streak.days)
        assertEquals(2, progress.streak.best)
    }

    @Test
    fun howEachSoundCameOutAndTheDaysSessionAreKeptToo() {
        val think = Word("think", listOf("θ", "ɪ", "ŋ", "k"))
        val th = Lesson("th", "TH as in think", "θ", "", "", listOf(think), listOf(think to Word("sink", listOf("s", "ɪ", "ŋ", "k"))))
        val sentence = Sentence("s1", "TH", "I think.", listOf(Word("I", listOf("aɪ")), think))
        val first = progress()
        first.recorded(List(4) { PhonemeResult("θ", "s", Verdict.WRONG) } + PhonemeResult("θ", null, Verdict.MISSING) + PhonemeResult("θ", "θ", Verdict.OK))
        val planned = first.session(listOf(th), listOf(sentence), emptyList())!!
        assertEquals(listOf(Session.LISTEN, Session.DRILL, "s:s1", Session.TALK), planned.steps)
        assertEquals(Session.Why.WEAK, planned.why)
        first.listened("th", 7)
        first.did("s:s1")
        first.did("s:another")

        val reopened = progress()
        assertEquals(SoundReport("θ", 6, 1, "s"), reopened.practice.report().single())
        assertEquals(7, reopened.practice.listens["th"])
        // The session planned earlier today is the one carried on with, with what was done of it.
        val session = reopened.session(listOf(th), listOf(sentence), emptyList())!!
        assertEquals(setOf(Session.LISTEN, "s:s1"), session.done)
        assertFalse(session.finished)

        // The next day has a session of its own.
        today = today.plusDays(1)
        assertTrue(reopened.session(listOf(th), listOf(sentence), emptyList())!!.done.isEmpty())
    }

    @Test
    fun howClearEachDayWasIsKeptAndTheSessionCanChangeLength() {
        val think = Word("think", listOf("θ", "ɪ", "ŋ", "k"))
        val th = Lesson("th", "TH as in think", "θ", "", "", listOf(think), listOf(think to Word("sink", listOf("s", "ɪ", "ŋ", "k"))))
        val sentence = Sentence("s1", "TH", "I think.", listOf(Word("I", listOf("aɪ")), think))
        val first = progress()
        first.scored(clarity = 80, native = 60)
        first.scored(clarity = 100, native = 70)
        first.session(listOf(th), listOf(sentence), emptyList())
        first.did(Session.DRILL)

        val reopened = progress()
        assertEquals(90, reopened.weekly.last()?.averageClarity)
        assertEquals(65, reopened.weekly.last()?.averageNative)
        // Made short, today's session keeps its lesson and its ticked drill, and drops the listening round.
        val short = reopened.session(listOf(th), listOf(sentence), emptyList(), minutes = Sessions.SHORT)!!
        assertEquals(listOf(Session.DRILL, Session.TALK), short.steps)
        assertEquals(setOf(Session.DRILL), short.done)
        assertEquals(Sessions.SHORT, progress().practice.session?.minutes)
    }

    @Test
    fun aFileFromBeforeTheSessionsIsStillRead() {
        file.writeText("""{"days":{"$today":5},"drills":{"th":8}}""")
        val progress = progress()
        assertEquals(1, progress.streak.days)
        assertEquals(8, progress.practice.drills["th"])
        assertTrue(progress.practice.sounds.isEmpty())
    }

    @Test
    fun aFileThatCannotBeReadIsSetAsideAndCountingStartsAfresh() {
        file.writeText("not json")
        val progress = progress()
        assertEquals(0, progress.streak.today)
        assertTrue(File(file.path + ".unread").exists())
        progress.recorded()
        assertEquals(1, progress().streak.today)
    }
}
