package app.recitation.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import java.util.Random
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Olive boughs behind a surah's title, as a mist of themselves: every leaf nearly the one
 * pale tint, a shade off the page, so that they are barely there.
 *
 * The boughs are grown, not drawn once: a stem that tapers; leaves in near-opposite pairs
 * that get smaller toward its tip, each with a rib and a slight bend, some turned to show
 * their paler side; twigs off it; a few olives hanging; sprays of small blossom. Each surah
 * grows its own leaves from its number, so no two title pages are quite the same, and a
 * surah's is the same every time. They have depth: an echo of each bough larger and out of
 * focus far behind it, another a little soft nearer, the bough itself, and nearest two
 * short twigs of larger leaves.
 *
 * What is neat about them is where they are set and which way they turn, which is the same
 * for every surah. A bough's course is one clean arc: it comes in from off the screen,
 * rises, and levels to its tip. One comes in from the left and bends over the name; a
 * second, the first turned half round, comes in from the right and bends under the name's
 * lines: the two go round the title as a wreath would. Each of those two divides once,
 * late, two thirds of the way along it, and so ends in two tips. Its side branch flows with
 * it: it leaves going nearly the bough's own way and draws off toward the title in one arc,
 * with no leaves on its first stretch, where it is still beside the bough. A bough that
 * only fills room has none, and no blossom. (They first had three twigs each, which was
 * more branching than a bough; then one at the middle, which left at 48 degrees and stood
 * off its bough.)
 * Wherever the title's space has more room than the two
 * boughs take, above the name or below its lines, the same bough is set again for each
 * band of it, from the left and the right by turns, each the same distance from the last.
 * The space is never made larger for them. A bough's echoes lie exactly behind it, and the
 * two nearest twigs stand opposite each other across the title.
 *
 * Behind the title's words they are thinned so that the words are what is read, and they
 * die away at the foot of the space, where the verses begin.
 *
 * They are set out for a screen 411 dp across and drawn to the screen there is.
 */

/** A point of the boughs, in the measures they are set out in. */
internal class Pt(val x: Float, val y: Float)

/** A leaf: where it leaves its stem, which way it points (degrees clockwise from the right), how long and how wide, how much its tip bends, and whether its paler side shows. */
internal class Leaf(val x: Float, val y: Float, val turned: Float, val length: Float, val width: Float, val bend: Float, val under: Boolean)

/** An olive: where its stalk leaves the bough, where the stalk ends, how large the olive is and how it hangs. */
internal class Olive(val x: Float, val y: Float, val toX: Float, val toY: Float, val size: Float, val turned: Float)

/** A bough or a twig once grown: the line it follows, its stem as a shape, its leaves and its olives. */
internal class Bough(val line: List<Pt>, val stem: List<Pt>, val leaves: List<Leaf>, val olives: List<Olive>)

internal object OliveBoughs {
    private const val ACROSS = 411f
    const val RULE_ABOVE = 42f
    const val RULE_BELOW = 210f

    /** Over how much of the foot of the title's space the boughs die away to nothing. */
    private const val DYING = 30f

    /** How much room one more bough is given, down the page, where there is room to fill. */
    private const val BAND = 62f

    private fun Random.between(a: Float, b: Float) = a + nextFloat() * (b - a)

    /** Points along a smooth curve through [through]. */
    private fun curve(through: List<Pt>, steps: Int = 18): List<Pt> {
        val q = listOf(through.first()) + through + listOf(through.last())
        val out = ArrayList<Pt>()
        for (i in 1 until q.size - 2) {
            val (p0, p1, p2, p3) = listOf(q[i - 1], q[i], q[i + 1], q[i + 2])
            for (k in 0 until steps) {
                val t = k / steps.toFloat()
                val t2 = t * t
                val t3 = t2 * t
                fun at(a: Float, b: Float, c: Float, d: Float) = 0.5f * (2 * b + (-a + c) * t + (2 * a - 5 * b + 4 * c - d) * t2 + (-a + 3 * b - 3 * c + d) * t3)
                out += Pt(at(p0.x, p1.x, p2.x, p3.x), at(p0.y, p1.y, p2.y, p3.y))
            }
        }
        out += through.last()
        return out
    }

    /** One arc, as the points a bough goes through: from [from], drawn toward [by], to [to]. It has no kink anywhere: a bough bends once. */
    private fun arc(from: Pt, by: Pt, to: Pt, steps: Int = 6): List<Pt> = List(steps + 1) {
        val t = it / steps.toFloat()
        val u = 1 - t
        Pt(u * u * from.x + 2 * u * t * by.x + t * t * to.x, u * u * from.y + 2 * u * t * by.y + t * t * to.y)
    }

    /** Which way [line] is going at its [i]th point, in degrees clockwise from the right. */
    private fun heading(line: List<Pt>, i: Int): Float {
        val a = line[maxOf(0, i - 1)]
        val b = line[minOf(line.size - 1, i + 1)]
        return Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat()
    }

    /** A stem along [line] that tapers from [from] wide to [to], as the outline of a shape. */
    private fun ribbon(line: List<Pt>, from: Float, to: Float): List<Pt> {
        val left = ArrayList<Pt>()
        val right = ArrayList<Pt>()
        for ((i, p) in line.withIndex()) {
            val a = Math.toRadians(heading(line, i).toDouble())
            val nx = -sin(a).toFloat()
            val ny = cos(a).toFloat()
            val half = (from + (to - from) * i / (line.size - 1)) / 2
            left += Pt(p.x + nx * half, p.y + ny * half)
            right += Pt(p.x - nx * half, p.y - ny * half)
        }
        return left + right.reversed()
    }

    /** A bough [through] its points: leaves in pairs from [long] at its foot to [short] at its tip, the first of them [start] of the way along it, and [olives] hanging from it. */
    private fun grow(rnd: Random, through: List<Pt>, thick: Float, long: Float, short: Float, olives: Int = 0, apart: Float = 0.6f, start: Float = 0.07f): Bough {
        val line = curve(through)
        val whole = (0 until line.size - 1).sumOf { hypot((line[it + 1].x - line[it].x).toDouble(), (line[it + 1].y - line[it].y).toDouble()) }.toFloat()
        val leaves = ArrayList<Leaf>()
        var t = start
        while (t < 0.95f) {
            val here = long + (short - long) * t
            for (side in intArrayOf(1, -1)) {
                // The two of a pair don't leave the stem at quite the same place.
                val at = minOf(0.985f, t + if (side == 1) 0f else rnd.between(0.012f, 0.03f))
                val i = (at * (line.size - 1)).toInt()
                val length = here * rnd.between(0.84f, 1.12f)
                leaves += Leaf(
                    line[i].x, line[i].y, heading(line, i) + side * rnd.between(27f, 48f), length, length * rnd.between(0.2f, 0.27f),
                    side * rnd.between(0.02f, 0.12f), rnd.nextFloat() < 0.28f,
                )
            }
            t += apart * here / whole * rnd.between(0.9f, 1.25f)
        }
        val tip = line.size - 1
        leaves += Leaf(line[tip].x, line[tip].y, heading(line, tip) + rnd.between(-10f, 10f), short * 1.15f, short * 0.26f, 0.05f, false)
        val fruit = List(olives) {
            val p = line[(rnd.between(0.2f, 0.8f) * (line.size - 1)).toInt()]
            val a = Math.toRadians(90.0 + rnd.between(-28f, 28f))
            val stalk = rnd.between(5f, 9f)
            Olive(p.x, p.y, p.x + cos(a).toFloat() * stalk, p.y + sin(a).toFloat() * stalk, rnd.between(2.6f, 3.3f), Math.toDegrees(a).toFloat() - 90f)
        }
        return Bough(line, ribbon(line, thick, 0.5f), leaves, fruit)
    }

    /**
     * The way a side branch goes that leaves [line] at [at] of its length, toward [side] (1 to the right of the bough's course,
     * -1 to its left): it sets off only [leave] degrees from the way the bough is going there, and in one arc, [reach] long, has
     * drawn off to [part] degrees from it. Leaving as its bough goes is what makes it flow with it: a branch that leaves at an
     * angle stands off.
     */
    private fun branch(line: List<Pt>, at: Float, side: Int, reach: Float, leave: Float, part: Float): List<Pt> {
        val i = (at * (line.size - 1)).toInt()
        val way = heading(line, i)
        fun on(from: Pt, turned: Float): Pt {
            val a = Math.toRadians((way + side * turned).toDouble())
            return Pt(from.x + cos(a).toFloat() * reach * 0.5f, from.y + sin(a).toFloat() * reach * 0.5f)
        }
        val by = on(line[i], leave)
        return arc(line[i], by, on(by, part), 5)
    }

    private class Twig(val at: Float, val side: Int, val reach: Float, val leave: Float, val part: Float)

    /** A bough to grow: the points it goes through, its twigs, its leaves from long to short, how many olives hang from it, and how many sprays of blossom. */
    private class Plan(val through: List<Pt>, val twigs: List<Twig>, val long: Float, val short: Float, val olives: Int, val blossom: Int)

    /** Where the title stands in its space, in the boughs' own measures from the space's top: the rule above the name, the rule under its lines, the foot of its last line (the basmala's, where there is one), and the foot of the space. */
    internal class Space(val name: Float = RULE_ABOVE, val lines: Float = RULE_BELOW, val text: Float = RULE_BELOW, val foot: Float = 340f)

    /**
     * A bough in the band that begins at [top], from the left or from the right, bowed
     * upward [over] what is under it or downward under what is over it. Every bough is this
     * one, turned: the same arc. Where it has a side branch ([twigs] is 1), the branch
     * leaves it two thirds of the way along, on the side the arc bends round, so that the
     * bough ends in two tips; it never has more than the one, so that the bough itself is
     * what is seen.
     */
    private fun plan(top: Float, fromLeft: Boolean, over: Boolean, long: Float, olives: Int, blossom: Int, twigs: Int): Plan {
        fun x(v: Float) = if (fromLeft) v else ACROSS - v
        // Over: it rises from low at the screen's edge and levels. Under: the same turned over.
        val through = if (over) arc(Pt(x(-30f), top + 56f), Pt(x(92f), top - 30f), Pt(x(340f), top + 10f))
        else arc(Pt(x(-30f), top + 6f), Pt(x(92f), top + 92f), Pt(x(340f), top + 52f))
        // The side the arc bends round is to the right of its course where it runs over from the left or under from the right, and to the left otherwise.
        val side = if (fromLeft == over) 1 else -1
        return Plan(through, listOf(Twig(0.66f, side, 84f, 13f, 24f)).take(twigs), long, long * 0.44f, olives, blossom)
    }

    /**
     * The boughs that fill [space]: one over the name from the left and one under its lines
     * from the right, always; and wherever the space has more room than those take, above
     * the name or below the lines, the same bough again for each [BAND] of it, from the
     * left and the right by turns. Nothing is stretched to fit: more room is more boughs.
     */
    private fun plans(space: Space): List<Plan> {
        val out = ArrayList<Plan>()
        // Over the name, from the left: its tip levels just above the rule over the name.
        out += plan(space.name - 14f, fromLeft = true, over = true, long = 23f, olives = 3, blossom = 2, twigs = 1)
        // Under the lines, from the right: the first turned half round, its tip just under the rule under the lines.
        out += plan(space.lines - 48f, fromLeft = false, over = false, long = 23f, olives = 3, blossom = 1, twigs = 1)
        // The room above the first, filled from it upwards: the first of these from the right.
        var top = space.name - 14f - BAND
        var fromLeft = false
        while (top >= -24f) {
            out += plan(top, fromLeft, over = true, long = 21f, olives = 2, blossom = 0, twigs = 0)
            top -= BAND
            fromLeft = !fromLeft
        }
        // And the room under the second, filled from it downwards, the first from the left.
        top = space.lines - 48f + BAND
        fromLeft = true
        while (top + BAND <= space.foot) {
            out += plan(top, fromLeft, over = false, long = 21f, olives = 2, blossom = 0, twigs = 0)
            top += BAND
            fromLeft = !fromLeft
        }
        return out
    }

    /** A bough of [plan] and, after it, its side branch where it has one: smaller leaves, and none on its first fifth, where it is still beside the bough and they would only tangle with the bough's. */
    private fun bough(rnd: Random, plan: Plan): List<Bough> {
        val main = grow(rnd, plan.through, 2.6f, plan.long, plan.short, olives = plan.olives)
        return listOf(main) + plan.twigs.map {
            grow(rnd, branch(main.line, it.at, it.side, it.reach, it.leave, it.part), 1.3f, plan.long * 0.62f, plan.short * 0.82f, olives = if (rnd.nextFloat() < 0.5f) 1 else 0, start = 0.2f)
        }
    }

    /** The two short twigs of larger leaves that stand nearest: one at the left beside the name's lines, and the same turned half round at the right, opposite it across the title. */
    private fun near(rnd: Random, space: Space): List<Bough> {
        val left = arc(Pt(-20f, space.name + 110f), Pt(30f, space.name + 82f), Pt(84f, space.name + 104f), 3)
        val right = left.map { Pt(ACROSS - it.x, space.name + space.lines - it.y) }
        return listOf(grow(rnd, left, 2.2f, 30f, 17f, apart = 0.62f), grow(rnd, right, 2.2f, 30f, 17f, apart = 0.62f))
    }

    /** How much of a thing at ([x], [y]) is left to see: less behind the title's words, and none at the foot of its space, where the verses begin. */
    internal fun shows(x: Float, y: Float, space: Space = Space()): Float {
        if (y >= space.foot) return 0f
        val middle = (space.name + space.text) / 2
        val reach = (space.text - space.name) / 2 - 10f
        val d = sqrt(((x - ACROSS / 2) / 160f).let { it * it } + ((y - middle) / reach.coerceAtLeast(40f)).let { it * it })
        val thinned = when {
            d >= 1f -> 1f
            d >= 0.62f -> 0.56f + (1f - 0.56f) * (d - 0.62f) / 0.38f
            else -> 0.36f + (0.56f - 0.36f) * d / 0.62f
        }
        return thinned * ((space.foot - y) / DYING).coerceIn(0f, 1f)
    }

    /** The leaves of the boughs themselves for [surah] in [space], for what is to be known of them without drawing them. */
    internal fun leaves(surah: Int, space: Space = Space()): List<Leaf> = grown(surah, space).flatMap { boughs -> boughs.flatMap { it.leaves } }

    /** The boughs of [surah] in [space] as they are grown, each with its side branch after it where it has one. */
    internal fun grown(surah: Int, space: Space = Space()): List<List<Bough>> =
        plans(space).withIndex().map { (i, plan) -> bough(Random(seed(surah) + i), plan) }

    /** How many boughs come in to fill [space]. */
    internal fun boughs(space: Space): Int = plans(space).size

    private fun seed(surah: Int): Long = 21L + surah * 7919L

    /** A thing to draw: a shape, and what it is drawn with. */
    class Layer(val path: Path, val paint: Paint)

    /** The colours of the mist: the leaves' tint, the paler one, the deeper one, and what is seen far behind. */
    class Tints(val leaf: Int, val pale: Int, val deep: Int, val back: Int)

    val Day = Tints(leaf = 0xFFDDEBEC.toInt(), pale = 0xFFEAF4F4.toInt(), deep = 0xFFCFE2E4.toInt(), back = 0xFFE4F0F1.toInt())
    val Night = Tints(leaf = 0xFF0E2A2F.toInt(), pale = 0xFF0A1E22.toInt(), deep = 0xFF14363C.toInt(), back = 0xFF0B2327.toInt())

    /**
     * All that is drawn for [surah], in order, behind the title's whole space, which is as
     * wide as the screen: [space] says where the title stands in it, and [unit] is how many
     * px one of the boughs' own measures is.
     */
    fun layers(surah: Int, space: Space, unit: Float, tints: Tints): List<Layer> {
        val out = ArrayList<Layer>()
        // Shapes are gathered by what they are drawn with and by how much of them shows, so that some hundreds of leaves are a few dozen things to draw.
        class Kind(val color: Int, val alpha: Float, val blur: Float, val line: Float)
        val gathered = LinkedHashMap<String, Pair<Kind, Path>>()
        fun into(color: Int, alpha: Float, shows: Float, blur: Float = 0f, line: Float = 0f): Path? {
            val step = (shows * 6).toInt().coerceAtMost(6)
            if (step == 0) return null
            return gathered.getOrPut("$color/$alpha/$blur/$line/$step") { Kind(color, alpha * step / 6f, blur, line) to Path() }.second
        }
        fun flush() {
            for ((kind, path) in gathered.values) {
                out += Layer(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = kind.color
                    alpha = (kind.alpha * 255).toInt().coerceIn(0, 255)
                    if (kind.line > 0f) { style = Paint.Style.STROKE; strokeWidth = kind.line * unit; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    if (kind.blur > 0f) maskFilter = BlurMaskFilter(kind.blur * unit, BlurMaskFilter.Blur.NORMAL)
                })
            }
            gathered.clear()
        }
        fun seen(x: Float, y: Float) = shows(x, y, space)
        /** Draws with every point made [grown] times as far from ([cx], [cy]) and moved by [byX], [byY]: for what is seen behind, and for what is a hair off its place. */
        class Draw(val cx: Float = 0f, val cy: Float = 0f, val grown: Float = 1f, val byX: Float = 0f, val byY: Float = 0f) {
            fun px(x: Float, y: Float) = Pt((cx + (x - cx) * grown + byX) * unit, (cy + (y - cy) * grown + byY) * unit)
            fun shape(path: Path, points: List<Pt>) {
                for ((i, p) in points.withIndex()) px(p.x, p.y).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) }
                path.close()
            }
            fun leaf(path: Path, l: Leaf, rib: Boolean = false) {
                val a = Math.toRadians(l.turned.toDouble())
                val dx = cos(a).toFloat()
                val dy = sin(a).toFloat()
                fun at(u: Float, v: Float) = px(l.x + dx * u * l.length - dy * v, l.y + dy * u * l.length + dx * v)
                val foot = at(0f, 0f)
                val tip = at(1f, l.bend * l.length)
                path.moveTo(foot.x, foot.y)
                if (rib) {
                    val mid = at(0.5f, l.bend * l.length * 0.35f)
                    path.quadTo(mid.x, mid.y, tip.x, tip.y)
                    return
                }
                val a1 = at(0.28f, l.width * 0.62f)
                val a2 = at(0.78f, l.width * 0.34f + l.bend * l.length)
                val b1 = at(0.8f, -l.width * 0.24f + l.bend * l.length)
                val b2 = at(0.3f, -l.width * 0.5f)
                path.cubicTo(a1.x, a1.y, a2.x, a2.y, tip.x, tip.y)
                path.cubicTo(b1.x, b1.y, b2.x, b2.y, foot.x, foot.y)
                path.close()
            }
        }
        val plain = Draw()
        val all = plans(space)
        // Every bough with its twigs, grown once: what is drawn behind a bough is that same bough.
        val grown = all.withIndex().map { (i, plan) -> bough(Random(seed(surah) + i), plan) }
        // Far behind, larger and out of focus; then nearer, a little soft: each an echo lying exactly behind its bough, before any bough itself.
        // (how much larger, moved by how much, how soft, how faint)
        for (behind in listOf(floatArrayOf(1.24f, -6f, 9f, 2.8f, 0.42f), floatArrayOf(1.1f, 5f, 6f, 1.2f, 0.6f))) {
            for ((i, boughs) in grown.withIndex()) {
                val middle = all[i].through[all[i].through.size / 2]
                val draw = Draw(middle.x, middle.y, behind[0], behind[1], behind[2])
                for (b in boughs) {
                    val mid = b.line[b.line.size / 2]
                    into(tints.back, behind[4], seen(mid.x, mid.y), behind[3])?.let { draw.shape(it, b.stem) }
                    for (l in b.leaves) into(tints.back, behind[4], seen(l.x, l.y), behind[3])?.let { draw.leaf(it, l) }
                }
            }
            flush()
        }
        for ((i, plan) in all.withIndex()) {
            val rnd = Random(seed(surah) + 1000 + i)
            // A side branch is coloured from numbers of its own, so that how it is grown changes nothing of its bough's.
            val own = Random(seed(surah) + 2000 + i)
            // The bough itself: its stem, then its leaves in three tints, each leaf's rib, and some leaves gone over in fine line a hair off their place.
            val boughs = grown[i]
            for (b in boughs) for (k in 0 until b.line.size - 1 step 6) {
                val part = b.stem.subList(k, minOf(k + 7, b.line.size)) + b.stem.subList(maxOf(b.stem.size - k - 7, b.line.size), b.stem.size - k)
                into(tints.deep, 1f, seen(b.line[k].x, b.line[k].y))?.let { plain.shape(it, part) }
            }
            for (b in boughs) for (l in b.leaves) {
                val tint = if (l.under) tints.pale else if ((if (b === boughs[0]) rnd else own).nextFloat() < 0.3f) tints.deep else tints.leaf
                into(tint, 1f, seen(l.x, l.y))?.let { plain.leaf(it, l) }
            }
            flush()
            val off = Draw(byX = 0.9f, byY = 0.7f)
            for (b in boughs) for (l in b.leaves) {
                into(tints.pale, 0.8f, seen(l.x, l.y), line = 0.55f)?.let { plain.leaf(it, l, rib = true) }
                if ((if (b === boughs[0]) rnd else own).nextFloat() < 0.4f) into(tints.deep, 0.9f, seen(l.x, l.y), line = 0.7f)?.let { off.leaf(it, l) }
            }
            flush()
            // Blossom: a thin stalk off the bough, and a handful of small four-petalled flowers along it.
            repeat(plan.blossom) {
                val from = boughs[0].line
                val k = (rnd.between(0.25f, 0.85f) * (from.size - 1)).toInt()
                val a = Math.toRadians((heading(from, k) + (if (rnd.nextBoolean()) 1 else -1) * rnd.between(55f, 80f)).toDouble())
                val length = rnd.between(12f, 18f)
                val stalk = curve(listOf(from[k], Pt(from[k].x + cos(a).toFloat() * length * 0.5f + 1.5f, from[k].y + sin(a).toFloat() * length * 0.5f), Pt(from[k].x + cos(a).toFloat() * length, from[k].y + sin(a).toFloat() * length + 2f)), 8)
                val here = seen(from[k].x, from[k].y)
                into(tints.deep, 1f, here, line = 0.7f)?.let { path -> for ((j, p) in stalk.withIndex()) plain.px(p.x, p.y).let { if (j == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
                for (at in floatArrayOf(0.35f, 0.5f, 0.62f, 0.74f, 0.86f, 1f)) {
                    val p = stalk[(at * (stalk.size - 1)).toInt()]
                    val fx = p.x + rnd.between(-2.2f, 2.2f)
                    val fy = p.y + rnd.between(-2.2f, 2.2f)
                    val size = rnd.between(1.7f, 2.5f)
                    val turned = rnd.between(0f, 90f)
                    for (j in 0 until 4) into(tints.pale, 1f, here)?.let { plain.leaf(it, Leaf(fx, fy, turned + j * 90f, size, size * 0.95f, 0f, false)) }
                    plain.px(fx, fy).let { into(tints.deep, 1f, here)?.addCircle(it.x, it.y, size * 0.26f * unit, Path.Direction.CW) }
                }
            }
            // The olives, each on its stalk.
            for (b in boughs) for (o in b.olives) {
                val here = seen(o.x, o.y)
                into(tints.deep, 1f, here, line = 0.8f)?.let { path -> plain.px(o.x, o.y).let { path.moveTo(it.x, it.y) }; plain.px(o.toX, o.toY).let { path.lineTo(it.x, it.y) } }
                val c = plain.px(o.toX, o.toY + o.size * 0.9f)
                into(tints.deep, 1f, here)?.addOval(c.x - o.size * 0.82f * unit, c.y - o.size * 1.12f * unit, c.x + o.size * 0.82f * unit, c.y + o.size * 1.12f * unit, Path.Direction.CW)
                into(tints.pale, 0.8f, here)?.addOval(c.x - o.size * 0.48f * unit, c.y - o.size * 0.72f * unit, c.x - o.size * 0.08f * unit, c.y - o.size * 0.04f * unit, Path.Direction.CW)
            }
            flush()
        }
        // Nearest: two short twigs of larger leaves, each with its shadow under it.
        val rnd = Random(seed(surah) - 1)
        val shadow = Draw(byX = 0.8f, byY = 1.6f)
        val off = Draw(byX = 1f, byY = 0.8f)
        for (twig in near(rnd, space)) {
            val mid = twig.line[twig.line.size / 2]
            val here = seen(mid.x, mid.y).coerceAtLeast(0.5f)
            into(tints.deep, 0.5f, here, blur = 1.4f)?.let { path -> shadow.shape(path, twig.stem); for (l in twig.leaves) shadow.leaf(path, l) }
            flush()
            into(tints.deep, 1f, here)?.let { plain.shape(it, twig.stem) }
            for (l in twig.leaves) into(if (l.under) tints.leaf else tints.deep, 1f, here)?.let { plain.leaf(it, l) }
            flush()
            for (l in twig.leaves) {
                into(tints.pale, 0.85f, here, line = 0.7f)?.let { plain.leaf(it, l, rib = true) }
                into(tints.deep, 0.85f, here, line = 0.75f)?.let { off.leaf(it, l) }
            }
            flush()
        }
        // And dust over all of it, as much as the space is tall.
        repeat((space.foot / 4f).toInt()) {
            val x = rnd.between(0f, ACROSS)
            val y = rnd.between(2f, space.foot)
            val size = floatArrayOf(0.45f, 0.45f, 0.6f, 0.6f, 0.8f, 1.1f)[rnd.nextInt(6)]
            plain.px(x, y).let { into(tints.deep, rnd.between(0.22f, 0.6f), seen(x, y))?.addCircle(it.x, it.y, size * unit, Path.Direction.CW) }
        }
        flush()
        return out
    }
}

/**
 * Draws the olive boughs of [surah] behind what this is set on, which is to be the whole
 * of the title's space, as wide as the screen. [name] is how far down it the rule above
 * the name is, [lines] the rule under the name's lines, and [text] the foot of the title's
 * last line: the boughs go round those and fill what room is left above and below.
 */
@Composable
fun Modifier.oliveBoughs(surah: Int, name: () -> Float, lines: () -> Float, text: () -> Float): Modifier {
    val tints = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) OliveBoughs.Night else OliveBoughs.Day
    return drawWithCache {
        // One of the boughs' measures is a dp on a phone 411 dp across.
        val unit = size.width / 411f
        val space = OliveBoughs.Space(name() / unit, lines() / unit, maxOf(text(), lines()) / unit, size.height / unit)
        // Until the title has been laid out, there is nothing to go round.
        val layers = if (lines() <= name()) emptyList() else OliveBoughs.layers(surah, space, unit, tints)
        onDrawBehind { drawIntoCanvas { canvas -> for (layer in layers) canvas.nativeCanvas.drawPath(layer.path, layer.paint) } }
    }
}
