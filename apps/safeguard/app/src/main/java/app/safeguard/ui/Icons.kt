package app.safeguard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** The app's icons. They are drawn here, line by line, so that no icon library has to ship with the app. */
enum class Glyph { CLOCK, APPS, GLOBE, WORDS, LOCK, UNLOCK, SHIELD, HOURGLASS, CLOSED, EYE, EYE_OFF, PLUS, CLOSE, CHECK, ALERT, SEARCH, BACK, FORWARD }

/** One icon, in the colour of the text around it unless [tint] says otherwise. Each is drawn on a grid of 24. */
@Composable
fun Sign(glyph: Glyph, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = LocalContentColor.current) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val w = 1.8f * s
        val stroke = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun at(x: Float, y: Float) = Offset(x * s, y * s)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, at(x1, y1), at(x2, y2), w, StrokeCap.Round)
        fun ring(x: Float, y: Float, r: Float) = drawCircle(tint, r * s, at(x, y), style = stroke)
        fun dot(x: Float, y: Float, r: Float) = drawCircle(tint, r * s, at(x, y))
        fun path(vararg points: Float, close: Boolean = false) {
            val p = Path()
            p.moveTo(points[0] * s, points[1] * s)
            for (i in 2 until points.size step 2) p.lineTo(points[i] * s, points[i + 1] * s)
            if (close) p.close()
            drawPath(p, tint, style = stroke)
        }

        fun lockBody() {
            drawRoundRect(tint, at(5f, 10.5f), Size(14f * s, 10.5f * s), CornerRadius(2.5f * s), style = stroke)
            dot(12f, 15.7f, 1.3f)
            drawArc(tint, 180f, 180f, false, at(8f, 3.5f), Size(8f * s, 8f * s), style = stroke)
            line(8f, 7.5f, 8f, 10.5f)
        }

        fun eye() {
            val p = Path()
            p.moveTo(2.5f * s, 12f * s)
            p.quadraticTo(12f * s, 3f * s, 21.5f * s, 12f * s)
            p.quadraticTo(12f * s, 21f * s, 2.5f * s, 12f * s)
            p.close()
            drawPath(p, tint, style = stroke)
            ring(12f, 12f, 3f)
        }

        when (glyph) {
            Glyph.CLOCK -> {
                ring(12f, 12f, 9f)
                path(12f, 7f, 12f, 12f, 15.5f, 14f)
            }
            Glyph.APPS -> for (x in listOf(4f, 13.5f)) for (y in listOf(4f, 13.5f)) {
                drawRoundRect(tint, at(x, y), Size(6.5f * s, 6.5f * s), CornerRadius(1.6f * s), style = stroke)
            }
            Glyph.GLOBE -> {
                ring(12f, 12f, 9f)
                drawOval(tint, at(8f, 3f), Size(8f * s, 18f * s), style = stroke)
                line(3f, 12f, 21f, 12f)
            }
            // A word as an entry of a list shows it: in a pill.
            Glyph.WORDS -> {
                drawRoundRect(tint, at(2.5f, 7f), Size(19f * s, 10f * s), CornerRadius(5f * s), style = stroke)
                line(7.5f, 12f, 13.5f, 12f)
                dot(17f, 12f, 1f)
            }
            Glyph.LOCK -> {
                lockBody()
                line(16f, 7.5f, 16f, 10.5f)
            }
            // The shackle is out of the body on one side.
            Glyph.UNLOCK -> lockBody()
            // The app's own sign: a shield, ticked.
            Glyph.SHIELD -> {
                val p = Path()
                p.moveTo(12f * s, 2.5f * s)
                p.lineTo(19.5f * s, 5.5f * s)
                p.lineTo(19.5f * s, 11.5f * s)
                p.cubicTo(19.5f * s, 16.5f * s, 16f * s, 20f * s, 12f * s, 21.5f * s)
                p.cubicTo(8f * s, 20f * s, 4.5f * s, 16.5f * s, 4.5f * s, 11.5f * s)
                p.lineTo(4.5f * s, 5.5f * s)
                p.close()
                drawPath(p, tint, style = stroke)
                path(8.5f, 12f, 11f, 14.5f, 15.5f, 9.5f)
            }
            // Something is waiting.
            Glyph.HOURGLASS -> {
                line(7f, 3.5f, 17f, 3.5f)
                line(7f, 20.5f, 17f, 20.5f)
                path(8.5f, 3.5f, 8.5f, 7f, 12f, 12f, 8.5f, 17f, 8.5f, 20.5f)
                path(15.5f, 3.5f, 15.5f, 7f, 12f, 12f, 15.5f, 17f, 15.5f, 20.5f)
            }
            // Closed for now, as a limit is during its closed hours.
            Glyph.CLOSED -> {
                ring(12f, 12f, 9f)
                line(7.5f, 12f, 16.5f, 12f)
            }
            Glyph.EYE -> eye()
            Glyph.EYE_OFF -> {
                eye()
                line(4f, 4f, 20f, 20f)
            }
            Glyph.PLUS -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
            Glyph.CLOSE -> {
                line(6.5f, 6.5f, 17.5f, 17.5f)
                line(17.5f, 6.5f, 6.5f, 17.5f)
            }
            Glyph.CHECK -> path(5f, 12.5f, 10f, 17.5f, 19f, 7f)
            Glyph.ALERT -> {
                ring(12f, 12f, 9f)
                line(12f, 7.5f, 12f, 13f)
                dot(12f, 16.5f, 1.2f)
            }
            Glyph.SEARCH -> {
                ring(10.5f, 10.5f, 6f)
                line(15f, 15f, 20f, 20f)
            }
            // Back points to where the language starts, forward to where it ends.
            Glyph.BACK, Glyph.FORWARD ->
                if ((glyph == Glyph.BACK) != rtl) path(14.5f, 5f, 8f, 12f, 14.5f, 19f) else path(9.5f, 5f, 16f, 12f, 9.5f, 19f)
        }
    }
}

/** An icon on a round patch of colour, for the head of a row or a card. */
@Composable
fun IconBadge(glyph: Glyph, patch: Color, tint: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).background(patch, CircleShape), contentAlignment = Alignment.Center) {
        Sign(glyph, size = size * 0.55f, tint = tint)
    }
}
