package app.accentcoach.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.accentcoach.Page
import app.accentcoach.PracticeViewModel
import app.accentcoach.Stage
import app.accentcoach.TalkRun
import app.accentcoach.core.Debrief
import app.accentcoach.core.Talks

/** The Talk page: the settings to talk in, a conversation under way, or what a finished one showed. */
@Composable
fun Talk(vm: PracticeViewModel) {
    val run = vm.talk
    when {
        run == null -> TalkHome(vm)
        run.finished -> TalkEnd(vm, run)
        else -> TalkTurns(vm, run)
    }
}

@Composable
private fun TalkHome(vm: PracticeViewModel) {
    Text(
        "Talk without a script. You are asked something, you answer in your own words, and the questions keep coming. " +
            "Afterwards you see how it flowed: your pace, where you stopped, and what to work on.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Panel {
        if (vm.settings.geminiKey.isBlank()) {
            Heading("Talking by yourself")
            Text(
                "With no partner, the questions are general ones and only your pace and stops are measured. " +
                    "Add a Gemini key on the Progress page and a partner answers what you say, and your words, fillers and phrasing are checked too.",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Heading("Talking with a partner")
            Text(
                "Your Gemini key is set, so a partner answers what you say. Each thing you say here is sent to Google to be heard and answered. Nothing else in the app leaves the phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Heading("Pick a setting")
    Column {
        Talks.SCENES.forEachIndexed { i, scene ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { vm.startTalk(scene) }.padding(vertical = 10.dp)) {
                Text(scene.name, style = MaterialTheme.typography.bodyLarge)
                Text("“${scene.opener}”", fontFamily = Gentium, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** A conversation under way: what the partner said last, large, and under it how the last answer went. */
@Composable
private fun TalkTurns(vm: PracticeViewModel, run: TalkRun) {
    BackRow(if (vm.guided) "Today's session" else "Talk", onBack = { vm.back() }, trailing = run.scene.name)
    Text(run.line, fontFamily = Gentium, fontSize = 30.sp, lineHeight = 37.sp, color = MaterialTheme.colorScheme.onSurface)
    if (vm.stage == Stage.Idle) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = vm::sayLine) { Text("Hear it again") }
        }
    }
    run.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

    when (vm.stage) {
        Stage.Recording -> HeardBox(vm.live, "Take your time. It stops when you have been quiet for a moment, or tap the button.")
        Stage.Analysing -> HeardBox(vm.live, null)
        else -> run.turns.lastOrNull { it.spoke }?.let { last ->
            Outlined {
                Text("Your last answer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (last.said.isNotBlank()) Text(last.said, style = MaterialTheme.typography.bodyLarge)
                last.flow?.let { flow ->
                    Text(
                        "%.1f syllables a second, ".format(flow.rate) + when (flow.pauses.size) {
                            0 -> "with no stops"
                            1 -> "1 stop"
                            else -> "${flow.pauses.size} stops"
                        } + if (last.fillers.isEmpty()) "." else ", ${last.fillers.size} fillers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** What a finished conversation showed: the numbers, the one thing to work on, and the words and phrasings to take away. */
@Composable
private fun TalkEnd(vm: PracticeViewModel, run: TalkRun) {
    val d = Talks.debrief(run.turns)
    BackRow(if (vm.guided) "Today's session" else "Talk", onBack = { vm.back() }, trailing = run.scene.name)
    Text(spoke(d), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
    Text(
        if (d.turns == 0) "Nothing was said." else "of speaking, over ${d.turns} ${if (d.turns == 1) "answer" else "answers"}.",
        style = MaterialTheme.typography.bodyLarge,
    )
    if (d.speakingMs > 0) {
        Outlined {
            Fact("%.1f".format(d.rate), "syllables a second. Four to five is the usual pace of talk.")
            Fact("${d.pauses}", if (d.pauses == 1) "stop in the middle of what you were saying." else "stops in the middle of what you were saying.")
            if (!run.solo) Fact("${d.fillerCount}", if (d.fillers.isEmpty()) "fillers." else "fillers: " + d.fillers.joinToString(", ") { (word, times) -> "$word ×$times" } + ".")
        }
    }
    Panel {
        Heading("For next time")
        Text(d.focus, style = MaterialTheme.typography.bodyLarge)
    }
    if (d.unclear.isNotEmpty()) {
        Heading("Words that were hard to make out")
        d.unclear.forEach { word ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(word, fontFamily = Gentium, fontSize = 22.sp, modifier = Modifier.weight(1f))
                val mine = vm.words.any { it.text.equals(word, ignoreCase = true) }
                TextButton(onClick = { vm.addWord(word) }, enabled = !mine && !vm.adding) { Text(if (mine) "In My words" else "Add to My words") }
            }
        }
    }
    if (d.better.isNotEmpty()) {
        Heading("Said the way a fluent speaker would")
        d.better.forEach { Text(it, fontFamily = Gentium, fontSize = 19.sp, lineHeight = 26.sp) }
    }
    if (run.solo) {
        Text(
            "With a Gemini key on the Progress page, your words, fillers and phrasing are checked as well.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** How long was spent speaking, as it is said: "48 seconds", "2 min 05". */
private fun spoke(d: Debrief): String {
    val seconds = d.speakingMs / 1000
    return if (seconds < 60) "$seconds seconds" else "${seconds / 60} min %02d".format(seconds % 60)
}

@Composable
private fun Fact(number: String, what: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(number, fontFamily = Gentium, fontSize = 26.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 4.dp))
        Text(what, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** What a conversation offers at the bottom: the record button and the way to end it, or after it another go. */
@Composable
internal fun TalkBottom(vm: PracticeViewModel, run: TalkRun, record: () -> Unit) {
    when {
        run.finished -> BottomBar {
            TwoButtons("Talk again", { vm.startTalk(run.scene) }, if (vm.guided) "Today's session" else "Done") { if (vm.guided) vm.show(Page.TODAY) else vm.back() }
        }
        vm.stage == Stage.Recording -> RecordButton(recording = true, level = vm.level, onClick = vm::stopRecording, prompt = "")
        vm.stage == Stage.Analysing -> Analysing(if (run.solo) "Measuring how it flowed…" else "Your partner is listening…")
        else -> {
            RecordButton(recording = false, level = 0f, onClick = record, prompt = "Tap and answer in your own words")
            if (run.spoken > 0) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = vm::finishTalk) { Text("Finish and see how it went") }
                }
            }
        }
    }
}
