package app.recitation.core

/**
 * Which verses of a recording have been listened to through, told from where the player
 * is from moment to moment.
 *
 * A verse is heard once the recitation has played, unbroken, from its first word to its
 * end: where the next verse begins, or, for a surah's last, where its last sound begins or
 * the recording runs out. Being in a verse is not hearing it: one that playing began in the middle of, one
 * left before its end, and one jumped over are not heard. So a verse is told as heard only
 * after the fact, when it has been.
 *
 * Playing that is paused and taken up again where it stopped is still unbroken; taken up
 * anywhere else, it begins again from there. The player is asked where it is a few times a
 * second, so both ends of a verse have [EDGE_MS] to spare: a verse played from the moment
 * its first word began, to the moment the player was stopped at its end and sent back to
 * say it again, has been heard.
 *
 * A surah's last verse has no verse after it to end at, and a recording can run out, and
 * the player go on to the next one, between two askings: so when the recording runs out
 * the player's owner says so ([ranOut]), and the last verse is heard by that.
 */
class PlayedThrough {
    /** Where the unbroken stretch of playing began and how far it has got, in ms; -1 before there is one. */
    private var from = -1
    private var to = -1

    /** Whether playing has stopped since the player was last asked: what comes next goes on only from where it stopped. */
    private var held = false

    /** The verses of the stretch already told of. */
    private val told = HashSet<Int>()

    /**
     * The player is sounding at [ms], [since] ms after it was last asked, at [speed] times
     * the recording's own pace; [whole] is how long the recording is, where that is known.
     * Gives the verses (counted from 0) that have now been played through and were not
     * told of before in this stretch.
     */
    fun at(ms: Int, since: Long, speed: Float, timings: Timings, whole: Int = -1): List<Int> {
        val unbroken = to >= 0 && if (held) ms - to in -EDGE_MS..EDGE_MS else ms >= to && ms - to <= since * speed * 1.5f + 300
        if (!unbroken) {
            from = ms
            told.clear()
        }
        to = ms
        held = false
        val out = ArrayList<Int>()
        // From the last verse back, so each verse's end is at hand: the first word placed after it.
        var after = if (timings.complete) LAST else UNKNOWN
        for (v in timings.verses.indices.reversed()) {
            val words = timings.verses[v]
            val start = words.firstOrNull()?.startMs ?: continue
            // The surah's last verse ends once its last sound has begun, or with the recording.
            val end = if (after != LAST) after else (lastSound(words) + EDGE_MS).let { if (whole > 0) minOf(it, whole) else it }
            after = start
            // A verse the listening hasn't got past yet has no end to go by, yet.
            if (end == UNKNOWN) continue
            if (from <= start + EDGE_MS && to >= end - EDGE_MS && told.add(v)) out += v
        }
        return out.sorted()
    }

    /**
     * The recording ran out while it was playing, of itself: the player reached its end and
     * stopped there, or went on to the next recording. Gives the surah's last verse if it
     * has now been played through and was not told of before: playing had begun by its
     * first word and was in it when last asked. (Until 1.171 the last verse was told of only
     * if the player happened to be asked in the recording's last moments, and was otherwise
     * never marked.)
     */
    fun ranOut(timings: Timings): List<Int> {
        if (!timings.complete || to < 0) return emptyList()
        val last = timings.verses.indexOfLast { it.isNotEmpty() }
        if (last < 0) return emptyList()
        val start = timings.verses[last].first().startMs
        return if (from <= start + EDGE_MS && to >= start && told.add(last)) listOf(last) else emptyList()
    }

    private fun lastSound(words: List<WordTiming>): Int = words.last().letters.lastOrNull() ?: words.last().startMs

    /** Playing has stopped where it last was. */
    fun paused() {
        held = true
    }

    /** The recitation was moved to another place by hand: what is played next is a new stretch. */
    fun moved() {
        from = -1
        to = -1
        held = false
        told.clear()
    }

    companion object {
        /** How close to a verse's first word playing must have begun, and how close to its end it must have got, in ms. */
        const val EDGE_MS = 600

        private const val UNKNOWN = Int.MIN_VALUE
        private const val LAST = Int.MAX_VALUE
    }
}
