package app.accentcoach.core

import java.time.LocalDate

/**
 * A day's guided practice on one sound: the [lesson] it is on, [why] that one, and its
 * [steps] in order. A step is "listen" (the lesson's listening round), "drill" (its
 * drill), "s:<id>" (a sentence with the sound) or "word" (the learner's own [word]).
 * [done] are the steps finished so far.
 */
data class Session(
    val day: LocalDate,
    val lesson: String,
    val why: Why,
    val steps: List<String>,
    val word: String? = null,
    val done: Set<String> = emptySet(),
    val minutes: Int = Sessions.USUAL,
) {
    /** A short session's drill is the first few of the lesson's items only. */
    val shortDrill: Boolean get() = minutes <= Sessions.SHORT
    val finished: Boolean get() = done.containsAll(steps)

    /** Why a lesson was picked for the day. */
    enum class Why { WEAK, NEXT, AGAIN }

    companion object {
        const val LISTEN = "listen"
        const val DRILL = "drill"
        const val WORD = "word"
        const val TALK = "talk"
        fun sentence(id: String) = "s:$id"
    }
}

/** Plans the day's session from what has been going badly. */
object Sessions {

    /** How many sentences a session has. */
    private const val SENTENCES = 2

    /** The lengths a session comes in, in minutes: a short one for a day with no time, the usual one, and a long one. */
    const val SHORT = 2
    const val USUAL = 7
    const val LONG = 12
    val SIZES = listOf(SHORT, USUAL, LONG)

    /** How many of a lesson's items a short session's drill has. */
    const val SHORT_DRILL = 5

    /**
     * The session for [day]. Its lesson is the one for the sound that has been coming out
     * worst; with no such sound, the next lesson not yet learned; with all learned, the
     * next one round. The lesson of the session before isn't taken again while there is
     * another to take. [sentences] are the ones to choose from and [words] the learner's own.
     *
     * Every session ends on talking without a script. Before that, a session of [minutes]
     * [SHORT] is a short drill; the [USUAL] one is the listening round, the drill and two
     * sentences; a [LONG] one adds a word of the learner's own and one of the [passages]. With [accent] the sound going worst is the least native one; without,
     * the least clear. [keep] is today's session being planned again at another length: its
     * lesson and what was done of it stay.
     */
    fun plan(
        day: LocalDate,
        lessons: List<Lesson>,
        sentences: List<Sentence>,
        practice: Practice,
        words: List<MyWord>,
        minutes: Int = USUAL,
        accent: Boolean = true,
        keep: Session? = null,
        passages: List<Sentence> = emptyList(),
    ): Session? {
        if (lessons.isEmpty()) return null
        val last = practice.session?.takeIf { it !== keep }?.lesson
        val weak = practice.report(accent).filter { it.weak }.mapNotNull { r -> lessons.firstOrNull { it.single && it.teaches(r.sound) } ?: lessons.firstOrNull { it.teaches(r.sound) } }.distinct()
        val unlearned = lessons.filterNot(practice::learned)
        val after = lessons.drop(lessons.indexOfFirst { it.id == last } + 1) + lessons
        val kept = keep?.let { k -> lessons.firstOrNull { it.id == k.lesson }?.let { it to k.why } }
        val (lesson, why) = kept ?: when {
            weak.isNotEmpty() -> (weak.firstOrNull { it.id != last } ?: weak.first()) to Session.Why.WEAK
            unlearned.isNotEmpty() -> (after.firstOrNull { it in unlearned && it.id != last } ?: unlearned.first()) to Session.Why.NEXT
            else -> after.first() to Session.Why.AGAIN
        }
        // The sentences fullest of the lesson's sounds, a different two of the best six from day to day.
        val rich = sentences.map { s -> s to s.words.sumOf { lesson.judged(Phonemes.normalize(it.phonemes)).size } }
            .filter { it.second > 0 }.sortedByDescending { it.second }.take(6).map { it.first }
        val from = if (rich.isEmpty()) 0 else (day.toEpochDay() % rich.size).toInt()
        val chosen = List(minOf(SENTENCES, rich.size)) { rich[(from + it) % rich.size] }
        // The word of the learner's own that has gone worst, one never tried first.
        val word = words.minByOrNull { it.best ?: -1 }
        val passage = passages.takeIf { it.isNotEmpty() }?.let { it[(day.toEpochDay() % it.size).toInt()] }
        val steps = if (minutes <= SHORT) {
            listOf(Session.DRILL, Session.TALK)
        } else {
            listOfNotNull(Session.LISTEN.takeIf { lesson.pairs.isNotEmpty() }, Session.DRILL) +
                chosen.map { Session.sentence(it.id) } +
                listOfNotNull(word?.takeIf { minutes >= LONG }?.let { Session.WORD }) +
                listOfNotNull(passage?.takeIf { minutes >= LONG }?.let { Session.sentence(it.id) }) +
                Session.TALK
        }
        return Session(day, lesson.id, why, steps, word?.text?.takeIf { Session.WORD in steps }, keep?.done.orEmpty().intersect(steps.toSet()), minutes)
    }
}
