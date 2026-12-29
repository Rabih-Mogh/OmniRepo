package app.recitation

import android.os.Build
import app.recitation.widget.StreakWidgets
import app.recitation.widget.VerseWidgets
import app.recitation.core.inPassages
import app.recitation.core.surahOf
import app.recitation.data.DailyVerse
import app.recitation.data.Settings
import app.recitation.data.VerseRef
import java.time.LocalDate
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.recitation.data.Appearance
import app.recitation.player.PlaybackService
import app.recitation.prepare.PrepareWorker
import app.recitation.prepare.Reminder
import app.recitation.ui.App
import app.recitation.ui.Choices
import app.recitation.ui.BandsBelow
import app.recitation.ui.ClearOfTheSides
import app.recitation.ui.OpeningScene
import app.recitation.ui.RecitationTheme
import app.recitation.ui.LocalScreenLight
import app.recitation.ui.ScreenLight
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider

class MainActivity : ComponentActivity() {

    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The starting screen (the icon on its own dark ground, from Android 12) doesn't cut to the
        // app: it fades away over the opening, which begins with the icon as and where it was.
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener { starting ->
                starting.animate().alpha(0f).setDuration(STARTING_FADE_MS).withEndAction { starting.remove() }.start()
            }
        }
        // Before anything is started: the listening goes on only while the app is on the screen.
        PrepareWorker.seen(true)
        // The app draws its own bars behind the phone's status bar and navigation buttons.
        val clear = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = clear, navigationBarStyle = clear)
        // The daily reminder, if it is on, is set again for the time chosen: the clock or its zone may have changed.
        runCatching { Reminder.set(applicationContext) }
        // The widget on the home screen, if there is one, as things stand now.
        runCatching { StreakWidgets.refresh(applicationContext) }
        runCatching { VerseWidgets.refresh(applicationContext) }
        if (savedInstanceState == null) shared(intent)
        // Each time the app is started afresh it begins with its opening, the sky of surahs, however it was reached
        // (its icon, its widget, the phone bringing it back after putting it away); not when it is only turned on
        // its side, nor when it was opened to do something (a playlist shared, a notice pressed).
        val opens = opensWith(intent?.action, openingShown)
        openingShown = true
        setContent {
            var opening by remember { mutableStateOf(opens) }
            val arabic = LocalConfiguration.current.locales[0].language == "ar"
            val choices = remember { Choices(applicationContext, arabic) }
            // Light or dark as the reader chose in the menu; as the phone is set, until they do.
            val dark = when (choices.appearance) {
                Appearance.AUTO -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            // The phone's own icons have to show against what is under them. At the top that
            // is always one of the app's bars, which are dark by day as well as by night, so
            // the icons there are light. At the bottom it is a bar on some screens and the
            // page on others.
            val barBelow = BandsBelow.count > 0 || opening
            // With the phone on its side its buttons, when they show, stand at a side of the screen, on the
            // strip there that has the bars' colour (ClearOfTheSides), whatever the screen: light there too.
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            val atSide = WindowInsets.navigationBars.let { it.getLeft(density, direction) > 0 || it.getRight(density, direction) > 0 }
            DisposableEffect(dark, barBelow, atSide) {
                val onBar = SystemBarStyle.dark(Color.TRANSPARENT)
                val onPage = if (dark) onBar else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = onBar, navigationBarStyle = if (barBelow || atSide) onBar else onPage)
                onDispose {}
            }
            // On its side the phone has little height to give, so its own bars go.
            val onItsSide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            DisposableEffect(onItsSide) {
                wholeScreen(onItsSide)
                onDispose {}
            }
            // How bright the screen is while the app is on it: as the reader set it here, or as the phone has it.
            val brightness = choices.brightness
            DisposableEffect(brightness) {
                window.attributes = window.attributes.also { it.screenBrightness = if (brightness < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else brightness }
                onDispose {}
            }
            val light = ScreenLight(
                brightness, choices.brightnessEdge,
                // Where a first change here begins from: the phone's own setting, as near as it can be read.
                phones = { runCatching { android.provider.Settings.System.getInt(contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f) },
                onBrightness = choices::light, onEdge = choices::lightEdge,
            )
            RecitationTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(LocalScreenLight provides light) { ClearOfTheSides { App(model, choices) } }
                    if (opening) {
                        val listening by model.stats.listening.collectAsStateWithLifecycle()
                        OpeningScene(listening.heardInFull(), onDone = { opening = false })
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        PrepareWorker.seen(true)
        model.carryOn()
    }

    override fun onStop() {
        super.onStop()
        // Turned on its side, the app is back at once.
        if (!isChangingConfigurations) PrepareWorker.seen(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Some phones bring their bars back after a dialog or the keyboard.
        if (hasFocus) wholeScreen(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
    }

    /**
     * With the phone held on its side ([whole]), the app has the whole screen: the status
     * bar and the navigation buttons are put away, and a swipe in from an edge shows them
     * for a moment. Upright, they are back.
     */
    private fun wholeScreen(whole: Boolean) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (whole) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shared(intent)
    }

    /**
     * A playlist shared from the YouTube app lands in the "add playlist" box; a tap on the
     * notification of a recitation that is playing shows its surah; a tap on the daily
     * reminder opens the Practise tab; a tap on the widget with the verse of the day opens
     * that verse in its surah, and counts as having opened it today.
     */
    private fun shared(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(model::offer)
            PlaybackService.OPEN_RECITING -> model.showReciting = true
            Reminder.OPEN_PRACTICE -> model.openPractice()
            VerseWidgets.OPEN_VERSE -> {
                val at = VerseRef(intent.getIntExtra(VerseWidgets.SURAH, 0), intent.getIntExtra(VerseWidgets.VERSE, 0))
                // Only a place the Quran has: an intent can carry anything.
                if (at.verse in 1..(surahOf(at.surah)?.verses ?: 0) && !inPassages(at.surah)) {
                    if (at == DailyVerse.of(LocalDate.now())) Settings.setVerseOpened(applicationContext, LocalDate.now().toEpochDay())
                    model.openVerse(at)
                }
            }
        }
    }
}

/** How long the starting screen takes to fade away over the app's first page, in ms. */
private const val STARTING_FADE_MS = 280L

/** Whether the opening has been shown since the app was last started: kept for as long as the app stays in the phone's memory. */
private var openingShown = false

/**
 * Whether the app's window, as it is made, begins with the opening: once for each time the
 * app is started afresh ([shown] is whether it has been since then), unless it was opened
 * to do a thing ([action]): a playlist shared to it, a notice pressed, or the verse of the day's widget.
 *
 * (In 1.117 and 1.118 it was shown only where the window was made new from the app's icon.
 * But the icon brings back the window the app already has, and when the phone has put the
 * app away meanwhile it makes that window again from what it kept of it, which is not a
 * new one: so after the first time the opening was hardly ever seen.)
 */
internal fun opensWith(action: String?, shown: Boolean): Boolean =
    !shown && action != Intent.ACTION_SEND && action != PlaybackService.OPEN_RECITING && action != Reminder.OPEN_PRACTICE && action != VerseWidgets.OPEN_VERSE
