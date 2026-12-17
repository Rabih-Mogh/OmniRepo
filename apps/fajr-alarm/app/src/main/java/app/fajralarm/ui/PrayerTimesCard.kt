package app.fajralarm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import app.fajralarm.core.DismissMission
import app.fajralarm.core.EndKind
import app.fajralarm.core.PrayerNow
import app.fajralarm.core.PrayerTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/**
 * The day's times in a card: every time with when it starts and ends and an icon that
 * sets what the phone does about it. The row of the prayer whose time it is, is tinted.
 * [state] is where [now] falls among them.
 */
@Composable
internal fun PrayerTimesCard(
    state: PrayerNow,
    now: ZonedDateTime,
    settings: AlarmSettings,
    onAlertsChange: (Map<PrayerTime, PrayerAlert>) -> Unit,
) {
    val context = LocalContext.current
    val current = state.current
    val dayFmt = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern("EEEE d MMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    }

    Section(title = null) {
        // In the small hours the list is still the day before's, and says so.
        val listedDay = state.day.date
        val today = now.toLocalDate()
        if (listedDay != today) {
            Text(
                if (listedDay == today.plusDays(1)) stringResource(R.string.prayer_times_tomorrow)
                else stringResource(R.string.prayer_times_date, listedDay.format(dayFmt)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
                    } else {
                        AlertMarks(shared)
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
                // The tint leaves one row and comes to the next as the prayer changes.
                val tint by animateColorAsState(
                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0f),
                    animationSpec = tween(600),
                    label = "current row",
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(tint)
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
                    // The name, and under it what is set on the time. The button after the times
                    // is one icon wide whatever is set, so the times stand in one column.
                    Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
                        Text(
                            stringResource(moment.label),
                            Modifier.alpha(if (passed) 0.6f else 1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = weight,
                            color = color,
                        )
                        AlertMarks(
                            settings.alerts[moment.prayer],
                            mission = settings.dismissMission.takeIf { moment.prayer == PrayerTime.FAJR && settings.enabled },
                        )
                    }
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
                        // Fajr's start is the alarm's: while the alarm is on its button is the alarm
                        // clock, and the mission that turns it off, if there is one, is the first of
                        // the marks under its name. The menu behind the button has the two reminders.
                        AlertButton(
                            alert = settings.alerts[moment.prayer],
                            description = stringResource(R.string.alert_reminders_for, stringResource(moment.prayer.label)),
                            settings = settings,
                            hasStart = false,
                            own = if (settings.enabled) {
                                {
                                    Icon(
                                        painterResource(R.drawable.ic_alert_alarm),
                                        contentDescription = stringResource(R.string.alert_alarm),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                null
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
    }
}

/** How long before a time arrives, and before a prayer's time runs out, the reminders come. */
@Composable
internal fun ReminderLeads(settings: AlarmSettings, onChange: (AlarmSettings) -> Unit) {
    val leads = listOf(5, 10, 15, 20, 30, 45, 60)
    ChoiceRow(
        title = stringResource(R.string.alert_before_lead),
        current = settings.alertBeforeMinutes,
        options = (leads + settings.alertBeforeMinutes).distinct().sorted(),
        label = { pluralStringResource(R.plurals.minutes, it, it) },
        onSelect = { onChange(settings.copy(alertBeforeMinutes = it)) },
    )
    ChoiceRow(
        title = stringResource(R.string.alert_ending_lead),
        current = settings.alertEndingMinutes,
        options = (leads + settings.alertEndingMinutes).distinct().sorted(),
        label = { pluralStringResource(R.plurals.minutes, it, it) },
        onSelect = { onChange(settings.copy(alertEndingMinutes = it)) },
    )
}

/** How long a time's notification stays in the shade if it isn't cleared, and a full-screen notice on the screen. */
@Composable
internal fun ArrivalSettings(settings: AlarmSettings, onChange: (AlarmSettings) -> Unit) {
    ChoiceRow(
        title = stringResource(R.string.alert_keep),
        current = settings.alertKeepMinutes,
        options = (listOf(5, 10, 15, 30, 45, 60, 120) + settings.alertKeepMinutes).distinct().sorted(),
        label = { pluralStringResource(R.plurals.minutes, it, it) },
        onSelect = { onChange(settings.copy(alertKeepMinutes = it)) },
    )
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
}

/** What the icons beside a time, the optional times and the icons before a name mean. */
@Composable
internal fun AboutTimes() {
    for (hint in listOf(R.string.alerts_hint, R.string.optional_times_hint, R.string.nafl_hint)) {
        Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium)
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
 * What the phone does about a time, set from the menu behind one icon: a struck bell for
 * nothing, otherwise a bell, a shaking phone or a bell in outline for sound, vibration or
 * silence. It is one icon wide whatever is set, so that the times before it stand in one
 * column; what else is set is in the [AlertMarks] under the time's name.
 *
 * Fajr's arrival is the alarm's, so its menu has no [hasStart] and its alarm clock comes
 * as the button's [own] icon; a time that is only a moment has no [hasEnd], and what kind
 * of [end] one has is how the reminder before it is worded. With [mixed] the button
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
    own: (@Composable () -> Unit)? = null,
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
        Box(
            Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { open = true }
                .semantics {
                    contentDescription = description
                    stateDescription = state
                },
            contentAlignment = Alignment.Center,
        ) {
            if (own != null) {
                own()
            } else {
                Icon(
                    painterResource(alert.soundIcon),
                    contentDescription = null,
                    tint = if (alert != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp),
                )
            }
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

/**
 * What is set on a time besides how it is heard, as a line of small marks under its name:
 * the [mission] that turns Fajr's alarm off, four corners where its arrival takes the whole
 * screen, a clock for a reminder before it starts and an hourglass for one before it ends.
 * Nothing at all where none of them is set. They are said in words by the button's state.
 */
@Composable
private fun AlertMarks(alert: PrayerAlert?, mission: DismissMission? = null) {
    val missionIcon = mission?.icon
    val marks = listOfNotNull(
        R.drawable.ic_alert_screen.takeIf { alert?.atStart == true && alert.fullScreen },
        R.drawable.ic_clock.takeIf { alert?.before == true },
        R.drawable.ic_hourglass.takeIf { alert?.ending == true },
    )
    if (missionIcon == null && marks.isEmpty()) return
    Row(Modifier.padding(top = 1.dp, bottom = 3.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (mission != null && missionIcon != null) {
            Icon(
                painterResource(missionIcon),
                contentDescription = stringResource(mission.label),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
            )
        }
        marks.forEach {
            Icon(painterResource(it), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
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
