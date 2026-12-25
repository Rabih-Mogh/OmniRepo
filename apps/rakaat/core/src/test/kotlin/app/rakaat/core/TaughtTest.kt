package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The four positions shown once from where the phone stands, and a prayer read by them. */
class TaughtTest {
    private val turns = (0 until 360 step 30).map { it.toFloat() }
    private val heights = listOf(0.06f, 0.3f, 0.55f, 0.9f)
    private val aways = listOf(1.2f, 1.6f, 2.2f)

    private fun four(film: Film, ruku: Key = Mannequin.ruku()) =
        film.takbir().rakaa(ruku).stand().rakaa(ruku).sit().stand().rakaa(ruku).stand().rakaa(ruku).sit().salam()

    private fun everywhere(depth: Boolean = true, check: (Camera, String) -> Unit) {
        for (turn in turns) for (height in heights) for (away in aways) {
            check(Camera(turn, height, away, depth), "turned $turn, $height high, $away away")
        }
    }

    @Test
    fun `the four positions are taken one after another, each once it is held`() {
        val film = Film()
        val lesson = Lesson(film.stance())
        val taken = mutableListOf<Lesson.Step?>()
        film.lesson().frames.forEach { (at, pose) ->
            val before = lesson.step
            if (lesson.see(at, pose?.upright()?.body())) taken += before
        }
        assertEquals(listOf<Lesson.Step?>(Lesson.Step.STAND, Lesson.Step.BOW, Lesson.Step.PROSTRATE, Lesson.Step.SIT), taken)
        assertNull(lesson.step)
        val taught = assertNotNull(lesson.taught)
        assertEquals(1f, taught.standing.hip, 0.03f)
        assertTrue(taught.bowing.shoulder < 0.8f)
        assertTrue(taught.prostrating.shoulder < taught.sitting.shoulder)
    }

    @Test
    fun `standing on is not taken for the bow, and after a while that is said`() {
        val lesson = Film().hold(20_000).learn()
        assertEquals(Lesson.Step.BOW, lesson.step)
        assertTrue(lesson.stuck)
        assertNull(lesson.taught)
    }

    @Test
    fun `a position passed through without being held is not taken`() {
        // Down to the bow and straight up again, three times.
        val film = Film().hold(2500)
        repeat(3) { film.to(Mannequin.ruku(), 700).hold(600).to(Mannequin.standing, 700).hold(600) }
        assertEquals(Lesson.Step.BOW, film.learn().step)
    }

    @Test
    fun `the positions can be shown from every side`() {
        everywhere { camera, where -> assertNotNull(Film(camera = camera).lesson().learn().taught, where) }
    }

    @Test
    fun `shown from any side, four rakaat are counted with the takbir and the salam`() {
        everywhere { camera, where ->
            val taught = Film(camera = camera).lesson().learn().taught
            val tracker = four(Film(camera = camera)).play(taught = taught)
            assertEquals(4, tracker.count, where)
            assertEquals(0, tracker.rakaat.sumOf { it.missed().size }, where)
            assertNotNull(tracker.takbirAt, where)
            assertNotNull(tracker.salamAt, where)
        }
    }

    @Test
    fun `the same with no guess at depth, and with that guess wrong all through`() {
        everywhere(depth = false) { camera, where ->
            val taught = Film(camera = camera).lesson().learn().taught
            assertEquals(4, four(Film(camera = camera)).play(taught = taught).count, where)
        }
        everywhere { camera, where ->
            val taught = Film(camera = camera, misread = Pose::guessedLeaning).lesson().learn().taught
            val tracker = four(Film(camera = camera, misread = Pose::guessedLeaning)).play(taught = taught)
            assertEquals(4, tracker.count, where)
            assertTrue(tracker.rakaat.all { (it.stoodMs ?: 0) >= 2500 }, where)
        }
    }

    @Test
    fun `the same with the camera's reading shaking`() {
        for (turn in listOf(0f, 60f, 90f, 180f, 270f)) for (height in listOf(0.3f, 0.9f)) {
            val camera = Camera(turn, height)
            val taught = Film(camera = camera, shake = 3f).lesson().learn().taught
            assertNotNull(taught, "turned $turn, $height high")
            assertEquals(4, four(Film(camera = camera, shake = 3f)).play(taught = taught).count, "turned $turn, $height high")
        }
    }

    @Test
    fun `a ruku not as deep as the one shown, or deeper, is a ruku all the same`() {
        for (turn in turns) for (height in listOf(0.3f, 0.55f, 0.9f)) for (tilt in listOf(20f, -20f)) {
            val camera = Camera(turn, height)
            val taught = Film(camera = camera).lesson().learn().taught
            val tracker = four(Film(camera = camera), Mannequin.ruku(tilt = tilt)).play(taught = taught)
            assertEquals(4, tracker.count, "turned $turn, $height high")
            assertTrue(tracker.rakaat.all { it.ruku != null }, "turned $turn, $height high")
        }
    }

    @Test
    fun `standing through a long recitation is no ruku, and leaning on the way down is none either`() {
        for (turn in listOf(0f, 90f, 270f)) {
            val camera = Camera(turn)
            val taught = Film(camera = camera).lesson().learn().taught
            val stood = Film(camera = camera).takbir().hold(60_000).play(finish = false, taught = taught)
            assertEquals(Posture.STANDING, stood.posture, "turned $turn")
            assertTrue(stood.course.none { it.posture == Posture.BOWING }, "turned $turn")
        }
    }

    @Test
    fun `a session takes the lesson between prayers and counts by it after`() {
        val camera = Camera(90f, 0.3f, 1.6f, aimed = true)
        val session = Session()
        var at = 0L
        fun show(film: Film) {
            film.frames.forEach { (offset, pose) -> session.see(at + offset, pose) }
            at += film.now
        }
        session.teach()
        assertTrue(session.teaching)
        // Standing ready first, as for a prayer; then each position.
        show(Film(camera = camera).hold(2200))
        assertNotNull(session.lesson)
        show(Film(camera = camera).lesson())
        assertFalse(session.teaching)
        assertEquals(4, session.shown)
        assertNotNull(session.taught)
        assertFalse(session.counting)
        // Up again, and a prayer of two.
        show(Film(camera = camera).hold(2500).takbir().rakaa().stand().rakaa().tashahhud().salam())
        assertEquals(listOf(2), session.finish().map { it.rakaat.size })
    }

    @Test
    fun `the lesson can be skipped, and isn't begun in the middle of a prayer`() {
        val session = Session()
        session.teach()
        session.skip()
        assertFalse(session.teaching)
        var at = 0L
        val film = Film().hold(2500).takbir().hold(1000)
        film.frames.forEach { (offset, pose) -> session.see(offset, pose) }
        at += film.now
        assertTrue(session.counting)
        session.teach()
        assertFalse(session.teaching)
    }

    @Test
    fun `a phone leant another way has been moved, and what was shown is let go`() {
        val camera = Camera(90f, 0.3f, 1.6f, aimed = true)
        val taught = Film(camera = camera).lesson().learn().taught!!
        val standing = Mannequin.seen(Mannequin.standing, camera)
        val session = Session(taught = taught.copy(lift = standing.lift))
        session.see(0, standing)
        assertNotNull(session.taught)
        // A degree or two is the phone settling.
        session.see(50, Pose(standing.width, standing.height, standing.nose, standing.left, standing.right, standing.lift!! + 2f, standing.focal))
        assertNotNull(session.taught)
        session.see(100, Pose(standing.width, standing.height, standing.nose, standing.left, standing.right, standing.lift!! + 9f, standing.focal))
        assertNull(session.taught)
    }

    @Test
    fun `reading carefully, a position is believed later and the prayer comes out the same`() {
        val quick = Film().hold(5000).to(Mannequin.ruku(), 700).hold(200)
        assertEquals(Posture.BOWING, quick.play(finish = false).posture)
        assertEquals(Posture.STANDING, quick.play(finish = false, careful = true).posture)
        val tracker = four(Film()).play(careful = true)
        assertEquals(4, tracker.count)
        assertEquals(0, tracker.rakaat.sumOf { it.missed().size })
        assertNotNull(tracker.takbirAt)
    }
}
