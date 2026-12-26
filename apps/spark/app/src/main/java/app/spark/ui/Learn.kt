package app.spark.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Course
import app.spark.core.Lesson
import app.spark.data.Courses
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer

/**
 * The lesson to take next. A path comes before a lesson that stands alone, a path already
 * begun before one that isn't, and on a path the parts are taken in order: the first one
 * written and not yet taken. Failing a path, the lesson on the subject that holds the user most.
 */
fun upNext(shelf: Library.Shelf, kept: Store.Kept, paths: List<Course>): Lesson? {
    fun parts(course: Course) = shelf.lessons.values.filter { it.path == course.id && it.part != null }.sortedBy { it.part }
    return paths.reversed()
        .sortedByDescending { course -> parts(course).any { it.id in kept.lessons } }
        .firstNotNullOfOrNull { course -> parts(course).firstOrNull { it.id !in kept.lessons } }
        ?: FeedState.suggested()
}

/**
 * The app's home: the lesson to take now, then everything else there is to work through.
 * The paths, each a series of lessons for one thing the user asked to learn, and the
 * lessons that stand alone, those still to take before those finished.
 */
@Composable
fun LearnScreen(kept: Store.Kept, shelf: Library.Shelf, onLesson: (Lesson) -> Unit, onYou: () -> Unit) {
    val today = Store.today()
    val courses by Courses.all.collectAsStateWithLifecycle()
    val paths = courses.filter { it.parts.isNotEmpty() }.reversed()
    val writes = Writer.key.collectAsStateWithLifecycle().value != null
    val writing = Writer.state.collectAsStateWithLifecycle().value as? Writer.State.Working
    // A lesson of a path is found on its path, not in the lists below it.
    val lessons = shelf.lessons.values.filter { lesson -> lesson.path == null || paths.none { it.id == lesson.path } }.reversed()
    val next = upNext(shelf, kept, courses)
    // The one on the card above isn't listed a second time under it.
    val (done, todo) = lessons.filter { it.id != next?.id || it.id in kept.lessons }.partition { it.id in kept.lessons }
    val learned = kept.days.on(today).lesson

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading(stringResource(R.string.tab_learn), Modifier.weight(1f))
                // The streak, and the way to the page about it.
                val label = stringResource(R.string.feed_you)
                Row(
                    Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onYou).semantics { contentDescription = label }.padding(horizontal = 10.dp, vertical = 8.dp),
                    Arrangement.spacedBy(5.dp),
                    Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Spark, null, Modifier.size(16.dp), tint = Amber.ink)
                    Text(String.format("%d", kept.days.streakOn(today)), style = MaterialTheme.typography.titleSmall, color = Amber.ink)
                }
            }
        }

        // Lessons being written are seen from the page they are for.
        writing?.let { item { WriterProgress(it, Modifier.padding(vertical = 4.dp), title = stringResource(R.string.writer_feed)) } }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Part(stringResource(if (learned) R.string.learn_next_done else R.string.learn_today))
                if (next != null) {
                    val course = paths.firstOrNull { it.id == next.path }
                    NextCard(next, course, begun = false, onLesson)
                } else {
                    Note(stringResource(if (writing != null) R.string.learn_none_writing else if (writes) R.string.learn_none_key else R.string.learn_none))
                }
            }
        }

        item { Part(stringResource(R.string.paths_title), paths.size) }
        if (paths.isEmpty()) item { Note(stringResource(if (writes) R.string.paths_none_key else R.string.paths_none)) }
        items(paths, key = { "path " + it.id }) { course ->
            PathCard(course, shelf.lessons.values.filter { it.path == course.id }.associateBy { it.part }, kept, onLesson)
        }

        if (todo.isNotEmpty()) {
            item { Part(stringResource(R.string.lessons_todo), todo.size) }
            items(todo, key = { it.id }) { LessonRow(it, null, onLesson) }
        }

        if (done.isNotEmpty()) {
            item { Part(stringResource(R.string.lessons_done), done.size) }
            items(done, key = { it.id }) { LessonRow(it, kept.lessons[it.id], onLesson) }
        }
    }
}

/**
 * The lesson to take now, as a piece of the board it is taken on: its subject or its place
 * on its path, its name, what it teaches, how long it is, and the one button that starts it.
 */
@Composable
private fun NextCard(lesson: Lesson, course: Course?, begun: Boolean, onLesson: (Lesson) -> Unit) {
    BoardTheme(lesson.topic) {
        Surface(onClick = { onLesson(lesson) }, shape = RoundedCornerShape(24.dp), color = Ink, contentColor = Chalk) {
            Column(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(8.dp)) {
                Text(
                    if (course != null && lesson.part != null) stringResource(R.string.learn_part, course.title, lesson.part!!, course.parts.size) else topicName(lesson.topic),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                // Lessons are in English whatever the phone's language, so they read from the left.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                        Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
                        Text(lesson.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pluralStringResource(R.plurals.learn_steps, lesson.steps.size, lesson.steps.size),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SparkButton(onClick = { onLesson(lesson) }) { Text(stringResource(if (begun) R.string.lesson_continue else R.string.learn_start)) }
                }
            }
        }
    }
}

/**
 * A path: its name, how far along it the user is, and its parts in order. A part that has
 * been written opens as a lesson; one that hasn't says so, with what it will teach.
 */
@Composable
private fun PathCard(course: Course, lessons: Map<Int?, Lesson>, kept: Store.Kept, onLesson: (Lesson) -> Unit) {
    var open by rememberSaveable(course.id) { mutableStateOf(true) }
    val taken = lessons.values.count { it.id in kept.lessons }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                    Text(course.title, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.path_progress, taken, course.parts.size), style = MaterialTheme.typography.bodySmall, color = faint)
                    LinearProgressIndicator(
                        progress = { taken / course.parts.size.toFloat() },
                        Modifier.fillMaxWidth(),
                        color = Amber.fill,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        drawStopIndicator = {},
                    )
                }
                Icon(AppIcons.Down, null, Modifier.size(20.dp).rotate(if (open) 180f else 0f), tint = faint)
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    course.parts.forEachIndexed { i, part ->
                        val lesson = lessons[i + 1]
                        val done = lesson != null && lesson.id in kept.lessons
                        Row(
                            Modifier.fillMaxWidth().then(if (lesson != null) Modifier.clickable { onLesson(lesson) } else Modifier).padding(horizontal = 16.dp, vertical = 8.dp),
                            Arrangement.spacedBy(12.dp),
                            Alignment.CenterVertically,
                        ) {
                            // Its number: filled once taken, ringed when ready to take, faint while it is still to be written.
                            Box(
                                Modifier.size(26.dp).clip(CircleShape).then(
                                    when {
                                        done -> Modifier.background(Amber.fill)
                                        lesson != null -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    },
                                ),
                                Alignment.Center,
                            ) {
                                if (done) {
                                    Icon(AppIcons.Check, stringResource(R.string.reel_lesson_done), Modifier.size(14.dp), tint = Amber.on)
                                } else {
                                    Text(String.format("%d", i + 1), style = MaterialTheme.typography.labelMedium, color = if (lesson != null) MaterialTheme.colorScheme.onSurface else faint)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(lesson?.title ?: part.title, style = MaterialTheme.typography.titleSmall, color = if (lesson != null) MaterialTheme.colorScheme.onSurface else faint)
                                Text(if (lesson != null) part.aim else stringResource(R.string.path_unwritten), style = MaterialTheme.typography.bodySmall, color = faint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonRow(lesson: Lesson, score: Store.Score?, onLesson: (Lesson) -> Unit) {
    val dark = isSystemInDarkTheme()
    Surface(onClick = { onLesson(lesson) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 12.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            // Its subject, as a stripe of the subject's colour.
            Box(Modifier.width(5.dp).fillMaxHeight().clip(RoundedCornerShape(50)).background(look(lesson.topic).let { if (dark) it.glow else it.deep }))
            Column(Modifier.weight(1f)) {
                Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            score?.let {
                if (it.of > 0) Text(stringResource(R.string.lessons_score, it.right, it.of), style = MaterialTheme.typography.labelLarge, color = Right.ink)
                Icon(AppIcons.Check, stringResource(R.string.reel_lesson_done), Modifier.size(20.dp), tint = Right.ink)
            }
        }
    }
}

