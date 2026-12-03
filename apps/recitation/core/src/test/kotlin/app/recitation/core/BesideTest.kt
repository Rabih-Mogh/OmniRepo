package app.recitation.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A reader's recital beside a reciter's: each voice's line word by word about its own middle, its length and its reach. */
class BesideTest {
    private val rate = Pitch.SAMPLE_RATE

    /** Notes one after another, each [seconds] long, at these many semitones above [base] Hz; null is a silence. */
    private fun sung(base: Float, seconds: Float, vararg semitones: Float?): FloatArray {
        val each = (seconds * rate).toInt()
        val out = FloatArray(each * semitones.size)
        var phase = 0.0
        for ((n, note) in semitones.withIndex()) {
            if (note == null) continue
            val hz = base * 2.0.pow(note / 12.0)
            for (i in 0 until each) {
                phase += 2 * PI * hz / rate
                out[n * each + i] = (0.3 * sin(phase)).toFloat()
            }
        }
        return out
    }

    private fun words(seconds: Float, count: Int, from: Int = 0) = List(count) { Beside.Span((from + it) * seconds, (from + it + 1) * seconds) }

    /** The middle of each word's stretch of a line. */
    private fun middles(voice: Beside.Voice) = List(voice.line.size / Beside.PER_WORD) { voice.line[it * Beside.PER_WORD + Beside.PER_WORD / 2] }

    @Test
    fun aLineIsEachWordsNoteAboutTheVoicesOwnMiddle() {
        // Three words, half a second each: the middle note, four semitones up, three down.
        val voice = Beside.voice(Beside.pitches(sung(150f, 0.5f, 0f, 4f, -3f)), words(0.5f, 3))
        assertEquals(3 * Beside.PER_WORD, voice.line.size)
        assertTrue(voice.sung)
        val notes = middles(voice)
        assertTrue(abs(notes[0]) < 0.3f, "first ${notes[0]}")
        assertTrue(abs(notes[1] - 4f) < 0.3f, "second ${notes[1]}")
        assertTrue(abs(notes[2] + 3f) < 0.3f, "third ${notes[2]}")
        // It took a second and a half, and reached over seven semitones.
        assertTrue(abs(voice.seconds - 1.5f) < 0.15f, "seconds ${voice.seconds}")
        assertTrue(abs(voice.span - 7f) < 0.5f, "span ${voice.span}")
    }

    @Test
    fun theSameMelodyAnOctaveApartAndAtAnotherPaceIsTheSameLine() {
        // A low voice, slowly; a high one, twice as fast, with a breath before it begins.
        val low = Beside.voice(Beside.pitches(sung(110f, 0.8f, 0f, 2f, 5f, 2f)), words(0.8f, 4))
        val high = Beside.voice(Beside.pitches(sung(220f, 0.4f, null, 0f, 2f, 5f, 2f)), words(0.4f, 4, from = 1))
        for ((a, b) in middles(low).zip(middles(high))) assertTrue(abs(a - b) < 0.4f, "$a against $b")
        val both = Beside.Both(reader = high, reciter = low)
        // Twice as fast: half the time.
        assertTrue(abs(both.pace - 0.5f) < 0.08f, "pace ${both.pace}")
        // The breath before the first word is not part of how long it took.
        assertTrue(abs(high.seconds - 1.6f) < 0.15f, "seconds ${high.seconds}")
    }

    @Test
    fun whereThereIsNoVoiceOrAWordsPlaceIsNotKnownTheLineBreaks() {
        // The second word is silence; the third's place isn't known.
        val voice = Beside.voice(Beside.pitches(sung(150f, 0.5f, 0f, null, 3f, 0f)), listOf(Beside.Span(0f, 0.5f), Beside.Span(0.5f, 1f), null, Beside.Span(1.5f, 2f)))
        val notes = middles(voice)
        assertTrue(!notes[0].isNaN() && notes[1].isNaN() && notes[2].isNaN() && !notes[3].isNaN())
        // No voice at all: no line, no length, and nothing to set beside anything.
        val silent = Beside.voice(Beside.pitches(FloatArray(rate)), words(0.5f, 2))
        assertTrue(!silent.sung && silent.seconds == 0f && silent.line.all { it.isNaN() })
        assertNull(Beside.both(FloatArray(rate), words(0.5f, 2), FloatArray(rate), words(0.5f, 2)))
        assertNotNull(Beside.both(sung(150f, 0.5f, 0f, 2f), words(0.5f, 2), FloatArray(rate), words(0.5f, 2)))
    }

    /** A recording whose sample n is n, read 1,000 at a time; a jump lands at the start of the block asked for. */
    private class Counting(override val total: Long) : Samples {
        override var position = 0L
        private var next = 0L
        override fun seekTo(sample: Long) { next = sample / 1000 * 1000 }
        override fun read(): FloatArray? {
            if (next >= total) return null
            val n = minOf(1000L, total - next).toInt()
            val out = FloatArray(n) { (next + it).toFloat() }
            next += n
            position = next
            return out
        }
    }

    @Test
    fun aStretchOfARecordingIsExactlyTheSamplesAskedFor() {
        assertContentEquals(FloatArray(3000) { 2500f + it }, Counting(10_000).stretch(2500, 5500))
        assertContentEquals(FloatArray(700) { it.toFloat() }, Counting(10_000).stretch(0, 700))
        // The recording ends first: what there is of it.
        assertContentEquals(FloatArray(500) { 9500f + it }, Counting(10_000).stretch(9500, 12_000))
        assertEquals(0, Counting(10_000).stretch(20_000, 21_000).size)
    }
}
