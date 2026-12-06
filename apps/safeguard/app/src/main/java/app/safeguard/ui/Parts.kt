package app.safeguard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.safeguard.R

/**
 * How a panel is coloured, each colour with one job: plainly; deep green for a Safeguard
 * that is locked; red for one that isn't watching; amber for what is waiting.
 */
internal enum class Tone { PLAIN, GOOD, WARN, WAIT }

/** The colour the app's panels and input boxes sit on: paper, on the stone of the page behind them. */
@Composable
internal fun panelColor(): Color =
    if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

/** A panel's colour and the colour of what is written on it, for its [tone]. */
@Composable
internal fun toneColors(tone: Tone): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (tone) {
        Tone.PLAIN -> panelColor() to colors.onSurface
        Tone.GOOD -> colors.primaryContainer to colors.onPrimaryContainer
        Tone.WARN -> colors.error to colors.onError
        Tone.WAIT -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
}

/**
 * A rounded panel holding one thing or one group of things, which a hairline divides. It
 * has no outline: the page behind it is a step darker. Tappable when [onClick] is given.
 * Its colour changes smoothly when its [tone] does.
 */
@Composable
internal fun Panel(modifier: Modifier = Modifier, tone: Tone = Tone.PLAIN, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val (target, onColor) = toneColors(tone)
    val color by animateColorAsState(target, tween(250), label = "panel")
    val shape = MaterialTheme.shapes.medium
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, contentColor = onColor, content = content)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, contentColor = onColor, content = content)
    }
}

/** The line between two things on one panel. */
@Composable
internal fun Hairline() {
    HorizontalDivider(color = LocalContentColor.current.copy(alpha = 0.12f))
}

/** The colour of a second line: the colour of the text around it, quieter. */
@Composable
internal fun soft(): Color = LocalContentColor.current.copy(alpha = 0.72f)

/** The column a page is laid out in. */
@Composable
internal fun PageColumn(spacing: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.dp),
        content = content,
    )
}

/** A page: the way back, its name, and what is on it. [bottom] stays at the foot of the screen while the rest scrolls. */
@Composable
internal fun PageFrame(
    title: String,
    onBack: () -> Unit,
    spacing: Int = 16,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val page = @Composable {
        PageColumn(spacing) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val back = stringResource(R.string.back)
                IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) { Sign(Glyph.BACK) }
                Text(title, style = MaterialTheme.typography.headlineSmall)
            }
            content()
        }
    }
    if (bottom == null) {
        page()
    } else {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { page() }
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) { bottom() }
        }
    }
}

/** A small heading over a group of panels. */
@Composable
internal fun Label(text: String) {
    Text(
        text,
        Modifier.padding(start = 4.dp, top = 6.dp),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A line or two about what a page or a group is for. */
@Composable
internal fun About(text: String) {
    Text(text, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** How much of something is used, as a bar: [part] of the whole, from 0 to 1. It grows to its length when it appears. */
@Composable
internal fun Bar(part: Float, full: Boolean) {
    val colors = MaterialTheme.colorScheme
    val length = remember { Animatable(0f) }
    LaunchedEffect(part) { length.animateTo(part.coerceIn(0f, 1f), tween(400)) }
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(length.value).fillMaxHeight().clip(CircleShape).background(if (full) colors.error else colors.primary))
    }
}

/**
 * Something that is waiting, in amber, with the hourglass: what it is, and on the far side
 * whatever [trailing] puts there, the time it has left or the way to withdraw it.
 */
@Composable
internal fun WaitChip(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val inside = @Composable {
        Row(
            Modifier.padding(start = 12.dp, end = if (trailing == null) 12.dp else 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Sign(Glyph.HOURGLASS, size = 18.dp)
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            trailing?.invoke()
        }
    }
    val shape = MaterialTheme.shapes.small
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = Hue.Lantern, contentColor = Hue.OnLantern, content = inside)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = Hue.Lantern, contentColor = Hue.OnLantern, content = inside)
    }
}

/** A number with what it counts under it, on a small panel of its own, opening the page it stands for ([name]). */
@Composable
internal fun Tile(glyph: Glyph, count: Int, label: String, name: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = modifier.semantics { contentDescription = name },
        shape = MaterialTheme.shapes.medium, color = panelColor(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Sign(glyph, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.number, count), style = figures(26.sp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** What stands at the head of an entry: the app's own icon when there is one, else the first letter of its name. */
@Composable
internal fun Avatar(name: String, icon: ImageBitmap? = null) {
    val shape = RoundedCornerShape(8.dp)
    if (icon != null) {
        Image(icon, contentDescription = null, modifier = Modifier.size(30.dp).clip(shape))
    } else {
        Box(Modifier.size(30.dp).background(MaterialTheme.colorScheme.secondaryContainer, shape), contentAlignment = Alignment.Center) {
            Text(
                name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/**
 * A few choices side by side on one row, each written short ([short]) and said in full
 * ([long]) to whoever has the screen read out. The chosen ones are filled.
 */
@Composable
internal fun <T> Stops(options: List<T>, chosen: (T) -> Boolean, short: (T) -> String, long: (T) -> String, onPick: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (option in options) {
            val on = chosen(option)
            val name = long(option)
            Surface(
                onClick = { onPick(option) },
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = name
                    selected = on
                },
                shape = CircleShape,
                color = if (on) colors.primary else Color.Transparent,
                contentColor = if (on) colors.onPrimary else colors.onSurfaceVariant,
                border = if (on) null else BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Text(
                    short(option), Modifier.padding(vertical = 8.dp), maxLines = 1,
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The app's input box: rounded, on the panel colour, with an icon at its head when [glyph] is given. */
@Composable
internal fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String? = null,
    glyph: Glyph? = null,
    note: String? = null,
    wrong: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        label = label?.let { { Text(it) } },
        placeholder = hint?.let { { Text(it, color = colors.onSurfaceVariant.copy(alpha = 0.7f)) } },
        leadingIcon = glyph?.let { { Sign(it, size = 22.dp, tint = colors.onSurfaceVariant) } },
        trailingIcon = trailing,
        supportingText = note?.let { { Text(it) } },
        isError = wrong,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = panelColor(),
            unfocusedContainerColor = panelColor(),
            errorContainerColor = panelColor(),
            unfocusedBorderColor = colors.outlineVariant,
        ),
    )
}
