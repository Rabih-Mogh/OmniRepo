package app.recitation.core

import kotlin.math.exp

/**
 * A recitation as the tajweed model heard it, written in the Quran phonetic script: one
 * symbol for every sound, a long vowel written once for every count it was held, and
 * signs of their own for a hidden nun (ں), a nun turned to a mim (۾) and the echo of a
 * qalqalah (ڇ).
 *
 * [symbols] is the script, a character a sound. [sureness] is how sure the model was of
 * each (0..1). [times] says when each began, in seconds from the start of the sound, and
 * has one more entry than there are symbols: when the last one ended. [rivals] is, for a
 * letter that has a twin made close to it (ت and ط, ك and ق: see [TWINS]), the chance the
 * model gave the twin at that same moment: how near it came to hearing the other one.
 * Empty where that wasn't kept.
 *
 * [nuns] and [frames] are kept for [clearNun]: for each symbol, the log of the chance the
 * model gave a clear ن summed over the frames from where the symbol began to where the
 * next one did, and how many frames those were. Empty where they weren't kept.
 *
 * [weights] is whether each sound was said heavy or light, as the model's own output for
 * that has it ([HEAVY], [LIGHT], or [UNSAID] where it said nothing near that sound). Empty
 * where the model that heard it has no such output.
 */
class HeardScript(
    val symbols: String, val sureness: FloatArray, val times: FloatArray, val rivals: FloatArray = FloatArray(0),
    internal val nuns: FloatArray = FloatArray(0), internal val frames: IntArray = IntArray(0),
    val weights: ByteArray = ByteArray(0),
) {

    /** Whether the model said symbol [i] was light: false where it said heavy, said nothing, or has no word on weight at all. */
    fun light(i: Int): Boolean = weights.size == symbols.length && i in weights.indices && weights[i] == LIGHT

    /**
     * How near the model came to hearing a clear ن over the symbols from [from] until
     * [until]: the log of the chance it gave one, averaged over every frame from where the
     * first of them began to where the symbol after the last began. Where the model wrote
     * a hidden nun that chance is next to nothing either way, but less so when the nun was
     * in truth said clearly. NaN where it wasn't kept.
     */
    fun clearNun(from: Int, until: Int): Float {
        if (nuns.size != symbols.length || frames.size != symbols.length || from < 0 || until > symbols.length || from >= until) return Float.NaN
        var sum = 0f
        var count = 0
        for (i in from until until) {
            sum += nuns[i]
            count += frames[i]
        }
        return if (count == 0) Float.NaN else sum / count
    }

    companion object {
        /** The script's symbols in the model's own order; the model's first output, before these, is "nothing here". */
        const val ALPHABET = "ءبتثجحخدذرزسشصضطظعغفقكلمنهوياۦۥَُِ۪ـٲڇں۾ؙۜ"

        /** The pairs of letters made close to each other, which a listener, and the model, most easily takes for one another. */
        val TWINS = listOf("صس", "ضد", "طت", "ظذ", "قك", "حه", "عء")

        /** The twin of [letter]; null if it has none. */
        fun twinOf(letter: Char): Char? = TWINS.firstOrNull { letter in it }?.let { if (it[0] == letter) it[1] else it[0] }

        /** What [weights] holds for a sound: nothing said of it, said heavy, said light. */
        const val UNSAID: Byte = 0
        const val HEAVY: Byte = 1
        const val LIGHT: Byte = 2

        /** How many scores the model's output on weight has for a frame: nothing, heavy, light, slightly heavy. */
        const val WEIGHT_WIDTH = 4

        /** How far, in frames, from where a sound begins the model's word on its weight may stand and still be about it. */
        private const val WEIGHT_NEAR = 6

        /** The model gives a row of scores every 20 ms. */
        const val FRAME_SECONDS = 0.02f

        /** The silence put before and after the sound the model is given, as its training clips had: 0.4 s. */
        const val LEAD_SAMPLES = 6_400

        /**
         * Reads the model's answer: [scores] holds, for each of [frames] frames, the log of
         * the chance of "nothing" and then of each symbol. The likeliest at each frame is
         * taken, a symbol held over several frames counts once, and "nothing" is dropped.
         *
         * [weight], where the model has that output, holds for each frame its scores for
         * nothing, heavy, light and slightly heavy ([WEIGHT_WIDTH] of them). It is read as
         * the symbols are: the likeliest at each frame, one held over several frames
         * counting once. A sound's weight is what was written nearest to where the sound
         * begins, if that is within a few frames of it; slightly heavy counts as heavy.
         */
        fun read(scores: FloatArray, frames: Int, weight: FloatArray? = null): HeardScript {
            val width = ALPHABET.length + 1
            require(scores.size >= frames * width) { "too few scores" }
            val symbols = StringBuilder()
            val sureness = ArrayList<Float>()
            val times = ArrayList<Float>()
            val rivals = ArrayList<Float>()
            val nuns = ArrayList<Float>()
            val held = ArrayList<Int>()
            val began = ArrayList<Int>() // the frame each symbol begins at
            val nun = ALPHABET.indexOf('ن') + 1
            val lead = LEAD_SAMPLES / Mel.SAMPLE_RATE.toFloat()
            var previous = 0
            var lastSounding = -1
            for (t in 0 until frames) {
                var best = 0
                for (v in 1 until width) if (scores[t * width + v] > scores[t * width + best]) best = v
                if (best != 0) lastSounding = t
                if (best != previous && best != 0) {
                    symbols.append(ALPHABET[best - 1])
                    sureness += exp(scores[t * width + best])
                    rivals += twinOf(ALPHABET[best - 1])?.let { exp(scores[t * width + ALPHABET.indexOf(it) + 1]) } ?: 0f
                    times += (t + 0.5f) * FRAME_SECONDS - lead
                    nuns += 0f
                    held += 0
                    began += t
                }
                // Every frame belongs to the symbol last begun, the quiet ones after it too.
                if (nuns.isNotEmpty()) {
                    nuns[nuns.lastIndex] = nuns.last() + scores[t * width + nun]
                    held[held.lastIndex] = held.last() + 1
                }
                previous = best
            }
            times += if (lastSounding >= 0) (lastSounding + 1) * FRAME_SECONDS - lead else 0f
            return HeardScript(
                symbols.toString(), sureness.toFloatArray(), times.toFloatArray(), rivals.toFloatArray(), nuns.toFloatArray(), held.toIntArray(),
                if (weight != null && weight.size >= frames * WEIGHT_WIDTH) weights(weight, frames, began) else ByteArray(0),
            )
        }

        /** The weight of each sound that begins at one of the frames [began], read from the model's [weight] scores. */
        private fun weights(weight: FloatArray, frames: Int, began: List<Int>): ByteArray {
            // What it wrote, and at which frame: "nothing" dropped, one held over several frames once.
            val written = ArrayList<Int>()
            val at = ArrayList<Int>()
            var previous = 0
            for (t in 0 until frames) {
                var best = 0
                for (v in 1 until WEIGHT_WIDTH) if (weight[t * WEIGHT_WIDTH + v] > weight[t * WEIGHT_WIDTH + best]) best = v
                if (best != previous && best != 0) {
                    written += best
                    at += t
                }
                previous = best
            }
            var k = 0
            return ByteArray(began.size) { i ->
                val t = began[i]
                // The nearest one written; they are in order, so the search carries on from the last.
                while (k + 1 < at.size && kotlin.math.abs(at[k + 1] - t) <= kotlin.math.abs(at[k] - t)) k++
                when {
                    at.isEmpty() || kotlin.math.abs(at[k] - t) > WEIGHT_NEAR -> UNSAID
                    written[k] == 2 -> LIGHT
                    else -> HEAVY
                }
            }
        }
    }
}
