package app.rakaat

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.camera.Live
import app.rakaat.data.Store
import app.rakaat.ui.App
import app.rakaat.ui.RakaatTheme
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * What the app opens on: the camera once it may use it, with the prayers counted before
 * a press away and the camera a press back; and until then the page that says what the
 * app is for. A wall and a floor stand in for the camera, which the JVM hasn't got.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpensOnTheCameraTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val about = "Counts your rakaat through the camera from your takbir to your salam, and tells you when a part of the prayer was missed."

    /** The models that read the camera's pictures count as on the phone, and two prayers have been counted. */
    @Before
    fun aPhoneThatHasCountedBefore() {
        val dir = File(context.filesDir, "reader").apply { mkdirs() }
        for (name in listOf("pose_detector.tflite", "pose_landmarks_detector.tflite")) File(dir, name).writeBytes(byteArrayOf(1))
        val now = System.currentTimeMillis()
        Store.open(context)
        Live.forget()
        Store.add(context, Samples.two(now - 120_000))
        Store.add(context, Samples.four(now - 60_000))
    }

    private fun allowTheCamera() {
        Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.CAMERA)
    }

    private fun open() {
        compose.setContent {
            RakaatTheme {
                App(
                    camera = { _, _ ->
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxWidth().weight(0.74f).background(Color(0xFF7B8089)))
                            Box(Modifier.fillMaxWidth().weight(0.26f).background(Color(0xFF5A5F68)))
                        }
                    },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun onceItMayUseTheCameraTheAppOpensOnIt() {
        allowTheCamera()
        open()
        // Nothing to press: the camera is on, and says where to stand.
        compose.onNodeWithText("Step into view").assertIsDisplayed()
        compose.onNodeWithText("The camera is read on the phone. Nothing is recorded or sent.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Use the other camera").assertIsDisplayed()
        compose.onAllNodesWithText("Start counting").assertCountEquals(0)
        captureScreenRoboImage("build/screens/en-opens.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePrayersCountedBeforeAreAPressAwayAndTheCameraAPressBack() {
        allowTheCamera()
        open()
        compose.onNodeWithText("Earlier prayers").performClick()
        compose.waitForIdle()
        // The list, without the words about what the app is for: the camera's page says those.
        compose.onNodeWithText("7 things to note").assertIsDisplayed()
        compose.onNodeWithText("Nothing to note").assertIsDisplayed()
        compose.onAllNodesWithText(about).assertCountEquals(0)
        compose.onAllNodesWithText("Step into view").assertCountEquals(0)
        captureScreenRoboImage("build/screens/en-earlier.png")

        compose.onNodeWithText("Start counting").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Step into view").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun backFromTheListIsTheCameraAndAPrayerOpenedFromTheListGoesBackToTheList() {
        allowTheCamera()
        open()
        compose.onNodeWithText("Earlier prayers").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("7 things to note").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Start counting").assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Step into view").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun howItReadsIsAPressFromTheListAndShowingThePositionsGoesToTheCamera() {
        allowTheCamera()
        open()
        compose.onNodeWithText("Earlier prayers").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Reading").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Careful reading").assertIsDisplayed()
        compose.onNodeWithText("Teach it this spot").assertIsDisplayed()
        compose.onNodeWithText("Record the next prayer").assertIsDisplayed()
        compose.onNodeWithText("None yet.").assertIsDisplayed()

        // Back is the list again.
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Start counting").assertIsDisplayed()

        // Showing the positions is done on the camera, and leaving it off leaves the camera as it opens.
        compose.onNodeWithText("Reading").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Start").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Step into view").assertIsDisplayed()
        compose.onNodeWithText("Skip").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Earlier prayers").assertIsDisplayed()
        compose.onAllNodesWithText("Skip").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun howItReadsIsAPressFromTheCameraAndBackIsTheCameraAgain() {
        allowTheCamera()
        open()
        compose.onNodeWithText("Step into view").assertIsDisplayed()
        val kept = Store.prayers.value
        compose.onNodeWithText("Reading").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Careful reading").assertIsDisplayed()
        compose.onNodeWithText("Teach it this spot").assertIsDisplayed()
        // Nothing was being counted, so nothing was kept by leaving the camera.
        assertEquals(kept, Store.prayers.value)

        // Back is the camera, where the phone was stood, and not the list.
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Step into view").assertIsDisplayed()
        compose.onAllNodesWithText("Start counting").assertCountEquals(0)

        // Come to from the list, Back from it is still the list.
        compose.onNodeWithText("Earlier prayers").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Reading").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Start counting").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theSwitchesAreKeptThroughTheAppClosing() {
        allowTheCamera()
        open()
        compose.onNodeWithText("Earlier prayers").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Reading").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Record the next prayer").performClick()
        compose.waitForIdle()
        assertTrue(Store.record.value)
        assertFalse(Store.careful.value)
        Store.open(context)
        assertTrue(Store.record.value)
        Store.recordNext(context, false)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun untilItMayUseTheCameraTheAppOpensOnWhatItIsFor() {
        open()
        compose.onNodeWithText(about).assertIsDisplayed()
        compose.onNodeWithText("Start counting").assertIsDisplayed()
        compose.onAllNodesWithText("Step into view").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun theListInArabic() {
        allowTheCamera()
        open()
        compose.onNodeWithText("صلوات سابقة").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("ابدأ العدّ").assertIsDisplayed()
        captureScreenRoboImage("build/screens/ar-earlier.png")
    }
}
