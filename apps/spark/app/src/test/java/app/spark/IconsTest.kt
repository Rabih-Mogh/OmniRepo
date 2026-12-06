package app.spark

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.ui.Amber
import app.spark.ui.AppIcons
import app.spark.ui.SparkTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The app's own icons and the one on the phone's home screen, drawn on the JVM at the
 * sizes they are used at and larger, so their shapes can be looked at. Saves a picture to
 * app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconsTest {
    @get:Rule
    val compose = createComposeRule()

    private val icons = listOf(
        AppIcons.Reels, AppIcons.Books, AppIcons.Person, AppIcons.ReelsFilled, AppIcons.BooksFilled, AppIcons.PersonFilled, AppIcons.Spark,
        AppIcons.HeartOutline, AppIcons.Heart, AppIcons.Less, AppIcons.More, AppIcons.Sliders, AppIcons.Down,
        AppIcons.Close, AppIcons.Check, AppIcons.Back, AppIcons.Replay,
    )

    private fun draw() = compose.setContent {
        SparkTheme {
            Surface {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) {
                    Text("Icons")
                    for (size in listOf(22, 40)) {
                        for (row in icons.chunked(7)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                for (icon in row) Icon(icon, icon.name, Modifier.size(size.dp), tint = if (icon == AppIcons.Spark) Amber.ink else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    // The home-screen icon as a phone cuts it: its middle two thirds, as a circle and as a rounded square.
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        for (shape in listOf(CircleShape, RoundedCornerShape(22.dp))) {
                            Box(Modifier.size(96.dp).clip(shape), Alignment.Center) {
                                Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(144.dp))
                                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(144.dp))
                            }
                        }
                        Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.requiredSize(144.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h600dp-420dpi")
    fun `every icon is drawn, each with a name of its own`() {
        draw()
        compose.onNodeWithText("Icons").assertExists()
        assertEquals(icons.size, icons.map { it.name }.toSet().size)
        compose.onRoot().captureRoboImage("build/screens/icons.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h600dp-night-420dpi")
    fun `and in the dark`() {
        draw()
        compose.onRoot().captureRoboImage("build/screens/icons-night.png")
    }
}
