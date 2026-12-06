package app.safeguard

import app.safeguard.ui.matched
import app.safeguard.ui.sameWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sentence that has to be typed before an entry starts coming off a blocked list. */
class RemovalTest {
    private val english = "I have decided to stop blocking this"
    private val arabic = "قررت إيقاف حظر هذا"

    @Test
    fun `capitals, punctuation and spacing don't count`() {
        assertTrue(sameWords("i have decided to stop blocking this", english))
        assertTrue(sameWords("  I have decided  to stop blocking this. ", english))
    }

    @Test
    fun `a word missing, changed or out of place does`() {
        assertFalse(sameWords("", english))
        assertFalse(sameWords("I have decided to stop blocking", english))
        assertFalse(sameWords("I have decided to stop blocking that", english))
        assertFalse(sameWords("stop blocking this I have decided to", english))
        assertFalse(sameWords("Ihavedecidedtostopblockingthis", english))
    }

    @Test
    fun `Arabic typed without its hamza or with its vowel signs still counts`() {
        assertTrue(sameWords("قررت ايقاف حظر هذا", arabic))
        assertTrue(sameWords("قرّرتُ إيقافَ حظرِ هذا", arabic))
        assertFalse(sameWords("قررت حظر هذا", arabic))
    }

    @Test
    fun `the sentence darkens as far as what is typed has got`() {
        assertEquals(0, matched("", english))
        assertEquals(1, matched("i", english))
        assertEquals(6, matched("I have", english))
        assertEquals(6, matched("i have ", english))
        assertEquals(8, matched("I HAVE d", english))
        assertEquals(english.length, matched("I have decided to stop blocking this.", english))
        // Without the hamza, the alif still counts as typed.
        assertEquals(6, matched("قررت ا", arabic))
    }

    @Test
    fun `what strays from the sentence is told apart at once`() {
        assertEquals(-1, matched("I hawe", english))
        assertEquals(-1, matched("stop", english))
        assertEquals(-1, matched("I have decided to stop blocking this now", english))
    }
}
