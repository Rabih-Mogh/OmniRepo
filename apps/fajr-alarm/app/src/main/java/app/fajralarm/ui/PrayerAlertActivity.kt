package app.fajralarm.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fajralarm.R
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerTime
import app.fajralarm.data.SettingsStore
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/**
 * The full-screen alert for a prayer time that has arrived: its name and clock time
 * on a black screen, under a verse when it is one of the five prayers, lock screen included, until it is answered or the time set for it in
 * the settings is up, when it closes by itself. Its notification stays behind. It is not the Fajr
 * alarm: the notification makes whatever sound was chosen for it and there is no mission.
 */
class PrayerAlertActivity : ComponentActivity() {

    private val clock = Handler(Looper.getMainLooper())
    private val close = Runnable { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Black bars over a black screen, with pale icons in them.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        show(intent)
    }

    // A later time arrived while this one was still up.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        val prayer = PrayerTime.values().firstOrNull { it.name == intent.getStringExtra(EXTRA_PRAYER) }
        val at = intent.getLongExtra(EXTRA_AT, 0L)
        if (prayer == null || at == 0L) {
            finish()
            return
        }
        val moment = PrayerMoment(prayer, Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
        // Left unanswered it goes away by itself, counted from when this time came up on the screen.
        clock.removeCallbacks(close)
        clock.postDelayed(close, SettingsStore(this).load().alertScreenSeconds * 1000L)
        setContent {
            FajrTheme {
                // OK closes this screen only: the notification stays in the shade for as long as the settings keep it.
                PrayerAlert(moment) { finish() }
            }
        }
    }

    override fun onDestroy() {
        clock.removeCallbacks(close)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PRAYER = "prayer"
        private const val EXTRA_AT = "at"

        fun intent(context: Context, moment: PrayerMoment): Intent =
            Intent(context, PrayerAlertActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra(EXTRA_PRAYER, moment.prayer.name)
                .putExtra(EXTRA_AT, moment.at.toInstant().toEpochMilli())
    }
}

/**
 * "And establish prayer for My remembrance" (Ta-Ha 14), in the spelling the Madinah mushaf's
 * own font is drawn for.
 */
internal const val PRAYER_VERSE = "وَأَقِمِ ٱلصَّلَوٰةَ لِذِكۡرِيٓ"

/** How large the verse is written where the screen has the width for it. */
private val VERSE_SIZE = 56.dp

/** A hairline with a small diamond in its middle, as over and under a heading in a mushaf. */
@Composable
internal fun VerseRule(colour: Color) {
    Canvas(Modifier.fillMaxWidth(0.7f).height(12.dp)) {
        val y = size.height / 2
        val gap = 10.dp.toPx()
        val d = 3.5.dp.toPx()
        drawLine(colour.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width / 2 - gap, y), 1.dp.toPx())
        drawLine(colour.copy(alpha = 0.55f), Offset(size.width / 2 + gap, y), Offset(size.width, y), 1.dp.toPx())
        drawPath(
            Path().apply {
                moveTo(size.width / 2, y - d); lineTo(size.width / 2 + d, y)
                lineTo(size.width / 2, y + d); lineTo(size.width / 2 - d, y); close()
            },
            colour,
        )
    }
}

/**
 * The verse between two rules, with what it means under it where the phone's language isn't
 * Arabic, and where it is from.
 */
@Composable
private fun PrayerVerse(pale: Color, dim: Color) {
    VerseRule(Color.White)
    // The Qur'an's own words are right-to-left Arabic whatever the phone's language is. They are
    // sized to the screen rather than to the phone's text size, and made smaller where a narrow
    // screen would cut them, so they stay whole on their one line.
    val hand = FontFamily(Font(R.font.uthmanic_hafs))
    val measurer = rememberTextMeasurer()
    // The one movement on this screen: the verse comes up out of the black as the screen opens.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(900)) }
    BoxWithConstraints(Modifier.fillMaxWidth().graphicsLayer { alpha = shown.value }, contentAlignment = Alignment.Center) {
        val size = with(LocalDensity.current) {
            val trial = 100f
            val width = measurer.measure(
                PRAYER_VERSE,
                TextStyle(fontFamily = hand, fontSize = trial.toSp(), textDirection = TextDirection.Rtl),
                softWrap = false,
            ).size.width
            minOf(VERSE_SIZE.toPx(), trial * maxWidth.toPx() / width * 0.97f).toSp()
        }
        Text(
            PRAYER_VERSE,
            fontFamily = hand,
            fontSize = size,
            lineHeight = size * 1.5f,
            color = Color.White,
            textAlign = TextAlign.Center,
            softWrap = false,
            style = TextStyle(textDirection = TextDirection.Rtl),
        )
    }
    VerseRule(Color.White)
    val meaning = stringResource(R.string.verse_prayer_meaning)
    if (meaning.isNotEmpty()) {
        Text(
            meaning,
            style = MaterialTheme.typography.titleMedium,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Normal,
            color = pale,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
    Text(
        stringResource(R.string.verse_prayer_source),
        style = MaterialTheme.typography.labelMedium,
        color = dim,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/**
 * Black with a few pale marks, like a phone's always-on clock: the clock time large and
 * thin, the prayer over it, and a quiet button. Nothing is lit that doesn't need to be.
 * One of the five prayers has the verse that asks for it written over the rest; a time
 * that isn't one of them, such as sunrise or Duha, doesn't.
 */
@Composable
internal fun PrayerAlert(moment: PrayerMoment, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pale = Color(0xFFE8E8E8)
    val dim = Color(0xFF8A8A8A)
    val dateFormat = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern("EEE d MMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (moment.prayer.obligatory) {
            Spacer(Modifier.weight(0.8f))
            PrayerVerse(pale, dim)
            Spacer(Modifier.weight(0.6f))
        } else {
            Spacer(Modifier.weight(1f))
        }
        Icon(painterResource(moment.prayer.icon), contentDescription = null, tint = pale, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(moment.label),
            style = MaterialTheme.typography.headlineSmall,
            color = pale,
            textAlign = TextAlign.Center,
        )
        Text(
            moment.at.clockTime(context),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Thin,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(moment.at.format(dateFormat), style = MaterialTheme.typography.titleMedium, color = dim)
        Text(
            stringResource(moment.prayer.alertText),
            style = MaterialTheme.typography.bodyLarge,
            color = dim,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Spacer(Modifier.weight(1f))
        OutlinedButton(
            onClick = onDismiss,
            border = BorderStroke(1.dp, dim),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = pale),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.prayer_alert_dismiss), style = MaterialTheme.typography.titleMedium)
        }
    }
}
