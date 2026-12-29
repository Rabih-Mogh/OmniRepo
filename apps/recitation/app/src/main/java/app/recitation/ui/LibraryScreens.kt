package app.recitation.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import app.recitation.data.Listening
import app.recitation.data.SurahProgress
import app.recitation.data.Verse
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import app.recitation.R
import app.recitation.core.inPassages
import app.recitation.core.Riwaya
import app.recitation.core.surahOf
import app.recitation.core.MORNING_ADHKAR
import app.recitation.core.SURAHS
import app.recitation.core.Surah
import app.recitation.data.Hit
import app.recitation.data.Playlist
import app.recitation.data.VerseRef
import app.recitation.data.Summary
import app.recitation.data.Track
import app.recitation.data.ReadingOf
import app.recitation.data.readingOf
import app.recitation.prepare.PrepareWorker
import app.recitation.prepare.Progress

/**
 * A surah's name. The app is for readers whose first language is Arabic and whose second is
 * English, so the Arabic name always comes first: alone in Arabic, and in English with
 * the Latin spelling after it.
 */
@Composable
fun surahName(surah: Surah): String =
    if (LocalConfiguration.current.locales[0].language == "ar") surah.arabic else arabicThenLatin(surah)

/** How long a surah is, in words: its verses; and for the adhkar, how many there are. */
@Composable
fun lengthOf(surah: Surah, count: Int = surah.verses): String = pluralStringResource(if (inPassages(surah.number)) R.plurals.adhkar else R.plurals.verses, count, count)

fun arabicThenLatin(surah: Surah): String = "${surah.arabic} · ${surah.latin}"

/** What the background work is up to, for the card at the top of the lists. */
sealed interface Status {
    /**
     * [title] is the recording being worked on and [surah] its surah; null and 0 while the
     * speech model is fetched. [fetching] is another recording, whose sound is being
     * downloaded meanwhile.
     */
    data class Working(val progress: Progress, val title: String?, val surah: Int = 0, val fetching: Working? = null) : Status {
        /** The work on the recording [trackId], which may be the download beside the rest; null when none of it is for that recording. */
        fun on(trackId: String?): Working? = when {
            trackId == null -> null
            progress.trackId == trackId -> this
            else -> fetching?.on(trackId)
        }

        /** The work on a recording of the surah [number]: likewise. */
        fun onSurah(number: Int): Working? = when {
            number <= 0 -> null
            surah == number -> this
            else -> fetching?.onSurah(number)
        }
    }

    data object Paused : Status

    data object WaitingForNetwork : Status

    /** YouTube wouldn't let the sound be fetched; it is asked again after a while. */
    data object Refused : Status

    data object Starting : Status
}

/** What the buttons on the status card do. */
class StatusActions(
    val pause: () -> Unit = {},
    val resume: () -> Unit = {},
    val cancel: () -> Unit = {},
)

/**
 * The first screen, on five tabs: the Quran (its surahs, every one open to read whether or not a
 * recitation of it has been downloaded, and the playlists recitations come from); [adhkar]; [saved], the
 * pins and collections; [practice], reciting to the phone and the voice exercises; and [stats], what has been listened to. The band at the top has the app's name between the button
 * that opens [menu] and the search button; while searching ([query] isn't null) the
 * screen shows what was found instead of the tabs.
 * [recited] holds the surahs that have a recitation downloaded: at least one recording whose sound is on the phone.
 * [unheard] holds those of them with no recording that has been listened to the end yet,
 * and [queued] the surahs with a recording waiting its turn to be got ready. The surah
 * being worked on right now is known from [status]. [inPlayer] is the surah whose recitation is in the player,
 * if one is, and [playerGoing] whether it is reciting right now: its row is lit.
 */
@Composable
fun HomeContent(
    tab: Int,
    onTab: (Int) -> Unit,
    playlists: List<Playlist>,
    status: Status?,
    actions: StatusActions,
    recited: Set<Int>,
    onSurah: (Int) -> Unit,
    onOpen: (Playlist) -> Unit,
    onAdd: () -> Unit,
    nowPlaying: @Composable () -> Unit = {},
    lastRead: LastRead? = null,
    onLastRead: () -> Unit = {},
    onLastListen: (() -> Unit)? = null,
    saved: @Composable (Modifier) -> Unit = {},
    stats: @Composable (Modifier) -> Unit = {},
    practice: @Composable (Modifier) -> Unit = {},
    query: String? = null,
    onQuery: (String?) -> Unit = {},
    hits: List<Hit> = emptyList(),
    onVerse: (VerseRef) -> Unit = {},
    menu: @Composable () -> Unit = {},
    unheard: Set<Int> = emptySet(),
    queued: Set<Int> = emptySet(),
    streak: Summary? = null,
    adhkar: @Composable (Modifier) -> Unit = {},
    onPlay: (Track) -> Unit = {},
    onGet: (List<Track>) -> Unit = {},
    listening: Listening = Listening(),
    onMark: (Int, Boolean) -> Unit = { _, _ -> },
    onMarkHeard: (Int, Boolean) -> Unit = { _, _ -> },
    onRemovePlaylist: (Playlist) -> Unit = {},
    onClear: (Int) -> Unit = {},
    inPlayer: Int? = null,
    playerGoing: Boolean = false,
    lastHeard: VerseRef? = null,
    onLastHeard: (VerseRef) -> Unit = {},
) {
    // Where the work is: the surah being worked on shows the work's picture under its number.
    val workingOn = status as? Status.Working
    // The surah whose own marks are being looked at: a long press on its row brings them up.
    var about by rememberSaveable { mutableStateOf<Int?>(null) }
    val row: @Composable (Surah) -> Unit = { surah ->
        SurahRow(
            surah, recited = surah.number in recited, heard = surah.number !in unheard, queued = surah.number in queued,
            working = workingOn?.onSurah(surah.number), onClick = { onSurah(surah.number) },
            progress = listening.progress(surah.number), onLong = { about = surah.number },
            inPlayer = playerGoing.takeIf { surah.number == inPlayer },
        )
    }
    // Which of the surahs are listed: all, or those at one place in the khatma.
    var filter by rememberSaveable { mutableStateOf(SurahFilter.ALL) }
    about?.let { number ->
        SURAHS.getOrNull(number - 1)?.let { surah ->
            SurahSheet(surah, listening.progress(number), onMarkHeard = { onMarkHeard(number, it) }, onMark = { onMark(number, it) }, onClear = { onClear(number); about = null }, onDismiss = { about = null })
        }
    }
    // The menu's panel comes in beside the page when its button is pressed, pushing the page
    // aside; its cross, a tap on the page, or Back closes it. (In 1.116 and 1.117 it was a page of its own.)
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    SidePanel(open = menuOpen, onClose = { menuOpen = false }, title = stringResource(R.string.app_name), panel = { menu() }) {
    Column(Modifier.fillMaxSize()) {
        TitleBand(query, onQuery, onMenu = { menuOpen = true }, streak = streak)
        // The Quran's page is its surahs, the playlists its recitations come from, and what was saved of it: one of the three, chosen at its top.
        if (query == null && tab in QURAN_TABS) QuranViews(tab, onTab)
        if (query != null) {
            SearchResults(query, hits, onSurah, onVerse, Modifier.weight(1f), listening) { surah -> row(surah) }
        } else if (tab == 0) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
                // What the app is at is in the top bar here, and opens from there: the list is for the surahs.
                if (lastRead != null && filter == SurahFilter.ALL) item { Box(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) { ContinueCard(lastRead, onLastRead, onLastListen) } }
                // The khatma the reader is in, on a line that leads to the whole of it; and under it, which surahs to list.
                item { KhatmaLine(listening, onOpen = { onTab(PROGRESS_TAB) }, Modifier.padding(horizontal = 8.dp).padding(top = 6.dp)) }
                // And the way to the last place listened to in it.
                if (lastHeard != null) item { LastHeard(lastHeard, onGo = { onLastHeard(lastHeard) }, Modifier.padding(horizontal = 8.dp)) }
                item { SurahFilters(filter, listening, onFilter = { filter = it }, Modifier.padding(top = 4.dp, bottom = 10.dp)) }
                val listed = SURAHS.filter { filter.holds(listening.progress(it.number)) }
                if (listed.isEmpty()) item { Text(stringResource(R.string.filter_none), Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(listed, key = { it.number }) { surah ->
                    row(surah)
                    // A faint line between surahs, the same margin at either end. A whole dp thick: a
                    // thinner one lands on the screen's pixels unevenly, and the lines come out unlike.
                    HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        } else if (tab == SAVED_TAB) {
            saved(Modifier.weight(1f))
        } else if (tab == 3) {
            stats(Modifier.weight(1f))
        } else if (tab == 4) {
            practice(Modifier.weight(1f))
        } else if (tab == ADHKAR_TAB) {
            adhkar(Modifier.weight(1f))
        } else {
            PlaylistsTab(playlists, status, actions, onOpen, onAdd, onPlay, onGet, onRemovePlaylist, Modifier.weight(1f))
        }
        nowPlaying()
        // The tabs step aside while searching.
        if (query == null) {
            BottomBand {
                Row(Modifier.fillMaxWidth()) {
                    // The Quran's tab is its surahs or its playlists, whichever was last on show.
                    // The Quran's tab is its surahs, its playlists or what was saved, whichever was last on show.
                    BottomTab(stringResource(R.string.tab_quran), AppIcons.Book, selected = tab in QURAN_TABS, onClick = { if (tab !in QURAN_TABS) onTab(0) }, modifier = Modifier.weight(1f))
                    BottomTab(stringResource(R.string.tab_adhkar), AppIcons.Morning, selected = tab == ADHKAR_TAB, onClick = { onTab(ADHKAR_TAB) }, modifier = Modifier.weight(1f))
                    BottomTab(stringResource(R.string.tab_saved), AppIcons.Bookmark, selected = tab == SAVED_TAB, onClick = { onTab(SAVED_TAB) }, modifier = Modifier.weight(1f))
                    BottomTab(stringResource(R.string.tab_practice), AppIcons.Mic, selected = tab == PRACTICE_TAB, onClick = { onTab(PRACTICE_TAB) }, modifier = Modifier.weight(1f))
                    BottomTab(stringResource(R.string.tab_stats), AppIcons.Stats, selected = tab == PROGRESS_TAB, onClick = { onTab(PROGRESS_TAB) }, modifier = Modifier.weight(1f))
                }
            }
        } else {
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
        }
    }
    }
}

/** The adhkar's tab: shown second. (Tab 1 is the Quran's playlists, which are reached from the Quran's page.) */
const val ADHKAR_TAB = 5

/** The Practise tab's number. */
const val PRACTICE_TAB = 4

/** The Progress tab's number: the run of days, and what has been heard and recited. */
const val PROGRESS_TAB = 3

/** The Saved tab's number: the pins, the verses saved for later and the collections. */
const val SAVED_TAB = 2

/** The Quran's page: its surahs (0) and its playlists (1). */
val QURAN_TABS = 0..1

/**
 * The two lists of the Quran's page, on one rounded track at its top with the one showing filled in the app's colour:
 * its surahs, and the playlists its recitations come from. (Until 1.118 they were words with a line under the one
 * showing, and what was saved was a third of them: it has a tab of its own again.)
 */
@Composable
private fun QuranViews(tab: Int, onChoose: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp).clip(CircleShape).background(colors.surfaceContainerLow).padding(4.dp)) {
        for ((which, label) in listOf(0 to R.string.view_surahs, 1 to R.string.tab_playlists)) {
            val chosen = which == tab
            Text(
                stringResource(label),
                Modifier.weight(1f).clip(CircleShape).background(if (chosen) colors.primary else Color.Transparent)
                    .selectable(selected = chosen, role = Role.Tab) { onChoose(which) }.padding(vertical = 9.dp).testTag("quran-view-$which"),
                textAlign = TextAlign.Center, maxLines = 1,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal), color = if (chosen) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * The adhkar's own page: the morning adhkar, to read. (Until 1.107 a video of them could be
 * added and listened along with. A reciter says the adhkar in an order of their own, some
 * of them again and some not at all, with other things said between: the page could not
 * be made to follow that well enough, and recordings were taken out of it.)
 */
@Composable
fun AdhkarTab(onRead: () -> Unit, modifier: Modifier = Modifier, adhkar: List<Verse> = emptyList(), onOpen: (Int) -> Unit = {}) {
    val text = surahOf(MORNING_ADHKAR) ?: return
    val colors = MaterialTheme.colorScheme
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    LazyColumn(modifier.fillMaxWidth().testTag("adhkar"), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        // Their name, what they are, and the way to read them from the first.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SurahTitle(text, 34.sp, colors.primary)
                        Text(if (arabic) lengthOf(text) else stringResource(R.string.name_and_verses, text.latin, lengthOf(text)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    ThemeButton(stringResource(R.string.adhkar_read), onRead, icon = AppIcons.Book, filled = true)
                }
                Text(stringResource(R.string.adhkar_hint), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            }
        }
        // Then the adhkar themselves, each by how it begins, under how many times it is said: a press opens the page at it.
        itemsIndexed(adhkar) { i, dhikr ->
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(i + 1) }.testTag("dhikr-$i")) {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (dhikr.times.isNotEmpty()) {
                        Text(
                            dhikr.times, Modifier.clip(CircleShape).border(1.dp, colors.primary, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelMedium, color = colors.primary, maxLines = 1,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(dhikr.source, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // Arabic runs from the right, whatever the phone's language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(
                        dhikr.words.take(7).joinToString(" ") { it.arabic } + if (dhikr.words.size > 7) " …" else "",
                        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), fontFamily = QuranFont, fontSize = 21.sp, lineHeight = 38.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            }
        }
    }
}

/**
 * The playlists: how many there are and how much recitation they hold, what the app is
 * doing (in words), each playlist as a card, and a button that floats over the list for
 * adding one. With none yet, the page says what a playlist is for and offers the same button.
 * A playlist is removed from here too, from its card's menu, after being asked about by
 * name: the adhkar's playlist as any other. (Until 1.141 only from the playlist's own page.)
 */
@Composable
private fun PlaylistsTab(
    playlists: List<Playlist>, status: Status?, actions: StatusActions, onOpen: (Playlist) -> Unit, onAdd: () -> Unit,
    onPlay: (Track) -> Unit, onGet: (List<Track>) -> Unit, onRemove: (Playlist) -> Unit, modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var removing by remember { mutableStateOf<Playlist?>(null) }
    if (playlists.isEmpty()) {
        Column(modifier.fillMaxWidth()) {
            if (status != null) Box(Modifier.padding(16.dp)) { StatusCard(status, actions, told = true) }
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(112.dp).clip(RoundedCornerShape(Corner.large)).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Playlists, null, Modifier.size(52.dp), tint = colors.onPrimaryContainer)
                }
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.empty_body), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                ThemeButton(stringResource(R.string.add_playlist), onAdd, icon = AppIcons.Add, filled = true)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.empty_share), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        return
    }
    Box(modifier.fillMaxWidth()) {
        // Room under the last card for the button that floats over the list.
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.tab_playlists), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    val recordings = playlists.sumOf { it.tracks.size }
                    Text(
                        stringResource(
                            R.string.playlists_summary, pluralStringResource(R.plurals.n_playlists, playlists.size, playlists.size),
                            pluralStringResource(R.plurals.n_recordings, recordings, recordings), lengthOf(playlists.sumOf { p -> p.tracks.sumOf { it.seconds } }),
                        ),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    )
                }
            }
            if (status != null) item { StatusCard(status, actions, told = true) }
            items(playlists, key = { it.url }) { playlist ->
                PlaylistCard(playlist, status, onClick = { onOpen(playlist) }, onPlay = onPlay, onGet = onGet, onRemove = { removing = playlist })
            }
        }
        removing?.let { playlist ->
            AlertDialog(
                onDismissRequest = { removing = null },
                title = { Text(stringResource(R.string.remove_playlist)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(playlist.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                        Text(stringResource(R.string.remove_playlist_body))
                    }
                },
                confirmButton = { TextButton(onClick = { removing = null; onRemove(playlist) }, modifier = Modifier.testTag("playlist-remove-sure")) { Text(stringResource(R.string.remove)) } },
                dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        ExtendedFloatingActionButton(
            onClick = onAdd, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = colors.primary, contentColor = colors.onPrimary, shape = RoundedCornerShape(Corner.medium),
            icon = { Icon(AppIcons.Add, null) }, text = { Text(stringResource(R.string.add_playlist)) },
        )
    }
}

/** How long [seconds] of recitation is, in hours and minutes. */
@Composable
fun lengthOf(seconds: Long): String {
    val hours = (seconds / 3600).toInt()
    val minutes = ((seconds % 3600) / 60).toInt()
    return if (hours > 0) stringResource(R.string.length_hours, hours, minutes) else stringResource(R.string.length_minutes, minutes)
}

/** A mark and a few words in a soft lozenge. [says] is what a screen reader is told in their place. */
@Composable
private fun Pill(icon: ImageVector?, text: String, ink: Color, ground: Color, modifier: Modifier = Modifier, says: String = text) {
    Row(
        modifier.clip(CircleShape).background(ground).padding(horizontal = 10.dp, vertical = 5.dp).clearAndSetSemantics { contentDescription = says },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(14.dp), tint = ink)
        Text(text, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One line for all of a playlist's recordings: how many are ready, wait their turn, couldn't be got ready, or haven't been asked for. */
@Composable
private fun ShareBar(tracks: List<Track>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val ready = tracks.count { it.ready }
    val failed = tracks.count { it.error != null && !it.ready }
    val waiting = tracks.count { it.wanted && !it.ready && it.error == null }
    val rest = tracks.size - ready - failed - waiting
    Row(modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (ready > 0) Box(Modifier.weight(ready.toFloat()).fillMaxSize().clip(CircleShape).background(colors.primary))
        if (waiting > 0) Box(Modifier.weight(waiting.toFloat()).fillMaxSize().clip(CircleShape).background(colors.primary.copy(alpha = 0.35f)))
        if (failed > 0) Box(Modifier.weight(failed.toFloat()).fillMaxSize().clip(CircleShape).background(colors.error))
        if (rest > 0 || tracks.isEmpty()) Box(Modifier.weight(maxOf(rest, 1).toFloat()).fillMaxSize().clip(CircleShape).background(colors.surfaceContainerHighest))
    }
}

/** How a playlist's recordings stand, in lozenges: how many are ready of how many, how many wait their turn, how many couldn't be got ready. */
@Composable
private fun Counts(playlist: Playlist) {
    val colors = MaterialTheme.colorScheme
    val ready = playlist.tracks.count { it.ready }
    val waiting = playlist.tracks.count { it.wanted }
    val failed = playlist.tracks.count { it.error != null }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(AppIcons.Sound, stringResource(R.string.ready_of, ready, playlist.tracks.size), colors.onPrimaryContainer, colors.primaryContainer)
        if (waiting > 0) Pill(AppIcons.Hourglass, pluralStringResource(R.plurals.pill_waiting, waiting, waiting), colors.onSurfaceVariant, colors.surfaceContainerHighest, says = pluralStringResource(R.plurals.count_waiting, waiting, waiting))
        if (failed > 0) Pill(AppIcons.Warning, pluralStringResource(R.plurals.pill_failed, failed, failed), colors.onErrorContainer, colors.errorContainer, says = pluralStringResource(R.plurals.count_failed, failed, failed))
    }
}

/** A round button holding one mark. */
@Composable
private fun RoundAction(icon: ImageVector, says: String, ground: Color, ink: Color, size: Dp = 44.dp, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(ground).clickable(enabled = enabled, role = Role.Button, onClickLabel = says, onClick = onClick).semantics { contentDescription = says },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(size / 2), tint = ink) }
}

/**
 * A playlist in the list of them: a tile that holds the picture of the work while one of
 * its recordings is being worked on; its title, its channel and how much recitation it
 * holds; a round button that opens its first recording that can be played, or, while none
 * can, asks for those that haven't been; a menu, which a long press on the card opens as
 * well, for removing it; one line for how its recordings stand; and the same in words.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistCard(playlist: Playlist, status: Status?, onClick: () -> Unit, onPlay: (Track) -> Unit = {}, onGet: (List<Track>) -> Unit = {}, onRemove: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val work = (status as? Status.Working)?.let { all -> playlist.tracks.firstNotNullOfOrNull { all.on(it.id) } }
    val playable = playlist.tracks.firstOrNull { it.canPlay }
    val toGet = playlist.tracks.filter { !it.canPlay && !it.wanted && it.surah > 0 }
    Card(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.large)).combinedClickable(onClick = onClick, onLongClick = { menu = true }).testTag("playlist-card"),
        shape = RoundedCornerShape(Corner.large), colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(Corner.medium)).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                    if (work != null) WorkIcon(work.picture(), work.says(), size = 40.dp, color = colors.onPrimaryContainer, ground = colors.primaryContainer)
                    else Icon(AppIcons.Playlists, null, Modifier.size(26.dp), tint = colors.onPrimaryContainer)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(playlist.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val length = lengthOf(playlist.tracks.sumOf { it.seconds })
                    Text(
                        if (playlist.channel.isNotEmpty()) stringResource(R.string.name_and_verses, playlist.channel, length) else length,
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                when {
                    playable != null -> RoundAction(AppIcons.Play, stringResource(R.string.play), colors.primary, colors.onPrimary) { onPlay(playable) }
                    toGet.isNotEmpty() -> RoundAction(AppIcons.Download, pluralStringResource(R.plurals.get_all, toGet.size, toGet.size), colors.surfaceContainerHighest, colors.primary) { onGet(toGet) }
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp).testTag("playlist-more")) {
                        Icon(Icons.Filled.MoreVert, stringResource(R.string.more), Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.remove_playlist)) }, onClick = { menu = false; onRemove() })
                    }
                }
            }
            // The card's end padding is the menu button's own room: what is under the first line keeps the 16 dp of its start.
            Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ShareBar(playlist.tracks)
                Counts(playlist)
            }
        }
    }
}

/** How many of a playlist's recordings are ready to read along with, of how many: the bars of sound and the two figures. */
@Composable
private fun ReadyCount(playlist: Playlist, color: Color) {
    val ready = playlist.tracks.count { it.ready }
    val says = stringResource(R.string.ready_of, ready, playlist.tracks.size)
    Row(Modifier.clearAndSetSemantics { contentDescription = says }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(AppIcons.Sound, null, Modifier.size(14.dp), tint = color)
        Text(stringResource(R.string.count_of, ready, playlist.tracks.size), style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/**
 * One of the tabs at the bottom of the first screen. The one showing has its icon in a soft pill, lighter than the bar,
 * and its name in bold; the others are faint. (Until 1.118 it had a short line at the bar's top edge.)
 */
@Composable
private fun BottomTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val band = LocalBanner.current
    val ink = if (selected) band.content else band.content.faded(0.7f, band.background)
    Column(modifier.selectable(selected = selected, onClick = onClick, role = Role.Tab).padding(top = 8.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.width(56.dp).height(30.dp).background(if (selected) band.content.copy(alpha = 0.2f) else Color.Transparent, CircleShape).then(if (selected) Modifier.testTag("tab-chosen") else Modifier),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(24.dp), tint = ink) }
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal), color = ink, maxLines = 1)
    }
}

/**
 * Sits at the bottom of the lists while a recitation is loaded in the player, and does
 * there what the player in the surah does: along its top edge a thin line for how far
 * the recitation has got; previous verse, play or pause, next verse; the surah's name,
 * large enough to be known at a glance, with its number and its name in Latin letters;
 * under it the verse being recited, of how many ([verses], 0 when that isn't to be said),
 * and the time gone of the whole, or the time gone alone where both don't fit; and a cross to
 * stop it. Tapping it goes back to the surah. [verse] is counted from 1, 0 when it isn't
 * known; the verse buttons are there only where the verses' starts are.
 * (Until 1.169 the name was small, in calligraphy only, and the verse stood without how many.)
 */
@Composable
fun NowPlayingBar(
    surah: Surah,
    playing: Boolean,
    position: Int,
    duration: Int,
    verse: Int,
    onPlayPause: () -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    verses: Int = 0,
) {
    val band = LocalBanner.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.clickable(onClick = onOpen).testTag("now-playing")) {
        BottomBand(clearOfSystemBar = false) {
            Column {
                // The time line runs left to right in every language, as in the surah's player.
                Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                    drawRect(band.content.faded(0.25f, band.background))
                    if (duration > 0) drawRect(band.accent, size = Size(size.width * (position.toFloat() / duration).coerceIn(0f, 1f), size.height))
                }
                Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onPrevious != null) IconButton(onClick = onPrevious, modifier = Modifier.size(40.dp)) {
                        Icon(AppIcons.SkipPrevious, stringResource(R.string.previous_verse), Modifier.scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f), tint = band.content)
                    }
                    PlayButton(playing, onPlayPause)
                    if (onNext != null) IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                        Icon(AppIcons.SkipNext, stringResource(R.string.next_verse), Modifier.scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f), tint = band.content)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PlayingName(surah, 30.sp, MaterialTheme.typography.titleMedium, Modifier.heightIn(min = 34.dp).testTag("now-playing-name"), smaller = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Reciting or paused, as a picture: the bars of sound, or the pause mark.
                            Icon(
                                if (playing) AppIcons.Sound else AppIcons.Pause, stringResource(if (playing) R.string.now_reciting else R.string.recitation_paused),
                                Modifier.size(13.dp), tint = band.quiet,
                            )
                            val small = MaterialTheme.typography.labelMedium
                            // The verse, of how many, with the time gone and the whole time. Where the bar is too narrow for all of that
                            // (a long surah in a recording hours long), how many verses is left out first, as before 1.169, and then
                            // the whole time: how far of the whole is the line along the bar's top.
                            val heavy = small.copy(fontWeight = FontWeight.SemiBold)
                            val verseOnly = if (verse > 0) stringResource(R.string.verse, verse) else ""
                            val verseOf = if (verse > 0 && verses > 0) stringResource(R.string.verse_place_short, verse, verses) else verseOnly
                            val gone = if (duration > 0) clock(position) else ""
                            val both = if (duration > 0) stringResource(R.string.time_of, clock(position), clock(duration)) else ""
                            BoxWithConstraints(Modifier.weight(1f)) {
                                // Measured, so only the one that fits is on the bar, for a screen reader too.
                                val measurer = rememberTextMeasurer()
                                val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
                                fun fits(first: String, second: String) =
                                    measurer.measure(first, heavy, maxLines = 1, softWrap = false).size.width + gap + measurer.measure(second, small, maxLines = 1, softWrap = false).size.width <= constraints.maxWidth
                                val (says, time) = listOf(verseOf to both, verseOnly to both, verseOnly to gone).let { ways -> ways.firstOrNull { fits(it.first, it.second) } ?: ways.last() }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (says.isNotEmpty()) Text(says, style = heavy, color = band.content, maxLines = 1, softWrap = false)
                                    if (time.isNotEmpty()) Text(time, style = small, color = band.quiet, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    IconButton(onClick = onStop) { Icon(AppIcons.Close, stringResource(R.string.stop_reciting), tint = band.content) }
                }
            }
        }
    }
}

/**
 * Shows the first of [ways] that fits whole in the width there is, and the last of them where none does: they go from
 * the fullest to the shortest. All of them are composed, so it belongs under something that says its own words to a
 * screen reader, as the surah's name on a bar does.
 */
@Composable
internal fun FirstThatFits(vararg ways: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Layout(content = { for (way in ways) Box { way() } }, modifier = modifier) { each, constraints ->
        val fits = each.firstOrNull { it.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth } ?: each.last()
        val shown = fits.measure(constraints.copy(minWidth = 0, minHeight = 0))
        // Where it is given more room than it needs, it stands at the edge reading starts from, half way down.
        val tall = maxOf(shown.height, constraints.minHeight)
        layout(maxOf(shown.width, constraints.minWidth), tall) { shown.placeRelative(0, (tall - shown.height) / 2) }
    }
}

/**
 * The name of the surah in the player, to be known at a glance, on a bar: in the mushaf's calligraphy, with its number;
 * and where the app isn't in Arabic its name in Latin letters after the number. Where the room is short it is made to
 * fit whole, step by step: [withWord] puts "surah" before the calligraphy, which is the first thing to go; then, given
 * [smaller], the calligraphy is drawn smaller and the Latin spelling in that style; only where that isn't enough
 * does the Latin spelling end in dots. A screen reader is told the number and the name, once. (The adhkar aren't numbered.)
 */
@Composable
internal fun PlayingName(surah: Surah, size: TextUnit, style: TextStyle, modifier: Modifier = Modifier, withWord: Boolean = false, smaller: TextStyle? = null) {
    val band = LocalBanner.current
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val numbered = !inPassages(surah.number)
    val name: @Composable (Boolean, TextUnit, TextStyle) -> Unit = { word, across, letters ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (arabic && numbered) Text(stringResource(R.string.number, surah.number), style = letters, color = band.quiet, maxLines = 1)
            SurahTitle(surah, across, band.content, withWord = word)
            if (!arabic) Text(
                if (numbered) stringResource(R.string.number_and_name, surah.number, surah.latin) else surah.latin,
                Modifier.weight(1f, fill = false), style = letters, color = band.content, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val ways = buildList<@Composable () -> Unit> {
        if (withWord) add { name(true, size, style) }
        add { name(false, size, style) }
        if (smaller != null) {
            add { name(false, size * 0.85f, smaller) }
            add { name(false, size * 0.7f, smaller) }
        }
    }
    val says = if (numbered) stringResource(R.string.number_and_name, surah.number, surahName(surah)) else surahName(surah)
    FirstThatFits(*ways.toTypedArray(), modifier = modifier.clearAndSetSemantics { contentDescription = says })
}

/** Where the recitation was left: the surah, the verse, and that verse's [words] as the mushaf writes them (none for the adhkar, or when they couldn't be read). */
class LastRead(val surah: Surah, val verse: Int, val words: String = "")

/**
 * Where the recitation was left, at the head of the list of surahs: the surah's name, the verse and its own words.
 * A tap anywhere on it opens the surah there; its play button ([onListen]) opens it and recites on from there.
 */
@Composable
fun ContinueCard(place: LastRead, onGo: () -> Unit, onListen: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    // The adhkar have no verses to name the place by.
    val plain = inPassages(place.surah.number)
    val says = if (plain) stringResource(R.string.last_read_card_plain, surahName(place.surah)) else stringResource(R.string.last_read_card, surahName(place.surah), place.verse)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.medium)).background(colors.primaryContainer)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.move_to_last_read), onClick = onGo)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp).testTag("continue"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = says }) {
                Text(stringResource(R.string.continue_reading), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SurahTitle(place.surah, 26.sp, colors.primary)
                    // In Arabic the calligraphy is the name; elsewhere its Latin spelling stands beside it.
                    val where = when {
                        plain -> if (arabic) "" else place.surah.latin
                        arabic -> stringResource(R.string.verse, place.verse)
                        else -> stringResource(R.string.continue_place, place.surah.latin, place.verse)
                    }
                    if (where.isNotEmpty()) Text(where, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onListen != null) {
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(colors.primary).clickable(role = Role.Button, onClick = onListen).testTag("continue-listen"),
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Play, stringResource(R.string.continue_listening), Modifier.size(26.dp), tint = colors.onPrimary) }
            }
        }
        // The verse itself, so the place is known by its words and not only by its number: one line of it, from the right.
        if (place.words.isNotEmpty()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    place.words, Modifier.fillMaxWidth().padding(top = 6.dp, end = 4.dp).testTag("continue-words"),
                    fontFamily = MadinahFont, fontSize = 22.sp, lineHeight = 38.sp, color = colors.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Rtl),
                )
            }
        }
    }
}

/**
 * One surah in the Quran tab: its number under a pointed arch and its name in calligraphy.
 * The mark under its number says a recitation of it is on the phone, and whether it has been listened to the end ([heard]),
 * is waiting its turn ([queued]) or is being worked on right now ([working]). At the far end is the reader's own
 * mark on it ([progress]: see `Khatma.kt`); a long press ([onLong]) brings up what that mark stands on.
 * The surah whose recitation is in the player is lit, as the verses being recited are in the surah: tinted, with a bar
 * at the edge reading starts from ([inPlayer]: true while it recites, false while it is paused, null for every other surah).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SurahRow(
    surah: Surah, recited: Boolean, heard: Boolean, queued: Boolean, working: Status.Working?, onClick: () -> Unit,
    progress: SurahProgress = SurahProgress(), onLong: (() -> Unit)? = null, inPlayer: Boolean? = null,
) {
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val verses = lengthOf(surah)
    val colors = MaterialTheme.colorScheme
    val lit = if (inPlayer == null) Modifier else {
        val says = stringResource(if (inPlayer) R.string.now_reciting else R.string.recitation_paused)
        Modifier.drawBehind {
            drawRect(colors.primary.copy(alpha = 0.10f))
            val bar = 4.dp.toPx()
            drawRect(colors.primary, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - bar else 0f, 0f), Size(bar, size.height))
        }.semantics { stateDescription = says }
    }
    // Room to breathe: the rows are the page, so each gets a comfortable height.
    Row(Modifier.fillMaxWidth().then(lit).combinedClickable(onClick = onClick, onLongClick = onLong).padding(horizontal = 12.dp, vertical = 15.dp).testTag("surah-${surah.number}"), verticalAlignment = Alignment.CenterVertically) {
        // A surah with a recitation downloaded is told apart by its number: in colour, with the bars of sound under it.
        // Until it has been listened to the end the mark says where it stands: being worked on, waiting, or left off.
        SurahNumber(surah.number, Modifier.width(44.dp), recitation = recited, heard = heard, queued = queued, working = working?.picture(), workSays = working?.says())
        Spacer(Modifier.width(12.dp))
        if (arabic) {
            // In Arabic the calligraphy is the name; the Latin spelling steps back to the far side.
            Column(Modifier.weight(1f)) {
                SurahTitle(surah, 30.sp, colors.primary)
                Text(verses, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Text(surah.latin, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        } else {
            // In English too the Arabic name comes first; its Latin spelling and meaning follow, at the far side.
            SurahTitle(surah, 32.sp, colors.primary, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(surah.latin, style = MaterialTheme.typography.titleMedium)
                // (The adhkar's name says what they are; what it means would crowd the name out.)
                Text(if (inPassages(surah.number)) verses else "${surah.meaning} · $verses", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        // What the reader has done with it, at the far end: its place is kept in every row, so the names stand in one line.
        val says = markSays(progress)
        Box(Modifier.padding(start = 10.dp).size(22.dp).then(if (says != null) Modifier.semantics { contentDescription = says }.testTag("mark-${surah.number}") else Modifier)) {
            SurahMark(progress)
        }
    }
}

/** The box a playlist's link is pasted into. */
@Composable
fun AddPlaylistDialog(
    link: String, busy: Boolean, error: String?, onChange: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    SheetDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_playlist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.add_hint), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = link, onValueChange = onChange, singleLine = true, enabled = !busy,
                    label = { Text(stringResource(R.string.add_link)) },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy && link.isNotBlank()) {
                Text(stringResource(R.string.add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Whether [track] is one whose sound is on the phone but whose listening went wrong: it can
 * be played, and is in no line to be listened to again until that is asked for.
 */
internal fun stuck(track: Track): Boolean = track.error != null && track.canPlay && !track.ready && !track.wanted && track.surah > 0

/** One playlist: its recordings, which surah each is, and getting them ready to read along with. */
@Composable
fun RecordingsContent(
    playlist: Playlist,
    status: Status?,
    actions: StatusActions,
    onBack: () -> Unit,
    onOpen: (Track) -> Unit,
    onGet: (List<Track>) -> Unit,
    onCancel: (Track) -> Unit,
    onSurah: (Track, Int) -> Unit,
    onForget: (Track) -> Unit,
    onRemove: () -> Unit,
    nowPlaying: @Composable () -> Unit = {},
    onListenAgain: (Track) -> Unit = {},
    onListenToVerses: (Track, IntRange) -> Unit = { _, _ -> },
    onReading: (Track, Riwaya?) -> Unit = { _, _ -> },
) {
    var picking by remember { mutableStateOf<Track?>(null) }
    var again by remember { mutableStateOf<Track?>(null) }
    // The recording whose reading is being said.
    var reading by remember { mutableStateOf<Track?>(null) }
    var menu by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    // The ones to get: whose sound isn't on the phone. One that is there is played, and listened to as it plays.
    val waiting = playlist.tracks.filter { !it.canPlay && !it.wanted && it.surah > 0 }
    // The ones whose sound is here but couldn't be listened to: they play, so nothing asks for them again unless the reader does.
    val stuck = playlist.tracks.filter(::stuck)
    // Which of them are shown: all, those ready, those waiting their turn, or those with something to put right.
    var showing by rememberSaveable(playlist.url) { mutableStateOf(Shown.ALL) }
    val shown = playlist.tracks.filter { showing.holds(it) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
        Banner {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(playlist.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ReadyCount(playlist, LocalBanner.current.quiet)
                }
                DoingChip()
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.remove_playlist)) }, onClick = { menu = false; removing = true })
                    }
                }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (status != null) item { StatusCard(status, actions, told = true) }
            // How the playlist stands, and the button that asks for what hasn't been.
            item {
                Card(shape = RoundedCornerShape(Corner.large), colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val ready = playlist.tracks.count { it.ready }
                                Text(stringResource(R.string.ready_of, ready, playlist.tracks.size), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                Text(lengthOf(playlist.tracks.sumOf { it.seconds }), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            if (waiting.isNotEmpty()) {
                                ThemeButton(pluralStringResource(R.plurals.get_all, waiting.size, waiting.size), { onGet(waiting) }, icon = AppIcons.Download, filled = true)
                            }
                        }
                        // All that went wrong in the listening, tried again in one go.
                        if (stuck.isNotEmpty()) {
                            ThemeButton(pluralStringResource(R.plurals.try_all_again, stuck.size, stuck.size), { onGet(stuck) }, Modifier.testTag("try-all-again"), icon = AppIcons.Retry)
                        }
                        ShareBar(playlist.tracks)
                    }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (kind in Shown.entries) {
                        val count = playlist.tracks.count { kind.holds(it) }
                        if (kind != Shown.ALL && count == 0) continue
                        val chosen = kind == showing
                        Pill(
                            kind.icon, stringResource(kind.label, count), if (chosen) colors.onPrimary else colors.onSurfaceVariant, if (chosen) colors.primary else colors.surfaceContainerHigh,
                            Modifier.clip(CircleShape).selectable(selected = chosen, role = Role.Tab) { showing = kind },
                        )
                    }
                }
            }
            items(shown, key = { it.id }) { track ->
                RecordingRow(
                    track = track,
                    status = status,
                    onOpen = { onOpen(track) },
                    onGet = { onGet(listOf(track)) },
                    onCancel = { onCancel(track) },
                    onPickSurah = { picking = track },
                    onForget = { onForget(track) },
                    onListenAgain = { onListenAgain(track) },
                    onListenToVerses = { again = track },
                    reading = readingOf(track, playlist.title),
                    onPickReading = { reading = track },
                )
            }
        }
        nowPlaying()
    }

    picking?.let { track ->
        SurahPicker(onPick = { onSurah(track, it); picking = null }, onDismiss = { picking = null })
    }
    reading?.let { track ->
        AlertDialog(
            onDismissRequest = { reading = null },
            title = { Text(stringResource(R.string.reading_title)) },
            text = { RiwayaList(Riwaya.of(track.reading), onPick = { onReading(track, it); reading = null }) },
            confirmButton = { TextButton(onClick = { reading = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    again?.let { track ->
        val verses = surahOf(track.surah)?.verses ?: 1
        var range by remember(track.id) { mutableStateOf(0..0) }
        AlertDialog(
            onDismissRequest = { again = null },
            title = { Text(stringResource(R.string.listen_again_verses_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.listen_again_verses_body), style = MaterialTheme.typography.bodyMedium)
                    RangeChooser(verses, range) { range = it }
                }
            },
            confirmButton = { TextButton(onClick = { again = null; onListenToVerses(track, range) }) { Text(stringResource(R.string.listen_again_verses_go)) } },
            dismissButton = { TextButton(onClick = { again = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (removing) {
        AlertDialog(
            onDismissRequest = { removing = false },
            title = { Text(stringResource(R.string.remove_playlist)) },
            text = { Text(stringResource(R.string.remove_playlist_body)) },
            confirmButton = { TextButton(onClick = { removing = false; onRemove() }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton(onClick = { removing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * One recording, laid out like a surah in the Quran tab: its surah's number, with the mark
 * under it for where its recitation stands (the bars of sound, the work in its ring, an
 * hourglass or the picture of what it waits for); the surah's name in calligraphy; under
 * that the recording's own title and how long it is; then what can be done with it. Only
 * what went wrong is put in words.
 */
@Composable
private fun RecordingRow(
    track: Track,
    status: Status?,
    onOpen: () -> Unit,
    onGet: () -> Unit,
    onCancel: () -> Unit,
    onPickSurah: () -> Unit,
    onForget: () -> Unit,
    onListenAgain: () -> Unit,
    onListenToVerses: () -> Unit,
    canPickSurah: Boolean = true,
    reading: ReadingOf? = null,
    onPickReading: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val surah = surahOf(track.surah)
    val work = (status as? Status.Working)?.on(track.id)
    val listening = work != null || track.wanted
    // What a recording in the queue is really waiting for, so it never looks stuck: that
    // thing's own picture, where it isn't simply the recording's turn. The words for it are the short ones.
    val waitsFor: Status? = if (work != null || !track.wanted) null else status.takeIf {
        // The speech model or the engine, which every recording waits for, being fetched; or a state of waiting.
        (it is Status.Working && it.progress.trackId == null) || it == Status.Paused || it == Status.WaitingForNetwork || it == Status.Refused
    }
    val waitsSays = when (waitsFor) {
        null -> null
        Status.Paused -> stringResource(R.string.paused)
        Status.WaitingForNetwork -> stringResource(R.string.status_waiting)
        Status.Refused -> stringResource(R.string.status_refused_short)
        else -> waitsFor.says()
    }
    val mismatch = track.ready && track.clarity < app.recitation.core.Timings.GOOD_ENOUGH
    val wrong = track.error != null || surah == null || (mismatch && !listening)
    // Tapping a recording opens its surah: to play along if it is ready, otherwise just to read.
    Card(Modifier.fillMaxWidth().clickable(enabled = surah != null, onClick = onOpen), shape = RoundedCornerShape(Corner.large), colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)) {
    Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        // Its number, with the mark of where its recitation stands, on a tile in the colour of how it stands.
        Box(
            Modifier.size(width = 46.dp, height = 52.dp).clip(RoundedCornerShape(Corner.medium))
                .background(if (wrong) colors.errorContainer else if (track.canPlay) colors.primaryContainer else colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (surah != null) {
                SurahNumber(
                    surah.number, recitation = track.canPlay, heard = track.ready,
                    // A ready one waiting to be listened to again by itself isn't shown as waiting: nothing about it is.
                    queued = track.wanted && !track.ready && work == null && waitsFor == null,
                    working = work?.picture() ?: waitsFor?.picture(), workSays = work?.says() ?: waitsSays,
                )
            } else {
                // Which surah it is isn't known: nothing can be done with it until that is said.
                Icon(AppIcons.Warning, null, Modifier.size(22.dp), tint = colors.onErrorContainer)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (surah != null) {
                SurahTitle(surah, 26.sp, if (track.canPlay) colors.primary else colors.onSurface)
            } else {
                Text(
                    stringResource(R.string.choose_surah), Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onPickSurah),
                    style = MaterialTheme.typography.titleMedium, color = colors.error,
                )
            }
            Text(track.title, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // How it stands, in a word or two.
                when {
                    track.error != null || surah == null -> {}
                    mismatch && !listening -> {}
                    // What is being done to it is said in full on the card at the top: here, its picture and how far it has got.
                    work != null -> Pill(work.picture().icon, stringResource(R.string.percent, (work.progress.fraction * 100).toInt()), colors.onPrimaryContainer, colors.primaryContainer, says = work.says())
                    waitsSays != null -> Pill(AppIcons.Hourglass, waitsSays, colors.onSurfaceVariant, colors.surfaceContainerHighest, Modifier.weight(1f, fill = false))
                    track.wanted && !track.ready -> Pill(AppIcons.Hourglass, stringResource(R.string.state_waiting), colors.onSurfaceVariant, colors.surfaceContainerHighest)
                    track.ready -> Pill(AppIcons.Sound, stringResource(R.string.state_ready), colors.onPrimaryContainer, colors.primaryContainer)
                    track.canPlay -> Pill(AppIcons.SoundPart, stringResource(R.string.state_playable), colors.onPrimaryContainer, colors.primaryContainer)
                }
                Text(clock((track.seconds * 1000).toInt()), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1, softWrap = false)
                // Its reading, where it isn't Hafs's: named if it is known, or said to sound like another.
                if (reading != null && !reading.hafs) {
                    val says = reading.riwaya?.let { readingName(it) } ?: stringResource(R.string.reading_by_sound)
                    Pill(AppIcons.Book, reading.riwaya?.let { if (LocalConfiguration.current.locales[0].language == "ar") it.arabic else it.latin } ?: stringResource(R.string.reading_by_sound_short), colors.onSecondaryContainer, colors.secondaryContainer, Modifier.testTag("reading"), says = says)
                }
                // How the listening compares with playing the recording.
                if (work != null && work.progress.speed > 0f) Text(times(work.progress.speed), style = MaterialTheme.typography.labelMedium, color = colors.primary, maxLines = 1, softWrap = false)
            }
            // What went wrong is said in full.
            val wrongSays = track.error ?: if (mismatch && !listening) stringResource(R.string.mismatch_short) else null
            if (wrongSays != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(AppIcons.Warning, null, Modifier.size(16.dp), tint = colors.error)
                Text(wrongSays, style = MaterialTheme.typography.bodySmall, color = colors.error)
            }
            // Its sound is here, so the button at the row's end plays it: trying the listening again is asked for here, in words.
            if (stuck(track) && !listening) ThemeButton(stringResource(R.string.try_again), onGet, Modifier.testTag("try-again"), icon = AppIcons.Retry)
        }
        Spacer(Modifier.width(6.dp))
        when {
            // It can be played as soon as its sound is here: it is listened to as it plays. (Cancel moves to the menu.)
            track.ready || track.canPlay -> RoundAction(AppIcons.Play, stringResource(R.string.play), colors.primary, colors.onPrimary, 40.dp, onClick = onOpen)
            listening -> RoundAction(AppIcons.Close, stringResource(R.string.cancel), colors.surfaceContainerHighest, colors.onSurfaceVariant, 40.dp, onClick = onCancel)
            track.error != null -> RoundAction(AppIcons.Retry, stringResource(R.string.try_again), colors.surfaceContainerHighest, colors.primary, 40.dp, enabled = surah != null, onClick = onGet)
            else -> RoundAction(AppIcons.Download, stringResource(R.string.get), colors.surfaceContainerHighest, if (surah != null) colors.primary else colors.outline, 40.dp, enabled = surah != null, onClick = onGet)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more), tint = colors.onSurfaceVariant) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (listening && track.canPlay) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.stop_listening)) }, onClick = { menu = false; onCancel() })
                }
                if (canPickSurah) DropdownMenuItem(text = { Text(stringResource(R.string.choose_surah)) }, onClick = { menu = false; onPickSurah() })
                // What the model heard isn't kept once the words are placed, so placing them better means hearing it again.
                if (track.ready) DropdownMenuItem(text = { Text(stringResource(R.string.listen_again)) }, onClick = { menu = false; onListenAgain() })
                // (Not some verses of the adhkar: which is said where isn't known verse by verse.)
                if (track.ready && surah != null) DropdownMenuItem(text = { Text(stringResource(R.string.listen_again_verses)) }, onClick = { menu = false; onListenToVerses() })
                // Which reading it is in: said by hand where the title doesn't, or says it wrongly. (The adhkar are in none.)
                if (onPickReading != null) DropdownMenuItem(text = { Text(stringResource(R.string.reading_choose)) }, onClick = { menu = false; onPickReading() })
                DropdownMenuItem(text = { Text(stringResource(R.string.forget)) }, onClick = { menu = false; onForget() })
            }
        }
    }
    }
}

/** A reading by its transmitter and the reader he transmits from: "ورش عن نافع", "Warsh from Nafiʿ". */
@Composable
fun readingName(riwaya: Riwaya): String =
    if (LocalConfiguration.current.locales[0].language == "ar") stringResource(R.string.reading_name, riwaya.arabic, riwaya.imam)
    else stringResource(R.string.reading_name, riwaya.latin, riwaya.imamLatin)

/**
 * The readings to choose a recording's from: not stated first (it is then told by its
 * title or its sound, and failing those taken for Hafs), then the twenty, two to a
 * reader. [current] is the one said by hand, if any.
 */
@Composable
fun RiwayaList(current: Riwaya?, onPick: (Riwaya?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(Modifier.height(420.dp).testTag("readings")) {
        items(listOf<Riwaya?>(null) + Riwaya.entries) { riwaya ->
            val here = riwaya == current
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.medium)).selectable(selected = here, role = Role.RadioButton) { onPick(riwaya) }
                    .background(if (here) colors.primaryContainer else Color.Transparent).padding(horizontal = 12.dp, vertical = 12.dp).testTag("reading-${riwaya?.key ?: "unstated"}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (riwaya == null) stringResource(R.string.reading_unstated) else readingName(riwaya), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge, color = if (here) colors.onPrimaryContainer else colors.onSurface,
                )
                if (here) Icon(AppIcons.Check, null, Modifier.size(20.dp), tint = colors.onPrimaryContainer)
            }
        }
    }
}

/** Which of a playlist's recordings are on show. */
private enum class Shown(val label: Int, val icon: ImageVector?) {
    ALL(R.string.shown_all, null), READY(R.string.shown_ready, AppIcons.Sound), WAITING(R.string.shown_waiting, AppIcons.Hourglass), WRONG(R.string.shown_wrong, AppIcons.Warning);

    fun holds(track: Track): Boolean = when (this) {
        ALL -> true
        READY -> track.ready && track.error == null && track.clarity >= app.recitation.core.Timings.GOOD_ENOUGH
        WAITING -> track.wanted && !track.ready && track.error == null
        WRONG -> track.error != null || track.surah <= 0 || (track.ready && track.clarity < app.recitation.core.Timings.GOOD_ENOUGH)
    }
}

/**
 * All 114 surahs: to say which one a recording is, or to go to another from the one that
 * is open ([current], which the list opens at and marks).
 */
@Composable
fun SurahPicker(onPick: (Int) -> Unit, onDismiss: () -> Unit, current: Int = 0, onRecite: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    SheetDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_surah)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // In place of looking a surah up: a verse is recited, and the app goes to it.
            if (onRecite != null) ThemeButton(stringResource(R.string.find_by_reciting), onRecite, Modifier.fillMaxWidth().testTag("find-by-reciting"), icon = AppIcons.Mic, filled = true)
            LazyColumn(Modifier.height(if (onRecite != null) 370.dp else 420.dp), state = rememberLazyListState(initialFirstVisibleItemIndex = (current - 3).coerceAtLeast(0))) {
                items(SURAHS) { surah ->
                    val here = surah.number == current
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.small)).background(if (here) colors.primary.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onPick(surah.number) }.padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${surah.number}", Modifier.width(40.dp), color = if (here) colors.primary else colors.onSurfaceVariant)
                        SurahTitle(surah, 24.sp, if (here) colors.primary else colors.onSurface, Modifier.weight(1f))
                        Text(surah.latin, color = if (here) colors.primary else colors.onSurface)
                    }
                }
            }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
