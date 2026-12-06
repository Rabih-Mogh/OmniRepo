package app.accentcoach.core

import kotlin.random.Random

/** One question of a listening round: [said] is the word of the [pair] that is played. */
data class ListenQuestion(val pair: Pair<Word, Word>, val said: Word) {
    val options: List<Word> get() = listOf(pair.first, pair.second)
}

/**
 * A lesson's listening round under way: which question is [at] hand and what was
 * answered to each. It is finished once [at] is past the last question.
 */
data class ListenRun(val lesson: Lesson, val questions: List<ListenQuestion>, val at: Int = 0, val answers: Map<Int, Word> = emptyMap()) {
    val question: ListenQuestion? get() = questions.getOrNull(at)
    val answer: Word? get() = answers[at]
    val finished: Boolean get() = at >= questions.size
    val right: Int get() = answers.count { (i, word) -> questions[i].said == word }
}

/**
 * Telling a sound from the one it is mistaken for by ear, before saying it: a word of
 * a pair is played and the learner picks which of the two it was.
 */
object Listening {
    const val QUESTIONS = 8

    /** Each word of each of the lesson's pairs once, then more at random up to [QUESTIONS], in no order. */
    fun round(lesson: Lesson, random: Random = Random.Default): List<ListenQuestion> {
        if (lesson.pairs.isEmpty()) return emptyList()
        val each = lesson.pairs.flatMap { listOf(ListenQuestion(it, it.first), ListenQuestion(it, it.second)) }
        val more = List((QUESTIONS - each.size).coerceAtLeast(0)) { each.random(random) }
        return (each + more).shuffled(random).take(QUESTIONS)
    }

    /** A round has gone well when at most one answer was wrong. */
    fun passed(right: Int, of: Int): Boolean = of > 0 && right >= of - 1
}
