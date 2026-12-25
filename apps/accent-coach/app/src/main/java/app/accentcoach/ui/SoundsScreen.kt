package app.accentcoach.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.accentcoach.DrillRun
import app.accentcoach.Page
import app.accentcoach.PracticeViewModel
import app.accentcoach.Stage
import app.accentcoach.core.DrillItem
import app.accentcoach.core.DrillResult
import app.accentcoach.core.Drills
import app.accentcoach.core.Lesson
import app.accentcoach.core.ListenRun
import app.accentcoach.core.Listening
import app.accentcoach.core.Said
import app.accentcoach.core.Verdict
import app.accentcoach.core.Where

/** The Sounds page: the sounds as a map or a list, one of their lessons open, its listening round or its drill. */
@Composable
fun Sounds(vm: PracticeViewModel) {
    val lesson = vm.lesson
    val run = vm.drill
    val listening = vm.listening
    when {
        lesson == null -> SoundsHome(vm)
        listening != null -> if (listening.finished) ListenEnd(vm, listening) else ListenStep(vm, listening)
        run == null -> LessonPage(vm, lesson)
        run.finished -> DrillEnd(vm, run)
        else -> DrillStep(vm, run)
    }
}

@Composable
private fun SoundsHome(vm: PracticeViewModel) {
    var list by rememberSaveable { mutableStateOf(false) }
    Text(
        "${vm.lessons.count { vm.practice.learned(it) }} of ${vm.lessons.size} learned",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // The same lessons two ways: where each sound is made in the mouth, or one under another.
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainer).padding(3.dp)) {
        for ((name, isList) in listOf("Map" to false, "List" to true)) {
            val chosen = list == isList
            Text(
                name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (chosen) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable(role = Role.Tab) { list = isList }
                    .padding(vertical = 10.dp),
            )
        }
    }
    if (list) LessonList(vm) else SoundMap(vm)
}

/** How [lesson] is going, for the way its sound is drawn. */
private fun going(vm: PracticeViewModel, lesson: Lesson): Going {
    val report = vm.sounds.firstOrNull { lesson.single && lesson.teaches(it.sound) }
    return when {
        vm.session?.lesson == lesson.id -> Going.TODAY
        report != null && report.weak -> if (report.share < 0.5f) Going.WRONG else Going.CLOSE
        vm.practice.learned(lesson) -> Going.LEARNED
        vm.practice.drills[lesson.id] != null -> Going.TRIED
        else -> Going.UNTRIED
    }
}

/** What stands for a lesson on the map: its sound, or for one on endings or beginnings its first run of sounds with a stroke where the rest of the word is. */
private fun token(lesson: Lesson): String = lesson.targets.first().joinToString("").let {
    when (lesson.where) {
        Where.ANY -> it
        Where.START -> "$it-"
        Where.END -> "-$it"
    }
}

/** Where each vowel's lesson sits on the vowel chart, across and down, as parts of a thousand: front to back, high to low. */
private val VOWELS = mapOf(
    "long-ee" to (111 to 167), "short-i" to (243 to 339), "bed" to (271 to 586), "cat" to (351 to 833),
    "bird" to (511 to 339), "schwa" to (534 to 586), "cup" to (700 to 640),
    "short-oo" to (734 to 339), "long-oo" to (871 to 167), "hot" to (871 to 833),
)
private val GLIDES = listOf("ay", "oh")

/** The consonants' lessons by where in the mouth each is made, from the front to the back. */
private val CONSONANTS = listOf(
    "Teeth" to listOf("th", "th-voiced"),
    "Lips" to listOf("p", "v", "w"),
    "Ridge behind the teeth" to listOf("l", "r", "z", "flap-t"),
    "Roof of the mouth" to listOf("sh", "ch", "j"),
    "Back and throat" to listOf("ng", "h"),
    "Endings and runs" to listOf("voiced-ends", "start-clusters", "end-clusters"),
)

/** The lessons as a map of the mouth: the vowels on the vowel chart, the consonants by where they are made. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundMap(vm: PracticeViewModel) {
    val byId = vm.lessons.associateBy { it.id }
    val line = MaterialTheme.colorScheme.outlineVariant
    val ground = MaterialTheme.colorScheme.surfaceContainerLow

    Heading("Vowels, by where the tongue is")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text("front, high", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("back, high", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().aspectRatio(350f / 186f).drawBehind {
                // The vowel chart: wide at the top, where the tongue is high, and slanting in at the front as the jaw opens.
                fun at(x: Float, y: Float) = Offset(size.width * x / 350f, size.height * y / 186f)
                val chart = Path().apply {
                    moveTo(at(22f, 10f).x, at(22f, 10f).y)
                    lineTo(at(328f, 10f).x, at(328f, 10f).y)
                    lineTo(at(328f, 176f).x, at(328f, 176f).y)
                    lineTo(at(120f, 176f).x, at(120f, 176f).y)
                    close()
                }
                drawPath(chart, ground)
                drawPath(chart, line, style = Stroke(1.5.dp.toPx()))
                drawLine(line, at(55f, 66f), at(328f, 66f), 1.dp.toPx())
                drawLine(line, at(88f, 121f), at(328f, 121f), 1.dp.toPx())
                drawLine(line, at(176f, 10f), at(200f, 176f), 1.dp.toPx())
            },
        ) {
            for ((id, at) in VOWELS) {
                val lesson = byId[id] ?: continue
                SoundToken(
                    token(lesson), lesson.title, going(vm, lesson), onClick = { vm.open(lesson) },
                    modifier = Modifier.offset(x = maxWidth * (at.first / 1000f) - 20.dp, y = maxHeight * (at.second / 1000f) - 20.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Glides", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            GLIDES.mapNotNull { byId[it] }.forEach { lesson -> SoundToken(token(lesson), lesson.title, going(vm, lesson), onClick = { vm.open(lesson) }) }
        }
    }

    Heading("Consonants, by where they are made")
    // A lesson that has no place here yet still gets one, at the end.
    val placed = VOWELS.keys + GLIDES + CONSONANTS.flatMap { it.second }
    val groups = CONSONANTS + listOf("More" to vm.lessons.map { it.id }.filterNot { it in placed })
    groups.filter { (_, ids) -> ids.any { it in byId } }.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            pair.forEach { (name, ids) ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ids.mapNotNull { byId[it] }.forEach { lesson -> SoundToken(token(lesson), lesson.title, going(vm, lesson), onClick = { vm.open(lesson) }) }
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Text(
        "Filled is learned, yellow is today's, a red or dotted ring needs work, grey is not tried yet. Tap a sound for its lesson.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LessonList(vm: PracticeViewModel) {
    vm.lessons.forEachIndexed { i, lesson ->
        val first = lesson.group != vm.lessons.getOrNull(i - 1)?.group
        if (lesson.group.isNotEmpty() && first) Heading(lesson.group, Modifier.padding(top = 6.dp))
        val best = vm.practice.drills[lesson.id]
        val learned = vm.practice.learned(lesson)
        Column {
            if (!first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { vm.open(lesson) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SoundToken(token(lesson), lesson.title, going(vm, lesson), onClick = { vm.open(lesson) }, modifier = Modifier.width(56.dp))
                Column(Modifier.weight(1f)) {
                    Text(lesson.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        when {
                            best == null -> "Not tried yet"
                            learned -> "Learned. Best: $best of ${lesson.items.size}"
                            else -> "Best so far: $best of ${lesson.items.size}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (learned) Icon(Icons.Rounded.Check, contentDescription = "Learned", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** A lesson: the sound, how it is made, the usual slip, and its words to hear before the drill. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonPage(vm: PracticeViewModel, lesson: Lesson) {
    BackRow(if (vm.guided) "Today's session" else "Sounds", onBack = { vm.back() })
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Glyph(lesson.badge.removeSuffix("…"))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            if (!lesson.single) Text("/${lesson.sound}/", fontFamily = Gentium, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Panel {
        Heading("How it's made")
        Text(lesson.made, style = MaterialTheme.typography.bodyLarge)
    }
    Heading("The usual slip")
    Text(lesson.slip, style = MaterialTheme.typography.bodyLarge)

    Heading("Hear it in words")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        lesson.words.forEach { word -> WordChip(word.text) { vm.listen(slow = false, text = word.text) } }
    }
    if (lesson.pairs.isNotEmpty()) {
        Heading("Pairs it tells apart")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            lesson.pairs.forEach { (with, without) -> WordChip("${with.text} or ${without.text}") { vm.listen(slow = true, text = "${with.text}, ${without.text}") } }
        }
    }

    Choice(
        "Hands-free drill",
        "Each word is said, then the app listens by itself and moves on when it came out right.",
        vm.settings.handsFree, vm.settings::handsFree,
    )

    val notes = listOfNotNull(
        vm.practice.listens[lesson.id]?.let { "Best by ear: $it of ${Listening.QUESTIONS}." },
        vm.practice.drills[lesson.id]?.let { if (vm.practice.learned(lesson)) "Learned. Best: $it of ${lesson.items.size}." else "Best so far: $it of ${lesson.items.size}." },
    )
    notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** A word to tap and hear, set as the words to be said are. */
@Composable
private fun WordChip(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Text(text, fontFamily = Gentium, fontSize = 18.sp, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** A lesson's two ways on: hearing the sound apart first, where it has pairs to tell apart, and saying it. */
@Composable
internal fun LessonBottom(vm: PracticeViewModel, lesson: Lesson) {
    BottomBar {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (lesson.pairs.isNotEmpty()) {
                OutlinedButton(onClick = vm::startListening, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(CoachIcons.Ear, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("By ear first")
                }
            }
            Button(onClick = vm::startDrill, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(CoachIcons.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start the drill")
            }
        }
    }
}

/** One item of a drill: the word or pair to say, then how its sound came out. */
@Composable
private fun DrillStep(vm: PracticeViewModel, run: DrillRun) {
    val item = run.item ?: return
    val count = run.items.size
    BackRow(run.lesson.title, onBack = { vm.back() }, trailing = "${run.at + 1} of $count")
    LinearProgressIndicator(progress = { run.at / count.toFloat() }, modifier = Modifier.fillMaxWidth())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (item.isPair) "Say both, one after the other" else "Say the word",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(item.text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
        NativeSounds(run.lesson, item)
        if (vm.stage == Stage.Idle) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListenButtons(onListen = { vm.listen(slow = false) }, onSlowly = { vm.listen(slow = true) })
            }
        }
    }

    when (vm.stage) {
        Stage.Idle -> Unit
        Stage.Recording -> HeardBox(vm.live, "Listening. Tap the button to stop when you've finished.")
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> run.result?.let { StepResult(run, it) }
    }
}

/** The item's native sounds, the ones the drill judges under the highlighter. */
@Composable
private fun NativeSounds(lesson: Lesson, item: DrillItem) {
    val judged = SpanStyle(background = palette.highlighter, color = palette.onHighlighter, fontWeight = FontWeight.Bold)
    Text(
        buildAnnotatedString {
            append("/")
            Drills.sounds(lesson, item).forEachIndexed { w, word ->
                if (w > 0) append(" ")
                for ((sound, counts) in word) if (counts) withStyle(judged) { append(sound) } else append(sound)
            }
            append("/")
        },
        fontFamily = Gentium,
        fontSize = 22.sp,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun StepResult(run: DrillRun, result: DrillResult) {
    Text(saidLabel(result.said), style = MaterialTheme.typography.headlineMedium, color = saidColor(result.said))
    Text(
        when (result.said) {
            Said.UNHEARD -> "I didn't hear anything. Try again a little closer to the phone."
            Said.NATIVE -> when {
                run.item?.isPair == true -> "The two words came out different, each with its own sound."
                run.lesson.single -> "That was a native /${run.lesson.sound}/."
                else -> "Those sounds came out native."
            }
            else -> result.judged.filter { it.verdict != Verdict.OK }.joinToString(" ") {
                if (it.heard == null) "/${it.expected}/ wasn't heard." else "I heard /${it.heard}/ where /${it.expected}/ belongs."
            }.ifEmpty { "A vowel that isn't in the word was heard among the consonants." }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    if (result.said != Said.UNHEARD) {
        Marked(result.assessment.words)
        Text(
            when {
                run.item?.isPair == true -> "Only the sound the two words differ in counts here."
                run.lesson.single -> "Only the /${run.lesson.sound}/ counts here."
                else -> "Only the sounds picked out above count here."
            } + " Everything I heard: /" + result.assessment.heard.joinToString("") + "/",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (result.said == Said.CLOSE || result.said == Said.OFF) {
        Panel {
            Heading("How it's made")
            Text(run.lesson.made, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The end of a drill: how many of its items were native, and whether that makes the lesson learned. */
@Composable
private fun DrillEnd(vm: PracticeViewModel, run: DrillRun) {
    val count = run.items.size
    val learned = Drills.learned(run.native, count)
    BackRow(run.lesson.title, onBack = { vm.back() })
    Text("${run.native} of $count native", style = MaterialTheme.typography.displaySmall, color = if (learned) MaterialTheme.colorScheme.primary else palette.close)
    Text(
        when {
            // A short drill is practice for the day; only the whole one says whether the lesson is learned.
            !run.whole -> "A short drill for today. The lesson's whole drill, from its page, is the one that counts towards learning it."
            learned -> "That is three in four or better, so this lesson is learned."
            else -> "Three in four makes the lesson learned. Read how the sound is made once more and have another go."
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    Outlined {
        run.items.forEachIndexed { i, item ->
            val said = run.results[i]?.said ?: Said.UNHEARD
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(saidColor(said))
                Text(item.text, fontFamily = Gentium, fontSize = 19.sp, modifier = Modifier.weight(1f))
                Text(saidLabel(said), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun DrillEndBottom(vm: PracticeViewModel) {
    BottomBar {
        if (vm.guided) {
            TwoButtons("Drill again", vm::startDrill, "Today's session") { vm.show(Page.TODAY) }
        } else {
            TwoButtons("Drill again", vm::startDrill, "Back to the lesson") { vm.back() }
        }
    }
}

/** One question of a listening round: a word is played, and the learner picks which of the pair it was. */
@Composable
private fun ListenStep(vm: PracticeViewModel, run: ListenRun) {
    val question = run.question ?: return
    val answer = run.answer
    val count = run.questions.size
    BackRow(run.lesson.title, onBack = { vm.back() }, trailing = "${run.at + 1} of $count")
    LinearProgressIndicator(progress = { run.at / count.toFloat() }, modifier = Modifier.fillMaxWidth())

    Text("Which word did you hear?", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
    Row(verticalAlignment = Alignment.CenterVertically) { ListenButtons(onListen = vm::sayQuestion, onSlowly = { vm.listen(slow = true, text = question.said.text) }, listen = "Play it again") }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        question.options.forEach { option ->
            // Once answered, the word that was played is filled in, and a wrong pick is marked in red.
            val played = answer != null && option == question.said
            val wrong = answer != null && option == answer && option != question.said
            OutlinedButton(
                onClick = { vm.answer(option) },
                modifier = Modifier.weight(1f).height(72.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(if (wrong) 2.5.dp else 1.5.dp, if (wrong) palette.wrong else MaterialTheme.colorScheme.outline),
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    containerColor = if (played) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (played) MaterialTheme.colorScheme.onPrimary else if (wrong) palette.wrong else MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text(option.text, fontFamily = Gentium, fontSize = 26.sp, fontWeight = FontWeight.Normal)
            }
        }
    }
    if (answer != null) {
        val right = answer == question.said
        Text(
            if (right) "Right." else "It was \"${question.said.text}\".",
            style = MaterialTheme.typography.titleMedium,
            color = if (right) MaterialTheme.colorScheme.primary else palette.wrong,
        )
    }
}

/** The end of a listening round: how many were picked right, and what to do next. */
@Composable
private fun ListenEnd(vm: PracticeViewModel, run: ListenRun) {
    val count = run.questions.size
    val passed = Listening.passed(run.right, count)
    BackRow(run.lesson.title, onBack = { vm.back() })
    Text("${run.right} of $count right", style = MaterialTheme.typography.displaySmall, color = if (passed) MaterialTheme.colorScheme.primary else palette.close)
    Text(
        if (passed) "You can hear the difference. Now make it: start the drill."
        else "The two still sound alike to you some of the time, and a sound you can't hear is hard to make. " +
            "Play the pairs slowly on the lesson's page, then try the round again.",
        style = MaterialTheme.typography.bodyLarge,
    )
    Outlined {
        run.questions.forEachIndexed { i, question ->
            val right = run.answers[i] == question.said
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(if (right) MaterialTheme.colorScheme.primary else palette.wrong)
                Text(question.said.text, fontFamily = Gentium, fontSize = 19.sp, modifier = Modifier.weight(1f))
                Text(
                    if (right) "heard right" else "taken for \"${run.answers[i]?.text}\"",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** What a listening round offers at the bottom: once a question is answered, hearing both words and going on; at its end, another go or the drill. */
@Composable
internal fun ListenBottom(vm: PracticeViewModel, run: ListenRun) {
    val question = run.question
    when {
        run.finished -> BottomBar {
            if (vm.guided) {
                TwoButtons("Again", vm::startListening, "Today's session") { vm.show(Page.TODAY) }
            } else {
                TwoButtons("Again", vm::startListening, "Start the drill", vm::startDrill)
            }
        }
        question != null && run.answer != null -> BottomBar {
            TwoButtons(
                "Hear both", { vm.listen(slow = true, text = question.options.joinToString(", ") { it.text }) },
                if (run.at == run.questions.lastIndex) "Finish" else "Next", vm::nextQuestion,
            )
        }
        else -> Unit
    }
}

private fun saidLabel(said: Said): String = when (said) {
    Said.NATIVE -> "Native"
    Said.CLOSE -> "Close"
    Said.OFF -> "Not yet"
    Said.UNHEARD -> "Nothing heard"
}

@Composable
private fun saidColor(said: Said): Color = when (said) {
    Said.NATIVE -> MaterialTheme.colorScheme.primary
    Said.CLOSE -> palette.close
    Said.OFF -> palette.wrong
    Said.UNHEARD -> palette.missing
}
