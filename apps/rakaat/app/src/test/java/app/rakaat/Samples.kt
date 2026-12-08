package app.rakaat

import app.rakaat.core.Figure
import app.rakaat.core.Rakaa
import app.rakaat.core.Ruku
import app.rakaat.core.Spot
import app.rakaat.data.Prayer
import kotlin.math.cos
import kotlin.math.sin

/** Prayers made up for the tests, as the camera might have measured them. */
object Samples {
    /** A ruku with the shoulders [tilt] degrees above level and the knees bent [bend] degrees. */
    fun ruku(tilt: Float = 3f, bend: Float = 4f, head: Float = 8f, reach: Float = 0.15f, holdMs: Long = 2300): Ruku {
        fun rad(deg: Float) = Math.toRadians(deg.toDouble())
        val half = rad(bend / 2)
        val knee = Spot((0.83 * sin(half)).toFloat(), (0.83 * cos(half)).toFloat())
        val hip = Spot((knee.x - 0.83 * sin(half) - 0.1).toFloat(), (knee.y + 0.83 * cos(half)).toFloat())
        val shoulder = Spot((hip.x + cos(rad(tilt))).toFloat(), (hip.y + sin(rad(tilt))).toFloat())
        val ear = Spot((shoulder.x + 0.42 * cos(rad(tilt - head))).toFloat(), (shoulder.y + 0.42 * sin(rad(tilt - head))).toFloat())
        val wrist = if (reach < 0.6f) Spot(knee.x + 0.07f, knee.y + 0.07f) else Spot(shoulder.x, shoulder.y - 1.1f)
        val elbow = Spot((shoulder.x + wrist.x) / 2, (shoulder.y + wrist.y) / 2 - 0.1f)
        return Ruku(tilt, 180f - bend, head, reach, holdMs, Figure(ear, shoulder, elbow, wrist, hip, knee, Spot(0f, 0f), Spot(0.41f, -0.1f)))
    }

    private val good = Rakaa(ruku(), rose = true, sujud = listOf(2400, 2100), sat = true)

    /** Four rakaat: one with nothing to note, and three with something. */
    fun four(startedAt: Long) = Prayer(
        startedAt = startedAt,
        lengthMs = 6 * 60_000L + 20_000,
        rakaat = listOf(
            good,
            Rakaa(ruku(tilt = 27f, bend = 33f), rose = true, sujud = listOf(2000, 1900), sat = true),
            Rakaa(ruku(tilt = -2f, holdMs = 600), rose = false, sujud = listOf(1800, 2200), sat = true),
            Rakaa(ruku(tilt = 6f, head = 52f), rose = true, sujud = listOf(2600, 700), sat = false),
        ),
    )

    /** Two rakaat with nothing to note. */
    fun two(startedAt: Long) = Prayer(startedAt, 3 * 60_000L, listOf(good, good.copy(ruku = ruku(tilt = -5f))))
}
