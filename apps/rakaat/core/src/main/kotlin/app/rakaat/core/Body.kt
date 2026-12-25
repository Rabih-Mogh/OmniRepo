package app.rakaat.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A place in the camera's picture. x grows to the right and y grows downward, as pixels do.
 * [sure] is how confident the reading of it is, from 0 to 1. [z] is the camera's guess at
 * how far it is behind the middle of the hips, on the scale of x; negative is nearer the
 * camera, and 0 when there is no guess.
 */
data class Point(val x: Float, val y: Float, val sure: Float = 1f, val z: Float = 0f)

/** The joints read on each side of the body. */
enum class Joint { EAR, SHOULDER, ELBOW, WRIST, HIP, KNEE, ANKLE, HEEL, TOE }

/**
 * What was made of one picture: the nose and both sides of the body.
 *
 * @param lift how far the camera looks up from level, in degrees; negative when it looks
 *   down. Null when the phone can't tell.
 * @param focal how far the camera's lens is from its picture, in the picture's pixels,
 *   which is what says how wide it sees. Null when the phone can't tell.
 */
class Pose(
    val width: Float,
    val height: Float,
    val nose: Point,
    val left: Map<Joint, Point>,
    val right: Map<Joint, Point>,
    val lift: Float? = null,
    val focal: Float? = null,
) {
    /**
     * The row of the picture that is at the camera's own height: its middle, when the
     * camera is known to look level. Null when it isn't.
     */
    val level: Float? get() = if (lift == 0f && focal != null) height / 2 else null
}

/**
 * The same picture as the camera would have taken it from the same place looking level.
 * A phone leant back looks up, and then how high something is in the picture no longer
 * says how high it is in the room; after this it does. The picture comes back as it is
 * when the phone can't tell how it is leant.
 */
fun Pose.upright(): Pose {
    val lift = lift ?: return this
    val focal = focal ?: return this
    if (lift == 0f || focal <= 0f) return this
    val angle = Math.toRadians(lift.toDouble())
    val sin = sin(angle).toFloat()
    val cos = cos(angle).toFloat()
    val cx = width / 2
    val cy = height / 2
    fun turn(point: Point): Point {
        val across = point.x - cx
        val down = point.y - cy
        val ahead = down * sin + focal * cos
        // Behind the level camera's picture: nothing can be made of it.
        if (ahead <= 0.05f * focal) return point.copy(sure = 0f)
        return point.copy(x = cx + focal * across / ahead, y = cy + focal * (down * cos - focal * sin) / ahead)
    }
    return Pose(width, height, turn(nose), left.mapValues { turn(it.value) }, right.mapValues { turn(it.value) }, lift = 0f, focal = focal)
}

/**
 * The body as one line of joints, which is how it looks from the side.
 *
 * @param chest the middle of the two shoulders, [pelvis] of the two hips and [foot] of the
 *   two ankles, where both are read; these are what tell the positions apart, and they
 *   read the same whichever side the camera is on
 * @param raised whether the hands are up at the height of the shoulders or above, as in the
 *   takbir: both of them where both are read, so that one hand at the face isn't taken for it
 * @param span how far apart the two shoulders are across the picture; 0 when they aren't both read
 * @param look which way the head faces across the picture, in degrees: 0 to the right, 90
 *   toward the camera, 180 to the left, -90 away from it. Worked out from where the nose
 *   is against the two ears. Null when the face isn't read well.
 */
data class Body(
    val nose: Point,
    val ear: Point,
    val shoulder: Point,
    val elbow: Point,
    val wrist: Point,
    val hip: Point,
    val knee: Point,
    val ankle: Point,
    val heel: Point,
    val toe: Point,
    val chest: Point = shoulder,
    val pelvis: Point = hip,
    val foot: Point = ankle,
    val raised: Boolean = false,
    val look: Float? = null,
    val span: Float = 0f,
) {
    /** Shoulder to hip, the length everything else is measured against. */
    val torso: Float get() = distance(shoulder, hip)

    /**
     * How far the back is from upright, in degrees: 0 standing straight, 90 with the
     * shoulders level with the hips, more than 90 with the shoulders below them.
     */
    val lean: Float
        get() = degrees(atan2(abs(shoulder.x - hip.x), hip.y - shoulder.y))

    /** The angle at the knee: 180 with the leg straight. Null when the leg isn't read well. */
    val knee180: Float?
        get() = if (knee.sure < SURE || ankle.sure < SURE) null else angleAt(knee, hip, ankle)

    /**
     * How far the head hangs below the line of the back, in degrees; negative when it is
     * lifted above it. Null when the ear isn't read well.
     */
    val headDrop: Float?
        get() {
            if (ear.sure < SURE) return null
            // Turned so the body faces right, the back points along +x and down is +y.
            val flip = if (shoulder.x < hip.x) -1f else 1f
            val ux = (shoulder.x - hip.x) * flip
            val uy = shoulder.y - hip.y
            val vx = (ear.x - shoulder.x) * flip
            val vy = ear.y - shoulder.y
            return degrees(atan2(ux * vy - uy * vx, ux * vx + uy * vy))
        }

    /**
     * How far the hand is from the knee, in lengths of the thigh: about 0 with the hand on
     * the knee. Null when the hand isn't read well.
     */
    val reach: Float?
        get() {
            if (wrist.sure < 0.6f || knee.sure < SURE) return null
            val thigh = distance(hip, knee)
            return if (thigh <= 0f) null else distance(wrist, knee) / thigh
        }

    /** Which way the body faces in the picture: 1 right, -1 left, 0 when it can't be told. */
    val facing: Int
        get() {
            val span = abs(ankle.y - shoulder.y)
            val feet = toe.x - heel.x
            if (toe.sure >= SURE && heel.sure >= SURE && abs(feet) > 0.05f * span) return if (feet > 0) 1 else -1
            val face = nose.x - ear.x
            if (nose.sure >= SURE && ear.sure >= SURE && abs(face) > 0.03f * span) return if (face > 0) 1 else -1
            return 0
        }
}

/** The least confidence a joint is used at. */
internal const val SURE = 0.5f

/**
 * One side of the body, joint by joint from the other side where that one is read better.
 * It is the left side unless the right is read clearly better, so that it doesn't change
 * from one picture to the next. Null when the shoulders or hips can't be made out.
 */
fun Pose.body(): Body? {
    fun weight(side: Map<Joint, Point>) =
        listOf(Joint.SHOULDER, Joint.HIP, Joint.KNEE, Joint.ANKLE).sumOf { (side[it]?.sure ?: 0f).toDouble() }
    val (near, far) = if (weight(right) > weight(left) + 0.4) right to left else left to right
    fun pick(joint: Joint): Point {
        val a = near[joint] ?: Point(0f, 0f, 0f)
        val b = far[joint] ?: return a
        return if (a.sure < SURE && b.sure > a.sure) b else a
    }
    val shoulder = pick(Joint.SHOULDER)
    val hip = pick(Joint.HIP)
    val torso = distance(shoulder, hip)
    if (shoulder.sure < SURE || hip.sure < SURE || torso <= 0f) return null

    // A hand counts as raised from a little below its own shoulder, with the forearm
    // pointing up: the wrist above its own elbow.
    fun up(side: Map<Joint, Point>): Boolean {
        val wrist = side[Joint.WRIST] ?: return false
        val above = side[Joint.SHOULDER] ?: return false
        if (wrist.sure < SURE || above.sure < SURE) return false
        val elbow = side[Joint.ELBOW]
        if (elbow != null && elbow.sure >= SURE && wrist.y >= elbow.y) return false
        return wrist.y < above.y + 0.15f * torso
    }
    fun read(side: Map<Joint, Point>) = (side[Joint.WRIST]?.sure ?: 0f) >= SURE
    // The nose is about two thirds as far in front of the ears as they are apart.
    val leftEar = left[Joint.EAR]
    val rightEar = right[Joint.EAR]
    val look = if (nose.sure < SURE || leftEar == null || rightEar == null || leftEar.sure < SURE || rightEar.sure < SURE) {
        null
    } else {
        degrees(atan2((leftEar.x - rightEar.x) / 1.5f, nose.x - (leftEar.x + rightEar.x) / 2))
    }

    fun middle(joint: Joint): Point {
        val a = near[joint]
        val b = far[joint]
        if (a == null || b == null || a.sure < SURE || b.sure < SURE) return pick(joint)
        return Point((a.x + b.x) / 2, (a.y + b.y) / 2, minOf(a.sure, b.sure), (a.z + b.z) / 2)
    }

    return Body(
        nose = nose,
        ear = pick(Joint.EAR),
        shoulder = shoulder,
        elbow = pick(Joint.ELBOW),
        wrist = pick(Joint.WRIST),
        hip = hip,
        knee = pick(Joint.KNEE),
        ankle = pick(Joint.ANKLE),
        heel = pick(Joint.HEEL),
        toe = pick(Joint.TOE),
        chest = middle(Joint.SHOULDER),
        pelvis = middle(Joint.HIP),
        foot = middle(Joint.ANKLE),
        // The takbir is made with both hands. One alone is taken only where the other can't be read.
        raised = if (read(left) && read(right)) up(left) && up(right) else up(left) || up(right),
        look = look,
        span = run {
            val a = left[Joint.SHOULDER]
            val b = right[Joint.SHOULDER]
            if (a == null || b == null || a.sure < SURE || b.sure < SURE) 0f else abs(a.x - b.x)
        },
    )
}

/** How far apart the two shoulders look, in lengths of the torso: small from the side, near 1 from the front. */
fun Pose.spread(): Float? {
    val a = left[Joint.SHOULDER] ?: return null
    val b = right[Joint.SHOULDER] ?: return null
    val torso = body()?.torso ?: return null
    return abs(a.x - b.x) / torso
}

/**
 * Whether the body faces the camera rather than away from it: facing the camera, its left
 * shoulder is on the right of the picture. Null when the shoulders aren't both read.
 */
fun Pose.toward(): Boolean? {
    val a = left[Joint.SHOULDER] ?: return null
    val b = right[Joint.SHOULDER] ?: return null
    return if (a.sure < SURE || b.sure < SURE) null else a.x > b.x
}

internal fun distance(a: Point, b: Point): Float = hypot(a.x - b.x, a.y - b.y)

internal fun degrees(radians: Float): Float = Math.toDegrees(radians.toDouble()).toFloat()

/** The angle at [at] between the lines to [a] and to [b], 0 to 180. */
internal fun angleAt(at: Point, a: Point, b: Point): Float {
    val ax = a.x - at.x
    val ay = a.y - at.y
    val bx = b.x - at.x
    val by = b.y - at.y
    return abs(degrees(atan2(ax * by - ay * bx, ax * bx + ay * by)))
}
