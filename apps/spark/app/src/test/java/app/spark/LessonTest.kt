package app.spark

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Packs
import app.spark.data.Store
import app.spark.ui.BoardTheme
import app.spark.ui.Ink
import app.spark.ui.LessonScreen
import app.spark.ui.SparkTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A lesson taken on the JVM from its first step to its last, one of each kind of step,
 * answered right and answered wrong. A wrong answer is "not yet": it can be tried again or
 * shown, and only the first answer is the mark. Saves a picture of each step to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class LessonTest {
    @get:Rule
    val compose = createComposeRule()

    private val lesson = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
    private var score: Store.Score? = null
    private var closed = false

    // On the board, as the app shows it.
    private fun open() = compose.setContent {
        SparkTheme {
            BoardTheme(lesson.topic) {
                androidx.compose.material3.Surface(color = Ink) {
                    LessonScreen(lesson) {
                        score = it
                        closed = true
                    }
                }
            }
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun picture(name: String) = compose.onRoot().captureRoboImage("build/screens/lesson-$name.png")
    private fun slide(to: Float) =
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).performSemanticsAction(SemanticsActions.SetProgress) { it(to) }

    @Test
    fun `every step answered right`() {
        open()
        // The lesson opens by asking, with a picture beside the question and another kept for the answer.
        // Nothing has been taught yet, so it is a guess and says so.
        compose.onNodeWithText("A first guess. It isn't marked.").assertIsDisplayed()
        compose.onNodeWithText("Check").assertIsNotEnabled()
        compose.onNodeWithText("Four people").assertIsDisplayed()
        compose.onNodeWithText("Pairs among them").assertDoesNotExist()
        picture("choice-asked")
        tap("6")
        tap("Check")
        compose.onNodeWithText("Good guess").assertIsDisplayed()
        compose.onNodeWithText("Right").assertDoesNotExist()
        compose.onNodeWithText("3 + 2 + 1 = 6.").assertIsDisplayed()
        compose.onNodeWithText("Pairs among them").assertIsDisplayed()
        picture("choice")
        tap("Continue")
        compose.onNodeWithText("A first guess. It isn't marked.").assertDoesNotExist()

        compose.onNodeWithText("Pairs grow fast").assertIsDisplayed()
        compose.onNodeWithText("253 pairs").assertIsDisplayed()
        picture("read")
        tap("Continue")

        tap("5 people")
        tap("10 people")
        compose.onNodeWithText("Check").assertIsNotEnabled()
        tap("23 people")
        tap("Check")
        compose.onNodeWithText("Right").assertIsDisplayed()
        compose.onNodeWithText("How many pairs each makes").assertIsDisplayed()
        picture("order")
        tap("Continue")

        // The question comes with a film: played through, its last line is under it.
        compose.onNodeWithText("Every pair among four people").assertIsDisplayed()
        compose.onNodeWithText("Six pairs from four people.").assertIsDisplayed()
        compose.onNodeWithText("2 people").assertIsDisplayed()
        picture("estimate-asked")
        slide(24.4f)
        compose.onNodeWithText("24 people").assertIsDisplayed()
        tap("Check")
        compose.onNodeWithText("Right").assertIsDisplayed()
        // The explanation's picture: the two curves by name.
        compose.onNodeWithText("Any two").assertIsDisplayed()
        compose.onNodeWithText("The chance of a shared birthday").assertIsDisplayed()
        picture("estimate")
        tap("Continue")

        compose.onNodeWithText("a = 0.2").assertIsDisplayed()
        // Nothing to press but a way out: reaching the dot is the answer.
        compose.onNodeWithText("Finish").assertDoesNotExist()
        compose.onNodeWithText("Show me").assertIsDisplayed()
        slide(1.02f)
        compose.onNodeWithText("a = 1").assertIsDisplayed()
        compose.onNodeWithText("That's it").assertIsDisplayed()
        compose.onNodeWithText("45").assertIsDisplayed()
        picture("explore")
        compose.onNodeWithText("Finish").assertIsEnabled()
        tap("Finish")

        compose.onNodeWithText("Lesson finished").assertIsDisplayed()
        // The opening guess doesn't count: three steps were marked.
        compose.onNodeWithText("3 of 3 right first time").assertIsDisplayed()
        picture("finished")
        tap("Done")
        assertEquals(Store.Score(3, 3), score)
    }

    @Test
    fun `every step answered wrong`() {
        open()
        // A wrong pick is told what was wrong with it, then why the right one is right.
        // A guess that misses isn't called wrong: it is shown the answer.
        tap("4")
        tap("8")
        tap("Check")
        compose.onNodeWithText("Here is the answer").assertIsDisplayed()
        compose.onNodeWithText("Not quite").assertDoesNotExist()
        compose.onNodeWithText("That counts every person twice.").assertIsDisplayed()
        compose.onNodeWithText("That counts the people, not the pairs.").assertDoesNotExist()
        compose.onNodeWithText("3 + 2 + 1 = 6.").assertIsDisplayed()
        picture("choice-wrong")
        tap("Continue")
        tap("Continue")

        // Picked, taken back, and picked again in the wrong order.
        tap("23 people")
        tap("23 people")
        tap("10 people")
        tap("5 people")
        tap("23 people")
        tap("Check")
        // Wrong is "not yet": the answer stays hidden until it is asked for.
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        compose.onNodeWithText("The right order: 5 people → 10 people → 23 people").assertDoesNotExist()
        picture("order-missed")
        tap("Show me")
        compose.onNodeWithText("Here is the answer").assertIsDisplayed()
        compose.onNodeWithText("The right order: 5 people → 10 people → 23 people").assertIsDisplayed()
        picture("order-wrong")
        tap("Continue")

        slide(60f)
        tap("Check")
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        // Another go, wrong again, then given up on.
        tap("Try again")
        slide(40f)
        tap("Check")
        compose.onNodeWithText("Not yet").assertIsDisplayed()
        tap("Show me")
        compose.onNodeWithText("The answer is 23 people.").assertIsDisplayed()
        picture("estimate-wrong")
        tap("Continue")

        slide(1.6f)
        tap("Show me")
        compose.onNodeWithText("Here is the answer").assertIsDisplayed()
        tap("Finish")
        compose.onNodeWithText("0 of 3 right first time").assertIsDisplayed()
        tap("Done")
        assertEquals(Store.Score(0, 3), score)
    }

    @Test
    fun `closing a lesson early gives no score`() {
        open()
        tap("6")
        tap("Check")
        tap("Continue")
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Close the lesson")).performClick()
        assertEquals(true, closed)
        assertEquals(null, score)
    }
}
