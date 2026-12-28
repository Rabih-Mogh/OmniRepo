package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
fun ColumnScope.Sounds(vm: PracticeViewModel) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundsHome(vm: PracticeViewModel) {
    var list by rememberSaveable { mutableStateOf(false) }
    // The same lessons two ways: where each sound is made in the mouth, or one under another.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(listOf(false to "Map", true to "List"), list, { list = it }, Modifier.weight(1f))
        Text("${vm.lessons.count { vm.practice.learned(it) }} of ${vm.lessons.size} learned", style = MaterialTheme.typography.titleSmall)
    }
    if (list) {
        LessonList(vm)
    } else {
        // What each way of drawing a sound means, before the sounds themselves.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Key("Today") { Modifier.background(MaterialTheme.colorScheme.primary) }
            Key("Learned") { Modifier.background(palette.voiceTint).border(1.5.dp, palette.voice, CircleShape) }
            Key("Tried") { Modifier.background(palette.card).border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) }
            Key("Slightly off") { Modifier.background(palette.card).border(2.5.dp, palette.close, CircleShape) }
            Key("Another sound") { Modifier.background(palette.card).border(2.5.dp, palette.wrong, CircleShape) }
            Key("Not tried") { Modifier.background(palette.card).border(1.5.dp, palette.line, CircleShape) }
        }
        SoundMap(vm)
    }
}

/** One entry of the map's key: a small token drawn the way the map draws it, and what that means. */
@Composable
private fun Key(name: String, look: @Composable () -> Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(14.dp).clip(CircleShape).then(look()))
        Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
    val line = palette.line
    val ground = MaterialTheme.colorScheme.background

    Card(padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Over("Vowels", Modifier.weight(1f))
            Note("front of the mouth ← → back")
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().aspectRatio(350f / 200f).drawBehind {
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
                    modifier = Modifier.offset(x = maxWidth * (at.first / 1000f) - 22.dp, y = maxHeight * (at.second / 1000f) - 22.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Note("Glides")
            GLIDES.mapNotNull { byId[it] }.forEach { lesson -> SoundToken(token(lesson), lesson.title, going(vm, lesson), onClick = { vm.open(lesson) }) }
        }
    }

    Card(padding = PaddingValues(16.dp)) {
        Over("Consonants")
        // A lesson that has no place here yet still gets one, at the end.
        val placed = VOWELS.keys + GLIDES + CONSONANTS.flatMap { it.second }
        val groups = CONSONANTS + listOf("More" to vm.lessons.map { it.id }.filterNot { it in placed })
        groups.filter { (_, ids) -> ids.any { it in byId } }.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (name, ids) ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Note(name)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ids.mapNotNull { byId[it] }.forEach { lesson -> SoundToken(token(lesson), lesson.title, going(vm, lesson), onClick = { vm.open(lesson) }) }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LessonList(vm: PracticeViewModel) {
    // The lessons under the name of their group, each group on a card of its own.
    val groups = mutableListOf<Pair<String, MutableList<Lesson>>>()
    for (lesson in vm.lessons) {
        if (groups.lastOrNull()?.first == lesson.group) groups.last().second += lesson else groups += lesson.group to mutableListOf(lesson)
    }
    for ((group, lessons) in groups) {
        if (group.isNotEmpty()) Over(group, Modifier.padding(top = 6.dp))
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), gap = 0.dp) {
            lessons.forEachIndexed { i, lesson ->
                val best = vm.practice.drills[lesson.id]
                val how = going(vm, lesson)
                if (i > 0) Rule()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button) { vm.open(lesson) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoundToken(token(lesson), lesson.title, how, onClick = null)
                    Column(Modifier.weight(1f)) {
                        Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                        Note(
                            when {
                                best == null -> "Not tried yet"
                                vm.practice.learned(lesson) -> "Learned. Best: $best of ${lesson.items.size}"
                                else -> "Best so far: $best of ${lesson.items.size}"
                            },
                        )
                    }
                    if (how == Going.TODAY) {
                        Text(
                            "Today",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Icon(CoachIcons.Chevron, contentDescription = null, modifier = Modifier.size(20.dp))
                }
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
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
            if (!lesson.single) Text("/${lesson.sound}/", fontFamily = Gentium, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            vm.practice.drills[lesson.id]?.let {
                Note(if (vm.practice.learned(lesson)) "Learned. Best: $it of ${lesson.items.size}." else "Best so far: $it of ${lesson.items.size}.")
            }
            vm.practice.listens[lesson.id]?.let { Note("Best by ear: $it of ${Listening.QUESTIONS}.") }
        }
    }
    Card {
        Over("How it's made")
        Text(lesson.made, style = MaterialTheme.typography.bodyLarge)
    }
    Card {
        Over("The usual slip", color = palette.wrong)
        Text(lesson.slip, style = MaterialTheme.typography.bodyLarge)
    }

    Over("Hear it in words", Modifier.padding(top = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lesson.words.forEach { word -> Chip(word.text, { vm.listen(slow = false, text = word.text) }, icon = CoachIcons.Speaker, ground = palette.card) }
    }
    if (lesson.pairs.isNotEmpty()) {
        Over("Pairs it tells apart", Modifier.padding(top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lesson.pairs.forEach { (with, without) ->
                Chip("${with.text} or ${without.text}", { vm.listen(slow = true, text = "${with.text}, ${without.text}") }, icon = CoachIcons.Speaker, ground = palette.card)
            }
        }
    }

    Card(padding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
        Choice("Hands-free drill", "Each word is said, then the app listens by itself and moves on when it came out right.", vm.settings.handsFree, vm.settings::handsFree)
    }
}

/** A lesson's two ways on: hearing the sound apart first, where it has pairs to tell apart, and saying it. */
@Composable
internal fun LessonBottom(vm: PracticeViewModel, lesson: Lesson) {
    BottomBar {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (lesson.pairs.isNotEmpty()) Press("By ear first", vm::startListening, Modifier.weight(1f), Weight.QUIET, icon = CoachIcons.Ear)
            Press("Start the drill", vm::startDrill, Modifier.weight(1f), icon = CoachIcons.Mic)
        }
    }
}

/** One item of a drill: the word or pair to say, alone in the middle of the page, then how its sound came out. */
@Composable
private fun ColumnScope.DrillStep(vm: PracticeViewModel, run: DrillRun) {
    val item = run.item ?: return
    val count = run.items.size
    val done = vm.stage is Stage.Done
    BackRow(run.lesson.title, onBack = { vm.back() }, trailing = "${run.at + 1} of $count")
    ProgressLine(run.at / count.toFloat())

    if (!done) Room()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Over(if (item.isPair) "Say both, one after the other" else "Say the word")
        Text(item.text, style = if (item.text.length > 10) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayLarge)
        NativeSounds(run.lesson, item)
    }
    when (vm.stage) {
        Stage.Idle -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ListenButtons(onListen = { vm.listen(slow = false) }, onSlowly = { vm.listen(slow = true) })
        }
        Stage.Recording -> HeardBox(vm.live, null)
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> run.result?.let { StepResult(run, it) }
    }
    if (!done) Room()
}

/** The item's native sounds, the ones the drill judges picked out in green. */
@Composable
private fun NativeSounds(lesson: Lesson, item: DrillItem) {
    val judged = SpanStyle(background = palette.voiceTint, color = palette.onVoiceTint, fontWeight = FontWeight.Bold)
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
        fontSize = 24.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StepResult(run: DrillRun, result: DrillResult) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            when (result.said) {
                Said.NATIVE -> Badge(CoachIcons.Check, palette.voiceTint, palette.onVoiceTint)
                Said.CLOSE -> Badge(CoachIcons.Ear, palette.closeTint, palette.close)
                Said.OFF -> Badge(CoachIcons.Close, palette.wrongTint, palette.wrong)
                Said.UNHEARD -> Badge(CoachIcons.Mic, palette.fill, palette.missing)
            }
            Column(Modifier.weight(1f)) {
                Text(saidLabel(result.said), style = MaterialTheme.typography.titleLarge)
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
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (result.said != Said.UNHEARD) {
            Rule()
            Marked(result.assessment.words)
            Note(
                when {
                    run.item?.isPair == true -> "Only the sound the two words differ in counts here."
                    run.lesson.single -> "Only the /${run.lesson.sound}/ counts here."
                    else -> "Only the sounds picked out above count here."
                } + " Everything I heard: /" + result.assessment.heard.joinToString("") + "/",
            )
        }
    }
    if (result.said == Said.CLOSE || result.said == Said.OFF) {
        Card {
            Over("How it's made")
            Text(run.lesson.made, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The end of a drill: how many of its items were native, and whether that makes the lesson learned. */
@Composable
private fun DrillEnd(vm: PracticeViewModel, run: DrillRun) {
    val count = run.items.size
    val learned = Drills.learned(run.native, count)
    BackRow(run.lesson.title, onBack = { vm.back() })
    Text("${run.native} of $count native", style = MaterialTheme.typography.displaySmall, color = if (learned) palette.voice else palette.close)
    Text(
        when {
            // A short drill is practice for the day; only the whole one says whether the lesson is learned.
            !run.whole -> "A short drill for today. The lesson's whole drill, from its page, is the one that counts towards learning it."
            learned -> "That is three in four or better, so this lesson is learned."
            else -> "Three in four makes the lesson learned. Read how the sound is made once more and have another go."
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    Card(padding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), gap = 0.dp) {
        run.items.forEachIndexed { i, item ->
            val said = run.results[i]?.said ?: Said.UNHEARD
            Row(Modifier.heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(saidColor(said))
                Text(item.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Note(saidLabel(said))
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
private fun ColumnScope.ListenStep(vm: PracticeViewModel, run: ListenRun) {
    val question = run.question ?: return
    val answer = run.answer
    val count = run.questions.size
    BackRow(run.lesson.title, onBack = { vm.back() }, trailing = "${run.at + 1} of $count")
    ProgressLine(run.at / count.toFloat())

    Room()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Which word did you hear?", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                .clickable(role = Role.Button, onClick = vm::sayQuestion).semantics { contentDescription = "Play the word" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(CoachIcons.Speaker, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Play it again", vm::sayQuestion)
            Chip("Slowly", { vm.listen(slow = true, text = question.said.text) })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        question.options.forEach { option ->
            // Once answered, the word that was played turns green, and a wrong pick red, each saying which it is.
            val played = answer != null && option == question.said
            val wrong = answer != null && option == answer && option != question.said
            val ink = if (played) palette.onVoiceTint else if (wrong) palette.wrong else MaterialTheme.colorScheme.onSurface
            Column(
                Modifier.weight(1f).heightIn(min = 104.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (played) palette.voiceTint else if (wrong) palette.wrongTint else palette.card)
                    .clickable(role = Role.Button) { vm.answer(option) }.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Text(option.text, style = MaterialTheme.typography.headlineMedium, color = ink)
                if (played || wrong) Mark(if (played) CoachIcons.Check else CoachIcons.Close, if (played) "This was played" else "Your pick", ink)
            }
        }
    }
    if (answer != null) {
        val right = answer == question.said
        Text(
            if (right) "Right." else "It was \"${question.said.text}\".",
            style = MaterialTheme.typography.titleMedium,
            color = if (right) palette.voice else palette.wrong,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Room()
}

/** A small sign with a few words beside it. */
@Composable
private fun Mark(icon: ImageVector, text: String, ink: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ink)
    }
}

/** The end of a listening round: how many were picked right, and what to do next. */
@Composable
private fun ListenEnd(vm: PracticeViewModel, run: ListenRun) {
    val count = run.questions.size
    val passed = Listening.passed(run.right, count)
    BackRow(run.lesson.title, onBack = { vm.back() })
    Text("${run.right} of $count right", style = MaterialTheme.typography.displaySmall, color = if (passed) palette.voice else palette.close)
    Text(
        if (passed) "You can hear the difference. Now make it: start the drill."
        else "The two still sound alike to you some of the time, and a sound you can't hear is hard to make. " +
            "Play the pairs slowly on the lesson's page, then try the round again.",
        style = MaterialTheme.typography.bodyLarge,
    )
    Card(padding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), gap = 0.dp) {
        run.questions.forEachIndexed { i, question ->
            val right = run.answers[i] == question.said
            Row(Modifier.heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(if (right) palette.voice else palette.wrong)
                Text(question.said.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Note(if (right) "heard right" else "taken for \"${run.answers[i]?.text}\"")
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
    Said.NATIVE -> palette.voice
    Said.CLOSE -> palette.close
    Said.OFF -> palette.wrong
    Said.UNHEARD -> palette.missing
}
