package app.rakaat.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A jointed figure seen from the side, posed by hand, standing in for a person in front of
 * the camera. Places are in body heights: x forward from the ankle, y up from the floor.
 */
class Key(val joints: Map<String, Pair<Float, Float>>) {
    fun toward(other: Key, t: Float) = Key(
        joints.mapValues { (name, at) ->
            val to = other.joints.getValue(name)
            Pair(at.first + (to.first - at.first) * t, at.second + (to.second - at.second) * t)
        },
    )
}

object Mannequin {
    const val WIDTH = 480f
    const val HEIGHT = 640f

    /** The figure's height in the picture, and where its floor is. */
    private const val TALL = 380f
    private const val FLOOR = 600f

    val standing = Key(
        mapOf(
            "ankle" to (0f to 0.04f), "heel" to (-0.04f to 0.01f), "toe" to (0.12f to 0.01f),
            "knee" to (0f to 0.28f), "hip" to (0f to 0.52f), "shoulder" to (0f to 0.81f),
            "elbow" to (0f to 0.63f), "wrist" to (0.03f to 0.48f),
            "ear" to (0.02f to 0.93f), "nose" to (0.08f to 0.92f),
        ),
    )

    val sujud = Key(
        mapOf(
            "ankle" to (0f to 0.04f), "heel" to (-0.03f to 0.08f), "toe" to (0f to 0.01f),
            "knee" to (0.24f to 0.04f), "hip" to (0.22f to 0.28f), "shoulder" to (0.47f to 0.14f),
            "elbow" to (0.5f to 0.03f), "wrist" to (0.58f to 0.02f),
            "ear" to (0.58f to 0.06f), "nose" to (0.62f to 0.03f),
        ),
    )

    val sitting = Key(
        mapOf(
            "ankle" to (0f to 0.04f), "heel" to (-0.02f to 0.07f), "toe" to (0f to 0.01f),
            "knee" to (0.24f to 0.04f), "hip" to (0.03f to 0.14f), "shoulder" to (0.05f to 0.43f),
            "elbow" to (0.1f to 0.28f), "wrist" to (0.2f to 0.16f),
            "ear" to (0.07f to 0.55f), "nose" to (0.13f to 0.54f),
        ),
    )

    /**
     * A ruku.
     *
     * @param tilt degrees the shoulders are above level with the hips
     * @param bend degrees the knees are bent
     * @param head degrees the head hangs below the line of the back
     * @param hands whether the hands are on the knees; hanging from the shoulders if not
     */
    fun ruku(tilt: Float = 0f, bend: Float = 0f, head: Float = 0f, hands: Boolean = true): Key {
        fun rad(deg: Float) = Math.toRadians(deg.toDouble())
        val half = rad(bend / 2)
        val knee = (0.24 * sin(half)).toFloat() to (0.04 + 0.24 * cos(half)).toFloat()
        val hip = (knee.first - 0.24 * sin(half)).toFloat() to (knee.second + 0.24 * cos(half)).toFloat()
        val shoulder = (hip.first + 0.29 * cos(rad(tilt))).toFloat() to (hip.second + 0.29 * sin(rad(tilt))).toFloat()
        val ear = (shoulder.first + 0.12 * cos(rad(tilt - head))).toFloat() to (shoulder.second + 0.12 * sin(rad(tilt - head))).toFloat()
        val wrist = if (hands) (knee.first + 0.02f) to (knee.second + 0.02f) else shoulder.first to (shoulder.second - 0.33f)
        return Key(
            mapOf(
                "ankle" to (0f to 0.04f), "heel" to (-0.04f to 0.01f), "toe" to (0.12f to 0.01f),
                "knee" to knee, "hip" to hip, "shoulder" to shoulder,
                "elbow" to ((shoulder.first + wrist.first) / 2 to (shoulder.second + wrist.second) / 2),
                "wrist" to wrist, "ear" to ear, "nose" to (ear.first + 0.04f to ear.second - 0.05f),
            ),
        )
    }

    /**
     * The key as the camera would give it.
     *
     * @param facing 1 for facing right in the picture, -1 for left
     * @param feet where in the picture the ankles are, across
     * @param tall the figure's height in the picture
     * @param shake how far each joint is knocked off at random, in pixels
     * @param spread how far apart the two sides are drawn; a body seen from the front has them wide apart
     */
    fun pose(
        key: Key,
        facing: Int = 1,
        feet: Float = if (facing > 0) 130f else WIDTH - 130f,
        tall: Float = TALL,
        floor: Float = FLOOR,
        shake: Float = 0f,
        random: Random = Random(1),
        spread: Float = 4f,
    ): Pose {
        fun place(name: String, offset: Float, sure: Float): Point {
            val (x, y) = key.joints.getValue(name)
            fun knock() = if (shake == 0f) 0f else (random.nextFloat() * 2 - 1) * shake
            return Point(feet + facing * x * tall + offset + knock(), floor - y * tall + knock(), sure)
        }
        fun side(offset: Float, sure: Float) = mapOf(
            Joint.EAR to place("ear", offset, sure), Joint.SHOULDER to place("shoulder", offset, sure),
            Joint.ELBOW to place("elbow", offset, sure), Joint.WRIST to place("wrist", offset, sure),
            Joint.HIP to place("hip", offset, sure), Joint.KNEE to place("knee", offset, sure),
            Joint.ANKLE to place("ankle", offset, sure), Joint.HEEL to place("heel", offset, sure),
            Joint.TOE to place("toe", offset, sure),
        )
        return Pose(WIDTH, HEIGHT, place("nose", 0f, 0.9f), side(0f, 0.95f), side(spread, 0.7f))
    }
}

/** A prayer acted out by the mannequin, twenty pictures a second. */
class Film(private val facing: Int = 1, private val shake: Float = 0f) {
    private val random = Random(7)
    private var at = 0L
    private var key = Mannequin.standing
    val frames = mutableListOf<Pair<Long, Pose?>>()

    /** Stays as it is. */
    fun hold(ms: Long) = apply {
        repeat((ms / STEP).toInt()) { shot(key) }
    }

    /** Moves to another position over [ms]. */
    fun to(next: Key, ms: Long) = apply {
        val steps = (ms / STEP).toInt()
        for (i in 1..steps) shot(key.toward(next, i / steps.toFloat()))
        key = next
    }

    /** Out of the camera's sight. */
    fun gone(ms: Long) = apply {
        repeat((ms / STEP).toInt()) {
            frames += at to null
            at += STEP
        }
    }

    /** A whole rakaa from standing, ending in its second sujud. */
    fun rakaa(ruku: Key = Mannequin.ruku(), inRuku: Long = 2000) = apply {
        hold(3000)
        to(ruku, 700).hold(inRuku)
        to(Mannequin.standing, 700).hold(1000)
        to(Mannequin.sujud, 1200).hold(2000)
        to(Mannequin.sitting, 700).hold(1000)
        to(Mannequin.sujud, 700).hold(2000)
    }

    fun stand() = to(Mannequin.standing, 1500)

    /** Sitting for the tashahhud. */
    fun sit() = to(Mannequin.sitting, 700).hold(4000)

    private fun shot(key: Key) {
        frames += at to Mannequin.pose(key, facing, shake = shake, random = random)
        at += STEP
    }

    /** Shows the film to a tracker that began from the mannequin standing. */
    fun play(finish: Boolean = true): Tracker {
        val stance = Stance.of(Mannequin.pose(Mannequin.standing, facing).body()!!)!!
        val tracker = Tracker(stance)
        frames.forEach { (at, pose) -> tracker.feed(at, pose?.body()) }
        if (finish) tracker.finish()
        return tracker
    }

    private companion object {
        const val STEP = 50L
    }
}
