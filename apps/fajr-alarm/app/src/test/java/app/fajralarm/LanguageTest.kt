package app.fajralarm

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.DismissMission
import app.fajralarm.core.IshaEnd
import app.fajralarm.core.WidgetTheme
import app.fajralarm.data.SettingsStore
import app.fajralarm.data.StopReason
import app.fajralarm.ui.AlarmActivity
import app.fajralarm.ui.MainActivity
import app.fajralarm.ui.SinkSetupActivity
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens the real screens on the JVM with the phone's language set to Arabic and to
 * English, checks each shows that language and lays out from the matching side, and
 * saves a picture of each screen to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguageTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /** A set-up alarm that has rung once, so every part of the main screen has something to show. */
    @Before
    fun setUp() {
        val store = SettingsStore(context)
        store.save(
            AlarmSettings(
                offsetMinutes = -15,
                fajrAdjustMinutes = 2,
                latitude = 33.8938,
                longitude = 35.5018,
                locationLabel = "Current location",
                dismissMission = DismissMission.MATH,
            ),
        )
        val rang = System.currentTimeMillis() - 3 * 60 * 60 * 1000
        store.recordRinging(rang)
        store.recordStop(StopReason.SUM, rang + 4 * 60 * 1000)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h4400dp-420dpi")
    fun mainScreenInArabic() {
        open<MainActivity>("ar-main") {
            // The first page: the moon, then the day's prayers.
            compose.onNodeWithText("مواقيت الصلاة").assertIsDisplayed()
            compose.onNodeWithText("القمر").assertIsDisplayed()
            compose.onNodeWithText("أوقات اليوم").assertIsDisplayed()
            compose.onNodeWithText("الإمساك").assertIsDisplayed()
            compose.onNodeWithText("قيام الليل (الثلث الأخير)").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("مواقيت الصلاة"))
        }
        open<MainActivity>("ar-fajr") {
            // The alarm for Fajr has a page of its own, reached from the side menu.
            goTo("منبّه الفجر")
            compose.onNodeWithText("المنبّه القادم").assertIsDisplayed()
            compose.onNodeWithText("قبل الفجر بـ", substring = true).assertIsDisplayed()
            compose.onNodeWithText("وأُوقف بحلّ المسألة الحسابية", substring = true).assertIsDisplayed()
            compose.onNodeWithText("جرّب المنبّه الآن").assertIsDisplayed()
            compose.onNodeWithText("أوقات اليوم").assertDoesNotExist()
        }
        open<MainActivity>("ar-widgets") {
            goTo("شاشة القفل والأدوات")
            compose.onNodeWithText("الصلاة الحالية على شاشة القفل").assertIsDisplayed()
        }
        open<MainActivity>("ar-location") {
            goTo("الموقع والحساب")
            compose.onNodeWithText("الموقع الحالي", substring = true).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h4400dp-420dpi")
    fun mainScreenInEnglish() {
        open<MainActivity>("en-main") {
            // The first page: the moon at the top, then the day's prayers. No settings here.
            compose.onNodeWithText("Prayer Times").assertIsDisplayed()
            compose.onNodeWithText("Imsak").assertIsDisplayed()
            compose.onNodeWithText("Shuruq").assertIsDisplayed()
            compose.onNodeWithText("Qiyam (last third)").assertIsDisplayed()
            assertTrue("the moon comes before the times", top("MOON") < top("TIMES OF THE DAY"))
            compose.onNodeWithText("NEXT ALARM").assertDoesNotExist()
            compose.onNodeWithText("Use my current location").assertDoesNotExist()
            compose.onNodeWithText("Method").assertDoesNotExist()
            assertTrue("the title starts from the left", !startsFromTheRight("Prayer Times"))
            // The side menu lists the other pages.
            compose.onNodeWithContentDescription("Menu").performClick()
            listOf("Prayers", "Fajr alarm", "Location & calculation", "Lock screen & widgets").forEach {
                compose.onNodeWithText(it).assertIsDisplayed()
            }
        }
        open<MainActivity>("en-fajr") {
            // The alarm for Fajr: its settings are folded up to a line each and open when tapped.
            goTo("Fajr alarm")
            compose.onNodeWithText("NEXT ALARM").assertIsDisplayed()
            compose.onNodeWithText("15 min before Fajr").assertIsDisplayed()
            compose.onNodeWithText("and turned off by solving the sum at", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Solve a sum").assertIsDisplayed()
            compose.onNodeWithText("Test the alarm now").assertIsDisplayed()
            compose.onNodeWithText("Qiyam (last third)").assertDoesNotExist()
            compose.onNodeWithText("ALARM").performClick()
            compose.onNodeWithText("Ring relative to").assertIsDisplayed()
        }
        open<MainActivity>("en-location-calculation") {
            // One page for where the times are for and how they are worked out, the place first.
            goTo("Location & calculation")
            compose.onNodeWithText("Current location: 33.8938, 35.5018").assertIsDisplayed()
            compose.onNodeWithText("Use my current location").assertIsDisplayed()
            assertTrue("the place comes before the method", top("LOCATION") < top("CALCULATION"))
            // The adjustments inside the page open in turn.
            compose.onNodeWithText("Method").assertIsDisplayed()
            compose.onNodeWithText("Imsak before Fajr").assertIsDisplayed()
            compose.onNodeWithText("Fajr +2").assertIsDisplayed()
            compose.onNodeWithText("Minute adjustments").performClick()
            compose.onNodeWithText("+2 min").assertIsDisplayed()
        }
        open<MainActivity>("en-asr-ends") {
            // Where Asr's and Isha's time is shown as ending: each choice says what that moment is and whose view it is.
            goTo("Location & calculation")
            compose.onNodeWithText("Asr ends").performScrollTo().performClick()
            compose.waitForIdle()
            listOf(
                "When a shadow is twice its object: the end of the preferred time (Shafi'i, Hanbali)",
                "20 minutes before sunset, as the sun yellows: the end of the preferred time (Maliki, and a Hanbali view)",
                "20 minutes before sunset, as the sun yellows: disliked after it (Hanafi, Shafi'i)",
            ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            compose.onAllNodesWithText("At Maghrib: the end of its time").assertCountEquals(2)
        }
        open<MainActivity>("en-isha-ends") {
            goTo("Location & calculation")
            compose.onNodeWithText("Isha ends").performScrollTo().performClick()
            compose.waitForIdle()
            listOf(
                "After the first third of the night: the end of the preferred time (Shafi'i, Maliki, Hanbali)",
                "After the first third of the night: the end of the recommended time (Hanafi)",
                "At midnight: the end of the preferred time (a view in the Shafi'i, Maliki and Hanbali schools)",
                "At midnight: disliked after it (Hanafi)",
            ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            compose.onAllNodesWithText("At Fajr: the end of its time").assertCountEquals(2)
            // Choosing one saves it and closes the list.
            compose.onNodeWithText("At midnight: the end of its time (Ibn Hazm, Ibn Uthaymin)").performClick()
            compose.waitForIdle()
            assertEquals(IshaEnd.MIDNIGHT_END, SettingsStore(context).load().ishaEnd)
            compose.onNodeWithText("At midnight: disliked after it (Hanafi)").assertDoesNotExist()
            compose.onNodeWithText("Isha ends").performScrollTo().performClick()
            compose.waitForIdle()
        }
        open<MainActivity>("en-widgets") {
            goTo("Lock screen & widgets")
            compose.onNodeWithText("Current prayer on the lock screen").assertIsDisplayed()
            compose.onNodeWithText("Add the “All times” widget").assertIsDisplayed()
            compose.onNodeWithText("Frost: white with blue").assertIsDisplayed()
            // Each of the widget's colours is picked from a palette, starting from the theme in use.
            compose.onNodeWithText("Highlight: the current prayer").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("#000000").performClick()
            compose.waitForIdle()
            SettingsStore(context).load().let {
                assertEquals(WidgetTheme.CUSTOM, it.widgetTheme)
                assertEquals("the picked colour", 0x000000, it.widgetColors.highlight)
                assertEquals("the rest is the theme it started from", 0xFFFFFF, it.widgetColors.background)
                assertEquals(0x0B2A6F, it.widgetColors.text)
            }
            compose.onNodeWithText("Your own colours").assertIsDisplayed()
            // The background can also be none at all; a colour picked after that brings it back.
            compose.onNodeWithText("Background").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Transparent: no background").performClick()
            compose.waitForIdle()
            assertEquals(0, SettingsStore(context).load().widgetColors.backgroundOpacity)
            compose.onNodeWithText("Background strength: 0%").assertIsDisplayed()
            compose.onNodeWithText("Background").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("#000000").performClick()
            compose.waitForIdle()
            SettingsStore(context).load().widgetColors.let {
                assertEquals(0x000000, it.background)
                assertEquals(90, it.backgroundOpacity)
            }
            compose.onNodeWithText("Background").performScrollTo().performClick()
            compose.waitForIdle()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-night-420dpi")
    fun mainScreenOnADarkPhone() {
        // The app follows the phone: the same page, in its dark colours.
        open<MainActivity>("en-main-dark") {
            compose.onNodeWithText("Prayer Times").assertIsDisplayed()
            compose.onNodeWithText("MOON").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun methodListInArabic() {
        open<MainActivity>("ar-methods") {
            goTo("الموقع والحساب")
            compose.onNodeWithText("الطريقة").performScrollTo().performClick()
            // The method the app starts with: on its row as the one in use, and in the list.
            compose.onAllNodesWithText("دار الفتوى – لبنان", substring = true).assertCountEquals(2)
            compose.onNodeWithText("أم القرى، مكة المكرمة", substring = true).assertIsDisplayed()
            compose.onNodeWithText("إغلاق").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun alarmScreenInArabic() {
        // Nothing is ringing here, and the alarm screen closes itself when it notices.
        compose.mainClock.autoAdvance = false
        open<AlarmActivity>("ar-alarm") {
            compose.onNodeWithText("حان وقت الفجر").assertIsDisplayed()
            compose.onNodeWithText("الصلاة خير من النوم").assertIsDisplayed()
            compose.onNodeWithText("حلّ المسألة لإيقاف المنبّه").assertIsDisplayed()
            // Five takes the plural used for three to ten; the digit is the phone's own.
            compose.onNodeWithText("دقائق", substring = true).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun sinkTestScreenInArabic() {
        open<SinkSetupActivity>("ar-sink-test") {
            compose.onNodeWithText("اختبار كشف المغسلة").assertIsDisplayed()
            compose.onAllNodesWithText("تم").onFirst().assertIsDisplayed()
        }
    }

    private inline fun <reified A : Activity> open(picture: String, check: () -> Unit) {
        ActivityScenario.launch(A::class.java).use {
            compose.waitForIdle()
            check()
            captureScreenRoboImage("build/screens/$picture.png")
        }
    }

    /** Opens the side menu and goes to the page called [page]. */
    private fun goTo(page: String) {
        compose.onNode(hasContentDescription("Menu") or hasContentDescription("القائمة")).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(page).performClick()
        compose.waitForIdle()
    }

    private fun top(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun startsFromTheRight(text: String): Boolean {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val node = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        return node.center.x > root.center.x
    }
}
