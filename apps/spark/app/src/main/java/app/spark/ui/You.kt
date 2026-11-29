package app.spark.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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

private const val ISSUES = "https://github.com/Rabih-Mogh/OmniRepo/issues/new"

/** The head of a tab's page. */
@Composable
private fun Heading(title: String) = Text(title, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

private val PAGE = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/**
 * The tab about the user: the streak and the day, what they have done so far, what they
 * want to learn, and what the app has learned about them.
 */
@Composable
fun YouScreen(kept: Store.Kept, shelf: Library.Shelf) {
    val context = LocalContext.current
    val today = Store.today()
    val days = kept.days.on(today)
    var noBrowser by remember { mutableStateOf(false) }
    val writes = Writer.key.collectAsStateWithLifecycle().value != null

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Heading(stringResource(R.string.tab_you)) }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                        Icon(AppIcons.Bolt, null, Modifier.size(40.dp), tint = Amber.ink)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.you_streak), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(streak(kept.days.streakOn(today)), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.you_today), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.you_today_reels, days.reels, kept.goal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(
                                    when {
                                        days.lesson -> R.string.you_lesson_done
                                        FeedState.lessonsLeft() -> R.string.you_lesson_todo
                                        else -> R.string.you_lesson_none
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                Note(stringResource(R.string.you_streak_about, Days.KEEPS))
            }
        }

        item {
            // Everything so far, in three numbers.
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                Tally(kept.seen.count { it in shelf.reels }, stringResource(R.string.you_seen), Modifier.weight(1f))
                Tally(kept.lessons.keys.count { it in shelf.lessons }, stringResource(R.string.you_learned), Modifier.weight(1f))
                Tally(kept.liked.count { it in shelf.reels }, stringResource(R.string.you_liked), Modifier.weight(1f))
            }
        }

        item {
            // With a key, the list goes straight to the reels written on this phone; without one, it can be sent off.
            Section(stringResource(R.string.wishes_title), stringResource(if (writes) R.string.wishes_about_writer else R.string.wishes_about)) {
                WishEditor(kept.wishes)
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

        item {
            Section(stringResource(R.string.taste_title), stringResource(R.string.taste_about)) {
                if (kept.taste.topics.isEmpty()) Note(stringResource(R.string.taste_empty))
                for ((topic, leaning) in kept.taste.topics.entries.sortedByDescending { it.value.value }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(topicName(topic), Modifier.width(104.dp), style = MaterialTheme.typography.bodyMedium)
                        // Half full is neither here nor there; empty is always skipped, full always held.
                        LinearProgressIndicator(progress = { ((leaning.value + 1) / 2).toFloat() }, Modifier.weight(1f), drawStopIndicator = {})
                    }
                }
            }
        }
    }
}

@Composable
private fun Tally(count: Int, label: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}) {
            Text(String.format("%d", count), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The tab of what there is to go back to: every lesson, those still to take first, and the
 * reels the user liked.
 */
@Composable
fun LibraryScreen(kept: Store.Kept, shelf: Library.Shelf, onLesson: (Lesson) -> Unit, onReel: (Reel) -> Unit) {
    val lessons = shelf.lessons.values.reversed()
    val (done, todo) = lessons.partition { it.id in kept.lessons }
    val liked = shelf.reels.values.filter { it.id in kept.liked }.reversed()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Heading(stringResource(R.string.tab_library)) }

        item { ShelfTitle(stringResource(R.string.lessons_todo), todo.size) }
        if (todo.isEmpty()) item { Note(stringResource(R.string.lessons_todo_none)) }
        items(todo, key = { it.id }) { LessonRow(it, null, onLesson) }

        if (done.isNotEmpty()) {
            item { ShelfTitle(stringResource(R.string.lessons_done), done.size) }
            items(done, key = { it.id }) { LessonRow(it, kept.lessons[it.id], onLesson) }
        }

        item { ShelfTitle(stringResource(R.string.liked_title), liked.size) }
        if (liked.isEmpty()) item { Note(stringResource(R.string.liked_none)) }
        items(liked, key = { "reel " + it.id }) { reel ->
            Surface(onClick = { onReel(reel) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Icon(AppIcons.Heart, null, Modifier.size(18.dp), tint = look(reel.topic).glow)
                    // The reels are in English whatever the phone's language.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(Modifier.weight(1f)) {
                            Text(reel.hook, style = MaterialTheme.typography.titleSmall)
                            Text(topicName(reel.topic), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfTitle(title: String, count: Int) {
    Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(String.format("%d", count), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LessonRow(lesson: Lesson, score: Store.Score?, onLesson: (Lesson) -> Unit) {
    Surface(onClick = { onLesson(lesson) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                Text(topicName(lesson.topic) + " · " + lesson.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            score?.let {
                if (it.of > 0) Text(stringResource(R.string.lessons_score, it.right, it.of), style = MaterialTheme.typography.labelLarge, color = Right.ink)
                Icon(AppIcons.Check, stringResource(R.string.reel_lesson_done), Modifier.size(20.dp), tint = Right.ink)
            }
        }
    }
}

/** The tab of settings: the day's goal, sounds, the reels written on the phone, the published packs, and the app's own version. */
@Composable
fun OptionsScreen(kept: Store.Kept, shelf: Library.Shelf) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feel = rememberFeel()
    val fetch by Library.state.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PAGE, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Heading(stringResource(R.string.tab_options)) }

        item {
            Section(stringResource(R.string.goal_title), stringResource(R.string.goal_about)) {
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
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
            Section(stringResource(R.string.library_title), stringResource(R.string.library_count, shelf.reels.size, shelf.lessons.size, shelf.reels.keys.count { it !in kept.seen })) {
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
            }
        }

        item { VersionFooter() }
    }
}

@Composable
private fun Section(title: String, about: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Note(about)
        content()
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** The list of things the user wants to learn, with a box to add to it. */
@Composable
fun WishEditor(wishes: List<String>) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        Store.wish(text)
        text = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                text,
                { text = it },
                Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.wish_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
            Button(onClick = ::add, enabled = text.isNotBlank()) { Text(stringResource(R.string.add)) }
        }
        if (wishes.isEmpty()) Note(stringResource(R.string.wishes_empty))
        for (wish in wishes) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(wish, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { Store.unwish(wish) }) { Icon(AppIcons.Close, stringResource(R.string.remove_item, wish), Modifier.size(20.dp)) }
            }
        }
    }
}

/** The first screen: what Spark is, and what the user wants from it. Shown once. */
@Composable
fun Welcome(kept: Store.Kept) {
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.size(24.dp))
        Icon(AppIcons.Bolt, null, Modifier.size(48.dp), tint = Amber.ink)
        Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WishEditor(kept.wishes)
        Spacer(Modifier.weight(1f))
        Button(onClick = Store::welcomed, Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_start)) }
    }
}
