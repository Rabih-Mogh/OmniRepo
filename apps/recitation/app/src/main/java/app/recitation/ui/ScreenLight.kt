package app.recitation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.recitation.R
import app.recitation.data.BrightnessEdge
import app.recitation.data.Settings
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * How bright the screen is while the app is on it, and the ways it is set: [brightness]
 * from [Settings.DIMMEST] to 1, or below zero where it is left as the phone has it;
 * [edge], the edge of a surah's page a finger is drawn along to change it. [phones] gives
 * how bright the phone itself is now, to begin from the first time it is changed here.
 * [onBrightness] sets it, and keeps it for the next time the app is opened once a change
 * is done with (its second argument: not at every step of a finger on its way).
 */
class ScreenLight(
    val brightness: Float,
    val edge: BrightnessEdge,
    val phones: () -> Float,
    val onBrightness: (Float, Boolean) -> Unit,
    val onEdge: (BrightnessEdge) -> Unit,
) {
    /** As it is now, whoever set it. */
    val now: Float get() = if (brightness >= 0f) brightness else phones().coerceIn(Settings.DIMMEST, 1f)
}

/** Null where the screen's brightness is not the app's to set: in a picture of one screen, in a test. */
val LocalScreenLight = compositionLocalOf<ScreenLight?> { null }

/**
 * [content], a surah's page, with a strip down one of its edges that sets the screen's
 * brightness: a finger drawn up it makes the screen brighter, drawn down dimmer, the whole
 * height of the page being most of the way from dimmest to brightest. While it is drawn, and
 * for a moment after, a gauge beside the strip shows how bright it now is.
 *
 * Only a finger that goes up or down the strip is taken: a tap there is still the word's
 * or the verse's, and a finger that goes across is left to what slides in from the side.
 * Outside the strip the page scrolls as ever.
 */
@Composable
fun BrightnessSwipe(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val light = LocalScreenLight.current
    if (light == null || light.edge == BrightnessEdge.OFF) {
        Box(modifier, content = content)
        return
    }
    val latest by rememberUpdatedState(light)
    // What the gauge shows, while there is one; and whether a finger is on the strip.
    var shown by remember { mutableStateOf<Float?>(null) }
    var drawing by remember { mutableStateOf(false) }
    LaunchedEffect(shown, drawing) {
        if (shown != null && !drawing) {
            delay(GAUGE_STAYS_MS)
            shown = null
        }
    }
    val strip = with(LocalDensity.current) { STRIP.toPx() }
    Box(
        modifier.pointerInput(light.edge) {
            awaitEachGesture {
                // Before the page's own scrolling sees it, so that a finger on the strip doesn't move the page as well.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val onStrip = if (latest.edge == BrightnessEdge.LEFT) down.position.x <= strip else down.position.x >= size.width - strip
                if (!onStrip) return@awaitEachGesture
                val began = latest.now
                var from = 0f
                var value = began
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (!drawing) {
                        val gone = change.position - down.position
                        // Across, not along: it is not the brightness that is wanted.
                        if (abs(gone.x) > viewConfiguration.touchSlop && abs(gone.x) > abs(gone.y)) break
                        if (abs(gone.y) > viewConfiguration.touchSlop) {
                            drawing = true
                            from = change.position.y
                        }
                    }
                    if (drawing) {
                        value = (began + (from - change.position.y) / (size.height * REACH)).coerceIn(Settings.DIMMEST, 1f)
                        latest.onBrightness(value, false)
                        shown = value
                        change.consume()
                    }
                }
                if (drawing) {
                    latest.onBrightness(value, true)
                    drawing = false
                }
            }
        },
    ) {
        content()
        shown?.let { BrightnessGauge(it, Modifier.align(if (light.edge == BrightnessEdge.LEFT) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight).padding(horizontal = 12.dp)) }
    }
}

/** How bright the screen is, [value] of 1, as a column that fills from its foot, under a sun and over the figure. */
@Composable
private fun BrightnessGauge(value: Float, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val percent = stringResource(R.string.percent, shownPercent(value))
    val says = stringResource(R.string.brightness)
    Column(
        modifier.clip(RoundedCornerShape(Corner.large)).background(colors.inverseSurface).padding(horizontal = 10.dp, vertical = 12.dp).testTag("brightness-gauge")
            .semantics(mergeDescendants = true) { contentDescription = says; stateDescription = percent },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(AppIcons.Sun, null, Modifier.size(20.dp), tint = colors.inverseOnSurface)
        Box(Modifier.width(6.dp).height(120.dp).clip(RoundedCornerShape(50)).background(colors.inverseOnSurface.copy(alpha = 0.25f)), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(value.coerceIn(0f, 1f)).background(colors.inverseOnSurface))
        }
        Text(percent, style = MaterialTheme.typography.labelMedium, color = colors.inverseOnSurface, maxLines = 1)
    }
}

/** [value] of 1 as a whole number of a hundred: never nought, which would say the screen is off. */
private fun shownPercent(value: Float): Int = (value * 100).roundToInt().coerceIn(1, 100)

/**
 * The screen's brightness in a menu: a line to set it along, with how bright it is in
 * figures or that it is the phone's own; the way back to the phone's own; and which edge
 * of a surah's page changes it under a finger, or neither.
 */
@Composable
fun BrightnessChoice(light: ScreenLight) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp).padding(top = 10.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(AppIcons.Sun, null, Modifier.size(20.dp), tint = colors.primary)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.brightness), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            if (light.brightness < 0f) stringResource(R.string.brightness_phones) else stringResource(R.string.percent, shownPercent(light.brightness)),
            style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1,
        )
        // Back to the phone's own, once it has been set here.
        if (light.brightness >= 0f) TextButton(onClick = { light.onBrightness(-1f, true) }, Modifier.padding(start = 4.dp)) { Text(stringResource(R.string.brightness_as_phone), maxLines = 1) }
    }
    val says = stringResource(R.string.brightness)
    Slider(
        value = light.now, onValueChange = { light.onBrightness(it, false) }, onValueChangeFinished = { light.onBrightness(light.now, true) },
        valueRange = Settings.DIMMEST..1f,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("brightness").semantics { contentDescription = says },
    )
    Text(stringResource(R.string.brightness_swipe), Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    // In the order they are on the screen, whichever way the language reads: the left edge, neither, the right edge.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 4.dp).testTag("brightness-edge")) {
        val each = listOf(BrightnessEdge.LEFT to R.string.brightness_edge_left, BrightnessEdge.OFF to R.string.brightness_edge_off, BrightnessEdge.RIGHT to R.string.brightness_edge_right)
        each.forEachIndexed { i, (edge, name) ->
            SegmentedButton(
                selected = edge == light.edge, onClick = { light.onEdge(edge) }, shape = SegmentedButtonDefaults.itemShape(i, each.size), icon = {},
                colors = SegmentedButtonDefaults.colors(activeContainerColor = colors.primary, activeContentColor = colors.onPrimary),
            ) { Text(stringResource(name), maxLines = 1) }
        }
    }
    }
}

/** How wide the strip is that sets the brightness. */
private val STRIP = 40.dp

/** How much of the page's height takes the brightness from dimmest to brightest. */
private const val REACH = 0.8f

/** How long the gauge stays once the finger is off, in ms. */
private const val GAUGE_STAYS_MS = 900L
