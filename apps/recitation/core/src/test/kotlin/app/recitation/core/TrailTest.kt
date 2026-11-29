package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** The place a reader has reached in a verse, kept as they recite it. */
class TrailTest {
    /** Al-Fatihah's second verse: «ءَلحَمدُ لِللَااهِ رَببِ لعَاالَمِۦۦن». */
    private val verse = TajweedReference.verse(javaClass.getResourceAsStream("/corrections.txt")!!.bufferedReader().readText().trim().split("\n\n").first { it.contains(" 1:2 as recited") }.split('\n').first { it.startsWith("R ") }.drop(2))
    private val whole = Expected.breath(verse, 0, verse.size)

    @Test
    fun `the word, the place in it and the wait follow what is heard`() {
        val trail = Trail(whole)
        assertEquals(-1, trail.word)
        assertEquals(Ending.MID_VERSE, trail.wait())
        // The first word and a half, heard from the start.
        val script = whole.script
        trail.heard(script.substring(0, whole.spans[2] + 2), fromTheStart = true)
        assertEquals(1, trail.word)
        assertEquals(Ending.MID_VERSE, trail.wait())
        // Then only the last sounds of what was said, which reach into the last word: a breath would not end it there, a second's quiet would.
        trail.heard(script.substring(whole.spans[3], whole.spans[6] + 3), fromTheStart = false)
        assertEquals(3, trail.word)
        assertEquals(Ending.LAST_WORD, trail.wait())
        // Sounds that are nowhere in the verse leave the place where it was.
        val before = trail.place
        trail.heard("ققققققققق", fromTheStart = false)
        assertEquals(before, trail.place)
        // The verse's last sounds heard: a short quiet is the end.
        trail.heard(script.substring(script.length - 12), fromTheStart = false)
        assertEquals(script.length, trail.place)
        assertEquals(1f, trail.part)
        assertEquals(Ending.DONE, trail.wait())
    }
}
