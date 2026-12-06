package app.accentcoach.core

/**
 * Building a long word up from its end: its last syllable first, then the last two,
 * and so on back to the whole word. The end of a word is what gets lost when it is
 * taken from the front, and each step adds just one new syllable to what was just said.
 */
object BuildUp {

    /** A word shorter than this isn't worth taking apart. */
    const val FEWEST = 3

    /** Where each step starts in [words]' sounds taken together, the last syllable first and 0, the whole, last. */
    fun steps(words: List<Word>): List<Int> {
        var offset = 0
        val starts = mutableListOf<Int>()
        for (word in words) {
            val phonemes = Phonemes.normalize(word.phonemes)
            starts += Syllables.starts(phonemes).map { it + offset }
            offset += phonemes.size
        }
        return starts.distinct().sortedDescending()
    }

    fun worthIt(words: List<Word>): Boolean = steps(words).size >= FEWEST

    /** The sounds of [words] from [from] on, as a word of their own. */
    fun piece(words: List<Word>, from: Int): Word {
        val phonemes = words.flatMap { Phonemes.normalize(it.phonemes) }
        return Word(phonemes.drop(from).joinToString(""), phonemes.drop(from))
    }

    /**
     * When, in a recording of the whole word whose sounds were heard at [times] (one for
     * each sound, null for one that wasn't), the piece starting at sound [from] begins:
     * half way between that sound and the one before it.
     */
    fun cutMs(times: List<Int?>, from: Int): Int {
        if (from <= 0) return 0
        val at = times.drop(from).firstOrNull { it != null } ?: return 0
        val before = times.take(from).lastOrNull { it != null } ?: return 0
        return (before + at) / 2
    }
}
