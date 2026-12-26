package app.spark.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The steps where the learner does something other than pick: type a number, pair things off, drag a piece, run an experiment. */
class DoingTest {
    private val text = javaClass.getResource("/doing.json")!!.readText()

    private fun with(old: String, new: String): Packs.Reading {
        assertTrue(old in text, "the pack has no $old")
        return Packs.read(text.replace(old, new))
    }

    private fun assertProblem(reading: Packs.Reading, about: String) =
        assertTrue(reading.problems.any { about in it }, "expected a problem about \"$about\", got ${reading.problems}")

    private val steps get() = Packs.read(text).pack!!.lessons.single().steps

    @Test
    fun `a lesson made of things to do is read whole`() {
        assertEquals(emptyList(), Packs.read(text).problems)
        assertEquals(listOf("Choice", "Place", "Fill", "Match", "Run"), steps.map { it::class.simpleName })
        // Every step that asks for something can give a nudge.
        assertEquals("Think of how wide and how tall the beam is by then.", steps[0].hint)
        assertTrue(steps.all { it.hint != null })
    }

    @Test
    fun `a number typed in is right within its tolerance`() {
        val fill = assertIs<Step.Fill>(steps[2])
        assertEquals("900 ÷ (3 × 3) =" to "units", fill.before to fill.after)
        assertTrue(fill.right(100.0))
        assertTrue(!fill.right(101.0))
        val loose = assertIs<Step.Fill>(with("\"answer\": 100,", "\"answer\": 100, \"tolerance\": 5,").pack!!.lessons.single().steps[2])
        assertTrue(loose.right(104.0) && !loose.right(106.0))
        assertProblem(with("\"answer\": 100,", "\"answer\": 100, \"tolerance\": -1,"), "\"tolerance\" can't be negative")
        assertProblem(with("\"answer\": 100,", "\"answer\": 3.14159265,"), "too long to type")
        assertProblem(with("\"answer\": 100,", ""), "\"answer\" is missing")
    }

    @Test
    fun `things to pair off are kept in their pairs`() {
        val match = assertIs<Step.Match>(steps[3])
        assertEquals(listOf("1 m", "2 m", "3 m", "4 m"), match.left)
        assertEquals(listOf("100%", "25%", "11%", "6%"), match.right)
        assertProblem(with("[\"4 m\", \"6%\"]", "[\"4 m\", \"25%\"]"), "two of the things to match are the same")
        assertProblem(with("[\"4 m\", \"6%\"]", "[\"4 m\"]"), "must be two pieces of text")
        assertProblem(with(", [\"3 m\", \"11%\"], [\"4 m\", \"6%\"]", ""), "\"pairs\" must be a list of 3 to 5")
    }

    @Test
    fun `a piece is dragged to where it belongs, and near enough is right`() {
        val place = assertIs<Step.Place>(steps[1])
        assertEquals(5, place.things.size)
        assertEquals("light", place.piece)
        assertTrue(place.right(Point(6.8, 2.7)))
        assertTrue(place.right(Point(7.2, 3.0)))
        assertTrue(!place.right(Point(6.0, 2.7)))
        assertTrue(!place.right(Point(4.0, 2.7)))
        assertProblem(with("\"piece\": \"light\"", "\"piece\": \"lamp\""), "\"piece\" must be the id of one of the things")
        assertProblem(with("\"piece\": \"light\"", "\"piece\": \"r1\""), "must be a dot, circle, box, polygon or text")
        assertProblem(with("\"to\": [6.8, 2.7]", "\"to\": [4.5, 2.7]"), "starts too near where it belongs")
        assertProblem(with("\"to\": [6.8, 2.7]", "\"to\": [11, 2.7]"), "\"to\" is off the board")
        assertProblem(with("\"within\": 0.6", "\"within\": 3"), "how near counts as right")
        assertProblem(with("\"at\": [6.8, 2.7], \"w\": 2.2", "\"at\": [9.5, 2.7], \"w\": 2.2"), "\"far\" is partly off the stage")
    }

    @Test
    fun `an experiment is run until it reads the goal`() {
        val run = assertIs<Step.Run>(steps[4])
        assertEquals(100.0, run.reads(1.0))
        assertEquals(25.0, run.reads(2.0))
        assertTrue(run.hits(3.2) && run.hits(3.1))
        assertTrue(!run.hits(3.0) && !run.hits(3.3) && !run.hits(run.param.start))
        assertEquals("Distance" to "m", run.name to run.unit)
        assertEquals("Light on the page" to "%", run.label to run.measure)
        assertProblem(with("\"goal\": 10", "\"goal\": 100"), "already reads the goal at the start")
        assertProblem(with("\"goal\": 10", "\"goal\": 1"), "no stop of the slider")
        assertProblem(with("\"value\": \"100/a^2\"", "\"value\": \"100/(a-2)\""), "has no value at some stop")
        assertProblem(with("\"tolerance\": 0.6", "\"tolerance\": -1"), "\"tolerance\" can't be negative")
    }

    @Test
    fun `a lesson teaches by doing, so it can't be mostly reading`() {
        val read = """{"kind": "read", "text": "Read this."},"""
        val place = "{\"kind\": \"place\""
        assertEquals(emptyList(), with(place, read + read + place).problems)
        assertProblem(with(place, read + read + read + place), "a lesson teaches by doing: at most 2 of its steps may be \"read\"")
        // A board with a piece to drag, and an experiment to run, are each something to look at.
        assertNull(Packs.read(text).problems.firstOrNull { "shows as well as tells" in it })
    }
}
