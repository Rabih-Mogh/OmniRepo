package app.safeguard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.safeguard.R
import kotlinx.coroutines.delay
import java.util.Locale

/** How long the page makes one sit before it can be answered, in seconds. */
internal const val PAUSE = 30

/**
 * The page that stands between an entry and its coming off a blocked list, slow on
 * purpose: the moment someone wants a block gone is the moment it was put there for. It
 * is amber, the colour of waiting, because waiting is what it starts. It says how long
 * the entry stays blocked ([wait]), has a sentence typed out by hand over the sentence
 * itself, and holds its answer back for [PAUSE] seconds, counted afresh each time it is
 * opened and drawn as a ring that empties on the button it holds back. Keeping the entry
 * is the big button; going on is the small one.
 */
@Composable
internal fun RemovalPage(item: String, wait: String, onConfirm: () -> Unit, onKeep: () -> Unit) {
    val phrase = stringResource(R.string.removal_phrase)
    var typed by remember { mutableStateOf("") }
    var left by remember { mutableIntStateOf(PAUSE) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1_000)
            left--
        }
    }
    BackHandler(onBack = onKeep)
    val colors = MaterialTheme.colorScheme
    val done = matched(typed, phrase)

    PageFrame(stringResource(R.string.removal_page), onKeep) {
        Panel(tone = Tone.WAIT) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Sign(Glyph.HOURGLASS, size = 26.dp)
                    Text(stringResource(R.string.removal_title, item), style = MaterialTheme.typography.titleLarge)
                }
                Text(stringResource(R.string.removal_body, wait), style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text(
            stringResource(if (done < 0) R.string.removal_wrong else R.string.removal_type),
            Modifier.padding(start = 4.dp, top = 6.dp),
            style = MaterialTheme.typography.titleSmall, color = if (done < 0) colors.error else colors.onSurfaceVariant,
        )
        TypeOver(phrase, typed, done) { typed = it }

        Button(onClick = onKeep, modifier = Modifier.fillMaxWidth()) {
            Sign(Glyph.SHIELD, size = 18.dp)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.removal_keep))
        }
        OutlinedButton(
            onClick = onConfirm, enabled = left == 0 && sameWords(typed, phrase), modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
        ) {
            if (left > 0) {
                Ring(left.toFloat() / PAUSE)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.removal_pause, left))
            } else {
                Text(stringResource(R.string.removal_confirm))
            }
        }
    }
}

/**
 * The page that stands before an entry is blocked for good. It says what that means in
 * full, because there is no going back on it: [warm] in which it can still be withdrawn,
 * then no way to take the entry off, and a Safeguard that stays locked. The entry is
 * typed out to go on.
 */
@Composable
internal fun ForeverPage(item: String, warm: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    BackHandler(onBack = onCancel)
    val colors = MaterialTheme.colorScheme
    val done = matched(typed, item)

    PageFrame(stringResource(R.string.forever_page), onCancel) {
        Panel(tone = Tone.GOOD) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Sign(Glyph.LOCK, size = 26.dp)
                Text(stringResource(R.string.forever_title, item), style = MaterialTheme.typography.titleLarge)
            }
        }
        Panel {
            Column {
                val said = listOf(
                    Glyph.HOURGLASS to stringResource(R.string.forever_warm, warm),
                    Glyph.CLOSED to stringResource(R.string.forever_after),
                    Glyph.LOCK to stringResource(R.string.forever_lock),
                    Glyph.ALERT to stringResource(R.string.forever_limits),
                )
                said.forEachIndexed { index, (glyph, text) ->
                    if (index > 0) Hairline()
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Sign(glyph, size = 20.dp, tint = colors.onSurfaceVariant)
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Text(
            stringResource(R.string.forever_type),
            Modifier.padding(start = 4.dp, top = 6.dp),
            style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant,
        )
        TypeOver(item, typed, done) { typed = it }

        Button(onClick = onConfirm, enabled = sameWords(typed, item), modifier = Modifier.fillMaxWidth()) {
            Sign(Glyph.LOCK, size = 18.dp)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.forever_confirm, warm))
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
    }
}

/**
 * The sentence, to be typed over. It stands grey in its box and darkens letter by letter
 * as what is typed matches it ([done] letters so far), so there is one box and nothing to
 * copy from another. What is typed is itself unseen while it matches, the sentence
 * standing in for it; once it strays ([done] below zero) it is shown as typed, in red.
 * The sentence can't be selected, so it is typed and not pasted.
 */
@Composable
private fun TypeOver(phrase: String, typed: String, done: Int, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = MaterialTheme.shapes.medium
    BasicTextField(
        value = typed,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = style.copy(color = if (done < 0) colors.error else Color.Transparent),
        cursorBrush = SolidColor(colors.primary),
        interactionSource = source,
        decorationBox = { field ->
            Box(
                Modifier.background(panelColor(), shape)
                    .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outlineVariant, shape)
                    .padding(16.dp),
            ) {
                if (done >= 0) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.onSurface)) { append(phrase.take(done)) }
                            withStyle(SpanStyle(color = colors.outline.copy(alpha = 0.6f))) { append(phrase.drop(done)) }
                        },
                        style = style,
                    )
                }
                field()
            }
        },
    )
}

/** What is left of the hold, as a ring: [part] of it, from 1 down to 0. */
@Composable
private fun Ring(part: Float) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(18.dp)) {
        val w = 2.5.dp.toPx()
        val box = Size(size.width - w, size.height - w)
        drawArc(color.copy(alpha = 0.3f), 0f, 360f, false, Offset(w / 2, w / 2), box, style = Stroke(w))
        drawArc(color, -90f, 360f * part, false, Offset(w / 2, w / 2), box, style = Stroke(w, cap = StrokeCap.Round))
    }
}

/**
 * Whether [typed] says what [wanted] says. Capitals, punctuation and spacing don't count,
 * nor do the marks Arabic is often typed without: the vowel signs, and the hamza on an alif.
 */
internal fun sameWords(typed: String, wanted: String): Boolean = plain(typed) == plain(wanted)

/**
 * How many letters of [wanted], from its start, [typed] has got through so far, judged
 * as [sameWords] judges; below zero when what is typed isn't the start of it.
 */
internal fun matched(typed: String, wanted: String): Int {
    val so = plain(typed)
    if (so.isEmpty()) return 0
    if (!plain(wanted).startsWith(so)) return -1
    for (k in 1..wanted.length) if (plain(wanted.take(k)).length >= so.length) return k
    return wanted.length
}

private val marks = Regex("[\\u064B-\\u0652\\u0640]")
private val alifs = Regex("[أإآ]")
private val gaps = Regex("[^\\p{L}\\p{N}]+")

private fun plain(text: String): String =
    text.lowercase(Locale.ROOT).replace(marks, "").replace(alifs, "ا").replace(gaps, " ").trim()
