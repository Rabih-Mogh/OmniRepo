package app.accentcoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A card lying on the paper: what belongs together, with no frame round it. */
@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    color: Color = palette.card,
    padding: PaddingValues = PaddingValues(20.dp),
    gap: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color).padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/** The name of a part of a page, small and in capitals. It is read out, and found, as it is written. */
@Composable
internal fun Over(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier.clearAndSetSemantics {
            this.text = AnnotatedString(text)
            heading()
        },
    )
}

/** A title inside a card. */
@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = modifier.semantics { heading() })
}

/** A line of small print. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier)
}

/** How much a button asks for attention: the one that moves on, a quieter one beside it, or the one on the dark card. */
internal enum class Weight { MAIN, QUIET, HERO }

/** A button: a rounded block as tall as a thumb, its words in bold, with no outline. */
@Composable
internal fun Press(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    weight: Weight = Weight.MAIN,
    icon: ImageVector? = null,
    trailing: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 56.dp,
) {
    val (ground, ink) = when (weight) {
        Weight.MAIN -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        Weight.QUIET -> palette.fill to MaterialTheme.colorScheme.onSurface
        Weight.HERO -> palette.heroButton to palette.onHeroButton
    }
    Row(
        modifier
            .heightIn(min = height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(16.dp))
            .background(ground)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        trailing?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) }
    }
}

/** A small button for one of several like things: a word to hear, a time, a kind of sentence. The chosen one is ink. */
@Composable
internal fun Chip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    ground: Color = palette.fill,
    enabled: Boolean = true,
) {
    val ink = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else ground)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) }
        Text(text, style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1)
    }
}

/** A round button holding only an icon. */
@Composable
internal fun RoundIcon(icon: ImageVector, said: String, onClick: () -> Unit, ground: Color = palette.fill, enabled: Boolean = true) {
    Box(
        Modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(12.dp))
            .background(ground)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

/** An icon on a round ground, as the sign of a row or of how something went. */
@Composable
internal fun Badge(icon: ImageVector, ground: Color = palette.fill, ink: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(ground), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(size * 0.5f))
    }
}

/** A figure with what it measures under it. Its row is given `height(IntrinsicSize.Max)`, so that the figures in it are as tall as each other. */
@Composable
internal fun RowScope.Figure(value: String, label: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(palette.fill).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A row that leads somewhere: its sign, its name, a line about it, and an arrow. */
@Composable
internal fun LinkRow(icon: ImageVector, name: String, note: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Badge(icon)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Note(note)
        }
        Icon(CoachIcons.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

/** A thin rule between two rows of one card. */
@Composable
internal fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
}

/** A sound in a square tile, large: the sound a page is about. */
@Composable
internal fun Glyph(
    sound: String,
    size: Dp = 88.dp,
    ground: Color = MaterialTheme.colorScheme.primary,
    ink: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.23f)).background(ground), contentAlignment = Alignment.Center) {
        Text(
            sound,
            fontFamily = Gentium,
            // One sound fills the tile; a run of them is set smaller to fit.
            fontSize = (size.value * when (sound.length) { 1 -> 0.58f; 2 -> 0.42f; 3 -> 0.32f; else -> 0.25f }).sp,
            color = ink,
            maxLines = 1,
            // A line of type leaves more room above a letter than below it.
            modifier = Modifier.offset(y = -size * 0.04f),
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

/**
 * A sound as a round token: ink for today's, green with a green ring once learned, a red ring where another
 * sound is heard, a dotted amber one where it is slightly off, an ink ring once tried and
 * a faint one before that. The rings differ in how they are drawn as well as in colour.
 */
@Composable
internal fun SoundToken(label: String, name: String, going: Going, onClick: (() -> Unit)?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val scheme = MaterialTheme.colorScheme
    val marks = palette
    val (fill, ink) = when (going) {
        Going.TODAY -> scheme.primary to scheme.onPrimary
        Going.LEARNED -> marks.voiceTint to marks.onVoiceTint
        Going.WRONG -> marks.card to marks.wrong
        Going.CLOSE -> marks.card to marks.close
        Going.TRIED -> marks.card to scheme.onSurface
        Going.UNTRIED -> marks.card to scheme.onSurfaceVariant
    }
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(size)
            .widthIn(min = size)
            .clip(shape)
            .background(fill)
            .then(
                when (going) {
                    Going.WRONG -> Modifier.border(2.5.dp, marks.wrong, shape)
                    Going.LEARNED -> Modifier.border(1.5.dp, marks.voice, shape)
                    Going.TRIED -> Modifier.border(2.dp, scheme.onSurface, shape)
                    Going.UNTRIED -> Modifier.border(1.5.dp, marks.line, shape)
                    Going.CLOSE -> Modifier.drawBehind {
                        val width = 2.5.dp.toPx()
                        drawRoundRect(
                            marks.close,
                            topLeft = Offset(width / 2, width / 2),
                            size = Size(this.size.width - width, this.size.height - width),
                            cornerRadius = CornerRadius(this.size.height / 2),
                            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(width, width * 1.4f))),
                        )
                    }
                    else -> Modifier
                },
            )
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .clearAndSetSemantics {
                contentDescription = "$name, ${going.said}"
                if (onClick != null) {
                    role = Role.Button
                    onClick { onClick(); true }
                }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = Gentium,
            fontSize = if (label.length > 2) 17.sp else 22.sp,
            fontWeight = if (going == Going.TODAY || going == Going.WRONG || going == Going.CLOSE) FontWeight.Bold else FontWeight.Normal,
            color = ink,
            maxLines = 1,
        )
    }
}

/** A choice of a few things side by side, the chosen one raised. On the dark card it is drawn in that card's colours. */
@Composable
internal fun <T> Segmented(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, onHero: Boolean = false) {
    val marks = palette
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (onHero) marks.heroFill else marks.fill).padding(4.dp)) {
        for ((value, name) in options) {
            val on = value == chosen
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (!on) Color.Transparent else if (onHero) marks.heroButton else marks.raised)
                    .clickable(role = Role.Tab) { onChoose(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    color = when {
                        on && onHero -> marks.onHeroButton
                        on -> MaterialTheme.colorScheme.onSurface
                        onHero -> marks.onHeroQuiet
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/** A thing that is on or off, with a line saying what it does. */
@Composable
internal fun Choice(name: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Note(note)
        }
        Switch(
            checked = on,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.voice,
                checkedThumbColor = palette.onVoice,
                uncheckedTrackColor = palette.fill,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

/** The way back from a page that has taken the whole screen, with where it leads and how far through it is. */
@Composable
internal fun BackRow(title: String, onBack: () -> Unit, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
            Icon(CoachIcons.Back, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
        }
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).offset(x = (-6).dp))
        trailing?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** How far through a run of things: a line that fills from the left. Before the first is done it shows only its start. */
@Composable
internal fun ProgressLine(part: Float) {
    Box(
        Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(palette.fill).semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(part.coerceIn(0f, 1f), 0f..1f)
        },
    ) {
        Box(Modifier.fillMaxWidth(part.coerceIn(0.06f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
    }
}

/** A dot of [width] before a line of text, as in a list of how things went. */
@Composable
internal fun Dot(color: Color, width: Dp = 10.dp) {
    Box(Modifier.size(width).clip(CircleShape).background(color))
    Spacer(Modifier.width(12.dp))
}

/** Something that went wrong, said plainly on a ground of its own so that it isn't taken for a mark on a sound. */
@Composable
internal fun Trouble(text: String) = Told(text, palette.wrongTint, CoachIcons.Close, palette.wrong)

/** A line saying that something asked for went well, as [Trouble] says that it didn't. */
@Composable
internal fun Fine(text: String) = Told(text, palette.voiceTint, CoachIcons.Check, palette.voice)

/** A message on a tint with its mark beside the first line, however many lines it runs to. */
@Composable
private fun Told(text: String, ground: Color, icon: ImageVector, tint: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ground).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(top = 1.dp).size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

/** A line to type into, on a card's white, with what it is for written in it until something is typed. */
@Composable
internal fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onDone: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.card,
            unfocusedContainerColor = palette.card,
            disabledContainerColor = palette.card,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = scheme.outline,
            focusedLabelColor = scheme.onSurface,
            unfocusedLabelColor = scheme.onSurfaceVariant,
            cursorColor = palette.voice,
        ),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    )
}
