package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrackerTest {
    private fun Rakaa.verdict(check: Check) = notes().first { it.check == check }.verdict
    private fun Rakaa.value(check: Check) = notes().first { it.check == check }.value!!

    /** Four rakaat with a sitting after the second and the fourth. */
    private fun four(film: Film) = film.rakaa().stand().rakaa().sit().stand().rakaa().stand().rakaa().sit()

    @Test
    fun `a prayer of four rakaat is counted as four, with nothing to note`() {
        val tracker = four(Film()).play()
        assertEquals(4, tracker.count)
        assertEquals(4, tracker.rakaat.size)
        assertEquals(0, tracker.rakaat.faults())
        tracker.rakaat.forEach { rakaa ->
            assertEquals(listOf(Check.QIYAM, Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS, Check.PAUSE, Check.RISE, Check.SUJUD_1, Check.SIT, Check.SUJUD_2), rakaa.notes().map { it.check })
            assertEquals(2f, rakaa.value(Check.PAUSE), 0.3f)
        }
    }

    @Test
    fun `the same facing left, and with the camera's reading shaking`() {
        assertEquals(4, four(Film(facing = -1)).play().count)
        val shaky = four(Film(shake = 5f)).play()
        assertEquals(4, shaky.count)
        assertEquals(0, shaky.rakaat.faults())
    }

    @Test
    fun `a rakaa is counted at its second sujud`() {
        val film = Film().rakaa()
        // All but the last sujud: not yet.
        val before = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
            to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(1000)
        }.play(finish = false)
        assertEquals(0, before.count)
        assertEquals(Posture.SITTING, before.posture)

        val after = film.play(finish = false)
        assertEquals(1, after.count)
        assertEquals(Posture.PROSTRATING, after.posture)
        // Measured once the sujud is over.
        assertTrue(after.rakaat.isEmpty())
        assertEquals(1, after.finish().size)
    }

    @Test
    fun `two rakaat with the salam after the sitting`() {
        val tracker = Film().rakaa().stand().rakaa().sit().play()
        assertEquals(2, tracker.count)
    }

    @Test
    fun `a back that isn't level is noted with how far off it is`() {
        val high = Film().rakaa(Mannequin.ruku(tilt = 35f)).sit().play().rakaat.single()
        assertEquals(Verdict.HIGH, high.verdict(Check.BACK))
        assertEquals(35f, high.value(Check.BACK), 2f)
        assertEquals(35f, high.ruku!!.tilt!!, 2f)

        val low = Film().rakaa(Mannequin.ruku(tilt = -30f)).sit().play().rakaat.single()
        assertEquals(Verdict.LOW, low.verdict(Check.BACK))
        assertEquals(30f, low.value(Check.BACK), 2f)

        val fine = Film().rakaa(Mannequin.ruku(tilt = 12f)).sit().play().rakaat.single()
        assertEquals(Verdict.GOOD, fine.verdict(Check.BACK))
    }

    @Test
    fun `bent knees, a hanging or lifted head and hands off the knees are noted`() {
        val bent = Film().rakaa(Mannequin.ruku(bend = 45f)).sit().play().rakaat.single()
        assertEquals(Verdict.BENT, bent.verdict(Check.KNEES))
        assertEquals(45f, bent.value(Check.KNEES), 3f)

        val hanging = Film().rakaa(Mannequin.ruku(head = 60f)).sit().play().rakaat.single()
        assertEquals(Verdict.LOW, hanging.verdict(Check.HEAD))
        val lifted = Film().rakaa(Mannequin.ruku(head = -60f)).sit().play().rakaat.single()
        assertEquals(Verdict.HIGH, lifted.verdict(Check.HEAD))

        val off = Film().rakaa(Mannequin.ruku(hands = false)).sit().play().rakaat.single()
        assertEquals(Verdict.OFF, off.verdict(Check.HANDS))
        // And nothing else is wrong with it.
        assertEquals(1, off.notes().count { it.fault })
    }

    @Test
    fun `the figure kept of a ruku faces right and has its back as it was`() {
        val ruku = Film(facing = -1).rakaa(Mannequin.ruku(tilt = 30f)).sit().play().rakaat.single().ruku!!
        val figure = ruku.figure!!
        assertTrue(figure.shoulder.x > figure.hip.x)
        assertTrue(figure.shoulder.y > figure.hip.y)
        assertEquals(1f, kotlin.math.hypot(figure.shoulder.x - figure.hip.x, figure.shoulder.y - figure.hip.y), 0.05f)
        assertEquals(0f, figure.ankle.x, 0.001f)
        assertEquals(0f, figure.ankle.y, 0.001f)
    }

    @Test
    fun `a ruku with no pause is noted`() {
        val rushed = Film().rakaa(inRuku = 300).sit().play().rakaat.single()
        assertEquals(Verdict.SHORT, rushed.verdict(Check.PAUSE))
        assertTrue(rushed.value(Check.PAUSE) < 1f)
        assertEquals(Verdict.GOOD, rushed.verdict(Check.BACK))
    }

    @Test
    fun `a ruku the picture shows plainly is taken up at once, and a faint one only once it has lasted`() {
        // From the side the shoulders come well down the picture.
        val plain = Film().hold(1000).to(Mannequin.ruku(), 700).hold(500).play(finish = false)
        assertEquals(Posture.BOWING, plain.posture)

        // A shallow one facing a low camera hardly moves them, and it comes a second into the standing.
        fun faint(held: Long) = Film(camera = Camera(90f, 0.3f, 2.2f, aimed = true))
            .hold(1000).to(Mannequin.ruku(tilt = 40f), 700).hold(held).play(finish = false)
        val early = faint(900)
        assertEquals(Posture.STANDING, early.posture)
        assertEquals(Posture.BOWING, early.pending)
        assertTrue(early.sure > 0.3f && early.sure < 1f)
        assertEquals(Posture.BOWING, faint(1600).posture)
        assertNull(faint(1600).pending)

        // After a standing as long as a recitation it is believed sooner.
        val late = Film(camera = Camera(90f, 0.3f, 2.2f, aimed = true))
            .hold(5000).to(Mannequin.ruku(tilt = 40f), 700).hold(900).play(finish = false)
        assertEquals(Posture.BOWING, late.posture)
    }

    @Test
    fun `going down to sujud without standing straight first is noted, and the rakaa still counts`() {
        val halfway = Mannequin.ruku().toward(Mannequin.standing, 0.5f)
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000)
            to(halfway, 400).to(Mannequin.sujud, 900).hold(2000)
            to(Mannequin.sitting, 700).hold(1000).to(Mannequin.sujud, 700).hold(2000)
            sit()
        }.play()
        assertEquals(1, tracker.count)
        assertEquals(Verdict.MISSING, tracker.rakaat.single().verdict(Check.RISE))
    }

    @Test
    fun `a second sujud without sitting up first is noted, and the rakaa still counts`() {
        val lifted = Mannequin.sujud.toward(Mannequin.sitting, 0.6f)
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
            to(Mannequin.sujud, 1200).hold(2000)
            to(lifted, 300).to(Mannequin.sujud, 300).hold(2000)
            stand().hold(2000)
        }.play()
        assertEquals(1, tracker.count)
        val rakaa = tracker.rakaat.single()
        assertEquals(2, rakaa.sujud.size)
        assertEquals(Verdict.MISSING, rakaa.verdict(Check.SIT))
        assertEquals(Verdict.GOOD, rakaa.verdict(Check.SUJUD_2))
    }

    @Test
    fun `a sujud with no pause is noted`() {
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
            to(Mannequin.sujud, 1200).hold(500)
            to(Mannequin.sitting, 700).hold(1000).to(Mannequin.sujud, 700).hold(2000)
            sit()
        }.play()
        val rakaa = tracker.rakaat.single()
        assertEquals(Verdict.SHORT, rakaa.verdict(Check.SUJUD_1))
        assertEquals(Verdict.GOOD, rakaa.verdict(Check.SUJUD_2))
    }

    @Test
    fun `the two sujud of forgetfulness add nothing`() {
        val tracker = Film().rakaa().stand().rakaa().sit().apply {
            to(Mannequin.sujud, 700).hold(2000).to(Mannequin.sitting, 700).hold(1000)
            to(Mannequin.sujud, 700).hold(2000).to(Mannequin.sitting, 700).hold(2000)
        }.play()
        assertEquals(2, tracker.count)
        assertEquals(2, tracker.rakaat.size)
    }

    @Test
    fun `a rakaa whose second sujud the camera lost the body for is counted with both`() {
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
            to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(1000)
            // The camera loses the body for the second sujud.
            gone(3500)
            hold(0).stand().hold(1000)
        }
        val playing = tracker.play(finish = false)
        assertEquals(1, playing.count)
        // Sitting, out of sight for as long as a sujud takes, sitting again: that was the sujud.
        assertEquals(Verdict.GOOD, playing.rakaat.single().verdict(Check.SUJUD_2))
        assertEquals(Rakaa.UNSEEN, playing.rakaat.single().sujud[1])
        // And the next rakaa starts clean.
        assertEquals(2, tracker.rakaa().sit().play().count)
    }

    @Test
    fun `a sujud made from standing, with no ruku, is not a rakaa`() {
        val tracker = Film().apply {
            hold(3000).to(Mannequin.sujud, 1200).hold(2000).stand().hold(2000)
        }.rakaa().sit().play()
        assertEquals(1, tracker.count)
        assertNotNull(tracker.rakaat.single().ruku)
    }

    @Test
    fun `a rakaa whose ruku wasn't seen still counts, and says so`() {
        val tracker = Film().apply {
            hold(3000)
            gone(3400)
            hold(1000).to(Mannequin.sujud, 1200).hold(2000)
            to(Mannequin.sitting, 700).hold(1000).to(Mannequin.sujud, 700).hold(2000)
            sit()
        }.play()
        assertEquals(1, tracker.count)
        val rakaa = tracker.rakaat.single()
        assertNull(rakaa.ruku)
        assertEquals(Verdict.MISSING, rakaa.verdict(Check.RUKU))
        assertFalse(rakaa.notes().any { it.check == Check.BACK })
    }

    @Test
    fun `losing sight of the body for a moment changes nothing`() {
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(1000).gone(300).hold(1000)
            to(Mannequin.standing, 700).hold(500).gone(200).hold(500)
            to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(1000)
            to(Mannequin.sujud, 700).hold(2000)
            sit()
        }.play(finish = false)
        assertTrue(tracker.seeing)
        assertEquals(1, tracker.count)
        assertEquals(0, tracker.finish().faults())
    }

    @Test
    fun `stopping in the last sitting after one sujud seen counts that rakaa`() {
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
            to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(1000)
            gone(3500)
            hold(0).to(Mannequin.sitting, 50).hold(3000)
        }.play()
        assertEquals(1, tracker.count)
    }

    @Test
    fun `nothing is counted for standing still`() {
        val tracker = Film().hold(20_000).play()
        assertEquals(0, tracker.count)
        assertTrue(tracker.rakaat.isEmpty())
    }

    @Test
    fun `what a rakaa is short of is named`() {
        val whole = Film().rakaa().sit().play().rakaat.single()
        assertEquals(emptyList(), whole.missed())
        assertEquals(listOf(Check.RUKU), Rakaa(null, rose = false, sujud = listOf(2000, 2000), sat = true).missed())
        assertEquals(listOf(Check.SUJUD_2), whole.copy(sujud = listOf(2000)).missed())
        assertEquals(listOf(Check.SIT), whole.copy(sat = false).missed())
        assertEquals(listOf(Check.RUKU, Check.SUJUD_2), Rakaa(null, rose = false, sujud = listOf(2000), sat = false).missed())
    }

    @Test
    fun `the steps of a rakaa show as they are made`() {
        fun steps(film: Film) = film.play(finish = false).steps
        val film = Film().hold(3000)
        assertEquals(Steps(stood = true), steps(film))
        film.to(Mannequin.ruku(), 700).hold(2000)
        assertEquals(Steps(stood = true, ruku = true), steps(film))
        film.to(Mannequin.standing, 700).hold(1000)
        assertEquals(Steps(stood = true, ruku = true, rose = true), steps(film))
        film.to(Mannequin.sujud, 1200).hold(2000)
        assertEquals(Steps(stood = true, ruku = true, rose = true, sujud = 1), steps(film))
        film.to(Mannequin.sitting, 700).hold(1000)
        assertEquals(Steps(stood = true, ruku = true, rose = true, sujud = 1, sat = true), steps(film))
        film.to(Mannequin.sujud, 700).hold(2000)
        assertEquals(Steps(stood = true, ruku = true, rose = true, sujud = 2, sat = true), steps(film))
        // Sitting after it: nothing of a next one yet.
        film.to(Mannequin.sitting, 700).hold(1000)
        assertEquals(Steps(), steps(film))
        // Up for the next one: it starts with the standing.
        film.stand().hold(1000)
        assertEquals(Steps(stood = true), steps(film))
    }

    @Test
    fun `leaning for a moment on the way down to sujud is not a ruku`() {
        val leaning = Mannequin.ruku(tilt = 35f)
        val tracker = Film().apply {
            hold(3000).to(leaning, 400).hold(300).to(Mannequin.sujud, 900).hold(2000)
            to(Mannequin.sitting, 700).hold(1000).to(Mannequin.sujud, 700).hold(2000)
            sit()
        }.play()
        assertEquals(1, tracker.count)
        assertEquals(listOf(Check.RUKU), tracker.rakaat.single().missed())
    }

    @Test
    fun `getting up from sujud bent over doesn't lose the next rakaa`() {
        val bent = Mannequin.ruku(tilt = 20f)
        val tracker = Film().rakaa().apply { to(bent, 800).hold(600).to(Mannequin.standing, 600) }.rakaa().sit().play()
        assertEquals(2, tracker.count)
        assertEquals(0, tracker.rakaat.faults())
    }

    @Test
    fun `the prayer is timed from the takbir`() {
        val film = Film().hold(1500)
        val raisedFrom = film.now
        val tracker = film.takbir().rakaa().sit().play()
        val takbir = assertNotNull(tracker.takbirAt)
        assertTrue(takbir in raisedFrom..raisedFrom + 500, "takbir at $takbir")
        assertEquals(takbir, tracker.from)
        // The rakaa runs from the takbir to the end of its second sujud.
        val rakaa = tracker.rakaat.single()
        assertEquals(15_900f, rakaa.ms.toFloat(), 1000f)
    }

    @Test
    fun `hands raised later in the prayer are not the takbir`() {
        val tracker = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700)
            takbir().hold(500)
            to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(1000).to(Mannequin.sujud, 700).hold(2000)
            sit()
        }.play()
        assertNull(tracker.takbirAt)
        // Without it the prayer is timed from the first standing.
        assertEquals(0L, tracker.from)
        assertEquals(1, tracker.count)
    }

    @Test
    fun `the prayer ends at the salam, and nothing after it is read`() {
        val film = Film().takbir().rakaa().stand().rakaa().sit()
        val turnedFrom = film.now
        film.salam()
        val ended = film.now
        val tracker = film.stand().rakaa().sit().play()
        val salam = assertNotNull(tracker.salamAt)
        // It ends at the turn to the right, the first of the two.
        assertTrue(salam in turnedFrom + 500..turnedFrom + 1100, "salam at $salam")
        assertEquals(salam, tracker.to)
        assertTrue(salam < ended)
        assertEquals(2, tracker.count)
        assertEquals(2, tracker.rakaat.size)
    }

    @Test
    fun `the salam is seen facing either way`() {
        assertNotNull(Film(facing = -1).rakaa().sit().salam().play().salamAt)
    }

    @Test
    fun `one turn of the head to the right is the salam, from in front, from either side and from behind`() {
        for (camera in listOf(Camera(90f), Camera(0f), Camera(180f), Camera(45f), Camera(135f), Camera(-90f))) {
            val film = Film(camera = camera).rakaa().sit()
            val from = film.now
            val right = film.apply { to(Mannequin.sitting.turned(-60f), 500).hold(800).to(Mannequin.sitting, 500).hold(2000) }.play()
            val salam = assertNotNull(right.salamAt, "turned ${camera.turn}")
            assertTrue(salam in from + 500..from + 1300, "turned ${camera.turn}: salam at $salam")
        }
    }

    @Test
    fun `one turn to the left is not the salam, nor a glance to the right, nor a turn between the two sujud`() {
        for (camera in listOf(Camera(90f), Camera(0f), Camera(180f))) {
            val left = Film(camera = camera).rakaa().sit().apply { to(Mannequin.sitting.turned(75f), 500).hold(600).to(Mannequin.sitting, 500).hold(2000) }.play()
            assertNull(left.salamAt, "to the left, turned ${camera.turn}")
        }
        // Wide enough, and over before it has been held.
        val quick = Film(camera = Camera(90f)).rakaa().sit().apply { to(Mannequin.sitting.turned(-60f), 150).hold(100).to(Mannequin.sitting, 150).hold(2000) }.play()
        assertNull(quick.salamAt, "quick")
        // Held, and not wide.
        val slight = Film(camera = Camera(90f)).rakaa().sit().apply { to(Mannequin.sitting.turned(-22f), 500).hold(1500).to(Mannequin.sitting, 500).hold(2000) }.play()
        assertNull(slight.salamAt, "slight")

        val between = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
            to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(500)
            salam()
            to(Mannequin.sujud, 700).hold(2000)
        }.sit().play()
        assertNull(between.salamAt)
        assertEquals(1, between.count)
    }

    @Test
    fun `without a salam the prayer runs to the last the body was seen`() {
        val film = Film().rakaa().sit()
        val tracker = film.play()
        assertNull(tracker.salamAt)
        assertEquals(film.now - 50, tracker.to)
    }

    @Test
    fun `nothing is active until something of a prayer is seen`() {
        assertFalse(Film().hold(3000).play(finish = false).active)
        assertTrue(Film().hold(1000).takbir().play(finish = false).active)
        assertTrue(Film().hold(3000).to(Mannequin.ruku(), 700).hold(1500).play(finish = false).active)
    }

    @Test
    fun `the prayer's course is kept position by position, each part marked with its rakaa`() {
        val film = Film().takbir().rakaa().stand().rakaa().sit().salam()
        val tracker = film.play()
        val course = tracker.course
        // It runs from the takbir to the salam and leaves nothing out.
        assertEquals((tracker.to - tracker.from).toFloat(), course.sumOf { it.ms }.toFloat(), 1f)
        assertEquals(Posture.STANDING, course.first().posture)
        assertEquals(Posture.SITTING, course.last().posture)
        // Each rakaa: a ruku, two sujud and the sitting between, in that order.
        for (number in 1..2) {
            val mine = course.filter { it.rakaa == number && it.posture != Posture.MOVING && it.posture != Posture.STANDING }.map { it.posture }
            assertEquals(listOf(Posture.BOWING, Posture.PROSTRATING, Posture.SITTING, Posture.PROSTRATING), mine, "rakaa $number")
        }
        // The last sitting is part of no rakaa.
        assertEquals(0, course.last().rakaa)
        // The ruku was held for two seconds; getting into it and out of it is part of it too.
        assertTrue(course.first { it.posture == Posture.BOWING }.ms in 2000L..3200L)
    }

    @Test
    fun `every part of a rakaa is measured, the standing before the ruku and the stillness after it too`() {
        val rakaa = Film().takbir().rakaa().sit().play().rakaat.single()
        // Stood four seconds from the takbir to bowing, a second after it, and sat a second between the two sujud.
        assertEquals(4000f, rakaa.stoodMs!!.toFloat(), 700f)
        assertEquals(1000f, rakaa.roseMs!!.toFloat(), 400f)
        assertEquals(1000f, rakaa.satMs!!.toFloat(), 400f)
        assertEquals(Verdict.GOOD, rakaa.verdict(Check.QIYAM))
        assertEquals(Verdict.GOOD, rakaa.verdict(Check.RISE))
        assertEquals(Verdict.GOOD, rakaa.verdict(Check.SIT))

        // Barely up from the ruku and barely up between the two sujud.
        val hurried = Film().apply {
            hold(3000).to(Mannequin.ruku(), 700).hold(2000)
            to(Mannequin.standing, 500).hold(450).to(Mannequin.sujud, 900).hold(2000)
            to(Mannequin.sitting, 500).hold(450).to(Mannequin.sujud, 500).hold(2000)
        }.sit().play().rakaat.single()
        assertEquals(Verdict.SHORT, hurried.verdict(Check.RISE))
        assertEquals(Verdict.SHORT, hurried.verdict(Check.SIT))
    }

    @Test
    fun `the sitting after a rakaa is measured, and is a tashahhud when it is long`() {
        // Four rakaat: a tashahhud after the second, a moment's sitting after the third, a tashahhud at the end.
        val film = Film().takbir().rakaa().stand().rakaa().tashahhud().stand().rakaa()
            .to(Mannequin.sitting, 700).hold(1000).stand().rakaa().tashahhud().salam()
        val tracker = film.play()
        val rakaat = tracker.rakaat
        assertEquals(4, rakaat.size)
        assertEquals(0f, rakaat[0].restMs!!.toFloat(), 600f)
        assertEquals(8000f, rakaat[1].restMs!!.toFloat(), 1500f)
        assertTrue(rakaat[2].restMs!! in 500L..2500L, "sat ${rakaat[2].restMs}")
        assertTrue(rakaat[3].restMs!! >= 8000L, "sat ${rakaat[3].restMs}")

        val parts = parts(rakaat, takbir = tracker.takbirAt != null, salam = tracker.salamAt != null)
        assertEquals(listOf(Check.TAKBIR, Check.TASHAHHUD_1, Check.TASHAHHUD_2, Check.SALAM), parts.map { it.check })
        assertFalse(parts.any { it.fault })
        assertEquals(0, faults(rakaat, takbir = true, salam = true))
    }

    @Test
    fun `standing straight up after the second rakaa of four is a first tashahhud not seen`() {
        val tracker = Film().takbir().rakaa().stand().rakaa().stand().rakaa().stand().rakaa().tashahhud().play()
        val parts = parts(tracker.rakaat, takbir = true, salam = false)
        assertEquals(Verdict.MISSING, parts.first { it.check == Check.TASHAHHUD_1 }.verdict)
        assertEquals(Verdict.GOOD, parts.first { it.check == Check.TASHAHHUD_2 }.verdict)
        assertEquals(Verdict.MISSING, parts.first { it.check == Check.SALAM }.verdict)
        assertEquals(2, faults(tracker.rakaat, takbir = true, salam = false))
        // Two rakaat have no first tashahhud to miss.
        val two = Film().takbir().rakaa().stand().rakaa().tashahhud().salam().play()
        assertEquals(listOf(Check.TAKBIR, Check.TASHAHHUD_2, Check.SALAM), parts(two.rakaat, takbir = true, salam = true).map { it.check })
    }

    @Test
    fun `each part is a rukn or a sunnah`() {
        val sunnah = Check.entries.filter { it.rank == Rank.SUNNAH }
        assertEquals(listOf(Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS, Check.TASHAHHUD_1), sunnah)
    }

    /** A rakaa up to standing straight after its ruku. */
    private fun Film.toItidal() = hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)

    @Test
    fun `a first sujud the camera made nothing of is counted from the sitting after it`() {
        val tracker = Film().toItidal()
            // Down, the sujud and up again, with nothing read.
            .unread(Mannequin.sitting, 3200).hold(1000)
            .to(Mannequin.sujud, 700).hold(2000)
            .sit().play()
        assertEquals(1, tracker.count)
        val rakaa = tracker.rakaat.single()
        assertEquals(Rakaa.UNSEEN, rakaa.sujud[0])
        assertEquals(2000f, rakaa.sujud[1].toFloat(), 300f)
        assertTrue(rakaa.sat)
        assertTrue(rakaa.missed().isEmpty())
        // Counted, with nothing said about a stillness that wasn't measured.
        assertEquals(Verdict.GOOD, rakaa.verdict(Check.SUJUD_1))
        assertNull(rakaa.notes().first { it.check == Check.SUJUD_1 }.value)
        assertEquals(0, tracker.rakaat.faults())
        // The time it took is in the prayer's course as a sujud.
        assertTrue(tracker.course.any { it.posture == Posture.PROSTRATING && it.ms >= 3000 })
    }

    @Test
    fun `a second sujud the camera made nothing of is counted from the sitting either side of it`() {
        val film = Film().toItidal()
            .to(Mannequin.sujud, 1200).hold(2000)
            .to(Mannequin.sitting, 700).hold(1000)
        val before = Film().toItidal().to(Mannequin.sujud, 1200).hold(2000).to(Mannequin.sitting, 700).hold(1000).play(finish = false)
        assertEquals(0, before.count)
        val tracker = film.unread(Mannequin.sitting, 3000).hold(4000).play(finish = false)
        // Counted as soon as the body is sitting again.
        assertEquals(1, tracker.count)
        val rakaa = tracker.finish().single()
        assertEquals(Rakaa.UNSEEN, rakaa.sujud[1])
        assertTrue(rakaa.sat)
        assertTrue(rakaa.missed().isEmpty())
    }

    @Test
    fun `the same where it is read as nothing in particular rather than not at all`() {
        val halfway = Mannequin.sujud.toward(Mannequin.sitting, 0.5f)
        val tracker = Film().toItidal()
            .to(Mannequin.sujud, 1200).hold(2000)
            .to(Mannequin.sitting, 700).hold(1000)
            .to(halfway, 400).hold(2500).to(Mannequin.sitting, 400).hold(4000)
            .play()
        assertEquals(1, tracker.count)
        assertEquals(2, tracker.rakaat.single().sujud.size)
    }

    @Test
    fun `a second sujud unread before standing up is counted when that took longer than standing up does`() {
        val tracker = Film().toItidal()
            .to(Mannequin.sujud, 1200).hold(2000)
            .to(Mannequin.sitting, 700).hold(1000)
            .unread(Mannequin.standing, 5000)
            .rakaa().sit().play()
        assertEquals(2, tracker.count)
        assertEquals(Rakaa.UNSEEN, tracker.rakaat[0].sujud[1])
        assertTrue(tracker.rakaat[0].missed().isEmpty())
        assertEquals(0, tracker.rakaat.faults())
    }

    @Test
    fun `standing straight up from the sitting is still a sujud short`() {
        val tracker = Film().toItidal()
            .to(Mannequin.sujud, 1200).hold(2000)
            .to(Mannequin.sitting, 700).hold(1000)
            // Up in the time it takes, some of it unread.
            .unread(Mannequin.standing, 2000)
            .rakaa().sit().play()
        assertEquals(2, tracker.count)
        assertEquals(listOf(Check.SUJUD_2), tracker.rakaat[0].missed())
    }

    @Test
    fun `the camera losing the body for a moment in the sitting adds no sujud`() {
        val tracker = Film().toItidal()
            .to(Mannequin.sujud, 1200).hold(2000)
            .to(Mannequin.sitting, 700).hold(500).gone(800).hold(500)
            .play(finish = false)
        assertEquals(0, tracker.count)
        assertEquals(1, tracker.steps.sujud)
    }

    @Test
    fun `sitting down before anything of a prayer was seen is not a sujud`() {
        val tracker = Film().hold(3000).unread(Mannequin.sitting, 3000).hold(3000).unread(Mannequin.sitting, 3000).hold(3000).play()
        assertEquals(0, tracker.count)
        assertTrue(tracker.rakaat.isEmpty())
    }

    @Test
    fun `a sujud read one picture in three is still taken up`() {
        val halfway = Mannequin.sujud.toward(Mannequin.sitting, 0.35f)
        val tracker = Film().toItidal()
            .to(Mannequin.sujud, 1200).flicker(halfway, 2400)
            .to(Mannequin.sitting, 700).hold(1000)
            .to(Mannequin.sujud, 700).flicker(halfway, 2400)
            .sit().play()
        assertEquals(1, tracker.count)
        assertEquals(2, tracker.rakaat.single().sujud.size)
        assertTrue(tracker.rakaat.single().sat)
    }

    /** The pictures from [from] on, read as [pose] instead. */
    private fun Film.misread(from: Int, pose: Pose, every: Int = 1) = apply {
        for (i in from until frames.size) if ((i - from) % every == 0) frames[i] = frames[i].first to pose
    }

    private val handsUp = Mannequin.pose(Mannequin.takbir)

    @Test
    fun `one hand up at the head is not the takbir`() {
        val oneHand = Pose(handsUp.width, handsUp.height, handsUp.nose, handsUp.left, Mannequin.pose(Mannequin.standing).right)
        val film = Film().hold(1000)
        val from = film.frames.size
        val tracker = film.hold(1000).misread(from, oneHand).rakaa().sit().play()
        assertNull(tracker.takbirAt)
        assertEquals(1, tracker.count)
    }

    @Test
    fun `hands read up in a picture or two are not the takbir`() {
        val film = Film().hold(1000)
        val from = film.frames.size
        // Two pictures in six, a little apart.
        val tracker = film.hold(300).misread(from, handsUp, every = 3).rakaa().sit().play()
        assertNull(tracker.takbirAt)
    }

    @Test
    fun `hands up that are read in two pictures of three are still the takbir`() {
        val film = Film().hold(1000)
        val from = film.frames.size
        film.takbir().hold(1000)
        val tracker = film.misread(from + 2, Mannequin.pose(Mannequin.standing), every = 3).rakaa().sit().play()
        // The hands were on their way up or down in some of what was left out, so it is the takbir a little late at most.
        val takbir = assertNotNull(tracker.takbirAt)
        assertTrue(takbir in 1000L..1700L, "takbir at $takbir")
    }

    /** From in front, a rakaa, a sitting, and the head turned [first] and then [second] degrees. */
    private fun turned(first: Float, second: Float) = Film(camera = Camera(90f)).rakaa().sit().apply {
        to(Mannequin.sitting.turned(first), 500).hold(600)
        to(Mannequin.sitting.turned(second), 800).hold(600)
        to(Mannequin.sitting, 500).hold(1000)
    }.play()

    @Test
    fun `where the turn to the right reads slight, a wide one to the left with it is the salam, whichever comes first`() {
        assertNotNull(turned(-22f, 60f).salamAt)
        assertNotNull(turned(60f, -22f).salamAt)
    }

    @Test
    fun `two slight turns are not the salam, and nor is a wide one to the left with a glance the same way`() {
        assertNull(turned(-22f, 22f).salamAt, "slight both ways")
        val glance = Film(camera = Camera(90f)).rakaa().sit().apply {
            to(Mannequin.sitting.turned(60f), 500).hold(600).to(Mannequin.sitting, 500).hold(500)
            to(Mannequin.sitting.turned(22f), 500).hold(600).to(Mannequin.sitting, 500).hold(1000)
        }.play()
        assertNull(glance.salamAt, "glance")
    }

    @Test
    fun `a sitting read as nothing for a moment is the same sitting, and its salam is seen`() {
        val between = Mannequin.sitting.toward(Mannequin.standing, 0.5f)
        val tracker = Film(camera = Camera(90f)).rakaa().apply {
            to(Mannequin.sitting, 700).hold(3000)
            to(between, 50).hold(600).to(Mannequin.sitting, 50).hold(1500)
        }.salam().play()
        assertNotNull(tracker.salamAt)
        assertEquals(1, tracker.count)
    }

    @Test
    fun `a head held to one side is where it rests, not a turn held`() {
        // Sat with the head a little to one side the whole time, then the salam from there.
        val aside = Mannequin.sitting.turned(30f)
        val tracker = Film(camera = Camera(90f)).rakaa().apply {
            to(aside, 700).hold(8000)
            to(aside.turned(-45f), 500).hold(600)
            to(aside.turned(95f), 800).hold(600)
            to(aside, 500).hold(1000)
        }.play()
        assertNotNull(tracker.salamAt)
    }
}
