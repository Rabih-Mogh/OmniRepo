package app.spark.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.core.Chime
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.launch

private sealed interface Screen {
    data object Feed : Screen
    data object You : Screen
    data class Learn(val lesson: String) : Screen
}

/** The whole app: the first screen once, then the feed, with a lesson or the screen about you over it. */
@Composable
fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kept by Store.kept.collectAsStateWithLifecycle()
    val shelf by Library.shelf.collectAsStateWithLifecycle()
    var screen by remember { mutableStateOf<Screen>(Screen.Feed) }
    // Kept here, above the screens, so the feed is where it was left after a lesson.
    val feed = remember { FeedState() }
    val pager = rememberPagerState { feed.pages.size }

    // Each time the app comes to the front it looks for the morning's batch, at most once an hour.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        scope.launch { Library.refresh(context) }
        Writer.start(context, quiet = true)
    }
    // With a key, the phone writes its own reels, but only when the feed is running out or has gone old:
    // looked at when the app comes to the front, above, and at the moment the feed turns low.
    val low = remember(kept.seen.size, kept.goal, shelf) { Writer.needed() }
    LaunchedEffect(low) { if (low) Writer.start(context, quiet = true) }
    LaunchedEffect(shelf) { if (shelf.reels.isNotEmpty()) Store.keepOnly(shelf.reels.keys, shelf.lessons.keys) }
    BackHandler(kept.welcomed && screen != Screen.Feed) { screen = Screen.Feed }

    // The day's goal is marked once, at the moment it is reached, not each time the app opens after it.
    val feel = rememberFeel()
    val met = kept.days.metOn(Store.today())
    var wasMet by remember { mutableStateOf(met) }
    LaunchedEffect(met) {
        if (met && !wasMet) feel(Chime.GOAL)
        wasMet = met
    }
    // New reels written on the phone are heard as they join the feed.
    val writer by Writer.state.collectAsStateWithLifecycle()
    var wasWriting by remember { mutableStateOf(false) }
    LaunchedEffect(writer) {
        if (wasWriting && writer is Writer.State.Done) feel(Chime.ARRIVE)
        wasWriting = writer is Writer.State.Working
    }
    UpdateDialog()

    val current = screen
    val lesson = (current as? Screen.Learn)?.let { shelf.lessons[it.lesson] }
    when {
        !kept.welcomed -> Welcome(kept)
        lesson != null -> LessonScreen(lesson) { score ->
            score?.let { Store.finished(lesson, it, FeedState.lessonsLeft()) }
            screen = Screen.Feed
        }

        current == Screen.You -> You(kept, shelf, onBack = { screen = Screen.Feed }, onLesson = { screen = Screen.Learn(it.id) })
        else -> FeedScreen(feed, pager, shelf, kept, onLesson = { screen = Screen.Learn(it.id) }, onYou = {
            feed.pause()
            screen = Screen.You
        })
    }
}
