package app.spark.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Lesson
import app.spark.core.Reel
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.launch

/** Opens [url] in whatever the phone uses for web pages. False when nothing does. */
fun openPage(context: Context, url: Uri): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: Exception) {
    false
}

/**
 * The feed: one reel to a page, swiped upwards. While new reels are being written, a bar
 * above it says how far along they are.
 */
@Composable
fun FeedScreen(
    feed: FeedState,
    pager: PagerState,
    shelf: Library.Shelf,
    kept: Store.Kept,
    onLesson: (Lesson) -> Unit,
    onYou: () -> Unit,
    onAbout: (Reel) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.settledPage) { feed.arrive(pager.settledPage) }
    // New packs may have come in while the feed had run out.
    LaunchedEffect(shelf) { feed.extend() }
    // Time spent away from the feed, in the app or out of it, isn't taken for attention.
    LaunchedEffect(Unit) { feed.resume() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { feed.resume() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { feed.pause() }

    // The whole page is the reel's, edge to edge.
    Column(Modifier.fillMaxSize()) {
        // New reels being written, however that was started, are seen from the feed they are for.
        val writing = Writer.state.collectAsStateWithLifecycle().value as? Writer.State.Working
        writing?.let { WriterProgress(it, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp), title = stringResource(R.string.writer_feed), color = Amber.fill) }

        Box(Modifier.weight(1f).fillMaxWidth()) {
        VerticalPager(pager, Modifier.fillMaxSize()) { index ->
            when (val page = feed.pages.getOrNull(index)) {
                is FeedState.Page.Show -> {
                    val reel = page.reel
                    val lesson = reel.lesson?.let(shelf.lessons::get)
                    ReelPage(
                        reel = reel,
                        active = pager.settledPage == index,
                        played = feed.played[reel.id] == true,
                        liked = reel.id in kept.liked,
                        lessonDone = lesson?.let { it.id in kept.lessons },
                        onPlayed = { feed.played[reel.id] = true },
                        onLike = { Store.like(reel, reel.id !in kept.liked) },
                        onLess = {
                            feed.leave(less = true)
                            scope.launch { pager.animateScrollToPage(index + 1) }
                        },
                        onLesson = {
                            feed.toLesson()
                            lesson?.let(onLesson)
                        },
                        onSource = { reel.source?.let { openPage(context, Uri.parse(it.url)) } },
                        onMore = {
                            feed.pause()
                            onAbout(reel)
                        },
                    )
                }

                FeedState.Page.Done -> DonePage(kept, onLesson)
                FeedState.Page.End -> EndPage(writing != null, onYou)
                null -> Unit
            }
        }
        // Where the day stands, in the reel's corner: the streak and how many of today's reels are watched.
        DayChip(kept, Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 14.dp), onYou)
        }
    }
}

@Composable
private fun DayChip(kept: Store.Kept, modifier: Modifier, onClick: () -> Unit) {
    val today = Store.today()
    val label = stringResource(R.string.feed_you)
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        Arrangement.spacedBy(5.dp),
        Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Spark, null, Modifier.size(14.dp), tint = Amber.fill)
        Text(String.format("%d", kept.days.streakOn(today)), color = Amber.fill, style = MaterialTheme.typography.labelLarge)
        Text(
            stringResource(R.string.feed_progress, minOf(kept.days.on(today).reels, kept.goal), kept.goal),
            Modifier.padding(start = 3.dp),
            color = Amber.fill,
            style = MaterialTheme.typography.labelLarge,
        )
        if (kept.days.metOn(today)) Icon(AppIcons.Check, null, Modifier.size(14.dp), tint = Amber.fill)
    }
}

/**
 * The gentle stop, after the day's reels. It says where the day stands: made, by a lesson
 * or, with none left to take, by the reels; or still waiting for its lesson. Swiping past
 * it carries on.
 */
@Composable
private fun DonePage(kept: Store.Kept, onLesson: (Lesson) -> Unit) {
    val today = Store.today()
    val days = kept.days.on(today)
    val left = kept.goal - days.reels
    val lesson = if (days.lesson) null else FeedState.suggested()
    Card {
        Icon(AppIcons.Spark, null, Modifier.size(52.dp), tint = Amber.fill)
        when {
            kept.days.metOn(today) -> {
                Title(stringResource(R.string.done_title))
                Body(stringResource(if (days.lesson) R.string.done_body else R.string.done_body_no_lesson, kept.goal))
                Text(
                    stringResource(R.string.you_streak) + ": " + streak(kept.days.streakOn(today)),
                    style = MaterialTheme.typography.titleMedium,
                    color = Amber.fill,
                )
            }

            lesson != null -> {
                Title(stringResource(R.string.done_lesson_title))
                Body(stringResource(R.string.done_lesson_body))
                SparkButton(onClick = { onLesson(lesson) }) { Text(stringResource(R.string.done_lesson_button)) }
            }

            else -> {
                Title(stringResource(R.string.done_reels_title))
                Body(pluralStringResource(R.plurals.done_reels_body, maxOf(left, 1), maxOf(left, 1)))
            }
        }
    }
}

@Composable
private fun EndPage(writing: Boolean, onYou: () -> Unit) {
    Card {
        // With the feed run out and more on its way, say so: the bar above shows how far along it is.
        Title(stringResource(if (writing) R.string.writer_end_title else R.string.end_title))
        val keyed = Writer.key.collectAsStateWithLifecycle().value != null
        Body(stringResource(if (writing) R.string.writer_end_body else if (keyed) R.string.end_body_key else R.string.end_body))
        OutlinedButton(onClick = onYou) { Text(stringResource(R.string.end_wishes)) }
    }
}

@Composable
fun streak(days: Int): String = pluralStringResource(R.plurals.days, days, days)

@Composable
private fun Card(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

@Composable
private fun Body(text: String) =
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
