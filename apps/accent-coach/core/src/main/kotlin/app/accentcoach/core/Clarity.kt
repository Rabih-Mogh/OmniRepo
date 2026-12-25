package app.accentcoach.core

/** How much a sound that didn't come out native matters. */
enum class Slip {
    /** Native. */
    NONE,
    /** Understood all the same: a foreign version of the sound, heard as that sound. */
    ACCENT,
    /** Unclear: a sound left out, a vowel added, or another sound that makes another word. */
    CLARITY,
}

/**
 * Tells what makes speech hard to follow from what only makes it sound foreign. Speech
 * is clear when every sound of every word is there and none has turned into another
 * that changes the word. A sound that is merely not the native one (a flat "e" for the
 * "ay" glide, a rolled R, "t" or "s" for TH) is a matter of accent: listeners take it
 * for the sound that was meant.
 */
object Clarity {

    fun slip(p: PhonemeResult): Slip = slip(p.expected, p.heard, p.verdict)

    fun slip(expected: String?, heard: String?, verdict: Verdict): Slip = when (verdict) {
        Verdict.OK -> Slip.NONE
        Verdict.CLOSE, Verdict.EXTRA -> Slip.ACCENT
        Verdict.MISSING -> Slip.CLARITY
        // Without a native sound it stands for, it is a vowel slipped in after a consonant.
        Verdict.WRONG -> if (expected != null && heard in (UNDERSTOOD[expected] ?: emptySet())) Slip.ACCENT else Slip.CLARITY
    }

    /** 0..100: how much of what was to be said came out clear. An added vowel costs half a sound. */
    fun score(words: List<WordResult>): Int {
        val all = words.flatMap { it.phonemes }
        val due = all.count { it.expected != null }
        if (due == 0) return 0
        val points = all.sumOf {
            when {
                it.expected == null -> if (slip(it) == Slip.CLARITY) -0.5 else 0.0
                slip(it) == Slip.CLARITY -> 0.0
                else -> 1.0
            }
        }
        return (100 * points / due).coerceIn(0.0, 100.0).toInt()
    }

    /**
     * Sounds heard in place of the native one that listeners still take for it. These
     * are the substitutions that studies of English between non-native speakers find do
     * not get in the way of being understood: the two THs, and the R however it is made.
     */
    private val UNDERSTOOD: Map<String, Set<String>> = mapOf(
        "θ" to setOf("t", "s", "f", "t̪"),
        "ð" to setOf("d", "z", "v", "d̪"),
        "ɹ" to setOf("r", "ɾ", "ʁ", "ʀ"),
    )
}

/**
 * Tells when someone has stopped speaking, from how loud each moment of a recording
 * is: once a voice has been heard, [quietMs] of quiet ends it. The room's own noise is
 * taken as the quietest moment so far.
 */
class EndPointer(private val quietMs: Int, private val stepMs: Int = 50) {
    private var floor = Float.MAX_VALUE
    private var spoke = false
    private var quiet = 0

    /** Takes the loudness (0..1) of the latest [stepMs]; true once speech has been heard and then enough quiet. */
    fun heard(level: Float): Boolean {
        floor = minOf(floor, level)
        if (level > maxOf(VOICE, floor * 4)) {
            spoke = true
            quiet = 0
        } else if (spoke) {
            quiet += stepMs
        }
        return spoke && quiet >= quietMs
    }

    private companion object {
        /** Nothing quieter than this is a voice, however quiet the room. */
        const val VOICE = 0.04f
    }
}
