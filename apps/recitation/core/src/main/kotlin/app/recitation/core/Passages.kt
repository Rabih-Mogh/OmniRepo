package app.recitation.core

/**
 * Finds where each of some passages is said in a recording, for a text that isn't recited
 * from end to end in one order as a surah is: the adhkar. A reciter says them in an order
 * of their own, leaves some out, says some three times or seven, and says other things in
 * between (what a dhikr is worth, the name of the programme), which belong to no passage.
 *
 * The [Aligner] can't be asked where a passage is: it places every sound somewhere, and
 * other speech costs it no more before the passage than in the middle of it, so it spreads
 * a passage over the whole recording. So a passage is first looked for roughly, in the
 * sounds the model heard written out one after another: the stretch of them that takes the
 * fewest changes to become the passage's own sounds ([Edits.within]). Its words are then
 * placed by the aligner within that stretch alone, which also says how clearly the passage
 * was heard there; if that is too little, it isn't there. Nor is it there if its opening
 * or its close was not heard: a passage that ends as another does (the basmala, and
 * «ٱلرَّحْمَٰنِ ٱلرَّحِيمِ» by itself) would else be found where only the other is said.
 *
 * The longest passage is looked for first, and again in what lies before each place it is
 * found and in what lies after, until it is found nowhere else. Then the next longest, in
 * what is left. A short passage that is also the opening of a longer one
 * («سبحان الله وبحمده») is thus not taken from inside the longer one.
 *
 * A dhikr has more wordings than one. A reciter may say «ٱللَّهُمَّ فَاطِرَ ٱلسَّمَٰوَاتِ وَٱلْأَرْضِ عَالِمَ
 * ٱلْغَيْبِ وَٱلشَّهَادَةِ» where the text has the two halves the other way round, leave a word
 * out, or end otherwise. Said so, it isn't found as above: too much of it has to be
 * changed. So a passage that was found nowhere is looked for once more, in what is left,
 * by its words: each of its words is looked for by itself, and the passage is where
 * enough of them stand close together, in whatever order ([COVERED] of its sounds, in
 * a stretch not much longer than it). It is then placed there as any other, as well as
 * it goes, and marked as said in other words ([Said.varied]): its words are lit only
 * roughly, since they are not the words being said.
 */
object Passages {

    /**
     * Passage [passage] said once: its [words]' timings, how clearly it was heard there
     * (the share of its sounds, as [Timings.clarity]), and the rows it lies on, [from]
     * until [until]. [ends] is the lesser of how clearly its first third and its last
     * third were heard, and [changed] the share of its sounds that the rough search had
     * to change to find it: both are kept for looking into how it was found.
     */
    class Said(val passage: Int, val words: List<WordTiming>, val clarity: Float, val from: Int, val until: Int, val ends: Float = 1f, val changed: Float = 0f, val varied: Boolean = false)

    /**
     * Every saying of every one of [passages] (each its words, in the spelling the
     * [Phonemizer] reads) in what the model heard: [rows], and the model frame each came
     * from. In the order they are said.
     */
    fun find(passages: List<List<String>>, rows: FloatArray, frameOfRow: IntArray): List<Said> {
        val heard = StringBuilder()
        val rowOf = ArrayList<Int>() // the row each sound heard begins at
        val width = SoundColumns.WIDTH
        for (row in frameOfRow.indices) {
            var best = -1
            for (s in SOUNDS) if (best < 0 || rows[row * width + s + 1] > rows[row * width + best + 1]) best = s
            // More pause than sound.
            if (rows[row * width + best + 1] <= rows[row * width]) continue
            val c = LETTER[best]
            if (heard.isNotEmpty() && heard.last() == c) continue
            heard.append(c)
            rowOf += row
        }
        val script = heard.toString()
        val recitals = passages.map { Recital(0, listOf(it), withOpening = false) }
        val wanted = recitals.map { r ->
            val out = StringBuilder()
            for (phone in r.phones) {
                if (phone.optional) continue
                val c = LETTER[phone.sound.ordinal]
                if (c != SKIPPED && (out.isEmpty() || out.last() != c)) out.append(c)
            }
            out.toString()
        }
        val free = ArrayList<IntRange>() // stretches of the script no passage has been found in
        if (script.isNotEmpty()) free += script.indices
        val said = ArrayList<Said>()
        for (p in passages.indices.sortedByDescending { wanted[it].length }) {
            val sounds = wanted[p]
            if (sounds.length < FEWEST) continue
            val among = ArrayDeque(free)
            while (among.isNotEmpty()) {
                val span = among.removeFirst()
                if (span.last - span.first + 1 < sounds.length / 2) continue
                val end = Edits.within(script, sounds, span.first, span.last + 1) ?: continue
                if (end.cost > sounds.length * ROUGHLY) continue
                // Where it begins: the start that leaves the fewest changes.
                var start = -1
                var least = Int.MAX_VALUE
                for (s in maxOf(span.first, end.until - sounds.length - end.cost)..minOf(end.until - 1, end.until - sounds.length + end.cost)) {
                    if (s < span.first) continue
                    val cost = Edits.distance(script.substring(s, end.until), sounds)
                    if (cost < least) { least = cost; start = s }
                }
                if (start < 0) continue
                val from = maxOf(if (start > 0) rowOf[start - 1] + 1 else 0, rowOf[start] - MARGIN)
                val until = minOf(if (end.until < rowOf.size) rowOf[end.until] else frameOfRow.size, rowOf[end.until - 1] + 1 + MARGIN)
                val found = place(p, recitals[p], rows, frameOfRow, from, until, end.cost.toFloat() / sounds.length) ?: continue
                if (found.clarity < CLEAR || found.ends < ENDS) continue
                said += found
                free -= span
                for (rest in listOf(span.first until start, end.until..span.last)) {
                    if (rest.isEmpty()) continue
                    free += rest
                    among += rest
                }
            }
        }
        // Said in other words: those found nowhere, by their words, in what is left.
        for (p in passages.indices.sortedByDescending { wanted[it].length }) {
            if (said.any { it.passage == p }) continue
            val words = wordsOf(recitals[p])
            val counted = words.filter { it.length >= SHORTEST_WORD }
            val total = counted.sumOf { it.length }
            if (counted.size < FEWEST_WORDS || total < FEWEST_SOUNDS) continue
            // Where each of its words (a word it has twice, once) ends in what was heard.
            val places = counted.distinct().associateWith { occurrences(script, it) }
            val window = (wanted[p].length * STRETCH).toInt() + SLACK
            val among = ArrayDeque(free)
            while (among.isNotEmpty()) {
                val span = among.removeFirst()
                if (span.last - span.first + 1 < total / 2) continue
                // The stretch of the span, no longer than the window, that holds the most of the passage's sounds.
                var best = 0
                var bestFrom = -1
                var bestUntil = -1
                val starts = places.flatMap { (word, ends) -> ends.map { it - word.length } }.filter { it >= span.first && it <= span.last }.distinct().sorted()
                for (s in starts) {
                    val e = minOf(span.last + 1, s + window)
                    var covered = 0
                    var first = Int.MAX_VALUE
                    var last = -1
                    for ((word, ends) in places) {
                        val inside = ends.filter { it - word.length >= s - 1 && it <= e }
                        val times = minOf(inside.size, counted.count { it == word })
                        if (times == 0) continue
                        covered += times * word.length
                        // As many of its places as the passage has the word, the earliest: the stretch ends with the last of those.
                        first = minOf(first, inside.first() - word.length)
                        last = maxOf(last, inside[times - 1])
                    }
                    // Of stretches that hold as much, the one that begins latest: the tightest about the passage.
                    if (covered > 0 && covered >= best) { best = covered; bestFrom = maxOf(span.first, first); bestUntil = minOf(span.last + 1, last) }
                }
                if (bestFrom < 0 || best < total * COVERED || bestUntil - bestFrom < total / 2) continue
                val from = maxOf(if (bestFrom > 0) rowOf[bestFrom - 1] + 1 else 0, rowOf[bestFrom] - MARGIN)
                val until = minOf(if (bestUntil < rowOf.size) rowOf[bestUntil] else frameOfRow.size, rowOf[bestUntil - 1] + 1 + MARGIN)
                val found = place(p, recitals[p], rows, frameOfRow, from, until, 1f - best.toFloat() / total) ?: continue
                said += Said(found.passage, found.words, found.clarity, found.from, found.until, found.ends, found.changed, varied = true)
                free -= span
                for (rest in listOf(span.first until bestFrom, bestUntil..span.last)) {
                    if (rest.isEmpty()) continue
                    free += rest
                    among += rest
                }
            }
        }
        return said.sortedBy { it.from }
    }

    /** The sounds of each word of [recital], as [LETTER] writes them: for looking for its words one by one. */
    private fun wordsOf(recital: Recital): List<String> {
        val out = ArrayList<StringBuilder>()
        var word = Int.MIN_VALUE
        for ((i, phone) in recital.phones.withIndex()) {
            if (recital.wordOf[i] != word) { word = recital.wordOf[i]; out += StringBuilder() }
            if (phone.optional) continue
            val c = LETTER[phone.sound.ordinal]
            if (c != SKIPPED && (out.last().isEmpty() || out.last().last() != c)) out.last().append(c)
        }
        return out.map { it.toString() }
    }

    /**
     * Where [word] ends in [script], each time it is there or all but there: no more than
     * a sound in four of it changed. Of places next to one another, the one that fits best.
     */
    private fun occurrences(script: String, word: String): List<Int> {
        val allowed = word.length / 4
        // The fewest changes between the word and a stretch of the script ending at each place (it may begin anywhere).
        var prev = IntArray(word.length + 1) { it }
        val costs = IntArray(script.length + 1) { word.length }
        for (i in 1..script.length) {
            val row = IntArray(word.length + 1)
            for (j in 1..word.length) row[j] = minOf(prev[j] + 1, row[j - 1] + 1, prev[j - 1] + if (script[i - 1] == word[j - 1]) 0 else 1)
            costs[i] = row[word.length]
            prev = row
        }
        val out = ArrayList<Int>()
        var i = 1
        while (i <= script.length) {
            if (costs[i] > allowed) { i++; continue }
            // A run of places that fit: the best of them, the first of those.
            var best = i
            var j = i
            while (j <= script.length && costs[j] <= allowed) { if (costs[j] < costs[best]) best = j; j++ }
            out += best
            i = j
        }
        return out
    }

    /**
     * The timings of a recording of [passages]. Its verses are the passages it says, in
     * the order each is first said, and [Timings.order] says which each is; every later
     * saying of one is a passage said again. Two passages with the same words (a dhikr
     * said ten times in one place of the book and a hundred in another) are one. How
     * clearly it was heard is how clearly its sayings were, taken together: nothing if
     * none of the passages is said in it.
     *
     * [Timings.skips] are the stretches in which a passage is said again: each from where
     * the saying before it ends, if that was of the same passage and not long before (so
     * what a reciter says between two sayings of one dhikr, a basmala or a breath, goes
     * with the second), or else from where it begins; until where it ends. A reciter says a dhikr three times
     * for the listener to say it with him; one who only wants to hear each once has the
     * player jump over these.
     */
    fun timings(passages: List<List<String>>, rows: FloatArray, frameOfRow: IntArray): Timings {
        val distinct = passages.indices.filter { p -> passages.indexOf(passages[p]) == p }
        val said = find(distinct.map { passages[it] }, rows, frameOfRow)
        val order = ArrayList<Int>()
        val verses = ArrayList<List<WordTiming>>()
        val again = ArrayList<Repeat>()
        val firstWord = HashMap<Int, Int>()
        var words = 0
        for (saying in said) {
            val passage = distinct[saying.passage]
            val at = firstWord[passage]
            if (at != null) {
                again += Repeat(at, saying.words)
            } else {
                firstWord[passage] = words
                order += passage
                verses += saying.words
                words += saying.words.size
            }
        }
        // The stretches in which a passage already said is said again.
        fun beginsMs(s: Said) = frameOfRow[s.from] * SoundColumns.FRAME_MS
        fun endsMs(s: Said) = (frameOfRow[s.until - 1] + 1) * SoundColumns.FRAME_MS + TAIL_MS
        val skips = ArrayList<IntRange>()
        val heard = HashSet<Int>()
        for ((i, saying) in said.withIndex()) {
            val passage = distinct[saying.passage]
            if (heard.add(passage)) continue
            val before = said[i - 1]
            // Right after a saying of the same passage: from where that one ends. With more than a few words' worth between them, what lies between is something else, and is left to be heard.
            val follows = distinct[before.passage] == passage && beginsMs(saying) - endsMs(before) <= BETWEEN_MS
            val from = if (follows) minOf(endsMs(before), beginsMs(saying)) else maxOf(0, beginsMs(saying) - LEAD_MS)
            val until = minOf(endsMs(saying), said.getOrNull(i + 1)?.let(::beginsMs) ?: Int.MAX_VALUE)
            if (until <= from) continue
            // One after another, they are one stretch.
            val last = skips.lastOrNull()
            if (last != null && from <= last.last + 1 + JOINED_MS) skips[skips.lastIndex] = last.first until maxOf(until, last.last + 1) else skips += from until until
        }
        skips.removeAll { it.last - it.first + 1 < SHORTEST_SKIP_MS }
        // How clearly the recording was heard is told by what it says as the text has it, where it says any so.
        val judged = said.filter { !it.varied }.ifEmpty { said }
        val clarity = if (judged.isEmpty()) 0f else judged.sumOf { it.clarity.toDouble() }.toFloat() / judged.size
        val varied = said.filter { it.varied }.map { distinct[it.passage] }.distinct()
        return Timings(verses, clarity, Timings.COMPLETE, again, method = Timings.METHOD, order = order.toIntArray(), varied = varied.takeIf { it.isNotEmpty() }?.toIntArray(), skips = skips)
    }

    /** Passage [p]'s words placed in rows [from] until [until]; null if it can't fit there at all. */
    private fun place(p: Int, recital: Recital, rows: FloatArray, frameOfRow: IntArray, from: Int, until: Int, changed: Float): Said? {
        val width = SoundColumns.WIDTH
        val aligner = Aligner(rows.copyOfRange(from * width, until * width), recital.phones)
        val path = aligner.path() ?: return null
        val first = path.indexOfFirst { it % 2 == 1 }
        val last = path.indexOfLast { it % 2 == 1 }
        if (first < 0) return null
        val starts = aligner.starts(path)
        val timings = recital.timings(starts, frameOfRow.copyOfRange(from, until), aligner)
        val words = timings.verses.firstOrNull() ?: return null
        // How clearly its opening and its close were heard: the first third of its sounds, and the last.
        val heard = recital.phones.indices.filter { !recital.phones[it].optional }.map { starts[it] >= 0 && aligner.score(it, starts[it]) > HEARD }
        val third = maxOf(1, heard.size / 3)
        val ends = minOf(heard.take(third).count { it }, heard.takeLast(third).count { it }).toFloat() / third
        return Said(p, words, timings.clarity, from + first, from + last + 1, ends, changed)
    }

    private const val SKIPPED = ' '

    /**
     * A letter for each sound, for the rough search: a vowel and its long one are the same
     * letter, since the model writes a long vowel as its short one drawn out. A hamza and a
     * joining alif's vowel are left out of a passage's sounds: the model seldom hears them.
     */
    private val LETTER = CharArray(Sound.entries.size) { i ->
        when (Sound.entries[i]) {
            Sound.A, Sound.AA -> 'a'
            Sound.I, Sound.II -> 'i'
            Sound.U, Sound.UU -> 'u'
            Sound.LINK, Sound.HAMZA -> SKIPPED
            else -> ('A' + i)
        }
    }

    /** The sounds a row can be read as: not the two that are heard under another sound's sign (a closed ta under ت or ه, a joining alif under a hamza). */
    private val SOUNDS = Sound.entries.filter { it != Sound.TA_MARBUTA && it != Sound.LINK && it != Sound.HAMZA }.map { it.ordinal }

    /** A passage is where this share of its sounds, at most, has to be changed to make what was heard there. */
    private const val ROUGHLY = 0.3f

    /** And it is there if this share of its sounds was heard clearly where the aligner put them. */
    private const val CLEAR = 0.8f

    /** With at least this share of the sounds of its first third, and of its last, heard clearly. */
    private const val ENDS = 0.6f

    /** A sound was heard clearly where the model gave it at least this score (as [Timings.clarity] counts them). */
    private const val HEARD = -2.3f

    /** Rows either side of where a passage was roughly found that the aligner may use. */
    private const val MARGIN = 10

    /** A passage of fewer sounds than this is not looked for: it would be found by chance. */
    private const val FEWEST = 8

    /** Said in other words, a passage is where this share of its sounds stands, word by word, close together. */
    private const val COVERED = 0.7f

    /** And "close together" is a stretch this many times as long as the passage, and a few sounds. */
    private const val STRETCH = 1.5f
    private const val SLACK = 10

    /** A word of fewer sounds than this is found everywhere: it isn't looked for, nor counted. */
    private const val SHORTEST_WORD = 3

    /** A saying is taken to end this long after its last sound begins, and a jump over one to begin this long before its first. */
    private const val TAIL_MS = 150
    private const val LEAD_MS = 100

    /** What a reciter says between two sayings of one dhikr (a basmala, the programme's jingle) is no longer than this; more is something else. */
    private const val BETWEEN_MS = 15_000

    /** Two stretches to jump over that lie this close are one; and one shorter than a second isn't worth a jump. */
    private const val JOINED_MS = 300
    private const val SHORTEST_SKIP_MS = 1_000

    /** A passage of fewer such words than this, or of fewer sounds in them, isn't looked for by its words: too little to tell it by. */
    private const val FEWEST_WORDS = 5
    private const val FEWEST_SOUNDS = 20
}
