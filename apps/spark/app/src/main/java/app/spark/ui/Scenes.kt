package app.spark.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.spark.R
import app.spark.core.Act
import app.spark.core.Chime
import app.spark.core.Look
import app.spark.core.Point
import app.spark.core.Scene
import app.spark.core.Shape
import app.spark.core.Tint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

// A scene is chalk on the board whatever the app's theme, so its colours are always these.
private val Board = Ink
private val Lit = Color(0xFFFFF3B0)

private fun Tint.colour(): Color = when (this) {
    Tint.WHITE -> Chalk
    Tint.GREY -> Color(0xFF8C8C9C)
    Tint.BLUE -> Color(0xFF58C4DD)
    Tint.TEAL -> Color(0xFF5CD0B3)
    Tint.GREEN -> Color(0xFF83C167)
    Tint.YELLOW -> Color(0xFFFFE066)
    Tint.GOLD -> Color(0xFFF0AC5F)
    Tint.RED -> Color(0xFFFC6255)
    Tint.PURPLE -> Color(0xFFB189D9)
}

/**
 * The sound a beat of a scene makes as it starts, and how high it is played. Things drawn
 * one after another climb a tune; things that travel, change and go each have their own.
 */
internal fun sound(scene: Scene, beat: Int): Pair<Chime, Float> = when (scene.beats[beat].moves.first().act) {
    Act.DRAW, Act.FADE -> Chime.NOTE to Chime.tune(scene.beats.take(beat).count { it.moves.first().act == Act.DRAW || it.moves.first().act == Act.FADE })
    Act.MOVE, Act.GROW, Act.TURN -> Chime.SLIDE to 1f
    Act.MORPH -> Chime.MORPH to 1f
    Act.FLASH -> Chime.NOTE to 2f
    Act.COLOR -> Chime.TAP to 1f
    Act.HIDE -> Chime.POP to 1f
}

/**
 * Plays [scene] from its start as it comes on to the page: its things drawn, moved and
 * turned into one another, a beat at a time, each with a soft sound, over the line that
 * says what is happening. A tap plays it again.
 */
@Composable
fun SceneView(scene: Scene, modifier: Modifier = Modifier) {
    var run by remember(scene) { mutableIntStateOf(0) }
    val clock = remember(scene) { Animatable(0f) }
    LaunchedEffect(scene, run) {
        clock.snapTo(0f)
        clock.animateTo(scene.length.toFloat(), tween(scene.length, easing = LinearEasing))
    }
    val frame = scene.frame(clock.value.toInt())
    val over = clock.value >= scene.length

    val feel = rememberFeel()
    // Played again, the film goes back to before its first beat, so every beat is heard afresh.
    LaunchedEffect(scene, frame.beat) {
        if (frame.beat >= 0) sound(scene, frame.beat).let { (chime, rate) -> feel.hear(chime, rate) }
    }

    val measurer = rememberTextMeasurer()
    val again = stringResource(R.string.scene_again)
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio((Scene.WIDE / Scene.TALL).toFloat())
                .clip(RoundedCornerShape(14.dp))
                // On the board already, it needs no board of its own.
                .background(if (LocalBoard.current) Color.Transparent else Board)
                .clickable(onClickLabel = again) { run++ },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // Lines first, then dots, then words, so that a point sits on its line and nothing is written under one.
                for (look in frame.looks.sortedBy { layer(it.thing.shape) }) if (look.shown > 0) draw(look, measurer)
                // How far through the film is, along the board's foot.
                val along = (clock.value / scene.length).coerceIn(0f, 1f)
                drawLine(Chalk.copy(alpha = 0.22f), Offset(0f, size.height - 1.dp.toPx()), Offset(size.width * along, size.height - 1.dp.toPx()), 2.dp.toPx())
            }
        }
        // The line under the board keeps its two lines' room, so the page doesn't jump as it changes.
        // Beside it, once the film is over, the sign that a tap plays it again.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(18.dp))
            Text(
                frame.say.orEmpty(),
                Modifier.weight(1f).padding(horizontal = 6.dp),
                color = LocalContentColor.current,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                minLines = if (scene.beats.any { it.say != null }) 2 else 1,
                maxLines = 3,
            )
            Icon(AppIcons.Replay, null, Modifier.size(18.dp).alpha(if (over) 0.6f else 0f))
        }
    }
}

internal fun layer(shape: Shape) = when (shape) {
    Shape.TEXT -> 2
    Shape.DOT -> 1
    else -> 0
}

/** Draws one thing as it looks at this moment. The board is [Scene.WIDE] units across, y upwards. */
internal fun DrawScope.draw(look: Look, measurer: TextMeasurer) {
    val unit = size.width / Scene.WIDE.toFloat()
    fun place(point: Point) = Offset(point.x.toFloat() * unit, size.height - point.y.toFloat() * unit)
    val flash = look.flash.toFloat()
    val colour = lerp(lerp(look.tint.colour(), look.toward.colour(), look.blend.toFloat()), Lit, 0.75f * flash).copy(alpha = look.shown.toFloat())
    val drawn = look.drawn.toFloat()
    val centre = place(look.centre)

    // A flash swells the thing about its own middle for a moment.
    scale(1f + 0.2f * flash, centre) {
        when (look.thing.shape) {
            // A dot lands with a little bounce.
            Shape.DOT -> drawCircle(colour, (Scene.DOT * look.scale).toFloat() * unit * (drawn + 0.35f * sin(PI.toFloat() * drawn)), centre)

            // Words are written out a letter at a time, from where the whole line will sit.
            Shape.TEXT -> {
                val style = TextStyle(fontSize = (0.42f * unit * look.scale.toFloat()).toSp(), fontWeight = FontWeight.Medium)
                val whole = measurer.measure(look.thing.text, style)
                val written = look.thing.text.take(ceil(drawn * look.thing.text.length).toInt())
                if (written.isNotEmpty()) {
                    drawText(measurer.measure(written, style), colour, Offset(centre.x - whole.size.width / 2f, centre.y - whole.size.height / 2f))
                }
            }

            else -> {
                val points = look.outline.map(::place)
                val closed = look.thing.closed
                val sides = if (closed) points.size else points.size - 1
                val reach = drawn * sides
                val whole = reach.toInt().coerceAtMost(sides)
                val line = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 1..whole) points[i % points.size].let { lineTo(it.x, it.y) }
                }
                // The pen's place: part of the way along the side it is on.
                var pen = points[whole % points.size]
                var before = points[(whole - 1).coerceAtLeast(0) % points.size]
                if (whole < sides && reach > whole) {
                    before = pen
                    val next = points[(whole + 1) % points.size]
                    pen = Offset(pen.x + (next.x - pen.x) * (reach - whole), pen.y + (next.y - pen.y) * (reach - whole))
                    line.lineTo(pen.x, pen.y)
                }
                if (closed && drawn >= 1f) line.close()
                // A filled shape takes its colour in as the pen comes round to where it started.
                if (closed && look.thing.filled) {
                    val inside = Path().apply {
                        moveTo(points[0].x, points[0].y)
                        for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                        close()
                    }
                    drawPath(inside, colour.copy(alpha = colour.alpha * 0.25f * ((drawn - 0.6f) / 0.4f).coerceIn(0f, 1f)))
                }
                val pencil = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(line, colour, style = pencil)
                if (look.thing.shape == Shape.ARROW && drawn > 0.08f) {
                    // The head rides on the pen, pointing the way it is going.
                    val heading = atan2(pen.y - before.y, pen.x - before.x)
                    val head = Path()
                    for (side in listOf(-1, 1)) {
                        val back = heading + PI.toFloat() + side * 0.45f
                        head.moveTo(pen.x, pen.y)
                        head.lineTo(pen.x + 0.3f * unit * cos(back), pen.y + 0.3f * unit * sin(back))
                    }
                    drawPath(head, colour, style = pencil)
                }
            }
        }
    }
}
