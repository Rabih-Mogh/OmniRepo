package app.recitation.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
 * A verse's number with an olive bough round it ([VerseBough]): the number in a fine ring,
 * and one bough that comes out from behind it, goes once round and draws away, with three
 * olives hanging from it. Until something has been done with the verse in this khatma the
 * bough is a ghost of itself, in [mist], the tint of the boughs behind a surah's name. Its
 * leaves come up in soft gold ([gilt]) once the verse has been [heard]; its olives, and the
 * ring in [gold], once it has been [said] to the phone. (Until 1.125 the number was in the
 * star of the run of days; until 1.131 in a wreath of two sprigs, the left for hearing and
 * the right for reciting.)
 *
 * It is [size] tall and about a quarter wider than that, and is the same in Arabic. On a
 * [ground] that is no colour at all the bough is cut away where the number stands; on any
 * other, that ground comes up softly through the leaves.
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
    gold: Color = gilding(),
    mist: BoughTints = boughMist(),
    gilt: BoughTints = boughGilt(),
) {
    val long = number > 99
    val heardBy = animateFloatAsState(if (heard) 1f else 0f, tween(Motion.SLOW), label = "heard")
    val saidBy = animateFloatAsState(if (said) 1f else 0f, tween(Motion.SLOW), label = "said")
    // By night, and on a band of colour, the shade is stronger and the light on an olive weaker.
    val dark = (if (ground.alpha > 0f) ground else MaterialTheme.colorScheme.background).luminance() < 0.5f
    Box(modifier.size(size * WREATH_WIDE, size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size * WREATH_WIDE, size).drawWithCache {
                val unit = this.size.height / VerseBough.REACH
                val middle = Offset(this.size.width / 2, this.size.height / 2)
                val ring = VerseBough.ring(long) * unit
                val bough = VerseBough.grow(number, long, unit, middle.x, middle.y)
                val far = bough.far.asAndroidPath()
                val shade = bough.shade.asAndroidPath()
                fun soft(by: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(by * unit, BlurMaskFilter.Blur.NORMAL) }
                val farPaint = soft(1f)
                val shadePaint = soft(0.55f)
                val edgePaint = soft(0.7f)
                val glowPaint = soft(0.55f).apply { style = Paint.Style.STROKE }
                val window = Path().apply { addOval(Rect(middle, ring)) }
                onDrawBehind {
                    val leaves = mist.toward(gilt, heardBy.value)
                    val fruit = mist.toward(gilt, saidBy.value)
                    val line = lerp(color, gold, saidBy.value)
                    val wide = (1.1f + 0.6f * saidBy.value) * unit
                    fun bough() {
                        drawIntoCanvas {
                            it.nativeCanvas.drawPath(far, farPaint.apply { this.color = leaves.back.copy(alpha = 0.8f).toArgb() })
                            it.nativeCanvas.drawPath(shade, shadePaint.apply { this.color = leaves.deep.copy(alpha = if (dark) 0.7f else 0.5f).toArgb() })
                        }
                        drawPath(bough.stem, leaves.deep)
                        drawPath(bough.dark, leaves.deep, alpha = 0.96f)
                        drawPath(bough.lit, leaves.leaf, alpha = 0.96f)
                        drawPath(bough.paleDark, leaves.leaf, alpha = 0.96f)
                        drawPath(bough.paleLit, leaves.pale, alpha = 0.96f)
                        drawPath(bough.ribs, leaves.pale, alpha = 0.8f, style = Stroke(0.2f * unit, cap = StrokeCap.Round))
                    }
                    if (ground.alpha > 0f) {
                        bough()
                        // The number's ground comes up through the leaves softly, not as a cut.
                        drawIntoCanvas { it.nativeCanvas.drawCircle(middle.x, middle.y, ring + 0.5f * unit, edgePaint.apply { this.color = ground.toArgb() }) }
                        drawCircle(ground, ring - 0.3f * unit, middle)
                    } else {
                        clipPath(window, ClipOp.Difference) { bough() }
                    }
                    for (olive in bough.olives) {
                        drawPath(
                            Path().apply { moveTo(olive.from.x, olive.from.y); quadraticBezierTo(olive.by.x, olive.by.y, olive.to.x, olive.to.y) },
                            fruit.deep, style = Stroke(0.4f * unit, cap = StrokeCap.Round),
                        )
                        rotate(olive.turned, olive.at) {
                            drawOval(
                                Brush.radialGradient(
                                    0f to fruit.pale, 0.55f to fruit.leaf, 1f to fruit.deep,
                                    center = olive.at + Offset(-0.48f * unit, -0.88f * unit), radius = 3.3f * unit,
                                ),
                                olive.at - Offset(1.7f * unit, 2.2f * unit), Size(3.4f * unit, 4.4f * unit),
                            )
                            // The light on it.
                            if (ground.alpha > 0f) drawOval(ground, olive.at + Offset(-1f * unit, -1.5f * unit), Size(0.9f * unit, 1.4f * unit), alpha = if (dark) 0.25f else 0.55f)
                        }
                    }
                    // Recited: the ring is gold, with a little of its light round it.
                    if (saidBy.value > 0f) {
                        drawIntoCanvas {
                            it.nativeCanvas.drawCircle(middle.x, middle.y, ring, glowPaint.apply { strokeWidth = wide + 1.6f * unit; this.color = line.copy(alpha = 0.28f * saidBy.value).toArgb() })
                        }
                    }
                    drawCircle(line, ring, middle, style = Stroke(wide))
                }
            },
        )
        // The bough doesn't grow with the reader's text size, so the number grows only a little with it,
        // and three figures, which fill the ring as they are, not at all.
        val density = LocalDensity.current
        val figures = (if (long) 10f else 11.3f) * (size.value / 38f) * density.fontScale.coerceIn(1f, if (long) 1f else 1.12f)
        Text(
            stringResource(R.string.number, number),
            // (The line is as tall as the figures ask for, not as the text size would have it, so they stay in the ring's middle.)
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold, fontSize = with(density) { figures.dp.toSp() }, lineHeight = with(density) { (figures * 1.25f).dp.toSp() },
                // (Nor does the room between the figures grow with the text size: the ring is closer round them than the wreath's was.)
                letterSpacing = with(density) { 0.3.dp.toSp() },
            ),
            color = ink, maxLines = 1, softWrap = false,
        )
    }
}

/** How wide a verse's bough is drawn against its height. */
private const val WREATH_WIDE = 1.26f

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
