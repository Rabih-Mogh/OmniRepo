package app.fajralarm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.BandLabels
import app.fajralarm.core.DayBand
import app.fajralarm.core.Moon
import app.fajralarm.core.PrayerAlert
import app.fajralarm.core.PrayerClock
import app.fajralarm.core.PrayerNow
import app.fajralarm.core.PrayerTime
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * The page the app opens on. It answers one thing first: which prayer it is and how long
 * it has left. So the date comes at the top, then anything that can stop an alarm
 * ([warnings]), then the prayer on the page's one filled card, the day's times straight
 * under it, and the moon last. Without a location there are no times, and it asks for one.
 */
@Composable
internal fun TodayPage(
    settings: AlarmSettings,
    tick: Int,
    warnings: @Composable () -> Unit,
    onSetLocation: () -> Unit,
    onOpenYear: () -> Unit,
    onAlertsChange: (Map<PrayerTime, PrayerAlert>) -> Unit,
) {
    var now by remember(tick) { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = ZonedDateTime.now()
        }
    }
    val params = settings.calcParams()
    val state = remember(params, now) { params?.let { PrayerClock.at(now, it) } }

    DateHeader(now, state, settings)
    warnings()
    when {
        state != null -> {
            NowCard(state, now, onOpenYear)
            PrayerTimesCard(state, now, settings, onAlertsChange)
        }
        params == null -> Section(title = null) {
            Text(stringResource(R.string.location_none), style = MaterialTheme.typography.bodyLarge)
            FilledTonalButton(onClick = onSetLocation) { Text(stringResource(R.string.set_location)) }
        }
        // A place where the sun doesn't rise or set today.
        else -> Section(title = null) {
            Text(stringResource(R.string.summary_polar), style = MaterialTheme.typography.bodyLarge)
        }
    }
    MoonCard(settings.latitude, tick)
}

/**
 * The page's heading: today's date, the Hijri date under it, and tonight's moon beside
 * them, as small as a letter. The Hijri day changes at Maghrib, so [state] decides which it is.
 */
@Composable
private fun DateHeader(now: ZonedDateTime, state: PrayerNow?, settings: AlarmSettings) {
    val context = LocalContext.current
    val dayFmt = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern("EEEE d MMMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    val phase = remember(now) { Moon.phaseAt(now.toInstant()) }
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(now.format(dayFmt), style = MaterialTheme.typography.headlineSmall)
            Text(
                hijriDate(context, state?.hijriDay ?: now.toLocalDate(), settings.hijriAdjustDays),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MoonDisc(
            phase.elongation,
            southern = (settings.latitude ?: 0.0) < 0,
            size = 36.dp,
            description = stringResource(R.string.moon_picture, stringResource(phase.name.label)),
        )
    }
}

/**
 * The page's one filled card: the prayer whose time it is, how long it has left in
 * figures large enough to read at arm's length, what that count runs to, and the day as a
 * band with now marked on it. With no prayer current it counts to the next one's start.
 */
@Composable
private fun NowCard(state: PrayerNow, now: ZonedDateTime, onOpenYear: () -> Unit) {
    val context = LocalContext.current
    val hero = heroColors()
    val current = state.current
    val ends = state.currentEnds
    val shown = current ?: state.next
    val band = remember(state, now) { state.bandAt(now) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(hero.container)
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
    ) {
        // Read out as one sentence: "Isha, 1 h 14 min, left of its preferred time".
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(shown.prayer.icon), contentDescription = null, tint = hero.content, modifier = Modifier.size(22.dp))
                Text(stringResource(shown.label), style = MaterialTheme.typography.titleLarge, color = hero.content)
            }
            Text(
                Duration.between(now, ends.takeIf { current != null } ?: state.next.at).describe(context),
                style = MaterialTheme.typography.displayMedium,
                color = hero.content,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                stringResource(if (current != null && ends != null) state.endKind(current).timeLeft else R.string.left_until_start),
                style = MaterialTheme.typography.bodyLarge,
                color = hero.content.copy(alpha = 0.86f),
            )
        }
        if (band != null) DayBandView(band, now, (ends.takeIf { current != null } ?: state.next.at), hero, onOpenYear)
        // The last line: what comes next, when a prayer's time is on, and the way to the band over the whole year.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                if (current != null) {
                    stringResource(R.string.next_prayer, stringResource(state.next.label), state.next.at.clockTime(context))
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = hero.content.copy(alpha = 0.86f),
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(hero.content.copy(alpha = 0.14f))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.year_title), onClick = onOpenYear)
                    .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Text(stringResource(R.string.year_open), style = MaterialTheme.typography.labelLarge, color = hero.content)
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = hero.content,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private val BAND_ICON = 14.dp
private val BAND_THICKNESS = 8.dp

/**
 * The day from one Fajr to the next as a band, each prayer a length of it as long as its
 * time, with its icon where it starts. What has gone by is filled and a mark stands at
 * now; the stretch of the current prayer still ahead is paler. Where the settings count
 * down to a point inside Asr's or Isha's time, the band is solid up to that point and
 * hatched after it, so the two parts of the time can be told apart. The morning, when no
 * prayer's time is on, is a dotted line. Under the band are the clock times, each starting
 * at its place: when each prayer starts, quietly, and the one the count runs [until],
 * which stands out. One that would crowd the one before it is moved along a little or
 * left out. In Arabic the day runs from the right. A tap on it opens the band over the
 * whole year ([onOpenYear]).
 */
@Composable
private fun DayBandView(band: DayBand, now: ZonedDateTime, until: ZonedDateTime, hero: HeroColors, onOpenYear: () -> Unit) {
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ink = hero.content
    val ground = hero.container
    val target = band.share(now)
    // Once, as the page opens, the mark runs from Fajr to where the day has got to.
    val mark = remember { Animatable(0f) }
    LaunchedEffect(target) { mark.animateTo(target, tween(700)) }
    val description = stringResource(R.string.day_band)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(R.string.year_title), onClick = onOpenYear)
            .padding(top = 6.dp, bottom = 2.dp)
            .semantics { contentDescription = description },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(BAND_ICON)) {
            // Each icon stands where its prayer starts, moved along only as far as it takes to clear the one before.
            var edge = 0.dp
            band.segments.forEach { segment ->
                val x = (maxWidth * band.share(segment.start)).coerceIn(edge, (maxWidth - BAND_ICON).coerceAtLeast(edge))
                edge = x + BAND_ICON + 1.dp
                Icon(
                    painterResource(segment.prayer.icon),
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.86f),
                    modifier = Modifier.offset(x = x).size(BAND_ICON),
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().padding(top = 3.dp).height(22.dp)) {
            val at = mark.value
            val thick = BAND_THICKNESS.toPx()
            val top = (size.height - thick) / 2
            fun x(share: Float) = if (rtl) size.width * (1 - share) else size.width * share
            /** The stretch between two shares of the day, as a rectangle on the band. */
            fun stretch(from: Float, to: Float): Pair<Offset, Size> {
                val a = x(from)
                val b = x(to)
                return Offset(min(a, b), top) to Size(abs(b - a), thick)
            }
            var before: Float? = null
            band.segments.forEach { segment ->
                val start = band.share(segment.start)
                val end = band.share(segment.end)
                val chosen = segment.chosenEnd?.let(band::share) ?: end
                // The morning between sunrise and Dhuhr, when no prayer's time is on.
                before?.let { last ->
                    if (abs(x(start) - x(last)) > 10.dp.toPx()) {
                        val inset = 4.dp.toPx() * if (rtl) -1 else 1
                        drawLine(
                            ink.copy(alpha = 0.4f),
                            Offset(x(last) + inset, size.height / 2),
                            Offset(x(start) - inset, size.height / 2),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 6.dp.toPx())),
                        )
                    }
                }
                before = end
                val (corner, extent) = stretch(start, end)
                val gap = 1.dp.toPx()
                val shape = Path().apply {
                    addRoundRect(
                        RoundRect(
                            corner.x + gap, corner.y, corner.x + (extent.width - gap).coerceAtLeast(gap * 2), corner.y + thick,
                            CornerRadius(thick / 2),
                        ),
                    )
                }
                clipPath(shape) {
                    val on = at > start && at < end
                    val quiet = if (end <= at) 0.42f else 0.22f
                    if (on) {
                        // Gone by, then still ahead up to the point counted to.
                        fill(stretch(start, min(at, chosen)), ink)
                        if (at < chosen) fill(stretch(at, chosen), ink.copy(alpha = 0.55f))
                    } else {
                        fill(stretch(start, chosen), ink.copy(alpha = quiet))
                    }
                    if (chosen < end) hatch(stretch(chosen, end), ink.copy(alpha = if (on || end <= at) 0.5f else 0.3f))
                }
            }
            // Now: a mark taller than the band, with a little of the card's own colour round it to stand clear.
            val nowX = x(at)
            val half = 1.5.dp.toPx()
            val halo = 2.5.dp.toPx()
            drawRoundRect(ground, Offset(nowX - half - halo, 0f), Size((half + halo) * 2, size.height), CornerRadius(half + halo))
            drawRoundRect(ink, Offset(nowX - half, 1.dp.toPx()), Size(half * 2, size.height - 2.dp.toPx()), CornerRadius(half))
        }
        // The clock times under their places on the band. Only the one the count runs to is read out: the list below has the rest.
        val times = remember(band, until) { band.times(until) }
        Layout(
            content = {
                times.forEach { time ->
                    Text(
                        time.at.shortClockTime(context),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (time.counted) FontWeight.SemiBold else null,
                        color = ink.copy(alpha = if (time.counted) 0.95f else 0.62f),
                        maxLines = 1,
                        modifier = if (time.counted) Modifier else Modifier.clearAndSetSemantics {},
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val texts = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
            val width = constraints.maxWidth
            val lefts = BandLabels.place(
                width.toFloat(), times.map { width * band.share(it.at) }, texts.map { it.width.toFloat() }, times.map { it.counted },
                gap = 4.dp.toPx(), slack = (texts.maxOfOrNull { it.width } ?: 0) * 0.6f,
            )
            layout(width, texts.maxOfOrNull { it.height } ?: 0) {
                texts.forEachIndexed { i, text -> lefts[i]?.let { text.placeRelative(it.roundToInt(), 0) } }
            }
        }
    }
}

private fun DrawScope.fill(stretch: Pair<Offset, Size>, color: Color) = drawRect(color, stretch.first, stretch.second)

/** Slanted lines across a stretch of the band: the part of a prayer's time after the point counted to. */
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
