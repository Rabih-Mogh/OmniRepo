package app.accentcoach.core

import java.time.LocalDate

/** One time a sound was due: how it came out, and what was heard in its place (null when nothing was). */
data class SoundTry(val verdict: Verdict, val heard: String?)

/**
 * How a sound has been going over its last tries: how many of them were [native], and
 * the [slip] made most often with it: the sound said instead, or "" for leaving it out.
 */
data class SoundReport(val sound: String, val tries: Int, val native: Int, val slip: String?) {
    val share: Float get() = if (tries == 0) 0f else native.toFloat() / tries
    val weak: Boolean get() = share < Practice.STRONG
}

/**
 * What has been practised: how many recordings were scored on each day, for each
 * lesson (by its id) the most items of its drill that were native in one go and the
 * most questions of its listening round that were answered right, how each sound came
 * out the last times it was due, and the session planned for the day.
 */
data class Practice(
    val days: Map<LocalDate, Int> = emptyMap(),
    val drills: Map<String, Int> = emptyMap(),
    val listens: Map<String, Int> = emptyMap(),
    val sounds: Map<String, List<SoundTry>> = emptyMap(),
    val session: Session? = null,
) {

    /** One more recording scored on [day]. */
    fun recorded(day: LocalDate): Practice = copy(days = days + (day to (days[day] ?: 0) + 1))

    /** A drill of [lesson] finished with [native] of its items native; the best go is the one kept. */
    fun drilled(lesson: String, native: Int): Practice = copy(drills = drills + (lesson to maxOf(native, drills[lesson] ?: 0)))

    fun learned(lesson: Lesson): Boolean = Drills.learned(drills[lesson.id] ?: 0, lesson.items.size)

    /** A listening round of [lesson] finished with [right] answers right; the best go is the one kept. */
    fun listened(lesson: String, right: Int): Practice = copy(listens = listens + (lesson to maxOf(right, listens[lesson] ?: 0)))

    /** Notes how each native sound of [results] came out. Only the last [KEEP] tries of a sound are kept. */
    fun heard(results: List<PhonemeResult>): Practice {
        val next = sounds.toMutableMap()
        for (r in results) {
            val sound = r.expected ?: continue
            next[sound] = ((next[sound] ?: emptyList()) + SoundTry(r.verdict, r.heard)).takeLast(KEEP)
        }
        return copy(sounds = next)
    }

    /** The sounds tried at least [ENOUGH] times, the ones going worst first. */
    fun report(): List<SoundReport> = sounds.filter { it.value.size >= ENOUGH }.map { (sound, tries) ->
        val slips = tries.filter { it.verdict != Verdict.OK }.groupingBy { it.heard ?: "" }.eachCount()
        SoundReport(sound, tries.size, tries.count { it.verdict == Verdict.OK }, slips.maxByOrNull { it.value }?.key)
    }.sortedWith(compareBy<SoundReport> { it.share }.thenByDescending { it.tries }.thenBy { it.sound })

    /** [key] of the day's session is done. */
    fun did(key: String): Practice = session?.takeIf { key in it.steps }?.let { copy(session = it.copy(done = it.done + key)) } ?: this

    companion object {
        /** How many of a sound's last tries are remembered. */
        const val KEEP = 30
        /** A sound has to have been tried this often before anything is said about it. */
        const val ENOUGH = 5
        /** A sound that comes out native this often isn't one to work on. */
        const val STRONG = 0.8f
    }

    /** The streak as it stands on [today]. */
    fun streak(today: LocalDate): Streak {
        fun counts(day: LocalDate) = (days[day] ?: 0) >= Streak.GOAL
        // Days in a row with the goal met, up to today; a day not yet finished doesn't break the run.
        var run = 0
        var day = if (counts(today)) today else today.minusDays(1)
        while (counts(day)) {
            run++
            day = day.minusDays(1)
        }
        // The longest such run there has been.
        var best = 0
        var length = 0
        var before: LocalDate? = null
        for (met in days.keys.filter(::counts).sorted()) {
            length = if (before != null && met == before.plusDays(1)) length + 1 else 1
            best = maxOf(best, length)
            before = met
        }
        return Streak(
            today = days[today] ?: 0,
            days = run,
            best = best,
            week = List(7) { today.minusDays((6 - it).toLong()) }.map { it to (days[it] ?: 0) },
        )
    }
}

/**
 * [today] is how many recordings have been scored today. [days] is how many days in a
 * row the goal was met, up to today or yesterday, and [best] the longest such run there
 * has been. [week] is the last seven days, oldest first, each with its recordings.
 */
data class Streak(val today: Int, val days: Int, val best: Int, val week: List<Pair<LocalDate, Int>>) {

    /** Whether today's goal is met: until it is, the run stands but hasn't grown. */
    val todayDone: Boolean get() = today >= GOAL

    companion object {
        /** How many scored recordings make a day count. */
        const val GOAL = 5
    }
}
