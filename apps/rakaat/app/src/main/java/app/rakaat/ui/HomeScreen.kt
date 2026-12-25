package app.rakaat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rakaat.R
import app.rakaat.data.Prayer

/**
 * The first page. Its top is a sign: what the app does, where the phone goes, drawn, and
 * the button that starts it, and the way to how it reads. Under it are the prayers
 * counted before, as a table.
 */
@Composable
internal fun HomeScreen(prayers: List<Prayer>, intro: Boolean, onStart: () -> Unit, onOpen: (Prayer) -> Unit, onReading: () -> Unit = {}) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(tones.field).statusBarsPadding().then(sides), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium, color = tones.onField)
                // What it is for and where the phone goes are said here only until the app
                // may use the camera: from then on it opens on the camera, which says them.
                if (intro) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.home_about), style = MaterialTheme.typography.bodyLarge, color = tones.onFieldQuiet)
                    Spacer(Modifier.height(28.dp))
                    Placement(
                        steps = stringResource(R.string.place_steps),
                        description = stringResource(R.string.placement_drawing),
                        modifier = Modifier.fillMaxWidth().height(176.dp),
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(stringResource(R.string.home_place), style = MaterialTheme.typography.bodyLarge, color = tones.onField)
                    Spacer(Modifier.height(24.dp))
                } else {
                    Spacer(Modifier.height(16.dp))
                }
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(containerColor = tones.onField, contentColor = tones.field),
                ) { Text(stringResource(R.string.start), style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) }
                if (intro) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.home_private), style = MaterialTheme.typography.bodySmall, color = tones.onFieldQuiet)
                } else {
                    // How it reads the camera, and what to do when it reads wrongly.
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onReading,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(2.dp, tones.onField),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tones.onField),
                    ) { Text(stringResource(R.string.reading), style = MaterialTheme.typography.labelLarge) }
                }
            }
        }

        Box(Modifier.fillMaxWidth().then(sides).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(28.dp))
                Text(stringResource(R.string.earlier), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)
                if (prayers.isEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.earlier_empty), style = MaterialTheme.typography.bodyMedium, color = quiet)
                }
                prayers.forEach { prayer ->
                    val faults = prayer.faults
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(prayer) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // How many rakaat, as the first thing in the row.
                        Text(
                            Words.number(context, prayer.rakaat.size),
                            style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.width(48.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            // What it is called, where its time is known, and then when it was;
                            // without a name, when it was and how many rakaat.
                            val name = Words.name(context, prayer)
                            Text(name ?: Words.whenStarted(context, prayer), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (name != null) {
                                    stringResource(R.string.`when`, Words.whenStarted(context, prayer), Words.length(context, prayer.lengthMs))
                                } else {
                                    stringResource(R.string.`when`, Words.rakaat(context, prayer.rakaat.size), Words.length(context, prayer.lengthMs))
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = quiet,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        if (faults == 0) {
                            Text(Words.toNote(context, faults), style = MaterialTheme.typography.labelMedium, color = quiet)
                        } else {
                            Plate(Words.toNote(context, faults), MaterialTheme.typography.labelMedium)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Spacer(Modifier.height(24.dp))
                VersionFooter()
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** Something to look at, written on a plate of the one colour kept for that. */
@Composable
internal fun Plate(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    Text(
        text,
        style = style,
        color = tones.onSignal,
        modifier = modifier.background(tones.signal, MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
