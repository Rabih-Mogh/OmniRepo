package app.spark.core

import java.time.LocalDate

/** What a reel is: an idea worth knowing, something that just happened, or a question whose answer waits for a tap. */
enum class Kind { IDEA, NEWS, PUZZLE }

/** Where a piece of news comes from. */
data class Source(val title: String, val url: String)

/** The moving picture on a reel or a lesson's page. The app draws each kind itself from these numbers. */
sealed interface Visual {
    /** A number that counts up from zero. */
    data class Number(val value: Double, val decimals: Int, val prefix: String, val suffix: String) : Visual

    /** Bars that grow, one of them picked out. */
    data class Bars(val labels: List<String>, val values: List<Double>, val highlight: Int?) : Visual

    /** [total] dots, [lit] of them lit: "2 in 23". */
    data class Dots(val total: Int, val lit: Int) : Visual

    /**
     * A curve drawn from left to right. [versus] is a second curve to set it against, the
     * two called by [names]; [mark] picks out one point of the first.
     */
    data class Curve(
        val plot: Expr,
        val from: Double,
        val to: Double,
        val versus: Expr? = null,
        val names: List<String> = emptyList(),
        val mark: Mark? = null,
    ) : Visual

    /** Steps that appear one after another, each leading to the next. */
    data class Chain(val items: List<String>) : Visual

    /** Things placed along a line that runs from [from] to [to]: a scale, or a stretch of time. */
    data class Line(val from: Double, val to: Double, val points: List<Mark>, val highlight: Int?) : Visual

    /** A whole split into parts, one of them picked out. */
    data class Share(val labels: List<String>, val values: List<Double>, val highlight: Int) : Visual {
        /** The part at [index] as a percent of the whole, in words: "9%", or "<1%" for a sliver. */
        fun percent(index: Int): String {
            val share = values[index] / values.sum() * 100
            return if (share > 0 && share < 0.5) "<1%" else "${Math.round(share)}%"
        }
    }

    /** [rows] by [columns] squares, the first [lit] of them lit. */
    data class Grid(val rows: Int, val columns: Int, val lit: Int) : Visual

    /**
     * A photograph, the one thing here the app can't draw: the picture at the head of the
     * English Wikipedia article called [article]. [alt] says what it shows.
     */
    data class Image(val article: String, val alt: String) : Visual

    // And [Scene], a short film of shapes that move, in a file of its own.
}

/** A place picked out on a [Visual.Curve] or a [Visual.Line], and what is written beside it. */
data class Mark(val at: Double, val label: String)

/** A picture on a lesson's page, with the line under it that says what it shows. */
data class Picture(val visual: Visual, val caption: String?)

/**
 * One screen of the feed. [day] is the day its pack was made, counted from 1970. [backdrop]
 * is the English Wikipedia article whose picture lies behind the reel, when it has one.
 * [basis] is the article that covers what the reel says, the one its facts were checked
 * against; [doubt] is what a check of its facts could not confirm.
 */
data class Reel(
    val id: String,
    val day: Long,
    val topic: String,
    val tags: List<String>,
    val kind: Kind,
    val hook: String,
    val beats: List<String>,
    val takeaway: String,
    val visual: Visual?,
    val source: Source?,
    val lesson: String?,
    val backdrop: String? = null,
    val basis: String? = null,
    val doubt: String? = null,
)

/**
 * A lesson. [basis] is the English Wikipedia article that covers what it teaches. A lesson
 * that is one of a series has the series' id as its [path] and its place in it as its
 * [part], counted from 1.
 */
data class Lesson(
    val id: String,
    val day: Long,
    val topic: String,
    val tags: List<String>,
    val title: String,
    val summary: String,
    val steps: List<Step>,
    val basis: String? = null,
    val path: String? = null,
    val part: Int? = null,
)

/**
 * One page of a lesson. Every kind but [Read] asks for something and is marked. [picture]
 * is shown with the step, and [reveal] with the explanation once it is answered. [hint] is
 * a nudge for someone stuck or just wrong: it points the way without giving the answer.
 */
sealed interface Step {
    val text: String
    val picture: Picture? get() = null
    val reveal: Picture? get() = null
    val hint: String? get() = null

    data class Read(override val text: String, val title: String?, override val picture: Picture?) : Step

    /**
     * One of [wrong] and [right], shown in a shuffled order. [mistakes] says what is wrong
     * with each of [wrong], in the same order.
     */
    data class Choice(
        override val text: String,
        val right: String,
        val wrong: List<String>,
        val mistakes: List<String>,
        val why: String,
        override val picture: Picture? = null,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step {
        /** What is wrong with [option], or null when it is the right one. */
        fun mistake(option: String): String? = mistakes.getOrNull(wrong.indexOf(option))
    }

    /** [items] in their right order; they are shown shuffled. */
    data class Order(
        override val text: String,
        val items: List<String>,
        val why: String,
        override val picture: Picture? = null,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step

    /** A guess on a slider, right when it lands within [tolerance] of [answer]. */
    data class Estimate(
        override val text: String,
        val min: Double,
        val max: Double,
        val step: Double,
        val answer: Double,
        val tolerance: Double,
        val unit: String,
        val why: String,
        override val picture: Picture? = null,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step

    /**
     * A number typed in, to fill the gap in a line of working: [before] it, the gap, then
     * [after] it. Right when it is within [tolerance] of [answer].
     */
    data class Fill(
        override val text: String,
        val before: String,
        val after: String,
        val answer: Double,
        val tolerance: Double,
        val why: String,
        override val picture: Picture? = null,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step {
        fun right(typed: Double): Boolean = kotlin.math.abs(typed - answer) <= tolerance + 1e-9
    }

    /** Things to pair off: each of [left] goes with the one of [right] in the same place. The right-hand ones are shown shuffled. */
    data class Match(
        override val text: String,
        val left: List<String>,
        val right: List<String>,
        val why: String,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step

    /**
     * A board of [things], one of which, [piece], is dragged to where it belongs: right
     * when its centre is let go [within] that far of [to].
     */
    data class Place(
        override val text: String,
        val things: List<Thing>,
        val piece: String,
        val to: Point,
        val within: Double,
        val why: String,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step {
        fun right(at: Point): Boolean = kotlin.math.hypot(at.x - to.x, at.y - to.y) <= within + 1e-9
    }

    /**
     * An experiment: a quantity called [name] is set on a slider and the experiment run,
     * which shows what [value] comes to, under its [label]. Done when a run lands within
     * [tolerance] of [goal]. Nothing is shown until it is run: the learner predicts, then sees.
     */
    data class Run(
        override val text: String,
        val param: Param,
        val name: String,
        val unit: String,
        val value: Expr,
        val label: String,
        val measure: String,
        val goal: Double,
        val tolerance: Double,
        val why: String,
        override val reveal: Picture? = null,
        override val hint: String? = null,
    ) : Step {
        /** What the experiment reads with the slider at [a]. */
        fun reads(a: Double): Double = value.at(0.0, a)

        fun hits(a: Double): Boolean = kotlin.math.abs(reads(a) - goal) <= tolerance + 1e-9
    }

    /**
     * A curve bent by dragging the parameter `a`. With a [target] it is right once the curve
     * passes through that point; without one there is nothing to get wrong.
     */
    data class Explore(
        override val text: String,
        val plot: Expr,
        val xFrom: Double,
        val xTo: Double,
        val yFrom: Double,
        val yTo: Double,
        val param: Param,
        val target: Point?,
        val shows: List<Show>,
        val why: String,
        override val hint: String? = null,
    ) : Step {
        /** Whether the curve passes through the target with the parameter at [a]: within a 25th of the picture's height. */
        fun hits(a: Double): Boolean =
            target != null && kotlin.math.abs(plot.at(target.x, a) - target.y) <= (yTo - yFrom) / 25
    }
}

/** The slider under an [Step.Explore]: the values `a` can take. */
data class Param(val min: Double, val max: Double, val step: Double, val start: Double) {
    /** Every value the slider can rest on. */
    fun values(): List<Double> = (0..((max - min) / step + 1e-9).toInt()).map { min + it * step }
}

data class Point(val x: Double, val y: Double)

/** A number shown beside an [Step.Explore], worked out from `a` as it is dragged. */
data class Show(val label: String, val value: Expr)

/** A day's reels and lessons. [by] names whoever wrote them, when the pack says, and [checked] says its facts were gone over a second time. */
data class Pack(val day: Long, val reels: List<Reel>, val lessons: List<Lesson>, val by: String? = null, val checked: Boolean = false)

/**
 * Reads a pack: the JSON file of reels and lessons made on one day. `apps/spark/content/GENERATE.md`
 * describes the file for whoever writes one. The limits here are what keeps a reel
 * readable on a phone's screen.
 */
object Packs {
    const val FORMAT = 1

    /** The most text a reel can carry, with a visual, and still fit a small phone's screen without scrolling. */
    const val SCREENFUL = 520

    /** The fewest steps of a lesson that carry a picture. */
    const val SHOWN = 2

    /** The most steps of a lesson that only give something to read: a lesson teaches by having things done. */
    const val READS = 2

    /** What a pack's text holds, and everything wrong with it. A reel or lesson with something wrong is left out of [pack]. */
    data class Reading(val pack: Pack?, val problems: List<String>)

    private val ID = Regex("[a-z0-9-]{3,80}")
    private val TOPIC = Regex("[a-z]{2,20}")
    private val TAG = Regex("[a-z0-9][a-z0-9 -]{1,29}")
    private val PATH = Regex("[a-z0-9-]{3,40}")

    fun read(text: String): Reading {
        val problems = ArrayList<String>()
        val root = try {
            Json.read(text) as? Map<*, *>
        } catch (e: Json.Malformed) {
            return Reading(null, listOf("not JSON: ${e.message}"))
        } ?: return Reading(null, listOf("the pack isn't a JSON object"))

        val top = Fields(root, "pack", problems)
        val format = top.whole("format")
        if (format != FORMAT) return Reading(null, problems + "pack: format $format isn't one this version reads (it reads $FORMAT)")
        val day = try {
            LocalDate.parse(top.text("day", 10))
        } catch (_: Exception) {
            return Reading(null, problems + "pack: \"day\" must be a date like 2026-11-26")
        }

        val ids = HashSet<String>()
        val lessons = top.children("lessons", 0..20).mapNotNull { lesson(it, day, ids) }
        val known = lessons.map { it.id }.toSet()
        val reels = top.children("reels", 0..60).mapNotNull { reel(it, day, ids, known) }
        // A lesson is kept even so: the app lists every lesson. But the feed has no way into this one.
        for (lesson in lessons) if (reels.none { it.lesson == lesson.id }) problems += "${lesson.id}: no reel leads to this lesson"
        return Reading(Pack(day.toEpochDay(), reels, lessons, top.textOrNull("by", 60), top.flag("checked")), problems)
    }

    /** The names of the packs on offer, from the text of the branch's `index.json`. Null when the text isn't one. */
    fun index(text: String): List<String>? {
        val root = try {
            Json.read(text) as? Map<*, *>
        } catch (_: Json.Malformed) {
            null
        }
        if (root == null || root["format"] != FORMAT.toDouble()) return null
        return (root["packs"] as? List<*>)?.filterIsInstance<String>()?.take(100)
    }

    private fun reel(f: Fields, day: LocalDate, ids: MutableSet<String>, lessons: Set<String>): Reel? {
        val id = id(f, day, ids)
        val kind = when (val name = f.text("kind", 10)) {
            "idea" -> Kind.IDEA
            "news" -> Kind.NEWS
            "puzzle" -> Kind.PUZZLE
            else -> {
                if (name.isNotEmpty()) f.wrong("\"kind\" is \"$name\"; it must be idea, news or puzzle")
                Kind.IDEA
            }
        }
        val source = f.child("source")?.let { s ->
            val url = s.text("url", 300)
            if (!url.startsWith("https://") || url.any { it.isWhitespace() }) s.wrong("\"url\" must be an https:// address")
            Source(s.text("title", 60), url)
        }
        if (kind == Kind.NEWS && source == null) f.wrong("news needs a \"source\"")
        val lesson = f.textOrNull("lesson", 80)
        if (lesson != null && lesson !in lessons) f.wrong("its lesson \"$lesson\" isn't in this pack")
        val hook = f.text("hook", 90)
        val beats = f.texts("beats", 1..4, 150)
        val takeaway = f.text("takeaway", 170)
        val length = hook.length + beats.sumOf { it.length } + takeaway.length
        if (length > SCREENFUL) f.wrong("its hook, beats and takeaway come to $length characters; a reel is one screen, which holds $SCREENFUL")
        val visual = f.child("visual")?.let(::visual)
        // A reel is read in a few seconds and has its own words to bring up; a film needs a page that waits for it.
        if (visual is Scene) f.wrong("a scene plays in a lesson's step, not on a reel")
        val reel = Reel(
            id = id,
            day = day.toEpochDay(),
            topic = topic(f),
            tags = tags(f),
            kind = kind,
            hook = hook,
            beats = beats,
            takeaway = takeaway,
            visual = visual,
            source = source,
            lesson = lesson,
            backdrop = if (f.has("background")) article(f, "background") else null,
            basis = if (f.has("basis")) article(f, "basis") else null,
            doubt = f.textOrNull("doubt", 300),
        )
        return reel.takeIf { f.ok }
    }

    private fun lesson(f: Fields, day: LocalDate, ids: MutableSet<String>): Lesson? {
        val id = id(f, day, ids)
        val steps = f.children("steps", 3..10).map(::step)
        if (steps.isNotEmpty() && steps.all { it is Step.Read }) f.wrong("a lesson needs a step that asks for something")
        // A guess comes first: an explanation lands better on someone who has already said what they think.
        if (steps.firstOrNull().let { it != null && it !is Step.Choice && it !is Step.Estimate && it !is Step.Order }) {
            f.wrong("a lesson opens with a guess: its first step must be a choice, an estimate or an order")
        }
        // Something to look at: a lesson that is all words is a lesson half taught.
        if (steps.count { it is Step.Read } > READS) f.wrong("a lesson teaches by doing: at most $READS of its steps may be \"read\"")
        // A photograph shows what a thing looks like, not how an idea works, so it doesn't count here.
        if (steps.count { explains(it.picture) || explains(it.reveal) || it is Step.Explore || it is Step.Place || it is Step.Run } < SHOWN) {
            f.wrong("a lesson shows as well as tells: at least $SHOWN of its steps need a \"visual\", a \"reveal\" or to be an explore, a place or a run")
        }
        // A lesson of a series says which series and which part of it: both, or neither.
        val path = f.textOrNull("path", 40)
        val part = f.wholeOrNull("part")
        if ((path == null) != (part == null)) f.wrong("a lesson of a path needs both \"path\" and \"part\"")
        if (path != null && !PATH.matches(path)) f.wrong("\"path\" must be a path's id: lowercase letters, digits and hyphens")
        if (part != null && part !in 1..Course.MOST) f.wrong("\"part\" must be 1 to ${Course.MOST}")
        val lesson = Lesson(
            id = id,
            day = day.toEpochDay(),
            topic = topic(f),
            tags = tags(f),
            title = f.text("title", 60),
            summary = f.text("summary", 140),
            steps = steps,
            basis = if (f.has("basis")) article(f, "basis") else null,
            path = path,
            part = part,
        )
        return lesson.takeIf { f.ok }
    }

    private fun explains(picture: Picture?) = picture != null && picture.visual !is Visual.Image

    // An id starts with its pack's day, so no two packs can ever use the same one.
    private fun id(f: Fields, day: LocalDate, ids: MutableSet<String>): String {
        val id = f.text("id", 80)
        f.rename(id)
        if (id.isNotEmpty() && (!ID.matches(id) || !id.startsWith("$day-"))) f.wrong("\"id\" must start with \"$day-\" and use only a–z, 0–9 and hyphens")
        if (!ids.add(id)) f.wrong("the id is used twice")
        return id
    }

    private fun topic(f: Fields): String {
        val topic = f.text("topic", 20)
        if (topic.isNotEmpty() && !TOPIC.matches(topic)) f.wrong("\"topic\" must be one lowercase word")
        return topic
    }

    private fun tags(f: Fields): List<String> {
        val tags = f.texts("tags", 1..5, 30)
        if (tags.any { !TAG.matches(it) }) f.wrong("\"tags\" must be lowercase words")
        return tags
    }

    private fun visual(f: Fields): Visual? = when (val kind = f.text("kind", 10)) {
        "number" -> {
            val decimals = f.wholeOrNull("decimals") ?: 0
            if (decimals !in 0..3) f.wrong("\"decimals\" must be 0 to 3")
            Visual.Number(f.number("value"), decimals, f.textOrNull("prefix", 12).orEmpty(), f.textOrNull("suffix", 12).orEmpty())
        }
        "bars" -> {
            val labels = f.texts("labels", 2..6, 14)
            val values = f.numbers("values", 2..6)
            val highlight = f.wholeOrNull("highlight")
            if (labels.size != values.size) f.wrong("bars need as many labels as values")
            if (values.any { it < 0 } || values.none { it > 0 }) f.wrong("bar values can't be negative, and one must be above zero")
            if (highlight != null && highlight !in values.indices) f.wrong("\"highlight\" must be the position of a bar, counted from 0")
            Visual.Bars(labels, values, highlight)
        }
        "dots" -> {
            val total = f.whole("total")
            val lit = f.whole("lit")
            if (total !in 2..200 || lit !in 0..total) f.wrong("dots need a total of 2 to 200 and no more lit than that")
            Visual.Dots(total, lit)
        }
        "curve" -> {
            val plot = f.formula("plot")
            val (from, to) = f.range("x")
            val versus = if (f.has("versus")) f.formula("versus") else null
            val names = if (f.has("labels")) f.texts("labels", 2..2, 14) else emptyList()
            val mark = f.child("mark")?.let { Mark(it.number("x"), it.text("label", 24)) }
            for (curve in listOfNotNull(plot, versus)) {
                if (from < to && samples(from, to).any { !curve.at(it).isFinite() }) f.wrong("the curve has no value somewhere between $from and $to")
            }
            if (names.isNotEmpty() && versus == null) f.wrong("\"labels\" name two curves; there is no \"versus\"")
            if (mark != null && mark.at !in from..to) f.wrong("the mark is outside the curve's range")
            plot?.let { Visual.Curve(it, from, to, versus, names, mark) }
        }
        "chain" -> Visual.Chain(f.texts("items", 2..5, 22))
        "line" -> {
            val (from, to) = f.range("range")
            val points = f.children("points", 1..5).map { Mark(it.number("at"), it.text("label", 18)) }
            val highlight = f.wholeOrNull("highlight")
            if (points.any { it.at !in from..to }) f.wrong("a point is off the line: each \"at\" must be inside \"range\"")
            if (highlight != null && highlight !in points.indices) f.wrong("\"highlight\" must be the position of a point, counted from 0")
            Visual.Line(from, to, points, highlight)
        }
        "share" -> {
            val labels = f.texts("labels", 2..5, 14)
            val values = f.numbers("values", 2..5)
            val highlight = f.wholeOrNull("highlight") ?: 0
            if (labels.size != values.size) f.wrong("a share needs as many labels as values")
            if (values.any { it < 0 } || values.none { it > 0 }) f.wrong("the parts of a share can't be negative, and one must be above zero")
            if (highlight !in values.indices) f.wrong("\"highlight\" must be the position of a part, counted from 0")
            Visual.Share(labels, values, highlight)
        }
        "grid" -> {
            val rows = f.whole("rows")
            val columns = f.whole("columns")
            val lit = f.wholeOrNull("lit") ?: (rows * columns)
            if (rows !in 1..10 || columns !in 1..10 || rows * columns < 2 || lit !in 0..rows * columns) {
                f.wrong("a grid needs 1 to 10 rows and columns, at least 2 squares, and no more lit than it has")
            }
            Visual.Grid(rows, columns, lit)
        }
        "scene" -> scene(f)
        "image" -> Visual.Image(article(f, "wiki"), f.text("alt", 100))
        else -> {
            if (kind.isNotEmpty()) f.wrong("\"kind\" is \"$kind\"; a visual is a number, bars, dots, curve, chain, line, share, grid, scene or image")
            null
        }
    }

    /** The name of the Wikipedia article a picture is to come from. */
    private fun article(f: Fields, name: String): String {
        val article = f.text(name, 80)
        // The app looks the picture up itself. An address written here would be one nobody checked.
        if ("://" in article || article.startsWith("www.") || article.any { it in "#|<>[]{}" }) {
            f.wrong("\"$name\" is the title of an English Wikipedia article, as written at the top of its page, not an address")
        }
        return article
    }

    private val THING = Regex("[a-z][a-z0-9]{0,11}")

    private fun tint(f: Fields, name: String): Tint? {
        val text = f.textOrNull(name, 10) ?: return null
        return Tint.entries.firstOrNull { it.name.lowercase() == text } ?: if (text == "gray") Tint.GREY else {
            f.wrong("\"$name\" is \"$text\"; a colour is ${Tint.entries.joinToString(", ") { it.name.lowercase() }}")
            null
        }
    }

    /** The things on a board: a scene's, or the ones a piece is dragged among. */
    private fun things(f: Fields): List<Thing> {
        val ids = HashSet<String>()
        return f.children("things", 1..12).mapNotNull { t ->
            val id = t.text("id", 12)
            if (id.isNotEmpty() && !THING.matches(id)) t.wrong("\"id\" must be a short lowercase name, letters then digits")
            if (!ids.add(id)) t.wrong("the id is used twice")
            val tint = tint(t, "color") ?: Tint.WHITE
            val filled = t.flag("fill")
            when (val shape = t.text("shape", 10)) {
                "dot" -> Thing.dot(id, t.point("at"), tint)
                "text" -> {
                    val size = if (t.has("size")) t.number("size") else 1.0
                    if (size !in 0.6..2.0) t.wrong("\"size\" must be 0.6 to 2")
                    Thing.text(id, t.point("at"), t.text("text", 28), size, tint)
                }
                "circle" -> {
                    val r = t.number("r")
                    if (r !in 0.1..3.0) t.wrong("\"r\" must be 0.1 to 3")
                    Thing.circle(id, t.point("at"), r, tint, filled)
                }
                "box" -> {
                    val (w, h) = t.number("w") to t.number("h")
                    if (w !in 0.1..Scene.WIDE || h !in 0.1..Scene.TALL) t.wrong("\"w\" and \"h\" must be at least 0.1 and no more than the stage")
                    Thing.box(id, t.point("at"), w, h, tint, filled)
                }
                "line", "arrow" -> {
                    val (from, to) = t.point("from") to t.point("to")
                    if (t.ok && from == to) t.wrong("\"from\" and \"to\" are the same place")
                    Thing.line(id, from, to, tint, arrow = shape == "arrow")
                }
                "polygon" -> {
                    val corners = t.points("points", 3..8)
                    if (corners.distinct().size != corners.size) t.wrong("two corners are the same place")
                    if (corners.size >= 3) Thing.polygon(id, corners, tint, filled) else null
                }
                "curve" -> {
                    val plot = t.formula("plot")
                    val (from, to) = t.range("x")
                    if (plot != null && samples(from, to).any { !plot.at(it).isFinite() }) {
                        t.wrong("the curve has no value somewhere between $from and $to")
                        null
                    } else {
                        plot?.let { Thing.curve(id, it, from, to, tint) }
                    }
                }
                else -> {
                    if (shape.isNotEmpty()) t.wrong("\"shape\" is \"$shape\"; a thing is a dot, circle, box, line, arrow, polygon, curve or text")
                    null
                }
            }
        }
    }

    private fun scene(f: Fields): Visual? {
        val things = things(f)
        val moves = f.children("moves", 1..20).mapNotNull { m ->
            val thing = m.text("thing", 12)
            val say = m.textOrNull("say", 90)
            val together = m.flag("with")
            when (val act = m.text("do", 10)) {
                "draw" -> Move(Act.DRAW, thing, together = together, say = say)
                "fade" -> Move(Act.FADE, thing, together = together, say = say)
                "hide" -> Move(Act.HIDE, thing, together = together, say = say)
                "flash" -> Move(Act.FLASH, thing, together = together, say = say)
                "move" -> {
                    if (m.has("to") == m.has("by")) m.wrong("a move needs \"to\", where the thing's centre goes, or \"by\", how far it shifts: one of them")
                    Move(Act.MOVE, thing, to = if (m.has("to")) m.point("to") else null, by = if (m.has("by")) m.point("by") else null, together = together, say = say)
                }
                "grow" -> {
                    val by = m.number("by")
                    if (by !in 0.2..5.0) m.wrong("\"by\" is how many times bigger: 0.2 to 5")
                    Move(Act.GROW, thing, amount = by, together = together, say = say)
                }
                "turn" -> {
                    val by = m.number("by")
                    if (by !in -360.0..360.0 || by == 0.0) m.wrong("\"by\" is degrees anticlockwise: up to 360 either way")
                    Move(Act.TURN, thing, amount = by, together = together, say = say)
                }
                "color" -> Move(Act.COLOR, thing, tint = tint(m, "to") ?: Tint.WHITE.also { if (!m.has("to")) m.wrong("\"to\" is missing") }, together = together, say = say)
                "morph" -> Move(Act.MORPH, thing, into = m.text("into", 12), together = together, say = say)
                else -> {
                    if (act.isNotEmpty()) m.wrong("\"do\" is \"$act\"; a move is draw, fade, move, grow, turn, color, flash, morph or hide")
                    null
                }
            }
        }
        if (!f.ok) return null
        val scene = Scene(things, moves)
        scene.faults().forEach(f::wrong)
        return scene
    }

    /** The picture called [name] in a step, with its caption. */
    private fun picture(f: Fields, name: String): Picture? =
        f.child(name)?.let { v -> visual(v)?.let { Picture(it, v.textOrNull("caption", 60)) } }

    private fun step(f: Fields): Step = when (val kind = f.text("kind", 10)) {
        "read" -> Step.Read(f.text("text", 500, lines = true), f.textOrNull("title", 60), picture(f, "visual"))
        "choice" -> {
            val options = f.texts("options", 2..4, 90)
            if (options.distinct().size != options.size) f.wrong("two options are the same")
            // Each wrong option says what is wrong with it, so the feedback answers the mistake that was made.
            val mistakes = f.texts("mistakes", 1..3, 200)
            if (options.isNotEmpty() && mistakes.isNotEmpty() && mistakes.size != options.size - 1) {
                f.wrong("\"mistakes\" needs one line for each wrong option, in the options' order: ${options.size - 1}, not ${mistakes.size}")
            }
            Step.Choice(
                f.text("text", 300), options.firstOrNull().orEmpty(), options.drop(1), mistakes, f.text("why", 300),
                picture(f, "visual"), picture(f, "reveal"), hint(f),
            )
        }
        "order" -> {
            val items = f.texts("items", 3..5, 70)
            if (items.distinct().size != items.size) f.wrong("two items are the same")
            Step.Order(f.text("text", 300), items, f.text("why", 300), picture(f, "visual"), picture(f, "reveal"), hint(f))
        }
        "estimate" -> {
            val (min, max) = f.range("range")
            val step = f.number("step")
            val answer = f.number("answer")
            val tolerance = f.number("tolerance")
            when {
                !(step > 0) || (max - min) / step > 1000 -> f.wrong("\"step\" must be above zero and give at most 1000 stops")
                answer !in min..max -> f.wrong("\"answer\" is outside the range")
                // The slider only rests on its stops, so one of them has to count as right.
                !(tolerance >= 0) || kotlin.math.abs(min + Math.round((answer - min) / step) * step - answer) > tolerance + 1e-9 ->
                    f.wrong("no stop of the slider is within \"tolerance\" of the answer")
            }
            Step.Estimate(
                f.text("text", 300), min, max, step, answer, tolerance, f.textOrNull("unit", 12).orEmpty(), f.text("why", 300),
                picture(f, "visual"), picture(f, "reveal"), hint(f),
            )
        }
        "fill" -> {
            val answer = f.number("answer")
            val tolerance = if (f.has("tolerance")) f.number("tolerance") else 0.0
            if (!(tolerance >= 0)) f.wrong("\"tolerance\" can't be negative")
            // What is typed has to fit the box: a number of at most eight characters.
            if (plain(answer).length > 8) f.wrong("\"answer\" is too long to type: at most 8 characters, the point and a minus sign among them")
            val before = f.textOrNull("before", 40).orEmpty()
            val after = f.textOrNull("after", 24).orEmpty()
            Step.Fill(f.text("text", 300), before, after, answer, tolerance, f.text("why", 300), picture(f, "visual"), picture(f, "reveal"), hint(f))
        }
        "match" -> {
            val pairs = f.pairs("pairs", 3..5, 28)
            if (pairs.map { it.first }.distinct().size != pairs.size || pairs.map { it.second }.distinct().size != pairs.size) {
                f.wrong("two of the things to match are the same")
            }
            Step.Match(f.text("text", 300), pairs.map { it.first }, pairs.map { it.second }, f.text("why", 300), picture(f, "reveal"), hint(f))
        }
        "place" -> place(f)
        "run" -> run(f)
        "explore" -> explore(f)
        else -> {
            if (kind.isNotEmpty()) f.wrong("\"kind\" is \"$kind\"; a step is read, choice, order, estimate, fill, match, place, run or explore")
            Step.Read("", null, null)
        }
    }

    private fun hint(f: Fields): String? = f.textOrNull("hint", 200)

    /** A number as it would be typed: no ".0", and no more decimals than it has. */
    private fun plain(value: Double): String =
        if (value == Math.rint(value) && kotlin.math.abs(value) < 1e15) value.toLong().toString() else value.toBigDecimal().stripTrailingZeros().toPlainString()

    private fun place(f: Fields): Step {
        val things = things(f)
        val piece = f.text("piece", 12)
        val to = f.point("to")
        val within = if (f.has("within")) f.number("within") else 0.6
        val moved = things.firstOrNull { it.id == piece }
        if (f.ok) {
            when {
                moved == null -> f.wrong("\"piece\" must be the id of one of the things: the one to be dragged")
                moved.shape !in listOf(Shape.DOT, Shape.CIRCLE, Shape.BOX, Shape.POLYGON, Shape.TEXT) -> f.wrong("the piece to drag must be a dot, circle, box, polygon or text")
                within !in 0.3..2.0 -> f.wrong("\"within\" is how near counts as right: 0.3 to 2")
                to.x !in 0.0..Scene.WIDE || to.y !in 0.0..Scene.TALL -> f.wrong("\"to\" is off the board")
                // It has to be dragged some way: a piece that starts where it belongs asks nothing.
                kotlin.math.hypot(moved.centre.x - to.x, moved.centre.y - to.y) < within * 2 -> f.wrong("the piece starts too near where it belongs: put it at least twice \"within\" away")
                // Everything is on the board from the start.
                else -> Scene(things, things.mapIndexed { i, thing -> Move(Act.FADE, thing.id, together = i > 0) }).faults().forEach(f::wrong)
            }
        }
        return Step.Place(f.text("text", 300), things, piece, to, within, f.text("why", 300), picture(f, "reveal"), hint(f))
    }

    private fun run(f: Fields): Step {
        val value = f.formula("value")
        val param = f.child("param")?.let { p ->
            val (min, max) = p.range("range")
            val step = p.number("step")
            val start = p.number("start")
            if (!(step > 0) || (max - min) / step > 1000) p.wrong("\"step\" must be above zero and give at most 1000 stops")
            if (start !in min..max) p.wrong("\"start\" is outside the range")
            Param(min, max, step, start)
        }
        if (param == null) f.wrong("\"param\" is missing")
        val goal = f.number("goal")
        val tolerance = f.number("tolerance")
        val step = Step.Run(
            text = f.text("text", 300),
            param = param ?: Param(0.0, 1.0, 1.0, 0.0),
            name = f.text("name", 14),
            unit = f.textOrNull("unit", 12).orEmpty(),
            value = value ?: Expr.parse("0"),
            label = f.text("label", 24),
            measure = f.textOrNull("measure", 12).orEmpty(),
            goal = goal,
            tolerance = tolerance,
            why = f.text("why", 300),
            reveal = picture(f, "reveal"),
            hint = hint(f),
        )
        if (f.ok) {
            val stops = step.param.values()
            when {
                !(tolerance >= 0) -> f.wrong("\"tolerance\" can't be negative")
                stops.any { !step.reads(it).isFinite() } -> f.wrong("\"value\" has no value at some stop of the slider")
                step.hits(step.param.start) -> f.wrong("the experiment already reads the goal at the start")
                stops.none(step::hits) -> f.wrong("no stop of the slider makes the experiment read within \"tolerance\" of the goal")
            }
        }
        return step
    }

    private fun explore(f: Fields): Step {
        val plot = f.formula("plot")
        val (xFrom, xTo) = f.range("x")
        val (yFrom, yTo) = f.range("y")
        val param = f.child("param")?.let { p ->
            val (min, max) = p.range("range")
            val step = p.number("step")
            val start = p.number("start")
            if (!(step > 0) || (max - min) / step > 1000) p.wrong("\"step\" must be above zero and give at most 1000 stops")
            if (start !in min..max) p.wrong("\"start\" is outside the range")
            Param(min, max, step, start)
        }
        if (param == null) f.wrong("\"param\" is missing")
        val target = f.child("target")?.let { Point(it.number("x"), it.number("y")) }
        val shows = f.children("show", 0..3, required = false).mapNotNull { s -> s.formula("value")?.let { Show(s.text("label", 24), it) } }
        val step = Step.Explore(
            text = f.text("text", 300),
            plot = plot ?: Expr.parse("0"),
            xFrom = xFrom, xTo = xTo, yFrom = yFrom, yTo = yTo,
            param = param ?: Param(0.0, 1.0, 1.0, 0.0),
            target = target,
            shows = shows,
            why = f.text("why", 300),
            hint = hint(f),
        )
        if (f.ok && target != null) {
            when {
                target.x !in xFrom..xTo || target.y !in yFrom..yTo -> f.wrong("the target is outside the picture")
                step.hits(step.param.start) -> f.wrong("the curve already passes through the target at the start")
                step.param.values().none(step::hits) -> f.wrong("no stop of the slider takes the curve through the target")
            }
        }
        return step
    }

    private fun samples(from: Double, to: Double): List<Double> = (0..60).map { from + (to - from) * it / 60 }

    /**
     * One JSON object being read. What is wrong with it is written down, against it and
     * against the object it sits in, and the reading carries on to find the rest.
     */
    private class Fields(
        private val map: Map<*, *>,
        private var where: String,
        private val problems: MutableList<String>,
        private val parent: Fields? = null,
    ) {
        var ok = true
            private set

        fun wrong(what: String) {
            problems += "$where: $what"
            spoil()
        }

        private fun spoil() {
            ok = false
            parent?.spoil()
        }

        /** Names the object by its id in what is reported from here on. */
        fun rename(id: String) {
            if (id.isNotEmpty()) where = id
        }

        fun has(name: String): Boolean = map[name] != null

        /** True or false; false when it is left out. */
        fun flag(name: String): Boolean {
            val value = map[name] ?: return false
            if (value !is Boolean) wrong("\"$name\" must be true or false")
            return value == true
        }

        /** A place: two numbers, across then up. */
        fun point(name: String): Point {
            val pair = numbers(name, 2..2)
            return if (pair.size == 2) Point(pair[0], pair[1]) else Point(0.0, 0.0)
        }

        /** Things in twos, each two pieces of text of at most [max] characters. */
        fun pairs(name: String, count: IntRange, max: Int): List<Pair<String, String>> = list(name, count).mapNotNull { item ->
            val pair = (item as? List<*>)?.map { (it as? String)?.trim() }
            if (pair == null || pair.size != 2 || pair.any { it.isNullOrEmpty() || it.length > max || '\n' in it }) {
                wrong("each of \"$name\" must be two pieces of text, each one line of at most $max characters")
                null
            } else {
                pair[0]!! to pair[1]!!
            }
        }

        /** Places, each two numbers. */
        fun points(name: String, count: IntRange): List<Point> = list(name, count).mapNotNull { item ->
            val pair = (item as? List<*>)?.map { (it as? Double)?.takeIf(Double::isFinite) }
            if (pair == null || pair.size != 2 || pair.any { it == null }) {
                wrong("each of \"$name\" must be two numbers, across then up")
                null
            } else {
                Point(pair[0]!!, pair[1]!!)
            }
        }

        fun textOrNull(name: String, max: Int, lines: Boolean = false): String? {
            val value = map[name] ?: return null
            val text = (value as? String)?.trim()
            when {
                text.isNullOrEmpty() -> wrong("\"$name\" must be text")
                text.length > max -> wrong("\"$name\" is ${text.length} characters; the most is $max")
                !lines && '\n' in text -> wrong("\"$name\" must be one line")
                else -> return text
            }
            return null
        }

        fun text(name: String, max: Int, lines: Boolean = false): String {
            if (map[name] == null) wrong("\"$name\" is missing")
            return textOrNull(name, max, lines).orEmpty()
        }

        private fun numberOrNull(name: String): Double? {
            val value = map[name] ?: return null
            val number = (value as? Double)?.takeIf { it.isFinite() }
            if (number == null) wrong("\"$name\" must be a number")
            return number
        }

        fun number(name: String): Double {
            if (map[name] == null) wrong("\"$name\" is missing")
            return numberOrNull(name) ?: 0.0
        }

        fun wholeOrNull(name: String): Int? {
            val number = numberOrNull(name) ?: return null
            if (number != Math.rint(number) || kotlin.math.abs(number) > 1e9) {
                wrong("\"$name\" must be a whole number")
                return null
            }
            return number.toInt()
        }

        fun whole(name: String): Int {
            if (map[name] == null) wrong("\"$name\" is missing")
            return wholeOrNull(name) ?: 0
        }

        private fun list(name: String, count: IntRange, required: Boolean = true): List<*> {
            val value = map[name]
            if (value == null && !required) return emptyList<Any?>()
            val list = value as? List<*>
            if (list == null || list.size !in count) {
                wrong("\"$name\" must be a list of ${count.first} to ${count.last}")
                return emptyList<Any?>()
            }
            return list
        }

        fun texts(name: String, count: IntRange, max: Int): List<String> = list(name, count).mapNotNull { item ->
            val text = (item as? String)?.trim()
            when {
                text.isNullOrEmpty() -> wrong("\"$name\" must hold text")
                text.length > max -> wrong("\"$text\" in \"$name\" is ${text.length} characters; the most is $max")
                '\n' in text -> wrong("each of \"$name\" must be one line")
                else -> return@mapNotNull text
            }
            null
        }

        fun numbers(name: String, count: IntRange): List<Double> = list(name, count).mapNotNull { item ->
            (item as? Double)?.takeIf { it.isFinite() } ?: run {
                wrong("\"$name\" must hold numbers")
                null
            }
        }

        /** Two numbers, the first below the second. */
        fun range(name: String): Pair<Double, Double> {
            val pair = numbers(name, 2..2)
            if (pair.size != 2 || pair[0] >= pair[1]) {
                wrong("\"$name\" must be two numbers, the lower one first")
                return 0.0 to 1.0
            }
            return pair[0] to pair[1]
        }

        fun formula(name: String): Expr? {
            val text = text(name, 200)
            if (text.isEmpty()) return null
            return try {
                Expr.parse(text)
            } catch (e: Expr.Malformed) {
                wrong("\"$name\": ${e.message}")
                null
            }
        }

        /** An object inside this one. */
        fun child(name: String): Fields? {
            val value = map[name] ?: return null
            val child = value as? Map<*, *>
            if (child == null) {
                wrong("\"$name\" must be an object")
                return null
            }
            return Fields(child, "$where, $name", problems, this)
        }

        fun children(name: String, count: IntRange, required: Boolean = true): List<Fields> =
            list(name, count, required).mapIndexedNotNull { i, item ->
                val child = item as? Map<*, *>
                if (child == null) wrong("\"$name\" must hold objects")
                child?.let { Fields(it, if (where == "pack") "$name ${i + 1}" else "$where, $name ${i + 1}", problems, this) }
            }
    }
}
