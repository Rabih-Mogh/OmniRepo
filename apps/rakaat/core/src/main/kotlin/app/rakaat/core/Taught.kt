package app.rakaat.core

import kotlin.math.sqrt

/**
 * A position as the picture shows it from where the phone stands, measured against the
 * same body standing: nothing in it comes from the model's guess at how near a joint is.
 *
 * @param hip how high the hips are in the picture, 1 being where they were standing
 * @param shoulder the same for the shoulders
 * @param wide how wide the shoulders look, 1 being as they stood; null seen from the side
 *   or where they aren't both read
 * @param head the head's height, in the standing shoulders' height; null where it isn't read
 */
data class Shape(val hip: Float, val shoulder: Float, val wide: Float?, val head: Float?) {

    /** This shape moved by [share] of the way to [other]. */
    fun toward(other: Shape, share: Float) = Shape(
        hip + (other.hip - hip) * share,
        shoulder + (other.shoulder - shoulder) * share,
        if (wide != null && other.wide != null) wide + (other.wide - wide) * share else null,
        if (head != null && other.head != null) head + (other.head - head) * share else null,
    )

    /** What is measured the same way in both, as numbers that can be set side by side. */
    internal fun against(other: Shape): Pair<FloatArray, FloatArray> {
        val mine = mutableListOf(hip, shoulder)
        val theirs = mutableListOf(other.hip, other.shoulder)
        if (wide != null && other.wide != null) {
            // The shoulders' width changes less than their height does, and says as much.
            mine += wide * WIDE
            theirs += other.wide * WIDE
        }
        if (head != null && other.head != null) {
            mine += head
            theirs += other.head
        }
        return mine.toFloatArray() to theirs.toFloatArray()
    }

    /** How unlike two shapes are: 0 the same, about 1 between standing and sitting. */
    fun far(other: Shape): Float {
        val (a, b) = against(other)
        return sqrt(a.indices.sumOf { ((a[it] - b[it]) * (a[it] - b[it])).toDouble() }).toFloat()
    }

    /**
     * How far the body has moved between two shapes: the same without the shoulders'
     * width, which wavers from one picture to the next on a body holding still.
     */
    fun moved(other: Shape): Float = copy(wide = null).far(other)

    private companion object {
        const val WIDE = 2f
    }
}

/** The body's shape in this picture. */
fun Body.shape(stance: Stance): Shape {
    val head = if (ear.sure >= SURE) ear else nose.takeIf { it.sure >= SURE }
    return Shape(
        hip = (stance.ground - pelvis.y) / stance.hip,
        shoulder = (stance.ground - chest.y) / stance.shoulder,
        wide = wider(stance),
        head = head?.let { (stance.ground - it.y) / stance.shoulder },
    )
}

/**
 * The four positions as the person showed them once, from where the phone stands. With
 * them a position is told by which of these the picture is like, and no longer by rules
 * written for a phone standing anywhere: from in front of a low camera a bow hardly
 * lowers the shoulders and from the side it hardly widens them, and this knows which.
 *
 * @param lift how far the camera looked up from level when they were shown; null when the phone can't tell
 */
data class Taught(
    val standing: Shape,
    val bowing: Shape,
    val prostrating: Shape,
    val sitting: Shape,
    val lift: Float? = null,
) {
    /**
     * Which position [shape] is. Standing and bowing are two ends of one movement, and so
     * are sitting and prostrating: the shape is placed along the nearer of the two, and
     * is a position when it is far enough toward one end. A bow deeper than the one
     * shown, or not as deep, is a bow all the same; one less than about a third as deep
     * isn't, which is what keeps a body standing from being read as bowing.
     */
    fun read(shape: Shape): Posture {
        val up = Along.of(shape, standing, bowing)
        val down = Along.of(shape, sitting, prostrating)
        val (along, low) = if (up.off <= down.off) up to false else down to true
        if (along.off > LOOSE) return Posture.MOVING
        return when {
            !low && along.share <= STOOD -> Posture.STANDING
            !low && along.share >= BOWED -> Posture.BOWING
            low && along.share <= SAT -> Posture.SITTING
            low && along.share >= DOWN -> Posture.PROSTRATING
            else -> Posture.MOVING
        }
    }

    /** Where a shape is along the movement from one position to another, and how far off it. */
    private class Along(val share: Float, val off: Float) {
        companion object {
            fun of(shape: Shape, from: Shape, to: Shape): Along {
                val (a, s) = from.against(shape)
                val (_, b) = from.against(to)
                // Only what all three have measured is set side by side.
                val n = minOf(a.size, s.size, b.size)
                var dot = 0.0
                var length = 0.0
                for (i in 0 until n) {
                    dot += (s[i] - a[i]) * (b[i] - a[i])
                    length += (b[i] - a[i]) * (b[i] - a[i])
                }
                if (length <= 0.0) return Along(0f, Float.MAX_VALUE)
                // Past the far end is deeper than was shown, which is still that position.
                val share = (dot / length).coerceIn(-0.3, 1.5)
                var off = 0.0
                for (i in 0 until n) {
                    val at = a[i] + (b[i] - a[i]) * share
                    off += (s[i] - at) * (s[i] - at)
                }
                return Along(share.toFloat(), sqrt(off).toFloat())
            }
        }
    }

    companion object {
        /** How far toward the bow that was shown the body may be and still be standing. */
        const val STOOD = 0.12f

        /** How far toward it for a bow to be one: a shallow ruku is one too. */
        const val BOWED = 0.3f

        /** How far toward the sujud that was shown the body may be and still be sitting. */
        const val SAT = 0.3f

        /** How far toward it for a sujud to be one. */
        const val DOWN = 0.6f

        /** How unlike all of them a shape may be before it is nothing in particular. */
        const val LOOSE = 0.35f
    }
}

/**
 * The person showing the four positions once: standing, then a bow, a sujud and a
 * sitting, each held still for [HOLD_MS]. The picture's own shape of each is kept.
 */
class Lesson(private val stance: Stance) {
    enum class Step { STAND, BOW, PROSTRATE, SIT }

    /** The position being waited for. Null once all four have been shown. */
    var step: Step? = Step.STAND
        private set

    /** How far through holding it still, 0 to 1. */
    var held = 0f
        private set

    /** Whether the position has been waited for long enough that something is in the way. */
    var stuck = false
        private set

    /** What was shown, once all of it has been. */
    var taught: Taught? = null
        private set

    private val shown = mutableMapOf<Step, Shape>()
    private val still = mutableListOf<Pair<Long, Shape>>()
    private var since = -1L

    /** The next picture. True when it is the one a position was taken at. */
    fun see(at: Long, body: Body?): Boolean {
        val step = step ?: return false
        if (since < 0) since = at
        stuck = at - since > STUCK_MS
        val shape = body?.shape(stance)
        if (shape == null || !fits(step, shape) || (still.isNotEmpty() && shape.moved(still.first().second) > STILL)) {
            // Out of sight for a picture or two is the same stillness; moving is not.
            if (shape != null || (still.isNotEmpty() && at - still.last().first > GAP_MS)) still.clear()
            if (shape != null && fits(step, shape)) still += at to shape
            held = 0f
            return false
        }
        still += at to shape
        held = ((at - still.first().first) / HOLD_MS.toFloat()).coerceIn(0f, 1f)
        if (held < 1f) return false
        shown[step] = middle(still.map { it.second })
        still.clear()
        held = 0f
        since = at
        stuck = false
        this.step = Step.entries.getOrNull(step.ordinal + 1)
        if (this.step == null) {
            taught = Taught(
                shown.getValue(Step.STAND), shown.getValue(Step.BOW),
                shown.getValue(Step.PROSTRATE), shown.getValue(Step.SIT),
            )
        }
        return true
    }

    /** Whether a shape could be the position waited for: loosely, and unlike the ones before it. */
    private fun fits(step: Step, shape: Shape): Boolean = when (step) {
        Step.STAND -> shape.hip in 0.88f..1.12f && shape.shoulder in 0.92f..1.08f
        Step.BOW -> shape.hip >= 0.7f && shape.far(shown.getValue(Step.STAND)) >= APART
        Step.PROSTRATE -> shape.hip < 0.75f && shape.shoulder < 0.6f
        Step.SIT -> shape.hip < 0.7f && shape.far(shown.getValue(Step.PROSTRATE)) >= APART &&
            shape.shoulder > shown.getValue(Step.PROSTRATE).shoulder
    }

    private fun middle(shapes: List<Shape>): Shape {
        fun of(values: List<Float>) = values.sorted()[values.size / 2]
        val wide = shapes.mapNotNull { it.wide }
        val head = shapes.mapNotNull { it.head }
        return Shape(
            of(shapes.map { it.hip }), of(shapes.map { it.shoulder }),
            if (wide.size * 2 > shapes.size) of(wide) else null,
            if (head.size * 2 > shapes.size) of(head) else null,
        )
    }

    companion object {
        /** How long each position is held. */
        const val HOLD_MS = 1500L

        /** How far a shape may wander and still be held still. */
        const val STILL = 0.1f

        /** How unlike the position before it one has to be. */
        const val APART = 0.15f

        /** How long nobody may be read without the stillness being over. */
        const val GAP_MS = 300L

        /** How long a position is waited for before saying so. */
        const val STUCK_MS = 12_000L
    }
}
