package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.accentcoach.BuildRun
import app.accentcoach.PracticeViewModel
import app.accentcoach.Stage
import app.accentcoach.core.BuildUp
import app.accentcoach.core.MyWord
import app.accentcoach.core.Phonemes
import app.accentcoach.core.Stress

/** The My words page: the words the learner added, one of them open to practise, or being built up from its end. */
@Composable
fun Words(vm: PracticeViewModel) {
    val word = vm.word
    val build = vm.build
    when {
        word == null -> WordList(vm)
        build != null -> BuildPage(vm, build)
        else -> WordPage(vm, word)
    }
}

@Composable
private fun WordList(vm: PracticeViewModel) {
    var typed by rememberSaveable { mutableStateOf("") }
    val add = { vm.addWord(typed) { typed = "" } }

    ReadSwitch(vm)
    Text(
        "Add the words you find hard to say. Each gets its native sounds, and you practise it like a sentence.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text("A word or short phrase") },
            singleLine = true,
            enabled = !vm.adding,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.weight(1f),
        )
        Button(onClick = add, enabled = !vm.adding && typed.isNotBlank(), modifier = Modifier.height(52.dp)) { Text("Add") }
    }
    if (vm.adding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text("Working out how it's said…", style = MaterialTheme.typography.bodyMedium)
        }
    }
    vm.addError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

    if (vm.words.isEmpty()) {
        Text("No words yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Heading(if (vm.words.size == 1) "1 word" else "${vm.words.size} words")
    }
    Column {
        vm.words.forEachIndexed { i, word ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { vm.open(word) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(word.text, fontFamily = Gentium, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(ipa(word), fontFamily = Gentium, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                    Text(
                        word.best?.let { "Best: $it%" } ?: "Not tried yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.removeWord(word) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove ${word.text}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** One of the learner's own words: hear it, say it, and see how each sound came out. */
@Composable
private fun WordPage(vm: PracticeViewModel, word: MyWord) {
    BackRow(if (vm.guided) "Today's session" else "My words", onBack = { vm.back() }, trailing = word.best?.let { "Best: $it%" })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("My word", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(word.text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
        Text(ipa(word), fontFamily = Gentium, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
        if (word.heard) {
            Text(
                "This isn't in the app's dictionary, so its sounds are the ones heard in the phone's voice. " +
                    "If they look wrong, trust Listen over them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (vm.stage == Stage.Idle) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListenButtons(onListen = { vm.listen(slow = false) }, onSlowly = { vm.listen(slow = true) })
            }
            if (BuildUp.worthIt(word.words)) {
                OutlinedButton(onClick = vm::startBuildUp) {
                    Icon(CoachIcons.BuildUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Build it up from the end")
                }
                Text(
                    "For a long word: say its last syllable, then the last two, and so on back to the whole of it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    when (val s = vm.stage) {
        Stage.Idle -> Unit
        Stage.Recording -> HeardBox(vm.live, "Listening. Tap the button to stop when you've finished.")
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> ResultBody(vm, s.assessment, s.detail)
    }
}

/** A long word being built up from its end: its syllables as blocks, the ones to say now under the highlighter. */
@Composable
private fun BuildPage(vm: PracticeViewModel, run: BuildRun) {
    val count = run.steps.size
    BackRow("My words", onBack = { vm.back() }, trailing = "${run.at + 1} of $count")
    LinearProgressIndicator(progress = { run.at / count.toFloat() }, modifier = Modifier.fillMaxWidth())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(run.word.text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
        Text(
            if (run.whole) "Now the whole word." else "Say only the yellow part. Each step adds the syllable before it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // The word's sounds a syllable to a block, those of the piece at hand picked out.
    val phonemes = run.word.words.flatMap { Phonemes.normalize(it.phonemes) }
    val starts = run.steps.sorted()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        starts.forEachIndexed { i, from ->
            val picked = from >= run.from
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(shape)
                    .then(if (picked) Modifier.background(palette.highlighter) else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    phonemes.subList(from, starts.getOrNull(i + 1) ?: phonemes.size).joinToString(""),
                    fontFamily = Gentium,
                    fontSize = if (starts.size > 5) 17.sp else 22.sp,
                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                    color = if (picked) palette.onHighlighter else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }

    if (vm.stage == Stage.Idle) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.listenPiece() }, enabled = !run.preparing) { Text(if (run.whole) "Hear the word" else "Hear this piece") }
            if (run.preparing) Text("Getting the voice ready…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!run.preparing && run.voice == null && !run.whole) {
            Text(
                "The phone's voice couldn't be cut into pieces, so this plays the whole word.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    when (val s = vm.stage) {
        Stage.Idle -> Unit
        Stage.Recording -> HeardBox(vm.live, "Listening. Tap the button to stop when you've finished.")
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> ResultBody(vm, s.assessment, s.detail)
    }
}

private fun ipa(word: MyWord): String = "/" + word.words.joinToString(" ") { Stress.marked(it) } + "/"
