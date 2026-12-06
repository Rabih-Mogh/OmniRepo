package app.recitation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.recitation.R
import kotlin.math.roundToInt

/**
 * Going to a verse of the surah that is open, by its number: opened from where the bar says
 * which verse the page is at. The number is stepped one at a time or dragged along a line as
 * long as the surah; under it are the places kept in this surah, each a tap away: the pins
 * ([pins], a verse counted from 0 to the names on it) and the verses saved for later
 * ([later]). [current] and what [onGo] is given are counted from 0.
 */
@Composable
fun VerseNavigatorDialog(
    surah: String, verses: Int, current: Int, pins: Map<Int, List<String>>, later: Set<Int>, onGo: (Int) -> Unit, onDismiss: () -> Unit,
    onSay: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var verse by remember { mutableIntStateOf(current.coerceIn(0, verses - 1)) }
    SheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.verse_go_title))
                Text(stringResource(R.string.verse_go_in, surah, verses), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        },
        text = {
            Column(Modifier.testTag("verse-navigator"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { verse = (verse - 1).coerceAtLeast(0) }, enabled = verse > 0) { Icon(AppIcons.Remove, stringResource(R.string.verse_before)) }
                    Text(
                        stringResource(R.string.number, verse + 1), Modifier.weight(1f).testTag("verse-number"),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center,
                    )
                    IconButton(onClick = { verse = (verse + 1).coerceAtMost(verses - 1) }, enabled = verse < verses - 1) { Icon(AppIcons.Add, stringResource(R.string.verse_after)) }
                }
                if (verses > 1) {
                    Slider(value = verse.toFloat(), onValueChange = { verse = it.roundToInt().coerceIn(0, verses - 1) }, valueRange = 0f..(verses - 1).toFloat())
                }
                // The places kept in this surah: a tap sets the number to one of them.
                for ((at, names) in pins.toSortedMap()) {
                    Kept(AppIcons.Pin, colors.primary, names.joinToString(), at) { verse = at }
                }
                for (at in later.sorted().take(6)) {
                    Kept(AppIcons.Flag, gilding(), stringResource(R.string.collection_later), at) { verse = at }
                }
                // Or the verse is said, and the page goes to it: for one whose number isn't known.
                if (onSay != null) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onSay).padding(vertical = 10.dp).testTag("verse-say"), verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Mic, null, Modifier.size(20.dp), tint = colors.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.verse_say), style = MaterialTheme.typography.bodyLarge, color = colors.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onGo(verse) }) { Text(stringResource(R.string.verse_go, verse + 1)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Kept(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, name: String, verse: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    HorizontalDivider(color = colors.outlineVariant)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint)
        Spacer(Modifier.width(10.dp))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        Text(stringResource(R.string.number, verse + 1), style = MaterialTheme.typography.labelLarge, color = colors.primary)
    }
}
