package app.fajralarm.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.fajralarm.R
import app.fajralarm.core.Moon
import app.fajralarm.core.MoonPhase
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A cycle of the moon, to the nearest day: the ring is full after this many. */
private const val MOON_CYCLE_DAYS = 30

/**
 * Tonight's moon: its phase drawn as it looks inside a ring for the day of its cycle,
 * how much of it is lit, and when the next four phases come. Worked out on the phone. [latitude]
 * decides which way round it is drawn: south of the equator the moon looks mirrored.
 */
@Composable
internal fun MoonCard(latitude: Double?, tick: Int) {
    val now = remember(tick) { Instant.now() }
    val phase = remember(now) { Moon.phaseAt(now) }
    val coming = remember(now) { Moon.nextPrincipal(now) }
    val southern = (latitude ?: 0.0) < 0
    val dateFormat = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern("d MMM", locale).withDecimalStyle(DecimalStyle.of(locale)).withZone(ZoneId.systemDefault())
    }

    Section(stringResource(R.string.section_moon)) {
        val name = stringResource(phase.name.label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // The ring round the moon is the day of its cycle; the words under the name say which.
            val day = stringResource(R.string.moon_day, phase.ageDays.toInt() + 1, MOON_CYCLE_DAYS)
            MoonDial(phase, southern, 96.dp, stringResource(R.string.moon_picture, name) + ", " + day)
            Column {
                Text(name, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.moon_lit, Math.round(phase.illumination * 100).toInt()),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(day, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            coming.forEach { (phaseName, at) ->
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    MoonDisc(phaseName.ordinal * 45.0, southern, 28.dp)
                    Text(
                        stringResource(phaseName.label),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        dateFormat.format(at),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * The moon inside a ring that fills through its cycle: empty at the new moon, half
 * round at the full moon, closed again at the next new one. Four notches mark the new
 * moon, the quarters and the full moon.
 */
@Composable
private fun MoonDial(phase: MoonPhase, southern: Boolean, size: Dp, description: String) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val progress = MaterialTheme.colorScheme.primary
    val notch = MaterialTheme.colorScheme.surfaceContainer
    val colors = moonColors()
    val face = ImageBitmap.imageResource(R.drawable.moon_near_side)
    Canvas(Modifier.size(size).semantics { contentDescription = description }) {
        val width = 5.dp.toPx()
        val ringRadius = (this.size.minDimension - width) / 2
        val box = Size(ringRadius * 2, ringRadius * 2)
        val corner = Offset(center.x - ringRadius, center.y - ringRadius)
        drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = corner, size = box, style = Stroke(width))
        // From the top, clockwise: the part of the cycle that has gone by.
        drawArc(
            progress,
            startAngle = -90f,
            sweepAngle = phase.elongation.toFloat(),
            useCenter = false,
            topLeft = corner,
            size = box,
            style = Stroke(width, cap = StrokeCap.Round),
        )
        for (quarter in 0..3) {
            val angle = -PI / 2 + quarter * PI / 2
            drawCircle(
                notch,
                radius = width / 4,
                center = Offset(center.x + ringRadius * cos(angle).toFloat(), center.y + ringRadius * sin(angle).toFloat()),
            )
        }
        drawMoon(ringRadius - width / 2 - 5.dp.toPx(), phase.elongation, southern, face, colors)
    }
}

/**
 * The moon with [elongation] degrees between it and the sun: 0 new, 90 first quarter,
 * 180 full. Seen from north of the equator it fills from the right and empties to the left.
 */
@Composable
internal fun MoonDisc(elongation: Double, southern: Boolean, size: Dp, description: String? = null) {
    val colors = moonColors()
    val face = ImageBitmap.imageResource(R.drawable.moon_near_side)
    Canvas(Modifier.size(size).then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        drawMoon(this.size.minDimension / 2, elongation, southern, face, colors)
    }
}

/**
 * Draws the moon in the middle of the canvas: [face], a picture of the side that is turned
 * to the Earth, in the app's [colors], with a limb that falls away a little and the night
 * side quiet and soft at its edge.
 */
private fun DrawScope.drawMoon(radius: Float, elongation: Double, southern: Boolean, face: ImageBitmap, colors: MoonColors) {
    val waxing = elongation < 180.0
    // How far the edge of the shadow sits from the middle: at the lit limb when new,
    // through the middle at the quarters, at the dark limb when full.
    val edge = cos(elongation * PI / 180).toFloat()
    val disc = Path().apply { addOval(Rect(center, radius)) }
    // South of the equator the whole moon is seen the other way up.
    rotate(if (southern) 180f else 0f) {
        clipPath(disc) {
            val side = (radius * 2).roundToInt()
            drawImage(
                face,
                dstOffset = IntOffset((center.x - radius).roundToInt(), (center.y - radius).roundToInt()),
                dstSize = IntSize(side, side),
                // Redrawn in two of the app's own tones, so that it sits in the page like the rest of it.
                colorFilter = colors.tones,
                filterQuality = FilterQuality.High,
            )
            // The limb falls away from us, so it is a little deeper than the middle.
            drawCircle(
                Brush.radialGradient(0.62f to Color.Transparent, 1f to colors.sea.copy(alpha = 0.4f), center = center, radius = radius),
                radius,
            )
            // The night side: lit from the right while waxing, from the left while waning.
            scale(scaleX = if (waxing) 1f else -1f, scaleY = 1f) {
                for ((reach, alpha) in SHADOW_EDGE) drawPath(nightSide(radius, (edge + reach).coerceAtMost(1f)), colors.night.copy(alpha = alpha))
            }
        }
    }
    drawCircle(colors.rim, radius, style = Stroke(1.dp.toPx()))
}

/**
 * The moon's colours, taken from the theme: the picture's greys become a run from [sea]
 * in the dark seas to a pale highland, the night side is one quiet tone the seas still
 * show through faintly, and a thin [rim] holds the disc together.
 */
private class MoonColors(val sea: Color, highland: Color, val night: Color, val rim: Color) {
    val tones: ColorFilter = run {
        // The picture's greys run from about a fifth to nine tenths of white: stretch that to the whole run.
        val gain = 1f / 0.7f
        val lift = -0.2f / 0.7f
        fun row(from: Float, to: Float): FloatArray {
            val span = (to - from) * gain
            return floatArrayOf(0.299f * span, 0.587f * span, 0.114f * span, 0f, (from + (to - from) * lift) * 255f)
        }
        ColorFilter.colorMatrix(
            ColorMatrix(
                row(sea.red, highland.red) + row(sea.green, highland.green) + row(sea.blue, highland.blue) +
                    floatArrayOf(0f, 0f, 0f, 1f, 0f),
            ),
        )
    }
}

@Composable
private fun moonColors(): MoonColors {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme) {
        if (scheme.background.luminance() > 0.5f) {
            // On a light page: a pale moon with soft seas, and a night side a clear step darker than it.
            MoonColors(
                sea = lerp(lerp(scheme.onSurfaceVariant, scheme.primary, 0.12f), Color.White, 0.38f),
                highland = Color.White,
                night = lerp(scheme.onSurfaceVariant, scheme.surfaceContainer, 0.22f),
                rim = scheme.outline,
            )
        } else {
            // On a dark page: the moon is the bright thing, and its night side sinks into the card.
            MoonColors(
                sea = lerp(scheme.onSurfaceVariant, scheme.background, 0.45f),
                highland = lerp(scheme.onSurface, Color.White, 0.5f),
                night = scheme.surfaceContainerHighest,
                rim = scheme.outline,
            )
        }
    }
}

/** The dark part of a waxing moon: the left-hand limb, closed by the edge of the shadow. */
private fun DrawScope.nightSide(radius: Float, edge: Float) = Path().apply {
    moveTo(center.x, center.y - radius)
    for (step in 0..36) {
        val angle = -PI / 2 - PI * step / 36
        lineTo(center.x + radius * 1.02f * cos(angle).toFloat(), center.y + radius * 1.02f * sin(angle).toFloat())
    }
    for (step in 0..36) {
        val angle = PI / 2 - PI * step / 36
        lineTo(center.x + radius * edge * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat())
    }
    close()
}

/** The edge of the shadow is not a line: it is laid down in bands that reach a little further each time. */
private val SHADOW_EDGE = listOf(0.10f to 0.22f, 0.065f to 0.28f, 0.03f to 0.4f, 0f to 0.9f)
