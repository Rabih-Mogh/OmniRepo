package app.rakaat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.rakaat.data.Store
import app.rakaat.ui.App
import app.rakaat.ui.RakaatTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.open(this)
        setContent {
            RakaatTheme { App() }
        }
    }
}
