package app.fajralarm.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The day as a strip from midnight to midnight, which the first page, the widgets and the year page draw. */
class DayStripTest {

    private val zone = ZoneId.of("Asia/Beirut")
    private val date = LocalDate.of(2026, 11, 25)
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)
    private val all = PrayerTime.values().toSet()

    private fun strip(shown: Set<PrayerTime> = DayStrip.DEFAULT_TIMES, settings: AlarmSettings = beirut, day: LocalDate = date): DayStrip =
        assertNotNull(DayStrip.at(ZonedDateTime.of(day, LocalTime.NOON, zone), settings.calcParams()!!, shown))

    private fun row(day: LocalDate = date, settings: AlarmSettings = beirut) = assertNotNull(YearBand.day(day, zone, settings.calcParams()!!))

    @Test
    fun theStripIsTheWholeDayWithTheFivePrayersWhereTheyAreOnTheClock() {
        val strip = strip()
        val today = row()
        val yesterday = row(date.minusDays(1))
        assertEquals(date, strip.date)
        assertEquals(
            listOf(PrayerTime.ISHA, PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA),
            strip.pieces.map { it.prayer },
        )
        val (night, fajr, dhuhr, asr, maghrib) = strip.pieces
        val isha = strip.pieces.last()
        // The night before Fajr is the evening before's Isha, cut at midnight: it has no start in this day.
        assertEquals(0f, night.from)
        assertEquals(today.fajr, night.to)
        assertTrue(!night.starts && night.ends)
        // Each prayer is as long as its time, at its own minutes of the day.
        assertEquals(today.fajr to today.sunrise, fajr.from to fajr.to)
        assertEquals(today.dhuhr to today.asr, dhuhr.from to dhuhr.to)
        assertEquals(today.asr to today.maghrib, asr.from to asr.to)
        assertEquals(today.maghrib to today.isha, maghrib.from to maghrib.to)
        // The evening's Isha runs off the end of the day, towards tomorrow's Fajr.
        assertEquals(today.isha to DayStrip.DAY, isha.from to isha.to)
        assertTrue(isha.starts && !isha.ends)
        assertTrue(strip.pieces.all { it.shape == StripShape.LENGTH && it.chosen == null })
        assertTrue(strip.marks.isEmpty())
        // Nothing is on from sunrise to Dhuhr.
        assertEquals(StripSpan(today.sunrise, today.dhuhr), strip.morning)
        // Three in the afternoon is in Asr, two at night in Isha.
        assertEquals(asr, strip.lengthAt(15 * 60f))
        assertEquals(night, strip.lengthAt(2 * 60f))
        assertNull(strip.lengthAt(9 * 60f))
        assertEquals(15 * 60f, strip.minutes(ZonedDateTime.of(date, LocalTime.of(15, 0), zone)))
        assertEquals(DayStrip.DAY + 60f, strip.minutes(ZonedDateTime.of(date.plusDays(1), LocalTime.of(1, 0), zone)))
        assertTrue(yesterday.isha < DayStrip.DAY, "the evening before's Isha started before midnight")
    }

    @Test
    fun aTimeTakenOffLeavesItsPlaceEmptyAndOneAddedIsDrawnAsWhatItIs() {
        val today = row()
        val yesterday = row(date.minusDays(1))
        val few = strip(setOf(PrayerTime.DHUHR, PrayerTime.MAGHRIB))
        assertEquals(listOf(PrayerTime.DHUHR, PrayerTime.MAGHRIB), few.pieces.map { it.prayer })
        assertEquals(today.dhuhr, few.pieces.first().from, "Dhuhr hasn't moved")

        val every = strip(all)
        val duha = every.pieces.single { it.prayer == PrayerTime.DUHA }
        assertEquals(StripShape.OUTLINE, duha.shape)
        assertEquals(today.duha to today.dhuhr - PrayerClock.DUHA_BEFORE_DHUHR_MINUTES, duha.from to duha.to)
        assertNull(every.morning, "Duha is drawn in the morning")
        // The last third of the night that ends this morning is a line inside the night, up to Fajr.
        val third = every.pieces.single { it.prayer == PrayerTime.LAST_THIRD }
        assertEquals(StripShape.INNER, third.shape)
        assertEquals(yesterday.lastThird!! - DayStrip.DAY, third.from)
        assertEquals(today.fajr, third.to)
        assertTrue(third.from > 0f && third.starts)
        // Imsak, sunrise and midnight are moments.
        assertEquals(listOf(PrayerTime.IMSAK, PrayerTime.SUNRISE, PrayerTime.MIDNIGHT), every.marks.map { it.prayer })
        assertEquals(listOf(today.imsak, today.sunrise, today.midnight), every.marks.map { it.at })
        assertTrue(every.marks.last().at > today.isha, "this night's middle is before twelve, so it is on this day's strip")
        assertEquals(StripShape.MARK, PrayerTime.SUNRISE.stripShape)
        assertEquals(DayStrip.DEFAULT_TIMES, PrayerTime.values().filter { it.stripShape == StripShape.LENGTH }.toSet())
    }

    @Test
    fun aPointChosenInsideAsrOrIshaIsOnTheStrip() {
        val school = beirut.copy(asrEnd = AsrEnd.SHADOW_TWICE, ishaEnd = IshaEnd.MIDNIGHT)
        val strip = strip(settings = school)
        val today = row(settings = school)
        val asr = strip.pieces.single { it.prayer == PrayerTime.ASR }
        assertEquals(today.asrChosen, asr.chosen)
        assertTrue(asr.chosen!! > asr.from && asr.chosen!! < asr.to)
        // The middle of this night is before twelve: the evening's Isha has it inside, and the whole
        // of what is left of last night comes after last night's.
        val (night, evening) = strip.pieces.filter { it.prayer == PrayerTime.ISHA }
        assertEquals(today.ishaChosen, evening.chosen)
        assertEquals(0f, night.chosen)
        assertNull(strip.pieces.single { it.prayer == PrayerTime.DHUHR }.chosen)
    }

    @Test
    fun withoutTheDaysOnEitherSideTheDaysOwnTimesStandIn() {
        val today = row()
        val alone = DayStrip.of(today, before = null, after = null, shown = all)
        val whole = strip(all)
        assertEquals(whole.pieces.map { it.prayer }, alone.pieces.map { it.prayer })
        alone.pieces.zip(whole.pieces).forEach { (a, b) ->
            assertEquals(b.from, a.from, 3f)
            assertEquals(b.to, a.to, 3f)
        }
    }

    @Test
    fun theTimesUnderTheStripAreTheStartsAndWhatTheCountRunsTo() {
        val strip = strip()
        val today = row()
        val starts = listOf(today.fajr, today.dhuhr, today.asr, today.maghrib, today.isha)
        // Asr's count runs to Maghrib, which is one of the starts: five times, that one marked. The night has no start here.
        val inAsr = strip.times(today.maghrib)
        assertEquals(starts, inAsr.map { it.at })
        assertEquals(DayStrip.DEFAULT_TIMES.toList(), inAsr.map { it.starts })
        assertEquals(listOf(PrayerTime.MAGHRIB), inAsr.filter { it.counted }.map { it.starts })
        // Fajr's runs to sunrise, which is no time's start here: it is there as well, in its order.
        val inFajr = strip.times(today.sunrise)
        assertEquals(listOf(today.fajr, today.sunrise) + starts.drop(1), inFajr.map { it.at })
        assertEquals(StripTime(today.sunrise, starts = null, mark = false, counted = true), inFajr[1])
        // With sunrise on the strip it is that mark that is counted to, once.
        val withSunrise = strip(DayStrip.DEFAULT_TIMES + PrayerTime.SUNRISE).times(today.sunrise)
        assertEquals(StripTime(today.sunrise, PrayerTime.SUNRISE, mark = true, counted = true), withSunrise[1])
        assertEquals(6, withSunrise.size)
        // Isha's runs to tomorrow's Fajr, which is off the day; so is anything before it.
        assertTrue(strip.times(DayStrip.DAY + 300f).none { it.counted })
        assertTrue(strip.times(-10f).none { it.counted })
        assertEquals(5, strip.times(null).size)
    }

    @Test
    fun thingsAreSetOutInRowsAtTheirOwnPlacesAndNoneIsMovedAlong() {
        fun place(wanted: List<Float>, rank: List<Int> = wanted.map { 1 }, rows: Int = 2, width: Float = 300f) =
            StripRows.place(width, wanted, wanted.map { 30f }, rank, rows, gap = 4f)
        fun at(row: Int, start: Float) = StripRows.Place(row, start)
        assertEquals(listOf(at(0, 0f), at(0, 90f), at(0, 130f)), place(listOf(0f, 90f, 130f)), "with room each is at its place in the first row")
        assertEquals(listOf(at(0, 0f), at(0, 90f), at(1, 120f), at(0, 150f)), place(listOf(0f, 90f, 120f, 150f)), "one that would touch goes in the next row")
        assertEquals(listOf(at(0, 90f), at(1, 100f), null), place(listOf(90f, 100f, 110f)), "and is left out where it is clear in neither")
        assertEquals(listOf(at(0, 90f), null), place(listOf(90f, 100f), rows = 1))
        assertEquals(listOf(at(0, 0f), at(0, 270f)), place(listOf(0f, 300f)), "the last is kept inside the strip")
        assertEquals(listOf(null), place(listOf(0f), width = 20f), "and left out where it is wider than the strip")
        // One that matters more has its place first, whatever comes before it along the strip.
        assertEquals(listOf(at(1, 90f), at(0, 100f)), place(listOf(90f, 100f), rank = listOf(1, 0)))
        assertEquals(listOf(null, at(0, 100f)), place(listOf(90f, 100f), rank = listOf(1, 0), rows = 1))
    }
}
