package app.recitation.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A ر that is heavy, said light: told where the model's own word on weight says so, and only where that word can be trusted. */
class HeavyRaTest {
    // The basmala as it sounds: «ٱلرَّحْمَٰنِ» has a heavy ر inside the breath, «ٱلرَّحِيمِ» one in the word the breath ends on.
    private val verse: List<WordForms> by lazy { File("../app/src/main/assets/tajweed_reference.bin").inputStream().use { TajweedReference.surah(it, 1) }[0] }
    private val expected: Expected by lazy { Expected.breath(verse, 0, verse.size) }

    /** The verse heard as it is written, the model sure of every sound, with [weight] for each sound's weight. */
    private fun heard(weight: (Int) -> Byte): HeardScript {
        val script = expected.script
        return HeardScript(script, FloatArray(script.length) { 0.99f }, FloatArray(0), weights = ByteArray(script.length) { weight(it) })
    }

    private fun light(words: List<WordRecited>) = words.filter { w -> w.corrections.any { it.fault == Fault.RA_LIGHT } }.map { it.index }

    /** Where the ر of word [word] begins in the script. */
    private fun ra(word: Int) = expected.script.indexOf('ر', expected.spans[2 * word])

    @Test
    fun `a heavy ر heard light inside a breath is told, as a fine point of the heavy ر`() {
        assertEquals(4, verse.size)
        val words = Corrections.of(expected, heard { if (it == ra(2)) HeardScript.LIGHT else HeardScript.HEAVY })
        assertEquals(listOf(2), light(words))
        val remark = words[2].corrections.single()
        assertEquals(false, remark.clear)
        assertEquals(setOf(Rule.TAFKHIM_RA), remark.rules)
        assertEquals(Family.HEAVY, remark.family)
        // The other words stand.
        assertTrue(words.filter { it.index != 2 }.all { it.sound })
    }

    @Test
    fun `nothing is told of the word a breath ends on, nor of a ر heard heavy, nor where the model has no word on weight`() {
        // Light in «ٱلرَّحِيمِ», the last word: there the model calls a ر light whatever it was.
        assertEquals(emptyList(), light(Corrections.of(expected, heard { if (it == ra(3)) HeardScript.LIGHT else HeardScript.HEAVY })))
        // Heavy, or nothing said of it: as it should be.
        assertEquals(emptyList(), light(Corrections.of(expected, heard { HeardScript.HEAVY })))
        assertEquals(emptyList(), light(Corrections.of(expected, heard { HeardScript.UNSAID })))
        // The model as it was published has no such output.
        val script = expected.script
        assertEquals(emptyList(), light(Corrections.of(expected, HeardScript(script, FloatArray(script.length) { 0.99f }, FloatArray(0)))))
        // Every other sound of the verse called light, the ر heavy: only a ر with an a or a u is looked at.
        assertEquals(emptyList(), light(Corrections.of(expected, heard { if (expected.script[it] == 'ر') HeardScript.HEAVY else HeardScript.LIGHT })))
    }

    @Test
    fun `it is told only where the ر was heard as a ر, and the model was sure of it`() {
        val at = ra(2)
        val script = expected.script
        // The model unsure of that sound: nothing is built on it.
        val unsure = HeardScript(script, FloatArray(script.length) { if (it == at) 0.2f else 0.99f }, FloatArray(0), weights = ByteArray(script.length) { if (it == at) HeardScript.LIGHT else HeardScript.HEAVY })
        assertEquals(emptyList(), light(Corrections.of(expected, unsure)))
        // Another letter heard in its place: that is the remark, not the weight of a ر that wasn't said.
        val other = script.substring(0, at) + "لل" + script.substring(at + 2)
        val misheard = HeardScript(other, FloatArray(other.length) { 0.99f }, FloatArray(0), weights = ByteArray(other.length) { HeardScript.LIGHT })
        assertEquals(emptyList(), light(Corrections.of(expected, misheard)))
    }

    @Test
    fun `a breath that ends inside the verse ends the same way`() {
        // The reader stops on «ٱلرَّحْمَٰنِ»: now it is the word a breath ends on, and its ر is not judged.
        val stopped = Expected.recited(verse, Expected.breath(verse, 0, 3).script + Expected.breath(verse, 3, 4).script, silences = intArrayOf(Expected.breath(verse, 0, 3).script.length))
        val script = stopped.script
        val at = script.indexOf('ر', stopped.spans[4])
        val words = Corrections.of(stopped, HeardScript(script, FloatArray(script.length) { 0.99f }, FloatArray(0), weights = ByteArray(script.length) { if (it == at) HeardScript.LIGHT else HeardScript.HEAVY }))
        assertTrue(2 in stopped.ends.toList(), "ends ${stopped.ends.toList()}")
        assertEquals(emptyList(), light(words))
    }
}
