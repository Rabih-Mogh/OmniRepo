package app.rakaat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rakaat.R
import app.rakaat.core.Check
import app.rakaat.core.Note
import app.rakaat.core.Posture
import app.rakaat.core.Rakaa
import app.rakaat.core.faults
import app.rakaat.core.missed
import app.rakaat.core.notes
import app.rakaat.data.Prayer
import kotlin.math.roundToInt

/**
 * A prayer looked back at. The header says how many rakaat and how long. Then what was
 * missed, where the time went, each ruku drawn as it was read, and rakaa by rakaa what
 * was found. Only what is to be noted is marked; the rest is plain.
 */
@Composable
internal fun ReviewScreen(prayer: Prayer, onBack: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val faults = prayer.rakaat.faults()
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    var asking by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(tones.field).statusBarsPadding().then(sides), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = onBack) { Icon(Icons.Back, contentDescription = stringResource(R.string.back), tint = tones.onField) }
                    IconButton(onClick = { asking = true }) { Icon(Icons.Delete, contentDescription = stringResource(R.string.delete), tint = tones.onFieldQuiet) }
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Words.number(context, prayer.rakaat.size), style = MaterialTheme.typography.displayLarge, color = tones.onField)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.padding(bottom = 16.dp)) {
                            Text(
                                pluralStringResource(R.plurals.rakaat_word, prayer.rakaat.size),
                                style = MaterialTheme.typography.headlineMedium,
                                color = tones.onField,
                            )
                            Text(Words.whenStarted(context, prayer), style = MaterialTheme.typography.bodyMedium, color = tones.onFieldQuiet)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(Words.length(context, prayer.lengthMs), style = MaterialTheme.typography.headlineMedium, color = tones.onField)
                    Text(stringResource(Words.timed(prayer)), style = MaterialTheme.typography.bodyMedium, color = tones.onFieldQuiet)
                }
            }
        }

        Box(Modifier.fillMaxWidth().then(sides).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 20.dp)) {
                // What was missed comes before everything measured.
                Spacer(Modifier.height(20.dp))
                val short = prayer.rakaat.mapIndexedNotNull { index, rakaa -> rakaa.missed().takeIf { it.isNotEmpty() }?.let { index + 1 to it } }
                if (short.isEmpty()) {
                    Text(stringResource(R.string.all_seen), style = MaterialTheme.typography.titleMedium)
                } else {
                    short.forEach { (number, missed) ->
                        Plate(Words.short(context, number, missed), MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth().padding(bottom = 6.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(Words.toNote(context, faults), style = MaterialTheme.typography.bodyMedium, color = quiet)

                if (prayer.course.isNotEmpty()) {
                    Heading(stringResource(R.string.time_title))
                    Spacer(Modifier.height(16.dp))
                    CourseChart(
                        prayer.course,
                        numbers = { Words.number(context, it) },
                        description = stringResource(R.string.course_drawing),
                        modifier = Modifier.fillMaxWidth().height(132.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        Posture.STANDING to R.string.time_standing,
                        Posture.BOWING to R.string.time_ruku,
                        Posture.PROSTRATING to R.string.time_sujud,
                        Posture.SITTING to R.string.time_sitting,
                        Posture.MOVING to R.string.time_moving,
                    ).forEach { (posture, name) ->
                        val ms = prayer.course.filter { it.posture == posture }.sumOf { it.ms }
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text(stringResource(name), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(1f))
                            Text(Words.length(context, ms), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Every ruku that could be read, two to a row, so one can be set against the next.
                val read = prayer.rakaat.withIndex().filter { it.value.ruku?.tilt != null }
                if (read.isNotEmpty()) {
                    Heading(stringResource(R.string.your_ruku))
                    if (read.any { it.value.ruku?.about == true }) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.ruku_about), style = MaterialTheme.typography.bodyMedium, color = quiet)
                    }
                    Spacer(Modifier.height(4.dp))
                    read.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            pair.forEach { (index, rakaa) -> RukuTile(index + 1, rakaa, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                prayer.rakaat.forEachIndexed { index, rakaa ->
                    Heading(stringResource(R.string.rakaa_number, index + 1), if (rakaa.ms > 0) Words.length(context, rakaa.ms) else null)
                    Spacer(Modifier.height(6.dp))
                    val notes = rakaa.notes()
                    val inRuku = setOf(Check.RUKU, Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS, Check.PAUSE)
                    notes.filter { it.check in inRuku }.forEach { Line(it) }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    notes.filter { it.check !in inRuku }.forEach { Line(it) }
                }

                Spacer(Modifier.height(32.dp))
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
                ) { Text(stringResource(R.string.delete_yes), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The start of a part of the page: its name over a heavy rule, with a measure at the far end when it has one. */
@Composable
private fun Heading(text: String, measure: String? = null) {
    Spacer(Modifier.height(36.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        if (measure != null) Text(measure, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)
}

/** One rakaa's ruku: the drawing, then its number and how far off level the back was. */
@Composable
private fun RukuTile(number: Int, rakaa: Rakaa, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ruku = rakaa.ruku ?: return
    val back = rakaa.notes().firstOrNull { it.check == Check.BACK }
    val off = back?.fault == true
    Column(modifier) {
        RukuDrawing(ruku, off, stringResource(R.string.ruku_drawing, number), Modifier.fillMaxWidth().height(112.dp))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Words.number(context, number), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(10.dp))
            val degrees = (back?.value ?: 0f).roundToInt()
            when {
                !off -> Text(stringResource(R.string.back_good), style = MaterialTheme.typography.bodyMedium)
                else -> Plate(
                    stringResource(if (ruku.about) R.string.degrees_about else R.string.degrees, degrees),
                    MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/** One thing looked at and what was found. Something to note has an amber mark before it and is set heavier. */
@Composable
private fun Line(note: Note) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Canvas(Modifier.padding(top = 6.dp).size(10.dp)) {
            if (note.fault) drawRect(tones.signal)
        }
        Spacer(Modifier.width(10.dp))
        Text(stringResource(Words.check(note.check)), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(0.4f))
        Spacer(Modifier.width(12.dp))
        Text(
            Words.note(context, note),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (note.fault) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(0.6f),
        )
    }
}
