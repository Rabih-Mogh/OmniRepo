package app.spark.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** What a thing on a scene's stage is. */
enum class Shape { DOT, CIRCLE, BOX, LINE, ARROW, POLYGON, CURVE, TEXT }

/** The colours a scene is drawn in, on its dark stage. */
enum class Tint { WHITE, GREY, BLUE, TEAL, GREEN, YELLOW, GOLD, RED, PURPLE }

/** What a move does to a thing. */
enum class Act { DRAW, FADE, MOVE, GROW, TURN, COLOR, FLASH, MORPH, HIDE }

/**
 * One thing on the stage. A dot and a piece of text are only a place, [centre]; every
 * other shape is also a line, its [outline], always [Scene.GRAIN] points long so that any
 * shape can be turned into any other, point for point.
 */
data class Thing(
    val id: String,
    val shape: Shape,
    val centre: Point,
    val outline: List<Point> = emptyList(),
    val text: String = "",
    val scale: Double = 1.0,
    val tint: Tint = Tint.WHITE,
    val filled: Boolean = false,
) {
    /** Whether its line ends where it began. */
    val closed: Boolean get() = shape == Shape.CIRCLE || shape == Shape.BOX || shape == Shape.POLYGON

    companion object {
        fun dot(id: String, at: Point, tint: Tint = Tint.WHITE) = Thing(id, Shape.DOT, at, tint = tint)

        fun text(id: String, at: Point, text: String, scale: Double = 1.0, tint: Tint = Tint.WHITE) = Thing(id, Shape.TEXT, at, text = text, scale = scale, tint = tint)

        fun circle(id: String, at: Point, r: Double, tint: Tint = Tint.WHITE, filled: Boolean = false) = Thing(
            id, Shape.CIRCLE, at,
            (0 until Scene.GRAIN).map { Point(at.x + r * cos(2 * PI * it / Scene.GRAIN), at.y + r * sin(2 * PI * it / Scene.GRAIN)) },
            tint = tint, filled = filled,
        )

        fun box(id: String, at: Point, wide: Double, tall: Double, tint: Tint = Tint.WHITE, filled: Boolean = false): Thing {
            val (w, h) = wide / 2 to tall / 2
            val corners = listOf(Point(at.x - w, at.y - h), Point(at.x + w, at.y - h), Point(at.x + w, at.y + h), Point(at.x - w, at.y + h))
            return Thing(id, Shape.BOX, at, around(corners), tint = tint, filled = filled)
        }

        fun polygon(id: String, corners: List<Point>, tint: Tint = Tint.WHITE, filled: Boolean = false) =
            Thing(id, Shape.POLYGON, Point(corners.sumOf { it.x } / corners.size, corners.sumOf { it.y } / corners.size), around(corners), tint = tint, filled = filled)

        fun line(id: String, from: Point, to: Point, tint: Tint = Tint.WHITE, arrow: Boolean = false) = Thing(
            id, if (arrow) Shape.ARROW else Shape.LINE, Point((from.x + to.x) / 2, (from.y + to.y) / 2),
            along { Point(from.x + (to.x - from.x) * it, from.y + (to.y - from.y) * it) },
            tint = tint,
        )

        /** The curve y = [plot] of x, from x = [from] to x = [to], in the stage's own units. */
        fun curve(id: String, plot: Expr, from: Double, to: Double, tint: Tint = Tint.WHITE): Thing {
            val points = along { (from + (to - from) * it).let { x -> Point(x, plot.at(x)) } }
            return Thing(id, Shape.CURVE, Point(points.sumOf { it.x } / points.size, points.sumOf { it.y } / points.size), points, tint = tint)
        }

        private fun along(at: (Double) -> Point): List<Point> = (0 until Scene.GRAIN).map { at(it / (Scene.GRAIN - 1.0)) }

        /**
         * The line round [corners] as [Scene.GRAIN] points, every corner among them, the
         * rest shared out along the sides by their length. It always runs anticlockwise,
         * so that two shapes turned into each other don't twist.
         */
        private fun around(corners: List<Point>): List<Point> {
            val area = corners.indices.sumOf { i -> corners[i].let { a -> corners[(i + 1) % corners.size].let { b -> a.x * b.y - b.x * a.y } } }
            val turn = if (area < 0) corners.reversed() else corners
            val sides = turn.indices.map { i -> turn[i] to turn[(i + 1) % turn.size] }
            val lengths = sides.map { (a, b) -> hypot(b.x - a.x, b.y - a.y) }
            val whole = lengths.sum().takeIf { it > 0 } ?: 1.0
            val share = lengths.map { maxOf(1, (Scene.GRAIN * it / whole).roundToInt()) }.toMutableList()
            while (share.sum() > Scene.GRAIN) share.indices.maxBy { share[it] }.let { share[it]-- }
            while (share.sum() < Scene.GRAIN) share.indices.maxBy { lengths[it] / share[it] }.let { share[it]++ }
            return sides.flatMapIndexed { i, (a, b) -> (0 until share[i]).map { Point(a.x + (b.x - a.x) * it / share[i], a.y + (b.y - a.y) * it / share[i]) } }
        }
    }
}

/**
 * One thing done to one thing. A MOVE takes its centre [to] a place or shifts it [by] so
 * much; [amount] is how many times a GROW grows it and how many degrees a TURN turns it,
 * anticlockwise; a COLOR gives it [tint]; a MORPH turns it [into] another thing. A move
 * made [together] plays with the one before it. [say] is the line shown under the stage
 * from this move on.
 */
data class Move(
    val act: Act,
    val thing: String,
    val to: Point? = null,
    val by: Point? = null,
    val amount: Double = 1.0,
    val tint: Tint? = null,
    val into: String? = null,
    val together: Boolean = false,
    val say: String? = null,
)

/**
 * How a thing looks at one moment: where it is, how much of it is on the stage ([shown],
 * 0 to 1, its opacity) and how much of its line is [drawn], its colour on the way from
 * [tint] [toward] another by [blend], and how far through a [flash] it is.
 */
data class Look(
    val thing: Thing,
    val centre: Point,
    val outline: List<Point>,
    val scale: Double,
    val tint: Tint,
    val shown: Double = 0.0,
    val drawn: Double = 0.0,
    val toward: Tint = tint,
    val blend: Double = 0.0,
    val flash: Double = 0.0,
) {
    /** The corners of the box it takes up on the stage: the lowest and leftmost, then the highest and rightmost. */
    fun reach(): Pair<Point, Point> = when (thing.shape) {
        Shape.DOT -> Point(centre.x - Scene.DOT * scale, centre.y - Scene.DOT * scale) to Point(centre.x + Scene.DOT * scale, centre.y + Scene.DOT * scale)
        Shape.TEXT -> {
            val wide = thing.text.length * Scene.LETTER * scale / 2
            val tall = Scene.LETTERS_TALL * scale / 2
            Point(centre.x - wide, centre.y - tall) to Point(centre.x + wide, centre.y + tall)
        }
        else -> Point(outline.minOf { it.x }, outline.minOf { it.y }) to Point(outline.maxOf { it.x }, outline.maxOf { it.y })
    }

    internal fun shifted(dx: Double, dy: Double) = copy(centre = Point(centre.x + dx, centre.y + dy), outline = outline.map { Point(it.x + dx, it.y + dy) })

    internal fun grown(times: Double) =
        copy(scale = scale * times, outline = outline.map { Point(centre.x + (it.x - centre.x) * times, centre.y + (it.y - centre.y) * times) })

    internal fun turned(degrees: Double): Look {
        val (c, s) = cos(degrees * PI / 180) to sin(degrees * PI / 180)
        return copy(outline = outline.map { Point(centre.x + (it.x - centre.x) * c - (it.y - centre.y) * s, centre.y + (it.x - centre.x) * s + (it.y - centre.y) * c) })
    }
}

/**
 * A short film the app plays: [things] on a stage [WIDE] by [TALL], x to the right and y
 * upwards from the bottom left corner, and the [moves] made on them one after another. It
 * is the picture a lesson uses when the idea is in how something changes.
 */
data class Scene(val things: List<Thing>, val moves: List<Move>) : Visual {

    /** Moves that play together, [starts] milliseconds into the film and [lasts] until the next. */
    class Beat(val moves: List<Move>, val starts: Int, val lasts: Int, val say: String?)

    /** One moment of the film: every thing's look, which beat is playing (-1 before the first) and the line under the stage. */
    class Frame(val looks: List<Look>, val beat: Int, val say: String?)

    val beats: List<Beat> by lazy {
        val groups = ArrayList<MutableList<Move>>()
        for (move in moves) if (move.together && groups.isNotEmpty()) groups.last() += move else groups += mutableListOf(move)
        var at = LEAD_MS
        groups.map { group ->
            val say = group.firstNotNullOfOrNull { it.say }
            // A line under the stage is given the time it takes to read.
            val lasts = maxOf(MOVE_MS + REST_MS, READ_MS + LETTER_MS * (say?.length ?: 0))
            Beat(group, at, lasts, say).also { at += lasts }
        }
    }

    /** How long the film runs, in milliseconds. */
    val length: Int get() = beats.lastOrNull()?.let { it.starts + it.lasts } ?: 0

    /** The film [ms] milliseconds in. */
    fun frame(ms: Int): Frame {
        val looks = LinkedHashMap<String, Look>()
        for (thing in things) looks[thing.id] = fresh(thing)
        var playing = -1
        var say: String? = null
        for ((i, beat) in beats.withIndex()) {
            if (ms < beat.starts) break
            playing = i
            val along = smooth(((ms - beat.starts) / MOVE_MS.toDouble()).coerceIn(0.0, 1.0))
            for (move in beat.moves) make(looks, move, along)
            beat.say?.let { say = it }
        }
        return Frame(looks.values.toList(), playing, say)
    }

    /**
     * Everything that would keep the film from playing as written: a thing moved before
     * it is drawn, drawn twice, never drawn, or carried off the stage.
     */
    fun faults(): List<String> {
        val out = ArrayList<String>()
        val known = things.map { it.id }.toSet()
        val showing = HashSet<String>()
        val seen = HashSet<String>()
        moves.forEachIndexed { i, move ->
            val where = "move ${i + 1}"
            val id = move.thing
            val into = move.into
            when {
                id !in known -> out += "$where: there is no thing \"$id\""
                move.act == Act.DRAW || move.act == Act.FADE -> if (!showing.add(id)) out += "$where: \"$id\" is already on the stage"
                id !in showing -> out += "$where: \"$id\" isn't on the stage; draw it first"
                move.act == Act.HIDE -> showing -= id
                move.act != Act.MORPH -> Unit
                into == null || into !in known -> out += "$where: there is no thing \"$into\" to turn into"
                into in showing -> out += "$where: \"$into\" is already on the stage; a morph ends in a thing not yet drawn"
                else -> {
                    showing -= id
                    showing += into
                }
            }
            seen += showing
        }
        for (thing in things) if (thing.id !in seen) out += "\"${thing.id}\" is never drawn"
        if (out.isEmpty() && showing.isEmpty()) out += "the scene ends on an empty stage"
        if (out.isNotEmpty()) return out
        // Where every move leaves the things that can be seen.
        val gone = HashSet<String>()
        var move = 1
        for (beat in beats) {
            for (look in frame(beat.starts + MOVE_MS).looks) {
                val (low, high) = look.reach()
                val off = low.x < -EDGE || low.y < -EDGE || high.x > WIDE + EDGE || high.y > TALL + EDGE
                if (look.shown > 0 && off && gone.add(look.thing.id)) {
                    out += "\"${look.thing.id}\" is partly off the stage after move $move: everything must stay within 0 to ${WIDE.toInt()} across and 0 to ${TALL.toInt()} up"
                }
            }
            move += beat.moves.size
        }
        return out
    }

    private fun fresh(thing: Thing) = Look(thing, thing.centre, thing.outline, thing.scale, thing.tint)

    private fun make(looks: MutableMap<String, Look>, move: Move, along: Double) {
        val look = looks[move.thing] ?: return
        looks[move.thing] = when (move.act) {
            Act.DRAW -> look.copy(shown = 1.0, drawn = along)
            Act.FADE -> look.copy(shown = along, drawn = 1.0)
            Act.HIDE -> look.copy(shown = look.shown * (1 - along))
            Act.MOVE -> {
                val dx = move.by?.x ?: ((move.to?.x ?: look.centre.x) - look.centre.x)
                val dy = move.by?.y ?: ((move.to?.y ?: look.centre.y) - look.centre.y)
                look.shifted(dx * along, dy * along)
            }
            Act.GROW -> look.grown(1 + (move.amount - 1) * along)
            Act.TURN -> look.turned(move.amount * along)
            Act.COLOR -> {
                val tint = move.tint ?: look.tint
                if (along >= 1) look.copy(tint = tint, toward = tint, blend = 0.0) else look.copy(toward = tint, blend = along)
            }
            Act.FLASH -> look.copy(flash = sin(PI * along).coerceAtLeast(0.0))
            Act.MORPH -> {
                val into = looks[move.into] ?: return
                when {
                    along >= 1 -> {
                        looks[into.thing.id] = into.copy(shown = 1.0, drawn = 1.0)
                        fresh(look.thing)
                    }
                    // Two lines: one is bent into the other, point for point.
                    look.outline.isNotEmpty() && into.outline.isNotEmpty() -> {
                        val goal = matched(look, into)
                        look.copy(
                            centre = between(look.centre, into.centre, along),
                            outline = look.outline.indices.map { between(look.outline[it], goal[it], along) },
                            toward = into.tint,
                            blend = along,
                        )
                    }
                    // A dot or a word has no line to bend: it travels over and gives way.
                    else -> {
                        looks[into.thing.id] = into.copy(shown = along, drawn = 1.0)
                        look.shifted((into.centre.x - look.centre.x) * along, (into.centre.y - look.centre.y) * along).copy(shown = look.shown * (1 - along))
                    }
                }
            }
        }
    }

    /**
     * The points of [into]'s line in the order that sits closest to [from]'s, each shape
     * taken about its own centre: a closed line may start at any of its points, an open
     * one at either end.
     */
    private fun matched(from: Look, into: Look): List<Point> {
        val goal = into.outline
        val size = goal.size
        val loops = from.thing.closed && into.thing.closed
        // An order is a start and a direction: the point that sits at place i in it.
        fun at(order: Int, i: Int) = if (loops) goal[(i + order) % size] else if (order == 0) goal[i] else goal[size - 1 - i]
        val best = (0 until if (loops) size else 2).minBy { order ->
            (0 until size).sumOf { i ->
                val dx = (from.outline[i].x - from.centre.x) - (at(order, i).x - into.centre.x)
                val dy = (from.outline[i].y - from.centre.y) - (at(order, i).y - into.centre.y)
                dx * dx + dy * dy
            }
        }
        return List(size) { at(best, it) }
    }

    private fun between(a: Point, b: Point, along: Double) = Point(a.x + (b.x - a.x) * along, a.y + (b.y - a.y) * along)

    companion object {
        /** The stage's size, in its own units. */
        const val WIDE = 10.0
        const val TALL = 6.0

        /** How many points every line is made of. */
        const val GRAIN = 60

        /** A dot's radius, the width a letter is counted as, and the height of a line of them, at scale 1. */
        const val DOT = 0.12
        const val LETTER = 0.23
        const val LETTERS_TALL = 0.5

        /** How far over the stage's edge a thing may reach before it counts as off it. */
        const val EDGE = 0.05

        /** A beat: the move itself, then a rest before the next. */
        const val MOVE_MS = 850
        const val REST_MS = 350
        const val LEAD_MS = 300

        // The time a line under the stage is given: this much, and this much more for each letter.
        private const val READ_MS = 600
        private const val LETTER_MS = 45

        /** Slow away, fast through the middle, slow to a stop. */
        fun smooth(t: Double): Double = t * t * t * (t * (6 * t - 15) + 10)
    }
}
