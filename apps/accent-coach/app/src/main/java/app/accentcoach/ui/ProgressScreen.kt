package app.accentcoach.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.accentcoach.PracticeViewModel
import app.accentcoach.core.DayScore
import app.accentcoach.core.Sessions
import app.accentcoach.data.Settings

/** The Progress page: the streak and the week, how clear the reading has been week by week, and how the app coaches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Progress(vm: PracticeViewModel) {
    StreakCard(vm.streak)

    Heading("Clarity, week by week")
    Weeks(vm.weekly)

    Heading("How the app coaches")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Length of the day's session", style = MaterialTheme.typography.bodyLarge)
        Segmented(Sessions.SIZES.map { it to "$it min" }, vm.settings.minutes, vm::size)
    }
    Choice(
        "Accent notes",
        "Also mark sounds that were understood but aren't the native ones. Off, only what makes speech unclear is marked, and the day's sound is the least clear one.",
        vm.settings.accent, vm.settings::accent,
    )
    Choice(
        "Hands-free drills",
        "Each word is said, then the app listens by itself and moves on when it came out right.",
        vm.settings.handsFree, vm.settings::handsFree,
    )

    Heading("A partner for Talk")
    OutlinedTextField(
        value = vm.settings.geminiKey,
        onValueChange = vm.settings::geminiKey,
        label = { Text("Gemini API key") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "Optional. Open aistudio.google.com/api-keys, sign in, make a key and paste it here; it is free. " +
            "With a key, a partner on the Talk page answers what you say and checks your words, fillers and phrasing. " +
            "What you say there is then sent to Google. The key stays on this phone.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Heading("Daily reminder")
    // Android 13 and later ask before the first notification; the time is kept whatever the answer.
    val context = LocalContext.current
    var asked by rememberSaveable { mutableIntStateOf(Settings.OFF) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.remindAt(asked) }
    fun remind(minuteOfDay: Int) {
        val needsAsking = minuteOfDay != Settings.OFF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) {
            asked = minuteOfDay
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.remindAt(minuteOfDay)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((time, name) in TIMES) {
            FilterChip(selected = vm.settings.reminder == time, onClick = { remind(time) }, label = { Text(name) })
        }
    }
    Text(
        "A notification at that time on a day you haven't practised yet. It says nothing once the day's five recordings are done.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The times a reminder can be set for, in minutes after midnight. */
private val TIMES = listOf(Settings.OFF to "Off", 8 * 60 to "8:00", 13 * 60 to "13:00", 19 * 60 to "19:00", 21 * 60 to "21:00")

/** A bar for each of the last weeks, as tall as its sentences and words were clear on average; the last is this week. */
@Composable
private fun Weeks(weeks: List<DayScore?>) {
    if (weeks.all { it == null }) {
        Text(
            "Read a sentence or say one of your words, and how clear it was is kept here week by week.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Clarity by week, oldest first: " + weeks.joinToString(", ") { it?.averageClarity?.let { c -> "$c%" } ?: "nothing" }
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        weeks.forEachIndexed { i, week ->
            val latest = i == weeks.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(week?.averageClarity?.toString() ?: "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.BottomCenter) {
                    val shape = RoundedCornerShape(6.dp)
                    if (week == null) {
                        Box(Modifier.fillMaxWidth().height(6.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
                    } else {
                        Box(
                            Modifier.fillMaxWidth().height((96 * week.averageClarity.coerceIn(4, 100) / 100).dp).clip(shape)
                                .background(if (latest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        )
                    }
                }
                Text(
                    if (latest) "now" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
