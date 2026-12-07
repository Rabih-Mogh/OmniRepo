package app.recitation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.ui.OPENING_HOLD_MS
import app.recitation.ui.OpeningScene
import app.recitation.ui.RecitationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What is seen when the app is opened: the icon with the 114 surahs around it as stars, the ones heard lit, and the app's name; it goes by itself or at a touch. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpeningTest {
    @get:Rule
    val compose = createComposeRule()

    private var done = 0

    @Test
    fun itIsShownOnceEachTimeTheAppIsStartedAfreshHoweverItWasReached() {
        // From its icon, and from its widget, which names no action.
        assertTrue(opensWith(android.content.Intent.ACTION_MAIN, shown = false))
        assertTrue(opensWith(null, shown = false))
        // Not again while the app stays in memory: turned on its side, or its window made again.
        assertTrue(!opensWith(android.content.Intent.ACTION_MAIN, shown = true))
        // Nor when it was opened to do a thing.
        assertTrue(!opensWith(android.content.Intent.ACTION_SEND, shown = false))
        assertTrue(!opensWith(app.recitation.player.PlaybackService.OPEN_RECITING, shown = false))
        assertTrue(!opensWith(app.recitation.prepare.Reminder.OPEN_PRACTICE, shown = false))
    }

    /** Al-Fatihah, Al-Baqarah, Al-Kahf, Ya-Sin and the last part of the Quran: forty surahs. */
    private val heard = setOf(1, 2, 18, 36) + (79..114)

    private fun open(heard: Set<Int> = this.heard) {
        compose.mainClock.autoAdvance = false
        compose.setContent { RecitationTheme { OpeningScene(heard, onDone = { done++ }) } }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theIconBeginsAsOnTheStartingScreenAndTheSurahsComeOutAroundItAsStarsWithTheOnesHeardLit() {
        open()
        compose.mainClock.advanceTimeByFrame()
        compose.onRoot().captureRoboImage("build/screens/en-opening-begins.png")
        compose.mainClock.advanceTimeBy(450)
        compose.onRoot().captureRoboImage("build/screens/en-opening-coming-out.png")
        compose.mainClock.advanceTimeBy(900)
        compose.onRoot().captureRoboImage("build/screens/en-opening.png")
        compose.onNodeWithTag("opening").assertIsDisplayed()
        compose.onNodeWithText("Tilawah").assertIsDisplayed()
        // How many are lit, in words: the same count the Progress tab gives.
        compose.onNodeWithText("40 of 114 surahs heard in full").assertIsDisplayed()
        assertEquals(0, done)
        // It goes by itself, over the app.
        compose.mainClock.advanceTimeBy(OPENING_HOLD_MS)
        assertEquals(1, done)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun inArabicItHasTheAppsArabicNameAndATouchSendsItAway() {
        open()
        compose.mainClock.advanceTimeBy(1_400)
        compose.onRoot().captureRoboImage("build/screens/ar-opening.png")
        compose.onNodeWithText("التلاوة").assertIsDisplayed()
        compose.onNodeWithTag("opening-heard", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("opening").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertEquals(1, done)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun beforeAnySurahHasBeenHeardToItsEndTheStarsAreThereUnlitAndNothingIsSaidOfThem() {
        open(emptySet())
        compose.mainClock.advanceTimeBy(1_400)
        compose.onRoot().captureRoboImage("build/screens/en-opening-none-heard.png")
        compose.onNodeWithText("Tilawah").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTag("opening-heard", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideTheSkyIsSmallerAndTheNameIsStillUnderIt() {
        open()
        compose.mainClock.advanceTimeBy(1_400)
        compose.onRoot().captureRoboImage("build/screens/en-opening-on-its-side.png")
        compose.onNodeWithText("Tilawah").assertIsDisplayed()
        compose.onNodeWithTag("opening-heard", useUnmergedTree = true).assertIsDisplayed()
    }
}
