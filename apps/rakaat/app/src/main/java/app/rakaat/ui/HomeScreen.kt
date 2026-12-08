package app.rakaat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rakaat.R
import app.rakaat.core.faults
import app.rakaat.data.Prayer

/** The first page: what the app watches for and from where, the button that starts it, and the prayers counted before. */
@Composable
internal fun HomeScreen(prayers: List<Prayer>, onStart: () -> Unit, onOpen: (Prayer) -> Unit) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(R.string.home_about), style = MaterialTheme.typography.bodyLarge, color = quiet)
            Spacer(Modifier.height(20.dp))

            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(tones.field).padding(24.dp),
            ) {
                PositionsStrip(
                    body = tones.onField,
                    level = tones.vial,
                    floor = tones.onFieldQuiet.copy(alpha = 0.5f),
                    description = stringResource(R.string.positions_drawing),
                    modifier = Modifier.fillMaxWidth().height(128.dp),
                )
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.home_place), style = MaterialTheme.typography.bodyLarge, color = tones.onField)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = tones.onField, contentColor = tones.field),
                ) { Text(stringResource(R.string.start), style = MaterialTheme.typography.labelLarge) }
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.home_private), style = MaterialTheme.typography.bodySmall, color = tones.onFieldQuiet)
            }

            Spacer(Modifier.height(32.dp))
            Text(stringResource(R.string.earlier), style = MaterialTheme.typography.headlineSmall)
            if (prayers.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.earlier_empty), style = MaterialTheme.typography.bodyMedium, color = quiet)
            }
            prayers.forEach { prayer ->
                val faults = prayer.rakaat.faults()
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(prayer) }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(Words.whenStarted(context, prayer), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.`when`, Words.rakaat(context, prayer.rakaat.size), Words.minutes(context, prayer)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = quiet,
                        )
                    }
                    Text(
                        Words.toNote(context, faults),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (faults == 0) tones.good else tones.fault,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Spacer(Modifier.height(28.dp))
            VersionFooter()
            Spacer(Modifier.height(16.dp))
        }
    }
}
