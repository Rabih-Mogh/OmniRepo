package app.rakaat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.camera.Live
import app.rakaat.core.Body
import app.rakaat.core.Hint
import app.rakaat.core.Point
import app.rakaat.core.Posture
import app.rakaat.ui.RakaatTheme
import app.rakaat.ui.SessionContent
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The counting screen as it is while getting into view and while counting, with a grey
 * square standing in for the camera, which the JVM hasn't got. Saves a picture of each
 * to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var flipped = 0
    private var finished = 0

    /** A body standing side-on in a picture 480 by 640, as the camera would give it. */
    private val standing = Body(
        nose = Point(196f, 196f, 0.9f), ear = Point(178f, 194f), shoulder = Point(170f, 236f),
        elbow = Point(172f, 296f), wrist = Point(180f, 346f), hip = Point(170f, 330f),
        knee = Point(170f, 404f), ankle = Point(170f, 478f), heel = Point(158f, 488f), toe = Point(206f, 488f),
    )

    private fun show(view: Live.View, picture: String) {
        compose.setContent {
            RakaatTheme {
                SessionContent(
                    view = view,
                    mirrored = false,
                    camera = { Box(Modifier.fillMaxSize().background(Color(0xFF6B7078))) },
                    onFlip = { flipped++ },
                    onFinish = { finished++ },
                )
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun gettingIntoViewSaysWhatIsInTheWay() {
        show(Live.View(hint = Hint.NO_ROOM, seeing = true, body = standing, width = 480f, height = 640f), "en-framing")
        compose.onNodeWithText("Leave room in front").assertIsDisplayed()
        compose.onNodeWithText("Sujud has to fit in the picture. Move the phone back, or turn it on its side.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Use the other camera").performClick()
        assertEquals(1, flipped)
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun standingReadyCountsDownToTheStart() {
        show(Live.View(hint = Hint.GOOD, ready = 0.6f, seeing = true, body = standing, width = 480f, height = 640f), "en-framing-ready")
        compose.onNodeWithText("Hold still").assertIsDisplayed()
        compose.onNodeWithText("Counting starts in a moment.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun nobodyInView() {
        show(Live.View(), "en-framing-nobody")
        compose.onNodeWithText("Step into view").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theCountFillsTheScreen() {
        show(Live.View(counting = true, count = 2, posture = Posture.BOWING, seeing = true), "en-counting")
        compose.onNodeWithContentDescription("2 rakaat").assertIsDisplayed()
        compose.onNodeWithText("rakaat").assertIsDisplayed()
        compose.onNodeWithText("Ruku").assertIsDisplayed()
        compose.onNodeWithText("Finish").performClick()
        assertEquals(1, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun beforeTheFirstRakaaAndWithTheBodyOutOfSight() {
        show(Live.View(counting = true, count = 0, posture = Posture.STANDING, seeing = false), "en-counting-unseen")
        compose.onNodeWithContentDescription("0 rakaat").assertIsDisplayed()
        compose.onNodeWithText("Can't see you").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun twoFiguresStillFit() {
        show(Live.View(counting = true, count = 11, posture = Posture.SITTING, seeing = true), "en-counting-eleven")
        compose.onNodeWithContentDescription("11 rakaat").assertIsDisplayed()
        compose.onNodeWithText("Sitting").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun theCountWithThePhoneOnItsSide() {
        show(Live.View(counting = true, count = 3, posture = Posture.PROSTRATING, seeing = true), "en-counting-land")
        compose.onNodeWithContentDescription("3 rakaat").assertIsDisplayed()
        compose.onNodeWithText("Finish").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun inArabic() {
        show(Live.View(counting = true, count = 1, posture = Posture.PROSTRATING, seeing = true), "ar-counting")
        compose.onNodeWithText("سجود").assertIsDisplayed()
        compose.onNodeWithText("ركعة").assertIsDisplayed()
        compose.onNodeWithText("إنهاء").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun gettingIntoViewInArabic() {
        show(Live.View(hint = Hint.FACE_ON, seeing = true, body = standing, width = 480f, height = 640f), "ar-framing")
        compose.onNodeWithText("اجعل جانبك نحو الهاتف").assertIsDisplayed()
    }

    @Test
    fun aCountThatNeverBeganLeavesNoPrayer() {
        Live.begin()
        Live.see(0, null)
        assertEquals(Hint.NOBODY, Live.view.value.hint)
        assertNull(Live.end())
        // Nothing is listening once it has ended.
        Live.see(50, null)
        assertNull(Live.end())
    }
}
