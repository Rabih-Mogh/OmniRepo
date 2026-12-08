package app.rakaat.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * A place in the camera's picture. x grows to the right and y grows downward, as pixels do.
 * [sure] is how confident the reading of it is, from 0 to 1.
 */
data class Point(val x: Float, val y: Float, val sure: Float = 1f)

/** The joints read on each side of the body. */
enum class Joint { EAR, SHOULDER, ELBOW, WRIST, HIP, KNEE, ANKLE, HEEL, TOE }

/** What was made of one picture: the nose and both sides of the body. */
class Pose(
    val width: Float,
    val height: Float,
    val nose: Point,
    val left: Map<Joint, Point>,
    val right: Map<Joint, Point>,
)

/** The body as one line of joints, which is how it looks from the side. */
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
 * The side of the body the camera reads better, joint by joint from the other side where
 * that one is read better. Null when the shoulders or hips can't be made out.
 */
fun Pose.body(): Body? {
    fun weight(side: Map<Joint, Point>) =
        listOf(Joint.SHOULDER, Joint.HIP, Joint.KNEE, Joint.ANKLE).sumOf { (side[it]?.sure ?: 0f).toDouble() }
    val (near, far) = if (weight(left) >= weight(right)) left to right else right to left
    fun pick(joint: Joint): Point {
        val a = near[joint] ?: Point(0f, 0f, 0f)
        val b = far[joint] ?: return a
        return if (a.sure < SURE && b.sure > a.sure) b else a
    }
    val body = Body(
        nose = nose,
        ear = pick(Joint.EAR),
        shoulder = pick(Joint.SHOULDER),
        elbow = pick(Joint.ELBOW),
        wrist = pick(Joint.WRIST),
        hip = pick(Joint.HIP),
        knee = pick(Joint.KNEE),
        ankle = pick(Joint.ANKLE),
        heel = pick(Joint.HEEL),
        toe = pick(Joint.TOE),
    )
    return if (body.shoulder.sure < SURE || body.hip.sure < SURE || body.torso <= 0f) null else body
}

/** How far apart the two shoulders look, in lengths of the torso: small from the side, near 1 from the front. */
fun Pose.spread(): Float? {
    val a = left[Joint.SHOULDER] ?: return null
    val b = right[Joint.SHOULDER] ?: return null
    val torso = body()?.torso ?: return null
    return abs(a.x - b.x) / torso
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
