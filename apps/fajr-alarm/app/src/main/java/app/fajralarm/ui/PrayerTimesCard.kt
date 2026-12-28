package app.fajralarm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import app.fajralarm.core.PrayerAlert
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
                    title = stringResource(R.string.alert_all),
                    offLabel = stringResource(R.string.alert_turn_off_all),
                    note = stringResource(R.string.alert_mixed).takeIf { !same },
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
                    // A time that has gone is in the quiet colour at its full strength, so it can
                    // still be read; of those to come the five prayers are a little heavier.
                    val color = when {
                        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                        passed -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val weight = when {
                        isCurrent -> FontWeight.SemiBold
                        !passed && moment.prayer.obligatory -> FontWeight.Medium
                        else -> FontWeight.Normal
                    }
                    PrayerMark(moment.prayer, color, Modifier.alpha(if (passed) 0.55f else 1f))
                    // The name, and under it what is set on the time. The button after the times
                    // is one icon wide whatever is set, so the times stand in one column.
                    Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
                        Text(
                            stringResource(moment.label),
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
                    Column(horizontalAlignment = Alignment.End) {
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
                            title = stringResource(moment.label),
                            offLabel = stringResource(R.string.alert_turn_off_reminders, stringResource(moment.shortLabel)),
                            icon = moment.prayer.icon,
                            time = moment.at.clockTime(context),
                            note = stringResource(R.string.alert_fajr_note),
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
                            title = stringResource(moment.label),
                            offLabel = stringResource(R.string.alert_turn_off, stringResource(moment.shortLabel)),
                            icon = moment.prayer.icon,
                            time = moment.at.clockTime(context),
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

/**
 * What the icons mean, as a key: each icon beside its meaning, in three groups. The icon
 * beside a time, which says what the phone does; the small marks under a name, which say
 * what else is set; and the times themselves, each with its own icon. Imsak is left out
 * when it is [imsakMinutes] of nought before Fajr, as it is from the list.
 */
@Composable
internal fun AboutTimes(imsakMinutes: Int) {
    val accent = MaterialTheme.colorScheme.primary
    Section(stringResource(R.string.about_group_icon)) {
        KeyRow(R.drawable.ic_alert_off, offControlColor(), stringResource(R.string.alert_none), stringResource(R.string.about_icon_nothing_note), first = true)
        KeyRow(R.drawable.ic_alert_sound, accent, stringResource(R.string.about_icon_sound))
        KeyRow(R.drawable.ic_alert_vibrate, accent, stringResource(R.string.about_icon_vibrate))
        KeyRow(R.drawable.ic_alert_silent, accent, stringResource(R.string.about_icon_silent), stringResource(R.string.about_icon_silent_note))
        KeyRow(R.drawable.ic_alert_alarm, accent, stringResource(R.string.alert_alarm), stringResource(R.string.about_icon_alarm_note))
        KeyNote(stringResource(R.string.about_icon_hint))
    }
    Section(stringResource(R.string.about_group_marks)) {
        KeyRow(R.drawable.ic_alert_screen, accent, stringResource(R.string.about_mark_screen), stringResource(R.string.about_mark_screen_note), first = true)
        KeyRow(R.drawable.ic_clock, accent, stringResource(R.string.about_mark_before))
        KeyRow(R.drawable.ic_hourglass, accent, stringResource(R.string.about_mark_ending))
        KeyRow(R.drawable.ic_mission_sum, accent, stringResource(R.string.mission_sum), stringResource(R.string.about_mark_mission_note))
        KeyRow(R.drawable.ic_mission_sink, accent, stringResource(R.string.mission_sink), stringResource(R.string.about_mark_mission_note))
    }
    Section(stringResource(R.string.about_group_times)) {
        val times = PrayerTime.values().filter { it != PrayerTime.IMSAK || imsakMinutes > 0 }
        times.forEachIndexed { index, time ->
            KeyRow(
                time.icon,
                when {
                    time.nafl -> MaterialTheme.colorScheme.tertiary
                    time.obligatory -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                stringResource(time.label),
                when (time) {
                    PrayerTime.IMSAK -> stringResource(
                        R.string.about_time_imsak, pluralStringResource(R.plurals.minutes, imsakMinutes, imsakMinutes),
                    )
                    PrayerTime.SUNRISE -> stringResource(R.string.about_time_shuruq)
                    PrayerTime.DUHA -> stringResource(R.string.about_time_duha)
                    PrayerTime.MIDNIGHT -> stringResource(R.string.about_time_midnight)
                    PrayerTime.LAST_THIRD -> stringResource(R.string.about_time_qiyam)
                    else -> stringResource(R.string.about_time_obligatory)
                },
                first = index == 0,
            )
        }
        KeyNote(stringResource(R.string.about_times_hint))
    }
}

/** One line of the key: an icon as it is drawn in the list, what it stands for, and a word more where that is needed. */
@Composable
private fun KeyRow(icon: Int, tint: Color, title: String, note: String? = null, first: Boolean = false) {
    if (!first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A sentence under a group of the key, for what its lines don't say. */
@Composable
private fun KeyNote(text: String) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
 * What the phone does about a time, set from the sheet behind one icon: a struck bell for
 * nothing, otherwise a bell, a shaking phone or a bell in outline for sound, vibration or
 * silence. It is one icon wide whatever is set, so that the times before it stand in one
 * column; what else is set is in the [AlertMarks] under the time's name.
 *
 * The sheet is headed by the time's [title], with its [icon] and clock [time] where it is
 * one time, and [offLabel] is what its button that clears everything says. Fajr's arrival
 * is the alarm's, so its sheet has no [hasStart], says so in a [note], and its alarm clock
 * comes as the button's [own] icon; a time that is only a moment has no [hasEnd], and what
 * kind of [end] one has is how the reminder before it is worded. With [mixed] the button
 * stands for several times that are not set alike.
 */
@Composable
private fun AlertButton(
    alert: PrayerAlert?,
    description: String,
    settings: AlarmSettings,
    title: String,
    offLabel: String,
    icon: Int? = null,
    time: String? = null,
    note: String? = null,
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
                tint = if (alert != null) MaterialTheme.colorScheme.primary else offControlColor(),
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (open) {
        AlertSheet(
            title = title,
            icon = icon,
            time = time,
            note = note,
            offLabel = offLabel,
            alert = alert,
            mixed = mixed,
            hasStart = hasStart,
            hasEnd = hasEnd,
            beforeLabel = beforeLabel,
            endingLabel = endingLabel,
            onChange = onChange,
            onDismiss = { open = false },
        )
    }
}

/**
 * The sheet behind a time's icon, up from the bottom of the screen: which time it is for,
 * then what can be set on it in three groups that each say how they work. When: boxes,
 * since any of them can be ticked together. On screen and Sound: one of two and one of
 * three. It stays open after a choice, so that all three can be set in one go; the button
 * at its foot clears the lot and closes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertSheet(
    title: String,
    icon: Int?,
    time: String?,
    note: String?,
    offLabel: String,
    alert: PrayerAlert?,
    mixed: Boolean,
    hasStart: Boolean,
    hasEnd: Boolean,
    beforeLabel: String,
    endingLabel: String,
    onChange: (PrayerAlert?) -> Unit,
    onDismiss: () -> Unit,
) {
    // What a choice starts from where nothing is set yet: the arrival, for a time that has one.
    val base = alert ?: PrayerAlert(atStart = hasStart)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = 10.dp).size(24.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (time != null) {
                    Text(time, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // When: any of these, together or alone.
            GroupLabel(stringResource(R.string.alert_group_when), stringResource(R.string.alert_group_when_hint))
            if (hasStart) {
                TickRow(R.drawable.ic_alert_start, stringResource(R.string.alert_when_start), alert?.atStart == true) {
                    onChange(base.copy(atStart = alert?.atStart != true).orNothing())
                }
            }
            TickRow(R.drawable.ic_clock, beforeLabel, alert?.before == true) {
                onChange((alert ?: PrayerAlert(atStart = false)).copy(before = alert?.before != true).orNothing())
            }
            if (hasEnd) {
                TickRow(R.drawable.ic_hourglass, endingLabel, alert?.ending == true) {
                    onChange((alert ?: PrayerAlert(atStart = false)).copy(ending = alert?.ending != true).orNothing())
                }
            }

            // How its arrival shows: either of them has it notify when it starts.
            if (hasStart) {
                GroupLabel(stringResource(R.string.alert_group_screen))
                Segments(
                    options = listOf(false, true),
                    chosen = alert?.takeIf { it.atStart }?.fullScreen,
                    label = { stringResource(if (it) R.string.alert_with_full_screen else R.string.alert_notification) },
                ) { onChange(base.copy(fullScreen = it, atStart = true)) }
            }

            GroupLabel(stringResource(R.string.alert_group_sound))
            Segments(
                options = AlertSound.values().toList(),
                chosen = alert?.sound,
                label = { stringResource(it.shortLabel) },
                icon = { PrayerAlert(sound = it).soundIcon },
            ) { onChange(base.copy(sound = it).orNothing()) }

            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        onChange(null)
                        close()
                    },
                    enabled = alert != null || mixed,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Icon(painterResource(R.drawable.ic_alert_off), contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(offLabel, Modifier.padding(start = 8.dp))
                }
                Button(onClick = { close() }, modifier = Modifier.padding(start = 12.dp)) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}

/** The name over a group of the sheet's choices, and in a word how many of them can be taken. */
@Composable
private fun GroupLabel(name: String, hint: String? = null) {
    Row(Modifier.padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            name.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        if (hint != null) {
            Text(
                " · $hint",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One of the sheet's choices that can be taken with others: its icon, what it is, and a box that is ticked or not. */
@Composable
private fun TickRow(icon: Int, label: String, ticked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .toggleable(value = ticked, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 52.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        Checkbox(checked = ticked, onCheckedChange = null)
    }
}

/**
 * A choice of one among two or three, side by side in one outline. None is [chosen] where
 * nothing is set yet. A long name takes two lines rather than being cut.
 */
@Composable
private fun <T> Segments(
    options: List<T>,
    chosen: T?,
    label: @Composable (T) -> String,
    icon: ((T) -> Int)? = null,
    onChoose: (T) -> Unit,
) {
    val line = MaterialTheme.colorScheme.outline
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(MaterialTheme.shapes.extraLarge)
            .border(1.dp, line, MaterialTheme.shapes.extraLarge)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            if (index > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(line))
            val on = option == chosen
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onChoose(option) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                if (icon != null) {
                    Icon(
                        painterResource(icon(option)),
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                    )
                }
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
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
