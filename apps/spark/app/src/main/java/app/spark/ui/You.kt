package app.spark.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Days
import app.spark.core.Lesson
import app.spark.core.Letter
import app.spark.core.Reel
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val ISSUES = "https://github.com/Rabih-Mogh/OmniRepo/issues/new"

private val PAGE = PaddingValues(horizontal = 18.dp, vertical = 10.dp)

/** The head of a tab's page. */
@Composable
private fun Heading(title: String, modifier: Modifier = Modifier) = Text(title, modifier.padding(top = 6.dp), style = MaterialTheme.typography.headlineMedium)

/** The name of a part of a page. */
@Composable
private fun Part(title: String, count: Int? = null) {
    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        count?.let { Text(String.format("%d", it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/**
 * The week [today] is in, a mark to a day, from the day the phone's language starts its
 * week on: amber for a day that counted, a ring for today while it is still open, a dot
 * for a missed day that was let go. With [land], today's mark arrives with a bounce.
 */
@Composable
fun WeekStrip(days: Days, today: Long, modifier: Modifier = Modifier, land: Boolean = false) {
    val locale = Locale.getDefault()
    val first = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val offset = remember(today, first) { (LocalDate.ofEpochDay(today).dayOfWeek.value - first.value + 7) % 7 }
    val marks = remember(days, today, offset) { days.week(today, offset) }
    val landing = remember { Animatable(if (land) 0.3f else 1f) }
    LaunchedEffect(Unit) { if (land) landing.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    val idle = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        marks.forEachIndexed { i, mark ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val now = i == offset
                Box(
                    Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            val scale = if (now) landing.value else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .then(
                            when (mark) {
                                Days.Mark.KEPT -> Modifier.background(Amber.fill)
                                Days.Mark.OPEN -> Modifier.border(2.5.dp, Amber.fill, CircleShape)
                                Days.Mark.AHEAD -> Modifier.background(idle.copy(alpha = 0.5f))
                                else -> Modifier.background(idle)
                            },
                        ),
                    Alignment.Center,
                ) {
                    if (mark == Days.Mark.KEPT && now) Icon(AppIcons.Spark, null, Modifier.size(14.dp), tint = Amber.on)
                    if (mark == Days.Mark.REST) Box(Modifier.size(6.dp).clip(CircleShape).background(Amber.fill))
                }
                Text(
                    first.plus(i.toLong()).getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The tab about the user: the streak and the week, where today stands, what holds their
 * attention, and what they want to learn. The settings are behind the sliders at its head.
 */
@Composable
fun YouScreen(kept: Store.Kept, shelf: Library.Shelf, onSettings: () -> Unit) {
    val today = Store.today()
    val days = kept.days.on(today)
    val writes = Writer.key.collectAsStateWithLifecycle().value != null
    val faint = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading(stringResource(R.string.tab_you), Modifier.weight(1f))
                IconButton(onClick = onSettings) { Icon(AppIcons.Sliders, stringResource(R.string.settings_title)) }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Spark, null, Modifier.size(22.dp), tint = Amber.ink)
                    Text(stringResource(R.string.you_streak) + ": " + streak(kept.days.streakOn(today)), style = MaterialTheme.typography.titleLarge)
                }
                WeekStrip(kept.days, today)
                Note(stringResource(R.string.you_streak_about, Days.KEEPS))
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Part(stringResource(R.string.you_today))
                Row {
                    Text(stringResource(R.string.you_today_reels, days.reels, kept.goal), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(
                            when {
                                days.lesson -> R.string.you_lesson_done
                                FeedState.lessonsLeft() -> R.string.you_lesson_todo
                                else -> R.string.you_lesson_none
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = faint,
                    )
                }
                LinearProgressIndicator(
                    progress = { (days.reels / kept.goal.toFloat()).coerceIn(0f, 1f) },
                    Modifier.fillMaxWidth(),
                    color = Amber.fill,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
                Note(stringResource(R.string.you_totals, kept.seen.count { it in shelf.reels }, kept.lessons.keys.count { it in shelf.lessons }, kept.liked.count { it in shelf.reels }))
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Part(stringResource(R.string.taste_title))
                val topics = kept.taste.topics.entries.sortedByDescending { it.value.value }
                if (topics.isEmpty()) {
                    Note(stringResource(R.string.taste_empty))
                } else {
                    // One bar, a stretch to a subject, as long as the subject has held you.
                    val dark = isSystemInDarkTheme()
                    Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)), Arrangement.spacedBy(2.dp)) {
                        for ((topic, leaning) in topics) {
                            Box(Modifier.weight(((leaning.value + 1) / 2).toFloat().coerceAtLeast(0.08f)).fillMaxHeight().background(look(topic).let { if (dark) it.glow else it.deep }))
                        }
                    }
                    Text(topics.map { topicName(it.key) }.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = faint)
                    Note(stringResource(R.string.taste_about))
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Part(stringResource(R.string.wishes_title))
                Note(stringResource(if (writes) R.string.wishes_about_writer else R.string.wishes_about))
                WishEditor(kept.wishes)
            }
        }
    }
}

/**
 * The tab of what there is to go back to: every lesson, those still to take first, the
 * reels the user liked, and the questions they asked.
 */
@Composable
fun LibraryScreen(kept: Store.Kept, shelf: Library.Shelf, onLesson: (Lesson) -> Unit, onReel: (Reel) -> Unit, onAbout: (Reel) -> Unit) {
    val lessons = shelf.lessons.values.reversed()
    val (done, todo) = lessons.partition { it.id in kept.lessons }
    val liked = shelf.reels.values.filter { it.id in kept.liked }.reversed()
    val asked = kept.asked.entries.mapNotNull { (id, all) -> shelf.reels[id]?.let { reel -> all.lastOrNull()?.let { reel to it } } }.sortedByDescending { it.second.day }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Heading(stringResource(R.string.tab_library)) }

        item { Part(stringResource(R.string.lessons_todo), todo.size) }
        if (todo.isEmpty()) item { Note(stringResource(R.string.lessons_todo_none)) }
        items(todo, key = { it.id }) { LessonRow(it, null, onLesson) }

        if (done.isNotEmpty()) {
            item { Part(stringResource(R.string.lessons_done), done.size) }
            items(done, key = { it.id }) { LessonRow(it, kept.lessons[it.id], onLesson) }
        }

        item { Part(stringResource(R.string.liked_title), liked.size) }
        if (liked.isEmpty()) {
            item { Note(stringResource(R.string.liked_none)) }
        } else {
            item {
                // The reels themselves in small, each a piece of the board under its subject's colour.
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(liked, key = { it.id }) { reel ->
                        Column(
                            Modifier.width(128.dp).height(148.dp).clip(RoundedCornerShape(14.dp)).background(Ink).clickable { onReel(reel) },
                        ) {
                            Box(Modifier.fillMaxWidth().height(4.dp).background(look(reel.topic).glow))
                            Spacer(Modifier.weight(1f))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(reel.hook, Modifier.padding(10.dp), color = Chalk, style = MaterialTheme.typography.labelLarge, maxLines = 5, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        item { Part(stringResource(R.string.asked_title), asked.size) }
        if (asked.isEmpty()) item { Note(stringResource(R.string.asked_none)) }
        items(asked, key = { "asked " + it.first.id }) { (reel, one) ->
            Surface(onClick = { onAbout(reel) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(3.dp)) {
                    Text(one.question, style = MaterialTheme.typography.titleSmall)
                    Text(one.answer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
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

/**
 * The settings, opened from the tab about you: the day's goal, sounds, the reels written
 * on the phone, and, folded away, what is sent to whom and the older way of getting reels.
 */
@Composable
fun SettingsScreen(kept: Store.Kept, shelf: Library.Shelf, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feel = rememberFeel()
    val fetch by Library.state.collectAsStateWithLifecycle()
    val writes = Writer.key.collectAsStateWithLifecycle().value != null
    var noBrowser by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(AppIcons.Back, stringResource(R.string.back)) }
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Part(stringResource(R.string.goal_title))
                Note(stringResource(R.string.goal_about))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (reels in Store.GOALS) {
                        FilterChip(kept.goal == reels, onClick = { Store.goal(reels) }, label = { Text(stringResource(R.string.goal_reels, reels)) })
                    }
                }
            }
        }

        item {
            val title = stringResource(R.string.sounds_title)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Note(stringResource(R.string.sounds_about))
                }
                Switch(
                    kept.sounds,
                    {
                        Store.sounds(it)
                        // Turning them on lets you hear what you turned on.
                        if (it) feel(Chime.RIGHT)
                    },
                    Modifier.semantics { contentDescription = title },
                )
            }
        }

        item { WriterSection() }

        item {
            Column {
                Fold(stringResource(R.string.fold_sent)) { Note(stringResource(R.string.writer_privacy)) }
                Fold(stringResource(R.string.fold_packs)) {
                    Note(stringResource(R.string.library_count, shelf.reels.size, shelf.lessons.size, shelf.reels.keys.count { it !in kept.seen }))
                    OutlinedButton(onClick = { scope.launch { Library.refresh(context, quiet = false) } }, enabled = fetch != Library.State.Looking) {
                        Text(stringResource(R.string.library_fetch))
                    }
                    when (val state = fetch) {
                        Library.State.Idle -> Unit
                        Library.State.Looking -> Note(stringResource(R.string.library_looking))
                        Library.State.Failed -> Note(stringResource(R.string.library_failed))
                        is Library.State.Found ->
                            Note(if (state.reels > 0) pluralStringResource(R.plurals.library_found, state.reels, state.reels) else stringResource(R.string.library_nothing))
                    }
                    // Without a key, the list of things to learn can be sent to whoever writes the published packs.
                    if (!writes) {
                        OutlinedButton(
                            onClick = {
                                val url = Uri.parse(ISSUES).buildUpon()
                                    .appendQueryParameter("title", Letter.TITLE)
                                    .appendQueryParameter("body", Letter.write(kept.wishes, kept.taste, shelf.reels.values.filter { it.id in kept.more }, shelf.reels.values.filter { it.id in kept.fewer }))
                                    .build()
                                noBrowser = !openPage(context, url)
                            },
                            enabled = kept.wishes.isNotEmpty(),
                        ) { Text(stringResource(R.string.wishes_send)) }
                        Note(stringResource(if (noBrowser) R.string.wishes_send_failed else R.string.wishes_send_about))
                    }
                }
            }
        }

        item { VersionFooter() }
    }
}

/** A part of a page kept shut until its name is tapped. */
@Composable
private fun Fold(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open = !open }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(AppIcons.Down, null, Modifier.size(20.dp).rotate(if (open) 180f else 0f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

/** The list of things the user wants to learn, each a chip that a tap on its cross takes away, with a box to add to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WishEditor(wishes: List<String>) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        Store.wish(text)
        text = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (wishes.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (wish in wishes) {
                    val remove = stringResource(R.string.remove_item, wish)
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(wish, style = MaterialTheme.typography.bodyMedium)
                        Icon(AppIcons.Close, remove, Modifier.padding(start = 4.dp).clip(CircleShape).clickable { Store.unwish(wish) }.padding(5.dp).size(14.dp))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                text,
                { text = it },
                Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.wish_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
            TextButton(onClick = ::add, enabled = text.isNotBlank()) { Text(stringResource(R.string.add)) }
        }
    }
}

/** The first screen: what Spark is, and what the user wants from it, with a few things to pick from. Shown once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Welcome(kept: Store.Kept) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp), Arrangement.spacedBy(16.dp)) {
        Wordmark()
        Text(stringResource(R.string.welcome_title), Modifier.padding(top = 20.dp), style = MaterialTheme.typography.displaySmall)
        Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // A few to start from: a tap adds one to the list, and another takes it off.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (suggestion in stringArrayResource(R.array.suggestions)) {
                val picked = kept.wishes.any { it.equals(suggestion, ignoreCase = true) }
                FilterChip(picked, onClick = { if (picked) Store.unwish(kept.wishes.first { it.equals(suggestion, ignoreCase = true) }) else Store.wish(suggestion) }, label = { Text(suggestion) })
            }
        }
        WishEditor(kept.wishes.filterNot { wish -> stringArrayResource(R.array.suggestions).any { it.equals(wish, ignoreCase = true) } })
        Spacer(Modifier.weight(1f))
        SparkButton(onClick = Store::welcomed, Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_start)) }
    }
}

/** The app's name beside its mark. */
@Composable
fun Wordmark() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(AppIcons.Spark, null, Modifier.size(24.dp), tint = Amber.ink)
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
    }
}
