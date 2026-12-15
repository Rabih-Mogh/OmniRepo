package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionTest {
    private val standing = Mannequin.pose(Mannequin.standing)

    @Test
    fun `two seconds standing ready and the takbir is all that is waited for`() {
        val session = Session()
        session.see(0, null)
        assertEquals(Hint.NOBODY, session.hint)
        for (at in 50L..1950L step 50) session.see(at, standing)
        assertEquals(Hint.GOOD, session.hint)
        assertFalse(session.poised)
        assertTrue(session.ready > 0.9f)
        for (at in 2000L..2100L step 50) session.see(at, standing)
        assertTrue(session.poised)
        assertEquals(1f, session.ready)
        // Standing on, for however long, begins nothing.
        for (at in 2150L..9000L step 50) session.see(at, standing)
        assertFalse(session.counting)
        assertTrue(session.poised)
    }

    @Test
    fun `counting begins at the takbir`() {
        val session = Session()
        var at = begun(session)
        assertFalse(session.counting)
        val film = Film().hold(1000)
        val raisedFrom = film.now
        film.takbir()
        val raisedBy = film.now
        film.frames.forEach { (offset, pose) ->
            session.see(at + offset, pose)
            if (offset < raisedFrom) assertFalse(session.counting, "at $offset")
        }
        assertTrue(session.counting)
        assertTrue(session.tracker!!.takbirAt!! in at + raisedFrom..at + raisedBy)
    }

    @Test
    fun `a prayer whose takbir wasn't seen begins at its first ruku`() {
        val session = Session()
        val at = begun(session)
        val film = Film().hold(3000)
        val bowedFrom = film.now
        film.to(Mannequin.ruku(), 700).hold(2000)
        film.frames.forEach { (offset, pose) ->
            session.see(at + offset, pose)
            if (offset < bowedFrom) assertFalse(session.counting, "at $offset")
        }
        assertTrue(session.counting)
        assertNull(session.tracker!!.takbirAt)
    }

    @Test
    fun `the salam ends the counting, and the next takbir begins it again`() {
        val session = Session()
        val at = begun(session)
        val film = Film().takbir().rakaa().stand().rakaa().tashahhud().salam()
        val ended = film.now
        film.hold(3000).stand().hold(2500)
        val waiting = film.now
        film.takbir().rakaa().sit()
        film.frames.forEach { (offset, pose) ->
            session.see(at + offset, pose)
            if (offset in ended until waiting) assertFalse(session.counting, "at $offset")
        }
        assertTrue(session.counting)
        assertEquals(1, session.ended.size)
        val (first, next) = session.finish()
        assertEquals(2, first.rakaat.size)
        assertTrue(first.salam)
        assertEquals(1, next.rakaat.size)
        assertTrue(next.takbir)
    }

    @Test
    fun `stepping nearer before the takbir does no harm, the stance is taken again`() {
        val session = Session()
        var at = begun(session)
        val far = session.tracker!!.stance
        // The same body larger in the picture, as it is from nearer the phone.
        val near = Mannequin.pose(Mannequin.standing, tall = 440f)
        repeat(60) {
            session.see(at, near)
            at += 50
        }
        assertTrue(session.poised)
        assertTrue(session.tracker!!.stance.torso > far.torso * 1.1f)
    }

    @Test
    fun `once a prayer has ended and nobody is in view for a while, counting is over`() {
        val session = Session()
        var at = begun(session)
        val film = Film().takbir().rakaa().stand().rakaa().tashahhud().salam()
        film.frames.forEach { (offset, pose) -> session.see(at + offset, pose) }
        at += film.now
        // Sitting on in view keeps it waiting.
        repeat(2400) {
            session.see(at, Mannequin.pose(Mannequin.sitting))
            at += 50
        }
        assertFalse(session.left)
        // Out of view.
        repeat(1700) {
            session.see(at, null)
            at += 50
        }
        assertFalse(session.left)
        repeat(200) {
            session.see(at, null)
            at += 50
        }
        assertTrue(session.left)

        // Before any prayer has ended, nobody in view is only that.
        val idle = Session()
        for (time in 0L..200_000L step 500) idle.see(time, null)
        assertFalse(idle.left)
    }

    @Test
    fun `one misread picture doesn't start the wait again, a real break does`() {
        val session = Session()
        for (at in 0L..1000L step 50) session.see(at, standing)
        session.see(1050, null)
        assertEquals(Hint.GOOD, session.hint)
        for (at in 1100L..2050L step 50) session.see(at, standing)
        assertTrue(session.poised)

        val broken = Session()
        for (at in 0L..1000L step 50) broken.see(at, standing)
        for (at in 1050L..1600L step 50) broken.see(at, Mannequin.pose(Mannequin.ruku()))
        assertEquals(Hint.NOT_STANDING, broken.hint)
        assertEquals(0f, broken.ready)
        for (at in 1650L..3000L step 50) broken.see(at, standing)
        assertFalse(broken.poised)
        for (at in 3050L..3700L step 50) broken.see(at, standing)
        assertTrue(broken.poised)
    }

    @Test
    fun `a prayer is counted from the stance it began with`() {
        val session = Session()
        var at = 0L
        repeat(45) {
            session.see(at, standing)
            at += 50
        }
        Film().rakaa().stand().rakaa().sit().frames.forEach { (offset, pose) -> session.see(at + offset, pose) }
        assertEquals(2, session.tracker!!.count)
        assertEquals(2, session.finish().single().rakaat.size)
    }

    @Test
    fun `finishing before counting began gives nothing`() {
        assertTrue(Session().finish().isEmpty())
    }

    private fun begun(session: Session): Long {
        var at = 0L
        repeat(45) {
            session.see(at, standing)
            at += 50
        }
        return at
    }

    @Test
    fun `each prayer ends at its salam and the next is followed on its own`() {
        val session = Session()
        val at = begun(session)
        val film = Film().takbir().rakaa().stand().rakaa().sit().salam()
        val second = film.now
        film.stand().hold(500).takbir().rakaa().stand().rakaa().stand().rakaa().sit()
        film.frames.forEach { (offset, pose) -> session.see(at + offset, pose) }

        assertEquals(1, session.ended.size)
        assertEquals(3, session.tracker!!.count)
        val (first, next) = session.finish()
        assertEquals(2, first.rakaat.size)
        assertTrue(first.takbir && first.salam)
        assertTrue(first.to < at + second)
        assertEquals(3, next.rakaat.size)
        assertTrue(next.takbir)
        assertFalse(next.salam)
        assertTrue(next.from > first.to)
        assertEquals(at + film.now - 50, next.to)
    }

    @Test
    fun `sitting on after the salam adds no prayer`() {
        val session = Session()
        val at = begun(session)
        Film().takbir().rakaa().stand().rakaa().sit().salam().hold(5000).apply {
            // A sujud of thanks after it is no rakaa.
            to(Mannequin.sujud, 700).hold(2000).to(Mannequin.sitting, 700).hold(2000)
        }.frames.forEach { (offset, pose) -> session.see(at + offset, pose) }
        assertFalse(session.tracker!!.active)
        assertEquals(2, session.finish().single().rakaat.size)
    }

    @Test
    fun `a takbir made while still waiting to begin is the prayer's`() {
        val session = Session()
        var at = 0L
        repeat(20) {
            session.see(at, standing)
            at += 50
        }
        val raised = at
        repeat(10) {
            session.see(at, Mannequin.pose(Mannequin.takbir))
            at += 50
        }
        repeat(20) {
            session.see(at, standing)
            at += 50
        }
        assertTrue(session.counting)
        assertEquals(raised, session.tracker!!.takbirAt)
        Film().rakaa().sit().frames.forEach { (offset, pose) -> session.see(at + offset, pose) }
        val prayer = session.finish().single()
        assertTrue(prayer.takbir)
        assertEquals(raised, prayer.from)
    }

    @Test
    fun `a picture misread as hands up while getting into place begins nothing`() {
        val session = Session()
        var at = 0L
        repeat(100) {
            session.see(at, if (it == 10 || it == 30 || it == 70) Mannequin.pose(Mannequin.takbir) else standing)
            at += 50
        }
        assertTrue(session.poised)
        assertFalse(session.counting)
        assertNull(session.tracker!!.takbirAt)
    }
}
