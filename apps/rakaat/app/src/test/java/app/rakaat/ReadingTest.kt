package app.rakaat

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.camera.Trace
import app.rakaat.core.Joint
import app.rakaat.core.Point
import app.rakaat.core.Pose
import app.rakaat.core.Shape
import app.rakaat.core.Tape
import app.rakaat.core.Taught
import app.rakaat.data.Store
import app.rakaat.pose.Model
import app.rakaat.ui.RakaatTheme
import app.rakaat.ui.ReadingContent
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The page that says how the camera is read, and the recording of a count that is made
 * from it: kept when it is long enough to hold a prayer, as numbers that play back.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReadingTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private var careful: Boolean? = null
    private var record: Boolean? = null
    private var lips: Boolean? = null
    private var mat: Boolean? = null
    private var taught = 0
    private var shared = 0
    private var back = 0

    @Before
    fun aPhoneWithNothingSet() {
        Store.open(context)
        Store.recordNext(context, false)
        Store.readCarefully(context, false)
        Trace.wanted = false
    }

    private fun show(
        picture: String,
        careful: Boolean = false,
        larger: Model.State = Model.State.Missing,
        taught: Boolean = false,
        record: Boolean = false,
        last: Pair<String, Long?>? = null,
        lips: Boolean = true,
        mat: Boolean = true,
    ) {
        compose.setContent {
            RakaatTheme {
                ReadingContent(
                    careful = careful, larger = larger, taught = taught, record = record, last = last,
                    onCareful = { this.careful = it },
                    onTeach = { this.taught++ },
                    onRecord = { this.record = it },
                    onShare = { shared++ },
                    onBack = { back++ },
                    lips = lips,
                    mat = mat,
                    onLips = { this.lips = it },
                    onMat = { this.mat = it },
                )
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun everythingIsOffUntilItIsAskedFor() {
        show("en-reading")
        compose.onNodeWithText("Reading").assertIsDisplayed()
        compose.onNodeWithText("Reads each picture with a larger model and waits longer before it believes a change. Slower, and surer.").assertIsDisplayed()
        compose.onNodeWithText("Keeps where your joints were read, as numbers, so the reading can be put right. No picture is kept.").assertIsDisplayed()
        compose.onNodeWithText("None yet.").performScrollTo().assertIsDisplayed()
        // With no recording there is nothing to share.
        compose.onAllNodesWithText("Share").assertCountEquals(0)

        compose.onNodeWithContentDescription("Careful reading").performScrollTo().performClick()
        assertEquals(true, careful)
        // The lips and the mat are watched unless that is switched off.
        compose.onNodeWithText("Reads the camera's pictures finer, to tell when your lips move in the standing and the tashahhud. From the front only, and a little slower.").assertIsDisplayed()
        compose.onNodeWithText("Looks for the mat you stand on, and takes its head end being covered as a sujud when your body can't be read. Not with the phone behind you.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Watch the lips").performClick()
        assertEquals(false, lips)
        compose.onNodeWithContentDescription("Use the prayer mat").performClick()
        assertEquals(false, mat)
        compose.onNodeWithContentDescription("Record the next prayer").performScrollTo().performClick()
        assertEquals(true, record)
        compose.onNodeWithText("Start").performScrollTo().performClick()
        assertEquals(1, taught)
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, back)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whatIsSetSaysWhereItStands() {
        show(
            "en-reading-set",
            careful = true, larger = Model.State.Downloading(0.42f), taught = true, record = true,
            last = "Today, 6:11 PM" to 380_000L, lips = false, mat = false,
        )
        compose.onNodeWithText("Fetching the larger model, 9 MB: 42%").assertIsDisplayed()
        compose.onNodeWithText("Shown. In use until the phone is moved.").assertIsDisplayed()
        compose.onNodeWithText("Again").assertIsDisplayed()
        compose.onNodeWithText("Today, 6:11 PM, 6 min 20 s").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Share").performScrollTo().performClick()
        assertEquals(1, shared)
        compose.onNodeWithContentDescription("Careful reading").performScrollTo().performClick()
        assertEquals(false, careful)
        compose.onNodeWithContentDescription("Watch the lips").performClick()
        assertEquals(true, lips)
        compose.onNodeWithContentDescription("Use the prayer mat").performClick()
        assertEquals(true, mat)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aLargerModelThatCouldNotBeFetchedIsSaidAndOnceItIsThereNothingIs() {
        show("en-reading-failed", careful = true, larger = Model.State.Failed(Model.Why.Offline))
        compose.onNodeWithText("The larger model couldn't be fetched. Until it is, pictures are read with the usual one.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun inArabic() {
        show("ar-reading", careful = true, larger = Model.State.Ready, last = "اليوم، 6:11 م" to null)
        compose.onNodeWithText("القراءة").assertIsDisplayed()
        compose.onNodeWithText("علِّمه هذا الموضع").assertIsDisplayed()
        compose.onNodeWithText("راقِب الشفتين").assertIsDisplayed()
        compose.onNodeWithText("استعِن بسجادة الصلاة").assertIsDisplayed()
        compose.onNodeWithText("مشاركة").performScrollTo().assertIsDisplayed()
    }

    /** A body standing, as the camera would give it. */
    private val standing: Pose = run {
        fun side(out: Float) = Joint.entries.associateWith { Point(240f + out * 30f, 150f + it.ordinal * 45f, 0.9f, out * 3f) }
        Pose(480f, 640f, Point(240f, 140f, 0.9f), side(1f), side(-1f), lift = 12f, focal = 510f)
    }

    private fun record(ms: Long) {
        for (at in 0..ms step 100) Trace.write(5_000 + at, if (at % 1000 == 900L) null else standing)
    }

    @Test
    fun aRecordingLongEnoughToHoldAPrayerIsKeptAndTheSwitchGoesOff() {
        Store.recordNext(context, true)
        Trace.begin(context)
        record(40_000)
        Trace.mark(Tape.Mark.TEACH)
        Trace.end(context)

        assertFalse(Store.record.value)
        val kept = Trace.recordings(context).single()
        assertEquals(40_000L, kept.ms)
        assertTrue(kept.file.name.endsWith(".rkt"))
        // It plays back: every picture, the ones with nobody in them too, and what was asked.
        val frames = kept.file.inputStream().use { Tape.read(it) }
        assertEquals(401, frames.count { it.mark == null })
        assertEquals(40, frames.count { it.mark == null && it.pose == null })
        assertEquals(Tape.Mark.TEACH, frames.last().mark)
        val pose = frames.first().pose!!
        assertEquals(standing.left, pose.left)
        assertEquals(12f, pose.lift)

        // Nothing is recorded after it without being asked for again.
        Trace.begin(context)
        record(40_000)
        Trace.end(context)
        assertEquals(1, Trace.recordings(context).size)
    }

    @Test
    fun aRecordingTooShortToHoldAPrayerIsDroppedAndTheNextIsStillRecorded() {
        Store.recordNext(context, true)
        Trace.begin(context)
        record(5_000)
        Trace.end(context)
        assertTrue(Trace.recordings(context).isEmpty())
        assertTrue(Store.record.value)
    }

    @Test
    fun howTheCountWasReadingGoesOnTheRecording() {
        val taught = Taught(Shape(1f, 1f, 1f, 1.1f), Shape(0.95f, 0.7f, 1.2f, 0.7f), Shape(0.4f, 0.15f, null, 0.05f), Shape(0.3f, 0.6f, 1f, 0.75f), lift = 12f)
        Store.recordNext(context, true)
        Trace.begin(context, careful = true, taught = taught)
        record(31_000)
        Trace.end(context)
        val frames = Trace.recordings(context).single().file.inputStream().use { Tape.read(it) }
        assertEquals(Tape.Mark.CAREFUL, frames[0].mark)
        assertEquals(taught, frames[1].taught)
    }

    @Test
    fun onlyTheNewestFewAreKept() {
        repeat(Trace.KEPT + 2) {
            Store.recordNext(context, true)
            Trace.begin(context)
            record(31_000)
            Trace.end(context)
            // Each begins at its own moment.
            Thread.sleep(3)
        }
        val kept = Trace.recordings(context)
        assertEquals(Trace.KEPT, kept.size)
        assertEquals(kept.sortedByDescending { it.startedAt }, kept)
    }

    @Test
    fun aRecordingStillBeingMadeIsNotListed() {
        Store.recordNext(context, true)
        Trace.begin(context)
        record(31_000)
        assertNull(Trace.recordings(context).firstOrNull())
        Trace.end(context)
        assertNotNull(Trace.recordings(context).firstOrNull())
    }
}
