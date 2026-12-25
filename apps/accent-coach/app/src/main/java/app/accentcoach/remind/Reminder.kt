package app.accentcoach.remind

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.accentcoach.MainActivity
import app.accentcoach.R
import app.accentcoach.core.Streak
import app.accentcoach.data.Progress
import app.accentcoach.data.Settings
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The daily reminder: at the time the learner chose, a notification that today's
 * practice is still to do. It says nothing on a day that is already done. Android
 * may deliver it some minutes late; it is asked for once a day, and asked for again
 * each time it goes off, the phone starts or the app is updated.
 */
object Reminder {
    private const val CHANNEL = "practice"
    private const val NOTIFICATION = 20
    const val ACTION = "app.accentcoach.REMIND"

    /** Sets the next reminder for [minuteOfDay] minutes after midnight, or takes it away for [Settings.OFF]. */
    fun schedule(context: Context, minuteOfDay: Int, now: LocalDateTime = LocalDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (minuteOfDay == Settings.OFF) {
            alarms.cancel(intent)
            return
        }
        val at = next(now, minuteOfDay).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    /** The next time it is [minuteOfDay] minutes after midnight, after [now]. */
    fun next(now: LocalDateTime, minuteOfDay: Int): LocalDateTime {
        val today = now.toLocalDate().atStartOfDay().plusMinutes(minuteOfDay.toLong())
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** What the reminder says for [streak]; null on a day that is already done. */
    fun words(streak: Streak): Pair<String, String>? {
        if (streak.todayDone) return null
        val left = Streak.GOAL - streak.today
        return when {
            streak.days > 0 -> "Keep your ${streak.days} days going" to "$left recordings to go today. The two-minute session is enough."
            else -> "Two minutes of clear speech" to "$left recordings make today count. The two-minute session is enough."
        }
    }

    /** Shows the reminder, unless today is already done or notifications aren't allowed. */
    fun show(context: Context) {
        val (title, text) = words(Progress(File(context.filesDir, "progress.json")).streak) ?: return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Practice reminder", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** Shows the reminder when its time comes, and sets the next one: also when the phone starts or the app is updated, which clear it. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Reminder.ACTION) Reminder.show(context)
        Reminder.schedule(context, Settings.reminder(context))
    }
}
