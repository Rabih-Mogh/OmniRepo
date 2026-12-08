package app.rakaat.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rakaat.R
import app.rakaat.camera.Eye
import app.rakaat.camera.Live
import app.rakaat.core.Hint
import app.rakaat.core.Point
import app.rakaat.core.Posture
import app.rakaat.data.Store
import kotlin.math.max

/** Counting a prayer: first getting into the camera's view, then the count. */
@Composable
internal fun SessionScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    val view by Live.view.collectAsStateWithLifecycle()
    val front by Store.front.collectAsStateWithLifecycle()

    // The screen stays on for as long as the prayer lasts.
    val window = LocalView.current
    DisposableEffect(Unit) {
        window.keepScreenOn = true
        onDispose { window.keepScreenOn = false }
    }
    // The field is dark in light and dark alike, so the clock and battery over it are light.
    DisposableEffect(Unit) {
        val activity = context as? ComponentActivity
        val light = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        activity?.enableEdgeToEdge(light, light)
        onDispose { activity?.enableEdgeToEdge() }
    }
    BackHandler(onBack = onFinish)

    SessionContent(
        view = view,
        mirrored = front,
        camera = { Eye(front, Modifier.fillMaxSize(), Live::see) },
        onFlip = { Store.useFront(context, !front) },
        onFinish = onFinish,
    )
}

/**
 * @param mirrored whether the camera's view is shown as a mirror, as the front camera's is
 * @param camera the camera's view, which fills the screen behind everything else
 */
@Composable
internal fun SessionContent(
    view: Live.View,
    mirrored: Boolean,
    camera: @Composable () -> Unit,
    onFlip: () -> Unit,
    onFinish: () -> Unit,
) {
    val tones = LocalTones.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        camera()
        if (view.counting) {
            Counting(view, onFinish)
        } else {
            BodyOverlay(view, mirrored, if (view.hint == Hint.GOOD) tones.vial else tones.onField)

            Row(
                Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val over = tones.field.copy(alpha = 0.72f)
                TextButton(
                    onClick = onFinish,
                    colors = ButtonDefaults.textButtonColors(containerColor = over, contentColor = tones.onField),
                ) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp)) }
                IconButton(
                    onClick = onFlip,
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.iconButtonColors(containerColor = over, contentColor = tones.onField),
                ) { Icon(Icons.Flip, contentDescription = stringResource(R.string.switch_camera)) }
            }

            // What is in the way, and how close counting is to starting.
            val (title, more) = Words.hint(view.hint)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(tones.field)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            ) {
                Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, color = tones.onField)
                Spacer(Modifier.height(2.dp))
                Text(stringResource(more), style = MaterialTheme.typography.bodyLarge, color = tones.onFieldQuiet)
                Spacer(Modifier.height(18.dp))
                LinearProgressIndicator(
                    progress = { if (view.hint == Hint.GOOD) view.ready else 0f },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = tones.vial,
                    trackColor = tones.onField.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

/** The count, as large as the screen allows, so it can be read from where the prayer is. */
@Composable
private fun Counting(view: Live.View, onFinish: () -> Unit) {
    val tones = LocalTones.current
    // The last position settled into; the moving between two isn't shown.
    var settled by remember { mutableStateOf(Posture.STANDING) }
    if (view.posture != Posture.MOVING) settled = view.posture

    // The number swells for a moment as it goes up.
    val swell = remember { Animatable(1f) }
    LaunchedEffect(view.count) {
        if (view.count > 0) {
            swell.snapTo(1.14f)
            swell.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }

    val tint = if (view.seeing) tones.vial else tones.faultOnField
    val position: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PositionSign(settled, tint, Modifier.size(width = 104.dp, height = 84.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(if (view.seeing) Words.posture(settled) else R.string.not_seeing),
                style = MaterialTheme.typography.headlineMedium,
                color = tint,
            )
        }
    }
    val spoken = pluralStringResource(R.plurals.rakaat, view.count, view.count)
    val shown = Words.number(LocalContext.current, view.count)
    val number: @Composable (Modifier) -> Unit = { modifier ->
        BigNumber(
            shown,
            tones.onField,
            modifier
                .graphicsLayer {
                    scaleX = swell.value
                    scaleY = swell.value
                }
                .clearAndSetSemantics { contentDescription = spoken },
        )
    }
    val word: @Composable () -> Unit = {
        Text(
            pluralStringResource(R.plurals.rakaat_word, view.count),
            style = MaterialTheme.typography.headlineMedium,
            color = tones.onFieldQuiet,
        )
    }
    val finish: @Composable () -> Unit = {
        OutlinedButton(
            onClick = onFinish,
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().height(60.dp),
            shape = CircleShape,
            border = BorderStroke(1.5.dp, tones.onField.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = tones.onField),
        ) { Text(stringResource(R.string.finish), style = MaterialTheme.typography.labelLarge) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(tones.field).safeDrawingPadding().padding(24.dp)) {
        if (maxWidth > maxHeight) {
            // On its side: the number takes the height, everything else stands beside it.
            Row(Modifier.fillMaxSize()) {
                number(Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(32.dp))
                Column(
                    Modifier.width(300.dp).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    position()
                    word()
                    finish()
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                position()
                Spacer(Modifier.height(20.dp))
                number(Modifier.weight(1f).fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                word()
                Spacer(Modifier.height(24.dp))
                finish()
            }
        }
    }
}

/** The body as the camera reads it, drawn over the camera's view where the body is. */
@Composable
private fun BodyOverlay(view: Live.View, mirrored: Boolean, color: Color) {
    val body = view.body ?: return
    if (view.width <= 0f || view.height <= 0f) return
    Canvas(Modifier.fillMaxSize()) {
        // The camera's view is scaled to fill the screen and centred; so is this.
        val scale = max(size.width / view.width, size.height / view.height)
        val left = (size.width - view.width * scale) / 2
        val top = (size.height - view.height * scale) / 2
        fun place(point: Point): Offset {
            val x = left + point.x * scale
            return Offset(if (mirrored) size.width - x else x, top + point.y * scale)
        }
        fun limb(vararg joints: Point) {
            for (i in 0 until joints.size - 1) {
                if (joints[i].sure < 0.5f || joints[i + 1].sure < 0.5f) continue
                drawLine(color, place(joints[i]), place(joints[i + 1]), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        limb(body.ear, body.shoulder, body.hip, body.knee, body.ankle, body.toe)
        limb(body.shoulder, body.elbow, body.wrist)
        // A ring for the head, so the face stays in view.
        if (body.ear.sure >= 0.5f) drawCircle(color, radius = 0.24f * body.torso * scale, center = place(body.ear), style = Stroke(5.dp.toPx()))
        listOf(body.shoulder, body.hip, body.knee, body.ankle).filter { it.sure >= 0.5f }.forEach {
            drawCircle(color, radius = 7.dp.toPx(), center = place(it))
        }
    }
}
