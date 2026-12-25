package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The same prayer watched by a camera standing anywhere round it: every 30 degrees, from
 * the floor to above the head, from close to far, with things nearer the camera coming
 * out larger as they do in a real picture.
 */
class AnyAngleTest {
    private val turns = (0 until 360 step 30).map { it.toFloat() }
    private val heights = listOf(0.06f, 0.3f, 0.55f, 0.9f)
    private val aways = listOf(1.2f, 1.6f, 2.2f)

    private fun everywhere(depth: Boolean = true, check: (Camera, String) -> Unit) {
        for (turn in turns) for (height in heights) for (away in aways) {
            check(Camera(turn, height, away, depth), "turned $turn, $height high, $away away")
        }
    }

    private fun four(film: Film, ruku: Key = Mannequin.ruku()) =
        film.takbir().rakaa(ruku).stand().rakaa(ruku).sit().stand().rakaa(ruku).stand().rakaa(ruku).sit().salam()

    @Test
    fun `counting can begin facing any way`() {
        everywhere { camera, where -> assertEquals(Hint.GOOD, Mannequin.seen(Mannequin.standing, camera).hint(), where) }
    }

    @Test
    fun `four rakaat are counted from every side, with the takbir and the salam`() {
        everywhere { camera, where ->
            val tracker = four(Film(camera = camera)).play()
            assertEquals(4, tracker.count, where)
            assertEquals(0, tracker.rakaat.sumOf { it.missed().size }, where)
            assertNotNull(tracker.takbirAt, where)
            assertNotNull(tracker.salamAt, where)
        }
    }

    @Test
    fun `the same with the camera's reading shaking`() {
        for (turn in turns) {
            val tracker = four(Film(shake = 3f, camera = Camera(turn))).play()
            assertEquals(4, tracker.count, "turned $turn")
            assertEquals(0, tracker.rakaat.sumOf { it.missed().size }, "turned $turn")
        }
    }

    @Test
    fun `the same without the camera's guess at depth`() {
        everywhere(depth = false) { camera, where ->
            val tracker = four(Film(camera = camera)).play()
            assertEquals(4, tracker.count, where)
            assertEquals(0, tracker.rakaat.sumOf { it.missed().size }, where)
        }
    }

    @Test
    fun `a ruku left out is noticed from every side`() {
        everywhere { camera, where ->
            val tracker = Film(camera = camera).takbir().rakaa().stand().apply {
                hold(3000).to(Mannequin.sujud, 1200).hold(2000)
                to(Mannequin.sitting, 700).hold(1000).to(Mannequin.sujud, 700).hold(2000)
            }.sit().salam().play()
            assertEquals(2, tracker.count, where)
            assertEquals(emptyList(), tracker.rakaat[0].missed(), where)
            assertEquals(listOf(Check.RUKU), tracker.rakaat[1].missed(), where)
        }
    }

    @Test
    fun `a second sujud left out is noticed from every side`() {
        everywhere { camera, where ->
            val tracker = Film(camera = camera).takbir().apply {
                hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
                to(Mannequin.sujud, 1200).hold(2000)
            }.stand().rakaa().sit().salam().play()
            assertEquals(2, tracker.count, where)
            assertEquals(listOf(Check.SUJUD_2), tracker.rakaat[0].missed(), where)
            assertEquals(emptyList(), tracker.rakaat[1].missed(), where)
        }
    }

    @Test
    fun `going back down without sitting up is noticed from every side`() {
        val lifted = Mannequin.sujud.toward(Mannequin.sitting, 0.75f)
        everywhere { camera, where ->
            val tracker = Film(camera = camera).takbir().apply {
                hold(3000).to(Mannequin.ruku(), 700).hold(2000).to(Mannequin.standing, 700).hold(1000)
                to(Mannequin.sujud, 1200).hold(2000).to(lifted, 400).to(Mannequin.sujud, 400).hold(2000)
            }.sit().salam().play()
            assertEquals(1, tracker.count, where)
            // From high up and close in front, so short a lift is lost, and it shows as one sujud.
            val missed = tracker.rakaat.single().missed()
            if (camera.height <= 0.55f) assertEquals(listOf(Check.SIT), missed, where) else assertTrue(missed.isNotEmpty(), where)
        }
    }

    @Test
    fun `the back is measured from the side and estimated from anywhere else`() {
        for (turn in listOf(0f, 20f, 180f, 200f)) {
            val ruku = Film(camera = Camera(turn)).rakaa(Mannequin.ruku(tilt = 30f)).sit().play().rakaat.single().ruku!!
            assertFalse(ruku.about, "turned $turn")
            assertNotNull(ruku.figure, "turned $turn")
            assertEquals(30f, ruku.tilt!!, 8f, "turned $turn")
        }
        for (turn in listOf(60f, 90f, 120f, 270f)) {
            val rakaa = Film(camera = Camera(turn)).rakaa().sit().play().rakaat.single()
            val ruku = rakaa.ruku!!
            assertTrue(ruku.about, "turned $turn")
            assertEquals(0f, ruku.tilt!!, 4f, "turned $turn")
            // The knees, the head and the hands can't be told from there.
            assertNull(ruku.knee, "turned $turn")
            assertNull(ruku.head, "turned $turn")
            assertNull(ruku.reach, "turned $turn")
            assertNull(ruku.figure, "turned $turn")
            assertEquals(2000f, ruku.holdMs.toFloat(), 400f, "turned $turn")
            assertEquals(
                listOf(Check.QIYAM, Check.BACK, Check.PAUSE, Check.RISE, Check.SUJUD_1, Check.SIT, Check.SUJUD_2),
                rakaa.notes().map { it.check }, "turned $turn",
            )
            assertFalse(rakaa.notes().any { it.fault }, "turned $turn")
        }
    }

    /** How the mannequin stands for a camera, as counting would take it. */
    private fun stance(camera: Camera) = Film(camera = camera).stance()

    private fun estimate(camera: Camera, tilt: Float) =
        Mannequin.seen(Mannequin.ruku(tilt = tilt), camera).upright().body()!!.tilt(stance(camera))

    @Test
    fun `from the front the back is estimated wherever the phone stands, when it knows how it leans`() {
        // Facing the phone and with the back to it, from the floor to above the head.
        for (turn in listOf(90f, 270f)) for (height in heights) for (away in aways) for (tilt in listOf(0f, 10f, 20f, 30f, 45f)) {
            val camera = Camera(turn, height, away, aimed = true)
            assertEquals(tilt, estimate(camera, tilt), 3f, "turned $turn, $height high, $away away, a bow $tilt short of level")
        }
        // Between the front and the side it holds to a little less.
        for (turn in listOf(60f, 120f, 240f, 300f)) for (height in heights) for (away in aways) for (tilt in listOf(0f, 10f, 20f, 30f)) {
            val camera = Camera(turn, height, away, aimed = true)
            assertEquals(tilt, estimate(camera, tilt), 5f, "turned $turn, $height high, $away away, a bow $tilt short of level")
        }
    }

    @Test
    fun `a phone that can't tell how it leans estimates the back well only from waist height`() {
        for (away in aways) for (tilt in listOf(0f, 10f, 20f, 30f)) {
            assertEquals(tilt, estimate(Camera(90f, 0.55f, away), tilt), 4f, "$away away, a bow $tilt short of level")
        }
        // From the floor a level back looks short of level, though not so far as to be noted.
        for (away in aways) {
            val low = estimate(Camera(90f, 0.06f, away), 0f)
            assertTrue(low > 8f && low < Limits.BACK_ABOUT, "$away away: $low")
        }
    }

    @Test
    fun `a leant camera's picture is turned into a level one`() {
        for (height in heights) for (away in aways) for (key in listOf(Mannequin.standing, Mannequin.ruku(), Mannequin.sujud, Mannequin.sitting)) {
            val leant = Mannequin.seen(key, Camera(90f, height, away, aimed = true))
            val level = Mannequin.seen(key, Camera(90f, height, away))
            val made = leant.upright()
            assertEquals(Mannequin.HEIGHT / 2, made.level)
            // The level camera's picture is slid to keep the figure in it; rows are compared from the camera's own height.
            val slid = Mannequin.HEIGHT / 2 - 380f * (height - 0.5f)
            for (joint in listOf(Joint.SHOULDER, Joint.HIP, Joint.ANKLE, Joint.EAR)) {
                assertEquals(level.left.getValue(joint).y - slid, made.left.getValue(joint).y - made.level!!, 0.5f, "$joint, $height high, $away away")
                assertEquals(level.left.getValue(joint).x, made.left.getValue(joint).x, 0.5f, "$joint, $height high, $away away")
            }
        }
        // A picture that doesn't say how the camera leant is left as it is.
        val plain = Mannequin.seen(Mannequin.standing, Camera(90f))
        assertTrue(plain.upright() === plain)
        assertNull(plain.level)
    }

    @Test
    fun `four rakaat are counted through a leant camera from every side`() {
        for (turn in turns) for (height in heights) for (away in aways) {
            val where = "turned $turn, $height high, $away away"
            val tracker = four(Film(camera = Camera(turn, height, away, aimed = true))).play()
            assertEquals(4, tracker.count, where)
            assertEquals(0, tracker.rakaat.sumOf { it.missed().size }, where)
            assertNotNull(tracker.takbirAt, where)
            assertNotNull(tracker.salamAt, where)
        }
    }

    @Test
    fun `a shallow ruku seen from the front is noted and a level one isn't`() {
        for (height in heights) for (away in aways) {
            val where = "$height high, $away away"
            val camera = Camera(90f, height, away, aimed = true)
            val level = Film(camera = camera).rakaa().sit().play().rakaat.single()
            assertFalse(level.notes().any { it.fault }, where)
            val shallow = Film(camera = camera).rakaa(Mannequin.ruku(tilt = 40f)).sit().play().rakaat.single()
            val back = shallow.notes().single { it.check == Check.BACK }
            assertEquals(Verdict.HIGH, back.verdict, where)
            assertEquals(40f, back.value!!, 5f, where)
        }
    }

    @Test
    fun `a half-made ruku is still seen from the front and the back`() {
        // The guess at depth is what shows it from in front of a low camera.
        for (turn in turns) for (height in listOf(0.3f, 0.55f, 0.9f)) {
            val tracker = four(Film(camera = Camera(turn, height)), Mannequin.ruku(tilt = 30f)).play()
            assertEquals(4, tracker.count, "turned $turn, $height high")
            assertTrue(tracker.rakaat.all { it.ruku != null }, "turned $turn, $height high")
        }
    }

    @Test
    fun `the positions are told apart from the front, the back and between`() {
        for (turn in turns) {
            val camera = Camera(turn)
            val pose = Mannequin.seen(Mannequin.standing, camera)
            val stance = Stance.of(pose.body()!!, pose.spread()!!)!!
            fun posture(key: Key) = Mannequin.seen(key, camera).body()!!.posture(stance)
            assertEquals(Posture.STANDING, posture(Mannequin.standing), "turned $turn")
            assertEquals(Posture.STANDING, posture(Mannequin.takbir), "turned $turn")
            assertEquals(Posture.BOWING, posture(Mannequin.ruku()), "turned $turn")
            assertEquals(Posture.PROSTRATING, posture(Mannequin.sujud), "turned $turn")
            assertEquals(Posture.SITTING, posture(Mannequin.sitting), "turned $turn")
            assertEquals(Posture.SITTING, posture(Mannequin.sitting.turned(75f)), "turned $turn")
        }
    }

    @Test
    fun `standing straight is standing, whatever the model guesses of how near the shoulders are`() {
        for (turn in listOf(60f, 90f, 120f, 240f, 270f, 300f)) for (height in heights) for (away in aways) {
            val where = "turned $turn, $height high, $away away"
            val camera = Camera(turn, height, away, aimed = true)
            val film = Film(camera = camera)
            val stance = film.stance()
            val body = Mannequin.seen(Mannequin.standing, camera).guessedLeaning().upright().body()!!
            // By the guess the back leans too far to be standing, which used to be enough.
            if (turn == 90f || turn == 270f) assertTrue(body.bend(stance) >= 25f, where)
            assertTrue(body.bow(stance) < 0.5f, where)
            assertEquals(Posture.STANDING, body.posture(stance), where)
        }
    }

    @Test
    fun `a prayer read with that guess wrong all through is counted as it was made`() {
        for (turn in listOf(90f, 270f)) for (height in heights) for (away in aways) {
            val where = "turned $turn, $height high, $away away"
            val tracker = four(Film(camera = Camera(turn, height, away, aimed = true), misread = Pose::guessedLeaning)).play()
            assertEquals(4, tracker.count, where)
            assertEquals(0, tracker.rakaat.sumOf { it.missed().size }, where)
            // The standing is all there, not cut short by a ruku seen in it.
            assertTrue(tracker.rakaat.all { (it.stoodMs ?: 0) >= 2500 }, where)
        }
    }

    @Test
    fun `standing through a long recitation with that guess wrong is no ruku`() {
        for (height in heights) for (away in aways) {
            val film = Film(camera = Camera(90f, height, away, aimed = true), misread = Pose::guessedLeaning)
            val tracker = film.takbir().hold(60_000).play(finish = false)
            assertEquals(Posture.STANDING, tracker.posture, "$height high, $away away")
            assertTrue(tracker.course.none { it.posture == Posture.BOWING }, "$height high, $away away")
        }
    }

    @Test
    fun `the camera knows the side from the front, and facing it from facing away`() {
        fun stance(turn: Float) = Mannequin.seen(Mannequin.standing, Camera(turn)).let { Stance.of(it.body()!!, it.spread()!!)!! }
        assertTrue(stance(0f).side)
        assertTrue(stance(20f).side)
        assertFalse(stance(60f).side)
        assertFalse(stance(90f).side)
        assertEquals(1f, stance(90f).front, 0.05f)
        assertEquals(true, Mannequin.seen(Mannequin.standing, Camera(90f)).toward())
        assertEquals(false, Mannequin.seen(Mannequin.standing, Camera(270f)).toward())
    }

    @Test
    fun `facing the camera, sujud needs room below the feet`() {
        val pose = Mannequin.seen(Mannequin.standing, Camera(90f))
        val low = pose.body()!!.toe.y + 25f
        assertEquals(Hint.NO_ROOM, Pose(pose.width, low, pose.nose, pose.left, pose.right).hint())
        // Facing away it goes up the picture, and needs none.
        val away = Mannequin.seen(Mannequin.standing, Camera(270f))
        assertEquals(Hint.GOOD, Pose(away.width, low, away.nose, away.left, away.right).hint())
    }
}
