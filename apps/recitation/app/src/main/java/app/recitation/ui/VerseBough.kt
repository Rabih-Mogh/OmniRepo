package app.recitation.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The tints an olive bough is drawn in: its leaves' own, a paler one, a deeper one, and what is seen far behind it. */
class BoughTints(val leaf: Color, val pale: Color, val deep: Color, val back: Color) {
    /** These tints on their way to [other]: at 0 these, at 1 the other. */
    fun toward(other: BoughTints, by: Float) = BoughTints(lerp(leaf, other.leaf, by), lerp(pale, other.pale, by), lerp(deep, other.deep, by), lerp(back, other.back, by))

    companion object {
        private fun of(tints: OliveBoughs.Tints) = BoughTints(Color(tints.leaf), Color(tints.pale), Color(tints.deep), Color(tints.back))

        /** The mist of the boughs behind a surah's name, by day and by night. */
        val MistDay = of(OliveBoughs.Day)
        val MistNight = of(OliveBoughs.Night)

        /** Gold made the same way, for what the reader has done: soft, not the full gilding. */
        val GiltDay = BoughTints(leaf = Color(0xFFD9A63A), pale = Color(0xFFECCD88), deep = Color(0xFFBD8514), back = Color(0xFFF3E3BC))
        val GiltNight = BoughTints(leaf = Color(0xFFDDA233), pale = Color(0xFF8A651F), deep = Color(0xFFFFC450), back = Color(0xFF33250B))

        /** A mist for a bough on some other ground than the page: a breath of [content] on [ground]. */
        fun on(ground: Color, content: Color) = BoughTints(lerp(ground, content, 0.26f), lerp(ground, content, 0.36f), lerp(ground, content, 0.17f), lerp(ground, content, 0.12f))
    }
}

/** The mist a verse's bough is in until something has been done with the verse: the very tint of the boughs behind a surah's name. */
@Composable
fun boughMist(): BoughTints = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) BoughTints.MistNight else BoughTints.MistDay

/** The soft gold a verse's bough turns once the verse has been heard, and its olives once it has been recited. */
@Composable
fun boughGilt(): BoughTints = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) BoughTints.GiltNight else BoughTints.GiltDay

/**
 * The olive bough round a verse's number, grown the way the boughs behind a surah's name
 * are ([OliveBoughs]) and small enough to stand on a verse's rule: a stem that tapers and
 * gives a little as it goes, leaves in near-opposite pairs of which no two are alike, some
 * showing their paler side, each lit on one side of its midrib, young leaves at the tip,
 * and three olives hanging from it, two from one place.
 *
 * Its foot is behind the number: it comes out from under the number's ground low on the
 * right, close to the number, goes round by the left and over the top, and draws away as
 * it goes, so its tip stands free on the right. Behind it, out of focus, is another bough
 * of the same tree, and under its leaves the shade they throw on the page.
 *
 * Each verse's bough is its own, grown from the verse's number, and the same every time.
 * Measures are in the bough's own units, of which [REACH] is the height it is drawn in.
 */
internal object VerseBough {
    /** How many of the bough's units the height it is drawn in is. */
    const val REACH = 42f

    /** The ring round the number, in the bough's units: wider for a number of three figures. */
    fun ring(long: Boolean) = if (long) 12.6f else 11.4f

    /** An olive: its stalk from the bough, by a point it bends through, to where the olive hangs; the olive's middle, and how it is turned from hanging straight, in degrees. */
    class Olive(val from: Offset, val by: Offset, val to: Offset, val at: Offset, val turned: Float)

    /** A bough once grown, as shapes to draw, in px. */
    class Grown(
        val far: Path, val shade: Path, val stem: Path, val dark: Path, val lit: Path, val paleDark: Path, val paleLit: Path, val ribs: Path,
        val olives: List<Olive>, val leaves: Int,
    )

    private class Pt(val x: Float, val y: Float)
    private class Leaf(val at: Pt, val dx: Float, val dy: Float, val length: Float, val wide: Float, val bend: Float, val pale: Boolean)

    private fun Random.between(a: Float, b: Float) = a + nextFloat() * (b - a)

    private const val STEPS = 64

    /**
     * The line a bough follows round the number: from [from] to [to] degrees (counted from
     * straight down, round by the left), [out0] beyond the ring at its foot and [out1] at
     * its tip, lifting away by [lift] at the last. Its first [under] is spent coming out
     * from behind the number; a bough with none of that comes in from outside instead.
     */
    private fun line(ring: Float, from: Float, to: Float, out0: Float, out1: Float, lift: Float, under: Float): List<Pt> = List(STEPS + 1) { k ->
        val u = k / STEPS.toFloat()
        val a = Math.toRadians((from + (to - from) * u).toDouble())
        var r = ring + out0 + (out1 - out0) * u + 0.5f * sin(u * 7.3f + 1.1f) + 0.28f * sin(u * 17f + 0.4f) + lift * ((u - 0.86f).coerceAtLeast(0f) / 0.14f).pow(2)
        if (under > 0f) { if (u < under) r -= (out0 + 4f) * ((under - u) / under).pow(1.5f) } else r += 1.3f * ((0.07f - u).coerceAtLeast(0f) / 0.07f).pow(2)
        Pt(-r * sin(a).toFloat(), r * cos(a).toFloat())
    }

    private fun heading(line: List<Pt>, i: Int): Pt {
        val a = line[(i - 1).coerceAtLeast(0)]
        val b = line[(i + 1).coerceAtMost(line.size - 1)]
        val d = hypot(b.x - a.x, b.y - a.y)
        return Pt((b.x - a.x) / d, (b.y - a.y) / d)
    }

    private fun turned(d: Pt, degrees: Float): Pt {
        val a = Math.toRadians(degrees.toDouble())
        return Pt(d.x * cos(a).toFloat() - d.y * sin(a).toFloat(), d.x * sin(a).toFloat() + d.y * cos(a).toFloat())
    }

    /** A leaf from [at] along [way], no longer than keeps all of it, its tip and its sides, within [reach] above and below the number. */
    private fun leaf(at: Pt, way: Pt, length: Float, slim: Float, bend: Float, pale: Boolean, reach: Float): Leaf {
        var fits = length
        // How far up or down it goes: to its tip, or to the swell of its side where it lies across.
        fun goes(l: Float) = maxOf(kotlin.math.abs(at.y + way.y * l), kotlin.math.abs(at.y + way.y * l * 0.5f) + (l * slim + kotlin.math.abs(bend) * l) * kotlin.math.abs(way.x))
        while (fits > 1f && goes(fits) > reach) fits *= 0.92f
        return Leaf(at, way.x, way.y, fits, fits * slim, bend, pale)
    }

    /**
     * The leaves along [line], from [long] at its foot to [short] at its tip, and the places
     * on it where a pair leaves the stem. The leaf on the number's side is [inner] as long:
     * it has less room, and less light. A leaf that would pass [reach] is the shorter for it.
     */
    private fun leaves(rnd: Random, line: List<Pt>, long: Float, short: Float, apart: Float, inner: Float, reach: Float): Pair<List<Leaf>, List<Int>> {
        val n = line.size - 1
        val whole = (0 until n).sumOf { hypot(line[it + 1].x - line[it].x, line[it + 1].y - line[it].y).toDouble() }.toFloat()
        val out = ArrayList<Leaf>()
        val nodes = ArrayList<Int>()
        var u = 0.05f
        while (u < 0.93f) {
            val here = long + (short - long) * u
            nodes += (u * n).toInt()
            for (side in intArrayOf(1, -1)) {
                // The two of a pair don't leave the stem at quite the same place.
                val i = (minOf(0.985f, u + if (side == 1) 0f else rnd.between(0.012f, 0.03f)) * n).toInt()
                val length = here * rnd.between(0.82f, 1.14f) * if (side == 1) inner else 1f
                val way = turned(heading(line, i), side * rnd.between(26f, 47f))
                out += leaf(line[i], way, length, rnd.between(0.19f, 0.25f), side * rnd.between(0.03f, 0.13f), rnd.nextFloat() < 0.3f, reach)
            }
            u += apart * here / whole * rnd.between(0.9f, 1.25f)
        }
        // The young leaves at the tip: a small pair, and the last one.
        for (side in intArrayOf(1, -1)) {
            val way = turned(heading(line, n - 2), side * rnd.between(14f, 22f))
            out += leaf(line[n - 2], way, short * 0.72f, 0.21f, side * 0.05f, true, reach)
        }
        val way = turned(heading(line, n), rnd.between(-8f, 8f))
        out += leaf(line[n], way, short * 1.1f, 0.22f, 0.05f, false, reach)
        return out to nodes
    }

    /**
     * The bough of verse [number], [unit] px to one of its units, round ([cx], [cy]).
     * [long] is whether the number has three figures, and so the wider ring.
     */
    fun grow(number: Int, long: Boolean, unit: Float, cx: Float, cy: Float): Grown {
        val seed = 7919L * number + 21L
        val ring = ring(long)
        fun x(v: Float) = cx + v * unit
        fun y(v: Float) = cy + v * unit

        fun Path.whole(l: Leaf, byX: Float = 0f, byY: Float = 0f) {
            val c = l.bend * l.length
            fun px(along: Float, off: Float) = x(l.at.x + l.dx * l.length * along - l.dy * off + byX)
            fun py(along: Float, off: Float) = y(l.at.y + l.dy * l.length * along + l.dx * off + byY)
            moveTo(px(0f, 0f), py(0f, 0f))
            cubicTo(px(0.26f, l.wide + c), py(0.26f, l.wide + c), px(0.70f, l.wide * 0.82f + c), py(0.70f, l.wide * 0.82f + c), px(1f, 0f), py(1f, 0f))
            cubicTo(px(0.70f, -l.wide * 0.82f + c), py(0.70f, -l.wide * 0.82f + c), px(0.26f, -l.wide + c), py(0.26f, -l.wide + c), px(0f, 0f), py(0f, 0f))
            close()
        }
        /** One side of a leaf, from its edge to its midrib: [side] is 1 or -1. */
        fun Path.half(l: Leaf, side: Int) {
            val c = l.bend * l.length
            val w = l.wide * side
            fun px(along: Float, off: Float) = x(l.at.x + l.dx * l.length * along - l.dy * off)
            fun py(along: Float, off: Float) = y(l.at.y + l.dy * l.length * along + l.dx * off)
            moveTo(px(0f, 0f), py(0f, 0f))
            cubicTo(px(0.26f, w + c), py(0.26f, w + c), px(0.70f, w * 0.82f + c), py(0.70f, w * 0.82f + c), px(1f, 0f), py(1f, 0f))
            cubicTo(px(0.72f, c), py(0.72f, c), px(0.26f, c), py(0.26f, c), px(0f, 0f), py(0f, 0f))
            close()
        }
        fun Path.rib(l: Leaf) {
            val c = l.bend * l.length
            fun px(along: Float, off: Float) = x(l.at.x + l.dx * l.length * along - l.dy * off)
            fun py(along: Float, off: Float) = y(l.at.y + l.dy * l.length * along + l.dx * off)
            moveTo(px(0.06f, 0f), py(0.06f, 0f))
            cubicTo(px(0.26f, c), py(0.26f, c), px(0.72f, c), py(0.72f, c), px(0.94f, 0f), py(0.94f, 0f))
        }
        /** A stem along [line] that tapers from [from] wide to [to], as a shape. */
        fun Path.stem(line: List<Pt>, from: Float, to: Float) {
            val n = line.size - 1
            val back = ArrayList<Pt>()
            for ((i, p) in line.withIndex()) {
                val h = heading(line, i)
                val half = (from + (to - from) * (i / n.toFloat()).pow(0.8f)) / 2
                if (i == 0) moveTo(x(p.x - h.y * half), y(p.y + h.x * half)) else lineTo(x(p.x - h.y * half), y(p.y + h.x * half))
                back += Pt(p.x + h.y * half, p.y - h.x * half)
            }
            for (p in back.asReversed()) lineTo(x(p.x), y(p.y))
            close()
        }

        // Far behind, out of focus: another bough of the same tree, turned a little, coming in from outside.
        val farLine = line(ring, 10f, 330f, 4.2f, 5.2f, lift = 1f, under = 0f)
        val far = Path().apply {
            stem(farLine, 1.45f, 0.35f)
            for (l in leaves(Random(seed + 40), farLine, 8f, 4.6f, 0.95f, inner = 0.6f, reach = REACH / 2 - 2.2f).first) whole(l)
        }

        val line = line(ring, -34f, 282f, 2.6f, 6f, lift = 1.4f, under = 0.09f)
        val rnd = Random(seed)
        val (grown, nodes) = leaves(rnd, line, 8.6f, 4.4f, 0.7f, inner = 0.78f, reach = REACH / 2 - 1.2f)
        val shade = Path()
        val dark = Path()
        val lit = Path()
        val paleDark = Path()
        val paleLit = Path()
        val ribs = Path()
        for (l in grown) {
            // The shade falls a little down and to the right of the leaf that throws it: the light is from the upper left.
            shade.whole(l, 0.25f, 0.55f)
            // The side of the leaf that faces the light is the lighter of its two.
            val first = if (-l.dy * -0.5f + l.dx * -0.87f > 0f) 1 else -1
            (if (l.pale) paleLit else lit).half(l, first)
            (if (l.pale) paleDark else dark).half(l, -first)
            ribs.rib(l)
        }
        val stem = Path().apply {
            stem(line, 1.45f, 0.35f)
            // A stem is a little thicker where a pair of leaves leaves it.
            for (i in nodes) addOval(Rect(Offset(x(line[i].x), y(line[i].y)), 0.62f * unit))
        }
        // The olives hang: two from one place low on the left, one further round.
        val olives = listOf(0.19f to -20f, 0.215f to 16f, 0.885f to 4f).map { (at, lean) ->
            val p = line[(at * (line.size - 1)).toInt()]
            val a = Math.toRadians((90f + lean + if (p.x < 0f) 12f else -12f).toDouble())
            // (An olive that would hang below what the bough is drawn in is on a shorter stalk.)
            val stalk = rnd.between(2.3f, 3.3f).coerceAtMost(((REACH / 2 - 2.6f - p.y) / sin(a).toFloat() - 1.9f).coerceAtLeast(0.6f))
            val ex = p.x + cos(a).toFloat() * stalk
            val ey = p.y + sin(a).toFloat() * stalk
            Olive(
                Offset(x(p.x), y(p.y)), Offset(x((p.x + ex) / 2 + 0.4f), y((p.y + ey) / 2)), Offset(x(ex), y(ey)),
                Offset(x(ex + cos(a).toFloat() * 1.9f), y(ey + sin(a).toFloat() * 1.9f)), Math.toDegrees(a).toFloat() - 90f,
            )
        }
        return Grown(far, shade, stem, dark, lit, paleDark, paleLit, ribs, olives, grown.size)
    }
}
