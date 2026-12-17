package app.fajralarm

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.fajralarm.alarm.AlarmReceiver
import app.fajralarm.alarm.AlarmScheduler
import app.fajralarm.core.AlarmHold
import app.fajralarm.core.AlarmPlanner
import app.fajralarm.core.AlarmSettings
import app.fajralarm.data.SettingsStore
import app.fajralarm.ui.MainActivity
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * What keeps the alarm on, on the JVM: the switch that won't turn it off in the four
 * hours before Fajr, and the alarm that comes back by itself after three days off.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class AlarmHoldTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val store get() = SettingsStore(app)
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)
    private val threeDays = Duration.ofDays(3).toMillis()

    private fun queuedAt(): List<Long> =
        shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.map { it.triggerAtMs }

    /**
     * Turns the alarm on somewhere on the equator where Fajr, and the alarm with it, is
     * [minutes] from now (to within half a minute), since the clock here can't be moved.
     */
    private fun fajrIn(minutes: Long) {
        val now = ZonedDateTime.now()
        store.save(
            (-1800 until 1800).map { AlarmSettings(latitude = 0.0, longitude = it / 10.0) }.minBy { place ->
                val ring = AlarmPlanner.nextAlarm(place, now)?.triggerAt ?: return@minBy Long.MAX_VALUE
                abs(Duration.between(now, ring).seconds - minutes * 60)
            },
        )
    }

    /** Opens the alarm's page and flips its switch. */
    private fun flipTheSwitch() {
        compose.waitForIdle()
        compose.onNode(hasText("Alarm") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun `the switch doesn't turn the alarm off in the four hours before Fajr`() {
        fajrIn(120)
        ActivityScenario.launch(MainActivity::class.java).use {
            flipTheSwitch()
            assertTrue("it is still on", store.load().enabled)
            assertEquals("The alarm stays on from 4 hours before Fajr until it has rung.", ShadowToast.getTextOfLatestToast())
            compose.onNodeWithText("It can't be turned off until it has rung.").assertExists()
            captureScreenRoboImage("build/screens/en-alarm-held.png")
            assertEquals("and still queued", store.nextAlarmAt, queuedAt().single { it == store.nextAlarmAt })
            assertEquals(0L, store.alarmOffSince)
        }
    }

    @Test
    fun `earlier than that it turns off, and says when it comes back`() {
        fajrIn(600)
        val before = System.currentTimeMillis()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("It can't be turned off until it has rung.").assertDoesNotExist()
            flipTheSwitch()
            assertFalse(store.load().enabled)
            assertNull(ShadowToast.getLatestToast())
            assertTrue(store.alarmOffSince in before..System.currentTimeMillis())
            compose.onNodeWithText("Turns itself on again", substring = true).assertExists()
            captureScreenRoboImage("build/screens/en-alarm-off.png")
            // The phone is asked to come back in three days.
            assertTrue(AlarmHold.rearmAt(store.alarmOffSince) in queuedAt())
            // Turned on again by hand, there is nothing left to wait for.
            flipTheSwitch()
            assertTrue(store.load().enabled)
            assertEquals(0L, store.alarmOffSince)
            assertFalse(queuedAt().any { abs(it - (System.currentTimeMillis() + threeDays)) < 60_000 })
            compose.onNodeWithText("Turns itself on again", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun `an alarm that has been off for three days is on again`() {
        store.save(beirut)
        AlarmScheduler.reschedule(app)
        assertEquals(0L, store.alarmOffSince)
        assertTrue(store.nextAlarmAt > 0)

        // Turned off: it is known since when, and saving something else while it is off doesn't start the count again.
        val now = System.currentTimeMillis()
        store.save(beirut.copy(enabled = false), now - 1_000)
        store.save(beirut.copy(enabled = false, vibrate = false), now)
        assertEquals(now - 1_000, store.alarmOffSince)
        AlarmScheduler.reschedule(app)
        assertFalse(store.load().enabled)
        assertEquals(0L, store.nextAlarmAt)
        assertEquals(listOf(now - 1_000 + threeDays), queuedAt().filter { it > now + threeDays - 60_000 })

        // A minute short of three days it is still off.
        store.alarmOffSince = System.currentTimeMillis() - threeDays + 60_000
        AlarmScheduler.reschedule(app)
        assertFalse(store.load().enabled)

        // Three days: on again, with everything else as it was left, and queued for the next Fajr.
        store.alarmOffSince = System.currentTimeMillis() - threeDays - 1_000
        AlarmScheduler.reschedule(app)
        assertEquals(beirut.copy(vibrate = false), store.load())
        assertEquals(0L, store.alarmOffSince)
        assertTrue(store.nextAlarmAt > System.currentTimeMillis())
        assertTrue(store.nextAlarmAt in queuedAt())
    }

    @Test
    fun `the phone coming back after three days turns it on without ringing`() {
        store.save(beirut.copy(enabled = false), System.currentTimeMillis() - threeDays - 1_000)
        AlarmReceiver().onReceive(app, Intent(app, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_REARM))
        assertTrue(store.load().enabled)
        assertTrue(store.nextAlarmAt > System.currentTimeMillis())
        assertNull("nothing rings", shadowOf(app).nextStartedService)
    }

    @Test
    fun `an alarm that was off before the app kept count is counted from now`() {
        store.save(beirut.copy(enabled = false))
        app.getSharedPreferences("fajr_alarm", Context.MODE_PRIVATE).edit().remove("alarm_off_since").commit()
        assertEquals(0L, store.alarmOffSince)
        val before = System.currentTimeMillis()
        AlarmScheduler.reschedule(app)
        assertFalse(store.load().enabled)
        assertTrue(store.alarmOffSince in before..System.currentTimeMillis())
        // And one the clock has gone back behind, likewise.
        store.alarmOffSince = System.currentTimeMillis() + threeDays
        AlarmScheduler.reschedule(app)
        assertTrue(store.alarmOffSince <= System.currentTimeMillis())
    }
}
