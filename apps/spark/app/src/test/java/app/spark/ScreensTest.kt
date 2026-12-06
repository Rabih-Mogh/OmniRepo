package app.spark

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Pace
import app.spark.core.Reel
import app.spark.core.Watch
import app.spark.data.Images
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import app.spark.ui.FeedState
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens the real screens on the JVM in English and in Arabic, with the starter pack the
 * app ships with, checks each shows that language and lays out from the matching side,
 * and saves a picture of each to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val today = 20_500L
    private var now = 0L

    @Before
    fun setUp() {
        Library.base = null
        Library.load(context)
        Images.api = null
        Store.today = { today }
        Store.load(context)
        FeedState.clock = { now }
        FeedState.seed = { 11 }
    }

    /** The reel whose hook is on screen. */
    private fun onScreen(): Reel =
        Library.shelf.value.reels.values.single { compose.onAllNodesWithText(it.hook).fetchSemanticsNodes().isNotEmpty() }

    private fun swipeOn() {
        now += 20_000
        // From inside the reel: the edges of the screen aren't part of the feed.
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.1f) }
        compose.waitForIdle()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun firstScreenInEnglish() {
        open("en-welcome") {
            compose.onNodeWithText("Spark").assertIsDisplayed()
            compose.onNodeWithText("What do you want to learn?").assertIsDisplayed()
            // A subject is picked with a tap, and unpicked with another; one's own is typed.
            compose.onNodeWithText("Why we forget").performClick()
            compose.onNodeWithText("Space").performClick()
            compose.onNodeWithText("Space").performClick()
            assertEquals(listOf("Why we forget"), Store.kept.value.wishes)
            compose.onNodeWithText("A subject, a question, a skill").performTextInput("game theory")
            compose.onNodeWithText("Add").performClick()
            compose.onNodeWithText("game theory").assertIsDisplayed()
            assertEquals(listOf("Why we forget", "game theory"), Store.kept.value.wishes)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun startGoesToTheFeed() {
        open("en-first-reel") {
            compose.onNodeWithText("Start").performClick()
            compose.waitForIdle()
            assertTrue(Store.kept.value.welcomed)
            compose.onNodeWithText("0/10").assertIsDisplayed()
            // The reel has run to its end, so its takeaway is up, unless it is a puzzle waiting to be asked.
            val reel = onScreen()
            if (reel.kind == app.spark.core.Kind.PUZZLE) compose.onNodeWithText("Show the answer").assertIsDisplayed()
            compose.onNodeWithText(reel.takeaway).assertExists()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theFeedShowsNewReelsBeingWritten() {
        Store.welcomed()
        Writer.load(context)
        try {
            // Half a minute into a pack, ten seconds into its lessons.
            Writer.clock = { 30_000 }
            Writer.show(Writer.State.Working(Pace.Stage.LESSONS, since = 20_000, began = 0))
            open("en-feed-writing") {
                compose.onNodeWithText("Writing new reels").assertIsDisplayed()
                compose.onNodeWithText("${(Pace.share(Pace.Stage.LESSONS, 10_000) * 100).toInt()}%, 00:30").assertIsDisplayed()
                // The feed is still there to watch underneath it.
                compose.onNodeWithText(onScreen().hook).assertIsDisplayed()
                // Once the pack is in, the bar goes.
                Writer.show(Writer.State.Done(13, 2))
                compose.waitForIdle()
                compose.onNodeWithText("Writing new reels").assertDoesNotExist()
                Writer.show(Writer.State.Working(Pace.Stage.LESSONS, since = 20_000, began = 0))
            }
        } finally {
            Writer.clock = android.os.SystemClock::elapsedRealtime
            Writer.load(context)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun feedInEnglish() {
        Store.welcomed()
        open("en-feed") {
            // The three tabs along the foot, and the day's count in the reel's corner.
            for (tab in listOf("Feed", "Library", "You")) compose.onNodeWithText(tab).assertIsDisplayed()
            compose.onNodeWithText("0/10").assertIsDisplayed()
            val first = onScreen()
            compose.onNode(hasContentDescription("Like")).performClick()
            compose.onNode(hasContentDescription("Liked")).assertIsDisplayed()
            assertEquals(setOf(first.id), Store.kept.value.liked)

            swipeOn()
            val second = onScreen()
            assertNotEquals(first.id, second.id)
            assertEquals(setOf(first.id), Store.kept.value.seen)
            compose.onNodeWithText("1/10").assertIsDisplayed()
            // A liked reel watched to the end is the strongest sign there is.
            assertEquals(1.0 * 0.2, Store.kept.value.taste.topics.getValue(first.topic).value, 1e-9)

            compose.onNode(hasContentDescription("Not for me")).performClick()
            compose.waitForIdle()
            assertNotEquals(second.id, onScreen().id)
            assertTrue(Store.kept.value.taste.tags.getValue(second.tags.first()).value < 0.21)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aReelLeadsToItsLesson() {
        Store.welcomed()
        open("en-lesson") {
            // On through the feed to the first reel with a lesson.
            var reel = onScreen()
            repeat(40) {
                if (reel.lesson != null) return@repeat
                swipeOn()
                reel = onScreen()
            }
            val lesson = Library.shelf.value.lessons.getValue(reel.lesson!!)
            compose.onNodeWithText("Take the lesson").performClick()
            compose.waitForIdle()
            compose.onNode(hasContentDescription("Close the lesson")).assertIsDisplayed()
            compose.onNode(hasContentDescription("Step 1 of ${lesson.steps.size}")).assertIsDisplayed()
            assertTrue(reel.id in Store.kept.value.seen)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theDayStopsAtItsGoal() {
        Store.welcomed()
        Store.goal(5)
        Library.shelf.value.reels.values.take(5).forEach { Store.watched(it, Watch(1.0), lessonsLeft = true) }
        open("en-done-lesson") {
            compose.onNodeWithText("One lesson to go").assertIsDisplayed()
            compose.onNodeWithText("5/5").assertIsDisplayed()
            captureScreenRoboImage("build/screens/en-done.png")
            compose.onNodeWithText("Take a lesson").performClick()
            compose.waitForIdle()
            compose.onNode(hasContentDescription("Close the lesson")).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h2600dp-420dpi")
    fun youInEnglish() {
        Store.welcomed()
        Store.wish("game theory")
        Library.shelf.value.reels.values.take(6).forEachIndexed { i, reel -> Store.watched(reel, Watch(if (i % 3 == 0) 0.05 else 1.0, liked = i % 2 == 1), lessonsLeft = true) }
        Store.finished(Library.shelf.value.lessons.values.first(), Store.Score(3, 4), lessonsLeft = true)
        val liked = Library.shelf.value.reels.values.take(6).filterIndexed { i, _ -> i % 2 == 1 }
        liked.forEach { Store.like(it, true) }
        open("en-library") {
            // The tab about you: the streak and the week, where today stands, your taste and your list.
            compose.onNodeWithText("You").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
            compose.onNodeWithText("5 of 10 reels").assertIsDisplayed()
            compose.onNodeWithText("Lesson done").assertIsDisplayed()
            compose.onNodeWithText("So far: reels seen 6, lessons finished 1, reels liked 3.").assertIsDisplayed()
            compose.onNodeWithText("What holds you").assertIsDisplayed()
            compose.onNodeWithText("game theory").assertIsDisplayed()
            compose.onNodeWithText("Daily goal").assertDoesNotExist()
            assertTrue("the title starts from the left", !startsFromTheRight("What holds you"))
            captureScreenRoboImage("build/screens/en-you.png")

            // Settings, behind the sliders: the goal, sounds, the writer, and the rest folded away.
            compose.onNode(hasContentDescription("Settings")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Daily goal").assertIsDisplayed()
            compose.onNodeWithText("Sounds and vibration").assertIsDisplayed()
            compose.onNodeWithText("Reels written on this phone").assertIsDisplayed()
            compose.onNodeWithText("Check for updates").assertIsDisplayed()
            compose.onNodeWithText("Streak: 1 day").assertDoesNotExist()
            compose.onNodeWithText("5 reels").performClick()
            assertEquals(5, Store.kept.value.goal)
            compose.onNodeWithText("Send the list").assertDoesNotExist()
            compose.onNodeWithText("Published packs and wish list").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("40 reels and 8 lessons, 34 reels not seen yet.").assertIsDisplayed()
            compose.onNodeWithText("Send the list").assertIsDisplayed()
            compose.onNodeWithText("What is sent, and to whom").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("The key stays on this phone", substring = true).assertIsDisplayed()
            captureScreenRoboImage("build/screens/en-settings.png")
            compose.onNode(hasContentDescription("Back")).performClick()
            compose.waitForIdle()

            // The library: lessons still to take, those finished with their scores, the reels liked, and questions asked.
            compose.onNodeWithText("Library").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Lessons to take").assertIsDisplayed()
            compose.onNodeWithText("Lessons finished").assertIsDisplayed()
            compose.onNodeWithText("3/4").assertIsDisplayed()
            compose.onNodeWithText("Reels you liked").assertIsDisplayed()
            for (reel in liked) compose.onNodeWithText(reel.hook).assertIsDisplayed()
            compose.onNodeWithText("You asked").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aLikedReelIsGoneBackToFromTheLibrary() {
        Store.welcomed()
        val reel = Library.shelf.value.reels.values.first { it.lesson == null }
        Store.like(reel, true)
        open("en-liked-reel") {
            compose.onNodeWithText("Library").performClick()
            compose.waitForIdle()
            compose.onNodeWithText(reel.hook).performClick()
            compose.waitForIdle()
            // The reel on a page of its own, played through, with the way back above it.
            compose.onNodeWithText(reel.hook).assertIsDisplayed()
            compose.onNode(hasContentDescription("Liked")).assertIsDisplayed()
            compose.onNodeWithText("Lessons to take").assertDoesNotExist()
            compose.onNode(hasContentDescription("Back")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Lessons to take").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1400dp-420dpi")
    fun aReelSaysWhereItCameFrom() {
        Store.welcomed()
        open("en-about") {
            val reel = onScreen()
            compose.onNode(hasContentDescription("About this reel")).performClick()
            compose.waitForIdle()
            // A sheet over the reel, which is still there beneath it.
            compose.onNodeWithText("About this reel").assertIsDisplayed()
            compose.onNodeWithText("November 25, 2026").assertIsDisplayed()
            compose.onNodeWithText("Came with the app, written by an AI model.").assertIsDisplayed()
            compose.onNodeWithText("More like this").assertIsDisplayed()
            compose.onNodeWithText("Ask about this reel").assertIsDisplayed()
            // With no key, a question goes on the list of things to learn.
            compose.onNodeWithText("Add to what I want to learn").assertIsDisplayed()

            compose.onNodeWithText("More like this").performClick()
            assertEquals(setOf(reel.id), Store.kept.value.more)
            compose.onNodeWithText("Reels on this subject now come sooner in your feed.").assertIsDisplayed()
            captureScreenRoboImage("build/screens/en-about-sheet.png")

            // Sent back down, it leaves the reel where it was.
            compose.onNode(hasContentDescription("Close")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText(reel.hook).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun firstScreenInArabic() {
        open("ar-welcome") {
            compose.onNodeWithText("ماذا تريد أن تتعلّم؟").assertIsDisplayed()
            compose.onNodeWithText("ابدأ").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("ماذا تريد أن تتعلّم؟"))
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun feedInArabic() {
        Store.welcomed()
        open("ar-feed") {
            compose.onNodeWithText("المقاطع").assertIsDisplayed()
            assertTrue("the first tab is on the right", startsFromTheRight("المقاطع"))
            assertTrue("the last tab is on the left", !startsFromTheRight("أنت"))
            // The reel itself is in English, and reads from the left.
            assertTrue("the hook starts from the left", !startsFromTheRight(onScreen().hook))
            compose.onNode(hasContentDescription("أعجبني")).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h2600dp-420dpi")
    fun youInArabic() {
        Store.welcomed()
        Store.wish("نظرية الألعاب")
        Library.shelf.value.reels.values.take(3).forEach { Store.watched(it, Watch(1.0), lessonsLeft = true) }
        open("ar-settings") {
            compose.onNode(hasContentDescription("أنت: سلسلة أيامك وتقدّمك")).performClick()
            compose.waitForIdle()
            // Whatever digits the phone writes Arabic numbers with.
            compose.onNodeWithText(context.getString(R.string.you_today_reels, 3, 10)).assertIsDisplayed()
            compose.onNodeWithText("نظرية الألعاب").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("ما أريد أن أتعلّمه"))
            captureScreenRoboImage("build/screens/ar-you.png")

            compose.onNode(hasContentDescription("الإعدادات")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("الهدف اليومي").assertIsDisplayed()
            compose.onNodeWithText("البحث عن تحديثات").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("الهدف اليومي"))
            compose.onNodeWithText("الدفعات المنشورة وقائمة ما أريد").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("أرسل القائمة").assertIsDisplayed()
        }
    }

    private inline fun open(picture: String, check: () -> Unit) {
        ActivityScenario.launch<Activity>(Intent(context, MainActivity::class.java)).use {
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
