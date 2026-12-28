package app.fajralarm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A look in a dozen colours: neutral surfaces, one accent, and a rose for the voluntary
 * prayers. [scheme] spreads them over every Material role, so nothing falls back to
 * Material's purple baseline.
 */
private class Look(
    val dark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val soft: Color,
    val onSoft: Color,
    val rose: Color,
    val background: Color,
    val low: Color,
    val card: Color,
    val high: Color,
    val highest: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val faintLine: Color,
    val error: Color,
    val onError: Color,
    val errorSoft: Color,
    val onErrorSoft: Color,
) {
    fun scheme(): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = accent, onPrimary = onAccent, primaryContainer = soft, onPrimaryContainer = onSoft,
        inversePrimary = if (dark) onSoft else soft,
        secondary = muted, onSecondary = background, secondaryContainer = highest, onSecondaryContainer = text,
        tertiary = rose, onTertiary = background, tertiaryContainer = highest, onTertiaryContainer = text,
        background = background, onBackground = text, surface = background, onSurface = text,
        surfaceVariant = high, onSurfaceVariant = muted, surfaceTint = accent,
        inverseSurface = text, inverseOnSurface = background,
        error = error, onError = onError, errorContainer = errorSoft, onErrorContainer = onErrorSoft,
        outline = line, outlineVariant = faintLine, scrim = Color.Black,
        surfaceBright = highest, surfaceDim = background,
        surfaceContainerLowest = low, surfaceContainerLow = low, surfaceContainer = card,
        surfaceContainerHigh = high, surfaceContainerHighest = highest,
    )
}

private fun c(hex: Long) = Color(0xFF000000 or hex)

// Emerald: grey surfaces with the faintest green in them, and one green accent.
private val EmeraldLight = Look(
    dark = false,
    accent = c(0x0F7B5F), onAccent = Color.White, soft = c(0xD5F0E6), onSoft = c(0x053D2E), rose = c(0xB0456E),
    background = c(0xF4F6F4), low = c(0xFAFBFA), card = c(0xFFFFFF), high = c(0xECEFEC), highest = c(0xE4E8E5),
    text = c(0x111814), muted = c(0x5B6660), line = c(0xC5CEC9), faintLine = c(0xE0E5E2),
    error = c(0xB3261E), onError = Color.White, errorSoft = c(0xFBE4E1), onErrorSoft = c(0x5A1410),
).scheme()

private val EmeraldDark = Look(
    dark = true,
    accent = c(0x4FD1A5), onAccent = c(0x00382A), soft = c(0x0F4A3A), onSoft = c(0xB7F2DC), rose = c(0xF0A3C0),
    background = c(0x0C0F0E), low = c(0x111413), card = c(0x161A18), high = c(0x1D2220), highest = c(0x252B28),
    text = c(0xE9EEEB), muted = c(0x9AA6A0), line = c(0x3A4440), faintLine = c(0x232926),
    error = c(0xFFB4AB), onError = c(0x690005), errorSoft = c(0x4A1F1B), onErrorSoft = c(0xFFDAD6),
).scheme()

/** Figures of one width, so that a column of times lines up and a running countdown doesn't shift. */
private const val EVEN_FIGURES = "tnum"

private val base = Typography().let { t ->
    fun TextStyle.even() = copy(fontFeatureSettings = EVEN_FIGURES)
    t.copy(
        displayLarge = t.displayLarge.even(), displayMedium = t.displayMedium.even(), displaySmall = t.displaySmall.even(),
        headlineLarge = t.headlineLarge.even(), headlineMedium = t.headlineMedium.even(), headlineSmall = t.headlineSmall.even(),
        titleLarge = t.titleLarge.even(), titleMedium = t.titleMedium.even(), titleSmall = t.titleSmall.even(),
        bodyLarge = t.bodyLarge.even(), bodyMedium = t.bodyMedium.even(), bodySmall = t.bodySmall.even(),
        labelLarge = t.labelLarge.even(), labelMedium = t.labelMedium.even(), labelSmall = t.labelSmall.even(),
    )
}

private val FajrTypography = Typography(
    displayLarge = base.displayLarge.copy(fontWeight = FontWeight.Light, letterSpacing = (-1).sp),
    displayMedium = base.displayMedium.copy(fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp),
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Normal),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
)

private val FajrShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Behind the ringing screen, which is always dark: night with the first green of dawn at its foot. */
val DawnGradient = Brush.verticalGradient(
    0f to Color(0xFF0C0F0E),
    0.6f to Color(0xFF0E1A16),
    1f to Color(0xFF0F3D30),
)

/** The colours of the one filled card at the top of a page, and of what is written on it. */
class HeroColors(val container: Color, val content: Color)

/**
 * A page's filled card is the accent itself by day. By night the accent is a bright mint,
 * too bright for a card that size, so the card takes the deep emerald under it.
 */
@Composable
fun heroColors(): HeroColors {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() < 0.5f) {
        HeroColors(scheme.primaryContainer, scheme.onPrimaryContainer)
    } else {
        HeroColors(scheme.primary, scheme.onPrimary)
    }
}

/**
 * A control that is switched off, such as a struck bell: quieter than writing, and still
 * three to one against the card it is on, which the hairline colour is not.
 */
@Composable
fun offControlColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF6F7A75) else Color(0xFF7A847F)

/** How strong the smaller writing on a filled card is, of the card's own writing colour. */
const val HERO_QUIET = 0.94f

/** Light or dark with the phone, unless a screen says which: the ringing screen is always [dark]. */
@Composable
fun FajrTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) EmeraldDark else EmeraldLight,
        typography = FajrTypography,
        shapes = FajrShapes,
        content = content,
    )
}
