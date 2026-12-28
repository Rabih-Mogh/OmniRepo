package app.rakaat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import app.rakaat.R
import app.rakaat.core.Figure
import app.rakaat.core.Posture
import app.rakaat.core.Ruku
import app.rakaat.core.Spot
import app.rakaat.core.Stretch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The positions as the app draws them: a body from the side, in lengths of its torso, the ankle at 0. */
internal object Positions {
    val standing = Figure(
        ear = Spot(0.05f, 3.2f), shoulder = Spot(0f, 2.66f), elbow = Spot(0.02f, 2.05f), wrist = Spot(0.08f, 1.5f),
        hip = Spot(0f, 1.66f), knee = Spot(0f, 0.83f), ankle = Spot(0f, 0f), toe = Spot(0.42f, -0.04f),
    )
    val sujud = Figure(
        ear = Spot(2.12f, 0.16f), shoulder = Spot(1.62f, 0.42f), elbow = Spot(1.8f, 0f), wrist = Spot(2.3f, -0.04f),
        hip = Spot(0.76f, 0.86f), knee = Spot(0.86f, 0f), ankle = Spot(0f, 0f), toe = Spot(0f, -0.04f),
    )
    val sitting = Figure(
        ear = Spot(0.3f, 1.9f), shoulder = Spot(0.2f, 1.36f), elbow = Spot(0.36f, 0.86f), wrist = Spot(0.72f, 0.5f),
        hip = Spot(0.1f, 0.36f), knee = Spot(0.86f, 0f), ankle = Spot(0f, 0f), toe = Spot(0f, -0.04f),
    )

    /** A ruku with the shoulders [tilt] degrees above level with the hips, the legs straight and the hands at the knees. */
    fun ruku(tilt: Float = 0f): Figure {
        val angle = Math.toRadians(tilt.toDouble())
        val hip = Spot(-0.1f, 1.66f)
        val shoulder = Spot(hip.x + cos(angle).toFloat(), hip.y + sin(angle).toFloat())
        val wrist = Spot(0.1f, 0.92f)
        return Figure(
            ear = Spot(shoulder.x + 0.54f * cos(angle).toFloat(), shoulder.y + 0.54f * sin(angle).toFloat()),
            shoulder = shoulder,
            elbow = Spot((shoulder.x + wrist.x) / 2 + 0.04f, (shoulder.y + wrist.y) / 2 - 0.04f),
            wrist = wrist,
            hip = hip, knee = Spot(0f, 0.83f), ankle = Spot(0f, 0f), toe = Spot(0.42f, -0.04f),
        )
    }

    val ruku = ruku()

    /** Standing with a hand up beside the head, as in the opening takbir. */
    val takbir = standing.copy(elbow = Spot(0.5f, 2.5f), wrist = Spot(0.54f, 3.12f))
}

/**
 * The parts of a prayer, each with a pictogram of its own. Four of them are a position
 * with a mark beside it, since the position alone doesn't tell them apart: the standing
 * is where the Fatiha is said and the tashahhud is said sitting, so each has a speech
 * bubble at the head, the tashahhud with a finger pointing as well; the rising from ruku
 * is standing with an arrow up; and the salam is sitting with the head's two turns
 * either side of it.
 */
internal enum class Sign { TAKBIR, QIYAM, RUKU, ITIDAL, SUJUD, JALSA, TASHAHHUD, SALAM }

private fun Sign.figure(): Figure = when (this) {
    Sign.TAKBIR -> Positions.takbir
    Sign.QIYAM, Sign.ITIDAL -> Positions.standing
    Sign.RUKU -> Positions.ruku
    Sign.SUJUD -> Positions.sujud
    Sign.JALSA, Sign.TASHAHHUD, Sign.SALAM -> Positions.sitting
}

/** How far a sign reaches behind its ankle and in front of it, its mark included, in lengths of the torso. */
private fun Sign.reach(): Pair<Float, Float> {
    val (behind, ahead) = figure().reach()
    return when (this) {
        Sign.QIYAM -> behind to 1.6f
        Sign.ITIDAL -> behind to 1.16f
        Sign.TASHAHHUD -> behind to 1.84f
        Sign.SALAM -> -0.56f to ahead
        else -> behind to ahead
    }
}

/** How high a sign stands above its ankle, in lengths of the torso. */
private fun Sign.tall(): Float = when (this) {
    Sign.TAKBIR, Sign.QIYAM, Sign.ITIDAL -> 3.55f
    Sign.RUKU -> 1.96f
    Sign.SUJUD -> 1.05f
    Sign.JALSA, Sign.TASHAHHUD, Sign.SALAM -> 2.24f
}

/**
 * A part of the prayer as its pictogram, with the mark that tells it from the others in the same position.
 *
 * @param dots the colour of three dots in the speech bubble, where it has one: the lips are seen moving
 */
internal fun DrawScope.sign(sign: Sign, place: (Spot) -> Offset, unit: Float, color: Color, dots: Color? = null) {
    pictogram(sign.figure(), place, unit, color)
    fun stroke(width: Float, vararg spots: Spot) {
        val path = Path()
        spots.forEachIndexed { index, spot ->
            val at = place(spot)
            if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
        }
        drawPath(path, color, style = Stroke(width * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    // What is said, as a speech bubble in front of the head: one shape, its tail toward the mouth.
    fun bubble(left: Float, bottom: Float) {
        val right = left + 0.88f
        val top = bottom + 0.58f
        val round = 0.2f
        val path = Path()
        fun move(x: Float, y: Float) = place(Spot(x, y)).let { path.moveTo(it.x, it.y) }
        fun line(x: Float, y: Float) = place(Spot(x, y)).let { path.lineTo(it.x, it.y) }
        fun corner(x: Float, y: Float, toX: Float, toY: Float) {
            val at = place(Spot(x, y))
            val to = place(Spot(toX, toY))
            path.quadraticBezierTo(at.x, at.y, to.x, to.y)
        }
        move(left + round, top)
        line(right - round, top)
        corner(right, top, right, top - round)
        line(right, bottom + round)
        corner(right, bottom, right - round, bottom)
        line(left + 0.5f, bottom)
        line(left - 0.12f, bottom - 0.28f)
        line(left, bottom + round)
        line(left, top - round)
        corner(left, top, left + round, top)
        path.close()
        drawPath(path, color)
        if (dots != null) {
            for (dot in 0..2) drawCircle(dots, radius = 0.075f * unit, center = place(Spot(left + 0.22f + dot * 0.22f, bottom + 0.29f)))
        }
    }
    when (sign) {
        Sign.QIYAM -> bubble(0.62f, 2.94f)
        Sign.ITIDAL -> {
            stroke(0.15f, Spot(0.82f, 1.45f), Spot(0.82f, 2.86f))
            stroke(0.15f, Spot(0.56f, 2.58f), Spot(0.82f, 2.86f), Spot(1.08f, 2.58f))
        }
        Sign.TASHAHHUD -> {
            stroke(0.13f, Spot(0.8f, 0.56f), Spot(1.22f, 0.74f))
            bubble(0.86f, 1.64f)
        }
        Sign.SALAM -> {
            stroke(0.13f, Spot(-0.26f, 2.14f), Spot(-0.47f, 1.93f), Spot(-0.26f, 1.72f))
            stroke(0.13f, Spot(0.88f, 2.14f), Spot(1.09f, 1.93f), Spot(0.88f, 1.72f))
        }
        else -> Unit
    }
}

/** One part of the prayer as a small picture beside its name. */
@Composable
internal fun PartIcon(sign: Sign, color: Color, modifier: Modifier = Modifier) {
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val (behind, ahead) = sign.reach()
        val tall = sign.tall() + FLOOR
        val unit = min(size.width / (ahead - behind), size.height / tall)
        val left = (size.width - (ahead - behind) * unit) / 2
        val bottom = (size.height + tall * unit) / 2
        sign(
            sign,
            { spot ->
                val x = left + (spot.x - behind) * unit
                Offset(if (mirrored) size.width - x else x, bottom - (spot.y + FLOOR) * unit)
            },
            unit, color,
        )
    }
}

/** Where the floor is under a pictogram, below its ankle, in lengths of the torso. */
private const val FLOOR = 0.17f

/** How tall the line between two rakaat stands on the carousel's floor, in lengths of the middle figure's torso. */
private const val WALL = 3.2f

/**
 * A body as a pictogram, the kind a sign carries: every limb a solid bar with round ends,
 * and the head a disc standing clear of the shoulders.
 *
 * @param place where a joint lands on the canvas
 * @param unit a torso's length on the canvas
 */
internal fun DrawScope.pictogram(figure: Figure, place: (Spot) -> Offset, unit: Float, color: Color) {
    fun limb(width: Float, vararg joints: Spot) {
        for (i in 0 until joints.size - 1) {
            drawLine(color, place(joints[i]), place(joints[i + 1]), strokeWidth = width * unit, cap = StrokeCap.Round)
        }
    }
    limb(0.2f, figure.shoulder, figure.elbow, figure.wrist)
    limb(0.2f, figure.ankle, figure.toe)
    limb(0.33f, figure.hip, figure.knee, figure.ankle)
    limb(0.36f, figure.hip, figure.shoulder)
    // The head keeps its distance from the shoulders whatever a measured body's neck did.
    val reach = hypot(figure.ear.x - figure.shoulder.x, figure.ear.y - figure.shoulder.y).coerceAtLeast(0.01f)
    val head = Spot(
        figure.shoulder.x + (figure.ear.x - figure.shoulder.x) / reach * 0.58f,
        figure.shoulder.y + (figure.ear.y - figure.shoulder.y) / reach * 0.58f,
    )
    drawCircle(color, radius = 0.29f * unit, center = place(head))
}

/** How far a pictogram reaches behind its ankle and in front of it, in lengths of the torso. */
private fun Figure.reach(): Pair<Float, Float> = (joints.minOf { it.x } - 0.3f) to (joints.maxOf { it.x } + 0.42f)

/** Where a step of the rakaa stands: seen, not seen in a rakaa that is over, or still to come. */
internal enum class Mark { SEEN, MISSED, WAITING }

/**
 * A part of the prayer on the carousel, and how it stands.
 *
 * @param opens whether a new rakaa begins with it, the one before it being over
 */
internal data class Slide(val sign: Sign, val mark: Mark, val opens: Boolean = false)

/**
 * The carousel as it stands at one moment. [turn] is different for every part of every
 * rakaa, and [rakaa] is the number of the rakaa the part in the middle belongs to.
 */
private data class Trio(val before: Slide?, val now: Slide, val after: Slide?, val turn: Any, val rakaa: Int = 0)

/** A part as it stands in the row at one instant: whose rakaa it is, how large, how solid, and whether it is still to come. */
private class Placed(val rakaa: Int, val weight: Float, val show: Float, val coming: Boolean)

/**
 * The prayer as it is being made, three parts at a time standing on one floor: the part
 * the body is in, large in the middle; the one before it, small on the side the row
 * began from, white if it was seen and amber if it was passed without being seen; and
 * the one that comes next, small and fainter on the other side, where it is known, and
 * brighter as the pictures come to show it. When
 * the body moves on the row moves one place along: what was in the middle goes small to
 * the side, what was next comes to the middle, and what was before leaves. They are drawn
 * to one scale, so the row goes down and up the way the body does. Runs the other way in
 * Arabic.
 *
 * Where the end of one rakaa and the start of the next stand side by side, an upright
 * line on the floor parts them, and goes along with the two as the row moves.
 *
 * Parts that have no place at that point of the prayer aren't in the row at all: the
 * takbir is only ever before the first standing, and the tashahhud and the salam are only
 * there where they are made.
 *
 * Over the row stands the number of the rakaa its parts belong to, counted from 1, as
 * large as the room over the figures allows. Where two rakaat meet at the line there are
 * two numbers, each over its own side of it: the one whose part is in the middle large,
 * the other small, and they go along with their parts as the row moves, changing size as
 * the parts under them do.
 *
 * @param rakaa the number of the rakaa the part in the middle belongs to; 0 draws no number
 * @param label that number as it is written
 * @param figures how much of the height, from the floor up, the figures have; the numbers
 *   have what is over it. Unspecified gives the figures all of it
 * @param dim whether the numbers are drawn faint, as when the body is out of sight
 * @param speaking whether the lips are seen moving: the bubble of the part in the middle, where it has one, gets three dots
 * @param nearing how far the pictures have come to showing the part that comes next, 0 to 1
 */
@Composable
internal fun Carousel(
    before: Slide?,
    now: Slide,
    after: Slide?,
    turn: Any,
    modifier: Modifier = Modifier,
    rakaa: Int = 0,
    label: (Int) -> String = { it.toString() },
    figures: Dp = Dp.Unspecified,
    dim: Boolean = false,
    speaking: Boolean = false,
    nearing: Float = 0f,
) {
    val tones = LocalTones.current
    val faint = lerp(tones.field, tones.onField, 0.26f)
    // A part still to come: fainter than one that has been seen, and still a figure from across the room.
    val coming = lerp(tones.field, tones.onField, 0.46f)
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val face = LocalFontFamilyResolver.current.resolve(Readex, FontWeight.Bold).value as? android.graphics.Typeface
    val asked = Trio(before, now, after, turn, rakaa)
    // What is on show, and what it is moving on from while it does.
    var shown by remember { mutableStateOf(asked) }
    var from by remember { mutableStateOf<Trio?>(null) }
    val along = remember { Animatable(1f) }
    LaunchedEffect(turn) {
        if (shown.turn == turn) return@LaunchedEffect
        along.snapTo(0f)
        from = shown
        shown = asked
        along.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        from = null
    }
    // A part can change how it stands without the row moving.
    SideEffect { if (shown.turn == turn && shown != asked) shown = asked }

    Canvas(modifier) {
        val line = 3.dp.toPx()
        val floor = size.height - line / 2
        // What the figures have of the height; the numbers have the rest, over them.
        val room = if (figures.isSpecified) min(figures.toPx(), size.height) else size.height
        // A torso's length for the part in the middle: the tallest fits the height, and
        // the widest three fit the width.
        val unit = min((room - line) / (3.55f + FLOOR), size.width / 8.4f)
        drawLine(faint, Offset(0f, floor), Offset(size.width, floor), strokeWidth = line)

        // What one pass over the row has put in it, for the numbers that go over it: the
        // parts, and the line between two rakaat with where it stands, before any mirroring.
        val placed = mutableListOf<Placed>()
        var wall = -1f
        var walled = 0f

        fun tone(mark: Mark) = when (mark) {
            Mark.SEEN -> tones.onField
            Mark.MISSED -> tones.signal
            Mark.WAITING -> coming
        }
        // The places along the row: off the leading end, before, now, after, off the other end.
        val middles = floatArrayOf(-0.16f, 0.16f, 0.5f, 0.84f, 1.16f)
        val sizes = floatArrayOf(0.4f, 0.52f, 1f, 0.52f, 0.4f)
        fun along(values: FloatArray, place: Float): Float {
            val low = place.toInt().coerceIn(0, 3)
            return values[low] + (values[low + 1] - values[low]) * (place - low)
        }
        fun draw(sign: Sign, place: Float, color: Color, show: Float, rakaa: Int = 0, ahead: Boolean = false, dots: Boolean = false) {
            if (show <= 0f) return
            if (rakaa > 0) placed += Placed(rakaa, along(sizes, place), show.coerceIn(0f, 1f), ahead)
            val middle = along(middles, place) * size.width
            val scaled = unit * along(sizes, place)
            val (behind, ahead) = sign.reach()
            val ankle = middle - (behind + ahead) / 2 * scaled
            sign(
                sign,
                { spot ->
                    val x = ankle + spot.x * scaled
                    Offset(if (mirrored) size.width - x else x, floor - line / 2 - (spot.y + FLOOR) * scaled)
                },
                scaled, color.copy(alpha = color.alpha * show.coerceIn(0f, 1f)),
                dots = if (dots) tones.field.copy(alpha = show.coerceIn(0f, 1f)) else null,
            )
        }
        // The line between the last part of one rakaa and the first of the next: half way
        // from the one's edge to the other's, and nearly as tall as the figure in the middle.
        fun part(ending: Sign, place: Float, opening: Slide, show: Float) {
            if (!opening.opens || show <= 0f) return
            val (behind, ahead) = ending.reach()
            val (back, front) = opening.sign.reach()
            val right = along(middles, place) * size.width + (ahead - behind) / 2 * unit * along(sizes, place)
            val left = along(middles, place + 1) * size.width - (front - back) / 2 * unit * along(sizes, place + 1)
            wall = (right + left) / 2
            walled = show.coerceIn(0f, 1f)
            val x = wall.let { if (mirrored) size.width - it else it }
            // Much heavier than the floor it stands on, so that it is seen from where the prayer is made.
            val wide = line * 2.5f
            drawLine(
                lerp(tones.field, tones.onField, 0.72f).copy(alpha = show.coerceIn(0f, 1f)),
                // Its round foot ends where the floor's line does.
                Offset(x, floor + line / 2 - wide / 2), Offset(x, floor - WALL * unit),
                strokeWidth = wide, cap = StrokeCap.Round,
            )
        }
        // The rakaa a part standing before or after the middle one belongs to.
        fun earlier(trio: Trio) = if (trio.rakaa > 0 && trio.now.opens) trio.rakaa - 1 else trio.rakaa
        fun later(trio: Trio, after: Slide) = if (trio.rakaa > 0 && after.opens) trio.rakaa + 1 else trio.rakaa

        /**
         * The numbers over what the last pass drew, and the pass is forgotten. One rakaa in
         * the row has its number in the middle. Two have the line between them: each number
         * is in the middle of its own side, as large as its largest part is to the others.
         */
        fun numbers() {
            val above = size.height - room
            val groups = placed.groupBy { it.rakaa }.toSortedMap()
            val split = wall
            val strength = if (groups.size > 1 && split >= 0f) walled else 0f
            placed.clear()
            wall = -1f
            walled = 0f
            if (above < 24.dp.toPx() || face == null) return
            val heaviest = groups.values.maxOfOrNull { parts -> parts.maxOf { it.weight } } ?: return
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = face }
            val ink = android.graphics.Rect()
            val foot = above - 6.dp.toPx()
            groups.entries.forEachIndexed { index, (rakaa, parts) ->
                val weight = parts.maxOf { it.weight }
                val lead = weight >= heaviest
                // How far it is the rakaa of the part in the middle: 1 there, 0 at the side.
                val main = ((weight - 0.52f) / 0.48f).coerceIn(0f, 1f)
                // Its side of the line, or the whole row while the line isn't there.
                val low = index == 0
                val from = if (groups.size > 1 && !low) split else 0f
                val to = if (groups.size > 1 && low) split else size.width
                val own = (from + to) / 2
                val middle = if (lead) size.width / 2 + (own - size.width / 2) * strength else own
                val wide = if (lead) size.width + ((to - from) - size.width) * strength else to - from
                val text = label(rakaa)
                paint.textSize = 1000f
                paint.getTextBounds(text, 0, text.length, ink)
                if (ink.width() <= 0 || ink.height() <= 0) return@forEachIndexed
                val tall = (foot - 8.dp.toPx()) * (0.46f + 0.54f * main)
                paint.textSize = 1000f * min(tall / ink.height(), wide * 0.84f / ink.width())
                paint.getTextBounds(text, 0, text.length, ink)
                val quiet = if (dim || parts.all { it.coming }) faint else lerp(tones.field, tones.onField, 0.5f)
                val shown = parts.maxOf { it.show } * (if (lead) 1f else strength)
                paint.color = lerp(quiet, if (dim) faint else tones.onField, main).let { it.copy(alpha = it.alpha * shown) }.toArgb()
                val x = if (mirrored) size.width - middle else middle
                drawContext.canvas.nativeCanvas.drawText(text, x - ink.width() / 2f - ink.left, foot - ink.bottom, paint)
            }
        }

        fun still(trio: Trio, show: Float) {
            trio.before?.let {
                draw(it.sign, 1f, tone(it.mark), show, earlier(trio))
                part(it.sign, 1f, trio.now, show)
            }
            trio.after?.let {
                // Only what is on show now is what the pictures are coming to.
                val tone = if (trio === shown) lerp(coming, tones.onField, nearing.coerceIn(0f, 1f) * 0.7f) else coming
                draw(it.sign, 3f, tone, show, later(trio, it), ahead = true)
                part(trio.now.sign, 2f, it, show)
            }
            draw(trio.now.sign, 2f, tone(trio.now.mark), show, trio.rakaa, dots = speaking && trio === shown)
            numbers()
        }

        val old = from
        val t = along.value
        when {
            old == null || t >= 1f -> still(shown, 1f)
            // One place along: each part goes to the place of the one before it.
            old.now.sign == shown.before?.sign -> {
                // Three rakaat are never in the row at once, so there is one line at most.
                old.before?.let {
                    draw(it.sign, 1f - t, tone(it.mark), 1f - t, earlier(old))
                    part(it.sign, 1f - t, old.now, 1f - t)
                }
                draw(old.now.sign, 2f - t, lerp(tone(old.now.mark), tone(shown.before!!.mark), t), 1f, earlier(shown))
                shown.after?.let {
                    draw(it.sign, 4f - t, coming, t, later(shown, it), ahead = true)
                    part(shown.now.sign, 3f - t, it, t)
                }
                // What comes to the middle was standing there waiting, unless something else was thought to be next.
                val expected = old.after?.sign == shown.now.sign
                if (!expected) old.after?.let { draw(it.sign, 3f, coming, 1f - t) }
                draw(shown.now.sign, 3f - t, lerp(coming, tone(shown.now.mark), t), if (expected) 1f else t, shown.rakaa, dots = speaking)
                part(old.now.sign, 2f - t, shown.now, if (expected && old.after?.opens == true) 1f else t)
                numbers()
            }
            // Anything else: the one gives way to the other where it stands.
            else -> {
                still(old, 1f - t)
                still(shown, t)
            }
        }
    }
}

/**
 * A number as large as its room allows, in the middle of it: as tall as the room, or as
 * wide as most of it, whichever comes first. Drawn as the numbers over the row are.
 */
@Composable
internal fun Numeral(text: String, color: Color, modifier: Modifier = Modifier) {
    val face = LocalFontFamilyResolver.current.resolve(Readex, FontWeight.Bold).value as? android.graphics.Typeface
    Canvas(modifier) {
        if (face == null || text.isEmpty()) return@Canvas
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = face }
        val ink = android.graphics.Rect()
        paint.textSize = 1000f
        paint.getTextBounds(text, 0, text.length, ink)
        if (ink.width() <= 0 || ink.height() <= 0) return@Canvas
        paint.textSize = 1000f * min(size.height / ink.height(), size.width * 0.84f / ink.width())
        paint.getTextBounds(text, 0, text.length, ink)
        paint.color = color.toArgb()
        drawContext.canvas.nativeCanvas.drawText(text, (size.width - ink.width()) / 2f - ink.left, (size.height + ink.height()) / 2f - ink.bottom, paint)
    }
}

/**
 * Where the phone goes: stood up in front of the prayer, about waist high, its screen
 * toward it, far enough back to take in the whole body. Drawn as a sign would show it,
 * from the side, with what the camera takes in as two dashed lines. Runs the other way
 * in Arabic.
 *
 * @param steps how far apart the two are, written under the floor between them
 */
@Composable
internal fun Placement(steps: String, description: String, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    val faint = lerp(tones.field, tones.onField, 0.4f)
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelMedium.copy(color = tones.onField)
    Canvas(modifier.semantics { contentDescription = description }) {
        val text = measurer.measure(steps, label)
        val below = text.size.height + 14.dp.toPx()
        // The body stands 3.5 torsos tall; the phone is 6.2 torsos in front of it.
        val span = 6.2f
        val unit = min(size.width / (span + 1.4f), (size.height - below) / (3.5f + FLOOR + 0.1f))
        val floor = size.height - below
        val left = (size.width - (span + 1.4f) * unit) / 2 + 0.5f * unit
        fun at(x: Float, y: Float): Offset {
            val across = left + x * unit
            return Offset(if (mirrored) size.width - across else across, floor - y * unit)
        }

        drawLine(faint, Offset(0f, floor), Offset(size.width, floor), strokeWidth = 3.dp.toPx())

        // A shelf at the height of the waist, and the phone leant back on it, screen toward the body.
        val shelf = 1.7f
        drawLine(tones.onField, at(-0.3f, shelf), at(0.55f, shelf), strokeWidth = 0.1f * unit, cap = StrokeCap.Round)
        drawLine(tones.onField, at(0.12f, shelf), at(0.12f, 0.05f), strokeWidth = 0.1f * unit, cap = StrokeCap.Round)
        val foot = at(0.3f, shelf + 0.14f)
        val top = at(0.12f, shelf + 0.84f)
        drawLine(tones.onField, foot, top, strokeWidth = 0.2f * unit, cap = StrokeCap.Round)

        // What its camera takes in: from over the head to under the feet.
        val lens = at(0.3f, shelf + 0.62f)
        val dashes = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx()))
        drawLine(faint, lens, at(span + 0.05f, 3.6f), strokeWidth = 2.dp.toPx(), pathEffect = dashes)
        drawLine(faint, lens, at(span + 0.05f, 0f), strokeWidth = 2.dp.toPx(), pathEffect = dashes)

        // The body, facing the phone.
        pictogram(Positions.standing, { at(span - it.x, it.y + FLOOR) }, unit, tones.onField)

        // How far apart, as a measure under the floor.
        val y = floor + 12.dp.toPx()
        val from = at(0.12f, 0f).x
        val to = at(span, 0f).x
        val tick = 5.dp.toPx()
        drawLine(tones.onField, Offset(from, y), Offset(to, y), strokeWidth = 1.5.dp.toPx())
        drawLine(tones.onField, Offset(from, y - tick), Offset(from, y + tick), strokeWidth = 1.5.dp.toPx())
        drawLine(tones.onField, Offset(to, y - tick), Offset(to, y + tick), strokeWidth = 1.5.dp.toPx())
        val middle = (from + to) / 2
        val pad = 8.dp.toPx()
        drawRect(
            tones.field,
            topLeft = Offset(middle - text.size.width / 2 - pad, y - text.size.height / 2),
            size = Size(text.size.width + 2 * pad, text.size.height.toFloat()),
        )
        drawText(text, topLeft = Offset(middle - text.size.width / 2, y - text.size.height / 2))
    }
}

/**
 * A ruku as it was read: the body from the side on a floor, a dashed line where level is,
 * and, when the back is far enough off it to be noted, the angle between the two filled
 * in amber. Seen from the side it is the body as the camera had it. From the front there
 * is no side to draw, so it is a body posed with its back at the angle that was worked out.
 *
 * @param off whether the back is to be noted
 */
@Composable
internal fun RukuDrawing(ruku: Ruku, off: Boolean, description: String, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    val ink = MaterialTheme.colorScheme.onBackground
    val quiet = MaterialTheme.colorScheme.outline
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tilt = ruku.tilt ?: 0f
    val figure = ruku.figure ?: Positions.ruku(tilt)

    Canvas(modifier.semantics { contentDescription = description }) {
        // The same window for every ruku, so one can be compared with the next; wider or
        // taller only when a body doesn't fit it.
        val minX = min(-0.75f, figure.hip.x - 0.5f)
        val maxX = max(2.25f, figure.ear.x + 0.45f)
        val maxY = max(2.75f, figure.ear.y + 0.45f)
        val line = 2.dp.toPx()
        val unit = min(size.width / (maxX - minX), (size.height - line) / (maxY + FLOOR))
        val left = (size.width - (maxX - minX) * unit) / 2
        val floor = size.height - line / 2
        val place: (Spot) -> Offset = {
            val x = left + (it.x - minX) * unit
            Offset(if (mirrored) size.width - x else x, floor - line / 2 - (it.y + FLOOR) * unit)
        }
        drawLine(quiet, Offset(0f, floor), Offset(size.width, floor), strokeWidth = line)

        val hip = place(figure.hip)
        val ahead = if (mirrored) -1f else 1f
        if (off) {
            // From level round to the back, as a solid wedge behind the body.
            val reach = 1.5f * unit
            val start = if (mirrored) 180f else 0f
            val sweep = if (mirrored) tilt else -tilt
            drawArc(tones.signal, start, sweep, useCenter = true, topLeft = hip - Offset(reach, reach), size = Size(reach * 2, reach * 2))
        }
        drawLine(
            quiet, hip, Offset(hip.x + ahead * 1.95f * unit, hip.y),
            strokeWidth = line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        )
        pictogram(figure, place, unit, ink)
    }
}

/** How high the body is in each position, as a share of standing. */
private fun Posture.height(): Float = when (this) {
    Posture.STANDING -> 1f
    Posture.BOWING -> 0.6f
    Posture.SITTING -> 0.42f
    Posture.PROSTRATING -> 0.14f
    Posture.MOVING -> 0f
}

/**
 * A prayer along the time it took: how high the body was from one moment to the next,
 * as a solid outline. Standing is the full height, the ruku a step down, the two sujud
 * the troughs with the sitting between them. A long standing is a wide plateau, a
 * hurried sujud a narrow notch. Each rakaa's number is under where it was. Runs the
 * other way in Arabic.
 *
 * @param mark how far along it, in milliseconds, an upright line is drawn in the colour
 *   kept for what is to be noted: where a part that wasn't seen would have been
 */
@Composable
internal fun CourseChart(
    course: List<Stretch>,
    numbers: (Int) -> String,
    description: String,
    modifier: Modifier = Modifier,
    mark: Long? = null,
) {
    val signal = LocalTones.current.signal
    val fill = MaterialTheme.colorScheme.primary
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.outlineVariant
    val page = MaterialTheme.colorScheme.background
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelMedium.copy(color = quiet)
    Canvas(modifier.semantics { contentDescription = description }) {
        val total = course.sumOf { it.ms }.toFloat()
        if (total <= 0f) return@Canvas
        val below = measurer.measure("0", label).size.height + 6.dp.toPx()
        val tall = size.height - below
        fun x(ms: Float): Float = (ms / total * size.width).let { if (mirrored) size.width - it else it }
        fun y(height: Float): Float = tall - height * tall

        // A stretch spent moving runs straight from the height before it to the height after.
        val heights = course.mapIndexed { index, stretch ->
            if (stretch.posture != Posture.MOVING) {
                stretch.posture.height()
            } else {
                null
            }
        }
        fun before(index: Int): Float = (index - 1 downTo 0).firstNotNullOfOrNull { heights[it] } ?: heights.firstNotNullOfOrNull { it } ?: 1f
        fun after(index: Int): Float = (index + 1 until course.size).firstNotNullOfOrNull { heights[it] } ?: before(index)

        val shape = Path()
        shape.moveTo(x(0f), y(0f))
        var at = 0f
        course.forEachIndexed { index, stretch ->
            val height = heights[index]
            if (height != null) {
                shape.lineTo(x(at), y(height))
                shape.lineTo(x(at + stretch.ms), y(height))
            } else {
                shape.lineTo(x(at), y(before(index)))
                shape.lineTo(x(at + stretch.ms), y(after(index)))
            }
            at += stretch.ms
        }
        shape.lineTo(x(total), y(0f))
        shape.close()
        drawPath(shape, fill)
        drawLine(line, Offset(0f, tall), Offset(size.width, tall), strokeWidth = 1.dp.toPx())

        // Each rakaa: a cut where it begins, and its number under its middle.
        at = 0f
        var number = 0
        var began = 0f
        fun name(until: Float) {
            if (number == 0) return
            val text = measurer.measure(numbers(number), label)
            val middle = (x(began) + x(until)) / 2
            if (abs(x(until) - x(began)) >= text.size.width) {
                drawText(text, topLeft = Offset(middle - text.size.width / 2, tall + 6.dp.toPx()))
            }
        }
        course.forEach { stretch ->
            if (stretch.rakaa != number) {
                name(at)
                number = stretch.rakaa
                began = at
                if (at > 0f) drawLine(page, Offset(x(at), 0f), Offset(x(at), tall), strokeWidth = 2.dp.toPx())
            }
            at += stretch.ms
        }
        name(at)

        if (mark != null) {
            val wide = 5.dp.toPx()
            val at = x(mark.toFloat().coerceIn(0f, total)).coerceIn(wide / 2, size.width - wide / 2)
            drawLine(signal, Offset(at, 0f), Offset(at, tall), strokeWidth = wide)
        }
    }
}

/** A part in a rakaa's row: its pictogram, and whether there is something to note about it. */
internal data class Part(val sign: Sign, val noted: Boolean)

/**
 * A rakaa as the row of its parts in the order they are made, standing on one floor line
 * and drawn to one scale, as the counting page shows them. A part with something to note
 * stands on a plate of the colour kept for that. Runs the other way in Arabic.
 */
@Composable
internal fun PartsRow(parts: List<Part>, description: String, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    val ink = MaterialTheme.colorScheme.onBackground
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.semantics { contentDescription = description }) {
        if (parts.isEmpty()) return@Canvas
        val rule = 2.dp.toPx()
        val floor = size.height - rule / 2
        val cell = size.width / parts.size
        val gap = 4.dp.toPx()
        val widest = parts.maxOf { part -> part.sign.reach().let { (behind, ahead) -> ahead - behind } }
        val unit = min((floor - 5.dp.toPx()) / (3.55f + FLOOR), (cell - gap - 6.dp.toPx()) / widest)
        parts.forEachIndexed { index, part ->
            val start = index * cell
            if (part.noted) {
                val left = if (mirrored) size.width - start - cell else start
                drawRoundRect(tones.signal, Offset(left + gap / 2, 0f), Size(cell - gap, floor), CornerRadius(4.dp.toPx()))
            }
            val (behind, ahead) = part.sign.reach()
            val ankle = start + cell / 2 - (behind + ahead) / 2 * unit
            sign(
                part.sign,
                { spot ->
                    val x = ankle + spot.x * unit
                    Offset(if (mirrored) size.width - x else x, floor - rule / 2 - (spot.y + FLOOR) * unit)
                },
                unit, if (part.noted) tones.onSignal else ink,
            )
        }
        drawLine(line, Offset(0f, floor), Offset(size.width, floor), strokeWidth = rule)
    }
}

/** The app's few icons, drawn as lines. */
internal object Icons {
    private fun lines(name: String, draw: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit, mirror: Boolean = false) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            path(
                stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = draw,
            )
        }.build()

    val Back = lines("Back", {
        moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
    }, mirror = true)

    val Delete = lines("Delete", {
        moveTo(5f, 7f); horizontalLineTo(19f)
        moveTo(10f, 7f); verticalLineTo(4.5f); horizontalLineTo(14f); verticalLineTo(7f)
        moveTo(7f, 7f); lineTo(8f, 20f); horizontalLineTo(16f); lineTo(17f, 7f)
        moveTo(10.5f, 11f); verticalLineTo(16f)
        moveTo(13.5f, 11f); verticalLineTo(16f)
    })

    val Flip = lines("Flip", {
        moveTo(5f, 10.5f); arcTo(7f, 7f, 0f, false, true, 18.5f, 8.5f)
        moveTo(18.5f, 4.5f); verticalLineTo(8.5f); horizontalLineTo(14.5f)
        moveTo(19f, 13.5f); arcTo(7f, 7f, 0f, false, true, 5.5f, 15.5f)
        moveTo(5.5f, 19.5f); verticalLineTo(15.5f); horizontalLineTo(9.5f)
    })
}
