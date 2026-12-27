package app.safeguard

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.safeguard.core.Change
import app.safeguard.core.Hours
import app.safeguard.core.Limit
import app.safeguard.core.Listed
import app.safeguard.core.Seen
import app.safeguard.data.Store
import app.safeguard.guard.Watch
import app.safeguard.ui.BlockActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime

/**
 * The watching service on the JVM, shown made-up windows: what it closes, how it closes
 * it, and the time it counts. What the rules say about a window is tested in the core
 * module; this is the service acting on it.
 */
@RunWith(AndroidJUnit4::class)
class WatchTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var watch: Watch
    private var front: AccessibilityNodeInfo? = null

    private val always = Hours(0, 0, DayOfWeek.values().toSet())

    @Before
    fun start() {
        // A Saturday morning, outside any working hours.
        Store.clock = { LocalDateTime.of(2026, 11, 28, 11, 0) }
        Store.load(app)
        // Chrome is on the phone and opens web links, which is what makes it a browser.
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
        val chrome = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.android.chrome"
                name = "Main"
            }
        }
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).addResolveInfoForIntent(link, chrome)

        watch = Robolectric.buildService(Watch::class.java).create().get()
        watch.window = { front }
        watch.onServiceConnected()
    }

    @Suppress("DEPRECATION")
    private fun show(app: String, vararg texts: Seen) {
        val root = AccessibilityNodeInfo.obtain().apply { packageName = app }
        for (seen in texts) {
            val child = AccessibilityNodeInfo.obtain().apply {
                packageName = app
                text = seen.text
                isEditable = seen.editable
                viewIdResourceName = seen.id
            }
            shadowOf(root).addChild(child)
        }
        front = root
        watch.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = app })
    }

    private fun blocked(): Intent? = shadowOf(app).nextStartedActivity?.takeIf { it.component?.className == BlockActivity::class.java.name }

    private fun stepsBack() = shadowOf(watch).globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_BACK }

    private fun steppedBack() = stepsBack() > 0

    private fun later(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    private fun tiktokOnThePhone() {
        val tiktok = PackageInfo().apply {
            packageName = "com.zhiliaoapp.musically"
            applicationInfo = ApplicationInfo().apply {
                packageName = "com.zhiliaoapp.musically"
                nonLocalizedLabel = "TikTok"
            }
        }
        shadowOf(app.packageManager).installPackage(tiktok)
    }

    @Test
    fun `an app in its closed hours is covered and left by going home`() {
        Store.ask(app, Change.PutLimit(Limit("youtube", "YouTube", apps = setOf("com.google.android.youtube"), hours = always)))
        show("com.google.android.youtube")
        val block = blocked()!!
        assertTrue(block.getBooleanExtra("leave", false))
        assertEquals("YouTube is closed at all hours.", block.getStringExtra("reason"))
        assertFalse(steppedBack())
    }

    @Test
    fun `an app with no rule about it is left alone`() {
        show("com.whatsapp")
        assertNull(blocked())
        assertFalse(steppedBack())
    }

    @Test
    fun `time in a limited app is counted, and closes it when the day's minutes are used`() {
        Store.ask(app, Change.PutLimit(Limit("youtube", "YouTube", apps = setOf("com.google.android.youtube"), minutesPerDay = 1)))
        show("com.google.android.youtube")
        assertNull(blocked())

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(45))
        assertTrue("counted ${Store.usedSeconds("youtube")} s", Store.usedSeconds("youtube") in 40..45)
        assertNull(blocked())

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
        assertEquals("Today's 1 minutes of YouTube are used up. It opens again tomorrow.", blocked()!!.getStringExtra("reason"))
    }

    @Test
    fun `time stops counting when another app comes to the front`() {
        Store.ask(app, Change.PutLimit(Limit("youtube", "YouTube", apps = setOf("com.google.android.youtube"), minutesPerDay = 30)))
        show("com.google.android.youtube")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        show("com.whatsapp")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(5))
        assertEquals(30, Store.usedSeconds("youtube"))
    }

    @Test
    fun `a blocked website is stepped back out of, in the browser`() {
        Store.ask(app, Change.Add(Listed.SITE, "reddit.com"))
        show("com.android.chrome", Seen("old.reddit.com/r/all", "com.android.chrome:id/url_bar", editable = true), Seen("Popular posts"))
        // The reason waits until the step back has landed somewhere open.
        assertNull(blocked())
        assertTrue(steppedBack())
        show("com.android.chrome", Seen("example.com", "com.android.chrome:id/url_bar", editable = true))
        val block = blocked()!!
        assertFalse(block.getBooleanExtra("leave", true))
        assertEquals("reddit.com is on your list of blocked websites.", block.getStringExtra("reason"))
        assertEquals(1, stepsBack())
    }

    @Test
    fun `stepping back goes on while the page behind is closed too, and the reason is shown once`() {
        Store.ask(app, Change.Add(Listed.SITE, "reddit.com"))
        show("com.android.chrome", Seen("old.reddit.com/r/all/top", "com.android.chrome:id/url_bar", editable = true))
        // The page behind it is on the same website.
        show("com.android.chrome", Seen("old.reddit.com/r/all", "com.android.chrome:id/url_bar", editable = true))
        // The first step is given its time before the second is taken.
        assertEquals(1, stepsBack())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700))
        assertEquals(2, stepsBack())
        assertNull(blocked())

        show("com.android.chrome", Seen("example.com", "com.android.chrome:id/url_bar", editable = true))
        assertFalse(blocked()!!.getBooleanExtra("leave", true))
        assertNull(blocked())
    }

    @Test
    fun `a page that stepping back doesn't get out of is covered, and nothing goes round in a circle`() {
        Store.ask(app, Change.Add(Listed.SITE, "reddit.com"))
        show("com.android.chrome", Seen("old.reddit.com/r/all", "com.android.chrome:id/url_bar", editable = true))
        later(10)
        assertEquals(3, stepsBack())
        // Covered like a whole app: leaving the reason goes to the home screen.
        assertTrue(blocked()!!.getBooleanExtra("leave", false))
        assertNull(blocked())

        // The reason is in front now, and stays the only thing that happened.
        show(app.packageName)
        later(60)
        assertEquals(3, stepsBack())
        assertNull(blocked())
    }

    @Test
    fun `a blocked word on a page closes it`() {
        Store.ask(app, Change.Add(Listed.KEYWORD, "casino"))
        show("com.android.chrome", Seen("example.com", "com.android.chrome:id/url_bar", editable = true), Seen("Best online casino bonuses"))
        show("com.android.chrome", Seen("example.com", "com.android.chrome:id/url_bar", editable = true), Seen("News"))
        assertEquals("That page showed “casino”, a word you blocked.", blocked()!!.getStringExtra("reason"))
        assertTrue(steppedBack())
    }

    @Test
    fun `a limit's website counts in the browser as the app does`() {
        Store.ask(app, Change.PutLimit(Limit("youtube", "YouTube", sites = setOf("youtube.com"), minutesPerDay = 30)))
        show("com.android.chrome", Seen("m.youtube.com/watch?v=1", "com.android.chrome:id/url_bar", editable = true))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
        // Scrolled down, the address bar is gone; the page is still the same one.
        show("com.android.chrome", Seen("Comments"))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
        assertEquals(40, Store.usedSeconds("youtube"))
    }

    @Test
    fun `an app store is left alone, even on a blocked app's page`() {
        Store.ask(app, Change.Add(Listed.APP, "TikTok"))
        show("com.android.vending", Seen("TikTok"), Seen("Install"))
        later(10)
        assertNull(blocked())
        assertFalse(steppedBack())
    }

    @Test
    fun `another app showing a blocked app's name is left alone`() {
        Store.ask(app, Change.Add(Listed.APP, "TikTok"))
        show("com.whatsapp", Seen("have you seen this on TikTok?"))
        show("com.android.chrome", Seen("example.com", "com.android.chrome:id/url_bar", editable = true), Seen("TikTok adds a new feature"))
        later(10)
        assertNull(blocked())
        assertFalse(steppedBack())
    }

    @Test
    fun `a blocked app is stopped at Android's install prompt`() {
        Store.ask(app, Change.Add(Listed.APP, "TikTok"))
        show("com.google.android.packageinstaller", Seen("TikTok"), Seen("Do you want to install this app?"))
        assertTrue(steppedBack())
        show("com.sec.android.app.myfiles", Seen("Downloads"))
        assertEquals("TikTok is on your list of blocked apps.", blocked()!!.getStringExtra("reason"))
    }

    @Test
    fun `Android's prompt to remove a blocked app is let through`() {
        Store.ask(app, Change.Add(Listed.APP, "TikTok"))
        show("com.google.android.packageinstaller", Seen("TikTok"), Seen("Do you want to uninstall this app?"))
        later(10)
        assertNull(blocked())
        assertFalse(steppedBack())
    }

    @Test
    fun `a blocked app that lands on the phone is asked to be removed`() {
        Store.ask(app, Change.Add(Listed.APP, "TikTok"))
        tiktokOnThePhone()
        app.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED, Uri.parse("package:com.zhiliaoapp.musically")))
        later(1)
        val asked = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_DELETE, asked.action)
        assertEquals(Uri.parse("package:com.zhiliaoapp.musically"), asked.data)
    }

    @Test
    fun `an app that isn't blocked lands without a word, and so does an update`() {
        Store.ask(app, Change.Add(Listed.APP, "Snapchat"))
        tiktokOnThePhone()
        app.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED, Uri.parse("package:com.zhiliaoapp.musically")))
        later(1)
        Store.ask(app, Change.Add(Listed.APP, "TikTok"))
        app.sendBroadcast(
            Intent(Intent.ACTION_PACKAGE_ADDED, Uri.parse("package:com.zhiliaoapp.musically")).putExtra(Intent.EXTRA_REPLACING, true),
        )
        later(1)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `a blocked app that is on the phone is closed when it is opened`() {
        tiktokOnThePhone()
        Store.ask(app, Change.Add(Listed.APP, "tiktok"))

        show("com.zhiliaoapp.musically")
        val block = blocked()!!
        assertEquals("tiktok is on your list of blocked apps.", block.getStringExtra("reason"))
        assertTrue(block.getBooleanExtra("leave", false))
        assertFalse(steppedBack())
    }

    @Test
    fun `the settings page about the app is open while unlocked and closed once locked`() {
        show("com.android.settings", Seen("App info"), Seen("Safeguard"), Seen("Force stop"))
        assertNull(blocked())

        Store.ask(app, Change.Lock)
        show("com.android.settings", Seen("App info"), Seen("Safeguard"), Seen("Force stop"))
        assertTrue(steppedBack())
        show("com.android.settings", Seen("Apps"), Seen("WhatsApp"))
        assertTrue(blocked()!!.getStringExtra("reason")!!.startsWith("Safeguard is locked"))
    }

    @Test
    fun `locked, the rest of the settings stay open`() {
        Store.ask(app, Change.Lock)
        show("com.android.settings", Seen("Wi-Fi"), Seen("Bluetooth"))
        assertNull(blocked())
    }

    private val youtube = "com.google.android.youtube"
    private val shorts = Seen("", "com.google.android.youtube:id/reel_recycler")

    private fun scroll(app: String) {
        watch.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply { packageName = app })
        // Long enough for the next scrolling to be another swipe.
        later(2)
    }

    @Test
    fun `a short video opens, and scrolling on from it is counted and then closed`() {
        Store.ask(app, Change.Feed(2))
        show(youtube, shorts)
        assertNull(blocked())
        // The first scrolling seen in the player may be it settling on the video that was opened.
        scroll(youtube)
        assertEquals(0, Store.counted("feed"))
        scroll(youtube)
        scroll(youtube)
        assertEquals(2, Store.counted("feed"))
        assertFalse(steppedBack())

        // Past the day's two, a swipe steps back out of the player and says why.
        scroll(youtube)
        assertEquals(1, stepsBack())
        assertEquals(2, Store.counted("feed"))
        val block = blocked()!!
        assertEquals(
            "Today's 2 scrolls through short videos are used up. A video you open from a link still plays; going on from it is closed until tomorrow.",
            block.getStringExtra("reason"),
        )
        assertEquals("Tomorrow", block.getStringExtra("head"))
        assertFalse(block.getBooleanExtra("leave", true))

        // Opened again, the video plays; the next swipe is closed again.
        scroll(youtube)
        assertEquals(1, stepsBack())
        scroll(youtube)
        assertEquals(2, stepsBack())
    }

    @Test
    fun `a burst of scrolling is one swipe, and scrolling elsewhere in the app is none`() {
        Store.ask(app, Change.Feed(10))
        show(youtube, shorts)
        scroll(youtube)
        repeat(4) { watch.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply { packageName = youtube }) }
        later(2)
        assertEquals(1, Store.counted("feed"))

        // The home page of the app, and an app with no short videos.
        show(youtube, Seen("Home", "com.google.android.youtube:id/results"))
        scroll(youtube)
        scroll(youtube)
        show("com.whatsapp")
        scroll("com.whatsapp")
        assertEquals(1, Store.counted("feed"))
    }

    @Test
    fun `with no limit set, scrolling is nobody's business`() {
        show(youtube, shorts)
        repeat(5) { scroll(youtube) }
        assertEquals(0, Store.counted("feed"))
        assertFalse(steppedBack())
    }

    @Test
    fun `in a browser each short video has its own address, and going on to the next is a swipe`() {
        Store.ask(app, Change.Feed(1))
        fun page(address: String) = show("com.android.chrome", Seen(address, "com.android.chrome:id/url_bar", editable = true))
        // The one that was sent.
        page("m.youtube.com/shorts/aaa")
        later(1)
        assertEquals(0, Store.counted("feed"))
        // The same one again is still the same one.
        page("m.youtube.com/shorts/aaa?feature=share")
        later(1)
        assertEquals(0, Store.counted("feed"))
        page("m.youtube.com/shorts/bbb")
        later(1)
        assertEquals(1, Store.counted("feed"))
        assertFalse(steppedBack())
        // Past the day's one, the next is stepped back out of.
        page("m.youtube.com/shorts/ccc")
        assertTrue(steppedBack())
        later(2)
        assertTrue(blocked()!!.getStringExtra("reason")!!.startsWith("Today's 1 scrolls"))
        // An ordinary video is no part of it.
        page("m.youtube.com/watch?v=abc")
        page("m.youtube.com/watch?v=def")
        later(1)
        assertEquals(1, Store.counted("feed"))
    }
}
