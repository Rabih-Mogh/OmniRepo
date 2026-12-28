package app.rakaat.core

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The lips, on a face made by rule: two eyes, a nose and a mouth on skin that isn't
 * even, with the grain every camera adds and the unsteadiness there is in where a face is
 * found from one picture to the next. No real face has been read.
 */
class LipsTest {

    /**
     * The face as [Lips] is given it.
     *
     * @param open how far the lips are parted, in the face's own pixels; the chin goes down by half of it
     * @param dx how far the whole face is off where it should be, across and [dy] down
     * @param gain how much brighter the picture is
     */
    private fun face(open: Float, dx: Float = 0f, dy: Float = 0f, gain: Float = 1f, grain: Random? = null): FloatArray {
        fun skin(x: Float, y: Float) = 150f + 14f * sin(0.31f * x + 0.7f) * cos(0.23f * y) + 9f * sin(0.19f * (x + y))
        fun blob(x: Float, y: Float, cx: Float, cy: Float, wide: Float, tall: Float) =
            exp(-((x - cx) * (x - cx) / (wide * wide) + (y - cy) * (y - cy) / (tall * tall)))
        return FloatArray(Lips.WIDE * Lips.TALL) { index ->
            val x = index % Lips.WIDE - dx
            val y = index / Lips.WIDE - dy
            // Under the mouth everything rides down with the jaw.
            val jaw = if (y > 27.5f) open / 2 else 0f
            var level = skin(x, y - jaw)
            level -= 70f * blob(x, y, 12f, 9f, 3.2f, 1.6f) + 70f * blob(x, y, 28f, 9f, 3.2f, 1.6f)
            level -= 25f * blob(x, y, 20f, 19f, 2.5f, 3f)
            level -= 60f * blob(x, y, 20f, 27.5f + open / 2, 7f, 0.9f + open / 2)
            level -= 20f * blob(x, y - jaw, 20f, 38f, 9f, 2f)
            level * gain + (grain?.nextGaussian()?.toFloat() ?: 0f) * 2.5f
        }
    }

    /** Whether the lips came out as moving at any time in [seconds] of pictures, [rate] a second. */
    private fun watched(seconds: Int, rate: Int, picture: (t: Float, grain: Random) -> FloatArray?): Boolean {
        val lips = Lips()
        val speech = Speech()
        val grain = Random(7)
        var spoke = false
        for (n in 0 until seconds * rate) {
            val at = n * 1000L / rate
            speech.see(at, lips.next(at, picture(n / rate.toFloat(), grain)))
            spoke = spoke || speech.speaking
        }
        return spoke
    }

    private fun unsteady(grain: Random) = (grain.nextFloat() - 0.5f) * 1.4f

    @Test
    fun `a still face is not speaking, however unsteadily it is found`() {
        for (rate in listOf(5, 15, 30)) {
            assertFalse(watched(6, rate) { _, grain -> face(0f, unsteady(grain), unsteady(grain), grain = grain) }, "$rate a second")
        }
    }

    @Test
    fun `lips that part and close are speaking`() {
        for (rate in listOf(5, 8, 15, 30)) {
            val spoke = watched(4, rate) { t, grain ->
                face(1.1f * (1 + sin(2 * PI.toFloat() * 3.7f * t)), unsteady(grain), unsteady(grain), grain = grain)
            }
            assertTrue(spoke, "$rate a second")
        }
    }

    @Test
    fun `a head that moves with its mouth shut is not speaking`() {
        // Nodding and swaying, as far as a pixel and a half of the face between two pictures.
        assertFalse(watched(6, 15) { t, grain -> face(0f, 3f * sin(1.9f * t), 3f * cos(1.3f * t), grain = grain) })
    }

    @Test
    fun `the room getting brighter and darker is not speaking`() {
        assertFalse(watched(6, 15) { t, grain -> face(0f, unsteady(grain), unsteady(grain), gain = 1f + 0.3f * sin(2.5f * t), grain = grain) })
    }

    @Test
    fun `a mouth held open is not speaking`() {
        assertFalse(watched(6, 15) { _, grain -> face(2.5f, unsteady(grain), unsteady(grain), grain = grain) })
    }

    @Test
    fun `with no face read nothing is said of the lips`() {
        val lips = Lips()
        val speech = Speech()
        for (n in 0 until 40) {
            assertNull(lips.next(n * 66L, null))
            speech.see(n * 66L, null)
        }
        assertFalse(speech.readable)
        assertFalse(speech.speaking)
    }

    @Test
    fun `speaking stops a moment after the lips do`() {
        val lips = Lips()
        val speech = Speech()
        val grain = Random(3)
        var at = 0L
        while (at < 3000) {
            speech.see(at, lips.next(at, face(1.1f * (1 + sin(2 * PI.toFloat() * 3.7f * at / 1000f)), grain = grain)))
            at += 66
        }
        assertTrue(speech.speaking)
        while (at < 6000) {
            speech.see(at, lips.next(at, face(0f, unsteady(grain), unsteady(grain), grain = grain)))
            at += 66
        }
        assertFalse(speech.speaking)
        assertTrue(speech.readable)
    }
}
