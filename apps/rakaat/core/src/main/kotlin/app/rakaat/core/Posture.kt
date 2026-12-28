package app.rakaat.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The positions of a rakaa, and [MOVING] for everything between them. */
enum class Posture { STANDING, BOWING, PROSTRATING, SITTING, MOVING }

/**
 * How the body stood when counting began: where the floor is in the picture, how high the
 * hips and shoulders were above it, and how far apart the shoulders looked, which tells
 * the side from the front. Every later picture is read against this, so the phone has to
 * stay where it is.
 *
 * @param toward whether the body faces the camera rather than away from it; null when that can't be told
 * @param level the row of the picture at the camera's own height; null when the phone can't tell
 * @param focal how far the camera's lens is from its picture, in pixels; 0 when not known
 * @param span how far apart the two shoulders were across the picture; 0 when they weren't both read
 * @param taught the four positions as the person showed them from where the phone stands, when they have
 */
data class Stance(
    val ground: Float,
    val hip: Float,
    val shoulder: Float,
    val torso: Float,
    val spread: Float = 0f,
    val toward: Boolean? = null,
    val level: Float? = null,
    val focal: Float = 0f,
    val span: Float = 0f,
    val taught: Taught? = null,
) {

    /** How much of the front or back the camera sees: 0 from the side, 1 straight on. */
    val front: Float get() = (spread / FRONT).coerceIn(0f, 1f)

    /** Seen from the side closely enough for the back, the knees and the head to be measured. */
    val side: Boolean get() = spread <= SIDE

    companion object {
        /** The shoulders' spread, in lengths of the torso, seen straight on. */
        const val FRONT = 0.8f

        /** The widest spread still read as from the side. */
        const val SIDE = 0.45f

        /** From a body standing straight. Null when the feet aren't read well or it isn't standing. */
        fun of(
            body: Body,
            spread: Float = 0f,
            toward: Boolean? = null,
            level: Float? = null,
            focal: Float = 0f,
        ): Stance? {
            if (body.foot.sure < SURE) return null
            val hip = body.foot.y - body.pelvis.y
            val shoulder = body.foot.y - body.chest.y
            if (hip <= 0f || shoulder <= hip) return null
            return Stance(body.foot.y, hip, shoulder, shoulder - hip, spread, toward, level, focal, body.span)
        }
    }
}

/**
 * How far the shoulders are above the hips, in lengths of the standing torso: 1 upright,
 * 0 level with them, less than 0 below them. It reads the same from any side.
 */
fun Body.rise(stance: Stance): Float = (pelvis.y - chest.y) / stance.torso

/**
 * How far the shoulders have come down the picture from where they were standing, as a
 * share of how high they stood: 0 standing, about a third in a ruku seen from waist height.
 * It is measured from the shoulders and the floor alone, the two things read best.
 */
fun Body.drop(stance: Stance): Float = 1f - (stance.ground - chest.y) / stance.shoulder

/**
 * How much wider the shoulders look than they did standing, which is how much nearer the
 * camera they have come: 1 as they stood, about 1.3 in a ruku made facing the camera.
 * Null where the body isn't seen from the front or the back, or the shoulders aren't both read.
 */
fun Body.wider(stance: Stance): Float? {
    return if (span <= 0f || stance.span <= 0f || stance.side) null else span / stance.span
}

/**
 * How much of what a bow does to the picture the picture shows, 1 being enough to call it
 * one: the shoulders come down it, or come nearer and so wider, and from a low camera in
 * front a little of each. The two are added, so shoulders that look wider because the
 * person stepped nearer, which lifts them up the picture as well, count for nothing.
 * Shoulders that look narrower, as they do bowing away from the camera, take nothing off.
 */
fun Body.bow(stance: Stance): Float {
    val wider = wider(stance) ?: return drop(stance) / Limits.BOW_DROP
    return drop(stance) / Limits.BOW_DROP + maxOf(wider - 1f, 0f) / (Limits.BOW_WIDER - 1f)
}

/**
 * Whether the picture itself shows a bow. The model's own guess at how near each joint
 * is, which [Body.bend] counts in, is the least sure thing it gives: on a phone it can
 * put the shoulders in front of the hips on a body standing straight. So that guess is
 * believed only where the picture shows a bow as well.
 */
fun Body.bowed(stance: Stance): Boolean = bow(stance) >= 1f

/**
 * How far the back is from upright, in degrees, as [Body.lean] is, but also counting how
 * far the shoulders have come toward the camera or gone away from it. That matters seen
 * from the front or the back, where a bow hardly moves them sideways, and is left out
 * from the side.
 */
fun Body.bend(stance: Stance): Float =
    degrees(atan2(hypot(chest.x - pelvis.x, (chest.z - pelvis.z) * stance.front), pelvis.y - chest.y))

/**
 * How far the shoulders are above level with the hips, in degrees, worked out from
 * wherever the body is seen: 0 with the back level, 90 upright, negative with the
 * shoulders below the hips. It is an estimate. From the side [Body.lean] measures the
 * same thing directly, and is what is used there.
 *
 * Seen from the front, a bow brings the shoulders toward the camera as well as down, and
 * anything nearer a camera is drawn further from the row at the camera's own height. So
 * the same bow puts the shoulders in a different row for a phone on the floor than for
 * one at the waist. This allows for both: how far the shoulders have come nearer, from
 * the length of the torso and how wide the camera sees, and how high the hips are above
 * the camera, when the phone can tell where level is. When it can't, the camera is taken
 * to be at the height of the hips, which is where the estimate is at its best anyway.
 */
fun Body.tilt(stance: Stance): Float {
    val torso = stance.torso
    val level = stance.level
    // How high the shoulders and the hips are, above the camera or, failing that, above the hips.
    val shoulders = if (level != null) level - chest.y else pelvis.y - chest.y
    val hips = if (level != null) level - pelvis.y else 0f
    // How much nearer the camera a level back brings the shoulders, as a share of how far away the body is.
    val facing = when (stance.toward) {
        true -> 1f
        false -> -1f
        null -> 0f
    }
    val nearer = if (stance.focal > 0f) (torso / stance.focal * stance.front * facing).coerceIn(-0.6f, 0.6f) else 0f
    fun row(degrees: Float): Float {
        val angle = Math.toRadians(degrees.toDouble())
        return ((hips + torso * sin(angle)) / (1 - nearer * cos(angle))).toFloat()
    }
    // The shallowest bow that puts the shoulders where they are seen. From low down a
    // nearly upright back can put them in the same row; a ruku is the other one.
    var degrees = -45f
    var under = row(degrees) - shoulders
    if (under >= 0f) return degrees
    while (degrees < 90f) {
        val next = row(degrees + STEP) - shoulders
        if (next >= 0f) return degrees + STEP * (-under / (next - under))
        under = next
        degrees += STEP
    }
    return 90f
}

private const val STEP = 0.5f

/**
 * Which position a body is in, from wherever it is seen. Two things decide it: how high
 * the hips are, against how high they were standing, and where the shoulders are against
 * the hips.
 *
 * - standing: hips up, shoulders straight above them in the picture
 * - bowing (ruku): hips up, the shoulders come down the picture or nearer the camera
 *   ([Body.bowed]), and with that the back leaning 40° or more, or the shoulders come
 *   down toward the hips, or, where the phone knows where level is, the back within 50° of level
 * - prostrating (sujud): hips down and the shoulders at or below them
 * - sitting: hips down near the floor, shoulders above them
 *
 * Where the positions have been shown from where the phone stands ([Stance.taught]), the
 * picture is set against those instead.
 */
fun Body.posture(stance: Stance): Posture {
    // Where the person has shown the positions from here, that is what is gone by.
    stance.taught?.let { return it.read(shape(stance)) }
    val hipUp = (stance.ground - pelvis.y) / stance.hip
    val rise = rise(stance)
    val bend = bend(stance)
    // The ear, or the nose where the ear isn't read: either says where the head is.
    val head = if (ear.sure >= SURE) ear else nose.takeIf { it.sure >= SURE }
    val headUp = head?.let { (stance.ground - it.y) / stance.shoulder }
    // What the picture shows of a bow. Without it, a back the model guesses to be leaning
    // toward the camera is a body standing straight.
    val bowed = bowed(stance)
    return when {
        hipUp >= 0.8f && rise > 0.75f && (if (bowed) bend < 25f else lean < 25f) -> Posture.STANDING
        hipUp >= 0.78f && bowed && (bend >= 40f || rise <= 0.6f) -> Posture.BOWING
        // From low down in front, a bow brings the shoulders nearer faster than it brings
        // them down, and they stay as high in the picture as they were standing. Where
        // the phone knows where level is, the bow is worked out from that instead.
        hipUp >= 0.78f && bowed && stance.level != null && bend >= 25f && tilt(stance) <= 50f -> Posture.BOWING
        hipUp < 0.75f && rise <= 0.1f -> Posture.PROSTRATING
        // The back is read badly folded over, so the head on the floor counts as well.
        hipUp < 0.75f && rise <= 0.5f && headUp != null && headUp < 0.22f -> Posture.PROSTRATING
        hipUp < 0.6f && rise > 0.5f -> Posture.SITTING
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

    /** Not standing straight yet. */
    NOT_STANDING,

    /** The picture ends too close for the sujud to fit in it. */
    NO_ROOM,

    /** Nothing: counting can begin. */
    GOOD,
}

/** What a picture needs before counting can begin from it. The body may face any way. */
fun Pose?.hint(): Hint {
    val pose = this ?: return Hint.NOBODY
    val body = pose.body() ?: return Hint.NOBODY

    val top = if (body.ear.sure >= SURE) body.ear.y else pose.nose.y
    val bottom = max(body.ankle.y, max(body.heel.y, body.toe.y))
    val margin = 0.02f * pose.height
    val headSeen = body.ear.sure >= SURE || pose.nose.sure >= SURE
    if (!headSeen || body.ankle.sure < SURE || top < margin || bottom > pose.height - margin) return Hint.CUT_OFF
    if (bottom - top < 0.3f * pose.height) return Hint.TOO_FAR

    val knee = body.knee180
    if (body.lean > 20f || (knee != null && knee < 150f)) return Hint.NOT_STANDING

    val crowded = pose.crowded() ?: return Hint.NOBODY
    return if (crowded.none) Hint.GOOD else Hint.NO_ROOM
}

/**
 * How much of the picture, in from its edges, the body has to keep clear of for the
 * sujud to fit in it, in the picture's pixels: the hips no nearer the left and right
 * edges than [left] and [right], and the feet no nearer the bottom than [below]. Zero
 * where an edge asks for nothing.
 */
data class Room(val left: Float, val right: Float, val below: Float) {
    /** Whether no edge asks for anything. */
    val none: Boolean get() = left <= 0f && right <= 0f && below <= 0f
}

/**
 * The room this body's sujud needs at the edges it stands too near, and zero at the
 * ones it already stands clear of: what there is to put right. Null with no body in the
 * picture.
 */
fun Pose.crowded(): Room? {
    val body = body() ?: return null
    val room = room() ?: return null
    val bottom = max(body.ankle.y, max(body.heel.y, body.toe.y))
    return Room(
        left = if (body.hip.x >= room.left) 0f else room.left,
        right = if (width - body.hip.x >= room.right) 0f else room.right,
        below = if (height - bottom >= room.below) 0f else room.below,
    )
}

/** The room this body's sujud needs from where it stands. Null with no body in the picture. */
fun Pose.room(): Room? {
    val body = body() ?: return null
    // Sujud reaches about as far forward as the shoulders are high; ruku and sitting take
    // the hips back a little. Seen from the side that is room across the picture. Facing
    // the camera it comes toward it instead, which in the picture is a little way down.
    val front = ((spread() ?: 0f) / Stance.FRONT).coerceIn(0f, 1f)
    val side = sqrt(1f - front * front)
    val reach = body.ankle.y - body.shoulder.y
    val ahead = 0.85f * reach * side
    val behind = 0.3f * reach * side
    return Room(
        left = if (body.facing == 1) behind else ahead,
        right = if (body.facing == -1) behind else ahead,
        below = if (toward() == true) 0.15f * reach * front else 0f,
    )
}
