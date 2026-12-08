package app.rakaat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rakaat.R
import app.rakaat.core.Check
import app.rakaat.core.Note
import app.rakaat.core.Rakaa
import app.rakaat.core.faults
import app.rakaat.core.notes
import app.rakaat.data.Prayer
import kotlin.math.abs
import kotlin.math.roundToInt

/** A prayer looked back at: how many rakaat, then each one's ruku drawn as it was measured, with what was found. */
@Composable
internal fun ReviewScreen(prayer: Prayer, onBack: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val faults = prayer.rakaat.faults()
    var asking by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) { Icon(Icons.Back, contentDescription = stringResource(R.string.back)) }
                IconButton(onClick = { asking = true }) { Icon(Icons.Delete, contentDescription = stringResource(R.string.delete), tint = quiet) }
            }

            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Words.number(context, prayer.rakaat.size), style = MaterialTheme.typography.displayLarge)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        pluralStringResource(R.plurals.rakaat_word, prayer.rakaat.size),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }
                Text(
                    stringResource(R.string.`when`, Words.whenStarted(context, prayer), Words.minutes(context, prayer)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = quiet,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    Words.toNote(context, faults),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (faults == 0) tones.good else tones.fault,
                )

                // Every ruku side by side, so the eye can run along them.
                if (prayer.rakaat.size > 1) {
                    Spacer(Modifier.height(28.dp))
                    Text(stringResource(R.string.your_ruku), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        prayer.rakaat.forEachIndexed { index, rakaa -> Thumbnail(index + 1, rakaa) }
                    }
                }

                prayer.rakaat.forEachIndexed { index, rakaa ->
                    Spacer(Modifier.height(32.dp))
                    Text(stringResource(R.string.rakaa_number, index + 1), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(10.dp))
                    val notes = rakaa.notes()
                    val ruku = rakaa.ruku
                    if (ruku != null) {
                        RukuChart(
                            ruku, notes,
                            description = stringResource(R.string.ruku_drawing, index + 1),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(232.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surface),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    val inRuku = setOf(Check.RUKU, Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS, Check.PAUSE)
                    notes.filter { it.check in inRuku }.forEach { Line(it) }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    notes.filter { it.check !in inRuku }.forEach { Line(it) }
                }

                Spacer(Modifier.height(28.dp))
                Text(stringResource(R.string.about_notes), style = MaterialTheme.typography.bodySmall, color = quiet)
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.delete_ask)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.delete_yes), color = tones.fault) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** One rakaa's ruku, small, with its number and how far off level the back was. */
@Composable
private fun Thumbnail(number: Int, rakaa: Rakaa) {
    val tones = LocalTones.current
    val notes = rakaa.notes()
    val back = notes.firstOrNull { it.check == Check.BACK }
    Column(Modifier.width(84.dp)) {
        Box(
            Modifier.fillMaxWidth().height(80.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surface),
        ) {
            rakaa.ruku?.let {
                RukuChart(it, notes, stringResource(R.string.ruku_drawing, number), Modifier.fillMaxSize().padding(4.dp), small = true)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Words.number(LocalContext.current, number), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    back == null -> stringResource(R.string.not_seen)
                    back.fault -> stringResource(R.string.degrees, abs(rakaa.ruku!!.tilt).roundToInt())
                    else -> stringResource(R.string.back_good)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (back?.fault == false) tones.good else tones.fault,
            )
        }
    }
}

/** One thing looked at and what was found: a filled mark when it is something to note, a ring when not. */
@Composable
private fun Line(note: Note) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val color = if (note.fault) tones.fault else tones.good
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        Canvas(Modifier.padding(top = 6.dp).size(10.dp)) {
            if (note.fault) drawCircle(color) else drawCircle(color, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(Words.check(note.check)), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(0.38f))
        Spacer(Modifier.width(12.dp))
        Text(
            Words.note(context, note),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (note.fault) FontWeight.SemiBold else FontWeight.Normal,
            color = if (note.fault) tones.fault else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(0.62f),
        )
    }
}
