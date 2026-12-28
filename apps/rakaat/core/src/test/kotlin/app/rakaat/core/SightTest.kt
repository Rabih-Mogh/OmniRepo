package app.rakaat.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What the lips and the mat add to following a prayer. What [Lips] and [MatWatch] make of
 * a picture is given here as numbers, by the picture's time.
 */
class SightTest {
    private val moving = Sight(lips = 2.6f)
    private val still = Sight(lips = 1.1f)

    @Test
    fun `how long the lips moved is kept for the standing and for the tashahhud`() {
        val film = Film().takbir()
        val stood = film.now
        film.rakaa().stand().rakaa()
        val sat = film.now
        film.tashahhud()
        // Reciting for three seconds from the start of the first standing, and five in the tashahhud.
        val tracker = film.play { at ->
            if (at in stood until stood + 3000 || at in sat + 700 until sat + 5700) moving else still
        }
        val (first, second) = tracker.rakaat
        assertTrue(first.spokeMs!! in 2500..4500, "${first.spokeMs}")
        assertEquals(0L, second.spokeMs)
        assertNull(first.restSpokeMs)
        assertTrue(second.restSpokeMs!! in 4500..6500, "${second.restSpokeMs}")
    }

    @Test
    fun `where the lips couldn't be read nothing is said of them`() {
        val tracker = Film().takbir().rakaa().stand().rakaa().tashahhud().play()
        assertTrue(tracker.rakaat.all { it.spokeMs == null && it.restSpokeMs == null })
        assertFalse(tracker.speaking)
    }

    @Test
    fun `the lips are moving only while standing or sitting`() {
        val standing = Film().takbir().hold(3000).play(finish = false) { moving }
        assertTrue(standing.speaking)
        val bowing = Film().takbir().hold(3000).to(Mannequin.ruku(), 700).hold(2000).play(finish = false) { moving }
        assertEquals(Posture.BOWING, bowing.posture)
        assertFalse(bowing.speaking)
    }

    @Test
    fun `a faint ruku made while the lips are still moving is believed later`() {
        // A shallow one facing a low camera, after a standing as long as a recitation.
        fun faint(held: Long, sight: Sight) = Film(camera = Camera(90f, 0.3f, 2.2f, aimed = true))
            .hold(5000).to(Mannequin.ruku(tilt = 40f), 700).hold(held).play(finish = false) { sight }
        assertEquals(Posture.BOWING, faint(900, still).posture)
        assertEquals(Posture.STANDING, faint(900, moving).posture)
        assertEquals(Posture.BOWING, faint(1700, moving).posture)
        // One the picture shows plainly is believed at once all the same.
        val plain = Film().hold(5000).to(Mannequin.ruku(), 700).hold(500).play(finish = false) { moving }
        assertEquals(Posture.BOWING, plain.posture)
    }

    /** A rakaa whose two sujud the camera makes nothing of, with the mat's head end covered through each. */
    private fun unreadSujud(covered: Float?): Pair<Tracker, List<LongRange>> {
        val film = Film().takbir().hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
        val downs = mutableListOf<LongRange>()
        var from = film.now
        film.unread(Mannequin.sitting, 2600)
        downs += from + 400 until film.now - 300
        film.hold(1500)
        from = film.now
        film.unread(Mannequin.sitting, 2600)
        downs += from + 400 until film.now - 300
        film.hold(6000)
        return film.play { at -> Sight(covered = covered?.takeIf { downs.any { at in it } } ?: covered?.let { 0.03f }) } to downs
    }

    @Test
    fun `a sujud the camera can't read is read from the mat's head end being covered`() {
        val (tracker, _) = unreadSujud(0.8f)
        assertEquals(1, tracker.count)
        val rakaa = tracker.rakaat.single()
        // Both are timed, where without the mat they are only known to have been made.
        assertEquals(2, rakaa.sujud.size)
        assertTrue(rakaa.sujud.all { it in 1200..2600 }, "${rakaa.sujud}")
        assertTrue(rakaa.sat)

        val (without, _) = unreadSujud(null)
        assertEquals(1, without.count)
        assertEquals(listOf(Rakaa.UNSEEN, Rakaa.UNSEEN), without.rakaat.single().sujud)
    }

    @Test
    fun `the mat says so while it does`() {
        val film = Film().takbir().hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
        val from = film.now
        val down = film.gone(2000).play(finish = false) { at -> Sight(covered = if (at >= from + 300) 0.8f else 0f) }
        assertEquals(Posture.PROSTRATING, down.posture)
        assertTrue(down.byMat)
        assertTrue(down.seeing)
    }

    @Test
    fun `a covered mat changes nothing while the body is read, or before the prayer has begun`() {
        // Standing and bowing with something over the head end: a shadow, or somebody passing.
        val read = Film().takbir().hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(2000)
            .play(finish = false) { Sight(covered = 0.9f) }
        assertEquals(Posture.STANDING, read.posture)
        assertFalse(read.byMat)
        assertEquals(0, read.steps.sujud)

        // Walking off before any takbir, across the mat.
        val before = Film().hold(2000).gone(3000).play(finish = false) { Sight(covered = 0.9f) }
        assertNotEquals(Posture.PROSTRATING, before.posture)
        assertFalse(before.active)
    }

    @Test
    fun `a slow half bow over a covered mat is no sujud`() {
        // Going down slowly and stopping well short of a ruku, read as no position at all for
        // seconds, with a shadow on the head end all the while: the hips are up, so it is not a sujud.
        val film = Film().takbir().hold(3000).to(Mannequin.standing.toward(Mannequin.ruku(), 0.33f), 1200).hold(2500)
        val half = film.play(finish = false) { Sight(covered = 0.9f) }
        assertNotEquals(Posture.PROSTRATING, half.posture)
        assertFalse(half.byMat)
        assertEquals(0, half.steps.sujud)
    }

    @Test
    fun `a mat that is only a little covered is no sujud`() {
        val (tracker, _) = unreadSujud(0.3f)
        assertEquals(listOf(Rakaa.UNSEEN, Rakaa.UNSEEN), tracker.rakaat.single().sujud)
    }
}
