package app.rakaat

import app.rakaat.pose.BlazePose
import app.rakaat.pose.Landmark
import app.rakaat.pose.Picture
import app.rakaat.pose.Roi
import app.rakaat.pose.Steady
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The arithmetic round the two models that find a body's joints, against a reference
 * written in Python that was itself checked against MediaPipe (its answers agree with
 * MediaPipe's to a hundredth of a pixel). What the models gave for one photograph is
 * kept in the test's resources, with what the reference made of it; the picture sampling
 * is checked on a picture made by rule, against digests of what the reference sampled.
 *
 * The models themselves aren't run here: they only run on a phone.
 */
class BlazePoseTest {
    private fun bytes(name: String): ByteBuffer =
        ByteBuffer.wrap(javaClass.getResourceAsStream("/blazepose/$name")!!.readBytes()).order(ByteOrder.LITTLE_ENDIAN)

    private fun floats(name: String): FloatArray = bytes(name).asFloatBuffer().let { FloatArray(it.remaining()).also(it::get) }

    /** The heatmap with only the cells that are looked at filled in. */
    private fun heatmap(name: String): FloatArray {
        val cells = bytes(name)
        val out = FloatArray(BlazePose.HEATMAP_SIZE * BlazePose.HEATMAP_SIZE * BlazePose.POINTS) { Float.NaN }
        while (cells.hasRemaining()) out[cells.int] = cells.float
        return out
    }

    private val expected: List<List<String>> =
        javaClass.getResourceAsStream("/blazepose/expected.txt")!!.bufferedReader().readLines().filter { it.isNotBlank() }.map { it.split(' ') }

    private fun roi(key: String): Roi = expected.first { it[0] == key }.drop(1).map { it.toDouble() }.let { Roi(it[0], it[1], it[2], it[3], it[4]) }

    private fun joints(key: String): List<Landmark> =
        expected.filter { it[0] == key }.sortedBy { it[1].toInt() }.map { Landmark(it[2].toFloat(), it[3].toFloat(), it[4].toFloat(), it[5].toFloat(), it[6].toFloat()) }

    private fun same(want: Roi, got: Roi) {
        assertEquals(want.cx, got.cx, 1e-3)
        assertEquals(want.cy, got.cy, 1e-3)
        assertEquals(want.w, got.w, 1e-3)
        assertEquals(want.h, got.h, 1e-3)
        assertEquals(want.rotation, got.rotation, 1e-5)
    }

    private fun same(want: List<Landmark>, got: List<Landmark>) {
        assertEquals(33, got.size)
        assertEquals(want.size, got.size)
        for (i in want.indices) {
            assertEquals("x of $i", want[i].x, got[i].x, 2e-3f)
            assertEquals("y of $i", want[i].y, got[i].y, 2e-3f)
            assertEquals("z of $i", want[i].z, got[i].z, 2e-3f)
            assertEquals("visibility of $i", want[i].visibility, got[i].visibility, 1e-5f)
            assertEquals("presence of $i", want[i].presence, got[i].presence, 1e-5f)
        }
    }

    @Test
    fun `the detector looks at 2254 places on three grids`() {
        val anchors = BlazePose.anchors
        assertEquals(2254 * 2, anchors.size)
        fun at(i: Int) = anchors[i * 2] to anchors[i * 2 + 1]
        assertEquals(0.017857144f to 0.017857144f, at(0))
        assertEquals(0.035714287f to 0.035714287f, at(1568))
        assertEquals(0.071428575f to 0.071428575f, at(1960))
        assertEquals(0.9285714f to 0.9285714f, at(2253))
    }

    @Test
    fun `the detector's answer becomes the square round the body`() {
        val found = BlazePose.detect(floats("detector_boxes.bin"), floats("detector_scores.bin"), 640, 427)
        assertNotNull(found)
        assertEquals(expected.first { it[0] == "score" }[1].toFloat(), found!!.score, 1e-5f)
        same(roi("roi"), found.roi)
    }

    @Test
    fun `nobody is found where the detector is sure of nothing`() {
        val unsure = FloatArray(BlazePose.ANCHORS) { -4f }
        assertNull(BlazePose.detect(floats("detector_boxes.bin"), unsure, 640, 427))
    }

    @Test
    fun `the landmark model's answer becomes the joints in the picture and the next square`() {
        val got = BlazePose.joints(floats("landmark_output.bin"), heatmap("heatmap_cells.bin"), roi("roi"))
        same(joints("joint"), got.landmarks)
        same(roi("roi_next"), got.next)
    }

    @Test
    fun `without the heatmap the joints are the model's own`() {
        val got = BlazePose.joints(floats("landmark_output.bin"), null, roi("roi"))
        same(joints("plain"), got.landmarks)
    }

    @Test
    fun `the next picture is read in the square the last one gave`() {
        val got = BlazePose.joints(floats("tracking_landmark_output.bin"), heatmap("tracking_heatmap_cells.bin"), roi("roi_next"))
        same(joints("tracking"), got.landmarks)
        same(roi("tracking_roi_next"), got.next)
    }

    // A picture made by rule, 640 by 427, the same as the reference's.
    private val width = 640
    private val height = 427

    private fun colour(x: Int, y: Int, channel: Int): Int = when (channel) {
        0 -> (x * 3 + y * 5) and 255
        1 -> (x * y + 17) and 255
        else -> ((x shr 2) * 9 + (y shr 1) * 4) and 255
    }

    /** The picture as a camera whose sensor lies [turn] degrees off upright would give it, in rows [spare] bytes too long. */
    private fun picture(turn: Int = 0, spare: Int = 0): Picture {
        val sideways = turn % 180 != 0
        val sensorWidth = if (sideways) height else width
        val sensorHeight = if (sideways) width else height
        val stride = sensorWidth * 4 + spare
        val bytes = ByteArray(stride * sensorHeight) { 0x55 }
        for (y in 0 until height) for (x in 0 until width) {
            // Where the upright pixel lies on the sensor.
            val (sx, sy) = when (turn) {
                90 -> y to height.let { sensorHeight - 1 - x }
                180 -> (sensorWidth - 1 - x) to (sensorHeight - 1 - y)
                270 -> (sensorWidth - 1 - y) to x
                else -> x to y
            }
            for (channel in 0..2) bytes[sy * stride + sx * 4 + channel] = colour(x, y, channel).toByte()
        }
        return Picture(bytes, sensorWidth, sensorHeight, stride, turn)
    }

    private fun digest(picture: Picture, roi: Roi, size: Int, black: Boolean): String {
        val out = FloatArray(size * size * 3)
        // From 0 to 255, so each number is the whole grey level that was sampled.
        picture.read(roi, size, black, 0f, 255f, out)
        val levels = ByteArray(out.size) { out[it].roundToInt().toByte() }
        return MessageDigest.getInstance("SHA-256").digest(levels).joinToString("") { "%02x".format(it) }
    }

    private val turned = Roi(315.8818392799733, 299.58086201252956, 412.5312388372658, 412.5312388372658, -0.04581775356668394)
    private val corner = Roi(40.25, 380.5, 300.0, 300.0, 0.7)
    private val far = Roi(600.75, 20.125, 250.0, 250.0, -2.1)

    @Test
    fun `a picture is sampled grey level for grey level as the reference samples it`() {
        val picture = picture()
        assertEquals(640, picture.width)
        assertEquals(427, picture.height)
        // The whole picture padded to a square with black, as the detector reads it.
        assertEquals("9b06a1b6afd624b8be35e5d0364e25e09fa053c68efbd9309c5642dafb3a25d6", digest(picture, BlazePose.whole(640, 427), 224, black = true))
        // A turned square inside it, and one hanging over the edge, as the landmark model reads them.
        assertEquals("8d6d54773799038055874930edd7c960b705326a483a8e743f2e1983142b7953", digest(picture, turned, 256, black = false))
        assertEquals("4983d33d4052b6240a019b7548e3d67fcfb312baada0f475f723ae212e584a86", digest(picture, corner, 256, black = false))
        assertEquals("d51fd85d4f3e8740ffa1af57a728aabb82103f96d966500fc4fab21aa84b82ae", digest(picture, far, 224, black = true))
    }

    @Test
    fun `however the sensor lies and however long its rows, the upright picture is the same`() {
        for (turn in listOf(0, 90, 180, 270)) {
            val picture = picture(turn, spare = 24)
            assertEquals("turn $turn", 640, picture.width)
            assertEquals("turn $turn", 427, picture.height)
            assertEquals("turn $turn", "8d6d54773799038055874930edd7c960b705326a483a8e743f2e1983142b7953", digest(picture, turned, 256, black = false))
            assertEquals("turn $turn", "d51fd85d4f3e8740ffa1af57a728aabb82103f96d966500fc4fab21aa84b82ae", digest(picture, far, 224, black = true))
        }
    }

    @Test
    fun `black is the low end of the model's range and white the high end`() {
        val white = Picture(ByteArray(8 * 8 * 4) { 0xFF.toByte() }, 8, 8, 32, 0)
        val out = FloatArray(4 * 4 * 3)
        white.read(Roi(4.0, 4.0, 4.0, 4.0, 0.0), 4, black = true, low = -1f, high = 1f, out = out)
        assertTrue(out.all { it == 1f })
        // Wholly outside the picture.
        white.read(Roi(100.0, 100.0, 4.0, 4.0, 0.0), 4, black = true, low = -1f, high = 1f, out = out)
        assertTrue(out.all { it == -1f })
        white.read(Roi(100.0, 100.0, 4.0, 4.0, 0.0), 4, black = false, low = 0f, high = 1f, out = out)
        assertTrue(out.all { it == 1f })
    }

    @Test
    fun `a body turned on its side gets a square turned with it`() {
        // The second point straight above the first: no turn. To its right on the screen: a quarter turn clockwise.
        assertEquals(0.0, BlazePose.roi(100.0, 100.0, 100.0, 60.0).rotation, 1e-9)
        assertEquals(Math.PI / 2, BlazePose.roi(100.0, 100.0, 140.0, 100.0).rotation, 1e-9)
        assertEquals(-Math.PI / 2, BlazePose.roi(100.0, 100.0, 60.0, 100.0).rotation, 1e-9)
        // Twice the distance between the points, and a quarter more.
        assertEquals(100.0, BlazePose.roi(100.0, 100.0, 100.0, 60.0).w, 1e-9)
    }

    private fun still(x: Float) = List(33) { Landmark(x, 50f, -10f, 0.9f, 0.95f) }

    @Test
    fun `a still body is held steady and a moving one is followed`() {
        val square = Roi(100.0, 100.0, 200.0, 200.0, 0.0)
        val steady = Steady()
        var at = 0L
        var out = steady.next(at, still(100f), square)
        assertEquals(100f, out[0].x, 0f)
        // A flicker of two pixels each way, back and forth, comes out at under half of that.
        var widest = 0f
        repeat(60) {
            at += 33
            out = steady.next(at, still(if (it % 2 == 0) 102f else 98f), square)
            widest = maxOf(widest, abs(out[0].x - 100f))
        }
        assertTrue("moved $widest", widest < 1f)
        // A real move of the body is caught up with inside a third of a second.
        repeat(10) {
            at += 33
            out = steady.next(at, still(100f + (it + 1) * 12f), square)
        }
        assertEquals(220f, out[0].x, 6f)
        // How sure a joint is in the picture is passed on as it is.
        assertEquals(0.95f, out[0].presence, 0f)
    }
}
