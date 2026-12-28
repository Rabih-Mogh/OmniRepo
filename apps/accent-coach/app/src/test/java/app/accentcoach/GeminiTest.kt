package app.accentcoach

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.accentcoach.data.Gemini
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import kotlin.concurrent.thread

/** The partner's requests, made to a server of the test's own that answers as Google would. */
@RunWith(AndroidJUnit4::class)
class GeminiTest {
    private lateinit var server: ServerSocket
    /** Each request made: its path, the key in its header, and its body. */
    private val asked = ArrayList<Triple<String, String?, String>>()
    private var answers = ArrayDeque<Pair<Int, String>>()
    private val real = Gemini.base

    /** A server that reads one request at a time and gives the next of [answers] to it. */
    @Before
    fun setUp() {
        server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            try {
                while (true) server.accept().use { socket ->
                    val input = socket.getInputStream().buffered()
                    fun line(): String = buildString {
                        while (true) {
                            val c = input.read()
                            if (c < 0 || c == '\n'.code) break
                            if (c != '\r'.code) append(c.toChar())
                        }
                    }
                    val path = line().split(' ')[1]
                    val headers = generateSequence { line().takeIf { it.isNotEmpty() } }.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
                    val body = String(input.readNBytes(headers["content-length"]?.toInt() ?: 0))
                    asked += Triple(path, headers["x-goog-api-key"], body)
                    val (status, answer) = answers.removeFirst()
                    val bytes = answer.toByteArray()
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 $status X\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(bytes)
                        flush()
                    }
                }
            } catch (_: SocketException) {
                // Closed at the end of the test.
            }
        }
        Gemini.base = "http://127.0.0.1:${server.localPort}/v1beta/"
    }

    @After
    fun tearDown() {
        server.close()
        Gemini.base = real
    }

    private fun answer(json: String) = JSONObject().put(
        "candidates",
        org.json.JSONArray().put(JSONObject().put("content", JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", json))))),
    ).toString()

    @Test
    fun theModelsTriedAreThePreferredOnesGoogleListsForTheKey() {
        answers += 200 to """{"models": [{"name": "models/gemini-3.6-flash"}, {"name": "models/gemini-3.8-flash"}, {"name": "models/other"}]}"""
        assertEquals(listOf("gemini-3.8-flash", "gemini-3.6-flash"), Gemini.models("my-key"))
        // The key goes in a header, never in the address.
        assertEquals("my-key", asked.single().second)
        assertFalse("my-key" in asked.single().first)
    }

    @Test
    fun aTurnSendsTheRecordingAndWhatWasSaidBeforeAndReadsWhatThePartnerHeard() {
        answers += 200 to answer("""```json
            {"heard": "Um, I work in a bank.", "reply": "What do you do there?", "fillers": ["um"], "better": "", "unclear": ["bank"]}
            ```""")
        val before = listOf(Gemini.Line(true, "So, what do you do?"))
        val heard = Gemini.turn("k", "gemini-3.8-flash", "Be a partner.", before, byteArrayOf(1, 2, 3))
        assertEquals(Gemini.Heard("Um, I work in a bank.", "What do you do there?", listOf("um"), "", listOf("bank")), heard)

        val (path, key, body) = asked.single()
        assertEquals("/v1beta/models/gemini-3.8-flash:generateContent", path)
        assertEquals("k", key)
        val sent = JSONObject(body)
        assertEquals("Be a partner.", sent.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        val contents = sent.getJSONArray("contents")
        assertEquals(listOf("user", "model", "user"), (0 until contents.length()).map { contents.getJSONObject(it).getString("role") })
        assertEquals("So, what do you do?", contents.getJSONObject(1).getJSONArray("parts").getJSONObject(0).getString("text"))
        val sound = contents.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData")
        assertEquals("audio/wav", sound.getString("mimeType"))
        assertEquals("AQID", sound.getString("data"))
    }

    @Test
    fun aKeyGoogleDoesNotAcceptAndAnAllowanceUsedUpAreToldApart() {
        answers += 400 to """{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key.", "status": "INVALID_ARGUMENT"}}"""
        assertEquals(Gemini.Why.KEY, assertThrows(Gemini.Refused::class.java) { Gemini.models("bad") }.why)
        answers += 429 to """{"error": {"code": 429, "message": "Quota exceeded.", "status": "RESOURCE_EXHAUSTED"}}"""
        assertEquals(Gemini.Why.QUOTA, assertThrows(Gemini.Refused::class.java) { Gemini.turn("k", "m", "s", emptyList(), ByteArray(1)) }.why)
        answers += 404 to """{"error": {"message": "models/m is not found"}}"""
        assertEquals(Gemini.Why.MISSING, assertThrows(Gemini.Refused::class.java) { Gemini.turn("k", "m", "s", emptyList(), ByteArray(1)) }.why)
    }

    @Test
    fun anAnswerThatIsNotWhatWasAskedForIsNotTakenForOne() {
        assertNull(Gemini.heard("not json"))
        assertNull(Gemini.heard(answer("""{"heard": "hello"}""")))
        assertTrue(Gemini.heard(answer("""{"heard": "", "reply": "Could you say that again?"}"""))!!.said.isEmpty())
    }

    @Test
    fun whatWentWrongIsSaidByNameSoThatItCanBeToldFromAWrongKey() {
        assertTrue(Gemini.explain(Gemini.Refused(Gemini.Why.KEY, "x")).startsWith("Google didn't accept the key."))
        assertTrue(Gemini.explain(Gemini.Refused(Gemini.Why.QUOTA, "x")).startsWith("The key's free allowance is used up"))
        assertTrue("Google said: models/m is not found" in Gemini.explain(Gemini.Refused(Gemini.Why.MISSING, "models/m is not found")))
        assertTrue("It said: The model is overloaded." in Gemini.explain(Gemini.Refused(Gemini.Why.OTHER, "The model is overloaded.")))
        assertTrue(Gemini.explain(java.net.SocketTimeoutException("timeout")).startsWith("Google took longer than"))
        assertTrue("blocking generativelanguage.googleapis.com" in Gemini.explain(java.net.UnknownHostException("generativelanguage.googleapis.com")))
        assertTrue(Gemini.explain(java.net.ConnectException("refused")).startsWith("The phone couldn't connect"))
        assertTrue("IllegalArgumentException: Unexpected char" in Gemini.explain(IllegalArgumentException("Unexpected char 0x0a in header")))
    }

    @Test
    fun aServerThatNeverAnswersIsGivenUpOnInsteadOfWaitedForForEver() {
        val before = Gemini.patience
        Gemini.patience = 300
        // Nothing is queued to answer with, so the server takes the request and then says nothing.
        val silent = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val held = ArrayList<java.net.Socket>()
        thread(isDaemon = true) { runCatching { while (true) held += silent.accept() } }
        Gemini.base = "http://127.0.0.1:${silent.localPort}/v1beta/"
        try {
            assertThrows(java.net.SocketTimeoutException::class.java) { Gemini.turn("k", "m", "s", emptyList(), ByteArray(1)) }
        } finally {
            Gemini.patience = before
            held.forEach { it.close() }
            silent.close()
        }
    }
}
