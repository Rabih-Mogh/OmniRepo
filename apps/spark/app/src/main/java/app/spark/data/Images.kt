package app.spark.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * The photographs a reel or a lesson can show. A pack names an English Wikipedia article;
 * the picture at the head of that article is looked up here, fetched once and kept in the
 * app's cache. Wikipedia offers only pictures that are free to reuse for this, and the app
 * shows where each came from.
 */
object Images {

    /** A picture on the phone: its [file], and the [page] it heads. */
    class Found(val file: File, val page: String)

    /** Where Wikipedia answers questions about its pages. Tests put a server of their own here, or null to look nothing up. */
    internal var api: String? = "https://en.wikipedia.org/w/api.php"

    /** The article's own page, for a line that says where a picture is from. */
    fun page(article: String): String = "https://en.wikipedia.org/wiki/" + URLEncoder.encode(article.trim().replace(' ', '_'), "UTF-8")

    /** Whether a picture's address is one of Wikimedia's own. Nothing is fetched from anywhere else. */
    internal var ours: (URL) -> Boolean = { it.protocol == "https" && (it.host == "wikimedia.org" || it.host.endsWith(".wikimedia.org")) }

    /** How wide a picture is asked for, in pixels: widths Wikimedia keeps ready. One for a picture on the page, one to lie behind a whole reel. */
    const val WIDE = 500
    const val BACKDROP = 960
    private const val LIMIT = 2_000_000

    // The most pictures kept on the phone.
    private const val KEPT = 150

    // Wikimedia asks every program to say what it is and where to find its makers.
    private val AGENT = mapOf("User-Agent" to "Spark (Android app; https://github.com/Rabih-Mogh/OmniRepo)")

    // Articles found to have no picture, so they aren't asked about again until the app restarts.
    private val bare: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /**
     * The picture for [article], from the cache or, the first time, from Wikipedia. Null
     * when there is no such article, it has no picture free to reuse, or the phone is
     * offline. Waits for the network: not for the main thread.
     */
    @Synchronized
    fun find(context: Context, article: String, wide: Int = WIDE): Found? {
        val address = api ?: return null
        val name = name(article) + if (wide == WIDE) "" else "-$wide"
        val dir = File(context.cacheDir, "images")
        val picture = File(dir, "$name.img")
        val page = File(dir, "$name.txt")
        if (picture.length() > 0 && page.exists()) return Found(picture, page.readText())
        if (name in bare) return null
        return try {
            val asked = "$address?action=query&format=json&formatversion=2&redirects=1&prop=pageimages%7Cinfo&piprop=thumbnail" +
                "&pithumbsize=$wide&pilicense=free&inprop=url&titles=" + URLEncoder.encode(article, "UTF-8")
            val found = JSONObject(Net.get(asked, LIMIT, AGENT)).optJSONObject("query")?.optJSONArray("pages")?.optJSONObject(0)
            val source = found?.optJSONObject("thumbnail")?.optString("source").orEmpty()
            val article = found?.optString("fullurl").orEmpty()
            if (source.isEmpty() || !article.startsWith("https://") || !ours(URL(source))) {
                bare += name
                return null
            }
            val bytes = Net.bytes(source, LIMIT, AGENT)
            dir.mkdirs()
            // The oldest make room for the newest; one wanted again is simply fetched again.
            dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(KEPT * 2).forEach { it.delete() }
            page.writeText(article)
            picture.writeBytes(bytes)
            Found(picture, article)
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            // An answer that isn't what Wikipedia's answers look like.
            bare += name
            null
        }
    }

    /** Forgets what was found to have no picture. For tests. */
    internal fun reset() = bare.clear()

    private fun name(article: String): String =
        MessageDigest.getInstance("SHA-256").digest(article.trim().lowercase().toByteArray()).take(16).joinToString("") { "%02x".format(it) }
}
