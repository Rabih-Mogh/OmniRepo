package app.rakaat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.rakaat.data.Store
import app.rakaat.ui.App
import app.rakaat.ui.RakaatTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Every page begins with a blue header, so the clock and battery over it are light.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        Store.open(this)
        setContent {
            RakaatTheme { App() }
        }
    }
}
