package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
fun ColumnScope.Words(vm: PracticeViewModel) {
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
    Note("Add the words you find hard to say. Each gets its native sounds, and you practise it like a sentence.")
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(typed, { typed = it }, "A word or short phrase", Modifier.weight(1f), enabled = !vm.adding, onDone = add)
        Press("Add", add, icon = CoachIcons.Plus, enabled = !vm.adding && typed.isNotBlank())
    }
    if (vm.adding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), color = palette.voice, trackColor = palette.fill, strokeWidth = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text("Working out how it's said…", style = MaterialTheme.typography.bodyMedium)
        }
    }
    vm.addError?.let { Trouble(it) }

    if (vm.words.isEmpty()) {
        Note("No words yet.")
        return
    }
    Over(if (vm.words.size == 1) "1 word" else "${vm.words.size} words", Modifier.padding(top = 6.dp))
    Card(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), gap = 0.dp) {
        vm.words.forEachIndexed { i, word ->
            if (i > 0) Rule()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 68.dp).clickable(role = Role.Button) { vm.open(word) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(word.text, style = MaterialTheme.typography.titleLarge)
                    Text(ipa(word), fontFamily = Gentium, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Note(word.best?.let { "Best: $it%" } ?: "Not tried yet")
                IconButton(onClick = { vm.removeWord(word) }) {
                    Icon(CoachIcons.Trash, contentDescription = "Remove ${word.text}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** One of the learner's own words: hear it, say it, and see how each sound came out. */
@Composable
private fun ColumnScope.WordPage(vm: PracticeViewModel, word: MyWord) {
    val done = vm.stage is Stage.Done
    BackRow(if (vm.guided) "Today's session" else "My words", onBack = { vm.back() }, trailing = word.best?.let { "Best: $it%" })
    if (!done) Room()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Over("My word")
        Text(word.text, style = if (word.text.length > 10) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayLarge)
        Text(ipa(word), fontFamily = Gentium, fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (word.heard) {
            Note("This isn't in the app's dictionary, so its sounds are the ones heard in the phone's voice. If they look wrong, trust Listen over them.")
        }
    }
    when (val s = vm.stage) {
        Stage.Idle -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListenButtons(onListen = { vm.listen(slow = false) }, onSlowly = { vm.listen(slow = true) })
            }
            if (BuildUp.worthIt(word.words)) {
                Card(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    LinkRow(
                        CoachIcons.BuildUp, "Build it up from the end",
                        "For a long word: say its last syllable, then the last two, and so on back to the whole of it.",
                        vm::startBuildUp,
                    )
                }
            }
        }
        Stage.Recording -> HeardBox(vm.live, null)
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> ResultBody(vm, s.assessment, s.detail)
    }
    if (!done) Room()
}

/** A long word being built up from its end: its syllables as blocks, the ones to say now filled in. */
@Composable
private fun ColumnScope.BuildPage(vm: PracticeViewModel, run: BuildRun) {
    val count = run.steps.size
    val done = vm.stage is Stage.Done
    BackRow("My words", onBack = { vm.back() }, trailing = "${run.at + 1} of $count")
    ProgressLine(run.at / count.toFloat())

    if (!done) Room()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Over(if (run.whole) "Now the whole word" else "Say only the marked part")
        Text(run.word.text, style = MaterialTheme.typography.displaySmall)
        if (!run.whole) Note("Each step adds the syllable before it.")
    }

    // The word's sounds a syllable to a block, those of the piece at hand picked out.
    val phonemes = run.word.words.flatMap { Phonemes.normalize(it.phonemes) }
    val starts = run.steps.sorted()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        starts.forEachIndexed { i, from ->
            val picked = from >= run.from
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(shape)
                    .then(if (picked) Modifier.background(MaterialTheme.colorScheme.primary) else Modifier.background(palette.card).border(1.5.dp, palette.line, shape)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    phonemes.subList(from, starts.getOrNull(i + 1) ?: phonemes.size).joinToString(""),
                    fontFamily = Gentium,
                    fontSize = if (starts.size > 5) 17.sp else 22.sp,
                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                    color = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }

    when (val s = vm.stage) {
        Stage.Idle -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip(if (run.whole) "Hear the word" else "Hear this piece", { vm.listenPiece() }, icon = CoachIcons.Speaker, enabled = !run.preparing)
                if (run.preparing) Note("Getting the voice ready…")
            }
            if (!run.preparing && run.voice == null && !run.whole) {
                Note("The phone's voice couldn't be cut into pieces, so this plays the whole word.")
            }
        }
        Stage.Recording -> HeardBox(vm.live, null)
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> ResultBody(vm, s.assessment, s.detail)
    }
    if (!done) Room()
}

private fun ipa(word: MyWord): String = "/" + word.words.joinToString(" ") { Stress.marked(it) } + "/"
