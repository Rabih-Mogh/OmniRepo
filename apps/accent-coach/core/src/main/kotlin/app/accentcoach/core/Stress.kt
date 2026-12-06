package app.accentcoach.core

/** How one syllable of a word came out: how loud its vowel was at its loudest, and how long it was held. */
data class Beat(val syllable: Int, val peakDb: Float, val lengthMs: Int)

/**
 * Where a word's stress fell. [expected] is the syllable a native speaker stresses and
 * [heard] the one that stood out in the recording, or null when none clearly did.
 * [syllables] are the word's native sounds, a syllable each.
 */
data class StressNote(val word: String, val syllables: List<String>, val expected: Int, val heard: Int?, val beats: List<Beat>) {
    val wrong: Boolean get() = heard != null && heard != expected
}

/**
 * Finds the syllable a word was stressed on from the recording: the one whose vowel
 * was louder and held longer than the others'. Only words of two syllables or more
 * with a known stress are looked at, and only when their vowels were heard.
 */
object Stress {

    /** The syllables of [word], the stressed one in capitals' place marked with ˈ. */
    fun marked(word: Word): String {
        val phonemes = Phonemes.normalize(word.phonemes)
        val syllables = Syllables.split(phonemes)
        val stressed = word.stress?.takeIf { syllables.size > 1 }?.let { Syllables.at(phonemes, it) }
        return syllables.mapIndexed { i, s -> (if (i == stressed) "ˈ" else "") + s.joinToString("") }.joinToString(if (stressed == null) "" else "·")
    }

    fun notes(assessment: Assessment, loud: Loudness): List<StressNote> = assessment.words.mapNotNull { note(it, loud) }

    fun note(result: WordResult, loud: Loudness): StressNote? {
        val phonemes = Phonemes.normalize(result.word.phonemes)
        val stress = result.word.stress ?: return null
        val starts = Syllables.starts(phonemes)
        if (starts.size < 2) return null
        val expected = Syllables.at(phonemes, stress)
        val said = result.phonemes.filter { it.expected != null }
        if (said.size != phonemes.size) return null
        // When each syllable's vowel was heard; a syllable whose vowel wasn't can't be weighed.
        val times = starts.indices.map { s ->
            val end = starts.getOrNull(s + 1) ?: phonemes.size
            (starts[s] until end).firstOrNull { Syllables.isNucleus(phonemes[it]) }?.let { said[it].timeMs }
        }
        if (times[expected] == null || times.count { it != null } < 2) return null
        val heardAt = times.filterNotNull()
        val beats = times.mapIndexedNotNull { s, t ->
            if (t == null) return@mapIndexedNotNull null
            val before = heardAt.lastOrNull { it < t }
            val after = heardAt.firstOrNull { it > t }
            val from = maxOf(t - REACH_MS, before?.let { (it + t) / 2 } ?: 0)
            val to = minOf(t + REACH_MS, after?.let { (it + t) / 2 } ?: Int.MAX_VALUE)
            val top = loud.loudest(from, to)
            // Held for as long as it stays within a few decibels of its loudest.
            var first = top
            var last = top
            while ((first - 1) * loud.stepMs >= from && loud.db.getOrElse(first - 1) { Loudness.SILENT } >= loud.db[top] - HELD_DB) first--
            while ((last + 1) * loud.stepMs <= to && loud.db.getOrElse(last + 1) { Loudness.SILENT } >= loud.db[top] - HELD_DB) last++
            Beat(s, loud.db.getOrElse(top) { Loudness.SILENT }, (last - first + 1) * loud.stepMs)
        }
        val syllables = Syllables.split(phonemes).map { it.joinToString("") }
        return StressNote(result.word.text, syllables, expected, standsOut(beats, expected), beats)
    }

    /**
     * The syllable that stands out among [beats]: the [expected] one unless another
     * clearly outweighs it, and none when two others are too close to call.
     */
    private fun standsOut(beats: List<Beat>, expected: Int): Int? {
        val meanPeak = beats.map { it.peakDb }.average()
        val meanLength = beats.map { it.lengthMs }.average().coerceAtLeast(1.0)
        val weight = beats.associate { it.syllable to (it.peakDb - meanPeak) / PEAK_DB + (it.lengthMs - meanLength) / meanLength * LENGTH }
        val top = weight.maxByOrNull { it.value } ?: return null
        if (top.key == expected) return expected
        if (top.value - (weight[expected] ?: 0.0) < CLEAR) return null
        return top.key
    }

    /** How far either side of a vowel's moment its syllable is looked for. */
    private const val REACH_MS = 160
    private const val HELD_DB = 6f
    /** A syllable this many decibels louder than the word's average counts as one step more prominent. */
    private const val PEAK_DB = 3.0
    /** A syllable held twice the average length counts as this many steps more prominent. */
    private const val LENGTH = 1.5
    /** How far another syllable has to outweigh the native one before the stress is called misplaced. */
    private const val CLEAR = 1.0
}
