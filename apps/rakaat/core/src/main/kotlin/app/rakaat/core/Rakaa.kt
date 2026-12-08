package app.rakaat.core

import kotlin.math.abs

/** A joint of a drawn figure: in lengths of the torso from the ankle, x forward and y up. */
data class Spot(val x: Float, val y: Float)

/** A body as it was in one picture, turned to face right, kept for drawing. No picture is kept. */
data class Figure(
    val ear: Spot,
    val shoulder: Spot,
    val elbow: Spot,
    val wrist: Spot,
    val hip: Spot,
    val knee: Spot,
    val ankle: Spot,
    val toe: Spot,
) {
    val joints: List<Spot> get() = listOf(ear, shoulder, elbow, wrist, hip, knee, ankle, toe)
}

/** The body as a figure. It faces the way [forward] says: 1 right in the picture, -1 left. */
fun Body.figure(forward: Int): Figure {
    val flip = if (forward < 0) -1f else 1f
    val unit = torso
    fun spot(p: Point) = Spot((p.x - ankle.x) * flip / unit, (ankle.y - p.y) / unit)
    return Figure(spot(ear), spot(shoulder), spot(elbow), spot(wrist), spot(hip), spot(knee), spot(ankle), spot(toe))
}

/**
 * A ruku as it was measured, from the part of it where the back was lowest.
 *
 * @param tilt degrees the shoulders were above level with the hips; negative below level
 * @param knee the angle at the knee, 180 straight; null when the leg wasn't read well
 * @param head degrees the head hung below the line of the back, negative above; null when not read
 * @param reach how far the hand was from the knee, in lengths of the thigh; null when not read
 * @param holdMs the longest the body stayed still in it
 */
data class Ruku(
    val tilt: Float,
    val knee: Float?,
    val head: Float?,
    val reach: Float?,
    val holdMs: Long,
    val figure: Figure,
)

/**
 * One rakaa as it was seen.
 *
 * @param ruku null when no ruku was seen
 * @param rose whether the body stood straight again between the ruku and the sujud
 * @param sujud the longest the body stayed still in each sujud seen, at most two
 * @param sat whether the body sat up between the two sujud
 */
data class Rakaa(val ruku: Ruku?, val rose: Boolean, val sujud: List<Long>, val sat: Boolean)

/** The things looked at in a rakaa, in the order they happen. */
enum class Check { RUKU, BACK, KNEES, HEAD, HANDS, PAUSE, RISE, SUJUD_1, SIT, SUJUD_2 }

enum class Verdict {
    GOOD,

    /** The back or the head: above where it should be. */
    HIGH,

    /** The back or the head: below where it should be. */
    LOW,

    /** The knees. */
    BENT,

    /** The hands: not on the knees. */
    OFF,

    /** No pause: moved on in under a second. */
    SHORT,

    /** Not seen at all. */
    MISSING,
}

/**
 * What a check found. [value] is the measure behind it: degrees for the back, knees and
 * head, seconds for the pauses, nothing for the rest.
 */
data class Note(val check: Check, val verdict: Verdict, val value: Float? = null) {
    val fault: Boolean get() = verdict != Verdict.GOOD
}

/** Where a good position ends and a note begins. Generous, because a phone camera is not a ruler. */
object Limits {
    /** Degrees the line from hips to shoulders may be off level in ruku. */
    const val BACK = 20f

    /** Degrees the knees may be bent in ruku. */
    const val KNEES = 25f

    /** Degrees the head may be off the line of the back in ruku. */
    const val HEAD = 40f

    /** How far the hand may be from the knee in ruku, in lengths of the thigh. */
    const val REACH = 0.6f

    /** The shortest stillness that counts as a pause, in ruku and in sujud. */
    const val PAUSE_MS = 1000L
}

/** What was found in this rakaa, good and not, in the order it happened. */
fun Rakaa.notes(): List<Note> = buildList {
    val ruku = ruku
    if (ruku == null) {
        add(Note(Check.RUKU, Verdict.MISSING))
    } else {
        add(
            when {
                ruku.tilt > Limits.BACK -> Note(Check.BACK, Verdict.HIGH, ruku.tilt)
                ruku.tilt < -Limits.BACK -> Note(Check.BACK, Verdict.LOW, -ruku.tilt)
                else -> Note(Check.BACK, Verdict.GOOD, abs(ruku.tilt))
            },
        )
        ruku.knee?.let {
            val bent = (180f - it).coerceAtLeast(0f)
            add(Note(Check.KNEES, if (bent > Limits.KNEES) Verdict.BENT else Verdict.GOOD, bent))
        }
        ruku.head?.let {
            add(
                when {
                    it > Limits.HEAD -> Note(Check.HEAD, Verdict.LOW, it)
                    it < -Limits.HEAD -> Note(Check.HEAD, Verdict.HIGH, -it)
                    else -> Note(Check.HEAD, Verdict.GOOD, abs(it))
                },
            )
        }
        ruku.reach?.let { add(Note(Check.HANDS, if (it > Limits.REACH) Verdict.OFF else Verdict.GOOD)) }
        add(pause(Check.PAUSE, ruku.holdMs))
        add(Note(Check.RISE, if (rose) Verdict.GOOD else Verdict.MISSING))
    }
    sujud.getOrNull(0)?.let { add(pause(Check.SUJUD_1, it)) }
    if (sujud.size >= 2) {
        add(Note(Check.SIT, if (sat) Verdict.GOOD else Verdict.MISSING))
        add(pause(Check.SUJUD_2, sujud[1]))
    } else {
        add(Note(Check.SUJUD_2, Verdict.MISSING))
    }
}

private fun pause(check: Check, heldMs: Long) =
    Note(check, if (heldMs < Limits.PAUSE_MS) Verdict.SHORT else Verdict.GOOD, heldMs / 1000f)

/** How many notes in a prayer are faults. */
fun List<Rakaa>.faults(): Int = sumOf { rakaa -> rakaa.notes().count { it.fault } }
