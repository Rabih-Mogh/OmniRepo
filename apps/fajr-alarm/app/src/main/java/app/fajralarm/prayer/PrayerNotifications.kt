package app.fajralarm.prayer

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.fajralarm.FajrAlarmApp
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.AlertSound
import app.fajralarm.core.NoticeKind
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerNotice
import app.fajralarm.core.PrayerNow
import app.fajralarm.ui.MainActivity
import app.fajralarm.ui.PrayerAlertActivity
import app.fajralarm.ui.alertText
import app.fajralarm.ui.clockTime
import app.fajralarm.ui.countdown
import app.fajralarm.ui.endingIcon
import app.fajralarm.ui.icon
import app.fajralarm.ui.plain
import app.fajralarm.ui.reminder
import app.fajralarm.ui.startingIcon
import app.fajralarm.ui.label
import java.time.ZonedDateTime

/** The notifications about the day's prayers: a time arriving, the reminders before it starts and ends, and the one that stays on the lock screen. */
object PrayerNotifications {

    private const val ALERT_ID = 31
    private const val CURRENT_ID = 32
    private const val REMIND_BEFORE_ID = 33
    private const val REMIND_ENDING_ID = 34
    private const val REQ_OPEN = 22
    private const val REQ_ALERT_SCREEN = 25

    /** A notification posted late still stays up at least this long. */
    private const val ALERT_SHORTEST_MS = 60_000L

    /**
     * A notification that [moment] has arrived, heard the way [sound] says: the phone's
     * notification sound, a vibration, or neither. With [fullScreen] it also opens
     * [PrayerAlertActivity] over a locked or sleeping phone; on a phone in use Android
     * shows it as a banner instead. Either way the notification stays in the shade until
     * it is cleared, or until [keepMinutes] after the time itself.
     */
    fun alert(
        context: Context,
        moment: PrayerMoment,
        fullScreen: Boolean = false,
        sound: AlertSound = AlertSound.SOUND,
        keepMinutes: Int = AlarmSettings.DEFAULT_ALERT_KEEP_MINUTES,
    ) {
        val leaves = moment.at.toInstant().toEpochMilli() + keepMinutes * 60_000L
        val screen = PendingIntent.getActivity(
            context, REQ_ALERT_SCREEN,
            PrayerAlertActivity.intent(context, moment),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val channel = when (sound) {
            AlertSound.SOUND -> FajrAlarmApp.CHANNEL_PRAYER
            AlertSound.VIBRATE -> FajrAlarmApp.CHANNEL_PRAYER_VIBRATE
            AlertSound.SILENT -> FajrAlarmApp.CHANNEL_PRAYER_SILENT
        }
        val n = NotificationCompat.Builder(context, channel)
            // The time's own icon, so the status bar says which one it is.
            .setSmallIcon(moment.prayer.icon)
            .setColor(accent(context))
            .setContentTitle(
                context.getString(R.string.prayer_alert_title, context.getString(moment.label), moment.at.clockTime(context)),
            )
            .setContentText(context.getString(moment.prayer.alertText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(moment.at.toInstant().toEpochMilli())
            .setAutoCancel(true)
            .setTimeoutAfter((leaves - System.currentTimeMillis()).coerceAtLeast(ALERT_SHORTEST_MS))
            .setContentIntent(if (fullScreen) screen else openApp(context))
            .apply { if (fullScreen) setFullScreenIntent(screen, true) }
            .build()
        post(context, ALERT_ID, n)
    }

    /**
     * A reminder that a time is about to arrive or that a prayer's time is about to run
     * out, counting down to that moment and gone once it has passed. Always a plain
     * notification, heard the way [sound] says.
     */
    fun remind(context: Context, notice: PrayerNotice, sound: AlertSound = AlertSound.SOUND) {
        val ending = notice.kind == NoticeKind.ENDING
        val until = notice.target.toInstant().toEpochMilli()
        val left = until - System.currentTimeMillis()
        val minutes = ((left + 59_999) / 60_000).toInt().coerceAtLeast(1)
        val channel = when (sound) {
            AlertSound.SOUND -> FajrAlarmApp.CHANNEL_PRAYER
            AlertSound.VIBRATE -> FajrAlarmApp.CHANNEL_PRAYER_VIBRATE
            AlertSound.SILENT -> FajrAlarmApp.CHANNEL_PRAYER_SILENT
        }
        val n = NotificationCompat.Builder(context, channel)
            // The time's icon over a ring, so the status bar says which way the reminder looks:
            // dotted before the time starts, drawn nearly round before it ends.
            .setSmallIcon(if (ending) notice.moment.prayer.endingIcon else notice.moment.prayer.startingIcon)
            .setColor(accent(context))
            .setContentTitle(
                context.getString(
                    if (ending) notice.ends.reminder else R.string.remind_before_title,
                    context.getString(notice.moment.label), notice.target.clockTime(context),
                ),
            )
            .setContentText(context.resources.getQuantityString(R.plurals.remind_in, minutes, minutes))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(until)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setAutoCancel(true)
            .setTimeoutAfter(left.coerceAtLeast(ALERT_SHORTEST_MS))
            .setContentIntent(openApp(context))
            .build()
        post(context, if (ending) REMIND_ENDING_ID else REMIND_BEFORE_ID, n)
    }

    /**
     * Shows the current prayer and counts down the time it has left, silently and for as
     * long as it lasts; with no prayer current it counts down to the next one. The
     * countdown ticks by itself. Null takes the notification down.
     *
     * It stands for the reminders in [carried], which count down to the same moment, so that
     * there is one notification and not two: it has the first one's icon, the time's own in a
     * ring, and with [heard] it is heard as that reminder would have been, once.
     */
    fun showCurrent(
        context: Context,
        state: PrayerNow?,
        carried: List<PrayerNotice> = emptyList(),
        heard: AlertSound? = null,
    ) {
        if (state == null) {
            NotificationManagerCompat.from(context).cancel(CURRENT_ID)
            return
        }
        val reminder = carried.firstOrNull()
        val text = CurrentPrayerText.of(context, state, reminder)
        val up = try {
            context.getSystemService(NotificationManager::class.java).activeNotifications.toList()
        } catch (_: RuntimeException) {
            emptyList()
        }
        // A reminder of that moment put up before this notice was has its place taken by it.
        val targets = carried.map { it.target.toInstant().toEpochMilli() }
        up.filter { (it.id == REMIND_BEFORE_ID || it.id == REMIND_ENDING_ID) && it.notification.`when` in targets }
            .forEach { NotificationManagerCompat.from(context).cancel(it.id) }
        val channel = when {
            reminder == null -> FajrAlarmApp.CHANNEL_NOW
            heard != null -> channelOf(heard)
            // Said already: it stays where it was said, and isn't said again.
            else -> up.firstOrNull { it.id == CURRENT_ID }?.notification?.channelId
                ?.takeIf { it in AlertSound.values().map(::channelOf) } ?: FajrAlarmApp.CHANNEL_NOW
        }
        val views = RemoteViews(context.packageName, R.layout.notification_current_prayer).apply {
            setTextViewText(R.id.current_headline, text.headline)
            setTextViewText(R.id.current_next, text.next)
            setCountdown(R.id.current_countdown, text.countsDownTo)
        }
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(
                when {
                    // The icon of the prayer it names: the current one, or the next while none is.
                    reminder == null -> (state.current ?: state.next).prayer.icon
                    // Inside a ring, so the status bar says the time is about to run out, or about to start.
                    reminder.kind == NoticeKind.ENDING -> reminder.moment.prayer.endingIcon
                    else -> reminder.moment.prayer.startingIcon
                },
            )
            .setColor(accent(context))
            // Shown where the phone doesn't draw the custom layout, so it has to make sense without a countdown.
            .setContentTitle(text.plain)
            .setContentText(text.next)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .setWhen(text.countsDownTo.toInstant().toEpochMilli())
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setCategory(if (reminder != null) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_STATUS)
            .setPriority(if (channel == FajrAlarmApp.CHANNEL_NOW) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(heard == null)
            .setContentIntent(openApp(context))
            .build()
        post(context, CURRENT_ID, n)
    }

    private fun channelOf(sound: AlertSound): String = when (sound) {
        AlertSound.SOUND -> FajrAlarmApp.CHANNEL_PRAYER
        AlertSound.VIBRATE -> FajrAlarmApp.CHANNEL_PRAYER_VIBRATE
        AlertSound.SILENT -> FajrAlarmApp.CHANNEL_PRAYER_SILENT
    }

    /** The app icon's emerald, which the phone puts behind a notification's icon. */
    fun accent(context: Context): Int = ContextCompat.getColor(context, R.color.notification_accent)

    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Notifications permission denied; the main screen's warning says so.
        }
    }

    private fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, REQ_OPEN,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

/** The words for "which prayer is it and how long is left", shared by the notification and the widgets. */
class CurrentPrayerText(
    /**
     * "Asr ends in" or "Dhuhr starts in": a countdown to [countsDownTo] goes after it. Where
     * Asr or Isha is counted down to an end chosen inside its time, what that end is: "Asr's
     * preferred time ends in", "Isha's disliked time starts in".
     */
    val headline: String,
    /** The same without a countdown: "Asr until 4:31 PM" or "Dhuhr at 11:25 AM". */
    val plain: String,
    /** "Next: Maghrib 4:31 PM". */
    val next: String,
    val countsDownTo: ZonedDateTime,
) {
    companion object {
        /**
         * With [reminder] a reminder that another time is about to start, at the very moment the
         * current prayer runs out, the words are that reminder's: "Maghrib starts in", with the
         * current prayer under it.
         */
        fun of(context: Context, state: PrayerNow, reminder: PrayerNotice? = null): CurrentPrayerText {
            val next = context.getString(
                R.string.next_prayer, context.getString(state.next.label), state.next.at.clockTime(context),
            )
            val current = state.current
            val ends = state.currentEnds
            return if (current != null && ends != null && reminder != null && reminder.kind == NoticeKind.BEFORE) {
                val name = context.getString(reminder.moment.label)
                CurrentPrayerText(
                    headline = context.getString(R.string.now_starts_in, name),
                    plain = context.getString(R.string.now_at, name, reminder.target.clockTime(context)),
                    next = context.getString(state.endKind(current).plain, context.getString(current.label), ends.clockTime(context)),
                    countsDownTo = ends,
                )
            } else if (current != null && ends != null) {
                val name = context.getString(current.label)
                val kind = state.endKind(current)
                CurrentPrayerText(
                    headline = context.getString(kind.countdown, name),
                    plain = context.getString(kind.plain, name, ends.clockTime(context)),
                    next = next,
                    countsDownTo = ends,
                )
            } else {
                val name = context.getString(state.next.label)
                CurrentPrayerText(
                    headline = context.getString(R.string.now_starts_in, name),
                    plain = context.getString(R.string.now_at, name, state.next.at.clockTime(context)),
                    next = next,
                    countsDownTo = state.next.at,
                )
            }
        }
    }
}

/** Starts the Chronometer [viewId] counting down to [until]; it then ticks by itself. */
fun RemoteViews.setCountdown(viewId: Int, until: ZonedDateTime) {
    val base = SystemClock.elapsedRealtime() + (until.toInstant().toEpochMilli() - System.currentTimeMillis())
    setChronometerCountDown(viewId, true)
    setChronometer(viewId, base, null, true)
}
