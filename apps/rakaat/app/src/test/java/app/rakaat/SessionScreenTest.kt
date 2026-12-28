package app.rakaat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.camera.Live
import app.rakaat.camera.Scene
import app.rakaat.camera.Trace
import app.rakaat.core.Tape
import app.rakaat.core.Grey
import app.rakaat.data.Store
import app.rakaat.core.Joint
import app.rakaat.core.Lesson
import app.rakaat.core.Pose
import app.rakaat.core.Hint
import app.rakaat.core.Point
import app.rakaat.core.Check
import app.rakaat.core.Posture
import app.rakaat.core.Steps
import app.rakaat.core.hint
import app.rakaat.pose.Model
import app.rakaat.ui.ModelContent
import app.rakaat.ui.RakaatTheme
import app.rakaat.ui.SessionContent
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    private var asked = 0
    private var skipped = 0
    private var read = 0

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

    /** The same body nearer the camera, its feet almost at the foot of the picture: no room there for the sujud. */
    private val near: Pose = run {
        fun down(side: Map<Joint, Point>) = side.mapValues { (_, point) -> point.copy(y = point.y + 84f) }
        Pose(480f, 640f, standing.nose.copy(y = standing.nose.y + 84f), down(standing.left), down(standing.right))
    }

    /** The same body sat on its heels. */
    private val sitting: Pose = run {
        fun side(out: Float) = mapOf(
            Joint.EAR to Point(240f + out * 16f, 318f, 0.9f), Joint.SHOULDER to Point(240f + out * 46f, 376f, 0.9f),
            Joint.ELBOW to Point(240f + out * 58f, 440f, 0.9f), Joint.WRIST to Point(240f + out * 40f, 486f, 0.9f),
            Joint.HIP to Point(240f + out * 30f, 492f, 0.9f), Joint.KNEE to Point(240f + out * 44f, 512f, 0.9f),
            Joint.ANKLE to Point(240f + out * 30f, 520f, 0.9f), Joint.HEEL to Point(240f + out * 30f, 522f, 0.9f),
            Joint.TOE to Point(240f + out * 34f, 526f, 0.9f),
        )
        Pose(480f, 640f, Point(240f, 324f, 0.9f), side(1f), side(-1f))
    }

    private fun show(seen: Live.View, picture: String, lips: Boolean = false, mat: Boolean = false) {
        // While counting the camera's picture is in the corner, with the body drawn over it.
        val body = if (seen.posture == Posture.SITTING || seen.tashahhud) sitting else standing
        val view = if (seen.counting && seen.seeing && seen.pose == null) seen.copy(pose = body) else seen
        compose.setContent {
            RakaatTheme {
                SessionContent(
                    view = view,
                    mirrored = false,
                    // A wall and a floor, standing in for the room.
                    camera = {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxWidth().weight(0.74f).background(Color(0xFF7B8089)))
                            Box(Modifier.fillMaxWidth().weight(0.26f).background(Color(0xFF5A5F68)))
                        }
                    },
                    onFlip = { flipped++ },
                    onFinish = { finished++ },
                    onPrayers = { asked++ },
                    onSkip = { skipped++ },
                    onReading = { read++ },
                    lips = lips,
                    mat = mat,
                )
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun gettingIntoViewSaysWhatIsInTheWay() {
        // The body the picture is drawn from is one the rule itself says has no room.
        assertEquals(Hint.NO_ROOM, near.hint())
        show(Live.View(hint = Hint.NO_ROOM, seeing = true, pose = near), "en-framing")
        compose.onNodeWithText("Leave room for sujud").assertIsDisplayed()
        compose.onNodeWithText("Move the phone back until you are clear of the hatched part.").assertIsDisplayed()
        // The room the sujud needs is drawn on the picture.
        compose.onNodeWithContentDescription("The part of the picture to stand clear of, so that the sujud fits in it").assertIsDisplayed()
        // What the count goes by is only said once nothing is in the way.
        compose.onAllNodes(hasText("Going by", substring = true)).assertCountEquals(0)
        compose.onNodeWithContentDescription("Use the other camera").performClick()
        assertEquals(1, flipped)
        // How it reads is a press away, and ends nothing.
        compose.onNodeWithText("Reading").performClick()
        assertEquals(1, read)
        // The way to the prayers counted before, which ends nothing.
        compose.onNodeWithText("Earlier prayers").performClick()
        assertEquals(1, asked)
        assertEquals(0, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPositionNotBelievedYetIsAskedBesideTheCamerasPicture() {
        show(
            Live.View(counting = true, takbir = true, seeing = true, steps = Steps(stood = true), elapsedMs = 9_000, reading = Posture.BOWING, sure = 0.45f),
            "en-count-reading",
        )
        // The count hasn't moved on: it is still the standing, and the bow is a question.
        compose.onNodeWithText("Bowing?").assertIsDisplayed()
        compose.onNodeWithText("Standing").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNothingInDoubtNothingIsAsked() {
        show(Live.View(counting = true, takbir = true, seeing = true, steps = Steps(stood = true), elapsedMs = 9_000), "en-count-sure")
        for (word in listOf("Standing?", "Bowing?", "Prostrating?", "Sitting?")) compose.onAllNodesWithText(word).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun theQuestionInArabic() {
        show(
            Live.View(counting = true, takbir = true, seeing = true, steps = Steps(stood = true), elapsedMs = 9_000, reading = Posture.BOWING, sure = 0.45f),
            "ar-count-reading",
        )
        compose.onNodeWithText("ركوع؟").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun showingThePositionsSaysWhichIsWaitedForAndCanBeSkipped() {
        show(
            Live.View(hint = Hint.GOOD, ready = 1f, seeing = true, pose = standing, teaching = true, step = Lesson.Step.BOW, held = 0.6f, shown = 1),
            "en-teach-bow",
        )
        compose.onNodeWithText("Bow, and hold").assertIsDisplayed()
        compose.onNodeWithText("So it knows how your ruku looks from where the phone is.").assertIsDisplayed()
        // The way out is to leave it off, not the list of prayers.
        compose.onAllNodesWithText("Earlier prayers").assertCountEquals(0)
        compose.onNodeWithText("Skip").performClick()
        assertEquals(1, skipped)
        assertEquals(0, asked)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun beforeTheBodyHasStoodReadyShowingThePositionsSaysWhatIsInTheWay() {
        show(Live.View(hint = Hint.CUT_OFF, seeing = true, pose = standing, teaching = true), "en-teach-framing")
        compose.onNodeWithText("Head to feet").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPositionWaitedForTooLongSaysWhatIsInTheWay() {
        show(
            Live.View(hint = Hint.GOOD, ready = 1f, seeing = true, pose = standing, teaching = true, step = Lesson.Step.BOW, stuck = true, shown = 1),
            "en-teach-stuck",
        )
        compose.onNodeWithText("It can't tell this from the one before. Stand the phone a little to one side and start again, or skip.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun showingThePositionsInArabic() {
        show(
            Live.View(hint = Hint.GOOD, ready = 1f, seeing = true, pose = sitting, teaching = true, step = Lesson.Step.SIT, held = 0.3f, shown = 3),
            "ar-teach-sit",
        )
        compose.onNodeWithText("اجلس واثبت").assertIsDisplayed()
        compose.onNodeWithText("تخطَّ").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun onceThePositionsWereShownThePageThatWaitsForTheTakbirSaysSo() {
        show(Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing, taught = true), "en-framing-taught")
        compose.onNodeWithText("Reading by the positions you showed it.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun standingReadyCountsDownToTheStart() {
        show(Live.View(hint = Hint.GOOD, ready = 0.6f, seeing = true, pose = standing), "en-framing-ready")
        compose.onNodeWithText("Hold still").assertIsDisplayed()
        compose.onNodeWithText("Getting ready.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideThePanelStandsBesideThePicture() {
        // The same body in a picture that is wider than it is tall, as the camera gives it on its side.
        fun turned(point: Point) = point.copy(x = point.x * 0.75f + 140f, y = point.y * 0.75f)
        val pose = Pose(640f, 480f, turned(standing.nose), standing.left.mapValues { turned(it.value) }, standing.right.mapValues { turned(it.value) })
        show(Live.View(hint = Hint.GOOD, seeing = true, ready = 1f, poised = true, pose = pose), "en-framing-land", lips = true, mat = true)
        compose.onNodeWithText("Ready").assertIsDisplayed()
        compose.onNodeWithText("Raise your hands to begin.").assertIsDisplayed()
        compose.onNodeWithText("Going by your body and your lips. No mat seen.").assertIsDisplayed()
        compose.onNodeWithText("Reading").assertIsDisplayed()
        compose.onNodeWithText("Earlier prayers").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideWithNobodyInView() {
        show(Live.View(), "en-framing-nobody-land")
        compose.onNodeWithText("Step into view").assertIsDisplayed()
        compose.onNodeWithText("The camera is read on the phone. Nothing is recorded or sent.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun allReadyWaitsForTheTakbir() {
        show(Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing), "en-framing-poised")
        compose.onNodeWithText("Ready").assertIsDisplayed()
        compose.onNodeWithText("Raise your hands to begin.").assertIsDisplayed()
        // With the lips and the mat switched off, the body is all the count goes by.
        compose.onNodeWithText("Going by your body.").assertIsDisplayed()
        // The room for sujud is only drawn while it is what is in the way.
        compose.onAllNodes(hasContentDescription("The part of the picture to stand clear of, so that the sujud fits in it")).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whatTheCountGoesByIsSaidOnceAllIsReady() {
        val ready = Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing)
        show(ready, "en-framing-going-lips", lips = true)
        compose.onNodeWithText("Going by your body and your lips.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aMatLookedForAndNotSeenIsSaid() {
        val ready = Live.View(hint = Hint.GOOD, ready = 0.4f, seeing = true, pose = standing)
        show(ready, "en-framing-going-no-mat", lips = true, mat = true)
        compose.onNodeWithText("Hold still").assertIsDisplayed()
        compose.onNodeWithText("Going by your body and your lips. No mat seen.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aMatLookedForAndNotSeenWithTheLipsOffIsSaid() {
        val ready = Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing)
        show(ready, "en-framing-going-body-no-mat", mat = true)
        compose.onNodeWithText("Going by your body. No mat seen.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun allReadyInArabic() {
        show(Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing), "ar-framing-poised")
        compose.onNodeWithText("جاهز").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun nobodyInView() {
        show(Live.View(), "en-framing-nobody")
        compose.onNodeWithText("Step into view").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theNextRakaaIsPartedFromTheOneEnding() {
        val whole = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true)
        // In the first rakaa's second sujud, with the second one's standing to come.
        show(
            Live.View(counting = true, count = 1, posture = Posture.PROSTRATING, seeing = true, takbir = true, steps = whole, elapsedMs = 58_000),
            "en-counting-parted-next",
        )
        compose.onNodeWithText("Second sujud").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-420dpi")
    fun theNumbersStandOverTheirOwnRakaaInArabicToo() {
        val whole = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true)
        show(
            Live.View(counting = true, count = 1, posture = Posture.STANDING, seeing = true, takbir = true, steps = Steps(stood = true), finished = whole, elapsedMs = 64_000),
            "ar-counting-parted",
        )
        compose.onNodeWithContentDescription("الركعة ٢").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRakaaIsPartedFromTheOneBeforeIt() {
        val whole = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true)
        show(
            Live.View(counting = true, count = 1, posture = Posture.STANDING, seeing = true, takbir = true, steps = Steps(stood = true), finished = whole, elapsedMs = 64_000),
            "en-counting-parted",
        )
        compose.onNodeWithText("Standing").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theThirdRakaaIsPartedFromTheTashahhud() {
        val whole = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true)
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.STANDING, seeing = true, takbir = true, tashahhud = true,
                steps = Steps(stood = true), finished = whole, elapsedMs = 171_000,
            ),
            "en-counting-parted-tashahhud",
        )
        compose.onNodeWithText("Standing").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-420dpi")
    fun partedInArabic() {
        val whole = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true)
        show(
            Live.View(counting = true, count = 1, posture = Posture.STANDING, seeing = true, takbir = true, steps = Steps(stood = true), finished = whole, elapsedMs = 64_000),
            "ar-counting-parted",
        )
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theCountFillsTheScreen() {
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.BOWING, seeing = true, takbir = true, tashahhud = true,
                steps = Steps(stood = true), finished = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true), elapsedMs = 247_300,
            ),
            "en-counting",
        )
        compose.onNodeWithContentDescription("Rakaa 3").assertIsDisplayed()
        // How long the prayer has taken so far, as a clock counts it.
        compose.onNodeWithText("4:07").assertIsDisplayed()
        compose.onNodeWithText("Ruku").assertIsDisplayed()
        compose.onNodeWithText("Finish").performClick()
        assertEquals(1, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theStepsOfTheRakaaLightUpAndAMissedRukuIsSaid() {
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.SITTING, seeing = true,
                takbir = true, steps = Steps(ruku = true, sujud = 1, sat = true, stood = true, rose = true),
                shortRakaa = 2, short = listOf(Check.RUKU), elapsedMs = 191_000,
            ),
            "en-counting-steps",
        )
        // The part the body is in is named under the row, in a word that reads from afar.
        compose.onNodeWithText("Sitting").assertIsDisplayed()
        // What was missed, and under it which rakaa, the two read as one sentence.
        compose.onNodeWithText("No ruku").assertIsDisplayed()
        compose.onNodeWithText("in rakaa 2").assertIsDisplayed()
        compose.onNode(hasText("No ruku") and hasText("in rakaa 2")).assertIsDisplayed()
        // The rakaa is no longer a small line over it.
        compose.onAllNodesWithText("Rakaa 2").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRakaaJustOverKeepsItsBlocksWithWhatWasMissedMarked() {
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.SITTING, seeing = true,
                takbir = true, finished = Steps(ruku = false, sujud = 2, sat = true, stood = true),
                shortRakaa = 2, short = listOf(Check.RUKU),
            ),
            "en-counting-missed",
        )
        compose.onNodeWithText("Tashahhud").assertIsDisplayed()
        compose.onNodeWithText("No ruku").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun aMissedSittingInArabic() {
        show(
            Live.View(
                counting = true, count = 3, posture = Posture.STANDING, seeing = true,
                takbir = true, finished = Steps(ruku = true, sujud = 2, sat = false, stood = true, rose = true),
                shortRakaa = 3, short = listOf(Check.SIT), elapsedMs = 305_000,
            ),
            "ar-counting-missed",
        )
        compose.onNodeWithText("٥:٠٥").assertIsDisplayed()
        compose.onNodeWithText("في الركعة ٣").assertIsDisplayed()
        compose.onNodeWithText("بلا جلوس بين السجدتين").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun nothingOfTheRakaaSeenYet() {
        show(Live.View(counting = true, count = 1, posture = Posture.STANDING, seeing = true), "en-counting-start")
        compose.onNodeWithText("Standing").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theTakbirAloneBeginsThePrayer() {
        show(
            Live.View(counting = true, count = 0, posture = Posture.STANDING, seeing = true, takbir = true, steps = Steps(stood = true), elapsedMs = 12_000),
            "en-counting-takbir",
        )
        compose.onNodeWithContentDescription("Rakaa 1").assertIsDisplayed()
        compose.onNodeWithText("Standing").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun sittingOnAfterTheSecondRakaaIsTheTashahhud() {
        show(
            Live.View(
                counting = true, count = 2, posture = Posture.SITTING, seeing = true, takbir = true, tashahhud = true,
                finished = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true), elapsedMs = 214_000,
            ),
            "en-counting-tashahhud",
        )
        compose.onNodeWithText("Tashahhud").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aFourWithoutItsFirstTashahhudIsSaid() {
        show(
            Live.View(
                counting = true, count = 3, posture = Posture.BOWING, seeing = true, takbir = true,
                steps = Steps(ruku = true, stood = true), shortRakaa = 2, short = listOf(Check.TASHAHHUD_1), elapsedMs = 301_000,
            ),
            "en-counting-no-tashahhud",
        )
        compose.onNodeWithText("in rakaa 2").assertIsDisplayed()
        compose.onNodeWithText("No first tashahhud").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePrayerEndedAtItsSalamStaysOnTheScreen() {
        show(
            Live.View(
                counting = true, count = 4, posture = Posture.SITTING, seeing = true, endedMs = 380_000, ended = 1,
                takbir = true, tashahhud = true, salam = true, finished = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true),
            ),
            "en-counting-ended",
        )
        compose.onNodeWithContentDescription("Rakaa 4").assertIsDisplayed()
        compose.onNodeWithText("Prayer ended").assertIsDisplayed()
        compose.onNodeWithText("6 min 20 s").assertIsDisplayed()
        compose.onNodeWithText("Salam").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun theStepsWithThePhoneOnItsSide() {
        show(
            Live.View(
                counting = true, count = 3, posture = Posture.PROSTRATING, seeing = true,
                takbir = true, steps = Steps(ruku = true, sujud = 2, sat = false, stood = true, rose = true),
                shortRakaa = 1, short = listOf(Check.SUJUD_2), elapsedMs = 127_000,
            ),
            "en-counting-steps-land",
        )
        // What was missed is said over the figures, and the clock and the way out stand under the camera's picture.
        compose.onNodeWithText("in rakaa 1").assertIsDisplayed()
        compose.onNodeWithText("One sujud only").assertIsDisplayed()
        compose.onNodeWithText("2:07").assertIsDisplayed()
        compose.onNodeWithText("Second sujud").assertIsDisplayed()
        compose.onNodeWithText("Finish").performClick()
        assertEquals(1, finished)
        // The number stands beside the row, once, and is still what a screen reader is told of the row.
        compose.onNodeWithContentDescription("Rakaa 3").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideAPositionNotBelievedYetIsAskedOverTheFigures() {
        show(
            Live.View(counting = true, count = 1, takbir = true, seeing = true, steps = Steps(stood = true), elapsedMs = 69_000, reading = Posture.BOWING, sure = 0.45f),
            "en-count-reading-land",
        )
        compose.onNodeWithText("Bowing?").assertIsDisplayed()
        compose.onNodeWithText("Standing").assertIsDisplayed()
        compose.onNodeWithText("1:09").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideThePrayerEndedStaysOnTheScreen() {
        show(
            Live.View(
                counting = true, count = 4, posture = Posture.SITTING, seeing = true, endedMs = 380_000, ended = 1,
                takbir = true, tashahhud = true, salam = true, finished = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true),
            ),
            "en-counting-ended-land",
        )
        compose.onNodeWithContentDescription("Rakaa 4").assertIsDisplayed()
        compose.onNodeWithText("Prayer ended").assertIsDisplayed()
        compose.onNodeWithText("6 min 20 s").assertIsDisplayed()
        compose.onNodeWithText("Salam").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w891dp-h411dp-land-420dpi")
    fun onItsSideInArabic() {
        show(
            Live.View(
                counting = true, count = 3, posture = Posture.STANDING, seeing = true,
                takbir = true, finished = Steps(ruku = true, sujud = 2, sat = false, stood = true, rose = true),
                shortRakaa = 2, short = listOf(Check.SIT), elapsedMs = 305_000,
            ),
            "ar-counting-land",
        )
        compose.onNodeWithText("٥:٠٥").assertIsDisplayed()
        compose.onNodeWithText("في الركعة ٢").assertIsDisplayed()
        compose.onNodeWithText("بلا جلوس بين السجدتين").assertIsDisplayed()
        compose.onNodeWithContentDescription("الركعة ٣").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun beforeTheFirstRakaaAndWithTheBodyOutOfSight() {
        show(Live.View(counting = true, count = 0, posture = Posture.STANDING, seeing = false), "en-counting-unseen")
        compose.onNodeWithContentDescription("Rakaa 1").assertIsDisplayed()
        compose.onNodeWithText("Can't see you").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun twoFiguresStillFit() {
        show(Live.View(counting = true, count = 11, posture = Posture.SITTING, seeing = true), "en-counting-eleven")
        compose.onNodeWithContentDescription("Rakaa 11").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun theCountWithThePhoneOnItsSide() {
        show(Live.View(counting = true, count = 3, posture = Posture.PROSTRATING, seeing = true), "en-counting-land")
        compose.onNodeWithContentDescription("Rakaa 3").assertIsDisplayed()
        compose.onNodeWithText("Finish").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun inArabic() {
        show(
            Live.View(
                counting = true, count = 1, posture = Posture.PROSTRATING, seeing = true, takbir = true,
                steps = Steps(ruku = true, sujud = 1, stood = true, rose = true), elapsedMs = 95_000,
            ),
            "ar-counting",
        )
        compose.onNodeWithContentDescription("الركعة ٢").assertIsDisplayed()
        compose.onNodeWithText("إنهاء").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun gettingIntoViewInArabic() {
        show(Live.View(hint = Hint.NO_ROOM, seeing = true, pose = near), "ar-framing")
        compose.onNodeWithText("اترك مساحة للسجود").assertIsDisplayed()
        compose.onNodeWithText("أبعِد الهاتف حتى تخرج من الجزء المخطَّط.").assertIsDisplayed()
        compose.onNodeWithText("القراءة").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePageClosesItselfOnceThePrayerIsOverAndNobodyIsLeft() {
        show(Live.View(counting = true, count = 2, posture = Posture.SITTING, endedMs = 200_000, ended = 1, salam = true, left = true), "en-counting-left")
        assertEquals(1, finished)
    }

    private fun download(state: Model.State, picture: String) {
        compose.setContent {
            RakaatTheme { ModelContent(state, onRetry = { flipped++ }, onCancel = { finished++ }) }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theFirstTimeSaysWhatIsBeingDownloadedAndHowFarItIs() {
        download(Model.State.Downloading(0.43f), "en-model")
        compose.onNodeWithText("One download first").assertIsDisplayed()
        compose.onNodeWithText("To read your positions from the camera, Rakaat needs a 6 MB file that isn't part of the app. It is fetched once and kept on the phone.").assertIsDisplayed()
        compose.onNodeWithText("43%").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, finished)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aDownloadThatStoppedCanBeTriedAgain() {
        download(Model.State.Failed(Model.Why.Offline, "UnknownHostException: storage.googleapis.com"), "en-model-failed")
        compose.onNodeWithText("The download stopped").assertIsDisplayed()
        compose.onNodeWithText("Is the phone online? It carries on from where it stopped.").assertIsDisplayed()
        // What the phone said, for telling what went wrong.
        compose.onNodeWithText("UnknownHostException: storage.googleapis.com").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, flipped)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aFileThatArrivedAndCannotBeOpenedIsNotBlamedOnTheConnection() {
        download(Model.State.Failed(Model.Why.Unusable, "IOException: Not a zip: no end record."), "en-model-unusable")
        compose.onNodeWithText("The file couldn't be opened").assertIsDisplayed()
        compose.onNodeWithText("It arrived whole, but the phone couldn't unpack it. Trying again doesn't fetch it a second time.").assertIsDisplayed()
        compose.onNodeWithText("IOException: Not a zip: no end record.").assertIsDisplayed()
        compose.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun aFileThatCannotBeOpenedInArabic() {
        download(Model.State.Failed(Model.Why.Unusable), "ar-model-unusable")
        compose.onNodeWithText("تعذّر فتح الملف").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun theDownloadInArabic() {
        download(Model.State.Downloading(0.43f), "ar-model")
        compose.onNodeWithText("تنزيل واحد أولاً").assertIsDisplayed()
        compose.onNodeWithText("٤٣٪").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun theDownloadWithThePhoneOnItsSide() {
        download(Model.State.Downloading(0.8f), "en-model-land")
        compose.onNodeWithText("80%").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun lipsSeenMovingAreDotsInTheBubbleAndSaidToWhoeverCantSeeThem() {
        show(
            Live.View(counting = true, takbir = true, seeing = true, steps = Steps(stood = true), elapsedMs = 9_000, speaking = true),
            "en-count-lips",
        )
        compose.onNodeWithText("Standing").assertIsDisplayed()
        // The dots are in the picture; a screen reader is told in words.
        compose.onNodeWithContentDescription("Rakaa 1, Lips moving").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun lipsNotSeenMovingSayNothing() {
        show(Live.View(counting = true, takbir = true, seeing = true, steps = Steps(stood = true), elapsedMs = 9_000), "en-count-lips-still")
        compose.onAllNodesWithContentDescription("Lips moving", substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Rakaa 1").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun lipsSeenMovingInArabic() {
        show(
            Live.View(counting = true, count = 2, posture = Posture.SITTING, tashahhud = true, seeing = true, takbir = true, elapsedMs = 190_000, speaking = true),
            "ar-count-lips",
        )
        compose.onNodeWithContentDescription("الشفتان تتحرّكان", substring = true).assertIsDisplayed()
    }

    /** A mat lying on the floor of the picture, the body standing on its far end. */
    private val mat = listOf(Point(190f, 500f), Point(290f, 500f), Point(330f, 628f), Point(150f, 628f))

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theMatMadeOutIsDrawnWhereItLiesWhileWaitingForTheTakbir() {
        show(
            Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing, mat = mat, matWide = 480f, matTall = 640f),
            "en-framing-mat",
            lips = true,
            mat = true,
        )
        compose.onNodeWithContentDescription("The prayer mat as it was made out").assertIsDisplayed()
        compose.onNodeWithText("Going by your body, your lips and the mat.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aSujudToldByTheMatFillsItInTheCamerasPicture() {
        show(
            Live.View(
                counting = true, count = 0, posture = Posture.PROSTRATING, seeing = true, takbir = true,
                steps = Steps(ruku = true, stood = true, rose = true, sujud = 1), elapsedMs = 41_000,
                mat = mat, matWide = 480f, matTall = 640f, byMat = true,
            ),
            "en-count-mat",
        )
        compose.onNodeWithContentDescription("The prayer mat as it was made out").assertIsDisplayed()
        compose.onNodeWithText("First sujud").assertIsDisplayed()
    }

    @Test
    fun noMatIsDrawnUntilOneIsMadeOut() {
        show(Live.View(hint = Hint.GOOD, ready = 1f, poised = true, seeing = true, pose = standing), "en-framing-no-mat")
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("The prayer mat as it was made out")).assertCountEquals(0)
    }

    /** A picture with nothing in it to make a face or a mat out of, that counts how often it is looked at. */
    private class Blank : Scene {
        var faces = 0
        var greys = mutableListOf<Int>()
        override fun face(): FloatArray? {
            faces++
            return null
        }

        override fun grey(wide: Int): Grey {
            greys += wide
            return Grey(wide, wide * 4 / 3, ByteArray(wide * (wide * 4 / 3)) { 120 })
        }
    }

    @Test
    fun thePictureIsLookedAtForLipsAndAMatOnlyWhileTheyAreSwitchedOn() {
        val context: android.content.Context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        Store.open(context)
        try {
            Store.watchLips(context, true)
            Store.useMat(context, true)
            Live.begin()
            val on = Blank()
            for (i in 0 until 300) Live.see(i * 33L, standing, on)
            // The lips are looked for in every picture. The mat is looked for a few times
            // at most, in a larger copy, and with none found nothing more is asked of the picture.
            assertEquals(300, on.faces)
            assertEquals(4, on.greys.size)
            assertTrue(Live.view.value.poised)
            assertTrue(on.greys.all { it == 180 })
            assertNull(Live.view.value.mat)
            assertFalse(Live.view.value.speaking)
            Live.end()

            Store.watchLips(context, false)
            Store.useMat(context, false)
            Live.begin()
            val off = Blank()
            for (i in 0 until 150) Live.see(i * 33L, standing, off)
            assertEquals(0, off.faces)
            assertTrue(off.greys.isEmpty())
            Live.end()
        } finally {
            Store.watchLips(context, true)
            Store.useMat(context, true)
        }
    }

    /** The standing body further off, so that the floor in front of its feet is in the picture. */
    private val further: Pose = run {
        fun move(point: Point) = point.copy(x = 240f + (point.x - 240f) * 0.8f, y = 120f + (point.y - 156f) * 0.8f)
        Pose(480f, 640f, move(standing.nose), standing.left.mapValues { move(it.value) }, standing.right.mapValues { move(it.value) })
    }

    /**
     * The room as a level camera with a phone's lens sees it, 480 by 640: a wall, a light
     * floor, and a dark mat on it under the body's feet reaching toward the camera. With
     * [covered], something light lies over the mat's head end.
     */
    private class Room(private val covered: Boolean) : Scene {
        override fun face(): FloatArray? = null

        override fun grey(wide: Int): Grey {
            val tall = wide * 4 / 3
            val focal = 0.85f * 640f
            return Grey(wide, tall, ByteArray(wide * tall) { index ->
                val x = (index % wide + 0.5f) * 480f / wide
                val y = (index / wide + 0.5f) * 640f / tall
                if (y <= 322f) return@ByteArray 110
                // Where on the floor this pixel looks, in heights of the camera: ahead of it and to its side.
                val ahead = focal / (y - 320f)
                val across = (x - 240f) * ahead / focal
                when {
                    covered && ahead in 3.93f..4.65f && kotlin.math.abs(across) <= 0.6f -> 215.toByte()
                    ahead in 3.93f..6.34f && kotlin.math.abs(across) <= 0.72f -> 60
                    else -> 170.toByte()
                }
            })
        }
    }

    @Test
    fun aMatUnderTheFeetIsMadeOutDrawnAndItsHeadEndWatched() {
        val context: android.content.Context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        Store.open(context)
        Trace.wanted = true
        try {
            Trace.begin(context)
            Live.begin()
            var at = 0L
            // Standing ready on it: it is looked for, found, and held against how it lies bare.
            repeat(150) { Live.see(at, further, Room(covered = false)); at += 33 }
            val corners = Live.view.value.mat
            assertNotNull(corners)
            assertEquals(4, corners!!.size)
            assertEquals(406f, corners.minOf { it.y }, 14f)
            assertEquals(458f, corners.maxOf { it.y }, 14f)
            assertEquals(140f, corners.minOf { it.x }, 14f)
            assertEquals(340f, corners.maxOf { it.x }, 14f)
            assertEquals(480f, Live.view.value.matWide)
            // The body no longer read and the head end under something: that is what goes to the count.
            repeat(20) { Live.see(at, null, Room(covered = true)); at += 33 }
            // No prayer has begun, so nothing is made of it.
            assertFalse(Live.view.value.byMat)
            Live.end()
            Trace.end(context)

            val frames = Trace.recordings(context).first().file.inputStream().use { Tape.read(it) }
            val found = frames.single { it.mark == Tape.Mark.MAT }
            assertEquals(corners.map { it.x to it.y }, found.mat!!.map { it.x to it.y })
            val pictures = frames.filter { it.mark == null }
            val bare = pictures.filter { it.pose != null }.mapNotNull { it.sight.covered }
            val under = pictures.filter { it.pose == null }.mapNotNull { it.sight.covered }
            assertTrue(bare.isNotEmpty() && bare.all { it < 0.1f })
            assertEquals(20, under.size)
            assertTrue(under.all { it > 0.6f })
        } finally {
            Trace.wanted = false
        }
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
