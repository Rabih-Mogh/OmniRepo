package app.spark

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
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
import app.spark.core.Course
import app.spark.core.Pace
import app.spark.core.Reel
import app.spark.core.Watch
import app.spark.data.Courses
import app.spark.data.Images
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import app.spark.ui.FeedState
import app.spark.ui.upNext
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
        Courses.load(context)
        Store.today = { today }
        Store.load(context)
        FeedState.clock = { now }
        FeedState.seed = { 11 }
    }

    /** Goes to one of the three tabs along the foot, by its name. */
    private fun tab(name: String) {
        compose.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
        compose.waitForIdle()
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
    fun startGoesToTheLessons() {
        open("en-learn-first") {
            compose.onNodeWithText("Start").performClick()
            compose.waitForIdle()
            assertTrue(Store.kept.value.welcomed)
            // The app's home: the lesson to take today, ready to start, and the three tabs with the lessons first.
            compose.onNodeWithText("Today's lesson").assertIsDisplayed()
            val next = upNext(Library.shelf.value, Store.kept.value, emptyList())!!
            compose.onNodeWithText(next.title).assertIsDisplayed()
            compose.onNodeWithText("${next.steps.size} steps").assertIsDisplayed()
            val tabs = listOf("Learn", "Reels", "You").map {
                compose.onNode(hasText(it) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).fetchSemanticsNode().boundsInRoot.left
            }
            assertEquals("the lessons come first along the foot", tabs.sorted(), tabs)
            compose.onNodeWithText("Start").performClick()
            compose.waitForIdle()
            compose.onNode(hasContentDescription("Close the lesson")).assertIsDisplayed()
            compose.onNode(hasContentDescription("Step 1 of ${next.steps.size}")).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theReelsAreOneTabAway() {
        Store.welcomed()
        open("en-first-reel") {
            tab("Reels")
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
                // Seen from the lessons' page, which is what is being waited for, and from the reels.
                compose.onNodeWithText("Writing new lessons and reels").assertIsDisplayed()
                captureScreenRoboImage("build/screens/en-learn-writing.png")
                tab("Reels")
                compose.onNodeWithText("Writing new lessons and reels").assertIsDisplayed()
                compose.onNodeWithText("${(Pace.share(Pace.Stage.LESSONS, 10_000) * 100).toInt()}%, 00:30").assertIsDisplayed()
                // The feed is still there to watch underneath it.
                compose.onNodeWithText(onScreen().hook).assertIsDisplayed()
                // Once the pack is in, the bar goes.
                Writer.show(Writer.State.Done(13, 2))
                compose.waitForIdle()
                compose.onNodeWithText("Writing new lessons and reels").assertDoesNotExist()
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
            tab("Reels")
            for (tab in listOf("Learn", "Reels", "You")) compose.onNodeWithText(tab).assertIsDisplayed()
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
            tab("Reels")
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
            tab("Reels")
            // The day's reels are watched, and the day still isn't made: that takes a lesson.
            assertTrue(!Store.kept.value.days.metOn(today))
            compose.onNodeWithText("A lesson makes the day").assertIsDisplayed()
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
        open("en-learn") {
            // The tab about you: the streak and the week, where today stands, your taste and your list.
            tab("You")
            compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
            compose.onNodeWithText("5 of 10 reels").assertIsDisplayed()
            compose.onNodeWithText("Today's lesson is done").assertIsDisplayed()
            compose.onNodeWithText("So far: lessons finished 1, reels seen 6, reels liked 3.").assertIsDisplayed()
            compose.onNodeWithText("What holds you").assertIsDisplayed()
            compose.onNodeWithText("game theory").assertIsDisplayed()
            // What was liked and what was asked are kept with the rest of what is the user's.
            compose.onNodeWithText("Reels you liked").assertIsDisplayed()
            for (reel in liked) compose.onNodeWithText(reel.hook).assertIsDisplayed()
            compose.onNodeWithText("You asked").assertIsDisplayed()
            compose.onNodeWithText("Reels a day").assertDoesNotExist()
            assertTrue("the title starts from the left", !startsFromTheRight("What holds you"))
            captureScreenRoboImage("build/screens/en-you.png")

            // Settings, behind the sliders: the goal, sounds, the writer, and the rest folded away.
            compose.onNode(hasContentDescription("Settings")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Reels a day").assertIsDisplayed()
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

            // The lessons' page: with today's done, the one to take next, those still to take, and those finished with their scores.
            tab("Learn")
            compose.onNodeWithText("Today's lesson is done. Up next").assertIsDisplayed()
            compose.onNodeWithText("More lessons to take").assertIsDisplayed()
            compose.onNodeWithText("Lessons finished").assertIsDisplayed()
            compose.onNodeWithText("3/4").assertIsDisplayed()
            compose.onNodeWithText("Reels you liked").assertDoesNotExist()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1400dp-420dpi")
    fun thePathsAreOnTheLessonsPageWithTheirParts() {
        Store.welcomed()
        // A path of five parts, the first of which has been written.
        val id = "2026-11-20-chances"
        Courses.add(Course(id, "how chances work", "Thinking in chances", List(5) { Course.Part("Part ${it + 1} of chances", "What part ${it + 1} is for.") }, written = 1))
        val pack = javaClass.getResource("/pack.json")!!.readText().replace("\"title\": \"Counting pairs\",", "\"title\": \"Counting pairs\", \"path\": \"$id\", \"part\": 1,")
        Library.keep(context, "2026-11-26", pack, oldest = "2026-10-12")
        open("en-paths") {
            // A path's next part is the lesson to take today, and says where on the path it is.
            compose.onNodeWithText("Thinking in chances · part 1 of 5").assertIsDisplayed()
            compose.onNodeWithText("Paths").assertIsDisplayed()
            compose.onNodeWithText("Thinking in chances").assertIsDisplayed()
            compose.onNodeWithText("0 of 5 lessons taken").assertIsDisplayed()
            // The part that is written goes by its lesson's name and says what it is for; the rest wait.
            compose.onNodeWithText("What part 1 is for.").assertIsDisplayed()
            compose.onNodeWithText("Part 2 of chances").assertIsDisplayed()
            assertEquals(4, compose.onAllNodesWithText("Not written yet. It comes with a later day's reels.").fetchSemanticsNodes().size)
            captureScreenRoboImage("build/screens/en-paths-learn.png")
            // It is on the card and on its path, and isn't listed again among the lessons that stand alone.
            assertEquals(2, compose.onAllNodesWithText("Counting pairs").fetchSemanticsNodes().size)
            compose.onNodeWithText("Start").performClick()
            compose.waitForIdle()
            compose.onNode(hasContentDescription("Close the lesson")).assertIsDisplayed()
        }
    }

    // A tall screen, so that the liked reels, near the foot of the page about you, are on it.
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1800dp-420dpi")
    fun aLikedReelIsGoneBackToFromThePageAboutYou() {
        Store.welcomed()
        val reel = Library.shelf.value.reels.values.first { it.lesson == null }
        Store.like(reel, true)
        open("en-liked-reel") {
            tab("You")
            compose.onNodeWithText(reel.hook).performClick()
            compose.waitForIdle()
            // The reel on a page of its own, played through, with the way back above it.
            compose.onNodeWithText(reel.hook).assertIsDisplayed()
            compose.onNode(hasContentDescription("Liked")).assertIsDisplayed()
            compose.onNodeWithText("Reels you liked").assertDoesNotExist()
            compose.onNode(hasContentDescription("Back")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Reels you liked").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1400dp-420dpi")
    fun aReelSaysWhereItCameFrom() {
        Store.welcomed()
        open("en-about") {
            tab("Reels")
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
            // The lessons' page first, in Arabic and from the right.
            compose.onNodeWithText("درس اليوم").assertIsDisplayed()
            assertTrue("the page's parts start from the right", startsFromTheRight("درس اليوم"))
            assertTrue("the last tab is on the left", !startsFromTheRight("أنت"))
            captureScreenRoboImage("build/screens/ar-learn.png")
            tab("المقاطع")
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
            compose.onNodeWithText("المقاطع في اليوم").assertIsDisplayed()
            compose.onNodeWithText("البحث عن تحديثات").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("المقاطع في اليوم"))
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
