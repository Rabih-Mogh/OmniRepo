package app.safeguard.core

/**
 * Short videos that follow one another at a swipe: YouTube's Shorts, Instagram's Reels
 * and their like. One of them, opened from a link someone sent, is a video like any
 * other. What is limited is going on from it to the next and the next, which is the
 * scrolling the feed is built to keep going.
 */
object Feed {
    /** The name the day's count of swipes is kept under, beside the limits' time. */
    const val KEY = "feed"

    // What the apps call the player that shows these videos, as the start of the names
    // they give its parts. YouTube's own name for Shorts is "reel", Instagram's for Reels
    // is "clips". Apps change such names without notice: this is the list to add to.
    private val players = mapOf(
        "com.google.android.youtube" to listOf("reel_"),
        "com.instagram.android" to listOf("clips_viewer", "clips_video"),
    )

    /** The starts of the names [app] gives the parts of its short-video player; null for an app that has none known. */
    fun marks(app: String): List<String>? = players[app]

    /** Whether a window whose parts are named [ids] is [app]'s short-video player. */
    fun playing(app: String, ids: Iterable<String>): Boolean {
        val marks = marks(app) ?: return false
        return ids.any { id -> marks.any { id.substringAfterLast('/').startsWith(it) } }
    }

    // On the web each short video has an address of its own.
    private val pages = listOf(
        Regex("""(?:^|\.)youtube\.com/shorts/([\w-]+)"""),
        Regex("""(?:^|\.)instagram\.com/(?:[\w.]+/)?reels?/([\w-]+)"""),
        Regex("""(?:^|\.)facebook\.com/(?:reel|share/r)/([\w-]+)"""),
        Regex("""(?:^|\.)tiktok\.com/@[\w.-]+/video/(\d+)"""),
    )

    /**
     * The short video a browser is showing, told by its [address]: something that is the
     * same for as long as it is the same video and differs for the next. Null when the
     * address isn't that of a short video.
     */
    fun video(address: String?): String? {
        val plain = address?.trim()?.lowercase()?.substringAfter("://")?.substringBefore('?')?.substringBefore('#') ?: return null
        return pages.firstNotNullOfOrNull { it.find(plain)?.value?.removePrefix(".") }
    }
}

/**
 * Tells one swipe from the next. A swipe reaches the app as a burst of scrolling, so
 * whatever scrolling comes within [gap] milliseconds of the last is the same swipe still.
 */
class Swipes(private val gap: Long = 700) {
    private var last = -1_000_000L

    /** Whether scrolling at [now] starts a new swipe. */
    fun next(now: Long): Boolean {
        val new = now - last > gap
        last = now
        return new
    }
}
