package app.spark.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawBehind
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Lesson
import app.spark.core.Picture
import app.spark.core.Scene
import app.spark.core.Step
import app.spark.data.Store
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * A lesson, a step at a time. Each step that asks for something is marked once, on the
 * first answer, and then explains itself. The first step is the exception: it asks before
 * anything has been taught, so it is a guess, said to be one, and isn't marked. [onDone]
 * is given the score at the end, or null when the lesson is closed before it. The last
 * page sums up: [takeaway], the sentence to keep, the week so far, and [next], a lesson to
 * go on to.
 */
@Composable
fun LessonScreen(
    lesson: Lesson,
    takeaway: String? = null,
    next: Lesson? = null,
    onNext: (Lesson) -> Unit = {},
    onDone: (Store.Score?) -> Unit,
) {
    var at by remember(lesson) { mutableIntStateOf(0) }
    val marks = remember(lesson) { mutableStateListOf<Boolean>() }
    val steps = lesson.steps

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onDone(null) }) { Icon(AppIcons.Close, stringResource(R.string.lesson_close)) }
            val label = stringResource(R.string.lesson_step, minOf(at + 1, steps.size), steps.size)
            LinearProgressIndicator(
                progress = { at / steps.size.toFloat() },
                Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = label },
            )
        }
        if (at >= steps.size) {
            val score = Store.Score(marks.count { it }, marks.size)
            Finished(lesson, marks, takeaway, next, onNext = {
                onDone(score)
                onNext(it)
            }) { onDone(score) }
        } else {
            // A step keeps nothing from the one before it.
            key(at) {
                StepPage(lesson, at, last = at == steps.lastIndex, run = marks.takeLastWhile { it }.size) { mark ->
                    mark?.let(marks::add)
                    at++
                }
            }
        }
    }
}

/** Where a step stands: being answered, answered wrongly with another go on offer, or done with and explained. */
internal enum class Phase { ASKING, MISSED, DONE }

/**
 * One step: what it asks, then what was right and why, then on to the next. A wrong answer
 * isn't the end of it: it is told what was off, and can be tried again or shown the
 * answer. The mark is how the first answer went. [run] is how many first answers in a row
 * were right before it. [next] is given the mark, or null for a step that has none.
 */
@Composable
private fun StepPage(lesson: Lesson, index: Int, last: Boolean, run: Int, next: (Boolean?) -> Unit) {
    val step = lesson.steps[index]
    // The same shuffle every time the lesson is opened, and a different one for each step.
    val seed = lesson.id.hashCode() * 31 + index
    val asks = step !is Step.Read && !(step is Step.Explore && step.target == null)
    // Answered on the board itself, with nothing to press.
    val hands = step is Step.Explore || step is Step.Run
    // Nobody can be wrong about what they haven't been told yet: the opening question is a guess.
    val guess = index == 0 && asks
    fun fresh() = step is Step.Read || step is Step.Estimate || (step is Step.Explore && step.target == null)

    var phase by remember { mutableStateOf(Phase.ASKING) }
    var first by remember { mutableStateOf<Boolean?>(null) }
    var solved by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var hinted by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(fresh()) }
    var check by remember { mutableStateOf<() -> Boolean>({ true }) }
    var answer by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<String?>(null) }
    val barred = remember { mutableStateListOf<String>() }
    val feel = rememberFeel()
    val scroll = rememberScrollState()

    fun judge(right: Boolean) {
        if (first == null) first = right
        when {
            // A right answer after others sounds a note higher than the last.
            right -> {
                solved = true
                phase = Phase.DONE
                feel(Chime.RIGHT, Chime.climb(run))
            }
            // A guess that missed is only shown the answer.
            guess -> {
                phase = Phase.DONE
                feel(Chime.REVEAL)
            }
            else -> {
                phase = Phase.MISSED
                feel(Chime.WRONG)
            }
        }
    }
    fun show() {
        if (first == null) first = false
        phase = Phase.DONE
        feel.hear(Chime.REVEAL)
    }
    fun again() {
        // A pick already found wrong is taken off the table.
        if (step is Step.Choice) picked?.let { if (it != step.right) barred += it }
        picked = null
        attempt++
        ready = fresh()
        phase = Phase.ASKING
    }

    Column(Modifier.fillMaxSize()) {
        // Lessons are in English whatever the phone's language, so they read from the left.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 12.dp),
                Arrangement.spacedBy(16.dp),
            ) {
                if (guess) {
                    Text(
                        stringResource(R.string.lesson_guess),
                        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Another go starts the step afresh: nothing picked, nothing typed.
                key(attempt) {
                    val done = phase == Phase.DONE
                    val open = phase == Phase.ASKING
                    when (step) {
                        is Step.Read -> ReadStep(step)
                        is Step.Choice -> ChoiceStep(step, seed, done, guess, phase == Phase.MISSED, barred, {
                            picked = it
                            ready = true
                            feel(Chime.TAP)
                        }, { answer = it }) { check = it }

                        is Step.Order -> OrderStep(step, seed, done, guess, open, { all, place ->
                            ready = all
                            // Each thing picked sounds a note above the last; one taken back falls.
                            if (place >= 0) feel(Chime.TAP, Chime.tune(place + 2)) else feel(Chime.POP)
                        }, { answer = it }) { check = it }

                        is Step.Estimate -> EstimateStep(step, done, guess, open, { answer = it }) { check = it }
                        is Step.Fill -> FillStep(step, phase, solved, { ready = it }, { answer = it }) { check = it }
                        is Step.Match -> MatchStep(step, seed, phase, { ready = it }, { answer = it }) { check = it }
                        is Step.Place -> PlaceStep(step, phase, solved, { ready = it }) { check = it }
                        is Step.Run -> RunStep(step, phase, solved) { runs ->
                            // Reaching the goal is the answer. Within a few runs counts as right first time: an experiment is meant to be tried.
                            if (phase == Phase.ASKING) {
                                first = first ?: (runs <= RUNS)
                                solved = true
                                phase = Phase.DONE
                                feel(Chime.RIGHT, Chime.climb(run))
                            }
                        }
                        is Step.Explore -> ExploreStep(step, done) { hit ->
                            // Reaching the target is the answer; there is nothing to press.
                            if (hit && phase == Phase.ASKING && step.target != null) {
                                first = first ?: true
                                solved = true
                                phase = Phase.DONE
                                feel(Chime.RIGHT, Chime.climb(run))
                            }
                        }
                    }
                }
                // A nudge, asked for or earned by a wrong answer. It never gives the answer away.
                if (phase == Phase.ASKING && hinted) step.hint?.let { Nudge(null, it) }
                if (phase == Phase.MISSED) {
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        scroll.animateScrollTo(scroll.maxValue)
                    }
                    // What was wrong with this answer where the step can say, and the hint otherwise.
                    Nudge(stringResource(R.string.lesson_wrong), (answer.takeIf { step is Step.Choice } ?: step.hint) ?: stringResource(R.string.lesson_wrong_plain))
                }
                val why = when (step) {
                    is Step.Read -> null
                    is Step.Choice -> step.why
                    is Step.Order -> step.why
                    is Step.Estimate -> step.why
                    is Step.Fill -> step.why
                    is Step.Match -> step.why
                    is Step.Place -> step.why
                    is Step.Run -> step.why
                    is Step.Explore -> step.why
                }
                if (phase == Phase.DONE && asks) {
                    val up = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        launch { up.animateTo(1f, tween(220)) }
                        // The explanation may have landed below the screen's edge: once it has its place, bring it up.
                        withFrameNanos { }
                        scroll.animateScrollTo(scroll.maxValue)
                    }
                    Surface(
                        Modifier.fillMaxWidth().graphicsLayer { alpha = up.value },
                        shape = RoundedCornerShape(16.dp),
                        color = if (solved) Right.box else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(Modifier.padding(14.dp), Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(
                                    when {
                                        guess -> if (solved) R.string.lesson_guess_right else R.string.lesson_guess_wrong
                                        // Shown the answer, got there on another go, or right at once.
                                        !solved -> R.string.lesson_guess_wrong
                                        first == false -> R.string.lesson_got
                                        hands -> R.string.lesson_hit
                                        else -> R.string.lesson_right
                                    },
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (solved) Right.ink else MaterialTheme.colorScheme.onSurface,
                            )
                            if (!solved) answer?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            why?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            step.reveal?.let { PictureView(it, compact = true, Modifier.padding(top = 4.dp), MaterialTheme.colorScheme.surface) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            when {
                !asks || phase == Phase.DONE -> {
                    Spacer(Modifier.weight(1f))
                    SparkButton(onClick = {
                        // The page turns with a breath of air; the last one ends on the lesson's own chime.
                        if (!last) feel.hear(Chime.SLIDE)
                        next(if (guess || !asks) null else first)
                    }) { Text(stringResource(if (last) R.string.lesson_finish else R.string.lesson_continue)) }
                }

                phase == Phase.MISSED -> {
                    TextButton(onClick = ::show) { Text(stringResource(R.string.lesson_show)) }
                    Spacer(Modifier.weight(1f))
                    SparkButton(onClick = ::again) { Text(stringResource(R.string.lesson_again)) }
                }

                else -> {
                    if (step.hint != null && !hinted) TextButton(onClick = { hinted = true }) { Text(stringResource(R.string.lesson_hint)) }
                    // A curve that won't go through the dot, or an experiment that won't come out, shouldn't hold the whole lesson up.
                    if (hands) TextButton(onClick = ::show) { Text(stringResource(R.string.lesson_show)) }
                    Spacer(Modifier.weight(1f))
                    if (!hands) SparkButton(onClick = { judge(check()) }, enabled = ready) { Text(stringResource(R.string.lesson_check)) }
                }
            }
        }
    }
}

// The runs of an experiment that still count as getting it right the first time.
private const val RUNS = 3

/** A word to someone stuck or just wrong: under [title], when it follows a wrong answer. */
@Composable
private fun Nudge(title: String?, text: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(6.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Amber.fill) }
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** What a step asks, and the picture that goes with the question. */
@Composable
internal fun Question(step: Step) {
    Text(step.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    step.picture?.let { PictureView(it, compact = true) }
}

/** A step's picture, drawn as it comes on to the page, over the line that says what it shows. */
@Composable
private fun PictureView(picture: Picture, compact: Boolean, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainer) {
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(1400, easing = LinearEasing)) }
    // A film is played straight on the board, with no card between them.
    val film = picture.visual as? Scene
    if (film != null) {
        Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
            SceneView(film)
            picture.caption?.let {
                Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        return
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = color) {
        Column(Modifier.padding(if (compact) 14.dp else 18.dp), Arrangement.spacedBy(8.dp)) {
            VisualView(picture.visual, drawn.value, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.primary, compact = compact)
            picture.caption?.let {
                Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ReadStep(step: Step.Read) {
    step.title?.let { Text(it, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
    step.picture?.let { PictureView(it, compact = false) }
    Text(step.text, style = MaterialTheme.typography.bodyLarge)
}

/**
 * Which notch of a slider [raw] rests in; crossing into another is felt and heard as a tick. A slider
 * of many stops has a notch for every few of them.
 */
private fun notch(raw: Float, min: Double, step: Double, stops: Int): Long {
    val stop = Math.round((raw - min) / step)
    return if (stops <= NOTCHES) stop else stop * NOTCHES / stops
}

private const val NOTCHES = 40

/**
 * An answer to pick: outlined, filled once picked, and green or red once marked. Unless it
 * is [still], it answers the mark itself: a right one swells for a moment, a wrong one shakes.
 */
@Composable
private fun Option(
    text: String,
    picked: Boolean,
    right: Boolean?,
    badge: String? = null,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    still: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val swell = remember { Animatable(1f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(right) {
        if (still) return@LaunchedEffect
        if (right == true) {
            swell.animateTo(1.04f, tween(110))
            swell.animateTo(1f, spring(dampingRatio = 0.45f))
        }
        if (right == false) for (to in listOf(-9f, 9f, -5f, 5f, 0f)) shake.animateTo(to, tween(55))
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().graphicsLayer {
            scaleX = swell.value
            scaleY = swell.value
            translationX = shake.value.dp.toPx()
        },
        shape = RoundedCornerShape(16.dp),
        color = when {
            right == true -> Right.box
            right == false -> scheme.errorContainer
            picked -> scheme.primaryContainer
            else -> scheme.surface
        },
        border = BorderStroke(1.dp, if (picked || right != null) Color.Transparent else scheme.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            badge?.let {
                Box(Modifier.size(26.dp).clip(CircleShape).background(scheme.primary), Alignment.Center) {
                    Text(it, color = scheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            when (right) {
                true -> Icon(AppIcons.Check, null, Modifier.size(20.dp), tint = Right.ink)
                false -> Icon(AppIcons.Close, null, Modifier.size(20.dp), tint = scheme.onErrorContainer)
                null -> Unit
            }
        }
    }
}

@Composable
private fun ChoiceStep(
    step: Step.Choice,
    seed: Int,
    marked: Boolean,
    gentle: Boolean,
    missed: Boolean,
    barred: List<String>,
    onPicked: (String) -> Unit,
    answer: (String?) -> Unit,
    judge: (() -> Boolean) -> Unit,
) {
    val options = remember { (step.wrong + step.right).shuffled(Random(seed)) }
    var picked by remember { mutableStateOf<String?>(null) }
    Question(step)
    for (option in options) {
        Option(
            option,
            picked = option == picked,
            // A pick just found wrong is marked so, with the right one kept back for another go. Once the step is
            // done the right one is shown; a guess that missed isn't crossed out.
            right = when {
                missed -> if (option == picked) false else null
                !marked -> null
                option == step.right -> true
                option == picked && !gentle -> false
                else -> null
            },
            enabled = !marked && !missed && option !in barred,
            // One already tried and found wrong stays in its place, out of play.
            modifier = if (option in barred && !marked) Modifier.alpha(0.4f) else Modifier,
        ) {
            picked = option
            onPicked(option)
            // What is said after a wrong pick is about that pick.
            answer(step.mistake(option))
            judge { option == step.right }
        }
    }
}

@Composable
private fun OrderStep(
    step: Step.Order,
    seed: Int,
    marked: Boolean,
    gentle: Boolean,
    open: Boolean,
    onPicked: (all: Boolean, place: Int) -> Unit,
    answer: (String) -> Unit,
    judge: (() -> Boolean) -> Unit,
) {
    val shown = remember {
        // Shuffled until it isn't the right order by chance.
        Random(seed).let { random -> generateSequence { step.items.shuffled(random) }.first { it != step.items } }
    }
    val picked = remember { mutableStateListOf<String>() }
    val right = stringResource(R.string.lesson_order_right)
    Question(step)
    Text(stringResource(R.string.lesson_order_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

    // Once marked, every item travels to where it belongs, still wearing the number it was given.
    val heights = remember { mutableStateMapOf<String, Int>() }
    val home = remember { Animatable(0f) }
    LaunchedEffect(marked) { if (marked) home.animateTo(1f, tween(650)) }
    val gap = with(LocalDensity.current) { ORDER_GAP.toPx() }
    fun top(order: List<String>, item: String): Float =
        order.takeWhile { it != item }.sumOf { heights[it] ?: 0 } + order.indexOf(item) * gap

    Column(verticalArrangement = Arrangement.spacedBy(ORDER_GAP)) {
        for (item in shown) {
            val place = picked.indexOf(item)
            val travel = top(step.items, item) - top(shown, item)
            Option(
                item,
                picked = place >= 0,
                right = if (!marked) null else if (place == step.items.indexOf(item)) true else if (gentle) null else false,
                badge = if (place >= 0) (place + 1).toString() else null,
                enabled = open,
                modifier = Modifier.onSizeChanged { heights[item] = it.height }.graphicsLayer { translationY = travel * home.value },
                still = true,
            ) {
                // A second tap takes it back out.
                if (place >= 0) picked.remove(item) else picked += item
                val order = picked.toList()
                onPicked(order.size == shown.size, order.indexOf(item))
                answer(right + " " + step.items.joinToString(" → "))
                judge { order == step.items }
            }
        }
    }
}

private val ORDER_GAP = 16.dp

@Composable
private fun EstimateStep(step: Step.Estimate, marked: Boolean, gentle: Boolean, open: Boolean, answer: (String) -> Unit, judge: (() -> Boolean) -> Unit) {
    var value by remember { mutableFloatStateOf(step.min.toFloat()) }
    val feel = rememberFeel()
    fun stop(raw: Float): Double = step.min + Math.round((raw - step.min) / step.step) * step.step
    val unit = if (step.unit.isEmpty()) "" else " " + step.unit
    val line = stringResource(R.string.lesson_answer, plain(step.answer) + unit)
    LaunchedEffect(Unit) {
        answer(line)
        judge { kotlin.math.abs(stop(value) - step.answer) <= step.tolerance + 1e-9 }
    }
    Question(step)
    Text(
        plain(stop(value)) + unit,
        Modifier.fillMaxWidth().padding(top = 8.dp),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
    if (marked) {
        GuessLine(step, stop(value), gentle)
    } else {
        val stops = ((step.max - step.min) / step.step).toInt()
        Slider(value, {
            if (notch(it, step.min, step.step, stops) != notch(value, step.min, step.step, stops)) feel.tick(((it - step.min) / (step.max - step.min)).toFloat())
            value = it
        }, enabled = open, valueRange = step.min.toFloat()..step.max.toFloat())
    }
    Row(Modifier.fillMaxWidth()) {
        Text(plain(step.min), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(plain(step.max), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A marked estimate: the guess stays where it was put, as a ring, and the answer travels
 * out from it to where it belongs, with the stretch that counts as right opening around it.
 */
@Composable
private fun GuessLine(step: Step.Estimate, guess: Double, gentle: Boolean) {
    val along = remember { Animatable(0f) }
    LaunchedEffect(Unit) { along.animateTo(1f, tween(750)) }
    val scheme = MaterialTheme.colorScheme
    val good = Right.ink
    val right = kotlin.math.abs(guess - step.answer) <= step.tolerance + 1e-9
    // A guess that missed is drawn as where it was put, not as a mistake.
    val missed = if (gentle) scheme.onSurfaceVariant else scheme.error
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    Canvas(Modifier.fillMaxWidth().height(76.dp)) {
        val inset = 12.dp.toPx()
        val y = size.height / 2
        fun x(v: Double) = inset + (size.width - 2 * inset) * ((v - step.min) / (step.max - step.min)).toFloat()
        fun label(text: String, at: Float, above: Boolean, color: Color, alpha: Float) {
            val words = measurer.measure(text, style)
            val left = (at - words.size.width / 2f).coerceIn(0f, (size.width - words.size.width).coerceAtLeast(0f))
            drawText(words, color, Offset(left, if (above) y - 16.dp.toPx() - words.size.height else y + 16.dp.toPx()), alpha)
        }

        drawLine(scheme.outlineVariant, Offset(x(step.min), y), Offset(x(step.max), y), 4.dp.toPx(), StrokeCap.Round)
        val reach = step.tolerance * along.value
        drawLine(
            good.copy(alpha = 0.3f),
            Offset(x((step.answer - reach).coerceAtLeast(step.min)), y),
            Offset(x((step.answer + reach).coerceAtMost(step.max)), y),
            12.dp.toPx(),
            StrokeCap.Round,
        )
        val answer = x(guess + (step.answer - guess) * along.value)
        drawCircle(good, 8.dp.toPx(), Offset(answer, y))
        drawCircle(if (right) good else missed, 11.dp.toPx(), Offset(x(guess), y), style = Stroke(3.dp.toPx()))
        label(plain(step.answer), answer, above = true, good, along.value)
        if (!right) label(plain(guess), x(guess), above = false, missed, 1f)
    }
}

@Composable
private fun ExploreStep(step: Step.Explore, marked: Boolean, onHit: (Boolean) -> Unit) {
    var raw by remember { mutableFloatStateOf(step.param.start.toFloat()) }
    val a = step.param.min + Math.round((raw - step.param.min) / step.param.step) * step.param.step
    val hit = step.hits(a)
    LaunchedEffect(hit) { onHit(hit) }
    val feel = rememberFeel()
    val stops = ((step.param.max - step.param.min) / step.param.step).toInt()

    Question(step)
    val scheme = MaterialTheme.colorScheme
    val good = Right.ink
    Surface(shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainer) {
        Column(Modifier.padding(14.dp)) {
            Row {
                Column(Modifier.padding(end = 6.dp)) {
                    Text(plain(step.yTo), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
                Canvas(Modifier.weight(1f).aspectRatio(1.5f)) {
                    fun x(v: Double) = (size.width * (v - step.xFrom) / (step.xTo - step.xFrom)).toFloat()
                    fun y(v: Double) = (size.height * (1 - (v - step.yFrom) / (step.yTo - step.yFrom))).toFloat()
                    drawRect(scheme.outlineVariant, style = Stroke(1.dp.toPx()))
                    for (i in 1..3) {
                        drawLine(scheme.outlineVariant.copy(alpha = 0.5f), Offset(size.width * i / 4, 0f), Offset(size.width * i / 4, size.height))
                        drawLine(scheme.outlineVariant.copy(alpha = 0.5f), Offset(0f, size.height * i / 4), Offset(size.width, size.height * i / 4))
                    }
                    if (step.yFrom < 0 && step.yTo > 0) drawLine(scheme.outline, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), 1.5.dp.toPx())
                    if (step.xFrom < 0 && step.xTo > 0) drawLine(scheme.outline, Offset(x(0.0), 0f), Offset(x(0.0), size.height), 1.5.dp.toPx())
                    clipRect {
                        val path = Path()
                        var drawing = false
                        for (i in 0..120) {
                            val vx = step.xFrom + (step.xTo - step.xFrom) * i / 120
                            val vy = step.plot.at(vx, a)
                            // The pen lifts where the curve has no value, and where it runs far outside the picture.
                            if (!vy.isFinite() || kotlin.math.abs(vy) > 1e6) {
                                drawing = false
                                continue
                            }
                            if (drawing) path.lineTo(x(vx), y(vy)) else path.moveTo(x(vx), y(vy))
                            drawing = true
                        }
                        drawPath(path, if (hit) good else scheme.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    step.target?.let {
                        val centre = Offset(x(it.x), y(it.y))
                        if (hit) drawCircle(good, 7.dp.toPx(), centre)
                        drawCircle(if (hit) good else scheme.tertiary, 9.dp.toPx(), centre, style = Stroke(2.5.dp.toPx()))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(plain(step.yFrom), Modifier.padding(end = 6.dp), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Text(plain(step.xFrom), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(plain(step.xTo), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("a = " + plain(a), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Slider(raw, {
            if (notch(it, step.param.min, step.param.step, stops) != notch(raw, step.param.min, step.param.step, stops)) {
                feel.tick(((it - step.param.min) / (step.param.max - step.param.min)).toFloat())
            }
            raw = it
        }, Modifier.weight(1f), enabled = !marked || step.target == null, valueRange = step.param.min.toFloat()..step.param.max.toFloat())
    }
    for (show in step.shows) {
        Row(Modifier.fillMaxWidth()) {
            Text(show.label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(plain(show.value.at(0.0, a)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
    if (step.target == null) Text(step.why, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
}

/**
 * The end of a lesson: what it was and how it went, the sentence to keep, the week with
 * today's mark landing on it, and a lesson to go on to.
 */
@Composable
private fun Finished(lesson: Lesson, marks: List<Boolean>, takeaway: String?, next: Lesson?, onNext: (Lesson) -> Unit, onBack: () -> Unit) {
    val feel = rememberFeel()
    LaunchedEffect(Unit) { feel(Chime.FINISH) }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    val glow = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 12.dp)) {
        // Lessons are in English whatever the phone's language, so what is quoted from one reads from the left.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Check, null, Modifier.size(18.dp), tint = Right.ink)
            Text(stringResource(R.string.lesson_done_title), style = MaterialTheme.typography.labelLarge, color = Right.ink)
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(lesson.title, Modifier.fillMaxWidth().padding(top = 6.dp), style = MaterialTheme.typography.headlineSmall)
        }
        if (marks.isNotEmpty()) {
            Text(stringResource(R.string.lesson_done_score, marks.count { it }, marks.size), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = faint)
        }
        takeaway?.let {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    it,
                    Modifier.fillMaxWidth().padding(top = 18.dp).drawBehind { drawRect(glow, size = androidx.compose.ui.geometry.Size(2.5.dp.toPx(), size.height)) }.padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = glow,
                )
            }
        }

        Text(stringResource(R.string.you_week), Modifier.padding(top = 26.dp, bottom = 8.dp), style = MaterialTheme.typography.labelLarge, color = faint)
        // The lesson just finished counts for today: its mark is the one thing that moves here.
        WeekStrip(Store.kept.collectAsStateWithLifecycle().value.days.learned(Store.today(), Store.kept.value.goal, lessonsLeft = true), Store.today(), land = true)

        next?.let {
            Text(stringResource(R.string.lesson_next), Modifier.padding(top = 26.dp, bottom = 8.dp), style = MaterialTheme.typography.labelLarge, color = faint)
            Surface(onClick = { onNext(it) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.width(5.dp).fillMaxHeight().clip(RoundedCornerShape(50)).background(look(it.topic).glow))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(Modifier.weight(1f)) {
                            Text(it.title, style = MaterialTheme.typography.titleSmall)
                            Text(it.summary, style = MaterialTheme.typography.bodySmall, color = faint)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (next != null) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.lesson_done_back)) }
                Spacer(Modifier.weight(1f))
                SparkButton(onClick = { onNext(next) }) { Text(stringResource(R.string.lesson_next_take)) }
            } else {
                Spacer(Modifier.weight(1f))
                SparkButton(onClick = onBack) { Text(stringResource(R.string.lesson_done_back)) }
            }
        }
    }
}
