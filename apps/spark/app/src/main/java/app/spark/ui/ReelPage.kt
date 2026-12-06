package app.spark.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Kind
import app.spark.core.Reel
import app.spark.data.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// What is written on the board.
private val Lit = Chalk

/**
 * One reel, filling the page. Its hook, its beats and its takeaway come up one after
 * another while it is [active]; a tap brings the next one at once. A puzzle keeps its
 * answer back until it is asked for.
 *
 * [lessonDone] is null when no lesson hangs off the reel. A reel with a backdrop lies over
 * its picture, darkened so the words stay easy to read, and the picture drifts closer as
 * the reel plays.
 */
@Composable
fun ReelPage(
    reel: Reel,
    active: Boolean,
    played: Boolean,
    liked: Boolean,
    lessonDone: Boolean?,
    onPlayed: () -> Unit,
    onLike: () -> Unit,
    onLess: () -> Unit,
    onLesson: () -> Unit,
    onSource: () -> Unit,
    onMore: () -> Unit = {},
) {
    val look = look(reel.topic)
    val scope = rememberCoroutineScope()
    val feel = rememberFeel()
    val puzzle = reel.kind == Kind.PUZZLE
    val total = FeedState.runtime(reel)

    // When each part starts, as a share of the whole: the hook, each beat, then the takeaway.
    val starts = remember(reel) {
        val at = ArrayList<Float>()
        var ms = 0
        at += 0f
        ms += FeedState.HOOK_MS
        repeat(reel.beats.size) {
            at += ms / total.toFloat()
            ms += FeedState.BEAT_MS
        }
        if (!puzzle) at += ms / total.toFloat()
        at
    }
    val progress = remember(reel) { Animatable(if (played) 1f else 0f) }
    var revealed by remember(reel) { mutableStateOf(false) }
    val scroll = rememberScrollState()

    suspend fun run() {
        progress.animateTo(1f, tween(((1f - progress.value) * total).toInt(), easing = LinearEasing))
        onPlayed()
    }
    LaunchedEffect(reel, active) { if (active && progress.value < 1f) run() }

    val p = progress.value
    fun shown(part: Int): Float = ((p - starts[part]) * total / 350f).coerceIn(0f, 1f)

    // Each line that comes up is heard as it lands: a soft note, a step up the tune from the one before.
    val part = starts.indexOfLast { it <= p }
    var heard by remember(reel) { mutableIntStateOf(part) }
    LaunchedEffect(part) {
        if (part > heard) {
            heard = part
            if (active) feel.hear(Chime.NOTE, Chime.tune(part + 1))
        }
    }

    val behind = reel.backdrop?.let { backdrop(it) }
    val arrived = remember(reel) { Animatable(0f) }
    LaunchedEffect(behind) { if (behind != null) arrived.animateTo(1f, tween(600)) }

    // The reels are in English whatever the phone's language, so they always read from the left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // The board, with the subject's colour washed over its top.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(Ink, look.deep, 0.6f), Ink)))) {
        if (behind != null) {
            Image(
                behind,
                null,
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = arrived.value
                    // A slow drift towards the picture, for as long as the reel takes.
                    scaleX = 1.04f + 0.08f * progress.value
                    scaleY = scaleX
                },
                contentScale = ContentScale.Crop,
            )
            // The subject's colour over the top of the picture and night over its foot, where most of the words are.
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = arrived.value }.background(Brush.verticalGradient(listOf(lerp(Ink, look.deep, 0.5f).copy(alpha = 0.7f), Ink.copy(alpha = 0.9f)))))
        }
        Column(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null) {
                    // A tap is "go on": the next part comes without waiting for its turn.
                    val next = starts.firstOrNull { it > p + 0.001f } ?: 1f
                    scope.launch {
                        progress.snapTo(next)
                        if (active) run()
                    }
                }
                .padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                starts.forEachIndexed { i, start ->
                    val end = starts.getOrElse(i + 1) { 1f }
                    val filled = ((p - start) / (end - start)).coerceIn(0f, 1f)
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(Lit.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxWidth(filled).height(3.dp).background(Lit))
                    }
                }
            }
            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Text(
                    topicName(reel.topic),
                    Modifier.border(1.dp, look.glow.copy(alpha = 0.8f), RoundedCornerShape(50)).padding(horizontal = 11.dp, vertical = 4.dp),
                    color = look.glow,
                    style = MaterialTheme.typography.labelLarge,
                )
                val kind = when (reel.kind) {
                    Kind.NEWS -> stringResource(R.string.kind_news)
                    Kind.PUZZLE -> stringResource(R.string.kind_puzzle)
                    Kind.IDEA -> null
                }
                kind?.let { Text(it, color = Lit.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge) }
            }

            // What the reel says, at its usual size or set smaller.
            val body: @Composable (Boolean) -> Unit = { compact ->
                Column(
                    Modifier.fillMaxWidth().padding(vertical = if (compact) 6.dp else 12.dp),
                    Arrangement.spacedBy(if (compact) 9.dp else 14.dp),
                ) {
                    reel.visual?.let {
                        VisualView(it, (p * total / 1600f).coerceIn(0f, 1f), Lit, look.glow, Modifier.padding(bottom = if (compact) 0.dp else 6.dp), compact)
                    }
                    Text(reel.hook, color = Lit, style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    reel.beats.forEachIndexed { i, beat ->
                        val a = shown(i + 1)
                        Text(
                            beat,
                            // A line arrives by coming into view where it stands. The drawing above is what moves.
                            Modifier.graphicsLayer { alpha = a },
                            color = Lit.copy(alpha = 0.92f),
                            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        )
                    }
                    val a = if (puzzle) (if (revealed) 1f else 0f) else shown(starts.lastIndex)
                    Box {
                        Text(
                            reel.takeaway,
                            Modifier
                                .graphicsLayer { alpha = a }
                                .fillMaxWidth()
                                // The sentence to keep, marked off by a rule down its side in the subject's colour.
                                .drawBehind { drawRect(look.glow, size = Size(2.5.dp.toPx(), size.height)) }
                                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                            color = look.glow,
                            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        // The answer's box is already in place underneath, so nothing moves when it is shown.
                        if (puzzle && !revealed && p >= 1f) {
                            OutlinedButton(
                                onClick = {
                                    revealed = true
                                    feel(Chime.REVEAL)
                                },
                                Modifier.align(Alignment.Center),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = look.glow),
                            ) { Text(stringResource(R.string.reel_reveal)) }
                        }
                    }
                    reel.source?.let {
                        Text(
                            stringResource(R.string.reel_source, it.title),
                            Modifier.clickable(onClick = onSource).padding(vertical = 4.dp),
                            color = Lit.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelLarge,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
            }
            }
            // A reel with a lot to say is set smaller, so it still fits the page. Only one that
            // doesn't fit even then can be scrolled: a page that scrolls is a page harder to swipe.
            SubcomposeLayout(Modifier.weight(1f).fillMaxWidth()) { constraints ->
                val free = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                var placed = subcompose(false) { body(false) }.first().measure(free)
                if (placed.height > constraints.maxHeight) {
                    placed = subcompose(true) {
                        Box(Modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0)) { body(true) }
                    }.first().measure(constraints.copy(minHeight = 0))
                }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placed.place(0, (constraints.maxHeight - placed.height) / 2)
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (!liked) feel(Chime.TAP)
                    onLike()
                }) {
                    Icon(
                        if (liked) AppIcons.Heart else AppIcons.HeartOutline,
                        stringResource(if (liked) R.string.reel_liked else R.string.reel_like),
                        tint = if (liked) look.glow else Lit,
                    )
                }
                IconButton(onClick = {
                    feel(Chime.POP)
                    onLess()
                }) { Icon(AppIcons.Less, stringResource(R.string.reel_less), tint = Lit.copy(alpha = 0.8f)) }
                IconButton(onClick = onMore) { Icon(AppIcons.More, stringResource(R.string.reel_more), tint = Lit.copy(alpha = 0.8f)) }
                Spacer(Modifier.weight(1f))
                if (lessonDone != null) {
                    Button(onClick = {
                        feel(Chime.TAP)
                        onLesson()
                    }, colors = ButtonDefaults.buttonColors(containerColor = Amber.fill, contentColor = Amber.on)) {
                        if (lessonDone) {
                            Icon(AppIcons.Check, null, Modifier.padding(end = 6.dp).width(18.dp))
                        }
                        Text(stringResource(if (lessonDone) R.string.reel_lesson_done else R.string.reel_lesson))
                    }
                }
            }
        }
        }
    }
}

/**
 * The picture that lies behind a reel: the one at the head of [article] on Wikipedia,
 * fetched if it isn't on the phone yet. Null until it is here, and for good if there is none.
 */
@Composable
private fun backdrop(article: String): ImageBitmap? {
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null, article) {
        value = withContext(Dispatchers.IO) {
            Images.find(context.applicationContext, article, Images.BACKDROP)?.let { android.graphics.BitmapFactory.decodeFile(it.file.path) }?.asImageBitmap()
        }
    }
    return picture
}
