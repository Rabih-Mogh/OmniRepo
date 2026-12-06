package app.recitation.ui

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Switch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R
import app.recitation.core.inPassages
import app.recitation.core.surahOf
import app.recitation.core.SURAHS
import app.recitation.data.Pin
import app.recitation.data.Verse
import app.recitation.data.VerseCollection
import app.recitation.data.VerseRef

/** What a collection is called: the built-in one is named by the app, in the phone's language. */
@Composable
fun collectionName(collection: VerseCollection): String =
    if (collection.builtIn) stringResource(R.string.collection_later) else collection.name

/** "Al-Baqarah · verse 255". */
@Composable
fun verseName(verse: VerseRef): String =
    // A dhikr is no verse and has no number: it goes by the adhkar's name.
    if (inPassages(verse.surah)) surahName(surahOf(verse.surah) ?: SURAHS[0])
    else stringResource(R.string.verse_of, surahName(surahOf(verse.surah) ?: SURAHS[0]), verse.verse)

/** What can be done with the marks of one verse: handed to [VerseMarksContent]. */
class MarkActions(
    val newPin: (String) -> Unit = {},
    val movePin: (Pin) -> Unit = {},
    val removePin: (Pin) -> Unit = {},
    val keep: (VerseCollection, Boolean) -> Unit = { _, _ -> },
    val newCollection: (String) -> Unit = {},
)

/** A verse's pins and collections, opened by holding the verse or tapping its number. */
@Composable
fun VerseMarksDialog(verse: VerseRef, pins: List<Pin>, collections: List<VerseCollection>, actions: MarkActions, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(verseName(verse)) },
        text = { VerseMarksContent(verse, pins, collections, actions) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

/** The heading of one of the three ways a verse is kept, with its own mark in its own colour. */
@Composable
private fun KindHeading(icon: ImageVector, tint: Color, title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint)
        Spacer(Modifier.width(10.dp))
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        trailing()
    }
}

/**
 * The inside of [VerseMarksDialog]: the three ways a verse is kept, each apart under its own
 * mark. Pins say where the reader is: each can be moved to this verse (a pin is on one verse
 * only), or taken off it, and a new one can be left here. For later is one switch: a verse
 * to come back to. Collections are sets the reader names: each can take this verse in or
 * let it go, and a new one can be started with it.
 */
@Composable
fun VerseMarksContent(verse: VerseRef, pins: List<Pin>, collections: List<VerseCollection>, actions: MarkActions) {
    val colors = MaterialTheme.colorScheme
    val later = collections.firstOrNull { it.builtIn }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KindHeading(AppIcons.Pin, colors.primary, stringResource(R.string.pins_title))
        Text(stringResource(R.string.pins_note), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        for (pin in pins) {
            val here = pin.at == verse
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 30.dp)) {
                    Text(pin.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (here) stringResource(R.string.pin_here) else verseName(pin.at), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                if (here) {
                    TextButton(onClick = { actions.removePin(pin) }) { Text(stringResource(R.string.pin_remove)) }
                } else {
                    TextButton(onClick = { actions.movePin(pin) }) { Text(stringResource(R.string.pin_move)) }
                }
            }
        }
        // A pin left without a name is called "Pin 1", "Pin 2", and so on.
        val unnamed = stringResource(R.string.pin_default, pins.size + 1)
        NameAndAdd(stringResource(R.string.pin_new), unnamed, stringResource(R.string.pin_add), mayBeEmpty = true) { actions.newPin(it.ifBlank { unnamed }) }

        if (later != null) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.outlineVariant)
            val saved = verse in later.verses
            KindHeading(if (saved) AppIcons.Flag else AppIcons.FlagOutline, gilding(), stringResource(R.string.collection_later))
            Text(stringResource(R.string.collection_later_note), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().toggleable(value = saved, role = Role.Switch, onValueChange = { actions.keep(later, it) }).padding(start = 30.dp).testTag("save-for-later"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.later_save), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = saved, onCheckedChange = null)
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.outlineVariant)
        KindHeading(AppIcons.Bookmark, colors.primary, stringResource(R.string.collections_title))
        for (collection in collections.filter { !it.builtIn }) {
            val kept = verse in collection.verses
            Row(
                Modifier.fillMaxWidth().toggleable(value = kept, role = Role.Checkbox, onValueChange = { actions.keep(collection, it) }).padding(start = 30.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(collectionName(collection), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.number, collection.verses.size), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Icon(if (kept) AppIcons.Bookmark else AppIcons.BookmarkOutline, null, Modifier.size(22.dp), tint = if (kept) colors.primary else colors.onSurfaceVariant)
            }
        }
        NameAndAdd(stringResource(R.string.collection_new), null, stringResource(R.string.collection_add), mayBeEmpty = false, actions.newCollection)
    }
}

/** A box for a name with a plus beside it. [placeholder] is the name it gets when left empty, where that is allowed. */
@Composable
private fun NameAndAdd(label: String, placeholder: String?, add: String, mayBeEmpty: Boolean, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(40) }, modifier = Modifier.weight(1f), singleLine = true,
            label = { Text(label) }, placeholder = placeholder?.let { { Text(it) } },
        )
        IconButton(onClick = { onAdd(name.trim()); name = "" }, enabled = mayBeEmpty || name.isNotBlank()) {
            Icon(AppIcons.Add, add, tint = if (mayBeEmpty || name.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        }
    }
}

/**
 * What was saved of the Quran, the third list of its page: the pins, each with the verse it
 * is on; the verses saved for later, each by itself; and the collections. Each of the three
 * is under its own mark, and the rows are parted by a line, as the surahs are.
 */
@Composable
fun SavedTab(
    pins: List<Pin>,
    collections: List<VerseCollection>,
    onVerse: (VerseRef) -> Unit,
    onRemovePin: (Pin) -> Unit,
    onCollection: (VerseCollection) -> Unit,
    modifier: Modifier = Modifier,
    onForget: (VerseRef) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val later = collections.firstOrNull { it.builtIn }
    val line: @Composable () -> Unit = { HorizontalDivider(Modifier.padding(start = 30.dp), thickness = 1.dp, color = colors.outlineVariant) }
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        item { KindHeading(AppIcons.Pin, colors.primary, stringResource(R.string.pins_title), Modifier.padding(bottom = 4.dp)) }
        items(pins, key = { "pin-" + it.id }) { pin ->
            Row(Modifier.fillMaxWidth().clickable { onVerse(pin.at) }.padding(start = 30.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(pin.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(verseName(pin.at), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = { onRemovePin(pin) }) { Icon(AppIcons.Close, stringResource(R.string.pin_remove), tint = colors.onSurfaceVariant) }
            }
            line()
        }
        if (later != null) {
            item {
                KindHeading(AppIcons.Flag, gilding(), stringResource(R.string.collection_later), Modifier.padding(top = 20.dp, bottom = 4.dp).testTag("later")) {
                    Text(pluralStringResource(R.plurals.verses, later.verses.size, later.verses.size), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            if (later.verses.isEmpty()) {
                item { Text(stringResource(R.string.collection_later_note), Modifier.padding(start = 30.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
            }
            items(later.verses.sorted(), key = { "later-${it.surah}-${it.verse}" }) { verse ->
                Row(Modifier.fillMaxWidth().clickable { onVerse(verse) }.padding(start = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(verseName(verse), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { onForget(verse) }) { Icon(AppIcons.Close, stringResource(R.string.collection_take_out), tint = colors.onSurfaceVariant) }
                }
                line()
            }
            if (later.verses.isNotEmpty()) {
                item { TextButton(onClick = { onCollection(later) }, Modifier.padding(start = 18.dp)) { Text(stringResource(R.string.later_open)) } }
            }
        }
        item { KindHeading(AppIcons.Bookmark, colors.primary, stringResource(R.string.collections_title), Modifier.padding(top = 20.dp, bottom = 4.dp)) }
        items(collections.filter { !it.builtIn }, key = { "collection-" + it.id }) { collection ->
            Row(Modifier.fillMaxWidth().clickable { onCollection(collection) }.padding(start = 30.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(collectionName(collection), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pluralStringResource(R.plurals.verses, collection.verses.size, collection.verses.size), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            line()
        }
        item { Text(stringResource(R.string.saved_hint), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
    }
}

/**
 * One collection: its verses in the Quran's order, each with its words and translation.
 * [text] fetches a verse's words, which may take a moment or fail (null). Tapping a verse opens its surah there.
 */
@Composable
fun CollectionContent(
    collection: VerseCollection,
    text: suspend (VerseRef) -> Verse?,
    onBack: () -> Unit,
    onVerse: (VerseRef) -> Unit,
    onRemove: (VerseRef) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var deleting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
        Banner {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(collectionName(collection), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        pluralStringResource(R.plurals.verses, collection.verses.size, collection.verses.size),
                        style = MaterialTheme.typography.bodySmall, color = LocalBanner.current.quiet,
                    )
                }
                DoingChip()
                // The built-in collection stays; the others can be deleted.
                if (!collection.builtIn) IconButton(onClick = { deleting = true }) { Icon(AppIcons.Close, stringResource(R.string.collection_delete)) }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (collection.verses.isEmpty()) {
                item {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (collection.builtIn) Text(stringResource(R.string.collection_later_note), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.collection_empty), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
            items(collection.verses, key = { "${it.surah}:${it.verse}" }) { ref ->
                val verse by produceState<Verse?>(null, ref) { value = text(ref) }
                Row(Modifier.fillMaxWidth().clickable { onVerse(ref) }.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(verseName(ref), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                        verse?.let { loaded ->
                            // Arabic runs from the right, whatever the phone's language.
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    loaded.words.joinToString(" ") { it.madinah }, Modifier.fillMaxWidth(),
                                    fontFamily = MadinahFont, fontSize = 22.sp, lineHeight = 40.sp, color = colors.onSurface,
                                )
                            }
                            if (loaded.translation.isNotEmpty()) {
                                Text(
                                    loaded.translation, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    IconButton(onClick = { onRemove(ref) }) { Icon(AppIcons.Close, stringResource(R.string.collection_take_out), tint = colors.onSurfaceVariant) }
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.collection_delete)) },
            text = { Text(stringResource(R.string.collection_delete_body)) },
            confirmButton = { TextButton(onClick = { deleting = false; onDelete() }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
