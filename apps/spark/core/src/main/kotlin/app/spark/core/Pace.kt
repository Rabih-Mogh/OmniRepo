package app.spark.core

import kotlin.math.exp

/**
 * How far along the writing of a pack is, for a bar to show. The work is a few stages, each
 * a stretch of the bar. Most of the time goes on waiting for a model's whole answer, which
 * arrives all at once, so inside a stage the bar moves on the clock: quickly at first, then
 * ever slower, never reaching the stage's end until the answer is in.
 */
object Pace {

    /** A stage of the work: the stretch of the bar it fills, and the seconds it usually takes. */
    enum class Stage(val from: Double, val to: Double, val usual: Int) {
        NEWS(0.0, 0.03, 5),
        PATHS(0.03, 0.05, 15),
        REELS(0.05, 0.3, 45),
        REELS_CHECK(0.3, 0.38, 20),
        REELS_AGAIN(0.38, 0.47, 50),
        LESSONS(0.47, 0.71, 60),
        LESSONS_CHECK(0.71, 0.79, 25),
        LESSONS_AGAIN(0.79, 0.93, 60),
        PICTURES(0.93, 0.99, 6),
    }

    // The most of a stage's stretch that waiting alone can fill.
    private const val SHORT = 0.97

    /** How full the bar is, 0 to 1, when [stage] has been going for [waited] milliseconds. */
    fun share(stage: Stage, waited: Long): Double {
        val along = minOf(SHORT, 1 - exp(-maxOf(0L, waited) / (stage.usual * 1000.0)))
        return stage.from + (stage.to - stage.from) * along
    }
}
