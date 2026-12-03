package app.recitation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.recitation.R
import app.recitation.core.Beside
import app.recitation.core.WordRecited
import app.recitation.data.Verse
import app.recitation.data.Voice
import app.recitation.speech.soundOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

/**
 * The reader's recital of a verse set beside a reciter's ([voice], a recording on the
 * phone that has the verse): what the reader recited ([take], with where each word was
 * [heard] in it) and the reciter's verse read from the recording, for a verse of [words]
 * words. Null where the two can't be laid word against word (the recording counts the
 * verse's words otherwise than the page), or neither has a voice to speak of. [read]
 * reads a stretch of the recording as samples.
 */
internal fun beside(
    take: FloatArray, heard: List<WordRecited>, voice: Voice, words: Int,
    read: (fromMs: Int, untilMs: Int) -> FloatArray = { from, until -> soundOf(voice.sound, from, until) },
): Beside.Both? {
    if (words == 0 || voice.wordsMs.size != words) return null
    val longest = Beside.LONGEST_SECONDS * 1000
    val theirs = read(voice.fromMs, minOf(voice.untilMs, voice.fromMs + longest))
    val theirWords = List(words) { i ->
        val from = (voice.wordsMs[i] - voice.fromMs) / 1000f
        val until = ((voice.wordsMs.getOrNull(i + 1) ?: voice.untilMs) - voice.fromMs) / 1000f
        if (from >= 0f && until > from) Beside.Span(from, until) else null
    }
    val mine = byWord(heard, words)
    val myWords = List(words) { i -> mine[i]?.takeIf { it.heardFrom >= 0f && it.heardUntil > it.heardFrom }?.let { Beside.Span(it.heardFrom, it.heardUntil) } }
    val most = Beside.LONGEST_SECONDS * app.recitation.core.Pitch.SAMPLE_RATE
    return Beside.both(if (take.size > most) take.copyOf(most) else take, myWords, theirs, theirWords)
}

/**
 * Under a verse that was recited, where a recording has it: the reciter and then the
 * reader heard one after the other, and the two set side by side (see [BesideCard]). It
 * reads the reciter's verse and works the two out off the screen's own thread, and shows
 * nothing until the verse has been heard.
 */
@Composable
fun BesideReciter(reciter: Reciter, clip: Clip, voice: Voice?, verse: Verse?) {
    val heard = (reciter.state as? Reciting.Heard)?.words
    val words = verse?.words?.size ?: 0
    var both by remember { mutableStateOf<Beside.Both?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var then by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(heard, voice, words) {
        both = null
        val take = reciter.lastTake
        if (heard != null && voice != null && take != null && words > 0) {
            working = true
            both = withContext(Dispatchers.Default) { runCatching { beside(take, heard, voice, words) }.getOrNull() }
            working = false
        }
    }
    if (heard == null || voice == null) return
    BesideCard(
        both, working,
        onBoth = {
            // The reciter's verse, then the reader's own, as the microphone took it.
            then?.cancel()
            reciter.hush()
            clip.play(voice.sound, voice.fromMs, voice.untilMs)
            then = scope.launch {
                delay((voice.untilMs - voice.fromMs).toLong() + BETWEEN_MS)
                reciter.playAll(heard)
            }
        }.takeIf { reciter.lastTake != null },
    )
}

/** The breath between the reciter's verse and the reader's, in ms; the reciter's player also takes a moment to begin. */
private const val BETWEEN_MS = 600L

/** A pace within this much of the reciter's, either way, is about theirs. */
private const val ABOUT = 0.2f

private fun oneDecimal(value: Float): String = String.format(Locale.getDefault(), "%.1f", value)

/**
 * The reader beside the reciter: a button that plays the reciter's verse and then the
 * reader's ([onBoth]; null where the reader's sound is no longer at hand); how long each
 * took, and which was faster; how far each voice moved; and each voice's line over the
 * verse's words, about its own middle note. [both] is null until the two have been
 * worked out ([working] meanwhile), or where they can't be.
 */
@Composable
fun BesideCard(both: Beside.Both?, working: Boolean, onBoth: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(modifier.testTag("beside"), colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(AppIcons.Ear, null, Modifier.size(22.dp), tint = colors.primary)
                Text(stringResource(R.string.beside_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            }
            if (onBoth != null) ThemeButton(stringResource(R.string.beside_both), onBoth, Modifier.fillMaxWidth().testTag("beside-both"), icon = AppIcons.Sound)
            if (working) Text(stringResource(R.string.beside_working), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if (both != null) {
                if (both.pace > 0f) {
                    Column(Modifier.testTag("beside-pace"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.beside_pace, oneDecimal(both.reader.seconds), oneDecimal(both.reciter.seconds)), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(if (both.pace < 1f - ABOUT) R.string.beside_faster else if (both.pace > 1f + ABOUT) R.string.beside_slower else R.string.beside_same),
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                        )
                    }
                }
                if (both.reader.sung && both.reciter.sung) {
                    Text(
                        stringResource(R.string.beside_range, oneDecimal(both.reader.span), oneDecimal(both.reciter.span)), Modifier.testTag("beside-range"),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    )
                }
                if (both.reader.sung || both.reciter.sung) {
                    val says = stringResource(R.string.beside_lines)
                    MelodyLines(both.reader.line, both.reciter.line, Modifier.fillMaxWidth().height(132.dp).testTag("beside-lines").semantics { contentDescription = says })
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Legend(colors.primary, YOURS, stringResource(R.string.beside_you))
                        Legend(LocalHighlight.current.copy(alpha = THEIRS_ALPHA), THEIRS, stringResource(R.string.beside_reciter))
                    }
                    Text(stringResource(R.string.beside_how), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, thick: Dp, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(22.dp).height(thick).clip(RoundedCornerShape(50)).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Two voices over a verse, each as a line ([Beside.Voice.line]): the reader's thin and in
 * the app's colour, over the reciter's, broad and pale in the highlight colour, so the
 * one is told from the other by more than its colour. Read from the right, as the verse
 * is; a faint upright stands where one word ends and the next begins, and a faint line
 * across marks each voice's own middle note. A line breaks where there was no voice.
 */
@Composable
fun MelodyLines(reader: FloatArray, reciter: FloatArray, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val mine = colors.primary
    val theirs = LocalHighlight.current.copy(alpha = THEIRS_ALPHA)
    val faint = colors.outlineVariant
    Canvas(modifier) {
        val points = maxOf(reader.size, reciter.size)
        if (points == 0) return@Canvas
        // High enough for the furthest either voice went, and never less than four semitones either way.
        val reach = maxOf(4f, (reader.asSequence() + reciter.asSequence()).filter { !it.isNaN() }.maxOfOrNull { abs(it) } ?: 0f)
        val middle = size.height / 2
        val room = size.height / 2 - 6.dp.toPx()
        drawLine(faint, Offset(0f, middle), Offset(size.width, middle), 1.dp.toPx())
        for (word in 1 until points / Beside.PER_WORD) {
            val x = size.width - word * Beside.PER_WORD * size.width / points
            drawLine(faint, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        fun line(notes: FloatArray, color: Color, thick: Dp) {
            val path = Path()
            var drawing = false
            for ((i, note) in notes.withIndex()) {
                if (note.isNaN()) { drawing = false; continue }
                val x = size.width - (i + 0.5f) * size.width / points
                val y = middle - note / reach * room
                if (drawing) path.lineTo(x, y) else path.moveTo(x, y)
                drawing = true
            }
            drawPath(path, color, style = Stroke(thick.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            dots(notes, points, middle, reach, room, color, thick)
        }
        line(reciter, theirs, THEIRS)
        line(reader, mine, YOURS)
    }
}

/** A point that stands alone, with no voice either side of it, is a dot: a path of one point draws nothing. */
private fun DrawScope.dots(notes: FloatArray, points: Int, middle: Float, reach: Float, room: Float, color: Color, thick: Dp) {
    for ((i, note) in notes.withIndex()) {
        if (note.isNaN()) continue
        val alone = (i == 0 || notes[i - 1].isNaN()) && (i == notes.lastIndex || notes[i + 1].isNaN())
        if (alone) drawCircle(color, thick.toPx() / 2, Offset(size.width - (i + 0.5f) * size.width / points, middle - note / reach * room))
    }
}

private val YOURS = 3.dp
private val THEIRS = 8.dp
private const val THEIRS_ALPHA = 0.55f
