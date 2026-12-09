package app.rakaat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rakaat.R

/*
 * The app is read from where the prayer is made, two or three steps from a phone stood
 * up in front of it. That is the job of a sign, so it is built the way signs are: one
 * flat field of blue, white for what is so, and one colour, amber, kept for what needs
 * looking at and used for nothing else. Nothing is told by green against red. Panels
 * run edge to edge with square corners, type is set from the leading edge, and the body
 * is drawn as solid pictograms on a floor line. The typeface is Readex Pro, drawn wide
 * and open to be read quickly, with its Arabic and its Latin made as one family, so the
 * app looks the same in both languages.
 */

/** The colours that aren't Material's. */
data class Tones(
    /** The field the count stands on, and every header. */
    val field: Color,
    val onField: Color,
    val onFieldQuiet: Color,
    /** What needs looking at: a plate of it with [onSignal] written on it. */
    val signal: Color,
    val onSignal: Color,
)

private val Blue = Color(0xFF1437A6)
private val Ink = Color(0xFF0B1C47)
private val Amber = Color(0xFFFFB81C)

private val LightTones = Tones(
    field = Blue,
    onField = Color.White,
    onFieldQuiet = Color(0xFFC3CEF4),
    signal = Amber,
    onSignal = Ink,
)

/** At night the field is nearly dark, so a phone facing the prayer doesn't light the room. */
private val DarkTones = LightTones.copy(
    field = Color(0xFF0A1436),
    onFieldQuiet = Color(0xFFA9B4DA),
)

val LocalTones = staticCompositionLocalOf { LightTones }

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    background = Color(0xFFF3F5FA),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE4E8F2),
    onSurfaceVariant = Color(0xFF566285),
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF8792B2),
    outlineVariant = Color(0xFFD2D9EA),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAFC0FF),
    onPrimary = Ink,
    background = Color(0xFF070E28),
    onBackground = Color(0xFFEEF1FA),
    surface = Color(0xFF111B42),
    onSurface = Color(0xFFEEF1FA),
    surfaceVariant = Color(0xFF1B2757),
    onSurfaceVariant = Color(0xFFA3AED0),
    surfaceContainerHigh = Color(0xFF111B42),
    outline = Color(0xFF6C78A3),
    outlineVariant = Color(0xFF27325E),
    error = Color(0xFFFFB4A9),
)

@OptIn(ExperimentalTextApi::class)
private fun cut(weight: Int) =
    Font(R.font.readex_pro, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** One family for everything, Latin and Arabic alike. */
val Readex = FontFamily(cut(400), cut(500), cut(600), cut(700))

private fun type(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Readex, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val Type = Typography(
    displayLarge = type(88, 92, FontWeight.Bold),
    // What is read from across the room.
    displayMedium = type(44, 50, FontWeight.Bold),
    headlineLarge = type(34, 40, FontWeight.Bold),
    headlineMedium = type(26, 32, FontWeight.SemiBold),
    headlineSmall = type(20, 26, FontWeight.SemiBold),
    titleLarge = type(20, 28, FontWeight.Medium),
    titleMedium = type(16, 23, FontWeight.SemiBold),
    bodyLarge = type(16, 25, FontWeight.Normal),
    bodyMedium = type(14, 22, FontWeight.Normal),
    bodySmall = type(12, 19, FontWeight.Normal),
    labelLarge = type(16, 22, FontWeight.SemiBold),
    labelMedium = type(13, 18, FontWeight.Medium),
    labelSmall = type(11, 16, FontWeight.Medium),
)

/** Square, as a sign's panels are; only what is pressed has its corners eased. */
private val Corners = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun RakaatTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTones provides if (dark) DarkTones else LightTones) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = Type,
            shapes = Corners,
            content = content,
        )
    }
}
