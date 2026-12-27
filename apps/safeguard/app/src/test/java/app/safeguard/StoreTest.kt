package app.safeguard

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.safeguard.core.Change
import app.safeguard.core.Hours
import app.safeguard.core.Limit
import app.safeguard.core.Listed
import app.safeguard.core.Pending
import app.safeguard.core.Presets
import app.safeguard.core.Rules
import app.safeguard.core.Stamp
import app.safeguard.data.Codec
import app.safeguard.data.Store
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowSystemClock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime

/** What the app keeps on the phone: the rules, the changes that are waiting, and the day's use. */
@RunWith(AndroidJUnit4::class)
class StoreTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before
    fun fresh() {
        // A Saturday morning, outside any working hours.
        Store.clock = { LocalDateTime.of(2026, 11, 28, 11, 0) }
        Store.load(app)
    }

    @After
    fun after() {
        Store.clock = LocalDateTime::now
    }

    @Test
    fun `a first run starts unlocked with the three limits`() {
        val rules = Store.book.value.rules
        assertEquals(listOf("YouTube", "Facebook", "Instagram"), rules.limits.map { it.name })
        assertEquals(Presets.limits, rules.limits)
        assertFalse(rules.locked)
        assertEquals(24, rules.waitHours)
        // And with the usual working hours, in which nothing is loosened.
        assertEquals(Presets.working, rules.work)
    }

    @Test
    fun `a first run gives an hour to set its limits, after which loosening them waits`() {
        val youtube = Presets.limits.first()
        assertFalse(Store.ask(app, Change.PutLimit(youtube.copy(minutesPerDay = 45))))
        assertEquals(45, Store.book.value.rules.limits.first().minutesPerDay)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(61))
        Store.tick(app)
        assertTrue(Store.ask(app, Change.PutLimit(youtube.copy(minutesPerDay = 90))))
        assertEquals(45, Store.book.value.rules.limits.first().minutesPerDay)
    }

    @Test
    fun `in working hours a loosening is turned away, and one whose wait runs out is held until they end`() {
        Store.ask(app, Change.Add(Listed.SITE, "reddit.com"))
        ShadowSystemClock.advanceBy(Duration.ofMinutes(6))
        // Monday at ten.
        Store.clock = { LocalDateTime.of(2026, 11, 23, 10, 0) }
        assertTrue(Store.held(app, Change.Drop(Listed.SITE, "reddit.com")))
        assertEquals(LocalDateTime.of(2026, 11, 23, 17, 0), Store.workEnds())
        assertFalse(Store.ask(app, Change.Drop(Listed.SITE, "reddit.com")))
        assertTrue(Store.book.value.pending.isEmpty())

        // That evening it is taken up; a day on, at ten on Tuesday, its wait is over but it is held.
        Store.clock = { LocalDateTime.of(2026, 11, 23, 20, 0) }
        assertNull(Store.workEnds())
        assertTrue(Store.ask(app, Change.Drop(Listed.SITE, "reddit.com")))
        ShadowSystemClock.advanceBy(Duration.ofHours(24))
        Store.clock = { LocalDateTime.of(2026, 11, 24, 10, 0) }
        Store.tick(app)
        assertEquals(setOf("reddit.com"), Store.book.value.rules.sites)
        Store.clock = { LocalDateTime.of(2026, 11, 24, 17, 0) }
        Store.tick(app)
        assertTrue(Store.book.value.rules.sites.isEmpty())
    }

    @Test
    fun `scrolling on through short videos is counted for the day`() {
        assertEquals(0, Store.counted("feed"))
        repeat(3) { Store.count(app, "feed") }
        Store.load(app)
        assertEquals(3, Store.counted("feed"))
    }

    @Test
    fun `rules and a waiting change are still there when the app starts again`() {
        Store.ask(app, Change.Add(Listed.SITE, "reddit.com"))
        ShadowSystemClock.advanceBy(Duration.ofMinutes(6))
        Store.ask(app, Change.Lock)
        assertTrue(Store.ask(app, Change.Drop(Listed.SITE, "reddit.com")))
        val before = Store.book.value
        assertTrue(before.rules.locked)
        assertEquals(setOf("reddit.com"), before.rules.sites)
        assertEquals(Change.Drop(Listed.SITE, "reddit.com"), before.pending.single().change)

        Store.load(app)
        assertEquals(before, Store.book.value)
    }

    @Test
    fun `unlocked, an entry still waits to come off, unless it was only just added`() {
        assertFalse(Store.ask(app, Change.Add(Listed.APP, "TikTok")))
        assertFalse(Store.ask(app, Change.Add(Listed.KEYWORD, "the")))
        // What was only just added is remembered as such across a restart of the app.
        Store.load(app)
        // Beside the six that make the three starting limits free to set for their first hour.
        assertEquals(8, Store.book.value.fresh.size)
        assertFalse(Store.ask(app, Change.Drop(Listed.KEYWORD, "the")))
        assertTrue(Store.book.value.rules.keywords.isEmpty())

        ShadowSystemClock.advanceBy(Duration.ofMinutes(6))
        Store.tick(app)
        assertEquals(6, Store.book.value.fresh.size)
        assertTrue(Store.ask(app, Change.Drop(Listed.APP, "TikTok")))
        assertEquals(setOf("TikTok"), Store.book.value.rules.apps)

        ShadowSystemClock.advanceBy(Duration.ofHours(23))
        Store.tick(app)
        assertEquals(setOf("TikTok"), Store.book.value.rules.apps)
        ShadowSystemClock.advanceBy(Duration.ofHours(1))
        Store.tick(app)
        assertTrue(Store.book.value.rules.apps.isEmpty())
        Store.load(app)
        assertTrue(Store.book.value.rules.apps.isEmpty())
        assertTrue(Store.book.value.pending.isEmpty())
    }

    @Test
    fun `an entry blocked for good is still so when the app starts again, and what an older version kept still reads`() {
        Store.ask(app, Change.Add(Listed.KEYWORD, "casino"))
        assertTrue(Store.ask(app, Change.Forever(Listed.KEYWORD, "casino")))
        ShadowSystemClock.advanceBy(Duration.ofHours(71))
        Store.tick(app)
        assertFalse(Store.book.value.rules.bound)
        ShadowSystemClock.advanceBy(Duration.ofHours(1))
        Store.tick(app)
        Store.load(app)
        val rules = Store.book.value.rules
        assertEquals(setOf("casino"), rules.forever(Listed.KEYWORD))
        assertTrue(rules.locked)
        assertFalse(Store.ask(app, Change.Drop(Listed.KEYWORD, "casino")))
        assertFalse(Store.ask(app, Change.Unlock))
        assertEquals(setOf("casino"), Store.book.value.rules.keywords)

        val old = JSONObject(Codec.write(Rules(sites = setOf("reddit.com"))).toString()).apply { remove("forever") }
        assertEquals(Rules(sites = setOf("reddit.com")), Codec.rules(old))
        // Rules from before there were working hours get the usual ones; rules that say there are none keep none.
        old.remove("work")
        assertEquals(Presets.working, Codec.rules(old).work)
    }

    @Test
    fun `a waiting change can be withdrawn`() {
        Store.ask(app, Change.Lock)
        Store.ask(app, Change.Unlock)
        Store.cancel(app, Change.Unlock)
        Store.load(app)
        assertTrue(Store.book.value.pending.isEmpty())
        assertTrue(Store.book.value.rules.locked)
    }

    @Test
    fun `the day's use is kept, by limit`() {
        Store.spend(app, "youtube", 90_000)
        Store.spend(app, "youtube", 45_000)
        Store.spend(app, "facebook", 10_000)
        Store.load(app)
        assertEquals(135, Store.usedSeconds("youtube"))
        assertEquals(10, Store.usedSeconds("facebook"))
        assertEquals(0, Store.usedSeconds("instagram"))
    }

    @Test
    fun `every kind of rule and change survives being written down`() {
        val rules = Rules(
            limits = Presets.limits + Limit("games", "ألعاب", apps = setOf("com.example.game")) +
                Limit("night", "Night", sites = setOf("example.com"), minutesPerDay = 0, hours = Hours(22 * 60, 6 * 60, setOf(DayOfWeek.SUNDAY))),
            sites = setOf("reddit.com", "x.com"),
            keywords = setOf("casino", "قمار"),
            apps = setOf("TikTok"),
            waitHours = 72,
            locked = true,
            safeSearch = true,
            feedSwipes = 10,
            work = Hours(8 * 60, 18 * 60, setOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY)),
            forever = mapOf(Listed.APP to setOf("TikTok"), Listed.KEYWORD to setOf("قمار")),
        )
        assertEquals(rules, Codec.rules(JSONObject(Codec.write(rules).toString())))

        val seen = Stamp(wall = 1_800_000_000_000, elapsed = 123_456, boot = 9)
        val changes = listOf(
            Change.Add(Listed.APP, "TikTok"),
            Change.Drop(Listed.KEYWORD, "casino"),
            Change.Forever(Listed.SITE, "reddit.com"),
            Change.PutLimit(rules.limits.last()),
            Change.DropLimit("games"),
            Change.Wait(1),
            Change.Safe(false),
            Change.Feed(30),
            Change.Feed(null),
            Change.Work(Presets.working),
            Change.Work(null),
            Change.Lock,
            Change.Unlock,
        )
        val pending = changes.mapIndexed { i, change -> Pending(change, left = i * 1_000L, seen = seen) }
        assertEquals(pending, Codec.pending(JSONArray(Codec.write(pending).toString())))
    }
}
