package app.accentcoach.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PracticeTest {

    private val today = LocalDate.of(2026, 11, 25)
    private fun ago(days: Long) = today.minusDays(days)
    private fun practice(vararg days: Pair<LocalDate, Int>) = Practice(days.toMap())

    @Test
    fun nothingPractisedIsNoStreak() {
        val streak = Practice().streak(today)
        assertEquals(0, streak.today)
        assertEquals(0, streak.days)
        assertEquals(0, streak.best)
        assertFalse(streak.todayDone)
    }

    @Test
    fun aDayCountsOnceItsGoalIsMet() {
        var practice = Practice()
        repeat(Streak.GOAL - 1) { practice = practice.recorded(today) }
        assertEquals(0, practice.streak(today).days)
        assertFalse(practice.streak(today).todayDone)
        practice = practice.recorded(today)
        assertEquals(1, practice.streak(today).days)
        assertTrue(practice.streak(today).todayDone)
        assertEquals(Streak.GOAL, practice.streak(today).today)
    }

    @Test
    fun aDayNotYetFinishedDoesNotBreakTheRun() {
        val streak = practice(ago(2) to 5, ago(1) to 8, today to 2).streak(today)
        assertEquals(2, streak.days)
        assertEquals(2, streak.today)
        assertFalse(streak.todayDone)
    }

    @Test
    fun todayAddsToTheRunOnceDone() {
        assertEquals(3, practice(ago(2) to 5, ago(1) to 8, today to 5).streak(today).days)
    }

    @Test
    fun oneDayOffDoesNotEndTheRun() {
        // The day before yesterday fell one recording short.
        val streak = practice(ago(5) to 5, ago(4) to 5, ago(3) to 5, ago(2) to 4, ago(1) to 6).streak(today)
        assertEquals(4, streak.days)
        assertEquals(4, streak.best)
        assertEquals(ago(2), streak.dayOff)
        assertEquals(4, streak.weekDone)
    }

    @Test
    fun yesterdayCanBeTheDayOff() {
        val streak = practice(ago(3) to 5, ago(2) to 5).streak(today)
        assertEquals(2, streak.days)
        assertEquals(ago(1), streak.dayOff)
    }

    @Test
    fun aSecondDayOffInTheSameWeekEndsTheRun() {
        val streak = practice(ago(6) to 5, ago(5) to 5, ago(3) to 5, ago(1) to 5).streak(today)
        // Yesterday, the day off before it, and the day before that: the run stops at the second gap.
        assertEquals(2, streak.days)
        assertEquals(3, streak.best)
    }

    @Test
    fun aDayOffInEachOfTwoWeeksKeepsTheRunGoing() {
        val days = (1L..16L).filter { it != 4L && it != 12L }.map { ago(it) to 5 }.toTypedArray()
        assertEquals(14, practice(*days).streak(today).days)
    }

    @Test
    fun twoMissedDaysInARowEndTheRun() {
        val streak = practice(ago(4) to 5, ago(3) to 5).streak(today)
        assertEquals(0, streak.days)
        assertEquals(2, streak.best)
        assertEquals(null, streak.dayOff)
    }

    @Test
    fun theWeeksAverageIsOfWhatWasScoredInIt() {
        val practice = Practice().scored(ago(8), 60, 40).scored(ago(1), 80, 50).scored(today, 90, 70)
        val weeks = practice.weekly(today, weeks = 3)
        assertEquals(listOf(null, 60, 85), weeks.map { it?.averageClarity })
        assertEquals(60, weeks.last()?.averageNative)
        assertEquals(2, weeks.last()?.count)
    }

    @Test
    fun theWeekIsTheLastSevenDaysOldestFirst() {
        val week = practice(ago(6) to 1, ago(7) to 9, today to 3).streak(today).week
        assertEquals(List(7) { ago(6L - it) }, week.map { it.first })
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 3), week.map { it.second })
    }

    @Test
    fun theBestGoOfADrillIsKept() {
        val lesson = Lesson("th", "TH", "θ", "", "", List(4) { Word("think", listOf("θ", "ɪ", "ŋ", "k")) }, emptyList())
        var practice = Practice().drilled("th", 2)
        assertFalse(practice.learned(lesson))
        practice = practice.drilled("th", 3).drilled("th", 1)
        assertEquals(3, practice.drills["th"])
        assertTrue(practice.learned(lesson))
    }
}
