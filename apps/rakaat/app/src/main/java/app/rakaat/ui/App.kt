package app.rakaat.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rakaat.R
import app.rakaat.camera.Live
import app.rakaat.camera.Trace
import app.rakaat.data.Store
import app.rakaat.pose.Model

/** The app's three screens and the way between them: the first page, counting, and a prayer looked back at. */
@Composable
fun App() {
    val context = LocalContext.current
    val prayers by Store.prayers.collectAsStateWithLifecycle()
    var counting by remember { mutableStateOf(false) }
    // The prayer being looked back at, by when it started.
    var shown by rememberSaveable { mutableStateOf<Long?>(null) }
    var refused by remember { mutableStateOf(false) }

    fun begin() {
        Trace.begin(context)
        Live.begin()
        counting = true
    }
    // What reads the camera's pictures is fetched as soon as the app is first opened, so it
    // is usually there by the time a prayer is to be counted.
    LaunchedEffect(Unit) { Model.prepare(context) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else refused = true
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val prayer = prayers.firstOrNull { it.startedAt == shown }
        when {
            counting -> SessionScreen(
                onFinish = {
                    val made = Live.end()
                    Trace.end()
                    made.forEach { Store.add(context, it) }
                    // One prayer is shown straight away; several are in the list to choose from.
                    shown = made.singleOrNull()?.startedAt
                    counting = false
                },
            )
            prayer != null -> ReviewScreen(
                prayer,
                onBack = { shown = null },
                onDelete = {
                    Store.remove(context, prayer)
                    shown = null
                },
            )
            else -> HomeScreen(
                prayers,
                onStart = {
                    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (allowed) begin() else askCamera.launch(Manifest.permission.CAMERA)
                },
                onOpen = { shown = it.startedAt },
            )
        }
    }

    if (refused) {
        AlertDialog(
            onDismissRequest = { refused = false },
            title = { Text(stringResource(R.string.camera_needed_title)) },
            text = { Text(stringResource(R.string.camera_needed_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        refused = false
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                ) { Text(stringResource(R.string.open_settings)) }
            },
            dismissButton = { TextButton(onClick = { refused = false }) { Text(stringResource(R.string.close)) } },
        )
    }

    // Not over a prayer that is being counted.
    if (!counting) UpdateDialog()
}
