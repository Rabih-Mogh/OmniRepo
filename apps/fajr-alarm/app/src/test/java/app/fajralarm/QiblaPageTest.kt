package app.fajralarm

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.fajralarm.core.AlarmSettings
import app.fajralarm.data.SettingsStore
import app.fajralarm.ui.MainActivity
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

/** The Qibla page, with the phone's compass and without one. Pictures of it go to app/build/screens. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QiblaPageTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val sensors: SensorManager get() = context.getSystemService(SensorManager::class.java)

    @Before
    fun setUp() {
        SettingsStore(context).save(AlarmSettings(latitude = 33.8938, longitude = 35.5018, locationLabel = "Current location"))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h900dp-420dpi")
    fun `a phone with no compass finds the qibla by the sun and the moon`() {
        open("en-qibla-sky") {
            goTo("Qibla")
            compose.onNodeWithText("This phone has no compass, so the dial goes by the sun and the moon.").assertIsDisplayed()
            // There is nothing to choose between, and nothing is listened to.
            compose.onNodeWithText("Compass").assertDoesNotExist()
            assertTrue(shadowOf(sensors).listeners.isEmpty())
            // Whatever is up at the hour the test runs, it says where that is from the qibla, or that nothing is up.
            val lines = listOf("The sun is ", "The moon is ", "Neither the sun nor the moon is up")
            assertTrue(lines.any { compose.onAllNodes(hasText(it, substring = true)).fetchSemanticsNodes().isNotEmpty() })
            // Beirut's qibla, in figures.
            compose.onNodeWithText("162° from north, towards the south").assertIsDisplayed()
            compose.onNodeWithText("1,450 km to the Kaaba").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h900dp-420dpi")
    fun `with a compass the page says which way to turn and when the phone faces the qibla`() {
        val fused = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR)
        val magnet = ShadowSensor.newInstance(Sensor.TYPE_MAGNETIC_FIELD)
        shadowOf(sensors).addSensor(fused)
        shadowOf(sensors).addSensor(magnet)
        // The phone's sensors go by magnetic north, which in Beirut is a few degrees east of true north.
        val declination = GeomagneticField(33.8938f, 35.5018f, 0f, System.currentTimeMillis()).declination
        assertTrue("$declination", declination in 3f..8f)

        /** Lays the phone flat with its top towards [heading], counted from true north, and lets the dial settle. */
        fun point(heading: Float) {
            val half = Math.toRadians(-(heading - declination).toDouble()) / 2
            repeat(40) {
                shadowOf(sensors).sendSensorEventToListeners(
                    SensorEventBuilder.newBuilder().setSensor(fused)
                        .setValues(floatArrayOf(0f, 0f, sin(half).toFloat(), cos(half).toFloat())).build(),
                )
            }
            compose.waitForIdle()
        }
        fun magnetIs(accuracy: Int) {
            shadowOf(sensors).sendSensorEventToListeners(
                SensorEventBuilder.newBuilder().setSensor(magnet).setValues(floatArrayOf(20f, 10f, -30f)).setAccuracy(accuracy).build(),
            )
        }

        open("en-qibla-facing") {
            goTo("Qibla")
            compose.onNodeWithText("Finding north…").assertIsDisplayed()
            compose.onNodeWithText("This phone has no compass", substring = true).assertDoesNotExist()
            assertFalse(shadowOf(sensors).listeners.isEmpty())

            // Beirut's qibla is 162 degrees from north.
            magnetIs(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
            point(100f)
            compose.onNodeWithText("Turn right 62°").assertIsDisplayed()
            compose.onNodeWithText("The compass is unsure", substring = true).assertDoesNotExist()
            captureScreenRoboImage("build/screens/en-qibla-turn.png")
            point(200f)
            compose.onNodeWithText("Turn left 38°").assertIsDisplayed()
            // Past north the dial goes the short way round.
            point(350f)
            compose.onNodeWithText("Turn right 172°").assertIsDisplayed()
            point(10f)
            compose.onNodeWithText("Turn right 152°").assertIsDisplayed()

            // Within three degrees is facing it, and a hand that shakes a little more than that still is.
            point(164f)
            compose.onNodeWithText("Facing the qibla").assertIsDisplayed()
            point(167f)
            compose.onNodeWithText("Facing the qibla").assertIsDisplayed()
            point(170f)
            compose.onNodeWithText("Turn left 8°").assertIsDisplayed()
            point(166f)
            compose.onNodeWithText("Turn left 4°").assertIsDisplayed()

            // A magnet that is unsure of itself is said.
            magnetIs(SensorManager.SENSOR_STATUS_ACCURACY_LOW)
            point(162f)
            compose.onNodeWithText("The compass is unsure. Move the phone in a figure of eight, away from metal.").assertIsDisplayed()
            magnetIs(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
            point(162f)
            compose.onNodeWithText("The compass is unsure", substring = true).assertDoesNotExist()

            // The sky's way can be asked for, and the compass is let go while it is.
            compose.onNode(choice("Sun and moon")).performClick()
            compose.waitForIdle()
            assertTrue(shadowOf(sensors).listeners.isEmpty())
            compose.onNodeWithText("Facing the qibla").assertDoesNotExist()
            compose.onNode(choice("Compass")).performClick()
            compose.waitForIdle()
            assertFalse(shadowOf(sensors).listeners.isEmpty())
            point(162f)
            compose.onNodeWithText("Facing the qibla").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h900dp-night-420dpi")
    fun `the page in Arabic and in the dark`() {
        open("ar-qibla") {
            goTo("القبلة")
            compose.onNodeWithText("لا بوصلة في هذا الهاتف، فالقرص يعتمد على الشمس والقمر.").assertIsDisplayed()
            // The figures are in the digits Arabic is written with in Lebanon.
            compose.onNodeWithText("١٦٢° من الشمال، نحو الجنوب").assertIsDisplayed()
            compose.onNodeWithText("كم إلى الكعبة", substring = true).assertIsDisplayed()
            // The bar has the four pages, and the dial's letters are Arabic's.
            listOf("اليوم", "المنبّه", "القبلة", "الإعدادات").forEach { compose.onNode(tab(it)).assertIsDisplayed() }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h900dp-420dpi")
    fun `without a location it asks for one`() {
        SettingsStore(context).save(AlarmSettings())
        open("en-qibla-no-location") {
            goTo("Qibla")
            compose.onNodeWithText("The qibla depends on where you are. Set your location to find it.").assertIsDisplayed()
            compose.onNodeWithText("Set location").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Location").assertIsDisplayed()
        }
    }

    private fun open(picture: String, check: () -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            check()
            captureScreenRoboImage("build/screens/$picture.png")
        }
    }

    private fun tab(page: String) = hasText(page) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    /** One of the two ways the dial can go, on the switch over it. */
    private fun choice(way: String) = hasText(way) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun goTo(page: String) {
        compose.onNode(tab(page)).performClick()
        compose.waitForIdle()
    }
}
