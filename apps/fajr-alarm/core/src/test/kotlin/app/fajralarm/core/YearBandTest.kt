package app.fajralarm.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The day's band over a year, which the app's year page draws. */
class YearBandTest {

    private val zone = ZoneId.of("Asia/Beirut")
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)
    private val params = beirut.calcParams()!!

    @Test
    fun aGregorianYearRunsFromJanuaryToDecember() {
        val year = YearBand.gregorian(2026)
        assertEquals(LocalDate.of(2026, 1, 1), year.start)
        assertEquals(365, year.days)
        assertEquals(LocalDate.of(2026, 12, 31), year.end)
        assertEquals((1..12).toList(), year.months.map { it.number })
        assertEquals(LocalDate.of(2026, 12, 1), year.months.last().start)
        assertEquals(366, YearBand.gregorian(2028).days)
        assertTrue(LocalDate.of(2026, 6, 1) in year && LocalDate.of(2027, 1, 1) !in year)
        assertEquals(31, year.indexOf(LocalDate.of(2026, 2, 1)))
        assertEquals(364, year.indexOf(LocalDate.of(2027, 3, 1)), "kept inside the year")
    }

    @Test
    fun aHijriYearRunsFromMuharramToDhuAlHijjah() {
        val year = YearBand.hijri(1448)
        // 25 November 2026 is 15 Jumada al-Akhirah 1448, the sixth month.
        val day = LocalDate.of(2026, 11, 25)
        assertTrue(day in year)
        assertEquals(1448, YearBand.hijriYearOf(day))
        assertEquals(6, year.months.last { !it.start.isAfter(day) }.number)
        assertEquals(1, HijrahDate.from(year.start).get(ChronoField.DAY_OF_YEAR))
        assertTrue(year.days in 354..355)
        assertEquals(YearBand.hijri(1449).start, year.end.plusDays(1), "the next year starts the day after")
        assertEquals(12, year.months.size)
        assertTrue(year.months.zipWithNext().all { (a, b) -> java.time.temporal.ChronoUnit.DAYS.between(a.start, b.start) in 29..30 })
        // A country a day behind the calculated calendar has each date a day later.
        val behind = YearBand.hijri(1448, adjustDays = -1)
        assertEquals(year.start.plusDays(1), behind.start)
        assertEquals(1447, YearBand.hijriYearOf(year.start, adjustDays = -1))
        assertTrue(1448 in YearBand.HIJRI_YEARS)
        // Every year that can be stepped to has a first day and a next year after it.
        assertNotNull(YearBand.hijri(YearBand.HIJRI_YEARS.first))
        assertNotNull(YearBand.hijri(YearBand.HIJRI_YEARS.last))
    }

    @Test
    fun eachDayHasItsTimesByTheClockOnTheWall() {
        val date = LocalDate.of(2026, 11, 25)
        val day = assertNotNull(YearBand.day(date, zone, params))
        val times = PrayerTimeCalculator.compute(date, zone, params)
        fun minutes(of: java.time.ZonedDateTime?) = of!!.toLocalTime().toSecondOfDay() / 60f
        assertEquals(minutes(times.fajr), day.fajr)
        assertEquals(minutes(times.sunrise), day.sunrise)
        assertEquals(minutes(times.dhuhr), day.dhuhr)
        assertEquals(minutes(times.asr), day.asr)
        assertEquals(minutes(times.maghrib), day.maghrib)
        assertEquals(minutes(times.isha), day.isha)
        assertTrue(day.fajr < day.sunrise && day.sunrise < day.dhuhr && day.dhuhr < day.asr && day.asr < day.maghrib && day.maghrib < day.isha)
        assertTrue(day.sunset <= day.maghrib)
        assertNull(day.asrChosen)
        assertNull(day.ishaChosen)
        // The optional times are on the row too; the middle and the last third of the night that follows can be past twelve.
        assertEquals(minutes(times.imsak), day.imsak)
        assertEquals(minutes(times.duha), day.duha)
        assertEquals(day.dhuhr - 10f, day.duhaEnd)
        assertEquals(minutes(times.midnight), day.midnight)
        assertEquals(1440f + minutes(times.lastThird), day.lastThird)

        val year = YearBand.gregorian(2026)
        val rows = YearBand.days(year, zone, params)
        assertEquals(365, rows.size)
        assertEquals(day, rows[year.indexOf(date)])
        // The days are longest in June and shortest in December.
        fun daylight(month: Int, dayOfMonth: Int) = rows[year.indexOf(LocalDate.of(2026, month, dayOfMonth))]!!.let { it.sunset - it.sunrise }
        assertTrue(daylight(6, 21) > daylight(3, 21) && daylight(3, 21) > daylight(12, 21))
        // The clocks go forward on 29 March 2026 in Lebanon: Dhuhr is an hour later on the clock, near enough.
        val before = rows[year.indexOf(LocalDate.of(2026, 3, 28))]!!.dhuhr
        val after = rows[year.indexOf(LocalDate.of(2026, 3, 29))]!!.dhuhr
        assertEquals(60f, after - before, 2f)
    }

    @Test
    fun aPointChosenInsideAsrOrIshaIsOnTheRow() {
        val school = beirut.copy(asrEnd = AsrEnd.SHADOW_TWICE, ishaEnd = IshaEnd.MIDNIGHT).calcParams()!!
        val day = assertNotNull(YearBand.day(LocalDate.of(2026, 11, 25), zone, school))
        val asr = assertNotNull(day.asrChosen)
        assertTrue(asr > day.asr && asr < day.maghrib)
        val isha = assertNotNull(day.ishaChosen)
        assertTrue(isha > day.isha && isha < 1440 + day.fajr, "the middle of the night, before the next Fajr")
    }

    @Test
    fun aDayWithNoTimesHasNoRow() {
        val tromso = AlarmSettings(latitude = 69.65, longitude = 18.96).calcParams()!!
        val oslo = ZoneId.of("Europe/Oslo")
        assertNull(YearBand.day(LocalDate.of(2026, 6, 21), oslo, tromso), "the sun doesn't set")
        assertNotNull(YearBand.day(LocalDate.of(2026, 3, 21), oslo, tromso))
        val rows = YearBand.days(YearBand.gregorian(2026), oslo, tromso)
        assertTrue(rows.any { it == null } && rows.any { it != null })
    }
}
