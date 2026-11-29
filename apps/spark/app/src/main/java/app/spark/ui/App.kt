package app.spark.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Reel
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.launch

/** The app's four places, along its foot. */
enum class Tab(val icon: ImageVector, val title: Int) {
    FEED(AppIcons.Home, R.string.tab_feed),
    LIBRARY(AppIcons.Books, R.string.tab_library),
    YOU(AppIcons.Person, R.string.tab_you),
    OPTIONS(AppIcons.Sliders, R.string.tab_options),
}

/** What is open over the tabs: a lesson, a reel's details, or one reel from the library. */
private sealed interface Over {
    data class Learn(val lesson: String) : Over
    data class About(val reel: String) : Over
    data class Watch(val reel: String) : Over
}

/** The whole app: the first screen once, then the four tabs, with a lesson or a reel opened over them. */
@Composable
fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kept by Store.kept.collectAsStateWithLifecycle()
    val shelf by Library.shelf.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.FEED) }
    val over = remember { mutableStateListOf<Over>() }
    // Kept here, above the screens, so the feed is where it was left after a lesson.
    val feed = remember { FeedState() }
    val pager = rememberPagerState { feed.pages.size }

    // Each time the app comes to the front it looks for published packs, at most once an hour.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        scope.launch { Library.refresh(context) }
        Writer.start(context, quiet = true)
    }
    // With a key, the phone writes its own reels, but only when the feed is running out or has gone old:
    // looked at when the app comes to the front, above, and at the moment the feed turns low.
    val low = remember(kept.seen.size, kept.goal, shelf) { Writer.needed() }
    LaunchedEffect(low) { if (low) Writer.start(context, quiet = true) }
    LaunchedEffect(shelf) { if (shelf.reels.isNotEmpty()) Store.keepOnly(shelf.reels.keys, shelf.lessons.keys) }
    // Back closes what is open, then returns to the feed, then leaves the app.
    BackHandler(kept.welcomed && (over.isNotEmpty() || tab != Tab.FEED)) {
        if (over.isNotEmpty()) over.removeAt(over.lastIndex) else tab = Tab.FEED
    }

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

    fun open(next: Over) {
        feed.pause()
        over += next
    }
    fun close() {
        if (over.isNotEmpty()) over.removeAt(over.lastIndex)
    }

    val top = over.lastOrNull()
    val lesson = (top as? Over.Learn)?.let { shelf.lessons[it.lesson] }
    val about = (top as? Over.About)?.let { shelf.reels[it.reel] }
    val watch = (top as? Over.Watch)?.let { shelf.reels[it.reel] }
    when {
        !kept.welcomed -> Welcome(kept)
        lesson != null -> LessonScreen(lesson) { score ->
            score?.let { Store.finished(lesson, it, FeedState.lessonsLeft()) }
            close()
        }

        about != null -> ReelDetails(
            about,
            shelf.origins[about.id],
            kept,
            lesson = about.lesson?.let(shelf.lessons::get),
            onBack = ::close,
            onLesson = {
                close()
                open(Over.Learn(it.id))
            },
        )

        watch != null -> ReelViewer(watch, kept, shelf, onBack = ::close, onLesson = { open(Over.Learn(it.id)) }, onAbout = { open(Over.About(watch.id)) })

        else -> Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.FEED -> FeedScreen(
                        feed, pager, shelf, kept,
                        onLesson = { open(Over.Learn(it.id)) },
                        onYou = {
                            feed.pause()
                            tab = Tab.YOU
                        },
                        onAbout = { open(Over.About(it.id)) },
                    )

                    Tab.LIBRARY -> LibraryScreen(kept, shelf, onLesson = { open(Over.Learn(it.id)) }, onReel = { open(Over.Watch(it.id)) })
                    Tab.YOU -> YouScreen(kept, shelf)
                    Tab.OPTIONS -> OptionsScreen(kept, shelf)
                }
            }
            Tabs(tab, kept) {
                if (tab == Tab.FEED && it != Tab.FEED) feed.pause()
                tab = it
            }
        }
    }
}

/**
 * The bar along the foot of the app: its four places, the one you are in picked out. The
 * tab about you is also where the day stands: the streak beside its flame, and how many of
 * today's reels are watched.
 */
@Composable
private fun Tabs(now: Tab, kept: Store.Kept, onPick: (Tab) -> Unit) {
    val today = Store.today()
    // Part of the page, not a slab on it: the page's own colour under a hairline.
    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Row(Modifier.fillMaxWidth().height(51.dp)) {
            for (tab in Tab.entries) {
                val picked = tab == now
                val colour = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                val name = stringResource(tab.title)
                val says = if (tab == Tab.YOU) stringResource(R.string.feed_you) else name
                Column(
                    Modifier.weight(1f).fillMaxSize().selectable(picked, role = Role.Tab) { onPick(tab) }.semantics { contentDescription = says },
                    Arrangement.Center,
                    Alignment.CenterHorizontally,
                ) {
                    if (tab == Tab.YOU) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.Bolt, null, Modifier.size(20.dp), tint = Amber.ink)
                            Text(String.format("%d", kept.days.streakOn(today)), color = colour, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            if (kept.days.metOn(today)) Icon(AppIcons.Check, null, Modifier.size(14.dp), tint = Right.ink)
                        }
                        Text(
                            stringResource(R.string.feed_progress, minOf(kept.days.on(today).reels, kept.goal), kept.goal),
                            color = colour,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    } else {
                        Icon(tab.icon, null, Modifier.size(22.dp), tint = colour)
                        Text(name, color = colour, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** One reel from the library, on a page of its own, played again from its start. */
@Composable
private fun ReelViewer(reel: Reel, kept: Store.Kept, shelf: Library.Shelf, onBack: () -> Unit, onLesson: (app.spark.core.Lesson) -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val lesson = reel.lesson?.let(shelf.lessons::get)
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(AppIcons.Back, stringResource(R.string.back)) }
            Text(stringResource(R.string.liked_title), style = MaterialTheme.typography.titleMedium)
        }
        Box(Modifier.weight(1f).padding(bottom = 8.dp)) {
            ReelPage(
                reel = reel,
                active = true,
                played = false,
                liked = reel.id in kept.liked,
                lessonDone = lesson?.let { it.id in kept.lessons },
                onPlayed = {},
                onLike = { Store.like(reel, reel.id !in kept.liked) },
                // Not for me, said of a reel gone back to, closes it.
                onLess = onBack,
                onLesson = { lesson?.let(onLesson) },
                onSource = { reel.source?.let { openPage(context, android.net.Uri.parse(it.url)) } },
                onMore = onAbout,
            )
        }
    }
}
