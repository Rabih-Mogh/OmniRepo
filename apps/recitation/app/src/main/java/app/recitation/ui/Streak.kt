package app.recitation.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.recitation.R
import app.recitation.data.Summary
import java.time.format.TextStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * The days in a row that counted, as an ornament from the margin of a mushaf, which grows
 * with them: a day on which a verse was recited to the phone, or a minute listened, adds
 * to it. It is the calligrapher's dot before the first day and has a band round it on the
 * first; at three days it is the eight-pointed star a verse's number is written in; petals
 * stand between the star's points at a week, buds on its points at a fortnight, and a
 * pearl beyond each bud at a month. Every part stands clear of the others, with the page
 * showing between them, so that it is read as parts whatever it is drawn in (until 1.117
 * the petals ran under the star: gilded they were one lump with it, and not gilded their
 * lines crossed its lines). On a day that counts it is gilded ([gilded]): every part filled
 * with [gold], and the dot at its heart in [ink]. Until then it is its outline alone, in
 * [quiet]; a day missed, and it is the dot again. Small ([flat]) it is its shapes alone:
 * gold if gilded, [quiet] if not.
 */
@Composable
fun Shamsa(
    days: Int,
    gilded: Boolean,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.primary,
    gold: Color = gilding(),
    quiet: Color = MaterialTheme.colorScheme.outline,
    flat: Boolean = false,
) {
    val inkArgb = ink.toArgb()
    val goldArgb = gold.toArgb()
    val quietArgb = quiet.toArgb()
    Canvas(modifier) { drawIntoCanvas { drawShamsa(it.nativeCanvas, size.width, size.height, days, gilded, inkArgb, goldArgb, quietArgb, flat) } }
}

/**
 * The gold a day that counted is gilded with on a page of the app: deep on the white page,
 * bright on the black. Only what the reader did is in it.
 */
@Composable
fun gilding(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFFB627) else Color(0xFFC8870A)

/** The same gold on one of the app's bars, which are dark by day as well as by night. */
val BandGold = Color(0xFFFFC24A)

/**
 * The ornament itself, in the middle of [w] by [h] on [canvas]: drawn by the same code on
 * a page of the app and in the widget on the home screen, which has no page to draw on.
 * The colours are ARGB. Its measures are in hundredths of its size.
 */
internal fun drawShamsa(canvas: android.graphics.Canvas, w: Float, h: Float, days: Int, gilded: Boolean, ink: Int, gold: Int, quiet: Int, flat: Boolean = false) {
    val stage = stageOf(days)
    // While it is young it is drawn larger, so that the first days are not a speck; from its petals on it keeps its size and grows outwards.
    val u = minOf(w, h) / 100f * floatArrayOf(1.7f, 1.7f, 1.5f, 1.1f, 1.1f, 1.1f)[stage]
    val cx = w / 2
    val cy = h / 2
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.7f * minOf(w, h) / 100f; strokeJoin = Paint.Join.ROUND }
    // Every part stands clear of the others, so nothing has to be told apart by a line round it. Gilded, a part
    // is gold; not yet, it is its outline alone, which crosses no other; small, or too small to be hollow, it is the shape alone.
    val hollow = !gilded && !flat
    fun part(path: android.graphics.Path, small: Boolean = false) {
        if (hollow && !small) canvas.drawPath(path, line.apply { color = quiet }) else canvas.drawPath(path, fill.apply { color = if (gilded) gold else quiet })
    }
    // From the outside in: pearls beyond the buds, buds on the star's points, petals between its points, each ring with room round it.
    if (stage >= 5) {
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0).toFloat()
            part(android.graphics.Path().apply { addCircle(cx + sin(a) * 41.7f * u, cy - cos(a) * 41.7f * u, 2.5f * u, android.graphics.Path.Direction.CW) }, small = true)
        }
    }
    if (stage >= 4) for (k in 0 until 8) part(petal(cx, cy, k * 45f, 26.5f * u, 36.5f * u, 0.5f), small = flat)
    if (stage >= 3) for (k in 0 until 8) part(petal(cx, cy, k * 45f + 22.5f, 21.5f * u, 39f * u, 0.6f))
    // The heart: the star with a round window in it, or before the star a band; and in it the dot.
    val window = (if (flat) 9f else 10f) * u
    if (stage >= 2) {
        part(star(cx, cy, 22f * u).apply { fillType = android.graphics.Path.FillType.EVEN_ODD; addCircle(cx, cy, window, android.graphics.Path.Direction.CW) })
    } else if (stage == 1) {
        part(android.graphics.Path().apply {
            fillType = android.graphics.Path.FillType.EVEN_ODD
            addCircle(cx, cy, 15f * u, android.graphics.Path.Direction.CW)
            addCircle(cx, cy, window, android.graphics.Path.Direction.CW)
        })
    }
    val dot = (if (stage >= 1) 5f else 7.5f) * u
    canvas.drawPath(
        android.graphics.Path().apply { moveTo(cx, cy - dot); lineTo(cx + dot, cy); lineTo(cx, cy + dot); lineTo(cx - dot, cy); close() },
        fill.apply { color = if (!gilded) quiet else if (flat) gold else ink },
    )
}

/**
 * A day of the week as a verse's end is marked, [size] across and centred on ([cx], [cy]):
 * one that counted ([done]) is the star, gilded; one whose target of verses was recited
 * ([met]) has a window in it with the dot inside; one that didn't count is the same star
 * not gilded, its outline alone: a day missed in [quiet], and today, which can still be
 * gilded, heavier and in [ink]. (Until 1.117 both were rings, and a missed day looked like
 * a day with nothing to say.)
 */
internal fun drawDayMark(canvas: android.graphics.Canvas, cx: Float, cy: Float, size: Float, done: Boolean, today: Boolean, met: Boolean, ink: Int, gold: Int, quiet: Int) {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = gold }
    if (done) {
        val mark = star(cx, cy, size * 0.46f)
        if (met) {
            mark.fillType = android.graphics.Path.FillType.EVEN_ODD
            mark.addCircle(cx, cy, size * 0.2f, android.graphics.Path.Direction.CW)
            val dot = size * 0.105f
            mark.moveTo(cx, cy - dot); mark.lineTo(cx + dot, cy); mark.lineTo(cx, cy + dot); mark.lineTo(cx - dot, cy); mark.close()
        }
        canvas.drawPath(mark, fill)
    } else {
        val width = size * if (today) 0.085f else 0.055f
        canvas.drawPath(star(cx, cy, size * 0.42f), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = width; strokeJoin = Paint.Join.ROUND; color = if (today) ink else quiet })
    }
}

/** How far grown the ornament is after [days] in a row, 0 (the dot) to 5 (with its finials). */
internal fun stageOf(days: Int): Int = when {
    days <= 0 -> 0
    days < 3 -> 1
    days < 7 -> 2
    days < 14 -> 3
    days < 30 -> 4
    else -> 5
}

/** The eight-pointed star, two squares laid across each other, its points [radius] from ([cx], [cy]) and one of them straight up. */
private fun star(cx: Float, cy: Float, radius: Float): android.graphics.Path {
    val notch = radius * (cos(Math.toRadians(45.0)) / cos(Math.toRadians(22.5))).toFloat()
    return android.graphics.Path().apply {
        for (k in 0 until 16) {
            val a = Math.toRadians(k * 22.5).toFloat()
            val r = if (k % 2 == 0) radius else notch
            val x = cx + sin(a) * r
            val y = cy - cos(a) * r
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/** A petal drawn to a point, from [from] to [to] out from ([cx], [cy]) along [turned] degrees from straight up; [fat] is its width against its length. */
private fun petal(cx: Float, cy: Float, turned: Float, from: Float, to: Float, fat: Float): android.graphics.Path {
    val a = Math.toRadians(turned.toDouble()).toFloat()
    val outX = sin(a)
    val outY = -cos(a)
    val acrossX = cos(a)
    val acrossY = sin(a)
    val length = to - from
    val baseX = cx + outX * from
    val baseY = cy + outY * from
    // Widest a little below its middle.
    val midX = baseX + outX * length * 0.42f
    val midY = baseY + outY * length * 0.42f
    return android.graphics.Path().apply {
        moveTo(baseX, baseY)
        quadTo(midX + acrossX * length * fat, midY + acrossY * length * fat, cx + outX * to, cy + outY * to)
        quadTo(midX - acrossX * length * fat, midY - acrossY * length * fat, baseX, baseY)
        close()
    }
}

/**
 * The run of days in the first screen's top bar: the ornament, small, and the number of days.
 * A tap opens the whole of it.
 */
@Composable
fun StreakChip(summary: Summary, modifier: Modifier = Modifier) {
    val band = LocalBanner.current
    val says = pluralStringResource(R.plurals.stats_streak, summary.streak, summary.streak)
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = says) { open = true }.padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("streak").clearAndSetSemantics { contentDescription = says },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Shamsa(summary.streak, summary.todayDone, Modifier.size(28.dp), ink = band.content, gold = BandGold, quiet = band.content.faded(0.5f, band.background), flat = true)
        Text(stringResource(R.string.number, summary.streak), style = MaterialTheme.typography.labelLarge, color = if (summary.todayDone) band.content else band.quiet)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            text = { Streak(summary) },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

/** The run of days as a card, for the Stats tab. */
@Composable
fun StreakCard(summary: Summary, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Box(Modifier.padding(16.dp)) { Streak(summary) }
    }
}

/**
 * The whole of it: the ornament as it stands, how many days in a row, what today still
 * asks for, the longest run so far, how many verses were recited today (against the day's
 * target, if there is one), and the last seven days, each marked as a verse's end is: a
 * gilded star if it counted, with the dot at its heart if its target of verses was recited.
 */
@Composable
private fun Streak(summary: Summary) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxWidth().testTag("streak-card"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Shamsa(summary.streak, summary.todayDone, Modifier.size(104.dp))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(pluralStringResource(R.plurals.stats_streak, summary.streak, summary.streak), style = MaterialTheme.typography.titleLarge, color = colors.primary)
                Text(
                    stringResource(
                        when {
                            summary.todayDone -> R.string.streak_today_done
                            summary.streak > 0 -> R.string.streak_today_left
                            else -> R.string.streak_none
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                )
                if (summary.best > summary.streak) {
                    Text(pluralStringResource(R.plurals.streak_best, summary.best, summary.best), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        Recited(summary)
        val ink = colors.primary.toArgb()
        val gold = gilding().toArgb()
        val quiet = colors.outline.toArgb()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for ((i, day) in summary.week.withIndex()) {
                val done = summary.counted(i)
                val today = i == summary.week.lastIndex
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val met = summary.met(i)
                    Canvas(Modifier.size(DAY)) { drawIntoCanvas { drawDayMark(it.nativeCanvas, size.width / 2, size.height / 2, size.minDimension, done, today, met, ink, gold, quiet) } }
                    Text(
                        day.first.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.labelSmall,
                        color = if (today) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * How many verses were recited to the phone today: against the day's target as a bar that
 * fills, or as a bare count where there is no target.
 */
@Composable
fun Recited(summary: Summary, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val recited = summary.recitedToday.verses
    Column(modifier.fillMaxWidth().testTag("recited-today"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (summary.target > 0) {
            val met = recited >= summary.target
            Text(
                if (met) stringResource(R.string.recite_today_met) else stringResource(R.string.recite_today_of, recited, summary.target),
                style = MaterialTheme.typography.bodyMedium, color = if (met) colors.primary else colors.onSurface,
            )
            LinearProgressIndicator(
                progress = { (recited.toFloat() / summary.target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
                color = if (met) LocalHighlight.current else colors.primary, trackColor = colors.surfaceContainerHighest, drawStopIndicator = {},
            )
        } else {
            Text(stringResource(R.string.recite_today, recited), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val DAY: Dp = 30.dp
