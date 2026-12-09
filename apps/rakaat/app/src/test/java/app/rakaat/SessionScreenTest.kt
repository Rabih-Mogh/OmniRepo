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
import app.rakaat.core.Joint
import app.rakaat.core.Pose
import app.rakaat.core.Hint
import app.rakaat.core.Point
import app.rakaat.core.Check
import app.rakaat.core.Posture
import app.rakaat.core.Steps
import app.rakaat.ui.RakaatTheme
import app.rakaat.ui.SessionContent
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    /** A body standing facing the camera in a picture 480 by 640, as the camera would give it. */
    private val standing: Pose = run {
        fun side(out: Float) = mapOf(
            Joint.EAR to Point(240f + out * 16f, 150f, 0.9f), Joint.SHOULDER to Point(240f + out * 46f, 208f, 0.9f),
            Joint.ELBOW to Point(240f + out * 56f, 280f, 0.9f), Joint.WRIST to Point(240f + out * 52f, 346f, 0.9f),
            Joint.HIP to Point(240f + out * 28f, 330f, 0.9f), Joint.KNEE to Point(240f + out * 28f, 420f, 0.9f),
            Joint.ANKLE to Point(240f + out * 28f, 508f, 0.9f), Joint.HEEL to Point(240f + out * 28f, 516f, 0.9f),
            Joint.TOE to Point(240f + out * 36f, 524f, 0.9f),
        )
        Pose(480f, 640f, Point(240f, 156f, 0.9f), side(1f), side(-1f))
    }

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
        show(Live.View(hint = Hint.NO_ROOM, seeing = true, pose = standing), "en-framing")
        compose.onNodeWithText("Leave room for sujud").assertIsDisplayed()
        compose.onNodeWithText("It has to fit in the picture. Move the phone further back.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Use the other camera").performClick()
        assertEquals(1, flipped)
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun standingReadyCountsDownToTheStart() {
        show(Live.View(hint = Hint.GOOD, ready = 0.6f, seeing = true, pose = standing), "en-framing-ready")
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
        show(Live.View(counting = true, count = 2, posture = Posture.BOWING, seeing = true, elapsedMs = 247_300), "en-counting")
        compose.onNodeWithContentDescription("2 rakaat").assertIsDisplayed()
        // How long the prayer has taken so far, as a clock counts it.
        compose.onNodeWithText("4:07").assertIsDisplayed()
        compose.onNodeWithContentDescription("Nothing of this rakaa seen yet").assertIsDisplayed()
        compose.onNodeWithText("Finish").performClick()
        assertEquals(1, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theStepsOfTheRakaaLightUpAndAMissedRukuIsSaid() {
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.SITTING, seeing = true,
                steps = Steps(ruku = true, sujud = 1, sat = true), shortRakaa = 2, short = listOf(Check.RUKU), elapsedMs = 191_000,
            ),
            "en-counting-steps",
        )
        compose.onNodeWithContentDescription("Seen of this rakaa so far: Ruku, First sujud, Sitting").assertIsDisplayed()
        compose.onNodeWithText("Rakaa 2").assertIsDisplayed()
        compose.onNodeWithText("No ruku").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRakaaJustOverKeepsItsBlocksWithWhatWasMissedMarked() {
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.SITTING, seeing = true,
                finished = Steps(ruku = false, sujud = 2, sat = true), shortRakaa = 2, short = listOf(Check.RUKU),
            ),
            "en-counting-missed",
        )
        compose.onNodeWithContentDescription("Seen of this rakaa so far: First sujud, Sitting, Second sujud").assertIsDisplayed()
        compose.onNodeWithText("No ruku").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun aMissedSittingInArabic() {
        show(
            Live.View(
                counting = true, count = 3, posture = Posture.STANDING, seeing = true,
                finished = Steps(ruku = true, sujud = 2, sat = false), shortRakaa = 3, short = listOf(Check.SIT), elapsedMs = 305_000,
            ),
            "ar-counting-missed",
        )
        compose.onNodeWithText("٥:٠٥").assertIsDisplayed()
        compose.onNodeWithText("الركعة ٣").assertIsDisplayed()
        compose.onNodeWithText("بلا جلوس بين السجدتين").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun nothingOfTheRakaaSeenYet() {
        show(Live.View(counting = true, count = 1, posture = Posture.STANDING, seeing = true), "en-counting-start")
        compose.onNodeWithContentDescription("Nothing of this rakaa seen yet").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePrayerEndedAtItsSalamStaysOnTheScreen() {
        show(Live.View(counting = true, count = 4, posture = Posture.SITTING, seeing = true, endedMs = 380_000, ended = 1), "en-counting-ended")
        compose.onNodeWithContentDescription("4 rakaat").assertIsDisplayed()
        compose.onNodeWithText("Prayer ended").assertIsDisplayed()
        compose.onNodeWithText("6 min 20 s").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun theStepsWithThePhoneOnItsSide() {
        show(
            Live.View(
                counting = true, count = 3, posture = Posture.PROSTRATING, seeing = true,
                steps = Steps(ruku = true, sujud = 2, sat = false), shortRakaa = 1, short = listOf(Check.SUJUD_2),
            ),
            "en-counting-steps-land",
        )
        compose.onNodeWithText("Rakaa 1").assertIsDisplayed()
        compose.onNodeWithText("One sujud only").assertIsDisplayed()
        compose.onNodeWithText("Finish").assertIsDisplayed()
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
        compose.onNodeWithContentDescription("ركعة واحدة").assertIsDisplayed()
        compose.onNodeWithText("إنهاء").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun gettingIntoViewInArabic() {
        show(Live.View(hint = Hint.NO_ROOM, seeing = true, pose = standing), "ar-framing")
        compose.onNodeWithText("اترك مساحة للسجود").assertIsDisplayed()
    }

    @Test
    fun aCountThatNeverBeganLeavesNoPrayer() {
        Live.begin()
        Live.see(0, null)
        assertEquals(Hint.NOBODY, Live.view.value.hint)
        assertTrue(Live.ended().isEmpty())
        assertTrue(Live.end().isEmpty())
        // Nothing is listening once it has ended.
        Live.see(50, null)
        assertTrue(Live.end().isEmpty())
    }
}
