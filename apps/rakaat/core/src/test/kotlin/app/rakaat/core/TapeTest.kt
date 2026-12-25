package app.rakaat.core

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A count recorded as numbers and counted again from the recording. */
class TapeTest {
    private fun four(film: Film) =
        film.hold(2500).takbir().rakaa().stand().rakaa().sit().stand().rakaa().stand().rakaa().tashahhud().salam()

    private fun record(film: Film, before: (DataOutputStream) -> Unit = {}): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            Tape.begin(out)
            before(out)
            film.frames.forEach { (at, pose) -> Tape.write(out, 1000 + at, pose) }
        }
        return bytes.toByteArray()
    }

    @Test
    fun `a recording gives back every picture as it was`() {
        val film = Film(camera = Camera(60f, 0.3f, 1.6f, aimed = true)).hold(300).gone(100).hold(100)
        val frames = Tape.read(record(film).inputStream())
        assertEquals(film.frames.size, frames.size)
        film.frames.zip(frames).forEach { (shot, frame) ->
            assertEquals(1000 + shot.first, frame.at)
            val pose = shot.second
            if (pose == null) {
                assertNull(frame.pose)
            } else {
                val back = assertNotNull(frame.pose)
                assertEquals(pose.left, back.left)
                assertEquals(pose.right, back.right)
                assertEquals(pose.nose, back.nose)
                assertEquals(pose.lift, back.lift)
                assertEquals(pose.focal, back.focal)
            }
        }
    }

    @Test
    fun `counted again from the recording, a prayer comes out as it did`() {
        val film = four(Film())
        val session = Session()
        film.frames.forEach { (at, pose) -> session.see(1000 + at, pose) }
        val live = session.finish()

        val played = replay(Tape.read(record(film).inputStream()))
        assertEquals(listOf(4), played.counts)
        assertEquals(live, played.prayers)
        assertEquals(film.frames.size, played.pictures)
        assertEquals(20f, played.rate, 0.5f)
        // What happened is told in order.
        val told = played.lines.joinToString("\n")
        assertTrue("takbir" in told, told)
        assertTrue("rakaa 4 counted" in told, told)
        assertTrue("the prayer ends at its salam: 4 rakaat" in told, told)
        assertTrue(told.indexOf("bowing") < told.indexOf("prostrating"), told)
    }

    @Test
    fun `a recording cut short gives what came before`() {
        val whole = record(four(Film()))
        val frames = Tape.read(whole.copyOf(whole.size * 2 / 3 + 7).inputStream())
        assertTrue(frames.size > 100)
        assertTrue(replay(frames).counts.single() in 1..3)
    }

    @Test
    fun `what was asked of the count is on the recording, and is asked again`() {
        val camera = Camera(90f, 0.3f, 1.6f, aimed = true)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            Tape.begin(out)
            Tape.mark(out, 0, Tape.Mark.CAREFUL)
            Tape.mark(out, 0, Tape.Mark.TEACH)
            var at = 0L
            for (film in listOf(Film(camera = camera).hold(2200), Film(camera = camera).lesson(), Film(camera = camera).hold(2500).takbir().rakaa().stand().rakaa().tashahhud().salam())) {
                film.frames.forEach { (offset, pose) -> Tape.write(out, at + offset, pose) }
                at += film.now
            }
        }
        val played = replay(Tape.read(bytes.toByteArray().inputStream()))
        assertEquals(listOf(2), played.counts)
        val told = played.lines.joinToString("\n")
        assertTrue("reading carefully" in told, told)
        assertTrue("to show: bow" in told, told)
        assertTrue("the positions have been shown" in told, told)
    }

    @Test
    fun `the positions shown before a recording began go with it`() {
        val camera = Camera(90f, 0.3f, 1.6f, aimed = true)
        val taught = Film(camera = camera).lesson().learn().taught!!.copy(lift = 12.5f)
        val bytes = record(Film(camera = camera).hold(100)) { Tape.mark(it, 0, Tape.Mark.TAUGHT, taught) }
        assertEquals(taught, Tape.read(bytes.inputStream()).first().taught)
    }

    /**
     * Every recording kept in the tests' recordings folder is counted again, and has to
     * come out as the line beside it says: "name.rkt" with "name.txt" holding the rakaat
     * of each prayer in it, as in "4" or "2, 4". None is kept yet.
     */
    @Test
    fun `every recording kept comes out as it should`() {
        val folder = File("src/test/resources/recordings")
        for (file in folder.listFiles { it -> it.extension == "rkt" }.orEmpty()) {
            val wanted = File(folder, file.nameWithoutExtension + ".txt").readLines().first().split(",").map { it.trim().toInt() }
            val played = file.inputStream().use { replay(Tape.read(it)) }
            assertEquals(wanted, played.counts, file.name + "\n" + played.lines.joinToString("\n"))
        }
    }
}
