package app.accentcoach.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.accentcoach.Detail
import app.accentcoach.Page
import app.accentcoach.PracticeViewModel
import app.accentcoach.Stage
import app.accentcoach.core.Assessment
import app.accentcoach.core.Clarity
import app.accentcoach.core.Slip
import app.accentcoach.core.Flow
import app.accentcoach.core.Pace
import app.accentcoach.core.PhonemeResult
import app.accentcoach.core.Streak
import app.accentcoach.core.Stress
import app.accentcoach.core.StressNote
import app.accentcoach.core.Verdict
import app.accentcoach.core.WordResult
import kotlinx.coroutines.delay

/**
 * The app once its speech model has started. A page of its own (a lesson, a drill, a
 * word, anything being recorded or just scored) takes the whole screen; otherwise the
 * streak is at the top and the four parts of the app along the bottom. Whatever is to
 * be tapped next, the record button or a result's buttons, stays put at the bottom.
 */
@Composable
fun PracticeScreen(vm: PracticeViewModel) {
    val context = LocalContext.current
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startRecording()
    }
    fun record() {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) vm.startRecording() else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    val focused = vm.lesson != null || vm.word != null || vm.talk != null || vm.stage != Stage.Idle
    val scroll = rememberScrollState()
    // A lesson opened from far down the list, or a drill's next word, starts at its top.
    LaunchedEffect(vm.page, vm.lesson, vm.drill?.at, vm.listening?.at, vm.word?.text, vm.build?.at) { scroll.scrollTo(0) }
    // From a result with nowhere to step back to, back clears the result.
    BackHandler(enabled = focused || vm.guided) { vm.leave() }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (!focused) TopBar(vm, onStreak = { vm.show(Page.PROGRESS) })
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            UpdateDialog()
            when (vm.page) {
                Page.TODAY -> Today(vm)
                Page.SENTENCES -> Sentences(vm)
                Page.SOUNDS -> Sounds(vm)
                Page.WORDS -> Words(vm)
                Page.PROGRESS -> Progress(vm)
                Page.TALK -> Talk(vm)
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!focused) VersionFooter()
        }
        BottomArea(vm, ::record)
        if (!focused) BottomNav(vm)
    }
}

/** Steps back as far as there is to step; from a result with nowhere to step back to, clears it. */
internal fun PracticeViewModel.leave() {
    if (!back()) tryAgain()
}

@Composable
private fun TopBar(vm: PracticeViewModel, onStreak: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (vm.page) {
                Page.TODAY -> "Accent Coach"
                Page.SENTENCES, Page.WORDS -> "Read"
                Page.SOUNDS -> "Sounds"
                Page.PROGRESS -> "Progress"
                Page.TALK -> "Talk"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        StreakChip(vm.streak, onStreak)
    }
}

/** The streak in little: today's recordings as a ring, and the days in a row. Tapping it goes to Progress. */
@Composable
private fun StreakChip(streak: Streak, onClick: () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val done = MaterialTheme.colorScheme.primary
    val part by animateFloatAsState((streak.today.toFloat() / Streak.GOAL).coerceIn(0f, 1f), tween(500), label = "today")
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "Streak: ${streak.days} days in a row, ${streak.today.coerceAtMost(Streak.GOAL)} of ${Streak.GOAL} recordings today"
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(32.dp)) {
            val width = 4.dp.toPx()
            val ring = Size(size.width - width, size.height - width)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = Offset(width / 2, width / 2), size = ring, style = Stroke(width))
            if (part > 0f) drawArc(done, -90f, 360f * part, useCenter = false, topLeft = Offset(width / 2, width / 2), size = ring, style = Stroke(width, cap = StrokeCap.Round))
        }
        Text(if (streak.days == 1) "1 day" else "${streak.days} days", style = MaterialTheme.typography.labelLarge)
    }
}

/** The parts of the app, the one in view marked with the highlighter. */
@Composable
private fun BottomNav(vm: PracticeViewModel) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        NavItem(vm, Page.TODAY, "Today", CoachIcons.Today)
        NavItem(vm, Page.TALK, "Talk", CoachIcons.Talk)
        // Reading aloud is the sentences and the learner's own words, a switch at the top of the page between them.
        NavItem(vm, Page.SENTENCES, "Read", CoachIcons.Read, selected = vm.page == Page.SENTENCES || vm.page == Page.WORDS)
        NavItem(vm, Page.SOUNDS, "Sounds", CoachIcons.Sounds)
        NavItem(vm, Page.PROGRESS, "Progress", CoachIcons.Progress)
    }
}

@Composable
private fun RowScope.NavItem(vm: PracticeViewModel, page: Page, label: String, icon: ImageVector, selected: Boolean = vm.page == page) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Tab) { vm.show(page) }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.size(width = 56.dp, height = 28.dp).clip(RoundedCornerShape(50)).background(if (selected) palette.highlighter else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) palette.onHighlighter else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What is to be tapped next on the page in view, kept at the bottom of the screen within reach. */
@Composable
private fun BottomArea(vm: PracticeViewModel, record: () -> Unit) {
    val lesson = vm.lesson
    val drill = vm.drill
    val listening = vm.listening
    val word = vm.word
    val build = vm.build
    val toToday = { vm.show(Page.TODAY) }
    val talk = vm.talk
    when {
        vm.page == Page.TALK -> if (talk != null) TalkBottom(vm, talk, record)
        vm.page == Page.TODAY || vm.page == Page.PROGRESS -> Unit
        vm.page == Page.SOUNDS && lesson == null -> Unit
        vm.page == Page.WORDS && word == null -> Unit
        listening != null -> ListenBottom(vm, listening)
        lesson != null && drill == null -> LessonBottom(vm, lesson)
        drill != null && drill.finished -> DrillEndBottom(vm)
        drill != null -> SayBottom(
            vm, record, prompt = "Tap and say it aloud",
            next = if (drill.at == drill.items.lastIndex) "Finish" else "Next", onNext = vm::nextItem,
        )
        build != null -> SayBottom(
            vm, record, prompt = "Tap and say it aloud",
            next = if (build.whole) "Done" else "Add the syllable before", onNext = vm::nextPiece, onNative = { vm.listenPiece() },
        )
        word != null -> SayBottom(
            vm, record, prompt = "Tap and say it aloud",
            next = if (vm.guided) "Today's session" else "My words", onNext = { if (vm.guided) toToday() else vm.back() },
        )
        else -> SayBottom(
            vm, record, prompt = "Tap and read the sentence aloud",
            next = if (vm.guided) "Today's session" else "Next sentence", onNext = { if (vm.guided) toToday() else vm.next() },
        )
    }
}

/** The bottom area's buttons, set off from the page above by a rule. */
@Composable
internal fun BottomBar(content: @Composable ColumnScope.() -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** Two buttons side by side at the bottom: the quieter one first, the one that moves on second. */
@Composable
internal fun TwoButtons(first: String, onFirst: () -> Unit, second: String, onSecond: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onFirst, modifier = Modifier.weight(1f).height(52.dp)) { Text(first) }
        Button(onClick = onSecond, modifier = Modifier.weight(1f).height(52.dp)) { Text(second) }
    }
}

/** The record button while there is something to say, then what to do with the result. */
@Composable
private fun SayBottom(
    vm: PracticeViewModel,
    record: () -> Unit,
    prompt: String,
    next: String,
    onNext: () -> Unit,
    onNative: () -> Unit = { vm.listen(slow = false) },
) {
    when (vm.stage) {
        Stage.Idle -> RecordButton(recording = false, level = 0f, onClick = record, prompt = prompt)
        Stage.Recording -> RecordButton(recording = true, level = vm.level, onClick = vm::stopRecording, prompt = prompt)
        Stage.Analysing -> Analysing()
        is Stage.Done -> BottomBar {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = vm::playMine, enabled = vm.hasRecording, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("My recording")
                }
                OutlinedButton(onClick = onNative, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Native voice")
                }
            }
            TwoButtons("Try again", vm::tryAgain, next, onNext)
        }
    }
}

@Composable
private fun Sentences(vm: PracticeViewModel) {
    if (vm.stage == Stage.Idle) {
        ReadSwitch(vm)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = vm.focus == null, onClick = { vm.chooseFocus(null) }, label = { Text("All") })
            vm.focuses.forEach { f ->
                FilterChip(selected = vm.focus == f, onClick = { vm.chooseFocus(f) }, label = { Text(f) })
            }
        }
    } else {
        BackRow(if (vm.guided) "Today's session" else "Read", onBack = { vm.leave() })
    }

    SentenceBlock(vm)

    when (val s = vm.stage) {
        Stage.Idle -> Text(
            "The sounds you make are written here as you speak.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Stage.Recording -> HeardBox(vm.live, "Listening. Tap the button to stop when you've finished.")
        Stage.Analysing -> HeardBox(vm.live, null)
        is Stage.Done -> ResultBody(vm, s.assessment, s.detail)
    }
}

/** Reading aloud is of two kinds, the app's sentences and the learner's own words: the way from one to the other. */
@Composable
internal fun ReadSwitch(vm: PracticeViewModel) {
    Segmented(listOf(Page.SENTENCES to "Sentences", Page.WORDS to "My words"), vm.page, vm::show)
}

/** The sentence to read, as a dictionary sets a headword: large, with its sounds under it. */
@Composable
private fun SentenceBlock(vm: PracticeViewModel) {
    val s = vm.sentence
    val long = s.text.length > 80
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.focus, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("${vm.visible.indexOf(s) + 1} of ${vm.visible.size}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(s.text, fontFamily = Gentium, fontSize = if (long) 22.sp else 30.sp, lineHeight = if (long) 30.sp else 37.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(
            "/" + s.words.joinToString(" ") { Stress.marked(it) } + "/",
            fontFamily = Gentium,
            fontSize = if (long) 16.sp else 19.sp,
            lineHeight = if (long) 23.sp else 27.sp,
            color = MaterialTheme.colorScheme.primary,
        )
        if (vm.stage == Stage.Idle) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListenButtons(onListen = { vm.listen(slow = false) }, onSlowly = { vm.listen(slow = true) })
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(onClick = vm::previous) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous sentence") }
                FilledTonalIconButton(onClick = vm::next) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next sentence") }
            }
        }
    }
}

/** Hearing the native voice: at its own pace, or slowly. */
@Composable
internal fun ListenButtons(onListen: () -> Unit, onSlowly: () -> Unit, listen: String = "Listen", enabled: Boolean = true) {
    OutlinedButton(onClick = onListen, enabled = enabled, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(listen)
    }
    TextButton(onClick = onSlowly, enabled = enabled) { Text("Slowly") }
}

@Composable
internal fun Analysing(doing: String = "Comparing your sounds…") {
    BottomBar {
        Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text(doing)
        }
    }
}

/** The record button: ink until it is tapped, then the red of a recording, with a ring that spreads as far as the voice is loud. */
@Composable
internal fun RecordButton(recording: Boolean, level: Float, onClick: () -> Unit, prompt: String) {
    val reach by animateFloatAsState(if (recording) (level * 3f).coerceAtMost(1f) else 0f, tween(120), label = "voice")
    val colour = if (recording) palette.recording else MaterialTheme.colorScheme.primary
    val halo = MaterialTheme.colorScheme.surfaceContainer
    BottomBar {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(104.dp).drawBehind {
                    if (recording) drawCircle(colour.copy(alpha = 0.22f), radius = 40.dp.toPx() + 12.dp.toPx() * reach) else drawCircle(halo, radius = 48.dp.toPx())
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(80.dp).clip(CircleShape).background(colour).clickable(onClick = onClick).clearAndSetSemantics {
                        contentDescription = if (recording) "Stop recording" else "Record"
                        role = Role.Button
                        onClick { onClick(); true }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (recording) {
                        Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color.White))
                    } else {
                        Icon(CoachIcons.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp))
                    }
                }
            }
            Text(
                if (recording) "Tap to stop" else prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The sounds heard, as they are written, while you speak. */
@Composable
internal fun HeardBox(heard: List<String>, hint: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("What I hear", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (heard.isEmpty()) "…" else heard.joinToString(""),
            fontFamily = Gentium,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            color = MaterialTheme.colorScheme.primary,
        )
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** A result: the score, what was said with its slips marked, what to work on first, and the stress and flow. */
@Composable
internal fun ResultBody(vm: PracticeViewModel, a: Assessment, detail: Detail = Detail()) {
    val context = LocalContext.current
    // How clear it was comes first; how native it sounded is said only when the accent is being worked on.
    val accent = vm.settings.accent
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("${a.clarity}%", style = MaterialTheme.typography.displayMedium, color = scoreColor(a.clarity))
        Column {
            Text(
                when {
                    a.heard.isEmpty() -> "I didn't hear anything. Try again a little closer to the phone."
                    a.clarity >= 95 -> "clear: every sound was there"
                    a.clarity >= 80 -> "mostly clear"
                    else -> "some of it was hard to follow"
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            if (accent && a.heard.isNotEmpty()) {
                Text("${a.score}% native", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    // How it flowed comes before the sounds: a sentence said through without a stop is the first aim.
    detail.flow?.let { FlowCard(it) }
    Marked(a.words, accent)
    Legend(accent)
    Choice(
        "Accent notes",
        "Also mark sounds that were understood but aren't the native ones.",
        accent, vm.settings::accent,
    )
    if (accent && a.words.any { w -> w.phonemes.any { it.unsure } }) {
        Text(
            "A sound with a ? was hard to tell from the native one, so it counts as slightly off.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        "Everything I heard: /" + a.heard.joinToString("") + "/",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val tips = a.tips.filter { it.clarity || accent }
    if (tips.isNotEmpty()) {
        Heading("What to work on")
        tips.forEachIndexed { i, tip ->
            val body: @Composable ColumnScope.() -> Unit = {
                Text(tip.sound, fontFamily = Gentium, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = palette.wrong)
                Text(tip.advice, style = MaterialTheme.typography.bodyMedium)
                Text("In: " + tip.words.joinToString(", ") { it.trim('.', ',', '?', '!') }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                vm.lessonFor(tip.sound.trim('/'))?.let { lesson -> TextButton(onClick = { vm.openLesson(lesson) }) { Text("Open the lesson") } }
            }
            // The first is the one to take away; the rest are there to read.
            if (i == 0) Panel(content = body) else Outlined(body)
        }
    }

    StressCard(detail.stress)

    if (a.heard.isNotEmpty()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(onClick = {
                vm.report()?.let { text ->
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, "Share this result"))
                }
            }) {
                Icon(CoachIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share this result")
            }
            Text(
                "Sends what was heard as text, to help tune the app. Your voice isn't sent.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A group set apart by a thin frame: for what is there to read rather than to act on. */
@Composable
internal fun Outlined(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** What was said, a word at a time, each landing just after the one before it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Marked(words: List<WordResult>, accent: Boolean = true) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        words.forEachIndexed { i, word -> WordColumn(word, i, accent) }
    }
}

/** A word, what you said with each slip marked, and its native sounds beneath. */
@Composable
internal fun WordColumn(w: WordResult, index: Int = 0, accent: Boolean = true) {
    val landed = remember(w) { Animatable(0f) }
    LaunchedEffect(w) {
        delay(index * 70L)
        landed.animateTo(1f, tween(220))
    }
    Column(Modifier.graphicsLayer { alpha = landed.value; translationY = (1f - landed.value) * 10.dp.toPx() }) {
        Text(w.word.text.trim('.', ',', '?', '!'), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row { w.phonemes.forEach { Sound(it, accent) } }
        Text(Stress.marked(w.word), fontFamily = Gentium, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * One sound of what was said. A native one is plain; a slip is marked by shape as well
 * as colour: dotted under one slightly off, a line under another sound, struck through
 * where it was left out. Without [accent], a sound that was understood all the same is
 * left plain too: only what made the word unclear is marked.
 */
@Composable
private fun Sound(p: PhonemeResult, accent: Boolean = true) {
    val plain = !accent && Clarity.slip(p) != Slip.CLARITY
    val colour = if (plain) palette.native else verdictColor(p.verdict)
    val text = when (p.verdict) {
        Verdict.MISSING -> p.expected ?: ""
        else -> (p.heard ?: "") + if (p.unsure && accent) "?" else ""
    }
    val dotted = !plain && (p.verdict == Verdict.CLOSE || p.verdict == Verdict.EXTRA)
    val lined = !plain && p.verdict == Verdict.WRONG
    Text(
        text,
        fontFamily = Gentium,
        fontSize = 26.sp,
        fontWeight = if (dotted || lined) FontWeight.Bold else FontWeight.Normal,
        textDecoration = if (p.verdict == Verdict.MISSING) TextDecoration.LineThrough else null,
        color = colour,
        modifier = if (!dotted && !lined) Modifier else Modifier.drawBehind {
            val width = 2.5.dp.toPx()
            val y = size.height - width
            drawLine(
                colour, Offset(0f, y), Offset(size.width, y), width,
                pathEffect = if (dotted) PathEffect.dashPathEffect(floatArrayOf(width, width * 1.4f)) else null,
            )
        },
    )
}

/** What each mark means, drawn as it is drawn on what was said. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(accent: Boolean) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOfNotNull(
            PhonemeResult("θ", "θ", Verdict.OK) to if (accent) "native" else "clear",
            (PhonemeResult("eɪ", "e", Verdict.CLOSE) to "slightly off").takeIf { accent },
            PhonemeResult("v", "w", Verdict.WRONG) to "another sound",
            PhonemeResult("t", null, Verdict.MISSING) to "left out",
        ).forEach { (sample, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { contentDescription = label }) {
                Box(Modifier.graphicsLayer { scaleX = 0.7f; scaleY = 0.7f }) { Sound(sample) }
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Where the stress fell in the longer words: the ones stressed on the wrong syllable, or a line that all were right. */
@Composable
private fun StressCard(notes: List<StressNote>) {
    if (notes.isEmpty()) return
    val wrong = notes.filter { it.wrong }
    Heading("Stress")
    Outlined {
        if (wrong.isEmpty()) {
            Text(
                if (notes.size == 1) "The stress fell on the right syllable of ${notes[0].word.trim { !it.isLetter() }}."
                else "The stress fell on the right syllable in the longer words.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        wrong.forEach { note ->
            Text(note.word.trim { !it.isLetter() }, style = MaterialTheme.typography.titleMedium, color = palette.wrong)
            Text(syllables(note, note.heard, "You leaned on ", palette.wrong), fontFamily = Gentium, fontSize = 18.sp)
            Text(syllables(note, note.expected, "Lean on ", MaterialTheme.colorScheme.primary), fontFamily = Gentium, fontSize = 18.sp)
        }
        if (wrong.isNotEmpty()) {
            Text(
                "Make the stressed syllable longer and louder, and let the others go short and weak.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The word's syllables after [lead], the one at [strong] picked out. */
private fun syllables(note: StressNote, strong: Int?, lead: String, color: Color): AnnotatedString = buildAnnotatedString {
    append(lead)
    note.syllables.forEachIndexed { i, syllable ->
        if (i > 0) append("·")
        if (i == strong) withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(syllable) } else append(syllable)
    }
}

/** The pace of what was said, and where it stopped in mid-phrase. */
@Composable
private fun FlowCard(flow: Flow) {
    Heading("Flow")
    Outlined {
        Text(
            "%.1f syllables a second".format(flow.rate),
            fontFamily = Gentium,
            fontSize = 22.sp,
            color = if (flow.pace == Pace.NATURAL) MaterialTheme.colorScheme.primary else palette.close,
        )
        Text(
            when (flow.pace) {
                Pace.SLOW -> "Slower than a native speaker reads, which is about 4 to 5 a second. Run the words of a phrase together rather than saying them one by one."
                Pace.NATURAL -> "About the pace a native speaker reads at."
                Pace.FAST -> "Faster than most native speakers read. A little slower makes each sound easier to get right."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        val after = flow.pauses.mapNotNull { it.after }.distinct()
        Text(
            when {
                flow.pauses.isEmpty() -> "No stops in the middle of a phrase."
                after.isEmpty() -> "You stopped in mid-phrase. Keep going until the comma or the full stop."
                else -> "You stopped in mid-phrase after " + after.joinToString(", ") { "\"$it\"" } + ". Keep going until the comma or the full stop."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun scoreColor(score: Int): Color = when {
    score >= 90 -> MaterialTheme.colorScheme.primary
    score >= 70 -> palette.close
    else -> palette.wrong
}
