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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.accentcoach.R
import app.accentcoach.core.Verdict

// Paper, ink, and one green that always means the voice: the microphone, what was clear, what is learned.
private val Paper = Color(0xFFF5F3EE)
private val Ink = Color(0xFF15181B)
private val Graphite = Color(0xFF596066)
private val Fill = Color(0xFFE9E5DC)
private val Line = Color(0xFFE2DED5)
private val Voice = Color(0xFF0C7F45)
private val Slip = Color(0xFFBC2E18)

private val NightPaper = Color(0xFF0F1211)
private val NightCard = Color(0xFF1A1E1C)
private val NightInk = Color(0xFFF1F3F0)
private val NightGraphite = Color(0xFFA6ADA8)
private val NightFill = Color(0xFF272C29)
private val NightLine = Color(0xFF353C38)
private val NightVoice = Color(0xFF4FD98C)
private val NightSlip = Color(0xFFFF8A70)

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Fill,
    onPrimaryContainer = Ink,
    secondary = Ink,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Fill,
    onSecondaryContainer = Ink,
    tertiary = Voice,
    onTertiary = Color(0xFFFFFFFF),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Fill,
    onSurfaceVariant = Graphite,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Fill,
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Fill,
    outline = Color(0xFF6A7077),
    outlineVariant = Line,
    error = Slip,
)

private val Dark = darkColorScheme(
    primary = NightInk,
    onPrimary = NightPaper,
    primaryContainer = NightFill,
    onPrimaryContainer = NightInk,
    secondary = NightInk,
    onSecondary = NightPaper,
    secondaryContainer = NightFill,
    onSecondaryContainer = NightInk,
    tertiary = NightVoice,
    onTertiary = NightPaper,
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = NightFill,
    onSurfaceVariant = NightGraphite,
    surfaceContainerLowest = NightCard,
    surfaceContainerLow = NightCard,
    surfaceContainer = NightFill,
    surfaceContainerHigh = NightCard,
    surfaceContainerHighest = NightFill,
    outline = Color(0xFF858D88),
    outlineVariant = NightLine,
    error = NightSlip,
)

/**
 * The colours the Material scheme has no place for. A [card] lies on the paper and a
 * [fill] is the quiet ground of a control, on which the chosen one of a few is [raised]; [voice] is the learner's voice and what came
 * out well, with a tint of it to write on; each mark on what was said has its colour and
 * a tint; and the [hero] is the dark card that holds the day's one thing to do.
 */
data class Palette(
    val card: Color,
    val fill: Color,
    val raised: Color,
    val line: Color,
    val voice: Color,
    val onVoice: Color,
    val voiceTint: Color,
    val onVoiceTint: Color,
    val native: Color,
    val close: Color,
    val closeTint: Color,
    val wrong: Color,
    val wrongTint: Color,
    val missing: Color,
    val recording: Color,
    val hero: Color,
    val onHero: Color,
    val onHeroQuiet: Color,
    val heroFill: Color,
    val heroAccent: Color,
    val heroButton: Color,
    val onHeroButton: Color,
)

private val LightPalette = Palette(
    card = Color(0xFFFFFFFF),
    fill = Fill,
    raised = Color(0xFFFFFFFF),
    line = Line,
    voice = Voice,
    onVoice = Color(0xFFFFFFFF),
    voiceTint = Color(0xFFD8EEDF),
    onVoiceTint = Color(0xFF0A5A32),
    native = Ink,
    close = Color(0xFF9A5B00),
    closeTint = Color(0xFFFAEBCF),
    wrong = Slip,
    wrongTint = Color(0xFFFBE3DC),
    missing = Color(0xFF6A7077),
    recording = Color(0xFFD93A26),
    hero = Ink,
    onHero = Color(0xFFFFFFFF),
    onHeroQuiet = Color(0xFFB4BBB7),
    heroFill = Color(0xFF272C2F),
    heroAccent = Color(0xFF5FE39C),
    heroButton = Color(0xFFFFFFFF),
    onHeroButton = Ink,
)

private val DarkPalette = Palette(
    card = NightCard,
    fill = NightFill,
    raised = Color(0xFF454D48),
    line = NightLine,
    voice = NightVoice,
    onVoice = NightPaper,
    voiceTint = Color(0xFF163324),
    onVoiceTint = Color(0xFF8FEBB6),
    native = NightInk,
    close = Color(0xFFFFB84D),
    closeTint = Color(0xFF38290F),
    wrong = NightSlip,
    wrongTint = Color(0xFF3B1E18),
    missing = Color(0xFF858D88),
    recording = Color(0xFFE5503A),
    hero = Color(0xFF15291E),
    onHero = Color(0xFFFFFFFF),
    onHeroQuiet = Color(0xFFB4BBB7),
    heroFill = Color(0xFF1F3A2B),
    heroAccent = Color(0xFF5FE39C),
    heroButton = Color(0xFFFFFFFF),
    onHeroButton = Ink,
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** The app's own colours, as they are in the theme in use. */
val palette: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** Gentium Book Plus, made for phonetic writing: sounds are set in it, and nothing else. */
val Gentium = FontFamily(
    Font(R.font.gentium_book_plus_regular, FontWeight.Normal),
    Font(R.font.gentium_book_plus_bold, FontWeight.Bold),
)

/** Atkinson Hyperlegible Next, drawn so that look-alike letters differ: every word that is read or tapped. */
@OptIn(ExperimentalTextApi::class)
private val Atkinson = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { weight ->
        Font(R.font.atkinson_hyperlegible_next, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, spacing: Double = 0.0) =
    TextStyle(fontFamily = Atkinson, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.em)

/** One face in a few sizes: the word to say largest, then a figure, a page's name, a sentence, and so on down to a label. */
private val Type = Typography(
    displayLarge = type(56, 60, FontWeight.ExtraBold, -0.02),
    displayMedium = type(48, 52, FontWeight.ExtraBold, -0.02),
    displaySmall = type(36, 42, FontWeight.ExtraBold, -0.01),
    headlineLarge = type(32, 38, FontWeight.ExtraBold, -0.01),
    headlineMedium = type(28, 36, FontWeight.Bold),
    headlineSmall = type(24, 30, FontWeight.ExtraBold),
    titleLarge = type(20, 26, FontWeight.Bold),
    titleMedium = type(17, 24, FontWeight.Bold),
    titleSmall = type(15, 20, FontWeight.Bold),
    bodyLarge = type(16, 24),
    bodyMedium = type(15, 22),
    bodySmall = type(14, 20),
    labelLarge = type(16, 20, FontWeight.Bold),
    labelMedium = type(13, 18, FontWeight.SemiBold),
    labelSmall = type(12, 16, FontWeight.Bold, 0.08),
)

/**
 * How each verdict is coloured wherever phonemes are shown. A native sound is plain
 * ink: only the slips are marked, each also by its shape.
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
