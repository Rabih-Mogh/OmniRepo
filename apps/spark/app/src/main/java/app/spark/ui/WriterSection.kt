package app.spark.ui

import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Pace
import app.spark.data.Writer
import kotlinx.coroutines.delay

/** Where a free key is made. */
private const val KEYS = "https://aistudio.google.com/api-keys"

/**
 * Reels written on the phone: how to get a key and where to paste it, and once there is
 * one, what the writer is doing and a way to set it going by hand.
 */
@Composable
fun WriterSection() {
    val context = LocalContext.current
    val key by Writer.key.collectAsStateWithLifecycle()
    val state by Writer.state.collectAsStateWithLifecycle()
    var noBrowser by remember { mutableStateOf(false) }
    val note = MaterialTheme.typography.bodyMedium
    val faint = MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.writer_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.writer_about), style = note, color = faint)

        val saved = key
        if (saved == null) {
            var text by rememberSaveable { mutableStateOf("") }
            // Three things to do, in order.
            Step(1, stringResource(R.string.writer_step_1))
            OutlinedButton(onClick = { noBrowser = !openPage(context, Uri.parse(KEYS)) }, Modifier.padding(start = 34.dp)) { Text(stringResource(R.string.writer_open)) }
            Step(2, stringResource(R.string.writer_step_2))
            Step(3, stringResource(R.string.writer_step_3))
            if (noBrowser) Text(stringResource(R.string.wishes_send_failed), style = note, color = faint)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A key is letters and digits from the left, whatever the phone's language, and nothing for a keyboard to learn.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        text,
                        { text = it },
                        Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.writer_key_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
                    )
                }
                SparkButton(onClick = { Writer.key(context, text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.writer_key_save)) }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.writer_key_saved, saved.takeLast(4)), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { Writer.key(context, "") }) { Text(stringResource(R.string.writer_key_remove)) }
            }
            val written = remember(state) { Writer.written(context) }
            SparkButton(onClick = { Writer.start(context, quiet = false) }, enabled = state !is Writer.State.Working && !written) {
                Text(stringResource(R.string.writer_now))
            }
            // While it works, a bar says how far along it is; while Google is asked about a key, that something is happening.
            (state as? Writer.State.Working)?.let { WriterProgress(it) }
            if (state == Writer.State.Checking) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Amber.ink)
            val says = when (val now = state) {
                Writer.State.Idle -> stringResource(if (written) R.string.writer_written else R.string.writer_waiting)
                Writer.State.Checking -> stringResource(R.string.writer_checking)
                Writer.State.Works -> stringResource(R.string.writer_works)
                is Writer.State.Working -> stringResource(R.string.writer_working)
                is Writer.State.Done -> stringResource(R.string.writer_done, now.reels, now.lessons)
                is Writer.State.Failed -> stringResource(
                    when (now.why) {
                        Writer.Why.OFFLINE -> R.string.writer_failed_offline
                        Writer.Why.KEY -> R.string.writer_failed_key
                        Writer.Why.QUOTA -> R.string.writer_failed_quota
                        Writer.Why.EMPTY -> R.string.writer_failed_empty
                        Writer.Why.OTHER -> R.string.writer_failed_other
                    },
                )
            }
            Text(says, style = note, color = faint)
            // Google's own words for what went wrong, in case they say more.
            (state as? Writer.State.Failed)?.said?.let {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = faint)
                }
            }
        }
    }
}

/** One of the things to do to get a key, with its number. */
@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(22.dp).border(1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape), Alignment.Center) {
            Text(String.format("%d", number), style = MaterialTheme.typography.labelMedium)
        }
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

/** How far along the writing of a pack is: a bar, what is being done, and how long it has taken. It keeps itself up to date. */
@Composable
fun WriterProgress(working: Writer.State.Working, modifier: Modifier = Modifier, title: String? = null, color: Color = Amber.ink) {
    val now by produceState(Writer.clock(), working) {
        while (true) {
            value = Writer.clock()
            delay(250)
        }
    }
    WriterBar(working.stage, now - working.since, now - working.began, modifier, title, color)
}

/**
 * The bar for a [stage] that has been going for [waited] milliseconds, [whole] since the
 * pack was begun. With a [title] it is the short form for the feed: the title in place of
 * the stage's name.
 */
@Composable
fun WriterBar(stage: Pace.Stage, waited: Long, whole: Long, modifier: Modifier = Modifier, title: String? = null, color: Color = Amber.ink) {
    val share by animateFloatAsState(Pace.share(stage, waited).toFloat(), tween(400), label = "writer")
    val doing = title ?: stringResource(
        when (stage) {
            Pace.Stage.NEWS -> R.string.writer_stage_news
            Pace.Stage.PATHS -> R.string.writer_stage_paths
            Pace.Stage.REELS -> R.string.writer_stage_reels
            Pace.Stage.REELS_CHECK -> R.string.writer_stage_reels_check
            Pace.Stage.REELS_AGAIN -> R.string.writer_stage_reels_again
            Pace.Stage.LESSONS -> R.string.writer_stage_lessons
            Pace.Stage.LESSONS_CHECK -> R.string.writer_stage_lessons_check
            Pace.Stage.LESSONS_AGAIN -> R.string.writer_stage_lessons_again
            Pace.Stage.PICTURES -> R.string.writer_stage_pictures
        },
    )
    val percent = (Pace.share(stage, waited) * 100).toInt()
    val far = stringResource(R.string.writer_progress, percent, DateUtils.formatElapsedTime(whole / 1000))
    Column(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(progress = { share }, Modifier.fillMaxWidth(), color = color, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(doing, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(far, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
