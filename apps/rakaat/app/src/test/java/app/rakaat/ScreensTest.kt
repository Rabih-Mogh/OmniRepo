package app.rakaat

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.data.Store
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens the real first page and a prayer looked back at on the JVM, in English and in
 * Arabic, light and dark, checks what each says and that Arabic lays out from the right,
 * and saves a picture of each to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /** Two prayers counted a moment ago: one of four rakaat with things to note, one of two with none. */
    private fun counted() {
        val now = System.currentTimeMillis()
        Store.open(context)
        Store.add(context, Samples.two(now - 120_000))
        Store.add(context, Samples.four(now - 60_000))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aNewInstallSaysWhatToDo() = open("en-home-new") {
        compose.onNodeWithText("Rakaat").assertIsDisplayed()
        compose.onNodeWithText("Counts your rakaat through the camera and checks your ruku.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Standing, ruku, sujud and sitting, seen from the side").assertIsDisplayed()
        compose.onNodeWithText("Start counting").assertIsDisplayed()
        compose.onNodeWithText("A prayer is listed here once it has been counted.").assertIsDisplayed()
        compose.onNodeWithText("Check for updates").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theFirstPageListsThePrayersCounted() {
        counted()
        open("en-home") {
            compose.onNodeWithText("4 rakaat, 6 min").assertIsDisplayed()
            compose.onNodeWithText("7 things to note").assertIsDisplayed()
            compose.onNodeWithText("2 rakaat, 3 min").assertIsDisplayed()
            compose.onNodeWithText("Nothing to note").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h3200dp-420dpi")
    fun aPrayerIsLookedBackAtRakaaByRakaa() {
        counted()
        open("en-review") {
            compose.onNodeWithText("4 rakaat, 6 min").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("7 things to note").assertIsDisplayed()
            compose.onNodeWithText("Your ruku, rakaa by rakaa").assertIsDisplayed()
            for (n in 1..4) {
                compose.onNodeWithText("Rakaa $n").assertIsDisplayed()
                // Once small in the row of them, once large.
                compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Your ruku in rakaa $n, drawn from the side")).assertCountEquals(2)
            }
            // The second rakaa: the back and the knees.
            compose.onNodeWithText("27° above level. Bow further.").assertIsDisplayed()
            compose.onNodeWithText("Bent 33°. Keep the legs straight.").assertIsDisplayed()
            compose.onNodeWithText("27°").assertIsDisplayed()
            // The third: no pause, and no standing up after it.
            compose.onNodeWithText("No pause. Still for only 0.6 s.").assertIsDisplayed()
            compose.onNodeWithText("Went down without standing straight and still").assertIsDisplayed()
            // The fourth: the head, the sitting and the second sujud.
            compose.onNodeWithText("Hanging below the line of the back").assertIsDisplayed()
            compose.onNodeWithText("Went back down without sitting still").assertIsDisplayed()
            compose.onNodeWithText("No pause. Still for only 0.7 s.").assertIsDisplayed()
            compose.onAllNodesWithText("On the knees").assertCountEquals(4)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPrayerCanBeDeletedAfterBeingAsked() {
        counted()
        open("en-delete") {
            compose.onNodeWithText("2 rakaat, 3 min").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Nothing to note").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete this prayer").performClick()
            compose.onNodeWithText("Delete this prayer?").assertIsDisplayed()
            compose.onNodeWithText("Cancel").performClick()
            assertEquals(2, Store.prayers.value.size)

            compose.onNodeWithContentDescription("Delete this prayer").performClick()
            compose.onNodeWithText("Delete").performClick()
            compose.waitForIdle()
            // Back on the first page, with one prayer left.
            compose.onNodeWithText("Start counting").assertIsDisplayed()
            compose.onAllNodesWithText("2 rakaat, 3 min").assertCountEquals(0)
            assertEquals(1, Store.prayers.value.size)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun backGoesFromAPrayerToTheFirstPage() {
        counted()
        open("en-back") {
            compose.onNodeWithText("4 rakaat, 6 min").performClick()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Start counting").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun theFirstPageInArabic() {
        counted()
        open("ar-home") {
            compose.onNodeWithText("ركعات").assertIsDisplayed()
            compose.onNodeWithText("ابدأ العدّ").assertIsDisplayed()
            compose.onNodeWithText("صلوات سابقة").assertIsDisplayed()
            compose.onNodeWithText("لا ملاحظات").assertIsDisplayed()
            assertTrue(startsFromTheRight("صلوات سابقة"))
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h3200dp-420dpi")
    fun aPrayerLookedBackAtInArabic() {
        counted()
        open("ar-review") {
            compose.onNodeWithText("٧ ملاحظات").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("ركوعك، ركعةً ركعة").assertIsDisplayed()
            compose.onNodeWithText("الركعة ٢").assertIsDisplayed()
            compose.onNodeWithText("أعلى من المستوى بـ ٢٧°. انحنِ أكثر.").assertIsDisplayed()
            compose.onNodeWithText("بلا طمأنينة. سكون ٠٫٦ ث فقط.").assertIsDisplayed()
            assertTrue(startsFromTheRight("الركعة ٢"))
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theFirstPageInTheDark() {
        counted()
        open("en-home-dark") { compose.onNodeWithText("Start counting").assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h3200dp-night-420dpi")
    fun aPrayerLookedBackAtInTheDark() {
        counted()
        open("en-review-dark") {
            compose.onNodeWithText("4 rakaat, 6 min").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Rakaa 4").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun theFirstPageOnItsSide() {
        counted()
        open("en-home-land") {
            compose.onNodeWithText("Start counting").performScrollTo().assertIsDisplayed()
        }
    }

    private inline fun open(picture: String, check: () -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            check()
            compose.waitForIdle()
            captureScreenRoboImage("build/screens/$picture.png")
        }
    }

    private fun startsFromTheRight(text: String): Boolean {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val node = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        return node.center.x > root.center.x
    }
}
