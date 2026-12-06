package app.spark.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.spark.R

/** The few pigments everything is mixed from. */
val Ink = Color(0xFF15142B)
val Chalk = Color(0xFFF3F4F8)
val Indigo = Color(0xFF4338B8)
private val Mist = Color(0xFF8E90A6)

// Every role is set: anything left out falls back to Material's purple baseline.
// The pages around the learning are quiet: chalk-white with ink for words and for what is picked.
private val Day = lightColorScheme(
    primary = Ink,
    onPrimary = Chalk,
    primaryContainer = Color(0xFFE4E6F0),
    onPrimaryContainer = Ink,
    inversePrimary = Chalk,
    secondary = Color(0xFF5B5D78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Ink,
    onSecondaryContainer = Chalk,
    tertiary = Indigo,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE3E1FF),
    onTertiaryContainer = Color(0xFF17125E),
    background = Chalk,
    onBackground = Ink,
    surface = Chalk,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE4E6F0),
    onSurfaceVariant = Color(0xFF5B5D78),
    surfaceTint = Ink,
    inverseSurface = Ink,
    inverseOnSurface = Chalk,
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE0DC),
    onErrorContainer = Color(0xFF5A0E0A),
    outline = Mist,
    outlineVariant = Color(0xFFD5D8E4),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDDFEA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE4E6F0),
    surfaceContainerHighest = Color(0xFFDDDFEA),
)

private val Night = darkColorScheme(
    primary = Chalk,
    onPrimary = Ink,
    primaryContainer = Color(0xFF302F58),
    onPrimaryContainer = Chalk,
    inversePrimary = Ink,
    secondary = Color(0xFFC9CADB),
    onSecondary = Ink,
    secondaryContainer = Chalk,
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFB4AEFF),
    onTertiary = Color(0xFF1E1880),
    tertiaryContainer = Color(0xFF372FA6),
    onTertiaryContainer = Color(0xFFE4E2FF),
    background = Ink,
    onBackground = Chalk,
    surface = Ink,
    onSurface = Chalk,
    surfaceVariant = Color(0xFF27264A),
    onSurfaceVariant = Color(0xFFA9ABC2),
    surfaceTint = Chalk,
    inverseSurface = Chalk,
    inverseOnSurface = Ink,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF4A1F2A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF6E6F8C),
    outlineVariant = Color(0xFF34335A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF34335A),
    surfaceDim = Ink,
    surfaceContainerLowest = Color(0xFF100F22),
    surfaceContainerLow = Color(0xFF1B1A36),
    surfaceContainer = Color(0xFF1E1D3A),
    surfaceContainerHigh = Color(0xFF27264A),
    surfaceContainerHighest = Color(0xFF302F58),
)

// Headlines, a reel's hook and a lesson's question are set in a face with some character.
// Everything else is the phone's own. Only its bold weight ships, cut down to Latin letters.
private val Display = FontFamily(Font(R.font.bricolage_bold, FontWeight.Bold))

private val Type = Typography().run {
    copy(
        displayMedium = displayMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        displaySmall = displaySmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineMedium = headlineMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, lineHeight = 32.sp),
        headlineSmall = headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, lineHeight = 28.sp),
        titleLarge = titleLarge.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, lineHeight = 26.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.sp),
        bodySmall = bodySmall.copy(letterSpacing = 0.1.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        labelMedium = labelMedium.copy(letterSpacing = 0.1.sp),
        labelSmall = labelSmall.copy(letterSpacing = 0.2.sp),
    )
}

// One family of corners, from a chip to a card.
private val Corners = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Whether what is being drawn is on the board: the dark ground the reels, lessons and scenes share. */
val LocalBoard = staticCompositionLocalOf { false }

/** The pages around the learning: light or dark as the phone is set. */
@Composable
fun SparkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day, typography = Type, shapes = Corners, content = content)
}

/**
 * The board: where everything is learned. It is dark whatever the phone is set to, and
 * what is picked or lit on it takes the colour of [topic], the subject in hand, or chalk
 * where there is no one subject.
 */
@Composable
fun BoardTheme(topic: String?, content: @Composable () -> Unit) {
    val glow = topic?.let { look(it).glow } ?: Chalk
    val scheme = remember(topic) {
        Night.copy(
            primary = glow,
            onPrimary = Ink,
            primaryContainer = lerp(Ink, glow, 0.22f),
            onPrimaryContainer = Chalk,
            secondaryContainer = lerp(Ink, glow, 0.28f),
            onSecondaryContainer = Chalk,
            surfaceTint = glow,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = Type, shapes = Corners) {
        CompositionLocalProvider(LocalBoard provides true, LocalContentColor provides Chalk, content = content)
    }
}

/** The app's one signal colour, the amber of its spark: the main button, the streak, how far along something is. */
object Amber {
    val fill = Color(0xFFFFB627)

    /** Words and icons on [fill]. */
    val on = Color(0xFF2A1D00)

    /** Amber as a mark on the page itself, a shade deeper where the page is light. */
    val ink: Color @Composable get() = if (isSystemInDarkTheme() || LocalBoard.current) fill else Color(0xFFF59E0B)
}

/** The one button on a page that moves things on: amber, wherever it is. */
@Composable
fun SparkButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick,
        modifier,
        enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Amber.fill, contentColor = Amber.on),
        content = content,
    )
}

/** The green of a right answer: the text, and the box it sits in. */
object Right {
    val ink: Color @Composable get() = if (isSystemInDarkTheme() || LocalBoard.current) Color(0xFF83D6A0) else Color(0xFF1E6B34)
    val box: Color @Composable get() = if (isSystemInDarkTheme() || LocalBoard.current) Color(0xFF1C3B34) else Color(0xFFD3F0D8)
}

/** A subject's colours on the board: the wash at the top of its reels, and what is lit against the dark. The lit ones are the chalks the scenes draw with. */
data class Look(val deep: Color, val glow: Color)

fun look(topic: String): Look = when (topic) {
    "maths" -> Look(Indigo, Color(0xFFA9B4FF))
    "science" -> Look(Color(0xFF0F6E5C), Color(0xFF5CD0B3))
    "computing" -> Look(Color(0xFF6B3FB5), Color(0xFFB189D9))
    "ideas" -> Look(Color(0xFF8A3A12), Color(0xFFF0AC5F))
    // A subject the app wasn't built knowing gets a colour of its own, the same one every time.
    else -> ((topic.hashCode() % 360 + 360) % 360).toFloat().let { Look(Color.hsv(it, 0.65f, 0.5f), Color.hsv(it, 0.35f, 1f)) }
}

@Composable
fun topicName(topic: String): String = when (topic) {
    "maths" -> stringResource(R.string.topic_maths)
    "science" -> stringResource(R.string.topic_science)
    "computing" -> stringResource(R.string.topic_computing)
    "ideas" -> stringResource(R.string.topic_ideas)
    else -> topic.replaceFirstChar { it.titlecase() }
}
