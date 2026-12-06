package app.safeguard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.safeguard.R
import kotlinx.coroutines.delay
import java.util.Locale

/** How long the page makes one sit before it can be answered, in seconds. */
internal const val PAUSE = 30

/**
 * The page that stands between an entry and its coming off a blocked list, slow on
 * purpose: the moment someone wants a block gone is the moment it was put there for. It
 * says how long the entry stays blocked ([wait]), has a sentence typed out by hand, and
 * holds its answer back for [PAUSE] seconds, counted afresh each time it is opened.
 * Keeping the entry is the big button; going on is the small one.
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

    PageFrame(stringResource(R.string.removal_page), onKeep) {
        Panel(tone = Tone.WARN) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToneBadge(Glyph.ALERT, Tone.WARN)
                    Text(stringResource(R.string.removal_title, item), style = MaterialTheme.typography.titleLarge)
                }
                Text(stringResource(R.string.removal_body, wait), style = MaterialTheme.typography.bodyMedium)
            }
        }

        Label(stringResource(R.string.removal_type))
        Panel {
            // Not selectable, so it is typed and not pasted.
            Text(phrase, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Field(value = typed, onValueChange = { typed = it }, modifier = Modifier.fillMaxWidth(), glyph = Glyph.WORDS, singleLine = false)

        Button(onClick = onKeep, modifier = Modifier.fillMaxWidth()) {
            Sign(Glyph.SHIELD, size = 18.dp)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.removal_keep))
        }
        OutlinedButton(onClick = onConfirm, enabled = left == 0 && sameWords(typed, phrase), modifier = Modifier.fillMaxWidth()) {
            Text(if (left > 0) stringResource(R.string.removal_pause, left) else stringResource(R.string.removal_confirm))
        }
    }
}

/**
 * Whether [typed] says what [wanted] says. Capitals, punctuation and spacing don't count,
 * nor do the marks Arabic is often typed without: the vowel signs, and the hamza on an alif.
 */
internal fun sameWords(typed: String, wanted: String): Boolean = plain(typed) == plain(wanted)

private val marks = Regex("[\\u064B-\\u0652\\u0640]")
private val alifs = Regex("[أإآ]")
private val gaps = Regex("[^\\p{L}\\p{N}]+")

private fun plain(text: String): String =
    text.lowercase(Locale.ROOT).replace(marks, "").replace(alifs, "ا").replace(gaps, " ").trim()
