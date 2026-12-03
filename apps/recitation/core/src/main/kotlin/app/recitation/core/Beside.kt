package app.recitation.core

/**
 * A reader's recital of a verse set beside a reciter's: how long each took, how far each
 * voice moved, and the rise and fall of each, word by word.
 *
 * The two can't be laid over one another by the clock: one is slower, one pauses where
 * the other doesn't. So each voice's line is cut at its own words (the reciter's from
 * the recording's timings, the reader's from where the model heard each word) and every
 * word is given the same width in both: what stands over a word in one line was sung on
 * that word in the other. Nor can they be compared note for note: a man's voice and a
 * child's are an octave apart. Each line is drawn about its own middle note, so it is the
 * shape that is compared, not the height.
 *
 * It is for learning by ear, by imitation. None of it is a rule of tajweed, and nothing
 * here says a line is right or wrong.
 */
object Beside {
    /** How far apart the looks at a voice's pitch are, in samples: 32 ms. */
    const val HOP = 512

    /** How many points a word's stretch of a line is laid out on. */
    const val PER_WORD = 12

    /** The longest stretch looked at, in seconds: a verse longer than this is cut there. */
    const val LONGEST_SECONDS = 60

    /** A voice with fewer looks at a pitch than this has no line to speak of. */
    private const val FEWEST = 8

    /** Where a word was said in a stretch of sound, in seconds from its start. */
    class Span(val from: Float, val until: Float)

    /**
     * One voice over the verse. [line] has [PER_WORD] points for every word, in semitones
     * about the voice's own middle note; NaN where there was no voice to hear, or the
     * word's place isn't known. [seconds] is how long the verse took, from the first
     * sound of voice to the last; [span] how far the voice moved, in semitones, leaving
     * out the stray twentieth at each end.
     */
    class Voice(val line: FloatArray, val seconds: Float, val span: Float) {
        /** Whether there is a line to draw. */
        val sung: Boolean get() = line.count { !it.isNaN() } >= FEWEST
    }

    /** The reader's voice and the reciter's over the same verse. */
    class Both(val reader: Voice, val reciter: Voice) {
        /** How the reader's pace stands to the reciter's: under 1 is faster. 0 if either can't be told. */
        val pace: Float get() = if (reader.seconds > 0f && reciter.seconds > 0f) reader.seconds / reciter.seconds else 0f
    }

    /** The pitch of [sound] (16,000 samples a second) every [HOP] samples, in Hz; 0 where there is no voice. A lone wrong octave is smoothed away. */
    fun pitches(sound: FloatArray): FloatArray {
        val looks = if (sound.size < Pitch.FRAME) 0 else (sound.size - Pitch.FRAME) / HOP + 1
        return VoiceTake.smoothed(FloatArray(looks) { Pitch.at(sound, it * HOP) })
    }

    /**
     * A voice over a verse, from its [pitches] (as [pitches] gives them) and where each of
     * the verse's words was said in that sound ([words]; null for a word whose place isn't known).
     */
    fun voice(pitches: FloatArray, words: List<Span?>): Voice {
        val perSecond = Pitch.SAMPLE_RATE.toFloat() / HOP
        // Only what lies within the verse's words counts: not a breath before it, nor what follows.
        val known = words.filterNotNull().filter { it.until > it.from }
        val first = known.minOfOrNull { it.from } ?: 0f
        val last = known.maxOfOrNull { it.until } ?: 0f
        fun look(seconds: Float) = (seconds * perSecond - (Pitch.FRAME / 2f) / HOP).let { if (it < 0f) 0 else it.toInt() }
        val within = (look(first)..minOf(pitches.size - 1, look(last))).filter { pitches[it] > 0f }
        if (within.size < FEWEST) return Voice(FloatArray(words.size * PER_WORD) { Float.NaN }, 0f, 0f)
        val sorted = within.map { pitches[it] }.sorted()
        val middle = sorted[sorted.size / 2]
        val line = FloatArray(words.size * PER_WORD) { i ->
            val word = words[i / PER_WORD]
            if (word == null || word.until <= word.from) Float.NaN else {
                val at = look(word.from + (i % PER_WORD + 0.5f) / PER_WORD * (word.until - word.from))
                // The look there, or the one next to it if that one fell on a consonant.
                val hz = listOf(at, at - 1, at + 1).firstOrNull { it in pitches.indices && pitches[it] > 0f }?.let { pitches[it] }
                if (hz == null) Float.NaN else Pitch.cents(hz, middle) / 100f
            }
        }
        val low = sorted[sorted.size / 20]
        val high = sorted[sorted.size - 1 - sorted.size / 20]
        return Voice(line, (within.last() - within.first() + 1) / perSecond, Pitch.cents(high, low) / 100f)
    }

    /** The two set beside each other; null if neither has a voice to speak of. */
    fun both(reader: FloatArray, readerWords: List<Span?>, reciter: FloatArray, reciterWords: List<Span?>): Both? {
        val mine = voice(pitches(reader), readerWords)
        val theirs = voice(pitches(reciter), reciterWords)
        return if (mine.seconds <= 0f && theirs.seconds <= 0f) null else Both(mine, theirs)
    }
}

/**
 * The samples of a recording from sample [from] up to [until], read from wherever its
 * blocks fall: a jump lands on or before the sample asked for, and what comes before it
 * is left out. Shorter if the recording ends first.
 */
fun Samples.stretch(from: Long, until: Long): FloatArray {
    val out = FloatArray((until - from).coerceAtLeast(0).toInt())
    var filled = 0
    if (from > 0) seekTo(from)
    while (filled < out.size) {
        val block = read() ?: break
        // The block just read ends where the next one starts.
        val start = position - block.size
        val a = maxOf(start, from)
        val b = minOf(start + block.size, until)
        if (b > a) {
            System.arraycopy(block, (a - start).toInt(), out, (a - from).toInt(), (b - a).toInt())
            filled = (b - from).toInt()
        }
        if (start + block.size >= until) break
    }
    return if (filled == out.size) out else out.copyOf(filled)
}
