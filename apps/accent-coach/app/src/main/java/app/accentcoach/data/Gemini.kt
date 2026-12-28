package app.accentcoach.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The conversation partner: one of Google's Gemini models, asked with the learner's
 * own key. It is sent the recording of what was just said and what was said before
 * it, and answers with what it heard and what it says next. The key goes in a header,
 * never in an address. Nothing is kept by this class.
 */
object Gemini {

    /** Why Google wouldn't answer. */
    enum class Why { KEY, QUOTA, MISSING, OTHER }

    /** Google answered, but not with what was asked for. [said] is its own explanation, when it gave one. */
    class Refused(val why: Why, val said: String) : IOException(said)

    /** What the partner made of a recording, and what it says next. */
    data class Heard(val said: String, val reply: String, val fillers: List<String>, val better: String, val unclear: List<String>)

    /** One thing said earlier in the conversation: by the partner, or by the learner. */
    data class Line(val partner: Boolean, val text: String)

    /** Where the service is. Tests put a server of their own here. */
    internal var base = "https://generativelanguage.googleapis.com/v1beta/"

    /** The models with a free allowance, the best first. One that is gone, used up or can't take sound is passed over. */
    val PREFERRED = listOf("gemini-3.8-flash", "gemini-4-hydrogen", "gemini-3.6-flash", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-2.5-flash-lite")

    private const val LIMIT = 2_000_000

    /** How long Google gets to answer a recording, in milliseconds, before the next model is tried. Tests shorten it. */
    internal var patience = 45_000

    /** The models to try with [key], best first: the preferred ones Google lists for it, or all of them should none be listed. */
    fun models(key: String): List<String> {
        val reply = send(base + "models?pageSize=1000", null, key, patience / 2)
        if (reply.first !in 200..299) throw refusal(reply)
        val listed = try {
            JSONObject(reply.second).optJSONArray("models")?.let { all -> (0 until all.length()).mapNotNull { all.optJSONObject(it)?.optString("name")?.removePrefix("models/") } }
        } catch (_: Exception) {
            null
        }.orEmpty()
        return PREFERRED.filter(listed::contains).ifEmpty { PREFERRED }
    }

    /**
     * What [model] makes of [wav], a recording of the learner's latest words, after
     * [before] and keeping to [system]. Refuses with why, should Google.
     */
    fun turn(key: String, model: String, system: String, before: List<Line>, wav: ByteArray): Heard {
        fun said(role: String, part: JSONObject) = JSONObject().put("role", role).put("parts", JSONArray().put(part))
        val contents = JSONArray().put(said("user", JSONObject().put("text", "Let's begin.")))
        for (line in before) contents.put(said(if (line.partner) "model" else "user", JSONObject().put("text", line.text)))
        contents.put(
            said("user", JSONObject().put("inlineData", JSONObject().put("mimeType", "audio/wav").put("data", Base64.encodeToString(wav, Base64.NO_WRAP)))),
        )
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
        val reply = send(base + "models/$model:generateContent", body.toString(), key, patience)
        if (reply.first !in 200..299) throw refusal(reply)
        return heard(reply.second) ?: throw Refused(Why.OTHER, "The partner's answer couldn't be read.")
    }

    /** The answer in a reply's body: the JSON the model wrote, with or without a fence round it. Null when it isn't there. */
    internal fun heard(body: String): Heard? = try {
        val parts = JSONObject(body).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        // What a model thought on the way is not what it wrote.
        val text = (0 until parts.length()).map { parts.getJSONObject(it) }.filterNot { it.optBoolean("thought") }.joinToString("") { it.optString("text") }
        val json = JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1))
        fun list(name: String) = json.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
        Heard(json.optString("heard").trim(), json.optString("reply").trim(), list("fillers"), json.optString("better").trim(), list("unclear"))
            .takeIf { it.reply.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

    /** Whatever is answered at [url], errors included: the status and the body. With a [json] body it is posted. */
    private fun send(url: String, json: String?, key: String, patience: Int): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = patience
            conn.useCaches = false
            conn.setRequestProperty("x-goog-api-key", key)
            if (json != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(json.toByteArray()) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { String(it.readBytes().let { all -> if (all.size > LIMIT) all.copyOf(LIMIT) else all }) }.orEmpty()
            return status to body
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Why the partner didn't answer, in words that say what to do about it: what Google
     * said when it answered with a refusal, and otherwise what went wrong on the way
     * there, by name, so that it can be told apart from a wrong key or a used-up allowance.
     */
    fun explain(e: Exception): String = when {
        e is Refused && e.why == Why.KEY -> "Google didn't accept the key. Check it in the app's settings."
        e is Refused && e.why == Why.QUOTA -> "The key's free allowance is used up for now. Try again in a while."
        e is Refused && e.why == Why.MISSING -> "None of the models this app asks for is offered to this key. Google said: ${e.said}"
        e is Refused -> "Google answered, but not with a reply. It said: ${e.said}"
        e is java.net.SocketTimeoutException -> "Google took longer than ${patience / 1000} seconds to answer, so the wait was given up."
        e is java.net.UnknownHostException -> "Google's address couldn't be found. The phone is offline, or something on it is blocking generativelanguage.googleapis.com."
        e is java.net.ConnectException || e is java.net.NoRouteToHostException -> "The phone couldn't connect to Google. Check the connection."
        e is javax.net.ssl.SSLException -> "A secure connection to Google couldn't be made (${e.message?.take(120)})."
        e is IOException -> "The connection to Google broke off (${e.javaClass.simpleName}: ${e.message?.take(120)})."
        else -> "Something went wrong before Google could answer (${e.javaClass.simpleName}: ${e.message?.take(120)})."
    }

    private fun refusal(reply: Pair<Int, String>): Refused {
        val error = try {
            JSONObject(reply.second).optJSONObject("error")
        } catch (_: Exception) {
            null
        }
        val said = error?.optString("message").orEmpty().ifEmpty { "HTTP ${reply.first}" }.take(300)
        val code = (error?.optString("code").orEmpty() + " " + error?.optString("status").orEmpty()).lowercase()
        val why = when {
            reply.first == 401 || reply.first == 403 || "authentication" in code || "api key" in said.lowercase() || "api_key" in said.lowercase() -> Why.KEY
            reply.first == 429 || "exhausted" in code || "quota" in code || "rate_limit" in code -> Why.QUOTA
            reply.first == 404 -> Why.MISSING
            else -> Why.OTHER
        }
        return Refused(why, said)
    }
}
