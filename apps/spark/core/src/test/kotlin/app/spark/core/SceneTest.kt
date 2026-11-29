package app.spark.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SceneTest {
    private val square = Thing.box("sq", Point(3.0, 3.0), 2.0, 2.0, Tint.BLUE)
    private val ring = Thing.circle("ring", Point(7.0, 3.0), 1.0, Tint.TEAL)
    private val word = Thing.text("t", Point(5.0, 5.0), "Hello")
    private val spot = Thing.dot("p", Point(1.0, 1.0))

    private fun Scene.look(ms: Int, id: String) = frame(ms).looks.single { it.thing.id == id }

    /** The moment the beat at [index] has finished its move. */
    private fun Scene.after(index: Int) = beats[index].starts + Scene.MOVE_MS

    private fun assertNear(want: Point, got: Point) =
        assertTrue(abs(want.x - got.x) < 1e-9 && abs(want.y - got.y) < 1e-9, "wanted $want, got $got")

    @Test
    fun `every line is the same number of points, with a shape's corners among them`() {
        val triangle = Thing.polygon("tri", listOf(Point(1.0, 1.0), Point(5.0, 1.0), Point(1.0, 4.0)))
        val line = Thing.line("l", Point(1.0, 1.0), Point(4.0, 5.0))
        val curve = Thing.curve("f", Expr.parse("x^2/6"), 0.0, 6.0)
        for (thing in listOf(square, ring, triangle, line, curve)) assertEquals(Scene.GRAIN, thing.outline.size, thing.id)
        for (corner in listOf(Point(1.0, 1.0), Point(5.0, 1.0), Point(1.0, 4.0))) assertTrue(corner in triangle.outline, "$corner")
        for (corner in listOf(Point(2.0, 2.0), Point(4.0, 2.0), Point(4.0, 4.0), Point(2.0, 4.0))) assertTrue(corner in square.outline, "$corner")
        // The longest side of the triangle, 5 long of 12 round, gets the most points.
        assertEquals(25, triangle.outline.count { abs((it.x - 1) * 3 + (it.y - 4) * 4) < 1e-9 && it.x > 1 })
        assertEquals(Point(1.0, 1.0), line.outline.first())
        assertNear(Point(4.0, 5.0), line.outline.last())
        assertNear(Point(6.0, 6.0), curve.outline.last())
        assertEquals(Point(2.5, 3.0), line.centre)
        for (point in ring.outline) assertEquals(1.0, hypot(point.x - 7, point.y - 3), 1e-9)
        assertTrue(dotless(spot) && dotless(word))
    }

    private fun dotless(thing: Thing) = thing.outline.isEmpty() && !thing.closed

    @Test
    fun `a shape given clockwise is taken anticlockwise, so two shapes never twist into each other`() {
        fun area(points: List<Point>) = points.indices.sumOf { points[it].x * points[(it + 1) % points.size].y - points[(it + 1) % points.size].x * points[it].y }
        val clockwise = Thing.polygon("tri", listOf(Point(1.0, 4.0), Point(5.0, 1.0), Point(1.0, 1.0)))
        assertTrue(area(clockwise.outline) > 0)
        assertTrue(area(square.outline) > 0)
        assertTrue(area(ring.outline) > 0)
    }

    @Test
    fun `moves play one after another, and those made together share a beat`() {
        val scene = Scene(
            listOf(square, word),
            listOf(Move(Act.DRAW, "sq", say = "A square."), Move(Act.DRAW, "t", together = true), Move(Act.MOVE, "sq", by = Point(1.0, 0.0)), Move(Act.FLASH, "sq")),
        )
        assertEquals(listOf(2, 1, 1), scene.beats.map { it.moves.size })
        assertEquals(Scene.LEAD_MS, scene.beats[0].starts)
        for (i in 1..2) assertEquals(scene.beats[i - 1].starts + scene.beats[i - 1].lasts, scene.beats[i].starts)
        assertEquals(scene.beats[2].starts + scene.beats[2].lasts, scene.length)
        // A move with no line under it lasts its move and a rest.
        assertEquals(Scene.MOVE_MS + Scene.REST_MS, scene.beats[1].lasts)

        // Before the first beat the stage is empty.
        val before = scene.frame(0)
        assertEquals(-1, before.beat)
        assertNull(before.say)
        assertTrue(before.looks.all { it.shown == 0.0 })

        // Half way through the first beat both are half drawn.
        val half = scene.frame(Scene.LEAD_MS + Scene.MOVE_MS / 2)
        assertEquals(0, half.beat)
        assertEquals("A square.", half.say)
        for (look in half.looks) {
            assertEquals(1.0, look.shown)
            assertEquals(0.5, look.drawn, 0.01)
        }
        // The line stays under the stage until another takes its place.
        assertEquals("A square.", scene.frame(scene.length).say)
        assertEquals(2, scene.frame(scene.length).beat)
        assertNear(Point(4.0, 3.0), scene.look(scene.length, "sq").centre)
        assertEquals(1.0, scene.look(scene.length, "sq").drawn)
    }

    @Test
    fun `a line under the stage is given time to be read`() {
        val long = "This is a line of some length, long enough to take a while to read through"
        val scene = Scene(listOf(square), listOf(Move(Act.DRAW, "sq", say = long), Move(Act.FLASH, "sq", say = "Short.")))
        assertTrue(scene.beats[0].lasts > 3000, "${scene.beats[0].lasts}")
        assertTrue(scene.beats[0].lasts > scene.beats[1].lasts)
        assertEquals(Scene.MOVE_MS + Scene.REST_MS, scene.beats[1].lasts)
    }

    @Test
    fun `a move starts slowly, hurries and stops slowly`() {
        assertEquals(0.0, Scene.smooth(0.0))
        assertEquals(0.5, Scene.smooth(0.5), 1e-9)
        assertEquals(1.0, Scene.smooth(1.0))
        assertTrue(Scene.smooth(0.1) < 0.02)
        assertTrue(Scene.smooth(0.9) > 0.98)
    }

    @Test
    fun `a thing is moved, grown, turned and coloured about its centre`() {
        val scene = Scene(
            listOf(square, word),
            listOf(
                Move(Act.FADE, "sq"),
                Move(Act.MOVE, "sq", to = Point(6.0, 3.0)),
                Move(Act.GROW, "sq", amount = 2.0),
                Move(Act.TURN, "sq", amount = 90.0),
                Move(Act.COLOR, "sq", tint = Tint.YELLOW),
                Move(Act.DRAW, "t"),
                Move(Act.GROW, "t", amount = 1.5),
                Move(Act.HIDE, "sq"),
            ),
        )
        assertEquals(emptyList(), scene.faults())
        // Fading in: drawn whole, half there half way through.
        assertEquals(0.5, scene.look(scene.beats[0].starts + Scene.MOVE_MS / 2, "sq").shown, 0.01)
        assertEquals(1.0, scene.look(scene.beats[0].starts + Scene.MOVE_MS / 2, "sq").drawn)

        val moved = scene.look(scene.after(1), "sq")
        assertNear(Point(6.0, 3.0), moved.centre)
        assertEquals(Point(5.0, 2.0) to Point(7.0, 4.0), moved.reach())

        val grown = scene.look(scene.after(2), "sq")
        assertNear(Point(6.0, 3.0), grown.centre)
        assertEquals(Point(4.0, 1.0) to Point(8.0, 5.0), grown.reach())

        // A quarter turn puts each corner where the next one was.
        val turned = scene.look(scene.after(3), "sq")
        assertNear(Point(8.0, 1.0), turned.outline[0])
        val (low, high) = turned.reach()
        assertNear(Point(4.0, 1.0), low)
        assertNear(Point(8.0, 5.0), high)

        val mid = scene.look(scene.beats[4].starts + Scene.MOVE_MS / 2, "sq")
        assertEquals(Tint.BLUE, mid.tint)
        assertEquals(Tint.YELLOW, mid.toward)
        assertEquals(0.5, mid.blend, 0.01)
        val coloured = scene.look(scene.after(4), "sq")
        assertEquals(Tint.YELLOW, coloured.tint)
        assertEquals(0.0, coloured.blend)

        // Text has no line to grow: it is written larger.
        assertEquals(1.5, scene.look(scene.after(6), "t").scale, 1e-9)
        assertEquals(0.0, scene.look(scene.after(7), "sq").shown, 1e-9)
        assertEquals(1.0, scene.look(scene.after(7), "t").shown)
    }

    @Test
    fun `a flash comes and goes within its move`() {
        val scene = Scene(listOf(square), listOf(Move(Act.DRAW, "sq"), Move(Act.FLASH, "sq")))
        assertEquals(1.0, scene.look(scene.beats[1].starts + Scene.MOVE_MS / 2, "sq").flash, 0.01)
        assertEquals(0.0, scene.look(scene.after(1), "sq").flash, 1e-9)
        assertEquals(0.0, scene.look(scene.beats[1].starts, "sq").flash, 1e-9)
    }

    @Test
    fun `one shape is bent into another, point for point, and ends as the other`() {
        val scene = Scene(listOf(square, ring), listOf(Move(Act.DRAW, "sq"), Move(Act.MORPH, "sq", into = "ring")))
        assertEquals(emptyList(), scene.faults())
        val mid = scene.look(scene.beats[1].starts + Scene.MOVE_MS / 2, "sq")
        // Half way there it sits half way between them, half way from one colour to the other.
        assertNear(Point(5.0, 3.0), mid.centre)
        assertEquals(Tint.TEAL, mid.toward)
        assertEquals(0.5, mid.blend, 0.01)
        // And is something between a square and a circle: no point is as far out as a corner, none as near as a side.
        for (point in mid.outline) {
            val out = hypot(point.x - 5, point.y - 3)
            assertTrue(out > 0.99 && out < 1.3, "$out")
        }
        assertEquals(0.0, scene.look(scene.beats[1].starts + Scene.MOVE_MS / 2, "ring").shown)

        val end = scene.frame(scene.after(1)).looks
        assertEquals(0.0, end.single { it.thing.id == "sq" }.shown)
        val circle = end.single { it.thing.id == "ring" }
        assertEquals(1.0, circle.shown)
        assertEquals(1.0, circle.drawn)
        assertEquals(ring.outline, circle.outline)
    }

    @Test
    fun `a word that becomes another travels over and gives way`() {
        val other = Thing.text("u", Point(5.0, 2.0), "World")
        val scene = Scene(listOf(word, other), listOf(Move(Act.DRAW, "t"), Move(Act.MORPH, "t", into = "u")))
        val at = scene.beats[1].starts + Scene.MOVE_MS / 2
        assertNear(Point(5.0, 3.5), scene.look(at, "t").centre)
        assertEquals(0.5, scene.look(at, "t").shown, 0.01)
        assertEquals(0.5, scene.look(at, "u").shown, 0.01)
        assertNear(Point(5.0, 2.0), scene.look(at, "u").centre)
        assertEquals(1.0, scene.look(scene.after(1), "u").shown)
        assertEquals(0.0, scene.look(scene.after(1), "t").shown)
    }

    @Test
    fun `what would not play is said, move by move`() {
        fun faults(vararg moves: Move) = Scene(listOf(square, ring, word), moves.toList()).faults()
        val all = arrayOf(Move(Act.DRAW, "sq"), Move(Act.DRAW, "ring"), Move(Act.DRAW, "t"))
        assertEquals(emptyList(), faults(*all))
        assertEquals(listOf("move 1: \"sq\" isn't on the stage; draw it first", "\"sq\" is never drawn"), faults(Move(Act.FLASH, "sq"), all[1], all[2]))
        assertEquals(listOf("move 4: \"sq\" is already on the stage"), faults(*all, Move(Act.FADE, "sq")))
        assertEquals(listOf("move 4: there is no thing \"zz\""), faults(*all, Move(Act.HIDE, "zz")))
        assertEquals(listOf("\"t\" is never drawn"), faults(all[0], all[1]))
        assertEquals(listOf("the scene ends on an empty stage"), Scene(listOf(square), listOf(Move(Act.DRAW, "sq"), Move(Act.HIDE, "sq"))).faults())
        // A thing hidden may be drawn again, and a morph brings on the thing it ends in.
        assertEquals(emptyList(), Scene(listOf(square), listOf(Move(Act.DRAW, "sq"), Move(Act.HIDE, "sq"), Move(Act.FADE, "sq"))).faults())
        assertEquals(emptyList(), faults(all[0], Move(Act.MORPH, "sq", into = "ring"), Move(Act.FLASH, "ring"), all[2]))
        assertEquals(
            listOf("move 3: \"sq\" isn't on the stage; draw it first"),
            faults(all[0], Move(Act.MORPH, "sq", into = "ring"), Move(Act.FLASH, "sq"), all[2]),
        )
        assertEquals(listOf("move 3: \"ring\" is already on the stage; a morph ends in a thing not yet drawn"), faults(all[0], all[1], Move(Act.MORPH, "sq", into = "ring"), all[2]))
    }

    @Test
    fun `nothing may be carried off the stage`() {
        fun faults(thing: Thing, vararg moves: Move) = Scene(listOf(thing), listOf(Move(Act.DRAW, thing.id)) + moves).faults()
        assertEquals(emptyList(), faults(square, Move(Act.MOVE, "sq", to = Point(9.0, 5.0))))
        assertTrue(faults(square, Move(Act.MOVE, "sq", to = Point(9.5, 5.0))).single().startsWith("\"sq\" is partly off the stage after move 2"))
        assertTrue(faults(square, Move(Act.GROW, "sq", amount = 4.0)).single().startsWith("\"sq\" is partly off the stage after move 2"))
        assertTrue(faults(Thing.circle("c", Point(0.5, 3.0), 1.0)).single().startsWith("\"c\" is partly off the stage after move 1"))
        // Words are measured by their letters.
        assertEquals(emptyList(), faults(Thing.text("w", Point(5.0, 3.0), "x".repeat(28))))
        assertTrue(faults(Thing.text("w", Point(2.0, 3.0), "x".repeat(28))).isNotEmpty())
        assertTrue(faults(Thing.text("w", Point(5.0, 3.0), "x".repeat(28), scale = 2.0)).isNotEmpty())
        // What has been hidden is nobody's business.
        assertEquals(
            emptyList(),
            Scene(listOf(square, ring), listOf(Move(Act.DRAW, "sq"), Move(Act.DRAW, "ring"), Move(Act.HIDE, "sq"), Move(Act.MOVE, "sq", by = Point(20.0, 0.0)))).faults()
                .filterNot { "isn't on the stage" in it },
        )
    }
}
