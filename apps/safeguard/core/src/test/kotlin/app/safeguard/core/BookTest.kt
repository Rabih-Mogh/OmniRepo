package app.safeguard.core

import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BookTest {
    private val hour = 3_600_000L
    private val start = Stamp(wall = 1_000_000_000_000, elapsed = 50_000, boot = 7)

    private fun later(hours: Double, from: Stamp = start) =
        from.copy(wall = from.wall + (hours * hour).toLong(), elapsed = from.elapsed + (hours * hour).toLong())

    private val youtube = Presets.limits.first()
    private val locked = Book(Rules(limits = Presets.limits, sites = setOf("reddit.com"), locked = true))

    @Test
    fun `unlocked, a change is immediate unless it takes an entry off a list or shortens the wait`() {
        val book = Book(Rules(limits = Presets.limits, sites = setOf("reddit.com")))
            .ask(Change.Add(Listed.KEYWORD, "casino"), start)
            .ask(Change.PutLimit(youtube.copy(minutesPerDay = 90)), start)
            .ask(Change.DropLimit("facebook"), start)
            .ask(Change.Wait(48), start)
        assertTrue(book.pending.isEmpty())
        assertEquals(setOf("casino"), book.rules.keywords)
        assertEquals(90, book.rules.limits.first().minutesPerDay)
        assertEquals(2, book.rules.limits.size)
        assertEquals(48, book.rules.waitHours)

        val asked = book.ask(Change.Drop(Listed.SITE, "reddit.com"), start).ask(Change.Wait(1), start)
        assertEquals(setOf("reddit.com"), asked.rules.sites)
        assertEquals(48, asked.rules.waitHours)
        assertEquals(listOf(48 * hour, 48 * hour), asked.pending.map { it.left })
    }

    @Test
    fun `unlocked too, an entry comes off a list only after the waiting period`() {
        val asked = Book(Rules(apps = setOf("TikTok"), keywords = setOf("casino")))
            .ask(Change.Drop(Listed.APP, "TikTok"), start)
            .ask(Change.Drop(Listed.KEYWORD, "casino"), later(1.0))
        assertEquals(setOf("TikTok"), asked.at(later(23.9)).rules.apps)
        val day = asked.at(later(24.0))
        assertTrue(day.rules.apps.isEmpty())
        assertEquals(setOf("casino"), day.rules.keywords)
        assertTrue(day.at(later(25.0)).rules.keywords.isEmpty())
    }

    @Test
    fun `an entry added a moment ago comes off at once, and only for that moment`() {
        val added = locked.ask(Change.Add(Listed.KEYWORD, "the"), start)
        val minute = later(1.0 / 60)
        val taken = added.at(minute).ask(Change.Drop(Listed.KEYWORD, "the"), minute)
        assertTrue(taken.rules.keywords.isEmpty())
        assertTrue(taken.pending.isEmpty())
        assertTrue(taken.fresh.isEmpty())

        val tenMinutes = later(10.0 / 60)
        val late = added.at(tenMinutes).ask(Change.Drop(Listed.KEYWORD, "the"), tenMinutes)
        assertEquals(setOf("the"), late.rules.keywords)
        assertEquals(24 * hour, late.pending.single().left)
    }

    @Test
    fun `adding an entry again doesn't make an old one new`() {
        val again = Book(Rules(sites = setOf("reddit.com"))).ask(Change.Add(Listed.SITE, "reddit.com"), start)
        assertTrue(again.fresh.isEmpty())
        assertEquals(1, again.ask(Change.Drop(Listed.SITE, "reddit.com"), start).pending.size)
    }

    @Test
    fun `setting the clock back doesn't make an entry new again`() {
        val added = Book().ask(Change.Add(Listed.APP, "TikTok"), start).at(later(1.0))
        assertTrue(added.fresh.isEmpty())
        val back = Stamp(wall = start.wall, elapsed = 60_000, boot = start.boot + 1)
        assertEquals(1, added.at(back).ask(Change.Drop(Listed.APP, "TikTok"), back).pending.size)
    }

    @Test
    fun `adding an entry back keeps it, and an entry that isn't listed has nothing to wait for`() {
        val asked = Book(Rules(sites = setOf("reddit.com"))).ask(Change.Drop(Listed.SITE, "reddit.com"), start)
        val kept = asked.ask(Change.Add(Listed.SITE, "reddit.com"), later(2.0))
        assertTrue(kept.pending.isEmpty())
        assertEquals(setOf("reddit.com"), kept.at(later(30.0)).rules.sites)
        assertTrue(kept.ask(Change.Drop(Listed.SITE, "x.com"), start).pending.isEmpty())
    }

    @Test
    fun `lengthening the wait withdraws a shortening that was waiting`() {
        val asked = Book().ask(Change.Wait(1), start)
        assertEquals(24, asked.rules.waitHours)
        val longer = asked.ask(Change.Wait(72), later(1.0))
        assertTrue(longer.pending.isEmpty())
        assertEquals(72, longer.at(later(100.0)).rules.waitHours)
    }

    @Test
    fun `locked, a change that tightens is immediate`() {
        val stricter = youtube.copy(minutesPerDay = 10, apps = youtube.apps + "app.revanced.android.youtube")
        val book = locked
            .ask(Change.Add(Listed.SITE, "x.com"), start)
            .ask(Change.Add(Listed.APP, "TikTok"), start)
            .ask(Change.PutLimit(stricter), start)
            .ask(Change.PutLimit(Limit("new", "Games", apps = setOf("com.example.game"), minutesPerDay = 15)), start)
            .ask(Change.Wait(48), start)
        assertTrue(book.pending.isEmpty())
        assertEquals(setOf("reddit.com", "x.com"), book.rules.sites)
        assertEquals(setOf("TikTok"), book.rules.apps)
        assertEquals(stricter, book.rules.limits.first())
        assertEquals(4, book.rules.limits.size)
        assertEquals(48, book.rules.waitHours)
    }

    @Test
    fun `locked, a change that loosens waits out the waiting period`() {
        val asked = locked.ask(Change.Drop(Listed.SITE, "reddit.com"), start)
        assertEquals(locked.rules, asked.rules)
        assertEquals(24 * hour, asked.pending.single().left)

        val almost = asked.at(later(23.9))
        assertEquals(setOf("reddit.com"), almost.rules.sites)
        val done = almost.at(later(24.0))
        assertTrue(done.rules.sites.isEmpty())
        assertTrue(done.pending.isEmpty())
    }

    @Test
    fun `what counts as loosening a limit`() {
        val rules = locked.rules
        assertTrue(Change.PutLimit(youtube.copy(minutesPerDay = 45)).loosens(rules))
        assertTrue(Change.PutLimit(youtube.copy(minutesPerDay = null)).loosens(rules))
        assertTrue(Change.PutLimit(youtube.copy(hours = null)).loosens(rules))
        assertTrue(Change.PutLimit(youtube.copy(hours = youtube.hours!!.copy(to = 16 * 60))).loosens(rules))
        assertTrue(Change.PutLimit(youtube.copy(sites = emptySet())).loosens(rules))
        assertTrue(Change.DropLimit("youtube").loosens(rules))
        assertTrue(Change.Wait(1).loosens(rules))
        assertTrue(Change.Unlock.loosens(rules))
        assertFalse(Change.PutLimit(youtube.copy(name = "Videos", minutesPerDay = 0)).loosens(rules))
        assertFalse(Change.PutLimit(youtube.copy(hours = youtube.hours!!.copy(days = DayOfWeek.values().toSet()))).loosens(rules))
        assertFalse(Change.Wait(24).loosens(rules))
    }

    @Test
    fun `setting the clock forward doesn't shorten a wait`() {
        val asked = locked.ask(Change.Unlock, start)
        // A minute of running time later, the clock claims two days have passed.
        val cheated = Stamp(wall = start.wall + 48 * hour, elapsed = start.elapsed + 60_000, boot = start.boot)
        val book = asked.at(cheated)
        assertTrue(book.rules.locked)
        assertEquals(24 * hour - 60_000, book.pending.single().left)
        // The rest still has to be waited out from there.
        assertTrue(book.at(later(23.0, cheated)).rules.locked)
        assertFalse(book.at(later(24.0, cheated)).rules.locked)
    }

    @Test
    fun `a wait carries on across a restart by the clock`() {
        val asked = locked.ask(Change.Unlock, start).at(later(10.0))
        // The phone was off for six hours and has been on for two minutes.
        val restarted = Stamp(wall = start.wall + 16 * hour, elapsed = 120_000, boot = start.boot + 1)
        assertEquals(8 * hour, asked.at(restarted).pending.single().left)
        // A clock set back never adds to a wait.
        val back = restarted.copy(wall = start.wall)
        assertEquals(14 * hour, asked.at(back).pending.single().left)
    }

    @Test
    fun `once unlocked, what waited only for the lock goes through, and an entry leaving a list waits on`() {
        val asked = locked
            .ask(Change.Unlock, start)
            .ask(Change.Drop(Listed.SITE, "reddit.com"), later(12.0))
            .ask(Change.DropLimit("youtube"), later(12.0))
        assertEquals(3, asked.pending.size)
        val unlocked = asked.at(later(24.0)).at(later(24.0))
        assertFalse(unlocked.rules.locked)
        assertEquals(2, unlocked.rules.limits.size)
        assertEquals(setOf("reddit.com"), unlocked.rules.sites)
        assertEquals(12 * hour, unlocked.pending.single().left)
        val done = unlocked.at(later(36.0))
        assertTrue(done.rules.sites.isEmpty())
        assertTrue(done.pending.isEmpty())
    }

    @Test
    fun `asking twice doesn't start the wait again, and a request can be withdrawn`() {
        val asked = locked.ask(Change.Unlock, start).at(later(5.0)).ask(Change.Unlock, later(5.0))
        assertEquals(19 * hour, asked.pending.single().left)
        val withdrawn = asked.cancel(Change.Unlock)
        assertTrue(withdrawn.pending.isEmpty())
        assertTrue(withdrawn.at(later(30.0)).rules.locked)
    }

    @Test
    fun `tightening a limit withdraws a looser version that was waiting`() {
        val asked = locked.ask(Change.PutLimit(youtube.copy(minutesPerDay = 60)), start)
        assertEquals(1, asked.pending.size)
        val tightened = asked.ask(Change.PutLimit(youtube.copy(minutesPerDay = 20)), later(1.0))
        assertTrue(tightened.pending.isEmpty())
        assertEquals(20, tightened.at(later(30.0)).rules.limits.first().minutesPerDay)
    }

    @Test
    fun `a second loosening of the same limit takes the place of the first`() {
        val asked = locked
            .ask(Change.PutLimit(youtube.copy(minutesPerDay = 60)), start)
            .ask(Change.PutLimit(youtube.copy(minutesPerDay = 90)), later(2.0))
        assertEquals(Change.PutLimit(youtube.copy(minutesPerDay = 90)), asked.pending.single().change)
        assertEquals(24 * hour, asked.pending.single().left)
    }

    @Test
    fun `blocking an entry for good warms up for 72 hours, locked or not, and can be withdrawn until then`() {
        val forever = Change.Forever(Listed.KEYWORD, "casino")
        val asked = Book(Rules(keywords = setOf("casino"), waitHours = 1)).ask(forever, start)
        assertEquals(72 * hour, asked.pending.single().left)
        assertFalse(asked.rules.bound)
        // Until the 72 hours are up nothing has changed.
        val almost = asked.at(later(71.9))
        assertFalse(almost.rules.bound)
        assertFalse(almost.rules.locked)
        assertTrue(almost.cancel(forever).at(later(100.0)).rules.forever.isEmpty())

        val done = asked.at(later(72.0))
        assertEquals(setOf("casino"), done.rules.forever(Listed.KEYWORD))
        assertTrue(done.pending.isEmpty())
        // Asking twice doesn't start the 72 hours again.
        assertEquals(62 * hour, asked.at(later(10.0)).ask(forever, later(10.0)).pending.single().left)
    }

    @Test
    fun `an entry blocked for good never comes off, and the rules lock with it and stay locked`() {
        val bound = Book(Rules(apps = setOf("TikTok"), keywords = setOf("casino")))
            .ask(Change.Forever(Listed.APP, "TikTok"), start)
            .at(later(72.0))
        assertTrue(bound.rules.locked)
        assertTrue(bound.rules.bound)

        val tried = bound.ask(Change.Drop(Listed.APP, "TikTok"), later(73.0)).ask(Change.Unlock, later(73.0))
        assertTrue(tried.pending.isEmpty())
        val muchLater = tried.at(later(10_000.0))
        assertEquals(setOf("TikTok"), muchLater.rules.apps)
        assertTrue(muchLater.rules.locked)
        // What isn't blocked for good still comes off, after the usual wait.
        val other = bound.ask(Change.Drop(Listed.KEYWORD, "casino"), later(73.0))
        assertTrue(other.at(later(73.0 + 24)).rules.keywords.isEmpty())
        // Adding it again changes nothing, and asking again is nothing to wait for.
        assertEquals(bound, bound.ask(Change.Forever(Listed.APP, "TikTok"), later(80.0)))
    }

    @Test
    fun `while an entry warms up it can't be taken off, and a removal already waiting is withdrawn`() {
        val leaving = Book(Rules(sites = setOf("reddit.com"))).ask(Change.Drop(Listed.SITE, "reddit.com"), start)
        val asked = leaving.ask(Change.Forever(Listed.SITE, "reddit.com"), later(1.0))
        assertEquals(Change.Forever(Listed.SITE, "reddit.com"), asked.pending.single().change)
        assertEquals(asked, asked.ask(Change.Drop(Listed.SITE, "reddit.com"), later(2.0)))
        assertEquals(setOf("reddit.com"), asked.at(later(200.0)).rules.forever(Listed.SITE))
        // Just added, it would otherwise come off at once.
        val fresh = Book().ask(Change.Add(Listed.KEYWORD, "the"), start).ask(Change.Forever(Listed.KEYWORD, "the"), start)
        assertEquals(setOf("the"), fresh.ask(Change.Drop(Listed.KEYWORD, "the"), start).rules.keywords)
        // Withdrawn, it comes off as before.
        assertTrue(fresh.cancel(Change.Forever(Listed.KEYWORD, "the")).ask(Change.Drop(Listed.KEYWORD, "the"), start).rules.keywords.isEmpty())
    }

    @Test
    fun `an unlock that was waiting is dropped once something is blocked for good, and an entry that isn't listed has nothing to keep`() {
        val asked = locked.copy(rules = locked.rules.copy(waitHours = 168))
            .ask(Change.Unlock, start)
            .ask(Change.Forever(Listed.SITE, "reddit.com"), start)
        val done = asked.at(later(200.0))
        assertTrue(done.rules.locked)
        assertTrue(done.pending.isEmpty())
        assertTrue(done.rules.bound)

        assertEquals(locked, locked.ask(Change.Forever(Listed.SITE, "example.com"), start))
        // Setting the clock forward gains nothing while the phone stays on.
        val forward = start.copy(wall = start.wall + 100 * hour)
        assertFalse(locked.ask(Change.Forever(Listed.SITE, "reddit.com"), start).at(forward).rules.bound)
    }

    @Test
    fun `safe search goes on at once, and off only after the waiting period, locked or not`() {
        val on = Book().ask(Change.Safe(true), start)
        assertTrue(on.rules.safeSearch)
        assertTrue(on.pending.isEmpty())

        val asked = on.ask(Change.Safe(false), start)
        assertTrue(asked.rules.safeSearch)
        assertEquals(24 * hour, asked.pending.single().left)
        assertTrue(asked.at(later(23.9)).rules.safeSearch)
        assertFalse(asked.at(later(24.0)).rules.safeSearch)
        // Switching it on again withdraws the switching off.
        val kept = asked.ask(Change.Safe(true), later(1.0))
        assertTrue(kept.pending.isEmpty())
        assertTrue(kept.at(later(100.0)).rules.safeSearch)
        // Off already, there is nothing to wait for.
        assertTrue(Book().ask(Change.Safe(false), start).pending.isEmpty())
    }
}
