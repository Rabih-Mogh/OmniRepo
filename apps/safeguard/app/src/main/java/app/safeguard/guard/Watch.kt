package app.safeguard.guard

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import app.safeguard.R
import app.safeguard.core.Feed
import app.safeguard.core.Front
import app.safeguard.core.Judge
import app.safeguard.core.Page
import app.safeguard.core.Seen
import app.safeguard.core.Swipes
import app.safeguard.core.Verdict
import app.safeguard.core.Why
import app.safeguard.data.Store
import app.safeguard.ui.BlockActivity
import app.safeguard.ui.Words
import app.safeguard.update.AppUpdate
import java.time.LocalDateTime

/**
 * The part that watches. Android tells it when the window in front changes; it asks
 * [Judge] what the rules say about that window and, when they say closed, steps back out
 * of it and puts up [BlockActivity]. While a limited app or website is in front it counts
 * the time against the day's allowance.
 *
 * It is an accessibility service because that is the one way Android lets an app see what
 * is in front and act on it. The text of a window is read only in browsers (for the
 * address and the blocked words), Android's install prompt (for the blocked apps) and the
 * phone's settings (to keep a locked Safeguard from being switched off). Nothing read is
 * kept, and nothing leaves the phone.
 *
 * App stores are left alone. Android gives an app no say in what a store installs, so a
 * blocked app that arrives through one is dealt with as it lands: Android is asked to
 * remove it, and it is closed whenever it is opened.
 */
class Watch : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var apps: Apps

    // The limit whose time is running, and the running time it was last charged up to.
    private var counting: String? = null
    private var since = 0L

    // Looks again while a limit's time runs, to stop it the moment the allowance is used.
    private val tick = Runnable { look() }

    // Looks once more after a burst of changes in a window, so the last of them isn't missed.
    private val again = Runnable { look() }
    private var waiting = false
    private var looked = 0L

    private var closedAt = -10_000L

    // A page being stepped back out of: why it is closed, how many steps back have been
    // taken, and when the last one was.
    private var leaving: Why? = null
    private var steps = 0
    private var steppedAt = 0L

    // Where a browser last showed itself to be, for while its address bar is scrolled away.
    private var lastHost: Pair<String, String>? = null

    // Short videos. Tells one swipe from the next; whether an app's player was in front at
    // the last swipe, and which app's; and the short video a browser last showed.
    private val swipes = Swipes()
    private var playing: String? = null
    private var lastVideo: String? = null

    /** The window in front. Replaced in tests, which have no screen. */
    internal var window: () -> AccessibilityNodeInfo? = { rootInActiveWindow }

    // The screen going dark stops the count; unlocking the phone looks at what is in front again.
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                settle()
                count(null)
            } else {
                look()
            }
        }
    }

    // An app landing on the phone. An update to one that is already here is not an arrival.
    private val added = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            intent.data?.schemeSpecificPart?.let(::arrived)
        }
    }

    public override fun onServiceConnected() {
        Store.open(this)
        apps = Apps(this)
        val events = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }
        // System broadcasts all; nothing another app sends is listened for.
        ContextCompat.registerReceiver(this, screen, events, ContextCompat.RECEIVER_NOT_EXPORTED)
        val arrivals = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(this, added, arrivals, ContextCompat.RECEIVER_NOT_EXPORTED)
        look()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val app = event.packageName?.toString() ?: return
        when {
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED -> scrolled(event, app)
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> look()
            // What a window shows only matters where it is read, and not on every keystroke.
            !apps.read(app) -> Unit
            SystemClock.uptimeMillis() - looked >= GAP -> look()
            !waiting -> later(GAP)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        settle()
        handler.removeCallbacksAndMessages(null)
        for (receiver in listOf(screen, added)) {
            try {
                unregisterReceiver(receiver)
            } catch (_: Exception) {
                // Never connected.
            }
        }
        super.onDestroy()
    }

    private fun look() {
        handler.removeCallbacks(again)
        waiting = false
        looked = SystemClock.uptimeMillis()
        settle()
        Store.tick(this)

        val root = try {
            window()
        } catch (_: Exception) {
            null
        }
        val app = root?.packageName?.toString()
        // Nothing to judge, or one of the app's own screens.
        if (root == null || app == null || app == packageName) return count(null)
        // Another app in front: its short-video player, if it has one, hasn't been seen yet.
        if (app != playing) playing = null

        val browser = apps.browser(app)
        val installer = apps.installer(app)
        // Android's own install prompt is let through while it is asking about this app's update.
        val updating = installer && AppUpdate.state.value == AppUpdate.State.Installing
        val settings = apps.settings(app) && !updating
        val seen = if (browser || installer || settings) Reading.texts(root) else emptyList()
        val host = if (browser) host(app, seen) else null
        // In a browser each short video has its own address, so going on to the next shows as a new one.
        if (browser && onward(Page.address(seen))) return
        val front = Front(app, apps.label(app), browser, installer, settings, seen, host)

        when (val verdict = Judge.look(Store.book.value.rules, front, LocalDateTime.now(), names(), Store::usedSeconds)) {
            Verdict.Free -> {
                count(null)
                left()
            }
            is Verdict.Counting -> {
                count(verdict.limit)
                left()
            }
            is Verdict.Closed -> {
                count(null)
                close(verdict)
            }
        }
    }

    private fun host(app: String, seen: List<Seen>): String? {
        val shown = Page.host(seen)
        if (shown != null) lastHost = app to shown
        return shown ?: lastHost?.takeIf { it.first == app }?.second
    }

    // What the app is called in the phone's language and in the other one, for the settings pages about it.
    private fun names(): List<String> = listOf(getString(R.string.app_name), "Safeguard", "الحارس").distinct()

    /**
     * Closes what is in front. A whole app is covered by the screen that says why, which
     * leaves for the home screen. A page is stepped back out of first, a step at a time
     * until what is in front is allowed, and only then is the reason shown, so that
     * leaving the reason lands somewhere open. A page that a few steps don't get out of
     * is covered like a whole app. Either way it ends: nothing is closed in a circle.
     */
    private fun close(verdict: Verdict.Closed) {
        val now = SystemClock.uptimeMillis()
        if (!verdict.page) {
            leaving = null
            if (now - closedAt < 1_000) return
            closedAt = now
            return cover(verdict.why, leave = true)
        }
        if (leaving != null) {
            // The last step back is still taking effect; look again once it has.
            if (now - steppedAt < STEP) return later(STEP - (now - steppedAt))
        } else {
            steps = 0
        }
        steppedAt = now
        if (steps < STEPS) {
            steps++
            leaving = verdict.why
            performGlobalAction(GLOBAL_ACTION_BACK)
            later(STEP)
        } else {
            leaving = null
            cover(verdict.why, leave = true)
        }
    }

    /** What is in front is allowed. If stepping back just got here, this is the moment to say why. */
    private fun left() {
        val why = leaving ?: return
        leaving = null
        // Long after the last step, it would come out of nowhere.
        if (SystemClock.uptimeMillis() - steppedAt < STALE) cover(why, leave = false)
    }

    /**
     * Something was scrolled in [app]. If that was its short-video player going on to the
     * next video, it is counted, and past the day's limit the player is stepped back out
     * of. The first scrolling seen in a player that wasn't in front before isn't counted:
     * it may be the player settling on the video that was opened, and a video opened from
     * a link is always let through.
     */
    private fun scrolled(event: AccessibilityEvent, app: String) {
        val limit = Store.book.value.rules.feedSwipes ?: return
        if (Feed.marks(app) == null) return
        if (!swipes.next(SystemClock.uptimeMillis())) return
        val root = try {
            window()
        } catch (_: Exception) {
            null
        }
        if (root?.packageName?.toString() != app || !Feed.playing(app, Reading.ids(root))) {
            if (playing == app) playing = null
            return
        }
        if (playing != app) {
            playing = app
            return
        }
        if (!pager(event, root, app)) return
        if (!swiped(limit)) playing = null
    }

    // Whether what scrolled is the player itself, which fills the screen, and not something
    // smaller on it such as the comments. When Android doesn't say what scrolled, it is taken to be.
    private fun pager(event: AccessibilityEvent, root: AccessibilityNodeInfo, app: String): Boolean {
        val source = try {
            event.source
        } catch (_: Exception) {
            null
        } ?: return true
        if (Feed.playing(app, listOfNotNull(source.viewIdResourceName, source.parent?.viewIdResourceName))) return true
        val whole = Rect().also(root::getBoundsInScreen)
        val part = Rect().also(source::getBoundsInScreen)
        return whole.height() > 0 && part.height() >= whole.height() * 0.8
    }

    // A browser on a short video's page: going from one to a different one is a swipe.
    // Returns whether the page was stepped back out of.
    private fun onward(address: String?): Boolean {
        val limit = Store.book.value.rules.feedSwipes
        // An address bar scrolled out of sight says nothing either way.
        if (address == null) return false
        val video = Feed.video(address)
        val before = lastVideo
        lastVideo = video
        if (limit == null || video == null || before == null || video == before) return false
        if (swiped(limit)) return false
        // The page stepped back to is the one before, which was let through.
        lastVideo = null
        return true
    }

    /**
     * One more short video scrolled on to. Within the day's [limit] it is counted and let
     * through; past it, what is in front is stepped back out of and the reason shown once
     * that has taken effect. Returns whether it was let through.
     */
    private fun swiped(limit: Int): Boolean {
        if (Store.counted(Feed.KEY) < limit) {
            Store.count(this, Feed.KEY)
            return true
        }
        steps = 1
        steppedAt = SystemClock.uptimeMillis()
        leaving = Why.Feed(limit)
        performGlobalAction(GLOBAL_ACTION_BACK)
        later(STEP)
        return false
    }

    private fun cover(why: Why, leave: Boolean) =
        startActivity(BlockActivity.intent(this, Words.why(this, why), leave, Words.opens(this, why), Words.opensNote(this, why)))

    private fun later(millis: Long) {
        waiting = true
        handler.removeCallbacks(again)
        handler.postDelayed(again, millis)
    }

    /**
     * An app has just landed on the phone. If it is on the list of blocked apps, Android is
     * asked to remove it; the answer is the user's to give, and until it is yes the app is
     * closed whenever it is opened.
     */
    internal fun arrived(app: String) {
        if (app == packageName) return
        apps.forget(app)
        val name = Judge.named(Store.book.value.rules, app, apps.label(app)) ?: return
        Toast.makeText(this, getString(R.string.removing, name), Toast.LENGTH_LONG).show()
        try {
            startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            // No prompt to show; the app stays closed all the same.
        }
    }

    /** Charges the time since the last look to the limit that was running. */
    private fun settle() {
        val now = SystemClock.elapsedRealtime()
        counting?.let { Store.spend(this, it, now - since) }
        since = now
    }

    private fun count(limit: String?) {
        counting = limit
        since = SystemClock.elapsedRealtime()
        handler.removeCallbacks(tick)
        if (limit != null) handler.postDelayed(tick, TICK)
    }

    companion object {
        private const val GAP = 300L
        private const val TICK = 10_000L

        // How many steps back are tried on a page, how long each is given to take effect,
        // and how long after the last one the reason is still worth showing.
        private const val STEPS = 3
        private const val STEP = 600L
        private const val STALE = 5_000L

        /** Whether the phone has the service switched on. */
        fun on(context: Context): Boolean {
            val me = ComponentName(context, Watch::class.java)
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
