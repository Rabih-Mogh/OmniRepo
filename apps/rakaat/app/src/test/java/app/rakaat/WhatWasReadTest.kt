package app.rakaat

import app.rakaat.core.Check
import app.rakaat.core.Note
import app.rakaat.core.Noted
import app.rakaat.core.Posture
import app.rakaat.core.Stretch
import app.rakaat.core.Verdict
import app.rakaat.ui.read
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What is drawn of a prayer under a part the camera didn't see, and where the line in it stands. */
class WhatWasReadTest {
    private fun missing(check: Check, rakaa: Int = 2) = Noted(rakaa, Note(check, Verdict.MISSING))

    // A first rakaa, then one with no sitting between its two sujud, then the last sitting.
    private val course = listOf(
        Stretch(Posture.STANDING, 20_000, 1),
        Stretch(Posture.PROSTRATING, 4_000, 1),
        Stretch(Posture.STANDING, 40_000, 2),
        Stretch(Posture.MOVING, 1_000, 2),
        Stretch(Posture.BOWING, 2_000, 2),
        Stretch(Posture.MOVING, 1_000, 2),
        Stretch(Posture.STANDING, 1_000, 2),
        Stretch(Posture.MOVING, 1_000, 2),
        Stretch(Posture.PROSTRATING, 2_000, 2),
        Stretch(Posture.MOVING, 1_000, 2),
        Stretch(Posture.PROSTRATING, 2_000, 2),
        Stretch(Posture.SITTING, 30_000),
    )

    @Test
    fun aSittingNotSeenIsMarkedAfterTheFirstSujudOfItsOwnRakaa() {
        val (near, mark) = read(course, missing(Check.SIT))!!
        // Fifteen seconds before it, and the three that were left of the rakaa after it.
        assertEquals(15_000L, mark)
        assertEquals(18_000L, near.sumOf { it.ms })
        assertEquals(Posture.STANDING, near.first().posture)
        assertEquals(7_000L, near.first().ms)
        assertEquals(Stretch(Posture.PROSTRATING, 2_000), near.last())
        // One piece, with no rakaa's number under it.
        assertEquals(setOf(0), near.map { it.rakaa }.toSet())
    }

    @Test
    fun aRukuNotSeenIsMarkedWhereTheStandingEnded() {
        val straightDown = listOf(Stretch(Posture.STANDING, 40_000, 1), Stretch(Posture.MOVING, 1_000, 1), Stretch(Posture.PROSTRATING, 2_000, 1))
        val (near, mark) = read(straightDown, missing(Check.RUKU, rakaa = 1))!!
        assertEquals(15_000L, mark)
        assertEquals(18_000L, near.sumOf { it.ms })
    }

    @Test
    fun aRisingNotSeenIsMarkedWhereTheRukuEnded() {
        val (near, mark) = read(course, missing(Check.RISE))!!
        // The ruku ended 43 s into the rakaa, which goes on for 8 s more.
        assertEquals(15_000L, mark)
        assertEquals(23_000L, near.sumOf { it.ms })
    }

    @Test
    fun theTakbirIsMarkedAtTheStartAndTheSalamAtTheEndOfTheSittingAfterTheLastRakaa() {
        val (start, first) = read(course, missing(Check.TAKBIR, rakaa = 1))!!
        assertEquals(0L, first)
        assertEquals(listOf(Stretch(Posture.STANDING, 15_000)), start)

        val (end, last) = read(course, missing(Check.SALAM))!!
        assertEquals(15_000L, last)
        assertEquals(listOf(Stretch(Posture.SITTING, 15_000)), end)

        // A tashahhud is marked where its rakaa ended, with the sitting that followed drawn after it.
        val (sat, at) = read(course, missing(Check.TASHAHHUD_2))!!
        assertEquals(15_000L, at)
        assertEquals(30_000L, sat.sumOf { it.ms })
        assertEquals(Stretch(Posture.SITTING, 15_000), sat.last())
    }

    @Test
    fun aPrayerKeptBeforeItsCourseWasHasNothingToDraw() {
        assertNull(read(emptyList(), missing(Check.SIT)))
        assertNull(read(course, missing(Check.SIT, rakaa = 3)))
    }
}
