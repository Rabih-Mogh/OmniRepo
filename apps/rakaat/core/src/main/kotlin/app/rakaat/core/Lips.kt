package app.rakaat.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * What a picture showed besides the body's joints.
 *
 * @param lips how many times more the lower half of the face changed than the upper half
 *   in the last moment, as [Lips] gives it; null when the face wasn't read
 * @param covered how much of the head end of the prayer mat is covered, 0 to 1, as
 *   [MatWatch] gives it; null when no mat is known or its head end can't be seen
 */
data class Sight(val lips: Float? = null, val covered: Float? = null) {
    companion object {
        val NONE = Sight()
    }
}

/**
 * Tells whether the lips are moving, from a small grey picture of the face taken out of
 * each of the camera's pictures: [WIDE] across by [TALL] down, from over the eyes to
 * under the chin, the eyes level.
 *
 * From where a prayer is watched the mouth is a few pixels of the camera's picture, too
 * few to find the lips' own outline. What can be told is that the lower half of the face,
 * the mouth and the jaw, changes while the upper half, the eyes and the nose, stays as it
 * was. So each face is laid over the one from a moment before, slid until their upper
 * halves agree best, which takes out the head's own moving and the unsteadiness of where
 * the face was found, and what is then left different round the mouth is set against
 * what is left different in the upper half. Still lips leave the two alike, about 1;
 * moving lips leave the mouth's twice the upper half's or more.
 *
 * It is a measure of change and not of speech: chewing or a hand at the chin reads the
 * same, and a mouth hidden by its beard, or lips that hardly part, read as still.
 */
class Lips {
    private class Seen(val at: Long, val face: FloatArray)

    private val kept = ArrayDeque<Seen>()

    /**
     * The next picture's face, [WIDE] by [TALL] grey levels on any scale, or null when
     * the face couldn't be taken out of it. Gives the lower half's change over the upper
     * half's, against the face of [APART_MS] before; null when there is none to set it
     * against.
     */
    fun next(at: Long, face: FloatArray?): Float? {
        while (kept.isNotEmpty() && at - kept.first().at > KEEP_MS) kept.removeFirst()
        if (face == null || face.size != WIDE * TALL) return null
        val now = even(face) ?: return null
        val then = kept.lastOrNull { at - it.at >= APART_MS }
        kept.addLast(Seen(at, now))
        then ?: return null

        // Slid by half pixels until the upper halves agree best.
        var best = Float.MAX_VALUE
        var bestX = 0f
        var bestY = 0f
        for (stepY in -REACH * 2..REACH * 2) {
            for (stepX in -REACH * 2..REACH * 2) {
                val left = differ(now, then.face, UPPER, SIDES, stepX / 2f, stepY / 2f, most = false)
                if (left < best) {
                    best = left
                    bestX = stepX / 2f
                    bestY = stepY / 2f
                }
            }
        }
        // Lips change a small part of what is round them, so each half is judged by the
        // fifth of it that changed most: the grain of the picture gives both the same.
        val upper = differ(now, then.face, UPPER, SIDES, bestX, bestY, most = true)
        val mouth = differ(now, then.face, MOUTH, MIDDLE, bestX, bestY, most = true)
        return mouth / maxOf(upper, QUIET)
    }

    /** Nothing seen so far is kept: the next face is the first. */
    fun reset() = kept.clear()

    /** The face with its own brightness and contrast taken out; null for one with nothing in it. */
    private fun even(face: FloatArray): FloatArray? {
        val mean = face.average().toFloat()
        var spread = 0.0
        for (level in face) spread += (level - mean) * (level - mean)
        val deviation = sqrt(spread / face.size).toFloat()
        if (deviation < 1e-3f) return null
        return FloatArray(face.size) { (face[it] - mean) / deviation }
    }

    /**
     * How different the two faces are over [rows] and [cols] with [now] slid by ([dx], [dy]):
     * on average, or over the fifth of it that differs [most].
     */
    private fun differ(now: FloatArray, then: FloatArray, rows: IntRange, cols: IntRange, dx: Float, dy: Float, most: Boolean): Float {
        val count = rows.count() * cols.count()
        if (differences.size < count) differences = FloatArray(count)
        var filled = 0
        var sum = 0f
        for (row in rows) {
            for (col in cols) {
                val off = abs(at(now, col + dx, row + dy) - then[row * WIDE + col])
                differences[filled++] = off
                sum += off
            }
        }
        if (!most) return sum / count
        differences.sort(0, count)
        val fifth = (count / 5).coerceAtLeast(1)
        var top = 0f
        for (index in count - fifth until count) top += differences[index]
        return top / fifth
    }

    private var differences = FloatArray(0)

    /** The face's level at a place between its pixels. */
    private fun at(face: FloatArray, x: Float, y: Float): Float {
        val x0 = floor(x).toInt().coerceIn(0, WIDE - 2)
        val y0 = floor(y).toInt().coerceIn(0, TALL - 2)
        val fx = (x - x0).coerceIn(0f, 1f)
        val fy = (y - y0).coerceIn(0f, 1f)
        val a = face[y0 * WIDE + x0]
        val b = face[y0 * WIDE + x0 + 1]
        val c = face[(y0 + 1) * WIDE + x0]
        val d = face[(y0 + 1) * WIDE + x0 + 1]
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy
    }

    companion object {
        /** The face's picture: this many grey levels across and down. */
        const val WIDE = 40
        const val TALL = 44

        /**
         * How it is cut out of the camera's picture, in lengths of the line from between
         * the eyes to the middle of the mouth: this wide, starting this far above the
         * eyes and reaching this far down in all.
         */
        const val ACROSS = 2.2f
        const val ABOVE = 0.5f
        const val DOWN = 2.4f

        /** The eyes and the nose, from side to side; and the mouth with a little of what is round it. */
        private val UPPER = 3 until 18
        private val SIDES = 3 until WIDE - 3
        private val MOUTH = 22 until 35
        private val MIDDLE = 9 until WIDE - 9

        /** How far one face is slid over the other, in its pixels. */
        private const val REACH = 2

        /** A face is set against the newest one at least this long before it, and none older than [KEEP_MS]. */
        const val APART_MS = 120L
        const val KEEP_MS = 600L

        /** The least the upper half is taken to have changed, so two faces exactly alike don't make anything of nothing. */
        private const val QUIET = 0.04f
    }
}

/**
 * Whether the lips have been moving, from what [Lips] made of the last [WINDOW_MS] of
 * pictures: they are when enough of those pictures had the lower face changing [TALK]
 * times as much as the upper. Once they are, they go on being until hardly any picture
 * says so, since speech has its own short rests.
 */
class Speech {
    private class Read(val at: Long, val moving: Boolean)

    private val reads = ArrayDeque<Read>()

    /** Whether the lips are moving now. */
    var speaking = false
        private set

    /** Whether the face has been read often enough lately for that to mean anything. */
    val readable: Boolean get() = reads.size >= ENOUGH

    /** The next picture: what [Lips] made of it, or null where the face wasn't read. */
    fun see(at: Long, lips: Float?) {
        while (reads.isNotEmpty() && at - reads.first().at > WINDOW_MS) reads.removeFirst()
        if (lips != null) reads.addLast(Read(at, lips >= TALK))
        if (reads.size < ENOUGH) {
            speaking = false
            return
        }
        val share = reads.count { it.moving } / reads.size.toFloat()
        speaking = if (speaking) share >= STOP else share >= START
    }

    fun reset() {
        reads.clear()
        speaking = false
    }

    companion object {
        /** How many times the upper face's change the lower face's has to be, for a picture to count as lips moving. */
        const val TALK = 1.7f

        /** How far back is looked, and how many pictures with a face read there have to be in it. */
        const val WINDOW_MS = 1500L
        const val ENOUGH = 4

        /** The share of those pictures that starts it, and the share under which it stops. */
        const val START = 0.4f
        const val STOP = 0.15f
    }
}
