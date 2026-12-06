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
) {
    val finished: Boolean get() = done.containsAll(steps)

    /** Why a lesson was picked for the day. */
    enum class Why { WEAK, NEXT, AGAIN }

    companion object {
        const val LISTEN = "listen"
        const val DRILL = "drill"
        const val WORD = "word"
        fun sentence(id: String) = "s:$id"
    }
}

/** Plans the day's session from what has been going badly. */
object Sessions {

    /** How many sentences a session has. */
    private const val SENTENCES = 2

    /**
     * The session for [day]. Its lesson is the one for the sound that has been coming out
     * worst; with no such sound, the next lesson not yet learned; with all learned, the
     * next one round. The lesson of the session before isn't taken again while there is
     * another to take. [sentences] are the ones to choose from and [words] the learner's own.
     */
    fun plan(day: LocalDate, lessons: List<Lesson>, sentences: List<Sentence>, practice: Practice, words: List<MyWord>): Session? {
        if (lessons.isEmpty()) return null
        val last = practice.session?.lesson
        val weak = practice.report().filter { it.weak }.mapNotNull { r -> lessons.firstOrNull { it.single && it.teaches(r.sound) } ?: lessons.firstOrNull { it.teaches(r.sound) } }.distinct()
        val unlearned = lessons.filterNot(practice::learned)
        val after = lessons.drop(lessons.indexOfFirst { it.id == last } + 1) + lessons
        val (lesson, why) = when {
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
        val steps = listOfNotNull(
            Session.LISTEN.takeIf { lesson.pairs.isNotEmpty() },
            Session.DRILL,
        ) + chosen.map { Session.sentence(it.id) } + listOfNotNull(word?.let { Session.WORD })
        return Session(day, lesson.id, why, steps, word?.text)
    }
}
