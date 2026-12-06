package app.recitation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Awaited
import app.recitation.core.Correction
import app.recitation.core.Drill
import app.recitation.core.Fault
import app.recitation.core.Listened
import app.recitation.core.Topic
import app.recitation.core.WordRecited
import app.recitation.data.Due
import app.recitation.data.Mistakes
import app.recitation.data.Pass
import app.recitation.data.Recited
import app.recitation.data.Stats
import app.recitation.data.Summary
import app.recitation.data.Tally
import app.recitation.prepare.Reminder
import app.recitation.ui.DailyContent
import app.recitation.ui.PracticeTab
import app.recitation.ui.RecitationTheme
import app.recitation.ui.RecordingStats
import app.recitation.ui.SavedStats
import app.recitation.ui.StatsTab
import app.recitation.ui.StreakCard
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The daily habit of reciting: a verse recited counts the day, there is a target of
 * verses and a reminder of it, and what was put right or learned comes back to be done
 * again, further off each time.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DailyTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 11, 30)
    private var day = monday

    private fun word(index: Int, vararg faults: Correction) = WordRecited(
        index, false, faults.toList(), emptyList(),
        listened = listOf(Awaited(0, 4, Listened.GHUNNAH, index, 4, symbol = 'ن')),
    )
    private val ghunnah = Correction(Fault.GHUNNAH_SHORT, clear = false, wanted = "ن")
    private val missed = listOf(word(0), word(1, ghunnah))
    private val sound = listOf(word(0), word(1))
    private val drill = Drill(78, 2, Topic.GHUNNAH)

    private fun mistakes() = Mistakes(File(folder.root, "mistakes.json")) { day }

    @Test
    fun aVerseRecitedCountsTheDayAsAMinuteOfListeningDoes() {
        val file = File(folder.root, "stats.json")
        val stats = Stats(file) { day }
        // Saturday: listened to. Sunday: two verses recited, one of them sound. Monday: nothing yet.
        day = monday.minusDays(2)
        stats.listened(1, 0..6, 90_000)
        day = monday.minusDays(1)
        stats.recited(sound = true)
        stats.recited(sound = false)
        day = monday
        var summary = stats.listening.value.summary(monday, target = 3)
        assertEquals(2, summary.streak)
        assertFalse(summary.todayDone)
        assertTrue(summary.counted(4) && summary.counted(5) && !summary.counted(6))
        assertEquals(2, summary.recited[5].verses)
        assertEquals(1, summary.recited[5].sound)
        // Two verses are short of a target of three; three meet it.
        assertFalse(summary.met(5))
        stats.recited(sound = true)
        summary = stats.listening.value.summary(monday, target = 1)
        assertEquals(3, summary.streak)
        assertTrue(summary.todayDone && summary.met(6))
        assertEquals(3, summary.recitedWeek.verses)
        assertEquals(2, summary.recitedAll.sound)
        // And it is still there the next time the app is opened.
        val again = Stats(file) { day }.listening.value.summary(monday)
        assertEquals(3, again.streak)
        assertEquals(1, again.recitedToday.verses)
    }

    @Test
    fun aVersePutRightComesBackAfterADayThenThreeAWeekAndThreeWeeksAndIsLetGoOnceSoundEachTime() {
        val mistakes = mistakes()
        mistakes.note(78, 2, missed)
        mistakes.note(78, 2, sound)
        var tally = mistakes.tally.value
        // Put right: off the list to go over, and due tomorrow, not today.
        assertTrue(tally.open.isEmpty())
        assertEquals(listOf(drill), tally.later.map { it.drill })
        assertTrue(tally.due(day).isEmpty())
        assertEquals(monday.plusDays(1), tally.next(day))
        // Recited again the same day: that doesn't count as its coming back.
        mistakes.note(78, 2, sound)
        assertEquals(monday.plusDays(1), mistakes.tally.value.later.single().on)
        // Each time it is sound on or after its day it comes back further off: after 3, 7 and 21 days.
        for ((step, gap) in listOf(1 to 3L, 2 to 7L, 3 to 21L)) {
            day = mistakes.tally.value.later.single().on
            assertEquals(listOf(drill), mistakes.tally.value.due(day))
            assertEquals(listOf(drill), mistakes.tally.value.toGoOver(day))
            mistakes.note(78, 2, sound)
            tally = mistakes.tally.value
            assertEquals(step, tally.later.single().step)
            assertEquals(day.plusDays(gap), tally.later.single().on)
        }
        // Sound at the last: it is let go.
        day = tally.later.single().on.plusDays(2)
        mistakes.note(78, 2, sound)
        assertTrue(mistakes.tally.value.later.isEmpty() && mistakes.tally.value.open.isEmpty())
        // What was corrected is still counted once.
        assertEquals(1, mistakes.tally.value.counts[Topic.GHUNNAH])
    }

    @Test
    fun oneThatComesBackAndIsMissedIsToGoOverAgainFromTheStart() {
        val mistakes = mistakes()
        mistakes.note(78, 2, missed)
        mistakes.note(78, 2, sound)
        day = monday.plusDays(1)
        mistakes.note(78, 2, sound)
        assertEquals(1, mistakes.tally.value.later.single().step)
        // Missed when it next comes back: open again, and no longer waiting.
        day = monday.plusDays(4)
        mistakes.note(78, 2, missed)
        var tally = mistakes.tally.value
        assertEquals(listOf(drill), tally.open)
        assertTrue(tally.later.isEmpty())
        // Put right again: it starts over, due the next day.
        mistakes.note(78, 2, sound)
        tally = mistakes.tally.value
        assertEquals(0, tally.later.single().step)
        assertEquals(day.plusDays(1), tally.later.single().on)
        // A verse whose words weren't said says nothing about it: it waits as it was.
        day = day.plusDays(1)
        mistakes.note(78, 2, listOf(WordRecited(0, false, emptyList(), emptyList()), WordRecited(1, false, listOf(Correction(Fault.WORD_MISSING, clear = true)), emptyList())))
        assertEquals(0, mistakes.tally.value.later.single().step)
        // And all of it is still there the next time the app is opened.
        val again = mistakes().tally.value
        assertEquals(listOf(drill), again.later.map { it.drill })
        assertEquals(tally.later.single().on, again.later.single().on)
    }

    @Test
    fun aRuleLearnedComesBackToBeDoneAgainAndStaysLearnedMeanwhile() {
        val mistakes = mistakes()
        mistakes.scored(Topic.GHUNNAH, "", 6, 8)
        var tally = mistakes.tally.value
        assertTrue(tally.learned(Topic.GHUNNAH))
        assertFalse(tally.again(Topic.GHUNNAH, "", day))
        // Three days on it is to be done again; a rule not learned never is.
        day = monday.plusDays(3)
        assertTrue(tally.again(Topic.GHUNNAH, "", day))
        assertFalse(tally.again(Topic.IKHFA, "", day))
        // An exercise that goes badly leaves it learned, and still to be done again.
        mistakes.scored(Topic.GHUNNAH, "", 2, 8)
        tally = mistakes.tally.value
        assertTrue(tally.learned(Topic.GHUNNAH) && tally.again(Topic.GHUNNAH, "", day))
        // One that goes well puts it off a week; the sixth, seventh and eighth sound verses of one exercise count once.
        mistakes.scored(Topic.GHUNNAH, "", 6, 8)
        mistakes.scored(Topic.GHUNNAH, "", 7, 8)
        tally = mistakes.tally.value
        assertFalse(tally.again(Topic.GHUNNAH, "", day))
        assertEquals(Pass(1, day.plusDays(7)).on, tally.passed.getValue("GHUNNAH").on)
        assertEquals(1, tally.passed.getValue("GHUNNAH").step)
        // Kept: the next time the app is opened it is the same.
        assertEquals(day.plusDays(7), mistakes().tally.value.passed.getValue("GHUNNAH").on)
    }

    @Test
    fun aRuleLearnedBeforeThisWasKeptComesBackAsOneJustLearned() {
        File(folder.root, "mistakes.json").writeText("""{"counts":{},"open":[],"learned":["IKHFA"],"best":{"IKHFA":[6,8]}}""")
        val tally = mistakes().tally.value
        assertTrue(tally.learned(Topic.IKHFA))
        assertFalse(tally.again(Topic.IKHFA, "", monday.plusDays(2)))
        assertTrue(tally.again(Topic.IKHFA, "", monday.plusDays(3)))
        assertNull(tally.next(monday))
    }

    @Test
    fun theReminderComesAtTheTimeChosenAndOnlyWhenTodayStillAsksForSomething() {
        val evening = 20 * 60
        // Before the time: later today. At or after it: tomorrow.
        assertEquals(2 * 3_600_000L, Reminder.delayMs(LocalDateTime.of(2026, 12, 3, 18, 0), evening))
        assertEquals(24 * 3_600_000L, Reminder.delayMs(LocalDateTime.of(2026, 12, 3, 20, 0), evening))
        assertEquals(23 * 3_600_000L + 30 * 60_000L, Reminder.delayMs(LocalDateTime.of(2026, 12, 3, 20, 30), evening))
        // With a target: until it is met. Without one: until the day counts. And whenever verses have come back.
        assertTrue(Reminder.wanted(recited = 2, target = 5, counted = true, due = 0))
        assertFalse(Reminder.wanted(recited = 5, target = 5, counted = true, due = 0))
        assertTrue(Reminder.wanted(recited = 0, target = 0, counted = false, due = 0))
        assertFalse(Reminder.wanted(recited = 0, target = 0, counted = true, due = 0))
        assertTrue(Reminder.wanted(recited = 5, target = 5, counted = true, due = 2))
    }

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    /** A week in which five days counted, three of them with the target of five verses recited; three verses today. */
    private fun week(target: Int = 5) = Summary(
        today = 0, week = List(7) { monday.minusDays((6 - it).toLong()) to listOf(0L, 120_000L, 0L, 0L, 0L, 300_000L, 0L)[it] },
        allTime = 3_600_000, streak = 5, versesHeard = 300, surahsHeard = 12, best = 9,
        recited = listOf(0, 0, 5, 7, 6, 2, 3).zip(listOf(0, 0, 3, 6, 6, 1, 2)).map { Recited(it.first, it.second) },
        recitedAll = Recited(140, 96), target = target,
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePractiseTabOpensOnWhatTodayAsksFor() {
        var daily = false
        var weak = false
        val tally = Tally(
            counts = mapOf(Topic.GHUNNAH to 4), learned = setOf("GHUNNAH", "IKHFA"),
            later = listOf(Due(drill, 0, monday), Due(Drill(78, 5, Topic.GHUNNAH), 1, monday.plusDays(2))),
            passed = mapOf("GHUNNAH" to Pass(0, monday.minusDays(1)), "IKHFA" to Pass(1, monday.plusDays(5))),
        )
        show("en-day-practise-today") {
            PracticeTab(emptyMap(), onRecite = {}, onExercise = {}, tally = tally, onWeak = { weak = true }, summary = week(), day = monday, onDaily = { daily = true })
        }
        // Three of today's five verses; one verse put right is back, and one rule learned is to be done again.
        compose.onNodeWithText("Recited today: 3 of 5 verses").assertIsDisplayed()
        compose.onNodeWithText("Verses back to go over: 1").assertIsDisplayed()
        compose.onNodeWithText("Rules to do again: 1").assertIsDisplayed()
        compose.onNodeWithTag("daily-change").performClick()
        assertTrue(daily)
        // The rule that has come back says so beside its tick; the other learned one doesn't.
        compose.onNodeWithTag("lesson-GHUNNAH").performScrollTo()
        compose.onNodeWithTag("again-GHUNNAH", useUnmergedTree = true).assertExists()
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("again-IKHFA"), useUnmergedTree = true).fetchSemanticsNodes().size)
        // The verse that is back can be gone over though nothing is open, and the one still waiting is counted.
        compose.onNodeWithTag("weak-due").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Put right and waiting to come back: 1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("weak-go").performScrollTo().performClick()
        assertTrue(weak)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theDaysTargetAndItsReminderAreChosen() {
        var target = 5
        var reminder: Boolean? = null
        var time = false
        show("ar-night-daily-choices") {
            androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) {
                DailyContent(5, reminder = true, at = 20 * 60 + 30, onTarget = { target = it }, onReminder = { reminder = it }, onTime = { time = true })
            }
        }
        compose.onNodeWithTag("target-10").performClick()
        assertEquals(10, target)
        compose.onNodeWithText("بلا هدف").assertIsDisplayed()
        compose.onNodeWithTag("reminder-switch").performClick()
        assertEquals(false, reminder)
        compose.onNodeWithTag("reminder-time").performClick()
        assertTrue(time)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theRunOfDaysShowsTodaysRecitingAndTheStatsWhatWasRecited() {
        show("en-day-stats-reciting") {
            StatsTab(week(), RecordingStats(12, 114, 9 * 3_600_000L), SavedStats(2, 3, 17), null)
        }
        compose.onNodeWithText("Recited today: 3 of 5 verses").assertIsDisplayed()
        // The figures are further down the page now, under the map of the surahs.
        compose.onNodeWithTag("stats").performScrollToNode(androidx.compose.ui.test.hasTestTag("stats-recited"))
        compose.onNodeWithTag("stats-recited").assertIsDisplayed()
        compose.onNodeWithTag("stats").performScrollToNode(androidx.compose.ui.test.hasText("Nothing to correct in 18 of the 23 verses recited in the last 7 days."))
        compose.onNodeWithText("Nothing to correct in 18 of the 23 verses recited in the last 7 days.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aDayWhoseVersesAreAllRecitedSaysSoAndWithoutATargetTheyAreOnlyCounted() {
        show("en-day-streak-met") {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
                StreakCard(week(target = 3))
                StreakCard(week(target = 0), Modifier.padding(top = 16.dp))
            }
        }
        compose.onNodeWithText("Today's reciting is done.").assertIsDisplayed()
        compose.onNodeWithText("Verses recited today: 3").assertIsDisplayed()
    }
}
