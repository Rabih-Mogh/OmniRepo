package app.fajralarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.DayStrip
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
    onStripTimesChange: (Set<PrayerTime>) -> Unit,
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
    val strip = remember(params, now, settings.stripTimes) { params?.let { DayStrip.at(now, it, settings.stripTimes) } }
    var choosing by rememberSaveable { mutableStateOf(false) }

    DateHeader(now, state, settings)
    warnings()
    when {
        state != null -> {
            NowCard(state, now, strip, onOpenYear) { choosing = true }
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
    if (choosing) StripTimesDialog(settings.stripTimes, onStripTimesChange) { choosing = false }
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
 * [strip] from midnight to midnight with now marked on it. With no prayer current it
 * counts to the next one's start. A long press on the strip asks for the list of the
 * times on it ([onChooseTimes]).
 */
@Composable
private fun NowCard(state: PrayerNow, now: ZonedDateTime, strip: DayStrip?, onOpenYear: () -> Unit, onChooseTimes: () -> Unit) {
    val context = LocalContext.current
    val hero = heroColors()
    val current = state.current
    val ends = state.currentEnds
    val shown = current ?: state.next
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
                color = hero.content.copy(alpha = HERO_QUIET),
            )
        }
        if (strip != null) {
            DayStripView(
                strip, strip.minutes(now), strip.minutes(ends.takeIf { current != null } ?: state.next.at), hero, onOpenYear, onChooseTimes,
            )
        }
        // The last line: what comes next, when a prayer's time is on, and the way to the strip over the whole year.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                if (current != null) {
                    stringResource(R.string.next_prayer, stringResource(state.next.label), state.next.at.clockTime(context))
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = hero.content.copy(alpha = HERO_QUIET),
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
