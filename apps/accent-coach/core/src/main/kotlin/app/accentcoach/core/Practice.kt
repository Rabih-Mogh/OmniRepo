package app.accentcoach.core

import java.time.LocalDate

/** One time a sound was due: how it came out, and what was heard in its place (null when nothing was). */
data class SoundTry(val verdict: Verdict, val heard: String?)

/**
 * How a sound has been going over its last tries: how many of them were [good] (clear,
 * or native where it is the accent that is being worked on), and the [slip] made most
 * often with it: the sound said instead, or "" for leaving it out.
 */
data class SoundReport(val sound: String, val tries: Int, val good: Int, val slip: String?) {
    val share: Float get() = if (tries == 0) 0f else good.toFloat() / tries
    val weak: Boolean get() = share < Practice.STRONG
}

/** A day's scored sentences and words: how many, and the sums of how clear and how native they were. */
data class DayScore(val count: Int = 0, val clarity: Int = 0, val native: Int = 0) {
    val averageClarity: Int get() = if (count == 0) 0 else clarity / count
    val averageNative: Int get() = if (count == 0) 0 else native / count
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
    val scores: Map<LocalDate, DayScore> = emptyMap(),
) {

    /** A sentence or a word of the learner's own was scored on [day]. */
    fun scored(day: LocalDate, clarity: Int, native: Int): Practice {
        val before = scores[day] ?: DayScore()
        return copy(scores = scores + (day to DayScore(before.count + 1, before.clarity + clarity, before.native + native)))
    }

    /** The average of each of the last [weeks] weeks ending on [today], oldest first; null for a week with nothing scored. */
    fun weekly(today: LocalDate, weeks: Int = 8): List<DayScore?> = List(weeks) { w ->
        val end = today.minusDays(7L * (weeks - 1 - w))
        val days = (0L..6L).mapNotNull { scores[end.minusDays(it)] }
        if (days.isEmpty()) null else DayScore(days.sumOf { it.count }, days.sumOf { it.clarity }, days.sumOf { it.native })
    }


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

    /**
     * The sounds tried at least [ENOUGH] times, the ones going worst first. With [accent]
     * a try is good only when it was native; without, when it was clear, whatever the accent.
     */
    fun report(accent: Boolean = true): List<SoundReport> = sounds.filter { it.value.size >= ENOUGH }.map { (sound, tries) ->
        fun slipped(t: SoundTry) = if (accent) t.verdict != Verdict.OK else Clarity.slip(sound, t.heard, t.verdict) == Slip.CLARITY
        val slips = tries.filter(::slipped).groupingBy { it.heard ?: "" }.eachCount()
        SoundReport(sound, tries.size, tries.count { !slipped(it) }, slips.maxByOrNull { it.value }?.key)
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

    /**
     * The streak as it stands on [today]. One day off in any seven doesn't end a run: a
     * missed day between two that counted is passed over, unless another was within the
     * week after it.
     */
    fun streak(today: LocalDate): Streak {
        fun counts(day: LocalDate) = (days[day] ?: 0) >= Streak.GOAL
        // The days that counted in the run ending on [last], and the day off it passed over last, if any.
        fun run(last: LocalDate): Pair<Int, LocalDate?> {
            var length = 0
            var day = last
            var off: LocalDate? = null
            var latestOff: LocalDate? = null
            while (true) {
                if (counts(day)) {
                    length++
                } else {
                    val tooSoon = off != null && off.toEpochDay() - day.toEpochDay() < 7
                    if (tooSoon || !counts(day.minusDays(1))) break
                    off = day
                    if (latestOff == null) latestOff = day
                }
                day = day.minusDays(1)
            }
            return length to latestOff
        }
        // A day not yet finished doesn't break the run.
        val (length, off) = run(if (counts(today)) today else today.minusDays(1))
        return Streak(
            today = days[today] ?: 0,
            days = length,
            best = days.keys.filter(::counts).maxOfOrNull { run(it).first } ?: 0,
            week = List(7) { today.minusDays((6 - it).toLong()) }.map { it to (days[it] ?: 0) },
            dayOff = off?.takeIf { length > 0 && today.toEpochDay() - it.toEpochDay() < 7 },
        )
    }
}

/**
 * [today] is how many recordings have been scored today. [days] is how many days in a
 * row the goal was met, up to today or yesterday, and [best] the longest such run there
 * has been. [week] is the last seven days, oldest first, each with its recordings.
 * [dayOff] is the missed day the run passed over within the last seven, if there was one.
 */
data class Streak(val today: Int, val days: Int, val best: Int, val week: List<Pair<LocalDate, Int>>, val dayOff: LocalDate? = null) {

    /** How many of the last seven days counted. Six of them is a full week: one may be a day off. */
    val weekDone: Int get() = week.count { it.second >= GOAL }

    /** Whether today's goal is met: until it is, the run stands but hasn't grown. */
    val todayDone: Boolean get() = today >= GOAL

    companion object {
        /** How many scored recordings make a day count. */
        const val GOAL = 5

        /** How many days of seven make a full week. */
        const val WEEK = 6
    }
}
