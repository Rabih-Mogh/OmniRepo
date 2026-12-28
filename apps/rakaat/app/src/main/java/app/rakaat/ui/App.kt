package app.rakaat.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import app.rakaat.camera.Eye
import app.rakaat.camera.Live
import app.rakaat.camera.Trace
import app.rakaat.data.Prayer
import app.rakaat.data.Store
import app.rakaat.pose.Model
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The app's screens and the way between them: the camera, the prayers counted before,
 * one of them looked back at, and how the camera is read. It opens on the camera, with nothing to press
 * before a prayer, once it may use it; until then on the page that says what it is for.
 */
@Composable
fun App() = App { front, whole -> Eye(front, whole, Modifier.fillMaxSize(), Live::see) }

/** @param camera the camera's view, which a test gives a stand-in for */
@Composable
internal fun App(camera: @Composable (front: Boolean, whole: Boolean) -> Unit) {
    val context = LocalContext.current
    val prayers by Store.prayers.collectAsStateWithLifecycle()
    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    fun watch() {
        val careful = Store.careful.value
        Trace.begin(context, careful, Live.taught)
        Live.begin(careful)
    }
    // Whether the camera is what is on the screen.
    var watching by remember {
        val allowed = allowed()
        if (allowed) watch()
        mutableStateOf(allowed)
    }
    // The prayer being looked back at, by when it started, and whether the camera comes back after it.
    var shown by rememberSaveable { mutableStateOf<Long?>(null) }
    var resume by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }
    // Whether the page that says how it reads is open, and whether it was come to from the camera.
    var reading by rememberSaveable { mutableStateOf(false) }
    var readingFromCamera by rememberSaveable { mutableStateOf(false) }

    fun begin() {
        watch()
        watching = true
        reading = false
    }
    /** Leaves the camera. Whatever was counted is kept. */
    fun leave(): List<Prayer> {
        val made = Live.end()
        Trace.end(context)
        made.forEach { Store.add(context, it) }
        watching = false
        return made
    }
    /** Back from a prayer looked at: to the camera when that is where it was come to from. */
    fun close() {
        shown = null
        if (resume && allowed()) begin()
        resume = false
    }
    // What reads the camera's pictures is fetched as soon as the app is first opened, so it
    // is usually there by the time a prayer is to be counted.
    LaunchedEffect(Unit) { Model.prepare(context) }
    // And the larger one, where careful reading is switched on and it isn't on the phone yet.
    val careful by Store.careful.collectAsStateWithLifecycle()
    LaunchedEffect(careful) { if (careful) Model.prepareCareful(context) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else refused = true
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val prayer = prayers.firstOrNull { it.startedAt == shown }
        when {
            prayer != null -> ReviewScreen(
                prayer,
                onBack = { close() },
                onDelete = {
                    Store.remove(context, prayer)
                    close()
                },
                onAnswer = { key, made -> Store.answer(context, prayer, key, made) },
            )
            watching -> SessionScreen(
                camera = camera,
                onFinish = {
                    val made = leave()
                    when (made.size) {
                        // Nothing was counted: the camera goes on waiting for a prayer.
                        0 -> begin()
                        // One prayer is shown straight away, and the camera comes back after it.
                        1 -> {
                            shown = made.single().startedAt
                            resume = true
                        }
                        // Several are in the list to choose from.
                    }
                },
                onPrayers = { leave() },
                // Nothing is being counted where this can be pressed; Back from that page is the camera again.
                onReading = {
                    leave()
                    readingFromCamera = true
                    reading = true
                },
            )
            reading -> ReadingScreen(
                onBack = {
                    reading = false
                    if (readingFromCamera && allowed()) begin()
                    readingFromCamera = false
                },
                onTeach = {
                    // On the camera, where the positions are shown; with nothing to press after.
                    if (allowed()) {
                        reading = false
                        begin()
                        Live.teach()
                    } else {
                        askCamera.launch(Manifest.permission.CAMERA)
                    }
                },
            )
            else -> {
                val allowed = allowed()
                // Back from the list is the camera again, where the app opens.
                BackHandler(enabled = allowed) { begin() }
                HomeScreen(
                    prayers,
                    intro = !allowed,
                    onStart = { if (allowed()) begin() else askCamera.launch(Manifest.permission.CAMERA) },
                    onOpen = { shown = it.startedAt },
                    onReading = {
                        readingFromCamera = false
                        reading = true
                    },
                )
            }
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
    val counting by remember { Live.view.map { it.counting }.distinctUntilChanged() }.collectAsStateWithLifecycle(false)
    if (!(watching && counting)) UpdateDialog()
}
