package app.recitation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R
import app.recitation.data.Verse
import kotlin.math.roundToInt

/** How many times a surah or a stretch of it can be said through: once, some times over, or (0) until it is stopped by hand. */
val PLAY_TIMES = listOf(1, 2, 3, 5, 10, 0)

/** How many of a verse's first words name it where its end of a stretch is chosen. */
private const val OPENING_WORDS = 5

/**
 * What to play, as the reader has it: all of a surah or verses [range] of it (null for all,
 * counted from 0), said [times] times (0: until stopped), and whether the recitation stops
 * at the surah's end ([stopAtEnd]) or goes on to the playlist's next recording.
 */
data class ToPlay(val range: IntRange?, val times: Int, val stopAtEnd: Boolean)

/**
 * What pressing play will do, in a sentence, as the sheet's button says it: "Play Al-Fatihah
 * 3 times, then stop", "Play verses 3 – 5, 3 times". [name] is the surah's name; the adhkar
 * ([passages]) are not verses.
 */
@Composable
fun playSays(name: String, what: ToPlay, passages: Boolean = false): String {
    val times = if (what.times > 1) pluralStringResource(R.plurals.play_times, what.times, what.times) else ""
    val range = what.range ?: return when {
        what.times == 0 -> stringResource(R.string.play_whole_forever, name)
        what.times == 1 -> stringResource(if (what.stopAtEnd) R.string.play_whole_stop else R.string.play_whole, name)
        else -> stringResource(if (what.stopAtEnd) R.string.play_whole_times_stop else R.string.play_whole_times, name, times)
    }
    val part = if (range.first == range.last) stringResource(if (passages) R.string.play_dhikr else R.string.play_verse, range.first + 1)
    else stringResource(if (passages) R.string.play_adhkar else R.string.play_verses, range.first + 1, range.last + 1)
    return when (what.times) {
        0 -> stringResource(R.string.play_part_forever, part)
        1 -> part
        else -> stringResource(R.string.play_part_times, part, times)
    }
}

/**
 * Whether the player's bar has anything to say of what is played. It has not where a whole
 * surah is said once and the playlist's next recording follows it ([followed]), which is
 * what a player does when nothing is asked of it: until 1.142 the bar said "Once" then too,
 * of a recitation that went on into the next surah. Said once and then stopping, because
 * it was asked to or because no recording follows, is worth the word.
 */
fun ToPlay.worthSaying(followed: Boolean): Boolean = range != null || times != 1 || stopAtEnd || !followed

/**
 * The same in a few words, for the player's bar: which verses, when not all of them, and how
 * far the saying of them over has got ([said] times through so far). [spoken] is for a screen
 * reader, which is told "verses" where the bar has only their numbers.
 */
@Composable
fun playChip(what: ToPlay, said: Int, spoken: Boolean = false, passages: Boolean = false): String {
    val range = what.range
    val part = when {
        range == null -> null
        // (A dhikr is no verse: it goes by its number alone.)
        range.first == range.last -> stringResource(if (passages) R.string.number else R.string.verse, range.first + 1)
        passages -> stringResource(R.string.range_short, range.first + 1, range.last + 1)
        else -> stringResource(if (spoken) R.string.range_label else R.string.range_short, range.first + 1, range.last + 1)
    }
    val times = when (what.times) {
        0 -> stringResource(R.string.play_on_repeat)
        1 -> if (part == null) stringResource(R.string.range_once) else null
        else -> stringResource(R.string.play_count, (said + 1).coerceIn(1, what.times), what.times)
    }
    return listOfNotNull(part, times).joinToString(" · ")
}

/** What to play, as a sheet over the page: opened by holding the play button, from the player's bar, or from the reading's sheet. */
@Composable
fun PlaySheet(
    name: String,
    verses: List<Verse>,
    at: Int,
    playing: ToPlay,
    passages: Boolean,
    onStopAtEnd: (Boolean) -> Unit,
    onPlay: (IntRange?, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    SheetDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.play_what)) },
        text = { PlayChoices(name, verses, at, playing, passages, onStopAtEnd, onPlay, Modifier.verticalScroll(rememberScrollState())) },
        tag = "play-sheet",
    )
}

/**
 * The inside of [PlaySheet]. All of the surah or some of its verses; for some, the two most
 * likely stretches at one tap, from the verse the recitation is at ([at], from 0), and each
 * end of the stretch by its number and by the words its verse opens with, which is how a
 * reader knows a verse; how many times; for all of a surah, whether the recitation stops at
 * its end, which is kept for every surah; and a button that says what it will do. Nothing
 * is changed until the button is pressed, but the stopping, which is the reader's standing wish.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlayChoices(
    name: String,
    verses: List<Verse>,
    at: Int,
    playing: ToPlay,
    passages: Boolean,
    onStopAtEnd: (Boolean) -> Unit,
    onPlay: (IntRange?, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val last = (verses.size - 1).coerceAtLeast(0)
    val here = at.coerceIn(0, last)
    var some by remember { mutableStateOf(playing.range != null) }
    // Some verses, before any were chosen: the one the recitation is at.
    var chosen by remember { mutableStateOf(playing.range ?: here..here) }
    var times by remember { mutableIntStateOf(playing.times) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val labels = if (passages) listOf(R.string.play_all, R.string.play_some) else listOf(R.string.range_whole, R.string.play_some_verses)
            labels.forEachIndexed { i, label ->
                SegmentedButton(
                    selected = some == (i == 1), onClick = { some = i == 1 },
                    shape = SegmentedButtonDefaults.itemShape(i, labels.size), icon = {},
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = colors.primary, activeContentColor = colors.onPrimary),
                    modifier = Modifier.testTag(if (i == 1) "play-some" else "play-whole"),
                ) { Text(stringResource(label), maxLines = 1) }
            }
        }
        if (some && verses.size > 1) {
            // From where the recitation is: that verse by itself, and from it to the end.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(stringResource(if (passages) R.string.play_only_dhikr else R.string.play_only_verse, here + 1), chosen == here..here, "play-only") { chosen = here..here }
                if (here < last) Choice(stringResource(if (passages) R.string.play_dhikr_to_end else R.string.play_verse_to_end, here + 1), chosen == here..last, "play-to-end") { chosen = here..last }
            }
            Column {
                VerseEnd(stringResource(if (passages) R.string.play_from_dhikr else R.string.range_from), chosen.first, 0..chosen.last, verses, "play-from") { chosen = it..chosen.last }
                VerseEnd(stringResource(if (passages) R.string.play_to_dhikr else R.string.range_to), chosen.last, chosen.first..last, verses, "play-to") { chosen = chosen.first..it }
                if (verses.size > 2) {
                    // Drag either end, then fine-tune with the buttons above.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        RangeSlider(
                            value = chosen.first.toFloat()..chosen.last.toFloat(),
                            onValueChange = {
                                val first = it.start.roundToInt().coerceIn(0, last)
                                val moved = first..it.endInclusive.roundToInt().coerceIn(first, last)
                                if (moved != chosen) chosen = moved
                            },
                            valueRange = 0f..last.toFloat(),
                        )
                    }
                }
            }
        }
        Column(Modifier.testTag("play-times"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.play_times_title), style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (value in PLAY_TIMES) {
                    val label = when (value) {
                        0 -> stringResource(R.string.range_forever)
                        1 -> stringResource(R.string.range_once)
                        else -> stringResource(R.string.number, value)
                    }
                    // A bare number is said to a screen reader with what it counts.
                    val says = if (value > 1) pluralStringResource(R.plurals.play_times, value, value) else label
                    Choice(label, value == times, "play-times-$value", says) { times = value }
                }
            }
        }
        if (!some) {
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().toggleable(playing.stopAtEnd, role = Role.Switch, onValueChange = onStopAtEnd).testTag("play-stop-at-end"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (passages) R.string.play_stop_adhkar else R.string.play_stop_surah), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.play_stop_kept), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = playing.stopAtEnd, onCheckedChange = null)
            }
        }
        val what = ToPlay(chosen.takeIf { some && verses.size > 1 }, times, playing.stopAtEnd)
        ThemeButton(
            playSays(name, what, passages), { onPlay(what.range, what.times) },
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("play-go"), icon = AppIcons.Play, filled = true,
        )
    }
}

/** One of a few choices, of which one is chosen: a pill, filled where it is the one. */
@Composable
private fun Choice(label: String, on: Boolean, tag: String, says: String = label, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        Modifier.clip(CircleShape).background(if (on) colors.primary else Color.Transparent).border(1.dp, if (on) colors.primary else colors.outline, CircleShape)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick).widthIn(min = 40.dp).padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = says }.testTag(tag),
        style = MaterialTheme.typography.labelLarge, color = if (on) colors.onPrimary else colors.onSurface, maxLines = 1, textAlign = TextAlign.Center,
    )
}

/**
 * One end of the stretch: what it is ([label]), the words its verse opens with, and its
 * number between a button for the verse before and one for the verse after. [verse] is
 * counted from 0 and shown from 1.
 */
@Composable
private fun VerseEnd(label: String, verse: Int, allowed: IntRange, verses: List<Verse>, tag: String, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val words = verses.getOrNull(verse)?.words.orEmpty()
    val opening = words.take(OPENING_WORDS).joinToString(" ") { it.arabic } + if (words.size > OPENING_WORDS) " …" else ""
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            // The verse's own words, written from the right whatever the phone's language, and set under their label on the side that is read from.
            Text(
                opening, Modifier.fillMaxWidth().testTag("$tag-words"),
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl),
                fontFamily = QuranFont, fontSize = 19.sp, lineHeight = 40.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left,
            )
        }
        IconButton(onClick = { onChange(verse - 1) }, enabled = verse > allowed.first) { Icon(AppIcons.Remove, stringResource(R.string.play_verse_before)) }
        Text(stringResource(R.string.number, verse + 1), Modifier.width(40.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        IconButton(onClick = { onChange(verse + 1) }, enabled = verse < allowed.last) { Icon(AppIcons.Add, stringResource(R.string.play_verse_after)) }
    }
}
