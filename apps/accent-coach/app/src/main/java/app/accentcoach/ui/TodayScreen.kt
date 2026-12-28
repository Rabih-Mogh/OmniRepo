package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

/** The Today page: the day's sound and the one button that starts its session, the session's steps, and the sounds going worst. */
@Composable
fun Today(vm: PracticeViewModel) {
    val session = vm.session
    val lesson = vm.sessionLesson
    if (session != null && lesson != null) {
        SessionCard(vm, session, lesson)
        Steps(vm, session, lesson)
    }
    WeakestSounds(vm)
}

/** The day's one thing to do, on the only dark card of the page: the sound, why it was picked, how long there is, and Start. */
@Composable
private fun SessionCard(vm: PracticeViewModel, session: Session, lesson: Lesson) {
    val marks = palette
    val done = session.steps.count { it in session.done }
    Card(color = marks.hero, padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Over("Today's sound", Modifier.weight(1f), color = marks.onHeroQuiet)
            Text(
                if (done == 0) "${session.steps.size} steps" else "$done of ${session.steps.size} done",
                style = MaterialTheme.typography.labelMedium,
                color = marks.onHeroQuiet,
            )
        }
        // The sound opens its lesson: how it is made, and its words to hear.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Read how the sound is made", role = Role.Button, onClick = vm::openSessionLesson),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Glyph(lesson.badge.removeSuffix("…"), ground = marks.heroFill, ink = marks.heroAccent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lesson.title, style = MaterialTheme.typography.headlineSmall, color = marks.onHero)
                Text(why(vm, session, lesson), style = MaterialTheme.typography.bodySmall, color = marks.onHeroQuiet)
            }
            Icon(CoachIcons.Chevron, contentDescription = null, tint = marks.onHero, modifier = Modifier.size(20.dp))
        }
        when {
            session.finished -> Text(
                "Done for today. Come back tomorrow for the next one, or carry on with anything here.",
                style = MaterialTheme.typography.titleMedium,
                color = marks.onHero,
            )
            // As long as there is time for today: the short one is enough to make the day count.
            done == 0 -> Segmented(Sessions.SIZES.map { it to "$it min" }, session.minutes, vm::size, onHero = true)
            else -> Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(marks.heroFill)) {
                Box(Modifier.fillMaxWidth(done / session.steps.size.toFloat()).height(6.dp).clip(RoundedCornerShape(3.dp)).background(marks.heroAccent))
            }
        }
        if (!session.finished) {
            // The step to do next is the first one not yet done.
            val next = session.steps.first { it !in session.done }
            Press(
                if (done == 0) "Start · ${session.minutes} min" else "Continue · step ${session.steps.indexOf(next) + 1} of ${session.steps.size}",
                { vm.start(next) }, Modifier.fillMaxWidth(), Weight.HERO,
            )
        }
    }
}

/** The session's steps in order. Any of them can be opened; the next one is in bold. */
@Composable
private fun Steps(vm: PracticeViewModel, session: Session, lesson: Lesson) {
    val next = session.steps.firstOrNull { it !in session.done }
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), gap = 0.dp) {
        session.steps.forEachIndexed { i, step ->
            val done = step in session.done
            val (title, note) = step(vm, session, lesson, step)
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
                Note(if (done) "Done" else note)
            }
        }
    }
}

/** A step's place in the session: a green tick once done, ink when it is the next, quiet before that. */
@Composable
private fun StepMark(number: Int, done: Boolean, next: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(if (done) palette.voice else if (next) scheme.primary else palette.fill),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(CoachIcons.Check, contentDescription = null, tint = palette.onVoice, modifier = Modifier.size(16.dp))
        } else {
            Text("$number", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (next) scheme.onPrimary else scheme.onSurfaceVariant)
        }
    }
}

/** Why the session is on its lesson, in a line or two. */
private fun why(vm: PracticeViewModel, session: Session, lesson: Lesson): String = when (session.why) {
    Session.Why.WEAK -> {
        val report = vm.sounds.firstOrNull { lesson.teaches(it.sound) }
        if (report == null) "A sound that has been giving you trouble."
        else "${measure(vm).replaceFirstChar { it.uppercase() }} in ${report.good} of your last ${report.tries} tries." +
            slip(report).let { if (it.isEmpty()) "" else " ${it.replaceFirstChar { c -> c.uppercase() }}." }
    }
    Session.Why.NEXT -> "The next lesson you haven't learned yet."
    Session.Why.AGAIN -> "Every lesson is learned, so this one comes round again."
}

/** What a sound is counted by: how often it was native where the accent is worked on, how often it was clear otherwise. */
private fun measure(vm: PracticeViewModel) = if (vm.settings.accent) "native" else "clear"

/** A step's name and what it asks for. */
private fun step(vm: PracticeViewModel, session: Session, lesson: Lesson, step: String): Pair<String, String> = when (step) {
    Session.LISTEN -> "Hear the difference" to "${Listening.QUESTIONS} words"
    Session.DRILL -> "Say it" to "${if (session.shortDrill) Sessions.SHORT_DRILL else lesson.items.size} words"
    Session.WORD -> "Your word: ${session.word}" to ""
    Session.TALK -> "Talk freely" to "${Talks.ENOUGH} answers"
    else -> (vm.sentences.firstOrNull { Session.sentence(it.id) == step }?.text ?: "A sentence") to ""
}

/** What is said in the sound's place most often: "you often say /s/", or nothing when it has no usual slip. */
private fun slip(report: SoundReport): String = when (report.slip) {
    null -> ""
    "" -> "you often leave it out"
    else -> "you often say /${report.slip}/"
}

/** The sounds that have come up often enough, the ones going worst first: how many of each one's last tries came out well. */
@Composable
private fun WeakestSounds(vm: PracticeViewModel) {
    var all by rememberSaveable { mutableStateOf(false) }
    val reports = vm.sounds
    Card(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp), gap = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading("Weakest sounds", Modifier.weight(1f))
            Row(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { vm.show(Page.SOUNDS) }.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("All sounds", style = MaterialTheme.typography.titleSmall)
                Icon(CoachIcons.Chevron, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        if (reports.isEmpty()) {
            Note("Once a sound has come up five times in what you record, it is listed here with how often it came out well. The day's sound is picked from the ones going worst.", Modifier.padding(bottom = 8.dp))
            return@Card
        }
        (if (all) reports else reports.take(SHOWN)).forEach { report ->
            val lesson = vm.lessonFor(report.sound)
            val colour = when {
                !report.weak -> palette.voice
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
                Text(report.sound, fontFamily = Gentium, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(34.dp))
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(palette.fill)) {
                    Box(Modifier.fillMaxWidth(report.share.coerceIn(0.02f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(colour))
                }
                Note("${report.good} of ${report.tries}", Modifier.width(56.dp))
            }
        }
        if (reports.size > SHOWN) {
            Row(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { all = !all }, verticalAlignment = Alignment.CenterVertically) {
                Text(if (all) "Show fewer" else "Show all ${reports.size}", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** How many sounds are listed before "Show all". */
private const val SHOWN = 3
