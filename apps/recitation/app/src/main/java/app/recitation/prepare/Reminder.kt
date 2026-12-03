package app.recitation.prepare

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.recitation.MainActivity
import app.recitation.R
import app.recitation.data.Mistakes
import app.recitation.data.Settings
import app.recitation.data.Stats
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * The daily reminder to recite: a notification at the time the reader chose, on a day
 * whose reciting isn't done yet. It is off until they turn it on. Android runs it when it
 * suits the phone, so it can come some minutes late; nothing about it needs the minute.
 */
object Reminder {
    /** The action of the notification's tap: the app opens on the Practise tab. */
    const val OPEN_PRACTICE = "app.recitation.OPEN_PRACTICE"

    private const val WORK = "reminder"
    private const val CHANNEL = "reminder"
    private const val NOTIFICATION_ID = 3

    /** How long from [now] until the clock next shows [at] minutes past midnight. */
    fun delayMs(now: LocalDateTime, at: Int): Long {
        val today = now.toLocalDate().atStartOfDay().plusMinutes(at.toLong())
        return Duration.between(now, if (today.isAfter(now)) today else today.plusDays(1)).toMillis()
    }

    /**
     * Whether there is something to remind of: verses come back to go over ([due]); or,
     * with a target, fewer verses [recited] than it; or, with none, a day that doesn't
     * count yet ([counted]).
     */
    fun wanted(recited: Int, target: Int, counted: Boolean, due: Int): Boolean = due > 0 || if (target > 0) recited < target else !counted

    /** Sets it for the time chosen, from the next time the clock shows it; or takes it away, if it is off. */
    fun set(context: Context) {
        val work = WorkManager.getInstance(context)
        if (!Settings.reminder(context)) {
            work.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMs(LocalDateTime.now(), Settings.reminderAt(context)), TimeUnit.MILLISECONDS)
            .build()
        work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    /** Shows the reminder, if today still asks for something and notifications are allowed. */
    internal fun remind(context: Context) {
        if (!Settings.reminder(context)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val today = LocalDate.now()
        val target = Settings.reciteTarget(context)
        val summary = Stats.get(context).listening.value.summary(today)
        val due = Mistakes.get(context).tally.value.due(today).size
        val recited = summary.recitedToday.verses
        if (!wanted(recited, target, summary.todayDone, due)) return
        val lines = listOfNotNull(
            when {
                target > 0 && recited < target -> context.getString(R.string.reminder_left, recited, target)
                target == 0 && !summary.todayDone -> context.getString(R.string.reminder_plain)
                else -> null
            },
            if (due > 0) context.getString(R.string.reminder_due, due) else null,
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).setAction(OPEN_PRACTICE).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.reminder_title))
                .setContentText(lines.joinToString(" "))
                .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString(" ")))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** Runs once a day, at about the time chosen. */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        runCatching { Reminder.remind(applicationContext) }
        return Result.success()
    }
}
