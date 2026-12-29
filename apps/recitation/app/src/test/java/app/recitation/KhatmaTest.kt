package app.recitation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.data.Completing
import app.recitation.data.Khatma
import app.recitation.data.Listening
import app.recitation.data.Stats
import app.recitation.data.VerseRef
import app.recitation.ui.HomeContent
import app.recitation.ui.KhatmaCard
import app.recitation.ui.LastRead
import androidx.compose.ui.unit.dp
import app.recitation.ui.PROGRESS_TAB
import app.recitation.ui.RecitationTheme
import app.recitation.ui.RecordingStats
import app.recitation.ui.SavedStats
import app.recitation.ui.StatsTab
import app.recitation.ui.StatusActions
import app.recitation.ui.SurahFilter
import app.recitation.ui.verses
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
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

/**
 * A surah's own marks (what the reader has heard of it, and whether they have completed it)
 * and the khatma they belong to, which a new one clears.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KhatmaTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val friday = LocalDate.of(2026, 11, 20)

    @Test
    fun aVerseRecitedIsOneMoreOfItsSurahSaidAndASurahSaidInFullOrMarkedByHandIsCompleted() {
        val stats = Stats(File(folder.root, "stats.json")) { friday }
        for (verse in 1..3) stats.recited(sound = true, surah = 112, verse = verse)
        // One recited for an exercise on one thing, or a verse the surah doesn't have, counts for the day and for no surah.
        stats.recited(sound = false)
        stats.recited(sound = true, surah = 112, verse = 9)
        var now = stats.listening.value
        assertEquals(5, now.recited[friday]!!.verses)
        assertEquals(setOf(1, 2, 3), now.said[112])
        assertEquals(Completing.BEGUN, now.progress(112).completing)
        assertEquals(emptySet<Int>(), now.completed())
        // Its last verse recited, it is completed.
        stats.recited(sound = true, surah = 112, verse = 4)
        assertEquals(setOf(112), stats.listening.value.completed())
        // One read away from the phone is marked by hand, and the mark can be taken off.
        stats.markCompleted(18, true)
        now = stats.listening.value
        assertEquals(setOf(18, 112), now.completed())
        assertTrue(now.progress(18).marked && now.progress(18).completing == Completing.WHOLE && now.progress(18).begun)
        // The mark is the reciting's alone: it closes the inner ring and turns no petal gold.
        assertTrue(!now.progress(18).heardAny && now.progress(18).heardShare == 0f && 18 !in now.heardInFull())
        stats.markCompleted(18, false)
        assertEquals(setOf(112), stats.listening.value.completed())
        // There is no surah 200.
        stats.markCompleted(200, true)
        assertEquals(setOf(112), stats.listening.value.completed())
    }

    @Test
    fun aSurahListenedToAwayFromThePhoneIsMarkedHeardByHandWhichSaysNothingOfRecitingIt() {
        val file = File(folder.root, "stats.json")
        val stats = Stats(file) { friday }
        stats.listened(1, 0..6, 60_000)
        stats.listened(36, 0..9, 60_000)
        stats.markHeard(36, true)
        var now = stats.listening.value
        assertEquals(setOf(1, 36), now.heardInFull())
        assertEquals(emptySet<Int>(), now.completed())
        val yasin = now.progress(36)
        assertTrue(yasin.markedHeard && yasin.heardWhole && yasin.heardShare == 1f && yasin.completing == Completing.NONE && !yasin.marked)
        assertTrue(SurahFilter.HEARD.holds(yasin) && !SurahFilter.COMPLETED.holds(yasin))
        // Every verse of it counts as heard, on its page and in the khatma's count.
        assertTrue(now.verses(36).heard(83) && !now.verses(36).said(83))
        assertEquals(7 + 83, now.versesHeard())
        // The mark is kept with the rest, and one written before there was such a mark reads as without it.
        assertEquals(setOf(36), Stats(file) { friday }.listening.value.markedHeard)
        // Marking it recited is the other mark, and neither takes the other off.
        stats.markCompleted(36, true)
        stats.markHeard(36, false)
        now = stats.listening.value
        assertEquals(setOf(36), now.completed())
        assertEquals(setOf(1), now.heardInFull())
        assertEquals(10, now.progress(36).heard)
        // A mark alone is something done with the surah, and is cleared with its other marks; a new khatma clears it too.
        stats.markHeard(2, true)
        assertTrue(stats.listening.value.progress(2).begun)
        stats.clearSurah(2)
        assertTrue(!stats.listening.value.progress(2).begun)
        stats.markHeard(3, true)
        stats.markHeard(200, true)
        assertEquals(setOf(3), stats.listening.value.markedHeard)
        stats.newKhatma()
        assertTrue(stats.listening.value.markedHeard.isEmpty())
        assertEquals(2, stats.listening.value.past.single().heard)
    }

    @Test
    fun aSurahsMarksAreClearedByThemselves() {
        val stats = Stats(File(folder.root, "stats.json")) { friday }
        stats.listened(1, 0..6, 60_000)
        stats.listened(2, 0..9, 60_000)
        stats.recited(sound = true, surah = 2, verse = 1)
        stats.markCompleted(2, true)
        stats.clearSurah(2)
        val now = stats.listening.value
        assertTrue(!now.progress(2).begun)
        // Another surah's are as they were, and so is the day.
        assertTrue(now.progress(1).heardWhole)
        assertEquals(120_000L, now.days[friday])
        assertEquals(1, now.recited[friday]!!.verses)
    }

    @Test
    fun aNewKhatmaClearsEverySurahsMarksAndKeepsTheDaysAndTheKhatmaLeft() {
        var today = friday
        val file = File(folder.root, "stats.json")
        val stats = Stats(file) { today }
        stats.listened(1, 0..6, 120_000)
        stats.listened(2, 0..9, 60_000)
        stats.recited(sound = true, surah = 1, verse = 1)
        stats.markCompleted(114, true)
        today = friday.plusDays(3)
        stats.newKhatma()
        val now = stats.listening.value
        assertEquals(2, now.khatma)
        assertEquals(today, now.begun)
        assertTrue(now.heard.isEmpty() && now.said.isEmpty() && now.marked.isEmpty())
        assertTrue(SurahFilter.NOT_BEGUN.holds(now.progress(1)))
        // The days listened and recited on are untouched, and so is their run.
        assertEquals(180_000L, now.days[friday])
        assertEquals(1, now.recited[friday]!!.verses)
        assertEquals(1, now.summary(friday).streak)
        // The one left is kept as it stood: from the first day anything was done to the day it was left.
        val left = now.past.single()
        assertEquals(listOf(1, 1, 1), listOf(left.number, left.heard, left.completed))
        assertEquals(friday, left.from)
        assertEquals(today, left.to)
        // And it is all still there next time.
        val again = Stats(file) { today }.listening.value
        assertEquals(2, again.khatma)
        assertEquals(today, again.begun)
        assertEquals(friday, again.past.single().from)
        assertEquals(today, again.khatmaBegun)
    }

    @Test
    fun whatAnEarlierVersionKeptIsTheFirstKhatma() {
        val file = File(folder.root, "stats.json")
        file.writeText("""{"days":{"2026-11-20":60000},"heard":{"1":"1-7","2":"1-10"},"recited":{"2026-11-20":[2,1]}}""")
        val now = Stats(file) { friday.plusDays(1) }.listening.value
        assertEquals(1, now.khatma)
        assertNull(now.begun)
        // It began, as far as can be known, on the first day anything was listened to.
        assertEquals(friday, now.khatmaBegun)
        assertTrue(now.past.isEmpty() && now.said.isEmpty() && now.marked.isEmpty())
        assertEquals(setOf(1), now.heardInFull())
        assertEquals(10f / 286, now.progress(2).heardShare, 0.0001f)
        assertTrue(!now.khatmaWhole)
    }

    @Test
    fun aKhatmaIsWholeWhenEverySurahIsHeardOrEveryOneCompleted() {
        val all = app.recitation.core.SURAHS
        assertTrue(Listening(heard = all.associate { it.number to (1..it.verses).toSet() }).khatmaWhole)
        assertTrue(Listening(marked = all.map { it.number }.toSet()).khatmaWhole)
        assertTrue(!Listening(marked = (1..113).toSet()).khatmaWhole)
    }

    /** The second khatma, a little way in: surahs heard to the end, in part, being recited, completed by reciting and by hand. */
    private val second = Listening(
        heard = mapOf(1 to (1..7).toSet(), 2 to (1..100).toSet(), 3 to (1..200).toSet(), 8 to (1..75).toSet(), 112 to (1..4).toSet()),
        said = mapOf(1 to (1..7).toSet(), 4 to (1..40).toSet(), 8 to (1..20).toSet()), marked = setOf(7),
        khatma = 2, begun = LocalDate.of(2026, 12, 7), past = listOf(Khatma(1, LocalDate.of(2026, 3, 12), LocalDate.of(2026, 12, 6), 114, 30)),
    )

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun eachSurahHasTheReadersMarkAtItsEndAndTheListCanBeKeptToOnePlaceInTheKhatma() {
        var tab = 0
        show("en-day-surah-marks") {
            HomeContent(0, { tab = it }, emptyList(), null, StatusActions(), recited = setOf(1, 2, 3, 4, 8), onSurah = {}, onOpen = {}, onAdd = {}, listening = second)
        }
        // The khatma is on a line at the head of the list, with how many surahs are heard to the end and how many completed.
        compose.onNodeWithText("Khatma 2").assertIsDisplayed()
        compose.onNodeWithText("4 heard · 2 completed").assertIsDisplayed()
        // The marks say, to one who can't see them, what they show.
        compose.onNodeWithTag("mark-1", useUnmergedTree = true).assertContentDescriptionEquals("Heard to its end. Completed")
        compose.onNodeWithTag("mark-2", useUnmergedTree = true).assertContentDescriptionEquals("Heard 100 of 286 verses")
        compose.onNodeWithTag("mark-3", useUnmergedTree = true).assertContentDescriptionEquals("Heard to its end")
        compose.onNodeWithTag("mark-4", useUnmergedTree = true).assertContentDescriptionEquals("Recited 40 of 176 verses")
        compose.onNodeWithTag("mark-7", useUnmergedTree = true).assertContentDescriptionEquals("Completed")
        // A surah nothing has been done with has no mark.
        assertEquals(0, compose.onAllNodesWithTag("mark-5", useUnmergedTree = true).fetchSemanticsNodes().size)
        // Each filter says how many it holds; one pressed, the list is those.
        compose.onNodeWithText("All 114").assertIsDisplayed()
        compose.onNodeWithText("Not begun 107").assertIsDisplayed()
        compose.onNodeWithTag("filter-4").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("surah-1").assertIsDisplayed()
        compose.onNodeWithTag("surah-7").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTag("surah-2").fetchSemanticsNodes().size)
        // The line leads to the whole of the khatma, on the Progress tab.
        compose.onNodeWithTag("khatma-line").performClick()
        assertEquals(PROGRESS_TAB, tab)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theLastVerseHeardInTheKhatmaIsOnePressAway() {
        var went: VerseRef? = null
        show("en-day-khatma-last-heard") {
            HomeContent(
                0, {}, emptyList(), null, StatusActions(), recited = setOf(1, 2, 3, 4, 8), onSurah = {}, onOpen = {}, onAdd = {},
                listening = second, lastHeard = VerseRef(2, 100), onLastHeard = { went = it },
            )
        }
        // Under the khatma's line: what it is and which verse, told to a screen reader in one sentence.
        compose.onNodeWithContentDescription("Last heard: البقرة · Al-Baqarah, verse 100").assertIsDisplayed()
        compose.onNodeWithTag("khatma-last").performClick()
        assertEquals(VerseRef(2, 100), went)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNothingHeardInTheKhatmaThereIsNoWayToALastVerse() {
        show("en-day-khatma-nothing-heard") {
            HomeContent(0, {}, emptyList(), null, StatusActions(), recited = setOf(1, 2), onSurah = {}, onOpen = {}, onAdd = {})
        }
        assertEquals(0, compose.onAllNodesWithTag("khatma-last").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theWayToTheLastVerseHeardInArabicByNightUnderTheCardForCarryingOn() {
        show("ar-night-khatma-last-heard") {
            HomeContent(
                0, {}, emptyList(), null, StatusActions(), recited = setOf(1, 2, 3, 4, 8), onSurah = {}, onOpen = {}, onAdd = {},
                listening = second, lastHeard = VerseRef(2, 100), lastRead = LastRead(app.recitation.core.SURAHS[17], 10),
            )
        }
        compose.onNodeWithTag("continue").assertIsDisplayed()
        compose.onNodeWithTag("khatma-last").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theKhatmasCardHasTheWayToTheLastVerseHeardToo() {
        var went = false
        show("en-day-khatma-card-last-heard") {
            Column(Modifier.padding(16.dp)) { KhatmaCard(second, has = setOf(1, 2, 3), onNew = {}, lastHeard = VerseRef(2, 100), onLastHeard = { went = true }) }
        }
        compose.onNodeWithText("Last heard: Al-Baqarah, verse 100").assertIsDisplayed()
        compose.onNodeWithTag("khatma-card-last").performClick()
        assertTrue(went)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theMarksInArabicByNight() {
        show("ar-night-surah-marks") {
            HomeContent(0, {}, emptyList(), null, StatusActions(), recited = setOf(1, 2, 3, 4, 8), onSurah = {}, onOpen = {}, onAdd = {}, listening = second)
        }
        compose.onNodeWithTag("khatma-line").assertIsDisplayed()
        compose.onNodeWithTag("mark-1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aLongPressOnASurahBringsUpWhereItStandsAndMarksItOrClearsItsMarks() {
        var marked: Pair<Int, Boolean>? = null
        var heard: Pair<Int, Boolean>? = null
        var cleared: Int? = null
        compose.setContent {
            RecitationTheme {
                HomeContent(
                    0, {}, emptyList(), null, StatusActions(), recited = setOf(1, 2), onSurah = {}, onOpen = {}, onAdd = {}, listening = second,
                    onMark = { surah, on -> marked = surah to on }, onMarkHeard = { surah, on -> heard = surah to on }, onClear = { cleared = it },
                )
            }
        }
        compose.onNodeWithTag("surah-2").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-surah-sheet.png")
        compose.onNodeWithTag("surah-sheet").assertIsDisplayed()
        compose.onNodeWithText("Heard 100 of 286 verses").assertIsDisplayed()
        compose.onNodeWithText("Recited 0 of 286 verses").assertIsDisplayed()
        // What the marks mean is told here, where a mark was just asked about.
        compose.onNodeWithText("What the marks mean").assertIsDisplayed()
        compose.onNodeWithText("Completed: recited in full, or marked recited by you").assertIsDisplayed()
        // Two marks by hand, one for a surah listened to away from the phone and one for a surah recited away from it.
        compose.onNodeWithText("Mark as heard").assertIsDisplayed()
        compose.onNodeWithText("For a surah listened to away from the phone").assertIsDisplayed()
        compose.onNodeWithText("Mark as recited").assertIsDisplayed()
        compose.onNodeWithTag("surah-mark-heard").performClick()
        assertEquals(2 to true, heard)
        assertNull(marked)
        compose.onNodeWithTag("surah-mark").performClick()
        assertEquals(2 to true, marked)
        // Clearing can't be put back, so it is asked for twice.
        compose.onNodeWithTag("surah-clear").performClick()
        compose.waitForIdle()
        assertNull(cleared)
        compose.onNodeWithText("Press again to clear: it can't be put back").assertIsDisplayed()
        compose.onNodeWithTag("surah-clear").performClick()
        compose.waitForIdle()
        assertEquals(2, cleared)
        assertEquals(0, compose.onAllNodesWithTag("surah-sheet").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theProgressTabHasTheKhatmaAndStartingANewOneSaysWhatIsClearedAndWhatIsKept() {
        var started = 0
        show("en-day-khatma") {
            StatsTab(
                second.summary(LocalDate.of(2026, 12, 7)), RecordingStats(12, 114, 9 * 3_600_000L), SavedStats(2, 3, 17), null,
                listening = second, has = setOf(1, 2, 3, 4, 8, 18, 36), onNewKhatma = { started++ },
            )
        }
        compose.onNodeWithText("Khatma 2").assertIsDisplayed()
        compose.onNodeWithText("Begun December 7, 2026").assertIsDisplayed()
        compose.onNodeWithText("4 of 114 surahs heard in full").assertIsDisplayed()
        compose.onNodeWithText("2 of 114 surahs completed").assertIsDisplayed()
        // The 114 are there as their marks, read out as how many were heard to the end.
        compose.onNodeWithTag("surah-stars").assertContentDescriptionEquals("4 of 114 surahs heard in full")
        compose.onNodeWithTag("stats").performScrollToNode(hasTestTag("khatma-new"))
        compose.onRoot().captureRoboImage("build/screens/en-day-khatma-foot.png")
        // The khatma before it is kept under it.
        compose.onNodeWithText("Khatma 1").assertIsDisplayed()
        compose.onNodeWithText("March 12, 2026 to December 6, 2026").assertIsDisplayed()
        compose.onNodeWithText("114 heard · 30 completed").assertIsDisplayed()
        compose.onNodeWithTag("khatma-new").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-khatma-new.png")
        compose.onNodeWithText("Start khatma 3?").assertIsDisplayed()
        compose.onNodeWithText("Khatma 2 isn't finished. Surahs still to hear: 110.").assertIsDisplayed()
        compose.onNodeWithText("Cleared: the marks on all 114 surahs.").assertIsDisplayed()
        compose.onNodeWithText("Kept: your days in a row, the time listened, pins, collections and recordings.").assertIsDisplayed()
        assertEquals(0, started)
        compose.onNodeWithTag("khatma-start").performClick()
        compose.waitForIdle()
        assertEquals(1, started)
        assertEquals(0, compose.onAllNodesWithTag("khatma-new-sheet").fetchSemanticsNodes().size)
    }
}
