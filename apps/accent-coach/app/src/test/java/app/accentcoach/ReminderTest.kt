package app.accentcoach

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.accentcoach.core.Streak
import app.accentcoach.data.Settings
import app.accentcoach.remind.Reminder
import app.accentcoach.remind.ReminderReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ReminderTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val alarms get() = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val notifications get() = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val evening = 19 * 60

    @Test
    fun theNextReminderIsTodayIfItsTimeIsStillToComeAndTomorrowIfNot() {
        val day = LocalDate.of(2026, 12, 25)
        assertEquals(day.atTime(19, 0), Reminder.next(day.atTime(8, 30), evening))
        assertEquals(day.plusDays(1).atTime(19, 0), Reminder.next(day.atTime(19, 0), evening))
        assertEquals(day.plusDays(1).atTime(19, 0), Reminder.next(day.atTime(22, 15), evening))
    }

    @Test
    fun settingATimeAsksAndroidToWakeTheAppThenAndTurningItOffTakesThatAway() {
        val now = LocalDateTime.of(2026, 12, 25, 8, 30)
        Reminder.schedule(context, evening, now)
        val alarm = alarms.scheduledAlarms.single()
        assertEquals(now.toLocalDate().atTime(19, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarm.triggerAtMs)

        Reminder.schedule(context, Settings.OFF, now)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun itSaysWhatIsLeftAndNothingOnADayThatIsDone() {
        fun streak(today: Int, days: Int) = Streak(today, days, days, emptyList())
        assertEquals("Keep your 3 days going", Reminder.words(streak(today = 2, days = 3))?.first)
        assertTrue(Reminder.words(streak(today = 2, days = 3))!!.second.startsWith("3 recordings to go today."))
        assertEquals("Two minutes of clear speech", Reminder.words(streak(today = 0, days = 0))?.first)
        assertNull(Reminder.words(streak(today = Streak.GOAL, days = 4)))
    }

    @Test
    fun whenItsTimeComesItShowsANotificationAndSetsTheNextOne() {
        Settings(context).reminder(evening)
        ReminderReceiver().onReceive(context, Intent(Reminder.ACTION))
        assertEquals(1, notifications.allNotifications.size)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun onADayAlreadyDoneItStaysQuietButStillSetsTheNextOne() {
        File(context.filesDir, "progress.json").writeText("""{"days":{"${LocalDate.now()}":5},"drills":{}}""")
        Settings(context).reminder(evening)
        ReminderReceiver().onReceive(context, Intent(Reminder.ACTION))
        assertTrue(notifications.allNotifications.isEmpty())
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun afterARestartTheReminderIsSetAgainWithoutBeingShown() {
        Settings(context).reminder(evening)
        ReminderReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(notifications.allNotifications.isEmpty())
        assertEquals(1, alarms.scheduledAlarms.size)
    }
}
