package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionTest {
    private val standing = Mannequin.pose(Mannequin.standing)

    @Test
    fun `counting begins after two seconds standing ready`() {
        val session = Session()
        session.see(0, null)
        assertEquals(Hint.NOBODY, session.hint)
        for (at in 50L..1950L step 50) session.see(at, standing)
        assertEquals(Hint.GOOD, session.hint)
        assertFalse(session.counting)
        assertTrue(session.ready > 0.9f)
        for (at in 2000L..2100L step 50) session.see(at, standing)
        assertTrue(session.counting)
    }

    @Test
    fun `one misread picture doesn't start the wait again, a real break does`() {
        val session = Session()
        for (at in 0L..1000L step 50) session.see(at, standing)
        session.see(1050, null)
        assertEquals(Hint.GOOD, session.hint)
        for (at in 1100L..2050L step 50) session.see(at, standing)
        assertTrue(session.counting)

        val broken = Session()
        for (at in 0L..1000L step 50) broken.see(at, standing)
        for (at in 1050L..1600L step 50) broken.see(at, Mannequin.pose(Mannequin.ruku()))
        assertEquals(Hint.NOT_STANDING, broken.hint)
        assertEquals(0f, broken.ready)
        for (at in 1650L..3000L step 50) broken.see(at, standing)
        assertFalse(broken.counting)
        for (at in 3050L..3700L step 50) broken.see(at, standing)
        assertTrue(broken.counting)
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
}
