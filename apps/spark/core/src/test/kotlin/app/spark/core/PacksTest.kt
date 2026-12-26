package app.spark.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PacksTest {
    private val text = javaClass.getResource("/pack.json")!!.readText()

    /** The good pack with one piece of its text swapped for another. */
    private fun with(old: String, new: String): Packs.Reading {
        assertTrue(old in text, "the pack has no $old")
        return Packs.read(text.replace(old, new))
    }

    private fun assertProblem(reading: Packs.Reading, about: String) =
        assertTrue(reading.problems.any { about in it }, "expected a problem about \"$about\", got ${reading.problems}")

    @Test
    fun `a good pack is read whole`() {
        val reading = Packs.read(text)
        assertEquals(emptyList(), reading.problems)
        val pack = assertNotNull(reading.pack)
        assertEquals(LocalDate.of(2026, 11, 26).toEpochDay(), pack.day)
        assertEquals(listOf(Kind.IDEA, Kind.NEWS, Kind.PUZZLE), pack.reels.map { it.kind })

        val reel = pack.reels[0]
        assertEquals("2026-11-26-pairs", reel.lesson)
        assertEquals(listOf("probability", "intuition"), reel.tags)
        assertEquals(2, reel.beats.size)
        assertEquals(0.5, assertIs<Visual.Curve>(reel.visual).plot.at(23.0), 0.01)
        assertEquals(Source("Example News", "https://example.com/chip"), pack.reels[1].source)
        assertEquals(Visual.Dots(3, 2), pack.reels[2].visual)

        val steps = pack.lessons.single().steps
        // The right answer is the first option as written; the rest are the wrong ones, each with what is wrong with it.
        val choice = assertIs<Step.Choice>(steps[0])
        assertEquals("6", choice.right)
        assertEquals(listOf("4", "8"), choice.wrong)
        assertEquals("That counts every person twice.", choice.mistake("8"))
        assertNull(choice.mistake("6"))
        // A picture goes with the question, and another is kept for the explanation.
        assertEquals(Picture(Visual.Grid(1, 4, 4), "Four people"), choice.picture)
        assertEquals(Visual.Bars(listOf("2 people", "3 people", "4 people"), listOf(1.0, 3.0, 6.0), 2), choice.reveal?.visual)
        assertEquals(Picture(Visual.Number(253.0, 0, "", "pairs"), null), steps[1].picture)
        assertNull(steps[1].reveal)
        val order = assertIs<Step.Order>(steps[2])
        assertEquals(3, order.items.size)
        assertNull(order.picture)
        val line = assertIs<Visual.Line>(order.reveal?.visual)
        assertEquals(Mark(253.0, "23 people"), line.points[2])
        assertEquals(2, line.highlight)
        val estimate = assertIs<Step.Estimate>(steps[3])
        assertEquals(23.0, estimate.answer)
        val curve = assertIs<Visual.Curve>(estimate.reveal?.visual)
        assertEquals(listOf("Any two", "You and one"), curve.names)
        assertEquals(Mark(23.0, "23 people: 50%"), curve.mark)
        assertEquals(0.06, assertNotNull(curve.versus).at(23.0), 0.005)
        assertEquals("The chance of a shared birthday", estimate.reveal?.caption)
        val explore = assertIs<Step.Explore>(steps[4])
        assertTrue(explore.hits(1.0))
        assertTrue(!explore.hits(0.5))
        assertEquals(45.0, explore.shows.single().value.at(0.0, 1.0))
    }

    @Test
    fun `text that isn't a pack is refused outright`() {
        assertNull(Packs.read("nonsense").pack)
        assertNull(Packs.read("[]").pack)
        assertNull(with("\"format\": 1", "\"format\": 2").pack)
        assertNull(with("\"day\": \"2026-11-26\"", "\"day\": \"yesterday\"").pack)
    }

    @Test
    fun `a reel with something wrong is left out and the rest are kept`() {
        val reading = with("\"kind\": \"puzzle\"", "\"kind\": \"riddle\"")
        assertProblem(reading, "2026-11-26-doors: \"kind\" is \"riddle\"")
        assertEquals(listOf("2026-11-26-birthday", "2026-11-26-chip"), reading.pack!!.reels.map { it.id })
        assertEquals(1, reading.pack!!.lessons.size)
    }

    @Test
    fun `what a reel needs is checked`() {
        assertProblem(with("\"id\": \"2026-11-26-chip\"", "\"id\": \"chip\""), "must start with \"2026-11-26-\"")
        assertProblem(with("\"id\": \"2026-11-26-chip\"", "\"id\": \"2026-11-26-doors\""), "used twice")
        assertProblem(with("\"topic\": \"computing\"", "\"topic\": \"Computer Science\""), "one lowercase word")
        assertProblem(with("\"tags\": [\"chips\"]", "\"tags\": []"), "\"tags\" must be a list of 1 to 5")
        assertProblem(with("A new chip does one thing well.", "x".repeat(91)), "\"hook\" is 91 characters")
        assertProblem(with("\"source\": {\"title\": \"Example News\", \"url\": \"https://example.com/chip\"}", "\"x\": 1"), "news needs a \"source\"")
        assertProblem(with("https://example.com/chip", "http://example.com/chip"), "https://")
        assertProblem(with("\"lesson\": \"2026-11-26-pairs\"", "\"lesson\": \"2026-11-26-gone\""), "isn't in this pack")
        assertProblem(with("\"takeaway\": \"Count the pairs, not the people.\",", ""), "\"takeaway\" is missing")
    }

    @Test
    fun `a reel has to fit one screen`() {
        val beat = "x".repeat(150)
        val reading = with("\"beats\": [\"It was announced this week.\"]", "\"beats\": [\"$beat\", \"$beat\", \"$beat\", \"$beat\"]")
        assertProblem(reading, "2026-11-26-chip: its hook, beats and takeaway come to")
        assertEquals(2, reading.pack!!.reels.size)
    }

    @Test
    fun `a lesson no reel leads to is reported, and kept`() {
        val reading = with("\"lesson\": \"2026-11-26-pairs\"", "\"x\": 1")
        assertProblem(reading, "2026-11-26-pairs: no reel leads to this lesson")
        assertEquals(1, reading.pack!!.lessons.size)
    }

    @Test
    fun `a visual that can't be drawn is refused with its reel`() {
        assertProblem(with("1 - exp(-x*(x-1)/730)", "1 - exp(-x*(x-1)/730"), "bracket")
        assertProblem(with("1 - exp(-x*(x-1)/730)", "1/(x-30)"), "no value somewhere")
        assertProblem(with("\"values\": [1, 3.5]", "\"values\": [1, 3.5, 2]"), "as many labels as values")
        assertProblem(with("\"highlight\": 1", "\"highlight\": 2"), "\"highlight\"")
        assertProblem(with("\"total\": 3, \"lit\": 2", "\"total\": 3, \"lit\": 4"), "dots need")
        val reading = with("\"kind\": \"dots\"", "\"kind\": \"spiral\"")
        assertProblem(reading, "2026-11-26-doors, visual")
        assertEquals(2, reading.pack!!.reels.size)
    }

    @Test
    fun `the pictures a lesson can show are checked`() {
        val bars = "{\"kind\": \"bars\", \"labels\": [\"2 people\", \"3 people\", \"4 people\"], \"values\": [1, 3, 6], \"highlight\": 2, \"caption\": \"Pairs among them\"}"
        fun reveal(visual: String) = with(bars, visual)
        fun share(rest: String) = reveal("{\"kind\": \"share\", $rest}")

        val reading = share("\"labels\": [\"True\", \"False\"], \"values\": [99, 999]")
        assertEquals(emptyList(), reading.problems)
        val drawn = assertIs<Visual.Share>(reading.pack!!.lessons.single().steps[0].reveal?.visual)
        assertEquals(0, drawn.highlight)
        assertEquals(listOf("9%", "91%"), listOf(drawn.percent(0), drawn.percent(1)))
        assertEquals("<1%", Visual.Share(listOf("a", "b"), listOf(1.0, 999.0), 0).percent(0))
        assertProblem(share("\"labels\": [\"True\", \"False\"], \"values\": [99]"), "\"values\" must be a list of 2 to 5")
        assertProblem(share("\"labels\": [\"True\", \"False\"], \"values\": [0, 0]"), "one must be above zero")
        assertProblem(share("\"labels\": [\"True\", \"False\"], \"values\": [1, 2], \"highlight\": 2"), "the position of a part")

        assertProblem(with("\"rows\": 1, \"columns\": 4", "\"rows\": 1, \"columns\": 11"), "a grid needs")
        assertProblem(with("\"rows\": 1, \"columns\": 4", "\"rows\": 1, \"columns\": 4, \"lit\": 5"), "a grid needs")
        assertProblem(with("{\"at\": 253, \"label\": \"23 people\"}", "{\"at\": 353, \"label\": \"23 people\"}"), "a point is off the line")
        assertProblem(with("\"highlight\": 2, \"caption\": \"How many", "\"highlight\": 3, \"caption\": \"How many"), "the position of a point")
        assertProblem(with("\"versus\": \"1-(364/365)^x\", ", ""), "there is no \"versus\"")
        assertProblem(with("\"versus\": \"1-(364/365)^x\"", "\"versus\": \"1/(x-30)\""), "no value somewhere")
        assertProblem(with("\"mark\": {\"x\": 23,", "\"mark\": {\"x\": 61,"), "the mark is outside")
        assertProblem(with("\"caption\": \"Four people\"", "\"caption\": \"${"x".repeat(61)}\""), "\"caption\" is 61 characters")
        // A picture that can't be drawn takes its lesson with it, as a step that can't work does.
        assertTrue(reveal("{\"kind\": \"spiral\"}").pack!!.lessons.isEmpty())
    }

    @Test
    fun `a scene is read as things and the moves made on them`() {
        val scene = assertIs<Scene>(Packs.read(text).pack!!.lessons.single().steps[3].picture?.visual)
        assertEquals("Every pair among four people", Packs.read(text).pack!!.lessons.single().steps[3].picture?.caption)
        assertEquals(11, scene.things.size)
        assertEquals(Thing.dot("a", Point(3.0, 4.2), Tint.BLUE), scene.things[0])
        assertEquals(Shape.LINE, scene.things[4].shape)
        assertEquals(Point(5.0, 4.2), scene.things[4].centre)
        assertEquals(Tint.YELLOW, scene.things[8].tint)
        assertEquals("4 people, 6 pairs", scene.things[10].text)
        assertEquals(12, scene.moves.size)
        // The four people come on together, then the lines between them a few at a time.
        assertEquals(listOf(4, 4, 2, 1, 1), scene.beats.map { it.moves.size })
        assertEquals("Four people.", scene.beats[0].say)
        assertEquals(Act.FLASH, scene.moves.last().act)
    }

    @Test
    fun `every shape and move of a scene can be written`() {
        val bars = "{\"kind\": \"bars\", \"labels\": [\"2 people\", \"3 people\", \"4 people\"], \"values\": [1, 3, 6], \"highlight\": 2, \"caption\": \"Pairs among them\"}"
        val reading = with(
            bars,
            """{"kind": "scene", "caption": "A square becomes a circle",
                "things": [
                  {"id": "sq", "shape": "box", "at": [3, 3], "w": 2, "h": 2, "color": "blue", "fill": true},
                  {"id": "ring", "shape": "circle", "at": [7, 3], "r": 1, "color": "teal"},
                  {"id": "tri", "shape": "polygon", "points": [[1, 1], [2, 1], [1, 2]], "color": "gray"},
                  {"id": "v", "shape": "arrow", "from": [4.2, 3], "to": [5.8, 3]},
                  {"id": "f", "shape": "curve", "plot": "x^2/6", "x": [0, 5], "color": "gold"},
                  {"id": "t", "shape": "text", "at": [5, 5.3], "text": "Same area?", "size": 1.2, "color": "red"}],
                "moves": [
                  {"do": "draw", "thing": "sq", "say": "A square."},
                  {"do": "fade", "thing": "tri", "with": true},
                  {"do": "move", "thing": "sq", "by": [0.5, 0]},
                  {"do": "move", "thing": "sq", "to": [3, 3], "with": true},
                  {"do": "grow", "thing": "sq", "by": 1.2},
                  {"do": "turn", "thing": "sq", "by": 45},
                  {"do": "color", "thing": "sq", "to": "purple"},
                  {"do": "draw", "thing": "v"},
                  {"do": "draw", "thing": "f", "with": true},
                  {"do": "morph", "thing": "sq", "into": "ring"},
                  {"do": "draw", "thing": "t"},
                  {"do": "flash", "thing": "ring"},
                  {"do": "hide", "thing": "tri"}]}""",
        )
        assertEquals(emptyList(), reading.problems)
        val scene = assertIs<Scene>(reading.pack!!.lessons.single().steps[0].reveal?.visual)
        assertEquals(listOf(Shape.BOX, Shape.CIRCLE, Shape.POLYGON, Shape.ARROW, Shape.CURVE, Shape.TEXT), scene.things.map { it.shape })
        assertTrue(scene.things[0].filled)
        assertEquals(Tint.GREY, scene.things[2].tint)
        assertEquals(1.2, scene.things[5].scale)
        assertEquals(Act.entries.toSet(), scene.moves.map { it.act }.toSet())
        assertEquals(Move(Act.MOVE, "sq", by = Point(0.5, 0.0)), scene.moves[2])
        assertEquals(Move(Act.MOVE, "sq", to = Point(3.0, 3.0), together = true), scene.moves[3])
        assertEquals(Move(Act.MORPH, "sq", into = "ring"), scene.moves[9])
    }

    @Test
    fun `a scene that can't play is refused with its lesson`() {
        val dots = "{\"id\": \"a\", \"shape\": \"dot\", \"at\": [3, 4.2], \"color\": \"blue\"}"
        val first = "{\"do\": \"draw\", \"thing\": \"a\", \"say\": \"Four people.\"}"
        val last = "{\"do\": \"flash\", \"thing\": \"n\"}"
        val scene = "2026-11-26-pairs, steps 4, visual"

        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"dot\", \"at\": [3, 6.2]}"), "$scene: \"a\" is partly off the stage after move 1")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"blob\", \"at\": [3, 4.2]}"), "$scene, things 1: \"shape\" is \"blob\"")
        assertProblem(with(dots, "{\"id\": \"b\", \"shape\": \"dot\", \"at\": [3, 4.2]}"), "the id is used twice")
        assertProblem(with(dots, "{\"id\": \"A1\", \"shape\": \"dot\", \"at\": [3, 4.2]}"), "a short lowercase name")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"dot\", \"at\": [3, 4.2], \"color\": \"pink\"}"), "a colour is white, grey, blue")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"circle\", \"at\": [3, 4.2], \"r\": 4}"), "\"r\" must be 0.1 to 3")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"polygon\", \"points\": [[1, 1], [2, 1], [2]]}"), "two numbers, across then up")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"curve\", \"plot\": \"1/(x-3)\", \"x\": [0, 6]}"), "no value somewhere")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"text\", \"at\": [9, 3], \"text\": \"Far too long for here\"}"), "\"a\" is partly off the stage")
        assertProblem(with(dots, "{\"id\": \"a\", \"shape\": \"dot\", \"at\": [3, 4.2], \"fill\": \"yes\"}"), "\"fill\" must be true or false")

        assertProblem(with(first, "{\"do\": \"move\", \"thing\": \"a\", \"to\": [1, 1]}"), "$scene: move 1: \"a\" isn't on the stage; draw it first")
        assertProblem(with(first, "{\"do\": \"draw\", \"thing\": \"z\"}"), "move 1: there is no thing \"z\"")
        assertProblem(with(first, "{\"do\": \"draw\", \"thing\": \"b\"}"), "move 2: \"b\" is already on the stage")
        assertProblem(with(first, "{\"do\": \"draw\", \"thing\": \"b\"}"), "\"a\" is never drawn")
        assertProblem(with(first, "{\"do\": \"wave\", \"thing\": \"a\"}"), "\"do\" is \"wave\"")
        assertProblem(with(last, "{\"do\": \"move\", \"thing\": \"n\", \"by\": [4, 0]}"), "\"n\" is partly off the stage after move 12")
        assertProblem(with(last, "{\"do\": \"move\", \"thing\": \"n\"}"), "a move needs \"to\"")
        assertProblem(with(last, "{\"do\": \"move\", \"thing\": \"n\", \"to\": [5, 5], \"by\": [0, 1]}"), "a move needs \"to\"")
        assertProblem(with(last, "{\"do\": \"grow\", \"thing\": \"n\", \"by\": 9}"), "how many times bigger")
        assertProblem(with(last, "{\"do\": \"turn\", \"thing\": \"n\", \"by\": 0}"), "degrees anticlockwise")
        assertProblem(with(last, "{\"do\": \"color\", \"thing\": \"n\"}"), "\"to\" is missing")
        assertProblem(with(last, "{\"do\": \"morph\", \"thing\": \"n\", \"into\": \"a\"}"), "a morph ends in a thing not yet drawn")
        assertProblem(with(last, "{\"do\": \"morph\", \"thing\": \"n\", \"into\": \"zz\"}"), "no thing \"zz\" to turn into")
        assertProblem(with(last, "{\"do\": \"flash\", \"thing\": \"n\", \"say\": \"${"x".repeat(91)}\"}"), "\"say\" is 91 characters")
        // It takes its lesson with it, as any picture that can't be drawn does.
        assertTrue(with(last, "{\"do\": \"hide\", \"thing\": \"zz\"}").pack!!.lessons.isEmpty())
    }

    @Test
    fun `a photograph is named by its Wikipedia article and says what it shows`() {
        val dots = "{\"kind\": \"dots\", \"total\": 3, \"lit\": 2}"
        fun image(rest: String) = with(dots, "{\"kind\": \"image\", $rest}")
        val reading = image("\"wiki\": \"Monty Hall problem\", \"alt\": \"Three doors, one of them open\"")
        assertEquals(emptyList(), reading.problems)
        assertEquals(Visual.Image("Monty Hall problem", "Three doors, one of them open"), reading.pack!!.reels[2].visual)
        assertProblem(image("\"wiki\": \"Monty Hall problem\""), "\"alt\" is missing")
        assertProblem(image("\"alt\": \"Three doors\""), "\"wiki\" is missing")
        // The app finds the picture. An address is something nobody has checked.
        assertProblem(image("\"wiki\": \"https://example.com/doors.jpg\", \"alt\": \"Three doors\""), "not an address")
        assertProblem(image("\"wiki\": \"Doors#History\", \"alt\": \"Three doors\""), "not an address")
        assertProblem(image("\"wiki\": \"${"x".repeat(81)}\", \"alt\": \"Three doors\""), "\"wiki\" is 81 characters")
    }

    @Test
    fun `a reel can name the picture that lies behind it, and a pack who wrote it`() {
        val plain = Packs.read(text).pack!!
        assertNull(plain.by)
        assertNull(plain.reels[0].backdrop)
        val reading = with("\"kind\": \"puzzle\",", "\"kind\": \"puzzle\", \"background\": \"Monty Hall problem\",")
        assertEquals(emptyList(), reading.problems)
        assertEquals("Monty Hall problem", reading.pack!!.reels[2].backdrop)
        assertProblem(with("\"kind\": \"puzzle\",", "\"kind\": \"puzzle\", \"background\": \"https://example.com/doors.jpg\","), "\"background\" is the title of an English Wikipedia article")
        assertEquals("gemini-3.8-flash", with("\"format\": 1,", "\"format\": 1, \"by\": \"gemini-3.8-flash\",").pack!!.by)
    }

    @Test
    fun `a pack says whether its facts were checked, and a reel what it was checked against and what wasn't confirmed`() {
        val plain = Packs.read(text).pack!!
        assertTrue(!plain.checked)
        assertNull(plain.reels[2].basis)
        assertNull(plain.reels[2].doubt)
        val reading = with("\"kind\": \"puzzle\",", "\"kind\": \"puzzle\", \"basis\": \"Monty Hall problem\", \"doubt\": \"That most people stay is not confirmed.\",")
        assertEquals(emptyList(), reading.problems)
        assertEquals("Monty Hall problem", reading.pack!!.reels[2].basis)
        assertEquals("That most people stay is not confirmed.", reading.pack!!.reels[2].doubt)
        assertProblem(with("\"kind\": \"puzzle\",", "\"kind\": \"puzzle\", \"basis\": \"https://example.com\","), "\"basis\" is the title of an English Wikipedia article")
        assertTrue(with("\"format\": 1,", "\"format\": 1, \"checked\": true,").pack!!.checked)
        assertEquals("Birthday problem", with("\"title\": \"Counting pairs\",", "\"title\": \"Counting pairs\", \"basis\": \"Birthday problem\",").pack!!.lessons.single().basis)
    }

    @Test
    fun `a lesson of a path says which path and which part of it`() {
        val title = "\"title\": \"Counting pairs\","
        assertNull(Packs.read(text).pack!!.lessons.single().path)
        val lesson = with(title, "$title \"path\": \"2026-11-20-chances\", \"part\": 3,").pack!!.lessons.single()
        assertEquals("2026-11-20-chances" to 3, lesson.path to lesson.part)
        assertProblem(with(title, "$title \"path\": \"2026-11-20-chances\","), "needs both \"path\" and \"part\"")
        assertProblem(with(title, "$title \"part\": 3,"), "needs both \"path\" and \"part\"")
        assertProblem(with(title, "$title \"path\": \"Chances!\", \"part\": 3,"), "\"path\" must be a path's id")
        assertProblem(with(title, "$title \"path\": \"2026-11-20-chances\", \"part\": 0,"), "\"part\" must be 1 to 10")
    }

    @Test
    fun `a photograph doesn't count as showing how an idea works`() {
        val ask = """{"kind": "order", "text": "Smallest first.", "items": ["1", "2", "3"], "why": "Counting."}"""
        val drawn = """{"kind": "order", "text": "Smallest first.", "items": ["1", "2", "3"], "why": "Counting.", "reveal": {"kind": "dots", "total": 3, "lit": 1}}"""
        val photo = """{"kind": "read", "text": "Look.", "visual": {"kind": "image", "wiki": "Abacus", "alt": "An abacus", "caption": "An abacus"}}"""
        fun reading(steps: String) = Packs.read(
            """{"format": 1, "day": "2026-11-26", "reels": [], "lessons": [{"id": "2026-11-26-words", "topic": "maths", "tags": ["x1"], "title": "Words", "summary": "All words.", "steps": [$steps]}]}""",
        )
        assertProblem(reading("$drawn, $ask, $photo"), "a lesson shows as well as tells")
        val kept = reading("$drawn, $drawn, $photo").pack!!.lessons.single()
        assertEquals(Picture(Visual.Image("Abacus", "An abacus"), "An abacus"), kept.steps[2].picture)
    }

    @Test
    fun `the scene the writer's brief shows as its example is one that plays`() {
        val brief = java.io.File("../content/GENERATE.md").readText()
        val example = brief.substringAfter("### Scenes").substringAfter("```json\n").substringBefore("\n```")
        val bars = "{\"kind\": \"bars\", \"labels\": [\"2 people\", \"3 people\", \"4 people\"], \"values\": [1, 3, 6], \"highlight\": 2, \"caption\": \"Pairs among them\"}"
        val reading = with(bars, example)
        assertEquals(emptyList(), reading.problems)
        val scene = assertIs<Scene>(reading.pack!!.lessons.single().steps[0].reveal?.visual)
        assertEquals(7, scene.things.size)
        assertTrue(scene.moves.any { it.act == Act.MOVE } && scene.moves.any { it.act == Act.GROW })
        // And the photograph it shows is written as the rules say.
        val photo = brief.substringAfter("A photograph: the picture at the head of that article, which the app looks up itself: `").substringBefore("`")
        assertEquals(Visual.Image("Sydney Opera House", "The Sydney Opera House from the harbour"), with("{\"kind\": \"dots\", \"total\": 3, \"lit\": 2}", photo).pack!!.reels[2].visual)
    }

    @Test
    fun `a scene has no place on a reel`() {
        val reading = with(
            "{\"kind\": \"dots\", \"total\": 3, \"lit\": 2}",
            "{\"kind\": \"scene\", \"things\": [{\"id\": \"a\", \"shape\": \"dot\", \"at\": [5, 3]}], \"moves\": [{\"do\": \"draw\", \"thing\": \"a\"}]}",
        )
        assertProblem(reading, "2026-11-26-doors: a scene plays in a lesson's step, not on a reel")
        assertEquals(2, reading.pack!!.reels.size)
    }

    @Test
    fun `a lesson has to show something`() {
        val ask = """{"kind": "order", "text": "Smallest first.", "items": ["1", "2", "3"], "why": "Counting."}"""
        val shown = """{"kind": "order", "text": "Smallest first.", "items": ["1", "2", "3"], "why": "Counting.", "reveal": {"kind": "dots", "total": 3, "lit": 1}}"""
        val seen = """{"kind": "read", "text": "Look.", "visual": {"kind": "number", "value": 3}}"""
        fun reading(steps: String) = Packs.read(
            """{"format": 1, "day": "2026-11-26", "reels": [], "lessons": [{"id": "2026-11-26-words", "topic": "maths", "tags": ["x1"], "title": "Words", "summary": "All words.", "steps": [$steps]}]}""",
        )
        assertProblem(reading("$ask, $ask, $seen"), "2026-11-26-words: a lesson shows as well as tells")
        assertTrue(reading("$ask, $ask, $seen").pack!!.lessons.isEmpty())
        assertEquals(1, reading("$shown, $ask, $seen").pack!!.lessons.size)
    }

    @Test
    fun `a lesson with a step that can't work is left out, and so is the reel that leads to it`() {
        val reading = with("\"answer\": 23, \"tolerance\": 3", "\"answer\": 230, \"tolerance\": 3")
        assertProblem(reading, "2026-11-26-pairs, steps 4: \"answer\" is outside the range")
        assertTrue(reading.pack!!.lessons.isEmpty())
        assertEquals(listOf("2026-11-26-chip", "2026-11-26-doors"), reading.pack!!.reels.map { it.id })
    }

    @Test
    fun `what a step needs is checked`() {
        assertProblem(with("\"options\": [\"6\", \"4\", \"8\"]", "\"options\": [\"6\", \"4\", \"6\"]"), "two options are the same")
        assertProblem(with("\"options\": [\"6\", \"4\", \"8\"]", "\"options\": [\"6\"]"), "\"options\" must be a list of 2 to 4")
        assertProblem(with("\"options\": [\"6\", \"4\", \"8\"]", "\"options\": [\"6\", \"4\"]"), "one line for each wrong option, in the options' order: 1, not 2")
        assertProblem(with("\"mistakes\": [\"That counts the people, not the pairs.\", \"That counts every person twice.\"], ", ""), "\"mistakes\" must be a list of 1 to 3")
        assertProblem(with("\"range\": [2, 100], \"step\": 1", "\"range\": [100, 2], \"step\": 1"), "the lower one first")
        assertProblem(with("\"range\": [2, 100], \"step\": 1, \"answer\": 23, \"tolerance\": 3", "\"range\": [2, 100], \"step\": 10, \"answer\": 27, \"tolerance\": 1"), "no stop of the slider")
        assertProblem(with("\"target\": {\"x\": 10, \"y\": 45}", "\"target\": {\"x\": 10, \"y\": 9}"), "already passes through the target")
        assertProblem(with("\"target\": {\"x\": 10, \"y\": 45}", "\"target\": {\"x\": 10, \"y\": 80}"), "outside the picture")
        assertProblem(with("\"param\": {\"range\": [0, 2]", "\"param\": {\"range\": [0, 0.5]"), "no stop of the slider takes the curve")
        assertProblem(with("\"plot\": \"a*x*(x-1)/2\"", "\"plot\": \"a*y\""), "\"y\" isn't something a formula knows")
    }

    @Test
    fun `the index names the packs on offer`() {
        assertEquals(listOf("2026-11-26", "2026-11-27"), Packs.index("""{"format": 1, "packs": ["2026-11-26", "2026-11-27"]}"""))
        assertEquals(emptyList(), Packs.index("""{"format": 1, "packs": []}"""))
        assertNull(Packs.index("""{"format": 2, "packs": ["2026-11-26"]}"""))
        assertNull(Packs.index("""{"format": 1}"""))
        assertNull(Packs.index("<html>Not found</html>"))
    }

    @Test
    fun `a lesson has to open with a guess`() {
        val read = """{"kind": "read", "text": "Just read.", "visual": {"kind": "number", "value": 3}}"""
        val ask = """{"kind": "order", "text": "Smallest first.", "items": ["1", "2", "3"], "why": "Counting."}"""
        fun reading(steps: String) = Packs.read(
            """{"format": 1, "day": "2026-11-26", "reels": [], "lessons": [{"id": "2026-11-26-told", "topic": "maths", "tags": ["x1"], "title": "Told", "summary": "Telling first.", "steps": [$steps]}]}""",
        )
        assertProblem(reading("$read, $ask, $read"), "2026-11-26-told: a lesson opens with a guess")
        assertTrue(reading("$read, $ask, $read").pack!!.lessons.isEmpty())
        assertEquals(1, reading("$ask, $read, $read").pack!!.lessons.size)
    }

    @Test
    fun `a lesson has to ask for something`() {
        val read = """{"kind": "read", "text": "Just read."}"""
        val lesson = """{"id": "2026-11-26-dull", "topic": "maths", "tags": ["x1"], "title": "Dull", "summary": "Nothing to do.", "steps": [$read, $read, $read]}"""
        val reading = Packs.read("""{"format": 1, "day": "2026-11-26", "reels": [], "lessons": [$lesson]}""")
        assertProblem(reading, "2026-11-26-dull: a lesson needs a step that asks for something")
        assertTrue(reading.pack!!.lessons.isEmpty())
    }
}
