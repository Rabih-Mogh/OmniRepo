package app.rakaat.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import app.rakaat.core.Joint
import app.rakaat.core.Point
import app.rakaat.core.Pose
import app.rakaat.core.Posture
import app.rakaat.core.body
import app.rakaat.core.Steps
import app.rakaat.data.Store
import app.rakaat.pose.Model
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
    // The field runs to the bottom of the screen here, so the buttons under it are light too.
    DisposableEffect(Unit) {
        val activity = context as? ComponentActivity
        val light = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        activity?.enableEdgeToEdge(light, light)
        onDispose { activity?.enableEdgeToEdge(statusBarStyle = light) }
    }
    BackHandler(onBack = onFinish)
    // A prayer is kept as soon as its salam ends it, not only at Finish.
    LaunchedEffect(view.ended) {
        Live.ended().forEach { Store.add(context, it) }
    }

    // The camera is only opened once what reads its pictures is on the phone.
    val model by Model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model == Model.State.Missing) { Model.prepare(context) }
    if (model != Model.State.Ready) {
        ModelContent(model, onRetry = { Model.prepare(context) }, onCancel = onFinish)
        return
    }

    SessionContent(
        view = view,
        mirrored = front,
        camera = { Eye(front, Modifier.fillMaxSize(), Live::see) },
        onFlip = { Store.useFront(context, !front) },
        onFinish = onFinish,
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
    // A prayer has ended and nobody has been in view for a while: there is nothing left to count.
    LaunchedEffect(view.left) {
        if (view.left) onFinish()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        camera()
        if (view.counting) {
            Counting(view, onFinish)
        } else {
            BodyOverlay(view.pose, mirrored, tones.onField)

            Row(
                Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val over = tones.field.copy(alpha = 0.82f)
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.textButtonColors(containerColor = over, contentColor = tones.onField),
                ) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp)) }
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
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(ground)) {
                Box(Modifier.fillMaxWidth().height(10.dp).background(ink.copy(alpha = 0.16f))) {
                    Box(Modifier.fillMaxWidth(if (good) view.ready.coerceIn(0f, 1f) else 0f).height(10.dp).background(ink))
                }
                Row(
                    Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 22.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(title), style = MaterialTheme.typography.displayMedium, color = ink)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(more), style = MaterialTheme.typography.titleLarge, color = ink.copy(alpha = 0.8f))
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
 * The count, made to be read from where the prayer is, two or three steps away. The
 * number is as large as the screen allows. Under it the prayer is its parts as
 * pictograms on a floor. Whatever has to be said is a panel across the top in large
 * type: amber for what needs looking at, white when the prayer has ended.
 */
@Composable
private fun Counting(view: Live.View, onFinish: () -> Unit) {
    val tones = LocalTones.current
    val context = LocalContext.current

    // The number swells for a moment as it goes up.
    val swell = remember { Animatable(1f) }
    LaunchedEffect(view.count) {
        if (view.count > 0) {
            swell.snapTo(1.12f)
            swell.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }

    val ended = view.endedMs
    val unseen = !view.seeing && ended == null
    val spoken = pluralStringResource(R.plurals.rakaat, view.count, view.count)
    val shown = Words.number(context, view.count)
    val number: @Composable (Modifier) -> Unit = { modifier ->
        BigNumber(
            shown,
            // Faint while the camera has lost the body, so that shows from afar too.
            if (unseen) lerp(tones.field, tones.onField, 0.26f) else tones.onField,
            modifier
                .graphicsLayer {
                    scaleX = swell.value
                    scaleY = swell.value
                }
                .clearAndSetSemantics { contentDescription = spoken },
        )
    }
    // One panel at most: the prayer just ended, the body out of sight, or what the last rakaa was short of.
    val panel: (@Composable (Modifier) -> Unit)? = when {
        ended != null -> {
            { Panel(stringResource(R.string.ended_title), Words.length(context, ended), tones.onField, tones.field, it) }
        }
        unseen -> {
            { Panel(null, stringResource(R.string.not_seeing), tones.signal, tones.onSignal, it) }
        }
        view.short.isNotEmpty() -> {
            { Panel(stringResource(R.string.rakaa_number, view.shortRakaa), Words.miss(context, view.short), tones.signal, tones.onSignal, it) }
        }
        else -> null
    }
    // How long the prayer has taken so far, and the way out.
    val foot: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                view.elapsedMs?.let { Words.clock(context, it) }.orEmpty(),
                style = MaterialTheme.typography.headlineLarge,
                color = tones.onField,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onFinish,
                modifier = Modifier.height(52.dp).widthIn(min = 148.dp),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(2.dp, tones.onField),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = tones.onField),
            ) { Text(stringResource(R.string.finish), style = MaterialTheme.typography.labelLarge) }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(tones.field).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        if (maxWidth > maxHeight) {
            // On its side: the number takes the height, everything else stands beside it.
            Row(Modifier.fillMaxSize()) {
                number(Modifier.weight(1f).fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(20.dp))
                Column(Modifier.weight(0.85f).fillMaxHeight()) {
                    if (panel != null) panel(Modifier.statusBarsPadding()) else Spacer(Modifier.statusBarsPadding())
                    Steps(view, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).padding(top = 12.dp))
                    foot(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp))
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                if (panel != null) panel(Modifier.statusBarsPadding()) else Spacer(Modifier.statusBarsPadding())
                number(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp))
                Steps(view, Modifier.fillMaxWidth().height(232.dp).padding(horizontal = 16.dp))
                foot(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp))
            }
        }
    }
}

/**
 * Something that has to be seen from across the room: a panel of flat colour from edge to
 * edge, its words set large from the leading edge. [inner] keeps the words clear of the
 * clock and the battery while the colour runs up behind them.
 */
@Composable
private fun Panel(over: String?, text: String, ground: Color, ink: Color, inner: Modifier) {
    Column(Modifier.fillMaxWidth().background(ground).then(inner).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 14.dp)) {
        if (over != null) Text(over, style = MaterialTheme.typography.titleLarge, color = ink)
        Text(text, style = MaterialTheme.typography.displayMedium, color = ink)
    }
}

/**
 * A part of the prayer as the carousel shows it: its pictogram, its name and how it stands.
 *
 * @param opens whether a new rakaa begins with it, the one before it being over
 */
internal data class Stage(val sign: Sign, @StringRes val name: Int, val mark: Mark = Mark.SEEN, val opens: Boolean = false)

/**
 * Where the prayer is: the part the body is in, the one before it and the one that comes
 * next, where that is known. [key] is different for every part of every rakaa.
 */
internal data class Turn(val before: Stage?, val now: Stage, val after: Stage?, val key: Any)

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
    val itidal = Stage(Sign.ITIDAL, R.string.check_rise)
    val first = Stage(Sign.SUJUD, R.string.check_sujud_1)
    val jalsa = Stage(Sign.JALSA, R.string.check_sit)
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
    return Turn(before, now, after, key = Triple(rakaa, now.name, view.salam))
}

/**
 * Where the prayer is, as a row of three pictograms that moves along as the body does,
 * with the name of the part it is in under the middle one.
 */
@Composable
private fun Steps(view: Live.View, modifier: Modifier = Modifier) {
    val tones = LocalTones.current
    val turn = turn(view)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Carousel(
            before = turn.before?.let { Slide(it.sign, it.mark, it.opens) },
            now = Slide(turn.now.sign, turn.now.mark, turn.now.opens),
            after = turn.after?.let { Slide(it.sign, it.mark, it.opens) },
            turn = turn.key,
            modifier = Modifier.fillMaxWidth().weight(1f).clearAndSetSemantics { },
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(turn.now.name), style = MaterialTheme.typography.titleLarge, color = tones.onField, maxLines = 1)
    }
}

/** The body as the camera reads it, both its sides, drawn over the camera's view where the body is. */
@Composable
private fun BodyOverlay(pose: Pose?, mirrored: Boolean, color: Color) {
    if (pose == null || pose.width <= 0f || pose.height <= 0f) return
    Canvas(Modifier.fillMaxSize()) {
        // The camera's view is scaled to fill the screen and centred; so is this.
        val scale = max(size.width / pose.width, size.height / pose.height)
        val left = (size.width - pose.width * scale) / 2
        val top = (size.height - pose.height * scale) / 2
        fun place(point: Point): Offset {
            val x = left + point.x * scale
            return Offset(if (mirrored) size.width - x else x, top + point.y * scale)
        }
        fun limb(vararg joints: Point?) {
            for (i in 0 until joints.size - 1) {
                val a = joints[i] ?: continue
                val b = joints[i + 1] ?: continue
                if (a.sure < 0.5f || b.sure < 0.5f) continue
                drawLine(color, place(a), place(b), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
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
            drawCircle(color, radius = 0.26f * body.torso * scale, center = middle, style = Stroke(7.dp.toPx()))
        }
        for (side in listOf(pose.left, pose.right)) {
            listOfNotNull(side[Joint.SHOULDER], side[Joint.HIP], side[Joint.KNEE], side[Joint.ANKLE]).filter { it.sure >= 0.5f }.forEach {
                drawCircle(color, radius = 8.dp.toPx(), center = place(it))
            }
        }
    }
}
