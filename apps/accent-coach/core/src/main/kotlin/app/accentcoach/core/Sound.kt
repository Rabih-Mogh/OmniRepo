package app.accentcoach.core

import kotlin.math.log10
import kotlin.math.sqrt

/** How loud a recording is, in decibels, every [stepMs] milliseconds. */
class Loudness(val db: FloatArray, val stepMs: Int = STEP_MS) {

    val peak: Float = db.maxOrNull() ?: SILENT

    fun at(ms: Int): Float = db.getOrElse(ms / stepMs) { SILENT }

    /** The step, between [fromMs] and [toMs], at which it is loudest. */
    fun loudest(fromMs: Int, toMs: Int): Int {
        val from = (fromMs / stepMs).coerceIn(0, (db.size - 1).coerceAtLeast(0))
        val to = (toMs / stepMs).coerceIn(from, (db.size - 1).coerceAtLeast(from))
        return (from..to).maxByOrNull { db.getOrElse(it) { SILENT } } ?: from
    }

    companion object {
        const val STEP_MS = 10
        const val SILENT = -100f

        /** Of [audio] (samples in -1..1 at [rate] a second), smoothed over three steps. */
        fun of(audio: FloatArray, rate: Int = 16_000): Loudness {
            val step = rate * STEP_MS / 1000
            val raw = FloatArray(audio.size / step) { f ->
                var sum = 0.0
                for (i in f * step until (f + 1) * step) sum += audio[i] * audio[i]
                (20 * log10(sqrt(sum / step) + 1e-5)).toFloat()
            }
            return Loudness(FloatArray(raw.size) { f ->
                val around = (f - 1).coerceAtLeast(0)..(f + 1).coerceAtMost(raw.lastIndex)
                around.sumOf { raw[it].toDouble() }.toFloat() / around.count()
            })
        }
    }
}

/** Where to cut a long recording so that each piece is short enough to be heard in one go. */
object Pieces {

    /**
     * The samples at which to cut [audio]: none if it is at most [longest] seconds, else
     * at the quietest tenth of a second in the last third of each piece, so that a cut
     * falls between words where it can.
     */
    fun cuts(audio: FloatArray, rate: Int = 16_000, longest: Int = 12): List<Int> {
        val cuts = mutableListOf<Int>()
        val window = rate / 10
        var from = 0
        while (audio.size - from > longest * rate) {
            val lo = from + longest * rate * 2 / 3
            val hi = from + longest * rate - window
            var best = lo
            var bestSum = Double.MAX_VALUE
            var at = lo
            while (at <= hi) {
                var sum = 0.0
                for (i in at until at + window) sum += audio[i] * audio[i]
                if (sum < bestSum) {
                    bestSum = sum
                    best = at
                }
                at += window / 2
            }
            from = best + window / 2
            cuts += from
        }
        return cuts
    }
}
