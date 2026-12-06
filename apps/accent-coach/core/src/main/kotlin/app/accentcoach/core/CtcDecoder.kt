package app.accentcoach.core

import kotlin.math.exp

/**
 * A phoneme the recogniser heard, and the audio time it was heard at. [sure] is how
 * likely it held that phoneme to be (0..1). [other] is the phoneme it held next most
 * likely over the same stretch, and [otherSure] how likely.
 */
data class HeardPhoneme(
    val symbol: String,
    val timeMs: Int,
    val sure: Float = 1f,
    val other: String? = null,
    val otherSure: Float = 0f,
) {
    /** The other phoneme, when the recogniser was in real doubt between the two. */
    val doubt: String? get() = other?.takeIf { otherSure >= DOUBT && otherSure >= sure * DOUBT_SHARE }

    private companion object {
        const val DOUBT = 0.15f
        const val DOUBT_SHARE = 0.3f
    }
}

/**
 * Turns the recogniser's per-frame scores into phonemes (greedy CTC): take the best
 * token in every frame, merge repeats, and drop blanks and special tokens.
 */
class CtcDecoder(private val vocab: List<String>, private val msPerFrame: Int = 20) {

    private val blank = vocab.indexOf("<pad>").coerceAtLeast(0)
    private val skip = vocab.withIndex().filter { (_, t) -> t.startsWith("<") || t.isBlank() }.map { it.index }.toSet()

    /** [logits] is frames × vocabulary, row after row. */
    fun decode(logits: FloatArray, frames: Int): List<HeardPhoneme> {
        val size = vocab.size
        require(logits.size >= frames * size) { "expected $frames×$size scores, got ${logits.size}" }
        val out = mutableListOf<HeardPhoneme>()
        var previous = blank
        for (f in 0 until frames) {
            val row = f * size
            val best = best(logits, row, size, except = -1)
            if (best != blank && best !in skip) {
                // Scores into likelihoods, for this frame only.
                val top = logits[row + best]
                var sum = 0.0
                for (v in 0 until size) sum += exp((logits[row + v] - top).toDouble())
                val sure = (1.0 / sum).toFloat()
                val second = runnerUp(logits, row, size, best)
                val secondSure = if (second < 0) 0f else (exp((logits[row + second] - top).toDouble()) / sum).toFloat()
                val last = out.lastOrNull()
                if (best != previous) {
                    out += HeardPhoneme(vocab[best], f * msPerFrame, sure, second.takeIf { it >= 0 }?.let { vocab[it] }, secondSure)
                } else if (last != null && secondSure > last.otherSure) {
                    // The same phoneme carried on: keep the strongest doubt there was about it.
                    out[out.lastIndex] = last.copy(other = vocab[second], otherSure = secondSure)
                }
            }
            previous = best
        }
        return out
    }

    private fun best(logits: FloatArray, row: Int, size: Int, except: Int): Int {
        var best = 0
        var bestScore = Float.NEGATIVE_INFINITY
        for (v in 0 until size) {
            if (v == except) continue
            val score = logits[row + v]
            if (score > bestScore) {
                bestScore = score
                best = v
            }
        }
        return best
    }

    /** The likeliest real phoneme in the frame other than [best]; -1 if there is none. */
    private fun runnerUp(logits: FloatArray, row: Int, size: Int, best: Int): Int {
        var second = -1
        var secondScore = Float.NEGATIVE_INFINITY
        for (v in 0 until size) {
            if (v == best || v == blank || v in skip) continue
            val score = logits[row + v]
            if (score > secondScore) {
                secondScore = score
                second = v
            }
        }
        return second
    }
}
