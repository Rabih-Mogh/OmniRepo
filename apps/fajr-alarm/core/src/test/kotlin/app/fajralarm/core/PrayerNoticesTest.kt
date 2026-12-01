package app.fajralarm.core

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrayerNoticesTest {

    private val zone = ZoneId.of("Asia/Beirut")
    private val date = LocalDate.of(2026, 11, 25)
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)

    /** The notices [settings] ask for, from [hour]:[minute] on that day to the end of it. */
    private fun rest(hour: Int, minute: Int, settings: AlarmSettings): List<PrayerNotice> {
        val now = ZonedDateTime.of(date, LocalTime.of(hour, minute), zone)
        val state = assertNotNull(PrayerClock.at(now, settings.calcParams()!!))
        return PrayerNotices.all(state, settings).filter { it.at.isAfter(now) && it.at.toLocalDate() == date }
    }

    private fun List<PrayerNotice>.said() = map { it.moment.prayer to it.kind }

    @Test
    fun aBellIsForTheArrivalUnlessToldOtherwise() {
        val notices = rest(12, 0, beirut.copy(alerts = mapOf(PrayerTime.ASR to PrayerAlert(), PrayerTime.MAGHRIB to PrayerAlert())))
        assertEquals(listOf(PrayerTime.ASR to NoticeKind.START, PrayerTime.MAGHRIB to NoticeKind.START), notices.said())
        assertTrue(notices.all { it.at == it.moment.at && it.target == it.at })
        assertTrue(rest(12, 0, beirut).isEmpty(), "nothing with no bell on")
    }

    @Test
    fun aTimeCanBeAnnouncedBeforeItStartsAndBeforeItEnds() {
        val asr = PrayerAlert(before = true, ending = true)
        val settings = beirut.copy(alerts = mapOf(PrayerTime.ASR to asr), alertBeforeMinutes = 10, alertEndingMinutes = 15)
        val notices = rest(12, 0, settings)
        assertEquals(listOf(NoticeKind.BEFORE, NoticeKind.START, NoticeKind.ENDING), notices.map { it.kind })
        val (before, start, ending) = notices
        val today = PrayerTimeCalculator.compute(date, zone, settings.calcParams()!!)
        assertEquals(today.asr, start.at)
        assertEquals(Duration.ofMinutes(10), Duration.between(before.at, start.at))
        assertEquals(today.asr, before.target)
        // Asr's time runs to Maghrib; the reminder counts down to that.
        assertEquals(today.maghrib, ending.target)
        assertEquals(Duration.ofMinutes(15), Duration.between(ending.at, ending.target))
        assertEquals(EndKind.TIME, ending.ends, "the end of Asr's time itself")

        // The lead times are the settings', not fixed.
        val longer = rest(12, 0, settings.copy(alertBeforeMinutes = 30, alertEndingMinutes = 45))
        assertEquals(Duration.ofMinutes(30), Duration.between(longer[0].at, longer[1].at))
        assertEquals(Duration.ofMinutes(45), Duration.between(longer[2].at, longer[2].target))

        // Where a school ends Asr sooner, the reminder is before that end.
        val yellows = rest(12, 0, settings.copy(asrEnd = AsrEnd.SUN_YELLOWS)).last()
        assertEquals(NoticeKind.ENDING, yellows.kind)
        assertEquals(today.sunset!!.minusMinutes(PrayerClock.ASR_YELLOW_BEFORE_SUNSET_MINUTES), yellows.target)
        assertEquals(EndKind.DISLIKED, yellows.ends, "and it is where delaying becomes disliked, not the end of Asr")
        assertEquals(
            EndKind.PREFERRED, rest(12, 0, settings.copy(asrEnd = AsrEnd.SUN_YELLOWS_PREFERRED)).last().ends,
            "or the end of the preferred time, for the choice that says so",
        )

        // Any of the three can be had alone.
        assertEquals(
            listOf(PrayerTime.ASR to NoticeKind.ENDING),
            rest(12, 0, settings.copy(alerts = mapOf(PrayerTime.ASR to PrayerAlert(atStart = false, ending = true)))).said(),
        )
    }

    @Test
    fun fajrsStartIsTheAlarmsButItHasTheReminders() {
        // A bell on Fajr never announces its start.
        assertNull(PrayerAlert().forTime(PrayerTime.FAJR))
        val fajr = PrayerAlert(fullScreen = true, before = true, ending = true)
        assertEquals(PrayerAlert(atStart = false, before = true, ending = true), fajr.forTime(PrayerTime.FAJR))
        val notices = rest(0, 30, beirut.copy(alerts = mapOf(PrayerTime.FAJR to fajr)))
        assertEquals(listOf(PrayerTime.FAJR to NoticeKind.BEFORE, PrayerTime.FAJR to NoticeKind.ENDING), notices.said())
        val today = PrayerTimeCalculator.compute(date, zone, beirut.calcParams()!!)
        assertEquals(today.sunrise, notices.last().target, "Fajr runs out at sunrise")
    }

    @Test
    fun aMomentHasNoEndToBeRemindedOf() {
        val both = PrayerAlert(before = true, ending = true)
        assertEquals(PrayerAlert(before = true), both.forTime(PrayerTime.SUNRISE))
        assertEquals(both, both.forTime(PrayerTime.DUHA))
        assertNull(PrayerAlert(atStart = false, ending = true).forTime(PrayerTime.MIDNIGHT))
        val notices = rest(5, 0, beirut.copy(alerts = mapOf(PrayerTime.SUNRISE to both, PrayerTime.DUHA to both)))
        assertEquals(
            listOf(
                PrayerTime.SUNRISE to NoticeKind.BEFORE, PrayerTime.SUNRISE to NoticeKind.START,
                PrayerTime.DUHA to NoticeKind.BEFORE, PrayerTime.DUHA to NoticeKind.START, PrayerTime.DUHA to NoticeKind.ENDING,
            ),
            notices.said(),
        )
    }

    @Test
    fun oneBellSetsEveryTime() {
        val all = PrayerAlert(fullScreen = true, sound = AlertSound.VIBRATE, before = true, ending = true)
        val alerts = PrayerTime.values().mapNotNull { time -> all.forTime(time)?.let { time to it } }.toMap()
        assertEquals(PrayerTime.values().toSet(), alerts.keys)
        assertEquals(all, alerts[PrayerTime.DHUHR])
        assertEquals(all.copy(ending = false), alerts[PrayerTime.IMSAK])
        assertEquals(all.copy(atStart = false, fullScreen = false), alerts[PrayerTime.FAJR])
    }
}
