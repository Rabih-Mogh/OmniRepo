package app.safeguard.core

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
        Lock -> rules.copy(locked = true)
        Unlock -> rules.copy(locked = false)
    }

    /** Whether this lets through anything [rules] holds back. */
    fun loosens(rules: Rules): Boolean = when (this) {
        is Add, is Forever, Lock -> false
        is Drop, is DropLimit, Unlock -> true
        is PutLimit -> rules.limits.firstOrNull { it.id == limit.id }?.let { !limit.asStrictAs(it) } ?: false
        is Wait -> hours < rules.waitHours
        is Safe -> !on && rules.safeSearch
    }

    /**
     * Whether this has to wait its turn. Taking an entry off a blocked list always does:
     * that is the moment the list is there for. So does shortening the wait, or it could be
     * cut down first, and so does switching safe search off, which is a block like the
     * rest. Blocking an entry for good always does too, though it loosens
     * nothing: its wait is the time left to think again. Anything else that loosens the
     * rules waits only while they are locked.
     */
    fun waits(rules: Rules): Boolean = when (this) {
        is Drop, is Forever -> true
        is Wait -> hours < rules.waitHours
        is Safe -> !on && rules.safeSearch
        else -> rules.locked && loosens(rules)
    }
}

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
 * The rules in force, the changes waiting to loosen them ([pending]), and the entries that
 * were put on a blocked list a moment ago ([fresh]): each of those is the adding of one,
 * with what is left of the time in which it can still be taken back at once.
 */
data class Book(val rules: Rules = Rules(), val pending: List<Pending> = emptyList(), val fresh: List<Pending> = emptyList()) {

    /** Takes up [change]: after the wait if it is one that [waits][Change.waits], at once otherwise. */
    fun ask(change: Change, now: Stamp): Book {
        // What is blocked for good keeps the rules locked, and nothing asks otherwise.
        if (change == Change.Unlock && rules.bound) return this
        if (change is Change.Forever && (change.value !in rules.listed(change.list) || change.value in rules.forever(change.list))) return this
        if (change is Change.Drop) {
            if (change.value !in rules.listed(change.list)) return this
            // An entry that is there for good doesn't come off, and one that is on its way
            // to being so has that withdrawn first.
            if (change.value in rules.forever(change.list) || pending.any { it.change == Change.Forever(change.list, change.value) }) return this
            // An entry that has only just been added is a slip more often than a change of
            // heart, and comes off without the wait.
            val added = Change.Add(change.list, change.value)
            if (fresh.any { it.change == added }) return Book(change.on(rules), pending, fresh.filterNot { it.change == added })
        }
        if (!change.waits(rules)) {
            // A change that tightens withdraws its looser opposite that was waiting: that one
            // was drawn up without this change, and would undo it on arriving.
            val still = when (change) {
                is Change.PutLimit -> pending.filterNot { it.change.limitId() == change.limit.id }
                is Change.Add -> pending.filterNot { it.change == Change.Drop(change.list, change.value) }
                is Change.Wait -> pending.filterNot { it.change is Change.Wait }
                is Change.Safe -> pending.filterNot { it.change is Change.Safe }
                else -> pending
            }
            val new = change is Change.Add && change.value !in rules.listed(change.list)
            return Book(change.on(rules), still, if (new) fresh + Pending(change, GRACE, now) else fresh)
        }
        if (pending.any { it.change == change }) return this
        val others = pending.filterNot { change.replaces(it.change) }
        val wait = if (change is Change.Forever) WARM_UP else rules.waitHours * 3_600_000L
        return copy(pending = others + Pending(change, wait, now))
    }

    fun cancel(change: Change): Book = copy(pending = pending.filterNot { it.change == change })

    /**
     * The book at [now]: waits that have run out are applied, and so is whatever no longer
     * has to wait, the rules having been unlocked since it was asked for.
     */
    fun at(now: Stamp): Book {
        if (pending.isEmpty() && fresh.isEmpty()) return this
        var rules = rules
        val still = ArrayList<Pending>()
        for (p in pending) {
            val q = p.at(now)
            // An unlock that was waiting when something became blocked for good is dropped.
            if (q.change == Change.Unlock && rules.bound) continue
            if (q.left <= 0 || !q.change.waits(rules)) rules = q.change.on(rules) else still += q
        }
        return Book(rules, still, fresh.map { it.at(now) }.filter { it.left > 0 })
    }

    companion object {
        /** How long a new entry can still be taken back at once, in milliseconds. */
        const val GRACE = 5 * 60_000L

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
    // Keeping an entry for good withdraws its coming off, as adding it again does.
    is Change.Forever -> old == Change.Drop(list, value)
    else -> false
}
