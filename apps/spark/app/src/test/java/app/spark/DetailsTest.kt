package app.spark

import android.content.Context
import android.os.Looper
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Lesson
import app.spark.core.Packs
import app.spark.core.Prompt
import app.spark.core.Reel
import app.spark.core.Visual
import app.spark.data.Gemini
import app.spark.data.Images
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import app.spark.ui.ReelDetails
import app.spark.ui.SparkTheme
import com.github.takahirom.roborazzi.captureRoboImage
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * The page about one reel: when it was made and by what, where it comes from, more or
 * fewer like it, and a question asked about it, answered by a server on this machine
 * standing in for Google. Saves pictures of it to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h1500dp-420dpi")
class DetailsTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val pack = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!
    private val news = pack.reels[1]
    private var lessonTaken: Lesson? = null
    private var closed = false

    @Before
    fun setUp() {
        server.start()
        Gemini.base = server.url("/v1beta/").toString()
        Images.api = null
        Library.base = null
        Library.load(context)
        Store.today = { LocalDate.parse("2026-11-28").toEpochDay() }
        Store.load(context)
        // The same day for the writer, so that it doesn't take the starter reels for old ones and set about writing.
        Writer.today = { LocalDate.parse("2026-11-28") }
        Writer.load(context)
    }

    @After
    fun stop() = server.shutdown()

    private fun show(reel: Reel, origin: Library.Origin?, lesson: Lesson? = null) = compose.setContent {
        SparkTheme {
            Surface {
                val kept by Store.kept.collectAsStateWithLifecycle()
                ReelDetails(reel, origin, kept, lesson, onBack = { closed = true }, onLesson = { lessonTaken = it })
            }
        }
    }

    private fun picture(name: String) = compose.onRoot().captureRoboImage("build/screens/$name.png")

    /** Gives a key, with Google accepting it. */
    private fun key() {
        server.enqueue(MockResponse().setBody("""{"models": [{"name": "models/gemini-3.8-flash"}]}"""))
        Writer.key(context, "AIza-test")
        val until = System.currentTimeMillis() + 10_000
        while (Writer.state.value != Writer.State.Works && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        assertEquals(Writer.State.Works, Writer.state.value)
        server.takeRequest()
    }

    @Test
    fun `a reel says when it was made, by what, what it is about and where it comes from`() {
        val reel = news.copy(visual = Visual.Image("Integrated circuit", "A chip"), backdrop = "Silicon")
        show(reel, Library.Origin(Library.Where.MADE, "gemini-3.8-flash"))
        compose.onNodeWithText(reel.hook).assertIsDisplayed()
        compose.onNodeWithText("November 26, 2026").assertIsDisplayed()
        compose.onNodeWithText("Written on this phone by gemini-3.8-flash.").assertIsDisplayed()
        compose.onNodeWithText("Computing · News").assertIsDisplayed()
        for (tag in reel.tags) compose.onNodeWithText(tag).assertIsDisplayed()
        // A story with its source, and each picture with the article it heads.
        compose.onNodeWithText("The story: Example News").assertIsDisplayed()
        compose.onNodeWithText("The picture: Wikipedia, Integrated circuit").assertIsDisplayed()
        compose.onNodeWithText("The background: Wikipedia, Silicon").assertIsDisplayed()
        compose.onNodeWithText("No source was given", substring = true).assertDoesNotExist()
        assertEquals("https://en.wikipedia.org/wiki/Integrated_circuit", Images.page("Integrated circuit"))
        picture("en-about-made")
    }

    @Test
    fun `a reel that came with the app and names no source says so, and leads to its lesson`() {
        val reel = pack.reels[0]
        val lesson = pack.lessons.single()
        show(reel, Library.Origin(Library.Where.STARTER, null), lesson)
        compose.onNodeWithText("Came with the app, written by an AI model.").assertIsDisplayed()
        compose.onNodeWithText("Maths · Idea").assertIsDisplayed()
        compose.onNodeWithText("No source was given for what this reel says. A model wrote it, and a program checked its form, not its facts.").assertIsDisplayed()
        compose.onNodeWithText("Counting pairs").assertIsDisplayed()
        compose.onNodeWithText("Take the lesson").performClick()
        assertEquals(lesson, lessonTaken)
    }

    @Test
    fun `a reel whose facts were checked says what against, and what the check couldn't confirm`() {
        val reel = pack.reels[2].copy(basis = "Monty Hall problem", doubt = "That most people stay is not confirmed")
        show(reel, Library.Origin(Library.Where.MADE, "gemini-3.8-flash", checked = true))
        compose.onNodeWithText("Checked against: Wikipedia, Monty Hall problem").assertIsDisplayed()
        compose.onNodeWithText("A check could not confirm this: That most people stay is not confirmed").assertIsDisplayed()
        compose.onNodeWithText("A model wrote this reel, and its facts were then checked by the model a second time. That catches many mistakes, not all of them.").assertIsDisplayed()
        compose.onNodeWithText("No source was given", substring = true).assertDoesNotExist()
        picture("en-about-checked")
    }

    @Test
    fun `more like this and fewer like this take turns, and say what they do`() {
        show(news, null)
        compose.onNodeWithText("Say which way to take your feed from here.").assertIsDisplayed()
        compose.onNodeWithText("More like this").performClick()
        assertEquals(setOf(news.id), Store.kept.value.more)
        compose.onNodeWithText("Reels on this subject now come sooner in your feed.").assertIsDisplayed()
        assertTrue(Store.kept.value.taste.topics.getValue(news.topic).value > 0)

        compose.onNodeWithText("Fewer like this").performClick()
        assertEquals(setOf(news.id), Store.kept.value.fewer)
        assertTrue(Store.kept.value.more.isEmpty())
        compose.onNodeWithText("Reels on this subject now come later in your feed.").assertIsDisplayed()

        // Tapped again, it is taken back.
        compose.onNodeWithText("Fewer like this").performClick()
        assertTrue(Store.kept.value.fewer.isEmpty())
        compose.onNodeWithText("Say which way to take your feed from here.").assertIsDisplayed()
    }

    @Test
    fun `with no key a question goes on the list of things to learn`() {
        show(news, null)
        compose.onNodeWithText("Add to what I want to learn").assertIsNotEnabled()
        compose.onNodeWithText("What would you like to know?").performTextInput("How small can a transistor get?")
        compose.onNodeWithText("Add to what I want to learn").assertIsEnabled().performClick()
        assertEquals(listOf("How small can a transistor get?"), Store.kept.value.wishes)
        compose.onNodeWithText("Added to what you want to learn.").assertIsDisplayed()
        assertEquals(0, server.requestCount)
        assertTrue(Store.kept.value.asked.isEmpty())
    }

    @Test
    fun `with a key a question is answered on the page and kept with the reel`() {
        key()
        show(news, null)
        compose.onNodeWithText("Your question goes to Gemini with the reel, using your key. The answers are kept here.").assertIsDisplayed()
        server.enqueue(MockResponse().setBody("""{"models": [{"name": "models/gemini-3.8-flash"}]}"""))
        server.enqueue(MockResponse().setBody("""{"steps": [{"type": "model_output", "content": [{"type": "text", "text": " A few atoms across, in the lab. "}]}]}"""))
        compose.onNodeWithText("What would you like to know?").performTextInput("How small can a transistor get?")
        compose.onNodeWithText("Ask").performClick()
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            Store.kept.value.asked.isNotEmpty()
        }
        compose.waitForIdle()
        compose.onNodeWithText("How small can a transistor get?").assertIsDisplayed()
        compose.onNodeWithText("A few atoms across, in the lab.").assertIsDisplayed()
        assertEquals(listOf(Store.Asked("How small can a transistor get?", "A few atoms across, in the lab.", Store.today())), Store.kept.value.asked[news.id])
        picture("en-about-asked")

        // Google was told how to answer, and given the reel with the question. The key went in a header.
        server.takeRequest()
        val asked = server.takeRequest()
        assertEquals("AIza-test", asked.getHeader("x-goog-api-key"))
        val body = JSONObject(asked.body.readUtf8())
        assertEquals(Prompt.ANSWERER, body.getString("system_instruction"))
        assertTrue(news.hook in body.getString("input"))
        assertTrue(body.getString("input").endsWith("# The question\n\nHow small can a transistor get?\n"))

        // A second question is sent with the first and its answer.
        server.enqueue(MockResponse().setBody("""{"models": [{"name": "models/gemini-3.8-flash"}]}"""))
        server.enqueue(MockResponse().setBody("""{"steps": [{"type": "model_output", "content": [{"type": "text", "text": "Heat."}]}]}"""))
        compose.onNodeWithText("What would you like to know?").performTextInput("What stops it?")
        compose.onNodeWithText("Ask").performClick()
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            Store.kept.value.asked[news.id]?.size == 2
        }
        server.takeRequest()
        assertTrue("Q: How small can a transistor get?\nA: A few atoms across, in the lab.\n" in JSONObject(server.takeRequest().body.readUtf8()).getString("input"))
    }

    @Test
    fun `a question Google won't answer says why, and nothing is kept`() {
        key()
        show(news, null)
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error": {"code": "resource_exhausted", "message": "Quota exceeded for today."}}"""))
        compose.onNodeWithText("What would you like to know?").performTextInput("Why?")
        compose.onNodeWithText("Ask").performClick()
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.onAllNodes(androidx.compose.ui.test.hasText("Quota exceeded for today.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("The key's free allowance is used up for now. It starts again tomorrow.").assertIsDisplayed()
        assertTrue(Store.kept.value.asked.isEmpty())
        // The question is still in the box to try again.
        compose.onNodeWithText("Why?").assertIsDisplayed()
    }
}
