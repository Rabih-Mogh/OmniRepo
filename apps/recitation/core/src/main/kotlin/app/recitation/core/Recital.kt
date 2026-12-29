package app.recitation.core

/**
 * Everything a reciter says for one surah, as a run of sounds: the two opening formulas
 * (which a recording may or may not include), then every verse.
 */
class Recital(surah: Int, verses: List<List<String>>, withOpening: Boolean = true) {

    val phones: List<Phone>

    /** Which word each sound belongs to. Words of the opening formulas come first and have negative numbers. */
    internal val wordOf: IntArray

    /** How many words each verse has. */
    private val verseSizes: IntArray = IntArray(verses.size) { verses[it].size }

    /**
     * For each word, where its last letter ends when that letter is merged into the next
     * word's first (see [Phonemizer.mergedInto]); -1 for every other word.
     */
    private val mergedEnd: IntArray = verses.flatMap { verse -> verse.indices.map { Phonemizer.mergedInto(verse[it], verse.getOrNull(it + 1)) } }.toIntArray()

    init {
        val all = ArrayList<Phone>()
        val words = ArrayList<Int>()
        var opening = -1
        fun formula(text: String) {
            for (word in Phonemizer.verse(text.split(' '))) {
                // Optional throughout: the recording may start straight at the first verse.
                for (phone in word) {
                    all += phone.copy(optional = true)
                    words += opening
                }
                opening--
            }
        }
        // Not before verses from the middle of a surah, heard again by themselves; nor before a text that isn't a surah.
        val opens = withOpening && surah in 1..SURAHS.size
        if (opens) formula(ISTIADHA)
        // Al-Fatihah's first verse is the basmala itself; At-Tawbah has none.
        if (opens && surah != 1 && surah != 9) formula(BASMALA)
        var word = 0
        for (verse in verses) {
            for (phones in Phonemizer.verse(verse)) {
                for (phone in phones) {
                    all += phone
                    words += word
                }
                word++
            }
        }
        phones = all
        wordOf = words.toIntArray()
    }

    /**
     * Places every word against the whole of what the model heard: [rows], and the model
     * frame each came from. Passages the reciter said twice are found too (see [Repeats]).
     * Null if the recording is too short to hold the surah.
     */
    fun place(rows: FloatArray, frameOfRow: IntArray, hamzas: ((due: Int, heard: Int) -> Unit)? = null): Timings? {
        val aligner = Aligner(rows, phones)
        val path = aligner.path() ?: return null
        val starts = aligner.starts(path)
        // How many hamzas the text has, and how many of them were heard as hamzas: Hafs says
        // all of his, and a reading that eases the hamza (Warsh moves its vowel on to the
        // letter before, or turns it to a long vowel) says about one in five of them otherwise.
        if (hamzas != null) {
            var due = 0
            var heard = 0
            for ((i, phone) in phones.withIndex()) {
                // Of the surah's own words: the opening formulas are said by some reciters and not by others.
                if (phone.sound != Sound.HAMZA || wordOf[i] < 0) continue
                due++
                if (starts[i] >= 0 && aligner.score(i, starts[i]) > HAMZA_HEARD) heard++
            }
            hamzas(due, heard)
        }
        val repeats = Repeats.find(phones, ordinal, rows, path, starts).mapNotNull { pass -> repeat(pass, frameOfRow) }
        val once = build(starts, frameOfRow, aligner::score, true, phones.size, Timings.COMPLETE)
        return Timings(once.verses, once.clarity, once.heardMs, repeats, method = Timings.METHOD)
    }

    /**
     * Roughly where each verse begins in a recording, in ms, before any of it has been
     * listened to: from where the reciter pauses and how long the recording is (see [Sketch]).
     */
    fun sketch(pauses: List<IntRange>, totalMs: Int): IntArray {
        val sounds = IntArray(verseSizes.size)
        var verse = 0
        var left = verseSizes.getOrElse(0) { 0 }
        var word = -1
        for (w in wordOf) {
            if (w < 0) continue
            if (w != word) {
                word = w
                while (left == 0 && verse < verseSizes.size - 1) left = verseSizes[++verse]
                left--
            }
            sounds[verse]++
        }
        // The basmala a surah opens with is taken with its first verse, which so begins the
        // recording. Whether the reciter also says the isti'adha can't be told without listening.
        if (sounds.isNotEmpty() && wordOf.any { it < 0 }) sounds[0] += basmalaSounds
        return Sketch.starts(sounds, pauses, totalMs)
    }

    private val basmalaSounds: Int by lazy { if (wordOf.count { it < 0 } > istiadhaSounds) wordOf.count { it < 0 } - istiadhaSounds else 0 }
    private val istiadhaSounds: Int by lazy { Phonemizer.verse(ISTIADHA.split(' ')).sumOf { it.size } }

    /** A hamza was heard where the model gave it at least this score at the place the aligner put it (as [Timings.clarity] counts a sound). */
    private val HAMZA_HEARD = -2.3f

    /** Words numbered in order, the opening formulas included, for telling where one ends. */
    private val ordinal: IntArray by lazy {
        IntArray(wordOf.size).also { for (i in 1 until wordOf.size) it[i] = it[i - 1] + if (wordOf[i] != wordOf[i - 1]) 1 else 0 }
    }

    /**
     * The words in a stretch of the recording that was heard out of turn (see [Locator]):
     * [around] is how far through the recording it begins, 0..1. Null if they can't be told.
     */
    fun locate(rows: FloatArray, frameOfRow: IntArray, around: Float): Repeat? =
        Locator.find(phones, ordinal, rows, around)?.let { repeat(it, frameOfRow) }

    /** The words of one more pass over a passage, from the row each of its sounds began at. */
    private fun repeat(pass: List<Pair<Int, Int>>, frameOfRow: IntArray): Repeat? {
        val words = ArrayList<WordTiming>()
        var first = -1
        var i = 0
        while (i < pass.size) {
            val word = wordOf[pass[i].first]
            var end = i
            while (end < pass.size && wordOf[pass[end].first] == word) end++
            // The opening formulas have no words on the page.
            if (word >= 0) {
                if (first < 0) first = word
                val reached = ArrayList<Int>()
                for ((sound, row) in pass.subList(i, end)) {
                    if (reached.isEmpty() || phones[sound].upTo > reached[reached.size - 2]) {
                        reached += phones[sound].upTo
                        reached += maxOf(0, frameOfRow[row] * SoundColumns.FRAME_MS - LEAD_MS)
                    }
                }
                words += WordTiming(reached[1], reached.toIntArray())
            }
            i = end
        }
        return if (words.isEmpty()) null else Repeat(first, words)
    }

    /**
     * When each word starts, from an alignment: [starts] is [Aligner.align]'s answer and
     * [frameOfRow] the model frame each kept row came from.
     */
    fun timings(starts: IntArray, frameOfRow: IntArray, aligner: Aligner): Timings =
        build(starts, frameOfRow, aligner::score, true, phones.size, Timings.COMPLETE)

    /**
     * The same while the recording is still being listened to: only the first [sounds]
     * sounds have been placed, and the model has heard as far as [heardMs]. The answer
     * holds the words placed so far and nothing after them. [rows] are the rows heard so far.
     */
    fun timingsSoFar(starts: IntArray, frameOfRow: IntArray, rows: FloatArray, sounds: Int, heardMs: Int, again: List<List<Pair<Int, Int>>> = emptyList()): Timings {
        val width = SoundColumns.WIDTH
        val once = build(starts, frameOfRow, { sound, row -> rows[row * width + phones[sound].sound.ordinal + 1] }, false, sounds, heardMs)
        return if (again.isEmpty()) once else Timings(once.verses, once.clarity, once.heardMs, again.mapNotNull { repeat(it, frameOfRow) })
    }

    /**
     * Looks for passages said again in what has been placed so far of a recording still
     * being listened to: [Repeats.find], from row [fromRow] on, over [starts], which it
     * puts right.
     */
    internal fun again(rows: FloatArray, starts: IntArray, fromRow: Int, read: (u: Int, v: Int, toRow: Int, found: List<List<Pair<Int, Int>>>) -> Unit) {
        Repeats.find(phones, ordinal, rows, IntArray(0), starts, fromRow, read)
    }

    /**
     * [heard] is how well a sound was heard at a row; [whole] whether the whole recording
     * has been heard, so that how clearly the surah was heard can be told.
     */
    private fun build(starts: IntArray, frameOfRow: IntArray, heard: (sound: Int, row: Int) -> Float, whole: Boolean, sounds: Int, heardMs: Int): Timings {
        val total = verseSizes.sum()
        val wordStart = IntArray(total) { -1 }
        val letters = Array(total) { ArrayList<Int>() }
        var clear = 0
        var required = 0
        var placed = 0 // words of the surah whose every sound has been placed
        var i = 0
        while (i < phones.size) {
            val word = wordOf[i]
            var end = i
            while (end < phones.size && wordOf[end] == word) end++
            if (end > sounds) break // this word is still being listened to
            if (word >= 0) {
                var first = -1
                var second = -1
                var firstOptional = false
                for (p in i until end) {
                    val row = starts[p]
                    if (!phones[p].optional) {
                        required++
                        if (row >= 0 && whole && heard(p, row) > CLEAR) clear++
                    }
                    if (row < 0) continue
                    val ms = maxOf(0, frameOfRow[row] * SoundColumns.FRAME_MS - LEAD_MS)
                    if (first < 0) {
                        // A word that opens on a held consonant begins where the hold is let go.
                        first = if (phones[p].sound in HELD) maxOf(0, frameOfRow[released(p, row, starts, sounds, frameOfRow, heard)] * SoundColumns.FRAME_MS - LEAD_MS) else ms
                        firstOptional = phones[p].optional
                        // Until then the hold is the word before's: where that word's last letter is merged
                        // into this one's first (the ن of «مِن نِّعْمَةٍ»), it is that letter the hold is on, and
                        // the light goes to it for as long as the hold lasts, rather than staying a letter behind.
                        val before = if (word > 0) letters[word - 1] else null
                        val merged = if (word > 0) mergedEnd[word - 1] else -1
                        if (first > ms && merged >= 0 && before != null && before.isNotEmpty() && merged > before[before.size - 2]) {
                            before += merged
                            before += maxOf(ms, before[before.size - 2])
                        }
                    } else if (second < 0) {
                        second = ms
                    }
                    val reached = letters[word]
                    if (reached.isEmpty() || phones[p].upTo > reached[reached.size - 2]) {
                        reached += phones[p].upTo
                        reached += ms
                    }
                }
                // A sound that may be left out can be "heard" in the tail of the word before;
                // don't let it pull the start far ahead of the word's next sound.
                if (firstOptional && second >= 0) first = maxOf(first, second - MAX_LEAD_IN_MS)
                wordStart[word] = first
                placed = word + 1
            }
            i = end
        }
        // A word with nothing placed (it shouldn't happen) starts with the one after it.
        var next = -1
        for (w in placed - 1 downTo 0) {
            if (wordStart[w] < 0) wordStart[w] = next else next = wordStart[w]
        }
        var before = 0
        for (w in 0 until placed) {
            if (wordStart[w] < before) wordStart[w] = before
            before = wordStart[w]
        }
        var w = 0
        val verses = ArrayList<List<WordTiming>>()
        for (size in verseSizes) {
            if (w >= placed) break
            verses += List(minOf(size, placed - w)) {
                val start = wordStart[w]
                val reached = letters[w]
                // Letters fill in from the word's start, never before it.
                for (k in 1 until reached.size step 2) if (reached[k] < start) reached[k] = start
                WordTiming(start, reached.toIntArray()).also { w++ }
            }
        }
        // How clearly the surah was heard is only known once all of it has been.
        val clarity = if (!whole) 1f else if (required == 0) 0f else clear.toFloat() / required
        return Timings(verses, clarity, heardMs)
    }

    /**
     * The row at which the consonant [sound], which a word opens with and which was first
     * heard at [row], is let go into the word. The model writes a held sound once for every
     * count of it: a nun or a tanween merged into the next word's first letter is that
     * letter held through the nose for two counts, and a doubled ل or sun letter is held
     * too. The hold is the end of the word before as much as the start of this one, and
     * the word is taken to begin where it ends: at the last time the sound is written
     * before the word's next sound, if it is written again after a gap.
     */
    private fun released(sound: Int, row: Int, starts: IntArray, sounds: Int, frameOfRow: IntArray, heard: (Int, Int) -> Float): Int {
        var next = sound + 1
        while (next < sounds && starts[next] < 0) next++
        val until = if (next < sounds) starts[next] else minOf(frameOfRow.size, row + HOLD_ROWS)
        var last = row
        var at = row
        for (r in row + 1 until until) {
            if (heard(sound, r) <= CLEAR) continue
            if (frameOfRow[r] - frameOfRow[at] > HOLD_GAP) last = r
            at = r
        }
        return last
    }

    companion object {
        const val ISTIADHA = "أَعُوذُ بِٱللَّهِ مِنَ ٱلشَّيْطَـٰنِ ٱلرَّجِيمِ"
        const val BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"

        /**
         * The model marks a sound a little after it begins, about 100 ms on recitations
         * with published timings. Lighting a word up slightly early also reads better than late.
         */
        const val LEAD_MS = 100

        private const val MAX_LEAD_IN_MS = 400

        /** The sounds a word may open on held: the consonants. */
        private val HELD = Sound.entries.toSet() - setOf(Sound.A, Sound.AA, Sound.I, Sound.II, Sound.U, Sound.UU, Sound.LINK)

        /** How many frames apart two writings of a held sound are, at least: more than the frames one writing spreads over. */
        private const val HOLD_GAP = 4

        /** How many rows after a recording's last sound are looked at for its being held. */
        private const val HOLD_ROWS = 60

        /** A sound scoring above this (about one chance in ten) counts as clearly heard. */
        private const val CLEAR = -2.3f
    }
}

/**
 * When a word starts in the recording, and when each of its letters is reached: pairs of
 * (letters so far, ms). The sound that starts at a pair's time is written by the letters
 * between the pair before and this one.
 */
class WordTiming(val startMs: Int, val letters: IntArray) {

    /**
     * Where in the word the reciter is at [ms]: uttering the characters from [Uttered.from]
     * up to [Uttered.to], [Uttered.fraction] of the way through them. It also says where
     * the stretch uttered just before began and how long ago this one took over, so a
     * marker can glide from one to the next instead of jumping. [endMs] is when the next
     * word starts. Null if the word has no letter timings.
     */
    fun utteredAt(ms: Int, endMs: Int): Uttered? {
        if (letters.isEmpty()) return null
        val count = letters.size / 2
        var k = 0
        while (k + 1 < count && letters[2 * k + 3] <= ms) k++
        val from = if (k == 0) 0 else letters[2 * k - 2]
        val to = letters[2 * k]
        val start = letters[2 * k + 1]
        // The last sound lasts until the next word, but a breath after it isn't part of it.
        val end = if (k + 1 < count) letters[2 * k + 3] else minOf(maxOf(endMs, start + 1), start + LONGEST_LAST_SOUND_MS)
        val fraction = if (end <= start) 1f else ((ms - start).toFloat() / (end - start)).coerceIn(0f, 1f)
        // The stretch before this one ran from where the one before it ended, up to [from].
        val before = if (k <= 1) 0 else letters[2 * k - 4]
        return Uttered(from, to, fraction, if (k == 0) from else before, maxOf(0, ms - start))
    }

    /**
     * The word's sounds in order: the characters each is written by and when it is uttered.
     * [endMs] is when the next word starts; the last sound ends there, or sooner where a
     * breath follows it (see [utteredAt]). Empty if the word has no letter timings.
     */
    fun sounds(endMs: Int): List<Sounded> {
        val count = letters.size / 2
        return List(count) { k ->
            val start = letters[2 * k + 1]
            val end = if (k + 1 < count) letters[2 * k + 3] else minOf(maxOf(endMs, start + 1), start + LONGEST_LAST_SOUND_MS)
            Sounded(if (k == 0) 0 else letters[2 * k - 2], letters[2 * k], start, maxOf(end, start))
        }
    }

    /**
     * When the characters from [from] up to [to] are uttered, in ms: from the start of the
     * sound that writes the first of them to the end of the one that writes the last. Null
     * if the word has no letter timings, or none of its sounds writes them.
     */
    fun heldOver(from: Int, to: Int, endMs: Int): IntRange? = sounds(endMs).heldOver(from, to)

    private companion object {
        const val LONGEST_LAST_SOUND_MS = 1200
    }
}

/** A sound of a word: uttered from [startMs] to [endMs], and written by the characters from [from] up to [to]. */
data class Sounded(val from: Int, val to: Int, val startMs: Int, val endMs: Int) {
    val ms: Int get() = endMs - startMs
}

/** See [WordTiming.heldOver]: the same, of a word's sounds already at hand. */
fun List<Sounded>.heldOver(from: Int, to: Int): IntRange? {
    val over = filter { it.from < maxOf(to, from + 1) && from < it.to }
    return if (over.isEmpty()) null else over.first().startMs..over.last().endMs
}

/**
 * See [WordTiming.utteredAt]. [before] is where the stretch uttered just before this one
 * began (it ended at [from]); it equals [from] for a word's first stretch. [sinceMs] is how
 * long ago this stretch began.
 */
data class Uttered(val from: Int, val to: Int, val fraction: Float, val before: Int = from, val sinceMs: Int = 0)

/**
 * The timing of every word of a surah in one recording, or, while the recording is still
 * being listened to, of the words placed so far ([heardMs] says how far that is).
 * [clarity]: the share of sounds the model heard clearly where the alignment put them. A
 * good match scores about 0.9 and a muffled old recording about 0.7; the wrong surah, or a
 * recording that stops half way, scores under 0.6. [repeats]: passages the reciter said
 * once more, each with its own timings; [verses] has every word once.
 */
class Timings(
    val verses: List<List<WordTiming>>,
    val clarity: Float,
    val heardMs: Int = COMPLETE,
    val repeats: List<Repeat> = emptyList(),
    /**
     * While the recording is still being listened to: the stretches of it, in ms, that were
     * heard out of turn because they were being played, beyond [heardMs]. Their words are
     * among [repeats].
     */
    val ahead: List<IntRange> = emptyList(),
    /**
     * Roughly where each verse begins, in ms, from a quick look over the recording before
     * it was listened to (see [Sketch]): for going to verses whose words aren't placed yet.
     */
    val sketch: IntArray? = null,
    /**
     * Which way of placing the words these were made by ([METHOD] for the way it is done
     * now; 0 for an earlier one, or while the recording is still being listened to): a
     * recording placed an earlier way is listened to again by itself, in time.
     */
    val method: Int = 0,
) {

    /** False while the recording is still being listened to: [verses] then stops at the last word placed. */
    val complete: Boolean get() = heardMs == COMPLETE

    /** Whether the recording is this surah. Not judged until all of it has been heard. */
    val matches: Boolean get() = !complete || clarity >= GOOD_ENOUGH

    /** When verse [verse] (counting from 0) begins: by its first word if that is placed, or else roughly, by the sketch. */
    fun startOfVerse(verse: Int): Int? = verses.getOrNull(verse)?.firstOrNull()?.startMs ?: sketch?.getOrNull(verse)

    /** These timings with [sketch] to go by where words aren't placed. */
    fun sketched(sketch: IntArray?): Timings = if (sketch == null) this else Timings(verses, clarity, heardMs, repeats, ahead, sketch, method)

    /**
     * When verses [first] to [last] (counting from 0) are recited, with [margin] ms to spare
     * either side: from the first's first word to the first word after the last. Null if
     * they haven't been placed.
     */
    fun spanOf(first: Int, last: Int, margin: Int = 3000): IntRange? {
        val start = verses.getOrNull(first)?.firstOrNull()?.startMs ?: return null
        if (verses.getOrNull(last).isNullOrEmpty()) return null
        val after = verses.drop(last + 1).firstOrNull { it.isNotEmpty() }?.first()?.startMs
        return maxOf(0, start - margin)..(after?.plus(margin) ?: Int.MAX_VALUE)
    }

    /**
     * These timings with the verses from [first] on replaced by [part]'s: verses heard again
     * by themselves, from [offsetMs] into the recording. Passages said again inside them go
     * with them; the rest stay as they were.
     */
    fun with(first: Int, part: Timings, offsetMs: Int): Timings {
        fun moved(t: WordTiming) = WordTiming(t.startMs + offsetMs, IntArray(t.letters.size) { if (it % 2 == 1) t.letters[it] + offsetMs else t.letters[it] })
        val count = minOf(part.verses.size, verses.size - first)
        val before = verses.take(first).sumOf { it.size }
        val replaced = verses.subList(first, first + count).sumOf { it.size }
        val kept = repeats.filter { it.first + it.words.size <= before || it.first >= before + replaced }
        val again = part.repeats.map { Repeat(it.first + before, it.words.map(::moved)) }
        return Timings(verses.take(first) + part.verses.take(count).map { it.map(::moved) } + verses.drop(first + count), clarity, heardMs, kept + again, ahead, sketch, method)
    }

    /** The verse (counting from 0) being recited at [ms]: the last one whose first word has started. */
    fun verseAt(ms: Int): Int {
        var verse = 0
        for ((v, words) in verses.withIndex()) {
            val start = words.firstOrNull()?.startMs ?: continue
            if (start <= ms) verse = v else break
        }
        return verse
    }

    /**
     * One line for the clarity, how far the listening has got (-1 once it is done) and the way the words were placed, then
     * one per verse: words apart by spaces, numbers by commas. Then one line for each
     * passage said again: "R", the number of its first word, and its words the same way.
     * And, while there are any, a line for the stretches heard out of turn, "A" and each
     * one's start and end; a line for the sketch: "S" and each verse's rough start; and a
     * line for which passage each verse is: "O" and their numbers.
     */
    fun encode(): String = buildString {
        append(clarity).append(' ').append(heardMs).append(' ').append(method).append('\n')
        for (verse in verses) {
            verse.joinTo(this, " ") { w -> (listOf(w.startMs) + w.letters.toList()).joinToString(",") }
            append('\n')
        }
        for (repeat in repeats) {
            append("R ").append(repeat.first).append(' ')
            repeat.words.joinTo(this, " ") { w -> (listOf(w.startMs) + w.letters.toList()).joinToString(",") }
            append('\n')
        }
        if (ahead.isNotEmpty()) append("A ").append(ahead.joinToString(",") { "${it.first}-${it.last + 1}" }).append('\n')
        sketch?.let { append("S ").append(it.joinToString(",")).append('\n') }
    }

    companion object {
        const val GOOD_ENOUGH = 0.65f

        /**
         * The way the words are placed now: 1 since a short word at the start of a passage said again stopped being missed;
         * 2 since a letter merged into the next word is lit through the hold, and a short word said twice is found.
         */
        const val METHOD = 2

        /** [heardMs] when the whole recording has been listened to. */
        const val COMPLETE = -1

        fun decode(text: String): Timings {
            val lines = text.trimEnd('\n').split('\n')
            fun words(line: String) = if (line.isEmpty()) emptyList() else line.split(' ').map { word ->
                val numbers = word.split(',').map(String::toInt)
                WordTiming(numbers[0], numbers.drop(1).toIntArray())
            }
            val sketch = lines.firstOrNull { it.startsWith("S ") }?.removePrefix("S ")?.split(',')?.mapNotNull(String::toIntOrNull)?.toIntArray()
            val ahead = lines.firstOrNull { it.startsWith("A ") }?.removePrefix("A ")?.split(',')?.mapNotNull { stretch ->
                val from = stretch.substringBefore('-').toIntOrNull() ?: return@mapNotNull null
                val until = stretch.substringAfter('-').toIntOrNull() ?: return@mapNotNull null
                from until until
            }.orEmpty()
            // (Lines "O", "W" and "K" are what versions up to 1.107 kept for a recording of the adhkar: passed over.)
            val (again, once) = lines.drop(1).filter { !it.startsWith("S ") && !it.startsWith("A ") && !it.startsWith("O ") && it != "O" && !it.startsWith("W ") && !it.startsWith("K ") }.partition { it.startsWith("R ") }
            val repeats = again.map { line ->
                val rest = line.removePrefix("R ")
                Repeat(rest.substringBefore(' ').toInt(), words(rest.substringAfter(' ', "")))
            }
            val head = lines[0].split(' ')
            return Timings(once.map(::words), head[0].toFloat(), head.getOrNull(1)?.toInt() ?: COMPLETE, repeats, ahead, sketch, head.getOrNull(2)?.toIntOrNull() ?: 0)
        }
    }
}
