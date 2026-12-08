package app.rakaat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import app.rakaat.R
import app.rakaat.core.Check
import app.rakaat.core.Figure
import app.rakaat.core.Note
import app.rakaat.core.Posture
import app.rakaat.core.Ruku
import app.rakaat.core.Spot
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The four positions as the app draws them: a body from the side, in lengths of its torso. */
internal object Positions {
    val standing = Figure(
        ear = Spot(0.07f, 3.07f), shoulder = Spot(0f, 2.66f), elbow = Spot(0.03f, 2.03f), wrist = Spot(0.1f, 1.5f),
        hip = Spot(0f, 1.66f), knee = Spot(0f, 0.83f), ankle = Spot(0f, 0f), toe = Spot(0.41f, -0.1f),
    )
    val ruku = Figure(
        ear = Spot(1.3f, 1.64f), shoulder = Spot(0.9f, 1.66f), elbow = Spot(0.48f, 1.25f), wrist = Spot(0.07f, 0.9f),
        hip = Spot(-0.1f, 1.66f), knee = Spot(0f, 0.83f), ankle = Spot(0f, 0f), toe = Spot(0.41f, -0.1f),
    )
    val sujud = Figure(
        ear = Spot(2f, 0.1f), shoulder = Spot(1.62f, 0.36f), elbow = Spot(1.72f, -0.02f), wrist = Spot(2.1f, -0.08f),
        hip = Spot(0.76f, 0.83f), knee = Spot(0.83f, 0f), ankle = Spot(0f, 0f), toe = Spot(0f, -0.1f),
    )
    val sitting = Figure(
        ear = Spot(0.24f, 1.76f), shoulder = Spot(0.17f, 1.34f), elbow = Spot(0.34f, 0.83f), wrist = Spot(0.69f, 0.41f),
        hip = Spot(0.1f, 0.34f), knee = Spot(0.83f, 0f), ankle = Spot(0f, 0f), toe = Spot(0f, -0.1f),
    )

    fun of(posture: Posture): Figure = when (posture) {
        Posture.BOWING -> ruku
        Posture.PROSTRATING -> sujud
        Posture.SITTING -> sitting
        else -> standing
    }
}

/**
 * A body as a pictogram: round-ended strokes and a dot for the head.
 *
 * @param place where a joint lands on the canvas
 * @param unit a torso's length on the canvas
 */
internal fun DrawScope.figure(
    figure: Figure,
    place: (Spot) -> Offset,
    unit: Float,
    body: Color,
    back: Color = body,
    legs: Color = body,
    arm: Color = body,
    head: Color = body,
) {
    val thick = 0.17f * unit
    val thin = 0.1f * unit
    fun limb(color: Color, width: Float, vararg joints: Spot) {
        for (i in 0 until joints.size - 1) {
            drawLine(color, place(joints[i]), place(joints[i + 1]), strokeWidth = width, cap = StrokeCap.Round)
        }
    }
    limb(arm, thin, figure.shoulder, figure.elbow, figure.wrist)
    limb(legs, thick, figure.hip, figure.knee, figure.ankle)
    limb(legs, thin, figure.ankle, figure.toe)
    limb(back, thick, figure.hip, figure.shoulder)
    limb(head, thin, figure.shoulder, figure.ear)
    drawCircle(head, radius = 0.21f * unit, center = place(figure.ear))
}

/**
 * The four positions of a rakaa in a row on one floor, the ruku with its level line: what
 * the app watches for, and the side it has to watch from. Runs the other way in Arabic.
 */
@Composable
internal fun PositionsStrip(body: Color, level: Color, floor: Color, description: String, modifier: Modifier = Modifier) {
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.semantics { contentDescription = description }) {
        // Ankles at these places along a floor 8.1 torsos long; the tallest figure is 3.3.
        val unit = min(size.width / 8.1f, size.height / 3.6f)
        val left = (size.width - 8.1f * unit) / 2
        val ground = size.height - 0.3f * unit
        scale(if (mirrored) -1f else 1f, 1f) {
            drawLine(floor, Offset(0f, ground + 0.16f * unit), Offset(size.width, ground + 0.16f * unit), strokeWidth = 1.5.dp.toPx())
            fun at(ankle: Float): (Spot) -> Offset = { Offset(left + (ankle + it.x) * unit, ground - it.y * unit) }
            figure(Positions.standing, at(0.25f), unit, body)
            val ruku = at(1.6f)
            val hip = ruku(Positions.ruku.hip)
            drawLine(
                level, Offset(hip.x - 0.35f * unit, hip.y - 0.42f * unit), Offset(hip.x + 1.75f * unit, hip.y - 0.42f * unit),
                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
            )
            figure(Positions.ruku, ruku, unit, body, back = level)
            figure(Positions.sujud, at(3.85f), unit, body)
            figure(Positions.sitting, at(6.8f), unit, body)
        }
    }
}

/** One position as a small sign. */
@Composable
internal fun PositionSign(posture: Posture, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val figure = Positions.of(posture)
        val wide = figure.joints.maxOf { it.x } + 0.5f
        val unit = min(size.width / (wide + 0.4f), size.height / 3.6f)
        val left = (size.width - (wide + 0.4f) * unit) / 2 + 0.4f * unit
        figure(figure, { Offset(left + it.x * unit, size.height - 0.2f * unit - it.y * unit) }, unit, color)
    }
}

/**
 * A number drawn as large as its box allows: the ink of its figures touches the box on
 * two sides and is centred on the other two. Text laid out the usual way leaves room
 * above and below for letters a numeral hasn't got, which here would cost a third of the size.
 */
@Composable
internal fun BigNumber(text: String, color: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val face = remember { ResourcesCompat.getFont(context, R.font.barlow_condensed_semibold) }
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
 * A ruku as it was measured, drawn the way a posture chart is: the body from the side on
 * squared paper, a dashed line where level is, and the angle between the two filled in
 * and numbered when the back is off it. Whatever a note was made about is in the note's colour.
 *
 * @param small without the squares and the number, for a row of them
 */
@Composable
internal fun RukuChart(ruku: Ruku, notes: List<Note>, description: String, modifier: Modifier = Modifier, small: Boolean = false) {
    val tones = LocalTones.current
    val ink = MaterialTheme.colorScheme.onSurface
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val number = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = tones.fault)
    val degrees = stringResource(R.string.degrees, abs(ruku.tilt).roundToInt())
    fun off(check: Check) = notes.any { it.check == check && it.fault }
    val backOff = off(Check.BACK)

    Canvas(modifier.semantics { contentDescription = description }) {
        val figure = ruku.figure
        // The same window for every ruku, so one can be compared with the next; wider or
        // taller only when a body doesn't fit it.
        val minX = min(-0.9f, figure.hip.x - 0.6f)
        val maxX = max(2.3f, figure.ear.x + 0.5f)
        val minY = -0.3f
        val maxY = max(2.7f, figure.ear.y + 0.45f)
        val unit = min(size.width / (maxX - minX), size.height / (maxY - minY))
        val left = (size.width - (maxX - minX) * unit) / 2
        val bottom = size.height - (size.height - (maxY - minY) * unit) / 2
        val place: (Spot) -> Offset = { Offset(left + (it.x - minX) * unit, bottom - (it.y - minY) * unit) }
        val floor = place(Spot(0f, -0.12f)).y
        val hip = place(figure.hip)

        if (!small) {
            val square = unit / 2
            var x = place(Spot(0f, 0f)).x % square
            while (x < size.width) {
                drawLine(tones.grid, Offset(x, 0f), Offset(x, floor), strokeWidth = 1.dp.toPx())
                x += square
            }
            var y = floor - square
            while (y > 0f) {
                drawLine(tones.grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                y -= square
            }
        }
        drawLine(quiet, Offset(0f, floor), Offset(size.width, floor), strokeWidth = (if (small) 1f else 1.5f).dp.toPx())

        // The angle between level and the back.
        if (backOff) {
            val reach = 0.78f * unit
            val start = min(0f, -ruku.tilt)
            drawArc(tones.fault.copy(alpha = 0.26f), start, abs(ruku.tilt), useCenter = true, topLeft = hip - Offset(reach, reach), size = Size(reach * 2, reach * 2))
            drawArc(tones.fault, start, abs(ruku.tilt), useCenter = false, topLeft = hip - Offset(reach, reach), size = Size(reach * 2, reach * 2), style = Stroke(1.5.dp.toPx()))
            if (!small) {
                // The number stands just past the angle, on the side of level the body isn't.
                val text = measurer.measure(degrees, number)
                drawText(
                    text,
                    topLeft = Offset(
                        hip.x + reach + 0.24f * unit,
                        if (ruku.tilt > 0) hip.y + 0.08f * unit else hip.y - 0.08f * unit - text.size.height,
                    ),
                )
            }
        }
        drawLine(
            if (backOff) quiet else tones.good,
            Offset(hip.x - 0.45f * unit, hip.y), Offset(hip.x + 1.95f * unit, hip.y),
            strokeWidth = (if (small) 1.5f else 2f).dp.toPx(), cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
        )

        figure(
            figure, place, unit,
            body = ink,
            back = if (backOff) tones.fault else ink,
            legs = if (off(Check.KNEES)) tones.fault else ink,
            arm = if (off(Check.HANDS)) tones.fault else ink.copy(alpha = 0.55f),
            head = if (off(Check.HEAD)) tones.fault else ink,
        )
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
