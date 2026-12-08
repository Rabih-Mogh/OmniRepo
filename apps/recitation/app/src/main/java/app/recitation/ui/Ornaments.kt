package app.recitation.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R
import app.recitation.core.SURAHS
import app.recitation.core.Surah
import app.recitation.data.SurahNames

/** The surah-name calligraphy fetched from Quran.com, once it is on the phone; null before. */
val LocalSurahNames = staticCompositionLocalOf<FontFamily?> { null }

/**
 * A surah's name as a title: in the calligraphy of the Madinah mushaf's own surah headings
 * when that font has been fetched; until then, and for a name that calligraphy doesn't
 * hold (the adhkar's), in the Madinah mushaf's text font. [withWord] puts "surah" before
 * the name. Screen readers get the plain name either way.
 */
@Composable
fun SurahTitle(surah: Surah, size: TextUnit, color: Color, modifier: Modifier = Modifier, withWord: Boolean = false) {
    val thuluth = LocalSurahNames.current
    // The fetched calligraphy holds the 114 surahs' names and no others; and only a surah is called one.
    val quran = surah.number <= SURAHS.size
    val plain = if (withWord && quran) stringResource(R.string.surah_title, surah.arabic) else surah.arabic
    if (thuluth != null && quran) {
        // The glyphs are private-use characters, which read left to right: the name first, the word after it.
        Text(
            SurahNames.glyph(surah.number) + if (withWord) SurahNames.SURAH_WORD else "",
            modifier.semantics { contentDescription = plain },
            fontFamily = thuluth, fontSize = size, color = color, maxLines = 1, softWrap = false,
            style = TextStyle(textDirection = TextDirection.Ltr),
        )
    } else {
        Text(
            plain, modifier.semantics { contentDescription = plain },
            fontFamily = MadinahFont, fontSize = size * 0.8f, color = color, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * A verse's number in the flower the run of days is drawn with: the eight-pointed star
 * with the number at its heart, and a petal between each two of its points. The star is
 * drawn in line and is solid inside, in [ground] (the page's colour unless told
 * otherwise), so whatever lies behind it doesn't show through; its petals are filled.
 * (Until 1.118 it was the star alone, as two crossed squares.)
 */
@Composable
fun StarNumber(
    number: Int,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    ground: Color = MaterialTheme.colorScheme.background,
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val reach = this.size.minDimension / 2
            val cx = this.size.width / 2
            val cy = this.size.height / 2
            // The star is most of it, so that a number of three figures has room at its heart; the petals stand in
            // the hollows between its points, clear of its line.
            val star = eightPointed(cx, cy, reach * STAR_OF_FLOWER)
            drawPath(star, ground)
            drawPath(star, color, style = Stroke(1.3.dp.toPx(), join = StrokeJoin.Round))
            for (k in 0 until 8) drawPath(petalOf(cx, cy, k * 45f + 22.5f, reach * 0.67f, reach, 0.56f), color)
        }
        Text(stringResource(R.string.number, number), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * A verse's number in an olive wreath: the number in a ring, with a sprig of four leaves up
 * each side of it. The sprig on the left turns gold once the verse has been [heard] in this
 * khatma, the one on the right once it has been [said] to the phone; until then each is a
 * faint outline. The ring is solid inside, in [ground], and a little wider for a number of
 * three figures, which is set a little smaller. (Until 1.125 it was the star of the run of
 * days, which a number of three figures crowded and which said nothing of the verse.)
 *
 * It is [size] tall and about a quarter wider than that. The sides don't swap in Arabic.
 */
@Composable
fun VerseNumber(
    number: Int,
    heard: Boolean,
    said: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    ground: Color = MaterialTheme.colorScheme.background,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    faint: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
    gold: Color = gilding(),
) {
    val long = number > 99
    val lit = floatArrayOf(
        animateFloatAsState(if (heard) 1f else 0f, tween(Motion.SLOW), label = "heard").value,
        animateFloatAsState(if (said) 1f else 0f, tween(Motion.SLOW), label = "said").value,
    )
    Box(modifier.size(size * WREATH_WIDE, size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * WREATH_WIDE, size)) {
            val unit = this.size.height / 40f
            val cx = this.size.width / 2
            val cy = this.size.height / 2
            val ring = (if (long) 13.8f else 12.8f) * unit
            val stem = ring + 2.4f * unit
            for ((k, side) in floatArrayOf(-1f, 1f).withIndex()) {
                val line = lerp(faint, gold, lit[k])
                // The stem follows the ring, from just off the bottom to two thirds of the way up the side.
                drawArc(
                    line, if (side < 0) 98f else 82f, side * -112f, false,
                    Offset(cx - stem, cy - stem), Size(stem * 2, stem * 2), style = Stroke(0.9f * unit, cap = StrokeCap.Round),
                )
                for ((n, at) in WREATH_LEAVES.withIndex()) {
                    val a = Math.toRadians(at.toDouble())
                    val sin = kotlin.math.sin(a).toFloat()
                    val cos = kotlin.math.cos(a).toFloat()
                    // Each leaf leans out from the way the stem is going, by the same angle.
                    val dx = side * (LEAN_COS * cos + LEAN_SIN * sin)
                    val dy = -LEAN_COS * sin + LEAN_SIN * cos
                    val turned = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), -dy.toDouble())).toFloat()
                    val leaf = petalOf(cx + side * stem * sin, cy + stem * cos, turned, 0f, (8.4f - n * 0.6f) * unit, 0.4f)
                    drawPath(leaf, lerp(ground, gold, lit[k]))
                    drawPath(leaf, line, style = Stroke(1f * unit, join = StrokeJoin.Round))
                }
            }
            drawCircle(ground, ring, Offset(cx, cy))
            drawCircle(color, ring, Offset(cx, cy), style = Stroke(1.4f * unit))
        }
        // The frame doesn't grow with the reader's text size, so the number grows only a little with it,
        // and three figures, which fill the ring as they are, not at all.
        val density = LocalDensity.current
        val figures = (if (long) 11f else 12.5f) * (size.value / 38f) * density.fontScale.coerceIn(1f, if (long) 1f else 1.15f)
        Text(
            stringResource(R.string.number, number),
            // (The line is as tall as the figures ask for, not as the text size would have it, so they stay in the ring's middle.)
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold, fontSize = with(density) { figures.dp.toSp() }, lineHeight = with(density) { (figures * 1.25f).dp.toSp() },
            ),
            color = ink, maxLines = 1, softWrap = false,
        )
    }
}

/** How wide a verse's wreath is against its height. */
private const val WREATH_WIDE = 1.26f

/** Where the leaves of a sprig stand on its stem, in degrees round the ring from straight down. */
private val WREATH_LEAVES = floatArrayOf(24f, 52f, 80f, 108f)

/** How far a leaf leans out from its stem: 40 degrees. */
private const val LEAN_COS = 0.766f
private const val LEAN_SIN = 0.643f

/** How far the star's points reach in a verse's number, as a part of the whole flower. */
private const val STAR_OF_FLOWER = 0.78f

/** A petal drawn to a point, from [from] to [to] out from ([cx], [cy]) along [turned] degrees from straight up; [fat] is its width against its length. */
internal fun petalOf(cx: Float, cy: Float, turned: Float, from: Float, to: Float, fat: Float): Path {
    val a = Math.toRadians(turned.toDouble())
    val outX = kotlin.math.sin(a).toFloat()
    val outY = -kotlin.math.cos(a).toFloat()
    val length = to - from
    val baseX = cx + outX * from
    val baseY = cy + outY * from
    // Widest a little below its middle.
    val midX = baseX + outX * length * 0.42f
    val midY = baseY + outY * length * 0.42f
    return Path().apply {
        moveTo(baseX, baseY)
        quadraticBezierTo(midX - outY * length * fat, midY + outX * length * fat, cx + outX * to, cy + outY * to)
        quadraticBezierTo(midX + outY * length * fat, midY - outX * length * fat, baseX, baseY)
        close()
    }
}

/**
 * A surah's number in the list of surahs: plain, and lighter than a heading, so the
 * surah's name beside it is what the eye goes to. Where the surah has a
 * recitation on the phone ([recitation]) it is in the app's colour, where it has none it
 * is grey. Under it is a mark for where its recitation stands: the bars of sound once one
 * has been listened to the end; the first bars and dots when the listening was left off
 * ([heard] is false); an hourglass while it waits its turn ([queued]); and the picture of
 * the work in its ring while it is being worked on ([working], which [workSays] puts in words).
 */
@Composable
fun SurahNumber(
    number: Int,
    modifier: Modifier = Modifier,
    recitation: Boolean = false,
    heard: Boolean = true,
    queued: Boolean = false,
    working: Picture? = null,
    workSays: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (recitation) colors.primary else colors.outline
    val label = when {
        working != null -> workSays
        queued -> stringResource(R.string.queued)
        recitation && !heard -> stringResource(R.string.has_recitation_unheard)
        recitation -> stringResource(R.string.has_recitation)
        else -> null
    }
    Column(if (label != null) modifier.semantics { contentDescription = label } else modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // A text that isn't one of the 114 has no number to show: the morning adhkar have the rising sun.
        if (number > SURAHS.size) Icon(AppIcons.Morning, null, Modifier.size(24.dp), tint = ink)
        else Text(stringResource(R.string.number, number), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium, fontSize = 20.sp), color = ink)
        when {
            working != null -> WorkIcon(working, null, Modifier.padding(top = 2.dp), size = 20.dp)
            queued -> Icon(AppIcons.Hourglass, null, Modifier.size(14.dp), tint = ink)
            recitation -> Icon(if (heard) AppIcons.Sound else AppIcons.SoundPart, null, Modifier.size(14.dp), tint = ink)
        }
    }
}

/** A hairline as wide as it is given room: one stands above a surah's heading on its title page and one below it. */
@Composable
fun HeadingRule(modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.height(8.dp)) { drawLine(line, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1.dp.toPx()) }
}

/**
 * The app's button: an icon and a word in a frame with round ends, in the theme's colour.
 * [filled] is for the one main action on a screen. [onBand] is for buttons sitting on the
 * coloured band, which are drawn in the band's own colours.
 */
@Composable
fun ThemeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    onBand: Boolean = false,
    enabled: Boolean = true,
) {
    val band = LocalBanner.current
    val accent = if (onBand) band.accent else MaterialTheme.colorScheme.primary
    val shape = CircleShape
    val padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    val content: @Composable () -> Unit = {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, maxLines = 1)
    }
    if (filled) {
        Button(
            onClick, modifier, enabled = enabled, shape = shape, contentPadding = padding,
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = if (onBand) band.onAccent else MaterialTheme.colorScheme.onPrimary,
            ),
        ) { content() }
    } else {
        OutlinedButton(
            onClick, modifier, enabled = enabled, shape = shape, contentPadding = padding,
            border = BorderStroke(1.2.dp, (if (onBand) band.content else accent).copy(alpha = if (enabled) 1f else 0.4f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (onBand) band.content else accent),
        ) { content() }
    }
}
