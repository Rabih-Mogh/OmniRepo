package app.rakaat.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rakaat.R
import app.rakaat.camera.Eye
import app.rakaat.camera.Live
import app.rakaat.core.Hint
import app.rakaat.core.Joint
import app.rakaat.core.Lesson
import app.rakaat.core.Point
import app.rakaat.core.Pose
import app.rakaat.core.Posture
import app.rakaat.core.body
import app.rakaat.core.crowded
import app.rakaat.core.Steps
import app.rakaat.data.Store
import app.rakaat.pose.Model
import kotlin.math.max
import kotlin.math.min

/**
 * The camera, which is what the app opens on: first getting into its view, then the count.
 *
 * @param camera the camera's view, given whether it is the front one, and whether its
 *   picture is to be shown whole or cut to fill the room it has
 * @param onFinish the prayer being counted is to be ended
 * @param onPrayers the prayers counted before are asked for
 * @param onReading the page that says how it reads is asked for
 */
@Composable
internal fun SessionScreen(
    camera: @Composable (front: Boolean, whole: Boolean) -> Unit,
    onFinish: () -> Unit,
    onPrayers: () -> Unit,
    onReading: () -> Unit = {},
) {
    val context = LocalContext.current
    val view by Live.view.collectAsStateWithLifecycle()
    val front by Store.front.collectAsStateWithLifecycle()
    val lips by Store.lips.collectAsStateWithLifecycle()
    val mat by Store.mat.collectAsStateWithLifecycle()

    // The screen stays on for as long as the prayer lasts.
    val window = LocalView.current
    DisposableEffect(Unit) {
        window.keepScreenOn = true
        onDispose { window.keepScreenOn = false }
    }
    // The field runs to the bottom of the screen here, so the buttons under it are light too.
    DisposableEffect(Unit) {
        val activity = context as? ComponentActivity
        val light = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        activity?.enableEdgeToEdge(light, light)
        onDispose { activity?.enableEdgeToEdge(statusBarStyle = light) }
    }
    // Back ends a prayer that is being counted, or leaves off showing the positions; with
    // neither, it leaves the app as from any first page.
    BackHandler(enabled = view.counting || view.teaching) { if (view.teaching) Live.skip() else onFinish() }
    // A prayer is kept as soon as its salam ends it, not only at Finish.
    LaunchedEffect(view.ended) {
        Live.ended().forEach { Store.add(context, it) }
    }

    // The camera is only opened once what reads its pictures is on the phone.
    val model by Model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model == Model.State.Missing) { Model.prepare(context) }
    if (model != Model.State.Ready) {
        ModelContent(model, onRetry = { Model.prepare(context) }, onCancel = onPrayers)
        return
    }

    // Each position taken while the four are shown is marked with a note, since whoever
    // is holding it can't look at the screen.
    LaunchedEffect(view.shown) {
        if (view.shown > 0) Chime.play()
    }

    SessionContent(
        view = view,
        mirrored = front,
        camera = { whole -> camera(front, whole) },
        onFlip = { Store.useFront(context, !front) },
        onFinish = onFinish,
        onPrayers = onPrayers,
        onSkip = Live::skip,
        onReading = onReading,
        lips = lips,
        mat = mat,
    )
}

/**
 * What stands in for the camera the first time, while the models that read its pictures
 * are fetched: what is being downloaded and why, how far it has got, and a way to try
 * again when it stops. It gives way to the camera by itself once the download is whole.
 */
@Composable
internal fun ModelContent(state: Model.State, onRetry: () -> Unit, onCancel: () -> Unit) {
    val tones = LocalTones.current
    val context = LocalContext.current
    val failed = state as? Model.State.Failed
    val progress = (state as? Model.State.Downloading)?.progress ?: 0f
    Box(Modifier.fillMaxSize().background(tones.field).safeDrawingPadding()) {
        TextButton(
            onClick = onCancel,
            modifier = Modifier.padding(12.dp).height(48.dp),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.textButtonColors(containerColor = tones.onField.copy(alpha = 0.12f), contentColor = tones.onField),
        ) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp)) }

        Column(Modifier.align(Alignment.BottomStart).widthIn(max = 560.dp).padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Text(
                stringResource(
                    when (failed?.why) {
                        null -> R.string.model_title
                        Model.Why.Unusable -> R.string.model_unusable_title
                        else -> R.string.model_failed_title
                    },
                ),
                style = MaterialTheme.typography.displayMedium,
                color = tones.onField,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    when (failed?.why) {
                        null -> R.string.model_body
                        Model.Why.Offline -> R.string.model_offline
                        Model.Why.Refused -> R.string.model_refused
                        Model.Why.Unusable -> R.string.model_unusable
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                color = tones.onField.copy(alpha = 0.8f),
            )
            // The fault as the phone gave it, for whoever is asked what went wrong.
            if (failed != null && failed.detail.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(failed.detail, style = MaterialTheme.typography.bodySmall, color = tones.onField.copy(alpha = 0.6f))
            }
            Spacer(Modifier.height(28.dp))
            if (failed != null) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.height(52.dp).widthIn(min = 148.dp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(2.dp, tones.onField),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = tones.onField),
                ) { Text(stringResource(R.string.try_again), style = MaterialTheme.typography.labelLarge) }
            } else {
                val percent = (progress * 100).toInt()
                val spoken = stringResource(R.string.model_progress, Words.number(context, percent))
                Text(spoken, style = MaterialTheme.typography.headlineLarge, color = tones.onField)
                Spacer(Modifier.height(10.dp))
                // The same line that runs out along the top of the panel as the body is taken in.
                Box(Modifier.fillMaxWidth().height(10.dp).background(tones.onField.copy(alpha = 0.16f)).clearAndSetSemantics { }) {
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(10.dp).background(tones.onField))
                }
            }
        }
    }
}

/**
 * @param mirrored whether the camera's view is shown as a mirror, as the front camera's is
 * @param camera the camera's view, given whether its picture is to be shown whole: it is
 *   while getting into view, above the panel, so that the floor the feet, the mat and the
 *   sujud are on is in sight; in the small picture beside the count it is cut to fill
 * @param onSkip showing the four positions is to be left off
 * @param onReading the page that says how it reads is asked for
 * @param lips whether the lips are watched, and [mat] whether a prayer mat is looked for
 */
@Composable
internal fun SessionContent(
    view: Live.View,
    mirrored: Boolean,
    camera: @Composable (whole: Boolean) -> Unit,
    onFlip: () -> Unit,
    onFinish: () -> Unit,
    onPrayers: () -> Unit,
    onSkip: () -> Unit = {},
    onReading: () -> Unit = {},
    lips: Boolean = false,
    mat: Boolean = false,
) {
    val tones = LocalTones.current
    val context = LocalContext.current
    val density = LocalDensity.current
    // How much of the screen the panel takes, which the camera's picture keeps clear of.
    var panel by remember { mutableStateOf(IntSize.Zero) }
    val whole = !view.counting
    // With the phone on its side the panel stands beside the picture and not under it, so
    // that the picture keeps the height it has.
    val sideways = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    // A prayer has ended and nobody has been in view for a while: there is nothing left to count.
    LaunchedEffect(view.left) {
        if (view.left) onFinish()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (view.counting) Counting(view, onFinish)
        // The camera's view with the body drawn over it: the whole screen while getting
        // into view, and a small picture in the top corner while counting, so that whoever
        // prays can see what the camera sees of them. It is the same view moved, not
        // another one, so the camera isn't opened again as the count begins.
        Box(
            if (view.counting) {
                Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(TILE_EDGE)
                    .size(TILE_WIDE, TILE_TALL)
                    .clip(MaterialTheme.shapes.medium)
            } else {
                // The whole of the camera's picture, in the picture's own shape, standing on
                // the panel: what is left over is above it, where the buttons are.
                with(density) {
                    Modifier
                        .align(if (sideways) Alignment.BottomEnd else Alignment.BottomCenter)
                        .padding(
                            end = if (sideways) panel.width.toDp() else 0.dp,
                            bottom = if (sideways) 0.dp else panel.height.toDp(),
                        )
                        .aspectRatio(if (sideways) 4f / 3f else 3f / 4f)
                }
            },
        ) {
            camera(whole)
            // Where the body can't stand if the sujud is to fit, under the body itself.
            if (whole && view.hint == Hint.NO_ROOM) RoomOverlay(view.pose, mirrored, tones.signal)
            MatOverlay(view, mirrored, whole, tones.onField)
            BodyOverlay(view.pose, mirrored, whole, tones.onField)
        }
        if (!view.counting) {
            Row(
                Modifier.fillMaxWidth(if (sideways) SIDE else 1f).safeDrawingPadding().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val over = tones.field.copy(alpha = 0.82f)
                // While the positions are being shown, the way out is to leave that off.
                TextButton(
                    onClick = if (view.teaching) onSkip else onPrayers,
                    modifier = Modifier.height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.textButtonColors(containerColor = over, contentColor = tones.onField),
                ) {
                    Text(
                        stringResource(if (view.teaching) R.string.skip else R.string.earlier),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                // How it reads, and showing it the positions from this spot, a press from where the phone was stood.
                if (!view.teaching) {
                    TextButton(
                        onClick = onReading,
                        modifier = Modifier.height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.textButtonColors(containerColor = over, contentColor = tones.onField),
                    ) { Text(stringResource(R.string.reading), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp)) }
                }
                IconButton(
                    onClick = onFlip,
                    modifier = Modifier.size(48.dp).background(over, MaterialTheme.shapes.medium),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = tones.onField),
                ) { Icon(Icons.Flip, contentDescription = stringResource(R.string.switch_camera)) }
            }

            // What is in the way, in type that reads from where the body stands. The panel
            // is the field's blue while something is; it turns white once all is well, the
            // line along its top runs out as the body is taken in, and then it says that
            // the takbir is all that is waited for.
            val good = view.hint == Hint.GOOD
            val (title, more) = Words.hint(view.hint, poised = view.poised)
            val ground = if (good) tones.onField else tones.field
            val ink = if (good) tones.field else tones.onField
            val step = view.step
            // With nobody in view the phone is in the hand; with somebody, it is read from where they stand.
            val far = view.hint != Hint.NOBODY
            val place = if (sideways) {
                Modifier.align(Alignment.BottomEnd).fillMaxHeight().fillMaxWidth(1f - SIDE)
            } else {
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            }.onSizeChanged { panel = it }
            // Clear of the bar along the bottom, and on its side of whatever is cut out of that edge.
            val inset = Modifier.windowInsetsPadding(
                if (sideways) WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom) else WindowInsets.navigationBars,
            )
            if (view.teaching && step != null) {
                Showing(step, view.held, view.stuck, sideways, inset, place)
            } else Column(place.background(ground)) {
                Box(Modifier.fillMaxWidth().height(10.dp).background(ink.copy(alpha = 0.16f))) {
                    Box(Modifier.fillMaxWidth(if (good) view.ready.coerceIn(0f, 1f) else 0f).height(10.dp).background(ink))
                }
                if (sideways) Spacer(Modifier.weight(1f))
                Row(
                    inset.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 22.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        // With nobody in view, which is how the app opens: where to put the phone.
                        if (view.hint == Hint.NOBODY) {
                            Placement(
                                steps = stringResource(R.string.place_steps),
                                description = stringResource(R.string.placement_drawing),
                                modifier = Modifier.fillMaxWidth().height(132.dp),
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                        Text(
                            stringResource(title),
                            style = MaterialTheme.typography.displayMedium.let { if (far) it.copy(fontSize = 56.sp, lineHeight = 60.sp) else it },
                            color = ink,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(more),
                            style = if (far) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                            color = ink.copy(alpha = 0.8f),
                        )
                        // What the count is going by, said while there is nothing to put right.
                        if (good) {
                            Spacer(Modifier.height(12.dp))
                            Text(Words.goingBy(context, lips, mat, found = view.mat != null), style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.8f))
                        }
                        // Said once all is ready, where the positions were shown from here.
                        if (view.taught && view.poised && good) {
                            Spacer(Modifier.height(2.dp))
                            Text(stringResource(R.string.taught_in_use), style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.8f))
                        }
                        if (view.hint == Hint.NOBODY) {
                            Spacer(Modifier.height(10.dp))
                            Text(stringResource(R.string.home_private), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
                        }
                    }
                    // What is waited for, as the figure that will light first on the next page.
                    if (view.poised && good) {
                        Spacer(Modifier.width(16.dp))
                        PartIcon(Sign.TAKBIR, ink, Modifier.size(width = 56.dp, height = 112.dp).clearAndSetSemantics { })
                    }
                }
            }
        }
    }
}

/**
 * One of the four positions being waited for while they are shown: a line in four parts
 * along the top, one for each, the one waited for filling as it is held; what to do, in
 * type that reads from where the body stands; and the position as its pictogram.
 */
@Composable
private fun Showing(step: Lesson.Step, held: Float, stuck: Boolean, sideways: Boolean, inset: Modifier, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    val ink = tones.field
    val (title, more) = Words.teach(step)
    Column(modifier.background(tones.onField)) {
        Row(Modifier.fillMaxWidth().height(10.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Lesson.Step.entries.forEach { part ->
                val filled = when {
                    part.ordinal < step.ordinal -> 1f
                    part == step -> held.coerceIn(0f, 1f)
                    else -> 0f
                }
                Box(Modifier.weight(1f).fillMaxHeight().background(ink.copy(alpha = 0.16f))) {
                    Box(Modifier.fillMaxWidth(filled).fillMaxHeight().background(ink))
                }
            }
        }
        if (sideways) Spacer(Modifier.weight(1f))
        Row(
            inset.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 22.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.displayMedium, color = ink)
                Spacer(Modifier.height(4.dp))
                // Waited for too long, what is in the way is said in place of what it is for.
                Text(
                    stringResource(if (stuck) R.string.teach_stuck else more),
                    style = MaterialTheme.typography.titleLarge,
                    color = ink.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.width(16.dp))
            val sign = when (step) {
                Lesson.Step.STAND -> Sign.QIYAM
                Lesson.Step.BOW -> Sign.RUKU
                Lesson.Step.PROSTRATE -> Sign.SUJUD
                Lesson.Step.SIT -> Sign.JALSA
            }
            PartIcon(sign, ink, Modifier.size(width = 72.dp, height = 96.dp).clearAndSetSemantics { })
        }
    }
}

/**
 * The count, made to be read from where the prayer is, two or three steps away. The
 * prayer is its parts as pictograms on a floor, and over them the number of the rakaa
 * they belong to, from 1, as large as the screen allows. Whatever has to be said is a
 * panel across the top in large type: amber for what needs looking at, white when the
 * prayer has ended.
 *
 * A position the pictures are showing that isn't believed yet is said there too, as a
 * question in the largest type the panel has, and the line under the panel runs out as it
 * becomes sure: a position is checked before the count moves on, and this is where that
 * can be seen from where the prayer is made, in time to stand straight if it is wrong.
 */
@Composable
private fun Counting(view: Live.View, onFinish: () -> Unit) {
    val tones = LocalTones.current
    val context = LocalContext.current

    val ended = view.endedMs
    val unseen = !view.seeing && ended == null
    val noted = view.short.isNotEmpty()
    // What is being read and not yet believed. It is asked in the colours the panel has,
    // so the panel doesn't change colour at every change of position.
    val doubt = view.reading?.takeIf { ended == null && !unseen }
    // One thing said at most: the prayer just ended, the body out of sight, a position in
    // doubt, or what the last rakaa was short of.
    val said: Said? = when {
        ended != null -> Said(stringResource(R.string.ended_title), Words.length(context, ended), tones.onField, tones.field)
        unseen -> Said(null, stringResource(R.string.not_seeing), tones.signal, tones.onSignal)
        doubt != null -> Said(
            null, stringResource(Words.reading(doubt)),
            if (noted) tones.signal else Color.Transparent, if (noted) tones.onSignal else tones.onField, large = true,
        )
        // What was missed first and largest, and under it which rakaa: the number of the
        // rakaa you are in stands just below, and the two are not to be read as one.
        noted -> Said(null, Words.miss(context, view.short), tones.signal, tones.onSignal, under = stringResource(R.string.in_rakaa, view.shortRakaa))
        else -> null
    }
    // What is said, in the type it is said in.
    val words: @Composable (Said, Color) -> Unit = { it, ink ->
        if (it.over != null) Text(it.over, style = MaterialTheme.typography.titleMedium, color = ink)
        if (it.under != null) {
            Missed(it.text, it.under, ink)
        } else if (it.large) {
            Fitted(it.text, MaterialTheme.typography.displayMedium, ink, Modifier.fillMaxWidth())
        } else {
            Text(it.text, style = MaterialTheme.typography.headlineLarge, color = ink)
        }
    }
    // The line that runs out as a position in doubt becomes sure, the one the camera
    // page runs before Ready. It keeps its place when nothing is in doubt, so what is
    // under it doesn't move.
    val sure: @Composable (Color) -> Unit = { ink ->
        Box(
            Modifier.fillMaxWidth().height(SURE_LINE)
                .background(if (doubt != null) ink.copy(alpha = 0.16f) else Color.Transparent)
                .clearAndSetSemantics { },
        ) {
            if (doubt != null) Box(Modifier.fillMaxWidth(view.sure.coerceIn(0f, 1f)).fillMaxHeight().background(ink))
        }
    }
    val finish: @Composable (Modifier, Color) -> Unit = { place, ink ->
        OutlinedButton(
            onClick = onFinish,
            modifier = place.height(48.dp),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(2.dp, ink),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ink),
        ) { Text(stringResource(R.string.finish), style = MaterialTheme.typography.labelLarge) }
    }
    // Along the top, beside the camera's picture and as tall as it: how long the prayer has
    // taken so far, or what has to be said in its place, and the way out. It is always
    // there, so the number under it doesn't move when something is said.
    val band: @Composable (Modifier) -> Unit = { inner ->
        val ink = said?.ink ?: tones.onField
        Column(Modifier.fillMaxWidth().background(said?.ground ?: Color.Transparent).then(inner)) {
            Column(
                Modifier
                    .padding(top = TILE_EDGE, bottom = TILE_EDGE)
                    .padding(start = 20.dp, end = TILE_EDGE + TILE_WIDE + 14.dp)
                    .height(TILE_TALL),
            ) {
                if (said != null) {
                    words(said, ink)
                } else {
                    Text(
                        view.elapsedMs?.let { Words.clock(context, it) }.orEmpty(),
                        style = MaterialTheme.typography.displayMedium,
                        color = ink,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    finish(Modifier.widthIn(min = 132.dp), ink)
                    // The clock gives up its place to what is said and goes on beside the button.
                    val clock = view.elapsedMs
                    if (said != null && clock != null) {
                        Spacer(Modifier.width(14.dp))
                        Text(Words.clock(context, clock), style = MaterialTheme.typography.headlineMedium, color = ink)
                    }
                }
            }
            sure(ink)
        }
    }
    // On its side, what is said has the room over the figures, between the number and the
    // camera's picture, and nothing else is in it: it is always there too, as tall
    // whether or not anything is said.
    val plate: @Composable (Modifier) -> Unit = { inner ->
        val ink = said?.ink ?: tones.onField
        Column(Modifier.fillMaxWidth().background(said?.ground ?: Color.Transparent).then(inner)) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = TILE_EDGE).height(PLATE_TALL), verticalArrangement = Arrangement.Center) {
                if (said != null) words(said, ink)
            }
            sure(ink)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(tones.field).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        if (maxWidth > maxHeight) {
            // On its side: the number of the rakaa you are in has the whole height at one
            // side, the figures and the name of the part the middle, and the camera's
            // picture, the clock and the way out are one column at the other edge.
            val rakaa = turn(view).rakaa
            val faint = lerp(tones.field, tones.onField, 0.26f)
            Row(Modifier.fillMaxSize()) {
                Crossfade(
                    targetState = rakaa,
                    modifier = Modifier.weight(0.8f).fillMaxHeight().statusBarsPadding().navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 16.dp).clearAndSetSemantics { },
                    animationSpec = tween(durationMillis = 420),
                    label = "rakaa",
                ) { number ->
                    if (number > 0) Numeral(Words.number(context, number), if (unseen) faint else tones.onField, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    plate(Modifier.statusBarsPadding())
                    Steps(view, unseen, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).padding(top = 6.dp), numbered = false)
                    Spacer(Modifier.navigationBarsPadding().height(12.dp))
                }
                Column(
                    Modifier.width(TILE_WIDE + TILE_EDGE * 2).fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(horizontal = TILE_EDGE),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The camera's picture stands here, put there by the page.
                    Spacer(Modifier.height(TILE_EDGE + TILE_TALL + 8.dp))
                    view.elapsedMs?.let {
                        Fitted(Words.clock(context, it), MaterialTheme.typography.displayMedium, tones.onField, Modifier.fillMaxWidth(), center = true)
                    }
                    Spacer(Modifier.weight(1f))
                    finish(Modifier.fillMaxWidth(), tones.onField)
                    Spacer(Modifier.height(TILE_EDGE))
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                band(Modifier.statusBarsPadding())
                Steps(view, unseen, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).padding(top = 6.dp))
                Spacer(Modifier.navigationBarsPadding().height(20.dp))
            }
        }
    }
}

/**
 * Something said beside the camera's picture: a line over it, the words, and the colours it is said in.
 *
 * @param large whether it is one word or two in the largest type the panel has, made smaller only to fit
 * @param under what the words go on to say, under them and smaller, the two read as one sentence
 */
private class Said(val over: String?, val text: String, val ground: Color, val ink: Color, val large: Boolean = false, val under: String? = null)

/**
 * What a rakaa was short of, and under it which rakaa, read as one sentence: "No ruku",
 * "in rakaa 2". The first is in the largest type the panel has where it fits on a line,
 * a little smaller where that is all it takes, and on two lines of the next size down
 * where it is longer than that, with the line under it smaller to match.
 */
@Composable
private fun Missed(text: String, under: String, color: Color) {
    val measurer = rememberTextMeasurer()
    val large = MaterialTheme.typography.displayMedium
    val less = MaterialTheme.typography.headlineLarge
    BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
        val wide = remember(text, large) { measurer.measure(text, large, softWrap = false, maxLines = 1).size.width }
        val room = constraints.maxWidth
        val fits = if (constraints.hasBoundedWidth && wide > room && wide > 0) room.toFloat() / wide else 1f
        // No smaller on one line than the size it would have on two.
        val one = fits >= less.fontSize.value / large.fontSize.value
        Column {
            Text(
                text,
                style = if (!one) less else if (fits < 1f) large.copy(fontSize = large.fontSize * fits) else large,
                color = color, maxLines = if (one) 1 else 2, softWrap = !one, overflow = TextOverflow.Ellipsis,
            )
            Text(under, style = if (one) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
        }
    }
}

/** One line of type as large as [style] makes it, or as large as fits the width it has. Its height stays the style's. */
@Composable
private fun Fitted(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, center: Boolean = false) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
        val wide = remember(text, style) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width }
        val room = constraints.maxWidth
        val fits = if (constraints.hasBoundedWidth && wide > room && wide > 0) room.toFloat() / wide else 1f
        Text(
            text,
            style = if (fits < 1f) style.copy(fontSize = style.fontSize * fits) else style,
            color = color, maxLines = 1, softWrap = false,
        )
    }
}

/** How tall the room for what is said is with the phone on its side, over the figures. */
private val PLATE_TALL = 108.dp

/** How thick the line under the panel is that runs out as a position in doubt becomes sure. */
private val SURE_LINE = 10.dp

/** The camera's picture while counting, and how far it stands from the screen's edges. */
private val TILE_WIDE = 120.dp
private val TILE_TALL = 160.dp
/** How much of the width the camera's picture has while getting into view with the phone on its side; the panel has the rest. */
private const val SIDE = 0.5f

private val TILE_EDGE = 12.dp

/**
 * A part of the prayer as the carousel shows it: its pictogram, its name and how it stands.
 *
 * @param opens whether a new rakaa begins with it, the one before it being over
 */
internal data class Stage(val sign: Sign, @StringRes val name: Int, val mark: Mark = Mark.SEEN, val opens: Boolean = false)

/**
 * Where the prayer is: the part the body is in, the one before it and the one that comes
 * next, where that is known. [key] is different for every part of every rakaa, and
 * [rakaa] is the number of the rakaa the part the body is in belongs to, from 1.
 */
internal data class Turn(val before: Stage?, val now: Stage, val after: Stage?, val key: Any, val rakaa: Int = 1)

/**
 * Where the prayer is, from what has been seen of it.
 *
 * A rakaa is the standing, the ruku, the rising from it, a sujud, the sitting and the
 * second sujud, and its parts follow one another in that order. Before the first standing
 * comes the takbir, and nowhere else. The tashahhud is the sitting after a rakaa, and is
 * only shown coming after an even one, where it is due. The salam is only shown coming
 * once a prayer has had three rakaat or more and is sitting after them; after two there
 * may be more of the prayer to come, so nothing is shown as next.
 *
 * A standing that follows another rakaa [opens][Stage.opens] its own: the carousel parts
 * it from what stands before it, the second sujud or the tashahhud of the rakaa that is
 * over. The first standing, after the takbir, parts nothing.
 */
internal fun turn(view: Live.View): Turn {
    val steps = view.steps
    val last = view.finished
    val qiyam = Stage(Sign.QIYAM, R.string.check_qiyam)
    val ruku = Stage(Sign.RUKU, R.string.check_ruku)
    val itidal = Stage(Sign.ITIDAL, R.string.stage_rise)
    val first = Stage(Sign.SUJUD, R.string.check_sujud_1)
    val jalsa = Stage(Sign.JALSA, R.string.stage_sit)
    val second = Stage(Sign.SUJUD, R.string.check_sujud_2)
    val tashahhud = Stage(Sign.TASHAHHUD, R.string.check_tashahhud)
    val salam = Stage(Sign.SALAM, R.string.check_salam)
    fun seen(stage: Stage, seen: Boolean) = stage.copy(mark = if (seen) Mark.SEEN else Mark.MISSED)
    // How the rakaa before this one ended: its tashahhud where it was sat for, or its second sujud.
    fun tail(): Stage? = when {
        last == null -> seen(Stage(Sign.TAKBIR, R.string.check_takbir), view.takbir)
        view.tashahhud -> tashahhud
        else -> seen(second, last.sujud >= 2)
    }
    // The rakaa in progress, counted from 1; the one just finished while none is.
    val rakaa = if (steps.stood && steps.sujud < 2) view.count + 1 else view.count

    // What comes after a second sujud: the tashahhud after an even rakaa, the standing after
    // the first, and after a third it may be either.
    val onward = when {
        view.count % 2 == 0 -> tashahhud
        view.count == 1 -> qiyam.copy(opens = true)
        else -> null
    }
    // No rakaa is in progress: the last one is over and the body hasn't stood for another.
    val between = !steps.stood && last != null
    // Sitting on after a rakaa is the tashahhud where one is due, after an even rakaa. After
    // an odd one it is taken for the tashahhud only once it has lasted as long as one, since
    // some sit for a moment before standing up.
    val sitting = between && when (view.posture) {
        Posture.SITTING -> view.count % 2 == 0 || view.tashahhud
        Posture.MOVING -> view.tashahhud
        else -> false
    }

    val (before, now, after) = when {
        view.salam -> Triple(tashahhud.copy(mark = if (view.tashahhud) Mark.SEEN else Mark.WAITING), salam, null)
        sitting -> Triple(seen(second, last!!.sujud >= 2), tashahhud, if (view.count >= 3) salam else null)
        // A sujud made from the sitting, as the two of forgetfulness are.
        between && view.posture == Posture.PROSTRATING -> Triple(tashahhud, second.copy(name = R.string.check_sujud), tashahhud)
        // Getting up from the second sujud, or sitting for a moment after it.
        between && view.posture != Posture.STANDING && view.posture != Posture.BOWING ->
            Triple(seen(jalsa, last!!.sat), seen(second, last.sujud >= 2), onward)
        steps.sujud >= 2 -> Triple(seen(jalsa, steps.sat), second, onward)
        steps.sujud == 1 && view.posture == Posture.SITTING -> Triple(first, jalsa, second)
        steps.sujud == 1 -> Triple(if (steps.ruku) seen(itidal, steps.rose) else seen(ruku, false), first, jalsa)
        view.posture == Posture.BOWING || (steps.ruku && !steps.rose && view.posture != Posture.STANDING) -> Triple(qiyam, ruku, itidal)
        steps.ruku -> Triple(ruku, itidal, first)
        else -> Triple(tail(), qiyam.copy(opens = last != null), ruku)
    }
    // Counted from 1: before anything of the first rakaa has been seen it is still the first.
    return Turn(before, now, after, key = Triple(rakaa, now.name, view.salam), rakaa = rakaa.coerceAtLeast(1))
}

/**
 * Where the prayer is, as a row of three pictograms that moves along as the body does,
 * with the name of the part it is in under the middle one, in type that reads from where
 * the prayer is made, and, over the row, the number of the rakaa each part belongs to.
 * While the lips are seen moving in a part where something is recited, the speech bubble
 * of the figure in the middle has three dots in it. The part that comes next stands
 * brighter as the pictures come to show it.
 *
 * @param unseen whether the camera has lost the body: the numbers go faint, so that shows from afar too
 */
@Composable
private fun Steps(view: Live.View, unseen: Boolean, modifier: Modifier = Modifier, numbered: Boolean = true) {
    val tones = LocalTones.current
    val context = LocalContext.current
    val turn = turn(view)
    val speaking = view.speaking && view.endedMs == null
    val number = stringResource(R.string.rakaa_number, turn.rakaa)
    val spoken = if (speaking) stringResource(R.string.joined, number, stringResource(R.string.lips_moving)) else number
    // How far the pictures have come to showing the part that stands next in the row.
    val nearing = turn.after?.takeIf { view.reading == it.sign.posture() }?.let { view.sure } ?: 0f
    BoxWithConstraints(modifier) {
        // The figures keep the height they had under the number; on a low screen they share
        // it. Where the number stands beside the row and not over it, they have it all.
        val figures = if (!numbered) Dp.Unspecified else if (maxHeight * 0.5f < 196.dp) maxHeight * 0.5f else 196.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Carousel(
                before = turn.before?.let { Slide(it.sign, it.mark, it.opens) },
                now = Slide(turn.now.sign, turn.now.mark, turn.now.opens),
                after = turn.after?.let { Slide(it.sign, it.mark, it.opens) },
                turn = turn.key,
                modifier = Modifier.fillMaxWidth().weight(1f).clearAndSetSemantics { contentDescription = spoken },
                rakaa = if (numbered) turn.rakaa else 0,
                label = { Words.number(context, it) },
                figures = figures,
                dim = unseen,
                speaking = speaking,
                nearing = nearing,
            )
            Spacer(Modifier.height(8.dp))
            Fitted(
                stringResource(turn.now.name),
                MaterialTheme.typography.displayMedium.copy(fontSize = 40.sp, lineHeight = 48.sp),
                tones.onField, Modifier.fillMaxWidth(), center = true,
            )
        }
    }
}

/** The position the body is in while it makes a part of the prayer. */
private fun Sign.posture(): Posture = when (this) {
    Sign.TAKBIR, Sign.QIYAM, Sign.ITIDAL -> Posture.STANDING
    Sign.RUKU -> Posture.BOWING
    Sign.SUJUD -> Posture.PROSTRATING
    Sign.JALSA, Sign.TASHAHHUD, Sign.SALAM -> Posture.SITTING
}

/**
 * How a picture of the camera's lies in the room it is drawn in, as the camera's own
 * view lays it: whole and in the middle, or scaled to fill the room with its overhang cut.
 */
private fun fit(room: Size, wide: Float, tall: Float, whole: Boolean): Float =
    if (whole) min(room.width / wide, room.height / tall) else max(room.width / wide, room.height / tall)

/**
 * The room the sujud needs, drawn over the camera's view while it is what is in the way:
 * the part of the picture the body has to stand clear of and doesn't, hatched, with a
 * broken line along its edge. Facing the camera that is a band along the foot of the
 * picture, which the feet have to be above; seen from the side it is a band down the edge
 * the body faces, or a narrower one down the edge behind it. An edge the body already
 * stands clear of has none.
 */
@Composable
private fun RoomOverlay(pose: Pose?, mirrored: Boolean, color: Color) {
    val room = pose?.crowded() ?: return
    if (pose.width <= 0f || pose.height <= 0f) return
    val spoken = stringResource(R.string.room_drawing)
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = spoken }) {
        val scale = fit(size, pose.width, pose.height, whole = true)
        val left = (size.width - pose.width * scale) / 2
        val top = (size.height - pose.height * scale) / 2
        // A place in the picture, on the screen.
        fun place(x: Float, y: Float): Offset {
            val across = left + x * scale
            return Offset(if (mirrored) size.width - across else across, top + y * scale)
        }
        val heavy = 4.dp.toPx()
        val broken = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 9.dp.toPx()))
        // A band between two corners of the picture, and the edge of it the body has to keep to the other side of.
        fun band(fromX: Float, fromY: Float, toX: Float, toY: Float, edgeFrom: Offset, edgeTo: Offset) {
            val a = place(fromX, fromY)
            val b = place(toX, toY)
            val box = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))
            clipRect(box.left, box.top, box.right, box.bottom) {
                drawRect(color.copy(alpha = 0.16f), box.topLeft, box.size)
                val gap = 16.dp.toPx()
                var at = box.left - box.height
                while (at < box.right) {
                    drawLine(color.copy(alpha = 0.7f), Offset(at, box.bottom), Offset(at + box.height, box.top), strokeWidth = heavy)
                    at += gap
                }
            }
            drawLine(color, edgeFrom, edgeTo, strokeWidth = heavy, pathEffect = broken)
        }
        // Too thin to see is drawn as wide as can be seen.
        val least = 0.02f
        if (room.below > 0f) {
            val y = pose.height - max(room.below, least * pose.height)
            band(0f, y, pose.width, pose.height, place(0f, y), place(pose.width, y))
        }
        if (room.left > 0f) {
            val x = max(room.left, least * pose.width)
            band(0f, 0f, x, pose.height, place(x, 0f), place(x, pose.height))
        }
        if (room.right > 0f) {
            val x = pose.width - max(room.right, least * pose.width)
            band(x, 0f, pose.width, pose.height, place(x, 0f), place(x, pose.height))
        }
    }
}

/**
 * The prayer mat as it was made out, drawn over the camera's view where it lies: its
 * outline in a line heavy enough to see that it was found, its head end, which is what
 * the count goes by, filled, and the whole of it filled in while that end being covered
 * is what says the body is down.
 */
@Composable
private fun MatOverlay(view: Live.View, mirrored: Boolean, whole: Boolean, color: Color) {
    val corners = view.mat ?: return
    if (corners.size != 4 || view.matWide <= 0f || view.matTall <= 0f) return
    val spoken = stringResource(R.string.mat_drawing)
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = spoken }) {
        val scale = fit(size, view.matWide, view.matTall, whole)
        val left = (size.width - view.matWide * scale) / 2
        val top = (size.height - view.matTall * scale) / 2
        fun place(x: Float, y: Float): Offset {
            val across = left + x * scale
            return Offset(if (mirrored) size.width - across else across, top + y * scale)
        }
        fun round(points: List<Offset>) = Path().apply {
            points.forEachIndexed { index, at -> if (index == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) }
            close()
        }
        val at = corners.map { place(it.x, it.y) }
        val outline = round(at)
        // The two corners of the foot end come first, then the two of the head end, going
        // round. The head end is the last three tenths of the mat's length, where it is watched.
        val head = round(listOf(lerp(at[0], at[3], 0.7f), lerp(at[1], at[2], 0.7f), at[2], at[3]))
        if (view.byMat) drawPath(outline, color.copy(alpha = 0.35f))
        drawPath(head, color.copy(alpha = 0.45f))
        drawPath(outline, color, style = Stroke(max(size.minDimension / 80f, 2.5.dp.toPx()), join = StrokeJoin.Round))
    }
}

/** The body as the camera reads it, both its sides, drawn over the camera's view where the body is. */
@Composable
private fun BodyOverlay(pose: Pose?, mirrored: Boolean, whole: Boolean, color: Color) {
    if (pose == null || pose.width <= 0f || pose.height <= 0f) return
    Canvas(Modifier.fillMaxSize()) {
        // Laid as the camera's view lays its picture, so the body drawn lands where the body is.
        val scale = fit(size, pose.width, pose.height, whole)
        val left = (size.width - pose.width * scale) / 2
        val top = (size.height - pose.height * scale) / 2
        fun place(point: Point): Offset {
            val x = left + point.x * scale
            return Offset(if (mirrored) size.width - x else x, top + point.y * scale)
        }
        // As heavy as the picture is large, so the body reads in the small one too.
        val heavy = max(size.minDimension / 58f, 4.dp.toPx())
        fun limb(vararg joints: Point?) {
            for (i in 0 until joints.size - 1) {
                val a = joints[i] ?: continue
                val b = joints[i + 1] ?: continue
                if (a.sure < 0.5f || b.sure < 0.5f) continue
                drawLine(color, place(a), place(b), strokeWidth = heavy, cap = StrokeCap.Round)
            }
        }
        for (side in listOf(pose.left, pose.right)) {
            limb(side[Joint.SHOULDER], side[Joint.HIP], side[Joint.KNEE], side[Joint.ANKLE], side[Joint.TOE])
            limb(side[Joint.SHOULDER], side[Joint.ELBOW], side[Joint.WRIST])
        }
        limb(pose.left[Joint.SHOULDER], pose.right[Joint.SHOULDER])
        limb(pose.left[Joint.HIP], pose.right[Joint.HIP])
        // A ring for the head, so the face stays in view.
        val body = pose.body()
        if (body != null && body.ear.sure >= 0.5f) {
            val ears = listOfNotNull(pose.left[Joint.EAR], pose.right[Joint.EAR]).filter { it.sure >= 0.5f }
            val middle = Offset(ears.map { place(it).x }.average().toFloat(), ears.map { place(it).y }.average().toFloat())
            drawCircle(color, radius = 0.26f * body.torso * scale, center = middle, style = Stroke(heavy))
        }
        for (side in listOf(pose.left, pose.right)) {
            listOfNotNull(side[Joint.SHOULDER], side[Joint.HIP], side[Joint.KNEE], side[Joint.ANKLE]).filter { it.sure >= 0.5f }.forEach {
                drawCircle(color, radius = heavy * 1.15f, center = place(it))
            }
        }
    }
}
