package app.spark

import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.spark.core.Lesson
import app.spark.core.Packs
import app.spark.core.Step
import app.spark.data.Store
import app.spark.ui.BoardTheme
import app.spark.ui.Ink
import app.spark.ui.LessonScreen
import app.spark.ui.SparkTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A lesson made of things to do, taken on the JVM: a piece dragged across a board, a
 * number typed into a gap, things paired off, an experiment run. Answers are got wrong
 * and tried again, hints asked for, and the answer shown. Saves a picture of each step to
 * app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class DoingTest {
    @get:Rule
    val compose = createComposeRule()

    private val lesson = Packs.read(javaClass.getResource("/doing.json")!!.readText()).pack!!.lessons.single()
    private var score: Store.Score? = null

    private fun open() = compose.setContent {
        SparkTheme { BoardTheme(lesson.topic) { Surface(color = Ink) { LessonScreen(lesson) { score = it } } } }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun key(name: String) = compose.onNode(hasContentDescription(name)).performClick()
    private fun picture(name: String) = compose.onRoot().captureRoboImage("build/screens/doing-$name.png")

    /** Drags across the board by this many of its units, to the right and up. */
    private fun drag(right: Float, up: Float = 0f) = compose.onNode(hasContentDescription("The board")).performTouchInput {
        val unit = width / 10f
        swipe(center, center + Offset(right * unit, -up * unit), 300)
    }

    private fun slide(to: Float) =
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).performSemanticsAction(SemanticsActions.SetProgress) { it(to) }

    /** The opening guess, got right. */
    private fun guess() {
        tap("A quarter as bright")
        tap("Check")
        compose.onNodeWithText("Good guess").assertIsDisplayed()
        tap("Continue")
    }

    @Test
    fun `every step done right`() {
        open()
        guess()

        // A piece to drag: nothing to check until it has been moved.
        compose.onNodeWithText("Drag the light to where it lands at 2 m.").assertIsDisplayed()
        compose.onNodeWithText("Check").assertIsNotEnabled()
        picture("place-asked")
        drag(right = 2.8f)
        tap("Check")
        compose.onNodeWithText("Right").assertIsDisplayed()
        compose.onNodeWithText("At 2 m the same light has a square four times the size to cover.").assertIsDisplayed()
        picture("place")
        tap("Continue")

        // A number to type into the gap in a line of working.
        compose.onNodeWithText("900 ÷ (3 × 3) =").assertIsDisplayed()
        compose.onNodeWithText("Check").assertIsNotEnabled()
        key("1")
        key("0")
        key("9")
        key("Delete")
        key("0")
        compose.onNodeWithText("100").assertIsDisplayed()
        picture("fill-asked")
        tap("Check")
        compose.onNodeWithText("Right").assertIsDisplayed()
        tap("Continue")

        // Things to pair off: one on the left, then its partner.
        compose.onNodeWithText("Check").assertIsNotEnabled()
        for ((left, right) in listOf("1 m" to "100%", "2 m" to "25%", "3 m" to "11%")) {
            tap(left)
            tap(right)
        }
        compose.onNodeWithText("Check").assertIsNotEnabled()
        tap("4 m")
        tap("6%")
        picture("match-asked")
        tap("Check")
        compose.onNodeWithText("Right").assertIsDisplayed()
        picture("match")
        tap("Continue")

        // An experiment: set the distance and run it. Nothing is read until it is run.
        compose.onNodeWithText("Distance: 1 m").assertIsDisplayed()
        compose.onNodeWithText("Goal: 10%").assertIsDisplayed()
        compose.onNodeWithText("—").assertIsDisplayed()
        slide(2f)
        tap("Run")
        compose.waitForIdle()
        compose.onNodeWithText("25%").assertIsDisplayed()
        compose.onNodeWithText("Too high. Change it and run again.").assertIsDisplayed()
        picture("run-asked")
        slide(3.2f)
        compose.onNodeWithText("Distance: 3.2 m").assertIsDisplayed()
        tap("Run")
        compose.waitForIdle()
        compose.onNodeWithText("That's it").assertIsDisplayed()
        compose.onNodeWithText("9.77%").assertIsDisplayed()
        picture("run")
        tap("Finish")

        // The guess isn't counted; the other four were right the first time, the experiment within its few runs.
        compose.onNodeWithText("4 of 4 right first time").assertIsDisplayed()
        tap("Done")
        assertEquals(Store.Score(4, 4), score)
    }

    @Test
    fun `a wrong answer gets a nudge and another go, or is shown the answer`() {
        open()
        guess()

        // Dragged, but not far enough: told so with the step's hint, and tried again.
        drag(right = 0.8f)
        tap("Check")
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        compose.onNodeWithText("Follow the two rays out from the bulb.").assertIsDisplayed()
        compose.onNodeWithText("At 2 m the same light has a square four times the size to cover.").assertDoesNotExist()
        picture("place-missed")
        tap("Try again")
        compose.onNodeWithText("Not yet").assertDoesNotExist()
        drag(right = 2.8f)
        tap("Check")
        // Right on the second go, which is said differently from right at once.
        compose.onNodeWithText("Got it").assertIsDisplayed()
        tap("Continue")

        // A hint can be asked for before answering, and costs nothing.
        tap("Hint")
        compose.onNodeWithText("Three times as far is three times as wide and three times as tall.").assertIsDisplayed()
        key("3")
        key("0")
        key("0")
        tap("Check")
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        // Giving up shows the answer and what was typed.
        tap("Show me")
        compose.onNodeWithText("Here is the answer").assertIsDisplayed()
        compose.onNodeWithText("The answer is 100 units.").assertIsDisplayed()
        compose.onNodeWithText("You typed 300.").assertIsDisplayed()
        compose.onNodeWithText("Nine times the area, so 900 ÷ 9 = 100.").assertIsDisplayed()
        picture("fill-shown")
        tap("Continue")

        // Two partners swapped: wrong, and shown in their right pairs.
        for ((left, right) in listOf("1 m" to "100%", "2 m" to "11%", "3 m" to "25%", "4 m" to "6%")) {
            tap(left)
            tap(right)
        }
        tap("Check")
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        tap("Show me")
        compose.onNodeWithText("1 m → 100%, 2 m → 25%, 3 m → 11%, 4 m → 6%").assertIsDisplayed()
        tap("Continue")

        // An experiment given up on is run at the answer.
        slide(2f)
        tap("Run")
        tap("Show me")
        compose.waitForIdle()
        compose.onNodeWithText("Here is the answer").assertIsDisplayed()
        compose.onNodeWithText("Distance: 3.2 m").assertIsDisplayed()
        compose.onNodeWithText("Run").assertDoesNotExist()
        tap("Finish")
        compose.onNodeWithText("0 of 4 right first time").assertIsDisplayed()
        tap("Done")
        assertEquals(Store.Score(0, 4), score)
    }

    /**
     * Every step of the lessons the app ships with that is done by hand, done right through the
     * screen itself: the piece dragged from where it starts to where it belongs, the number
     * typed, the pairs tapped, the experiment set to a stop that comes out. Each lesson is
     * what the phone's own writer is shown as the standard to match, so each has to work.
     */
    @Test
    fun `the hand-done steps of the lessons the app ships with can be done`() {
        val context: android.content.Context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        val lessons = Packs.read(context.assets.open("starter.json").bufferedReader().use { it.readText() }).pack!!.lessons
        var shown by mutableStateOf<Lesson?>(null)
        compose.setContent {
            SparkTheme { shown?.let { BoardTheme(it.topic) { Surface(color = Ink) { key(it.id) { LessonScreen(it) {} } } } } }
        }
        var done = 0
        for (lesson in lessons) {
            lesson.steps.forEachIndexed { n, step ->
                if (step !is Step.Place && step !is Step.Fill && step !is Step.Match && step !is Step.Run) return@forEachIndexed
                // The step on its own, behind a page that only has to be turned.
                shown = lesson.copy(id = "${lesson.id}-$n", steps = listOf(Step.Read("Before it", "A page to turn.", null), step))
                compose.waitForIdle()
                tap("Continue")
                val name = "${lesson.id.substringAfter("2026-11-25-")}-${n + 1}"
                compose.onRoot().captureRoboImage("build/screens/starter-$name-asked.png")
                when (step) {
                    is Step.Place -> {
                        val from = step.things.first { it.id == step.piece }.centre
                        drag(right = (step.to.x - from.x).toFloat(), up = (step.to.y - from.y).toFloat())
                        tap("Check")
                    }
                    is Step.Fill -> {
                        val typed = if (step.answer == Math.rint(step.answer)) step.answer.toLong().toString() else step.answer.toString()
                        typed.forEach { key(it.toString()) }
                        tap("Check")
                    }
                    is Step.Match -> {
                        step.left.indices.forEach {
                            tap(step.left[it])
                            tap(step.right[it])
                        }
                        tap("Check")
                    }
                    is Step.Run -> {
                        slide(step.param.values().first(step::hits).toFloat())
                        tap("Run")
                    }
                    else -> Unit
                }
                compose.waitForIdle()
                // Right at once, said as such, with the step's explanation under it.
                compose.onNodeWithText(if (step is Step.Run) "That's it" else "Right").assertIsDisplayed()
                compose.onNodeWithText(step.let { (it as? Step.Place)?.why ?: (it as? Step.Fill)?.why ?: (it as? Step.Match)?.why ?: (it as Step.Run).why }).assertExists()
                compose.onRoot().captureRoboImage("build/screens/starter-$name.png")
                done++
            }
        }
        // Every lesson has work for the hand in it.
        assertTrue(lessons.all { lesson -> lesson.steps.count { it is Step.Place || it is Step.Fill || it is Step.Match || it is Step.Run || it is Step.Explore } >= 2 })
        assertTrue(done >= 14)
    }

    @Test
    fun `a pick found wrong is taken off the table for the next go`() {
        val pairs = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
        // The same lesson with its first step moved back, so its choice is marked like any other.
        val marked = pairs.copy(steps = listOf(pairs.steps[2], pairs.steps[0]))
        compose.setContent { SparkTheme { BoardTheme(marked.topic) { Surface(color = Ink) { LessonScreen(marked) { score = it } } } } }
        for (item in listOf("5 people", "10 people", "23 people")) tap(item)
        tap("Check")
        tap("Continue")

        tap("8")
        tap("Check")
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        // What was wrong with that pick, and not yet why the right one is right.
        compose.onNodeWithText("That counts every person twice.").assertIsDisplayed()
        compose.onNodeWithText("3 + 2 + 1 = 6.").assertDoesNotExist()
        tap("Try again")
        compose.onNodeWithText("8").assertIsNotEnabled()
        compose.onNodeWithText("4").assertIsEnabled()
        tap("6")
        tap("Check")
        compose.onNodeWithText("Got it").assertIsDisplayed()
        compose.onNodeWithText("3 + 2 + 1 = 6.").assertIsDisplayed()
        tap("Finish")
        tap("Done")
        assertEquals(Store.Score(0, 1), score)
    }
}
