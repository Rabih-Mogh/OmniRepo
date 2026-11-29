package app.spark.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.spark.R

// Every role is set: anything left out falls back to Material's purple baseline.
// Plain greys with no tint for every surface, near-black for words, and one colour, indigo, for
// what can be tapped and what is picked. The reels bring the rest of the colour.
private val Day = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E2FF),
    onPrimaryContainer = Color(0xFF17125E),
    inversePrimary = Color(0xFFB4AEFF),
    secondary = Color(0xFF55555F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E2FF),
    onSecondaryContainer = Color(0xFF17125E),
    tertiary = Color(0xFFB45309),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE8C2),
    onTertiaryContainer = Color(0xFF3D1D00),
    background = Color(0xFFFBFBFC),
    onBackground = Color(0xFF17171A),
    surface = Color(0xFFFBFBFC),
    onSurface = Color(0xFF17171A),
    surfaceVariant = Color(0xFFEDEDF0),
    onSurfaceVariant = Color(0xFF5C5C66),
    surfaceTint = Color(0xFF17171A),
    inverseSurface = Color(0xFF2A2A30),
    inverseOnSurface = Color(0xFFF3F3F6),
    error = Color(0xFFC0271F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE0DC),
    onErrorContainer = Color(0xFF5A0E0A),
    outline = Color(0xFF8C8C97),
    outlineVariant = Color(0xFFDCDCE2),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDEDEE3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F6F8),
    surfaceContainer = Color(0xFFF0F0F3),
    surfaceContainerHigh = Color(0xFFE9E9ED),
    surfaceContainerHighest = Color(0xFFE2E2E7),
)

private val Night = darkColorScheme(
    primary = Color(0xFFB4AEFF),
    onPrimary = Color(0xFF1E1880),
    primaryContainer = Color(0xFF372FA6),
    onPrimaryContainer = Color(0xFFE4E2FF),
    inversePrimary = Color(0xFF4F46E5),
    secondary = Color(0xFFC6C6D0),
    onSecondary = Color(0xFF2A2A30),
    secondaryContainer = Color(0xFF2E2A66),
    onSecondaryContainer = Color(0xFFE4E2FF),
    tertiary = Color(0xFFFFC53D),
    onTertiary = Color(0xFF3D2A00),
    tertiaryContainer = Color(0xFF5A3A00),
    onTertiaryContainer = Color(0xFFFFE8C2),
    background = Color(0xFF0F0F12),
    onBackground = Color(0xFFEDEDF1),
    surface = Color(0xFF0F0F12),
    onSurface = Color(0xFFEDEDF1),
    surfaceVariant = Color(0xFF2A2A31),
    onSurfaceVariant = Color(0xFFA8A8B3),
    surfaceTint = Color(0xFFEDEDF1),
    inverseSurface = Color(0xFFEDEDF1),
    inverseOnSurface = Color(0xFF2A2A30),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF7D1A14),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF70707C),
    outlineVariant = Color(0xFF34343C),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF34343C),
    surfaceDim = Color(0xFF0F0F12),
    surfaceContainerLowest = Color(0xFF0A0A0C),
    surfaceContainerLow = Color(0xFF16161A),
    surfaceContainer = Color(0xFF1B1B20),
    surfaceContainerHigh = Color(0xFF24242A),
    surfaceContainerHighest = Color(0xFF2E2E35),
)

// The phone's own typeface, set a little tighter than Material's: headings closer and heavier, and
// running text without the wide letter-spacing that makes a page look dated.
private val Type = Typography().run {
    copy(
        displayMedium = displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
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

/** Light or dark as the phone is set. */
@Composable
fun SparkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day, typography = Type, shapes = Corners, content = content)
}

/** The amber of the app's own mark, the bolt: the streak, and nothing else. */
object Amber {
    val ink: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFFC53D) else Color(0xFFF59E0B)
}

/** The green of a right answer: the text, and the box it sits in. */
object Right {
    val ink: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF8BD99A) else Color(0xFF1E6B34)
    val box: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF1B3D25) else Color(0xFFD3F0D8)
}

/** A subject's colours on a reel, which is always dark: the top of its background, and what is lit against it. */
data class Look(val deep: Color, val glow: Color)

fun look(topic: String): Look = when (topic) {
    "maths" -> Look(Color(0xFF2A2F92), Color(0xFFAEB7FF))
    "science" -> Look(Color(0xFF0B5F58), Color(0xFF7FE5D5))
    "computing" -> Look(Color(0xFF5B2A9E), Color(0xFFD3B2FF))
    "ideas" -> Look(Color(0xFF9B3612), Color(0xFFFFC08C))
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
