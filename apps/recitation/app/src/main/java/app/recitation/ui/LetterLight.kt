package app.recitation.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.recitation.core.Family
import app.recitation.core.Link
import app.recitation.core.Mark
import app.recitation.core.Neighbour
import app.recitation.core.Rule
import app.recitation.core.Sounded
import app.recitation.core.Walk
import app.recitation.core.heldOver
import app.recitation.core.heldOnItself
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// What moves with the recitation besides the light on the letter being said: the wave that
// links a letter to the one it runs into, the hum under a sound held in the nose, the crests
// under a long vowel, one a count, and the rings a letter with an echo lets go. The wave is
// one thing in all of them: a soft band of light with fine strands through it.

/**
 * Where the words of a verse have their letters, told by the words themselves once they are
 * laid out, so that the light can pass from one word to the next and a letter can be linked
 * to one in the word after. Read as the words are drawn; nothing is drawn again for it.
 */
internal class LightBoard {
    class Place {
        /** The word's letters as they stand on the page, as they were laid out, and where each letter lies in them. */
        var coords: LayoutCoordinates? = null
        var placed: TextLayoutResult? = null
        var lettering: Letters? = null

        /** See [Walk.leaving] and [Walk.entering], with the colour of the light on each, and whether the light leaves it spread out, as over a long vowel. */
        var leaving: Neighbour? = null
        var entering: Neighbour? = null
        var leavingLight: Color? = null
        var enteringLight: Color? = null
        var leavingWide: Boolean = false
    }

    private val places = HashMap<Int, Place>()

    fun of(word: Int): Place = places.getOrPut(word) { Place() }

    fun peek(word: Int): Place? = places[word]

    fun forget(word: Int, place: Place) {
        if (places[word] === place) places.remove(word)
    }

    /** The middle of the letters written by characters [from, to) of word [word]'s Uthmani spelling, on that word's baseline, as [mine] sees it; null if that word isn't on the page. */
    fun seenFrom(mine: LayoutCoordinates?, word: Int, from: Int, to: Int): Offset? {
        val place = places[word] ?: return null
        val theirs = place.coords ?: return null
        if (mine == null || !mine.isAttached || !theirs.isAttached) return null
        val placed = place.placed ?: return null
        val lettering = place.lettering ?: return null
        return mine.localPositionOf(theirs, lettering.middle(placed, from, to))
    }
}

/**
 * Where the letters of a word lie across it as it is drawn. Places are given in the word's
 * Uthmani spelling, which the rules and the timings go by, and found in the spelling that is
 * shown; a sign counts as the letter it sits on.
 */
internal class Letters(private val written: String, uthmaniLength: Int, private val spelling: Spelling, private val repaint: Repaint?) {
    // Without exact places, the Uthmani place is taken in proportion to the shown word's length.
    private val rough = written.length.toFloat() / uthmaniLength.coerceAtLeast(1)

    fun shown(index: Int): Int = if (repaint != null) spelling.at(index) else (index * rough).roundToInt()

    /** The whole letters the shown characters [from, to) belong to. */
    fun letters(from: Int, to: Int): IntRange {
        var first = from.coerceIn(0, written.length)
        while (first > 0 && first < written.length && written[first].isMark()) first--
        var end = to.coerceIn(first, written.length)
        while (end < written.length && written[end].isMark()) end++
        if (end == first && end < written.length) end++
        return first until end
    }

    /** The left and right edges of the shown characters [range]. */
    fun across(placed: TextLayoutResult, range: IntRange): Pair<Float, Float> {
        val end = range.last + 1
        if (repaint != null) {
            val edge = placed.getLineRight(0)
            return (edge - repaint.reach(end)) to (edge - repaint.reach(range.first))
        }
        val a = placed.getHorizontalPosition(range.first, usePrimaryDirection = true)
        val b = placed.getHorizontalPosition(end, usePrimaryDirection = true)
        return minOf(a, b) to maxOf(a, b)
    }

    /** The middle of the letters written by the Uthmani characters [from, to), on the word's baseline. */
    fun middle(placed: TextLayoutResult, from: Int, to: Int): Offset {
        val (left, right) = across(placed, letters(shown(from), shown(to)))
        return Offset((left + right) / 2, placed.firstBaseline)
    }
}

/** A stretch of a word under a rule, and when it is uttered. */
internal class Held(val mark: Mark, val span: IntRange, val counts: Int = 0)

/** A letter of the word before that runs into this word's first: when it is uttered, and whether it is a sign on a letter (a tanween) and no letter of its own. */
internal class Arriving(val link: Link, val span: IntRange, val sign: Boolean)

/**
 * A letter linked to the one it is merged into, with when each is uttered. [fromBefore]: the
 * letter is in the word before this one.
 *
 * The time the two are held together for is written at one of them or the other: at a
 * letter merged into the next word's doubled first letter, which is given the time that
 * letter is held for, and at the second letter where it is a tanween ([sign]) that is
 * merged, or a letter given no time of its own.
 */
internal class Tie(val link: Link, val source: IntRange, val target: IntRange, val fromBefore: Boolean, sign: Boolean = false) {
    private val hold: IntRange = if (!sign && source.last - source.first >= REAL_MS) source else target

    /** While the nose sounds: the wave trembles. Null where the letter is merged without a trace. */
    val held: IntRange? = if (link.nasal) hold else null

    /** The wave is drawn across as far as it has come by [fillEndMs], and is gone [fadeMs] after [fadeFromMs]. */
    val fillEndMs: Float = when {
        link.nasal -> hold.first + 0.6f * (hold.last - hold.first)
        // Merged without a trace: across at once, as the light goes over.
        hold === source -> source.first + 200f
        else -> target.first + 110f
    }.coerceAtLeast(source.first + 80f)
    val fadeFromMs: Int = if (link.nasal) hold.last + 60 else maxOf(fillEndMs.toInt(), hold.first) + 260
    val fadeMs: Float = if (link.nasal) 360f else 400f

    /** From when to when it shows. */
    val shows: IntRange = (source.first - LEAD_MS)..(fadeFromMs + fadeMs.toInt())

    companion object {
        const val LEAD_MS = 60

        /** A merged letter given at least this long is taken to be given the time the letter after it is held for. */
        const val REAL_MS = 150
    }
}

/** What of a word moves with the recitation, worked out once for the word. */
internal class Effects(val ties: List<Tie>, val hums: List<Held>, val crests: List<Held>, val rings: List<Held>) {
    val none: Boolean get() = ties.isEmpty() && hums.isEmpty() && crests.isEmpty() && rings.isEmpty()

    /** From the first of them beginning to the last of them gone: while the recitation is in it the word is drawn afresh, whether it is the word being said or not. */
    val window: IntRange? = if (none) null else {
        val from = minOf(
            ties.minOfOrNull { it.shows.first } ?: Int.MAX_VALUE, hums.minOfOrNull { it.span.first } ?: Int.MAX_VALUE,
            crests.minOfOrNull { it.span.first } ?: Int.MAX_VALUE, rings.minOfOrNull { it.span.last - RING_LEAD_MS } ?: Int.MAX_VALUE,
        )
        val to = maxOf(
            ties.maxOfOrNull { it.shows.last } ?: Int.MIN_VALUE, hums.maxOfOrNull { it.span.last + LINGER_MS } ?: Int.MIN_VALUE,
            crests.maxOfOrNull { it.span.last + LINGER_MS } ?: Int.MIN_VALUE, rings.maxOfOrNull { it.span.last + RINGS_MS - RING_LEAD_MS } ?: Int.MIN_VALUE,
        )
        from..to
    }

    /** The light is handed to this word's first letter while the word before is still the one being said: a letter of that word is merged into it without a trace. */
    val early: Boolean = ties.any { it.fromBefore && !it.link.nasal }

    companion object {
        val NONE = Effects(emptyList(), emptyList(), emptyList(), emptyList())

        /** How long a hum or a row of crests takes to go once its sound has ended, the rings take from first to last, and how long before its letter ends the first ring is let go. */
        const val LINGER_MS = 560
        const val RINGS_MS = 560
        const val RING_LEAD_MS = 70

        /** A stopped letter's echo is over this long after the letter begins, however long the reciter waits after it. */
        const val ECHO_MS = 320

        /**
         * [sounds] are the word's own, [marks] its rules, [links] its letters that run into
         * the one after them, [arriving] the letters of the word before that run into this
         * word's first, and [countMs] how long a count lasts.
         */
        fun of(sounds: List<Sounded>, marks: List<Mark>, links: List<Link>, arriving: List<Arriving>, countMs: Int): Effects {
            if (sounds.isEmpty() || (marks.isEmpty() && arriving.isEmpty())) return NONE
            val ties = ArrayList<Tie>()
            for (link in links) {
                if (link.word != 0) continue
                val target = sounds.heldOver(link.intoFrom, link.intoTo) ?: continue
                // A merged letter that is given no time of its own is passed as the next begins.
                val source = sounds.heldOver(link.from, link.to) ?: (target.first..target.first)
                ties += Tie(link, source, target, fromBefore = false)
            }
            for (from in arriving) {
                val target = sounds.heldOver(from.link.intoFrom, from.link.intoTo) ?: continue
                // Where the word before is timed by another saying of it than this word is, its letter is taken to end as this one begins.
                val source = if (from.span.last in target.first - 1500..target.first + 200) from.span else (target.first - 150)..target.first
                ties += Tie(from.link, source, target, fromBefore = true, sign = from.sign)
            }
            // A doubled n or m that a letter is merged into through the nose hums on the link's own wave.
            fun linkedInto(mark: Mark) = ties.any { it.link.nasal && it.link.intoFrom < mark.to && mark.from < it.link.intoTo }
            val hums = ArrayList<Held>()
            val crests = ArrayList<Held>()
            val rings = ArrayList<Held>()
            for (mark in marks) {
                val span = sounds.heldOver(mark.from, mark.to) ?: continue
                when (mark.rule.family) {
                    // A doubled n or m, and an n or m hidden or turned before the next letter: the nose sounds on the
                    // letter itself, and it hums where it stands. Nothing links a hidden letter to the one after it.
                    Family.NASAL -> if ((mark.rule == Rule.GHUNNAH && !linkedInto(mark)) || mark.rule.heldOnItself) hums += Held(mark, span)
                    Family.MADD_LAZIM, Family.MADD_WAJIB, Family.MADD_JAIZ -> {
                        val counts = Walk.counts(mark.rule, span.last - span.first, countMs)
                        if (counts > 2) crests += Held(mark, span, counts)
                    }
                    Family.ECHO -> rings += Held(mark, span.first..minOf(span.last, span.first + ECHO_MS))
                    else -> {}
                }
            }
            return if (ties.isEmpty() && hums.isEmpty() && crests.isEmpty() && rings.isEmpty()) NONE else Effects(ties, hums, crests, rings)
        }
    }
}

/** No letter of [sound] is said: each is under a rule that leaves it unsounded, in [word]'s Uthmani spelling. A sound that is only signs is said. */
internal fun unsaid(word: String, sound: Sounded, marks: List<Mark>): Boolean {
    var any = false
    for (i in sound.from until minOf(sound.to, word.length)) {
        if (word[i].isMark()) continue
        if (marks.none { it.rule.family == Family.QUIET && i >= it.from && i < it.to }) return false
        any = true
    }
    return any
}

/** A long vowel's: its light spreads as it is held. */
internal val Family?.long: Boolean get() = this == Family.MADD_LAZIM || this == Family.MADD_WAJIB || this == Family.MADD_JAIZ || this == Family.MADD_TABII

internal fun smooth(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Two swells over a sound held for two counts: 0 at its start, 1 at the top of each. */
private fun beat(span: IntRange, ms: Int): Float {
    if (ms < span.first || ms > span.last || span.last <= span.first) return 0f
    return sin((ms - span.first).toFloat() / (span.last - span.first) * 4 * PI.toFloat() - PI.toFloat() / 2) * 0.5f + 0.5f
}

/**
 * The curve a wave hangs on: from one letter to another, dipping by [sag] between them. [a]
 * to [b] is the part of it that is drawn: all of it, or a half where the two letters stand
 * on different rows, and [u0] to [u1] that part's share of the whole way. [fade]: 0 for a
 * whole curve, 1 for a half that dies away at its end, -1 for one that comes in at its start.
 */
internal class Slur(
    private val x0: Float, private val y0: Float, private val x1: Float, private val y1: Float, private val sag: Float,
    private val a: Float = 0f, private val b: Float = 1f, val u0: Float = 0f, val u1: Float = 1f, val fade: Int = 0,
) {
    val length: Float get() = abs(x1 - x0) * (b - a)

    fun x(s: Float): Float {
        val u = a + (b - a) * s
        return (1 - u) * (1 - u) * x0 + 2 * (1 - u) * u * (x0 + x1) / 2 + u * u * x1
    }

    fun y(s: Float): Float {
        val u = a + (b - a) * s
        return (1 - u) * (1 - u) * y0 + 2 * (1 - u) * u * ((y0 + y1) / 2 + sag * 2) + u * u * y1
    }
}

private const val WHOLE = 0
private const val AWAY = 1
private const val HOME = -1
private const val LED = 2

/** [color] at [alpha], dying away along a wave that runs from [xa] to [xb]: at both ends, towards its end, from its start, or only where it begins. */
private fun fading(color: Color, alpha: Float, xa: Float, xb: Float, kind: Int): Brush {
    val a = alpha.coerceIn(0f, 1f)
    if (abs(xb - xa) < 1f) return SolidColor(color.copy(alpha = a))
    return when (kind) {
        AWAY -> Brush.horizontalGradient(0f to color.copy(alpha = a * 0.1f), 0.18f to color.copy(alpha = a), 1f to color.copy(alpha = 0f), startX = xa, endX = xb)
        HOME -> Brush.horizontalGradient(0f to color.copy(alpha = 0f), 0.82f to color.copy(alpha = a), 1f to color.copy(alpha = a * 0.1f), startX = xa, endX = xb)
        LED -> Brush.horizontalGradient(0f to color.copy(alpha = a * 0.15f), 0.12f to color.copy(alpha = a), 1f to color.copy(alpha = a), startX = xa, endX = xb)
        else -> Brush.horizontalGradient(
            0f to color.copy(alpha = a * 0.1f), 0.18f to color.copy(alpha = a), 0.82f to color.copy(alpha = a), 1f to color.copy(alpha = a * 0.1f), startX = xa, endX = xb,
        )
    }
}

/** The band of light is three bands one over the other, the wider the fainter: its edges are soft. */
private val BAND = arrayOf(1.8f to 0.10f, 1.35f to 0.12f, 1f to 0.14f)

/** The strands: how high each rides, how far along its wave it is, how long its wave is, how wide it is in dp and how strong. */
private val STRAND_HEIGHT = floatArrayOf(1f, 0.62f, 1.3f)
private val STRAND_TURN = floatArrayOf(0f, 2.2f, 4.3f)
private val STRAND_LENGTH = floatArrayOf(1f, 1.18f, 0.86f)
private val STRAND_WIDTH = floatArrayOf(1.1f, 0.9f, 0.9f)
private val STRAND_ALPHA = floatArrayOf(0.82f, 0.5f, 0.36f)

/** The light at the head of a wave that is still being drawn. */
private fun DrawScope.head(color: Color, strength: Float, at: Offset) {
    if (strength <= 0.01f) return
    spot(color.copy(alpha = (0.5f * strength).coerceIn(0f, 1f)), at, 8.dp.toPx(), flatten = 1f)
    drawCircle(color.copy(alpha = (0.9f * strength).coerceIn(0f, 1f)), radius = 1.5.dp.toPx(), center = at)
}

/**
 * The wave, along [slur] as far as [v] of it: a soft band of light that keeps to the curve
 * and swells, and three fine strands trembling through it by [amp], each a little out of
 * step with the others. [turn] is where the waves are in their motion, [show] how strongly
 * it is drawn. [path] is the word's own, used afresh each time.
 */
internal fun DrawScope.wave(path: Path, slur: Slur, v: Float, amp: Float, turn: Float, color: Color, show: Float) {
    if (v <= 0.01f || show <= 0.01f) return
    val length = slur.length
    val n = maxOf(8, (length * v / 1.25.dp.toPx()).roundToInt())
    val xa = slur.x(0f)
    val xb = slur.x(1f)
    val kind = if (slur.fade > 0) AWAY else if (slur.fade < 0) HOME else WHOLE
    val xs = FloatArray(n + 1)
    val ys = FloatArray(n + 1)
    val env = FloatArray(n + 1)
    for (i in 0..n) {
        val s = v * i / n
        xs[i] = slur.x(s)
        ys[i] = slur.y(s)
        // Nothing at either end, where it is joined to its letter.
        env[i] = sin(PI.toFloat() * s).coerceAtLeast(0f).pow(0.7f)
    }
    val calm = 24.dp.toPx()
    val thin = 1.6.dp.toPx()
    val thick = 2.6.dp.toPx()
    for ((grow, alpha) in BAND) {
        path.rewind()
        for (i in 0..n) {
            val swell = sin(2 * PI.toFloat() * length * v * i / n / calm - turn)
            val y = ys[i] + env[i] * amp * 0.3f * swell - (thin + thick * env[i] * (0.5f + 0.5f * swell)) * grow
            if (i == 0) path.moveTo(xs[i], y) else path.lineTo(xs[i], y)
        }
        for (i in n downTo 0) {
            val swell = sin(2 * PI.toFloat() * length * v * i / n / calm - turn)
            path.lineTo(xs[i], ys[i] + env[i] * amp * 0.3f * swell + (thin + thick * env[i] * (0.5f + 0.5f * swell)) * grow)
        }
        path.close()
        drawPath(path, fading(color, alpha * show, xa, xb, kind))
    }
    val long = 14.dp.toPx()
    for (k in 2 downTo 0) {
        path.rewind()
        for (i in 0..n) {
            val y = ys[i] + env[i] * amp * STRAND_HEIGHT[k] * sin(2 * PI.toFloat() * length * v * i / n / (long * STRAND_LENGTH[k]) - turn - STRAND_TURN[k])
            if (i == 0) path.moveTo(xs[i], y) else path.lineTo(xs[i], y)
        }
        drawPath(path, fading(color, STRAND_ALPHA[k] * show, xa, xb, kind), style = Stroke(STRAND_WIDTH[k].dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    if (v < 1f) head(color, show * (if (slur.fade > 0) 1f - v else 1f), Offset(slur.x(v), slur.y(v)))
}

/** How fast the wave's strands run along it: turns a second. */
private const val WAVE_TURNS = 2.6f

internal fun waveTurn(ms: Int): Float = ms / 1000f * 2 * PI.toFloat() * WAVE_TURNS

/**
 * The wave from a letter to the one it runs into, at [ms]: it is drawn across from the one
 * to the other, trembles while the nose sounds and lies still where it doesn't, and fades
 * once the second letter has been said. [from] and [to] are the middles of the two letters
 * on their baselines; on one row it hangs in a curve between them, and where the row ends
 * between them it leaves the one towards the margin and comes in to the other from the
 * margin of its row. [letter] is the size the verse is written at, [row] a row's height.
 * [tight]: the words' meanings are written under them, and the wave keeps above them.
 */
internal fun DrawScope.linkWave(path: Path, tie: Tie, ms: Int, from: Offset, to: Offset, letter: Float, row: Float, nasal: Color, plain: Color, rtl: Boolean, tight: Boolean) {
    val shows = tie.shows
    if (ms < shows.first || ms > shows.last) return
    val show = smooth((ms - shows.first) / 160f) * (1f - smooth((ms - tie.fadeFromMs) / tie.fadeMs))
    val begins = tie.source.first
    val u = if (tie.fillEndMs <= begins) 1f else ((ms - begins) / (tie.fillEndMs - begins)).coerceIn(0f, 1f)
    val held = tie.held
    val on = if (held == null) 0f else smooth((ms - held.first + 40) / 120f) * (1f - smooth((ms - held.last) / 200f))
    val amp = (0.5f + 2.6f * on * (0.7f + 0.3f * (held?.let { beat(it, ms) } ?: 0f))).dp.toPx()
    val down = (if (tight) 0.18f else 0.24f) * letter
    val deep = (if (tight) 6.dp else 11.dp).toPx()
    val back = if (rtl) 1f else -1f
    val slurs = if (abs(from.y - to.y) < row * 0.5f) {
        // Two letters side by side in one word get a shallow curve: a deep one between them would be a notch.
        val across = abs(from.x - to.x)
        listOf(Slur(from.x, from.y + down, to.x, to.y + down, minOf((across * 0.16f).coerceIn(deep * 0.64f, deep), across * 0.4f)))
    } else {
        val reach = 36.dp.toPx()
        listOf(
            Slur(from.x, from.y + down, from.x - back * 2 * reach, from.y + down, deep, a = 0f, b = 0.5f, u0 = 0f, u1 = 0.5f, fade = 1),
            Slur(to.x + back * 2 * reach, to.y + down, to.x, to.y + down, deep, a = 0.5f, b = 1f, u0 = 0.5f, u1 = 1f, fade = -1),
        )
    }
    for (slur in slurs) wave(path, slur, ((u - slur.u0) / (slur.u1 - slur.u0)).coerceIn(0f, 1f), amp, waveTurn(ms), if (tie.link.nasal) nasal else plain, show)
}

/** The hum under a doubled n or m: the wave in a small curve under the letter, for as long as the nose sounds. [middle] is the letter's, on its baseline. */
internal fun DrawScope.hum(path: Path, held: Held, ms: Int, middle: Offset, letter: Float, color: Color, rtl: Boolean, tight: Boolean) {
    val span = held.span
    if (ms < span.first || ms > span.last + Effects.LINGER_MS) return
    val show = smooth((ms - span.first) / 120f) * (1f - smooth((ms - span.last - 180) / 380f))
    val amp = (0.4f + 2.6f * (0.6f + 0.4f * beat(span, ms)) * (1f - smooth((ms - span.last) / 220f))).dp.toPx()
    val half = (if (rtl) 1f else -1f) * 18.dp.toPx()
    val y = middle.y + (if (tight) 0.3f else 0.46f) * letter
    val v = if (span.last <= span.first) 1f else ((ms - span.first) / (0.7f * (span.last - span.first))).coerceIn(0f, 1f)
    wave(path, Slur(middle.x + half, y, middle.x - half, y, 3.dp.toPx()), v, amp, waveTurn(ms), color, show)
}

/**
 * The crests under a long vowel held past its natural length: one a count, drawn out the
 * way the reading goes for as long as it is held, as one line in the band of light, so
 * that they can be counted. [middle] is the vowel's, on its baseline.
 */
internal fun DrawScope.crests(path: Path, held: Held, ms: Int, middle: Offset, letter: Float, color: Color, rtl: Boolean, tight: Boolean) {
    val span = held.span
    if (ms < span.first || ms > span.last + Effects.LINGER_MS || span.last <= span.first) return
    val show = smooth((ms - span.first) / 120f) * (1f - smooth((ms - span.last - 180) / 380f))
    val n = held.counts
    val wide = 9.dp.toPx()
    val high = (if (tight) 4.dp else 5.dp).toPx()
    val back = if (rtl) 1f else -1f
    val x0 = middle.x + back * n * wide / 2
    val y = middle.y + (if (tight) 0.34f else 0.6f) * letter
    fun x(c: Float) = x0 - back * c * wide
    fun lift(c: Float) = 0.5f - 0.5f * cos(2 * PI.toFloat() * c)
    // The whole of it, faintly: how many counts there are to come.
    path.rewind()
    val all = n * 16
    for (i in 0..all) {
        val c = n * i / all.toFloat()
        if (i == 0) path.moveTo(x(c), y + high / 2 - high * lift(c)) else path.lineTo(x(c), y + high / 2 - high * lift(c))
    }
    drawPath(path, fading(color, 0.2f * show, x0, x(n.toFloat()), WHOLE), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    val full = ((ms - span.first).toFloat() / (span.last - span.first) * n).coerceIn(0f, n.toFloat())
    if (full <= 0.02f) return
    val steps = maxOf(6, (full * 16).roundToInt())
    val thin = 1.6.dp.toPx()
    val thick = 2.6.dp.toPx()
    for ((grow, alpha) in BAND) {
        path.rewind()
        for (i in 0..steps) {
            val c = full * i / steps
            val top = y + high / 2 - 0.3f * high * lift(c) - 0.35f * high - (thin + thick * lift(c)) * grow
            if (i == 0) path.moveTo(x(c), top) else path.lineTo(x(c), top)
        }
        for (i in steps downTo 0) {
            val c = full * i / steps
            path.lineTo(x(c), y + high / 2 - 0.3f * high * lift(c) - 0.35f * high + (thin + thick * lift(c)) * grow)
        }
        path.close()
        drawPath(path, fading(color, alpha * show, x0, x(full), LED))
    }
    path.rewind()
    for (i in 0..steps) {
        val c = full * i / steps
        if (i == 0) path.moveTo(x(c), y + high / 2 - high * lift(c)) else path.lineTo(x(c), y + high / 2 - high * lift(c))
    }
    drawPath(path, fading(color, STRAND_ALPHA[0] * show, x0, x(full), LED), style = Stroke(STRAND_WIDTH[0].dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (full < n) head(color, show, Offset(x(full), y + high / 2 - high * lift(full)))
}

/** The echo of a stopped letter: a ring let go as the letter ends and a fainter one after it, both left to finish. [center] is where the letter's light is. */
internal fun DrawScope.echoRings(held: Held, ms: Int, center: Offset, color: Color) {
    val since = ms - held.span.last + Effects.RING_LEAD_MS
    if (since < 0 || since > Effects.RINGS_MS) return
    for (second in 0..1) {
        val out = (since - 120 * second) / 440f
        if (out <= 0f || out >= 1f) continue
        drawCircle(
            color.copy(alpha = (1f - out) * (1f - out) * 0.85f * (if (second == 1) 0.5f else 1f)),
            radius = 7.dp.toPx() + 27.dp.toPx() * smooth(out) * (if (second == 1) 0.78f else 1f), center = center, style = Stroke(2.dp.toPx()),
        )
    }
}

/** How much wider than it is the light of a long vowel has grown by the time the vowel ends. */
internal const val SPREAD = 1.2f

/**
 * The pool of light behind the letter being said, at [center]. A letter under a rule of
 * recitation gets the rule's motion: a sound held through the nose swells once a count, a
 * long vowel's light spreads the way the reading goes for as long as it is held, and a
 * full-mouthed letter has a fuller, rounder light. [fraction] is how far through the sound
 * the reciter is. [carried]: how far it is still spread from the long vowel it has just
 * left, which it draws in as it goes. Only the pool moves: the letter itself never changes size.
 */
internal fun DrawScope.lightPool(family: Family?, color: Color, center: Offset, fraction: Float, strength: Float, rtl: Boolean, carried: Float = 0f) {
    if (strength <= 0.01f || family == Family.QUIET) return
    val radius = 24.dp.toPx()
    val long = family.long
    val widen = 1f + if (long) maxOf(SPREAD * fraction, carried) else carried
    val at = center.copy(x = center.x - (if (rtl) 1f else -1f) * radius * (widen - 1f) * 0.5f)
    when {
        family == Family.NASAL -> {
            val swell = sin(fraction * 4 * PI.toFloat() - PI.toFloat() / 2) * 0.5f + 0.5f
            spot(color.copy(alpha = (0.24f + 0.18f * swell) * strength), at, radius * (0.95f + 0.14f * swell), flatten = 0.95f, widen = widen)
        }
        long -> spot(color.copy(alpha = 0.32f * strength), at, radius, flatten = 0.95f, widen = widen)
        family == Family.HEAVY -> spot(color.copy(alpha = 0.34f * strength), at, radius * 1.25f, flatten = 1.1f, widen = widen)
        else -> spot(color.copy(alpha = 0.28f * strength), at, radius, flatten = 0.95f, widen = widen)
    }
}

/** The wake behind a light that is on its way from [from] to [to]: where it was over the last sixth of a second, each fainter and smaller than the last. */
internal fun DrawScope.wake(step: app.recitation.core.Step, from: Offset, to: Offset, lift: Float, color: Color, strength: Float) {
    if (strength <= 0.01f || step.walk >= 1f && step.walkAt(step.ms - 26 * 6) >= 1f) return
    val radius = 24.dp.toPx()
    val x = from.x + (to.x - from.x) * step.walk
    for (k in 6 downTo 1) {
        val m = step.walkAt(step.ms - 26 * k)
        val xk = from.x + (to.x - from.x) * m
        if (abs(xk - x) < 2.dp.toPx()) continue
        val yk = from.y + (to.y - from.y) * m - lift * sin(PI.toFloat() * m)
        spot(color.copy(alpha = 0.2f * (1f - k / 7f) * strength), Offset(xk, yk), radius * (1f - 0.1f * k), flatten = 0.95f)
    }
}
