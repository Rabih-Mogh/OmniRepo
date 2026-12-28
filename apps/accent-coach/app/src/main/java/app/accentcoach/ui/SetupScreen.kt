package app.accentcoach.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.accentcoach.ModelState
import app.accentcoach.PracticeViewModel

/** First run: what the app is for, then fetching the speech model, then over to practice. */
@Composable
fun SetupScreen(vm: PracticeViewModel) {
    val context = LocalContext.current
    // The download's progress lives in a notification, so ask to show one first (Android 13+).
    // It downloads either way.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.downloadModel() }
    val startDownload = {
        val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.downloadModel()
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Glyph("θ", ground = palette.hero, ink = palette.heroAccent)
        Spacer(Modifier.height(6.dp))
        Over("Accent Coach")
        Text("Clear speech, a few minutes a day.", style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
        Text(
            "Say it, see every sound you made next to how a native American speaker says it, and fix one thing at a time.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        when (val m = vm.model) {
            ModelState.Missing -> {
                Card {
                    Heading("One download first")
                    Note("A 318 MB speech model, fetched once. After that everything runs on your phone, offline. Use Wi-Fi if you can.")
                }
                Press("Download · 318 MB", startDownload, Modifier.fillMaxWidth())
            }
            is ModelState.Downloading -> Card {
                Heading(
                    if (m.waiting) "Waiting for a connection… ${(m.progress * 100).toInt()}%"
                    else "Downloading… ${(m.progress * 100).toInt()}%",
                )
                ProgressLine(m.progress)
                Note(
                    "You can leave the app: the download carries on in the background, with its progress in a " +
                        "notification. If the connection drops, it picks up from where it stopped.",
                )
            }
            is ModelState.Failed -> {
                Trouble(m.message)
                Press("Try again", startDownload, Modifier.fillMaxWidth())
            }
            ModelState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp), color = palette.voice, trackColor = palette.fill, strokeWidth = 3.dp)
                Text("Starting the speech model…", style = MaterialTheme.typography.bodyLarge)
            }
            ModelState.Ready -> Unit
        }
        // A fix for a model that won't start arrives as an update, so offer it here too.
        UpdateDialog()
    }
}
