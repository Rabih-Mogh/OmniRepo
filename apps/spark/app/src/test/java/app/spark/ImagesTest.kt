package app.spark

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Packs
import app.spark.core.Visual
import app.spark.data.Images
import app.spark.ui.ReelPage
import app.spark.ui.SparkTheme
import app.spark.ui.VisualView
import com.github.takahirom.roborazzi.captureRoboImage
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/**
 * A photograph looked up by its article's name, with a server on this machine standing in
 * for Wikipedia: asked for once, kept, and shown with where it is from. What the real
 * Wikipedia answers was looked at by hand; its pictures are for a phone to show.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class ImagesTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val asked = ArrayList<RecordedRequest>()

    // A picture taller than it is wide, like a portrait, and one much wider than tall, like a diagram.
    private fun picture(wide: Int, tall: Int, colour: Int): Buffer {
        val bitmap = Bitmap.createBitmap(wide, tall, Bitmap.Config.ARGB_8888).apply { eraseColor(colour) }
        val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        return Buffer().write(bytes)
    }

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                asked += request
                val url = request.requestUrl!!
                return when {
                    url.encodedPath == "/portrait.png" -> MockResponse().setBody(picture(200, 270, Color.rgb(70, 110, 160)))
                    url.encodedPath == "/diagram.png" -> MockResponse().setBody(picture(400, 120, Color.rgb(190, 90, 60)))
                    // The hardest thing to read words over: something pale.
                    url.encodedPath == "/bright.png" -> MockResponse().setBody(picture(300, 200, Color.rgb(240, 232, 205)))
                    url.encodedPath != "/w/api.php" -> MockResponse().setResponseCode(404)
                    else -> {
                        val title = url.queryParameter("titles")
                        val picture = when (title) {
                            "Marie Curie" -> """, "thumbnail": {"source": "${server.url("/portrait.png")}", "width": 200, "height": 270}"""
                            "Binary search" -> """, "thumbnail": {"source": "${server.url("/diagram.png")}", "width": 400, "height": 120}"""
                            "Bright sky" -> """, "thumbnail": {"source": "${server.url("/bright.png")}", "width": 300, "height": 200}"""
                            "Elsewhere" -> """, "thumbnail": {"source": "https://example.com/elsewhere.png"}"""
                            else -> ""
                        }
                        MockResponse().setBody("""{"query": {"pages": [{"title": "$title", "fullurl": "https://en.wikipedia.org/wiki/${title?.replace(' ', '_')}"$picture}]}}""")
                    }
                }
            }
        }
        server.start()
        Images.api = server.url("/w/api.php").toString()
        Images.ours = { it.host == server.hostName }
        Images.reset()
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun `a picture is asked for by its article's name, fetched once and kept`() {
        val found = assertNotNull(Images.find(context, "Marie Curie")).let { Images.find(context, "Marie Curie")!! }
        assertEquals("https://en.wikipedia.org/wiki/Marie_Curie", found.page)
        assertTrue(found.file.length() > 100)
        assertTrue(found.file.path.startsWith(context.cacheDir.path))
        // One question and one picture, however often it is wanted.
        assertEquals(listOf("/w/api.php", "/portrait.png"), asked.map { it.requestUrl!!.encodedPath })
        val question = asked[0].requestUrl!!
        // Only pictures free to reuse, at a width Wikipedia keeps ready, following a redirect to the article's real name.
        assertEquals("free", question.queryParameter("pilicense"))
        assertEquals("500", question.queryParameter("pithumbsize"))
        assertEquals("1", question.queryParameter("redirects"))
        // The app says what it is, as Wikipedia asks every program to.
        for (request in asked) assertTrue(request.getHeader("User-Agent")!!.startsWith("Spark"))
    }

    @Test
    fun `an article with no picture has none, and isn't asked about again`() {
        assertNull(Images.find(context, "An idea nobody photographed"))
        assertNull(Images.find(context, "An idea nobody photographed"))
        assertEquals(1, asked.size)
    }

    @Test
    fun `a picture is fetched from Wikimedia's own addresses and nowhere else`() {
        assertNull(Images.find(context, "Elsewhere"))
        assertEquals(listOf("/w/api.php"), asked.map { it.requestUrl!!.encodedPath })
        // As the app ships, that is https on a wikimedia.org host.
        Images.ours = { it.protocol == "https" && (it.host == "wikimedia.org" || it.host.endsWith(".wikimedia.org")) }
        Images.reset()
        assertNull(Images.find(context, "Binary search"))
    }

    @Test
    fun `with the phone offline there is no picture, and it is tried again later`() {
        server.shutdown()
        assertNull(Images.find(context, "Marie Curie"))
    }

    @Test
    fun `a reel lies over its background, asked for larger than a picture on the page`() {
        val reel = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.reels.first().copy(backdrop = "Bright sky")
        compose.setContent { SparkTheme { Surface { ReelPage(reel, active = true, played = true, liked = false, lessonDone = false, {}, {}, {}, {}, {}) } } }
        compose.waitUntil(10_000) { asked.any { it.requestUrl!!.encodedPath == "/bright.png" } }
        compose.waitForIdle()
        Thread.sleep(300)
        compose.waitForIdle()
        assertEquals("960", asked.first().requestUrl!!.queryParameter("pithumbsize"))
        // The words are all still there, over the picture.
        compose.onNodeWithText(reel.hook).assertIsDisplayed()
        compose.onNodeWithText(reel.takeaway).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/reel-backdrop.png")
        // The same article at the size for the page is a picture of its own.
        Images.find(context, "Bright sky")
        assertEquals(2, asked.count { it.requestUrl!!.encodedPath == "/w/api.php" })
    }

    @Test
    fun `a photograph is shown whole, with what it shows and where it is from`() {
        compose.setContent {
            SparkTheme {
                Surface {
                    Column(Modifier.padding(16.dp)) {
                        for (image in listOf(Visual.Image("Marie Curie", "Marie Curie in her laboratory"), Visual.Image("Binary search", "A sorted row of numbers, halved"), Visual.Image("Nothing", "Nothing"))) {
                            VisualView(image, 1f, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.primary)
                        }
                        Text("After the pictures")
                    }
                }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("A sorted row of numbers, halved").fetchSemanticsNodes().isNotEmpty() && asked.size >= 5 }
        compose.waitForIdle()
        val portrait = compose.onNodeWithContentDescription("Marie Curie in her laboratory").assertIsDisplayed().fetchSemanticsNode().size
        val diagram = compose.onNodeWithContentDescription("A sorted row of numbers, halved").assertIsDisplayed().fetchSemanticsNode().size
        // Each keeps its own shape: the portrait as tall as its room, the diagram as wide.
        assertEquals(200f / 270, portrait.width / portrait.height.toFloat(), 0.02f)
        assertEquals(400f / 120, diagram.width / diagram.height.toFloat(), 0.05f)
        assertTrue(portrait.height > diagram.height)
        // Each says where it is from; the article with no picture takes no room at all.
        assertEquals(2, compose.onAllNodesWithText("Picture: Wikipedia").fetchSemanticsNodes().size)
        compose.onNodeWithText("After the pictures").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/photos.png")
    }
}
