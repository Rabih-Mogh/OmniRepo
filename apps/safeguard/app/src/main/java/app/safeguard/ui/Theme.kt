package app.safeguard.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The app's few colours, each with one job. Deep is the dark green of a locked Safeguard
 * and of the screen that comes up over what was closed, with Raised a step lighter for
 * what stands on it; Lantern is amber, for what is waiting and nothing else. Red, in the
 * colour scheme, is for a Safeguard that isn't watching and nothing else.
 */
internal object Hue {
    val Deep = Color(0xFF0A3630)
    val OnDeep = Color(0xFFF1F4EF)
    val OnDeepSoft = Color(0xFFB9CFC8)
    val Raised = Color(0xFF145C53)
    val Lantern = Color(0xFFF0B354)
    val OnLantern = Color(0xFF3A2503)
}

// Every role is set: anything left out falls back to Material's purple baseline.
// The page is stone, a step darker than the white panels on it, so that they need no outline.
private val Day = lightColorScheme(
    primary = Color(0xFF0F4F45),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Hue.Deep,
    onPrimaryContainer = Hue.OnDeep,
    inversePrimary = Color(0xFF7FD1C2),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E8E2),
    onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF8F5A10),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBEBD0),
    onTertiaryContainer = Color(0xFF3A2503),
    background = Color(0xFFE9EDE8),
    onBackground = Color(0xFF16201D),
    surface = Color(0xFFE9EDE8),
    onSurface = Color(0xFF16201D),
    surfaceVariant = Color(0xFFD5DCD7),
    onSurfaceVariant = Color(0xFF4F5C58),
    surfaceTint = Color(0xFF0F4F45),
    inverseSurface = Color(0xFF2B3231),
    inverseOnSurface = Color(0xFFECF2F0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDA),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFD5DCD7),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF6F8F5),
    surfaceDim = Color(0xFFCCD4CE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8F5),
    surfaceContainer = Color(0xFFF1F4EF),
    // Dialogs sit on this one: paper, not a darker stone.
    surfaceContainerHigh = Color(0xFFF6F8F5),
    surfaceContainerHighest = Color(0xFFDDE3DE),
)

private val Night = darkColorScheme(
    primary = Color(0xFF7FD1C2),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF0F4F45),
    onPrimaryContainer = Hue.OnDeep,
    inversePrimary = Color(0xFF0F4F45),
    secondary = Color(0xFFB1CCC6),
    onSecondary = Color(0xFF1C3531),
    secondaryContainer = Color(0xFF233B37),
    onSecondaryContainer = Color(0xFFCCE8E1),
    tertiary = Hue.Lantern,
    onTertiary = Color(0xFF462A00),
    tertiaryContainer = Color(0xFF3B2A0E),
    onTertiaryContainer = Color(0xFFFBE3B5),
    background = Color(0xFF0B1413),
    onBackground = Color(0xFFDCE4E2),
    surface = Color(0xFF0B1413),
    onSurface = Color(0xFFDCE4E2),
    surfaceVariant = Color(0xFF2C3836),
    onSurfaceVariant = Color(0xFFB4C1BD),
    surfaceTint = Color(0xFF7FD1C2),
    inverseSurface = Color(0xFFDCE4E2),
    inverseOnSurface = Color(0xFF2B3231),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF899391),
    outlineVariant = Color(0xFF2C3836),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF323B39),
    surfaceDim = Color(0xFF0B1413),
    surfaceContainerLowest = Color(0xFF070F0E),
    surfaceContainerLow = Color(0xFF111B1A),
    surfaceContainer = Color(0xFF152120),
    surfaceContainerHigh = Color(0xFF1E2A28),
    surfaceContainerHighest = Color(0xFF283533),
)

// Rounder than Material's own: input boxes, panels and dialogs share one soft corner.
private val Round = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// Four sizes do the work: a page's name, a row's name, what is said about it, and a note
// under that. Names are semibold, so that a name and the line under it never look alike.
private val Type = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    )
}

/**
 * How the app writes its figures: minutes used, opening times, what is left of a wait.
 * Every digit is as wide as the next, so that a number counting down doesn't shuffle sideways.
 */
internal fun figures(size: TextUnit, weight: FontWeight = FontWeight.Normal): TextStyle =
    TextStyle(fontSize = size, fontWeight = weight, fontFeatureSettings = "tnum")

/** Light or dark as the phone is set. */
@Composable
fun SafeguardTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day, shapes = Round, typography = Type, content = content)
}
