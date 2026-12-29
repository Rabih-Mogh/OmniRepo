package app.recitation.core

/**
 * Where the light is in a word as it is recited. It stands only on sounds that are said:
 * a letter that is written and not sounded ([quiet]) is walked over on the way from the
 * sound before it to the one after. [sounds] are the word's, in order (see
 * [WordTiming.sounds]).
 */
class Walk(val sounds: List<Sounded>, private val quiet: BooleanArray) {

    /** The word's last sound that is said, or -1: where the light stands when the word is done. */
    val lastSaid: Int = sounds.indices.lastOrNull { !quiet[it] } ?: -1

    /** The word's first sound that is said, or -1: where the light comes in from the word before. */
    val firstSaid: Int = sounds.indices.firstOrNull { !quiet[it] } ?: -1

    /** What the word after this one needs to take the light from it: its last said sound, and when its last sound of all ends. */
    val leaving: Neighbour? = if (lastSaid < 0) null else Neighbour(sounds[lastSaid], sounds.last().endMs)

    /** What the word before this one needs to pass the light to it: its first said sound, and when its first sound of all begins. */
    val entering: Neighbour? = if (firstSaid < 0) null else Neighbour(sounds[firstSaid], sounds.first().startMs)

    /**
     * The light at [ms]: which sound it is on or on its way to, and where it set out from.
     * [before] is the word before this one's [leaving] and [after] the word after's
     * [entering], where the light can pass between them and this word (they stand in one
     * row); null where it can't. The light then walks in from the word before and out to
     * the word after instead of going out and coming on, unless the reciter takes a
     * breath between the two. Null if no sound of the word is said.
     */
    fun at(ms: Int, before: Neighbour? = null, after: Neighbour? = null): Step? {
        if (lastSaid < 0) return null
        var current = 0
        while (current + 1 < sounds.size && sounds[current + 1].startMs <= ms) current++
        // On a letter that isn't said the light is already on its way to the next that is.
        val next = (current until sounds.size).firstOrNull { !quiet[it] }
        if (next == null || (next == lastSaid && ms >= sounds[lastSaid].endMs)) {
            // Past the word's last said sound: on to the next word's first, or it stays where it is.
            val last = sounds[lastSaid]
            if (after == null || ms < last.endMs || after.edgeMs - sounds.last().endMs > BREATH_MS) return standing(lastSaid, ms)
            return step(Step.WORD_AFTER, lastSaid, last, after.sound, far = true, unsaid = sounds.last().endMs - last.endMs + after.sound.startMs - after.edgeMs, ms = ms)
        }
        val origin = (0 until next).lastOrNull { !quiet[it] }
        val sound = sounds[next]
        return when {
            origin != null -> step(next, origin, sounds[origin], sound, far = next - origin > 1, unsaid = sound.startMs - sounds[origin].endMs, ms = ms)
            before != null && sounds.first().startMs - before.edgeMs <= BREATH_MS ->
                step(next, Step.WORD_BEFORE, before.sound, sound, far = true, unsaid = before.edgeMs - before.sound.endMs + sound.startMs - sounds.first().startMs, ms = ms)
            else -> standing(next, ms)
        }
    }

    private fun standing(on: Int, ms: Int): Step {
        val sound = sounds[on]
        return Step(on, Step.NOWHERE, false, sound.startMs.toFloat(), sound.startMs.toFloat(), fractionOf(sound, ms), maxOf(0, ms - sound.startMs), ms)
    }

    /**
     * From sound [origin] to sound [sound]. It sets out as the one ends, a quarter of a
     * second before the other at the earliest, and takes longer to reach a long sound, or
     * one across a gap. [unsaid] is how long the letters between the two that are written
     * and not said are given, in ms: a letter merged into the next word's doubled first
     * letter is given the time that letter is held for, and the light doesn't wait that
     * out on the letter before. It goes over the merged letter as the hold begins.
     */
    private fun step(to: Int, from: Int, origin: Sounded, sound: Sounded, far: Boolean, unsaid: Int, ms: Int): Step {
        val over = unsaid.coerceAtLeast(0)
        val setOut = maxOf(minOf(origin.endMs, sound.startMs), sound.startMs - EARLIEST_MS - over)
        val span = (0.55f * sound.ms).coerceIn(SHORTEST_STEP_MS, if (far) LONGEST_FAR_STEP_MS else LONGEST_STEP_MS)
        val arrives = maxOf(sound.startMs - over, setOut) + span
        return Step(to, from, far, setOut.toFloat(), arrives, if (to >= 0) fractionOf(sound, ms) else 0f, if (to >= 0) maxOf(0, ms - sound.startMs) else 0, ms)
    }

    private fun fractionOf(sound: Sounded, ms: Int): Float = if (sound.ms <= 0) 1f else ((ms - sound.startMs).toFloat() / sound.ms).coerceIn(0f, 1f)

    companion object {
        const val SHORTEST_STEP_MS = 70f
        const val LONGEST_STEP_MS = 170f
        const val LONGEST_FAR_STEP_MS = 210f

        /** How long before a sound begins the light may set out for it. */
        const val EARLIEST_MS = 250

        /** A wait between two words longer than this is a breath: the light doesn't cross it. */
        const val BREATH_MS = 300

        /** What a count is taken to last where the recitation doesn't say. */
        const val USUAL_COUNT_MS = 230

        /**
         * How long one count lasts in a verse, in ms: the middle length of its plain sounds,
         * which are a letter and its short vowel. [words] are the verse's words' sounds and
         * [marks] their rules; a sound under a rule, and each word's last sound, which a
         * breath may follow, are left out. [USUAL_COUNT_MS] where there are too few to tell.
         */
        fun countMs(words: List<List<Sounded>>, marks: List<List<Mark>>): Int {
            val plain = ArrayList<Int>()
            for ((w, sounds) in words.withIndex()) {
                val rules = marks.getOrNull(w).orEmpty()
                for (sound in sounds.dropLast(1)) {
                    if (sound.ms > 0 && rules.none { it.from < sound.to && sound.from < it.to }) plain += sound.ms
                }
            }
            if (plain.size < 3) return USUAL_COUNT_MS
            plain.sort()
            return plain[plain.size / 2].coerceIn(120, 450)
        }

        /**
         * How many counts a long vowel under [rule] is shown as held for. One that must be
         * drawn out has its own count: six (madd lazim) or four (madd muttasil). One that
         * may be drawn out to two, four or six is shown by how long it was held, [heldMs],
         * at [countMs] a count: the nearest of the three. A natural long vowel has two.
         */
        fun counts(rule: Rule, heldMs: Int, countMs: Int): Int = when (rule.family) {
            Family.MADD_LAZIM -> 6
            Family.MADD_WAJIB -> 4
            Family.MADD_JAIZ -> {
                val held = heldMs.toFloat() / countMs.coerceAtLeast(1)
                if (held < 3f) 2 else if (held < 5f) 4 else 6
            }
            else -> 2
        }
    }
}

/** A said sound of a neighbouring word, and when that word's nearer end is: see [Walk.leaving] and [Walk.entering]. */
data class Neighbour(val sound: Sounded, val edgeMs: Int)

/**
 * See [Walk.at]. The light is on its way to sound [to] of the word, or on it, from sound
 * [from]. [to] may be [WORD_AFTER]: it is leaving for the first letter of the next word.
 * [from] may be [WORD_BEFORE] (the last letter of the word before) or [NOWHERE] (it stands
 * where it is, or comes on there). [far]: it has a gap or a letter that isn't said to
 * cross. [fraction] and [sinceMs] are how far through sound [to] the reciter is.
 */
data class Step(
    val to: Int, val from: Int, val far: Boolean, val setOutMs: Float, val arrivesMs: Float, val fraction: Float, val sinceMs: Int, val ms: Int,
) {
    /** How far along the way the light is: 0 where it set out, 1 once it has arrived. */
    val walk: Float get() = walkAt(ms)

    /** The same a moment ago or ahead, on the same step: for a wake behind the light. */
    fun walkAt(ms: Int): Float {
        if (from == NOWHERE || arrivesMs <= setOutMs) return 1f
        val x = ((ms - setOutMs) / (arrivesMs - setOutMs)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    companion object {
        const val WORD_BEFORE = -1
        const val NOWHERE = -2
        const val WORD_AFTER = -3
    }
}
