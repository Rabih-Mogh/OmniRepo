package app.recitation.core

import kotlin.math.ln
import kotlin.test.Test
import kotlin.test.assertEquals

/** Reading the tajweed model's answer into the script it heard. */
class HeardScriptTest {
    private val width = HeardScript.ALPHABET.length + 1

    /** One frame of scores: the chances given, by symbol, and nothing worth the name for the rest. */
    private fun frame(vararg chances: Pair<Char?, Float>): FloatArray = FloatArray(width) { ln(1e-6f) }.also { row ->
        for ((symbol, chance) in chances) row[if (symbol == null) 0 else HeardScript.ALPHABET.indexOf(symbol) + 1] = ln(chance)
    }

    @Test
    fun `how near the model came to a letter's twin is kept with the letter`() {
        // Silence, a ط the model was sure of, a ت it was torn over with ط, a ب (which has no twin), silence.
        val frames = listOf(
            frame(null to 0.99f), frame('ط' to 0.97f, 'ت' to 0.02f), frame('ط' to 0.9f), frame(null to 0.9f),
            frame('ت' to 0.6f, 'ط' to 0.38f), frame(null to 0.9f), frame('ب' to 0.99f), frame(null to 0.99f),
        )
        val heard = HeardScript.read(frames.flatMap { it.toList() }.toFloatArray(), frames.size)
        assertEquals("طتب", heard.symbols)
        assertEquals(0.97f, heard.sureness[0], 0.001f)
        assertEquals(0.02f, heard.rivals[0], 0.001f)
        assertEquals(0.38f, heard.rivals[1], 0.001f)
        assertEquals(0f, heard.rivals[2])
        assertEquals(heard.symbols.length + 1, heard.times.size)
        // Each of a pair is the other's twin; a letter outside the pairs has none.
        assertEquals('ك', HeardScript.twinOf('ق'))
        assertEquals('ق', HeardScript.twinOf('ك'))
        assertEquals(null, HeardScript.twinOf('ب'))
    }
}
