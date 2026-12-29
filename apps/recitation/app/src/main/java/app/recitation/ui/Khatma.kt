package app.recitation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.recitation.R
import app.recitation.core.SURAHS
import app.recitation.core.Surah
import app.recitation.data.Completing
import app.recitation.data.Khatma
import app.recitation.data.Listening
import app.recitation.data.SurahProgress
import app.recitation.data.VerseRef
import app.recitation.core.surahOf
import androidx.compose.ui.text.style.TextOverflow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * A surah's own marks, and the khatma they belong to.
 *
 * What the app has done with a surah (its recitation downloaded, listened through, lined
 * up) is said by its number and the bars under it. What the reader has done with it is
 * said by a mark of its own, at the far end of its row: a flower of two rings, read as a
 * chart that goes round is. The outer ring is the listening: eight petals that turn gold
 * from the top round, clockwise, as far as the surah's verses have been heard, all eight
 * when all have. The inner ring is the completing: an arc that grows the same way as the
 * surah is recited to the phone, and closes into a ring with the calligrapher's dot in it
 * once every verse has been recited, or the reader has marked the surah completed by
 * hand. A surah nothing has been done with has no mark at all. (In 1.118 the mark was the
 * eight-pointed star, filling from its foot, with a ring and a dot at its heart.)
 *
 * The marks are of the khatma the reader is in. Starting a new one clears them all.
 */

/** The reader's mark on a surah, [size] across: nothing at all until something has been done with it, unless [always], which draws it empty. */
@Composable
fun SurahMark(progress: SurahProgress, modifier: Modifier = Modifier, size: Dp = 22.dp, always: Boolean = false) {
    val gold = gilding()
    // What isn't gold yet is to be seen, but quietly: the outline's colour, thinned.
    val faint = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    Canvas(modifier.size(size)) { surahMark(this.size.width / 2, this.size.height / 2, this.size.minDimension / 2, progress, gold, faint, always) }
}

/**
 * The mark itself, its petals reaching [r] from ([cx], [cy]): what isn't gold yet is drawn
 * in [faint] line. A surah heard in part never looks whole: its gold stops short of the turn.
 */
internal fun DrawScope.surahMark(cx: Float, cy: Float, r: Float, progress: SurahProgress, gold: Color, faint: Color, always: Boolean = false) {
    if (!progress.begun && !always) return
    // The outer ring: eight petals, gold round from the top as far as the listening has got.
    val petals = Path().apply { for (k in 0 until 8) addPath(petalOf(cx, cy, k * 45f, r * 0.56f, r, 0.74f)) }
    val line = maxOf(1.dp.toPx(), r * 0.085f)
    drawPath(petals, faint, style = Stroke(line, join = StrokeJoin.Round))
    if (progress.heardAny) {
        val share = if (progress.heardWhole) 1f else progress.heardShare.coerceIn(0.04f, 0.94f)
        clipPath(turn(cx, cy, r * 1.2f, share)) {
            drawPath(petals, gold)
            drawPath(petals, gold, style = Stroke(line, join = StrokeJoin.Round))
        }
    }
    // The inner ring: an arc for the reciting, which closes with the dot in it when the surah is completed.
    val ring = r * 0.36f
    val width = maxOf(1.4.dp.toPx(), r * 0.13f)
    drawCircle(faint, ring, Offset(cx, cy), style = Stroke(width * 0.6f))
    when (progress.completing) {
        Completing.NONE -> {}
        Completing.BEGUN -> drawArc(
            gold, -90f, 360f * progress.saidShare.coerceIn(0.06f, 0.92f), false, Offset(cx - ring, cy - ring), Size(ring * 2, ring * 2),
            style = Stroke(width, cap = StrokeCap.Round),
        )
        Completing.WHOLE -> {
            drawCircle(gold, ring, Offset(cx, cy), style = Stroke(width))
            val dot = r * 0.15f
            drawPath(Path().apply { moveTo(cx, cy - dot); lineTo(cx + dot, cy); lineTo(cx, cy + dot); lineTo(cx - dot, cy); close() }, gold)
        }
    }
}

/** The part of a circle of [reach] round ([cx], [cy]) from straight up round to [share] of a turn, clockwise. */
private fun turn(cx: Float, cy: Float, reach: Float, share: Float): Path = Path().apply {
    if (share >= 1f) {
        addOval(Rect(cx - reach, cy - reach, cx + reach, cy + reach))
    } else {
        moveTo(cx, cy)
        lineTo(cx, cy - reach)
        arcTo(Rect(cx - reach, cy - reach, cx + reach, cy + reach), -90f, 360f * share, false)
        close()
    }
}

/** What a surah's mark says, in words, for one who can't see it: null where there is no mark. */
@Composable
fun markSays(progress: SurahProgress): String? {
    if (!progress.begun) return null
    val heard = when {
        progress.markedHeard -> stringResource(R.string.surah_marked_heard)
        progress.heardWhole -> stringResource(R.string.surah_heard_whole)
        progress.heard > 0 -> stringResource(R.string.surah_heard_of, progress.heard, progress.verses)
        else -> null
    }
    val completing = when (progress.completing) {
        Completing.WHOLE -> stringResource(R.string.filter_completed)
        Completing.BEGUN -> stringResource(R.string.surah_said_of, progress.said, progress.verses)
        Completing.NONE -> null
    }
    return listOfNotNull(heard, completing).joinToString(". ")
}

/**
 * The verses of one surah the reader has [heard] and [said] to the phone in this khatma, by
 * number from 1; [marked] where the surah was marked recited by hand and [markedHeard]
 * where it was marked heard, each of which counts every verse of it as that (as the
 * surah's own mark does).
 */
data class KhatmaVerses(val heard: Set<Int> = emptySet(), val said: Set<Int> = emptySet(), val marked: Boolean = false, val markedHeard: Boolean = false) {
    fun heard(verse: Int): Boolean = markedHeard || verse in heard
    fun said(verse: Int): Boolean = marked || verse in said
}

/** The same for [surah], out of all that has been listened to. */
fun Listening.verses(surah: Int): KhatmaVerses = KhatmaVerses(heard[surah].orEmpty(), said[surah].orEmpty(), surah in marked, surah in markedHeard)

/** The verses heard and recited of the surah on show: what its verses' numbers are dressed by. Empty where no surah is. */
val LocalKhatmaVerses = compositionLocalOf { KhatmaVerses() }

/** What the bough round a verse's number says of it, for one who cannot see it; null where nothing of it is gold. */
@Composable
fun wreathSays(heard: Boolean, said: Boolean): String? = when {
    heard && said -> stringResource(R.string.verse_heard_recited)
    heard -> stringResource(R.string.verse_heard)
    said -> stringResource(R.string.verse_recited)
    else -> null
}

/** How wide the marks of the legend stand, so that its lines begin together: the width of a verse's bough there. */
private val LEGEND_MARK = 28.dp * 1.26f

/** Which surahs the list shows: all of them, or those at one place in the khatma. */
enum class SurahFilter(val label: Int) {
    ALL(R.string.filter_all), NOT_BEGUN(R.string.filter_not_begun), BEGUN(R.string.filter_begun), HEARD(R.string.filter_heard), COMPLETED(R.string.filter_completed);

    fun holds(progress: SurahProgress): Boolean = when (this) {
        ALL -> true
        NOT_BEGUN -> !progress.begun
        // On its way: something done with it, and neither heard to its end nor completed.
        BEGUN -> progress.begun && !progress.heardWhole && progress.completing != Completing.WHOLE
        HEARD -> progress.heardWhole
        COMPLETED -> progress.completing == Completing.WHOLE
    }
}

/**
 * The khatma on one line, at the head of the list of surahs: which it is, then a bar (the completed
 * part solid, the heard part lighter), then how many surahs have been heard to their end and how many
 * completed. A count of none is left out, and none of either is said in words. A tap goes to the whole
 * of it, on the Progress tab. It has no box of its own: the list under it is what the page is for.
 */
@Composable
fun KhatmaLine(listening: Listening, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val gold = gilding()
    val heard = listening.heardInFull().size
    val completed = listening.completed().size
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.small)).clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 48.dp).padding(start = 12.dp, end = 6.dp).testTag("khatma-line"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.khatma_n, listening.khatma), style = MaterialTheme.typography.titleSmall, maxLines = 1)
        val track = colors.surfaceContainerHighest
        Canvas(Modifier.weight(1f).height(6.dp)) {
            val rtl = layoutDirection == LayoutDirection.Rtl
            fun bar(share: Float, color: Color) {
                val w = size.width * share
                if (w > 0f) drawRoundRect(color, Offset(if (rtl) size.width - w else 0f, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            }
            bar(1f, track)
            bar(heard.toFloat() / SURAHS.size, gold.copy(alpha = 0.45f))
            bar(completed.toFloat() / SURAHS.size, gold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (listening.khatmaWhole) stringResource(R.string.khatma_whole_short) else khatmaCounts(heard, completed),
                style = MaterialTheme.typography.bodySmall, color = if (listening.khatmaWhole) gold else colors.onSurfaceVariant, maxLines = 1,
            )
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Icon(AppIcons.ChevronEnd, null, Modifier.padding(start = 2.dp).size(18.dp).graphicsLayer { scaleX = if (rtl) -1f else 1f }, tint = colors.onSurfaceVariant)
        }
    }
}

/**
 * The way to the last place listened to in this khatma ([place]: see [Listening.lastHeard]), on a line of its own under
 * the khatma's and as quiet as that one: what it is, which verse, by its surah and its number, and a chevron. A press
 * opens the surah there, with its recitation ready to go on from it.
 */
@Composable
fun LastHeard(place: VerseRef, onGo: () -> Unit, modifier: Modifier = Modifier) {
    val surah = surahOf(place.surah) ?: return
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // In Arabic the surah's name as it is written; elsewhere its Latin spelling, and both for a screen reader, as on the card for carrying on.
    val name = if (LocalConfiguration.current.locales[0].language == "ar") surah.arabic else surah.latin
    val says = stringResource(R.string.khatma_last_heard_at, surahName(surah), place.verse)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.small)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.khatma_go_last_heard), onClick = onGo)
            .heightIn(min = 48.dp).padding(start = 12.dp, end = 6.dp).testTag("khatma-last").clearAndSetSemantics { contentDescription = says },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Gold, as what the reader has done is.
        Icon(AppIcons.Ear, null, Modifier.size(18.dp), tint = gilding())
        Text(stringResource(R.string.khatma_last_heard), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
        Text(
            stringResource(R.string.continue_place, name, place.verse), Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Icon(AppIcons.ChevronEnd, null, Modifier.size(18.dp).graphicsLayer { scaleX = if (rtl) -1f else 1f }, tint = colors.onSurfaceVariant)
    }
}

/**
 * How many surahs of a khatma have been heard and how many completed, in words. A nought is not written as a figure:
 * beside the dot between the two counts an Arabic nought reads as one more dot, so a count of none is left out,
 * and none of either is said outright.
 */
@Composable
fun khatmaCounts(heard: Int, completed: Int): String = when {
    heard == 0 && completed == 0 -> stringResource(R.string.khatma_none)
    completed == 0 -> stringResource(R.string.khatma_heard_only, heard)
    heard == 0 -> stringResource(R.string.khatma_completed_only, completed)
    else -> stringResource(R.string.khatma_counts, heard, completed)
}

/**
 * The filters over the list of surahs, each with how many it holds: one row that scrolls sideways.
 * One that holds none says so by standing back, faint and with no figure; it can still be chosen.
 */
@Composable
fun SurahFilters(filter: SurahFilter, listening: Listening, onFilter: (SurahFilter) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val all = remember(listening) { SURAHS.map { listening.progress(it.number) } }
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (each in SurahFilter.entries) {
            val chosen = each == filter
            val holds = all.count(each::holds)
            val says = if (holds == 0) stringResource(each.label) else stringResource(R.string.filter_count, stringResource(each.label), holds)
            val none = stringResource(R.string.filter_holds_none)
            Text(
                says,
                Modifier.clip(CircleShape)
                    .then(if (chosen) Modifier.background(colors.primary) else Modifier.border(1.2.dp, colors.outlineVariant, CircleShape))
                    .clickable(role = Role.Tab) { onFilter(each) }.padding(horizontal = 14.dp, vertical = 8.dp).testTag("filter-${each.ordinal}")
                    .semantics { if (holds == 0) stateDescription = none },
                style = MaterialTheme.typography.labelLarge, maxLines = 1,
                color = when {
                    chosen -> colors.onPrimary
                    holds == 0 -> colors.outline
                    else -> colors.onSurface
                },
            )
        }
    }
}

/** What the marks mean: one line for each thing a mark can say. */
@Composable
fun MarkLegend(modifier: Modifier = Modifier) {
    val lines = listOf(
        SurahProgress(1, 0, 2) to R.string.legend_fills,
        SurahProgress(2, 0, 2) to R.string.legend_heard,
        // The reciting is the inner ring's alone: shown with no petal gold, as a surah recited and not heard is.
        SurahProgress(0, 1, 2) to R.string.legend_begun,
        SurahProgress(0, 2, 2) to R.string.legend_completed,
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((progress, says) in lines) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(LEGEND_MARK), contentAlignment = Alignment.Center) { SurahMark(progress, size = 18.dp) }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(says), style = MaterialTheme.typography.bodyMedium)
            }
        }
        // And what a verse's number wears on its page: here one heard and not yet recited.
        Row(Modifier.testTag("legend-verse"), verticalAlignment = Alignment.CenterVertically) {
            VerseNumber(7, heard = true, said = false, size = 28.dp, ground = Color.Transparent)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.legend_verse), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * What comes up at a long press on a surah: where the reader stands with it, marking it
 * by hand as heard (for one listened to away from the phone) or as recited (for one read
 * or recited away from it) or taking either mark off, clearing what is kept of it (asked
 * for twice, since it can't be put back), and what the marks mean. The two marks are
 * apart: a surah listened to in the car is not one recited.
 */
@Composable
fun SurahSheet(surah: Surah, progress: SurahProgress, onMarkHeard: (Boolean) -> Unit, onMark: (Boolean) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ground = colors.surfaceContainerLow
    var sure by remember { mutableStateOf(false) }
    SheetDialog(
        onDismissRequest = onDismiss, tag = "surah-sheet", padded = false,
        title = { Text(surahName(surah)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Where there is no mark yet, the flower as it is before anything is gold in it.
                    SurahMark(progress, size = 34.dp, always = true)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Share(
                            if (progress.markedHeard) stringResource(R.string.surah_marked_heard) else stringResource(R.string.surah_heard_of, progress.heard, progress.verses),
                            progress.heardShare,
                        )
                        Share(
                            if (progress.marked) stringResource(R.string.surah_marked) else stringResource(R.string.surah_said_of, progress.said, progress.verses),
                            if (progress.marked) 1f else if (progress.verses > 0) progress.said.toFloat() / progress.verses else 0f,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                // One heard to its end on the phone is heard by that, and one said in full to it is
                // completed by that: there is no mark by hand to put on or take off.
                if (!progress.heardWhole || progress.markedHeard) {
                    SheetRow(
                        if (progress.markedHeard) stringResource(R.string.unmark_heard) else stringResource(R.string.mark_heard),
                        if (progress.markedHeard) null else stringResource(R.string.mark_heard_note), "surah-mark-heard",
                        lead = { SurahMark(SurahProgress(2, 0, 2), size = 22.dp) },
                    ) { onMarkHeard(!progress.markedHeard) }
                }
                val whole = progress.completing == Completing.WHOLE
                if (!whole || progress.marked) {
                    SheetRow(
                        if (progress.marked) stringResource(R.string.unmark_completed) else stringResource(R.string.mark_completed),
                        if (progress.marked) null else stringResource(R.string.mark_completed_note), "surah-mark",
                        // What the mark gives and no more: the inner ring closed, the petals as they were.
                        lead = { SurahMark(SurahProgress(0, 2, 2), size = 22.dp) },
                    ) { onMark(!progress.marked) }
                }
                if (progress.begun) {
                    SheetRow(
                        if (sure) stringResource(R.string.clear_surah_sure) else stringResource(R.string.clear_surah), null, "surah-clear",
                        color = if (sure) colors.error else colors.onSurface,
                        lead = { Icon(AppIcons.Close, null, Modifier.size(20.dp), tint = if (sure) colors.error else colors.onSurfaceVariant) },
                    ) { if (sure) onClear() else sure = true }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                Text(stringResource(R.string.marks_mean), Modifier.padding(horizontal = 24.dp, vertical = 6.dp), style = MaterialTheme.typography.titleSmall, color = colors.primary)
                MarkLegend(Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun Share(says: String, share: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(says, style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(
            progress = { share.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
            color = gilding(), trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {},
        )
    }
}

@Composable
private fun SheetRow(title: String, note: String?, tag: String, color: Color = MaterialTheme.colorScheme.onSurface, lead: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) { lead() }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A day as the phone's language writes one in full: 7 December 2026. */
@Composable
private fun written(day: LocalDate): String = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(LocalConfiguration.current.locales[0]))

/**
 * The khatma as a card, on the Progress tab: which it is and when it began; how many
 * surahs have been heard to their end and how many completed; the 114 as their marks,
 * twelve to a row in the Quran's order from the side reading starts at (a surah nothing
 * has been done with is a point: in the app's colour if it has a recitation on the phone
 * ([has]), faint if not); what the marks mean; the way to a new khatma; and the ones before.
 */
@Composable
fun KhatmaCard(listening: Listening, has: Set<Int>, onNew: () -> Unit, modifier: Modifier = Modifier, lastHeard: VerseRef? = null, onLastHeard: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val gold = gilding()
    val ground = colors.surfaceContainerLow
    val heard = listening.heardInFull().size
    val completed = listening.completed().size
    val allVerses = SURAHS.sumOf { it.verses }
    Card(modifier.testTag("khatma"), colors = CardDefaults.cardColors(containerColor = ground)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.khatma_n, listening.khatma), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = colors.primary)
            listening.khatmaBegun?.let { Text(stringResource(R.string.khatma_begun, written(it)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            if (listening.khatmaWhole) Text(stringResource(R.string.khatma_whole, listening.khatma), style = MaterialTheme.typography.titleSmall, color = gold)
            Spacer(Modifier.height(4.dp))
            Share(stringResource(R.string.stats_surahs_heard, heard, SURAHS.size), heard.toFloat() / SURAHS.size)
            Share(stringResource(R.string.khatma_completed, completed, SURAHS.size), completed.toFloat() / SURAHS.size)
            val says = stringResource(R.string.stats_surahs_heard, heard, SURAHS.size)
            val dot = colors.primary
            val faint = colors.outlineVariant
            val unlit = colors.outline.copy(alpha = 0.6f)
            Canvas(Modifier.fillMaxWidth().padding(vertical = 10.dp).aspectRatio(12f / 10f).testTag("surah-stars").clearAndSetSemantics { contentDescription = says }) {
                val cell = size.width / 12
                val rtl = layoutDirection == LayoutDirection.Rtl
                for (surah in SURAHS) {
                    val column = (surah.number - 1) % 12
                    val x = (if (rtl) 11 - column else column) * cell + cell / 2
                    val y = ((surah.number - 1) / 12) * cell + cell / 2
                    val progress = listening.progress(surah.number)
                    if (progress.begun) surahMark(x, y, cell * 0.38f, progress, gold, unlit)
                    else drawCircle(if (surah.number in has) dot else faint, cell * 0.07f, Offset(x, y))
                }
            }
            Text(stringResource(R.string.stats_verses_heard, listening.versesHeard(), allVerses), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            // The way to where the listening has got to, under how much of it there has been.
            if (lastHeard != null) surahOf(lastHeard.surah)?.let { surah ->
                ThemeButton(
                    stringResource(R.string.khatma_last_heard_at, if (LocalConfiguration.current.locales[0].language == "ar") surah.arabic else surah.latin, lastHeard.verse), onLastHeard,
                    Modifier.fillMaxWidth().padding(top = 4.dp).testTag("khatma-card-last"), icon = AppIcons.Ear,
                )
            }
            MarkLegend(Modifier.padding(vertical = 8.dp))
            ThemeButton(stringResource(R.string.khatma_new), onNew, Modifier.fillMaxWidth().testTag("khatma-new"), filled = listening.khatmaWhole)
            // The ones before, the last first.
            for (one in listening.past.asReversed()) PastKhatma(one)
        }
    }
}

@Composable
private fun PastKhatma(one: Khatma) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 8.dp), color = colors.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.khatma_n, one.number), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(khatmaCounts(one.heard, one.completed), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        val from = one.from
        Text(
            if (from != null) stringResource(R.string.khatma_from_to, written(from), written(one.to)) else stringResource(R.string.khatma_to, written(one.to)),
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
        )
    }
}

/**
 * Asked before a new khatma is begun, since the marks it clears can't be put back: what is
 * cleared, what is kept, and, where the one being left isn't whole, that it isn't.
 */
@Composable
fun NewKhatmaSheet(listening: Listening, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val next = listening.khatma + 1
    SheetDialog(
        onDismissRequest = onDismiss, tag = "khatma-new-sheet",
        title = { Text(stringResource(R.string.khatma_new_title, next)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!listening.khatmaWhole) {
                    Text(stringResource(R.string.khatma_new_unfinished, listening.khatma, SURAHS.size - listening.heardInFull().size), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                }
                Text(stringResource(R.string.khatma_new_history), color = colors.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.khatma_new_cleared), color = colors.onSurface)
                Text(stringResource(R.string.khatma_new_kept), color = colors.onSurface)
            }
        },
        confirmButton = { ThemeButton(stringResource(R.string.khatma_start_n, next), onConfirm, Modifier.testTag("khatma-start"), filled = true) },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
