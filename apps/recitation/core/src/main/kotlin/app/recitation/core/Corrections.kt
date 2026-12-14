package app.recitation.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What can be wrong with a word as it was recited. */
enum class Fault {
    /** A madd held for fewer counts than it is due. */
    MADD_SHORT,

    /** A madd held for more counts than it is due. */
    MADD_LONG,

    /** A madd not lengthened at all. */
    MADD_MISSING,

    /** A vowel lengthened where there is no madd. */
    MADD_ADDED,

    /** The same kind of madd held for different lengths through the recitation. */
    MADD_UNEVEN,

    /** The nasal sound of a doubled nun or mim cut short. */
    GHUNNAH_SHORT,

    /** A nun that should be hidden (ikhfa) said clearly. */
    IKHFA_CLEAR,

    /** A hidden nun whose nasal sound was cut short. */
    IKHFA_SHORT,

    /** A nun before ب not turned into a hidden mim. */
    IQLAB_MISSED,

    /** A mim before ب said without its hold through the nose (ikhfa shafawi). */
    MIM_CLEAR,

    /** A nun that should merge into the next letter said clearly. */
    IDGHAM_MISSED,

    /** A nun merged with ghunnah, but the nasal sound left out. */
    IDGHAM_GHUNNAH_SHORT,

    /** A doubled letter said once. */
    SHADDA_MISSING,

    /** No echo on a letter of qalqalah. */
    QALQALAH_MISSING,

    /** A ر that is heavy said light. */
    RA_LIGHT,

    /** Another letter said. */
    LETTER,

    /** Another vowel said. */
    VOWEL,

    /** A sound left out. */
    DROPPED,

    /** A sound added. */
    ADDED,

    /** The whole word not heard. */
    WORD_MISSING,
}

/**
 * One correction. [clear] is a clear mistake (لحن جلي: the wording itself is changed);
 * otherwise it is a fine point of performance (لحن خفي). [wanted] and [heard] are in the
 * phonetic script, or a letter; for a madd, [madd] names it and [wantedCounts] and
 * [heardCounts] give its length; for an uneven madd [lengths] are the lengths heard.
 */
class Correction(
    val fault: Fault,
    val clear: Boolean,
    val wanted: String = "",
    val heard: String = "",
    val madd: Madd? = null,
    val wantedCounts: Int = 0,
    val heardCounts: Int = 0,
    val lengths: List<Int> = emptyList(),
) {
    /**
     * The rules of recitation the correction is about, as the page of a surah marks them
     * on a word's letters: the letters to point at. Empty for a mistake in the wording
     * itself (another letter or vowel, a sound left out or added), which no rule covers.
     */
    val rules: Set<Rule>
        get() = when (fault) {
            Fault.MADD_SHORT, Fault.MADD_LONG, Fault.MADD_MISSING, Fault.MADD_UNEVEN -> when (madd) {
                Madd.MUNFASIL -> setOf(Rule.MADD_MUNFASIL, Rule.MADD_SILAH_KUBRA)
                Madd.MUTTASIL, Madd.MUTTASIL_AT_STOP -> setOf(Rule.MADD_MUTTASIL)
                Madd.LAZIM -> setOf(Rule.MADD_LAZIM)
                Madd.ARID -> setOf(Rule.MADD_ARID)
                Madd.LIN -> setOf(Rule.MADD_LIN)
                Madd.NATURAL, null -> setOf(Rule.MADD_TABII, Rule.MADD_SILAH_SUGHRA, Rule.MADD_IWAD)
            }
            Fault.MADD_ADDED -> setOf(Rule.MADD_TABII)
            Fault.GHUNNAH_SHORT -> setOf(Rule.GHUNNAH)
            Fault.IKHFA_CLEAR, Fault.IKHFA_SHORT -> setOf(Rule.IKHFA, Rule.IKHFA_SHAFAWI)
            Fault.IQLAB_MISSED -> setOf(Rule.IQLAB)
            Fault.MIM_CLEAR -> setOf(Rule.IKHFA_SHAFAWI)
            Fault.IDGHAM_GHUNNAH_SHORT -> setOf(Rule.IDGHAM_GHUNNAH, Rule.IDGHAM_SHAFAWI)
            // Merged through the nose into ي ن م و, whole into ل ر.
            Fault.IDGHAM_MISSED -> if (wanted.any { it in "لر" }) setOf(Rule.IDGHAM_BILA_GHUNNAH) else setOf(Rule.IDGHAM_GHUNNAH, Rule.IDGHAM_SHAFAWI)
            Fault.QALQALAH_MISSING -> setOf(Rule.QALQALAH)
            Fault.RA_LIGHT -> setOf(Rule.TAFKHIM_RA)
            Fault.SHADDA_MISSING, Fault.LETTER, Fault.VOWEL, Fault.DROPPED, Fault.ADDED, Fault.WORD_MISSING -> emptySet()
        }

    /** The family those rules belong to, which gives the correction its colour: the one the rule has on the page and in its legend. */
    val family: Family? get() = rules.firstOrNull()?.family
}

/** A madd other than the natural one, as it was heard: for showing its length beside the word. */
class MaddHeard(val rule: Madd, val counts: Int)

/**
 * One thing listened for, as it was heard. For a madd, [heard] is the counts it was held
 * for and [wanted] the counts it is due. For a nasal sound both are lengths as the
 * phonetic script writes them, which are not counts: only how [heard] stands to [wanted]
 * means anything. For what is there or isn't (an echo, a nun turned or merged), [heard] is
 * 0 when it wasn't. [fault] is what there is to correct about it, null if nothing: then
 * [heard] is [wanted], since a length the model wasn't sure of is not held against the
 * reciter.
 */
class Measure(val awaited: Awaited, val heard: Int, val wanted: Int, val fault: Fault?)

/**
 * A word as it was recited: which word of the verse ([index]), whether the reciter stopped
 * on it mid-verse ([stopped]), what to correct in it, and how long its madds were held.
 * [wanted] is how it should have sounded, [listened] what was listened for in it, and
 * [measures] how each of those was heard. A word that wasn't said has nothing listened
 * for: it is told as not said, and nothing else. [heardFrom] and [heardUntil] are where
 * the word is in what was recited, in seconds from its start, for playing it back as it
 * was said; -1 where that isn't known, or the word wasn't said.
 */
class WordRecited(
    val index: Int,
    val stopped: Boolean,
    val corrections: List<Correction>,
    val madds: List<MaddHeard>,
    val wanted: String = "",
    val listened: List<Awaited> = emptyList(),
    val measures: List<Measure> = emptyList(),
    val heardFrom: Float = -1f,
    val heardUntil: Float = -1f,
) {
    val sound: Boolean get() = corrections.isEmpty()

    /** Whether the word wasn't said at all. */
    val unsaid: Boolean get() = corrections.any { it.fault == Fault.WORD_MISSING }
}

/**
 * Lines a recitation as heard up with the recitation expected and names every difference.
 *
 * A correction about sounds the model was not sure of is left out: better to say nothing
 * than to correct a reciter who was right. A clear mistake asks for more sureness
 * ([sureOfClear]) than a fine point ([sure]).
 *
 * A word that wasn't said is told as that and nothing more. No rule is judged in it: a
 * madd not held, a nasal sound cut short, an echo left off are things said wrongly, and it
 * wasn't said. The words that were said are lined up with what was heard without it, so
 * that none of them is corrected for sounds that were the unsaid word's.
 */
object Corrections {
    /**
     * Whether a verse recited as [words] was said through: every word of it said. Its words may have been corrected; a verse
     * with a word left unsaid has not been recited, and is not counted as one of its surah said.
     */
    fun saidThrough(words: List<WordRecited>): Boolean = words.isNotEmpty() && words.none { it.unsaid }

    /**
     * How careful it is before it says one letter was said for another, which is where the
     * model is least to be trusted: of the letters it said so about on expert reciters (who
     * said them right) and on learners, nearly all were its own mishearing.
     *
     * Two letters that a reciter does mix up (twins such as ت and ط, and others made close
     * together such as ث and س) are told at the usual sureness, except that a twin is passed
     * over where the model gave the right letter a real chance too ([rival] or more). Two
     * letters nothing alike need the model to be very sure ([far]): a reciter doesn't say م
     * for ج, though they may say ي for ت from memory. Several sounds changed at once need
     * more sureness too ([several]). And a letter heard where a vowel or a sign of length
     * stands, or the other way about, is not a letter said for another at all unless
     * [signs] says to tell it as one.
     *
     * A vowel said for another needs the sureness of a far letter as well ([vowel]): on
     * expert reciters the model never once wrote another vowel, and on learners it wrote
     * one after ع and before ي again and again where neither their teachers nor a second,
     * larger model heard it.
     *
     * And it [allows] for what the model hears badly, where to say nothing is right far more
     * often than to correct: on learners nine in ten of these were its own mishearing.
     *  - A long vowel it wrote short is not "not lengthened" if by the clock it was held
     *    longer than the reciter's short vowels, or was written as its letter (a و, a ي).
     *  - Recited fast, a long vowel and a doubled letter are not judged at all (see [fast]).
     *  - A doubled letter written once is not judged where the sounds beside it were heard
     *    differently too.
     *  - An opening heard as something else altogether is not judged, as far as that goes;
     *    nor is a last vowel the recording was cut on.
     *  - A hamza alone left out is not told: between two words the model loses it.
     *  - A letter of qalqalah a breath ends on, heard as another letter with no echo, is an
     *    echo left off and not a letter left out as well.
     *  - A nun it wrote as hidden was said clearly if it gave a clear nun more chance than
     *    it does over a hidden one (see [CLEAR_NUN]).
     */
    class Care(
        val far: Float = 0.95f, val several: Float = 0.8f, val rival: Float = 0.05f, val signs: Boolean = false,
        val vowel: Float = 0.95f, val allows: Boolean = true,
    ) {
        companion object {
            /** As careful as it is by itself. */
            val USUAL = Care()

            /** As the rule engine the corrections were written after: every difference told at the same sureness. */
            val ENGINE = Care(far = 0f, several = 0f, rival = 2f, signs = true, vowel = 0f, allows = false)
        }
    }

    private const val CONSONANTS = "ءبتثجحخدذرزسشصضطظعغفقكلمنهوي"

    /** Letters made close together, which a reciter may say for one another, besides the twins. */
    private val CLOSE = listOf("ضظ", "ظز", "ذز", "ذد", "ثس", "ثت", "قغ", "غخ", "حخ", "عح", "هء", "زس", "صز")

    private fun twins(a: Char, b: Char) = a != b && HeardScript.TWINS.any { a in it && b in it }
    private fun mixedUp(a: Char, b: Char) = twins(a, b) || CLOSE.any { a in it && b in it }

    private const val LONG = "اۥۦ"
    private const val VOWELS = "َُِ"
    private const val LENGTH_SIGNS = "ںڇ۾"

    /** Sounds at the start of a breath where another letter or a dropped sound isn't judged: often clipped by the recording, not the reciter. */
    private const val ONSET = 3

    // A long madd is written with four symbols at most, however long it was held. When four or
    // five are written its length is measured by the clock against the reciter's own natural
    // madd (two counts): 8.3 counts or more is a six, 7 or more a five.
    private const val SIX = 8.3f
    private const val FIVE = 7.0f

    /** How many words either side of a word are looked at with it, to tell whether it was said. */
    private const val AROUND = 3

    /** The most counts a sound is shown as having been held for: a madd is written with no more. */
    private const val MOST_SHOWN = 8

    /** How many sounds either side of where a word wasn't said aren't judged sound by sound: how a word ends and begins goes by its neighbour. */
    private const val GAP = 2

    /**
     * Sounds a second from which a recitation is too fast for the model to hear lengths in.
     * Of five expert reciters, the fastest reach it in one verse in a hundred. Of the long
     * vowels the model called missing in the learners' clips at that pace (one clip in
     * eight), four in five had been held, by their teachers' ear. It takes [FAST_SECONDS]
     * and [FAST_SOUNDS] of recitation to tell the pace.
     */
    private const val FAST = 10f
    private const val FAST_SECONDS = 2f
    private const val FAST_SOUNDS = 20

    /** A vowel written short was held all the same if it lasted this many times the reciter's short vowels, of which it takes [SHORTS] to know their length. */
    private const val HELD = 1.25f
    private const val SHORTS = 3

    /** The last sound heard was cut off by the recording's end if it lasted less than this share of a short vowel. */
    private const val CUT = 0.5f

    /**
     * A nun the model wrote as hidden was said clearly all the same if, over its length,
     * the chance the model gave a clear ن averaged above this (in logs: see
     * [HeardScript.clearNun]). The model writes the hidden nun where one is due nearly
     * whatever was said: of the nuns teachers marked as said clearly it wrote three in four
     * as hidden. But it gives a clear ن a little more chance when that is what it heard.
     *
     * Measured on 1,152 recitations of «أَنتَ» by 138 learners which it wrote as hidden:
     * above this lie 124 of the 350 their teachers marked clear and 12 of the 802 they
     * marked hidden. On a second marking of 117 of them, 18 of 53 and none of 64. And of
     * 140 hidden nuns of five expert reciters, before fourteen different letters, one.
     */
    private const val CLEAR_NUN = -24f

    /**
     * Whether [heard] was recited too fast for its lengths to be judged: its long vowels
     * and doubled letters are then passed over (see [Care]), and the reciter should be told
     * so, to recite it slower if they want them checked.
     */
    fun fast(heard: HeardScript): Boolean {
        val sounds = heard.symbols.length
        if (heard.times.size != sounds + 1 || sounds < FAST_SOUNDS) return false
        val seconds = heard.times.last() - heard.times.first()
        return seconds >= FAST_SECONDS && sounds >= FAST * seconds
    }

    /**
     * [tempo] is kept by the caller through a session: the natural madds heard so far, in
     * seconds, for a verse with too few of its own to set the pace by.
     */
    fun of(expected: Expected, heard: HeardScript, sure: Float = 0.3f, sureOfClear: Float = 0.7f, tempo: MutableList<Float>? = null, care: Care = Care.USUAL): List<WordRecited> {
        val ref = expected.script
        val got = heard.symbols
        val at = boundaries(ref, got, Edits.between(ref, got))
        val unsaid = unsaid(expected, got, at)
        if (unsaid.none { it }) return judged(expected, heard, sure, sureOfClear, tempo, care)
        // The words that were said, gone over without the others; and the others in their places.
        val left = expected.without(unsaid, got)
        val said = if (left.words == 0) emptyList() else judged(left, heard, sure, sureOfClear, tempo, care)
        val ends = left.ends.toSet()
        var j = 0
        return List(expected.words) { k ->
            val a = expected.spans[2 * k]
            val z = expected.spans[2 * k + 1]
            if (unsaid[k]) {
                WordRecited(expected.index[k], false, listOf(Correction(Fault.WORD_MISSING, clear = true, wanted = ref.substring(a, z), heard = got.substring(at[a], at[z]))), emptyList(), ref.substring(a, z))
            } else {
                // Stopped on, if a breath ended on it and it isn't the last word there is.
                val word = said[j]
                WordRecited(word.index, j++ in ends && k != expected.words - 1, word.corrections, word.madds, word.wanted, word.listened, word.measures, word.heardFrom, word.heardUntil)
            }
        }
    }

    /**
     * Which words of [expected] weren't said, going by what was heard ([got], lined up with
     * the expected script by [at]). One whose sounds are all but all missing is one. So is
     * one that what was heard fits better without: nearer, by two thirds of the word's
     * sounds or more, to the recitation with the word left out than with it in. Lined up
     * sound by sound, a word passed over can take sounds of its neighbours for its own (a
     * vowel here, a ل there), and would then look said, and said badly. The clearest is
     * taken out first and the rest looked at again without it: beside a word not said, one
     * that was said would else look as if it could be done without too.
     */
    private fun unsaid(expected: Expected, got: String, at: IntArray): BooleanArray {
        val ref = expected.script
        val words = expected.words
        fun from(k: Int) = expected.spans[2 * k]
        fun until(k: Int) = expected.spans[2 * k + 1]
        val out = BooleanArray(words) { until(it) > from(it) && at[until(it)] - at[from(it)] <= max(0, (until(it) - from(it)) / 4) }
        var whole = -1
        while (true) {
            val said = (0 until words).filter { !out[it] }
            var best = -1
            var gained = 0
            for ((p, k) in said.withIndex()) {
                val length = until(k) - from(k)
                if (length == 0) continue
                // First with only the few words either side of it that count as said: most words are plainly there.
                val first = said[max(0, p - AROUND)]
                val last = said[min(said.size - 1, p + AROUND)]
                val there = got.substring(at[from(first)], at[until(last)])
                fun about(with: Boolean) = (first..last).filter { !out[it] && (with || it != k) }.joinToString("") { ref.substring(from(it), until(it)) }
                val with = Edits.distance(about(true), there)
                if (with * 4 < length || (with - Edits.distance(about(false), there)) * 4 < length) continue
                // Then the whole recitation, with the word and without it.
                if (whole < 0) whole = Edits.distance(expected.without(out, got).script, got)
                val gain = whole - Edits.distance(expected.without(BooleanArray(words) { out[it] || it == k }, got).script, got)
                if (gain * 3 < length * 2) continue
                // Of two, the one more of whose sounds are accounted for by its not having been said.
                val before = if (best < 0) 1 else until(best) - from(best)
                if (best < 0 || gain * before > gained * length) { best = k; gained = gain }
            }
            if (best < 0) return out
            out[best] = true
            whole -= gained
        }
    }

    /** The corrections of [expected] as it stands: every word of it taken to have been said, or passed over whole. */
    private fun judged(expected: Expected, heard: HeardScript, sure: Float, sureOfClear: Float, tempo: MutableList<Float>?, care: Care): List<WordRecited> {
        val ref = expected.script
        val got = heard.symbols
        val changes = Edits.between(ref, got)
        val at = boundaries(ref, got, changes)
        val words = expected.words
        val notes = List(words) { ArrayList<Correction>() }
        val madds = List(words) { ArrayList<MaddHeard>() }
        val listened = List(words) { ArrayList<Awaited>() }
        val measures = List(words) { ArrayList<Measure>() }
        val covered = BooleanArray(ref.length)
        // A word whose sounds are all but all missing was passed over: nothing is listened for in it.
        val passed = BooleanArray(words) { k ->
            val a = expected.spans[2 * k]
            val z = expected.spans[2 * k + 1]
            z > a && at[z] - at[a] <= max(0, (z - a) / 4)
        }

        fun unsure(from: Int, until: Int, threshold: Float = sure): Boolean {
            val a = max(0, from - 1)
            val b = min(heard.sureness.size, until + 1)
            if (b <= a) return false
            var least = Float.MAX_VALUE
            for (i in a until b) least = min(least, heard.sureness[i])
            return least < threshold
        }
        fun slice(from: Int, until: Int): String = got.substring(max(0, from).coerceAtMost(got.length), until.coerceIn(max(0, from).coerceAtMost(got.length), got.length))
        // The heard script has a nun the expected one hasn't: the nun was not merged.
        fun moreNun(u: Awaited, hs: Int, he: Int): Boolean =
            slice(hs - 2, he).count { it == 'ن' } > ref.substring(max(0, u.from - 2), u.until).count { it == 'ن' }

        val unit = pace(expected, heard, at, tempo)
        val allows = care.allows
        val fast = allows && fast(heard)
        val short = if (allows) shortVowel(got, heard.times) else null
        // The opening heard as something else altogether (two sounds or more of it changed at once): how far that goes.
        var garbled = -1
        if (allows && changes.any { it.kind != Edits.Kind.SAME && it.from < ONSET && max(withoutLength(ref.substring(it.from, it.until)).length, withoutLength(got.substring(it.toFrom, it.toUntil)).length) >= 2 }) {
            for (c in changes) if (c.kind != Edits.Kind.SAME && (c.from < ONSET || c.from <= garbled + 1)) garbled = max(garbled, c.until)
        }
        val breathEnds = expected.ends.map { expected.spans[2 * it + 1] }.toSet() + ref.length
        val seen = LinkedHashMap<Madd, ArrayList<Pair<Int, Int>>>() // by kind of madd: the word and the symbols written
        for (u in expected.awaited) {
            for (x in u.from until u.until) covered[x] = true
            if (passed[u.word]) continue
            listened[u.word] += u
            val hs = at[u.from]
            val he = at[u.until]
            fun add(correction: Correction) { if (!unsure(hs, he)) notes[u.word] += correction }
            // How it was heard: the counts it was held for and is due, or whether it was there.
            val before = notes[u.word].size
            var held = 0
            var due = max(1, u.counts)
            when (u.kind) {
                Listened.MADD -> {
                    val rule = u.madd!!
                    val run = run(got, max(0, hs - 1), min(got.length, he + 1), u.symbol)
                    var n = run[0]
                    // Written as its letter, a و after a damma or a ي after a kasra: held all the same, for two counts.
                    if (allows && n == 0 && rule != Madd.LIN && asLetter(got, hs, he, u.symbol)) n = 2
                    if (rule == Madd.LIN && n > 0) n++
                    val symbols = n
                    var shown = if (n == 0) 0 else if (n <= 3) 2 else if (n <= 5) 4 else 6
                    if (unit != null && (n == 4 || n == 5)) {
                        val counts = seconds(got, heard.times, run[1], run[2]) / unit
                        n = if (counts >= SIX) 6 else if (counts >= FIVE) 5 else 4
                        shown = if (counts >= SIX) 6 else 4
                    }
                    val near = rule.allowed.sorted().minBy { abs(it - n) }
                    held = n
                    due = near
                    seen.getOrPut(rule) { ArrayList() } += u.word to symbols
                    if (shown != 0 && rule != Madd.NATURAL) madds[u.word] += MaddHeard(rule, shown)
                    if (n == 0 && rule != Madd.LIN && (fast || u.from <= garbled + 1 || heldOrCut(got, heard.times, hs, he, u.symbol, short))) {
                        // Not judged: see Care.
                    } else if (n == 0 && rule != Madd.LIN) {
                        due = u.counts
                        add(Correction(Fault.MADD_MISSING, clear = true, madd = rule, wantedCounts = u.counts))
                    } else if (abs(n - near) > 1 && !unsure(hs, he)) {
                        due = if (u.counts in rule.allowed) u.counts else near
                        notes[u.word] += Correction(if (n > near) Fault.MADD_LONG else Fault.MADD_SHORT, clear = false, madd = rule, wantedCounts = due, heardCounts = n)
                    }
                }
                Listened.QALQALAH -> if ('ڇ' !in slice(hs - 1, he + 1)) {
                    add(Correction(Fault.QALQALAH_MISSING, clear = false, wanted = if (u.from > 0) ref[u.from - 1].toString() else ""))
                }
                Listened.IKHFA -> {
                    val hidden = run(got, hs, max(he, hs + 1), 'ں')
                    val n = hidden[0]
                    held = n
                    // A clear nun with no more than a touch of the hidden one beside it was said clearly.
                    if ((n == 0 || (allows && n == 1)) && 'ن' in slice(hs, he + 1)) add(Correction(Fault.IKHFA_CLEAR, clear = false))
                    // And so was one written as hidden to which the model gave a clear nun more chance than it gives a hidden one.
                    else if (allows && n > 0 && heard.clearNun(hidden[1], hidden[2]) > CLEAR_NUN) add(Correction(Fault.IKHFA_CLEAR, clear = false))
                    else if (n != 0 && n < u.counts - 1) add(Correction(Fault.IKHFA_SHORT, clear = false))
                }
                Listened.IQLAB, Listened.IKHFA_SHAFAWI -> if ('۾' !in slice(hs - 1, he + 1)) {
                    add(Correction(if (u.kind == Listened.IQLAB) Fault.IQLAB_MISSED else Fault.MIM_CLEAR, clear = false))
                }
                Listened.GHUNNAH, Listened.IDGHAM_GHUNNAH -> {
                    val n = run(got, max(0, hs - 1), min(got.length, he + 1), u.symbol)[0]
                    held = n
                    if (u.kind == Listened.IDGHAM_GHUNNAH && u.symbol != 'ن' && moreNun(u, hs, he)) {
                        add(Correction(Fault.IDGHAM_MISSED, clear = false, wanted = u.symbol.toString()))
                    } else if (n < u.counts) {
                        add(Correction(if (u.kind == Listened.GHUNNAH) Fault.GHUNNAH_SHORT else Fault.IDGHAM_GHUNNAH_SHORT, clear = false, wanted = u.symbol.toString()))
                    }
                }
                Listened.SHADDA, Listened.IDGHAM -> {
                    val n = run(got, max(0, hs - 1), min(got.length, he + 1), u.symbol)[0]
                    if (u.kind == Listened.IDGHAM && moreNun(u, hs, he)) add(Correction(Fault.IDGHAM_MISSED, clear = false, wanted = u.symbol.toString()))
                    else if (n == 1 && (fast || u.from <= garbled + 1 || (allows && besideChanged(changes, ref, u)))) {
                        // Not judged: see Care.
                    } else if (n == 1) add(Correction(Fault.SHADDA_MISSING, clear = true, wanted = u.symbol.toString()))
                }
            }
            val fault = notes[u.word].getOrNull(before)?.fault
            // A nun said clearly where it should have gone into the next letter: nothing of the rule was heard.
            if (fault == Fault.IDGHAM_MISSED || fault == Fault.IKHFA_CLEAR) held = 0
            measures[u.word] += Measure(u, if (fault == null) due else min(held, MOST_SHOWN), due, fault)
        }

        // Whatever the rules didn't explain: other letters, other vowels, sounds dropped or added. Clear mistakes.
        for (c in changes) {
            if (c.kind == Edits.Kind.SAME) continue
            val exp = ref.substring(c.from, c.until)
            val was = got.substring(c.toFrom, c.toUntil)
            if (c.until > c.from && (c.from until c.until).all { covered[it] } && was.all { it in exp || it in LONG || it in "ڇں۾نم" }) continue // a length or a ghunnah: judged above
            if (c.kind == Edits.Kind.ADDED && expected.awaited.any { it.kind == Listened.MADD && it.from <= c.from && c.from <= it.until && was.all { ch -> ch == it.symbol } }) continue
            var w = words - 1
            for (k in 0 until words) if (expected.spans[2 * k] <= c.from && c.from < expected.spans[2 * k + 1]) { w = k; break }
            if (c.from < ONSET || c.from <= garbled + 1) continue
            // A breath ends on a letter of qalqalah and another letter was heard in its place, with no echo: the echo left off says it all.
            if (allows && 'ڇ' !in was) {
                val echo = expected.awaited.firstOrNull { it.kind == Listened.QALQALAH && it.until in breathEnds && it.from > 0 && (c.until == it.until || c.until == it.from) }
                val last = echo?.let { got.getOrNull(at[it.until] - 1) }
                // Another letter, and not just the one before it with the letter itself left out.
                if (echo != null && last != null && last in CONSONANTS && last != ref[echo.from - 1] && last != ref.getOrNull(echo.from - 2) &&
                    exp.filter { it !in LONG && it != 'ڇ' }.let { it.isEmpty() || it == ref[echo.from - 1].toString() }) continue
            }
            if (expected.gaps.any { c.from <= it + GAP && c.until >= it - GAP }) continue
            val wantedCore = withoutLength(exp)
            val heardCore = withoutLength(was)
            if (wantedCore == heardCore) continue // only lengths differ
            if (unsure(c.toFrom, c.toUntil, sureOfClear)) continue
            // One letter said for another is where the model is least to be trusted (see Care).
            if (c.kind == Edits.Kind.REPLACED) {
                // One sound for one, or for a sign that is no sound of its own (an echo, a sign of length).
                val one = wantedCore.length <= 1 && heardCore.length <= 1
                val w = wantedCore.firstOrNull() ?: ' '
                val h = heardCore.firstOrNull() ?: ' '
                when {
                    one && w in VOWELS && h in VOWELS -> {}
                    // A sign or a vowel on one side: no letter was said for another.
                    one && (w !in CONSONANTS || h !in CONSONANTS) -> if (!care.signs) continue
                    one && mixedUp(w, h) -> if (twins(w, h) && heard.rivals.getOrElse(c.toFrom) { 0f } >= care.rival) continue
                    one -> if (unsure(c.toFrom, c.toUntil, care.far)) continue
                    else -> if (unsure(c.toFrom, c.toUntil, care.several)) continue
                }
            }
            when (c.kind) {
                Edits.Kind.REPLACED ->
                    if (wantedCore.length == 1 && heardCore.length == 1 && wantedCore[0] in VOWELS && heardCore[0] in VOWELS) {
                        if (unsure(c.toFrom, c.toUntil, care.vowel)) continue
                        notes[w] += Correction(Fault.VOWEL, clear = true, wanted = wantedCore, heard = heardCore)
                    } else if (!unsure(c.toFrom, c.toUntil)) {
                        notes[w] += Correction(Fault.LETTER, clear = true, wanted = exp, heard = was)
                    }
                Edits.Kind.LEFT_OUT -> {
                    if (exp.length == 1 && (exp[0] in LONG || exp[0] in VOWELS)) continue // one vowel sign: within the model's noise
                    if (allows && c.from > 0 && 'ء' in exp && exp.all { it == 'ء' || it in VOWELS }) continue // a hamza alone: the model loses it between two words
                    if (!unsure(c.toFrom, c.toUntil)) notes[w] += Correction(Fault.DROPPED, clear = true, wanted = exp)
                }
                Edits.Kind.ADDED -> {
                    if (c.from == 0 || c.from == ref.length) continue // before the first word or after the last: not this passage
                    if (was.all { it in LONG }) {
                        if (was.length >= 2 && !unsure(c.toFrom, c.toUntil)) notes[w] += Correction(Fault.MADD_ADDED, clear = false, heard = was)
                        continue
                    }
                    if (was.length == 1 && was[0] in VOWELS) continue
                    if (!unsure(c.toFrom, c.toUntil)) notes[w] += Correction(Fault.ADDED, clear = true, heard = was)
                }
                Edits.Kind.SAME -> {}
            }
        }

        // A ر with a fatha or a damma is heavy. Where the model that heard this has a word on weight, and
        // says the ر was light, that is told. Only where the ر and its vowel were heard as the verse has
        // them; and not in a word a breath ends on, where the model calls a ر light whatever it was (see
        // the README: tried on experts, it called a third of the heavy ر in a verse's last word light).
        if (heard.weights.size == got.length) {
            val ending = expected.ends.toSet()
            for (c in changes) {
                if (c.kind != Edits.Kind.SAME) continue
                var p = c.from
                while (p < c.until) {
                    if (ref[p] != 'ر') { p++; continue }
                    var q = p
                    while (q < c.until && ref[q] == 'ر') q++
                    // Its own vowel, heard too: an a or a u.
                    if (q < c.until && (ref[q] == 'َ' || ref[q] == 'ُ')) {
                        val w = (0 until words).firstOrNull { p >= expected.spans[2 * it] && p < expected.spans[2 * it + 1] }
                        val g = c.toFrom + (p - c.from)
                        if (w != null && w !in ending && !passed[w] && heard.light(g) && !unsure(g, g + (q - p) + 1)) {
                            notes[w] += Correction(Fault.RA_LIGHT, clear = false, wanted = "ر")
                        }
                    }
                    p = q
                }
            }
        }

        for (k in 0 until words) {
            if (!passed[k]) continue
            val a = expected.spans[2 * k]
            val z = expected.spans[2 * k + 1]
            notes[k].clear()
            measures[k].clear()
            notes[k] += Correction(Fault.WORD_MISSING, clear = true, wanted = ref.substring(a, z), heard = got.substring(at[a], at[z]))
        }

        // The same kind of madd keeps the same length through the recitation.
        for ((rule, places) in seen) {
            if (rule != Madd.MUNFASIL && rule != Madd.MUTTASIL && rule != Madd.ARID) continue
            if (places.size < 2) continue
            val lengths = places.map { it.second }.filter { it != 0 }
            if (lengths.isEmpty() || lengths.max() - lengths.min() < 2) continue
            val usual = Math.rint(lengths.sum().toDouble() / lengths.size).toInt()
            val word = places.maxBy { abs(it.second - usual) }.first
            notes[word] += Correction(Fault.MADD_UNEVEN, clear = false, madd = rule, lengths = lengths)
        }

        val stops = expected.ends.dropLast(1).toSet()
        // Where each word is in what was recited: from when its first sound begins until the next word's does.
        val timed = heard.times.size == got.length + 1
        fun time(place: Int) = if (timed) heard.times[at[place].coerceIn(0, got.length)] else -1f
        return List(words) { k ->
            val a = expected.spans[2 * k]
            val z = expected.spans[2 * k + 1]
            WordRecited(expected.index[k], k in stops, notes[k], madds[k], ref.substring(a, z), listened[k], measures[k], if (passed[k]) -1f else time(a), if (passed[k]) -1f else time(z))
        }
    }

    /**
     * How long this reciter's short vowels last, in seconds: the middle one of those heard,
     * each timed from when it began until the next sound did. Null where the sounds weren't
     * timed or there are too few to say.
     */
    private fun shortVowel(got: String, times: FloatArray): Float? {
        if (times.size != got.length + 1) return null
        val lasted = ArrayList<Float>()
        for (i in got.indices) if (got[i] in VOWELS && (i + 1 >= got.length || got[i + 1] !in LONG)) lasted += times[i + 1] - times[i]
        if (lasted.size < SHORTS) return null
        lasted.sort()
        return lasted[lasted.size / 2]
    }

    /** Whether the long vowel [symbol], awaited where [hs] and [he] are in what was heard, was written there as its letter instead: a و after a damma, a ي after a kasra. */
    private fun asLetter(got: String, hs: Int, he: Int, symbol: Char): Boolean {
        val letter = when (symbol) { 'ۥ' -> 'و'; 'ۦ' -> 'ي'; else -> return false }
        val vowel = if (symbol == 'ۥ') 'ُ' else 'ِ'
        for (x in max(1, hs - 1) until min(got.length, he + 1)) if (got[x] == letter && got[x - 1] == vowel) return true
        return false
    }

    /**
     * Whether a long vowel written short, awaited where [hs] and [he] are in what was heard,
     * is not to be called missing: by the clock its vowel lasted [HELD] times the reciter's
     * [short] vowels or more, or it is the last sound there is and the recording was cut on it.
     */
    private fun heldOrCut(got: String, times: FloatArray, hs: Int, he: Int, symbol: Char, short: Float?): Boolean {
        if (short == null) return false
        val vowel = when (symbol) { 'ا' -> 'َ'; 'ۥ' -> 'ُ'; else -> 'ِ' }
        // The vowel right before where the length should be; failing that, the nearest one either side.
        val i = listOf(hs - 1, hs, hs - 2, he, hs + 1).firstOrNull { it in got.indices && got[it] == vowel } ?: return false
        val lasted = times[i + 1] - times[i]
        return lasted >= HELD * short || (i == got.length - 1 && lasted < CUT * short)
    }

    /** Whether the sounds beside the doubled letter [u] were heard differently too, other than the letter itself being written once. */
    private fun besideChanged(changes: List<Edits.Change>, ref: String, u: Awaited): Boolean = changes.any { c ->
        c.kind != Edits.Kind.SAME && c.from < u.until + 1 && c.until > u.from - 1 &&
            !(c.kind == Edits.Kind.LEFT_OUT && ref.substring(c.from, c.until) == u.symbol.toString())
    }

    /** For each place in the expected script, the place in the heard one that answers to it. */
    private fun boundaries(ref: String, got: String, changes: List<Edits.Change>): IntArray {
        val at = IntArray(ref.length + 1)
        for (c in changes) {
            for (k in c.from..c.until) {
                at[k] = c.toFrom + if (c.until > c.from) Math.rint((k - c.from).toDouble() * (c.toUntil - c.toFrom) / (c.until - c.from)).toInt() else 0
            }
        }
        at[ref.length] = got.length
        return at
    }

    /** The run of [symbol] found in [got] between [from] and [until], grown over its neighbours: how long it is, where it starts and ends. */
    private fun run(got: String, from: Int, until: Int, symbol: Char): IntArray {
        var k = -1
        for (x in from until min(until, got.length)) if (got[x] == symbol) { k = x; break }
        if (k < 0) return intArrayOf(0, from, from)
        var s = k
        var e = k
        while (s > 0 && got[s - 1] == symbol) s--
        while (e < got.length && got[e] == symbol) e++
        return intArrayOf(e - s, s, e)
    }

    /** How long, in seconds, the long vowel heard from [from] until [until] was held, its short vowel included, up to the next sound. */
    private fun seconds(got: String, times: FloatArray, from: Int, until: Int): Float {
        val a = if (from > 0 && got[from - 1] in VOWELS) times[from - 1] else times[from]
        return max(0f, times[min(until, times.size - 1)] - a)
    }

    /**
     * Seconds to a count, at this reciter's pace: half the middle natural madd of the
     * recitation, leaving out those a breath ends on (which may be held longer); or of the
     * session's, when this one has fewer than two.
     */
    private fun pace(expected: Expected, heard: HeardScript, at: IntArray, tempo: MutableList<Float>?): Float? {
        val got = heard.symbols
        if (heard.times.size != got.length + 1) return null
        val ends = expected.ends.toSet()
        val natural = ArrayList<Float>()
        for (u in expected.awaited) {
            if (u.kind != Listened.MADD || u.madd != Madd.NATURAL || u.word in ends) continue
            val run = run(got, max(0, at[u.from] - 1), min(got.length, at[u.until] + 1), u.symbol)
            if (run[0] in 1..3) {
                val d = seconds(got, heard.times, run[1], run[2])
                if (d > 0.08f && d < 2f) natural += d
            }
        }
        if (tempo != null) {
            tempo += natural
            while (tempo.size > 40) tempo.removeAt(0)
        }
        val from = if (natural.size >= 2) natural else if (tempo != null && tempo.size >= 3) tempo.toList() else return null
        return from.sorted()[from.size / 2] / 2
    }

    /** A stretch of script without its lengths: runs of a symbol counted once, the signs of length taken out. */
    private fun withoutLength(s: String): String {
        val out = StringBuilder()
        for (c in s) if (out.isEmpty() || out.last() != c) out.append(c)
        return out.filter { it !in LONG && it !in LENGTH_SIGNS }.toString()
    }

    /**
     * The faults in the wording itself, which no rule of tajweed covers and which the model
     * hears least steadily: these are told only if a second hearing makes them too.
     */
    val WORDING: Set<Fault> = setOf(Fault.MADD_MISSING, Fault.MADD_ADDED, Fault.SHADDA_MISSING, Fault.LETTER, Fault.VOWEL, Fault.DROPPED, Fault.ADDED, Fault.WORD_MISSING)

    /** Whether [words] have anything about the wording to stand on a second hearing. */
    fun wording(words: List<WordRecited>): Boolean = words.any { w -> w.corrections.any { it.fault in WORDING } }

    /**
     * [first], a recitation as it was judged, with only those of its remarks about the
     * wording (see [WORDING]) that [second], the same recitation judged from a second
     * hearing (see [SecondHearing]), makes of the same word too. What is told of a rule of
     * tajweed stays as the first hearing had it, lengths and all: the second is played
     * faster and is no judge of those. A word the first hearing took for not said and the
     * second heard is told as said, with nothing judged in it.
     */
    fun confirmed(first: List<WordRecited>, second: List<WordRecited>): List<WordRecited> {
        val again = second.associateBy { it.index }
        return first.map { word ->
            val other = again[word.index]
            fun stands(fault: Fault) = fault !in WORDING || other?.corrections?.any { it.fault == fault } == true
            if (word.corrections.all { stands(it.fault) }) return@map word
            if (word.unsaid) {
                if (other == null) return@map word
                return@map WordRecited(word.index, other.stopped, emptyList(), emptyList(), other.wanted, other.listened, other.measures.map { Measure(it.awaited, it.wanted, it.wanted, null) })
            }
            WordRecited(
                word.index, word.stopped, word.corrections.filter { stands(it.fault) }, word.madds, word.wanted, word.listened,
                word.measures.map { m -> if (m.fault == null || stands(m.fault)) m else Measure(m.awaited, m.wanted, m.wanted, null) },
                word.heardFrom, word.heardUntil,
            )
        }
    }

    /** How sound a recitation was, 0..100: the share of its words with nothing to correct. */
    fun score(words: List<WordRecited>): Int = if (words.isEmpty()) 0 else (100f * words.count { it.sound } / words.size).roundToInt()
}
