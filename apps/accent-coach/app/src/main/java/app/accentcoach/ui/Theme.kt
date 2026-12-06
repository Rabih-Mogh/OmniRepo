package app.accentcoach.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.accentcoach.R
import app.accentcoach.core.Verdict

// Ink on paper, with a highlighter for the sound being worked on and a red pen for the slips.
private val Ink = Color(0xFF1B2A6B)
private val InkText = Color(0xFF1A2250)
private val Graphite = Color(0xFF56607F)
private val Desk = Color(0xFFEEF1F8)
private val Night = Color(0xFF0E1433)

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Desk,
    onPrimaryContainer = InkText,
    secondary = Ink,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E7F2),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFC2301C),
    background = Color(0xFFFFFFFF),
    onBackground = InkText,
    surface = Color(0xFFFFFFFF),
    onSurface = InkText,
    surfaceVariant = Desk,
    onSurfaceVariant = Graphite,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FC),
    surfaceContainer = Desk,
    surfaceContainerHigh = Color(0xFFE9EDF5),
    surfaceContainerHighest = Color(0xFFE3E7F2),
    outline = Color(0xFF9AA3BD),
    outlineVariant = Color(0xFFD5DAE8),
    error = Color(0xFFC2301C),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFDCE3FF),
    onPrimary = Night,
    primaryContainer = Color(0xFF1B2452),
    onPrimaryContainer = Color(0xFFE9EDFB),
    secondary = Color(0xFFDCE3FF),
    onSecondary = Night,
    secondaryContainer = Color(0xFF262F5E),
    onSecondaryContainer = Color(0xFFE9EDFB),
    tertiary = Color(0xFFFF8A70),
    background = Night,
    onBackground = Color(0xFFE9EDFB),
    surface = Night,
    onSurface = Color(0xFFE9EDFB),
    surfaceVariant = Color(0xFF1B2452),
    onSurfaceVariant = Color(0xFFA9B2D3),
    surfaceContainerLowest = Color(0xFF0B1029),
    surfaceContainerLow = Color(0xFF131A40),
    surfaceContainer = Color(0xFF182048),
    surfaceContainerHigh = Color(0xFF1E2756),
    surfaceContainerHighest = Color(0xFF262F5E),
    outline = Color(0xFF6B76A8),
    outlineVariant = Color(0xFF2F3A70),
    error = Color(0xFFFF8A70),
)

/**
 * The colours the Material scheme has no place for: the [highlighter] over the sound
 * being worked on and what is written on it, the colour of each mark on what was said,
 * and the record button while it is recording.
 */
data class Palette(
    val highlighter: Color,
    val onHighlighter: Color,
    val native: Color,
    val close: Color,
    val wrong: Color,
    val missing: Color,
    val recording: Color,
)

private val LightPalette = Palette(
    highlighter = Color(0xFFFFE14D),
    onHighlighter = Ink,
    native = Ink,
    close = Color(0xFFA86200),
    wrong = Color(0xFFC2301C),
    missing = Color(0xFF7B839B),
    recording = Color(0xFFC2301C),
)

private val DarkPalette = Palette(
    highlighter = Color(0xFFFFE14D),
    onHighlighter = Night,
    native = Color(0xFFE9EDFB),
    close = Color(0xFFFFB84D),
    wrong = Color(0xFFFF8A70),
    missing = Color(0xFF7C86AE),
    recording = Color(0xFFE0503A),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** The app's own colours, as they are in the theme in use. */
val palette: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** Gentium Book Plus, made for phonetic writing: every sound, word to be said and heading is set in it. */
val Gentium = FontFamily(
    Font(R.font.gentium_book_plus_regular, FontWeight.Normal),
    Font(R.font.gentium_book_plus_bold, FontWeight.Bold),
)

/** Atkinson Hyperlegible Next, drawn so that look-alike letters differ: everything else that is read or tapped. */
@OptIn(ExperimentalTextApi::class)
private val Atkinson = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(R.font.atkinson_hyperlegible_next, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

private val Type = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Gentium, fontWeight = FontWeight.Bold),
        displayMedium = displayMedium.copy(fontFamily = Gentium, fontWeight = FontWeight.Bold),
        displaySmall = displaySmall.copy(fontFamily = Gentium, fontWeight = FontWeight.Bold),
        headlineLarge = headlineLarge.copy(fontFamily = Gentium, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = Gentium, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = Gentium, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontFamily = Atkinson, fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontFamily = Atkinson, fontWeight = FontWeight.Bold),
        titleSmall = titleSmall.copy(fontFamily = Atkinson, fontWeight = FontWeight.Bold),
        // Material spaces its letters out for Roboto; this face is wide enough set as drawn.
        bodyLarge = bodyLarge.copy(fontFamily = Atkinson, letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(fontFamily = Atkinson, letterSpacing = 0.sp),
        bodySmall = bodySmall.copy(fontFamily = Atkinson, letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontFamily = Atkinson, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
        labelMedium = labelMedium.copy(fontFamily = Atkinson, letterSpacing = 0.sp),
        labelSmall = labelSmall.copy(fontFamily = Atkinson, letterSpacing = 0.sp),
    )
}

/**
 * How each verdict is coloured wherever phonemes are shown. A native sound is plain
 * ink: only the slips are marked, each also by its shape (see [mark]).
 */
@Composable
@ReadOnlyComposable
fun verdictColor(v: Verdict): Color = when (v) {
    Verdict.OK -> palette.native
    Verdict.CLOSE -> palette.close
    Verdict.WRONG -> palette.wrong
    Verdict.MISSING -> palette.missing
    Verdict.EXTRA -> palette.close
}

@Composable
fun AccentCoachTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalPalette provides if (dark) DarkPalette else LightPalette) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
    }
}
