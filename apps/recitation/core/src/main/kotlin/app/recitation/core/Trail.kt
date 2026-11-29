package app.recitation.core

/**
 * Keeps the place a reader has reached in a verse they are reciting to the phone, from
 * what is heard of them as they go: the word they are at, how far through it, and with
 * that how long a silence would mean they are done.
 */
class Trail(private val whole: Expected) {
    /** How far through the verse's script the reader is; 0 before the first sound. */
    var place = 0
        private set

    /** The word being recited, counted from 0; -1 before the first sound. */
    val word: Int get() = whole.wordAt(place)

    /** How far through that word the reader is, 0..1. */
    val part: Float get() = whole.partAt(place)

    /**
     * Takes in what was just heard: [symbols], which is everything recited so far if
     * [fromTheStart], and otherwise only its last few seconds (see [Expected.place]). What
     * can't be placed leaves the place where it was.
     */
    fun heard(symbols: String, fromTheStart: Boolean) {
        val at = if (fromTheStart) whole.place(symbols) else whole.place(symbols, place)
        if (at != null && at > 0) place = at
    }

    /**
     * How long a silence means the reader is done, in seconds: short once the verse's last
     * sounds have been heard, longer in its last word, and long enough for a breath, or a
     * stop made on purpose, anywhere before that (see [Ending]).
     */
    fun wait(): Float = when {
        place >= whole.script.length - NEAR_THE_END -> Ending.DONE
        word == whole.wordAt(whole.script.length) -> Ending.LAST_WORD
        else -> Ending.MID_VERSE
    }

    private companion object {
        /** How many sounds short of the verse's last one still counts as its end: the last may be said under the breath. */
        const val NEAR_THE_END = 2
    }
}
