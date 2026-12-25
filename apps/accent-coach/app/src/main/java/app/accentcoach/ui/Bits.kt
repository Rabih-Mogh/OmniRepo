package app.accentcoach.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The name of a part of a page. */
@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = modifier)
}

/** A quiet block that sets a group of things apart from the page, without a frame. */
@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/**
 * A sound, large, with the highlighter drawn across it: once, left to right, when it
 * first shows. At night the highlighter is a whole tile, so that the sound stays dark on it.
 */
@Composable
internal fun Glyph(sound: String, size: Dp = 108.dp) {
    val tile = isSystemInDarkTheme()
    val highlighter = palette.highlighter
    val drawn = remember(sound) { Animatable(0f) }
    LaunchedEffect(sound) { drawn.animateTo(1f, tween(durationMillis = 450, delayMillis = 120)) }
    Box(
        Modifier.size(width = size, height = size * 1.12f).drawBehind {
            rotate(-4f) {
                val top = if (tile) this.size.height * 0.04f else this.size.height * 0.36f
                val height = if (tile) this.size.height * 0.92f else this.size.height * 0.38f
                val inset = if (tile) this.size.width * 0.08f else 0f
                drawRoundRect(
                    highlighter,
                    topLeft = Offset(inset, top),
                    size = Size((this.size.width - inset * 2) * drawn.value, height),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            sound,
            fontFamily = Gentium,
            // One sound fills the space; a run of them is set smaller to fit.
            fontSize = (size.value * when (sound.length) { 1 -> 0.86f; 2 -> 0.6f; 3 -> 0.44f; else -> 0.34f }).sp,
            color = if (tile) palette.onHighlighter else MaterialTheme.colorScheme.primary,
            maxLines = 1,
            // A line of type leaves more room above a letter than below it; lifted, the sound sits on the highlighter.
            modifier = Modifier.offset(y = -size * 0.07f),
        )
    }
}

/** How a sound is going, for the way it is drawn on the map. */
internal enum class Going(val said: String) {
    TODAY("today's sound"),
    WRONG("another sound is often heard"),
    CLOSE("often slightly off"),
    LEARNED("learned"),
    TRIED("tried"),
    UNTRIED("not tried yet"),
}

/** A sound as a round token: filled once learned, yellow for today's, ringed where it needs work, grey before it is tried. */
@Composable
internal fun SoundToken(label: String, name: String, going: Going, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val marks = palette
    val (fill, ink) = when (going) {
        Going.LEARNED -> scheme.primary to scheme.onPrimary
        Going.TODAY -> marks.highlighter to marks.onHighlighter
        Going.WRONG -> scheme.surface to marks.wrong
        Going.CLOSE -> scheme.surface to marks.close
        Going.TRIED -> scheme.surface to scheme.primary
        Going.UNTRIED -> scheme.surface to scheme.onSurfaceVariant
    }
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(40.dp)
            .widthIn(min = 40.dp)
            .clip(shape)
            .background(fill)
            .then(
                when (going) {
                    Going.WRONG -> Modifier.border(2.5.dp, marks.wrong, shape)
                    Going.TRIED -> Modifier.border(2.dp, scheme.primary, shape)
                    Going.UNTRIED -> Modifier.border(1.5.dp, scheme.outline, shape)
                    // Dotted, so that it differs from the solid ring in shape as well as colour.
                    Going.CLOSE -> Modifier.drawBehind {
                        val width = 2.5.dp.toPx()
                        drawRoundRect(
                            marks.close,
                            topLeft = Offset(width / 2, width / 2),
                            size = Size(size.width - width, size.height - width),
                            cornerRadius = CornerRadius(size.height / 2),
                            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(width, width * 1.4f))),
                        )
                    }
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "$name, ${going.said}"
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = Gentium,
            fontSize = if (label.length > 2) 16.sp else 20.sp,
            fontWeight = if (going == Going.TODAY || going == Going.WRONG || going == Going.CLOSE) FontWeight.Bold else FontWeight.Normal,
            color = ink,
            maxLines = 1,
        )
    }
}

/** A choice of a few things side by side, the chosen one raised. */
@Composable
internal fun <T> Segmented(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainer).padding(3.dp)) {
        for ((value, name) in options) {
            val on = value == chosen
            Text(
                name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable(role = Role.Tab) { onChoose(value) }
                    .padding(vertical = 10.dp),
            )
        }
    }
}

/** A thing that is on or off, with a line saying what it does. */
@Composable
internal fun Choice(name: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

/** The way back from a page that has taken the whole screen. */
@Composable
internal fun BackRow(title: String, onBack: () -> Unit, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
        Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** A dot of [width] before a line of text, as in a list of how things went. */
@Composable
internal fun Dot(color: androidx.compose.ui.graphics.Color, width: Dp = 10.dp) {
    Box(Modifier.size(width).clip(CircleShape).background(color))
    Box(Modifier.width(10.dp))
}
