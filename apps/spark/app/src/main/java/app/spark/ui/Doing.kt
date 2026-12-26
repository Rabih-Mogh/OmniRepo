package app.spark.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Look
import app.spark.core.Point
import app.spark.core.Scene
import app.spark.core.Step
import kotlin.random.Random

/*
 * The steps where the learner does something other than pick: type a number into the gap in a
 * line of working, pair things off, drag a piece to where it belongs, set a quantity and run
 * an experiment. Each is drawn on the board, like the rest of a lesson.
 */

/** What can be typed into a gap: at most this many characters. */
private const val TYPED = 8

/**
 * A line of working with a gap, and keys to fill it with. Once the step is done the gap
 * holds the right number.
 */
@Composable
internal fun FillStep(step: Step.Fill, phase: Phase, solved: Boolean, onReady: (Boolean) -> Unit, answer: (String) -> Unit, judge: (() -> Boolean) -> Unit) {
    var typed by remember { mutableStateOf("") }
    val feel = rememberFeel()
    val line = stringResource(R.string.lesson_answer, plain(step.answer) + if (step.after.isEmpty()) "" else " " + step.after)
    LaunchedEffect(Unit) {
        answer(line)
        judge { typed.replace('−', '-').toDoubleOrNull()?.let(step::right) == true }
    }
    fun type(key: String) {
        val next = when {
            key == DELETE -> typed.dropLast(1)
            typed.length >= TYPED -> typed
            key == "." -> if ('.' in typed) typed else typed + "."
            // A minus sign goes in front, and a second press takes it off again.
            key == "−" -> if (typed.startsWith("−")) typed.drop(1) else "−$typed"
            else -> typed + key
        }
        if (next != typed) feel(Chime.TAP)
        typed = next
        onReady(next.replace('−', '-').toDoubleOrNull() != null)
    }

    Question(step)
    val done = phase == Phase.DONE
    val gap = stringResource(R.string.fill_gap)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (step.before.isNotEmpty()) Text(step.before, style = MaterialTheme.typography.titleLarge)
        Box(
            Modifier
                .widthIn(min = 64.dp)
                .border(2.dp, if (done) Right.ink else if (phase == Phase.MISSED) MaterialTheme.colorScheme.outline else Amber.fill, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .semantics { contentDescription = gap },
            Alignment.Center,
        ) {
            // Done with, the gap shows what belongs in it, whatever was typed.
            Text(if (done) plain(step.answer).replace('-', '−') else typed.ifEmpty { " " }, style = MaterialTheme.typography.titleLarge, color = if (done) Right.ink else Color.Unspecified)
        }
        if (step.after.isNotEmpty()) Text(step.after, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (done && !solved && typed.isNotEmpty()) {
        Text(stringResource(R.string.fill_typed, typed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (phase == Phase.ASKING) {
        // The keys a number needs. The minus sign is always among them: offered only where the answer is below zero, it would give that away.
        Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp)) {
            for (row in KEYS) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    for (key in row) {
                        val name = if (key == DELETE) stringResource(R.string.fill_delete) else key
                        Surface(
                            onClick = { type(key) },
                            modifier = Modifier.weight(1f).height(46.dp).semantics { contentDescription = name },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(key, style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                }
            }
        }
    }
}

private const val DELETE = "⌫"
private val KEYS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("−", ".", "0", DELETE))

/**
 * Two columns to pair off: a tap on the left, then on its partner on the right. A pair
 * shares a number. Once the step is done the right-hand column is set in its right order.
 */
@Composable
internal fun MatchStep(step: Step.Match, seed: Int, phase: Phase, onReady: (Boolean) -> Unit, answer: (String) -> Unit, judge: (() -> Boolean) -> Unit) {
    // Shuffled until no partner sits opposite its own, so the page doesn't give a pair away.
    val shown = remember { Random(seed).let { random -> generateSequence { step.right.shuffled(random) }.take(20).firstOrNull { order -> order.indices.none { order[it] == step.right[it] } } ?: step.right.reversed() } }
    val links = remember { mutableStateMapOf<Int, Int>() }
    var held by remember { mutableStateOf<Int?>(null) }
    val feel = rememberFeel()
    val line = step.left.indices.joinToString(", ") { step.left[it] + " → " + step.right[it] }
    LaunchedEffect(Unit) {
        answer(line)
        judge { links.size == step.left.size && links.all { (left, right) -> shown[right] == step.right[left] } }
    }
    val open = phase == Phase.ASKING
    val done = phase == Phase.DONE

    Question(step)
    if (open) Text(stringResource(R.string.match_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    // Row by row, so that a thing on the left and the one opposite it are the same height however their words wrap.
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        for (i in step.left.indices) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(14.dp)) {
                Tile(step.left[i], number = if (done) i + 1 else links[i]?.let { i + 1 }, held = held == i, right = done, enabled = open, Modifier.weight(1f).fillMaxHeight()) {
                    // A tap on one already paired lets it go; otherwise it is held, waiting for its partner.
                    if (links.remove(i) != null) feel(Chime.POP) else feel(Chime.TAP)
                    held = if (held == i) null else i
                    onReady(links.size == step.left.size)
                }
                // Done with, each partner is set opposite its own.
                val text = if (done) step.right[i] else shown[i]
                val with = if (done) i else links.entries.firstOrNull { it.value == i }?.key
                Tile(text, number = with?.let { it + 1 }, held = false, right = done, enabled = open, Modifier.weight(1f).fillMaxHeight()) {
                    val from = held
                    if (from != null) {
                        links.entries.removeAll { it.value == i }
                        links[from] = i
                        held = null
                        feel(Chime.TAP, Chime.tune(links.size + 1))
                    } else if (links.entries.removeAll { it.value == i }) {
                        feel(Chime.POP)
                    }
                    onReady(links.size == step.left.size)
                }
            }
        }
    }
}

/** One thing to pair: outlined, lit while it is held, and wearing its pair's number once it has a partner. */
@Composable
private fun Tile(text: String, number: Int?, held: Boolean, right: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = when {
            right -> Right.box
            held -> scheme.primaryContainer
            number != null -> scheme.surfaceContainerHigh
            else -> Color.Transparent
        },
        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (held) scheme.primary else if (number != null || right) Color.Transparent else scheme.outlineVariant),
    ) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 12.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            number?.let {
                Box(Modifier.size(22.dp).clip(CircleShape).background(if (right) Right.ink else scheme.primary), Alignment.Center) {
                    Text(String.format("%d", it), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * A board with one piece to drag: a drag anywhere on the board moves it. Once the step is
 * done the piece travels to where it belongs.
 */
@Composable
internal fun PlaceStep(step: Step.Place, phase: Phase, solved: Boolean, onReady: (Boolean) -> Unit, judge: (() -> Boolean) -> Unit) {
    val piece = remember { step.things.first { it.id == step.piece } }
    var x by remember { mutableFloatStateOf(piece.centre.x.toFloat()) }
    var y by remember { mutableFloatStateOf(piece.centre.y.toFloat()) }
    val home = remember { Animatable(0f) }
    val feel = rememberFeel()
    LaunchedEffect(Unit) { judge { step.right(Point(x.toDouble(), y.toDouble())) } }
    LaunchedEffect(phase) { if (phase == Phase.DONE) home.animateTo(1f, tween(600)) }
    val measurer = rememberTextMeasurer()
    val board = stringResource(R.string.place_board)

    Question(step)
    Canvas(
        Modifier
            .fillMaxWidth()
            .aspectRatio((Scene.WIDE / Scene.TALL).toFloat())
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .semantics { contentDescription = board }
            .pointerInput(phase) {
                if (phase != Phase.ASKING) return@pointerInput
                detectDragGestures(onDragStart = { feel.tick(0.5f) }) { change, drag ->
                    change.consume()
                    val unit = size.width / Scene.WIDE.toFloat()
                    // Up the screen is up the board, and the piece stays on it.
                    x = (x + drag.x / unit).coerceIn(0f, Scene.WIDE.toFloat())
                    y = (y - drag.y / unit).coerceIn(0f, Scene.TALL.toFloat())
                    onReady(true)
                }
            },
    ) {
        // Where the piece is: where it was dragged to, and on its way home once the step is done.
        val px = x + (step.to.x.toFloat() - x) * home.value
        val py = y + (step.to.y.toFloat() - y) * home.value
        val looks = step.things.map { thing ->
            val dx = if (thing === piece) px - thing.centre.x else 0.0
            val dy = if (thing === piece) py - thing.centre.y else 0.0
            Look(thing, Point(thing.centre.x + dx, thing.centre.y + dy), thing.outline.map { Point(it.x + dx, it.y + dy) }, thing.scale, thing.tint, shown = 1.0, drawn = 1.0)
        }
        // The piece is drawn last, over everything of its kind.
        for (look in looks.sortedBy { layer(it.thing.shape) * 2 + if (it.thing === piece) 1 else 0 }) draw(look, measurer)
        if (phase == Phase.DONE) {
            // Where it belongs, ringed: green when it was put there, plain when it was shown.
            val unit = size.width / Scene.WIDE.toFloat()
            drawCircle(
                if (solved) Color(0xFF83D6A0) else Chalk,
                step.within.toFloat() * unit,
                Offset(step.to.x.toFloat() * unit, size.height - step.to.y.toFloat() * unit),
                alpha = 0.7f * home.value,
                style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
            )
        }
    }
    if (phase == Phase.ASKING) Text(stringResource(R.string.place_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * An experiment: a quantity set on a slider, and a button to run it. Only a run shows
 * what it comes to, on a scale with the goal marked, so each run is a prediction tested.
 * [onHit] is told how many runs it took to land on the goal.
 */
@Composable
internal fun RunStep(step: Step.Run, phase: Phase, solved: Boolean, onHit: (runs: Int) -> Unit) {
    var raw by remember { mutableFloatStateOf(step.param.start.toFloat()) }
    val a = step.param.min + Math.round((raw - step.param.min) / step.param.step) * step.param.step
    var read by remember { mutableStateOf<Double?>(null) }
    var runs by remember { mutableIntStateOf(0) }
    val shown = remember { Animatable(0f) }
    val feel = rememberFeel()
    val stops = remember { step.param.values() }
    val (low, high) = remember { stops.map(step::reads).let { minOf(it.min(), step.goal) to maxOf(it.max(), step.goal) } }
    val open = phase == Phase.ASKING
    val scheme = MaterialTheme.colorScheme
    fun worded(value: Double) = plain(value) + if (step.measure.isEmpty()) "" else if (step.measure.first().isLetter()) " " + step.measure else step.measure

    // Shown the answer, the slider goes to the stop that lands nearest the goal and the experiment is run there.
    LaunchedEffect(phase) {
        if (phase == Phase.DONE && !solved) {
            val best = stops.minBy { kotlin.math.abs(step.reads(it) - step.goal) }
            raw = best.toFloat()
            read = step.reads(best)
        }
    }
    LaunchedEffect(read) { read?.let { shown.animateTo(it.toFloat(), tween(500)) } }

    Question(step)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(step.label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Text(if (read == null) "—" else worded(shown.value.toDouble()), style = MaterialTheme.typography.displaySmall, color = if (solved) Right.ink else Color.Unspecified)
                }
                Text(stringResource(R.string.run_goal, worded(step.goal)), style = MaterialTheme.typography.labelLarge, color = Amber.fill)
            }
            // The scale of everything the experiment can read, with the goal marked on it and the last run's reading.
            Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                val span = (high - low).takeIf { it > 1e-12 } ?: 1.0
                fun at(value: Double) = (size.width * ((value - low) / span)).toFloat().coerceIn(0f, size.width)
                val mid = size.height / 2
                drawLine(scheme.surfaceContainerHighest, Offset(0f, mid), Offset(size.width, mid), 4.dp.toPx(), StrokeCap.Round)
                drawLine(Amber.fill, Offset(at(step.goal), 2.dp.toPx()), Offset(at(step.goal), size.height - 2.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                if (read != null) drawCircle(if (solved) Color(0xFF83D6A0) else Chalk, 7.dp.toPx(), Offset(at(shown.value.toDouble()), mid))
            }
            read?.let {
                if (!step.hits(a) && open) {
                    Text(stringResource(if (it > step.goal) R.string.run_high else R.string.run_low), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
    val stopsCount = ((step.param.max - step.param.min) / step.param.step).toInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            step.name + ": " + plain(a) + if (step.unit.isEmpty()) "" else " " + step.unit,
            Modifier.padding(end = 12.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        Slider(raw, {
            if (Math.round((it - step.param.min) / step.param.step * 40 / maxOf(40, stopsCount)) != Math.round((raw - step.param.min) / step.param.step * 40 / maxOf(40, stopsCount))) {
                feel.tick(((it - step.param.min) / (step.param.max - step.param.min)).toFloat())
            }
            raw = it
        }, Modifier.weight(1f), enabled = open, valueRange = step.param.min.toFloat()..step.param.max.toFloat())
    }
    if (open) {
        SparkButton(onClick = {
            runs++
            read = step.reads(a)
            feel.hear(Chime.SLIDE)
            if (step.hits(a)) onHit(runs)
        }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.run_go)) }
    }
}
