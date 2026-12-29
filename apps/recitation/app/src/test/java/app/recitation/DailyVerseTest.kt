package app.recitation

import app.recitation.core.surahOf
import app.recitation.data.DailyVerse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The verse of the day: which verse a day has, from the app's own list. */
class DailyVerseTest {
    @Test
    fun everyPlaceInTheListIsAVerseOfTheQuranAndIsThereOnce() {
        val list = DailyVerse.VERSES
        assertEquals(180, list.size)
        assertEquals(list.size, list.toSet().size)
        for (at in list) {
            val surah = surahOf(at.surah)
            assertTrue("$at", surah != null && at.verse in 1..surah.verses)
        }
        // In the Quran's order, so that a place is easy to find in the list and to see missing from it.
        assertEquals(list.sortedWith(compareBy({ it.surah }, { it.verse })), list)
    }

    @Test
    fun aDayHasOneVerseAndEveryVerseHasItsDayBeforeAnyComesRoundAgain() {
        val first = LocalDate.of(2026, 12, 29)
        // The same day is the same verse, whenever it is asked for.
        assertEquals(DailyVerse.of(first), DailyVerse.of(LocalDate.of(2026, 12, 29)))
        val run = List(DailyVerse.VERSES.size) { DailyVerse.of(first.plusDays(it.toLong())) }
        assertEquals(DailyVerse.VERSES.toSet(), run.toSet())
        // Then the list begins again, as it did.
        assertEquals(run[0], DailyVerse.of(first.plusDays(run.size.toLong())))
        // Two days running are never from one surah: the step is far longer than any surah's share of the list.
        for (i in 1 until run.size) assertNotEquals("day $i", run[i - 1].surah, run[i].surah)
        // A date before 1970 has its verse like any other.
        assertTrue(DailyVerse.of(LocalDate.of(1969, 7, 20)) in DailyVerse.VERSES)
    }
}
