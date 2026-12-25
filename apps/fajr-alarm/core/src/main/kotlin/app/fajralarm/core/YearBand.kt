package app.fajralarm.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

/**
 * One day's times on that day's own clock, in minutes after its midnight: a row of the
 * year's chart, and what the day's strip is laid out from. [sunrise] is where Fajr's time
 * is over and [sunset] the sun's own setting, whatever the method does with Maghrib.
 * [asrChosen] and [ishaChosen] are the points the settings count down to inside Asr's and
 * Isha's time, where there are any; Isha's, like [isha] itself in a far northern summer,
 * can be past 1440, in the next day. [midnight] and [lastThird] are of the night that
 * follows the day, so they are usually past 1440 too. [imsak] and [duha] are the day's own.
 */
data class YearDay(
    val date: LocalDate,
    val fajr: Float,
    val sunrise: Float,
    val dhuhr: Float,
    val asr: Float,
    val maghrib: Float,
    val isha: Float,
    val sunset: Float,
    val asrChosen: Float? = null,
    val ishaChosen: Float? = null,
    val imsak: Float? = null,
    val duha: Float? = null,
    val midnight: Float? = null,
    val lastThird: Float? = null,
) {
    /** Where Duha's time is over: shortly before Dhuhr. Null where the day has no Duha, or none that lasts. */
    val duhaEnd: Float?
        get() = duha?.let { start -> (dhuhr - PrayerClock.DUHA_BEFORE_DHUHR_MINUTES).takeIf { it > start } }
}

/** A month of a [YearSpan]: its number from 1 and the day it starts. */
data class YearMonth(val number: Int, val start: LocalDate)

/** A year of one calendar as the days it covers: its number, its first day, how many days, and its months. */
data class YearSpan(val year: Int, val start: LocalDate, val days: Int, val months: List<YearMonth>) {
    val end: LocalDate get() = start.plusDays(days - 1L)

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    /** Which of its days [date] is, from 0, kept inside the year. */
    fun indexOf(date: LocalDate): Int = ChronoUnit.DAYS.between(start, date).toInt().coerceIn(0, days - 1)
}

/** The day's band over a whole year: a row for each day, which the app's year page draws. */
object YearBand {

    /** The Hijri years the Umm al-Qura calendar has, with a year to spare at each end. */
    val HIJRI_YEARS: IntRange = run {
        val range = HijrahChronology.INSTANCE.range(ChronoField.YEAR)
        (range.minimum.toInt() + 1)..(range.maximum.toInt() - 1)
    }

    /** January to December of [year]. */
    fun gregorian(year: Int): YearSpan {
        val start = LocalDate.of(year, 1, 1)
        return YearSpan(year, start, start.lengthOfYear(), (1..12).map { YearMonth(it, LocalDate.of(year, it, 1)) })
    }

    /**
     * Muharram to Dhu al-Hijjah of the Hijri [year], by the Umm al-Qura calendar.
     * [adjustDays] is the settings' correction for a country that goes by sighting the
     * moon: with it a Hijri date falls that many days earlier.
     */
    fun hijri(year: Int, adjustDays: Int = 0): YearSpan {
        fun firstOf(y: Int, month: Int) = LocalDate.from(HijrahDate.of(y, month, 1)).minusDays(adjustDays.toLong())
        val start = firstOf(year, 1)
        return YearSpan(
            year, start, ChronoUnit.DAYS.between(start, firstOf(year + 1, 1)).toInt(),
            (1..12).map { YearMonth(it, firstOf(year, it)) },
        )
    }

    /** The Hijri year [date] is in, with the same correction as [hijri]. */
    fun hijriYearOf(date: LocalDate, adjustDays: Int = 0): Int =
        HijrahDate.from(date.plusDays(adjustDays.toLong())).get(ChronoField.YEAR)

    /** A row for each day of [span] in [zone]; null for a day that has no times, as in a polar summer or winter. */
    fun days(span: YearSpan, zone: ZoneId, params: PrayerCalcParams): List<YearDay?> =
        (0 until span.days).map { day(span.start.plusDays(it.toLong()), zone, params) }

    /** The row for [date], or null where the day has no times. */
    fun day(date: LocalDate, zone: ZoneId, params: PrayerCalcParams): YearDay? {
        val times = PrayerTimeCalculator.compute(date, zone, params)
        // By the clock on the wall, so a day the clocks change still reads as its own times.
        fun ZonedDateTime.minutes(): Float =
            ChronoUnit.DAYS.between(date, toLocalDate()) * 1440f + toLocalTime().toSecondOfDay() / 60f
        val fajr = times.fajr ?: return null
        val sunrise = times.sunrise ?: return null
        val dhuhr = times.dhuhr ?: return null
        val asr = times.asr ?: return null
        val maghrib = times.maghrib ?: return null
        val isha = times.isha ?: return null
        val asrChosen = when (params.asrEnd) {
            AsrEnd.MAGHRIB -> null
            AsrEnd.SHADOW_TWICE -> times.asrShadowTwice
            AsrEnd.SUN_YELLOWS, AsrEnd.SUN_YELLOWS_PREFERRED ->
                times.sunset?.minusMinutes(PrayerClock.ASR_YELLOW_BEFORE_SUNSET_MINUTES)
        }?.takeIf { it.isAfter(asr) && it.isBefore(maghrib) }
        val ishaChosen = when (params.ishaEnd) {
            IshaEnd.FAJR -> null
            IshaEnd.MIDNIGHT, IshaEnd.MIDNIGHT_PREFERRED, IshaEnd.MIDNIGHT_END -> times.midnight
            IshaEnd.FIRST_THIRD, IshaEnd.FIRST_THIRD_RECOMMENDED -> times.firstThird
        }?.takeIf { it.isAfter(isha) }
        return YearDay(
            date, fajr.minutes(), sunrise.minutes(), dhuhr.minutes(), asr.minutes(), maghrib.minutes(), isha.minutes(),
            sunset = (times.sunset ?: maghrib).minutes(),
            asrChosen = asrChosen?.minutes(), ishaChosen = ishaChosen?.minutes(),
            imsak = times.imsak?.minutes(), duha = times.duha?.minutes(),
            midnight = times.midnight?.minutes(), lastThird = times.lastThird?.minutes(),
        )
    }
}
