package app.rakaat.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rakaat.R
import app.rakaat.camera.Live
import app.rakaat.camera.Trace
import app.rakaat.data.Store
import app.rakaat.pose.Model
import java.io.File

/**
 * How the app reads the camera, and what can be done about it when it reads wrongly: read
 * more carefully, show it the positions from where the phone stands, or record a prayer
 * as numbers so the reading itself can be put right.
 *
 * @param onTeach the four positions are to be shown now, on the camera
 */
@Composable
internal fun ReadingScreen(onBack: () -> Unit, onTeach: () -> Unit) {
    val context = LocalContext.current
    val careful by Store.careful.collectAsStateWithLifecycle()
    val record by Store.record.collectAsStateWithLifecycle()
    val lips by Store.lips.collectAsStateWithLifecycle()
    val mat by Store.mat.collectAsStateWithLifecycle()
    val larger by Model.careful.collectAsStateWithLifecycle()
    // Read once as the page opens: none is made while it is.
    val last = remember { Trace.recordings(context).firstOrNull() }
    ReadingContent(
        careful = careful,
        larger = larger,
        taught = Live.taught != null,
        record = record,
        last = last?.let { Words.whenAt(context, it.startedAt) to it.ms },
        onCareful = {
            Store.readCarefully(context, it)
            if (it) Model.prepareCareful(context)
        },
        onTeach = onTeach,
        onRecord = { Store.recordNext(context, it) },
        lips = lips,
        mat = mat,
        onLips = { Store.watchLips(context, it) },
        onMat = { Store.useMat(context, it) },
        onShare = { last?.let { share(context, it.file) } },
        onBack = onBack,
    )
}

/** Hands a recording to whatever app the person picks. It is theirs to send or not. */
private fun share(context: Context, file: File) {
    val uri = try {
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    } catch (_: IllegalArgumentException) {
        return
    }
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/octet-stream")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * @param larger where the larger model is: on the phone, on its way, or not fetched
 * @param taught whether the positions have been shown and are in use
 * @param last the last recording kept: when it began, in words, and how long it ran where that is known
 * @param lips whether the lips are watched, and [mat] whether the prayer mat is looked for
 */
@Composable
internal fun ReadingContent(
    careful: Boolean,
    larger: Model.State,
    taught: Boolean,
    record: Boolean,
    last: Pair<String, Long?>?,
    onCareful: (Boolean) -> Unit,
    onTeach: () -> Unit,
    onRecord: (Boolean) -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
    lips: Boolean = true,
    mat: Boolean = true,
    onLips: (Boolean) -> Unit = {},
    onMat: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(tones.field).statusBarsPadding().then(sides), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Icon(Icons.Back, contentDescription = stringResource(R.string.back), tint = tones.onField)
                }
                Text(
                    stringResource(R.string.reading),
                    style = MaterialTheme.typography.displayMedium,
                    color = tones.onField,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                )
            }
        }

        Box(Modifier.fillMaxWidth().then(sides).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 20.dp)) {
                val carefulTitle = stringResource(R.string.careful_title)
                Setting(
                    title = carefulTitle,
                    body = stringResource(R.string.careful_body),
                    // Said only while it is switched on and the larger model isn't there yet.
                    status = when {
                        !careful -> null
                        larger is Model.State.Downloading ->
                            stringResource(R.string.careful_fetching, Words.number(context, (larger.progress * 100).toInt()))
                        larger is Model.State.Failed -> stringResource(R.string.careful_failed)
                        else -> null
                    },
                ) { Toggle(careful, onCareful, carefulTitle) }

                val lipsTitle = stringResource(R.string.lips_title)
                Setting(title = lipsTitle, body = stringResource(R.string.lips_body)) { Toggle(lips, onLips, lipsTitle) }

                val matTitle = stringResource(R.string.mat_title)
                Setting(title = matTitle, body = stringResource(R.string.mat_body)) { Toggle(mat, onMat, matTitle) }

                Setting(
                    title = stringResource(R.string.teach_title),
                    body = stringResource(R.string.teach_body),
                    status = if (taught) stringResource(R.string.teach_in_use) else null,
                ) { Press(stringResource(if (taught) R.string.teach_again else R.string.teach_start), onTeach) }

                val recordTitle = stringResource(R.string.record_title)
                Setting(title = recordTitle, body = stringResource(R.string.record_body)) { Toggle(record, onRecord, recordTitle) }

                Setting(
                    title = stringResource(R.string.recording_title),
                    body = when {
                        last == null -> stringResource(R.string.recording_none)
                        last.second == null -> last.first
                        else -> stringResource(R.string.`when`, last.first, Words.length(context, last.second!!))
                    },
                ) { if (last != null) Press(stringResource(R.string.share), onShare) }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** One thing that can be set: what it is, what it does, where it stands, and what is pressed. */
@Composable
private fun Setting(title: String, body: String, status: String? = null, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (status != null) {
                Spacer(Modifier.height(6.dp))
                Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(16.dp))
        control()
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Toggle(on: Boolean, onChange: (Boolean) -> Unit, name: String) {
    Switch(
        checked = on,
        onCheckedChange = onChange,
        modifier = Modifier.semantics { contentDescription = name },
        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary, checkedThumbColor = MaterialTheme.colorScheme.onPrimary),
    )
}

@Composable
private fun Press(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.height(48.dp).widthIn(min = 96.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
    ) { Text(label, style = MaterialTheme.typography.labelLarge) }
}
