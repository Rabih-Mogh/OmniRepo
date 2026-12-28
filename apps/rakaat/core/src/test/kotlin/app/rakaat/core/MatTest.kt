package app.rakaat.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The prayer mat made out in pictures drawn by rule: a floor, a mat lying on it, and a
 * dark upright shape for the person standing on the mat's foot end, as a camera at a
 * given height, distance and lean would see them.
 */
class MatTest {

    /**
     * A room and where the camera stands in it. Lengths are in the person's heights.
     *
     * @param share how high the camera is, as a share of the person's height
     * @param away how far the camera is from the feet
     * @param lift how far the camera looks up, in degrees
     * @param turn which way the mat's head end lies from the feet: 0 toward the camera, 90 to its right, 180 away from it
     * @param heel how far along the mat the feet stand, as a share of its length
     * @param aside how far off the mat's middle line the feet stand, as a share of its width
     * @param mat how light the mat is, or null for no mat; [band] the same for a band round its edge, and [woven] for a pattern in it
     * @param blob how light a body lying over the head end is, or null for none
     * @param gain how much brighter the whole picture is than it would be
     * @param lens how far the lens is from the picture, in its longer sides
     */
    private class Scene(
        val share: Float,
        val away: Float,
        val lift: Float,
        val turn: Float,
        val wide: Float = 0.4f,
        val long: Float = 0.68f,
        val heel: Float = 0.15f,
        val aside: Float = 0f,
        val floor: Int = 120,
        val mat: Int? = 190,
        val band: Int? = null,
        val woven: Boolean = false,
        val tiles: Boolean = false,
        val noise: Int = 0,
        val blob: Int? = null,
        val gain: Float = 1f,
        val lens: Float = 0.85f,
    ) {
        val width = 480f
        val height = 640f
        val focal = lens * height

        // Everything in heights of the camera, which is what the finder works in.
        private val stature = 1f / share
        private val feetZ = away * stature
        private val sin = sin(Math.toRadians(lift.toDouble())).toFloat()
        private val cos = cos(Math.toRadians(lift.toDouble())).toFloat()
        private val headX = sin(Math.toRadians(turn.toDouble())).toFloat()
        private val headZ = -cos(Math.toRadians(turn.toDouble())).toFloat()
        val length = long * stature
        private val breadth = wide * stature

        /** Where a place on the floor is in the picture, [up] over it. */
        private fun pixel(x: Float, z: Float, up: Float = 0f): Point {
            val under = 1f - up
            val ahead = z * cos - under * sin
            return Point(width / 2 + focal * x / ahead, height / 2 + focal * (under * cos + z * sin) / ahead)
        }

        /** The place on the floor a pixel shows. */
        fun floor(x: Float, y: Float): Pair<Float, Float>? {
            val below = (y - height / 2) * cos - focal * sin
            if (below <= 0f) return null
            val ahead = (y - height / 2) * sin + focal * cos
            return (x - width / 2) / below to ahead / below
        }

        /** A place on the mat, [along] it from its foot end and [over] from its middle line, on the floor. */
        private fun onMat(along: Float, over: Float): Pair<Float, Float> {
            val a = along - heel * length
            val b = over - aside * breadth
            return (a * headX - b * headZ) to (feetZ + a * headZ + b * headX)
        }

        /** The mat's corners on the floor: the two of the foot end, then the two of the head end. */
        val corners: List<Pair<Float, Float>>
            get() = listOf(onMat(0f, -breadth / 2), onMat(0f, breadth / 2), onMat(length, breadth / 2), onMat(length, -breadth / 2))

        val cornersInView: Boolean
            get() = corners.all { (x, z) -> pixel(x, z).let { it.x in 0f..width && it.y in 0f..height } }

        /** The person: a joint [out] to one side of the middle and [up] over the floor, as a share of the height. */
        private fun joint(out: Float, up: Float) = pixel(out * stature, feetZ, up * stature).copy(sure = 0.9f)

        val pose: Pose
            get() {
                fun side(way: Float) = mapOf(
                    Joint.EAR to joint(way * 0.045f, 0.93f), Joint.SHOULDER to joint(way * 0.13f, 0.82f),
                    Joint.ELBOW to joint(way * 0.15f, 0.62f), Joint.WRIST to joint(way * 0.15f, 0.47f),
                    Joint.HIP to joint(way * 0.075f, 0.52f), Joint.KNEE to joint(way * 0.07f, 0.28f),
                    Joint.ANKLE to joint(way * 0.06f, 0.045f), Joint.HEEL to joint(way * 0.06f, 0.012f),
                    Joint.TOE to joint(way * 0.07f, 0.01f),
                )
                return Pose(width, height, joint(0f, 0.93f), side(-1f), side(1f), lift = lift, focal = focal)
            }

        /** How light the floor is at a place, with whatever lies on it. */
        private fun ground(x: Float, z: Float): Int {
            val a = x * headX + (z - feetZ) * headZ + heel * length
            val b = -x * headZ + (z - feetZ) * headX + aside * breadth
            if (blob != null && hypot((a - 0.82f * length) / (0.3f * length), b / (0.6f * breadth)) <= 1f) return blob
            if (mat != null && a in 0f..length && abs(b) <= breadth / 2) {
                val edge = 0.07f * breadth
                if (band != null && (a < edge || a > length - edge || abs(b) > breadth / 2 - edge)) return band
                if (!woven) return mat
                val square = 0.09f * stature
                return mat + if ((floor(a / square).toInt() + floor((b + breadth) / square).toInt()) % 2 == 0) 22 else -22
            }
            if (tiles) {
                val tile = 0.33f * stature
                val line = 0.016f * stature
                if (x - floor(x / tile) * tile < line || z - floor(z / tile) * tile < line) return 85
            }
            return floor
        }

        /** How light the room is along the line of sight through a pixel. */
        private fun sight(x: Float, y: Float): Int {
            val across = x - width / 2
            val below = (y - height / 2) * cos - focal * sin
            val ahead = (y - height / 2) * sin + focal * cos
            // The person, flat on to the camera: legs, trunk and head.
            if (ahead > 0f) {
                val reach = feetZ / ahead
                val out = abs(across * reach) / stature
                val up = (1f - below * reach) / stature
                val half = when {
                    up < 0f || up > 1f -> -1f
                    up < 0.5f -> 0.085f
                    up < 0.87f -> 0.15f
                    else -> 0.06f
                }
                if (out <= half) return 35
            }
            if (below <= 0f) return 150
            return ground(across / below, ahead / below)
        }

        /** The picture, a quarter of the pose's size each way, each pixel the middle of four lines of sight. */
        fun grey(): Grey {
            val columns = 180
            val rows = 240
            val random = Random(7)
            val pixels = ByteArray(columns * rows)
            for (row in 0 until rows) {
                for (column in 0 until columns) {
                    var sum = 0
                    for (dy in 0..1) for (dx in 0..1) {
                        sum += sight((column + 0.25f + 0.5f * dx) * width / columns, (row + 0.25f + 0.5f * dy) * height / rows)
                    }
                    val grain = if (noise > 0) random.nextInt(-noise, noise + 1) else 0
                    pixels[row * columns + column] = ((sum / 4f + grain) * gain).toInt().coerceIn(0, 255).toByte()
                }
            }
            return Grey(columns, rows, pixels)
        }

        /** How far the mat found is from the one that was laid, at its worst corner, as a share of the mat's length. */
        fun off(found: Mat): Float {
            val places = found.corners.map { floor(it.x, it.y) ?: return Float.MAX_VALUE }
            fun worst(mine: List<Pair<Float, Float>>, true2: List<Pair<Float, Float>>) =
                mine.maxOf { (x, z) -> true2.minOf { hypot(it.first - x, it.second - z) } }
            return max(worst(places.take(2), corners.take(2)), worst(places.drop(2), corners.drop(2))) / length
        }
    }

    private fun found(scene: Scene): Mat {
        assertTrue(scene.cornersInView, "the scene has to have the whole mat in the picture")
        val mat = assertNotNull(Mats.find(scene.grey(), scene.pose), "no mat was made out")
        val off = scene.off(mat)
        assertTrue(off <= 0.06f, "the mat found is ${"%.3f".format(off)} of its length off")
        assertEquals(4, mat.corners.size)
        assertEquals(96, mat.cells.size)
        return mat
    }

    private val front = Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 0f)
    private val side = Scene(share = 0.8f, away = 1.5f, lift = -5f, turn = 90f)
    private val diagonal = Scene(share = 0.6f, away = 1.8f, lift = 0f, turn = 45f)
    private val behind = Scene(share = 0.7f, away = 1.5f, lift = 0f, turn = 180f)

    @Test
    fun `a mat is found from the front, its head end toward the camera`() {
        assertFalse(found(front).behind)
        assertFalse(found(Scene(share = 0.9f, away = 1.8f, lift = -10f, turn = 0f)).behind)
        assertFalse(found(Scene(share = 0.5f, away = 1.8f, lift = 0f, turn = 0f)).behind)
    }

    @Test
    fun `a mat is found from the side`() {
        assertFalse(found(side).behind)
        assertFalse(found(Scene(share = 0.6f, away = 1.6f, lift = 5f, turn = 270f)).behind)
        assertFalse(found(Scene(share = 1f, away = 1.7f, lift = -10f, turn = 270f)).behind)
    }

    @Test
    fun `a mat is found from a diagonal`() {
        assertFalse(found(diagonal).behind)
        assertFalse(found(Scene(share = 0.8f, away = 1.7f, lift = -10f, turn = 315f)).behind)
    }

    @Test
    fun `a mat is found from behind, and its head end is known to be hidden`() {
        assertTrue(found(behind).behind)
        // A phone leant well back, with a lens wide enough to have the floor in its picture all the same.
        assertTrue(found(Scene(share = 0.5f, away = 1.8f, lift = 15f, turn = 180f, lens = 0.65f)).behind)
        assertTrue(found(Scene(share = 0.9f, away = 1.4f, lift = -8f, turn = 150f)).behind)
    }

    @Test
    fun `a mat is found whatever it looks like`() {
        // Darker than the floor, and not standing in its middle.
        found(Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 0f, floor = 170, mat = 70, aside = 0.15f))
        // A band round its edge and a pattern in it, in a picture with grain.
        found(Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 20f, mat = 175, band = 215, woven = true, noise = 5))
        found(Scene(share = 0.8f, away = 1.5f, lift = -5f, turn = 90f, floor = 150, mat = 80, band = 50, woven = true, noise = 5))
        // On a tiled floor.
        found(Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 0f, floor = 150, mat = 60, tiles = true))
        // Wide and short, narrow and long, and stood on a third of the way along.
        found(Scene(share = 0.7f, away = 1.7f, lift = -8f, turn = 60f, wide = 0.45f, long = 0.62f, heel = 0.3f))
        found(Scene(share = 0.7f, away = 1.7f, lift = -8f, turn = 0f, wide = 0.36f, long = 0.72f, heel = 0.08f))
    }

    @Test
    fun `no mat is made out where none lies`() {
        assertNull(Mats.find(Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 0f, mat = null).grey(), front.pose))
        assertNull(Mats.find(Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 0f, mat = null, noise = 8).grey(), front.pose))
        // Tiles: lines the size of a mat's sides, with the same floor either side of each.
        for (scene in listOf(front, side, diagonal, behind)) {
            val tiled = Scene(scene.share, scene.away, scene.lift, scene.turn, mat = null, floor = 150, tiles = true)
            assertNull(Mats.find(tiled.grey(), tiled.pose), "a mat was made out of tiles at ${scene.turn}")
        }
    }

    @Test
    fun `a rug far larger than a mat is not one`() {
        val rug = Scene(share = 0.6f, away = 1.8f, lift = -10f, turn = 0f, wide = 1.4f, long = 1.3f, heel = 0.5f)
        assertNull(Mats.find(rug.grey(), rug.pose))
        val runner = Scene(share = 0.8f, away = 1.5f, lift = -5f, turn = 90f, wide = 0.4f, long = 1.6f, heel = 0.5f)
        assertNull(Mats.find(runner.grey(), runner.pose))
    }

    @Test
    fun `nothing is made of a picture with no feet or no floor in it`() {
        val pose = front.pose
        val footless = Pose(
            pose.width, pose.height, pose.nose,
            pose.left.mapValues { it.value.copy(sure = 0.1f) }, pose.right.mapValues { it.value.copy(sure = 0.1f) },
            pose.lift, pose.focal,
        )
        assertNull(Mats.find(front.grey(), footless))
        // Looking so far up that the feet are over the horizon.
        assertNull(Mats.find(front.grey(), Pose(pose.width, pose.height, pose.nose, pose.left, pose.right, lift = 60f, focal = pose.focal)))
    }

    @Test
    fun `the head end is uncovered as it lay, and in a brighter picture`() {
        for (scene in listOf(front, side, diagonal)) {
            val watch = MatWatch(found(scene), scene.width, scene.height)
            assertNull(watch.covered(scene.grey()), "nothing can be said before it has been seen uncovered")
            watch.rest(scene.grey())
            assertEquals(0f, watch.covered(scene.grey()))
            val brighter = Scene(scene.share, scene.away, scene.lift, scene.turn, gain = 1.25f)
            assertTrue(watch.covered(brighter.grey())!! < 0.2f)
            val darker = Scene(scene.share, scene.away, scene.lift, scene.turn, gain = 0.8f, noise = 4)
            assertTrue(watch.covered(darker.grey())!! < 0.2f)
        }
    }

    @Test
    fun `a body over the head end covers it`() {
        for (scene in listOf(front, side, diagonal)) {
            val watch = MatWatch(found(scene), scene.width, scene.height)
            watch.rest(scene.grey())
            val down = Scene(scene.share, scene.away, scene.lift, scene.turn, blob = 90)
            assertTrue(watch.covered(down.grey())!! > 0.6f, "covered ${watch.covered(down.grey())} at ${scene.turn}")
            // In a picture that has got brighter meanwhile as well.
            val lit = Scene(scene.share, scene.away, scene.lift, scene.turn, blob = 90, gain = 1.2f)
            assertTrue(watch.covered(lit.grey())!! > 0.6f)
        }
    }

    @Test
    fun `a head end hidden behind the body says nothing`() {
        val watch = MatWatch(found(behind), behind.width, behind.height)
        watch.rest(behind.grey())
        assertNull(watch.covered(behind.grey()))
    }

    @Test
    fun `a smaller or larger copy of the picture is read the same`() {
        val watch = MatWatch(found(front), front.width, front.height)
        val picture = front.grey()
        watch.rest(picture)
        // The same picture at half the size each way.
        val small = Grey(90, 120, ByteArray(90 * 120) { picture.pixels[(it / 90) * 2 * 180 + (it % 90) * 2] })
        assertTrue(watch.covered(small)!! < 0.1f)
    }

    @Test
    fun `finding a mat takes a moment and no more`() {
        val picture = front.grey()
        val pose = front.pose
        repeat(8) { Mats.find(picture, pose) }
        val from = System.nanoTime()
        repeat(10) { Mats.find(picture, pose) }
        val ms = (System.nanoTime() - from) / 10 / 1e6
        println("Mats.find: ${"%.1f".format(ms)} ms")
        assertTrue(ms < 60, "finding a mat took $ms ms")
    }
}
