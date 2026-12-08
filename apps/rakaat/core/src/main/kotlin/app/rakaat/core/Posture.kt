package app.rakaat.core

import kotlin.math.max
import kotlin.math.min

/** The positions of a rakaa, and [MOVING] for everything between them. */
enum class Posture { STANDING, BOWING, PROSTRATING, SITTING, MOVING }

/**
 * How the body stood when counting began: where the floor is in the picture and how high
 * the hips and shoulders were above it. Every later picture is read against this, so the
 * phone has to stay where it is.
 */
data class Stance(val ground: Float, val hip: Float, val shoulder: Float, val torso: Float) {
    companion object {
        /** From a body standing straight. Null when the feet aren't read well or it isn't standing. */
        fun of(body: Body): Stance? {
            if (body.ankle.sure < SURE) return null
            val hip = body.ankle.y - body.hip.y
            val shoulder = body.ankle.y - body.shoulder.y
            if (hip <= 0f || shoulder <= hip) return null
            return Stance(body.ankle.y, hip, shoulder, body.torso)
        }
    }
}

/**
 * Which position a body is in. Two things decide it: how high the hips are, against
 * how high they were standing, and how far the back leans from upright.
 *
 * - standing: hips up, back upright
 * - bowing (ruku): hips up, back leaning 40° or more
 * - prostrating (sujud): hips down and the shoulders at or below them
 * - sitting: hips down near the floor, back upright
 */
fun Body.posture(stance: Stance): Posture {
    val hipUp = (stance.ground - hip.y) / stance.hip
    val lean = lean
    val headUp = if (ear.sure >= SURE) (stance.ground - ear.y) / stance.shoulder else null
    return when {
        hipUp >= 0.8f && lean < 25f -> Posture.STANDING
        hipUp >= 0.7f && lean >= 40f && lean <= 135f -> Posture.BOWING
        hipUp < 0.72f && lean >= 85f -> Posture.PROSTRATING
        // The back is read badly folded over, so the head on the floor counts as well.
        hipUp < 0.72f && lean >= 60f && headUp != null && headUp < 0.22f -> Posture.PROSTRATING
        hipUp < 0.6f && lean < 60f -> Posture.SITTING
        else -> Posture.MOVING
    }
}

/** What is in the way of counting, in the order it is put right. */
enum class Hint {
    /** Nobody is in the picture. */
    NOBODY,

    /** The head or the feet are out of the picture. */
    CUT_OFF,

    /** The body is too small in the picture to be read. */
    TOO_FAR,

    /** The camera sees the front or the back, and it needs the side. */
    FACE_ON,

    /** Not standing straight yet. */
    NOT_STANDING,

    /** The picture ends too close in front for the sujud, or too close behind. */
    NO_ROOM,

    /** Nothing: counting can begin. */
    GOOD,
}

/** What a picture needs before counting can begin from it. */
fun Pose?.hint(): Hint {
    val pose = this ?: return Hint.NOBODY
    val body = pose.body() ?: return Hint.NOBODY

    val top = if (body.ear.sure >= SURE) body.ear.y else pose.nose.y
    val bottom = max(body.ankle.y, max(body.heel.y, body.toe.y))
    val margin = 0.02f * pose.height
    val headSeen = body.ear.sure >= SURE || pose.nose.sure >= SURE
    if (!headSeen || body.ankle.sure < SURE || top < margin || bottom > pose.height - margin) return Hint.CUT_OFF
    if (bottom - top < 0.3f * pose.height) return Hint.TOO_FAR

    val spread = pose.spread()
    if (spread != null && spread > 0.55f) return Hint.FACE_ON

    val knee = body.knee180
    if (body.lean > 20f || (knee != null && knee < 150f)) return Hint.NOT_STANDING

    // Sujud reaches about as far forward as the shoulders are high; ruku and sitting take
    // the hips back a little.
    val reach = body.ankle.y - body.shoulder.y
    val toRight = pose.width - body.hip.x
    val toLeft = body.hip.x
    val roomy = when (body.facing) {
        1 -> toRight >= 0.85f * reach && toLeft >= 0.3f * reach
        -1 -> toLeft >= 0.85f * reach && toRight >= 0.3f * reach
        else -> min(toLeft, toRight) >= 0.85f * reach
    }
    return if (roomy) Hint.GOOD else Hint.NO_ROOM
}
