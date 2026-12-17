package app.fajralarm.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrayerTimeCalculatorTest {

    private fun assertNear(expected: LocalTime, actual: ZonedDateTime?, toleranceMin: Long = 2) {
        assertNotNull(actual)
        val diff = Duration.between(expected, actual.toLocalTime()).abs().toMinutes()
        assertTrue(diff <= toleranceMin, "expected ~$expected but was ${actual.toLocalTime()}")
    }

    @Test
    fun julianDayOfJ2000() {
        assertEquals(2451544.5, PrayerTimeCalculator.julianDay(LocalDate.of(2000, 1, 1)))
    }

    @Test
    fun londonSummerSolsticeSunriseAndHighLatitudeFajr() {
        val zone = ZoneId.of("Europe/London")
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 6, 21), zone,
            PrayerCalcParams(51.5074, -0.1278, 18.0, HighLatitudeRule.ANGLE_BASED),
        )
        assertNear(LocalTime.of(4, 43), t.sunrise)
        // The sun never reaches 18° below the horizon, so the high-latitude rule applies.
        val fajr = assertNotNull(t.fajr)
        assertTrue(fajr.isBefore(t.sunrise))
        assertTrue(fajr.toLocalTime().isAfter(LocalTime.of(1, 30)), "fajr=$fajr")
    }

    @Test
    fun londonWithoutHighLatitudeRuleHasNoFajrInMidsummer() {
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 6, 21), ZoneId.of("Europe/London"),
            PrayerCalcParams(51.5074, -0.1278, 18.0, HighLatitudeRule.NONE),
        )
        assertNull(t.fajr)
        assertNotNull(t.sunrise)
    }

    @Test
    fun newYorkEquinox() {
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 3, 20), ZoneId.of("America/New_York"),
            PrayerCalcParams(40.7128, -74.0060, 15.0),
        )
        // Reference values cross-checked against the independent `astral` library.
        assertNear(LocalTime.of(6, 59), t.sunrise)
        assertNear(LocalTime.of(5, 43), t.fajr)
    }

    @Test
    fun makkahWinter() {
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 1, 15), ZoneId.of("Asia/Riyadh"),
            PrayerCalcParams(21.4225, 39.8262, 18.5),
        )
        assertNear(LocalTime.of(7, 1), t.sunrise)
        assertNear(LocalTime.of(5, 40), t.fajr)
    }

    @Test
    fun sydneyEasternLongitude() {
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 12, 21), ZoneId.of("Australia/Sydney"),
            PrayerCalcParams(-33.8688, 151.2093, 18.0),
        )
        assertNear(LocalTime.of(5, 41), t.sunrise)
        assertNear(LocalTime.of(3, 56), t.fajr)
        assertEquals(LocalDate.of(2024, 12, 21), t.fajr?.toLocalDate())
    }

    @Test
    fun dateLineZoneStaysOnRequestedDay() {
        val date = LocalDate.of(2024, 5, 1)
        val t = PrayerTimeCalculator.compute(
            date, ZoneId.of("Pacific/Kiritimati"),
            PrayerCalcParams(1.87, -157.4, 18.0),
        )
        assertEquals(date, t.fajr?.toLocalDate())
        assertEquals(date, t.sunrise?.toLocalDate())
    }

    @Test
    fun polarDayHasNoTimes() {
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 6, 21), ZoneId.of("Europe/Oslo"),
            PrayerCalcParams(69.6492, 18.9553, 18.0),
        )
        assertNull(t.sunrise)
        assertNull(t.fajr)
    }

    @Test
    fun fajrAdjustmentIsApplied() {
        val base = PrayerCalcParams(21.4225, 39.8262, 18.5)
        val date = LocalDate.of(2024, 1, 15)
        val zone = ZoneId.of("Asia/Riyadh")
        val a = PrayerTimeCalculator.compute(date, zone, base).fajr!!
        val b = PrayerTimeCalculator.compute(date, zone, base.copy(fajrAdjustMinutes = 3)).fajr!!
        assertEquals(3, Duration.between(a, b).toMinutes())
    }

    // The five prayers below are checked against NOAA's solar equations, worked separately.

    @Test
    fun makkahAllFivePrayers() {
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 1, 15), ZoneId.of("Asia/Riyadh"),
            AlarmSettings(method = CalculationMethod.UMM_AL_QURA, latitude = 21.4225, longitude = 39.8262).calcParams()!!,
        )
        assertNear(LocalTime.of(12, 29), t.dhuhr)
        assertNear(LocalTime.of(15, 36), t.asr)
        assertNear(LocalTime.of(17, 58), t.maghrib)
        // Umm al-Qura puts Isha 90 minutes after Maghrib.
        assertEquals(90, Duration.between(t.maghrib, t.isha).toMinutes())
    }

    @Test
    fun darAlFatwaMatchesTheOfficialBeirutTimes() {
        // Dar al-Fatwa's published times for Beirut on 25 Nov 2026, to the minute.
        val t = PrayerTimeCalculator.compute(
            LocalDate.of(2026, 11, 25), ZoneId.of("Asia/Beirut"),
            AlarmSettings(method = CalculationMethod.DAR_AL_FATWA_LEBANON, latitude = 33.8938, longitude = 35.5018).calcParams()!!,
        )
        fun minute(at: ZonedDateTime?) = at!!.toLocalTime().truncatedTo(ChronoUnit.MINUTES)
        assertEquals(LocalTime.of(4, 43), minute(t.fajr))
        assertEquals(LocalTime.of(6, 19), minute(t.sunrise))
        assertEquals(LocalTime.of(11, 24), minute(t.dhuhr))
        assertEquals(LocalTime.of(14, 11), minute(t.asr))
        assertEquals(LocalTime.of(16, 35), minute(t.maghrib))
        assertEquals(LocalTime.of(17, 56), minute(t.isha))
    }

    @Test
    fun everyPrayerCanBeAdjustedByMinutes() {
        val zone = ZoneId.of("Asia/Beirut")
        val date = LocalDate.of(2026, 11, 25)
        val plain = AlarmSettings(latitude = 33.8938, longitude = 35.5018)
        val moved = plain.copy(
            fajrAdjustMinutes = 2,
            adjustMinutes = mapOf(PrayerTime.DHUHR to 3, PrayerTime.ASR to -1, PrayerTime.MAGHRIB to 4, PrayerTime.ISHA to -2),
        )
        val a = PrayerTimeCalculator.compute(date, zone, plain.calcParams()!!)
        val b = PrayerTimeCalculator.compute(date, zone, moved.calcParams()!!)
        // Imsak moves with Fajr; sunrise and Duha stay.
        assertEquals(
            listOf(2L, 2L, 0L, 0L, 3L, -1L, 4L, -2L),
            a.moments().zip(b.moments()).take(8).map { (x, y) -> Duration.between(x.at, y.at).toMinutes() },
        )

        // Your minutes go on top of the method's own.
        val official = plain.copy(method = CalculationMethod.DAR_AL_FATWA_LEBANON)
        val nudged = official.copy(adjustMinutes = mapOf(PrayerTime.MAGHRIB to -2))
        assertEquals(
            -2,
            Duration.between(
                PrayerTimeCalculator.compute(date, zone, official.calcParams()!!).maghrib,
                PrayerTimeCalculator.compute(date, zone, nudged.calcParams()!!).maghrib,
            ).toMinutes(),
        )
    }

    @Test
    fun hanafiAsrIsLater() {
        val params = PrayerCalcParams(21.4225, 39.8262, 18.5, asrRule = AsrRule.HANAFI)
        val t = PrayerTimeCalculator.compute(LocalDate.of(2024, 1, 15), ZoneId.of("Asia/Riyadh"), params)
        assertNear(LocalTime.of(16, 22), t.asr)
    }

    @Test
    fun newYorkAndSydneyByAngle() {
        val ny = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 3, 20), ZoneId.of("America/New_York"),
            PrayerCalcParams(40.7128, -74.0060, 15.0, ishaAngle = 15.0),
        )
        assertNear(LocalTime.of(13, 4), ny.dhuhr)
        assertNear(LocalTime.of(16, 29), ny.asr)
        assertNear(LocalTime.of(19, 9), ny.maghrib)
        assertNear(LocalTime.of(20, 24), ny.isha)

        val sydney = PrayerTimeCalculator.compute(
            LocalDate.of(2024, 12, 21), ZoneId.of("Australia/Sydney"),
            PrayerCalcParams(-33.8688, 151.2093, 18.0, ishaAngle = 17.0),
        )
        assertNear(LocalTime.of(12, 53), sydney.dhuhr)
        assertNear(LocalTime.of(16, 38), sydney.asr)
        assertNear(LocalTime.of(20, 6), sydney.maghrib)
        assertNear(LocalTime.of(21, 43), sydney.isha)
    }

    @Test
    fun tehranMaghribComesAfterSunset() {
        val date = LocalDate.of(2024, 3, 20)
        val zone = ZoneId.of("Asia/Tehran")
        val atSunset = PrayerTimeCalculator.compute(date, zone, PrayerCalcParams(35.6892, 51.3890, 17.7, ishaAngle = 14.0))
        val tehran = PrayerTimeCalculator.compute(
            date, zone, PrayerCalcParams(35.6892, 51.3890, 17.7, ishaAngle = 14.0, maghribAngle = 4.5),
        )
        val later = Duration.between(atSunset.maghrib, tehran.maghrib).toMinutes()
        assertTrue(later in 14..22, "maghrib is $later min after sunset")
    }

    @Test
    fun londonMidsummerIshaFollowsTheHighLatitudeRule() {
        val date = LocalDate.of(2024, 6, 21)
        val zone = ZoneId.of("Europe/London")
        val t = PrayerTimeCalculator.compute(date, zone, PrayerCalcParams(51.5074, -0.1278, 18.0, ishaAngle = 17.0))
        assertNear(LocalTime.of(13, 2), t.dhuhr)
        assertNear(LocalTime.of(17, 25), t.asr)
        assertNear(LocalTime.of(21, 21), t.maghrib)
        // The sun never gets 17° down: Isha is 17/60 of the night after sunset.
        val isha = assertNotNull(t.isha)
        assertTrue(isha.isAfter(t.maghrib))
        assertTrue(Duration.between(t.maghrib, isha).toMinutes() in 100..140, "isha=$isha")

        val none = PrayerTimeCalculator.compute(
            date, zone, PrayerCalcParams(51.5074, -0.1278, 18.0, HighLatitudeRule.NONE, ishaAngle = 17.0),
        )
        assertNull(none.isha)
    }

    @Test
    fun theOptionalTimesSitWhereTheyShould() {
        val zone = ZoneId.of("Asia/Beirut")
        val params = PrayerCalcParams(33.8938, 35.5018, 18.0)
        val date = LocalDate.of(2026, 11, 25)
        val t = PrayerTimeCalculator.compute(date, zone, params)
        val nextFajr = PrayerTimeCalculator.compute(date.plusDays(1), zone, params).fajr!!

        assertEquals(t.sunrise!!.plusMinutes(15), t.duha)
        // The night is sunset to the next Fajr: midnight is half of it, the last third two thirds in.
        val night = Duration.between(t.maghrib, nextFajr)
        assertEquals(t.maghrib!!.plus(night.dividedBy(2)), t.midnight)
        assertTrue(Duration.between(nextFajr.minus(night.dividedBy(3)), t.lastThird).abs().seconds <= 1)
        assertEquals(date.plusDays(1), t.lastThird!!.toLocalDate())

        // Every time exists, and they come in the order they are listed.
        val moments = t.moments()
        assertEquals(PrayerTime.values().toList(), moments.map { it.prayer })
        assertEquals(moments.sortedBy { it.at }, moments)
    }
}

class PrayerClockTest {
    private val zone = ZoneId.of("Asia/Beirut")
    private val params = PrayerCalcParams(33.8938, 35.5018, 18.0)
    private val date = LocalDate.of(2026, 11, 25)
    private val today = PrayerTimeCalculator.compute(date, zone, params)

    private fun at(hour: Int, minute: Int = 0, day: LocalDate = date) =
        assertNotNull(PrayerClock.at(ZonedDateTime.of(day, LocalTime.of(hour, minute), zone), params))

    @Test
    fun inTheAfternoonAsrRunsUntilMaghrib() {
        val now = at(15)
        assertEquals(PrayerMoment(PrayerTime.ASR, today.asr!!), now.current)
        assertEquals(today.maghrib, now.currentEnds)
        assertEquals(PrayerMoment(PrayerTime.MAGHRIB, today.maghrib!!), now.next)
        assertEquals(now.next, now.nextEvent)
        assertEquals(date, now.day.date)
    }

    @Test
    fun imsakComesBeforeFajrAndCanBeMovedOrLeftOut() {
        assertEquals(today.fajr!!.minusMinutes(10), today.imsak)
        assertEquals(PrayerTime.IMSAK, today.moments().first().prayer)
        assertEquals(today.fajr.minusMinutes(20), PrayerTimeCalculator.compute(date, zone, params.copy(imsakMinutes = 20)).imsak)
        val without = PrayerTimeCalculator.compute(date, zone, params.copy(imsakMinutes = 0))
        assertNull(without.imsak)
        assertEquals(PrayerTime.FAJR, without.moments().first().prayer)
        // It is a moment, not a prayer: Isha still runs to Fajr and nothing is current because of it.
        val beforeDawn = at(4, 46)
        assertEquals(PrayerTime.ISHA, beforeDawn.current?.prayer)
        assertEquals(today.fajr, beforeDawn.currentEnds)
        assertEquals(PrayerTime.FAJR, beforeDawn.nextEvent.prayer)
        assertNull(beforeDawn.dayEnds[PrayerTime.IMSAK])
    }

    @Test
    fun duhaAndTheLastThirdAreTheVoluntaryPrayers() {
        assertEquals(listOf(PrayerTime.DUHA, PrayerTime.LAST_THIRD), PrayerTime.values().filter { it.nafl })
        assertTrue(PrayerTime.values().none { it.nafl && it.obligatory })
    }

    @Test
    fun theDayListsWhenEachPrayerEnds() {
        val tomorrow = PrayerTimeCalculator.compute(date.plusDays(1), zone, params)
        assertEquals(
            mapOf(
                PrayerTime.FAJR to today.sunrise,
                PrayerTime.DUHA to today.dhuhr!!.minusMinutes(10),
                PrayerTime.DHUHR to today.asr,
                PrayerTime.ASR to today.maghrib,
                PrayerTime.MAGHRIB to today.isha,
                PrayerTime.ISHA to tomorrow.fajr,
                PrayerTime.LAST_THIRD to tomorrow.fajr,
            ),
            at(15).dayEnds,
        )
    }

    @Test
    fun asrEndsWhereASchoolSetsItAndThenNoPrayerIsCurrent() {
        fun clock(hour: Int, minute: Int, end: AsrEnd) =
            assertNotNull(PrayerClock.at(ZonedDateTime.of(date, LocalTime.of(hour, minute), zone), params.copy(asrEnd = end)))
        val twice = assertNotNull(today.asrShadowTwice)
        assertTrue(twice.isAfter(today.asr) && twice.isBefore(today.maghrib), "a shadow is twice as long after Asr and before Maghrib")
        // Hanafi Asr starts at that very moment.
        val hanafi = PrayerTimeCalculator.compute(date, zone, params.copy(asrRule = AsrRule.HANAFI))
        assertEquals(hanafi.asr, twice)

        // Just after Asr the countdown runs to the chosen end.
        val early = clock(14, 20, AsrEnd.SHADOW_TWICE)
        assertEquals(twice, early.dayEnds[PrayerTime.ASR])
        assertEquals(twice, early.currentEnds)
        assertEquals(twice, early.nextChange)
        // Past it no prayer is current: what is counted down to is Maghrib's start.
        val late = clock(16, 0, AsrEnd.SHADOW_TWICE)
        assertNull(late.current)
        assertNull(late.currentEnds)
        assertEquals(PrayerMoment(PrayerTime.MAGHRIB, today.maghrib!!), late.next)
        assertEquals(twice, late.dayEnds[PrayerTime.ASR])
        assertEquals(late.nextEvent.at, late.nextChange)
        // With the end left at Maghrib, Asr is current right up to it.
        assertEquals(PrayerTime.ASR, clock(16, 0, AsrEnd.MAGHRIB).current?.prayer)

        assertEquals(today.sunset!!.minusMinutes(20), clock(15, 0, AsrEnd.SUN_YELLOWS).dayEnds[PrayerTime.ASR])
        // With Hanafi Asr the twice-as-long shadow is where Asr starts, so it can't also end there.
        val both = assertNotNull(
            PrayerClock.at(
                ZonedDateTime.of(date, LocalTime.of(15, 30), zone),
                params.copy(asrRule = AsrRule.HANAFI, asrEnd = AsrEnd.SHADOW_TWICE),
            ),
        )
        assertEquals(hanafi.maghrib, both.dayEnds[PrayerTime.ASR])

        // A chosen end isn't the end of Asr's time, and is known as what the choice says it is:
        // the end of the preferred time, or where delaying becomes disliked.
        fun PrayerNow.asr() = day.moments().first { it.prayer == PrayerTime.ASR }
        assertEquals(EndKind.PREFERRED, early.endKind(early.current))
        assertEquals(EndKind.PREFERRED, late.endKind(late.asr()), "and still once it has passed")
        // The yellowing sun is one moment under two choices: the Malikis' end of the preferred time, and the Hanafis' start of the disliked one.
        val yellows = clock(15, 0, AsrEnd.SUN_YELLOWS)
        val maliki = clock(15, 0, AsrEnd.SUN_YELLOWS_PREFERRED)
        assertEquals(yellows.currentEnds, maliki.currentEnds)
        assertEquals(EndKind.DISLIKED, yellows.endKind(yellows.current))
        assertEquals(EndKind.PREFERRED, maliki.endKind(maliki.current))
        assertNull(clock(16, 30, AsrEnd.SUN_YELLOWS_PREFERRED).current, "past it no prayer is current, as with any chosen end")
        // An end at Maghrib is the end of the time, and so is a chosen one that fell back to it.
        assertEquals(EndKind.TIME, clock(16, 0, AsrEnd.MAGHRIB).let { it.endKind(it.current) })
        assertEquals(EndKind.TIME, both.endKind(both.asr()))
        assertEquals(EndKind.TIME, early.endKind(early.day.moments().first { it.prayer == PrayerTime.DHUHR }), "no other prayer has a chosen end")
        assertEquals(EndKind.TIME, early.endKind(null))
    }

    @Test
    fun ishaEndsAtMidnightOrTheFirstThirdWhenChosen() {
        val tomorrow = PrayerTimeCalculator.compute(date.plusDays(1), zone, params)
        fun clock(end: IshaEnd) =
            assertNotNull(PrayerClock.at(ZonedDateTime.of(date, LocalTime.of(19, 0), zone), params.copy(ishaEnd = end)))
        assertEquals(tomorrow.fajr, clock(IshaEnd.FAJR).dayEnds[PrayerTime.ISHA])
        assertEquals(today.midnight, clock(IshaEnd.MIDNIGHT).dayEnds[PrayerTime.ISHA])
        val third = assertNotNull(today.firstThird)
        assertEquals(third, clock(IshaEnd.FIRST_THIRD).dayEnds[PrayerTime.ISHA])
        assertTrue(third.isAfter(today.isha) && third.isBefore(today.midnight))
        // A third of the night, measured from sunset to the next Fajr.
        assertEquals(
            Duration.between(today.sunset, tomorrow.fajr).dividedBy(3),
            Duration.between(today.sunset, third),
        )
        // After the first third no prayer is current, until Fajr.
        val late = assertNotNull(
            PrayerClock.at(ZonedDateTime.of(date, LocalTime.of(23, 30), zone), params.copy(ishaEnd = IshaEnd.FIRST_THIRD)),
        )
        assertNull(late.current)
        assertEquals(PrayerMoment(PrayerTime.FAJR, tomorrow.fajr!!), late.next)
        // Before it Isha is current and runs out at the first third, not at Fajr.
        assertEquals(third, clock(IshaEnd.FIRST_THIRD).currentEnds)
        assertEquals(PrayerTime.ISHA, clock(IshaEnd.FIRST_THIRD).current?.prayer)
        // Each choice says what its end is. The first third is the end of the preferred time, or of the
        // recommended one; midnight is where delaying becomes disliked, the end of the preferred time, or
        // the end of Isha's time itself; Fajr is the end of its time.
        val kinds = IshaEnd.values().associateWith { end -> clock(end).let { it.endKind(it.current) } }
        assertEquals(
            mapOf(
                IshaEnd.FAJR to EndKind.TIME,
                IshaEnd.FIRST_THIRD to EndKind.PREFERRED,
                IshaEnd.FIRST_THIRD_RECOMMENDED to EndKind.RECOMMENDED,
                IshaEnd.MIDNIGHT_PREFERRED to EndKind.PREFERRED,
                IshaEnd.MIDNIGHT to EndKind.DISLIKED,
                IshaEnd.MIDNIGHT_END to EndKind.TIME,
            ),
            kinds,
        )
        // The choices that share a moment end at it alike.
        assertEquals(third, clock(IshaEnd.FIRST_THIRD_RECOMMENDED).currentEnds)
        for (end in listOf(IshaEnd.MIDNIGHT, IshaEnd.MIDNIGHT_PREFERRED, IshaEnd.MIDNIGHT_END)) {
            assertEquals(today.midnight, clock(end).currentEnds, "$end")
        }
        // Taken as the end of Isha's time, midnight leaves no prayer current after it either.
        assertNull(
            assertNotNull(
                PrayerClock.at(ZonedDateTime.of(date, LocalTime.of(23, 30), zone), params.copy(ishaEnd = IshaEnd.MIDNIGHT_END)),
            ).current,
        )
    }

    @Test
    fun aMomentIsInTheTimeOfThePrayerItFallsIn() {
        val yesterday = PrayerTimeCalculator.compute(date.minusDays(1), zone, params)
        val tomorrow = PrayerTimeCalculator.compute(date.plusDays(1), zone, params)
        fun window(moment: ZonedDateTime, with: PrayerCalcParams = params) = PrayerClock.windowAt(moment, with)

        // Each prayer's time holds its first moment and not its last.
        val fajr = PrayerWindow(PrayerTime.FAJR, today.fajr!!, today.sunrise!!)
        assertEquals(fajr, window(today.fajr))
        assertEquals(fajr, window(today.sunrise.minusSeconds(1)))
        assertNull(window(today.sunrise), "from sunrise to Duha no prayer's time is in")
        assertEquals(PrayerWindow(PrayerTime.DUHA, today.duha!!, today.dhuhr!!.minusMinutes(10)), window(today.duha))
        assertNull(window(today.dhuhr.minusMinutes(5)), "nor in the minutes kept clear before Dhuhr")
        assertEquals(PrayerWindow(PrayerTime.DHUHR, today.dhuhr, today.asr!!), window(today.dhuhr.plusHours(1)))
        assertEquals(PrayerWindow(PrayerTime.ASR, today.asr, today.maghrib!!), window(today.asr))
        assertEquals(PrayerWindow(PrayerTime.MAGHRIB, today.maghrib, today.isha!!), window(today.maghrib))
        val isha = PrayerWindow(PrayerTime.ISHA, today.isha, tomorrow.fajr!!)
        assertEquals(isha, window(today.isha.plusHours(1)))
        // In the last third of the night both Isha's time and the night prayer's are in: the obligatory one is given.
        assertEquals(isha, window(today.lastThird!!.plusMinutes(5)))
        // Before dawn it is still the Isha of the evening before.
        assertEquals(PrayerWindow(PrayerTime.ISHA, yesterday.isha!!, today.fajr), window(today.fajr.minusMinutes(1)))

        // A point chosen inside Asr's or Isha's time is not where the time is over: a prayer said after it is still that prayer.
        val school = params.copy(asrEnd = AsrEnd.SHADOW_TWICE, ishaEnd = IshaEnd.FIRST_THIRD)
        assertEquals(PrayerWindow(PrayerTime.ASR, today.asr, today.maghrib), window(today.asrShadowTwice!!.plusMinutes(5), school))
        assertEquals(isha, window(today.firstThird!!.plusMinutes(5), school))
        // Unless the choice is the end of the time itself: then nothing is in until the last third, which is the night prayer's.
        val ends = params.copy(ishaEnd = IshaEnd.MIDNIGHT_END)
        assertEquals(PrayerWindow(PrayerTime.ISHA, today.isha, today.midnight!!), window(today.isha.plusMinutes(5), ends))
        assertNull(window(today.midnight.plusMinutes(5), ends))
        assertEquals(PrayerWindow(PrayerTime.LAST_THIRD, today.lastThird, tomorrow.fajr), window(today.lastThird.plusMinutes(5), ends))

        // A day long past is worked out as it was, and the moment is the same one whatever zone it is given in.
        val then = PrayerTimeCalculator.compute(date.minusDays(70), zone, params)
        val past = PrayerWindow(PrayerTime.DHUHR, then.dhuhr!!, then.asr!!)
        assertEquals(past, window(then.dhuhr.plusMinutes(30)))
        assertEquals(past, PrayerClock.windowAt(then.dhuhr.plusMinutes(30).withZoneSameInstant(ZoneId.of("UTC")), params, zone))
    }

    @Test
    fun theHijriDayTurnsOverAtMaghrib() {
        assertEquals(date, at(15).hijriDay)
        assertEquals(date, at(16, 20).hijriDay)
        // Maghrib is at 16:29.
        assertEquals(date.plusDays(1), at(16, 40).hijriDay)
        assertEquals(date.plusDays(1), at(23).hijriDay)
        assertEquals(date.plusDays(1), at(0, 30, date.plusDays(1)).hijriDay)
    }

    @Test
    fun fajrEndsAtSunriseAndThenNoPrayerIsCurrent() {
        val dawn = at(5, 30)
        assertEquals(PrayerTime.FAJR, dawn.current?.prayer)
        assertEquals(today.sunrise, dawn.currentEnds)
        assertEquals(PrayerTime.SUNRISE, dawn.nextEvent.prayer)
        assertEquals(PrayerTime.DHUHR, dawn.next.prayer)

        val morning = at(9)
        assertNull(morning.current)
        assertNull(morning.currentEnds)
        assertEquals(PrayerMoment(PrayerTime.DHUHR, today.dhuhr!!), morning.next)
    }

    @Test
    fun ishaRunsThroughTheNightUntilTheNextFajr() {
        val tomorrow = PrayerTimeCalculator.compute(date.plusDays(1), zone, params)
        val evening = at(22)
        assertEquals(PrayerMoment(PrayerTime.ISHA, today.isha!!), evening.current)
        assertEquals(tomorrow.fajr, evening.currentEnds)
        assertEquals(PrayerTime.MIDNIGHT, evening.nextEvent.prayer)

        // After midnight on the clock, the list still shows the day whose night it is.
        val small = at(0, 30, date.plusDays(1))
        assertEquals(PrayerMoment(PrayerTime.ISHA, today.isha!!), small.current)
        assertEquals(PrayerTime.LAST_THIRD, small.nextEvent.prayer)
        assertEquals(date, small.day.date)

        // Once the last third has begun, the next day's list takes over.
        val late = at(3, 0, date.plusDays(1))
        assertEquals(PrayerTime.IMSAK, late.nextEvent.prayer)
        assertEquals(PrayerTime.FAJR, late.next.prayer)
        assertEquals(PrayerMoment(PrayerTime.ISHA, today.isha!!), late.current)
        assertEquals(date.plusDays(1), late.day.date)
    }

    @Test
    fun polarDayHasNoClock() {
        val oslo = ZoneId.of("Europe/Oslo")
        assertNull(PrayerClock.at(ZonedDateTime.of(2024, 6, 21, 12, 0, 0, 0, oslo), PrayerCalcParams(69.6492, 18.9553, 18.0)))
    }
}

class MoonTest {
    private fun utc(text: String) = Instant.parse(text)
    private fun assertNear(expected: String, actual: Instant, what: String) {
        val off = Duration.between(utc(expected), actual).abs()
        assertTrue(off <= Duration.ofMinutes(90), "$what: expected about $expected, was $actual")
    }

    @Test
    fun theFourPhasesOfJanuary2024ComeWhenTheAlmanacSays() {
        val next = Moon.nextPrincipal(utc("2024-01-10T00:00:00Z"))
        assertEquals(
            listOf(MoonPhaseName.NEW, MoonPhaseName.FIRST_QUARTER, MoonPhaseName.FULL, MoonPhaseName.LAST_QUARTER),
            next.map { it.first },
        )
        assertNear("2024-01-11T11:57:00Z", next[0].second, "new moon")
        assertNear("2024-01-18T03:53:00Z", next[1].second, "first quarter")
        assertNear("2024-01-25T17:54:00Z", next[2].second, "full moon")
        assertNear("2024-02-02T23:18:00Z", next[3].second, "last quarter")
    }

    @Test
    fun thePhaseHasItsNameItsLitPartAndItsAge() {
        val full = Moon.phaseAt(utc("2024-01-25T17:54:00Z"))
        assertEquals(MoonPhaseName.FULL, full.name)
        assertTrue(full.illumination > 0.99)
        assertTrue(full.ageDays in 14.0..15.6, "age ${full.ageDays}")

        val new = Moon.phaseAt(utc("2024-01-11T11:57:00Z"))
        assertEquals(MoonPhaseName.NEW, new.name)
        assertTrue(new.illumination < 0.01)

        val growing = Moon.phaseAt(utc("2024-01-15T00:00:00Z"))
        assertEquals(MoonPhaseName.WAXING_CRESCENT, growing.name)
        assertTrue(growing.waxing && growing.illumination in 0.1..0.3, "lit ${growing.illumination}")
        assertEquals(MoonPhaseName.FIRST_QUARTER, Moon.phaseAt(utc("2024-01-18T03:53:00Z")).name)
        assertEquals(MoonPhaseName.WAXING_GIBBOUS, Moon.phaseAt(utc("2024-01-22T00:00:00Z")).name)
        val shrinking = Moon.phaseAt(utc("2024-01-29T00:00:00Z"))
        assertEquals(MoonPhaseName.WANING_GIBBOUS, shrinking.name)
        assertTrue(!shrinking.waxing)
        assertEquals(MoonPhaseName.WANING_CRESCENT, Moon.phaseAt(utc("2024-02-06T00:00:00Z")).name)
    }
}

class AlarmPlannerTest {
    private val zone = ZoneId.of("Asia/Riyadh")
    private val base = AlarmSettings(enabled = true, latitude = 21.4225, longitude = 39.8262)

    @Test
    fun disabledOrMissingLocationGivesNothing() {
        val now = ZonedDateTime.of(2024, 1, 15, 1, 0, 0, 0, zone)
        assertNull(AlarmPlanner.nextAlarm(base.copy(enabled = false), now))
        assertNull(AlarmPlanner.nextAlarm(base.copy(latitude = null), now))
        assertNull(AlarmPlanner.nextAlarm(base.copy(days = emptySet()), now))
    }

    @Test
    fun picksTodayBeforeFajrAndTomorrowAfter() {
        val early = ZonedDateTime.of(2024, 1, 15, 1, 0, 0, 0, zone)
        val a = assertNotNull(AlarmPlanner.nextAlarm(base, early))
        assertEquals(LocalDate.of(2024, 1, 15), a.triggerAt.toLocalDate())

        val late = ZonedDateTime.of(2024, 1, 15, 9, 0, 0, 0, zone)
        val b = assertNotNull(AlarmPlanner.nextAlarm(base, late))
        assertEquals(LocalDate.of(2024, 1, 16), b.triggerAt.toLocalDate())
    }

    @Test
    fun offsetAndAnchorAreApplied() {
        val now = ZonedDateTime.of(2024, 1, 15, 1, 0, 0, 0, zone)
        val atFajr = AlarmPlanner.nextAlarm(base, now)!!
        val before = AlarmPlanner.nextAlarm(base.copy(offsetMinutes = -20), now)!!
        assertEquals(-20, Duration.between(atFajr.triggerAt, before.triggerAt).toMinutes())

        val sunrise = AlarmPlanner.nextAlarm(base.copy(anchor = AlarmAnchor.SUNRISE, offsetMinutes = -30), now)!!
        assertEquals(sunrise.times.sunrise!!.minusMinutes(30), sunrise.triggerAt)
    }

    @Test
    fun skipsDisabledDays() {
        // 2024-01-15 is a Monday.
        val now = ZonedDateTime.of(2024, 1, 15, 1, 0, 0, 0, zone)
        val a = AlarmPlanner.nextAlarm(base.copy(days = setOf(DayOfWeek.FRIDAY)), now)!!
        assertEquals(LocalDate.of(2024, 1, 19), a.triggerAt.toLocalDate())
    }

    @Test
    fun earlyOffsetCanFallOnPreviousEvening() {
        // An alarm 6h before Fajr on Tuesday rings on Monday evening.
        val now = ZonedDateTime.of(2024, 1, 15, 20, 0, 0, 0, zone)
        val a = AlarmPlanner.nextAlarm(base.copy(offsetMinutes = -360), now)!!
        assertEquals(LocalDate.of(2024, 1, 15), a.triggerAt.toLocalDate())
        assertEquals(LocalDate.of(2024, 1, 16), a.times.date)
    }

    @Test
    fun challengeAnswerIsConsistent() {
        repeat(50) {
            val c = MathChallenge.random()
            assertTrue(c.answer > 0)
        }
    }
}

class AlarmHoldTest {
    private val zone = ZoneId.of("Asia/Riyadh")
    private val on = AlarmSettings(enabled = true, latitude = 21.4225, longitude = 39.8262)
    private val off = on.copy(enabled = false)

    // 2024-01-15 is a Monday.
    private val fajr = PrayerTimeCalculator.compute(LocalDate.of(2024, 1, 15), zone, on.calcParams()!!).fajr!!
    private val allButMonday = DayOfWeek.values().toSet() - DayOfWeek.MONDAY

    @Test
    fun theAlarmIsHeldFromFourHoursBeforeFajrUntilItHasRung() {
        assertNull(AlarmHold.heldFor(on, fajr.minusHours(4).minusMinutes(1)))
        assertEquals(fajr, assertNotNull(AlarmHold.heldFor(on, fajr.minusHours(4))).triggerAt)
        assertNotNull(AlarmHold.heldFor(on, fajr.minusSeconds(1)))
        assertNull(AlarmHold.heldFor(on, fajr), "once it has rung it is free until the next night")
        assertNull(AlarmHold.heldFor(on, fajr.plusHours(6)))

        // An alarm that is off isn't held, nor one that isn't due that morning.
        assertNull(AlarmHold.heldFor(off, fajr.minusHours(1)))
        assertNull(AlarmHold.heldFor(on.copy(days = allButMonday), fajr.minusHours(1)))

        // One that rings after Fajr is held through Fajr, until it has rung.
        val late = on.copy(anchor = AlarmAnchor.SUNRISE, offsetMinutes = 10)
        val ring = AlarmPlanner.nextAlarm(late, fajr)!!.triggerAt
        assertTrue(ring.isAfter(fajr.plusMinutes(30)))
        assertNull(AlarmHold.heldFor(late, fajr.minusHours(4).minusMinutes(1)))
        assertNotNull(AlarmHold.heldFor(late, fajr.minusHours(4)))
        assertNotNull(AlarmHold.heldFor(late, fajr.plusMinutes(30)))
        assertNull(AlarmHold.heldFor(late, ring))

        // One set to ring well before Fajr is held for the four hours before the ringing.
        val early = on.copy(offsetMinutes = -300)
        assertNull(AlarmHold.heldFor(early, fajr.minusHours(9).minusMinutes(1)))
        assertNotNull(AlarmHold.heldFor(early, fajr.minusHours(9)))
        assertNull(AlarmHold.heldFor(early, fajr.minusHours(5)))
    }

    @Test
    fun whileItIsHeldItStaysOnAndSoDoesTheDayItRingsOn() {
        val held = fajr.minusHours(1)
        val free = fajr.minusHours(5)
        // Turning it off.
        assertEquals(off, AlarmHold.keep(on, off, free))
        assertEquals(on, AlarmHold.keep(on, off, held))
        // Taking away the day it is about to ring on comes to the same thing.
        assertEquals(on.copy(days = allButMonday), AlarmHold.keep(on, on.copy(days = allButMonday), free))
        assertEquals(on, AlarmHold.keep(on, on.copy(days = allButMonday), held))
        assertEquals(setOf(DayOfWeek.MONDAY), AlarmHold.keep(on, on.copy(days = emptySet()), held).days)
        // Anything else can be changed, another day included, and is kept where turning it off is not.
        val changed = on.copy(days = DayOfWeek.values().toSet() - DayOfWeek.FRIDAY, offsetMinutes = -10, snoozeMinutes = 9)
        assertEquals(changed, AlarmHold.keep(on, changed, held))
        assertEquals(on.copy(vibrate = false), AlarmHold.keep(on, off.copy(vibrate = false), held))
        // An alarm that is off can be turned on, or left off.
        assertEquals(on, AlarmHold.keep(off, on, held))
        assertEquals(off.copy(vibrate = false), AlarmHold.keep(off, off.copy(vibrate = false), held))
    }

    @Test
    fun anAlarmTurnedOffComesBackAfterThreeDays() {
        assertEquals(Duration.ofDays(3).toMillis(), AlarmHold.rearmAt(0))
        assertEquals(1_000 + 259_200_000L, AlarmHold.rearmAt(1_000))
    }
}
