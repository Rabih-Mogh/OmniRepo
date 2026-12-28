package app.rakaat.pose

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Finding one body's joints in a picture with the two BlazePose models (a body detector
 * and a landmark model), as MediaPipe's pose landmarker does it, without MediaPipe: only
 * the arithmetic round the two models is here, and none of it needs a phone. The models
 * themselves are run by Reader.
 *
 * A picture is first looked over whole by the detector, which gives the middle of the
 * hips and a point that says how large the body is and which way up. That makes a square
 * round the body, turned upright. The landmark model reads that square and gives 33
 * joints, and two more points that make the square for the next picture, so the detector
 * is only run again when the body is lost.
 *
 * All positions are in the picture's pixels, with the middle of the top-left pixel at
 * (0, 0). Every number below is MediaPipe's own, from its pose_detector_graph.cc and
 * pose_landmarks_detector_graph.cc and the calculators they name.
 */

/** A square round the body: its middle, its sides, and how far it is turned clockwise, in radians. */
data class Roi(val cx: Double, val cy: Double, val w: Double, val h: Double, val rotation: Double)

/** One joint as the landmark model gives it: where, how deep (in x's unit, nearer is smaller), and how sure. */
data class Landmark(val x: Float, val y: Float, val z: Float, val visibility: Float, val presence: Float)

/** A body the detector found: how sure, and the square to read its joints in. */
data class Detected(val score: Float, val roi: Roi)

/** The joints read in a square, and the square to read the next picture's in. */
class Joints(val landmarks: List<Landmark>, val next: Roi)

/**
 * A picture as the camera gives it: four bytes a pixel, red, green, blue and one unused,
 * in rows that may be longer than the picture is wide, and lying as the camera's sensor
 * does. [turn] is how far it has to be turned clockwise to stand upright, in quarter
 * turns' degrees; [width] and [height] and every position asked for are of the upright
 * picture.
 */
class Picture(private val bytes: ByteArray, sensorWidth: Int, sensorHeight: Int, rowStride: Int, turn: Int) {
    val width: Int
    val height: Int

    // Where an upright pixel is in the bytes: origin + x * stepX + y * stepY.
    private val origin: Int
    private val stepX: Int
    private val stepY: Int

    init {
        when (((turn % 360) + 360) % 360) {
            90 -> {
                width = sensorHeight; height = sensorWidth
                origin = (sensorHeight - 1) * rowStride; stepX = -rowStride; stepY = 4
            }
            180 -> {
                width = sensorWidth; height = sensorHeight
                origin = (sensorHeight - 1) * rowStride + (sensorWidth - 1) * 4; stepX = -4; stepY = -rowStride
            }
            270 -> {
                width = sensorHeight; height = sensorWidth
                origin = (sensorWidth - 1) * 4; stepX = rowStride; stepY = -4
            }
            else -> {
                width = sensorWidth; height = sensorHeight
                origin = 0; stepX = 4; stepY = rowStride
            }
        }
    }

    /**
     * Reads the square [roi] of the picture into [out] as size by size pixels of three
     * numbers each, red, green and blue, from [low] for black to [high] for white.
     * Outside the picture is black when [black], and the nearest pixel of the edge
     * otherwise.
     *
     * Each number is weighed from the four pixels round where it falls, in the whole
     * numbers OpenCV uses, which is what the models were given when they were made: the
     * place is taken to a 32nd of a pixel and the answer to a whole grey level. Plain
     * fractions come out a grey level or so different, and the joints a pixel or so.
     */
    fun read(roi: Roi, size: Int, black: Boolean, low: Float, high: Float, out: FloatArray) {
        val cosR = cos(roi.rotation)
        val sinR = sin(roi.rotation)
        val scale = (high - low) / 255f
        val lastX = width - 1
        val lastY = height - 1
        var i = 0
        for (row in 0 until size) {
            val v = row.toDouble() / size - 0.5
            for (col in 0 until size) {
                val u = col.toDouble() / size - 0.5
                val x = Math.rint((roi.cx + u * roi.w * cosR - v * roi.h * sinR) * 32.0).toInt()
                val y = Math.rint((roi.cy + u * roi.w * sinR + v * roi.h * cosR) * 32.0).toInt()
                val x0 = x shr 5
                val y0 = y shr 5
                val x1 = x0 + 1
                val y1 = y0 + 1
                val fx = x and 31
                val fy = y and 31
                // Each of the four pixels' place in the bytes, or -1 for one that counts as black.
                val a: Int
                val b: Int
                val c: Int
                val d: Int
                if (x0 >= 0 && y0 >= 0 && x1 <= lastX && y1 <= lastY) {
                    a = origin + x0 * stepX + y0 * stepY
                    b = a + stepX
                    c = a + stepY
                    d = c + stepX
                } else if (black) {
                    val left = x0 in 0..lastX
                    val right = x1 in 0..lastX
                    val top = y0 in 0..lastY
                    val bottom = y1 in 0..lastY
                    a = if (left && top) origin + x0 * stepX + y0 * stepY else -1
                    b = if (right && top) origin + x1 * stepX + y0 * stepY else -1
                    c = if (left && bottom) origin + x0 * stepX + y1 * stepY else -1
                    d = if (right && bottom) origin + x1 * stepX + y1 * stepY else -1
                } else {
                    val xa = x0.coerceIn(0, lastX)
                    val xb = x1.coerceIn(0, lastX)
                    val ya = y0.coerceIn(0, lastY)
                    val yb = y1.coerceIn(0, lastY)
                    a = origin + xa * stepX + ya * stepY
                    b = origin + xb * stepX + ya * stepY
                    c = origin + xa * stepX + yb * stepY
                    d = origin + xb * stepX + yb * stepY
                }
                val wa = (32 - fx) * (32 - fy)
                val wb = fx * (32 - fy)
                val wc = (32 - fx) * fy
                val wd = fx * fy
                for (channel in 0..2) {
                    val sum = (if (a < 0) 0 else (bytes[a + channel].toInt() and 0xFF) * wa) +
                        (if (b < 0) 0 else (bytes[b + channel].toInt() and 0xFF) * wb) +
                        (if (c < 0) 0 else (bytes[c + channel].toInt() and 0xFF) * wc) +
                        (if (d < 0) 0 else (bytes[d + channel].toInt() and 0xFF) * wd)
                    out[i + channel] = ((sum + 512) shr 10) * scale + low
                }
                i += 3
            }
        }
    }

    /** How light the pixel at a place in the upright picture is, 0 to 255; outside it, the nearest pixel of the edge. */
    private fun light(x: Int, y: Int): Int {
        val at = origin + x.coerceIn(0, width - 1) * stepX + y.coerceIn(0, height - 1) * stepY
        return ((bytes[at].toInt() and 0xFF) * 77 + (bytes[at + 1].toInt() and 0xFF) * 150 + (bytes[at + 2].toInt() and 0xFF) * 29) shr 8
    }

    /** The same at a place between pixels, weighed from the four round it. */
    fun grey(x: Float, y: Float): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        return (light(x0, y0) * (1 - fx) + light(x0 + 1, y0) * fx) * (1 - fy) +
            (light(x0, y0 + 1) * (1 - fx) + light(x0 + 1, y0 + 1) * fx) * fy
    }

    /**
     * The whole picture made small and grey: [wide] by [tall], one byte a pixel, rows from
     * the top, each the average of what it covers.
     */
    fun small(wide: Int, tall: Int): ByteArray {
        val out = ByteArray(wide * tall)
        val stepX = width / wide.toFloat()
        val stepY = height / tall.toFloat()
        // As many places looked at in each small pixel as it is pixels wide, four each way at most.
        val taps = ceil(max(stepX, stepY)).toInt().coerceIn(1, 4)
        for (row in 0 until tall) {
            for (col in 0 until wide) {
                var sum = 0
                for (j in 0 until taps) {
                    val y = ((row + (j + 0.5f) / taps) * stepY).toInt()
                    for (i in 0 until taps) sum += light(((col + (i + 0.5f) / taps) * stepX).toInt(), y)
                }
                out[row * wide + col] = (sum / (taps * taps)).toByte()
            }
        }
        return out
    }

    /**
     * A face cut out of the picture and stood upright: [wide] by [tall] grey levels. The
     * cut is [across] wide, begins [above] over the line of the eyes and reaches [down]
     * in all, each in lengths of the line from between the eyes, at ([eyeX], [eyeY]), to
     * the middle of the mouth, at ([mouthX], [mouthY]).
     */
    fun face(
        eyeX: Float, eyeY: Float, mouthX: Float, mouthY: Float,
        wide: Int, tall: Int, across: Float, above: Float, down: Float,
    ): FloatArray {
        val length = sqrt((eyeX - mouthX) * (eyeX - mouthX) + (eyeY - mouthY) * (eyeY - mouthY)).coerceAtLeast(1e-3f)
        // One length down the face, and one across it to the picture's right when the face is upright.
        val downX = (mouthX - eyeX) / length
        val downY = (mouthY - eyeY) / length
        val rightX = downY
        val rightY = -downX
        val step = across * length / wide
        // A face larger than its cut is averaged over each of the cut's pixels.
        val taps = if (step > 1.5f) 2 else 1
        return FloatArray(wide * tall) { index ->
            var sum = 0f
            for (j in 0 until taps) {
                val along = ((index / wide + (j + 0.5f) / taps) / tall * down - above) * length
                for (i in 0 until taps) {
                    val side = ((index % wide + (i + 0.5f) / taps) / wide - 0.5f) * across * length
                    sum += grey(eyeX + rightX * side + downX * along, eyeY + rightY * side + downY * along)
                }
            }
            sum / (taps * taps)
        }
    }
}

object BlazePose {
    /** The side of the square picture the detector reads, from -1 for black to 1 for white. */
    const val DETECTOR_SIZE = 224

    /** The side of the square picture the landmark model reads, from 0 for black to 1 for white. */
    const val LANDMARK_SIZE = 256

    /** How many places the detector looks for a body at, each with 12 numbers and a score. */
    const val ANCHORS = 2254
    const val BOX_VALUES = 12

    /** The landmark model's points, five numbers each: the body's 33 joints, then two for the next square. */
    const val POINTS = 39
    const val JOINTS = 33
    private const val AUX_CENTRE = 33
    private const val AUX_SCALE = 34

    /** The landmark model's second picture of where each point is, 64 by 64 with a layer a point. */
    const val HEATMAP_SIZE = 64

    /** How sure the detector has to be of a body, and the landmark model that its square holds one. */
    const val MIN_SCORE = 0.5f
    const val MIN_PRESENCE = 0.5f

    private const val MIN_OVERLAP = 0.5
    private const val SCORE_CLIP = 100f
    private const val ROI_SCALE = 1.25
    private const val KERNEL = 7

    /** The middle of each place the detector looks at, x then y, as shares of its square. */
    val anchors: FloatArray by lazy {
        val out = FloatArray(ANCHORS * 2)
        var i = 0
        // Grids of 28, 14 and 7 cells a side; the three coarsest layers share the last, so it has six to a cell.
        for ((grid, perCell) in listOf(28 to 2, 14 to 2, 7 to 6)) {
            check(grid == ceil(DETECTOR_SIZE / (DETECTOR_SIZE / grid).toFloat()).toInt())
            for (y in 0 until grid) for (x in 0 until grid) repeat(perCell) {
                out[i++] = (x + 0.5f) / grid
                out[i++] = (y + 0.5f) / grid
            }
        }
        check(i == out.size)
        out
    }

    /** The whole picture padded to a square, as the detector reads it. */
    fun whole(width: Int, height: Int): Roi {
        val side = max(width, height).toDouble()
        return Roi(0.5 * width, 0.5 * height, side, side, 0.0)
    }

    private fun sigmoid(x: Double) = 1.0 / (1.0 + exp(-x))

    /**
     * The body the detector is surest of in a picture [width] by [height], from what it
     * gave for the padded square: [boxes], 12 numbers a place, and [scores], one. The
     * places that agree with the surest are averaged with it, weighed by how sure each
     * is. Null when it is sure of none.
     */
    fun detect(boxes: FloatArray, scores: FloatArray, width: Int, height: Int): Detected? {
        val size = DETECTOR_SIZE.toDouble()
        var best = -1
        var bestScore = 0.0
        val sure = DoubleArray(ANCHORS)
        for (i in 0 until ANCHORS) {
            val score = sigmoid(scores[i].coerceIn(-SCORE_CLIP, SCORE_CLIP).toDouble())
            sure[i] = score
            if (score >= MIN_SCORE && score > bestScore && boxes[i * BOX_VALUES + 2] >= 0f && boxes[i * BOX_VALUES + 3] >= 0f) {
                best = i
                bestScore = score
            }
        }
        if (best < 0) return null

        // A place's box, as left, top, right, bottom in shares of the square.
        fun box(i: Int): DoubleArray {
            val at = i * BOX_VALUES
            val cx = boxes[at] / size + anchors[i * 2].toDouble()
            val cy = boxes[at + 1] / size + anchors[i * 2 + 1].toDouble()
            val w = boxes[at + 2] / size
            val h = boxes[at + 3] / size
            return doubleArrayOf(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
        }
        val chosen = box(best)
        fun overlap(other: DoubleArray): Double {
            val ix = min(chosen[2], other[2]) - max(chosen[0], other[0])
            val iy = min(chosen[3], other[3]) - max(chosen[1], other[1])
            if (ix <= 0.0 || iy <= 0.0) return 0.0
            val both = ix * iy
            val either = (chosen[2] - chosen[0]) * (chosen[3] - chosen[1]) + (other[2] - other[0]) * (other[3] - other[1]) - both
            return if (either > 0.0) both / either else 0.0
        }

        // The first two of each place's four points: the middle of the hips, and the point that gives size and turn.
        fun point(i: Int, k: Int) = boxes[i * BOX_VALUES + 4 + k] / size + anchors[i * 2 + k % 2].toDouble()
        var total = 0.0
        val sum = DoubleArray(4)
        for (i in 0 until ANCHORS) {
            if (sure[i] < MIN_SCORE || boxes[i * BOX_VALUES + 2] < 0f || boxes[i * BOX_VALUES + 3] < 0f) continue
            if (overlap(box(i)) <= MIN_OVERLAP) continue
            total += sure[i]
            for (k in 0 until 4) sum[k] += point(i, k) * sure[i]
        }
        val points = DoubleArray(4) { if (total > 0.0) sum[it] / total else point(best, it) }

        // Out of the padded square and into the picture's pixels.
        val side = max(width, height).toDouble()
        val padX = (1.0 - width / side) / 2.0
        val padY = (1.0 - height / side) / 2.0
        fun x(share: Double) = (share - padX) / (1.0 - 2.0 * padX) * width
        fun y(share: Double) = (share - padY) / (1.0 - 2.0 * padY) * height
        return Detected(bestScore.toFloat(), roi(x(points[0]), y(points[1]), x(points[2]), y(points[3])))
    }

    /**
     * The square round a body from two points: its middle, and a point as far from it as
     * half the body's size. The square is turned so the line between them points up.
     */
    fun roi(cx: Double, cy: Double, sx: Double, sy: Double): Roi {
        val side = 2.0 * sqrt((sx - cx) * (sx - cx) + (sy - cy) * (sy - cy)) * ROI_SCALE
        val angle = PI / 2 - atan2(-(sy - cy), sx - cx)
        val rotation = angle - 2 * PI * floor((angle + PI) / (2 * PI))
        return Roi(cx, cy, side, side, rotation)
    }

    /**
     * The joints from what the landmark model gave for the square [roi]: [raw], five
     * numbers a point, and [heatmap], which sharpens where each is. In the picture's
     * pixels, with depth in the same unit.
     */
    fun joints(raw: FloatArray, heatmap: FloatArray?, roi: Roi): Joints {
        val size = LANDMARK_SIZE.toDouble()
        val xs = DoubleArray(POINTS) { raw[it * 5] / size }
        val ys = DoubleArray(POINTS) { raw[it * 5 + 1] / size }
        if (heatmap != null) refine(xs, ys, heatmap)
        val cosR = cos(roi.rotation)
        val sinR = sin(roi.rotation)
        val px = DoubleArray(POINTS) { (cosR * (xs[it] - 0.5) - sinR * (ys[it] - 0.5)) * roi.w + roi.cx }
        val py = DoubleArray(POINTS) { (sinR * (xs[it] - 0.5) + cosR * (ys[it] - 0.5)) * roi.h + roi.cy }
        val joints = List(JOINTS) {
            Landmark(
                x = px[it].toFloat(),
                y = py[it].toFloat(),
                z = (raw[it * 5 + 2] / size * roi.w).toFloat(),
                visibility = sigmoid(raw[it * 5 + 3].toDouble()).toFloat(),
                presence = sigmoid(raw[it * 5 + 4].toDouble()).toFloat(),
            )
        }
        return Joints(joints, roi(px[AUX_CENTRE], py[AUX_CENTRE], px[AUX_SCALE], py[AUX_SCALE]))
    }

    /** Moves each point to the weighed middle of the heatmap round it, where the heatmap is sure there. */
    private fun refine(xs: DoubleArray, ys: DoubleArray, heatmap: FloatArray) {
        val n = HEATMAP_SIZE
        val reach = (KERNEL - 1) / 2
        for (i in 0 until POINTS) {
            val col = (xs[i] * n).toInt()
            val row = (ys[i] * n).toInt()
            if (col < 0 || col >= n || row < 0 || row >= n) continue
            var total = 0.0
            var cols = 0.0
            var rows = 0.0
            var highest = 0.0
            for (r in max(0, row - reach) until min(n, row + reach + 1)) {
                for (c in max(0, col - reach) until min(n, col + reach + 1)) {
                    val sure = sigmoid(heatmap[(r * n + c) * POINTS + i].toDouble())
                    total += sure
                    highest = max(highest, sure)
                    cols += c * sure
                    rows += r * sure
                }
            }
            if (highest >= 0.5 && total > 0.0) {
                xs[i] = cols / n / total
                ys[i] = rows / n / total
            }
        }
    }
}

/**
 * Steadies the joints from one picture to the next as MediaPipe does: each number is
 * weighed with what it was, almost wholly while it is still and hardly at all while it
 * moves fast (a one euro filter, on the body's own scale), and how visible each joint is
 * is weighed a tenth new to nine tenths old.
 */
class Steady {
    private class Value {
        private var raw = 0.0
        private var kept = 0.0
        private var speed = 0.0
        private var begun = false

        fun next(value: Double, scale: Double, frequency: Double): Double {
            val moved = if (begun) (value - raw) * scale * frequency else 0.0
            speed = if (begun) alpha(SPEED_CUTOFF, frequency).let { it * moved + (1 - it) * speed } else moved
            val a = alpha(MIN_CUTOFF + BETA * abs(speed), frequency)
            kept = if (begun) a * value + (1 - a) * kept else value
            raw = value
            begun = true
            return kept
        }

        private fun alpha(cutoff: Double, frequency: Double) = 1.0 / (1.0 + frequency / (2 * PI * cutoff))
    }

    private val values = Array(BlazePose.JOINTS * 3) { Value() }
    private val seen = FloatArray(BlazePose.JOINTS)
    private var last = 0L
    private var frequency = 30.0
    private var begun = false

    /** The joints of the picture taken at [at] milliseconds, steadied; [roi] is the square round the body. */
    fun next(at: Long, joints: List<Landmark>, roi: Roi): List<Landmark> {
        if (begun && at <= last) return joints
        if (begun) frequency = 1000.0 / (at - last)
        last = at
        val scale = 1.0 / max(1e-6, (roi.w + roi.h) / 2)
        val out = joints.mapIndexed { i, joint ->
            seen[i] = if (begun) 0.1f * joint.visibility + 0.9f * seen[i] else joint.visibility
            Landmark(
                x = values[i * 3].next(joint.x.toDouble(), scale, frequency).toFloat(),
                y = values[i * 3 + 1].next(joint.y.toDouble(), scale, frequency).toFloat(),
                z = values[i * 3 + 2].next(joint.z.toDouble(), scale, frequency).toFloat(),
                visibility = seen[i],
                presence = joint.presence,
            )
        }
        begun = true
        return out
    }

    private companion object {
        const val MIN_CUTOFF = 0.05
        const val BETA = 80.0
        const val SPEED_CUTOFF = 1.0
    }
}
