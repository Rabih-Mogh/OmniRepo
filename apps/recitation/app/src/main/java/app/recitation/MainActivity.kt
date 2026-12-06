package app.recitation

import app.recitation.widget.StreakWidgets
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
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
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
import app.recitation.ui.RecitationTheme

class MainActivity : ComponentActivity() {

    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Before anything is started: the listening goes on only while the app is on the screen.
        PrepareWorker.seen(true)
        // The app draws its own bars behind the phone's status bar and navigation buttons.
        val clear = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = clear, navigationBarStyle = clear)
        // The daily reminder, if it is on, is set again for the time chosen: the clock or its zone may have changed.
        runCatching { Reminder.set(applicationContext) }
        // The widget on the home screen, if there is one, as things stand now.
        runCatching { StreakWidgets.refresh(applicationContext) }
        if (savedInstanceState == null) shared(intent)
        setContent {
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
            val barBelow = BandsBelow.count > 0
            DisposableEffect(dark, barBelow) {
                val onBar = SystemBarStyle.dark(Color.TRANSPARENT)
                val onPage = if (dark) onBar else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = onBar, navigationBarStyle = if (barBelow) onBar else onPage)
                onDispose {}
            }
            // On its side the phone has little height to give, so its own bars go.
            val onItsSide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            DisposableEffect(onItsSide) {
                wholeScreen(onItsSide)
                onDispose {}
            }
            RecitationTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ClearOfTheSides { App(model, choices) }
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
     * reminder opens the Practise tab.
     */
    private fun shared(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(model::offer)
            PlaybackService.OPEN_RECITING -> model.showReciting = true
            Reminder.OPEN_PRACTICE -> model.openPractice()
        }
    }
}
