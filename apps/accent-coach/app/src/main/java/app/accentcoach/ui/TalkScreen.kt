package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.accentcoach.Page
import app.accentcoach.PracticeViewModel
import app.accentcoach.Stage
import app.accentcoach.TalkRun
import app.accentcoach.core.Debrief
import app.accentcoach.core.Talks

/** The Talk page: the scenes to talk in, a conversation under way, or what a finished one showed. */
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
        "You're asked something and you answer in your own words. Afterwards you see how it flowed: your pace, where you stopped, and what to work on.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Over("Pick a scene", Modifier.padding(top = 4.dp))
    // The scenes two to a row, each with the question it opens on.
    Talks.SCENES.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { scene ->
                Column(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp).clip(RoundedCornerShape(20.dp)).background(palette.card)
                        .clickable(role = Role.Button) { vm.startTalk(scene) }.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(scene.name, style = MaterialTheme.typography.titleMedium)
                    Note("“${scene.opener}”")
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Card(color = palette.fill) {
        if (vm.settings.geminiKey.isBlank()) {
            Heading("Talking by yourself")
            Text(
                "With no partner, the questions are general ones and only your pace and stops are measured. " +
                    "Add a Gemini key in Settings, on the Progress page, and a partner answers what you say, and your words, fillers and phrasing are checked too.",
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
}

/** A conversation under way: what was asked last, and under it how the last answer went. */
@Composable
private fun TalkTurns(vm: PracticeViewModel, run: TalkRun) {
    BackRow(if (vm.guided) "Today's session" else "Talk", onBack = { vm.back() }, trailing = run.scene.name)
    Card {
        Text(run.line, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (vm.stage == Stage.Idle) {
            Row { Chip("Hear it again", vm::sayLine, icon = CoachIcons.Speaker) }
        }
    }
    run.error?.let { Trouble(it) }

    when (vm.stage) {
        Stage.Recording -> HeardBox(vm.live, "Take your time. It stops when you have been quiet for a moment, or tap the button.")
        Stage.Analysing -> HeardBox(vm.live, null)
        else -> run.turns.lastOrNull { it.spoke }?.let { last ->
            // The answer is the learner's own voice, so it sits on the voice's green, set in from the left like a reply.
            Card(Modifier.padding(start = 28.dp), color = palette.voiceTint, gap = 6.dp) {
                Over("Your last answer", color = palette.onVoiceTint)
                if (last.said.isNotBlank()) Text(last.said, style = MaterialTheme.typography.bodyLarge)
                last.flow?.let { flow ->
                    Note(
                        "%.1f syllables a second, ".format(flow.rate) + when (flow.pauses.size) {
                            0 -> "with no stops"
                            1 -> "1 stop"
                            else -> "${flow.pauses.size} stops"
                        } + if (last.fillers.isEmpty()) "." else ", ${last.fillers.size} fillers.",
                        color = palette.onVoiceTint,
                    )
                }
            }
        }
    }
}

/** What a finished conversation showed: the numbers, the one thing to work on, and the words and phrasings to take away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TalkEnd(vm: PracticeViewModel, run: TalkRun) {
    val d = Talks.debrief(run.turns)
    BackRow(if (vm.guided) "Today's session" else "Talk", onBack = { vm.back() }, trailing = run.scene.name)
    Column {
        Text(spoke(d), style = MaterialTheme.typography.displayMedium)
        Text(
            if (d.turns == 0) "Nothing was said." else "of speaking, over ${d.turns} ${if (d.turns == 1) "answer" else "answers"}.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (d.speakingMs > 0) {
        Card {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Figure("%.1f/s".format(d.rate), "Pace · 4 to 5 is usual")
                Figure("${d.pauses}", if (d.pauses == 1) "Stop in mid-phrase" else "Stops in mid-phrase")
                if (!run.solo) Figure("${d.fillerCount}", if (d.fillerCount == 1) "Filler" else "Fillers")
            }
            if (!run.solo && d.fillers.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    d.fillers.forEach { (word, times) ->
                        Text(
                            "$word ×$times",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(palette.closeTint).padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
    Card(color = palette.hero) {
        Over("For next time", color = palette.heroAccent)
        Text(d.focus, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onHero)
    }
    if (d.unclear.isNotEmpty()) {
        Card(padding = PaddingValues(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp), gap = 4.dp) {
            Over("Hard to make out")
            d.unclear.forEach { word ->
                Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(word, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    val mine = vm.words.any { it.text.equals(word, ignoreCase = true) }
                    Chip(
                        if (mine) "In My words" else "Add to My words", { vm.addWord(word) },
                        icon = if (mine) CoachIcons.Check else CoachIcons.Plus, enabled = !mine && !vm.adding,
                    )
                }
            }
        }
    }
    if (d.better.isNotEmpty()) {
        Card {
            Over("A fluent speaker would say")
            d.better.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
    if (run.solo) Note("With a Gemini key in Settings, on the Progress page, your words, fillers and phrasing are checked as well.")
    // An answer the partner never answered has no words written down: its fillers and phrasing weren't looked at.
    val unanswered = run.turns.count { it.spoke && it.said.isBlank() }
    if (!run.solo && unanswered > 0) {
        Note(
            if (unanswered == d.turns) "The partner didn't answer this time, so only your pace and stops were measured."
            else "The partner didn't answer $unanswered of your ${d.turns} answers, so the fillers and phrasings are from the others only.",
        )
    }
}

/** How long was spent speaking, as it is said: "48 seconds", "2 min 05". */
private fun spoke(d: Debrief): String {
    val seconds = d.speakingMs / 1000
    return if (seconds < 60) "$seconds seconds" else "${seconds / 60} min %02d".format(seconds % 60)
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
            RecordButton(recording = false, level = 0f, onClick = record, prompt = "Tap to answer in your own words")
            if (run.spoken > 0) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
                    Press("Finish and see how it went", vm::finishTalk, Modifier.weight(1f), Weight.QUIET, height = 48.dp)
                }
            }
        }
    }
}
