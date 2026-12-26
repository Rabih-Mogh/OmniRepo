package app.spark

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.spark.data.Courses
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import app.spark.ui.App
import app.spark.ui.Sounds
import app.spark.ui.SparkTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.open(this)
        Library.open(this)
        Courses.open(this)
        Writer.open(this)
        Sounds.open(this)
        // The volume keys set how loud the app's sounds are, whether or not one is playing.
        volumeControlStream = AudioManager.STREAM_MUSIC
        // The app colours the whole window itself, edge to edge, and keeps clear of the phone's own bars.
        setContent { SparkTheme { App() } }
    }
}
