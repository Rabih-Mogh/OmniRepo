package app.safeguard.core

import java.time.LocalDateTime

/** The lists a single entry can be added to or taken off. */
enum class Listed { SITE, KEYWORD, APP }

/** Something the user asks to change in the [Rules]. */
sealed interface Change {
    data class Add(val list: Listed, val value: String) : Change
    data class Drop(val list: Listed, val value: String) : Change

    /** Keeps an entry on its list for good. It always warms up for [Book.WARM_UP] first. */
    data class Forever(val list: Listed, val value: String) : Change

    /** Adds the limit, or replaces the one with the same id. */
    data class PutLimit(val limit: Limit) : Change
    data class DropLimit(val id: String) : Change
    data class Wait(val hours: Int) : Change

    /** Switches safe search on or off. */
    data class Safe(val on: Boolean) : Change

    /** Sets how many times a day short videos may be scrolled on; null lifts the limit. */
    data class Feed(val swipes: Int?) : Change

    /** Sets the working hours, during which nothing is loosened; null for none. */
    data class Work(val hours: Hours?) : Change
    data object Lock : Change
    data object Unlock : Change

    fun on(rules: Rules): Rules = when (this) {
        is Add -> when (list) {
            Listed.SITE -> rules.copy(sites = rules.sites + value)
            Listed.KEYWORD -> rules.copy(keywords = rules.keywords + value)
            Listed.APP -> rules.copy(apps = rules.apps + value)
        }
        is Drop -> when (list) {
            Listed.SITE -> rules.copy(sites = rules.sites - value)
            Listed.KEYWORD -> rules.copy(keywords = rules.keywords - value)
            Listed.APP -> rules.copy(apps = rules.apps - value)
        }
        // An entry that has gone from its list in the meantime has nothing to keep. Otherwise
        // the rules lock with it, and stay locked.
        is Forever ->
            if (value !in rules.listed(list)) rules else rules.copy(forever = rules.forever + (list to rules.forever(list) + value), locked = true)
        is PutLimit ->
            if (rules.limits.any { it.id == limit.id }) {
                rules.copy(limits = rules.limits.map { if (it.id == limit.id) limit else it })
            } else {
                rules.copy(limits = rules.limits + limit)
            }
        is DropLimit -> rules.copy(limits = rules.limits.filterNot { it.id == id })
        is Wait -> rules.copy(waitHours = hours)
        is Safe -> rules.copy(safeSearch = on)
        is Feed -> rules.copy(feedSwipes = swipes)
        is Work -> rules.copy(work = hours)
        Lock -> rules.copy(locked = true)
        Unlock -> rules.copy(locked = false)
    }

    /** Whether this lets through anything [rules] holds back. */
    fun loosens(rules: Rules): Boolean = when (this) {
        is Add, is Forever, Lock -> false
        is Drop, is DropLimit -> true
        Unlock -> rules.locked
        is PutLimit -> rules.limits.firstOrNull { it.id == limit.id }?.let { !limit.asStrictAs(it) } ?: false
        is Wait -> hours < rules.waitHours
        is Safe -> !on && rules.safeSearch
        is Feed -> looser(swipes, rules.feedSwipes)
        // Fewer working hours loosen: there are then hours in which the rules can be loosened that there weren't.
        is Work -> rules.work != null && (hours == null || !hours.covers(rules.work))
    }

    /**
     * Whether this has to wait its turn. Whatever loosens the rules does, locked or not:
     * the moment one wants a rule gone is the moment it was made for. Blocking an entry
     * for good waits too, though it loosens nothing: its wait is the time left to think
     * again. Locking only adds that the app itself can't be switched off or removed.
     */
    fun waits(rules: Rules): Boolean = this is Forever || loosens(rules)
}

/** Whether a limit of [a] scrolls a day lets through more than one of [b]; null is no limit at all. */
internal fun looser(a: Int?, b: Int?): Boolean = b != null && (a == null || a > b)

/**
 * A moment as the phone gives it: the clock ([wall]), the milliseconds since the phone
 * started ([elapsed]) and how many times it has started ([boot]). The clock can be set by
 * hand; the other two can't, which is what a wait is measured by.
 */
data class Stamp(val wall: Long, val elapsed: Long, val boot: Int)

/** A change that is waiting its turn: [left] milliseconds were still to go at [seen]. */
data class Pending(val change: Change, val left: Long, val seen: Stamp) {

    /**
     * The same wait at [now]. While the phone stays on, the time gone by is read off its
     * running time, so setting the clock forward gains nothing. Across a restart only the
     * clock is left to go by.
     */
    fun at(now: Stamp): Pending {
        val sameRun = now.boot == seen.boot && now.elapsed >= seen.elapsed
        val gone = if (sameRun) now.elapsed - seen.elapsed else now.wall - seen.wall
        return copy(left = left - gone.coerceAtLeast(0), seen = now)
    }
}

/**
 * The rules in force, the changes waiting to loosen them ([pending]), and what was changed
 * a moment ago and can still be put back at once ([fresh]), each with what is left of
 * that moment. For an entry put on a blocked list it is the adding of it. For a limit
 * it is the limit as it was before it was made stricter, which it can go back to, and,
 * for one that is new, its removal. For the scroll limit it is what it was before.
 */
data class Book(val rules: Rules = Rules(), val pending: List<Pending> = emptyList(), val fresh: List<Pending> = emptyList()) {

    /**
     * Takes up [change]: after the wait if it is one that [waits][Change.waits], at once
     * otherwise. [time] is the time of day, which the working hours go by: during them
     * nothing that loosens is taken up at all (see [held]).
     */
    fun ask(change: Change, now: Stamp, time: LocalDateTime? = null): Book {
        // What is blocked for good keeps the rules locked, and nothing asks otherwise.
        if (change == Change.Unlock && rules.bound) return this
        if (change is Change.Forever && (change.value !in rules.listed(change.list) || change.value in rules.forever(change.list))) return this
        if (change is Change.Drop) {
            if (change.value !in rules.listed(change.list)) return this
            // An entry that is there for good doesn't come off, and one that is on its way
            // to being so has that withdrawn first.
            if (change.value in rules.forever(change.list) || pending.any { it.change == Change.Forever(change.list, change.value) }) return this
        }
        undone(change)?.let { return it }
        if (held(change, time)) return this
        if (!change.waits(rules)) {
            // A change that tightens withdraws its looser opposite that was waiting: that one
            // was drawn up without this change, and would undo it on arriving.
            val still = when (change) {
                is Change.PutLimit -> pending.filterNot { it.change.limitId() == change.limit.id }
                is Change.Add -> pending.filterNot { it.change == Change.Drop(change.list, change.value) }
                is Change.Wait -> pending.filterNot { it.change is Change.Wait }
                is Change.Safe -> pending.filterNot { it.change is Change.Safe }
                is Change.Feed -> pending.filterNot { it.change is Change.Feed }
                is Change.Work -> pending.filterNot { it.change is Change.Work }
                else -> pending
            }
            // What this change can be put back to, for a moment.
            val back = when {
                change is Change.Add && change.value !in rules.listed(change.list) -> listOf(change)
                change is Change.PutLimit && fresh.none { it.change.limitId() == change.limit.id } -> {
                    val old = rules.limits.firstOrNull { it.id == change.limit.id }
                    when {
                        old == null -> free(change.limit.id)
                        old != change.limit -> listOf(Change.PutLimit(old))
                        else -> emptyList()
                    }
                }
                change is Change.Feed && change.swipes != rules.feedSwipes && fresh.none { it.change is Change.Feed } -> listOf(Change.Feed(rules.feedSwipes))
                else -> emptyList()
            }
            return Book(change.on(rules), still, fresh + back.map { Pending(it, GRACE, now) })
        }
        if (pending.any { it.change == change }) return this
        val others = pending.filterNot { change.replaces(it.change) }
        val wait = if (change is Change.Forever) WARM_UP else rules.waitHours * 3_600_000L
        return copy(pending = others + Pending(change, wait, now))
    }

    /**
     * [change] as the putting right of a slip, which is done at once and at any hour: an
     * entry that was added a moment ago comes off; a limit made stricter a moment ago
     * goes back to no looser than it was, and one made a moment ago goes altogether; the
     * scroll limit goes back to no looser than it was. Null when [change] isn't that.
     */
    private fun undone(change: Change): Book? {
        when (change) {
            is Change.Drop -> {
                val added = Change.Add(change.list, change.value)
                if (fresh.any { it.change == added }) return Book(change.on(rules), pending, fresh.filterNot { it.change == added })
            }
            is Change.PutLimit -> if (change.loosens(rules)) {
                val was = fresh.firstNotNullOfOrNull { f -> (f.change as? Change.PutLimit)?.limit?.takeIf { it.id == change.limit.id } }
                if (was != null && change.limit.asStrictAs(was)) return copy(rules = change.on(rules), pending = pending.filterNot { it.change.limitId() == change.limit.id })
            }
            is Change.DropLimit -> if (fresh.any { it.change == change }) {
                return Book(change.on(rules), pending.filterNot { it.change.limitId() == change.id }, fresh.filterNot { it.change == change || it.change.limitId() == change.id })
            }
            is Change.Feed -> if (change.loosens(rules)) {
                val was = fresh.firstNotNullOfOrNull { it.change as? Change.Feed }
                if (was != null && !looser(change.swipes, was.swipes)) return copy(rules = change.on(rules), pending = pending.filterNot { it.change is Change.Feed })
            }
            else -> {}
        }
        return null
    }

    /**
     * Whether [change] is turned away at [time] because it would loosen something during
     * the working hours. Then it can't even be asked for: the hours meant for work are
     * not the hours to be bargaining with the rules in.
     */
    fun held(change: Change, time: LocalDateTime?): Boolean =
        working(time) && change.loosens(rules) && undone(change) == null

    private fun working(time: LocalDateTime?): Boolean = time != null && rules.work?.holds(time) == true

    fun cancel(change: Change): Book = copy(pending = pending.filterNot { it.change == change })

    /**
     * The book at [now]: waits that have run out are applied, and so is whatever no longer
     * has to wait. A wait that runs out during the working hours, by [time], is held until
     * they are over: nothing is loosened in them.
     */
    fun at(now: Stamp, time: LocalDateTime? = null): Book {
        if (pending.isEmpty() && fresh.isEmpty()) return this
        var rules = rules
        val still = ArrayList<Pending>()
        for (p in pending) {
            val q = p.at(now)
            // An unlock that was waiting when something became blocked for good is dropped.
            if (q.change == Change.Unlock && rules.bound) continue
            val due = q.left <= 0 && !(time != null && rules.work?.holds(time) == true && q.change.loosens(rules))
            if (due || !q.change.waits(rules)) rules = q.change.on(rules) else still += q
        }
        return Book(rules, still, fresh.map { it.at(now) }.filter { it.left > 0 })
    }

    companion object {
        /** How long a new entry can still be taken back at once, in milliseconds. */
        const val GRACE = 5 * 60_000L

        /** How long the limits a first run starts with can be changed freely, while they are being set up. */
        const val SETTLE = 60 * 60_000L

        /** The book of a first run: [rules], with its limits free to change or remove for [SETTLE]. */
        fun starting(rules: Rules, now: Stamp): Book =
            Book(rules, fresh = rules.limits.flatMap { free(it.id) }.map { Pending(it, SETTLE, now) })

        // What makes a limit free to change and to remove: it may go back to no limit at all, or go.
        private fun free(id: String): List<Change> = listOf(Change.PutLimit(Limit(id, "")), Change.DropLimit(id))

        /** How long blocking an entry for good warms up, in hours and in milliseconds: until then it can be withdrawn. */
        const val WARM_UP_HOURS = 72
        const val WARM_UP = WARM_UP_HOURS * 3_600_000L
    }
}

private fun Change.limitId(): String? = (this as? Change.PutLimit)?.limit?.id

// A second request about the same thing takes the place of the first, and waits afresh.
private fun Change.replaces(old: Change): Boolean = when (this) {
    is Change.PutLimit -> old.limitId() == limit.id
    is Change.Wait -> old is Change.Wait
    is Change.Feed -> old is Change.Feed
    is Change.Work -> old is Change.Work
    // Keeping an entry for good withdraws its coming off, as adding it again does.
    is Change.Forever -> old == Change.Drop(list, value)
    else -> false
}
