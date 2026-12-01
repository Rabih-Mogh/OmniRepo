package app.recitation.core

/**
 * The same recitation given to the model a second time, played a little faster, to stand
 * its remarks about the wording on (see [Corrections.confirmed]).
 *
 * What the model writes is not steady: shift a learner's clip by a hundredth of a second,
 * or play it a few parts in a hundred faster, and a third of its remarks about the wording
 * (a sound left out, a letter or a vowel said for another, a long vowel not lengthened)
 * come out differently, where its remarks about a rule of tajweed hardly move. A remark
 * that a second hearing doesn't make was most often the model's own. Measured on 159
 * clips of learners: with a second hearing a tenth faster, the words their teachers
 * passed that are remarked on fall by more than half again, and of the mistakes their
 * teachers found it names four in a hundred fewer.
 */
object SecondHearing {
    /** How much faster the second hearing is played: a tenth. Of the speeds tried, from a twelfth slower to a seventh faster, the one that left fewest false remarks. */
    const val FASTER = 1.1f

    /** [sound] played [by] times as fast: every sample taken from between the two it falls among. */
    fun sound(sound: FloatArray, by: Float = FASTER): FloatArray {
        if (sound.isEmpty()) return sound
        val out = FloatArray((sound.size / by).toInt())
        for (i in out.indices) {
            val at = i * by.toDouble()
            val a = at.toInt().coerceAtMost(sound.size - 1)
            val b = (a + 1).coerceAtMost(sound.size - 1)
            val part = (at - a).toFloat()
            out[i] = sound[a] + (sound[b] - sound[a]) * part
        }
        return out
    }
}
