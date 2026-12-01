package app.fajralarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import app.fajralarm.core.PrayerAlert
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.AlertSound
import app.fajralarm.core.EndKind
import app.fajralarm.core.PrayerClock
import app.fajralarm.core.PrayerTime
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * The day's times: which prayer it is and how long it has left, then every time with
 * when it starts and ends and a bell that turns its notification on. Shows nothing
 * until a location is set.
 */
@Composable
internal fun PrayerTimesCard(
    settings: AlarmSettings,
    tick: Int,
    onChange: (AlarmSettings) -> Unit,
    onAlertsChange: (Map<PrayerTime, PrayerAlert>) -> Unit,
) {
    val context = LocalContext.current
    val params = settings.calcParams() ?: return
    var now by remember(tick) { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = ZonedDateTime.now()
        }
    }
    val state = remember(params, now) { PrayerClock.at(now, params) } ?: return
    val current = state.current
    val ends = state.currentEnds
    val dayFmt = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern("EEEE d MMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    }

    Section(stringResource(R.string.section_prayers)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource((current ?: state.next).label),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (current != null && ends != null) {
                        stringResource(state.endKind(current).timeLeft, Duration.between(now, ends).describe(context))
                    } else {
                        stringResource(R.string.starts_in, Duration.between(now, state.next.at).describe(context))
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                stringResource(R.string.next_prayer, stringResource(state.next.label), state.next.at.clockTime(context)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            (if (state.day.date == now.toLocalDate()) stringResource(R.string.today) else state.day.date.format(dayFmt)) +
                " · " + hijriDate(context, state.hijriDay, settings.hijriAdjustDays),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Column {
            // One bell for every time at once. It shows what they share; where they differ it says so.
            val listed = PrayerTime.values().toList()
            val shared = settings.alerts[PrayerTime.DHUHR]
            val same = listed.all { shared?.forTime(it) == settings.alerts[it] }
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.alert_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!same) {
                        Text(
                            stringResource(R.string.alert_mixed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                AlertButton(
                    alert = shared.takeIf { same },
                    description = stringResource(R.string.alert_all_description),
                    settings = settings,
                    mixed = !same,
                ) { chosen -> onAlertsChange(listed.mapNotNull { time -> chosen?.forTime(time)?.let { time to it } }.toMap()) }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            fun set(time: PrayerTime, alert: PrayerAlert?) =
                onAlertsChange(if (alert != null) settings.alerts + (time to alert) else settings.alerts - time)
            state.day.moments().forEach { moment ->
                val isCurrent = moment == current
                val passed = !isCurrent && !moment.at.isAfter(now)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = when {
                        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                        moment.prayer.obligatory -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val weight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                    PrayerMark(moment.prayer, color, Modifier.alpha(if (passed) 0.6f else 1f))
                    Text(
                        stringResource(moment.label),
                        Modifier.weight(1f).padding(start = 10.dp, end = 8.dp).alpha(if (passed) 0.6f else 1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = weight,
                        color = color,
                    )
                    // When it starts, and under that when its time runs out. Imsak, sunrise and midnight are single moments.
                    Column(Modifier.alpha(if (passed) 0.6f else 1f), horizontalAlignment = Alignment.End) {
                        Text(
                            moment.at.clockTime(context),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = weight,
                            color = color,
                        )
                        state.dayEnds[moment.prayer]?.let { end ->
                            Text(
                                stringResource(state.endKind(moment).untilTime, end.clockTime(context)),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) color else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (moment.prayer == PrayerTime.FAJR) {
                        // Fajr's start is the alarm's: its icons say so while the alarm is on, the mission
                        // that turns it off, if there is one, and the alarm clock. The menu behind
                        // them has the two reminders.
                        AlertButton(
                            alert = settings.alerts[moment.prayer],
                            description = stringResource(R.string.alert_reminders_for, stringResource(moment.prayer.label)),
                            settings = settings,
                            hasStart = false,
                            bellWhenOff = !settings.enabled,
                            trailing = {
                                if (settings.enabled) {
                                    settings.dismissMission.icon?.let {
                                        Icon(
                                            painterResource(it),
                                            contentDescription = stringResource(settings.dismissMission.label),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Icon(
                                        painterResource(R.drawable.ic_alert_alarm),
                                        contentDescription = stringResource(R.string.alert_alarm),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                        ) { set(moment.prayer, it) }
                    } else {
                        AlertButton(
                            alert = settings.alerts[moment.prayer],
                            description = stringResource(R.string.alert_at, stringResource(moment.prayer.label)),
                            settings = settings,
                            hasEnd = moment.prayer.hasEnd,
                            end = state.endKind(moment),
                        ) { set(moment.prayer, it) }
                    }
                }
            }
        }
        // How long before a time arrives, and before a prayer's time runs out, the reminders come.
        val leads = listOf(5, 10, 15, 20, 30, 45, 60)
        ChoiceRow(
            title = stringResource(R.string.alert_before_lead),
            current = settings.alertBeforeMinutes,
            options = (leads + settings.alertBeforeMinutes).distinct().sorted(),
            label = { pluralStringResource(R.plurals.minutes, it, it) },
            stacked = true,
            onSelect = { onChange(settings.copy(alertBeforeMinutes = it)) },
        )
        ChoiceRow(
            title = stringResource(R.string.alert_ending_lead),
            current = settings.alertEndingMinutes,
            options = (leads + settings.alertEndingMinutes).distinct().sorted(),
            label = { pluralStringResource(R.plurals.minutes, it, it) },
            stacked = true,
            onSelect = { onChange(settings.copy(alertEndingMinutes = it)) },
        )
        // How long a time's notification stays in the shade if it isn't cleared.
        ChoiceRow(
            title = stringResource(R.string.alert_keep),
            current = settings.alertKeepMinutes,
            options = (listOf(5, 10, 15, 30, 45, 60, 120) + settings.alertKeepMinutes).distinct().sorted(),
            label = { pluralStringResource(R.plurals.minutes, it, it) },
            stacked = true,
            onSelect = { onChange(settings.copy(alertKeepMinutes = it)) },
        )
        // How long a full-screen notice stays up before it closes by itself.
        ChoiceRow(
            title = stringResource(R.string.alert_screen_close),
            current = settings.alertScreenSeconds,
            options = (listOf(15, 30, 60, 120, 300, 600) + settings.alertScreenSeconds).distinct().sorted(),
            label = {
                if (it % 60 == 0) pluralStringResource(R.plurals.minutes, it / 60, it / 60)
                else pluralStringResource(R.plurals.seconds, it, it)
            },
            stacked = true,
            onSelect = { onChange(settings.copy(alertScreenSeconds = it)) },
        )
        // What the bells, the optional times and the icons mean: there when wanted, out of the way otherwise.
        Fold(stringResource(R.string.times_about)) {
            for (hint in listOf(R.string.alerts_hint, R.string.optional_times_hint, R.string.nafl_hint)) {
                Text(
                    stringResource(hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The icon before a time's name: in the row's own colour for the five prayers, pink for
 * a voluntary one, quiet for Imsak, sunrise and midnight, which are not prayers.
 */
@Composable
private fun PrayerMark(prayer: PrayerTime, color: Color, modifier: Modifier = Modifier) {
    Icon(
        painterResource(prayer.icon),
        contentDescription = when {
            prayer.nafl -> stringResource(R.string.mark_nafl)
            prayer.obligatory -> stringResource(R.string.mark_obligatory)
            else -> null
        },
        tint = if (prayer.nafl) MaterialTheme.colorScheme.tertiary else color,
        modifier = modifier.size(20.dp),
    )
}

/**
 * What the phone does about a time, shown as icons and set from the menu behind them. A
 * struck bell is nothing. Otherwise four corners if its arrival takes the whole screen, a
 * clock for a reminder before it starts, an hourglass for one before it ends, then a
 * bell, a shaking phone or a bell in outline for sound, vibration or silence.
 *
 * Fajr's arrival is the alarm's, so its menu has no [hasStart] and its alarm icons come
 * as [trailing]; a time that is only a moment has no [hasEnd], and what kind of [end] one
 * has is how the reminder before it is worded. With [mixed] the button
 * stands for several times that are not set alike.
 */
@Composable
private fun AlertButton(
    alert: PrayerAlert?,
    description: String,
    settings: AlarmSettings,
    hasStart: Boolean = true,
    hasEnd: Boolean = true,
    end: EndKind = EndKind.TIME,
    mixed: Boolean = false,
    bellWhenOff: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onChange: (PrayerAlert?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val beforeLabel = stringResource(
        R.string.alert_when_before,
        pluralStringResource(R.plurals.minutes, settings.alertBeforeMinutes, settings.alertBeforeMinutes),
    )
    val endingLabel = stringResource(
        end.whenEnding,
        pluralStringResource(R.plurals.minutes, settings.alertEndingMinutes, settings.alertEndingMinutes),
    )
    val state = when {
        mixed -> stringResource(R.string.alert_mixed)
        alert == null -> stringResource(R.string.alert_none)
        else -> listOfNotNull(
            stringResource(if (alert.fullScreen) R.string.alert_full_screen else R.string.alert_notification).takeIf { alert.atStart },
            beforeLabel.takeIf { alert.before },
            endingLabel.takeIf { alert.ending },
            stringResource(alert.sound.label),
        ).joinToString(", ")
    }
    // What a choice starts from where nothing is set yet: the arrival, for a time that has one.
    val base = alert ?: PrayerAlert(atStart = hasStart)
    Box {
        Row(
            Modifier
                .height(44.dp)
                .widthIn(min = 56.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { open = true }
                .semantics {
                    contentDescription = description
                    stateDescription = state
                }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        ) {
            val tint = if (alert != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            @Composable
            fun mark(icon: Int) = Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            if (alert?.atStart == true && alert.fullScreen) mark(R.drawable.ic_alert_screen)
            if (alert?.before == true) mark(R.drawable.ic_clock)
            if (alert?.ending == true) mark(R.drawable.ic_hourglass)
            if (alert != null || bellWhenOff) mark(alert.soundIcon)
            trailing?.invoke()
        }
        // Left open after a choice, so that when, how and with what sound can all be set in one go.
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AlertChoice(R.drawable.ic_alert_off, stringResource(R.string.alert_none), alert == null && !mixed) {
                onChange(null)
                open = false
            }
            HorizontalDivider()
            // When: any of these, together or alone.
            if (hasStart) {
                AlertChoice(R.drawable.ic_alert_start, stringResource(R.string.alert_when_start), alert?.atStart == true) {
                    onChange(base.copy(atStart = alert?.atStart != true).orNothing())
                }
            }
            AlertChoice(R.drawable.ic_clock, beforeLabel, alert?.before == true) {
                onChange((alert ?: PrayerAlert(atStart = false)).copy(before = alert?.before != true).orNothing())
            }
            if (hasEnd) {
                AlertChoice(R.drawable.ic_hourglass, endingLabel, alert?.ending == true) {
                    onChange((alert ?: PrayerAlert(atStart = false)).copy(ending = alert?.ending != true).orNothing())
                }
            }
            if (hasStart) {
                HorizontalDivider()
                AlertChoice(R.drawable.ic_alert_banner, stringResource(R.string.alert_notification), alert?.atStart == true && !alert.fullScreen) {
                    onChange(base.copy(fullScreen = false, atStart = true))
                }
                AlertChoice(R.drawable.ic_alert_screen, stringResource(R.string.alert_full_screen), alert?.atStart == true && alert.fullScreen) {
                    onChange(base.copy(fullScreen = true, atStart = true))
                }
            }
            HorizontalDivider()
            AlertSound.values().forEach { sound ->
                AlertChoice(PrayerAlert(sound = sound).soundIcon, stringResource(sound.label), alert?.sound == sound) {
                    onChange(base.copy(sound = sound).orNothing())
                }
            }
        }
    }
}

/** One line of the menu: its icon, what it does, and a tick when it is the one chosen. */
@Composable
private fun AlertChoice(icon: Int, label: String, chosen: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (chosen) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        modifier = Modifier.semantics { selected = chosen },
    )
}
