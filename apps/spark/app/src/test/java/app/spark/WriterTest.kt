package app.spark

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Kind
import app.spark.core.Pace
import app.spark.core.Prompt
import app.spark.core.Visual
import app.spark.core.Watch
import app.spark.data.Courses
import app.spark.data.Gemini
import app.spark.data.Images
import app.spark.data.Library
import app.spark.data.News
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate

/**
 * A pack written on the phone, with a server on this machine standing in for Google and
 * for the news feeds. What the real service answers is for a phone with a real key to say.
 */
@RunWith(AndroidJUnit4::class)
class WriterTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val day = "2026-11-26"

    // The good pack the other tests read, cut into the two answers a model is asked for.
    private val pack = JSONObject(javaClass.getResource("/pack.json")!!.readText())
    private fun reel(id: String) = pack.getJSONArray("reels").let { all ->
        // A copy, so that a test can spoil one without spoiling the pack.
        JSONObject((0 until all.length()).map(all::getJSONObject).single { it.getString("id") == "$day-$id" }.toString())
    }
    private fun reels(vararg reels: JSONObject) = JSONObject().put("reels", JSONArray(reels.toList()))
    private val lessons get() = JSONObject().put("reels", JSONArray(listOf(reel("birthday")))).put("lessons", pack.getJSONArray("lessons"))

    // What the server does: the models it lists, and what it answers to each kind of request.
    private var models = listOf("gemini-3.8-flash", "gemini-4-hydrogen")
    private var understandsNewWay = true
    private var refuses: Pair<Int, String>? = null
    private var gone = setOf<String>()
    private var reelsAnswer: (again: Boolean) -> String = { reels(reel("chip"), reel("doors")).toString() }
    private var lessonsAnswer: () -> String = { lessons.toString() }

    // What the second look at the facts reports, given what it was asked to check.
    private var checkAnswer: (asked: String) -> String = { """{"problems": []}""" }
    private val checks = ArrayList<String>()

    // What is planned for a wish. Left alone, a wish is taken for a single question, which needs no path.
    private var planAnswer: (asked: String) -> String = { """{"parts": []}""" }
    private val plans = ArrayList<String>()

    // What the writer said it was doing each time something was asked of the server.
    private val stages = ArrayList<Pace.Stage?>()
    private val looked = ArrayList<String>()
    private val asked = ArrayList<RecordedRequest>()
    private val bodies = ArrayList<String>()

    private fun error(status: Int, code: String, message: String) = MockResponse().setResponseCode(status).setBody("""{"error": {"code": "$code", "message": "$message"}}""")

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                if (path == "/feed.xml") {
                    return MockResponse().setBody(
                        """<rss><channel><item><title>A new chip</title><description>It does one thing well.</description><link>https://example.com/chip</link></item></channel></rss>""",
                    )
                }
                stages += (Writer.state.value as? Writer.State.Working)?.stage
                // Standing in for Wikipedia: one article has a picture, the rest have none.
                if (path.startsWith("/w/api.php") && request.requestUrl?.queryParameter("prop") == "extracts") {
                    // The opening of each article asked about, but for one that isn't there.
                    val pages = request.requestUrl?.queryParameter("titles").orEmpty().split("|").filter { it != "No such article" }
                        .map { JSONObject().put("title", it).put("extract", "$it: what an encyclopedia says of it.") }
                    return MockResponse().setBody(JSONObject().put("query", JSONObject().put("pages", JSONArray(pages))).toString())
                }
                if (path.startsWith("/w/api.php")) {
                    looked += request.requestUrl?.queryParameter("titles").orEmpty()
                    val page = JSONObject().put("title", looked.last()).put("fullurl", "https://en.wikipedia.org/wiki/Monty_Hall_problem")
                    if (looked.last() == "Monty Hall problem") page.put("thumbnail", JSONObject().put("source", server.url("/img/doors.png").toString()))
                    return MockResponse().setBody(JSONObject().put("query", JSONObject().put("pages", JSONArray(listOf(page)))).toString())
                }
                if (path == "/img/doors.png") return MockResponse().setBody("not really a picture")
                asked += request
                val body = request.body.readUtf8()
                bodies += body
                refuses?.let { (status, code) -> return error(status, code, "Refused for the test.") }
                if (path.startsWith("/v1beta/models?")) {
                    return MockResponse().setBody(JSONObject().put("models", JSONArray(models.map { JSONObject().put("name", "models/$it") })).toString())
                }
                val json = JSONObject(body)
                val new = path == "/v1beta/interactions"
                if (new && !understandsNewWay) return error(400, "invalid_request", "Unknown field.")
                val model = if (new) json.getString("model") else path.substringAfter("/models/").substringBefore(":")
                if (model in gone) return error(404, "not_found", "No such model.")
                val text = if (new) json.getString("input") else json.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text")
                val told = if (new) json.getString("system_instruction") else json.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text")
                if (told == Prompt.CHECKER) checks += text
                if (told == Prompt.PLANNER) plans += text
                val answer = when {
                    told == Prompt.CHECKER -> checkAnswer(text)
                    told == Prompt.PLANNER -> planAnswer(text)
                    "Write today's reels" in text -> reelsAnswer("# What is wrong with it" in text)
                    else -> lessonsAnswer()
                }
                // Wrapped the way a model likes to wrap it.
                val wrapped = "```json\n$answer\n```"
                return MockResponse().setBody(
                    if (new) {
                        """{"status": "completed", "steps": [{"type": "thought", "content": [{"type": "text", "text": "Thinking."}]}, {"type": "model_output", "content": [{"type": "text", "text": ${JSONObject.quote(wrapped)}}]}]}"""
                    } else {
                        """{"candidates": [{"content": {"parts": [{"text": "Thinking.", "thought": true}, {"text": ${JSONObject.quote(wrapped)}}]}, "finishReason": "STOP"}]}"""
                    },
                )
            }
        }
        server.start()
        Gemini.base = server.url("/v1beta/").toString()
        News.feeds = listOf(News.Feed("Example News", server.url("/feed.xml").toString()))
        Images.api = server.url("/w/api.php").toString()
        Images.ours = { true }
        Images.reset()
        Library.base = null
        Library.load(context)
        Store.today = { LocalDate.parse(day).toEpochDay() }
        Store.load(context)
        Writer.today = { LocalDate.parse(day) }
        Writer.load(context)
        Courses.load(context)
    }

    @After
    fun stop() = server.shutdown()

    /** Gives a key and waits until Google has been asked about it. */
    private fun key(key: String) {
        Writer.key(context, key)
        val until = System.currentTimeMillis() + 10_000
        while (Writer.state.value in listOf(Writer.State.Idle, Writer.State.Checking) && key.isNotEmpty() && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun write(quiet: Boolean = false, now: Long = 0) = runBlocking { Writer.write(context, quiet, now) }
    private val shelf get() = Library.shelf.value
    private val written get() = bodies.filter { "Write today's" in it }

    @Test
    fun `a key is kept out of backups, tried on Google, and can be taken back`() {
        assertNull(Writer.key.value)
        key(" my-secret\n")
        assertEquals(Writer.State.Works, Writer.state.value)
        assertEquals("my-secret", Writer.key.value)
        assertEquals("my-secret", File(context.noBackupFilesDir, "gemini.key").readText())
        // It goes in a header, never in an address, and the feed being full, nothing is written yet.
        assertEquals("my-secret", asked.single().getHeader("x-goog-api-key"))
        assertFalse("my-secret" in asked.single().path.orEmpty())
        assertEquals(40, shelf.reels.size)

        Writer.load(context)
        assertEquals("my-secret", Writer.key.value)
        key("")
        assertNull(Writer.key.value)
        assertFalse(File(context.noBackupFilesDir, "gemini.key").exists())
    }

    @Test
    fun `a key Google turns down is said to be wrong`() {
        refuses = 401 to "authentication"
        key("wrong")
        assertEquals(Writer.State.Failed(Writer.Why.KEY, "Refused for the test."), Writer.state.value)
    }

    @Test
    fun `the pack is asked for in two answers, checked, and put on the shelf`() {
        Store.wish("game theory")
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertTrue(Writer.written(context))
        assertEquals(43, shelf.reels.size)
        assertEquals(9, shelf.lessons.size)
        assertEquals(Kind.NEWS, shelf.reels.getValue("$day-chip").kind)
        assertEquals("$day-pairs", shelf.reels.getValue("$day-birthday").lesson)

        // Each request carried the rules, examples from the starter pack, the reader, and the day's story.
        assertEquals(2, written.size)
        val (reels, lessons) = written.map { JSONObject(it) }
        assertEquals("gemini-3.8-flash", reels.getString("model"))
        assertFalse(reels.getBoolean("store"))
        val system = reels.getString("system_instruction")
        assertTrue("# The rules" in system && "one screen" in system)
        assertTrue("# Examples" in system && "2026-11-25-" in system)
        assertFalse("A scheduled run" in system)
        val ask = reels.getString("input")
        assertTrue("- game theory" in ask)
        assertTrue("publisher: Example News | title: A new chip | summary: It does one thing well. | url: https://example.com/chip" in ask)
        // The lessons are asked for knowing the hooks just written, so they aren't written twice.
        assertTrue("- A new chip does one thing well." in lessons.getString("input"))
        assertTrue("\"mistakes\"" in lessons.getString("system_instruction"))

        // Kept for the next time the app opens, and not written twice in a day.
        Library.load(context)
        assertEquals(43, shelf.reels.size)
        write()
        assertEquals(2, written.size)
    }

    @Test
    fun `an answer that breaks a rule is sent back once with what was wrong`() {
        val long = reel("doors").put("hook", "x".repeat(91))
        reelsAnswer = { again -> if (again) reels(reel("chip"), reel("doors")).toString() else reels(reel("chip"), long).toString() }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertEquals(3, written.size)
        val again = JSONObject(written[1]).getString("input")
        assertTrue("# Your earlier answer" in again)
        assertTrue("- $day-doors: \"hook\" is 91 characters; the most is 90" in again)
    }

    @Test
    fun `the writer says which stage it is at, for the bar to show`() {
        val long = reel("doors").put("hook", "x".repeat(91))
        val photo = reel("doors").put("visual", JSONObject().put("kind", "image").put("wiki", "Monty Hall problem").put("alt", "Three doors"))
        reelsAnswer = { again -> if (again) reels(reel("chip"), photo).toString() else reels(reel("chip"), long).toString() }
        key("k")
        stages.clear()
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        // The models are listed while the news is read; then the reels, their facts checked, sent back once and checked
        // again, the lessons and their check, and the picture looked up and fetched.
        assertEquals(
            listOf(
                Pace.Stage.NEWS, Pace.Stage.REELS, Pace.Stage.REELS_CHECK, Pace.Stage.REELS_AGAIN, Pace.Stage.REELS_AGAIN,
                Pace.Stage.LESSONS, Pace.Stage.LESSONS_CHECK, Pace.Stage.PICTURES, Pace.Stage.PICTURES,
            ),
            stages.filterNotNull(),
        )
    }

    @Test
    fun `a photograph is looked up and fetched as the pack is written, and one that isn't to be had is left out`() {
        val found = reel("doors").put("visual", JSONObject().put("kind", "image").put("wiki", "Monty Hall problem").put("alt", "Three doors, one open"))
        val bare = reel("chip").put("visual", JSONObject().put("kind", "image").put("wiki", "A chip nobody photographed").put("alt", "A chip"))
        reelsAnswer = { reels(bare, found).toString() }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertEquals(listOf("A chip nobody photographed", "Monty Hall problem"), looked)
        assertEquals(Visual.Image("Monty Hall problem", "Three doors, one open"), shelf.reels.getValue("$day-doors").visual)
        // The reel whose article has no picture is kept, and reads the same without one.
        assertNull(shelf.reels.getValue("$day-chip").visual)
        // The picture is on the phone before the reel is ever shown.
        val kept = Images.find(context, "Monty Hall problem")!!
        assertEquals("not really a picture", kept.file.readText())
        assertEquals("https://en.wikipedia.org/wiki/Monty_Hall_problem", kept.page)
        assertEquals(2, looked.size)
    }

    @Test
    fun `the facts of each answer are checked a second time, against Wikipedia and the day's news`() {
        val based = reel("doors").put("basis", "Monty Hall problem")
        reelsAnswer = { reels(reel("chip"), based).toString() }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        // One check of the reels and one of the lessons, each given what was written and the evidence for it.
        assertEquals(2, checks.size)
        assertTrue("# To check" in checks[0] && "$day-doors" in checks[0])
        assertTrue("- $day-doors: Monty Hall problem: what an encyclopedia says of it." in checks[0])
        assertTrue("- $day-chip: A new chip. It does one thing well." in checks[0])
        assertTrue("$day-pairs" in checks[1])
        // The pack says it was checked, and the reel what against.
        assertEquals(Library.Origin(Library.Where.MADE, "gemini-3.8-flash", checked = true), shelf.origins["$day-doors"])
        assertEquals("Monty Hall problem", shelf.reels.getValue("$day-doors").basis)
        assertNull(shelf.reels.getValue("$day-doors").doubt)
        // Nothing was found, so nothing was sent back.
        assertEquals(2, written.size)
    }

    @Test
    fun `what a check finds is sent back once, then what is still wrong is left out and what can't be confirmed is kept with a note`() {
        val doubted = reel("doors").put("doubt", "Something the writer wrote here itself.")
        reelsAnswer = { reels(reel("chip"), doubted).toString() }
        checkAnswer = { asked ->
            if ("$day-chip" in asked) {
                """{"problems": [{"id": "$day-chip", "verdict": "wrong", "what": "The chip does two things, not one"},
                                 {"id": "$day-doors", "verdict": "unsupported", "what": "That most people stay is not confirmed"},
                                 {"id": "$day-nobody", "verdict": "wrong", "what": "Not a reel that was asked about"}]}"""
            } else {
                """{"problems": []}"""
            }
        }
        key("k")
        write()
        // Reels, sent back with what the check found, then the lessons, which the check passed.
        assertEquals(3, written.size)
        val again = JSONObject(written[1]).getString("input")
        assertTrue("- $day-chip: a check of the facts found this wrong: The chip does two things, not one." in again)
        assertTrue("- $day-doors: a check of the facts found this unsupported: " in again)
        // The second answer was checked too: three checks in all.
        assertEquals(3, checks.size)
        assertEquals(Writer.State.Done(reels = 2, lessons = 1), Writer.state.value)
        assertFalse("$day-chip" in shelf.reels)
        assertEquals("That most people stay is not confirmed", shelf.reels.getValue("$day-doors").doubt)
        assertTrue(shelf.origins.getValue("$day-doors").checked)
    }

    @Test
    fun `a lesson found wrong is left out with the reel that leads to it, and a check that can't be made leaves the pack unchecked`() {
        checkAnswer = { asked -> if ("$day-pairs" in asked) """{"problems": [{"id": "$day-pairs", "verdict": "wrong", "what": "Four people make six pairs, which it gets wrong"}]}""" else "I can't help with that." }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 2, lessons = 0), Writer.state.value)
        assertFalse("$day-pairs" in shelf.lessons)
        assertFalse("$day-birthday" in shelf.reels)
        // The reels' check gave no answer that could be read: they are kept, and the pack doesn't claim to be checked.
        assertTrue("$day-doors" in shelf.reels)
        assertFalse(shelf.origins.getValue("$day-doors").checked)
    }

    @Test
    fun `a wish is planned as a path, and the day's lesson is written as its first part`() {
        Store.wish("how chances work")
        val parts = (1..5).joinToString(", ") { """{"title": "Part $it of chances", "aim": "Understand thing $it."}""" }
        planAnswer = { """{"title": "Thinking in chances", "parts": [$parts]}""" }
        val id = "$day-thinking-in-chances"
        lessonsAnswer = {
            val answer = JSONObject(lessons.toString())
            answer.getJSONArray("lessons").getJSONObject(0).put("path", id).put("part", 1)
            answer.toString()
        }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)

        // The wish was put to the planner once, and what came back is kept as the path.
        assertTrue(plans.single().startsWith("# Wanted\n\nhow chances work\n"))
        val path = Courses.all.value.single()
        assertEquals(listOf(id, "how chances work", "Thinking in chances"), listOf(path.id, path.wish, path.title))
        assertEquals(5, path.parts.size)
        // The lessons were asked for with the path's first part among them, and the lesson that came back is that part.
        val ask = JSONObject(written[1]).getString("input")
        assertTrue("Part 1 of 5 of the path \"Thinking in chances\"" in ask)
        assertTrue("\"path\": \"$id\" and \"part\": 1" in ask)
        val lesson = shelf.lessons.getValue("$day-pairs")
        assertEquals(id to 1, lesson.path to lesson.part)
        // So the path has moved on: its second part is next, and it is still there when the app opens again.
        assertEquals(1, path.written)
        assertEquals(2, path.next)
        Courses.load(context)
        assertEquals(path, Courses.all.value.single())
    }

    @Test
    fun `a wish that is one question gets no path and isn't planned twice, and a lesson can't claim a path it wasn't given`() {
        Store.wish("why is the sky blue?")
        lessonsAnswer = {
            val answer = JSONObject(lessons.toString())
            answer.getJSONArray("lessons").getJSONObject(0).put("path", "$day-somewhere-else").put("part", 4)
            answer.toString()
        }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertEquals(1, plans.size)
        // Remembered as needing no path, so that it isn't asked about every day.
        assertTrue(Courses.all.value.single().parts.isEmpty())
        assertTrue("# Paths" !in JSONObject(written[1]).getString("input"))
        // The lesson is kept, on its own.
        assertNull(shelf.lessons.getValue("$day-pairs").path)
        assertNull(shelf.lessons.getValue("$day-pairs").part)
    }

    @Test
    fun `a pack says which model wrote it, and a reel keeps the picture behind it only if there is one`() {
        val scenic = reel("doors").put("background", "Monty Hall problem")
        val bare = reel("chip").put("background", "A chip nobody photographed")
        reelsAnswer = { reels(bare, scenic).toString() }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertEquals("Monty Hall problem", shelf.reels.getValue("$day-doors").backdrop)
        assertNull(shelf.reels.getValue("$day-chip").backdrop)
        // A background is asked for larger than a picture on the page, and is on the phone before the reel is shown.
        assertNotNull(Images.find(context, "Monty Hall problem", Images.BACKDROP))
        assertEquals(2, looked.size)
        assertEquals(Library.Origin(Library.Where.MADE, "gemini-3.8-flash", checked = true), shelf.origins["$day-doors"])
    }

    @Test
    fun `the model is told which reels the reader asked for more of and fewer of`() {
        val (liked, disliked) = shelf.reels.values.take(2)
        Store.lean(liked, true)
        Store.lean(disliked, false)
        key("k")
        write()
        val ask = JSONObject(written[0]).getString("input")
        assertTrue("## More like these" in ask && "- ${liked.hook} [" in ask)
        assertTrue(ask.indexOf(disliked.hook) > ask.indexOf("## Fewer like these"))
    }

    @Test
    fun `a lesson turned down only for its scene is kept without the scene`() {
        // The same lesson, with a move made on a thing that was never drawn: sent back once, and wrong again.
        val broken = lessons.toString().replace("\"do\":\"flash\",\"thing\":\"n\"", "\"do\":\"flash\",\"thing\":\"nobody\"")
        assertTrue(broken != lessons.toString())
        lessonsAnswer = { broken }
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertEquals(3, written.size)
        assertTrue("there is no thing \"nobody\"" in JSONObject(written[2]).getString("input"))
        val steps = shelf.lessons.getValue("$day-pairs").steps
        assertNull(steps[3].picture)
        // Its other pictures are as they were.
        assertTrue(steps[0].reveal != null && steps[3].reveal != null)
        assertEquals("$day-pairs", shelf.reels.getValue("$day-birthday").lesson)
    }

    @Test
    fun `what still breaks a rule is left out, and so is news with a link nobody gave`() {
        val invented = reel("chip").put("id", "$day-rumour").put("source", JSONObject().put("title", "Example News").put("url", "https://example.com/made-up"))
        val sourced = reel("doors").put("source", JSONObject().put("title", "Somewhere").put("url", "https://example.com/somewhere"))
        reelsAnswer = { reels(reel("chip"), invented, sourced, reel("doors").put("id", "$day-long").put("hook", "x".repeat(91))).toString() }
        key("k")
        write()
        // Asked again, it answered the same: the good ones are kept, and a puzzle carries no source.
        assertEquals(3, written.size)
        assertTrue("- $day-rumour: a news reel's \"source\" must be one of the stories given" in JSONObject(written[1]).getString("input"))
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        assertFalse("$day-rumour" in shelf.reels)
        assertFalse("$day-long" in shelf.reels)
        assertNull(shelf.reels.getValue("$day-doors").source)
    }

    @Test
    fun `a model that is gone is passed over, and the older way of asking is used when the new one isn't understood`() {
        gone = setOf("gemini-3.8-flash")
        understandsNewWay = false
        key("k")
        write()
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
        val paths = asked.map { it.path.orEmpty() }
        assertTrue("/v1beta/models/gemini-4-hydrogen:generateContent" in paths)
        assertTrue(asked.all { it.getHeader("x-goog-api-key") == "k" && "k=" !in it.path.orEmpty() && "key=" !in it.path.orEmpty() })
        // Once a model has answered, the rest of the pack is asked of it.
        assertEquals(1, paths.count { "gemini-3.8-flash" in it })
    }

    @Test
    fun `an allowance used up and a phone offline are told apart`() {
        key("k")
        refuses = 429 to "quota_exceeded"
        write()
        assertEquals(Writer.State.Failed(Writer.Why.QUOTA, "Refused for the test."), Writer.state.value)
        assertFalse(Writer.written(context))

        refuses = null
        server.shutdown()
        write()
        assertEquals(Writer.State.Failed(Writer.Why.OFFLINE), Writer.state.value)
        assertEquals(40, shelf.reels.size)
    }

    @Test
    fun `left to itself the app asks only when the feed is running out or has gone old`() {
        key("k")
        assertFalse(Writer.needed())
        write(quiet = true, now = 10_000_000)
        assertEquals(0, written.size)

        // A week and a day after its newest pack, the feed is old.
        Writer.today = { LocalDate.parse("2026-12-03") }
        assertTrue(Writer.needed())
        Writer.today = { LocalDate.parse("2026-12-02") }
        assertFalse(Writer.needed())

        // Fewer reels left than the day's goal asks for: time to write.
        Writer.today = { LocalDate.parse(day) }
        for (reel in shelf.reels.values.take(31)) Store.watched(reel, Watch(1.0), lessonsLeft = true)
        assertTrue(Writer.needed())
        write(quiet = true, now = 10_000_000)
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
    }

    @Test
    fun `with every lesson taken the app asks for more, however many reels are left`() {
        key("k")
        val lessons = shelf.lessons.values.toList()
        for (lesson in lessons.dropLast(1)) Store.finished(lesson, Store.Score(1, 1), lessonsLeft = true)
        assertFalse(Writer.needed())
        Store.finished(lessons.last(), Store.Score(1, 1), lessonsLeft = false)
        assertTrue(Writer.needed())
    }

    @Test
    fun `after a try that failed, the app waits an hour before trying by itself again`() {
        key("k")
        for (reel in shelf.reels.values.take(31)) Store.watched(reel, Watch(1.0), lessonsLeft = true)
        refuses = 429 to "quota_exceeded"
        write(quiet = true, now = 10_000_000)
        val after = asked.size
        refuses = null
        write(quiet = true, now = 10_000_000 + 59 * 60 * 1000)
        assertEquals(after, asked.size)
        write(quiet = true, now = 10_000_000 + 61 * 60 * 1000)
        assertEquals(Writer.State.Done(reels = 3, lessons = 1), Writer.state.value)
    }

    @Test
    fun `an answer is read in either shape, and what the model thought is not what it wrote`() {
        assertEquals("Hello.", Gemini.written("""{"steps": [{"type": "thought", "content": [{"type": "text", "text": "Hm."}]}, {"type": "model_output", "content": [{"type": "text", "text": "Hel"}, {"type": "text", "text": "lo."}]}]}"""))
        assertEquals("Hello.", Gemini.written("""{"candidates": [{"content": {"parts": [{"text": "Hm.", "thought": true}, {"text": "Hello."}]}}]}"""))
        assertNull(Gemini.written("""{"status": "failed"}"""))
        assertNull(Gemini.written("<html>"))
    }
}
