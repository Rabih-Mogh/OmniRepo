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
 */
class HeardScript(
    val symbols: String, val sureness: FloatArray, val times: FloatArray, val rivals: FloatArray = FloatArray(0),
    internal val nuns: FloatArray = FloatArray(0), internal val frames: IntArray = IntArray(0),
) {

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

        /** The model gives a row of scores every 20 ms. */
        const val FRAME_SECONDS = 0.02f

        /** The silence put before and after the sound the model is given, as its training clips had: 0.4 s. */
        const val LEAD_SAMPLES = 6_400

        /**
         * Reads the model's answer: [scores] holds, for each of [frames] frames, the log of
         * the chance of "nothing" and then of each symbol. The likeliest at each frame is
         * taken, a symbol held over several frames counts once, and "nothing" is dropped.
         */
        fun read(scores: FloatArray, frames: Int): HeardScript {
            val width = ALPHABET.length + 1
            require(scores.size >= frames * width) { "too few scores" }
            val symbols = StringBuilder()
            val sureness = ArrayList<Float>()
            val times = ArrayList<Float>()
            val rivals = ArrayList<Float>()
            val nuns = ArrayList<Float>()
            val held = ArrayList<Int>()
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
                }
                // Every frame belongs to the symbol last begun, the quiet ones after it too.
                if (nuns.isNotEmpty()) {
                    nuns[nuns.lastIndex] = nuns.last() + scores[t * width + nun]
                    held[held.lastIndex] = held.last() + 1
                }
                previous = best
            }
            times += if (lastSounding >= 0) (lastSounding + 1) * FRAME_SECONDS - lead else 0f
            return HeardScript(symbols.toString(), sureness.toFloatArray(), times.toFloatArray(), rivals.toFloatArray(), nuns.toFloatArray(), held.toIntArray())
        }
    }
}
