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
    fun `unlocked too, whatever tightens is immediate and whatever loosens waits`() {
        val book = Book(Rules(limits = Presets.limits, sites = setOf("reddit.com")))
            .ask(Change.Add(Listed.KEYWORD, "casino"), start)
            .ask(Change.PutLimit(youtube.copy(minutesPerDay = 10)), start)
            .ask(Change.Wait(48), start)
        assertTrue(book.pending.isEmpty())
        assertEquals(setOf("casino"), book.rules.keywords)
        assertEquals(10, book.rules.limits.first().minutesPerDay)
        assertEquals(48, book.rules.waitHours)

        // Long enough after for none of it to be a slip put right.
        val asked = book.at(later(1.0))
            .ask(Change.Drop(Listed.SITE, "reddit.com"), later(1.0))
            .ask(Change.PutLimit(youtube.copy(minutesPerDay = 90)), later(1.0))
            .ask(Change.DropLimit("facebook"), later(1.0))
            .ask(Change.Wait(1), later(1.0))
        assertEquals(book.rules, asked.rules)
        assertEquals(listOf(48 * hour, 48 * hour, 48 * hour, 48 * hour), asked.pending.map { it.left })
        val done = asked.at(later(49.0))
        assertEquals(90, done.rules.limits.first().minutesPerDay)
        assertEquals(2, done.rules.limits.size)
        // Unlocked, there is nothing to unlock.
        assertTrue(book.ask(Change.Unlock, start).pending.isEmpty())
    }

    @Test
    fun `a limit made stricter a moment ago goes back at once, and no looser than it was`() {
        val book = Book(Rules(limits = Presets.limits))
        val slip = book.ask(Change.PutLimit(youtube.copy(minutesPerDay = 3)), start)
        val minute = later(1.0 / 60)
        // Back to the 30 it was, or anything in between, at once.
        assertEquals(30, slip.at(minute).ask(Change.PutLimit(youtube), minute).rules.limits.first().minutesPerDay)
        assertEquals(20, slip.at(minute).ask(Change.PutLimit(youtube.copy(minutesPerDay = 20)), minute).rules.limits.first().minutesPerDay)
        // Looser than it was waits like any loosening.
        val more = slip.at(minute).ask(Change.PutLimit(youtube.copy(minutesPerDay = 60)), minute)
        assertEquals(3, more.rules.limits.first().minutesPerDay)
        assertEquals(1, more.pending.size)
        // And the moment passes.
        val late = later(10.0 / 60)
        assertEquals(1, slip.at(late).ask(Change.PutLimit(youtube), late).pending.size)
    }

    @Test
    fun `a limit made a moment ago can be changed and removed freely, and so can the ones a first run starts with, for an hour`() {
        val games = Limit("games", "Games", apps = setOf("com.example.game"), minutesPerDay = 15)
        val made = Book().ask(Change.PutLimit(games), start)
        val minute = later(1.0 / 60)
        assertEquals(60, made.at(minute).ask(Change.PutLimit(games.copy(minutesPerDay = 60)), minute).rules.limits.single().minutesPerDay)
        assertTrue(made.at(minute).ask(Change.DropLimit("games"), minute).rules.limits.isEmpty())
        assertEquals(1, made.at(later(1.0)).ask(Change.DropLimit("games"), later(1.0)).pending.size)

        val first = Book.starting(Rules(limits = Presets.limits), start)
        val half = later(0.5)
        val set = first.at(half).ask(Change.PutLimit(youtube.copy(minutesPerDay = 45, hours = null)), half).ask(Change.DropLimit("facebook"), half)
        assertTrue(set.pending.isEmpty())
        assertEquals(45, set.rules.limits.first().minutesPerDay)
        assertEquals(2, set.rules.limits.size)
        // After the hour they are limits like any other.
        val after = later(1.5)
        assertEquals(1, first.at(after).ask(Change.PutLimit(youtube.copy(minutesPerDay = 45)), after).pending.size)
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
    fun `unlocking loosens nothing else, and what was waiting waits on`() {
        val asked = locked
            .ask(Change.Unlock, start)
            .ask(Change.Drop(Listed.SITE, "reddit.com"), later(12.0))
            .ask(Change.DropLimit("youtube"), later(12.0))
        assertEquals(3, asked.pending.size)
        val unlocked = asked.at(later(24.0)).at(later(24.0))
        assertFalse(unlocked.rules.locked)
        assertEquals(3, unlocked.rules.limits.size)
        assertEquals(setOf("reddit.com"), unlocked.rules.sites)
        assertEquals(listOf(12 * hour, 12 * hour), unlocked.pending.map { it.left })
        val done = unlocked.at(later(36.0))
        assertTrue(done.rules.sites.isEmpty())
        assertEquals(2, done.rules.limits.size)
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

    @Test
    fun `the scroll limit tightens at once and loosens only after the wait, but for a slip`() {
        val on = Book().ask(Change.Feed(10), start)
        assertEquals(10, on.rules.feedSwipes)
        assertTrue(on.pending.isEmpty())
        // A moment later it can go back to off, which is what it was.
        assertEquals(null, on.at(later(0.01)).ask(Change.Feed(null), later(0.01)).rules.feedSwipes)

        val settled = on.at(later(1.0))
        assertEquals(0, settled.ask(Change.Feed(0), later(1.0)).rules.feedSwipes)
        val more = settled.ask(Change.Feed(30), later(1.0))
        assertEquals(10, more.rules.feedSwipes)
        assertEquals(24 * hour, more.pending.single().left)
        val off = more.ask(Change.Feed(null), later(2.0))
        assertEquals(Change.Feed(null), off.pending.single().change)
        assertEquals(null, off.at(later(26.0)).rules.feedSwipes)
        // Tightening withdraws a loosening that was waiting.
        assertTrue(more.ask(Change.Feed(5), later(2.0)).pending.isEmpty())
    }

    // Monday 23 November 2026 at ten in the morning is inside nine to five, Monday to Friday; eight that evening is not.
    private val atWork = java.time.LocalDateTime.of(2026, 11, 23, 10, 0)
    private val evening = java.time.LocalDateTime.of(2026, 11, 23, 20, 0)
    private val working = Book(Rules(limits = Presets.limits, sites = setOf("reddit.com"), feedSwipes = 10, safeSearch = true, locked = true, work = Presets.working))

    @Test
    fun `during the working hours nothing that loosens is taken up, and whatever tightens still is`() {
        val loosenings = listOf(
            Change.Drop(Listed.SITE, "reddit.com"), Change.PutLimit(youtube.copy(minutesPerDay = 90)), Change.DropLimit("youtube"),
            Change.Feed(null), Change.Safe(false), Change.Wait(1), Change.Unlock, Change.Work(null),
        )
        for (change in loosenings) {
            assertTrue(working.held(change, atWork), "$change is turned away")
            assertEquals(working, working.ask(change, start, atWork))
            assertFalse(working.held(change, evening))
            assertEquals(1, working.ask(change, start, evening).pending.size, "$change is taken up in the evening")
        }
        val tightened = working
            .ask(Change.Add(Listed.KEYWORD, "casino"), start, atWork)
            .ask(Change.PutLimit(youtube.copy(minutesPerDay = 5)), start, atWork)
            .ask(Change.Feed(0), start, atWork)
            .ask(Change.Forever(Listed.SITE, "reddit.com"), start, atWork)
        assertEquals(setOf("casino"), tightened.rules.keywords)
        assertEquals(5, tightened.rules.limits.first().minutesPerDay)
        assertEquals(0, tightened.rules.feedSwipes)
        assertEquals(Change.Forever(Listed.SITE, "reddit.com"), tightened.pending.single().change)
        // A slip is still put right, whatever the hour.
        assertFalse(tightened.held(Change.PutLimit(youtube), atWork))
        assertEquals(30, tightened.ask(Change.PutLimit(youtube), start, atWork).rules.limits.first().minutesPerDay)
    }

    @Test
    fun `a wait that runs out during the working hours is held until they are over`() {
        val asked = working.ask(Change.Drop(Listed.SITE, "reddit.com"), start, evening)
        // A day on, the wait is over, but it is ten in the morning of a working day.
        val held = asked.at(later(24.0), atWork.plusDays(1))
        assertEquals(setOf("reddit.com"), held.rules.sites)
        assertTrue(held.pending.single().left <= 0)
        // That evening it goes through.
        assertTrue(held.at(later(34.0), evening.plusDays(1)).rules.sites.isEmpty())
    }

    @Test
    fun `fewer working hours loosen, more don't`() {
        val shorter = Hours(10 * 60, 16 * 60, Presets.working.days)
        val longer = Hours(8 * 60, 18 * 60, java.time.DayOfWeek.values().toSet())
        assertTrue(Change.Work(shorter).loosens(working.rules))
        assertTrue(Change.Work(null).loosens(working.rules))
        assertFalse(Change.Work(longer).loosens(working.rules))
        assertFalse(Change.Work(Presets.working).loosens(working.rules.copy(work = null)))
        assertEquals(longer, working.ask(Change.Work(longer), start, atWork).rules.work)
        assertEquals(24 * hour, working.ask(Change.Work(shorter), start, evening).pending.single().left)
    }
}
