package app.fajralarm

import android.app.Activity
import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.util.Locale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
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
import app.fajralarm.core.PrayerTime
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
            // The first page: the date, the prayer whose time it is, the day's times, then the moon.
            compose.onNodeWithText("القمر").assertIsDisplayed()
            compose.onNodeWithText("الإمساك").assertIsDisplayed()
            compose.onNodeWithText("قيام الليل (الثلث الأخير)").assertIsDisplayed()
            // The pages are on the bar at the bottom, the first of them on the right.
            listOf("اليوم", "المنبّه", "الإعدادات").forEach { compose.onNode(tab(it)).assertIsDisplayed() }
            assertTrue(
                "the bar runs from the right",
                compose.onNode(tab("اليوم")).fetchSemanticsNode().boundsInRoot.left >
                    compose.onNode(tab("الإعدادات")).fetchSemanticsNode().boundsInRoot.left,
            )
        }
        open<MainActivity>("ar-fajr") {
            // The alarm for Fajr has a page of its own.
            goTo("المنبّه")
            compose.onNodeWithText("منبّه الفجر").assertIsDisplayed()
            assertTrue("the page's name starts from the right", startsFromTheRight("منبّه الفجر"))
            compose.onNodeWithText("المنبّه القادم").assertIsDisplayed()
            compose.onNodeWithText("قبل الفجر بـ", substring = true).assertIsDisplayed()
            compose.onNodeWithText("كل يوم", substring = true).assertIsDisplayed()
            compose.onNodeWithText("وأُوقف بحلّ المسألة الحسابية", substring = true).assertIsDisplayed()
            compose.onNodeWithText("جرّب المنبّه الآن").assertIsDisplayed()
            compose.onNodeWithText("القمر").assertDoesNotExist()
        }
        open<MainActivity>("ar-settings") {
            // Settings is a list of what is set, each row a page of its own.
            goTo("الإعدادات")
            listOf("الموقع", "الحساب", "الإشعارات", "الأدوات", "عن هذه الأوقات").forEach {
                compose.onNodeWithText(it).assertIsDisplayed()
            }
        }
        open<MainActivity>("ar-widgets") {
            goTo("الإعدادات", "الأدوات")
            compose.onNodeWithText("الإضافة إلى الشاشة الرئيسية").assertIsDisplayed()
            compose.onNodeWithContentDescription("رجوع").assertIsDisplayed()
        }
        open<MainActivity>("ar-notifications") {
            goTo("الإعدادات", "الإشعارات")
            compose.onNodeWithText("الصلاة الحالية على شاشة القفل").assertIsDisplayed()
        }
        open<MainActivity>("ar-location") {
            goTo("الإعدادات", "الموقع")
            compose.onNodeWithText("الموقع الحالي", substring = true).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h4400dp-420dpi")
    fun mainScreenInEnglish() {
        open<MainActivity>("en-main") {
            // The first page: the prayer, the day's times straight under it, the moon after. No settings here.
            compose.onNodeWithText("Imsak").assertIsDisplayed()
            compose.onNodeWithText("Shuruq").assertIsDisplayed()
            compose.onNodeWithText("Qiyam (last third)").assertIsDisplayed()
            assertTrue("the times come before the moon", top("Imsak") < top("Moon"))
            compose.onNodeWithContentDescription("The day from midnight to midnight, with the time now marked on it").assertIsDisplayed()
            compose.onNodeWithText("Next alarm").assertDoesNotExist()
            compose.onNodeWithText("Use my current location").assertDoesNotExist()
            compose.onNodeWithText("Method").assertDoesNotExist()
            compose.onNodeWithText("Keep the notification for").assertDoesNotExist()
            // What can stop an alarm is one line that says how many there are, and opens to show them.
            compose.onNodeWithText("4 things can stop your alarm").assertIsDisplayed()
            compose.onNodeWithText("Exact alarms are not allowed; the alarm may ring late.").assertDoesNotExist()
            assertTrue("the warning comes before the prayer", top("4 things can stop your alarm") < top("Imsak"))
            // The bar at the bottom has the three pages.
            listOf("Today", "Alarm", "Settings").forEach { compose.onNode(tab(it)).assertIsDisplayed() }
        }
        open<MainActivity>("en-warnings") {
            compose.onNodeWithText("Fix").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Exact alarms are not allowed; the alarm may ring late.").assertIsDisplayed()
            compose.onNodeWithText("Battery optimisation is on, so the phone may put the alarm to sleep.").assertIsDisplayed()
            compose.onNodeWithText("Hide").assertIsDisplayed()
        }
        open<MainActivity>("en-fajr") {
            // The alarm for Fajr: its settings are folded up to a row each, in one card, and open when tapped.
            goTo("Alarm")
            compose.onNodeWithText("Fajr alarm").assertIsDisplayed()
            assertTrue("the page's name starts from the left", !startsFromTheRight("Fajr alarm"))
            compose.onNodeWithText("Next alarm").assertIsDisplayed()
            // The card says how long it is until the alarm rings, and the Alarm row on which days it does.
            compose.onNodeWithText(" · in ", substring = true).assertIsDisplayed()
            compose.onNodeWithText("15 min before Fajr · Every day").assertIsDisplayed()
            compose.onNodeWithText("and turned off by solving the sum at", substring = true).assertIsDisplayed()
            assertTrue("the last alarm is under the settings", top("Last alarm") > top("To turn the alarm off"))
            compose.onNodeWithText("Solve a sum").assertIsDisplayed()
            compose.onNodeWithText("Test the alarm now").assertIsDisplayed()
            compose.onNodeWithText("Qiyam (last third)").assertDoesNotExist()
            compose.onNode(hasText("Alarm") and !tab("Alarm")).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Ring relative to").assertIsDisplayed()
            // Open, the row has its settings in place of the line that said what was set.
            compose.onNodeWithText("15 min before Fajr · Every day").assertDoesNotExist()
        }
        open<MainActivity>("en-settings") {
            // Settings: a list that says what is set in each group.
            goTo("Settings")
            listOf("Location", "Calculation", "Notifications", "Widgets", "About these times").forEach {
                compose.onNodeWithText(it).assertIsDisplayed()
            }
            compose.onNodeWithText("Current location: 33.89, 35.50").assertIsDisplayed()
            compose.onNodeWithText("Dar al-Fatwa, Lebanon, Standard (Shafi'i, Maliki, Hanbali)").assertIsDisplayed()
            compose.onNodeWithText("10 minutes before a time starts, 15 minutes before a prayer ends").assertIsDisplayed()
            compose.onNodeWithText("Frost: white with blue").assertIsDisplayed()
            compose.onNodeWithText("Check for updates").assertIsDisplayed()
        }
        open<MainActivity>("en-location") {
            goTo("Settings", "Location")
            compose.onNodeWithContentDescription("Back").assertIsDisplayed()
            compose.onNodeWithText("Current location: 33.8938, 35.5018").assertIsDisplayed()
            compose.onNodeWithText("Use my current location").assertIsDisplayed()
            compose.onNodeWithText("Method").assertDoesNotExist()
            // Back goes to the list again.
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Calculation").assertIsDisplayed()
        }
        open<MainActivity>("en-calculation") {
            // How the times are worked out: a list of choices, with the adjustments folded up.
            goTo("Settings", "Calculation")
            compose.onNodeWithText("Method").assertIsDisplayed()
            compose.onNodeWithText("Imsak before Fajr").assertIsDisplayed()
            compose.onNodeWithText("Fajr +2").assertIsDisplayed()
            // What the choices mean is in their lists, not on the page.
            compose.onNodeWithText("In the four schools", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Lebanon's official Sunni timetable", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Minute adjustments").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("+2 min").assertIsDisplayed()
        }
        open<MainActivity>("en-asr-ends") {
            // Where Asr's and Isha's time is shown as ending: each choice says what that moment is and whose view it is.
            goTo("Settings", "Calculation")
            compose.onNodeWithText("Asr ends").performScrollTo().performClick()
            compose.waitForIdle()
            listOf(
                "When a shadow is twice its object: the end of the preferred time (Shafi'i, Hanbali)",
                "20 minutes before sunset, as the sun yellows: the end of the preferred time (Maliki, and a Hanbali view)",
                "20 minutes before sunset, as the sun yellows: disliked after it (Hanafi, Shafi'i)",
            ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            compose.onAllNodesWithText("At Maghrib: the end of its time").assertCountEquals(2)
            compose.onNodeWithText("In the four schools", substring = true).assertExists()
        }
        open<MainActivity>("en-isha-ends") {
            goTo("Settings", "Calculation")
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
        open<MainActivity>("en-notifications") {
            // The reminders' lead times, how long a notice stays, and the lock screen's own notification.
            goTo("Settings", "Notifications")
            listOf(
                "Before a time starts", "Before a prayer ends", "Keep the notification for",
                "Close a full-screen notice after", "Current prayer on the lock screen",
            ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            compose.onNodeWithText("Before a time starts").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("20 minutes").performClick()
            compose.waitForIdle()
            assertEquals(20, SettingsStore(context).load().alertBeforeMinutes)
        }
        open<MainActivity>("en-about") {
            goTo("Settings", "About these times")
            // A key: each icon beside what it means, in three groups.
            listOf("The icon beside a time", "Notification, with sound", "The small marks under a name", "The times").forEach {
                compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
            }
            compose.onNodeWithText("A pink icon is a voluntary prayer; a quieter one is not a prayer.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("10 minutes before Fajr. Not a prayer").assertExists()
        }
        open<MainActivity>("en-widgets") {
            goTo("Settings", "Widgets")
            // The widget itself is drawn at the top, as it looks with these settings.
            compose.onNodeWithContentDescription("How the widget looks with these settings, at four cells by two").assertIsDisplayed()
            compose.onNodeWithText("Add the widget to the home screen").assertIsDisplayed()
            compose.onNodeWithText("Frost: white with blue").assertIsDisplayed()
            // The app's own colours are one of the themes.
            compose.onNodeWithText("Frost: white with blue").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Emerald: the app's own colours").performClick()
            compose.waitForIdle()
            assertEquals(WidgetTheme.EMERALD, SettingsStore(context).load().widgetTheme)
            captureScreenRoboImage("build/screens/en-widgets-emerald.png")
            compose.onNodeWithText("Emerald: the app's own colours").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Frost: white with blue").performClick()
            compose.waitForIdle()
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
        // The app follows the phone: the same pages, in their dark colours.
        open<MainActivity>("en-main-dark") {
            compose.onNodeWithText("Moon").assertIsDisplayed()
            compose.onNode(tab("Today")).assertIsDisplayed()
        }
        open<MainActivity>("en-fajr-dark") {
            goTo("Alarm")
            compose.onNodeWithText("Next alarm").assertIsDisplayed()
        }
        open<MainActivity>("en-alert-sheet-dark") {
            compose.onNodeWithContentDescription("Notify at Dhuhr").performScrollTo().performClick()
            compose.waitForIdle()
            listOf("When it starts", "With full-screen notice", "Vibration").forEach {
                compose.onNodeWithText(it).performClick()
                compose.waitForIdle()
            }
            compose.onNodeWithText("ON SCREEN").assertIsDisplayed()
        }
        open<MainActivity>("en-about-dark") {
            goTo("Settings", "About these times")
            compose.onNodeWithText("The icon beside a time").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h780dp-420dpi")
    fun mainScreenOnAPhoneSizedScreen() {
        // As it opens on a phone: the prayer and its countdown are on the first screen, over the bar.
        open<MainActivity>("en-main-phone") {
            compose.onNodeWithContentDescription("The day from midnight to midnight, with the time now marked on it").assertIsDisplayed()
            compose.onNode(tab("Settings")).assertIsDisplayed()
        }
        // The sheet behind a bell, the Alarm page and the year's day card where there is least room.
        open<MainActivity>("en-alert-sheet-phone") {
            compose.onNodeWithContentDescription("Notify at Asr").performScrollTo().performClick()
            compose.waitForIdle()
            listOf("15 minutes before it ends", "Notification only", "Sound").forEach {
                compose.onNodeWithText(it).performClick()
                compose.waitForIdle()
            }
            compose.onNodeWithText("Turn Asr's notice off").assertIsDisplayed()
            compose.onNodeWithText("Done").assertIsDisplayed()
        }
        open<MainActivity>("en-fajr-phone") {
            goTo("Alarm")
            compose.onNodeWithText("Sound & wake-up").assertIsDisplayed()
        }
        open<MainActivity>("en-year-phone") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Under each prayer: when it starts, then how long it lasts").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun theSheetBehindABellAndTheKeyInArabic() {
        open<MainActivity>("ar-alert-sheet") {
            compose.onNodeWithContentDescription("إشعار عند الظهر").performScrollTo().performClick()
            compose.waitForIdle()
            listOf("متى", "عند دخول الوقت", "على الشاشة", "الصوت", "تم").forEach {
                compose.onNodeWithText(it).assertIsDisplayed()
            }
            listOf("عند دخول الوقت", "مع تنبيه بملء الشاشة", "اهتزاز").forEach {
                compose.onNodeWithText(it).performClick()
                compose.waitForIdle()
            }
            assertTrue(
                "the sheet runs from the right",
                compose.onNodeWithText("إشعار فقط").fetchSemanticsNode().boundsInRoot.left >
                    compose.onNodeWithText("مع تنبيه بملء الشاشة").fetchSemanticsNode().boundsInRoot.left,
            )
        }
        open<MainActivity>("ar-about") {
            goTo("الإعدادات", "عن هذه الأوقات")
            compose.onNodeWithText("الأيقونة بجانب الوقت").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h780dp-420dpi")
    fun theTimesOnTheStripAreOneChoice() {
        val strip = "The day from midnight to midnight, with the time now marked on it"
        fun row(time: String) = hasText(time) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        // A long press on the strip opens the list of its times: the five prayers to begin with.
        open<MainActivity>("en-strip-times") {
            compose.onNodeWithContentDescription(strip).performTouchInput { longClick() }
            compose.waitForIdle()
            compose.onNodeWithText("Times on the strip").assertIsDisplayed()
            listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { compose.onNode(row(it)).assertIsOn() }
            listOf("Imsak", "Shuruq", "Duha", "Midnight", "Qiyam (last third)").forEach { compose.onNode(row(it)).assertIsOff() }
            compose.onNode(row("Duha")).assertTextContains("A length, in outline")
            // Duha is put on and Asr taken off, and it is kept.
            compose.onNode(row("Duha")).performClick()
            compose.onNode(row("Asr")).performClick()
            compose.waitForIdle()
            compose.onNode(row("Duha")).assertIsOn()
            compose.onNode(row("Asr")).assertIsOff()
            assertEquals(
                setOf(PrayerTime.FAJR, PrayerTime.DUHA, PrayerTime.DHUHR, PrayerTime.MAGHRIB, PrayerTime.ISHA),
                SettingsStore(context).load().stripTimes,
            )
        }
        // The same list is a page of the settings, which says what is on the strip.
        open<MainActivity>("en-strip-settings") {
            goTo("Settings")
            compose.onNodeWithText("Fajr, Duha, Dhuhr, Maghrib, Isha").assertIsDisplayed()
            compose.onNodeWithText("Times on the strip").performClick()
            compose.waitForIdle()
            compose.onNode(row("Duha")).assertIsOn()
            compose.onNode(row("Asr")).assertIsOff()
            listOf("Imsak", "Shuruq", "Asr", "Midnight", "Qiyam (last third)").forEach { compose.onNode(row(it)).performScrollTo().performClick() }
            compose.waitForIdle()
            assertEquals(PrayerTime.values().toSet(), SettingsStore(context).load().stripTimes)
        }
        // With every time on it the strip is still there on the first page, and on the year's.
        open<MainActivity>("en-main-strip-all") {
            compose.onNodeWithContentDescription(strip).assertIsDisplayed()
        }
        open<MainActivity>("en-year-strip-all") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Each prayer's time on every day of the year, on the clock from midnight to midnight").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun methodListInArabic() {
        open<MainActivity>("ar-methods") {
            goTo("الإعدادات", "الحساب")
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

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1100dp-420dpi")
    fun yearPage() {
        val chart = "Each prayer's time on every day of the year, on the clock from midnight to midnight"
        // Opened from Today's card: this year by the Gregorian calendar, with today picked.
        open<MainActivity>("en-year") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Through the year").assertIsDisplayed()
            compose.onNodeWithText(LocalDate.now().year.toString()).assertIsDisplayed()
            compose.onNodeWithText("Today, ", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Daylight", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Under each prayer: when it starts, then how long it lasts").assertIsDisplayed()
            compose.onNodeWithText("Fajr to Maghrib", substring = true).assertIsDisplayed()
            compose.onNodeWithContentDescription(chart).assertIsDisplayed()
        }
        // A tap on a row picks its day: one near the foot of the year is in December, one near its head in January.
        open<MainActivity>("en-year-picked") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription(chart).performTouchInput { click(Offset(centerX, height - 20.dp.toPx())) }
            compose.waitForIdle()
            compose.onNodeWithText(" Dec ", substring = true).assertIsDisplayed()
            compose.onNodeWithContentDescription(chart).performTouchInput { click(Offset(centerX, 60.dp.toPx())) }
            compose.waitForIdle()
            compose.onNodeWithText(" Jan ", substring = true).assertIsDisplayed()
            // A step back is the year before, and the same day of it.
            compose.onNodeWithContentDescription("Previous year").performClick()
            compose.waitForIdle()
            compose.onNodeWithText((LocalDate.now().year - 1).toString()).assertIsDisplayed()
            compose.onNodeWithText(" Jan ${LocalDate.now().year - 1}", substring = true).assertIsDisplayed()
        }
        // A day by its date: the selector opens on the picked day's month, in the calendar showing.
        open<MainActivity>("en-year-date") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Pick a date").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Pick a date").assertIsDisplayed()
            compose.onNodeWithText(LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale.US)).assertIsDisplayed()
        }
        // The fifteenth of the month before is gone to, in its own year, and Today is the way back.
        open<MainActivity>("en-year-jumped") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            val todayButton = hasText("Today") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            compose.onNode(todayButton).assertIsNotEnabled()
            compose.onNodeWithContentDescription("Pick a date").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Previous month").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("15").performClick()
            compose.waitForIdle()
            val day = LocalDate.now().minusMonths(1).withDayOfMonth(15)
            compose.onNodeWithText(day.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.US))).assertIsDisplayed()
            compose.onNodeWithText(day.year.toString()).assertIsDisplayed()
            compose.onNode(todayButton).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Today, ", substring = true).assertIsDisplayed()
            compose.onNodeWithText(LocalDate.now().year.toString()).assertIsDisplayed()
            compose.onNode(todayButton).assertIsNotEnabled()
        }
        // Back is today's page again.
        open<MainActivity>("en-main-after-year") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Moon").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1100dp-night-420dpi")
    fun yearPageByTheHijriCalendar() {
        open<MainActivity>("en-year-hijri-dark") {
            compose.onNodeWithText("Year").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Hijri").performClick()
            compose.waitForIdle()
            // The Hijri year today is in, and today's date by it first.
            val year = HijrahDate.from(LocalDate.now()).get(ChronoField.YEAR)
            compose.onNodeWithText(year.toString()).assertIsDisplayed()
            compose.onNodeWithText("Today, ", substring = true).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1100dp-420dpi")
    fun yearPageInArabic() {
        open<MainActivity>("ar-year") {
            compose.onNodeWithText("السنة").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("على مدار السنة").assertIsDisplayed()
            compose.onNodeWithText("ميلادي").assertIsDisplayed()
            compose.onNodeWithText("النهار", substring = true).assertIsDisplayed()
            compose.onNodeWithText("من الفجر إلى المغرب", substring = true).assertIsDisplayed()
            assertTrue(startsFromTheRight("على مدار السنة"))
        }
        open<MainActivity>("ar-year-hijri") {
            compose.onNodeWithText("السنة").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("هجري").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("اليوم، ", substring = true).assertIsDisplayed()
        }
        // The date selector by the Hijri calendar: its months, and the week from the right.
        open<MainActivity>("ar-year-date") {
            compose.onNodeWithText("السنة").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("هجري").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("اختيار تاريخ").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("اختيار تاريخ").assertIsDisplayed()
            compose.onNodeWithContentDescription("الشهر التالي").assertIsDisplayed()
        }
    }

    private inline fun <reified A : Activity> open(picture: String, check: () -> Unit) {
        ActivityScenario.launch(A::class.java).use {
            compose.waitForIdle()
            check()
            captureScreenRoboImage("build/screens/$picture.png")
        }
    }

    /** The button for [page] on the bar at the bottom. */
    private fun tab(page: String) = hasText(page) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    /** Goes to [page] from the bar at the bottom, and from the list there to [inside] if there is one. */
    private fun goTo(page: String, inside: String? = null) {
        compose.onNode(tab(page)).performClick()
        compose.waitForIdle()
        if (inside != null) {
            compose.onNodeWithText(inside).performClick()
            compose.waitForIdle()
        }
    }

    private fun top(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun startsFromTheRight(text: String): Boolean {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val node = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        return node.center.x > root.center.x
    }
}
