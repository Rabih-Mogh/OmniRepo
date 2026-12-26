package app.spark.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Lesson
import app.spark.core.Reel
import app.spark.data.Courses
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.launch

/** The app's three places, along its foot: each in outline, and filled for the one you are in. The lessons come first: they are what the app is for. */
enum class Tab(val icon: ImageVector, val picked: ImageVector, val title: Int) {
    LEARN(AppIcons.Books, AppIcons.BooksFilled, R.string.tab_learn),
    FEED(AppIcons.Reels, AppIcons.ReelsFilled, R.string.tab_feed),
    YOU(AppIcons.Person, AppIcons.PersonFilled, R.string.tab_you),
}

/** What is open over the tabs: a lesson, one reel from the library, the settings, or, as a sheet over any of them, a reel's details. */
private sealed interface Over {
    data class Learn(val lesson: String) : Over
    data class Watch(val reel: String) : Over
    data object Settings : Over
    data class About(val reel: String) : Over
}

/**
 * The whole app: the first screen once, then the three tabs, with a lesson, a reel or the
 * settings opened over them. It opens on the lessons. The reels and the lessons themselves
 * are on the board, dark edge to edge whatever the phone is set to; the pages around them
 * are light or dark as the phone is.
 */
@Composable
fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kept by Store.kept.collectAsStateWithLifecycle()
    val shelf by Library.shelf.collectAsStateWithLifecycle()
    val courses by Courses.all.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.LEARN) }
    val over = remember { mutableStateListOf<Over>() }
    // Kept here, above the screens, so the feed is where it was left after a lesson.
    val feed = remember { FeedState() }
    val pager = rememberPagerState { feed.pages.size }

    // Each time the app comes to the front it looks for published packs, at most once an hour.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        scope.launch { Library.refresh(context) }
        Writer.start(context, quiet = true)
    }
    // With a key, the phone writes its own lessons and reels, but only when the lessons have all been taken
    // or the feed is running out or has gone old: looked at when the app comes to the front, above, and at
    // the moment either runs low.
    val low = remember(kept.seen.size, kept.lessons.size, kept.goal, shelf) { Writer.needed() }
    LaunchedEffect(low) { if (low) Writer.start(context, quiet = true) }
    LaunchedEffect(shelf) { if (shelf.reels.isNotEmpty()) Store.keepOnly(shelf.reels.keys, shelf.lessons.keys) }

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
        if (over.isEmpty() && tab == Tab.FEED) feed.resume()
    }
    // Back closes what is open, then returns to the lessons, then leaves the app.
    BackHandler(kept.welcomed && (over.isNotEmpty() || tab != Tab.LEARN)) {
        if (over.isNotEmpty()) {
            close()
        } else {
            if (tab == Tab.FEED) feed.pause()
            tab = Tab.LEARN
        }
    }

    // A sheet lies over whatever page is beneath it; the page is the last thing opened that isn't a sheet.
    val sheet = (over.lastOrNull() as? Over.About)?.let { shelf.reels[it.reel] }
    val page = over.lastOrNull { it !is Over.About }.takeIf { kept.welcomed }
    val board = kept.welcomed && (page is Over.Learn || page is Over.Watch || (page == null && tab == Tab.FEED))

    // The bars at the top and foot of the phone take the colour of the page, and their icons the opposite.
    val dark = board || isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    Box(Modifier.fillMaxSize().background(if (board) Ink else MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        if (!kept.welcomed) {
            Welcome(kept)
        } else {
            // Opening something answers the tap that opened it: it grows out of the page beneath.
            AnimatedContent(
                page,
                transitionSpec = { (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.95f)) togetherWith fadeOut(tween(140)) },
                label = "page",
            ) { now ->
                when (now) {
                    is Over.Learn -> shelf.lessons[now.lesson]?.let { lesson ->
                        val teaser = shelf.reels.values.firstOrNull { it.lesson == lesson.id }
                        BoardTheme(lesson.topic) {
                            LessonScreen(
                                lesson,
                                takeaway = teaser?.takeaway,
                                // What to take next: the part after this one on its path, if it is written and not taken; failing that, the lesson suggested.
                                next = shelf.lessons.values.firstOrNull { it.path != null && it.path == lesson.path && it.part == (lesson.part ?: 0) + 1 && it.id !in kept.lessons }
                                    ?: upNext(shelf, kept, courses)?.takeIf { it.id != lesson.id },
                                onNext = {
                                    close()
                                    open(Over.Learn(it.id))
                                },
                            ) { score ->
                                score?.let { Store.finished(lesson, it, FeedState.lessonsLeft()) }
                                close()
                            }
                        }
                    }

                    is Over.Watch -> shelf.reels[now.reel]?.let { reel ->
                        BoardTheme(reel.topic) {
                            ReelViewer(reel, kept, shelf, onBack = ::close, onLesson = { open(Over.Learn(it.id)) }, onAbout = { open(Over.About(reel.id)) })
                        }
                    }

                    Over.Settings -> SettingsScreen(kept, shelf, onBack = ::close)
                    is Over.About, null -> Tabs(tab, kept, shelf, feed, pager, onTab = {
                        if (tab == Tab.FEED && it != Tab.FEED) feed.pause()
                        tab = it
                    }, open = ::open)
                }
            }

            // A reel's details rise over the reel as a sheet, and a tap outside it sends it back down.
            var last by remember { mutableStateOf<Reel?>(null) }
            if (sheet != null) last = sheet
            AnimatedVisibility(sheet != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(remember { MutableInteractionSource() }, indication = null, onClick = ::close))
            }
            AnimatedVisibility(
                sheet != null,
                Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(260)) { it },
                exit = slideOutVertically(tween(200)) { it },
            ) {
                last?.let { reel ->
                    BoardTheme(reel.topic) {
                        Surface(Modifier.fillMaxWidth().fillMaxHeight(0.86f), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                            ReelDetails(
                                reel,
                                shelf.origins[reel.id],
                                kept,
                                lesson = reel.lesson?.let(shelf.lessons::get),
                                onBack = ::close,
                                onLesson = {
                                    close()
                                    open(Over.Learn(it.id))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The three tabs and the bar along their foot. The reels are on the board, and so is their bar. */
@Composable
private fun Tabs(
    tab: Tab,
    kept: Store.Kept,
    shelf: Library.Shelf,
    feed: FeedState,
    pager: androidx.compose.foundation.pager.PagerState,
    onTab: (Tab) -> Unit,
    open: (Over) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Crossfade(tab, Modifier.weight(1f), tween(160), label = "tab") { now ->
            when (now) {
                Tab.FEED -> BoardTheme(null) {
                    FeedScreen(feed, pager, shelf, kept, onLesson = { open(Over.Learn(it.id)) }, onYou = { onTab(Tab.YOU) }, onAbout = { open(Over.About(it.id)) })
                }

                Tab.LEARN -> LearnScreen(kept, shelf, onLesson = { open(Over.Learn(it.id)) }, onYou = { onTab(Tab.YOU) })
                Tab.YOU -> YouScreen(kept, shelf, onSettings = { open(Over.Settings) }, onReel = { open(Over.Watch(it.id)) }, onAbout = { open(Over.About(it.id)) })
            }
        }
        TabBar(tab, onBoard = tab == Tab.FEED, onTab)
    }
}

/**
 * The bar along the foot of the app: its three places, the one you are in filled in. It is
 * part of the page, not a slab on it: the page's own colour under a hairline.
 */
@Composable
private fun TabBar(now: Tab, onBoard: Boolean, onPick: (Tab) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.background(if (onBoard) Ink else scheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = if (onBoard) Color(0xFF2A2950) else scheme.outlineVariant.copy(alpha = 0.7f))
        Row(Modifier.fillMaxWidth().height(51.dp)) {
            for (tab in Tab.entries) {
                val picked = tab == now
                val colour = when {
                    onBoard -> if (picked) Amber.fill else Color(0xFF8E90A6)
                    else -> if (picked) scheme.onSurface else scheme.onSurfaceVariant
                }
                Column(
                    Modifier.weight(1f).fillMaxSize().selectable(picked, role = Role.Tab) { onPick(tab) },
                    Arrangement.Center,
                    Alignment.CenterHorizontally,
                ) {
                    Icon(if (picked) tab.picked else tab.icon, null, Modifier.size(22.dp), tint = colour)
                    Text(
                        stringResource(tab.title),
                        color = colour,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** One reel from the library, on a page of its own, played again from its start. */
@Composable
private fun ReelViewer(reel: Reel, kept: Store.Kept, shelf: Library.Shelf, onBack: () -> Unit, onLesson: (Lesson) -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val lesson = reel.lesson?.let(shelf.lessons::get)
    Box(Modifier.fillMaxSize()) {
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
        // The way back, where the feed has the day's count.
        IconButton(onClick = onBack, Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 8.dp)) {
            Icon(AppIcons.Close, stringResource(R.string.back), tint = Chalk)
        }
    }
}
