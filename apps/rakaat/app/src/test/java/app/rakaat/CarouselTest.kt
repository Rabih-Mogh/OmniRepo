package app.rakaat

import app.rakaat.camera.Live
import app.rakaat.core.Posture
import app.rakaat.core.Steps
import app.rakaat.ui.Mark
import app.rakaat.ui.Sign
import app.rakaat.ui.turn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which three parts of the prayer the carousel shows at each point of it: the one the body
 * is in, the one before and the one that comes next, with the parts that have no place at
 * that point left out.
 */
class CarouselTest {
    private val whole = Steps(ruku = true, sujud = 2, sat = true, stood = true, rose = true)

    private fun view(count: Int, posture: Posture, steps: Steps = Steps(), finished: Steps? = null, takbir: Boolean = true, tashahhud: Boolean = false, salam: Boolean = false) =
        Live.View(counting = true, count = count, posture = posture, seeing = true, steps = steps, finished = finished, takbir = takbir, tashahhud = tashahhud, salam = salam)

    private fun signs(view: Live.View) = turn(view).let { listOf(it.before?.sign, it.now.sign, it.after?.sign) }

    @Test
    fun `the takbir is only ever before the first standing`() {
        val first = turn(view(0, Posture.STANDING, Steps(stood = true)))
        assertEquals(listOf(Sign.TAKBIR, Sign.QIYAM, Sign.RUKU), listOf(first.before?.sign, first.now.sign, first.after?.sign))
        assertEquals(Mark.SEEN, first.before?.mark)
        // Amber when the prayer was begun from its first ruku and not its takbir.
        assertEquals(Mark.MISSED, turn(view(0, Posture.STANDING, Steps(stood = true), takbir = false)).before?.mark)
        // The second rakaa's standing comes after the first one's second sujud.
        assertEquals(listOf(Sign.SUJUD, Sign.QIYAM, Sign.RUKU), signs(view(1, Posture.STANDING, Steps(stood = true), finished = whole)))
        // And the third one's after the tashahhud that was sat for.
        assertEquals(listOf(Sign.TASHAHHUD, Sign.QIYAM, Sign.RUKU), signs(view(2, Posture.STANDING, Steps(stood = true), finished = whole, tashahhud = true)))
    }

    @Test
    fun `a rakaa goes by one part at a time`() {
        assertEquals(listOf(Sign.QIYAM, Sign.RUKU, Sign.ITIDAL), signs(view(0, Posture.BOWING, Steps(stood = true))))
        assertEquals(listOf(Sign.RUKU, Sign.ITIDAL, Sign.SUJUD), signs(view(0, Posture.STANDING, Steps(ruku = true, stood = true, rose = true))))
        assertEquals(listOf(Sign.ITIDAL, Sign.SUJUD, Sign.JALSA), signs(view(0, Posture.PROSTRATING, Steps(ruku = true, sujud = 1, stood = true, rose = true))))
        assertEquals(listOf(Sign.SUJUD, Sign.JALSA, Sign.SUJUD), signs(view(0, Posture.SITTING, Steps(ruku = true, sujud = 1, sat = true, stood = true, rose = true))))
        assertEquals(listOf(Sign.JALSA, Sign.SUJUD, Sign.QIYAM), signs(view(1, Posture.PROSTRATING, whole)))
        // Between two positions the row stays where it is.
        assertEquals(listOf(Sign.TAKBIR, Sign.QIYAM, Sign.RUKU), signs(view(0, Posture.MOVING, Steps(stood = true))))
        assertEquals(listOf(Sign.QIYAM, Sign.RUKU, Sign.ITIDAL), signs(view(0, Posture.MOVING, Steps(ruku = true, stood = true))))
    }

    @Test
    fun `what was passed without being seen is marked`() {
        val noRuku = turn(view(0, Posture.PROSTRATING, Steps(sujud = 1, stood = true)))
        assertEquals(Sign.RUKU, noRuku.before?.sign)
        assertEquals(Mark.MISSED, noRuku.before?.mark)
        val noRise = turn(view(0, Posture.PROSTRATING, Steps(ruku = true, sujud = 1, stood = true)))
        assertEquals(Sign.ITIDAL, noRise.before?.sign)
        assertEquals(Mark.MISSED, noRise.before?.mark)
        val noSitting = turn(view(1, Posture.PROSTRATING, Steps(ruku = true, sujud = 2, stood = true, rose = true)))
        assertEquals(Sign.JALSA, noSitting.before?.sign)
        assertEquals(Mark.MISSED, noSitting.before?.mark)
    }

    @Test
    fun `the tashahhud is shown coming only after an even rakaa`() {
        assertEquals(Sign.QIYAM, turn(view(1, Posture.PROSTRATING, whole)).after?.sign)
        assertEquals(Sign.TASHAHHUD, turn(view(2, Posture.PROSTRATING, whole)).after?.sign)
        // After a third it may be the standing of a fourth or the sitting that ends a three.
        assertNull(turn(view(3, Posture.PROSTRATING, whole)).after)
        assertEquals(Sign.TASHAHHUD, turn(view(4, Posture.PROSTRATING, whole)).after?.sign)
    }

    @Test
    fun `sitting after an even rakaa is the tashahhud, and after an odd one only once it has lasted`() {
        assertEquals(listOf(Sign.SUJUD, Sign.TASHAHHUD, null), signs(view(2, Posture.SITTING, finished = whole)))
        // A moment's sitting before standing up for the second rakaa: the row stays on the sujud.
        assertEquals(listOf(Sign.JALSA, Sign.SUJUD, Sign.QIYAM), signs(view(1, Posture.SITTING, finished = whole)))
        // The sitting that ends a prayer of three.
        assertEquals(listOf(Sign.SUJUD, Sign.TASHAHHUD, Sign.SALAM), signs(view(3, Posture.SITTING, finished = whole, tashahhud = true)))
        // Getting up from the second sujud is still the sujud, and getting up from the tashahhud still the tashahhud.
        assertEquals(Sign.SUJUD, turn(view(2, Posture.MOVING, finished = whole)).now.sign)
        assertEquals(Sign.TASHAHHUD, turn(view(2, Posture.MOVING, finished = whole, tashahhud = true)).now.sign)
    }

    @Test
    fun `the salam is shown coming only where it can be, and stands in the middle once made`() {
        assertNull(turn(view(2, Posture.SITTING, finished = whole, tashahhud = true)).after)
        assertEquals(Sign.SALAM, turn(view(4, Posture.SITTING, finished = whole, tashahhud = true)).after?.sign)
        assertEquals(listOf(Sign.TASHAHHUD, Sign.SALAM, null), signs(view(2, Posture.SITTING, finished = whole, tashahhud = true, salam = true)))
    }

    @Test
    fun `every part of every rakaa has a turn of its own`() {
        val first = turn(view(0, Posture.STANDING, Steps(stood = true))).key
        val second = turn(view(1, Posture.STANDING, Steps(stood = true), finished = whole)).key
        assertNotEquals(first, second)
        val firstSujud = turn(view(0, Posture.PROSTRATING, Steps(ruku = true, sujud = 1, stood = true, rose = true))).key
        val secondSujud = turn(view(1, Posture.PROSTRATING, whole)).key
        assertNotEquals(firstSujud, secondSujud)
    }

    @Test
    fun `the number is the rakaa the body is in, from 1`() {
        // Before anything of the first rakaa has been seen, and all through it.
        assertEquals(1, turn(view(0, Posture.STANDING)).rakaa)
        assertEquals(1, turn(view(0, Posture.STANDING, Steps(stood = true))).rakaa)
        assertEquals(1, turn(view(0, Posture.PROSTRATING, Steps(ruku = true, sujud = 1, stood = true, rose = true))).rakaa)
        // Its second sujud and the sitting after it are still the first; the standing that follows is the second.
        assertEquals(1, turn(view(1, Posture.PROSTRATING, whole)).rakaa)
        assertEquals(1, turn(view(1, Posture.SITTING, finished = whole)).rakaa)
        assertEquals(2, turn(view(1, Posture.STANDING, Steps(stood = true), finished = whole)).rakaa)
        // The tashahhud and the salam belong to the rakaa they end.
        assertEquals(2, turn(view(2, Posture.SITTING, finished = whole, tashahhud = true)).rakaa)
        assertEquals(4, turn(view(4, Posture.SITTING, finished = whole, tashahhud = true, salam = true)).rakaa)
        assertEquals(3, turn(view(2, Posture.STANDING, Steps(stood = true), finished = whole, tashahhud = true)).rakaa)
    }

    @Test
    fun `a standing that follows another rakaa is parted from it, and the first one from nothing`() {
        fun opens(view: Live.View) = turn(view).let { listOf(it.before?.opens, it.now.opens, it.after?.opens) }
        // After the takbir: nothing to part.
        assertEquals(listOf(false, false, false), opens(view(0, Posture.STANDING, Steps(stood = true))))
        // In the first rakaa's second sujud the standing of the second is what comes next.
        assertEquals(listOf(false, false, true), opens(view(1, Posture.PROSTRATING, whole)))
        // Standing in the second, after the first one's second sujud; and in the third, after the tashahhud.
        assertEquals(listOf(false, true, false), opens(view(1, Posture.STANDING, Steps(stood = true), finished = whole)))
        assertEquals(listOf(false, true, false), opens(view(2, Posture.STANDING, Steps(stood = true), finished = whole, tashahhud = true)))
        // Inside a rakaa, and from the second sujud of an even one to its tashahhud: nothing.
        assertEquals(listOf(false, false, false), opens(view(1, Posture.BOWING, Steps(stood = true), finished = whole)))
        assertEquals(listOf(false, false, false), opens(view(2, Posture.PROSTRATING, whole)))
    }
}
