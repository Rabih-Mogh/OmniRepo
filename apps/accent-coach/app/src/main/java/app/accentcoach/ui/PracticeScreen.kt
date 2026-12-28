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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.accentcoach.Detail
import app.accentcoach.Page
import app.accentcoach.PracticeViewModel
import app.accentcoach.Stage
import app.accentcoach.core.Assessment
import app.accentcoach.core.Clarity
import app.accentcoach.core.Flow
import app.accentcoach.core.Pace
import app.accentcoach.core.PhonemeResult
import app.accentcoach.core.Slip
import app.accentcoach.core.Streak
import app.accentcoach.core.Stress
import app.accentcoach.core.StressNote
import app.accentcoach.core.Verdict
import app.accentcoach.core.WordResult
import kotlinx.coroutines.delay

/**
 * The app once its speech model has started. A page of its own (a lesson, a drill, a
 * word, the settings, anything being recorded or just scored) takes the whole screen;
 * otherwise the page's name and the streak are at the top and the parts of the app along
 * the bottom. Whatever is to be tapped next, the record button or a result's buttons,
 * stays put at the bottom.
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

    // The settings are a page of Progress's own: open only while Progress is.
    var settings by rememberSaveable { mutableStateOf(false) }
    val inSettings = settings && vm.page == Page.PROGRESS
    LaunchedEffect(vm.page) { if (vm.page != Page.PROGRESS) settings = false }

    val focused = inSettings || vm.lesson != null || vm.word != null || vm.talk != null || vm.stage != Stage.Idle
    val scroll = rememberScrollState()
    // A lesson opened from far down the list, or a drill's next word, starts at its top.
    LaunchedEffect(vm.page, vm.lesson, vm.drill?.at, vm.listening?.at, vm.word?.text, vm.build?.at, inSettings) { scroll.scrollTo(0) }
    // From a result with nowhere to step back to, back clears the result.
    BackHandler(enabled = focused || vm.guided) { if (inSettings) settings = false else vm.leave() }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (!focused) TopBar(vm, onStreak = { vm.show(Page.PROGRESS) })
        BoxWithConstraints(Modifier.weight(1f)) {
            // At least as tall as the screen has room for, so that a page with little on it can sit in the middle.
            Column(
                Modifier.verticalScroll(scroll).heightIn(min = maxHeight).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UpdateDialog()
                when (vm.page) {
                    Page.TODAY -> Today(vm)
                    Page.SENTENCES -> Sentences(vm)
                    Page.SOUNDS -> Sounds(vm)
                    Page.WORDS -> Words(vm)
                    Page.PROGRESS -> if (inSettings) SettingsPage(vm, onBack = { settings = false }) else Progress(vm, onSettings = { settings = true })
                    Page.TALK -> Talk(vm)
                }
                vm.error?.let { Trouble(it) }
            }
        }
        if (!inSettings) BottomArea(vm, ::record)
        if (!focused) BottomNav(vm)
    }
}

/** Steps back as far as there is to step; from a result with nowhere to step back to, clears it. */
internal fun PracticeViewModel.leave() {
    if (!back()) tryAgain()
}

/** Room that takes up what is left of the screen, to set what follows it lower down. */
@Composable
internal fun ColumnScope.Room() {
    Spacer(Modifier.weight(1f))
}

@Composable
private fun TopBar(vm: PracticeViewModel, onStreak: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            when (vm.page) {
                Page.TODAY -> "Today"
                Page.SENTENCES, Page.WORDS -> "Read"
                Page.SOUNDS -> "Sounds"
                Page.PROGRESS -> "Progress"
                Page.TALK -> "Talk"
            },
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        // Progress opens on the streak itself, so it isn't said twice there.
        if (vm.page != Page.PROGRESS) StreakChip(vm.streak, onStreak)
    }
}

/** The streak in little: today's recordings as a ring, and the days in a row. Tapping it goes to Progress. */
@Composable
private fun StreakChip(streak: Streak, onClick: () -> Unit) {
    val track = palette.fill
    val done = palette.voice
    val part by animateFloatAsState((streak.today.toFloat() / Streak.GOAL).coerceIn(0f, 1f), tween(500), label = "today")
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(palette.card)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "Streak: ${streak.days} days in a row, ${streak.today.coerceAtMost(Streak.GOAL)} of ${Streak.GOAL} recordings today"
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(start = 8.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(28.dp)) {
            val width = 4.dp.toPx()
            val ring = Size(size.width - width, size.height - width)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = Offset(width / 2, width / 2), size = ring, style = Stroke(width))
            if (part > 0f) drawArc(done, -90f, 360f * part, useCenter = false, topLeft = Offset(width / 2, width / 2), size = ring, style = Stroke(width, cap = StrokeCap.Round))
        }
        Text(if (streak.days == 1) "1 day" else "${streak.days} days", style = MaterialTheme.typography.titleSmall)
    }
}

/** The parts of the app, the one in view in ink under a short green bar. */
@Composable
private fun BottomNav(vm: PracticeViewModel) {
    Column(Modifier.fillMaxWidth().background(palette.card)) {
        Rule()
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            NavItem(vm, Page.TODAY, "Today", CoachIcons.Today)
            NavItem(vm, Page.TALK, "Talk", CoachIcons.Talk)
            // Reading aloud is the sentences and the learner's own words, a switch at the top of the page between them.
            NavItem(vm, Page.SENTENCES, "Read", CoachIcons.Read, selected = vm.page == Page.SENTENCES || vm.page == Page.WORDS)
            NavItem(vm, Page.SOUNDS, "Sounds", CoachIcons.Sounds)
            NavItem(vm, Page.PROGRESS, "Progress", CoachIcons.Progress)
        }
    }
}

@Composable
private fun RowScope.NavItem(vm: PracticeViewModel, page: Page, label: String, icon: ImageVector, selected: Boolean = vm.page == page) {
    val ink = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).clickable(role = Role.Tab) { vm.show(page) }.padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(width = 28.dp, height = 3.dp).clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(if (selected) palette.voice else Color.Transparent))
        Spacer(Modifier.height(6.dp))
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, color = ink)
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
            vm, record, prompt = "Tap to say it",
            next = if (drill.at == drill.items.lastIndex) "Finish" else "Next", onNext = vm::nextItem,
        )
        build != null -> SayBottom(
            vm, record, prompt = "Tap to say it",
            next = if (build.whole) "Done" else "Add the syllable before", onNext = vm::nextPiece, onNative = { vm.listenPiece() },
        )
        word != null -> SayBottom(
            vm, record, prompt = "Tap to say it",
            next = if (vm.guided) "Today's session" else "My words", onNext = { if (vm.guided) toToday() else vm.back() },
        )
        else -> SayBottom(
            vm, record, prompt = "Tap to read it aloud",
            next = if (vm.guided) "Today's session" else "Next sentence", onNext = { if (vm.guided) toToday() else vm.next() },
        )
    }
}

/** The bottom area's buttons. */
@Composable
internal fun BottomBar(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** Two buttons side by side at the bottom: the quieter one first, the one that moves on second. */
@Composable
internal fun TwoButtons(first: String, onFirst: () -> Unit, second: String, onSecond: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Press(first, onFirst, Modifier.weight(1f), Weight.QUIET)
        Press(second, onSecond, Modifier.weight(1f))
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
                Press("My voice", vm::playMine, Modifier.weight(1f), Weight.QUIET, icon = CoachIcons.Play, enabled = vm.hasRecording, height = 48.dp)
                Press("Native voice", onNative, Modifier.weight(1f), Weight.QUIET, icon = CoachIcons.Play, height = 48.dp)
            }
            TwoButtons("Try again", vm::tryAgain, next, onNext)
        }
    }
}

@Composable
private fun ColumnScope.Sentences(vm: PracticeViewModel) {
    val s = vm.sentence
    val place = "${vm.visible.indexOf(s) + 1} of ${vm.visible.size}"
    val long = s.text.length > 80
    val sounds = "/" + s.words.joinToString(" ") { Stress.marked(it) } + "/"
    when (val stage = vm.stage) {
        Stage.Idle -> {
            ReadSwitch(vm)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("All", { vm.chooseFocus(null) }, selected = vm.focus == null, ground = palette.card)
                vm.focuses.forEach { f -> Chip(f, { vm.chooseFocus(f) }, selected = vm.focus == f, ground = palette.card) }
            }
            // The sentence to read, as a dictionary sets a headword: large, with its sounds under it.
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Over(s.focus, Modifier.weight(1f))
                    Text(place, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(s.text, style = if (long) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium)
                Text(sounds, fontFamily = Gentium, fontSize = if (long) 16.sp else 19.sp, lineHeight = if (long) 23.sp else 27.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListenButtons(onListen = { vm.listen(slow = false) }, onSlowly = { vm.listen(slow = true) })
                    Spacer(Modifier.weight(1f))
                    RoundIcon(CoachIcons.ChevronLeft, "Previous sentence", vm::previous)
                    RoundIcon(CoachIcons.Chevron, "Next sentence", vm::next)
                }
            }
        }
        Stage.Recording, Stage.Analysing -> {
            BackRow(if (vm.guided) "Today's session" else "Read", onBack = { vm.leave() }, trailing = place)
            Room()
            Text(s.text, style = if (long) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium)
            HeardBox(vm.live, null)
            Room()
        }
        is Stage.Done -> {
            BackRow(if (vm.guided) "Today's session" else "Read", onBack = { vm.leave() }, trailing = place)
            Text(s.text, style = MaterialTheme.typography.titleLarge)
            ResultBody(vm, stage.assessment, stage.detail)
        }
    }
}

/** Reading aloud is of two kinds, the app's sentences and the learner's own words: the way from one to the other. */
@Composable
internal fun ReadSwitch(vm: PracticeViewModel) {
    Segmented(listOf(Page.SENTENCES to "Sentences", Page.WORDS to "My words"), vm.page, vm::show)
}

/** Hearing the native voice: at its own pace, or slowly. */
@Composable
internal fun ListenButtons(onListen: () -> Unit, onSlowly: () -> Unit, listen: String = "Listen", enabled: Boolean = true) {
    Chip(listen, onListen, icon = CoachIcons.Speaker, enabled = enabled)
    Chip("Slowly", onSlowly, enabled = enabled)
}

@Composable
internal fun Analysing(doing: String = "Comparing your sounds…") {
    BottomBar {
        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp), color = palette.voice, trackColor = palette.fill, strokeWidth = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text(doing, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The record button: green, the voice's colour, until it is tapped, then red with a ring that spreads as far as the voice is loud. */
@Composable
internal fun RecordButton(recording: Boolean, level: Float, onClick: () -> Unit, prompt: String) {
    val reach by animateFloatAsState(if (recording) (level * 3f).coerceAtMost(1f) else 0f, tween(120), label = "voice")
    val colour = if (recording) palette.recording else palette.voice
    BottomBar {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.size(116.dp).drawBehind {
                    if (recording) drawCircle(colour.copy(alpha = 0.22f), radius = 46.dp.toPx() + 12.dp.toPx() * reach)
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(88.dp).clip(CircleShape).background(colour).clickable(onClick = onClick).clearAndSetSemantics {
                        contentDescription = if (recording) "Stop recording" else "Record"
                        role = Role.Button
                        onClick { onClick(); true }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (recording) {
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color.White))
                    } else {
                        Icon(CoachIcons.Mic, contentDescription = null, tint = palette.onVoice, modifier = Modifier.size(36.dp))
                    }
                }
            }
            Note(if (recording) "Tap when you're done" else prompt)
        }
    }
}

/** The sounds heard, as they are written, while you speak. */
@Composable
internal fun HeardBox(heard: List<String>, hint: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Over("Hearing")
        Text(if (heard.isEmpty()) "…" else heard.joinToString(""), fontFamily = Gentium, fontSize = 34.sp, lineHeight = 42.sp, color = palette.voice)
        hint?.let { Note(it) }
    }
}

/** A result: how clear it was and how it flowed in figures, what was said with its slips marked, the one thing to work on first, then the flow and the stress. */
@Composable
internal fun ResultBody(vm: PracticeViewModel, a: Assessment, detail: Detail = Detail()) {
    val context = LocalContext.current
    // How clear it was comes first; how native it sounded is said only when the accent is being worked on.
    val accent = vm.settings.accent
    val heardSome = a.heard.isNotEmpty()
    val flow = detail.flow
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("${a.clarity}%", style = MaterialTheme.typography.displayMedium, color = scoreColor(a.clarity))
            Column {
                Heading(
                    when {
                        !heardSome -> "Nothing heard"
                        a.clarity >= 95 -> "Clear"
                        a.clarity >= 80 -> "Mostly clear"
                        else -> "Hard to follow"
                    },
                )
                Note(
                    when {
                        !heardSome -> "Try again a little closer to the phone."
                        a.clarity >= 95 -> "Every sound was there."
                        a.clarity >= 80 -> "Most of it was easy to make out."
                        else -> "Some of it was hard to make out."
                    },
                )
            }
        }
        if (heardSome && (flow != null || accent)) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (flow != null) {
                    Figure(
                        "%.1f/s".format(flow.rate),
                        when (flow.pace) { Pace.SLOW -> "Pace · slow"; Pace.NATURAL -> "Pace · natural"; Pace.FAST -> "Pace · fast" },
                        if (flow.pace == Pace.NATURAL) MaterialTheme.colorScheme.onSurface else palette.close,
                    )
                    Figure(
                        when (flow.pauses.size) { 0 -> "No stops"; 1 -> "1 stop"; else -> "${flow.pauses.size} stops" },
                        if (flow.pauses.isEmpty()) "in mid-phrase" else flow.pauses.firstNotNullOfOrNull { it.after }?.let { "after “$it”" } ?: "in mid-phrase",
                        if (flow.pauses.isEmpty()) MaterialTheme.colorScheme.onSurface else palette.close,
                    )
                }
                if (accent) Figure("${a.score}%", "Native") else if (flow != null) Spacer(Modifier.weight(1f))
                if (flow == null) Spacer(Modifier.weight(2f))
            }
        }
    }

    if (heardSome) {
        Card {
            Over("What you said")
            Marked(a.words, accent)
            Legend(accent)
            if (accent && a.words.any { w -> w.phonemes.any { it.unsure } }) {
                Note("A sound with a ? was hard to tell from the native one, so it counts as slightly off.")
            }
            Note("Everything I heard: /" + a.heard.joinToString("") + "/")
        }
    }

    val tips = a.tips.filter { it.clarity || accent }
    tips.forEachIndexed { i, tip ->
        Card {
            // The first is the one to take away; the rest are there to read.
            Over(if (i == 0) "Work on this first" else "Then")
            Text(tip.sound, fontFamily = Gentium, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (tip.clarity) palette.wrong else palette.close)
            Text(tip.advice, style = MaterialTheme.typography.bodyLarge)
            Note("In: " + tip.words.joinToString(", ") { it.trim('.', ',', '?', '!') })
            vm.lessonFor(tip.sound.trim('/'))?.let { lesson ->
                Press("Open the lesson", { vm.openLesson(lesson) }, Modifier.fillMaxWidth(), Weight.QUIET, trailing = CoachIcons.Chevron, height = 48.dp)
            }
        }
    }

    // How it flowed: a sentence said through without a stop is the first aim.
    flow?.let { FlowCard(it) }
    StressCard(detail.stress)

    Card(padding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
        Choice("Accent notes", "Also mark sounds that were understood but aren't the native ones.", accent, vm.settings::accent)
        if (heardSome) {
            Rule()
            LinkRow(CoachIcons.Share, "Share this result", "As text, to help tune the app. Your voice isn't sent.", onClick = {
                vm.report()?.let { text ->
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, "Share this result"))
                }
            })
        }
    }
}

/** What was said, a word at a time, each landing just after the one before it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Marked(words: List<WordResult>, accent: Boolean = true) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        words.forEachIndexed { i, word -> WordColumn(word, i, accent) }
    }
}

/** A word and what you said, each slip marked. Its native sounds are written beneath only where there is a slip to compare them with. */
@Composable
internal fun WordColumn(w: WordResult, index: Int = 0, accent: Boolean = true) {
    val landed = remember(w) { Animatable(0f) }
    LaunchedEffect(w) {
        delay(index * 70L)
        landed.animateTo(1f, tween(220))
    }
    Column(Modifier.graphicsLayer { alpha = landed.value; translationY = (1f - landed.value) * 10.dp.toPx() }) {
        Text(w.word.text.trim('.', ',', '?', '!'), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row { w.phonemes.forEach { Sound(it, accent) } }
        if (w.phonemes.any { marked(it, accent) }) {
            Text(Stress.marked(w.word), fontFamily = Gentium, fontSize = 15.sp, color = palette.onVoiceTint, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

/** Whether a sound is marked as a slip: any that isn't native where the accent is worked on, only one that made the word unclear otherwise. */
private fun marked(p: PhonemeResult, accent: Boolean) = p.verdict != Verdict.OK && (accent || Clarity.slip(p) == Slip.CLARITY)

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
            (PhonemeResult("eɪ", "e", Verdict.CLOSE) to "slightly off").takeIf { accent },
            PhonemeResult("v", "w", Verdict.WRONG) to "another sound",
            PhonemeResult("t", null, Verdict.MISSING) to "left out",
        ).forEach { (sample, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { contentDescription = label }) {
                Box(Modifier.graphicsLayer { scaleX = 0.7f; scaleY = 0.7f }) { Sound(sample) }
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Where the stress fell in the longer words: the ones stressed on the wrong syllable, or a line that all were right. */
@Composable
private fun StressCard(notes: List<StressNote>) {
    if (notes.isEmpty()) return
    val wrong = notes.filter { it.wrong }
    Card {
        Over("Stress")
        if (wrong.isEmpty()) {
            Text(
                if (notes.size == 1) "The stress fell on the right syllable of ${notes[0].word.trim { !it.isLetter() }}."
                else "The stress fell on the right syllable in the longer words.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        wrong.forEach { note ->
            Heading(note.word.trim { !it.isLetter() })
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Syllables(note, note.heard, "You leaned on", palette.wrong, Color.White)
                Syllables(note, note.expected, "Lean on", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (wrong.isNotEmpty()) Note("Make the stressed syllable longer and louder, and let the others go short and weak.")
    }
}

/** The word's syllables as blocks under [lead], the one at [strong] filled. It is read out as one line. */
@Composable
private fun Syllables(note: StressNote, strong: Int?, lead: String, ground: Color, ink: Color) {
    Column(
        Modifier.clearAndSetSemantics { text = AnnotatedString("$lead " + note.syllables.joinToString("·")) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Note(lead)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            note.syllables.forEachIndexed { i, syllable ->
                val on = i == strong
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.heightIn(min = 40.dp).clip(shape)
                        .then(if (on) Modifier.background(ground) else Modifier.border(1.5.dp, palette.line, shape))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(syllable, fontFamily = Gentium, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) ink else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** The pace of what was said, and where it stopped in mid-phrase. */
@Composable
private fun FlowCard(flow: Flow) {
    Card {
        Over("Flow")
        Heading("%.1f syllables a second".format(flow.rate))
        Text(
            when (flow.pace) {
                Pace.SLOW -> "Slower than a native speaker reads, which is about 4 to 5 a second. Run the words of a phrase together rather than saying them one by one."
                Pace.NATURAL -> "About the pace a native speaker reads at."
                Pace.FAST -> "Faster than most native speakers read. A little slower makes each sound easier to get right."
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        val after = flow.pauses.mapNotNull { it.after }.distinct()
        Text(
            when {
                flow.pauses.isEmpty() -> "No stops in the middle of a phrase."
                after.isEmpty() -> "You stopped in mid-phrase. Keep going until the comma or the full stop."
                else -> "You stopped in mid-phrase after " + after.joinToString(", ") { "\"$it\"" } + ". Keep going until the comma or the full stop."
            },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun scoreColor(score: Int): Color = when {
    score >= 90 -> palette.voice
    score >= 70 -> palette.close
    else -> palette.wrong
}
