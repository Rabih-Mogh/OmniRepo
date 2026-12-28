package app.rakaat

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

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

    /** The models that read the camera's pictures count as on the phone, so opening the app fetches nothing. */
    @Before
    fun modelsOnThePhone() {
        val dir = File(context.filesDir, "reader").apply { mkdirs() }
        for (name in listOf("pose_detector.tflite", "pose_landmarks_detector.tflite")) File(dir, name).writeBytes(byteArrayOf(1))
    }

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
        compose.onNodeWithText("Counts your rakaat through the camera from your takbir to your salam, and tells you when a part of the prayer was missed.").assertIsDisplayed()
        compose.onNodeWithContentDescription("The phone stood on a shelf at waist height, two to three steps in front of a person standing, taking in all of them from head to feet").assertIsDisplayed()
        compose.onNodeWithText("Stand the phone up in front of you, two or three steps away and about waist high, with its screen toward you. It has to see all of you, with room for sujud.").assertIsDisplayed()
        compose.onNodeWithText("Start counting").assertIsDisplayed()
        compose.onNodeWithText("A prayer is listed here once it has been counted.").assertIsDisplayed()
        compose.onNodeWithText("Check for updates").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theFirstPageListsThePrayersCounted() {
        counted()
        open("en-home") {
            compose.onNodeWithText("4 rakaat, 6 min 20 s").assertIsDisplayed()
            compose.onNodeWithText("7 things to note").assertIsDisplayed()
            compose.onNodeWithText("2 rakaat, 3 min").assertIsDisplayed()
            compose.onNodeWithText("Nothing to note").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h5400dp-420dpi")
    fun aPrayerIsLookedBackAtRakaaByRakaa() {
        counted()
        open("en-review") {
            compose.onNodeWithText("4 rakaat, 6 min 20 s").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("7 things to note").assertIsDisplayed()
            // How long it took, from what to what, and what was missed.
            compose.onNodeWithText("6 min 20 s").assertIsDisplayed()
            compose.onNodeWithText("From the takbir to the salam.").assertIsDisplayed()
            // Everything to note is one list: what wasn't seen, then what was seen and is to work on.
            compose.onNodeWithText("Not seen by the camera").assertIsDisplayed()
            compose.onNodeWithText("No standing straight after ruku").assertIsDisplayed()
            compose.onNodeWithText("No sitting between the two sujud").assertIsDisplayed()
            compose.onNodeWithText("Seen, and to work on").assertIsDisplayed()
            compose.onNodeWithText("Rakaa 2, back in ruku").assertIsDisplayed()
            compose.onNodeWithText("27° above level. Bow further.").assertIsDisplayed()
            compose.onNodeWithText("Rakaa 2, knees in ruku").assertIsDisplayed()
            compose.onNodeWithText("Bent 33°. Keep the legs straight.").assertIsDisplayed()
            compose.onNodeWithText("Rakaa 3, ruku").assertIsDisplayed()
            compose.onNodeWithText("No pause. Still for only 0.6 s.").assertIsDisplayed()
            compose.onNodeWithText("Rakaa 4, head in ruku").assertIsDisplayed()
            compose.onNodeWithText("Hanging below the line of the back").assertIsDisplayed()
            compose.onNodeWithText("Rakaa 4, second sujud").assertIsDisplayed()
            compose.onNodeWithText("No pause. Still for only 0.7 s.").assertIsDisplayed()
            // Nothing has been answered, and nothing is opened.
            compose.onAllNodesWithText("Answered by you").assertCountEquals(0)
            compose.onAllNodesWithText("What the camera read").assertCountEquals(0)
            compose.onNodeWithText("1 min 28 s").assertIsDisplayed()
            // Where the time went, as a drawing and position by position.
            compose.onNodeWithText("Where the time went").assertIsDisplayed()
            compose.onNodeWithContentDescription("How high the body was through the prayer, from its start to its end").assertIsDisplayed()
            for (name in listOf("Sujud", "Sitting", "Moving between")) compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithText("Your ruku").assertIsDisplayed()
            // Each rakaa is the row of its parts, with how many of them are to note, and its parts one by one are shut.
            for (n in 1..4) compose.onNodeWithContentDescription("The parts of rakaa $n in the order they are made").assertIsDisplayed()
            // A rakaa with nothing to note says nothing under its row.
            compose.onAllNodesWithText("Nothing to note").assertCountEquals(0)
            compose.onAllNodesWithText("2 things to note").assertCountEquals(2)
            compose.onNodeWithText("3 things to note").assertIsDisplayed()
            compose.onAllNodesWithText("Each part").assertCountEquals(4)
            compose.onAllNodesWithText("Standing").assertCountEquals(1)
            compose.onAllNodesWithText("On the knees").assertCountEquals(0)
            // Opened, each rakaa has every part's own line: standing and ruku are named in the time's key and again in each of the four.
            repeat(4) { compose.onAllNodesWithText("Each part")[0].performClick() }
            compose.waitForIdle()
            compose.onAllNodesWithText("Hide each part").assertCountEquals(4)
            compose.onAllNodesWithText("Standing").assertCountEquals(5)
            compose.onAllNodesWithText("Ruku").assertCountEquals(5)
            // Measured from the side, so nothing says the angles are estimates.
            compose.onAllNodesWithText("Seen from the front, so each angle is an estimate.").assertCountEquals(0)
            for (n in 1..4) compose.onNodeWithContentDescription("Your ruku in rakaa $n, drawn from the side").assertIsDisplayed()
            // A rakaa's name heads it, and stands over what wasn't seen in the third and the fourth.
            compose.onAllNodesWithText("Rakaa 1").assertCountEquals(1)
            compose.onAllNodesWithText("Rakaa 4").assertCountEquals(2)
            // What was seen and is to note is said in the list and again on its own part's line.
            compose.onNodeWithText("27°").assertIsDisplayed()
            for (line in listOf(
                "27° above level. Bow further.",
                "Bent 33°. Keep the legs straight.",
                "No pause. Still for only 0.6 s.",
                "Hanging below the line of the back",
                "No pause. Still for only 0.7 s.",
            )) compose.onAllNodesWithText(line).assertCountEquals(2)
            // What wasn't seen is said there in the part's own words.
            compose.onNodeWithText("Went down without standing straight and still").assertIsDisplayed()
            compose.onNodeWithText("Went back down without sitting still").assertIsDisplayed()
            compose.onAllNodesWithText("On the knees").assertCountEquals(4)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPartTheCameraDidNotSeeOpensToWhatItRead() {
        counted()
        open("en-review-open") {
            compose.onNodeWithText("4 rakaat, 6 min 20 s").performClick()
            compose.waitForIdle()
            // What was seen and is to work on doesn't open.
            compose.onNodeWithText("27° above level. Bow further.").performScrollTo().assertHasNoClickAction()
            compose.onNodeWithText("No sitting between the two sujud").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("What the camera read").assertIsDisplayed()
            compose.onNodeWithContentDescription("How high the body was through this part of the prayer, with a line where the part would have been").assertIsDisplayed()
            compose.onNodeWithText("It read two sujud with no sitting up between them.").assertIsDisplayed()
            compose.onNodeWithText("The drawing is the prayer just before and after, and the amber line is where it would have been.").assertIsDisplayed()
            compose.onNodeWithText("Did you sit up between the two sujud?").assertIsDisplayed()
            compose.onNodeWithText("I made it").assertIsDisplayed()
            compose.onNodeWithText("I left it out").assertIsDisplayed()
            compose.onAllNodesWithText("Clear my answer").assertCountEquals(0)
            // Opening another shuts this one.
            compose.onNodeWithText("No standing straight after ruku").performClick()
            compose.waitForIdle()
            compose.onAllNodesWithText("Did you sit up between the two sujud?").assertCountEquals(0)
            compose.onNodeWithText("Did you stand straight after this ruku?").assertIsDisplayed()
            // And pressing it again shuts it.
            compose.onNodeWithText("No standing straight after ruku").performClick()
            compose.waitForIdle()
            compose.onAllNodesWithText("What the camera read").assertCountEquals(0)
            compose.onNodeWithText("No sitting between the two sujud").performClick()
            compose.waitForIdle()
            assertTrue(Store.prayers.value.all { it.answers.isEmpty() })
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPartSaidToHaveBeenMadeLeavesTheCountAndIsKeptAsAnAnswer() {
        counted()
        open("en-review-answered") {
            compose.onNodeWithText("4 rakaat, 6 min 20 s").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("No sitting between the two sujud").performClick()
            compose.onNodeWithText("I made it").performClick()
            compose.waitForIdle()
            // One fewer to note, the line is under its own heading, and it stays open with the answer filled in.
            compose.onNodeWithText("6 things to note").assertIsDisplayed()
            compose.onNodeWithText("Answered by you").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("You said you made it.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("I made it").assertIsSelected()
            compose.onNodeWithText("I left it out").assertIsNotSelected()
            compose.onNodeWithText("Clear my answer").performScrollTo().assertIsDisplayed()
            val four = Store.prayers.value.first { it.rakaat.size == 4 }
            assertEquals(mapOf("4:SIT" to true), four.answers)
            assertEquals(6, four.faults)
            // What the camera read is kept as it was.
            assertEquals(Samples.four(four.startedAt).rakaat, four.rakaat)

            // Said to have been left out, it is still to note, and says so.
            compose.onNodeWithText("I left it out").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("7 things to note").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("You said you left it out.").performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithText("Answered by you").assertCountEquals(0)
            assertEquals(mapOf("4:SIT" to false), Store.prayers.value.first { it.rakaat.size == 4 }.answers)

            // And the answer can be taken back.
            compose.onNodeWithText("Clear my answer").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onAllNodesWithText("You said you left it out.").assertCountEquals(0)
            assertTrue(Store.prayers.value.first { it.rakaat.size == 4 }.answers.isEmpty())

            // Answered again, it is on the first page's count and survives the app closing.
            compose.onNodeWithText("I made it").performScrollTo().performClick()
            compose.waitForIdle()
            Store.open(context)
            assertEquals(mapOf("4:SIT" to true), Store.prayers.value.first { it.rakaat.size == 4 }.answers)
            compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Start counting").assertIsDisplayed()
            compose.onNodeWithText("6 things to note").assertIsDisplayed()
            compose.onNodeWithText("4 rakaat, 6 min 20 s").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Answered by you").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h3200dp-420dpi")
    fun aPrayerSeenFromTheFrontHasItsBackEstimatedAndNothingElseOfTheRuku() {
        Store.open(context)
        Store.add(context, Samples.fromTheFront(System.currentTimeMillis() - 60_000))
        open("en-review-front") {
            compose.onNodeWithText("3 rakaat, 4 min 5 s").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("4 min 5 s").assertIsDisplayed()
            compose.onNodeWithText("From the takbir. The salam wasn't seen, so the time runs to when counting stopped.").assertIsDisplayed()
            // What wasn't seen, each on its own line under its rakaa.
            compose.onNodeWithText("No ruku seen").assertIsDisplayed()
            compose.onNodeWithText("No sitting for the first tashahhud").assertIsDisplayed()
            compose.onNodeWithText("Only one sujud seen").assertIsDisplayed()
            compose.onNodeWithText("No salam seen").assertIsDisplayed()
            compose.onNodeWithText("Rakaa 1, back in ruku").assertIsDisplayed()
            repeat(3) { compose.onAllNodesWithText("Each part")[0].performClick() }
            compose.waitForIdle()
            // The two rukus that were seen are drawn, and said to be estimates.
            compose.onNodeWithText("Your ruku").assertIsDisplayed()
            compose.onNodeWithText("Seen from the front, so each angle is an estimate.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Your ruku in rakaa 1, drawn from the side").assertIsDisplayed()
            compose.onNodeWithContentDescription("Your ruku in rakaa 3, drawn from the side").assertIsDisplayed()
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Your ruku in rakaa 2, drawn from the side")).assertCountEquals(0)
            // The first bowed short of level; the third was level, under its drawing and in its rakaa.
            compose.onNodeWithText("About 38°").assertIsDisplayed()
            compose.onAllNodesWithText("About 38° above level. Bow further.").assertCountEquals(2)
            compose.onAllNodesWithText("Level").assertCountEquals(2)
            // Where the lips were seen moving for a second or more it is said, under the standing and the last tashahhud.
            compose.onNodeWithText("Lips seen moving for 21 s").assertIsDisplayed()
            compose.onNodeWithText("Lips seen moving for 18 s").assertIsDisplayed()
            compose.onAllNodes(androidx.compose.ui.test.hasText("Lips seen moving", substring = true)).assertCountEquals(2)
            // The knees, the head and the hands aren't spoken of at all.
            for (name in listOf("Knees", "Head", "Hands")) compose.onAllNodesWithText(name).assertCountEquals(0)
            // The two rukus, and the first rakaa's second sujud.
            compose.onAllNodesWithText("Still for 2.1 s").assertCountEquals(3)
            // The second rakaa's ruku, the third's second sujud, the first tashahhud and the salam.
            compose.onAllNodesWithText("Not seen").assertCountEquals(4)
            compose.onNodeWithText("Sat for 24 s").assertIsDisplayed()
            // Each part says whether it is a rukn or a sunnah, in the list and on its own line.
            compose.onAllNodesWithText("Sunnah").assertCountEquals(5)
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
            compose.onNodeWithText("Every rakaa had its ruku and its two sujud.").assertIsDisplayed()
            compose.onNodeWithText("From the takbir to the salam.").assertIsDisplayed()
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
            compose.onNodeWithText("4 rakaat, 6 min 20 s").performClick()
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
    @Config(qualifiers = "ar-rLB-w411dp-h4400dp-420dpi")
    fun aPrayerLookedBackAtInArabic() {
        counted()
        open("ar-review") {
            compose.onNodeWithText("٧ ملاحظات").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("ركوعك").assertIsDisplayed()
            compose.onNodeWithText("أين ذهب الوقت").assertIsDisplayed()
            compose.onNodeWithText("الركعة ١").assertIsDisplayed()
            compose.onNodeWithText("٦ د ٢٠ ث").assertIsDisplayed()
            compose.onNodeWithText("من تكبيرة الإحرام إلى التسليم.").assertIsDisplayed()
            compose.onNodeWithText("لم ترها الكاميرا").assertIsDisplayed()
            compose.onNodeWithText("أعلى من المستوى بـ ٢٧°. انحنِ أكثر.").assertIsDisplayed()
            compose.onNodeWithText("بلا طمأنينة. سكون ٠٫٦ ث فقط.").assertIsDisplayed()
            assertTrue(startsFromTheRight("الركعة ١"))
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theFirstPageInTheDark() {
        counted()
        open("en-home-dark") { compose.onNodeWithText("Start counting").assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h4400dp-night-420dpi")
    fun aPrayerLookedBackAtInTheDark() {
        counted()
        open("en-review-dark") {
            compose.onNodeWithText("4 rakaat, 6 min 20 s").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Rakaa 1").assertIsDisplayed()
            compose.onNodeWithText("No sitting between the two sujud").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Did you sit up between the two sujud?").assertIsDisplayed()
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
