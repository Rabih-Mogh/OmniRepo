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

    /** One frame of the model's scores on weight: the likeliest of nothing (0), heavy (1), light (2), slightly heavy (3). */
    private fun weight(best: Int) = FloatArray(HeardScript.WEIGHT_WIDTH) { if (it == best) ln(0.97f) else ln(0.01f) }

    @Test
    fun `each sound's weight is what the model wrote nearest to where the sound begins`() {
        // A ر at frame 1 and its a at 3; then, ten frames of silence on, a ر at 14 and a ك at 16.
        val sounds = mapOf(1 to 'ر', 3 to 'َ', 14 to 'ر', 16 to 'ك')
        val frames = List(22) { t -> sounds[t]?.let { frame(it to 0.99f) } ?: frame(null to 0.99f) }
        // On weight it wrote: heavy at frame 2 and held it, light at 4, slightly heavy at 15, and nothing after.
        val written = mapOf(2 to 1, 3 to 1, 4 to 2, 15 to 3)
        val weights = List(22) { t -> weight(written[t] ?: 0) }
        val heard = HeardScript.read(frames.flatMap { it.toList() }.toFloatArray(), frames.size, weights.flatMap { it.toList() }.toFloatArray())
        assertEquals("رَرك", heard.symbols)
        // The first ر: heavy, written a frame after it began.
        assertEquals(HeardScript.HEAVY, heard.weights[0])
        assertEquals(false, heard.light(0))
        // The second ر: slightly heavy counts as heavy. The ك after it takes the same word, a frame away.
        assertEquals(HeardScript.HEAVY, heard.weights[2])
        assertEquals(HeardScript.HEAVY, heard.weights[3])
        // Light is light.
        val light = HeardScript.read(frames.flatMap { it.toList() }.toFloatArray(), frames.size, List(22) { t -> weight(if (t == 1 || t == 14) 2 else 0) }.flatMap { it.toList() }.toFloatArray())
        assertEquals(true, light.light(0))
        assertEquals(true, light.light(2))
        // A word on weight more than a few frames from a sound is not about it.
        val far = HeardScript.read(frames.flatMap { it.toList() }.toFloatArray(), frames.size, List(22) { t -> weight(if (t == 1) 2 else 0) }.flatMap { it.toList() }.toFloatArray())
        assertEquals(true, far.light(0))
        assertEquals(HeardScript.UNSAID, far.weights[2])
        // A model with no such output says nothing of weight, and nothing is taken for light.
        val none = HeardScript.read(frames.flatMap { it.toList() }.toFloatArray(), frames.size)
        assertEquals(0, none.weights.size)
        assertEquals(false, none.light(0))
    }
}
