package app.rakaat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.LayoutDirection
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
 * The parts of a prayer, each with a pictogram of its own. Three of them are a position
 * with a mark beside it, since the position alone doesn't tell them apart: the rising
 * from ruku is standing with an arrow up, the tashahhud is sitting with a finger
 * pointing, and the salam is sitting with the head's two turns either side of it.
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
        Sign.ITIDAL -> behind to 1.16f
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

/** A part of the prayer as its pictogram, with the mark that tells it from the others in the same position. */
internal fun DrawScope.sign(sign: Sign, place: (Spot) -> Offset, unit: Float, color: Color) {
    pictogram(sign.figure(), place, unit, color)
    fun stroke(width: Float, vararg spots: Spot) {
        val path = Path()
        spots.forEachIndexed { index, spot ->
            val at = place(spot)
            if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
        }
        drawPath(path, color, style = Stroke(width * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    when (sign) {
        Sign.ITIDAL -> {
            stroke(0.15f, Spot(0.82f, 1.45f), Spot(0.82f, 2.86f))
            stroke(0.15f, Spot(0.56f, 2.58f), Spot(0.82f, 2.86f), Spot(1.08f, 2.58f))
        }
        Sign.TASHAHHUD -> stroke(0.13f, Spot(0.8f, 0.56f), Spot(1.22f, 0.74f))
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

/** The prayer in the order it is made, a rakaa and what opens and closes it. */
internal val Course = listOf(
    Sign.TAKBIR, Sign.QIYAM, Sign.RUKU, Sign.ITIDAL, Sign.SUJUD, Sign.JALSA, Sign.SUJUD, Sign.TASHAHHUD, Sign.SALAM,
)

/**
 * The prayer in the order it is made, as pictograms standing on a floor: the takbir, the
 * standing, the ruku, the rising from it, a sujud, the sitting, the second sujud, the
 * tashahhud and the salam. They are drawn to one scale, so a row goes down and up the
 * way the body does. A part is white once the camera has seen it, amber when it was
 * passed without being seen, and faint until then. Where the box is tall enough for it
 * they stand in two rows, down to the first sujud and from there on, which makes them
 * larger. Runs the other way in Arabic.
 */
@Composable
internal fun StepsStrip(marks: List<Mark>, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    val faint = lerp(tones.field, tones.onField, 0.26f)
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val gap = 0.42f
        val line = 3.dp.toPx()
        fun wide(row: List<Sign>) = row.sumOf { (it.reach().second - it.reach().first).toDouble() }.toFloat() + gap * (row.size - 1)
        fun tall(row: List<Sign>) = row.maxOf { it.tall() } + FLOOR
        val one = listOf(Course)
        val two = listOf(Course.take(5), Course.drop(5))
        // Room between two rows, in lengths of the torso.
        val between = 0.5f
        val unitOne = min(size.width / wide(Course), (size.height - line) / tall(Course))
        val unitTwo = min(size.width / two.maxOf { wide(it) }, (size.height - 2 * line) / (two.sumOf { tall(it).toDouble() }.toFloat() + between))
        val rows = if (unitTwo > unitOne * 1.15f) two else one
        val unit = if (rows === two) unitTwo else unitOne

        var index = 0
        var top = size.height - rows.sumOf { tall(it).toDouble() }.toFloat() * unit - rows.size * line - (rows.size - 1) * between * unit
        rows.forEach { row ->
            val floor = top + tall(row) * unit + line / 2
            drawLine(faint, Offset(0f, floor), Offset(size.width, floor), strokeWidth = line)
            var at = 0f
            row.forEach { sign ->
                val (behind, ahead) = sign.reach()
                val ankle = at - behind * unit
                val color = when (marks.getOrElse(index) { Mark.WAITING }) {
                    Mark.SEEN -> tones.onField
                    Mark.MISSED -> tones.signal
                    Mark.WAITING -> faint
                }
                sign(
                    sign,
                    { spot ->
                        val x = ankle + spot.x * unit
                        Offset(if (mirrored) size.width - x else x, floor - line / 2 - (spot.y + FLOOR) * unit)
                    },
                    unit, color,
                )
                at += (ahead - behind + gap) * unit
                index++
            }
            top = floor + line / 2 + between * unit
        }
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
 * A number drawn as large as its box allows: the ink of its figures touches the box on
 * two sides and is centred on the other two. Text laid out the usual way leaves room
 * above and below for letters a numeral hasn't got, which here would cost a third of the size.
 */
@Composable
internal fun BigNumber(text: String, color: Color, modifier: Modifier = Modifier) {
    // The family's bold cut, as the phone itself would draw it.
    val face = LocalFontFamilyResolver.current.resolve(Readex, FontWeight.Bold).value as? android.graphics.Typeface
    Canvas(modifier) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            this.color = color.toArgb()
            textSize = 1000f
        }
        val ink = android.graphics.Rect()
        paint.getTextBounds(text, 0, text.length, ink)
        if (ink.width() <= 0 || ink.height() <= 0) return@Canvas
        paint.textSize = 1000f * min(size.width / ink.width(), size.height / ink.height())
        paint.getTextBounds(text, 0, text.length, ink)
        drawContext.canvas.nativeCanvas.drawText(
            text,
            (size.width - ink.width()) / 2 - ink.left,
            (size.height - ink.height()) / 2 - ink.top,
            paint,
        )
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
 */
@Composable
internal fun CourseChart(course: List<Stretch>, numbers: (Int) -> String, description: String, modifier: Modifier = Modifier) {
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
