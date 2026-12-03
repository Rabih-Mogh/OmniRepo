package app.safeguard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.safeguard.R

/** How a panel is coloured: plainly, as something in place, or as something that needs doing. */
internal enum class Tone { PLAIN, GOOD, WARN }

/** The colour the app's panels and input boxes sit on: a step off the page behind them. */
@Composable
internal fun panelColor(): Color =
    if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

/** A rounded panel holding one thing: a row of the first page, a card, a list. Tappable when [onClick] is given. */
@Composable
internal fun Panel(modifier: Modifier = Modifier, tone: Tone = Tone.PLAIN, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color = when (tone) {
        Tone.PLAIN -> panelColor()
        Tone.GOOD -> colors.primaryContainer
        Tone.WARN -> colors.errorContainer
    }
    val onColor = when (tone) {
        Tone.PLAIN -> colors.onSurface
        Tone.GOOD -> colors.onPrimaryContainer
        Tone.WARN -> colors.onErrorContainer
    }
    val border = if (tone == Tone.PLAIN) BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)) else null
    val shape = MaterialTheme.shapes.medium
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, contentColor = onColor, border = border, content = content)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, contentColor = onColor, border = border, content = content)
    }
}

/** The patch and icon colours that go with a panel's [tone]. */
@Composable
internal fun ToneBadge(glyph: Glyph, tone: Tone = Tone.PLAIN) {
    val colors = MaterialTheme.colorScheme
    when (tone) {
        Tone.PLAIN -> IconBadge(glyph, colors.secondaryContainer, colors.onSecondaryContainer)
        Tone.GOOD -> IconBadge(glyph, colors.primary, colors.onPrimary)
        Tone.WARN -> IconBadge(glyph, colors.error, colors.onError)
    }
}

/** The column a page is laid out in. */
@Composable
internal fun PageColumn(spacing: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.dp),
        content = content,
    )
}

/** A page: the way back, its name, and what is on it. */
@Composable
internal fun PageFrame(title: String, onBack: () -> Unit, spacing: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    PageColumn(spacing) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val back = stringResource(R.string.back)
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) { Sign(Glyph.BACK) }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        content()
    }
}

/** A small heading over a group of panels. */
@Composable
internal fun Label(text: String) {
    Text(
        text,
        Modifier.padding(start = 4.dp, top = 8.dp),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
}

/** A line or two about what a page or a group is for. */
@Composable
internal fun About(text: String) {
    Text(text, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** How much of something is used, as a bar: [part] of the whole, from 0 to 1. */
@Composable
internal fun Bar(part: Float, full: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(part.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(if (full) colors.error else colors.primary))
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
