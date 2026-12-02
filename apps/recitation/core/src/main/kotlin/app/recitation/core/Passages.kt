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
 */
object Passages {

    /**
     * Passage [passage] said once: its [words]' timings, how clearly it was heard there
     * (the share of its sounds, as [Timings.clarity]), and the rows it lies on, [from]
     * until [until]. [ends] is the lesser of how clearly its first third and its last
     * third were heard, and [changed] the share of its sounds that the rough search had
     * to change to find it: both are kept for looking into how it was found.
     */
    class Said(val passage: Int, val words: List<WordTiming>, val clarity: Float, val from: Int, val until: Int, val ends: Float = 1f, val changed: Float = 0f)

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
        return said.sortedBy { it.from }
    }

    /**
     * The timings of a recording of [passages]. Its verses are the passages it says, in
     * the order each is first said, and [Timings.order] says which each is; every later
     * saying of one is a passage said again. Two passages with the same words (a dhikr
     * said ten times in one place of the book and a hundred in another) are one. How
     * clearly it was heard is how clearly its sayings were, taken together: nothing if
     * none of the passages is said in it.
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
        val clarity = if (said.isEmpty()) 0f else said.sumOf { it.clarity.toDouble() }.toFloat() / said.size
        return Timings(verses, clarity, Timings.COMPLETE, again, method = Timings.METHOD, order = order.toIntArray())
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
}
