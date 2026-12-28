package app.rakaat

import app.rakaat.core.Figure
import app.rakaat.core.Posture
import app.rakaat.core.Rakaa
import app.rakaat.core.Ruku
import app.rakaat.core.Spot
import app.rakaat.core.Stretch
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

    private val good = Rakaa(
        ruku(), rose = true, sujud = listOf(2400, 2100), sat = true, ms = 88_000,
        stoodMs = 34_000, roseMs = 1600, satMs = 1400, restMs = 0,
    )

    /**
     * A prayer's course made up from its rakaat: each one a standing, its ruku, its sujud
     * and the sitting between, with a sitting of [sits] seconds after every second rakaa.
     */
    private fun course(rakaat: List<Rakaa>, sits: Long = 30): List<Stretch> = buildList {
        rakaat.forEachIndexed { index, rakaa ->
            val number = index + 1
            val steps = buildList {
                rakaa.ruku?.let {
                    add(Stretch(Posture.MOVING, 700, number))
                    add(Stretch(Posture.BOWING, it.holdMs + 800, number))
                    add(Stretch(Posture.MOVING, 700, number))
                    if (rakaa.rose) add(Stretch(Posture.STANDING, 1500, number))
                }
                add(Stretch(Posture.MOVING, 1200, number))
                rakaa.sujud.forEachIndexed { at, held ->
                    if (at > 0) {
                        add(Stretch(Posture.MOVING, 600, number))
                        if (rakaa.sat) {
                            add(Stretch(Posture.SITTING, 1800, number))
                            add(Stretch(Posture.MOVING, 600, number))
                        }
                    }
                    add(Stretch(Posture.PROSTRATING, held + 600, number))
                }
            }
            add(Stretch(Posture.STANDING, (rakaa.ms - steps.sumOf { it.ms }).coerceAtLeast(3000), number))
            addAll(steps)
            if (number % 2 == 0) {
                add(Stretch(Posture.MOVING, 800))
                add(Stretch(Posture.SITTING, sits * 1000))
                if (number < rakaat.size) add(Stretch(Posture.MOVING, 1500))
            }
        }
    }

    /** Four rakaat seen from the side: one with nothing to note, and three with something. */
    fun four(startedAt: Long): Prayer {
        val rakaat = listOf(
            good,
            Rakaa(
                ruku(tilt = 27f, bend = 33f), rose = true, sujud = listOf(2000, 1900), sat = true, ms = 71_000,
                stoodMs = 29_000, roseMs = 1200, satMs = 1100, restMs = 31_000,
            ),
            Rakaa(
                ruku(tilt = -2f, holdMs = 600), rose = false, sujud = listOf(1800, 2200), sat = true, ms = 64_000,
                stoodMs = 31_000, satMs = 900, restMs = 1200,
            ),
            Rakaa(
                ruku(tilt = 6f, head = 52f), rose = true, sujud = listOf(2600, 700), sat = false, ms = 79_000,
                stoodMs = 30_000, roseMs = 1900, restMs = 42_000,
            ),
        )
        return Prayer(startedAt, 6 * 60_000L + 20_000, rakaat, takbir = true, salam = true, course = course(rakaat))
    }

    /**
     * Three rakaat seen from the front, where the back is an estimate and nothing else of
     * the ruku is read: the first bowed short of level, the second with no ruku and no
     * sitting after it for the first tashahhud, the third with one sujud. Finish was
     * tapped before the salam. The lips were read in the first and the third, and seen
     * moving in the first standing and the last sitting.
     */
    fun fromTheFront(startedAt: Long): Prayer {
        fun seen(tilt: Float) = Ruku(tilt = tilt, knee = null, head = null, reach = null, holdMs = 2100, figure = null, about = true)
        val rakaat = listOf(
            Rakaa(seen(38f), rose = true, sujud = listOf(2400, 2100), sat = true, ms = 62_000, stoodMs = 27_000, roseMs = 1400, satMs = 1000, restMs = 0, spokeMs = 21_000, restSpokeMs = 0),
            Rakaa(null, rose = false, sujud = listOf(2000, 1900), sat = true, ms = 41_000, stoodMs = 25_000, satMs = 1200, restMs = 800),
            Rakaa(seen(6f), rose = true, sujud = listOf(2200), sat = false, ms = 48_000, stoodMs = 26_000, roseMs = 300, restMs = 24_000, spokeMs = 400, restSpokeMs = 18_000),
        )
        return Prayer(startedAt, 4 * 60_000L + 5_000, rakaat, takbir = true, salam = false, course = course(rakaat, sits = 75))
    }

    /** Two rakaat with nothing to note, kept before the course of a prayer was. */
    fun two(startedAt: Long) = Prayer(
        startedAt, 3 * 60_000L,
        listOf(good, good.copy(ruku = ruku(tilt = -5f))).map { it.copy(stoodMs = null, roseMs = null, satMs = null, restMs = null) },
        takbir = true, salam = true,
    )
}
