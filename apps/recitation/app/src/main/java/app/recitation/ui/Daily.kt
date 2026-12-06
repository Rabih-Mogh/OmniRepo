package app.recitation.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.recitation.R
import app.recitation.data.Settings
import app.recitation.data.Summary
import app.recitation.prepare.Reminder
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The targets offered: verses to recite to the phone each day; 0 is none. */
val TARGETS = listOf(0, 3, 5, 10, 20)

/**
 * What today asks for, at the head of the Practise tab: how many verses were recited
 * against the day's target, how many verses put right earlier have come back to be
 * recited again ([due]), and how many rules learned are to be done again ([again]).
 */
@Composable
fun TodayCard(summary: Summary, due: Int, again: Int, onChange: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(modifier.testTag("today"), colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.today_title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onChange, modifier = Modifier.testTag("daily-change")) { Text(stringResource(R.string.daily_change)) }
            }
            Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Recited(summary)
                if (due > 0) Text(stringResource(R.string.today_due, due), Modifier.testTag("today-due"), style = MaterialTheme.typography.bodyMedium)
                if (again > 0) Text(stringResource(R.string.today_again, again), Modifier.testTag("today-again"), style = MaterialTheme.typography.bodyMedium)
                if (due == 0 && again == 0) Text(stringResource(R.string.today_clear), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** [minutes] past midnight as the phone writes a time of day. */
@Composable
fun clockTime(minutes: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return LocalTime.of(minutes / 60 % 24, minutes % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
}

/**
 * The choices for the day's reciting: how many verses ([target]; one of [TARGETS]), and
 * whether to be reminded ([reminder]) and when ([at], in minutes past midnight).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyContent(target: Int, reminder: Boolean, at: Int, onTarget: (Int) -> Unit, onReminder: (Boolean) -> Unit, onTime: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.daily_target), style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (verses in TARGETS) {
                FilterChip(
                    selected = verses == target, onClick = { onTarget(verses) }, modifier = Modifier.testTag("target-$verses"),
                    label = { Text(if (verses == 0) stringResource(R.string.daily_none) else stringResource(R.string.number, verses)) },
                    // The one chosen is filled in the app's colour: told apart at a glance, by day and by night.
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primary, selectedLabelColor = colors.onPrimary),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.daily_reminder), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = reminder, onCheckedChange = onReminder, modifier = Modifier.testTag("reminder-switch"))
        }
        Text(stringResource(R.string.daily_reminder_body), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        if (reminder) TextButton(onClick = onTime, modifier = Modifier.testTag("reminder-time")) { Text(stringResource(R.string.daily_time, clockTime(at))) }
    }
}

/**
 * The same, in a box of its own, kept as it is changed. Turning the reminder on asks, on
 * Android 13 and later, for leave to show notifications; refused, it stays off. The time
 * is chosen on the phone's own clock face.
 */
@Composable
fun DailyDialog(target: Int, onTarget: (Int) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var reminder by remember { mutableStateOf(Settings.reminder(context)) }
    var at by remember { mutableIntStateOf(Settings.reminderAt(context)) }
    fun remind(on: Boolean) {
        reminder = on
        Settings.setReminder(context, on)
        Reminder.set(context)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> remind(granted) }
    SheetDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.daily_title)) },
        text = {
            DailyContent(
                target, reminder, at,
                onTarget = { Settings.setReciteTarget(context, it); onTarget(it) },
                onReminder = { on ->
                    val needsAsking = on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    if (needsAsking) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else remind(on)
                },
                onTime = {
                    TimePickerDialog(context, { _, hour, minute ->
                        at = hour * 60 + minute
                        Settings.setReminderAt(context, at)
                        Reminder.set(context)
                    }, at / 60, at % 60, DateFormat.is24HourFormat(context)).show()
                },
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
