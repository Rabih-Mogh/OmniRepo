package app.recitation.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * A surah's own marks, and the khatma they belong to.
 *
 * What the app has done with a surah (its recitation downloaded, listened through, lined
 * up) is said by its number and the bars under it. What the reader has done with it is
 * said by a mark of its own, at the far end of its row: the eight-pointed star a verse's
 * number is written in. The star is the listening: it fills from its foot as the surah's
 * verses are heard, and is gold when all of them have been. Its heart is the completing:
 * a ring once reciting the surah to the phone has begun, and the ring with the
 * calligrapher's dot in it once every verse has been recited, or the reader has marked the
 * surah completed by hand. A surah nothing has been done with has no mark at all.
 *
 * The marks are of the khatma the reader is in. Starting a new one clears them all.
 */

/** The reader's mark on a surah, [size] across: nothing at all until something has been done with it. */
@Composable
fun SurahMark(progress: SurahProgress, modifier: Modifier = Modifier, size: Dp = 22.dp, ground: Color = MaterialTheme.colorScheme.background) {
    val gold = gilding()
    Canvas(modifier.size(size)) { surahMark(this.size.width / 2, this.size.height / 2, this.size.minDimension / 2, progress, gold, ground) }
}

/**
 * The mark itself, its points [r] from ([cx], [cy]); [ground] is what it is drawn on, which
 * shows through its heart. A surah heard in part never looks whole: its star stops short of full.
 */
internal fun DrawScope.surahMark(cx: Float, cy: Float, r: Float, progress: SurahProgress, gold: Color, ground: Color) {
    if (!progress.begun) return
    val star = eightPointed(cx, cy, r)
    if (progress.heardWhole) {
        drawPath(star, gold)
    } else {
        if (progress.heard > 0) {
            val share = progress.heardShare.coerceIn(0.12f, 0.85f)
            clipRect(top = cy + r - 2 * r * share) { drawPath(star, gold) }
        }
        drawPath(star, gold, style = Stroke(maxOf(1.dp.toPx(), r * 0.11f), join = StrokeJoin.Round))
    }
    if (progress.completing != Completing.NONE) {
        drawCircle(ground, r * 0.43f, Offset(cx, cy))
        if (!progress.heardWhole) drawCircle(gold, r * 0.43f, Offset(cx, cy), style = Stroke(maxOf(1.dp.toPx(), r * 0.09f)))
        if (progress.completing == Completing.WHOLE) {
            val dot = r * 0.23f
            drawPath(Path().apply { moveTo(cx, cy - dot); lineTo(cx + dot, cy); lineTo(cx, cy + dot); lineTo(cx - dot, cy); close() }, gold)
        }
    }
}

/** What a surah's mark says, in words, for one who can't see it: null where there is no mark. */
@Composable
fun markSays(progress: SurahProgress): String? {
    if (!progress.begun) return null
    val heard = when {
        progress.heardWhole -> stringResource(R.string.legend_heard)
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
 * The khatma on one line, at the head of the list of surahs: which it is, how many surahs
 * have been heard to their end and how many completed, and both as a bar (the completed
 * part solid, the heard part lighter). A tap goes to the whole of it, on the Progress tab.
 */
@Composable
fun KhatmaLine(listening: Listening, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val gold = gilding()
    val heard = listening.heardInFull().size
    val completed = listening.completed().size
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.medium)).background(colors.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 16.dp, vertical = 12.dp).testTag("khatma-line"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.khatma_n, listening.khatma), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(
                if (listening.khatmaWhole) stringResource(R.string.khatma_whole_short) else stringResource(R.string.khatma_counts, heard, completed),
                style = MaterialTheme.typography.bodySmall, color = if (listening.khatmaWhole) gold else colors.onSurfaceVariant,
            )
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Icon(AppIcons.ChevronEnd, null, Modifier.padding(start = 4.dp).size(18.dp).graphicsLayer { scaleX = if (rtl) -1f else 1f }, tint = colors.onSurfaceVariant)
        }
        val track = colors.surfaceContainerHighest
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val rtl = layoutDirection == LayoutDirection.Rtl
            fun bar(share: Float, color: Color) {
                val w = size.width * share
                if (w > 0f) drawRoundRect(color, Offset(if (rtl) size.width - w else 0f, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            }
            bar(1f, track)
            bar(heard.toFloat() / SURAHS.size, gold.copy(alpha = 0.45f))
            bar(completed.toFloat() / SURAHS.size, gold)
        }
    }
}

/** The filters over the list of surahs, each with how many it holds: one row that scrolls sideways. */
@Composable
fun SurahFilters(filter: SurahFilter, listening: Listening, onFilter: (SurahFilter) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val all = remember(listening) { SURAHS.map { listening.progress(it.number) } }
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (each in SurahFilter.entries) {
            val chosen = each == filter
            val says = stringResource(R.string.filter_count, stringResource(each.label), all.count(each::holds))
            Text(
                says,
                Modifier.clip(CircleShape)
                    .then(if (chosen) Modifier.background(colors.primary) else Modifier.border(1.2.dp, colors.outlineVariant, CircleShape))
                    .clickable(role = Role.Tab) { onFilter(each) }.padding(horizontal = 14.dp, vertical = 8.dp).testTag("filter-${each.ordinal}"),
                style = MaterialTheme.typography.labelLarge, color = if (chosen) colors.onPrimary else colors.onSurface, maxLines = 1,
            )
        }
    }
}

/** What the marks mean: one line for each thing a mark can say. */
@Composable
fun MarkLegend(modifier: Modifier = Modifier, ground: Color = MaterialTheme.colorScheme.background) {
    val lines = listOf(
        SurahProgress(1, 0, 2) to R.string.legend_fills,
        SurahProgress(2, 0, 2) to R.string.legend_heard,
        SurahProgress(2, 1, 2) to R.string.legend_begun,
        SurahProgress(2, 2, 2) to R.string.legend_completed,
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((progress, says) in lines) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SurahMark(progress, size = 18.dp, ground = ground)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(says), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * What comes up at a long press on a surah: where the reader stands with it, marking it
 * completed by hand (for one read or recited away from the phone) or taking that mark
 * off, clearing what is kept of it (asked for twice, since it can't be put back), and what the marks mean.
 */
@Composable
fun SurahSheet(surah: Surah, progress: SurahProgress, onMark: (Boolean) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ground = colors.surfaceContainerLow
    var sure by remember { mutableStateOf(false) }
    SheetDialog(
        onDismissRequest = onDismiss, tag = "surah-sheet", padded = false,
        title = { Text(surahName(surah)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Where there is no mark yet, the place of one: the star as it is before anything fills it.
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        if (progress.begun) SurahMark(progress, size = 32.dp, ground = ground)
                        else Canvas(Modifier.size(32.dp)) { drawPath(eightPointed(size.width / 2, size.height / 2, size.minDimension / 2), colors.outlineVariant, style = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round)) }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Share(stringResource(R.string.surah_heard_of, progress.heard, progress.verses), progress.heardShare)
                        Share(
                            if (progress.marked) stringResource(R.string.surah_marked) else stringResource(R.string.surah_said_of, progress.said, progress.verses),
                            if (progress.marked) 1f else if (progress.verses > 0) progress.said.toFloat() / progress.verses else 0f,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                val whole = progress.completing == Completing.WHOLE
                // One said in full to the phone is completed by that: there is no mark by hand to take off.
                if (!whole || progress.marked) {
                    SheetRow(
                        if (progress.marked) stringResource(R.string.unmark_completed) else stringResource(R.string.mark_completed),
                        if (progress.marked) null else stringResource(R.string.mark_completed_note), "surah-mark",
                        lead = { SurahMark(SurahProgress(2, 2, 2), size = 22.dp, ground = ground) },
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
                MarkLegend(Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp), ground = ground)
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
fun KhatmaCard(listening: Listening, has: Set<Int>, onNew: () -> Unit, modifier: Modifier = Modifier) {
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
            Canvas(Modifier.fillMaxWidth().padding(vertical = 10.dp).aspectRatio(12f / 10f).testTag("surah-stars").clearAndSetSemantics { contentDescription = says }) {
                val cell = size.width / 12
                val rtl = layoutDirection == LayoutDirection.Rtl
                for (surah in SURAHS) {
                    val column = (surah.number - 1) % 12
                    val x = (if (rtl) 11 - column else column) * cell + cell / 2
                    val y = ((surah.number - 1) / 12) * cell + cell / 2
                    val progress = listening.progress(surah.number)
                    if (progress.begun) surahMark(x, y, cell * 0.36f, progress, gold, ground)
                    else drawCircle(if (surah.number in has) dot else faint, cell * 0.07f, Offset(x, y))
                }
            }
            Text(stringResource(R.string.stats_verses_heard, listening.heard.values.sumOf { it.size }, allVerses), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            MarkLegend(Modifier.padding(vertical = 8.dp), ground = ground)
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
            Text(stringResource(R.string.khatma_counts, one.heard, one.completed), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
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
