package app.fajralarm.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.fajralarm.R
import app.fajralarm.core.DayStrip
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.StripPiece
import app.fajralarm.core.StripRows
import app.fajralarm.core.StripShape
import app.fajralarm.core.stripShape
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val STRIP_ICON = 14.dp
private val STRIP_THICKNESS = 8.dp
private val STRIP_BAND = 22.dp
private val STRIP_TICKS = 7.dp

/**
 * The day from midnight to midnight as a strip, every hour as wide as the next, with a
 * tick under it for each hour and a longer one every six. Each prayer on it is a length
 * as long as its time, at its own place on the clock, with its icon where it starts: the
 * night before Fajr is the evening before's Isha and has none. What has gone by is filled
 * and a mark stands at now; the stretch of the current prayer still ahead is paler. Where
 * the settings count down to a point inside Asr's or Isha's time, the length is solid up to
 * that point and hatched after it. The morning, when no prayer's time is on, is a dotted
 * line, or Duha in outline where that is on the strip; the last third of the night is a
 * line inside the night; Imsak, sunrise and midnight are marks across it. A time that is
 * taken off leaves its place empty.
 *
 * Nothing is moved along to make room: an icon that would touch the one before stands in a
 * second row over it. Under the ticks are the clock times, each starting at its place:
 * when each time on the strip starts, quietly, and the one the count runs to ([counted],
 * a minute of the day), which stands out. One that would touch the one before is on a
 * second line, and one with room on neither is left out. In Arabic the day runs from the
 * right. A tap opens the strip over the whole year ([onOpenYear]) and a long press the
 * list of the times on it ([onChoose]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DayStripView(
    strip: DayStrip,
    nowMinutes: Float,
    counted: Float?,
    hero: HeroColors,
    onOpenYear: () -> Unit,
    onChoose: () -> Unit,
) {
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ink = hero.content
    val ground = hero.container
    val target = (nowMinutes / DayStrip.DAY).coerceIn(0f, 1f)
    // Once, as the page opens, the mark runs from midnight to where the day has got to.
    val mark = remember { Animatable(0f) }
    LaunchedEffect(target) { mark.animateTo(target, tween(700)) }
    val description = stringResource(R.string.day_band)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(
                onClickLabel = stringResource(R.string.year_title),
                onLongClickLabel = stringResource(R.string.strip_times),
                onLongClick = onChoose,
                onClick = onOpenYear,
            )
            .padding(top = 6.dp, bottom = 2.dp)
            .semantics { contentDescription = description },
    ) {
        // The icons, each where its time starts, or over its mark: a length's has its place before a mark's.
        val icons = remember(strip) {
            strip.pieces.filter { it.starts }.map { Triple(it.prayer, it.from, false) } + strip.marks.map { Triple(it.prayer, it.at, true) }
        }
        Layout(
            content = {
                icons.forEach { (prayer) ->
                    Icon(painterResource(prayer.icon), contentDescription = null, tint = ink.copy(alpha = 0.86f))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val icon = STRIP_ICON.roundToPx()
            val between = 2.dp.roundToPx()
            val drawn = measurables.map { it.measure(Constraints.fixed(icon, icon)) }
            val places = StripRows.place(
                width.toFloat(),
                icons.map { (_, at, mark) -> width * at / DayStrip.DAY + if (mark) -icon / 2f else 1.dp.toPx() },
                icons.map { icon.toFloat() }, icons.map { if (it.third) 1 else 0 },
                rows = 2, gap = 1.dp.toPx(),
            )
            val rows = (places.maxOfOrNull { it?.row ?: -1 } ?: -1) + 1
            layout(width, if (rows == 0) 0 else rows * (icon + between) - between) {
                drawn.forEachIndexed { i, it -> places[i]?.let { at -> it.placeRelative(at.start.roundToInt(), (rows - 1 - at.row) * (icon + between)) } }
            }
        }
        Canvas(Modifier.fillMaxWidth().padding(top = 3.dp).height(STRIP_BAND + STRIP_TICKS)) {
            val at = mark.value * DayStrip.DAY
            val thick = STRIP_THICKNESS.toPx()
            val band = STRIP_BAND.toPx()
            val top = (band - thick) / 2
            val gap = 1.dp.toPx()
            fun x(minutes: Float) = (size.width * minutes / DayStrip.DAY).let { if (rtl) size.width - it else it }
            /** The stretch between two minutes of the day, as a rectangle on the strip. */
            fun stretch(from: Float, to: Float): Pair<Offset, Size> = Offset(min(x(from), x(to)), top) to Size(abs(x(to) - x(from)), thick)
            /** A piece's own shape: round at an end that is its own, square where it is cut at midnight. */
            fun shape(piece: StripPiece): Path {
                val (corner, extent) = stretch(piece.from, piece.to)
                // In Arabic the start is at the right.
                val leftOwn = if (rtl) piece.ends else piece.starts
                val rightOwn = if (rtl) piece.starts else piece.ends
                val left = corner.x + if (leftOwn) gap else 0f
                val right = max(corner.x + extent.width - if (rightOwn) gap else 0f, left + gap)
                val round = CornerRadius(thick / 2)
                val square = CornerRadius.Zero
                return Path().apply {
                    addRoundRect(
                        RoundRect(
                            left, top, right, top + thick,
                            topLeftCornerRadius = if (leftOwn) round else square, topRightCornerRadius = if (rightOwn) round else square,
                            bottomRightCornerRadius = if (rightOwn) round else square, bottomLeftCornerRadius = if (leftOwn) round else square,
                        ),
                    )
                }
            }

            // The whole day, faintly, so that a time taken off leaves its place to be seen.
            drawRect(ink.copy(alpha = 0.12f), Offset(0f, top), Size(size.width, thick))
            // The morning between sunrise and Dhuhr, when no prayer's time is on.
            strip.morning?.let { morning ->
                if (abs(x(morning.to) - x(morning.from)) > 10.dp.toPx()) {
                    val inset = 4.dp.toPx() * if (rtl) -1 else 1
                    drawLine(
                        ink.copy(alpha = 0.4f),
                        Offset(x(morning.from) + inset, band / 2),
                        Offset(x(morning.to) - inset, band / 2),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 6.dp.toPx())),
                    )
                }
            }
            strip.pieces.forEach { piece ->
                val gone = piece.to <= at
                val on = at >= piece.from && at < piece.to
                when (piece.shape) {
                    StripShape.LENGTH -> clipPath(shape(piece)) {
                        val chosen = piece.chosen ?: piece.to
                        if (on) {
                            // Gone by, then still ahead up to the point counted to.
                            fill(stretch(piece.from, min(at, chosen)), ink)
                            if (at < chosen) fill(stretch(at, chosen), ink.copy(alpha = 0.55f))
                        } else {
                            fill(stretch(piece.from, chosen), ink.copy(alpha = if (gone) 0.42f else 0.22f))
                        }
                        if (chosen < piece.to) hatch(stretch(chosen, piece.to), ink.copy(alpha = if (on || gone) 0.5f else 0.3f))
                    }
                    // Duha: a length that is only its outline, with what has gone by of it filled lightly.
                    StripShape.OUTLINE -> {
                        val outline = shape(piece)
                        if (on) clipPath(outline) { fill(stretch(piece.from, at), ink.copy(alpha = 0.3f)) }
                        drawPath(outline, ink.copy(alpha = if (on) 0.9f else if (gone) 0.6f else 0.4f), style = Stroke(1.2.dp.toPx()))
                    }
                    // The last third of the night: a line inside the night, with the card's own colour round it to stand clear of Isha.
                    StripShape.INNER -> {
                        val (corner, extent) = stretch(piece.from, piece.to)
                        val line = thick * 0.3f
                        val clear = 1.dp.toPx()
                        val left = corner.x + gap
                        val width = (extent.width - 2 * gap).coerceAtLeast(line)
                        drawRoundRect(
                            ground, Offset(left - clear, band / 2 - line / 2 - clear), Size(width + 2 * clear, line + 2 * clear),
                            CornerRadius(line / 2 + clear),
                        )
                        drawRoundRect(
                            ink.copy(alpha = if (gone) 0.7f else 1f), Offset(left, band / 2 - line / 2), Size(width, line), CornerRadius(line / 2),
                        )
                    }
                    StripShape.MARK -> Unit
                }
            }
            // Imsak, sunrise and midnight: a thin mark across the strip.
            strip.marks.forEach { moment ->
                val half = 0.75.dp.toPx()
                val reach = 3.dp.toPx()
                val place = x(moment.at)
                drawRect(ground, Offset(place - half * 2.4f, top - reach), Size(half * 4.8f, thick + 2 * reach))
                drawRect(ink.copy(alpha = 0.9f), Offset(place - half, top - reach), Size(half * 2, thick + 2 * reach))
            }
            // Now: a mark taller than the strip, with a little of the card's own colour round it to stand clear.
            val nowX = x(at)
            val half = 1.5.dp.toPx()
            val halo = 2.5.dp.toPx()
            drawRoundRect(ground, Offset(nowX - half - halo, 0f), Size((half + halo) * 2, band), CornerRadius(half + halo))
            drawRoundRect(ink, Offset(nowX - half, 1.dp.toPx()), Size(half * 2, band - 2.dp.toPx()), CornerRadius(half))
            // The hours: a tick for each, a longer one every six, the first and the last kept inside the strip.
            val tick = 1.dp.toPx()
            for (hour in 0..24) {
                val six = hour % 6 == 0
                val left = (x(hour * 60f) - tick / 2).coerceIn(0f, size.width - tick)
                drawRect(
                    ink.copy(alpha = if (six) 0.7f else 0.4f),
                    Offset(left, band + 1.dp.toPx()), Size(tick, if (six) 5.dp.toPx() else 2.5.dp.toPx()),
                )
            }
        }
        // The clock times under their places on the strip. Only the one the count runs to is read out: the list below has the rest.
        val times = remember(strip, counted) { strip.times(counted) }
        Layout(
            content = {
                times.forEach { time ->
                    Text(
                        stripClock(context, time.at),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (time.counted) FontWeight.SemiBold else null,
                        color = if (time.counted) ink else ink.copy(alpha = HERO_QUIET),
                        maxLines = 1,
                        modifier = if (time.counted) Modifier else Modifier.clearAndSetSemantics {},
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val texts = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
            val width = constraints.maxWidth
            // What the count runs to has its place first, then the lengths, then the marks.
            val places = StripRows.place(
                width.toFloat(), times.map { width * it.at / DayStrip.DAY }, texts.map { it.width.toFloat() },
                times.map { if (it.counted) 0 else if (it.mark) 2 else 1 },
                rows = 2, gap = 4.dp.toPx(),
            )
            val line = texts.maxOfOrNull { it.height } ?: 0
            val rows = (places.maxOfOrNull { it?.row ?: -1 } ?: -1) + 1
            layout(width, rows * line) {
                texts.forEachIndexed { i, text -> places[i]?.let { text.placeRelative(it.start.roundToInt(), it.row * line) } }
            }
        }
    }
}

private fun DrawScope.fill(stretch: Pair<Offset, Size>, color: Color) = drawRect(color, stretch.first, stretch.second)

/** Slanted lines across a stretch of the strip: the part of a prayer's time after the point counted to. */
private fun DrawScope.hatch(stretch: Pair<Offset, Size>, color: Color) {
    val (corner, extent) = stretch
    clipRect(corner.x, corner.y, corner.x + extent.width, corner.y + extent.height) {
        val step = 5.dp.toPx()
        var x = corner.x - extent.height
        while (x < corner.x + extent.width) {
            drawLine(color, Offset(x, corner.y + extent.height), Offset(x + extent.height * 0.6f, corner.y), strokeWidth = 1.6.dp.toPx())
            x += step
        }
    }
}

/** A time of the day given in minutes after midnight, as the clock shows it without AM or PM. */
internal fun stripClock(context: Context, minutes: Float): String {
    val locale = Locale.getDefault()
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    return LocalTime.ofSecondOfDay((minutes.toLong().mod(1440L)) * 60)
        .format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
}

/** How a time is drawn on the strip, in words. */
private val PrayerTime.stripWords: Int
    get() = when {
        this == PrayerTime.FAJR -> R.string.strip_as_length_to_sunrise
        this == PrayerTime.ISHA -> R.string.strip_as_length_to_fajr
        stripShape == StripShape.LENGTH -> R.string.strip_as_length
        stripShape == StripShape.OUTLINE -> R.string.strip_as_outline
        stripShape == StripShape.INNER -> R.string.strip_as_inner
        else -> R.string.strip_as_mark
    }

/**
 * The times that can be on the day's strip, in the order of the day: each with its icon,
 * its name, how it is drawn, and a box that is ticked while it is [shown]. One choice, for
 * the first page, the year and the widgets alike.
 */
@Composable
internal fun StripTimesList(shown: Set<PrayerTime>, onChange: (Set<PrayerTime>) -> Unit) {
    Column {
        PrayerTime.values().forEach { time ->
            val on = time in shown
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = on, role = Role.Checkbox) { onChange(if (it) shown + time else shown - time) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    painterResource(time.icon),
                    contentDescription = null,
                    tint = if (time.nafl) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(stringResource(time.label), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(time.stripWords),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Checkbox(checked = on, onCheckedChange = null)
            }
        }
    }
}

/** The same list over the page it was asked for on, by a long press on the strip. */
@Composable
internal fun StripTimesDialog(shown: Set<PrayerTime>, onChange: (Set<PrayerTime>) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
                Text(stringResource(R.string.strip_times), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.strip_times_about),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                StripTimesList(shown, onChange)
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.close)) }
            }
        }
    }
}
