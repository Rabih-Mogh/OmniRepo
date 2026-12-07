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

/** The day as a band from one Fajr to the next, which the app's first page draws. */
class DayBandTest {

    private val zone = ZoneId.of("Asia/Beirut")
    private val date = LocalDate.of(2026, 11, 25)
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)

    private fun at(hour: Int, minute: Int, settings: AlarmSettings = beirut, day: LocalDate = date): Pair<DayBand, ZonedDateTime> {
        val now = ZonedDateTime.of(day, LocalTime.of(hour, minute), zone)
        val state = assertNotNull(PrayerClock.at(now, settings.calcParams()!!))
        return assertNotNull(state.bandAt(now)) to now
    }

    @Test
    fun theBandRunsFromFajrToFajrWithTheFivePrayersInIt() {
        val (band, now) = at(15, 0)
        val today = PrayerTimeCalculator.compute(date, zone, beirut.calcParams()!!)
        val tomorrow = PrayerTimeCalculator.compute(date.plusDays(1), zone, beirut.calcParams()!!)
        assertEquals(today.fajr, band.start)
        assertEquals(tomorrow.fajr, band.end)
        assertEquals(
            listOf(PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA),
            band.segments.map { it.prayer },
        )
        val (fajr, dhuhr, asr, maghrib, isha) = band.segments
        // Fajr's time is over at sunrise, and nothing is on until Dhuhr; every other prayer runs to the next.
        assertEquals(today.sunrise, fajr.end)
        assertTrue(fajr.end.isBefore(dhuhr.start))
        assertEquals(asr.start, dhuhr.end)
        assertEquals(maghrib.start, asr.end)
        assertEquals(isha.start, maghrib.end)
        assertEquals(band.end, isha.end)
        assertTrue(band.segments.all { it.chosenEnd == null && it.kind == EndKind.TIME }, "no point is chosen inside any of them")
        // Three in the afternoon is in Asr, and that far along the band.
        assertTrue(!now.isBefore(asr.start) && now.isBefore(asr.end))
        assertTrue(band.share(now) > band.share(asr.start) && band.share(now) < band.share(asr.end))
        assertEquals(0f, band.share(band.start))
        assertEquals(1f, band.share(band.end))
        assertEquals(1f, band.share(band.end.plusHours(3)), "kept inside the band")
    }

    @Test
    fun aPointChosenInsideAsrOrIshaIsOnTheBand() {
        val school = beirut.copy(asrEnd = AsrEnd.SHADOW_TWICE, ishaEnd = IshaEnd.MIDNIGHT)
        val (band, _) = at(15, 0, school)
        val asr = band.segments.single { it.prayer == PrayerTime.ASR }
        val isha = band.segments.single { it.prayer == PrayerTime.ISHA }
        val chosen = assertNotNull(asr.chosenEnd)
        assertTrue(chosen.isAfter(asr.start) && chosen.isBefore(asr.end), "inside Asr's time, which still runs to Maghrib")
        assertEquals(EndKind.PREFERRED, asr.kind)
        assertEquals(EndKind.DISLIKED, isha.kind)
        assertTrue(assertNotNull(isha.chosenEnd).isBefore(isha.end))
        assertNull(band.segments.single { it.prayer == PrayerTime.DHUHR }.chosenEnd)
    }

    @Test
    fun beforeFajrTheBandIsStillTheDayBefores() {
        val (band, now) = at(2, 0)
        val yesterday = PrayerTimeCalculator.compute(date.minusDays(1), zone, beirut.calcParams()!!)
        val today = PrayerTimeCalculator.compute(date, zone, beirut.calcParams()!!)
        assertEquals(yesterday.fajr, band.start)
        assertEquals(today.fajr, band.end)
        assertTrue(now.isAfter(band.start) && now.isBefore(band.end))
        assertEquals(PrayerTime.ISHA, band.segments.last { !it.start.isAfter(now) }.prayer)
    }

    @Test
    fun theTimesUnderTheBandAreThePrayersStartsAndWhatTheCountRunsTo() {
        val (band, _) = at(15, 0)
        val (fajr, dhuhr, asr, maghrib, isha) = band.segments
        // Asr's count runs to Maghrib, which is one of the starts: five times, that one marked.
        val inAsr = band.times(maghrib.start)
        assertEquals(band.segments.map { it.start }, inAsr.map { it.at })
        assertEquals(band.segments.map { it.prayer }, inAsr.map { it.starts })
        assertEquals(listOf(PrayerTime.MAGHRIB), inAsr.filter { it.counted }.map { it.starts })
        // Fajr's runs to sunrise, which is no prayer's start: it is there as well, in its order.
        val inFajr = band.times(fajr.end)
        assertEquals(listOf(fajr.start, fajr.end, dhuhr.start, asr.start, maghrib.start, isha.start), inFajr.map { it.at })
        assertEquals(BandTime(fajr.end, starts = null, counted = true), inFajr[1])
        // Isha's runs to the next Fajr, the band's end.
        assertEquals(BandTime(band.end, starts = null, counted = true), band.times(band.end).last())
        // With nothing counted, or a moment off the band, the starts alone.
        assertEquals(5, band.times(null).size)
        assertTrue(band.times(band.end.plusHours(2)).none { it.counted })
    }

    @Test
    fun labelsAreSetUnderTheirPlacesAndOnesThatWouldCrowdAreMovedOrLeftOut() {
        fun place(wanted: List<Float>, kept: Set<Int> = emptySet(), width: Float = 300f) =
            BandLabels.place(width, wanted, wanted.map { 30f }, wanted.indices.map { it in kept }, gap = 4f, slack = 18f)
        assertEquals(listOf(0f, 90f, 130f, 170f), place(listOf(0f, 90f, 130f, 170f)), "with room each is at its place")
        assertEquals(listOf(0f, 90f, 124f, 158f), place(listOf(0f, 90f, 120f, 150f)), "moved along to stand clear of the one before")
        assertEquals(listOf(0f, 90f, null, 124f), place(listOf(0f, 90f, 100f, 110f)), "one that would move too far is left out, and the next has its room")
        assertEquals(listOf(0f, 270f), place(listOf(0f, 300f)), "the last is kept inside the band")
        assertEquals(listOf(0f, null), place(listOf(0f, 10f), width = 40f), "and left out where there is no room inside it")
        // The one the count runs to stays: a label in its way before it goes instead, and it may move as far as it takes.
        assertEquals(listOf(0f, null, 100f, 134f), place(listOf(0f, 90f, 100f, 130f), kept = setOf(2)))
        assertEquals(listOf(0f, 90f, 124f), place(listOf(0f, 90f, 115f), kept = setOf(2)), "but it moves along a little like any other")
        assertEquals(listOf(0f, 34f), place(listOf(0f, 5f), kept = setOf(0, 1)))
        assertEquals(listOf(null, 270f), place(listOf(260f, 300f), kept = setOf(1)))
    }
}
