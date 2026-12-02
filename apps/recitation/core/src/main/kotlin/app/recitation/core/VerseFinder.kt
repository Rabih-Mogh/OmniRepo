package app.recitation.core

/**
 * Says which verse of the Quran a reader recited, from what the model heard: for going to
 * a verse by saying it and not by looking it up.
 *
 * Every verse, as it sounds said in one breath, is laid end to end in one run of sounds
 * (some three quarters of a million). The last sounds heard are looked for in it, wherever
 * they fit with the fewest changes ([Edits.within]), and the verse they end in is the one
 * recited. The last, not the first: a reader may begin with «أعوذ بالله» and the basmala,
 * which are no verse of the surah they go on to, and a long verse may be said in part. A
 * long tail is tried first, which few places in the Quran fit; where it doesn't fit (the
 * verse is shorter than that, and what came before it was the basmala) shorter ones are.
 * A verse that stands in several places is found where it first stands.
 */
class VerseFinder(surahs: Map<Int, List<List<WordForms>>>) {
    /** Verse [verse] of surah [surah], both counted from 1. */
    data class Found(val surah: Int, val verse: Int)

    private val whole: String
    private val ends: IntArray // where each verse ends in the run
    private val surahOf: IntArray
    private val verseOf: IntArray

    init {
        val run = StringBuilder()
        val ends = ArrayList<Int>()
        val surahOf = ArrayList<Int>()
        val verseOf = ArrayList<Int>()
        for ((surah, verses) in surahs.toSortedMap()) {
            for ((v, verse) in verses.withIndex()) {
                if (verse.isEmpty()) continue
                run.append(Expected.breath(verse, 0, verse.size).script)
                ends += run.length
                surahOf += surah
                verseOf += v + 1
            }
        }
        whole = run.toString()
        this.ends = ends.toIntArray()
        this.surahOf = surahOf.toIntArray()
        this.verseOf = verseOf.toIntArray()
    }

    /** How many verses it knows. */
    val verses: Int get() = ends.size

    /** The verse the reader was reciting at the end of [heard] (the model's script of it); null if nothing in the Quran sounds enough like it. */
    fun find(heard: String): Found? {
        for (length in TAILS) {
            if (heard.length < length && length != TAILS.last()) continue
            val tail = heard.takeLast(length)
            if (tail.length < LEAST) return null
            val found = Edits.within(whole, tail) ?: return null
            if (found.cost > FIT * tail.length) continue
            // The verse that holds the last sound of it.
            var lo = 0
            var hi = ends.size - 1
            while (lo < hi) {
                val mid = (lo + hi) / 2
                if (ends[mid] >= found.until) hi = mid else lo = mid + 1
            }
            return Found(surahOf[lo], verseOf[lo])
        }
        return null
    }

    private companion object {
        /** How many of the last sounds heard are looked for, the longest first: from eight or nine words down to two or three. */
        val TAILS = intArrayOf(64, 40, 24, 14)

        /** The fewest sounds a verse is looked for with. */
        const val LEAST = 10

        /** How much of what was heard may differ from the verse for it to be taken for it: a sound in four. */
        const val FIT = 0.25f
    }
}
