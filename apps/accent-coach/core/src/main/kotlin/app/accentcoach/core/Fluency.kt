package app.accentcoach.core

/** A stop in the middle of what was said: when it began, how long it lasted, and the word it came after. */
data class Pause(val atMs: Int, val lengthMs: Int, val after: String?)

enum class Pace { SLOW, NATURAL, FAST }

/**
 * How what was said flowed: [syllables] said in [speakingMs] of speech, not counting
 * the [pauses] in the middle of it.
 */
data class Flow(val syllables: Int, val speakingMs: Int, val pauses: List<Pause>) {
    /** Syllables a second while speaking. */
    val rate: Float get() = if (speakingMs <= 0) 0f else syllables * 1000f / speakingMs

    val pace: Pace
        get() = when {
            rate < Fluency.SLOW -> Pace.SLOW
            rate > Fluency.FAST -> Pace.FAST
            else -> Pace.NATURAL
        }
}

/**
 * Measures pace and pauses. A native speaker reading aloud says about four to five
 * syllables a second and stops only where the punctuation does.
 */
object Fluency {
    const val SLOW = 3.0f
    const val FAST = 5.8f

    /** Too little was said below this many syllables for a pace to mean anything. */
    const val FEWEST = 6

    /** Null when too little was heard to tell. */
    fun of(assessment: Assessment, loud: Loudness): Flow? {
        // When each word's last sound was heard, to say which word a silence came after.
        val ends = assessment.words.mapNotNull { w -> w.phonemes.mapNotNull { it.timeMs }.maxOrNull()?.let { it to w.word.text } }
        return measure(assessment.heard.count(Syllables::isNucleus), ends, loud)
    }

    /** As [of], for speech with no script to hold it against: every stop of its own counts as a pause. */
    fun free(heard: List<HeardPhoneme>, loud: Loudness): Flow? =
        measure(Phonemes.normalize(heard.map { it.symbol }).count(Syllables::isNucleus), emptyList(), loud)

    private fun measure(syllables: Int, ends: List<Pair<Int, String>>, loud: Loudness): Flow? {
        if (syllables < FEWEST) return null
        val floor = loud.peak - QUIET_DB
        val first = loud.db.indexOfFirst { it > floor }
        val last = loud.db.indexOfLast { it > floor }
        if (first < 0 || last <= first) return null

        val pauses = mutableListOf<Pause>()
        var silent = 0
        var quietFrom = -1
        for (f in first..last) {
            val quiet = loud.db[f] <= floor
            if (quiet && quietFrom < 0) quietFrom = f
            if (!quiet && quietFrom >= 0) {
                val length = (f - quietFrom) * loud.stepMs
                if (length >= PAUSE_MS) {
                    silent += length
                    val after = ends.lastOrNull { it.first <= (quietFrom + f) / 2 * loud.stepMs }?.second
                    // A breath at a comma or a full stop is where a native speaker stops too.
                    if (after == null || after.last() !in STOPS) {
                        pauses += Pause(quietFrom * loud.stepMs, length, after?.trim { !it.isLetter() })
                    }
                }
                quietFrom = -1
            }
        }
        return Flow(syllables, ((last - first + 1) * loud.stepMs - silent).coerceAtLeast(1), pauses)
    }

    /** Below the loudest moment by this much counts as silence. */
    private const val QUIET_DB = 30f
    /** Shorter silences are the closures of p, t and k, not pauses. */
    private const val PAUSE_MS = 300
    private const val STOPS = ".,;:?!"
}
