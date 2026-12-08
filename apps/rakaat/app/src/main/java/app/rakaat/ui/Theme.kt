package app.rakaat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rakaat.R

/*
 * The look comes from what the app does: it measures a body against level, the way a
 * spirit level or a posture chart does. So: the blue of a drawing-office print for the
 * field the count stands on, chalk for what is written on it, the yellow-green of a
 * level's vial for "level", and a marking orange for what is off. The typeface is
 * Barlow, drawn after the lettering on signs and instruments, with its condensed cut
 * for the numerals, which have to be read from across a room.
 */

/** The colours that aren't Material's: the same field in light and dark, and the two verdicts. */
data class Tones(
    /** The field the count stands on, and the first page's panel. */
    val field: Color,
    val onField: Color,
    val onFieldQuiet: Color,
    /** Level: on the field and on a chart. */
    val vial: Color,
    /** A good finding, as text on the page. */
    val good: Color,
    /** Something to note, as text on the page and as a mark on a chart. */
    val fault: Color,
    /** The same on the field. */
    val faultOnField: Color,
    /** The squares of a chart. */
    val grid: Color,
)

private val Field = Color(0xFF1B2A6B)
private val Chalk = Color(0xFFF4F6FB)
private val Vial = Color(0xFFCFE35E)

private val LightTones = Tones(
    field = Field,
    onField = Chalk,
    onFieldQuiet = Color(0xFFBCC5EA),
    vial = Vial,
    good = Color(0xFF0B7A55),
    fault = Color(0xFFC2410C),
    faultOnField = Color(0xFFFFA26B),
    grid = Color(0xFFE1E6EF),
)

private val DarkTones = LightTones.copy(
    field = Color(0xFF22348A),
    good = Vial,
    fault = Color(0xFFFF9A62),
    grid = Color(0xFF26336C),
)

val LocalTones = staticCompositionLocalOf { LightTones }

private val LightColors = lightColorScheme(
    primary = Color(0xFF2A3FA8),
    onPrimary = Color.White,
    background = Color(0xFFEDF0F5),
    onBackground = Color(0xFF111C3D),
    surface = Color.White,
    onSurface = Color(0xFF111C3D),
    surfaceVariant = Color(0xFFE1E6EF),
    onSurfaceVariant = Color(0xFF55607F),
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF8A94B0),
    outlineVariant = Color(0xFFD3D9E6),
    error = Color(0xFFC2410C),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAEBBFF),
    onPrimary = Color(0xFF101A40),
    background = Color(0xFF101A40),
    onBackground = Color(0xFFEEF1F8),
    surface = Color(0xFF1A2657),
    onSurface = Color(0xFFEEF1F8),
    surfaceVariant = Color(0xFF26336C),
    onSurfaceVariant = Color(0xFFA9B3D1),
    surfaceContainerHigh = Color(0xFF1A2657),
    outline = Color(0xFF6F7BA6),
    outlineVariant = Color(0xFF2C3A75),
    error = Color(0xFFFF9A62),
)

/** Text and labels. Arabic falls through to the phone's own Arabic face. */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

/** Numerals and headings. */
val BarlowCondensed = FontFamily(Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold))

private val Type = Typography(
    displayLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 96.sp, lineHeight = 92.sp),
    headlineLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 46.sp),
    headlineMedium = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

private val Corners = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
