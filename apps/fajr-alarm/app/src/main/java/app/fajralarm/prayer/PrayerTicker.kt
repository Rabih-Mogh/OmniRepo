package app.fajralarm.prayer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.fajralarm.alarm.AlarmScheduler
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.AlertSound
import app.fajralarm.core.EndKind
import app.fajralarm.core.LockScreenCountdown
import app.fajralarm.core.NoticeKind
import app.fajralarm.core.PrayerClock
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerNotice
import app.fajralarm.core.PrayerNotices
import app.fajralarm.data.Awaited
import app.fajralarm.data.SettingsStore
import app.fajralarm.widget.PrayerWidgets
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Keeps the widgets and the lock screen notification on the right prayer, and posts a
 * notification for the times that asked for one: as it arrives, a while before it
 * does, or a while before its time runs out. Nothing runs in between: an alarm is
 * queued for the next time that matters, and the app sleeps until then.
 *
 * The phone is only woken for a time whose bell is on, to put the lock screen
 * notification up, or for every time while it is up. Widgets alone never wake it: their alarm waits until
 * the phone is awake anyway, which is before anyone can look at a home screen. That holds for the
 * redraw that moves the mark on the Current prayer widget's band too.
 */
object PrayerTicker {

    private const val REQ_WAKE = 21
    private const val REQ_REDRAW = 24

    /** How often a widget with the day's band is redrawn to move its mark: a quarter of an hour is a hundredth of the band. */
    private const val BAND_REDRAW_MS = 15 * 60_000L

    /** A time that came this long ago still gets its notification; later than that it is stale. */
    private const val ALERT_GRACE_MS = 10 * 60_000L

    /**
     * Brings everything up to date and queues the next wake-up. Safe to call at any
     * moment: when a time arrives, and whenever the settings, the clock or the widgets change.
     */
    fun refresh(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val store = SettingsStore(context)
        val settings = store.load()
        val zone = ZoneId.systemDefault()

        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        val state = settings.calcParams()?.let { PrayerClock.at(now, it) }
        // Everything the bells ask for: a time arriving, and the reminders before it starts and before it ends.
        val notices = state?.let { PrayerNotices.all(it, settings) }.orEmpty()
        fun ZonedDateTime.millis() = toInstant().toEpochMilli()
        fun at(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)

        // The lock screen notice is up all the time, or only from a few minutes before the
        // countdown runs out. While it is up the phone is woken to change it; before
        // that, to put it up.
        val noticeFrom = when (settings.lockScreenCountdown) {
            LockScreenCountdown.OFF -> null
            LockScreenCountdown.ALWAYS -> Long.MIN_VALUE
            LockScreenCountdown.ENDING -> state?.let { it.currentEnds ?: it.next.at }
                ?.minusMinutes(LockScreenCountdown.ENDING_MINUTES)?.toInstant()?.toEpochMilli()
        }
        val noticeUp = noticeFrom != null && nowMillis >= noticeFrom
        // A reminder that counts down to the moment that notice counts down to is no notification
        // of its own while the notice is up: the notice takes its icon and is heard in its place.
        val carried = state?.takeIf { noticeUp }?.let { PrayerNotices.carried(it, notices, now) }.orEmpty()
        var heard: AlertSound? = null

        // What was being waited for has come: say so, once.
        store.awaited?.let { due ->
            if (due.at <= nowMillis) {
                store.awaited = null
                if (nowMillis - due.at < ALERT_GRACE_MS) {
                    // What kind of end a reminder is of isn't kept with what is awaited: the day's own notices know.
                    val ends = notices.firstOrNull {
                        it.moment.prayer == due.prayer && it.kind == due.kind && it.target.millis() == due.target
                    }?.ends ?: EndKind.TIME
                    val first = PrayerNotice(PrayerMoment(due.prayer, at(due.momentAt)), due.kind, at(due.at), at(due.target), ends)
                    // And anything else that falls due at that same minute, such as one prayer's end and the next one's start.
                    val rest = notices.filter { it.at.millis() == due.at && !(it.moment.prayer == due.prayer && it.kind == due.kind) }
                    (listOf(first) + rest).forEach { notice -> give(context, settings, notice, carried)?.let { heard = it } }
                }
            }
        }

        // Queue what comes next before drawing anything, so a failure to draw can't stop the chain.
        val nextNotice = notices.firstOrNull { it.at.millis() > nowMillis }
        store.awaited = nextNotice?.let { Awaited(it.moment.prayer, it.at.millis(), it.kind, it.moment.at.millis(), it.target.millis()) }
        // What is on show goes out of date at the next time of the day, or sooner where
        // a prayer is counted down to an end chosen inside its time.
        val changeAt = state?.nextChange?.toInstant()?.toEpochMilli()
        val noticeWake = if (noticeUp) changeAt else noticeFrom
        val wakeAt = listOfNotNull(nextNotice?.at?.millis(), noticeWake).minOrNull()
        // The band in the widget has a mark at now, which is only where the day had got to
        // when it was drawn: where one is on a home screen the widgets are drawn again every quarter of an hour.
        val markAt = (nowMillis + BAND_REDRAW_MS).takeIf { state != null && PrayerWidgets.bandPlaced(context, settings) }
        val redrawAt = listOfNotNull(changeAt?.takeIf { it != wakeAt && PrayerWidgets.anyPlaced(context) }, markAt).minOrNull()
        queue(context, REQ_WAKE, AlarmManager.RTC_WAKEUP, wakeAt)
        queue(context, REQ_REDRAW, AlarmManager.RTC, redrawAt)

        PrayerWidgets.update(context, state, settings)
        PrayerNotifications.showCurrent(context, state.takeIf { noticeUp }, carried, heard)
    }

    /**
     * Posts [notice] the way its time's bell says, if the bell still asks for it. A reminder that is one
     * of [carried] isn't posted: the lock screen notice stands for it, and the sound it is to be heard
     * with is returned.
     */
    private fun give(context: Context, settings: AlarmSettings, notice: PrayerNotice, carried: List<PrayerNotice>): AlertSound? {
        val alert = settings.alerts[notice.moment.prayer] ?: return null
        val asked = when (notice.kind) {
            NoticeKind.START -> alert.atStart
            NoticeKind.BEFORE -> alert.before
            NoticeKind.ENDING -> alert.ending
        }
        if (!asked) return null
        if (notice.kind == NoticeKind.START) {
            PrayerNotifications.alert(context, notice.moment, alert.fullScreen, alert.sound, settings.alertKeepMinutes)
            return null
        }
        val inNotice = carried.any {
            it.kind == notice.kind && it.moment.prayer == notice.moment.prayer && it.target.isEqual(notice.target)
        }
        if (inNotice) return alert.sound
        PrayerNotifications.remind(context, notice, alert.sound)
        return null
    }

    /** Sets the alarm [request] for [at], or clears it when [at] is null. */
    private fun queue(context: Context, request: Int, type: Int, at: Long?) {
        val am = context.getSystemService(AlarmManager::class.java)
        val operation = PendingIntent.getBroadcast(
            context, request,
            Intent(context, PrayerTickReceiver::class.java).setAction(PrayerTickReceiver.ACTION_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        when {
            at == null -> am.cancel(operation)
            // Not setAlarmClock: that would put these times in the status bar as alarms.
            !AlarmScheduler.canScheduleExact(context) -> am.setAndAllowWhileIdle(type, at, operation)
            // Only an alarm that wakes the phone needs to get through its deep sleep.
            type == AlarmManager.RTC_WAKEUP -> am.setExactAndAllowWhileIdle(type, at, operation)
            else -> am.setExact(type, at, operation)
        }
    }
}

/** Receives the wake-up at each time of the day. */
class PrayerTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) PrayerTicker.refresh(context)
    }

    companion object {
        const val ACTION_TICK = "app.fajralarm.action.PRAYER_TICK"
    }
}
