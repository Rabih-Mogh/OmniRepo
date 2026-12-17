package app.fajralarm.core

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

data class PlannedAlarm(
    val triggerAt: ZonedDateTime,
    val times: DailyTimes,
)

object AlarmPlanner {

    /** Alarm time for the day of [times], or null if the anchor doesn't exist that day. */
    fun alarmTimeFor(settings: AlarmSettings, times: DailyTimes): ZonedDateTime? {
        val anchor = when (settings.anchor) {
            AlarmAnchor.FAJR -> times.fajr
            AlarmAnchor.SUNRISE -> times.sunrise
        } ?: return null
        return anchor.plusMinutes(settings.offsetMinutes.toLong())
    }

    /**
     * The next alarm strictly after [now] + [minLeadSeconds], looking up to two weeks
     * ahead. Each day is recalculated, so the alarm follows Fajr as it moves through
     * the year. Returns null if the alarm is off, no location is set, no days are
     * selected, or Fajr can't be determined (e.g. polar day).
     */
    fun nextAlarm(
        settings: AlarmSettings,
        now: ZonedDateTime,
        zone: ZoneId = now.zone,
        minLeadSeconds: Long = 60,
    ): PlannedAlarm? {
        if (!settings.enabled || settings.days.isEmpty()) return null
        val params = settings.calcParams() ?: return null
        val threshold = now.plusSeconds(minLeadSeconds)
        val startDate = now.withZoneSameInstant(zone).toLocalDate().minusDays(1)
        for (i in 0..14L) {
            val date = startDate.plusDays(i)
            if (date.dayOfWeek !in settings.days) continue
            val times = PrayerTimeCalculator.compute(date, zone, params)
            val at = alarmTimeFor(settings, times) ?: continue
            if (at.isAfter(threshold)) return PlannedAlarm(at, times)
        }
        return null
    }

    /** The first sunrise after [now], or null with no location set or where the sun doesn't rise. */
    fun nextSunrise(settings: AlarmSettings, now: ZonedDateTime, zone: ZoneId = now.zone): ZonedDateTime? {
        val params = settings.calcParams() ?: return null
        val today = now.withZoneSameInstant(zone).toLocalDate()
        for (i in -1..1L) {
            val sunrise = PrayerTimeCalculator.compute(today.plusDays(i), zone, params).sunrise ?: continue
            if (sunrise.isAfter(now)) return sunrise
        }
        return null
    }
}

/**
 * What keeps the alarm on. In the hours before Fajr it can't be turned off, since the one
 * turning it off then is the one it is about to wake; and an alarm that was turned off
 * comes back on by itself after a few days, so that it isn't left off by forgetting.
 */
object AlarmHold {

    /** From this long before Fajr, until the alarm has rung, it stays on. */
    const val HOURS_BEFORE_FAJR = 4L

    /** An alarm turned off is turned on again after this many days. */
    const val REARM_DAYS = 3L

    /**
     * The ringing the alarm is held on for at [now], or null while it is free to be
     * turned off. It is held from [HOURS_BEFORE_FAJR] before the Fajr of the day it next
     * rings on (before the ringing itself, where that is set earlier than Fajr) until it
     * has rung. An alarm that is off, or isn't due that morning, is not held.
     */
    fun heldFor(settings: AlarmSettings, now: ZonedDateTime, zone: ZoneId = now.zone): PlannedAlarm? {
        val planned = AlarmPlanner.nextAlarm(settings, now, zone, minLeadSeconds = 0) ?: return null
        val from = listOfNotNull(planned.times.fajr, planned.triggerAt).min().minusHours(HOURS_BEFORE_FAJR)
        return planned.takeIf { !now.isBefore(from) }
    }

    /**
     * [new] as it may be saved over [old] at [now]: while the alarm is held it stays on,
     * and the day it is about to ring on stays among its days. Anything else is as asked.
     */
    fun keep(old: AlarmSettings, new: AlarmSettings, now: ZonedDateTime, zone: ZoneId = now.zone): AlarmSettings {
        val day = heldFor(old, now, zone)?.times?.date?.dayOfWeek ?: return new
        if (new.enabled && day in new.days) return new
        return new.copy(enabled = true, days = new.days + day)
    }

    /** When an alarm turned off at [offSince] (epoch millis) comes back on. */
    fun rearmAt(offSince: Long): Long = offSince + java.time.Duration.ofDays(REARM_DAYS).toMillis()
}

/** A small arithmetic problem that must be solved to switch the alarm off. */
data class MathChallenge(val question: String, val answer: Int) {
    companion object {
        fun random(random: Random = Random.Default): MathChallenge {
            val a = random.nextInt(12, 60)
            val b = random.nextInt(12, 60)
            return if (random.nextBoolean()) {
                MathChallenge("$a + $b", a + b)
            } else {
                val c = random.nextInt(3, 10)
                MathChallenge("$a + $b × $c", a + b * c)
            }
        }
    }
}
