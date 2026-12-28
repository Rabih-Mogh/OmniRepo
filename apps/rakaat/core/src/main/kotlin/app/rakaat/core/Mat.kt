package app.rakaat.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A small grey copy of the camera's upright picture: one byte a pixel, rows from the top. */
class Grey(val width: Int, val height: Int, val pixels: ByteArray) {

    /**
     * How light the picture is at a place given in pixels of this copy, weighed from the
     * four pixels round it, from 0 to 255. Not a number outside the picture.
     */
    internal fun at(x: Float, y: Float): Float {
        if (x < -0.5f || y < -0.5f || x > width - 0.5f || y > height - 0.5f) return Float.NaN
        val across = x.coerceIn(0f, width - 1f)
        val down = y.coerceIn(0f, height - 1f)
        val left = min(across.toInt(), width - 2).coerceAtLeast(0)
        val top = min(down.toInt(), height - 2).coerceAtLeast(0)
        val right = min(left + 1, width - 1)
        val bottom = min(top + 1, height - 1)
        val fx = across - left
        val fy = down - top
        val upper = level(left, top) * (1 - fx) + level(right, top) * fx
        val lower = level(left, bottom) * (1 - fx) + level(right, bottom) * fx
        return upper * (1 - fy) + lower * fy
    }

    /** The middle of the three by three pixels round a place, which one pixel's noise hardly moves. */
    internal fun box(x: Float, y: Float): Float {
        val across = floor(x).toInt()
        val down = floor(y).toInt()
        if (across < 0 || down < 0 || across >= width || down >= height) return Float.NaN
        var sum = 0f
        var count = 0
        for (row in max(down - 1, 0)..min(down + 1, height - 1)) {
            for (column in max(across - 1, 0)..min(across + 1, width - 1)) {
                sum += level(column, row)
                count++
            }
        }
        return sum / count
    }

    /** How light the whole picture is, from every third pixel of every third row. */
    internal fun mean(): Float {
        var sum = 0L
        var count = 0
        var row = 0
        while (row < height) {
            var column = 0
            while (column < width) {
                sum += level(column, row).toLong()
                count++
                column += 3
            }
            row += 3
        }
        return if (count == 0) 0f else sum.toFloat() / count
    }

    private fun level(column: Int, row: Int): Float = (pixels[row * width + column].toInt() and 0xFF).toFloat()
}

/**
 * The prayer mat as it lies in the picture.
 *
 * @param corners the mat's four corners in the pose's own pixels: the two of the foot
 *   end, then the two of the head end, going round
 * @param cells places in the same pixels spread evenly over the head end of the mat, the
 *   last 30% of its length and 10% in from its sides, which is where the head and the
 *   hands come down in sujud
 * @param behind whether the head end is further from the camera than the feet, as it is
 *   with the camera behind the person, where the body hides it
 */
data class Mat(val corners: List<Point>, val cells: List<Point>, val behind: Boolean)

/**
 * Makes the prayer mat out in a picture of the body standing on its foot end.
 *
 * A mat is a rectangle lying on the floor, and the floor is the one thing in the picture
 * whose shape is known: from how the camera is leant and how wide it sees, every pixel
 * below the horizon is a place on the floor. So the floor round the feet is drawn out as
 * it would look from straight above, and the mat is looked for there, where its sides are
 * straight, parallel and square to one another whatever the camera made of them.
 *
 * It is looked for with its long side lying each way round the feet in turn. Its two long
 * sides are where the floor's lightness steps one way and then back the other, either
 * side of the feet; its two ends the same along its length; and all four have to step
 * the same way, the mat lighter than the floor or darker than it all the way round. A line
 * between two tiles steps down and straight up again, and is no side. What is found has
 * to be the size of a mat against the height of the person standing on it, who has to be
 * standing near one end of it and not at its edge.
 *
 * Everything is measured in heights of the camera above the floor, so nothing has to be
 * known of how high the phone stands.
 */
object Mats {
    /** Cells of the floor as drawn from above, to the person's height. */
    private const val CELLS = 56

    /** How far the drawing reaches from the feet, in the person's heights. */
    private const val REACH = 1.2f

    /** The mat against the person's height, and its length against its width. */
    private const val NARROWEST = 0.3f
    private const val WIDEST = 0.6f
    private const val SHORTEST = 0.5f
    private const val LONGEST = 0.9f
    private const val SQUAREST = 1.3f
    private const val SLIMMEST = 2.1f

    /** The feet stand within this share of the length from the foot end, and of the width from the middle. */
    private const val FOOT_END = 0.4f
    private const val MIDDLE = 0.3f

    /** A side's step has to be this many times the floor's own unevenness, and this many grey levels. */
    private const val TIMES = 4f
    private const val LEVELS = 6f

    /** How much of the mat's outline has to be in sight for it to be believed, and how many places of each side. */
    private const val IN_SIGHT = 0.4f
    private const val FEW = 3

    /** Where the nose is, as a share of the person's height. */
    private const val NOSE = 0.93f

    /** The mat's length and width are tried lying every so many degrees, then every degree round the best. */
    private const val STEP = 5
    private const val FINE = 4

    /** How many of the strongest steps are tried for each side. */
    private const val TRIED = 3

    /** A side is judged from this many places inside and outside it to this many. */
    private const val INNER = 2
    private const val OUTER = 6

    /** A rectangle found on the floor as drawn from above, in cells from the feet. */
    private class Found(
        val turn: Float,
        val foot: Int,
        val head: Int,
        val near: Int,
        val far: Int,
        val sharp: Float,
    ) {
        val area: Int get() = (head - foot) * (far - near)
    }

    /**
     * Null when no mat is made out. [pose] is the picture as it was taken, not levelled,
     * with the body standing on the mat's foot end. A phone that can't tell how it is leant
     * is taken to look level, and one that can't tell how wide it sees to see as a phone does.
     */
    fun find(grey: Grey, pose: Pose): Mat? {
        if (pose.width <= 0f || pose.height <= 0f || grey.width < 8 || grey.height < 8) return null
        val focal = pose.focal?.takeIf { it > 0f } ?: (Session.LENS * max(pose.width, pose.height))
        val eye = Eye(pose.width, pose.height, focal, pose.lift ?: 0f)

        // Where the feet touch the floor: the heels and toes where they are read, the ankles otherwise.
        val soles = listOf(Joint.HEEL, Joint.TOE).flatMap { listOfNotNull(pose.left[it], pose.right[it]) }.filter { it.sure >= SURE }
        val feet = soles.ifEmpty { listOfNotNull(pose.left[Joint.ANKLE], pose.right[Joint.ANKLE]).filter { it.sure >= SURE } }
        if (feet.isEmpty() || pose.nose.sure < SURE) return null
        val footX = feet.map { it.x }.average().toFloat()
        val footY = feet.map { it.y }.average().toFloat()
        val stood = eye.floor(footX, footY) ?: return null
        val stature = eye.height(stood.second, pose.nose.y)?.div(NOSE) ?: return null
        // A camera almost on the floor, or far over the head, sees no floor to speak of.
        if (stature < 0.5f || stature > 8f) return null
        val cell = stature / CELLS

        // The floor round the feet as it looks from straight above, the body's own pixels left out.
        val body = hidden(pose, footY)
        val half = (REACH * CELLS).roundToInt()
        val side = 2 * half + 1
        val above = FloatArray(side * side)
        val across = grey.width / pose.width
        val down = grey.height / pose.height
        for (row in 0 until side) {
            for (column in 0 until side) {
                val pixel = eye.pixel(stood.first + (column - half) * cell, stood.second + (row - half) * cell)
                above[row * side + column] = when {
                    pixel == null -> Float.NaN
                    body.any { pixel.first >= it[0] && pixel.first <= it[2] && pixel.second >= it[1] && pixel.second <= it[3] } -> Float.NaN
                    else -> grey.at(pixel.first * across - 0.5f, pixel.second * down - 0.5f)
                }
            }
        }
        val uneven = unevenness(above, side)
        val least = max(TIMES * uneven, LEVELS)

        val search = Search(above, side, half, least)
        val found = mutableListOf<Found>()
        var turn = 0
        while (turn < 360) {
            search.look(turn.toFloat(), found)
            turn += STEP
        }
        val rough = found.maxByOrNull { it.sharp } ?: return null
        for (nudge in -FINE..FINE) if (nudge != 0) search.look(rough.turn + nudge, found)
        val best = found.maxBy { it.sharp }
        // A mat with a band round its edge is two rectangles, one inside the other: the outer one is the mat.
        val mat = found.filter {
            it.turn == best.turn && it.sharp >= 0.5f * best.sharp &&
                it.foot <= best.foot && it.head >= best.head && it.near <= best.near && it.far >= best.far
        }.maxWith(compareBy<Found> { it.area }.thenBy { it.sharp })

        // From cells along and across the mat back to the floor, and from the floor to the picture.
        val angle = Math.toRadians(mat.turn.toDouble())
        val alongX = cos(angle).toFloat()
        val alongZ = sin(angle).toFloat()
        fun place(along: Float, over: Float): Point? {
            val x = stood.first + (along * alongX - over * alongZ) * cell
            val z = stood.second + (along * alongZ + over * alongX) * cell
            return eye.pixel(x, z)?.let { Point(it.first, it.second) }
        }
        val foot = mat.foot.toFloat()
        val head = mat.head.toFloat()
        val near = mat.near.toFloat()
        val far = mat.far.toFloat()
        val corners = listOf(place(foot, near), place(foot, far), place(head, far), place(head, near)).map { it ?: return null }
        val length = head - foot
        val width = far - near
        val cells = buildList {
            for (row in 0 until ROWS) {
                for (column in 0 until COLUMNS) {
                    val along = head - 0.3f * length * (row + 0.5f) / ROWS
                    val over = near + width * (0.1f + 0.8f * (column + 0.5f) / COLUMNS)
                    place(along, over)?.let { add(it) }
                }
            }
        }
        if (cells.size < ROWS * COLUMNS) return null

        // The head end lies behind the body when it is further off than the feet, as the camera looks.
        val middle = (near + far) / 2
        val outX = head * alongX - middle * alongZ
        val outZ = head * alongZ + middle * alongX
        val off = hypot(stood.first, stood.second).coerceAtLeast(1e-6f)
        val away = (outX * stood.first + outZ * stood.second) / off
        return Mat(corners, cells, behind = away >= 0.5f * hypot(outX, outZ))
    }

    /** The head end is watched at this many places along the mat and across it. */
    private const val ROWS = 8
    private const val COLUMNS = 12

    /**
     * The body's own pixels, as two boxes in the pose's pixels: one round the head, the
     * arms and the trunk, and a narrower one round the legs, so that the floor either
     * side of the legs stays in sight.
     */
    private fun hidden(pose: Pose, footY: Float): List<FloatArray> {
        fun read(vararg joints: Joint) = joints.flatMap { listOfNotNull(pose.left[it], pose.right[it]) }.filter { it.sure >= SURE }
        val margin = 0.04f * (footY - pose.nose.y).coerceAtLeast(0f)
        val hips = read(Joint.HIP)
        val waist = if (hips.isEmpty()) (pose.nose.y + footY) / 2 else hips.map { it.y }.average().toFloat()
        val upper = read(Joint.EAR, Joint.SHOULDER, Joint.ELBOW, Joint.WRIST, Joint.HIP) + pose.nose
        val legs = read(Joint.HIP, Joint.KNEE, Joint.ANKLE, Joint.HEEL, Joint.TOE)
        val boxes = mutableListOf(
            floatArrayOf(upper.minOf { it.x } - margin, pose.nose.y - 3 * margin, upper.maxOf { it.x } + margin, waist),
        )
        if (legs.isNotEmpty()) {
            boxes += floatArrayOf(legs.minOf { it.x } - margin, waist, legs.maxOf { it.x } + margin, legs.maxOf { it.y } + 0.3f * margin)
        }
        return boxes
    }

    /** How much the floor's lightness changes from one place to the next but one, as a rule: the middle of all such changes. */
    private fun unevenness(above: FloatArray, side: Int): Float {
        val changes = ArrayList<Float>()
        var row = 1
        while (row < side - 1) {
            var column = 1
            while (column < side - 1) {
                val change = above[row * side + column + 1] - above[row * side + column - 1]
                if (!change.isNaN()) changes += abs(change)
                column += 2
            }
            row += 2
        }
        if (changes.size < 50) return Float.MAX_VALUE
        changes.sort()
        return changes[changes.size / 2]
    }

    /** The camera: where a pixel is on the floor, and where a place on the floor is in the picture. */
    private class Eye(width: Float, height: Float, private val focal: Float, lift: Float) {
        private val cx = width / 2
        private val cy = height / 2
        private val sin = sin(Math.toRadians(lift.toDouble())).toFloat()
        private val cos = cos(Math.toRadians(lift.toDouble())).toFloat()

        /** The place on the floor a pixel shows, across and ahead of the camera in its heights. Null at the horizon and over it. */
        fun floor(x: Float, y: Float): Pair<Float, Float>? {
            val below = (y - cy) * cos - focal * sin
            if (below <= 0.02f * focal) return null
            val ahead = (y - cy) * sin + focal * cos
            return (x - cx) / below to ahead / below
        }

        /** The pixel a place on the floor is shown at. Null behind the camera. */
        fun pixel(x: Float, z: Float): Pair<Float, Float>? {
            val ahead = z * cos - sin
            if (ahead <= 0.05f) return null
            return cx + focal * x / ahead to cy + focal * (cos + z * sin) / ahead
        }

        /** How high over the floor, [ahead] of the camera, the thing shown in row [y] is. */
        fun height(ahead: Float, y: Float): Float? {
            val slope = (y - cy) / focal
            val under = cos + slope * sin
            if (under <= 0.1f) return null
            return 1f - ahead * (slope * cos - sin) / under
        }
    }

    /**
     * Looks for the mat lying one way: its length along one line through the feet, the
     * head end the way that line points.
     */
    private class Search(private val above: FloatArray, private val side: Int, private val half: Int, private val least: Float) {
        // The part of the floor looked at: from behind the feet to as far as a mat reaches, and as wide.
        private val back = (0.5f * CELLS).roundToInt()
        private val rows = back + (1.02f * CELLS).roundToInt() + 1
        private val out = (0.58f * CELLS).roundToInt()
        private val columns = 2 * out + 1
        private val turned = FloatArray(rows * columns)
        private val column = FloatArray(columns)
        private val long = FloatArray(2 * columns)
        private val row = FloatArray(rows)
        private val short = FloatArray(rows)

        private fun at(along: Int, over: Int): Float =
            if (along < -back || along >= rows - back || over < -out || over > out) Float.NaN else turned[(along + back) * columns + over + out]

        fun look(turn: Float, into: MutableList<Found>) {
            draw(turn)
            val narrow = (NARROWEST * CELLS)
            val wide = (WIDEST * CELLS)
            // The mat is sure to lie under the first stretch of the line ahead of the feet, however it is
            // placed, and as a rule under the next: which is looked at too, the legs standing in front of
            // the first stretch of one side when the camera is behind and to one side.
            val nears = ArrayList<Int>()
            val fars = ArrayList<Int>()
            val sure = (0.3f * CELLS).toInt()
            for (stretch in 0 until 2) {
                val from = if (stretch == 0) -2 else sure - 2
                val to = if (stretch == 0) sure else 2 * sure - 2
                for (over in -out..out) {
                    var sum = 0f
                    var count = 0
                    for (along in from..to) {
                        val value = at(along, over)
                        if (!value.isNaN()) {
                            sum += value
                            count++
                        }
                    }
                    column[over + out] = if (count >= FEW) sum / count else Float.NaN
                }
                val first = stretch * columns
                for (over in 0 until columns) long[first + over] = step(column, over)
                // Either side of the feet, which stand no nearer an edge than a fifth of the width.
                for (at in strongest(long, first + out - (0.8f * wide).toInt(), first + out - (0.2f * narrow).toInt())) {
                    if (nears.none { it % columns == at % columns }) nears += at
                }
                for (at in strongest(long, first + out + (0.2f * narrow).toInt(), first + out + (0.8f * wide).toInt())) {
                    if (fars.none { it % columns == at % columns }) fars += at
                }
            }
            for (nearAt in nears) {
                for (farAt in fars) {
                    val near = nearAt % columns - out
                    val far = farAt % columns - out
                    val width = far - near
                    if (width < narrow || width > wide) continue
                    if (long[nearAt] * long[farAt] >= 0f) continue
                    if (abs((near + far) / 2f) > MIDDLE * width) continue
                    // Lighter than the floor all round, or darker than it all round.
                    val way = if (long[nearAt] > 0f) 1f else -1f
                    ends(turn, near, far, way, into)
                }
            }
        }

        /** With the long sides taken, the two ends between them. */
        private fun ends(turn: Float, near: Int, far: Int, way: Float, into: MutableList<Found>) {
            for (along in -back until rows - back) {
                var sum = 0f
                var count = 0
                for (over in near + 1..far - 1) {
                    val value = at(along, over)
                    if (!value.isNaN()) {
                        sum += value
                        count++
                    }
                }
                row[along + back] = if (count >= 2) sum / count else Float.NaN
            }
            // Onto the mat at its foot end, and off it again at its head end.
            for (along in 0 until rows) short[along] = max(way * step(row, along), 0f)
            val width = far - near
            val feet = strongest(short, back - (FOOT_END * LONGEST * CELLS).toInt(), back)
            for (along in 0 until rows) short[along] = max(-way * step(row, along), 0f)
            val heads = strongest(short, back + (0.6f * SHORTEST * CELLS).toInt(), back + (LONGEST * CELLS).toInt())
            for (footAt in feet) {
                for (headAt in heads) {
                    val foot = footAt - back
                    val head = headAt - back
                    val length = head - foot
                    if (length < SHORTEST * CELLS || length > LONGEST * CELLS) continue
                    if (length < SQUAREST * width || length > SLIMMEST * width) continue
                    if (-foot > FOOT_END * length) continue
                    val sharp = stands(foot, head, near, far, way) ?: continue
                    into += Found(turn, foot, head, near, far, sharp)
                }
            }
        }

        /**
         * Whether all four sides are sides. A side is taken a stretch at a time, and on
         * each stretch in sight the mat from two to six places inside it and the floor from
         * two to six places outside it have to differ the way the mat does from the floor,
         * and by enough, at every one of those distances: so a line drawn on the floor,
         * with the same floor either side of it, is no side, and nor is a rectangle that
         * only crosses the edge of something larger. Gives how sharply the weakest side
         * steps right at the side, which is what falls off when the rectangle is turned a
         * little from how the mat lies.
         */
        private fun stands(foot: Int, head: Int, near: Int, far: Int, way: Float): Float? {
            var sharp = Float.MAX_VALUE
            var outline = 0
            for (edge in 0 until 4) {
                val long = edge < 2
                // Along the side, and across it from outside to inside.
                val from = if (long) foot + 2 else near + 1
                val to = if (long) head - 2 else far - 1
                val stretches = if (long) 4 else 1
                val enough = if (long) 3 else 2
                var shown = 0
                for (stretch in 0 until stretches) {
                    val first = from + (to - from + 1) * stretch / stretches
                    val last = from + (to - from + 1) * (stretch + 1) / stretches - 1
                    var inside = Float.MAX_VALUE
                    var outside = -Float.MAX_VALUE
                    var insides = 0
                    var outsides = 0
                    var most = 0
                    for (steps in INNER..OUTER) {
                        for (sign in -1..1 step 2) {
                            var sum = 0f
                            var count = 0
                            for (place in first..last) {
                                val value = across(edge, foot, head, near, far, place, sign * steps)
                                if (!value.isNaN()) {
                                    sum += value
                                    count++
                                }
                            }
                            if (count < enough) continue
                            most = max(most, count)
                            if (sign > 0) {
                                inside = min(inside, way * sum / count)
                                insides++
                            } else {
                                outside = max(outside, way * sum / count)
                                outsides++
                            }
                        }
                    }
                    if (insides < 3 || outsides < 3) continue
                    if (inside - outside < least) return null
                    shown += most
                }
                // The body stands in front of most of an end seen from the front or from behind, and of a
                // long side seen from a corner: a little of each side is enough, if enough is seen all told.
                if (shown < FEW) return null
                outline += shown

                var close = 0f
                var count = 0
                for (place in from..to) {
                    val just = across(edge, foot, head, near, far, place, 1) + across(edge, foot, head, near, far, place, 2) -
                        across(edge, foot, head, near, far, place, -1) - across(edge, foot, head, near, far, place, -2)
                    if (just.isNaN()) continue
                    close += just / 2
                    count++
                }
                if (count < 2) return null
                sharp = min(sharp, way * close / count)
            }
            if (outline < IN_SIGHT * 2 * (head - foot - 3 + far - near - 1)) return null
            return sharp.takeIf { it > 0f }
        }

        /** The floor [steps] places inside one of the four sides, or outside it when [steps] is under nought, at a [place] along it. */
        private fun across(edge: Int, foot: Int, head: Int, near: Int, far: Int, place: Int, steps: Int): Float = when (edge) {
            0 -> at(place, near + steps)
            1 -> at(place, far - steps)
            2 -> at(foot + steps, place)
            else -> at(head - steps, place)
        }

        /** How much lighter the three places after [at] are than the three before it. */
        private fun step(values: FloatArray, at: Int): Float {
            if (at < 3 || at > values.size - 4) return Float.NaN
            return (values[at + 1] + values[at + 2] + values[at + 3] - values[at - 1] - values[at - 2] - values[at - 3]) / 3
        }

        /** The places between [from] and [to] where [values] stands highest over its neighbours, strongest first. */
        private fun strongest(values: FloatArray, from: Int, to: Int): List<Int> {
            val peaks = ArrayList<Int>()
            for (at in max(from, 1)..min(to, values.size - 2)) {
                val value = abs(values[at])
                if (value.isNaN() || value < LEVELS) continue
                val before = abs(values[at - 1])
                val after = abs(values[at + 1])
                if ((before.isNaN() || value >= before) && (after.isNaN() || value > after)) peaks += at
            }
            peaks.sortByDescending { abs(values[it]) }
            return peaks.take(TRIED)
        }

        /** The floor from above again, turned so that the mat's length would run along its rows. */
        private fun draw(turn: Float) {
            val angle = Math.toRadians(turn.toDouble())
            val alongX = cos(angle).toFloat()
            val alongZ = sin(angle).toFloat()
            for (along in -back until rows - back) {
                for (over in -out..out) {
                    val x = half + along * alongX - over * alongZ
                    val z = half + along * alongZ + over * alongX
                    turned[(along + back) * columns + over + out] = read(x, z)
                }
            }
        }

        private fun read(x: Float, z: Float): Float {
            if (x < 0f || z < 0f || x > side - 1f || z > side - 1f) return Float.NaN
            val left = min(x.toInt(), side - 2)
            val top = min(z.toInt(), side - 2)
            val fx = x - left
            val fz = z - top
            val at = top * side + left
            val whole = (above[at] * (1 - fx) + above[at + 1] * fx) * (1 - fz) + (above[at + side] * (1 - fx) + above[at + side + 1] * fx) * fz
            if (!whole.isNaN()) return whole
            // Beside the body or the picture's edge: weighed from those of the four that are in sight, if they are most of it.
            var sum = 0f
            var weight = 0f
            for (corner in 0 until 4) {
                val value = above[at + (corner and 1) + (corner shr 1) * side]
                if (value.isNaN()) continue
                val share = (if (corner and 1 == 0) 1 - fx else fx) * (if (corner shr 1 == 0) 1 - fz else fz)
                sum += value * share
                weight += share
            }
            return if (weight < 0.5f) Float.NaN else sum / weight
        }
    }
}

/**
 * Says how much of the mat's head end is covered, against how it lay uncovered. Folded
 * down in sujud is how a body is read worst, and it is also the one time the head end of
 * the mat is under it: so the mat can say what the body's joints can't.
 *
 * @param width the pose's width, and [height] its height, which the mat's places are in;
 *   the grey pictures looked at may be of any size
 */
class MatWatch(val mat: Mat, private val width: Float, private val height: Float) {
    private var bare: FloatArray? = null
    private var light = 0f

    /** The head end as it lies now is how it lies uncovered: called while the body stands. */
    fun rest(grey: Grey) {
        bare = read(grey)
        light = grey.mean()
    }

    /**
     * The share of the head end's places that no longer look as they did, 0 to 1, allowing
     * for the whole picture having got brighter or darker. Null before [rest], when too
     * little of the head end is in the picture, and always when the mat's head end is
     * behind the body.
     */
    fun covered(grey: Grey): Float? {
        if (mat.behind) return null
        val bare = bare ?: return null
        val now = read(grey)
        val gain = if (light > 1f) grey.mean() / light else 1f
        var seen = 0
        var changed = 0
        for (at in bare.indices) {
            if (bare[at].isNaN() || now[at].isNaN()) continue
            seen++
            val was = gain * bare[at]
            if (abs(now[at] - was) > max(CHANGE, SHARE * was)) changed++
        }
        return if (seen * 2 < bare.size) null else changed.toFloat() / seen
    }

    private fun read(grey: Grey): FloatArray {
        val across = grey.width / width
        val down = grey.height / height
        return FloatArray(mat.cells.size) { grey.box(mat.cells[it].x * across, mat.cells[it].y * down) }
    }

    private companion object {
        /** A place has changed when it is this many grey levels from what it was, or this share of it, whichever is more. */
        const val CHANGE = 18f
        const val SHARE = 0.25f
    }
}
