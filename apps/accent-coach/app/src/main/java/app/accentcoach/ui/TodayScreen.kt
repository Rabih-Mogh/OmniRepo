package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.accentcoach.Page
import app.accentcoach.PracticeViewModel
import app.accentcoach.core.Lesson
import app.accentcoach.core.Listening
import app.accentcoach.core.Session
import app.accentcoach.core.Sessions
import app.accentcoach.core.SoundReport
import app.accentcoach.core.Talks

/** The Today page: the day's sound and its session, and how each sound has been coming out. */
@Composable
fun Today(vm: PracticeViewModel) {
    val session = vm.session
    val lesson = vm.sessionLesson
    if (session != null && lesson != null) SessionBlock(vm, session, lesson)
    YourSounds(vm)
}

@Composable
private fun SessionBlock(vm: PracticeViewModel, session: Session, lesson: Lesson) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Glyph(lesson.badge.removeSuffix("…"))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Today's sound", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(why(vm, session, lesson), style = MaterialTheme.typography.bodyMedium)
        }
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading("Today's session", Modifier.weight(1f))
            Text(
                "${session.steps.count { it in session.done }} of ${session.steps.size} done",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // As long as there is time for today: the short one is enough to make the day count.
        Box(Modifier.padding(vertical = 8.dp)) {
            Segmented(Sessions.SIZES.map { it to "$it min" }, session.minutes, vm::size)
        }
        // The step to do next is the first one not yet done.
        val next = session.steps.firstOrNull { it !in session.done }
        session.steps.forEachIndexed { i, step ->
            val done = step in session.done
            val (title, note) = step(vm, session, lesson, step)
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { vm.start(step) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepMark(i + 1, done, step == next)
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (step == next) FontWeight.Bold else FontWeight.Normal,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(if (done) "Done" else note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (session.finished) {
        Text(
            "Session done. Come back tomorrow for the next one, or carry on with anything here.",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
    } else {
        val next = session.steps.first { it !in session.done }
        Button(onClick = { vm.start(next) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (session.done.isEmpty()) "Start the session" else "Continue the session")
        }
    }
    TextButton(onClick = vm::openSessionLesson) { Text("Read how the sound is made") }
}

/** A step's place in the session: ticked once done, yellow when it is the next, a plain ring before that. */
@Composable
private fun StepMark(number: Int, done: Boolean, next: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(28.dp).clip(CircleShape)
            .background(if (done) scheme.primary else if (next) palette.highlighter else scheme.surface)
            .then(if (done || next) Modifier else Modifier.border(1.5.dp, scheme.outline, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
        } else {
            Text(
                "$number",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (next) FontWeight.Bold else FontWeight.Normal,
                color = if (next) palette.onHighlighter else scheme.onSurfaceVariant,
            )
        }
    }
}

/** Why the session is on its lesson, in a sentence. */
private fun why(vm: PracticeViewModel, session: Session, lesson: Lesson): String = when (session.why) {
    Session.Why.WEAK -> {
        val report = vm.sounds.firstOrNull { lesson.teaches(it.sound) }
        if (report == null) "A sound that has been giving you trouble."
        else "The sound that has been coming out worst: ${measure(vm)} ${report.good} times in the last ${report.tries}" + slip(report).let { if (it.isEmpty()) "." else ", and $it." }
    }
    Session.Why.NEXT -> "The next lesson you haven't learned yet."
    Session.Why.AGAIN -> "Every lesson is learned, so this one comes round again."
}

/** What a sound is counted by: how often it was native where the accent is worked on, how often it was clear otherwise. */
private fun measure(vm: PracticeViewModel) = if (vm.settings.accent) "native" else "clear"

/** A step's name and what it asks for. */
private fun step(vm: PracticeViewModel, session: Session, lesson: Lesson, step: String): Pair<String, String> = when (step) {
    Session.LISTEN -> "Tell it apart by ear" to "${Listening.QUESTIONS} words"
    Session.DRILL -> "Say it: the drill" to "${if (session.shortDrill) Sessions.SHORT_DRILL else lesson.items.size} to say"
    Session.WORD -> "Your word: ${session.word}" to ""
    Session.TALK -> "Talk without a script" to "${Talks.ENOUGH} answers"
    else -> (vm.sentences.firstOrNull { Session.sentence(it.id) == step }?.text ?: "A sentence") to ""
}

/** What is said in the sound's place most often: "you often say /s/", or nothing when it has no usual slip. */
private fun slip(report: SoundReport): String = when (report.slip) {
    null -> ""
    "" -> "you often leave it out"
    else -> "you often say /${report.slip}/"
}

/** Every sound that has come up often enough, the ones going worst first: how many of its last tries were native. */
@Composable
private fun YourSounds(vm: PracticeViewModel) {
    var all by rememberSaveable { mutableStateOf(false) }
    val reports = vm.sounds
    Row(verticalAlignment = Alignment.CenterVertically) {
        Heading("Your sounds, weakest first", Modifier.weight(1f))
        TextButton(onClick = { vm.show(Page.SOUNDS) }) { Text("See the map") }
    }
    if (reports.isEmpty()) {
        Text(
            "Once a sound has come up five times in what you record, it is listed here with how often it came out well and what you say instead. The session above is picked from the ones going worst.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column {
    (if (all) reports else reports.take(SHOWN)).forEach { report ->
        val lesson = vm.lessonFor(report.sound)
        val colour = when {
            !report.weak -> MaterialTheme.colorScheme.primary
            report.share >= 0.5f -> palette.close
            else -> palette.wrong
        }
        val open = { lesson?.let(vm::openLesson) ?: Unit }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .then(if (lesson != null) Modifier.clickable(onClick = open) else Modifier)
                .clearAndSetSemantics {
                    contentDescription = "${lesson?.title ?: report.sound}: ${measure(vm)} ${report.good} of the last ${report.tries}" +
                        slip(report).let { if (it.isEmpty() || !report.weak) "" else ", $it" }
                    if (lesson != null) {
                        role = Role.Button
                        onClick { open(); true }
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(report.sound, fontFamily = Gentium, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(34.dp))
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(report.share.coerceIn(0.02f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(colour))
            }
            Text("${report.good} of ${report.tries}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
        }
    }
    }
    if (reports.size > SHOWN) {
        TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${reports.size}") }
    }
}

/** How many sounds are listed before "Show all". */
private const val SHOWN = 5
