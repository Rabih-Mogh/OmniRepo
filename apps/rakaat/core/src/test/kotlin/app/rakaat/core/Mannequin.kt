package app.rakaat.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A jointed figure posed by hand, standing in for a person in front of the camera. Places
 * are in body heights: x forward from the ankle, y up from the floor. [yaw] is how far the
 * head is turned, in degrees, to the figure's left; negative to its right.
 */
class Key(val joints: Map<String, Pair<Float, Float>>, val yaw: Float = 0f) {
    fun toward(other: Key, t: Float) = Key(
        joints.mapValues { (name, at) ->
            val to = other.joints.getValue(name)
            Pair(at.first + (to.first - at.first) * t, at.second + (to.second - at.second) * t)
        },
        yaw + (other.yaw - yaw) * t,
    )

    fun turned(yaw: Float) = Key(joints, yaw)

    /**
     * Where a joint is with the head turned: forward, up, and to the figure's left.
     * [left] is 1 for the left side of the body, -1 for the right, 0 for the nose.
     */
    fun place(name: String, left: Int): Triple<Float, Float, Float> {
        val (x, y) = joints.getValue(name)
        val out = left * (WIDE[name] ?: 0f)
        if (name != "ear" && name != "nose") return Triple(x, y, out)
        val (earX, _) = joints.getValue("ear")
        val turn = Math.toRadians(yaw.toDouble())
        val ahead = x - earX
        return Triple(
            (earX + ahead * cos(turn) - out * sin(turn)).toFloat(),
            y,
            (ahead * sin(turn) + out * cos(turn)).toFloat(),
        )
    }

    private companion object {
        /** How far each joint is from the middle of the body, to its side. */
        val WIDE = mapOf(
            "ear" to 0.045f, "shoulder" to 0.115f, "elbow" to 0.13f, "wrist" to 0.1f,
            "hip" to 0.07f, "knee" to 0.07f, "ankle" to 0.07f, "heel" to 0.07f, "toe" to 0.08f,
        )
    }
}

/**
 * Where the camera is: [turn] is how far round the figure it stands, in degrees, 0 seeing
 * it from the side facing right, 90 from the front, 180 from the side facing left, 270
 * from behind. [height] is how high the camera is and [away] how far, in body heights.
 *
 * @param depth whether the camera gives a guess at how far each joint is from it
 * @param aimed whether it is leant back or forward to look at the middle of the figure, as
 *   a phone stood on the floor or a shelf is, and says how far; when not, it looks level
 *   and its picture is slid up or down to keep the figure in it, and it says nothing
 */
class Camera(
    val turn: Float,
    val height: Float = 0.55f,
    val away: Float = 1.6f,
    val depth: Boolean = true,
    val aimed: Boolean = false,
) {
    /** How far it looks up from level, in degrees. */
    val lift: Float get() = if (aimed) Math.toDegrees(kotlin.math.atan2((0.5 - height), away.toDouble())).toFloat() else 0f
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

    /** Standing with the hands up beside the ears. */
    val takbir = Key(standing.joints + mapOf("elbow" to (0.1f to 0.74f), "wrist" to (0.07f to 0.9f)))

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
            val (x, y, _) = key.place(name, if (offset == 0f) 1 else -1)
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
        val nose = key.place("nose", 0).let { (x, y, _) -> Point(feet + facing * x * tall, floor - y * tall, 0.9f) }
        return Pose(WIDTH, HEIGHT, nose, side(0f, 0.95f), side(spread, 0.7f))
    }

    /**
     * The key as a camera standing anywhere round the figure would give it, things nearer
     * the camera coming out larger as they do. Both sides of the body are read equally.
     */
    fun seen(key: Key, camera: Camera, shake: Float = 0f, random: Random = Random(1)): Pose {
        val turn = Math.toRadians(camera.turn.toDouble())
        val focal = TALL * camera.away
        val across = WIDTH / 2 - 110f * cos(turn).toFloat()
        val horizon = HEIGHT / 2 - TALL * (camera.height - 0.5f)
        val lean = Math.toRadians(camera.lift.toDouble())
        fun far(x: Float, out: Float) = camera.away + (-x * sin(turn) + out * cos(turn)).toFloat()
        val (hipX, _, _) = key.place("hip", 0)
        fun point(name: String, left: Int, sure: Float): Point {
            val (x, y, out) = key.place(name, left)
            val depth = far(x, out)
            fun knock() = if (shake == 0f) 0f else (random.nextFloat() * 2 - 1) * shake
            val z = if (camera.depth) (depth - far(hipX, 0f)) * TALL else 0f
            if (camera.aimed) {
                // Leant to look at the middle of the figure: what is ahead of the lens and
                // what is above it both change with the lean.
                val up = y - camera.height
                val ahead = depth * cos(lean).toFloat() + up * sin(lean).toFloat()
                val above = up * cos(lean).toFloat() - depth * sin(lean).toFloat()
                return Point(
                    x = across + focal * (x * cos(turn) + out * sin(turn)).toFloat() / ahead + knock(),
                    y = HEIGHT / 2 - focal * above / ahead + knock(),
                    sure = sure,
                    z = z,
                )
            }
            return Point(
                x = across + focal * (x * cos(turn) + out * sin(turn)).toFloat() / depth + knock(),
                y = horizon - focal * (y - camera.height) / depth + knock(),
                sure = sure,
                z = z,
            )
        }
        fun side(left: Int) = mapOf(
            Joint.EAR to point("ear", left, 0.9f), Joint.SHOULDER to point("shoulder", left, 0.9f),
            Joint.ELBOW to point("elbow", left, 0.9f), Joint.WRIST to point("wrist", left, 0.9f),
            Joint.HIP to point("hip", left, 0.9f), Joint.KNEE to point("knee", left, 0.9f),
            Joint.ANKLE to point("ankle", left, 0.9f), Joint.HEEL to point("heel", left, 0.9f),
            Joint.TOE to point("toe", left, 0.9f),
        )
        return Pose(
            WIDTH, HEIGHT, point("nose", 0, 0.9f), side(1), side(-1),
            lift = if (camera.aimed) camera.lift else null,
            focal = if (camera.aimed) focal else null,
        )
    }
}

/**
 * A prayer acted out by the mannequin, twenty pictures a second: seen flat from the side
 * facing [facing], or by [camera] when there is one. Every picture but the one the stance
 * is taken from goes through [misread] first.
 */
class Film(
    private val facing: Int = 1,
    private val shake: Float = 0f,
    private val camera: Camera? = null,
    private val misread: (Pose) -> Pose = { it },
) {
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

    /** Moves to another position over [ms] with the camera making nothing of it on the way. */
    fun unread(next: Key, ms: Long) = apply {
        gone(ms)
        key = next
    }

    /** Stays as it is, read as it is in one picture and as [other] in the next two. */
    fun flicker(other: Key, ms: Long) = apply {
        repeat((ms / STEP).toInt()) { shot(if (it % 3 == 0) key else other) }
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

    /** The four positions shown once, each held: standing, a bow, a sujud and a sitting. */
    fun lesson(ruku: Key = Mannequin.ruku()) = apply {
        hold(2500)
        to(ruku, 700).hold(2500)
        to(Mannequin.standing, 700).hold(500)
        to(Mannequin.sujud, 1200).hold(2500)
        to(Mannequin.sitting, 700).hold(2500)
    }

    /** What a lesson makes of this film. */
    fun learn(): Lesson {
        val lesson = Lesson(stance())
        frames.forEach { (at, pose) -> lesson.see(at, pose?.upright()?.body()) }
        return lesson
    }

    /** Sitting for a few seconds. */
    fun sit() = to(Mannequin.sitting, 700).hold(4000)

    /** Sitting for as long as a tashahhud takes. */
    fun tashahhud() = to(Mannequin.sitting, 700).hold(8000)

    /** The hands up for the takbir and down again. */
    fun takbir() = to(Mannequin.takbir, 400).hold(300).to(Mannequin.standing, 400)

    /** The head turned to the right and then to the left, from sitting. */
    fun salam() = apply {
        to(Mannequin.sitting.turned(-75f), 500).hold(600)
        to(Mannequin.sitting.turned(75f), 800).hold(600)
        to(Mannequin.sitting, 500)
    }

    /** When the next picture will be taken. */
    val now: Long get() = at

    private fun picture(key: Key, shake: Float = this.shake): Pose =
        camera?.let { Mannequin.seen(key, it, shake, random) } ?: Mannequin.pose(key, facing, shake = shake, random = random)

    private fun shot(key: Key) {
        frames += at to misread(picture(key))
        at += STEP
    }

    /** How the mannequin stands in this film, as counting would take it. */
    fun stance(): Stance {
        val pose = picture(Mannequin.standing, shake = 0f).upright()
        return Stance.of(pose.body()!!, pose.spread() ?: 0f, pose.toward(), pose.level, pose.focal ?: (Session.LENS * Mannequin.HEIGHT))!!
    }

    /**
     * Shows the film to a tracker that began from the mannequin standing, with the positions
     * as [taught] when they were, and with what else each picture showed, by its time, as [sight].
     */
    fun play(finish: Boolean = true, taught: Taught? = null, careful: Boolean = false, sight: (Long) -> Sight = { Sight.NONE }): Tracker {
        val tracker = Tracker(stance().copy(taught = taught), careful = careful)
        frames.forEach { (at, pose) -> tracker.feed(at, pose?.upright()?.body(), sight(at)) }
        if (finish) tracker.finish()
        return tracker
    }

    private companion object {
        const val STEP = 50L
    }
}

/**
 * The same picture with the model's guess at depth gone wrong the way it does on a phone:
 * the shoulders put as far in front of the hips as they are above them, a back at 45°,
 * with nothing in the picture itself having moved.
 */
fun Pose.guessedLeaning(): Pose {
    fun side(side: Map<Joint, Point>): Map<Joint, Point> {
        val hip = side.getValue(Joint.HIP)
        val shoulder = side.getValue(Joint.SHOULDER)
        return side + (Joint.SHOULDER to shoulder.copy(z = hip.z - (hip.y - shoulder.y)))
    }
    return Pose(width, height, nose, side(left), side(right), lift, focal)
}
