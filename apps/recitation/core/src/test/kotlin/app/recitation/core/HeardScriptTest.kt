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

    @Test
    fun `how near the model came to a clear nun is kept over the length of each sound`() {
        // Silence, a hidden nun held over three frames (the middle one quiet), a ت over two, silence.
        val frames = listOf(
            frame(null to 0.99f), frame('ں' to 0.99f, 'ن' to 1e-3f), frame(null to 0.9f, 'ن' to 1e-5f), frame('ں' to 0.99f, 'ن' to 1e-4f),
            frame('ت' to 0.99f, 'ن' to 1e-2f), frame(null to 0.99f, 'ن' to 1e-2f),
        )
        val heard = HeardScript.read(frames.flatMap { it.toList() }.toFloatArray(), frames.size)
        assertEquals("ںںت", heard.symbols)
        // Over the hidden nun, from where it began to where the ت did: the three frames' logs, averaged.
        assertEquals((ln(1e-3f) + ln(1e-5f) + ln(1e-4f)) / 3, heard.clearNun(0, 2), 0.001f)
        // Over its first sound alone: the frame it began on and the quiet one after it.
        assertEquals((ln(1e-3f) + ln(1e-5f)) / 2, heard.clearNun(0, 1), 0.001f)
        assertEquals(ln(1e-2f), heard.clearNun(2, 3), 0.001f)
        // Nothing to say outside the script, or of a script read without it.
        assertEquals(true, heard.clearNun(2, 2).isNaN())
        assertEquals(true, heard.clearNun(0, 4).isNaN())
        assertEquals(true, HeardScript(heard.symbols, heard.sureness, heard.times).clearNun(0, 2).isNaN())
    }
}
