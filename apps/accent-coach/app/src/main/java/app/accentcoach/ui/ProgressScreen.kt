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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.accentcoach.PracticeViewModel
import app.accentcoach.core.DayScore
import app.accentcoach.core.Sessions
import app.accentcoach.data.Settings

/** The Progress page: the streak and the week, how clear the reading has been week by week, and the way to the settings. */
@Composable
fun Progress(vm: PracticeViewModel, onSettings: () -> Unit) {
    StreakCard(vm.streak)

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading("Clarity by week", Modifier.weight(1f))
            vm.weekly.lastOrNull()?.let { Note("This week ${it.averageClarity}%") }
        }
        Weeks(vm.weekly)
    }

    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        LinkRow(CoachIcons.Settings, "Settings", "Session length, reminder, coaching, Talk partner", onSettings)
    }
}

/** The settings, a page of Progress's own: the day's session, how the app coaches, and the partner for Talk. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPage(vm: PracticeViewModel, onBack: () -> Unit) {
    BackRow("Progress", onBack)
    Text("Settings", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })

    Over("Daily session", Modifier.padding(top = 6.dp))
    Card(gap = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Length", style = MaterialTheme.typography.titleMedium)
            Segmented(Sessions.SIZES.map { it to "$it min" }, vm.settings.minutes, vm::size)
        }
        Rule()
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reminder", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((time, name) in TIMES) Chip(name, { remind(time) }, selected = vm.settings.reminder == time)
            }
            Note("A notification at that time on a day you haven't practised yet. It says nothing once the day's five recordings are done.")
        }
    }

    Over("Coaching", Modifier.padding(top = 6.dp))
    Card(gap = 14.dp) {
        Choice(
            "Accent notes",
            "Also mark sounds that were understood but aren't the native ones. Off, only what makes speech unclear is marked, and the day's sound is the least clear one.",
            vm.settings.accent, vm.settings::accent,
        )
        Rule()
        Choice(
            "Hands-free drills",
            "Each word is said, then the app listens by itself and moves on when it came out right.",
            vm.settings.handsFree, vm.settings::handsFree,
        )
    }

    Over("Talk partner", Modifier.padding(top = 6.dp))
    Card {
        Field(vm.settings.geminiKey, vm.settings::geminiKey, "Gemini API key", Modifier.fillMaxWidth())
        Row { Chip("Check the key", vm::checkKey) }
        // What Google said to the key: asked and waiting, accepted, or why not.
        vm.keyCheck?.let { said ->
            when {
                said.startsWith("Asking") -> Note(said)
                said.startsWith("Google accepts") -> Fine(said)
                else -> Trouble(said)
            }
        }
        Note(
            "Optional. Open aistudio.google.com/api-keys, sign in, make a key and paste it here; it is free. " +
                "With a key, a partner on the Talk page answers what you say and checks your words, fillers and phrasing. " +
                "What you say there is then sent to Google. The key stays on this phone.",
        )
    }

    VersionFooter()
}

/** The times a reminder can be set for, in minutes after midnight. */
private val TIMES = listOf(Settings.OFF to "Off", 8 * 60 to "8:00", 13 * 60 to "13:00", 19 * 60 to "19:00", 21 * 60 to "21:00")

/** A bar for each of the last weeks, as tall as its sentences and words were clear on average; the last is this week. */
@Composable
private fun Weeks(weeks: List<DayScore?>) {
    if (weeks.all { it == null }) {
        Note("Read a sentence or say one of your words, and how clear it was is kept here week by week.")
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
                Text(
                    week?.averageClarity?.toString() ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (latest) FontWeight.Bold else FontWeight.Normal,
                    color = if (latest) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.BottomCenter) {
                    val shape = RoundedCornerShape(8.dp)
                    if (week == null) {
                        Box(Modifier.fillMaxWidth().height(6.dp).border(1.dp, palette.line, shape))
                    } else {
                        Box(
                            Modifier.fillMaxWidth().height((96 * week.averageClarity.coerceIn(4, 100) / 100).dp).clip(shape)
                                .background(if (latest) palette.voice else palette.voice.copy(alpha = 0.4f)),
                        )
                    }
                }
                Text(
                    if (latest) "now" else "",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
