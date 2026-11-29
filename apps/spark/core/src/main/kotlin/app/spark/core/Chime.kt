package app.spark.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val C4 = 261.63
private const val E4 = 329.63
private const val C5 = 523.25
private const val E5 = 659.25
private const val G5 = 783.99
private const val A5 = 880.0
private const val C6 = 1046.5
private const val E6 = 1318.5
private const val G6 = 1568.0
private const val C7 = 2093.0

/**
 * One struck note: when it starts and how long it rings, in milliseconds, and how loud next
 * to the others. One made of [air] is a breath of noise in place of a bell, its brightness
 * sliding from [hz] to [to].
 */
private class Note(val at: Int, val hz: Double, val lasts: Int, val loud: Double = 1.0, val to: Double = hz, val air: Boolean = false)

/**
 * The app's sounds. Each is a few bell-like notes worked out from sine waves, so no sound
 * file ships with the app.
 */
enum class Chime(private val notes: List<Note>) {
    /** A light touch: an answer picked, a like. A quick blip that slides up. */
    TAP(listOf(Note(0, 660.0, 70, 0.45, to = 990.0))),

    /** A slider crossing a notch: the shortest blip there is. */
    TICK(listOf(Note(0, 1320.0, 45, 0.4))),

    /** Something arriving on the page: a reel's next line, a shape drawn in a scene. One soft pluck, played up a scale. */
    NOTE(listOf(Note(0, C5, 240, 0.5))),

    /** Something travelling: a shape moved, a page turned. A breath of air that brightens and fades. */
    SLIDE(listOf(Note(0, 500.0, 230, 0.45, to = 2600.0, air = true))),

    /** One shape becoming another: two notes sliding up together, a fifth apart. */
    MORPH(listOf(Note(0, C5, 300, 0.5, to = G5), Note(70, G5, 300, 0.35, to = C6))),

    /** Something taken away: a quick blip that falls. */
    POP(listOf(Note(0, 560.0, 100, 0.45, to = 280.0))),

    /** New reels written and in the feed: three quick notes going up. */
    ARRIVE(listOf(Note(0, E5, 160, 0.7), Note(80, G5, 160, 0.7), Note(160, C6, 420, 0.7))),

    /** A puzzle's answer shown: one note. */
    REVEAL(listOf(Note(0, A5, 280, 0.6))),

    /** A right answer: two notes going up. */
    RIGHT(listOf(Note(0, G5, 260), Note(90, C6, 400))),

    /** A wrong answer: two low notes going down, soft. */
    WRONG(listOf(Note(0, E4, 180, 0.6), Note(110, C4, 320, 0.6))),

    /** A lesson finished: a chord climbed a note at a time. */
    FINISH(listOf(Note(0, C5, 300), Note(90, E5, 300), Note(180, G5, 300), Note(270, C6, 650))),

    /** The day's goal reached: the same climb an octave up, left to ring. */
    GOAL(listOf(Note(0, G5, 400), Note(100, C6, 400), Note(200, E6, 450), Note(300, G6, 600), Note(420, C7, 800, 0.5)));

    /** The sound as samples, [RATE] to the second. It starts and ends on silence. */
    fun samples(): ShortArray {
        val mix = DoubleArray(notes.maxOf { it.at + it.lasts } * RATE / 1000)
        for (note in notes) {
            val from = note.at * RATE / 1000
            val length = note.lasts * RATE / 1000
            var phase = 0.0
            // The same hiss every time, so the sound is the same on every phone.
            val hiss = Random(7)
            var breath = 0.0
            for (i in 0 until length) {
                val along = i / length.toDouble()
                if (note.air) {
                    // Noise with its top taken off, less of it as the note goes on; it swells and dies away with no edge.
                    val open = 1 - exp(-2 * PI * (note.hz + (note.to - note.hz) * along) / RATE)
                    breath += open * (hiss.nextDouble(-1.0, 1.0) - breath)
                    mix[from + i] += note.loud * sin(PI * along).pow(2) * breath
                    continue
                }
                phase += 2 * PI * (note.hz + (note.to - note.hz) * along) / RATE
                // A bell: struck at once, dying away, its overtones dying sooner.
                val struck = minOf(1.0, i / EDGE)
                val closing = minOf(1.0, (length - 1 - i) / EDGE)
                val tone = sin(phase) + 0.3 * sin(2 * phase) * exp(-10 * along) + 0.1 * sin(3 * phase) * exp(-14 * along)
                mix[from + i] += note.loud * struck * closing * exp(-5 * along) * tone
            }
        }
        val scale = LOUDEST * notes.maxOf { it.loud } / mix.maxOf(::abs) * Short.MAX_VALUE
        return ShortArray(mix.size) { (mix[it] * scale).toInt().toShort() }
    }

    /** The sound as a WAV file. */
    fun wav(): ByteArray {
        val samples = samples()
        val out = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray(Charsets.US_ASCII)).putInt(36 + samples.size * 2).put("WAVE".toByteArray(Charsets.US_ASCII))
        // One channel of 16-bit samples, uncompressed.
        out.put("fmt ".toByteArray(Charsets.US_ASCII)).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        out.put("data".toByteArray(Charsets.US_ASCII)).putInt(samples.size * 2)
        samples.forEach(out::putShort)
        return out.array()
    }

    companion object {
        const val RATE = 22050

        /** The loudest any sound gets, as a share of what the samples can hold. */
        const val LOUDEST = 0.8

        // The samples a note takes to come in and to go out, so it doesn't click.
        private const val EDGE = RATE * 4 / 1000.0

        // The notes of a scale above the first, in semitones, as far as a fifth.
        private val CLIMB = listOf(0, 2, 4, 5, 7)

        /**
         * How much faster, and so how much higher, [RIGHT] is played after [run] right
         * answers in a row before it: a note up the scale for each, as far as a fifth.
         */
        fun climb(run: Int): Float = 2.0.pow(CLIMB[run.coerceIn(0, CLIMB.lastIndex)] / 12.0).toFloat()

        // A scale with no note that jars against another, so that any run of its notes is a tune. It runs
        // from a fourth below the sound's own note to an octave above: as far as a phone will bend a sound.
        private val TUNE = listOf(-5, -3, 0, 2, 4, 7, 9, 12)

        /**
         * How much faster, and so how much higher, a sound is played as the [step]th of a
         * run of things arriving: the next note of the tune for each, and round its upper
         * notes again once the top is reached.
         */
        fun tune(step: Int): Float {
            val at = if (step < TUNE.size) maxOf(0, step) else 3 + (step - TUNE.size) % (TUNE.size - 3)
            return 2.0.pow(TUNE[at] / 12.0).toFloat()
        }

        /** How much higher a slider's tick sounds [along] its line (0 to 1): an octave from end to end. */
        fun pitch(along: Float): Float = 2.0.pow(along.coerceIn(0f, 1f) - 0.5).toFloat()
    }
}
