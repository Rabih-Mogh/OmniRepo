package app.recitation.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R
import app.recitation.core.SURAHS
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What is seen when the app is opened, over its first page: the sky of surahs. The icon is
 * in the middle, and around it the 114 surahs are stars, each as large as the surah is
 * long, on a spiral going out from the icon in the Quran's order; the ones in [heard]
 * (heard to their end) are lit in gold. Under them, the app's name, and how many are lit.
 *
 * It begins with the icon as large, and where, the phone's own starting screen has it, cut
 * round as it is there; the icon then draws back a little and is seen whole, and the stars
 * come out around it one after another, the nearest first. After [hold] ms the whole fades
 * away over the app, which has been drawing itself underneath. A touch anywhere sends it
 * away at once. [onDone] is called when it has gone.
 */
@Composable
fun OpeningScene(heard: Set<Int>, onDone: () -> Unit, modifier: Modifier = Modifier, hold: Long = OPENING_HOLD_MS) {
    val back = remember { Animatable(0f) }
    val out = remember { Animatable(0f) }
    val named = remember { Animatable(0f) }
    val shown = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    suspend fun leave() {
        shown.animateTo(0f, tween(Motion.BASE))
        onDone()
    }
    LaunchedEffect(Unit) {
        launch { back.animateTo(1f, tween(OPENING_BACK_MS, easing = FastOutSlowInEasing)) }
        launch {
            delay(OPENING_BACK_MS / 4L)
            out.animateTo(1f, tween(OPENING_OUT_MS, easing = LinearEasing))
        }
        launch {
            delay(OPENING_BACK_MS.toLong())
            named.animateTo(1f, tween(Motion.SLOW))
        }
        delay(hold)
        leave()
    }
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val says = stringResource(R.string.stats_surahs_heard, heard.size, SURAHS.size)
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown.value }
            .background(OpeningGround)
            .clickable(remember { MutableInteractionSource() }, indication = null) { scope.launch { leave() } }
            .testTag("opening"),
    ) {
        // The sky is as wide as the screen lets it be, and no taller than leaves room for the name under it.
        val reach = minOf(maxWidth / 2 - 9.dp, maxHeight * 0.22f)
        val scale = reach / SKY_REACH
        val middle = maxHeight * 0.45f
        val height = maxHeight
        Canvas(Modifier.fillMaxSize().testTag("opening-sky").clearAndSetSemantics {}) {
            val cx = size.width / 2
            val cy = middle.toPx()
            val outer = reach.toPx()
            val inner = outer * SKY_FROM
            val side = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
            for ((i, surah) in SURAHS.withIndex()) {
                // Each star takes a fifth of the whole coming-out to come out, the nearest starting first.
                val come = ((out.value - 0.8f * i / SURAHS.size) / 0.2f).coerceIn(0f, 1f)
                if (come == 0f) continue
                val r = sqrt(inner * inner + (outer * outer - inner * inner) * (i + 0.5f) / SURAHS.size)
                val angle = Math.toRadians(i * GOLDEN_ANGLE - 90.0)
                val big = (3f + 8f * sqrt(surah.verses / 286f)).dp.toPx() * scale
                val star = eightPointed(cx + side * r * cos(angle).toFloat(), cy + r * sin(angle).toFloat(), big * (0.4f + 0.6f * come))
                drawPath(star, if (surah.number in heard) OpeningGold else OpeningUnlit, alpha = come)
            }
        }
        // On the phone's starting screen the icon is 288 dp across and cut to a circle 192 dp across.
        Image(
            painterResource(R.drawable.ic_launcher_foreground), null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = middle - 144.dp)
                .size(288.dp)
                .graphicsLayer {
                    val small = ICON_BACK * scale
                    val size = 1f + (small - 1f) * back.value
                    scaleX = size
                    scaleY = size
                    translationY = (height / 2 - middle).toPx() * (1f - back.value)
                }
                .drawWithContent {
                    val cut = (96f + (150f - 96f) * back.value).dp.toPx()
                    clipPath(Path().apply { addOval(Rect(Offset(size.width / 2, size.height / 2), cut)) }) { this@drawWithContent.drawContent() }
                },
        )
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = middle + reach * 1.2f)
                .graphicsLayer {
                    alpha = named.value
                    translationY = (1f - named.value) * 12.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.app_name),
                color = Color.White,
                fontFamily = if (arabic) QuranFont else null,
                fontWeight = if (arabic) FontWeight.Normal else FontWeight.Bold,
                fontSize = if (arabic) 40.sp else 34.sp,
                modifier = Modifier.testTag("opening-name"),
            )
            // Nothing is said of the surahs until one has been heard to its end: the stars are there to be lit.
            if (heard.isNotEmpty()) Text(says, color = OpeningQuiet, fontSize = 15.sp, modifier = Modifier.testTag("opening-heard"))
        }
    }
}

/** The dark the icon stands on, which is the starting screen's ground too. */
private val OpeningGround = Color(0xFF0B1012)

/** A star that is lit, one that isn't, and the words under the name. */
private val OpeningGold = Color(0xFFFFB627)
private val OpeningUnlit = Color(0xFF1D4046)
private val OpeningQuiet = Color(0xFF8FA6AA)

/** How far out the stars go where there is room, and how far out they begin, as a part of that. */
private val SKY_REACH = 196.dp
private const val SKY_FROM = 124f / 196f

/** The turn from one star to the next, in degrees: no two stars come to stand in a line, so the ring fills evenly. */
private const val GOLDEN_ANGLE = 137.508

/** How small the icon draws back to, where the sky has room, as a part of its size on the starting screen. */
private const val ICON_BACK = 0.77f

/** How long the icon takes to draw back, and the stars to come out, in ms. */
private const val OPENING_BACK_MS = 600
private const val OPENING_OUT_MS = 800

/** How long the opening is on the screen before it fades away, in ms. */
const val OPENING_HOLD_MS = 1_600L
