package app.recitation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import app.recitation.AppModel
import app.recitation.R
import app.recitation.core.SURAHS
import app.recitation.core.Surah
import app.recitation.core.surahOf
import app.recitation.data.Pack
import app.recitation.data.Settings
import app.recitation.data.Verse
import app.recitation.data.VerseRef
import app.recitation.data.explainedFrom
import kotlinx.coroutines.launch

/** Where an explainer's text of the surah stands: on its way, not to be had, or here, a verse each. */
sealed interface Explaining {
    data object Fetching : Explaining
    data object Failed : Explaining
    class Here(val texts: List<String>) : Explaining
}

/** What the page is a list of. [verse] is counted from 1; [key] tells one from another as the list changes. */
private sealed class Line(val verse: Int, val key: String) {
    /** The way to add an explainer, and what to do where there is none. */
    data object Top : Line(1, "top")

    /** A verse: its number, its words and its translation. */
    class Card(verse: Int) : Line(verse, "v$verse")

    /** An explainer's name under a verse, with the start of what it says, or all it has to say of where it stands. */
    class Said(verse: Int, val pack: Pack) : Line(verse, "s$verse-${pack.key}")

    /** A passage of an explainer's text that has been opened out. */
    class Part(verse: Int, val pack: Pack, val at: Int, val passage: Passage) : Line(verse, "p$verse-${pack.key}-$at")

    /** The foot of a text that has been opened out: the way to close it. */
    class Foot(verse: Int, val pack: Pack) : Line(verse, "f$verse-${pack.key}")
}

/** How much of an explainer's markup is read for the few lines shown before "Read all": the start of it, cut where a tag begins. */
private const val PREVIEW_MARKUP = 2_400

/** How many lines of an explainer stand under a verse until it is opened out. */
private const val PREVIEW_LINES = 5

/** How large what the explainers say is written, as a multiple of the usual size: the verses over them stay as they are. */
private val LocalReadingScale = compositionLocalOf { 1f }

/**
 * The page of explanations: the surah's verses one under another, each with what every
 * chosen explainer says of it under it, the explainers in the order they were chosen.
 * It opens at [start] (counted from 1) and is scrolled through to the verses before and
 * after. Under a verse an explainer shows its first lines; "Read all" opens the whole of
 * it out in place, a passage to a row. A verse explained together with earlier ones says
 * which verse its explanation stands under, and a tap goes there. The bar says which
 * verse the page is at, and, inside a text that has been opened out, whose text it is.
 *
 * Under the bar a row says whose explanations these are. With two explainers or more it
 * is a chip for all of them and a chip for each: one chosen alone leaves only its words
 * under every verse, until all are asked for again or the page is left. At the row's end
 * is the size the explanations are written at, [scale], which [onScale] changes.
 *
 * [state] is where each explainer's text of this surah stands; [onAdd] opens the list of
 * explainers, to add one or take one off; [onRetry] asks again for one that couldn't be
 * fetched. [onOpen] goes back to the surah at a verse, and [onPlay], where the surah's
 * recitation is in the player, recites from one. [bottom] is the bar of what is reciting.
 */
@Composable
fun ExplanationContent(
    surah: Surah,
    verses: List<Verse>,
    start: Int,
    explainers: List<Pack>,
    state: (Pack) -> Explaining,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onRetry: (Pack) -> Unit,
    onOpen: (verse: Int) -> Unit,
    onPlay: ((verse: Int) -> Unit)? = null,
    bottom: (@Composable () -> Unit)? = null,
    scale: Float = 1f,
    onScale: (Float) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    // The texts opened out, each as its passages: read in full only when asked for.
    val opened = remember { mutableStateMapOf<String, List<Passage>>() }
    // The one explainer read alone, by its key, or none of them for all: forgotten when that one is taken off the list.
    var only by rememberSaveable { mutableStateOf<String?>(null) }
    val alone = explainers.firstOrNull { it.key == only }
    val shown = if (alone == null) explainers else listOf(alone)
    val lines = remember(verses.size, shown, opened.toMap()) {
        buildList {
            add(Line.Top)
            for (verse in 1..verses.size) {
                add(Line.Card(verse))
                for (pack in shown) {
                    val said = Line.Said(verse, pack)
                    add(said)
                    opened[said.key]?.let { passages ->
                        passages.forEachIndexed { at, passage -> add(Line.Part(verse, pack, at, passage)) }
                        add(Line.Foot(verse, pack))
                    }
                }
            }
        }
    }
    fun rowOf(verse: Int) = lines.indexOfFirst { it is Line.Card && it.verse == verse }.coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (start <= 1) 0 else rowOf(start))
    val scope = rememberCoroutineScope()
    // The verse the page is at: the one whose rows are at the top of it.
    val at by remember(lines) { derivedStateOf { lines.getOrNull(list.firstVisibleItemIndex)?.verse ?: 1 } }
    // Whose words they are, while the page is inside an explanation that has been opened out and its name has gone off the top.
    val within by remember(lines) {
        derivedStateOf {
            when (val line = lines.getOrNull(list.firstVisibleItemIndex)) {
                is Line.Part -> line.pack
                is Line.Foot -> line.pack
                else -> null
            }
        }
    }
    // Where to stand once an explainer's rows have gone from under the page: the verse they were under.
    var anchor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(alone?.key) {
        anchor?.let { list.scrollToItem(rowOf(it)) }
        anchor = null
    }
    fun choose(key: String?) {
        val top = lines.getOrNull(list.firstVisibleItemIndex)
        val whose = when (top) {
            is Line.Said -> top.pack
            is Line.Part -> top.pack
            is Line.Foot -> top.pack
            else -> null
        }
        if (key != null && whose != null && whose.key != key) anchor = top?.verse
        only = key
    }
    var going by remember { mutableStateOf(false) }
    val name = surahName(surah)
    // In the bar, the one name the phone's language reads.
    val short = if (LocalConfiguration.current.locales[0].language == "ar") surah.arabic else surah.latin

    Surface(Modifier.fillMaxSize().testTag("explanation-page"), color = colors.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            Banner {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                    Column(Modifier.weight(1f).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(within?.name ?: stringResource(R.string.explanation_title), Modifier.semantics { heading() }.testTag("explanation-title"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // Which verse the page is at: a tap goes to another.
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.verse_go_title)) { going = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp).testTag("explanation-at"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.verse_place, short, at, verses.size), style = MaterialTheme.typography.bodySmall, color = LocalBanner.current.quiet, maxLines = 1)
                            Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp), tint = LocalBanner.current.quiet)
                        }
                    }
                    IconButton(onClick = onAdd, Modifier.testTag("explanation-explainers")) { Icon(AppIcons.Add, stringResource(R.string.explanation_add)) }
                }
            }
            if (explainers.isNotEmpty()) Explainers(explainers, alone, { choose(it) }, scale, onScale)
            CompositionLocalProvider(LocalReadingScale provides scale) {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().testTag("explanations"), state = list,
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 12.dp,
                        bottom = 24.dp + if (bottom == null) WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp,
                    ),
                ) {
                    items(lines, key = { it.key }) { line ->
                        when (line) {
                            // With none chosen the page says so and offers to add one. Once one is, the plus in the bar is the way to
                            // another, and the page begins with the verse.
                            Line.Top -> if (explainers.isEmpty()) Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.exegesis_none), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                Row(
                                    Modifier.clip(RoundedCornerShape(50)).background(colors.primary.copy(alpha = 0.1f)).clickable(role = Role.Button, onClick = onAdd)
                                        .padding(horizontal = 12.dp, vertical = 6.dp).testTag("explanation-add"),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(AppIcons.Add, null, Modifier.size(16.dp), tint = colors.primary)
                                    Text(stringResource(R.string.explanation_add), style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
                                }
                            }
                            is Line.Card -> VerseCard(line.verse, verses[line.verse - 1], onOpen, onPlay)
                            is Line.Said -> {
                                val standing = state(line.pack)
                                val from = (standing as? Explaining.Here)?.let { explainedFrom(it.texts, line.verse) } ?: line.verse
                                val text = (standing as? Explaining.Here)?.texts?.getOrNull(line.verse - 1).orEmpty()
                                Said(
                                    line.pack, standing, text, from.takeIf { it != line.verse }, open = line.key in opened,
                                    onOpen = { opened[line.key] = passages(text) },
                                    onClose = { opened.remove(line.key) },
                                    onRetry = { onRetry(line.pack) },
                                    onFrom = { scope.launch { list.animateScrollToItem(rowOf(from)) } },
                                )
                            }
                            is Line.Part -> Box(Modifier.tied()) { InItsLanguage(line.pack) { PassageText(line.passage, Modifier.padding(top = 8.dp)) } }
                            is Line.Foot -> Box(Modifier.fillMaxWidth().tied()) {
                                Link(stringResource(R.string.explanation_less), Icons.Filled.KeyboardArrowUp, "explanation-less") {
                                    val said = Line.Said(line.verse, line.pack).key
                                    opened.remove(said)
                                    // Back to where it began, which the rows that go would otherwise leave the page far from.
                                    scope.launch { list.scrollToItem(lines.indexOfFirst { it.key == said }.coerceAtLeast(0)) }
                                }
                            }
                        }
                    }
                }
            }
            if (bottom != null) BottomBand { bottom() }
        }
    }
    if (going) {
        VerseNavigatorDialog(
            name, verses.size, at - 1, emptyMap(), emptySet(),
            onGo = { verse -> going = false; scope.launch { list.scrollToItem(rowOf(verse + 1)) } },
            onDismiss = { going = false },
        )
    }
}

/** A verse on the page of explanations: its number, the ways to it in the surah, its words and its translation. */
@Composable
private fun VerseCard(number: Int, verse: Verse, onOpen: (Int) -> Unit, onPlay: ((Int) -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(Corner.large)).background(colors.surfaceVariant.copy(alpha = 0.5f))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 10.dp).testTag("explanation-verse"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                // In the figures the phone's language counts in, as the bar's are.
                Text(String.format(LocalConfiguration.current.locales[0], "%d", number), style = MaterialTheme.typography.labelMedium, color = colors.onPrimary, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            if (onPlay != null) IconButton(onClick = { onPlay(number) }) { Icon(AppIcons.Play, stringResource(R.string.explanation_recite, number), Modifier.size(20.dp), tint = colors.primary) }
            IconButton(onClick = { onOpen(number) }) { Icon(AppIcons.Book, stringResource(R.string.explanation_in_surah, number), Modifier.size(20.dp), tint = colors.primary) }
        }
        // Arabic runs from the right, whatever the phone's language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                verse.words.joinToString(" ") { it.madinah }, Modifier.fillMaxWidth().padding(end = 8.dp),
                fontFamily = MadinahFont, fontSize = 22.sp, lineHeight = 40.sp, color = colors.onSurface,
            )
        }
        if (verse.translation.isNotEmpty()) {
            Text(
                verse.translation, Modifier.fillMaxWidth().padding(end = 8.dp, top = 2.dp),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), color = colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * An explainer under a verse: its name, and under that where it stands: being fetched,
 * not to be had (a tap asks again), nothing on this verse, with an earlier verse ([from]),
 * or the first lines of what it says, with the way to read it all. While it is opened
 * out ([open]) only its name stands here: its passages follow as rows of their own.
 */
@Composable
private fun Said(
    pack: Pack, standing: Explaining, text: String, from: Int?, open: Boolean,
    onOpen: () -> Unit, onClose: () -> Unit, onRetry: () -> Unit, onFrom: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // The start of it, for the few lines shown: a long explanation isn't read through for those.
    val cut = text.length > PREVIEW_MARKUP
    val start = remember(text) { passages(if (cut) text.substring(0, text.lastIndexOf('<', PREVIEW_MARKUP).takeIf { it > 0 } ?: PREVIEW_MARKUP) else text) }
    val whole = standing is Explaining.Here && from == null && start.isNotEmpty()
    var more by remember(text) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().tied(from = 12.dp).padding(top = 8.dp).testTag("explanation-said")) {
        Row(
            Modifier.fillMaxWidth().then(if (whole && (open || cut || more)) Modifier.clip(RoundedCornerShape(Corner.medium)).clickable(role = Role.Button, onClick = if (open) onClose else onOpen) else Modifier)
                .padding(vertical = 4.dp).testTag("explanation-name"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Exegesis, null, Modifier.size(18.dp), tint = colors.primary)
            Spacer(Modifier.width(6.dp))
            Text(pack.name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (open) Icon(Icons.Filled.KeyboardArrowUp, null, Modifier.size(20.dp), tint = colors.primary)
        }
        when {
            standing is Explaining.Fetching -> Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkIcon(Picture(AppIcons.Exegesis, AppIcons.Download), stringResource(R.string.exegesis_fetching), size = 28.dp)
                Text(stringResource(R.string.exegesis_fetching), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            standing is Explaining.Failed -> Text(
                stringResource(R.string.explanation_failed),
                Modifier.clip(RoundedCornerShape(Corner.medium)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.try_again), onClick = onRetry).padding(vertical = 6.dp).testTag("explanation-failed"),
                style = MaterialTheme.typography.bodyMedium, color = colors.error,
            )
            from != null -> Text(
                stringResource(R.string.exegesis_with, from),
                Modifier.clip(RoundedCornerShape(Corner.medium)).clickable(role = Role.Button, onClick = onFrom).padding(vertical = 6.dp).testTag("explanation-with"),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
            start.isEmpty() -> Text(stringResource(R.string.exegesis_empty), Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            !open -> {
                InItsLanguage(pack) {
                    Text(
                        buildAnnotatedString {
                            start.forEachIndexed { i, passage ->
                                if (i > 0) append('\n')
                                // The explainer's own headings are its words, not the app's: in ink and heavier, where the app's own names are in its colour.
                                if (passage.heading) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(passage.text) } else append(passage.text)
                            }
                        },
                        Modifier.fillMaxWidth().testTag("explanation-start"), style = readingStyle(), color = colors.onSurface,
                        maxLines = PREVIEW_LINES, overflow = TextOverflow.Ellipsis, onTextLayout = { more = it.hasVisualOverflow },
                    )
                }
                // Only where there is more than stands here.
                if (cut || more) Link(stringResource(R.string.explanation_all), Icons.Filled.KeyboardArrowDown, "explanation-all", onOpen)
            }
        }
    }
}

/** An explainer's own words read the way its language does, whatever the phone's. */
@Composable
private fun InItsLanguage(pack: Pack, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides if (pack.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, content = content)

@Composable
private fun PassageText(passage: Passage, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        passage.text, modifier.fillMaxWidth().then(if (passage.heading) Modifier.semantics { heading() } else Modifier).testTag("explanation-passage"),
        style = if (passage.heading) MaterialTheme.typography.titleMedium.sized() else readingStyle(),
        color = colors.onSurface,
    )
}

/** What an explainer says is read at length: the body's size, with its letters as close as the font sets them, not spread. */
@Composable
private fun readingStyle() = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp).sized()

/** A style of the explainers' words at the size chosen for them, its lines as far apart for their size as they were. */
@Composable
private fun androidx.compose.ui.text.TextStyle.sized(): androidx.compose.ui.text.TextStyle {
    val scale = LocalReadingScale.current
    return if (scale == 1f) this else copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
}

/**
 * The row under the bar: whose explanations stand under the verses, and how large they are written. With two
 * explainers or more it is a chip for all of them, with how many they are, and a chip for each by its name, the
 * one chosen filled; with one it is that one's name, with nothing to choose. The letters at the row's end open
 * the sizes: smaller, the size, larger.
 */
@Composable
private fun Explainers(explainers: List<Pack>, alone: Pack?, onOnly: (String?) -> Unit, scale: Float, onScale: (Float) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var sizing by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp).testTag("explanation-whose"), verticalAlignment = Alignment.CenterVertically) {
        if (explainers.size == 1) {
            Text(
                explainers[0].name, Modifier.weight(1f).testTag("explanation-one"),
                style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(
                stringResource(R.string.explanation_everyone, explainers.size), stringResource(R.string.explanation_everyone_says, explainers.size),
                alone == null, "explanation-chip-all",
            ) { onOnly(null) }
            for (pack in explainers) {
                Chip(shortName(pack), stringResource(R.string.explanation_only_says, pack.name), pack.key == alone?.key, "explanation-chip-${pack.key}") { onOnly(pack.key) }
            }
        }
        Box {
            IconButton(onClick = { sizing = true }, Modifier.testTag("explanation-size")) {
                Icon(AppIcons.TextSize, stringResource(R.string.explanation_size), tint = colors.onSurfaceVariant)
            }
            DropdownMenu(expanded = sizing, onDismissRequest = { sizing = false }) { TextSizeControls(scale, onScale) }
        }
    }
}

/** An explainer's name as its chip has it: without what follows it in brackets, which the name under each verse still has. */
internal fun shortName(pack: Pack): String = pack.name.substringBefore(" (").substringBefore("(").trim().ifEmpty { pack.name }

/** One of the row's chips, as the surahs' filters are drawn: filled when it is the one chosen, a line round it when not. */
@Composable
private fun Chip(words: String, says: String, chosen: Boolean, tag: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        words,
        Modifier.clip(CircleShape)
            .then(if (chosen) Modifier.background(colors.primary) else Modifier.border(1.2.dp, colors.outlineVariant, CircleShape))
            .clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp).testTag(tag)
            .semantics { contentDescription = says; selected = chosen },
        style = MaterialTheme.typography.labelLarge, maxLines = 1, color = if (chosen) colors.onPrimary else colors.onSurface,
    )
}

/**
 * Ties what is said of a verse to the verse above it: a thin rule down the side the lines begin at, and the words
 * set in from it. The rule runs the whole height of the row, so rows one under another make one rule; [from] leaves
 * the top of a row bare, which parts one explainer from the one before.
 */
@Composable
private fun Modifier.tied(from: Dp = 0.dp): Modifier {
    val rule = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    return drawBehind {
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - 1.dp.toPx() else 1.dp.toPx()
        drawLine(rule, Offset(x, from.toPx()), Offset(x, size.height), strokeWidth = 2.dp.toPx())
    }.padding(start = 14.dp)
}

/** A few words to tap, with where they lead drawn after them: a button with a line round it, the height of a line of the text it opens. */
@Composable
private fun Link(words: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tag: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(top = 8.dp, bottom = 2.dp).clip(RoundedCornerShape(50)).border(1.2.dp, colors.outlineVariant, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(words, style = MaterialTheme.typography.labelLarge, color = colors.primary)
        Icon(icon, null, Modifier.size(18.dp), tint = colors.primary)
    }
}

/**
 * The page of explanations over the surah being read, which stays as it was underneath:
 * every chosen explainer's text of the surah is read from the phone, or fetched this
 * minute where it isn't there, each by itself, so that those that are here can be read
 * while another is on its way.
 */
@Composable
fun ExplanationPage(
    verse: VerseRef, verses: List<Verse>, model: AppModel, onChoose: () -> Unit, onBack: () -> Unit, onOpen: (Int) -> Unit,
    onPlay: ((Int) -> Unit)?, bottom: (@Composable () -> Unit)?,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    // The size is the reader's choice for this page, kept from one opening of it to the next.
    var scale by remember { mutableFloatStateOf(Settings.explanationScale(context)) }
    val explainers = model.explainers
    val states = remember(verse.surah) { mutableStateMapOf<String, Explaining>() }
    // Asked for again: a number that goes up by one.
    val tries = remember { mutableStateMapOf<String, Int>() }
    for (pack in explainers) {
        key(pack.key) {
            LaunchedEffect(verse.surah, tries[pack.key] ?: 0) {
                if (states[pack.key] !is Explaining.Here) {
                    states[pack.key] = Explaining.Fetching
                    states[pack.key] = model.explanations(pack, verse.surah)?.let { Explaining.Here(it) } ?: Explaining.Failed
                }
            }
        }
    }
    ExplanationContent(
        surahOf(verse.surah) ?: SURAHS[0], verses, verse.verse, explainers,
        state = { states[it.key] ?: Explaining.Fetching },
        onBack = onBack, onAdd = onChoose,
        onRetry = { tries[it.key] = (tries[it.key] ?: 0) + 1 },
        onOpen = onOpen, onPlay = onPlay, bottom = bottom,
        scale = scale, onScale = { scale = it; Settings.setExplanationScale(context, it) },
    )
}
