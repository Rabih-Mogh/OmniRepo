package app.fajralarm

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.test.espresso.Espresso
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.DayStrip
import app.fajralarm.core.AlertSound
import app.fajralarm.core.AsrEnd
import app.fajralarm.core.EndKind
import app.fajralarm.core.PrayerNotices
import app.fajralarm.prayer.CurrentPrayerText
import app.fajralarm.core.CalculationMethod
import app.fajralarm.data.Awaited
import app.fajralarm.core.NoticeKind
import app.fajralarm.core.DismissMission
import app.fajralarm.core.IshaEnd
import app.fajralarm.core.LockScreenCountdown
import app.fajralarm.core.PrayerAlert
import app.fajralarm.core.PrayerClock
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerNow
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.WidgetColors
import app.fajralarm.core.WidgetTheme
import app.fajralarm.data.SettingsStore
import app.fajralarm.prayer.PrayerTicker
import app.fajralarm.ui.MainActivity
import app.fajralarm.ui.endingIcon
import app.fajralarm.ui.icon
import app.fajralarm.ui.startingIcon
import app.fajralarm.ui.clockTime
import app.fajralarm.ui.label
import app.fajralarm.ui.PrayerAlertActivity
import app.fajralarm.widget.PrayerTimesWidget
import app.fajralarm.widget.MoonMark
import app.fajralarm.core.Moon
import app.fajralarm.widget.PrayerWidgets
import app.fajralarm.widget.WidgetPalette
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * The other prayers on the JVM: the list on the main screen, the notification a time
 * can ask for, the lock screen countdown and the two widgets. The clock here is the
 * real one, so each test works out what the current moment should show.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h4400dp-420dpi")
class PrayerTimesTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val store get() = SettingsStore(app)
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)
    private val notifications get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    private fun now(): PrayerNow = PrayerClock.at(ZonedDateTime.now(), beirut.calcParams()!!)!!

    /** A fixed moment in Beirut, for what depends on the time of day. */
    private fun at(hour: Int, minute: Int, settings: AlarmSettings = beirut): PrayerNow = PrayerClock.at(
        ZonedDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(hour, minute), ZoneId.of("Asia/Beirut")),
        settings.calcParams()!!,
    )!!

    /** The alarms queued with Android, as (when, whether it wakes the phone). */
    private fun queued(): List<Pair<Long, Boolean>> =
        shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
            .map { it.triggerAtMs to (it.type == AlarmManager.RTC_WAKEUP) }

    private fun PrayerMoment.millis() = at.toInstant().toEpochMilli()

    private fun texts(view: View): List<String> = when (view) {
        is Chronometer -> emptyList() // a running clock, not words
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    @Test
    fun `the main screen lists every time of the day and its icon sets what the phone does`() {
        store.save(beirut)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("Moon").assertIsDisplayed()
            // The noon prayer goes by Jumu'ah when the day listed is a Friday.
            val noon = if (now().day.date.dayOfWeek == DayOfWeek.FRIDAY) "Jumu'ah" else "Dhuhr"
            listOf("Imsak", "Shuruq", "Duha", noon, "Asr", "Maghrib", "Isha", "Midnight", "Qiyam (last third)").forEach {
                // "Asr" is also the name of a calculation setting further down.
                compose.onAllNodesWithText(it).onFirst().assertIsDisplayed()
            }
            // Each prayer has its shape, a dot or a ring, and says when its time runs out.
            compose.onAllNodesWithContentDescription("Obligatory").assertCountEquals(5)
            compose.onAllNodesWithContentDescription("Nafl").assertCountEquals(2)
            val endTime = SemanticsMatcher("starts with \"until\"") { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.startsWith("until ") } == true
            }
            compose.onAllNodes(endTime).assertCountEquals(7)
            // Fajr has the alarm, not a notice of its own: its icon says the alarm rings.
            compose.onNodeWithContentDescription("Notify at Fajr").assertDoesNotExist()
            compose.onNodeWithContentDescription("The alarm rings").assertIsDisplayed()
            compose.onNodeWithContentDescription("Solve a sum").assertDoesNotExist()

            // The icon beside a time opens the choice of what the phone does when it arrives.
            fun choose(what: String) {
                compose.onNodeWithText(what).performClick()
                compose.waitForIdle()
            }
            val dhuhr = compose.onNodeWithContentDescription("Notify at Dhuhr")
            dhuhr.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Nothing"))
            dhuhr.performScrollTo().performClick()
            compose.waitForIdle()
            // A sheet from the bottom, with the time's name on it and its choices in three named groups.
            listOf(
                "WHEN", "When it starts", "ON SCREEN", "Notification only", "With full-screen notice",
                "SOUND", "Sound", "Vibration", "Silent", "Done",
            ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            // Nothing is set yet, so there is nothing to turn off.
            compose.onNodeWithText("Turn $noon's notice off").assertIsNotEnabled()
            choose("Notification only")
            assertEquals(mapOf(PrayerTime.DHUHR to PrayerAlert(fullScreen = false, sound = AlertSound.SOUND)), store.load().alerts)
            // The sheet stays open, so the sound and the kind of notice are set in one go.
            choose("Vibration")
            choose("With full-screen notice")
            assertEquals(mapOf(PrayerTime.DHUHR to PrayerAlert(fullScreen = true, sound = AlertSound.VIBRATE)), store.load().alerts)
            dhuhr.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Notification + full-screen notice, Vibration only"))
            captureScreenRoboImage("build/screens/en-alert-menu.png")
            // The button at its foot clears the lot and closes the sheet.
            choose("Turn $noon's notice off")
            assertEquals(emptyMap<PrayerTime, PrayerAlert>(), store.load().alerts)
            compose.onNodeWithText("Vibration").assertDoesNotExist()
            dhuhr.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Nothing"))

            // From nothing to everything set, for the picture, and a mission for the alarm: its
            // icon is the first of the marks under Fajr's name.
            store.save(
                beirut.copy(
                    dismissMission = DismissMission.SINK_PHOTO,
                    alerts = mapOf(
                        PrayerTime.FAJR to PrayerAlert(atStart = false, before = true, ending = true),
                        PrayerTime.SUNRISE to PrayerAlert(),
                        PrayerTime.DUHA to PrayerAlert(before = true),
                        PrayerTime.DHUHR to PrayerAlert(before = true, ending = true),
                        PrayerTime.ASR to PrayerAlert(fullScreen = true, before = true, ending = true, sound = AlertSound.VIBRATE),
                        PrayerTime.MAGHRIB to PrayerAlert(fullScreen = true),
                        PrayerTime.ISHA to PrayerAlert(fullScreen = true, before = true, ending = true, sound = AlertSound.SILENT),
                        PrayerTime.LAST_THIRD to PrayerAlert(atStart = false, ending = true),
                    ),
                ),
            )
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Find a sink").assertIsDisplayed()
            compose.onNodeWithContentDescription("The alarm rings").assertIsDisplayed()
            // The button after a time is one icon wide whatever is set, so the times stand in one
            // column: until 1.146 it had an icon for each thing set and grew with them.
            val buttons = listOf("Notify at Imsak", "Reminders for Fajr", "Notify at Dhuhr", "Notify at Asr", "Notify at Isha")
                .map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
            assertEquals("every button starts at the same place", 1, buttons.map { it.left }.distinct().size)
            assertEquals("and is as wide as the others", 1, buttons.map { it.width }.distinct().size)
            compose.onNodeWithContentDescription("Notify at Isha").assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "Notification + full-screen notice, 10 minutes before it starts, 15 minutes before it ends, Silent",
                ),
            )
            captureScreenRoboImage("build/screens/en-prayers.png")
        }
    }

    @Test
    fun `with no bell, widget or lock screen notice nothing is queued`() {
        store.save(beirut)
        PrayerTicker.refresh(app)
        assertNull(store.awaitedPrayer)
        assertTrue(queued().isEmpty())
        assertTrue(notifications.isEmpty())
    }

    @Test
    fun `the phone is woken only for the time whose bell is on`() {
        // The third time from now: two others come before it and get no alarm at all.
        val belled = now().upcoming.drop(2).first { it.prayer != PrayerTime.FAJR }
        store.save(beirut.copy(alerts = bells(belled.prayer)))
        PrayerTicker.refresh(app)
        assertEquals(belled.prayer to belled.millis(), store.awaitedPrayer)
        assertEquals(listOf(belled.millis() to true), queued())
    }

    @Test
    fun `a bell queues the next time of the day and it gets its notification when it comes`() {
        store.save(beirut.copy(alerts = bells(*PrayerTime.values())))
        PrayerTicker.refresh(app)
        // Fajr's start is the alarm's, so a bell on it queues nothing.
        fun next() = now().upcoming.first { it.prayer != PrayerTime.FAJR }
        val next = next()
        assertEquals(next.prayer to next.millis(), store.awaitedPrayer)
        assertEquals("an alarm that wakes the phone is set for it", listOf(next.millis() to true), queued())
        assertTrue(notifications.isEmpty())

        // The time comes.
        store.awaitedPrayer = PrayerTime.ASR to System.currentTimeMillis() - 1_000
        PrayerTicker.refresh(app)
        val alert = notifications.single()
        assertEquals(FajrAlarmApp.CHANNEL_PRAYER, alert.channelId)
        assertTrue(alert.extras.getString(Notification.EXTRA_TITLE)!!.startsWith("Asr · "))
        assertEquals("It's time to pray.", alert.extras.getString(Notification.EXTRA_TEXT))
        // And the one after it is queued.
        assertEquals(next().prayer, store.awaitedPrayer?.first)
    }

    @Test
    fun `a time can be announced before it starts and before it ends`() {
        // What the phone is next woken for, with the bells as they are.
        fun awaited(settings: AlarmSettings): Awaited? {
            store.save(settings)
            store.awaited = null
            PrayerTicker.refresh(app)
            return store.awaited
        }
        val state = now()
        val coming = state.upcoming.first { it.prayer.obligatory && it.prayer != PrayerTime.FAJR && it.at.isAfter(state.nextEvent.at.plusMinutes(30)) }
        // A reminder twenty minutes before it starts is what the phone is woken for, ahead of the start itself.
        val early = awaited(beirut.copy(alerts = mapOf(coming.prayer to PrayerAlert(before = true)), alertBeforeMinutes = 20))!!
        assertEquals(NoticeKind.BEFORE, early.kind)
        assertEquals(coming.millis() - 20 * 60_000, early.at)
        assertEquals(coming.millis(), early.target)
        assertEquals(listOf(early.at to true), queued())
        // Without it, the start.
        assertEquals(NoticeKind.START, awaited(beirut.copy(alerts = bells(coming.prayer)))!!.kind)

        // The reminder comes: a plain notification that counts down to the start and is gone after it.
        fun arrive(kind: NoticeKind, minutes: Long, alert: PrayerAlert): Notification {
            val now = System.currentTimeMillis()
            store.save(beirut.copy(alerts = mapOf(PrayerTime.ASR to alert)))
            store.awaited = Awaited(PrayerTime.ASR, now - 1_000, kind, momentAt = now + 20 * 60_000, target = now + minutes * 60_000)
            app.getSystemService(NotificationManager::class.java).cancelAll()
            PrayerTicker.refresh(app)
            return notifications.single()
        }
        arrive(NoticeKind.BEFORE, 10, PrayerAlert(before = true, sound = AlertSound.VIBRATE)).let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER_VIBRATE, it.channelId)
            assertTrue(it.extras.getString(Notification.EXTRA_TITLE)!!.startsWith("Asr starts at "))
            assertEquals("In 10 minutes", it.extras.getString(Notification.EXTRA_TEXT))
            assertTrue(it.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
            assertNull("never over the whole screen", it.fullScreenIntent)
            assertTrue("gone once the time has come", abs(it.timeoutAfter - 10 * 60_000) < 5_000)
            assertEquals("the prayer's icon over a ring of dashes: about to start", R.drawable.ic_prayer_asr_starting, it.smallIcon.resId)
        }
        arrive(NoticeKind.ENDING, 15, PrayerAlert(fullScreen = true, ending = true)).let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER, it.channelId)
            assertTrue(it.extras.getString(Notification.EXTRA_TITLE)!!.startsWith("Asr ends at "))
            assertEquals("In 15 minutes", it.extras.getString(Notification.EXTRA_TEXT))
            assertNull(it.fullScreenIntent)
            assertEquals("the prayer's icon over a ring nearly drawn round: about to end", R.drawable.ic_prayer_asr_ending, it.smallIcon.resId)
        }
        // Every time has its icon for a reminder before it starts, and every prayer one for before it ends;
        // a moment with no end has none of those. Each is a drawing of its own that the phone can draw.
        PrayerTime.values().forEach { time ->
            val ringed = listOf(time.startingIcon) + listOfNotNull(time.endingIcon.takeIf { time.hasEnd })
            assertTrue("$time", time.icon !in ringed && ringed.distinct().size == ringed.size)
            ringed.forEach { assertNotNull("$time", ContextCompat.getDrawable(app, it)) }
            if (!time.hasEnd) assertEquals("$time has no end", time.icon, time.endingIcon)
        }
        val ringed = PrayerTime.values().flatMap { listOf(it.startingIcon, it.endingIcon) }.toSet() - PrayerTime.values().map { it.icon }.toSet()
        assertEquals("ten that start and seven that end", 17, ringed.size)
        // Turned off in the meantime, it says nothing.
        store.save(beirut.copy(alerts = bells(PrayerTime.ASR)))
        store.awaited = Awaited(PrayerTime.ASR, System.currentTimeMillis() - 1_000, NoticeKind.ENDING)
        app.getSystemService(NotificationManager::class.java).cancelAll()
        PrayerTicker.refresh(app)
        assertTrue(notifications.isEmpty())

        // The choices and the lead times are kept.
        val kept = beirut.copy(
            alerts = mapOf(
                PrayerTime.FAJR to PrayerAlert(atStart = false, ending = true),
                PrayerTime.ISHA to PrayerAlert(fullScreen = true, sound = AlertSound.SILENT, before = true, ending = true),
            ),
            alertBeforeMinutes = 20, alertEndingMinutes = 45,
        )
        store.save(kept)
        assertEquals(kept.alerts, store.load().alerts)
        assertEquals(20 to 45, store.load().let { it.alertBeforeMinutes to it.alertEndingMinutes })
        assertEquals("ten and fifteen minutes unless changed", 10 to 15, AlarmSettings().let { it.alertBeforeMinutes to it.alertEndingMinutes })
    }

    @Test
    fun `the sheet behind a bell has the reminders, and one bell sets every time`() {
        store.save(beirut)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            fun choose(what: String) {
                compose.onNodeWithText(what).performClick()
                compose.waitForIdle()
            }
            fun close() {
                compose.onNodeWithText("Done").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Done").assertDoesNotExist()
            }
            // Asr: a reminder before it ends, with nothing at its start.
            compose.onNodeWithContentDescription("Notify at Asr").performScrollTo().performClick()
            compose.waitForIdle()
            listOf("When it starts", "10 minutes before it starts", "15 minutes before it ends").forEach {
                compose.onNodeWithText(it).assertIsDisplayed()
            }
            choose("15 minutes before it ends")
            assertEquals(mapOf(PrayerTime.ASR to PrayerAlert(atStart = false, ending = true)), store.load().alerts)
            choose("When it starts")
            choose("10 minutes before it starts")
            assertEquals(mapOf(PrayerTime.ASR to PrayerAlert(before = true, ending = true)), store.load().alerts)
            compose.onNodeWithContentDescription("Notify at Asr").assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "Notification only, 10 minutes before it starts, 15 minutes before it ends, Sound",
                ),
            )
            // Taking the last of them off leaves nothing.
            choose("When it starts")
            choose("10 minutes before it starts")
            choose("15 minutes before it ends")
            assertTrue(store.load().alerts.isEmpty())
            compose.onNodeWithText("Turn Asr's notice off").assertIsNotEnabled()
            close()

            // A moment has no end to be reminded of.
            compose.onNodeWithContentDescription("Notify at Midnight").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("10 minutes before it starts").assertIsDisplayed()
            compose.onNodeWithText("15 minutes before it ends").assertDoesNotExist()
            close()

            // Fajr's start is the alarm's: its sheet says so, and has the two reminders and no more.
            compose.onNodeWithContentDescription("Reminders for Fajr").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("When it starts").assertDoesNotExist()
            compose.onNodeWithText("With full-screen notice").assertDoesNotExist()
            compose.onNodeWithText("ON SCREEN").assertDoesNotExist()
            compose.onNodeWithText("When Fajr starts, the alarm rings: that is set on the Alarm page.").assertIsDisplayed()
            compose.onNodeWithText("Turn Fajr's reminders off").assertIsDisplayed()
            choose("15 minutes before it ends")
            assertEquals(mapOf(PrayerTime.FAJR to PrayerAlert(atStart = false, ending = true)), store.load().alerts)
            close()

            // The bell above the list says the times differ, and sets them all alike.
            compose.onNodeWithText("Set one by one").assertIsDisplayed()
            compose.onNodeWithContentDescription("Notify at all times").performScrollTo().performClick()
            compose.waitForIdle()
            choose("Notification only")
            choose("15 minutes before it ends")
            val all = PrayerAlert(ending = true)
            assertEquals(PrayerTime.values().toSet(), store.load().alerts.keys)
            assertEquals(all, store.load().alerts[PrayerTime.MAGHRIB])
            assertEquals("no end to Imsak", PrayerAlert(), store.load().alerts[PrayerTime.IMSAK])
            assertEquals("Fajr keeps the alarm for its start", PrayerAlert(atStart = false, ending = true), store.load().alerts[PrayerTime.FAJR])
            compose.onNodeWithText("Set one by one").assertDoesNotExist()
            captureScreenRoboImage("build/screens/en-alert-all.png")
            choose("Turn every notice off")
            assertTrue(store.load().alerts.isEmpty())
        }
    }

    @Test
    fun `the lock screen notice can be kept for the last quarter of an hour only`() {
        store.save(beirut.copy(lockScreenCountdown = LockScreenCountdown.ENDING))
        // What the countdown runs to right now: the end of the current prayer, or the start of the next one.
        val target = now().let { it.currentEnds ?: it.next.at }.toInstant().toEpochMilli()
        fun minutesBefore(minutes: Long) = target - minutes * 60_000

        // Twenty minutes before: nothing is up, and the phone will be woken to put it up at fifteen.
        PrayerTicker.refresh(app, minutesBefore(20))
        assertTrue(notifications.none { it.channelId == FajrAlarmApp.CHANNEL_NOW })
        assertEquals(listOf(minutesBefore(15) to true), queued())

        // Nine minutes before: it is up, silent, counting down to that moment.
        PrayerTicker.refresh(app, minutesBefore(9))
        val notice = notifications.single { it.channelId == FajrAlarmApp.CHANNEL_NOW }
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertTrue("counts down to $target, was ${notice.`when`}", abs(notice.`when` - target) < 2_000)
        assertEquals("woken when it runs out, to take it down", listOf(target to true), queued())

        // Once that prayer's time is over it comes down until the next one is ending.
        PrayerTicker.refresh(app, target + 60_000)
        assertTrue(notifications.none { it.channelId == FajrAlarmApp.CHANNEL_NOW })

        // An on/off switch saved by an earlier version still means "always".
        app.getSharedPreferences("fajr_alarm", Context.MODE_PRIVATE).edit()
            .remove("lock_screen_notice").putBoolean("lock_screen_countdown", true).apply()
        assertEquals(LockScreenCountdown.ALWAYS, store.load().lockScreenCountdown)
    }

    @Test
    fun `a reminder of the moment the lock screen notice counts down to is that notice and not a second one`() {
        val manager = app.getSystemService(NotificationManager::class.java)
        // An afternoon in Beirut: Asr is current and runs out as Maghrib starts.
        val asr = at(15, 0)
        assertEquals(PrayerTime.ASR, asr.current!!.prayer)
        assertEquals(asr.next.at, asr.currentEnds)
        val target = asr.currentEnds!!.toInstant().toEpochMilli()
        fun minutesBefore(minutes: Long) = target - minutes * 60_000
        fun start(settings: AlarmSettings) {
            manager.cancelAll()
            store.save(settings)
            store.awaited = null
        }
        fun Notification.title() = extras.getString(Notification.EXTRA_TITLE)!!
        fun Notification.saidOnce() = flags and Notification.FLAG_ONLY_ALERT_ONCE != 0
        val ending = mapOf(PrayerTime.ASR to PrayerAlert(atStart = false, ending = true, sound = AlertSound.VIBRATE))

        // The notice comes up a quarter of an hour before Asr ends, and the reminder of its end is due then too.
        start(beirut.copy(lockScreenCountdown = LockScreenCountdown.ENDING, alerts = ending))
        PrayerTicker.refresh(app, minutesBefore(20))
        assertTrue(notifications.isEmpty())
        assertEquals(NoticeKind.ENDING to minutesBefore(15), store.awaited!!.let { it.kind to it.at })
        PrayerTicker.refresh(app, minutesBefore(15) + 1_000)
        notifications.single().let {
            assertEquals("heard the way the bell says", FajrAlarmApp.CHANNEL_PRAYER_VIBRATE, it.channelId)
            assertFalse("and heard", it.saidOnce())
            assertEquals("with the reminder's icon", R.drawable.ic_prayer_asr_ending, it.smallIcon.resId)
            assertTrue("the countdown itself: ${it.title()}", it.title().startsWith("Asr until "))
            assertTrue(it.flags and Notification.FLAG_ONGOING_EVENT != 0)
            assertTrue(abs(it.`when` - target) < 2_000)
        }
        // Drawn again later it stays where it is, and isn't heard a second time.
        PrayerTicker.refresh(app, minutesBefore(9))
        notifications.single().let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER_VIBRATE, it.channelId)
            assertTrue(it.saidOnce())
            assertEquals(R.drawable.ic_prayer_asr_ending, it.smallIcon.resId)
        }
        // Asr is over: it comes down.
        PrayerTicker.refresh(app, target + 60_000)
        assertTrue(notifications.isEmpty())

        // A notice that is up all the time has the prayer's plain icon until the reminder is due.
        start(beirut.copy(lockScreenCountdown = LockScreenCountdown.ALWAYS, alerts = ending, alertEndingMinutes = 30))
        PrayerTicker.refresh(app, minutesBefore(40))
        notifications.single().let {
            assertEquals(FajrAlarmApp.CHANNEL_NOW, it.channelId)
            assertEquals(R.drawable.ic_prayer_asr, it.smallIcon.resId)
        }
        PrayerTicker.refresh(app, minutesBefore(30) + 1_000)
        notifications.single().let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER_VIBRATE, it.channelId)
            assertFalse(it.saidOnce())
            assertEquals(R.drawable.ic_prayer_asr_ending, it.smallIcon.resId)
        }

        // A reminder due before the notice comes up is a notification of its own until it does.
        start(beirut.copy(lockScreenCountdown = LockScreenCountdown.ENDING, alerts = ending, alertEndingMinutes = 30))
        PrayerTicker.refresh(app, minutesBefore(40))
        PrayerTicker.refresh(app, minutesBefore(30) + 1_000)
        assertTrue(notifications.single().title().startsWith("Asr ends at "))
        PrayerTicker.refresh(app, minutesBefore(15))
        notifications.single().let {
            assertEquals("silent: the reminder was heard already", FajrAlarmApp.CHANNEL_NOW, it.channelId)
            assertTrue(it.saidOnce())
            assertEquals(R.drawable.ic_prayer_asr_ending, it.smallIcon.resId)
            assertTrue(it.title().startsWith("Asr until "))
        }

        // A reminder that Maghrib is about to start counts down to that same moment: the notice says so.
        start(
            beirut.copy(
                lockScreenCountdown = LockScreenCountdown.ALWAYS,
                alerts = mapOf(PrayerTime.MAGHRIB to PrayerAlert(atStart = false, before = true)),
                alertBeforeMinutes = 10,
            ),
        )
        PrayerTicker.refresh(app, minutesBefore(20))
        assertEquals(R.drawable.ic_prayer_asr, notifications.single().smallIcon.resId)
        PrayerTicker.refresh(app, minutesBefore(10) + 1_000)
        notifications.single().let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER, it.channelId)
            assertEquals(R.drawable.ic_prayer_maghrib_starting, it.smallIcon.resId)
            assertTrue(it.title(), it.title().startsWith("Maghrib at "))
            assertTrue(it.extras.getString(Notification.EXTRA_TEXT)!!.startsWith("Asr until "))
        }

        // With no notice on the lock screen the reminder is the one notification, as before.
        start(beirut.copy(lockScreenCountdown = LockScreenCountdown.OFF, alerts = ending))
        PrayerTicker.refresh(app, minutesBefore(20))
        PrayerTicker.refresh(app, minutesBefore(15) + 1_000)
        assertTrue(notifications.single().title().startsWith("Asr ends at "))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun `with full-screen alerts on a time opens over the whole screen`() {
        fun arrive(alert: PrayerAlert, prayer: PrayerTime = PrayerTime.ASR) {
            store.save(beirut.copy(alerts = mapOf(PrayerTime.ASR to alert, PrayerTime.MAGHRIB to PrayerAlert())))
            store.awaitedPrayer = prayer to System.currentTimeMillis() - 1_000
            PrayerTicker.refresh(app)
        }
        arrive(PrayerAlert())
        assertNull("a plain notification by default", notifications.single().fullScreenIntent)
        // It carries the time's own icon, so the status bar says which time it is, on the app icon's emerald.
        assertEquals(R.drawable.ic_prayer_asr, notifications.single().smallIcon.resId)
        assertEquals(app.getColor(R.color.notification_accent), notifications.single().color)

        arrive(PrayerAlert(fullScreen = true))
        val alert = notifications.single { it.channelId == FajrAlarmApp.CHANNEL_PRAYER }
        val screen = shadowOf(alert.fullScreenIntent).savedIntent
        assertEquals(PrayerAlertActivity::class.java.name, screen.component?.className)
        // Each time has its own: Maghrib, set to a plain notification, stays one.
        arrive(PrayerAlert(fullScreen = true), PrayerTime.MAGHRIB)
        assertNull(notifications.single().fullScreenIntent)
        assertEquals(R.drawable.ic_prayer_maghrib, notifications.single().smallIcon.resId)

        // It is heard the way it was set: by sound, by vibration, or not at all.
        fun channelFor(sound: AlertSound): String {
            arrive(PrayerAlert(fullScreen = true, sound = sound))
            return notifications.single { it.fullScreenIntent != null }.channelId
        }
        val manager = app.getSystemService(NotificationManager::class.java)
        assertEquals(FajrAlarmApp.CHANNEL_PRAYER, channelFor(AlertSound.SOUND))
        manager.getNotificationChannel(channelFor(AlertSound.VIBRATE)).let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER_VIBRATE, it.id)
            assertNull(it.sound)
            assertTrue(it.shouldVibrate())
        }
        manager.getNotificationChannel(channelFor(AlertSound.SILENT)).let {
            assertEquals(FajrAlarmApp.CHANNEL_PRAYER_SILENT, it.id)
            assertNull(it.sound)
            assertFalse(it.shouldVibrate())
            assertEquals("still able to open over the lock screen", NotificationManager.IMPORTANCE_HIGH, it.importance)
        }
        assertEquals(PrayerAlert(fullScreen = true, sound = AlertSound.SILENT), store.load().alerts[PrayerTime.ASR])

        // Version 1.75 kept one switch and one sound for every time: they carry over to each bell.
        app.getSharedPreferences("fajr_alarm", Context.MODE_PRIVATE).edit().clear()
            .putString("lat", "33.8938").putString("lng", "35.5018")
            .putStringSet("prayer_alerts", setOf("DHUHR", "ISHA"))
            .putBoolean("full_screen_alerts", true).putString("alert_sound", "VIBRATE").apply()
        assertEquals(
            mapOf(PrayerTime.DHUHR to PrayerAlert(true, AlertSound.VIBRATE), PrayerTime.ISHA to PrayerAlert(true, AlertSound.VIBRATE)),
            store.load().alerts,
        )
        arrive(PrayerAlert(fullScreen = true))

        // How long it stays is a setting: ten minutes here, counted from the time itself, which came a second ago.
        store.save(store.load().copy(alerts = mapOf(PrayerTime.ASR to PrayerAlert(fullScreen = true)), alertKeepMinutes = 10))
        store.awaitedPrayer = PrayerTime.ASR to System.currentTimeMillis() - 1_000
        PrayerTicker.refresh(app)
        assertTrue(notifications.single { it.fullScreenIntent != null }.timeoutAfter in 9 * 60_000L..10 * 60_000L)
        assertEquals(10, store.load().alertKeepMinutes)
        assertEquals("half an hour unless changed", 30, AlarmSettings().alertKeepMinutes)
        arrive(PrayerAlert(fullScreen = true))

        // The screen names the prayer and its time; answering it closes the screen and leaves the notification.
        ActivityScenario.launch<PrayerAlertActivity>(screen).use { scenario ->
            compose.waitForIdle()
            compose.onNodeWithText("Asr").assertIsDisplayed()
            compose.onNodeWithText("It's time to pray.").assertIsDisplayed()
            captureScreenRoboImage("build/screens/en-prayer-alert.png")
            compose.onNodeWithText("OK").performClick()
            compose.waitForIdle()
            scenario.onActivity { assertTrue(it.isFinishing) }
            // OK closes the screen only: the notification stays behind it, for half an hour from the time itself.
            val kept = notifications.single { it.fullScreenIntent != null }
            assertTrue("leaves after ${kept.timeoutAfter} ms", kept.timeoutAfter in 29 * 60_000L..30 * 60_000L)
        }
    }

    @Test
    fun `a time with its bell off, or one that came long ago, gets no notification`() {
        store.save(beirut.copy(alerts = bells(PrayerTime.DHUHR)))
        store.awaitedPrayer = PrayerTime.ASR to System.currentTimeMillis() - 1_000
        PrayerTicker.refresh(app)
        assertTrue(notifications.isEmpty())

        store.awaitedPrayer = PrayerTime.DHUHR to System.currentTimeMillis() - 20 * 60_000
        PrayerTicker.refresh(app)
        assertTrue(notifications.isEmpty())
    }

    @Test
    fun `the lock screen notice counts down to the end of the current prayer`() {
        store.save(beirut.copy(lockScreenCountdown = LockScreenCountdown.ALWAYS))
        PrayerTicker.refresh(app)
        val state = now()
        val target = (state.currentEnds ?: state.next.at).toInstant().toEpochMilli()

        val notice = notifications.single()
        assertEquals(FajrAlarmApp.CHANNEL_NOW, notice.channelId)
        assertEquals("the icon of the prayer it names", (state.current ?: state.next).prayer.icon, notice.smallIcon.resId)
        assertEquals(app.getColor(R.color.notification_accent), notice.color)
        assertTrue("it stays put", notice.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertTrue("counts down to $target, was ${notice.`when`}", abs(notice.`when` - target) < 2_000)
        assertEquals(Notification.VISIBILITY_PUBLIC, notice.visibility)
        val title = notice.extras.getString(Notification.EXTRA_TITLE)!!
        val name = app.getString((state.current ?: state.next).label)
        assertTrue(title, title.startsWith(name) && (" until " in title || " at " in title))
        // It has to be right the moment the screen lights up, so the phone is woken to change it.
        assertEquals(listOf(state.nextEvent.millis() to true), queued())
        assertNull(store.awaitedPrayer)

        store.save(beirut)
        PrayerTicker.refresh(app)
        assertTrue(notifications.isEmpty())
        assertTrue(queued().isEmpty())
    }

    @Test
    fun `a full-screen notice left unanswered closes by itself`() {
        assertEquals("after a minute unless changed", 60, AlarmSettings().alertScreenSeconds)
        fun open(): PrayerAlertActivity =
            Robolectric.buildActivity(PrayerAlertActivity::class.java, PrayerAlertActivity.intent(app, at(15, 0).next)).setup().get()
        fun pass(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

        store.save(beirut)
        val notice = open()
        pass(59)
        assertFalse("still up inside the minute", notice.isFinishing)
        pass(2)
        assertTrue(notice.isFinishing)

        // Sooner where the settings say so, and the choice is kept.
        store.save(beirut.copy(alertScreenSeconds = 15))
        assertEquals(15, store.load().alertScreenSeconds)
        val brief = open()
        pass(14)
        assertFalse(brief.isFinishing)
        pass(2)
        assertTrue(brief.isFinishing)

        // A later time that comes up while one is showing starts the count again.
        val again = Robolectric.buildActivity(PrayerAlertActivity::class.java, PrayerAlertActivity.intent(app, at(15, 0).next))
        again.setup()
        pass(10)
        again.newIntent(PrayerAlertActivity.intent(app, at(17, 0).next))
        pass(10)
        assertFalse(again.get().isFinishing)
        pass(6)
        assertTrue(again.get().isFinishing)
    }

    @Test
    fun `out of the box the times are Dar al-Fatwa's`() {
        assertEquals(CalculationMethod.DAR_AL_FATWA_LEBANON, AlarmSettings().method)
        // Nothing stored yet: the same. A method chosen earlier is kept.
        app.getSharedPreferences("fajr_alarm", Context.MODE_PRIVATE).edit().clear().apply()
        assertEquals(CalculationMethod.DAR_AL_FATWA_LEBANON, store.load().method)
        store.save(beirut.copy(method = CalculationMethod.MUSLIM_WORLD_LEAGUE))
        assertEquals(CalculationMethod.MUSLIM_WORLD_LEAGUE, store.load().method)
    }

    private val names = listOf("Imsak", "Fajr", "Shuruq", "Duha", "Dhuhr", "Asr", "Maghrib", "Isha", "Midnight", "Qiyam")

    /** These times with their bell on: a plain notification with its sound. */
    private fun bells(vararg times: PrayerTime) = times.associateWith { PrayerAlert() }

    /** Whether a row of the table shows the time left beside the name. */
    private fun View.counts() = findViewById<View>(R.id.row_left)?.visibility == View.VISIBLE

    private fun palette(theme: WidgetTheme) = WidgetPalette.of(beirut.copy(widgetTheme = theme))

    /** Whether a row of the table is the highlighted one. */
    private fun View.gold() = findViewById<View>(R.id.row_highlight)?.visibility == View.VISIBLE

    private fun times(state: PrayerNow?, width: Int, height: Int, settings: AlarmSettings = beirut): View =
        PrayerWidgets.timesViews(app, state, settings, size(width, height)).apply(app, FrameLayout(app))

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun `the prayer times widget is a table of the day's times with the current prayer marked`() {
        val afternoon = at(15, 0)
        val night = WidgetPalette.of(beirut)

        // At its smallest: the table in two columns of five, read down the first and then the second.
        val small = times(afternoon, 300, 120)
        assertEquals(names.take(5), rows(small, R.id.table_start).map { it.name() })
        assertEquals(names.drop(5), rows(small, R.id.table_end).map { it.name() })
        // The top line is the two dates; the time left is in the gold row and nowhere else.
        assertEquals("15 Jumada al-Akhirah 1448", small.text(R.id.widget_headline))
        assertEquals("Wed 25 Nov", small.text(R.id.widget_date))
        assertEquals("narrow: without the year", "15 Jumada al-Akhirah", times(afternoon, 250, 120).text(R.id.widget_headline))
        assertNull(small.findViewById<View>(R.id.widget_countdown))
        assertEquals("after Maghrib it is the next Hijri day", "16 Jumada al-Akhirah 1448", times(at(17, 0), 300, 120).text(R.id.widget_headline))
        assertEquals(
            "a day added where the month was announced a day later",
            "16 Jumada al-Akhirah 1448", times(afternoon, 300, 120, beirut.copy(hijriAdjustDays = 1)).text(R.id.widget_headline),
        )
        assertEquals(listOf("Asr"), rows(small).filter { it.gold() }.map { it.name() })
        assertEquals(
            "what came before Asr is faded",
            names.take(5), rows(small).filter { it.nameColor() == night.passed.light }.map { it.name() },
        )
        assertEquals(View.GONE, small.findViewById<View>(R.id.widget_next_line).visibility)
        assertEquals(View.GONE, small.findViewById<View>(R.id.widget_footer).visibility)
        assertTrue("no room for AM and PM", rows(small).none { it.text(R.id.row_time).endsWith("M") })
        // The gold row has the time left at its right, as big as the clock times; in a row this tight it takes the clock time's place.
        rows(small).single { it.gold() }.let {
            assertTrue(it.counts())
            assertTrue(it.findViewById<View>(R.id.row_countdown) is Chronometer)
            assertEquals("", it.text(R.id.row_time))
            assertEquals(
                rows(small).first().findViewById<TextView>(R.id.row_time).textSize,
                it.findViewById<TextView>(R.id.row_countdown).textSize,
            )
            assertTrue("on a filled pill", it.findViewById<ImageView>(R.id.row_left_frame).drawable != null)
            val row = it.findViewById<View>(R.id.row_left).parent as ViewGroup
            assertTrue("after the name, not beside it", row.indexOfChild(it.findViewById(R.id.row_left)) > row.indexOfChild(it.findViewById(R.id.row_name)))
        }
        assertEquals("only the gold row counts down", 1, rows(small).count { it.counts() })
        // Time left in the current prayer: an hourglass on the filled pill, in a row with room for the icon.
        fun View.pillIcon() = findViewById<ImageView>(R.id.row_left_icon)
            .let { app.resources.getResourceEntryName(shadowOf(it.drawable).createdFromResId) }
        fun View.countsTo() = findViewById<Chronometer>(R.id.row_countdown).base
        fun goldOf(state: PrayerNow, settings: AlarmSettings = beirut) = rows(times(state, 300, 400, settings)).single { it.gold() }
        goldOf(afternoon).let {
            assertEquals("Asr", it.name())
            assertEquals("ic_hourglass", it.pillIcon())
        }
        assertNull("a row is gold, so nothing is between the rows", waitIn(times(afternoon, 300, 400)))
        // It runs to the end chosen in the settings: with Asr ending when the sun yellows, that much sooner.
        val yellows = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS)
        val sooner = Duration.between(at(15, 0, yellows).currentEnds, afternoon.currentEnds)
        assertTrue("the chosen end is before Maghrib: $sooner", sooner > Duration.ofMinutes(15))
        assertTrue(abs(goldOf(afternoon).countsTo() - goldOf(at(15, 0, yellows), yellows).countsTo() - sooner.toMillis()) < 2_000)
        // Past that end no prayer is current, and no row is gold: the next prayer is not marked as if its
        // time had come. The wait for it is on a band between the rows, where the day has got to: under
        // Asr, which has been, and over Maghrib, behind a clock.
        val waiting = at(16, 20, yellows)
        assertNull(waiting.current)
        for ((width, height) in listOf(300 to 400, 300 to 120)) {
            val drawn = times(waiting, width, height, yellows)
            assertTrue("no gold row at $width x $height", rows(drawn).none { it.gold() })
            assertTrue("and no row counts down", rows(drawn).none { it.counts() })
            val wait = waitIn(drawn)!!
            assertEquals("Maghrib", wait.over)
            assertEquals("Maghrib in", wait.band.text(R.id.wait_name))
            // The countdown is in the frame the gold row has it in, but as a wait: behind a clock, the frame only an outline.
            assertTrue(wait.band.counts())
            assertEquals("ic_clock", wait.band.pillIcon())
            assertEquals(
                "widget_chip_outline",
                app.resources.getResourceEntryName(shadowOf(wait.band.findViewById<ImageView>(R.id.row_left_frame).drawable).createdFromResId),
            )
            // The highlight colour is the current prayer's: the wait is in the colour of the text, on a faint ground of it.
            val palette = palette(yellows.widgetTheme)
            fun tintOf(id: Int) =
                shadowOf(wait.band.findViewById<ImageView>(id).colorFilter as android.graphics.PorterDuffColorFilter).color
            for (id in listOf(R.id.wait_fill, R.id.row_left_frame, R.id.row_left_icon)) {
                assertEquals(palette.text.light, tintOf(id))
                assertNotEquals(palette.highlight.light, tintOf(id))
            }
            assertTrue("faint", wait.band.findViewById<ImageView>(R.id.wait_fill).imageAlpha < 64)
            for (id in listOf(R.id.wait_name, R.id.row_countdown)) {
                assertEquals(palette.text.light, wait.band.findViewById<TextView>(id).currentTextColor)
            }
            assertTrue(abs(wait.band.countsTo() - goldOf(afternoon).countsTo()) < 2_000)
            assertEquals(
                "as big as the clock times",
                rows(drawn).first().findViewById<TextView>(R.id.row_time).textSize, wait.band.findViewById<TextView>(R.id.row_countdown).textSize,
            )
            assertEquals(View.VISIBLE, wait.band.findViewById<View>(R.id.wait_band).visibility)
            assertEquals("written, not just a line", View.GONE, wait.band.findViewById<View>(R.id.wait_line).visibility)
            // Maghrib keeps its clock time, and is written like any time still to come.
            rows(drawn).single { it.name() == "Maghrib" }.let {
                assertTrue(it.text(R.id.row_time).isNotEmpty())
                assertEquals(night.text.light, it.nameColor())
            }
        }
        // In two columns the band is in one of them, and the other has its room at the same height, so the rows stay level.
        times(waiting, 300, 120, yellows).let { drawn ->
            val start = drawn.findViewById<ViewGroup>(R.id.table_start)
            val end = drawn.findViewById<ViewGroup>(R.id.table_end)
            assertEquals(start.childCount, end.childCount)
            val at = (0 until end.childCount).single { end.getChildAt(it).id == R.id.wait }
            assertEquals(View.VISIBLE, end.getChildAt(at).visibility)
            assertEquals(R.id.wait, start.getChildAt(at).id)
            assertEquals(View.INVISIBLE, start.getChildAt(at).visibility)
        }
        // In the narrowest columns the band has the name alone, from the edge, and the frame without its icon, as the gold row's is there.
        waitIn(times(waiting, 220, 110, yellows))!!.band.let {
            assertEquals("Maghrib", it.text(R.id.wait_name))
            assertTrue(listOf(R.id.wait_gap, R.id.wait_gap_medium, R.id.wait_gap_large).all { gap -> it.findViewById<View>(gap).visibility == View.GONE })
            assertEquals(View.GONE, it.findViewById<View>(R.id.row_left_icon).visibility)
            assertTrue(it.counts())
        }
        assertEquals("with the end left at Maghrib it is still Asr", "Asr", goldOf(at(16, 20)).name())
        // The same in the morning, when no prayer's time has come: the band is over Dhuhr.
        times(at(9, 0), 300, 400).let { drawn ->
            assertTrue(rows(drawn).none { it.gold() })
            assertEquals("Dhuhr", waitIn(drawn)!!.over)
            assertEquals("Dhuhr in", waitIn(drawn)!!.band.text(R.id.wait_name))
        }
        // The countdown is in the same column whichever it is: drawn at the same size, the frame on the
        // band ends where the frame on the gold row does, and the name starts where the rows' names do.
        for ((width, height) in listOf(300 to 400, 370 to 180, 300 to 120, 350 to 350)) {
            fun laid(view: View) = view.apply {
                measure(View.MeasureSpec.makeMeasureSpec(width * 3, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height * 3, View.MeasureSpec.EXACTLY))
                layout(0, 0, width * 3, height * 3)
            }
            fun View.rightIn(root: View): Int { val at = IntArray(2); getLocationInWindow(at); val base = IntArray(2); root.getLocationInWindow(base); return at[0] - base[0] + this.width }
            fun View.leftIn(root: View): Int { val at = IntArray(2); getLocationInWindow(at); val base = IntArray(2); root.getLocationInWindow(base); return at[0] - base[0] }
            // The same row both times: Maghrib gold once its time is on, and under the band just before.
            val before = laid(times(waiting, width, height, yellows))
            val during = laid(times(at(16, 40, yellows), width, height, yellows))
            val gold = rows(during).single { it.gold() }
            assertEquals("Maghrib", gold.name())
            val band = waitIn(before)!!.band
            assertEquals(
                "$width x $height: the frames end in the same place",
                gold.findViewById<View>(R.id.row_left).rightIn(during), band.findViewById<View>(R.id.row_left).rightIn(before),
            )
            assertEquals(
                "$width x $height: the names start in the same place",
                rows(before).single { it.name() == "Maghrib" }.findViewById<View>(R.id.row_name).leftIn(before),
                band.findViewById<View>(R.id.wait_name).leftIn(before),
            )
        }
        val then = waiting.next.at.withHour(16).withMinute(20)
        picture("widget-times-waiting-morning", times(at(9, 0), 300, 400), 300, 400, asOf = then.withHour(9).withMinute(0))
        picture("widget-times-current", times(afternoon, 300, 400), 300, 400, asOf = then.withHour(15).withMinute(0))
        picture("widget-times-waiting-narrow", times(waiting, 220, 110, yellows), 220, 110, asOf = then)
        picture("widget-times-waiting-two", times(waiting, 370, 180, yellows), 370, 180, asOf = then)
        picture("widget-times-waiting", times(waiting, 300, 400, yellows), 300, 400, asOf = then)
        picture("widget-times-waiting-small", times(waiting, 300, 120, yellows), 300, 120, asOf = then)
        // The other widget has its countdown over the table, so there the band is only a line.
        PrayerWidgets.currentViews(app, waiting, yellows, size(300, 400)).apply(app, FrameLayout(app)).let { drawn ->
            assertTrue(rows(drawn).none { it.gold() })
            val wait = waitIn(drawn)!!
            assertEquals("Maghrib", wait.over)
            assertEquals(View.GONE, wait.band.findViewById<View>(R.id.wait_band).visibility)
            assertEquals(View.VISIBLE, wait.band.findViewById<View>(R.id.wait_line).visibility)
            picture("widget-current-waiting", drawn, 300, 400, asOf = then)
        }
        picture(
            "widget-current-waiting-two",
            PrayerWidgets.currentViews(app, waiting, yellows, size(300, 200)).apply(app, FrameLayout(app)), 300, 200, asOf = then,
        )
        // Every time has its icon before its name, Imsak, Shuruq and midnight included.
        assertEquals(
            mapOf(
                "Imsak" to "ic_time_imsak", "Fajr" to "ic_prayer_fajr", "Shuruq" to "ic_time_shuruq", "Duha" to "ic_prayer_duha",
                "Dhuhr" to "ic_prayer_dhuhr", "Asr" to "ic_prayer_asr", "Maghrib" to "ic_prayer_maghrib",
                "Isha" to "ic_prayer_isha", "Midnight" to "ic_time_midnight", "Qiyam" to "ic_prayer_qiyam",
            ),
            rows(small).associate { it.name() to it.icon() },
        )

        // The icons are as big as the rows have room for: taller rows, and a wide enough widget, make them grow.
        fun iconsAt(width: Int, height: Int, settings: AlarmSettings = beirut) =
            rows(times(afternoon, width, height, settings)).mapNotNull { it.iconDp() }.distinct()
        assertEquals("at its smallest", listOf(16), iconsAt(300, 120))
        assertEquals("taller rows", listOf(20), iconsAt(300, 200))
        assertEquals("taller and wider", listOf(24), iconsAt(370, 200))
        assertEquals("narrow: held back however tall the rows", listOf(16), iconsAt(250, 200))
        assertEquals("one column, just tall enough for it", listOf(20), iconsAt(250, 286))
        assertEquals("one column with room", listOf(24), iconsAt(350, 350))
        val prayersOnly = beirut.copy(widgetTimes = PrayerTime.values().filter { it.obligatory }.toSet())
        assertEquals("fewer times listed leave each row taller", listOf(20), iconsAt(300, 120, prayersOnly))

        // With room to spare the clock time stays beside it.
        val roomy = times(afternoon, 370, 150)
        rows(roomy).single { it.gold() }.let {
            assertEquals("Asr", it.name())
            assertTrue(it.counts())
            assertTrue(it.text(R.id.row_time).isNotEmpty())
        }
        // With no prayer current no row is gold: the wait is on the band over the next prayer.
        val morning = times(at(9, 0), 300, 150)
        assertTrue(rows(morning).none { it.gold() })
        assertEquals("Dhuhr", waitIn(morning)!!.over)
        // The rows are as they were, five to a column.
        assertEquals(names.take(5), rows(morning, R.id.table_start).map { it.name() })
        assertEquals(names.drop(5), rows(morning, R.id.table_end).map { it.name() })
        // Late at night the table is already the new day's and nothing has passed: it is still last
        // evening's Isha, which isn't listed, so the wait for Fajr is at the head of the table.
        val late = times(at(3, 30), 300, 150)
        assertTrue(rows(late).none { it.gold() })
        assertEquals("Imsak", waitIn(late)!!.over)
        assertEquals("Fajr in", waitIn(late)!!.band.text(R.id.wait_name))
        assertTrue(rows(late).none { it.nameColor() == night.passed.light })

        // A little taller: a second countdown, to the next prayer, where the current one ends before it.
        val dawn = times(at(5, 30), 300, 200)
        assertEquals("Fajr", rows(dawn).single { it.gold() }.name())
        assertEquals(View.VISIBLE, dawn.findViewById<View>(R.id.widget_next_line).visibility)
        assertEquals("Next: Dhuhr in", dawn.text(R.id.widget_next))
        fun nextLine(state: PrayerNow, settings: AlarmSettings = beirut) =
            times(state, 300, 200, settings).findViewById<View>(R.id.widget_next_line).visibility
        assertEquals("Asr ends when Maghrib starts: one countdown says both", View.GONE, nextLine(afternoon))
        assertEquals("the headline already counts down to Dhuhr", View.GONE, nextLine(at(9, 0)))
        val yellow = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS)
        assertEquals("Asr shown ending before Maghrib", View.VISIBLE, nextLine(at(15, 0, yellow), yellow))

        // Taller still: one column, each prayer with its start and end, and a bell beside the times that notify.
        val belled = beirut.copy(alerts = mapOf(PrayerTime.DHUHR to PrayerAlert(), PrayerTime.MIDNIGHT to PrayerAlert(fullScreen = true, sound = AlertSound.VIBRATE), PrayerTime.DUHA to PrayerAlert(sound = AlertSound.VIBRATE)))
        val tall = times(afternoon, 250, 270, belled)
        assertEquals(names, rows(tall, R.id.table_start).map { it.name() })
        assertEquals(View.GONE, tall.findViewById<View>(R.id.table_end).visibility)
        assertTrue("tight: the time left takes the range's place", rows(tall).single { it.gold() }.let { it.counts() && it.text(R.id.row_time) == "" })
        assertTrue(rows(times(afternoon, 280, 270, belled)).single { it.gold() }.let { it.counts() && " – " in it.text(R.id.row_time) })
        val ranges = rows(tall).associate { it.name() to it.text(R.id.row_time) }
        assertEquals(
            "every prayer has a start and an end; Imsak, Shuruq and midnight are one moment, and Asr shows its time left",
            setOf("Imsak", "Shuruq", "Midnight", "Asr"), ranges.filterValues { " – " !in it }.keys,
        )
        assertEquals("Fajr ends at sunrise", ranges.getValue("Shuruq"), ranges.getValue("Fajr").substringAfter(" – "))
        assertEquals("Maghrib starts when Asr... ends: Isha starts when Maghrib ends", ranges.getValue("Isha").substringBefore(" – "), ranges.getValue("Maghrib").substringAfter(" – "))
        assertEquals("Qiyam ends at Fajr, as Isha does", ranges.getValue("Isha").substringAfter(" – "), ranges.getValue("Qiyam").substringAfter(" – "))
        // What the phone does at each time is shown in the app only: the widget has no icon for it.
        fun images(view: View): List<ImageView> = when (view) {
            is ImageView -> listOf(view)
            is ViewGroup -> (0 until view.childCount).flatMap { images(view.getChildAt(it)) }
            else -> emptyList()
        }
        val alertIcons = setOf(R.drawable.ic_alert_sound, R.drawable.ic_alert_vibrate, R.drawable.ic_alert_silent, R.drawable.ic_alert_screen)
        assertTrue(images(tall).none { it.drawable != null && shadowOf(it.drawable).createdFromResId in alertIcons })
        assertEquals(View.GONE, tall.findViewById<View>(R.id.widget_footer).visibility)

        // Tall and wide: the range with AM and PM, with no heading over it, and the next alarm at the bottom.
        val full = times(afternoon, 350, 350, belled)
        val table = rows(full, R.id.table_start)
        assertEquals("no heading row", names, table.map { it.name() })
        fun ends(view: View) = rows(view, R.id.table_start).associate { it.name() to it.text(R.id.row_time).substringAfter(" – ", "") }
        val begins = table.associate { it.name() to it.text(R.id.row_time).substringBefore(" – ") }
        val ends = ends(full)
        assertTrue("with AM and PM", begins.getValue("Fajr").endsWith("AM") && ends.getValue("Maghrib").endsWith("PM"))
        assertEquals("Fajr ends at sunrise", begins["Shuruq"], ends["Fajr"])
        assertEquals("Dhuhr ends at Asr", begins["Asr"], ends["Dhuhr"])
        assertEquals("Asr ends at Maghrib", begins["Maghrib"], ends["Asr"])
        assertEquals("Maghrib ends at Isha", begins["Isha"], ends["Maghrib"])
        assertEquals("Imsak, Shuruq and midnight are single moments", listOf("", "", ""), listOf("Imsak", "Shuruq", "Midnight").map(ends::getValue))
        assertEquals("Qiyam ends at the next Fajr", ends.getValue("Isha"), ends.getValue("Qiyam"))
        assertTrue("room for the time left and the range", table.single { it.gold() }.let { it.counts() && " – " in it.text(R.id.row_time) })
        val footer = full.findViewById<TextView>(R.id.widget_footer)
        assertEquals(View.VISIBLE, footer.visibility)
        assertTrue("the alarm, and not the method again: ${footer.text}", footer.text.startsWith("Alarm: ") && " · " !in footer.text)

        // The end a school sets inside a prayer's time is the one the table shows.
        val school = beirut.copy(asrEnd = AsrEnd.SHADOW_TWICE, ishaEnd = IshaEnd.FIRST_THIRD)
        val chosen = ends(times(at(15, 0, school), 350, 350, school))
        assertTrue("Asr no longer ends at Maghrib: $chosen", chosen["Asr"] != ends["Asr"] && chosen["Asr"] != "")
        assertTrue("Isha no longer ends at Fajr: $chosen", chosen["Isha"] != ends["Isha"] && chosen["Isha"] != "")
        assertEquals("the others are as they were", ends - "Asr" - "Isha", chosen - "Asr" - "Isha")

        // On a Friday the noon prayer is Jumu'ah, in the table and in its notification; the other days it is Dhuhr.
        val friday = PrayerClock.at(
            ZonedDateTime.of(LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), ZoneId.of("Asia/Beirut")), beirut.calcParams()!!,
        )!!
        val onFriday = times(friday, 300, 150)
        assertEquals(names.map { if (it == "Dhuhr") "Jumu'ah" else it }, rows(onFriday).map { it.name() })
        assertEquals("Jumu'ah", waitIn(onFriday)!!.over)
        assertEquals("Jumu'ah in", waitIn(onFriday)!!.band.text(R.id.wait_name))
        assertEquals("ic_prayer_dhuhr", rows(onFriday).single { it.name() == "Jumu'ah" }.icon())
        assertEquals("Jumu'ah", PrayerWidgets.currentViews(app, friday, beirut, size(60, 60)).apply(app, FrameLayout(app)).text(R.id.widget_headline))
        PrayerWidgets.currentViews(app, friday, beirut, size(156, 84)).apply(app, FrameLayout(app)).let {
            assertEquals("Jumu'ah", it.text(R.id.widget_headline))
            assertEquals("until it starts", it.text(R.id.widget_caption))
        }
        assertEquals(R.string.prayer_jumuah, friday.next.label)
        assertEquals(R.string.prayer_dhuhr, afternoon.day.moments().single { it.prayer == PrayerTime.DHUHR }.label)

        // Only the times chosen for the widgets are listed, in two columns as even as they come.
        val five = beirut.copy(widgetTimes = setOf(PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA))
        val fewer = times(afternoon, 300, 150, five)
        assertEquals(listOf("Fajr", "Dhuhr", "Asr"), rows(fewer, R.id.table_start).map { it.name() })
        assertEquals(listOf("Maghrib", "Isha", ""), rows(fewer, R.id.table_end).map { it.name() })
        assertEquals("Asr", rows(fewer).single { it.gold() }.name())
        val noAsr = times(afternoon, 300, 150, five.copy(widgetTimes = five.widgetTimes - PrayerTime.ASR))
        assertTrue("the current prayer isn't listed: no row is gold", rows(noAsr).none { it.gold() })
        assertEquals("and the wait for the next one is over its row", "Maghrib", waitIn(noAsr)!!.over)
        // With Fajr current but not listed, the band is over Dhuhr and counts down to Dhuhr, not to sunrise.
        val dawnNoFajr = times(at(5, 30), 300, 150, five.copy(widgetTimes = five.widgetTimes - PrayerTime.FAJR))
        assertTrue(rows(dawnNoFajr).none { it.gold() })
        waitIn(dawnNoFajr)!!.let {
            assertEquals("Dhuhr", it.over)
            assertEquals("Dhuhr in", it.band.text(R.id.wait_name))
            val left = it.band.findViewById<Chronometer>(R.id.row_countdown).base - android.os.SystemClock.elapsedRealtime()
            assertTrue(abs(left - (at(5, 30).next.at.toInstant().toEpochMilli() - System.currentTimeMillis())) < 2_000)
        }
        // Neither of the two is listed: the band names the next prayer all the same, where the day has got to.
        val obligatoryOff = times(afternoon, 300, 150, beirut.copy(widgetTimes = setOf(PrayerTime.SUNRISE, PrayerTime.MIDNIGHT)))
        assertTrue("neither is listed: no gold row", rows(obligatoryOff).none { it.gold() })
        assertEquals("Midnight", waitIn(obligatoryOff)!!.over)
        assertEquals("Maghrib in", waitIn(obligatoryOff)!!.band.text(R.id.wait_name))
        assertTrue(rows(times(afternoon, 300, 150, beirut.copy(widgetTimes = emptySet()))).isEmpty())
        store.save(five)
        assertEquals(five.widgetTimes, store.load().widgetTimes)

        // Every size from four cells by two that the home screen is offered draws all the times.
        PrayerWidgets.SIZES.filter(PrayerWidgets::hasAllTimes).also { assertEquals(5, it.size) }.forEach { size ->
            val view = PrayerWidgets.views(app, afternoon, beirut, size).apply(app, FrameLayout(app))
            assertEquals("$size", names, rows(view).map { it.name() }.filter { it.isNotEmpty() })
        }

        // Pictures of this moment, so that the countdowns in them make sense.
        picture("widget-times", times(now(), 300, 150), 300, 150)
        picture("widget-times-wide", times(now(), 370, 150, belled), 370, 150)
        picture("widget-times-five", times(now(), 300, 150, five), 300, 150)
        picture("widget-times-medium", times(now(), 300, 200), 300, 200)
        picture("widget-times-tall", times(now(), 250, 270, belled), 250, 270)
        picture("widget-times-full", times(now(), 350, 350, belled), 350, 350)
        picture(
            "notification-current",
            android.widget.RemoteViews(app.packageName, R.layout.notification_current_prayer).apply {
                setTextViewText(R.id.current_headline, "Asr ends in")
                setTextViewText(R.id.current_next, "Next: Maghrib 4:31 PM")
            }.apply(app, FrameLayout(app)),
            328, 64,
        )
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun `the widgets take the colours of the chosen theme`() {
        val state = at(15, 0)
        fun drawn(theme: WidgetTheme) = times(state, 300, 200, beirut.copy(widgetTheme = theme))
        fun View.color(id: Int) = findViewById<TextView>(id).currentTextColor

        for (theme in WidgetTheme.values()) {
            val palette = palette(theme)
            val view = drawn(theme)
            assertEquals("$theme headline", palette.accent.light, view.color(R.id.widget_headline))
            assertEquals("$theme times to come", palette.text.light, rows(view).single { it.name() == "Maghrib" }.color(R.id.row_time))
            assertEquals("$theme date", palette.muted.light, view.color(R.id.widget_date))
            assertEquals("$theme background", palette.backgroundAlpha, view.findViewById<ImageView>(R.id.widget_background).imageAlpha)
            val gold = rows(view).single { it.gold() }
            assertEquals("$theme gold row", palette.onGold.light, gold.nameColor())
            assertEquals("$theme time left, on its pill", palette.highlight.light, gold.color(R.id.row_countdown))
            assertTrue(gold.counts())
            assertEquals("$theme passed", palette.passed.light, rows(view).first().nameColor())
            assertEquals("$theme to come", palette.text.light, rows(view).single { it.name() == "Maghrib" }.nameColor())
            picture("widget-theme-${theme.name.lowercase()}", times(now(), 300, 200, beirut.copy(widgetTheme = theme)), 300, 200)
        }
        assertEquals("the default is white with blue", WidgetTheme.FROST, AlarmSettings().widgetTheme)
        assertTrue("see-through shows the wallpaper", palette(WidgetTheme.GLASS).backgroundAlpha < 200)
        // A passed time is quieter than one to come, but still far enough from the background to read.
        for (theme in WidgetTheme.values().filter { it != WidgetTheme.GLASS && it != WidgetTheme.CUSTOM }) {
            val p = palette(theme)
            fun contrast(a: Int, b: Int): Double {
                fun lum(c: Int): Double = listOf(c shr 16 and 0xFF, c shr 8 and 0xFF, c and 0xFF)
                    .map { it / 255.0 }.map { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
                    .let { (r, g, b) -> 0.2126 * r + 0.7152 * g + 0.0722 * b }
                val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending()
                return (hi + 0.05) / (lo + 0.05)
            }
            assertTrue("$theme passed", contrast(p.passed.light, p.background.light) >= 3.5)
            assertTrue("$theme text", contrast(p.text.light, p.background.light) >= 9.0)
            assertTrue("$theme highlight", contrast(p.onGold.light, p.highlight.light) >= 4.5)
        }

        // Your own colours: the three you pick, and how solid the background is.
        val mine = beirut.copy(
            widgetTheme = WidgetTheme.CUSTOM,
            widgetColors = WidgetColors(background = 0x1F3D2B, backgroundOpacity = 40, text = 0xFBF8F1, highlight = 0x8AB4F8),
        )
        val own = times(state, 300, 200, mine)
        assertEquals(0xFFFBF8F1.toInt(), rows(own).single { it.name() == "Maghrib" }.color(R.id.row_time))
        assertEquals(0xFF8AB4F8.toInt(), own.color(R.id.widget_headline))
        assertEquals(102, own.findViewById<ImageView>(R.id.widget_background).imageAlpha)
        assertEquals("dark text on a pale highlight", 0xFF1A2340.toInt(), rows(own).single { it.gold() }.nameColor())
        val clear = times(state, 300, 200, mine.copy(widgetColors = mine.widgetColors.copy(backgroundOpacity = 0)))
        assertEquals("no background at all", 0, clear.findViewById<ImageView>(R.id.widget_background).imageAlpha)
        picture("widget-theme-transparent", times(now(), 300, 200, beirut.copy(widgetTheme = WidgetTheme.CUSTOM, widgetColors = WidgetColors(backgroundOpacity = 0))), 300, 200)
        val dark = times(state, 300, 200, mine.copy(widgetColors = mine.widgetColors.copy(highlight = 0x4A1F2A)))
        assertEquals("white text on a dark one", 0xFFFFFFFF.toInt(), rows(dark).single { it.gold() }.nameColor())
        picture("widget-theme-custom-green", times(now(), 300, 200, mine), 300, 200)

        // "Follow the phone" is the light theme by day and the night theme once the phone goes dark.
        fun View.toCome() = rows(this).single { it.name() == "Maghrib" }.color(R.id.row_time)
        assertEquals(palette(WidgetTheme.LIGHT).text.light, drawn(WidgetTheme.SYSTEM).toCome())
        RuntimeEnvironment.setQualifiers("+night")
        assertEquals(palette(WidgetTheme.NIGHT).text.light, drawn(WidgetTheme.SYSTEM).toCome())
        assertEquals("the others stay as they are", palette(WidgetTheme.LIGHT).text.light, drawn(WidgetTheme.LIGHT).toCome())

        // The choice is kept.
        store.save(mine.copy(asrEnd = AsrEnd.SUN_YELLOWS, ishaEnd = IshaEnd.MIDNIGHT, imsakMinutes = 15))
        store.load().let {
            assertEquals(WidgetTheme.CUSTOM, it.widgetTheme)
            assertEquals(mine.widgetColors, it.widgetColors)
            assertEquals(15, it.imsakMinutes)
            assertEquals(AsrEnd.SUN_YELLOWS, it.asrEnd)
            assertEquals(IshaEnd.MIDNIGHT, it.ishaEnd)
        }
    }

    @Test
    fun `an end chosen inside Asr's or Isha's time is worded as what it is`() {
        val school = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS_PREFERRED, ishaEnd = IshaEnd.FIRST_THIRD)
        fun current(state: PrayerNow, settings: AlarmSettings, width: Int = 156, height: Int = 50) =
            PrayerWidgets.currentViews(app, state, settings, size(width, height)).apply(app, FrameLayout(app))
        fun said(hour: Int, settings: AlarmSettings) = CurrentPrayerText.of(app, at(hour, 0, settings))
        fun View.headline() = text(R.id.widget_headline)
        fun View.caption() = text(R.id.widget_caption)

        // The lock screen notification and the Current prayer widget: Asr's time doesn't end there, its preferred time does.
        val asr = at(15, 0, school)
        said(15, school).let {
            assertEquals("Asr's preferred time ends in", it.headline)
            assertTrue(it.plain, it.plain.startsWith("Asr's preferred time until "))
            assertEquals(asr.currentEnds, it.countsDownTo)
        }
        // In the widget the name stands alone, and what is counted is said under the countdown in the words of the app's first page.
        for ((width, height) in listOf(156 to 90, 156 to 130, 330 to 130, 330 to 200, 200 to 320)) {
            val drawn = current(asr, school, width, height)
            assertEquals("$width x $height", "Asr", drawn.headline())
            assertEquals("$width x $height", "left of its preferred time", drawn.caption())
            assertEquals("$width x $height", 1, drawn.findViewById<TextView>(R.id.widget_headline).maxLines)
        }
        // One row high there is room for a word or two of it; in one cell the name alone, as before.
        for ((width, height) in listOf(156 to 83, 156 to 50, 110 to 40, 330 to 60)) {
            val low = current(asr, school, width, height)
            assertEquals("$width x $height", "Asr", low.headline())
            assertEquals("$width x $height", "preferred time", low.caption())
        }
        current(asr, school, 60, 60).let {
            assertEquals("Asr", it.headline())
            assertNull("no room for what is counted", it.findViewById<View>(R.id.widget_caption))
        }
        val isha = at(19, 0, school)
        assertEquals("Isha's preferred time ends in", said(19, school).headline)
        assertEquals("Isha", current(isha, school, 156, 90).headline())
        assertEquals("left of its preferred time", current(isha, school, 156, 90).caption())
        assertEquals("preferred time", current(isha, school).caption())

        // The same two moments under the choices that take them as where delaying becomes disliked.
        val disliked = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS, ishaEnd = IshaEnd.MIDNIGHT)
        said(15, disliked).let {
            assertEquals("Asr's disliked time starts in", it.headline)
            assertTrue(it.plain, it.plain.startsWith("Asr's disliked time from "))
            assertEquals("the sun yellows when it does, whatever it is called", asr.currentEnds, it.countsDownTo)
        }
        assertEquals("Isha's disliked time starts in", said(19, disliked).headline)
        assertEquals("until its disliked time", current(at(15, 0, disliked), disliked, 156, 90).caption())
        assertEquals("until disliked", current(at(15, 0, disliked), disliked).caption())
        // The first third as the end of the time Isha is recommended in.
        val recommended = beirut.copy(ishaEnd = IshaEnd.FIRST_THIRD_RECOMMENDED)
        said(19, recommended).let {
            assertEquals("Isha's recommended time ends in", it.headline)
            assertTrue(it.plain, it.plain.startsWith("Isha's recommended time until "))
            assertEquals(isha.currentEnds, it.countsDownTo)
        }
        assertEquals("left of its recommended time", current(at(19, 0, recommended), recommended, 156, 90).caption())
        assertEquals("recommended time", current(at(19, 0, recommended), recommended).caption())
        // Midnight as the end of the preferred time, and as the end of Isha's time itself: that one is worded as any end is.
        assertEquals("Isha's preferred time ends in", said(19, beirut.copy(ishaEnd = IshaEnd.MIDNIGHT_PREFERRED)).headline)
        said(19, beirut.copy(ishaEnd = IshaEnd.MIDNIGHT_END)).let {
            assertEquals("Isha ends in", it.headline)
            assertEquals(said(19, disliked).countsDownTo, it.countsDownTo)
        }
        // Left to end at Maghrib and at Fajr they end as any prayer does, and so does every other prayer either way.
        assertEquals("Asr ends in", said(15, beirut).headline)
        assertEquals("Isha ends in", said(19, beirut).headline)
        assertEquals("left", current(at(15, 0), beirut, 156, 90).caption())
        assertEquals("time left", current(at(15, 0), beirut).caption())
        assertEquals("Dhuhr ends in", said(12, school).headline)
        assertEquals("Maghrib ends in", said(17, disliked).headline)
        // Past the chosen end nothing ends: the wait is for the next prayer.
        assertEquals("Maghrib starts in", CurrentPrayerText.of(app, at(16, 20, school)).headline)
        current(at(16, 20, school), school, 156, 90).let {
            assertEquals("Maghrib", it.headline())
            assertEquals("until it starts", it.caption())
        }
        assertEquals("until it starts", current(at(16, 20, school), school).caption())

        // The reminder before the end says the same.
        fun reminder(prayer: PrayerTime, settings: AlarmSettings): String {
            val belled = settings.copy(alerts = mapOf(prayer to PrayerAlert(atStart = false, ending = true)))
            store.save(belled)
            val state = PrayerClock.at(ZonedDateTime.now(), belled.calcParams()!!)!!
            val due = PrayerNotices.all(state, belled)
                .first { it.kind == NoticeKind.ENDING && it.at.isAfter(ZonedDateTime.now()) }
            store.awaited = Awaited(prayer, due.at.toInstant().toEpochMilli(), NoticeKind.ENDING, due.moment.millis(), due.target.toInstant().toEpochMilli())
            app.getSystemService(NotificationManager::class.java).cancelAll()
            PrayerTicker.refresh(app, due.at.toInstant().toEpochMilli() + 1_000)
            return notifications.single().extras.getString(Notification.EXTRA_TITLE)!!
        }
        for ((prayer, settings, title) in listOf(
            Triple(PrayerTime.ASR, school, "Asr's preferred time ends at "),
            Triple(PrayerTime.ASR, disliked, "Asr's disliked time starts at "),
            Triple(PrayerTime.ASR, beirut, "Asr ends at "),
            Triple(PrayerTime.ISHA, recommended, "Isha's recommended time ends at "),
            Triple(PrayerTime.ISHA, disliked, "Isha's disliked time starts at "),
            Triple(PrayerTime.ISHA, beirut.copy(ishaEnd = IshaEnd.MIDNIGHT_END), "Isha ends at "),
        )) {
            reminder(prayer, settings).let { assertTrue("$title: $it", it.startsWith(title)) }
        }

        // The list on the main screen: the two rows say which end theirs is, and their bells' sheets too.
        fun starting(with: String) = SemanticsMatcher("starts with \"$with\"") { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.startsWith(with) } == true
        }
        fun ending(with: String) = SemanticsMatcher("ends with \"$with\"") { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.endsWith(with) } == true
        }
        fun menuOf(prayer: String, has: String) {
            compose.onNodeWithContentDescription("Notify at $prayer").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText(has).assertIsDisplayed()
            if (has != "15 minutes before it ends") compose.onNodeWithText("15 minutes before it ends").assertDoesNotExist()
        }
        fun close() {
            Espresso.pressBack()
            compose.waitForIdle()
        }
        store.save(school)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onAllNodes(starting("preferred until ")).assertCountEquals(2)
            compose.onAllNodes(starting("until ")).assertCountEquals(5)
            // Over the list, the time left is of the preferred time while one of the two is current.
            val now = PrayerClock.at(ZonedDateTime.now(), school.calcParams()!!)!!
            compose.onAllNodes(ending("left of its preferred time"))
                .assertCountEquals(if (now.endKind(now.current) == EndKind.PREFERRED) 1 else 0)
            menuOf("Asr", "15 minutes before its preferred time ends")
            captureScreenRoboImage("build/screens/en-preferred-menu.png")
            close()
            menuOf("Dhuhr", "15 minutes before it ends")
            close()
            captureScreenRoboImage("build/screens/en-preferred-list.png")
        }
        val mixed = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS, ishaEnd = IshaEnd.FIRST_THIRD_RECOMMENDED)
        store.save(mixed)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onAllNodes(starting("disliked from ")).assertCountEquals(1)
            compose.onAllNodes(starting("recommended until ")).assertCountEquals(1)
            compose.onAllNodes(starting("until ")).assertCountEquals(5)
            val now = PrayerClock.at(ZonedDateTime.now(), mixed.calcParams()!!)!!
            compose.onAllNodes(ending("until its disliked time"))
                .assertCountEquals(if (now.endKind(now.current) == EndKind.DISLIKED) 1 else 0)
            compose.onAllNodes(ending("left of its recommended time"))
                .assertCountEquals(if (now.endKind(now.current) == EndKind.RECOMMENDED) 1 else 0)
            menuOf("Asr", "15 minutes before its disliked time starts")
            close()
            menuOf("Isha", "15 minutes before its recommended time ends")
            captureScreenRoboImage("build/screens/en-kinds-menu.png")
            close()
            captureScreenRoboImage("build/screens/en-kinds-list.png")
        }
        // Midnight as the end of Isha's time is listed as any end is.
        store.save(beirut.copy(ishaEnd = IshaEnd.MIDNIGHT_END))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onAllNodes(starting("until ")).assertCountEquals(7)
        }

        // Pictures of the afternoon and the evening, in every size the sentence is in.
        val then = ZonedDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(15, 0), ZoneId.of("Asia/Beirut"))
        for ((name, width, height) in listOf(
            Triple("narrow", 110, 50), Triple("strip", 156, 50), Triple("low", 156, 72), Triple("small", 156, 90),
            Triple("narrow-two", 112, 90), Triple("long", 250, 90), Triple("dates", 156, 130), Triple("square", 156, 180),
            Triple("wide", 330, 200), Triple("tall", 200, 320),
        )) {
            picture("widget-current-preferred-$name", current(asr, school, width, height), width, height, asOf = then)
        }
        picture("widget-current-preferred-isha", current(isha, school, 156, 90), 156, 90, asOf = then.withHour(19))
        picture("widget-current-ends-asr", current(at(15, 0), beirut, 156, 90), 156, 90, asOf = then)
        for ((name, height) in listOf("small" to 90, "low" to 72)) {
            picture("widget-current-disliked-$name", current(at(15, 0, disliked), disliked, 156, height), 156, height, asOf = then)
            picture("widget-current-disliked-isha-$name", current(at(19, 0, disliked), disliked, 156, height), 156, height, asOf = then.withHour(19))
            picture("widget-current-recommended-$name", current(at(19, 0, recommended), recommended, 156, height), 156, height, asOf = then.withHour(19))
        }
        beirut.copy(ishaEnd = IshaEnd.MIDNIGHT_END).let {
            picture("widget-current-ends-isha-midnight", current(at(19, 0, it), it, 156, 90), 156, 90, asOf = then.withHour(19))
        }
        fun notice(name: String, text: CurrentPrayerText) = picture(
            name,
            android.widget.RemoteViews(app.packageName, R.layout.notification_current_prayer).apply {
                setTextViewText(R.id.current_headline, text.headline)
                setTextViewText(R.id.current_next, text.next)
            }.apply(app, FrameLayout(app)),
            328, 64,
        )
        notice("notification-current-preferred", said(15, school))
        notice("notification-current-disliked", said(15, disliked))
        notice("notification-current-recommended", said(19, recommended))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun `the current prayer widget grows into the band, the dates and then the table`() {
        val state = at(15, 0)
        fun draw(width: Int, height: Int, of: PrayerNow = state) =
            PrayerWidgets.currentViews(app, of, beirut, size(width, height)).apply(app, FrameLayout(app))
        // A view that a size's layout doesn't have isn't shown either.
        fun View.shows(id: Int) = findViewById<View>(id)?.visibility == View.VISIBLE
        fun View.sp(id: Int) = findViewById<TextView>(id).let { it.textSize / it.resources.displayMetrics.scaledDensity }
        val density = app.resources.displayMetrics.density
        fun laid(view: View, width: Int, height: Int) = view.apply {
            measure(
                View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, measuredWidth, measuredHeight)
        }
        // Where a view is across the widget; it isn't in a window, so its place is added up from its parents'.
        fun View.leftIn(root: View): Int = generateSequence(this) { (it.parent as? View)?.takeIf { _ -> it !== root } }.filter { it !== root }.sumOf { it.left }
        fun View.rightIn(root: View): Int = leftIn(root) + width
        fun View.tint(id: Int) = shadowOf(findViewById<ImageView>(id).colorFilter as android.graphics.PorterDuffColorFilter).color
        val frost = palette(WidgetTheme.FROST)

        // One cell: the prayer's name over the countdown, and from 56dp tall a line under them.
        val cell = draw(60, 60)
        assertEquals("Asr", cell.text(R.id.widget_headline))
        assertTrue(cell.shows(R.id.widget_countdown) && cell.shows(R.id.widget_band_box))
        assertFalse(cell.shows(R.id.widget_icon) || cell.shows(R.id.widget_next) || cell.shows(R.id.widget_foot) || cell.shows(R.id.widget_table))
        assertFalse("too low for the line", draw(60, 50).shows(R.id.widget_band_box))
        assertTrue("room for the icon from 72dp wide", draw(73, 73).shows(R.id.widget_icon))
        assertEquals("with no prayer current it is the next one", "Dhuhr", draw(60, 60, at(9, 0)).text(R.id.widget_headline))

        // One row high and two cells wide: the name and what is counted at one end, the countdown at the other, over the band.
        val strip = draw(150, 50)
        assertEquals("Asr", strip.text(R.id.widget_headline))
        assertEquals("time left", strip.text(R.id.widget_caption))
        assertTrue(strip.shows(R.id.widget_icon) && strip.shows(R.id.widget_countdown) && strip.shows(R.id.widget_band_box))
        assertFalse(strip.shows(R.id.widget_next) || strip.shows(R.id.widget_foot) || strip.shows(R.id.widget_table))
        val name = strip.findViewById<View>(R.id.widget_headline)
        val count = strip.findViewById<View>(R.id.widget_countdown)
        laid(strip, 150, 50)
        assertTrue(
            "side by side: the name ${name.leftIn(strip)} to ${name.rightIn(strip)}, the countdown ${count.leftIn(strip)} to ${count.rightIn(strip)} of ${strip.width}",
            name.rightIn(strip) <= count.leftIn(strip) && count.width > 0,
        )

        // From 84dp tall they are one under the other, with the band under them.
        val small = draw(156, 84)
        assertEquals("left", small.text(R.id.widget_caption))
        assertTrue(small.shows(R.id.widget_band_box) && !small.shows(R.id.widget_next) && !small.shows(R.id.widget_foot))
        assertEquals(26f, small.sp(R.id.widget_countdown), 0.01f)
        // The highlight colour is on the icon of a prayer whose time is on; the name is in the colour of the text.
        assertEquals(frost.accent.light, small.tint(R.id.widget_icon))
        assertEquals(frost.text.light, small.findViewById<TextView>(R.id.widget_headline).currentTextColor)
        assertEquals("while the wait is for the next prayer there is none", frost.muted.light, draw(156, 84, at(9, 0)).tint(R.id.widget_icon))

        // From 100dp the next prayer under the band, from 125dp the two dates, one under the other.
        val low = draw(156, 100)
        assertTrue(low.shows(R.id.widget_next) && !low.shows(R.id.widget_foot) && !low.shows(R.id.widget_then))
        assertTrue(low.text(R.id.widget_next).startsWith("Next: Maghrib "))
        val square = draw(156, 180)
        assertTrue(square.shows(R.id.widget_next) && square.shows(R.id.widget_date_alone) && square.shows(R.id.widget_foot))
        assertFalse("the date has a line of its own", square.shows(R.id.widget_date))
        assertEquals("Wed 25 Nov", square.text(R.id.widget_date_alone))
        assertEquals("15 Jumada al-Akhirah", square.text(R.id.widget_hijri))
        assertTrue(!square.shows(R.id.widget_table) && rows(square).isEmpty())

        // Four cells wide: the next prayer at the other end from the name, and the two dates on one line under the band.
        val four = draw(330, 130)
        assertTrue(four.shows(R.id.widget_then) && !four.shows(R.id.widget_next))
        assertEquals("Next: Maghrib", four.text(R.id.widget_then_name))
        assertEquals(state.next.at.clockTime(app), four.text(R.id.widget_then_time))
        assertTrue(four.shows(R.id.widget_foot) && four.shows(R.id.widget_date) && !four.shows(R.id.widget_date_alone))
        assertEquals("15 Jumada al-Akhirah 1448", four.text(R.id.widget_hijri))
        assertEquals("the countdown has the room", 32f, four.sp(R.id.widget_countdown), 0.01f)
        laid(four, 330, 130)
        assertTrue("the name starts at one side", four.findViewById<View>(R.id.widget_icon).leftIn(four) < 330 * 0.1 * density)
        assertTrue("the next prayer ends at the other", four.findViewById<View>(R.id.widget_then_time).rightIn(four) > 330 * 0.9 * density)
        // The band is as high as its pictures: the icons over a band of 10dp.
        assertEquals(((12 + 2 + 10) * density).toInt().toFloat(), four.findViewById<View>(R.id.widget_band).height.toFloat(), 3f)
        assertTrue("no dates yet at 84dp", draw(330, 84).let { it.shows(R.id.widget_then) && !it.shows(R.id.widget_foot) })
        assertTrue("from 100dp", draw(330, 100).shows(R.id.widget_foot))

        // Then the table, under the same head and band.
        val wide = draw(330, 200)
        assertTrue(wide.shows(R.id.widget_table) && wide.shows(R.id.table_end) && wide.shows(R.id.widget_then))
        assertTrue(wide.shows(R.id.widget_band_box) && wide.shows(R.id.widget_foot))
        assertEquals(5, rows(wide, R.id.table_start).size)
        assertEquals(5, rows(wide, R.id.table_end).size)
        assertTrue("the big countdown is enough", rows(wide).none { it.counts() })
        assertTrue("the next prayer's clock time stays while waiting for it", draw(330, 200, at(9, 0)).shows(R.id.widget_then))

        val tall = draw(200, 320)
        assertTrue(tall.shows(R.id.widget_table) && !tall.shows(R.id.table_end) && tall.shows(R.id.widget_band_box))
        assertFalse("the table has the next prayer", tall.shows(R.id.widget_next) || tall.shows(R.id.widget_then))
        assertEquals(names, rows(tall, R.id.table_start).map { it.name() })
        assertEquals(1, rows(tall).count { it.gold() })

        // A home screen that lists the sizes a widget really has gets a drawing for each, before the sizes kept for while it is resized.
        val listed = Bundle().apply {
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(size(343, 131), size(520, 96)))
        }
        val drawn = PrayerWidgets.drawnSizes(listed, PrayerWidgets.SIZES)
        assertEquals(listOf(size(343, 131), size(520, 96)), drawn.take(2))
        assertTrue(drawn.containsAll(PrayerWidgets.SIZES) && drawn.size <= 16)
        val many = Bundle().apply {
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, ArrayList((1..9).map { size(300 + it, 130) }))
        }
        assertEquals("never more than a home screen takes", 16, PrayerWidgets.drawnSizes(many, PrayerWidgets.SIZES).size)

        fun shot(name: String, width: Int, height: Int) = picture(
            name, PrayerWidgets.currentViews(app, now(), beirut, size(width, height)).apply(app, FrameLayout(app)), width, height,
        )
        shot("widget-current-cell", 72, 72)
        shot("widget-current", 156, 84)
        shot("widget-current-square", 156, 180)
        shot("widget-current-wide", 330, 200)
        shot("widget-current-tall", 200, 320)
    }

    @Test
    fun `the widgets have tonight's moon before the Hijri date`() {
        // The lit part alone is drawn: how much of the disc, and on which side.
        fun lit(elongation: Double, southern: Boolean = false): Pair<Double, Double> {
            val moon = MoonMark.lit(elongation, southern, px = 40)
            var left = 0
            var right = 0
            for (x in 0 until 40) for (y in 0 until 40) {
                if (android.graphics.Color.alpha(moon.getPixel(x, y)) > 127) if (x < 20) left++ else right++
            }
            val half = Math.PI * 20 * 20 / 2
            return left / half to right / half
        }
        fun near(expected: Double, actual: Double) = abs(expected - actual) < 0.08
        lit(0.0).let { (left, right) -> assertTrue("new: nothing lit", near(0.0, left) && near(0.0, right)) }
        lit(90.0).let { (left, right) -> assertTrue("first quarter: the right half", near(0.0, left) && near(1.0, right)) }
        lit(180.0).let { (left, right) -> assertTrue("full: all of it", near(1.0, left) && near(1.0, right)) }
        lit(270.0).let { (left, right) -> assertTrue("last quarter: the left half", near(1.0, left) && near(0.0, right)) }
        lit(45.0).let { (left, right) -> assertTrue("a waxing crescent is a sliver at the right: $left $right", near(0.0, left) && right in 0.15..0.45) }
        lit(135.0).let { (left, right) -> assertTrue("waxing gibbous: the right half and more: $left $right", left in 0.55..0.85 && near(1.0, right)) }
        lit(90.0, southern = true).let { (left, right) -> assertTrue("south of the equator it is the other way round", near(1.0, left) && near(0.0, right)) }

        // It is before the Hijri date in both widgets, in the colour of that date, over its whole disc drawn faintly.
        val state = at(15, 0)
        val palette = WidgetPalette.of(beirut)
        fun View.moonBefore(date: Int) {
            val moon = findViewById<View>(R.id.widget_moon)
            assertEquals(View.VISIBLE, moon.visibility)
            val line = moon.parent as ViewGroup
            assertEquals("right before the date", line.indexOfChild(moon) + 1, line.indexOfChild(findViewById(date)))
            assertTrue(findViewById<ImageView>(R.id.widget_moon_lit).drawable is android.graphics.drawable.BitmapDrawable)
            assertTrue(findViewById<ImageView>(R.id.widget_moon_disc).imageAlpha < 100)
        }
        times(state, 300, 200).let {
            it.moonBefore(R.id.widget_headline)
            assertEquals("15 Jumada al-Akhirah 1448", it.text(R.id.widget_headline))
            assertEquals(palette.accent.light, (it.findViewById<ImageView>(R.id.widget_moon_lit).colorFilter as android.graphics.PorterDuffColorFilter).let { f -> shadowOf(f).color })
        }
        PrayerWidgets.currentViews(app, state, beirut, size(300, 400)).apply(app, FrameLayout(app)).let {
            it.moonBefore(R.id.widget_hijri)
            assertEquals("Wed 25 Nov", it.text(R.id.widget_date))
            assertEquals("15 Jumada al-Akhirah 1448", it.text(R.id.widget_hijri))
            assertEquals(View.VISIBLE, it.findViewById<View>(R.id.widget_hijri_line).visibility)
        }
        // Too small for the dates: no moon either. And none with no location to go by.
        assertEquals(View.GONE, PrayerWidgets.currentViews(app, state, beirut, size(156, 84)).apply(app, FrameLayout(app)).findViewById<View>(R.id.widget_foot).visibility)
        assertEquals(View.GONE, times(null, 300, 200).findViewById<View>(R.id.widget_moon).visibility)
        // The 15th of the month is a full moon, or all but.
        assertTrue(Moon.phaseAt(state.nextEvent.at.toInstant()).illumination > 0.95)
        // A week later it is waning, lit on the left.
        val week = PrayerClock.at(ZonedDateTime.of(LocalDate.of(2026, 12, 2), LocalTime.of(15, 0), ZoneId.of("Asia/Beirut")), beirut.calcParams()!!)!!
        assertFalse(Moon.phaseAt(week.nextEvent.at.toInstant()).waxing)
        picture("widget-times-moon-waning", times(week, 300, 200), 300, 200, asOf = week.nextEvent.at.withHour(15).withMinute(0))
        val crescent = PrayerClock.at(ZonedDateTime.of(LocalDate.of(2026, 12, 13), LocalTime.of(15, 0), ZoneId.of("Asia/Beirut")), beirut.calcParams()!!)!!
        picture("widget-times-moon-crescent", times(crescent, 300, 200), 300, 200, asOf = crescent.nextEvent.at.withHour(15).withMinute(0))
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun `the widgets speak Arabic and say so when there is no location`() {
        val arabic = listOf("الإمساك", "الفجر", "الشروق", "الضحى", "الظهر", "العصر", "المغرب", "العشاء", "منتصف الليل", "قيام الليل")
        val view = times(at(15, 0), 300, 150)
        assertEquals(arabic.take(5), rows(view, R.id.table_start).map { it.name() })
        assertEquals(arabic.drop(5), rows(view, R.id.table_end).map { it.name() })
        assertTrue(rows(view).single { it.gold() }.counts())
        picture("ar-widget-times", times(now(), 300, 150), 300, 150)

        val full = times(at(15, 0), 330, 350)
        assertEquals(arabic, rows(full).map { it.name() })
        assertTrue(full.text(R.id.widget_headline), full.text(R.id.widget_headline).contains("جمادى الآخرة"))
        assertTrue(full.findViewById<TextView>(R.id.widget_footer).text.startsWith("المنبّه: "))
        picture("ar-widget-times-full", times(now(), 330, 350), 330, 350)

        val empty = PrayerWidgets.currentViews(app, null, beirut, size(330, 350)).apply(app, FrameLayout(app))
        assertEquals(listOf("افتح مواقيت الصلاة لتحديد موقعك"), texts(empty).filter { it.isNotEmpty() })
        assertEquals(View.GONE, empty.findViewById<View>(R.id.widget_countdown).visibility)
        assertEquals(View.GONE, empty.findViewById<View>(R.id.widget_table).visibility)
        val friday = PrayerClock.at(
            ZonedDateTime.of(LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), ZoneId.of("Asia/Beirut")), beirut.calcParams()!!,
        )!!
        // On a Friday morning the wait is for the Friday prayer, on the band over its row.
        waitIn(times(friday, 300, 150))!!.let {
            assertEquals("الجمعة", it.over)
            assertEquals("الجمعة بعد", it.band.text(R.id.wait_name))
        }
        picture("ar-widget-times-waiting", times(friday, 300, 150), 300, 150, asOf = friday.next.at.withHour(9).withMinute(0))
        val emptyTimes = times(null, 330, 350)
        assertEquals(listOf("افتح مواقيت الصلاة لتحديد موقعك"), texts(emptyTimes).filter { it.isNotEmpty() })
        // An end chosen inside a prayer's time is worded as what it is here too.
        val school = beirut.copy(asrEnd = AsrEnd.SHADOW_TWICE)
        assertEquals("ينتهي وقت العصر بعد", CurrentPrayerText.of(app, at(15, 0)).headline)
        CurrentPrayerText.of(app, at(14, 30, school)).let {
            assertEquals("ينتهي وقت اختيار العصر بعد", it.headline)
            assertTrue(it.plain, it.plain.startsWith("العصر: وقت الاختيار حتى "))
        }
        val hanafi = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS, ishaEnd = IshaEnd.FIRST_THIRD_RECOMMENDED)
        assertEquals("يدخل وقت كراهة العصر بعد", CurrentPrayerText.of(app, at(15, 0, hanafi)).headline)
        assertEquals("ينتهي وقت استحباب العشاء بعد", CurrentPrayerText.of(app, at(19, 0, hanafi)).headline)
        PrayerWidgets.currentViews(app, at(15, 0, hanafi), hanafi, size(156, 72)).apply(app, FrameLayout(app)).let {
            assertEquals("العصر", it.text(R.id.widget_headline))
            assertEquals("قبل الكراهة", it.text(R.id.widget_caption))
        }
        assertEquals(
            "حتى وقت الكراهة",
            PrayerWidgets.currentViews(app, at(15, 0, hanafi), hanafi, size(156, 110)).apply(app, FrameLayout(app)).text(R.id.widget_caption),
        )
        // Arabic's lines are taller, so a widget has to be taller before it is given one more of them.
        fun arabic(width: Int, height: Int) = PrayerWidgets.currentViews(app, at(15, 0), beirut, size(width, height)).apply(app, FrameLayout(app))
        fun View.shows(id: Int) = findViewById<View>(id)?.visibility == View.VISIBLE
        assertFalse("one row still at 90dp", arabic(156, 90).shows(R.id.widget_next) || arabic(156, 90).findViewById<View>(R.id.widget_table) != null)
        assertTrue(arabic(156, 125).let { it.shows(R.id.widget_next) && !it.shows(R.id.widget_foot) })
        assertTrue(arabic(156, 152).shows(R.id.widget_foot))
        assertTrue(arabic(330, 200).let { it.shows(R.id.widget_foot) && !it.shows(R.id.widget_table) })
        assertTrue(arabic(330, 230).shows(R.id.widget_table))
        picture(
            "ar-widget-current-disliked",
            PrayerWidgets.currentViews(app, at(15, 0, hanafi), hanafi, size(156, 90)).apply(app, FrameLayout(app)), 156, 90,
            asOf = ZonedDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(15, 0), ZoneId.of("Asia/Beirut")),
        )
        picture(
            "ar-widget-current-preferred",
            PrayerWidgets.currentViews(app, at(14, 30, school), school, size(156, 90)).apply(app, FrameLayout(app)), 156, 90,
            asOf = ZonedDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(14, 30), ZoneId.of("Asia/Beirut")),
        )
        // The day's band is under the countdown, running from the right.
        for ((name, width, height) in listOf(Triple("ar-widget-band", 156, 130), Triple("ar-widget-band-dates", 156, 160), Triple("ar-widget-band-wide", 330, 130),
            Triple("ar-widget-band-icons", 330, 160), Triple("ar-widget-band-table", 330, 240), Triple("ar-widget-band-strip", 156, 50),
        )) {
            picture(
                name,
                PrayerWidgets.currentViews(app, at(14, 30, school), school, size(width, height)).apply(app, FrameLayout(app)), width, height,
                asOf = ZonedDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(14, 30), ZoneId.of("Asia/Beirut")),
            )
        }
        assertTrue(rows(emptyTimes).isEmpty())
    }

    @Test
    fun `the Current prayer widget has the day as a strip from midnight to midnight, with the prayer that is on in the highlight colour`() {
        fun current(state: PrayerNow, settings: AlarmSettings, width: Int, height: Int) =
            PrayerWidgets.currentViews(app, state, settings, size(width, height)).apply(app, FrameLayout(app))
        fun View.box() = findViewById<View>(R.id.widget_band_box)
        fun View.plain() = (findViewById<ImageView>(R.id.widget_band).drawable as BitmapDrawable).bitmap
        fun View.lit() = (findViewById<ImageView>(R.id.widget_band_on).drawable as BitmapDrawable).bitmap
        fun View.tint(id: Int) = shadowOf(findViewById<ImageView>(id).colorFilter as android.graphics.PorterDuffColorFilter).color
        val asr = at(15, 0)

        // At every size from two cells wide, the table's sizes too; in one cell a line stands for it.
        for ((width, height) in listOf(156 to 50, 156 to 90, 156 to 130, 156 to 180, 330 to 130, 330 to 200, 200 to 320, 60 to 60)) {
            assertEquals("$width x $height", View.VISIBLE, current(asr, beirut, width, height).box().visibility)
        }
        assertEquals("one cell too low for its line", View.GONE, current(asr, beirut, 60, 50).box().visibility)
        assertTrue(PrayerWidgets.showsBand(size(110, 40), 10) && PrayerWidgets.showsBand(size(60, 60), 10) && !PrayerWidgets.showsBand(size(60, 50), 10))

        // Two pictures, one over the other: the day in the colour of the text, and the prayer that is on in the highlight colour.
        val noon = at(12, 50)
        val now = noon.asOf!!
        // The whole day, every hour as wide as the next: what is left of last night's Isha, then the five prayers where they are on the clock.
        val day = DayStrip.at(now, beirut.calcParams()!!, beirut.stripTimes)!!
        val (night, fajr, dhuhr) = day.pieces
        val isha = day.pieces.last()
        val nowAt = day.minutes(now)
        assertEquals(12 * 60 + 50f, nowAt, 0.01f)
        fun Bitmap.at(minutes: Float) =
            AndroidColor.alpha(getPixel((width * minutes / DayStrip.DAY).toInt().coerceIn(0, width - 1), height / 2))
        val drawn = current(noon, beirut, 156, 110)
        val frost = palette(WidgetTheme.FROST)
        assertEquals(frost.text.light, drawn.tint(R.id.widget_band))
        assertEquals(frost.accent.light, drawn.tint(R.id.widget_band_on))
        val plain = drawn.plain()
        val lit = drawn.lit()
        assertEquals(plain.width to plain.height, lit.width to lit.height)
        assertEquals("what has gone by of Dhuhr is solid, in the highlight colour", 255, lit.at((dhuhr.from + nowAt) / 2))
        assertTrue("what is ahead of it is paler", lit.at((nowAt + dhuhr.to) / 2) in 60..140)
        assertEquals("and it isn't in the other picture", 0, plain.at((dhuhr.from + nowAt) / 2))
        assertTrue("Fajr has passed and is quiet", plain.at((fajr.from + fajr.to) / 2) in 80..119)
        assertTrue("so has the night before it, which starts the picture", plain.at(night.to / 2) in 80..119 && plain.at(1f) in 80..119)
        assertTrue("Isha is to come and quieter still, to the end of the picture", plain.at((isha.from + isha.to) / 2) in 30..79 && plain.at(DayStrip.DAY) in 30..79)
        assertEquals("only the prayer that is on is lit", 0, lit.at((fajr.from + fajr.to) / 2) + lit.at((isha.from + isha.to) / 2))
        // Nine in the morning is no prayer's: only the faint line of the whole day is there. A prayer taken off the strip leaves the same.
        assertTrue("the morning is the day's faint line", plain.at(9 * 60f) in 1..40)
        val without = beirut.copy(stripTimes = beirut.stripTimes - PrayerTime.FAJR)
        assertTrue("Fajr's place is left empty", current(noon, without, 156, 110).plain().at((fajr.from + fajr.to) / 2) in 1..40)
        assertEquals("and Dhuhr hasn't moved", 255, current(noon, without, 156, 110).lit().at((dhuhr.from + nowAt) / 2))
        val nowX = (plain.width * nowAt / DayStrip.DAY).toInt()
        assertEquals("the mark is the height of the picture", 255, AndroidColor.alpha(plain.getPixel(nowX, 0)))
        assertEquals("with nothing beside it over the band", 0, AndroidColor.alpha(plain.getPixel(nowX + 4, 0)) + AndroidColor.alpha(lit.getPixel(nowX + 4, 0)))
        // The picture says how fine it was drawn, so the view is as high as was meant: 10dp.
        assertEquals(app.resources.displayMetrics.densityDpi, plain.density)
        assertEquals((10 * app.resources.displayMetrics.density).toInt(), plain.height)

        // While the wait is for the next prayer nothing is lit.
        val morning = current(at(9, 0), beirut, 156, 110).lit()
        assertTrue((0 until morning.width).all { AndroidColor.alpha(morning.getPixel(it, morning.height / 2)) == 0 })

        // Where Isha is counted down to a point inside its time, the band is hatched after that point.
        val school = beirut.copy(asrEnd = AsrEnd.SUN_YELLOWS_PREFERRED, ishaEnd = IshaEnd.FIRST_THIRD)
        val preferred = at(15, 0, school)
        val chosenIsha = DayStrip.at(preferred.asOf!!, school.calcParams()!!, school.stripTimes)!!.pieces.last { it.prayer == PrayerTime.ISHA }
        val hatched = current(preferred, school, 156, 110).plain()
        assertTrue("solid up to the point", hatched.at((chosenIsha.from + chosenIsha.chosen!!) / 2) in 30..79)
        val from = (hatched.width * chosenIsha.chosen!! / DayStrip.DAY).toInt() + 2
        val to = (hatched.width * chosenIsha.to / DayStrip.DAY).toInt() - 3
        val after = (from..to).map { AndroidColor.alpha(hatched.getPixel(it, hatched.height / 2)) }
        assertTrue("lines and gaps after it: $after", after.size > 10 && after.distinct().size > 1 && after.all { it in 1..254 })
        // Past the point Asr is counted down to, the wait is for Maghrib and Asr is no longer lit.
        val past = current(at(16, 20, school), school, 156, 110).lit()
        assertTrue((0 until past.width).all { AndroidColor.alpha(past.getPixel(it, past.height / 2)) == 0 })

        // Wide and with no table to name them, the prayers' icons are over the band: the picture is taller by them.
        val icons = current(asr, beirut, 330, 130)
        val density = app.resources.displayMetrics.density
        assertEquals(((10 * density).toInt() + (12 * density).toInt() + (2 * density).toInt()), icons.plain().height)
        fun Bitmap.inked(rows: IntRange) = (0 until width).count { x -> rows.any { y -> AndroidColor.alpha(getPixel(x, y)) > 0 } }
        val over = 0 until (12 * density).toInt()
        assertTrue("four icons in the colour of the text", icons.plain().inked(over) > 30 * density)
        assertTrue("and Asr's lit", icons.lit().inked(over) in (4 * density).toInt()..(13 * density).toInt())
        assertEquals("none over a table", (10 * density).toInt(), current(asr, beirut, 330, 200).plain().height)
        // With every time on the strip some icons would stand over others. Wide and tall enough, those go in a second
        // row, which makes the picture higher by it; lower than that there is one row and they are left out.
        val every = beirut.copy(stripTimes = PrayerTime.values().toSet())
        val oneRow = icons.plain().height
        assertEquals(oneRow + (12 * density).toInt() + ((10 * density).toInt() / 8f).toInt(), current(asr, every, 330, 160).plain().height)
        assertEquals(oneRow, current(asr, every, 330, 130).plain().height)
        assertEquals("the five prayers' icons need no second row", oneRow, current(asr, beirut, 330, 160).plain().height)
        assertEquals("the strip's band is lower", (8 * density).toInt(), current(asr, beirut, 156, 50).plain().height)

        // One cell: how much has gone by of what the countdown counts, lit while a prayer's time is on.
        val line = current(noon, beirut, 60, 60)
        val share = (nowAt - dhuhr.from) / (dhuhr.to - dhuhr.from)
        val gone = (line.lit().width * share).toInt()
        assertEquals(255, AndroidColor.alpha(line.lit().getPixel(gone / 2, line.lit().height / 2)))
        assertEquals(0, AndroidColor.alpha(line.lit().getPixel((gone + line.lit().width) / 2, line.lit().height / 2)))
        assertTrue(AndroidColor.alpha(line.plain().getPixel((gone + line.plain().width) / 2, line.plain().height / 2)) in 30..79)
        val waited = current(at(9, 0), beirut, 60, 60)
        assertTrue("the wait is in the colour of the text", AndroidColor.alpha(waited.plain().getPixel(3, waited.plain().height / 2)) > 100)
        assertEquals(0, AndroidColor.alpha(waited.lit().getPixel(3, waited.lit().height / 2)))

        val emerald = beirut.copy(widgetTheme = WidgetTheme.EMERALD)
        for ((name, width, height) in listOf(
            Triple("strip", 156, 50), Triple("low", 156, 100), Triple("dates", 156, 130), Triple("square", 156, 180), Triple("wide", 330, 130),
            Triple("wide-low", 330, 100), Triple("table", 330, 200), Triple("tall", 200, 320), Triple("cell", 72, 72),
        )) {
            picture("widget-band-$name", current(preferred, school, width, height), width, height, asOf = preferred.asOf)
        }
        picture("widget-band-emerald", current(at(15, 0, emerald), emerald, 330, 130), 330, 130, asOf = preferred.asOf)
        picture("widget-band-isha", current(at(19, 0, school), school, 156, 130), 156, 130, asOf = at(19, 0).asOf)
        picture("widget-band-morning", current(at(9, 0), beirut, 156, 130), 156, 130, asOf = at(9, 0).asOf)
        picture("widget-band-morning-wide", current(at(9, 0), beirut, 330, 130), 330, 130, asOf = at(9, 0).asOf)
        picture("widget-band-waiting-maghrib", current(at(16, 20, school), school, 330, 130), 330, 130, asOf = at(16, 20).asOf)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun `there is one widget, all times from four cells by two and the current prayer when smaller`() {
        val state = at(15, 0)
        fun draw(width: Int, height: Int, of: PrayerNow = state) =
            PrayerWidgets.views(app, of, beirut, size(width, height)).apply(app, FrameLayout(app))
        fun View.shows(id: Int) = findViewById<View>(id)?.visibility == View.VISIBLE
        val density = app.resources.displayMetrics.density
        fun View.topIn(root: View): Int = generateSequence(this) { (it.parent as? View)?.takeIf { _ -> it !== root } }.filter { it !== root }.sumOf { it.top }
        fun View.bottomIn(root: View): Int = topIn(root) + height

        // From 220dp wide and 110dp tall it is "All times" with all it had: the dates over the table, and the time left
        // in the gold row. Where the rows have room to spare it has the day as a band under the dates, as the smaller sizes do,
        // and the band has what they can spare: room over and under it, then the prayers' icons over it, then the clock
        // times under it, then all of it bigger.
        val forms = mapOf(
            (330 to 160) to PrayerWidgets.TimesBand.BAR,
            (330 to 170) to PrayerWidgets.TimesBand.ICONS,
            (370 to 180) to PrayerWidgets.TimesBand.TIMES,
            (330 to 200) to PrayerWidgets.TimesBand.TIMES,
            (330 to 210) to PrayerWidgets.TimesBand.TIMES_ROOMY,
            (330 to 230) to PrayerWidgets.TimesBand.TIMES_LARGE,
            (250 to 250) to PrayerWidgets.TimesBand.ICONS,
            (250 to 270) to PrayerWidgets.TimesBand.TIMES,
            (300 to 335) to PrayerWidgets.TimesBand.TIMES_ROOMY,
            (350 to 350) to PrayerWidgets.TimesBand.TIMES_ROOMY,
            (350 to 370) to PrayerWidgets.TimesBand.TIMES_LARGE,
            (350 to 420) to PrayerWidgets.TimesBand.TIMES_LARGEST,
        )
        val spare = forms.keys.toList()
        for ((at, form) in forms) assertEquals("${at.first} x ${at.second}", form, PrayerWidgets.timesBand(size(at.first, at.second), 10))
        for ((width, height) in listOf(220 to 110, 300 to 150)) {
            assertFalse("$width x $height: no room to spare", draw(width, height).shows(R.id.widget_band_box))
            assertFalse("nor in the morning's wait", draw(width, height, at(9, 0)).shows(R.id.widget_band_box))
            assertFalse(PrayerWidgets.showsBand(size(width, height), 10))
        }
        // Fewer times listed leave each row taller, so the band comes sooner; and it never comes and goes with the time of day.
        val prayersOnly = beirut.copy(widgetTimes = PrayerTime.values().filter { it.obligatory }.toSet())
        assertTrue(PrayerWidgets.timesViews(app, state, prayersOnly, size(300, 120)).apply(app, FrameLayout(app)).shows(R.id.widget_band_box))
        assertTrue(PrayerWidgets.showsBand(size(300, 120), prayersOnly.widgetTimes.size))
        assertEquals(PrayerWidgets.TimesBand.TIMES_LARGE, PrayerWidgets.timesBand(size(300, 180), prayersOnly.widgetTimes.size))
        for ((width, height) in spare) {
            assertTrue("$width x $height in a wait", draw(width, height, at(9, 0)).shows(R.id.widget_band_box))
        }
        for ((width, height) in listOf(220 to 110, 300 to 150) + spare) {
            val big = draw(width, height)
            assertEquals("$width x $height", names, rows(big).map { it.name() }.filter { it.isNotEmpty() })
            assertTrue("$width x $height: the time left is in the gold row", rows(big).single { it.gold() }.let { it.name() == "Asr" && it.counts() })
            assertTrue(big.text(R.id.widget_headline).startsWith("15 Jumada al-Akhirah"))
            assertEquals("Wed 25 Nov", big.text(R.id.widget_date))
            if (width to height !in spare) continue
            assertTrue("$width x $height: the band", big.shows(R.id.widget_band_box))
            assertTrue(PrayerWidgets.showsBand(size(width, height), 10))
            // It is under the dates and over the table, and as wide as the line of the dates.
            val laid = big.apply {
                measure(
                    View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec((height * density).toInt(), View.MeasureSpec.EXACTLY),
                )
                layout(0, 0, measuredWidth, measuredHeight)
            }
            val band = laid.findViewById<View>(R.id.widget_band)
            assertTrue(laid.findViewById<View>(R.id.widget_headline).bottomIn(laid) <= band.topIn(laid))
            assertTrue(band.bottomIn(laid) <= laid.findViewById<View>(R.id.widget_table).topIn(laid))
            assertEquals(((width - 28) * density), band.width.toFloat(), 2f)
            // It is as high as the band, the icons over it and the times under it, with the room that goes with them over and under it.
            val form = forms.getValue(width to height)
            assertEquals("$width x $height", (form.icon + form.gap + form.band + form.time) * density, band.height.toFloat(), 4f)
            val box = laid.findViewById<View>(R.id.widget_band_box)
            assertEquals((form.over * density).toInt() to (form.under * density).toInt(), box.paddingTop to box.paddingBottom)
            // The icons are in the top of the picture; without them the picture is the band alone.
            val drawn = (laid.findViewById<ImageView>(R.id.widget_band).drawable as BitmapDrawable).bitmap
            val overBand = ((form.icon - 2) * density).toInt().coerceAtLeast(0)
            assertEquals(
                "$width x $height: the prayers' icons",
                form.icon > 0,
                (0 until drawn.width).any { x -> (0 until overBand).any { y -> drawn.getPixel(x, y) ushr 24 != 0 } },
            )
            // The clock times are in the bottom of it: the time the count runs to, Maghrib's start, is written at full strength.
            val underBand = ((form.icon + form.gap + form.band + 1) * density).toInt()
            assertEquals(
                "$width x $height: the clock times",
                form.time > 0,
                (0 until drawn.width).any { x -> (underBand until drawn.height).any { y -> drawn.getPixel(x, y) ushr 24 == 255 } },
            )
            assertTrue(
                "$width x $height: a row is still as high as its words",
                rows(laid).first().let { it.height >= it.findViewById<TextView>(R.id.row_name).lineHeight * 0.9f },
            )
        }
        // While a prayer's time is on its stretch is in the highlight colour; in a wait nothing is, the row between the rows neither.
        fun lit(view: View) = (view.findViewById<ImageView>(R.id.widget_band_on).drawable as BitmapDrawable).bitmap
            .let { bitmap -> (0 until bitmap.width).any { x -> (0 until bitmap.height).any { y -> bitmap.getPixel(x, y) ushr 24 != 0 } } }
        assertTrue(lit(draw(330, 160)))
        assertFalse(lit(draw(330, 160, at(9, 0))))
        draw(350, 350).let { full ->
            assertEquals(View.GONE, full.findViewById<View>(R.id.table_end).visibility)
            assertTrue("each prayer's start and end", " – " in rows(full).single { it.name() == "Fajr" }.text(R.id.row_time))
            assertTrue(full.shows(R.id.widget_footer) && full.text(R.id.widget_footer).startsWith("Alarm: "))
        }
        assertTrue("the next prayer's own countdown, at dawn", draw(300, 200, at(5, 30)).shows(R.id.widget_next_line))
        assertEquals("the wait is written between the rows", "Dhuhr in", waitIn(draw(300, 150, at(9, 0)))!!.band.text(R.id.wait_name))

        // Smaller than that it is "Current prayer": the name, the countdown and the day as a band, or in one cell its line.
        for ((width, height) in listOf(60 to 60, 150 to 50, 156 to 100, 156 to 180, 330 to 50, 330 to 100, 200 to 320)) {
            val small = draw(width, height)
            assertEquals("$width x $height", "Asr", small.text(R.id.widget_headline))
            assertTrue("$width x $height", small.shows(R.id.widget_countdown) && small.shows(R.id.widget_band_box))
            assertTrue(PrayerWidgets.showsBand(size(width, height), 10))
        }
        assertTrue("four cells wide and low: now at one end, next at the other", draw(330, 100).let { it.shows(R.id.widget_then) && it.shows(R.id.widget_foot) })
        assertTrue("two cells wide and tall: the table under the countdown", draw(200, 320).let { it.shows(R.id.widget_table) && rows(it).size == 10 })

        // The widget list has it once. Before the home screen says how big it is, it is drawn as it starts, four cells by two.
        val listed = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_RECEIVERS).receivers.orEmpty()
            .map { it.name }.filter { ".widget." in it }
        assertEquals(listOf(PrayerTimesWidget::class.java.name), listed)
        store.save(beirut)
        val manager = AppWidgetManager.getInstance(app)
        val widgets = shadowOf(manager)
        val times = widgets.createWidget(PrayerTimesWidget::class.java, R.layout.widget_times)
        assertEquals(10, rows(widgets.getViewFor(times)).size)
        fun sized(width: Int, height: Int) = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width + 150)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height - 20)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height)
        }
        // Made small it is the current prayer, with the band, so it is drawn again as the day goes on.
        assertFalse(PrayerWidgets.bandPlaced(app, beirut))
        manager.updateAppWidgetOptions(times, sized(156, 100))
        PrayerTimesWidget().onAppWidgetOptionsChanged(app, manager, times, sized(156, 100))
        assertTrue(widgets.getViewFor(times).let { it.shows(R.id.widget_band_box) && !it.shows(R.id.widget_table) })
        assertTrue(PrayerWidgets.bandPlaced(app, beirut))
        // Made big again it is all times: without the band where the rows have no room to spare, and with it where they do.
        manager.updateAppWidgetOptions(times, sized(330, 130))
        PrayerTimesWidget().onAppWidgetOptionsChanged(app, manager, times, sized(330, 130))
        widgets.getViewFor(times).let {
            assertEquals(names, rows(it).map { row -> row.name() })
            assertFalse(it.shows(R.id.widget_band_box))
        }
        assertFalse("so it isn't drawn again every quarter of an hour", PrayerWidgets.bandPlaced(app, beirut))
        manager.updateAppWidgetOptions(times, sized(330, 200))
        PrayerTimesWidget().onAppWidgetOptionsChanged(app, manager, times, sized(330, 200))
        widgets.getViewFor(times).let {
            assertEquals(names, rows(it).map { row -> row.name() })
            assertTrue("with the band over the table", it.shows(R.id.widget_band_box))
        }
        assertTrue(PrayerWidgets.bandPlaced(app, beirut))

        fun shot(name: String, width: Int, height: Int) = picture(
            name, PrayerWidgets.views(app, now(), beirut, size(width, height)).apply(app, FrameLayout(app)), width, height,
        )
        // As it was at three in the afternoon and at nine in the morning, in the white and blue theme and the night one.
        for ((theme, settings) in listOf("frost" to beirut.copy(widgetTheme = WidgetTheme.FROST), "night" to beirut.copy(widgetTheme = WidgetTheme.NIGHT))) {
            for ((time, of) in listOf("asr" to state, "morning" to at(9, 0))) {
                for ((width, height) in listOf(250 to 110, 330 to 160, 330 to 170, 330 to 180, 330 to 210, 330 to 230, 330 to 270, 330 to 420)) {
                    picture(
                        "widget-strip-$theme-$time-${width}x$height",
                        PrayerWidgets.views(app, of, settings, size(width, height)).apply(app, FrameLayout(app)), width, height, asOf = of.asOf,
                    )
                }
            }
        }
        shot("widget-one-cell", 72, 72)
        shot("widget-one-two-by-one", 156, 60)
        shot("widget-one-two-by-two", 156, 160)
        shot("widget-one-two-by-four", 170, 340)
        shot("widget-one-four-by-one", 330, 60)
        shot("widget-one-four-low", 330, 100)
        shot("widget-one-four-by-two", 330, 160)
        shot("widget-one-four-by-three", 330, 240)
        shot("widget-one-four-by-four", 330, 340)
    }

    @Test
    fun `a widget with the band is drawn again every quarter of an hour, without waking the phone`() {
        store.save(beirut)
        val manager = AppWidgetManager.getInstance(app)
        val widgets = shadowOf(manager)
        val id = widgets.createWidget(PrayerTimesWidget::class.java, R.layout.widget_times)
        assertFalse("its size isn't known yet", PrayerWidgets.bandPlaced(app, beirut))
        assertEquals(listOf(now().nextChange.toInstant().toEpochMilli() to false), queued())

        val sized = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 156)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 130)
        }
        manager.updateAppWidgetOptions(id, sized)
        val before = System.currentTimeMillis()
        PrayerTimesWidget().onAppWidgetOptionsChanged(app, manager, id, sized)
        assertTrue(PrayerWidgets.bandPlaced(app, beirut))
        assertEquals(View.VISIBLE, widgets.getViewFor(id).findViewById<View>(R.id.widget_band).visibility)
        val (at, wakes) = queued().single()
        assertFalse("it waits for the phone to be awake", wakes)
        val soonest = minOf(before + 15 * 60_000L, now().nextChange.toInstant().toEpochMilli())
        assertTrue("in a quarter of an hour, or at the next time if that is sooner", at in soonest..soonest + 5_000)

        // One cell too low for its line goes back to being drawn only when something changes.
        val small = Bundle(sized).apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 60)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 50)
        }
        manager.updateAppWidgetOptions(id, small)
        PrayerTimesWidget().onAppWidgetOptionsChanged(app, manager, id, small)
        assertFalse(PrayerWidgets.bandPlaced(app, beirut))
        assertEquals(listOf(now().nextChange.toInstant().toEpochMilli() to false), queued())
    }

    @Test
    fun `a widget on the home screen is drawn and is kept current without waking the phone`() {
        store.save(beirut)
        val widgets = shadowOf(AppWidgetManager.getInstance(app))
        val id = widgets.createWidget(PrayerTimesWidget::class.java, R.layout.widget_times)
        assertTrue(PrayerWidgets.anyPlaced(app))
        assertTrue("Asr" in texts(widgets.getViewFor(id)))
        assertEquals(listOf(now().nextEvent.millis() to false), queued())
        assertNull(store.awaitedPrayer)

        assertFalse(notifications.any { it.channelId == FajrAlarmApp.CHANNEL_PRAYER })
    }

    @Test
    fun `a widget made bigger on the home screen is drawn again with more in it`() {
        store.save(beirut)
        val manager = AppWidgetManager.getInstance(app)
        val widgets = shadowOf(manager)
        val id = widgets.createWidget(PrayerTimesWidget::class.java, R.layout.widget_times)
        assertEquals("two columns to begin with", 5, rows(widgets.getViewFor(id), R.id.table_end).size)

        // A home screen that only says how big the widget now is.
        val bigger = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 330)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 600)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 200)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 350)
        }
        assertEquals(size(330, 350), PrayerWidgets.sizeOf(app, bigger))
        manager.updateAppWidgetOptions(id, bigger)
        PrayerTimesWidget().onAppWidgetOptionsChanged(app, manager, id, bigger)
        val table = rows(widgets.getViewFor(id), R.id.table_start)
        assertEquals("one column", 10, table.size)
        assertEquals(View.VISIBLE, widgets.getViewFor(id).findViewById<View>(R.id.widget_footer).visibility)

        // One from Android 12 lists the sizes and picks among the drawings itself.
        val listed = Bundle(bigger).apply {
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(size(330, 350), size(600, 200)))
        }
        assertTrue(PrayerWidgets.choosesSize(listed))
        manager.updateAppWidgetOptions(id, listed)
        PrayerTicker.refresh(app)
        // It is given a drawing for each of those sizes first, and both are the table. A real home screen shows the
        // one for the size the widget has; the one in this test shows the smallest of all the drawings, one cell.
        val own = PrayerWidgets.drawnSizes(listed, PrayerWidgets.SIZES).take(2)
        assertEquals(listOf(size(330, 350), size(600, 200)), own)
        assertTrue(own.all(PrayerWidgets::hasAllTimes))
        assertEquals(View.VISIBLE, widgets.getViewFor(id).findViewById<View>(R.id.widget_countdown).visibility)
    }

    private fun size(width: Int, height: Int) = SizeF(width.toFloat(), height.toFloat())

    /** The rows of a widget's table: of one of its columns, or of both. */
    private fun rows(view: View, column: Int? = null): List<View> =
        (if (column != null) listOf(column) else listOf(R.id.table_start, R.id.table_end))
            .map { view.findViewById<ViewGroup>(it) }
            .flatMap { group -> (0 until group.childCount).map(group::getChildAt) }
            // The band with the wait for the next prayer sits between rows and is not one.
            .filter { it.id != R.id.wait }

    /** The band between two rows with the wait for the next prayer, and the row it is [over]. */
    private class Wait(val band: View, val over: String?)

    /** The band of a table, where it has one that is shown. */
    private fun waitIn(view: View): Wait? =
        listOf(R.id.table_start, R.id.table_end).map { view.findViewById<ViewGroup>(it) }.firstNotNullOfOrNull { column ->
            val children = (0 until column.childCount).map(column::getChildAt)
            val at = children.indexOfFirst { it.id == R.id.wait && it.visibility == View.VISIBLE }
            if (at < 0) null else Wait(children[at], children.drop(at + 1).firstOrNull { it.id != R.id.wait }?.name()?.takeIf { it.isNotEmpty() })
        }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun View.name() = text(R.id.row_name)

    private fun View.nameColor() = findViewById<TextView>(R.id.row_name).currentTextColor

    /** The icon before a row's name, by its file's name; null where the row has none. */
    private fun View.icon(): String? = shownMark()?.let { app.resources.getResourceEntryName(shadowOf(it.drawable).createdFromResId) }

    /** The one of a row's three icon sizes that is showing. */
    private fun View.shownMark(): ImageView? =
        listOf(R.id.row_mark, R.id.row_mark_medium, R.id.row_mark_large)
            .map { findViewById<ImageView>(it) }.singleOrNull { it.visibility == View.VISIBLE }

    /** How big a row's icon is, in dp. */
    private fun View.iconDp(): Int? = shownMark()?.let { Math.round(it.layoutParams.width / resources.displayMetrics.density) }

    /** Saves a picture of [view] at [widthDp] x [heightDp] to app/build/screens. */
    /**
     * A picture of a widget. One drawn for a moment other than now is given [asOf], that moment,
     * so its countdowns read as they did then and not as a wait from today.
     */
    private fun picture(name: String, view: View, widthDp: Int, heightDp: Int, asOf: ZonedDateTime? = null) {
        if (asOf != null) {
            val ago = System.currentTimeMillis() - asOf.toInstant().toEpochMilli()
            fun rebase(v: View) {
                if (v is Chronometer) v.base += ago
                if (v is ViewGroup) (0 until v.childCount).forEach { rebase(v.getChildAt(it)) }
            }
            rebase(view)
        }
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val density = activity.resources.displayMetrics.density
        activity.setContentView(
            FrameLayout(activity).apply {
                setBackgroundColor(0xFF30405A.toInt())
                setPadding(24, 24, 24, 24)
                addView(view, FrameLayout.LayoutParams((widthDp * density).toInt(), (heightDp * density).toInt()))
            },
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
        captureScreenRoboImage("build/screens/$name.png")
        // Off the screen again, so the next picture isn't of this one.
        controller.pause().stop().destroy()
    }
}
