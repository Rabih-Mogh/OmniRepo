package app.recitation

import app.recitation.core.Link
import app.recitation.core.Mark
import app.recitation.core.Rule
import app.recitation.core.Sounded
import app.recitation.ui.Arriving
import app.recitation.ui.Effects
import app.recitation.ui.Tie
import app.recitation.ui.unsaid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the wave between two letters, the hum, the crests and the rings show, worked out from a word's sounds and rules. */
class LetterLightTest {
    /** A word of three sounds: its first letter from 2000 ms to 2440, and two more of 180 ms each. */
    private val word = listOf(Sounded(0, 2, 2000, 2440), Sounded(2, 3, 2440, 2620), Sounded(3, 5, 2620, 2800))

    @Test
    fun aMergedLetterThatIsGivenTheHoldIsHeldOnItself() {
        // "min ni'matin": the n of the word before is given the 440 ms its doubled neighbour is held for.
        val link = Link(2, 3, Rule.IDGHAM_GHUNNAH, 1, 0, 2)
        val tie = Effects.of(word, emptyList(), emptyList(), listOf(Arriving(link, 1560..2000, sign = false)), 220).ties.single()
        assertTrue(tie.fromBefore)
        assertEquals(1560..2000, tie.held)
        // It is drawn across in the first part of the hold, shows from just before the n, and is gone soon after the hold.
        assertEquals(1560f + 0.6f * 440, tie.fillEndMs)
        assertEquals(1500, tie.shows.first)
        assertEquals(2060, tie.fadeFromMs)
        assertEquals(2420, tie.shows.last)
    }

    @Test
    fun aMergedTanweenAndALetterGivenNoTimeAreHeldOnTheLetterAfter() {
        // "hudan min": the tanween is a sign, and what is held is the m after it.
        val link = Link(3, 5, Rule.IDGHAM_GHUNNAH, 1, 0, 2)
        val sign = Effects.of(word, emptyList(), emptyList(), listOf(Arriving(link, 1560..2000, sign = true)), 220).ties.single()
        assertEquals(2000..2440, sign.held)
        assertEquals(1500, sign.shows.first)
        // A letter that the timings give nothing to is passed as the word begins.
        val untimed = Effects.of(word, emptyList(), emptyList(), listOf(Arriving(link, 2000..2000, sign = false)), 220).ties.single()
        assertEquals(2000..2440, untimed.held)
        // One timed by another saying of its word than this word is: taken to end as this word begins.
        val stale = Effects.of(word, emptyList(), emptyList(), listOf(Arriving(link, 9000..9400, sign = false)), 220).ties.single()
        assertEquals(1850..2000, stale.source)
    }

    @Test
    fun aLetterHiddenOrTurnedHumsWhereItStandsAndIsLinkedToNothing() {
        // An n hidden before the letter after it in the same word («ٱلْحِنثِ»): the word's second sound hums for as long as it is held.
        val hidden = Effects.of(word, listOf(Mark(2, 3, Rule.IKHFA)), emptyList(), emptyList(), 220)
        assertTrue(hidden.ties.isEmpty())
        assertEquals(2440..2620, hidden.hums.single().span)
        // The same of an n turned into an m before b, and of an m hidden before b.
        assertEquals(2440..2620, Effects.of(word, listOf(Mark(2, 3, Rule.IQLAB)), emptyList(), emptyList(), 220).hums.single().span)
        assertEquals(2440..2620, Effects.of(word, listOf(Mark(2, 3, Rule.IKHFA_SHAFAWI)), emptyList(), emptyList(), 220).hums.single().span)
        // A tanween hidden before the next word's first letter («وَفَـٰكِهَةٍ كَثِيرَةٍ»): it hums under its own letter, the word's last.
        assertEquals(2620..2800, Effects.of(word, listOf(Mark(4, 5, Rule.IKHFA)), emptyList(), emptyList(), 220).hums.single().span)
    }

    @Test
    fun aLetterMergedWithoutATraceDoesNotTremble() {
        // "min rabbihim": no sound through the nose, so it lies still; it is across in a fifth of a second.
        val plain = Tie(Link(2, 3, Rule.IDGHAM_BILA_GHUNNAH, 1, 0, 2), 1560..2000, 2000..2180, fromBefore = true)
        assertNull(plain.held)
        assertEquals(1760f, plain.fillEndMs)
        assertTrue(Effects.of(word, emptyList(), emptyList(), listOf(Arriving(plain.link, 1560..2000, sign = false)), 220).early)
        // One merged through the nose is not handed the light early.
        assertFalse(Effects.of(word, emptyList(), emptyList(), listOf(Arriving(Link(2, 3, Rule.IDGHAM_GHUNNAH, 1, 0, 2), 1560..2000, sign = true)), 220).early)
    }

    @Test
    fun aLinkInsideAWordIsBetweenItsOwnLetters() {
        // A d merged into the t after it in the same word («عَبَدتُّمْ»): the word's second sound into its third.
        val merging = Rule.IDGHAM_MUTAJANISAYN
        val tie = Effects.of(word, listOf(Mark(2, 3, merging)), listOf(Link(2, 3, merging, 0, 3, 4)), emptyList(), 220).ties.single()
        assertFalse(tie.fromBefore)
        assertEquals(2440..2620, tie.source)
        assertEquals(2620..2800, tie.target)
        // A link into the next word is that word's to draw.
        assertTrue(Effects.of(word, listOf(Mark(3, 5, Rule.IDGHAM_GHUNNAH)), listOf(Link(3, 5, Rule.IDGHAM_GHUNNAH, 1, 0, 1)), emptyList(), 220).ties.isEmpty())
    }

    @Test
    fun aDoubledLetterHumsUnlessTheLinkIntoItAlreadyDoes() {
        val doubled = listOf(Mark(0, 2, Rule.GHUNNAH))
        assertEquals(2000..2440, Effects.of(word, doubled, emptyList(), emptyList(), 220).hums.single().span)
        val merged = Effects.of(word, doubled, emptyList(), listOf(Arriving(Link(3, 5, Rule.IDGHAM_GHUNNAH, 1, 0, 2), 1560..2000, sign = true)), 220)
        assertTrue(merged.hums.isEmpty())
        assertEquals(1, merged.ties.size)
    }

    @Test
    fun aLongVowelHasCrestsOnlyPastTwoCountsAndAnEchoIsOverSoonAfterItsLetterBegins() {
        // Four counts before a hamza in the word; an ordinary long vowel has none.
        assertEquals(4, Effects.of(word, listOf(Mark(0, 2, Rule.MADD_MUTTASIL)), emptyList(), emptyList(), 220).crests.single().counts)
        assertTrue(Effects.of(word, listOf(Mark(0, 2, Rule.MADD_TABII)), emptyList(), emptyList(), 220).none)
        // One that may be two, four or six counts goes by how long it was held: 440 ms at 220 a count is two.
        assertTrue(Effects.of(word, listOf(Mark(0, 2, Rule.MADD_MUNFASIL)), emptyList(), emptyList(), 220).none)
        assertEquals(4, Effects.of(word, listOf(Mark(0, 2, Rule.MADD_MUNFASIL)), emptyList(), emptyList(), 110).crests.single().counts)
        // A stopped letter at the end of a verse, with a long wait after it: its rings go 320 ms after it begins.
        val last = listOf(Sounded(0, 2, 2000, 2180), Sounded(2, 3, 2180, 3380))
        val rings = Effects.of(last, listOf(Mark(2, 3, Rule.QALQALAH)), emptyList(), emptyList(), 220)
        assertEquals(2180..2500, rings.rings.single().span)
        assertEquals(2430..2990, rings.window)
    }

    @Test
    fun aLetterUnderARuleThatLeavesItUnsoundedIsNotSaid() {
        val marks = listOf(Mark(2, 3, Rule.IDGHAM_BILA_GHUNNAH), Mark(0, 1, Rule.GHUNNAH))
        // "min" before "rabbihim": the n isn't said; the m, though under a rule, is.
        assertTrue(unsaid("\u0645\u0650\u0646", Sounded(2, 3, 0, 100), marks))
        assertFalse(unsaid("\u0645\u0650\u0646", Sounded(0, 1, 0, 100), marks))
        // A sound that is only a sign, as a tanween's is, is said: its vowel is.
        assertFalse(unsaid("\u0645\u0650\u0646", Sounded(1, 2, 0, 100), listOf(Mark(1, 2, Rule.IDGHAM_BILA_GHUNNAH))))
    }
}
