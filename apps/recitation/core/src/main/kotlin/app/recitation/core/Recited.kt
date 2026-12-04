package app.recitation.core

import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlin.math.abs

/*
 * Checking a learner's recitation against what the verse asks for.
 *
 * The tajweed model writes what it heard in the Quran phonetic script (see HeardScript).
 * What a correct recitation sounds like, in the same script, is worked out beforehand for
 * every word of the Quran (tools/make_tajweed_reference.py) and read here. The two are
 * lined up sound by sound and every difference is named the way a teacher would name it.
 *
 * The way of comparing is that of the rule engine published with the model ("imam.py",
 * HisnLabs Tajweed v2, Apache-2.0), written again here in Kotlin: the breaths, the units a
 * teacher listens for, the allowance of one count either way, and the measuring of long
 * madds by the clock are all its own.
 */

/** The kinds of madd, by the letter the reference file writes for each, with the counts a teacher accepts in Hafs. */
enum class Madd(val letter: Char, val allowed: Set<Int>) {
    NATURAL('n', setOf(2)),
    MUNFASIL('f', setOf(2, 4, 5)),
    MUTTASIL('t', setOf(4, 5, 6)),
    MUTTASIL_AT_STOP('T', setOf(4, 5, 6)),
    LAZIM('z', setOf(6)),
    ARID('r', setOf(2, 4, 6)),
    LIN('l', setOf(2, 4, 6)),
}

/** A long vowel of a word that falls under a rule of madd: where it is in the word's script. */
class MaddAt(val from: Int, val until: Int, val rule: Madd)

/**
 * One way a word sounds: its [script]; whether it ends in a nun or tanween that merges
 * into the next word, or is turned into a mim before its ب ([merges]); and its madds.
 */
class Form(val script: String, val merges: Boolean, val madds: List<MaddAt>)

/**
 * A word of a verse as a correct recitation sounds, which depends on where the reciter
 * breathes: [inside] a breath, [first] in one, [last] in one (the form it takes at a
 * stop), or a breath of its own ([alone]).
 */
class WordForms(val inside: Form, val first: Form, val last: Form, val alone: Form)

/** Reads the reference file: the forms of every word, verse by verse. */
object TajweedReference {
    /** The verses of [surah], each as its words' forms, from the gzipped file at [gz]. Empty if the surah isn't there. */
    fun surah(gz: InputStream, surah: Int): List<List<WordForms>> {
        val mine = "$surah:"
        val out = ArrayList<List<WordForms>>()
        GZIPInputStream(gz).bufferedReader().useLines { lines ->
            var seen = false
            for (line in lines) {
                if (line.startsWith(mine)) {
                    seen = true
                    out += verse(line)
                } else if (seen) break
            }
        }
        return out
    }

    /** The verses of each of [surahs], by its number, read in one go through the file. */
    fun surahs(gz: InputStream, surahs: Set<Int>): Map<Int, List<List<WordForms>>> {
        val out = LinkedHashMap<Int, ArrayList<List<WordForms>>>()
        GZIPInputStream(gz).bufferedReader().useLines { lines ->
            for (line in lines) {
                val surah = line.substringBefore(':').toIntOrNull() ?: continue
                if (surah in surahs) out.getOrPut(surah) { ArrayList() } += verse(line)
            }
        }
        return out
    }

    /** One line of the file: "surah:verse", then each word after a tab. */
    fun verse(line: String): List<WordForms> = line.split('\t').drop(1).map(::word)

    private fun word(cell: String): WordForms {
        val parts = cell.split('|')
        val inside = form(parts[0])
        val first = parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let(::form) ?: inside
        val last = parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let(::form) ?: inside
        val alone = parts.getOrNull(3)?.takeIf { it.isNotEmpty() }?.let(::form) ?: last
        return WordForms(inside, first, last, alone)
    }

    private fun form(text: String): Form {
        val at = text.indexOf('@')
        val head = if (at < 0) text else text.substring(0, at)
        val merges = head.endsWith('~')
        val madds = if (at < 0) emptyList() else text.substring(at + 1).split(',').map { m ->
            val dash = m.indexOf('-')
            val rule = Madd.entries.first { it.letter == m.last() }
            MaddAt(m.substring(0, dash).toInt(), m.substring(dash + 1, m.length - 1).toInt(), rule)
        }
        return Form(if (merges) head.dropLast(1) else head, merges, madds)
    }
}

/** What a teacher listens for at one place of the expected script. */
enum class Listened {
    MADD, QALQALAH, IKHFA, IQLAB, GHUNNAH, IDGHAM_GHUNNAH, IDGHAM, SHADDA,

    /** A mim hidden before ب (ikhfa shafawi): it sounds as a turned nun does, but it is a mim's own rule. */
    IKHFA_SHAFAWI,
}

/** One thing listened for: [from] until [until] of the expected script, in [word] (counted within the breaths as recited). */
class Awaited(val from: Int, val until: Int, val kind: Listened, val word: Int, val counts: Int = 0, val madd: Madd? = null, val symbol: Char = ' ')

/**
 * What a correct recitation of some words sounds like, as they were actually delivered:
 * in one breath or several, each breath's last word in the form it takes at a stop.
 * A word gone back to after a stop is in it twice.
 *
 * [script] is the whole of it; word k of it is [spans]`[2k]` until [spans]`[2k + 1]`.
 * [index] says which word of the verse each is, and [ends] which of them end a breath.
 * [gaps] are the places in the script where words that weren't said have been taken out
 * (see [without]), and [verse] the verse it is words of.
 */
class Expected(
    val script: String,
    val spans: IntArray,
    val awaited: List<Awaited>,
    val index: IntArray,
    val ends: IntArray,
    val gaps: IntArray = IntArray(0),
    private val verse: List<WordForms>? = null,
) {
    val words: Int get() = index.size

    /**
     * This without the words marked in [unsaid]: what is left to line up with what was
     * [heard] when those weren't said. What was listened for in them goes with them.
     *
     * Where the words at a breath's end weren't said, the reader may have stopped on the
     * last one they did say (reciting half a verse, one stops on its middle word, and says
     * it as a word is said at a stop), or have run on past the others. Whichever brings
     * the script nearer to what was heard is taken, as for a stop anywhere else (see
     * [recited]); of two as near, the stop.
     */
    fun without(unsaid: BooleanArray, heard: String): Expected {
        val running = taken(unsaid)
        val verse = verse ?: return running
        val parts = ArrayList<Expected>()
        var from = 0
        var cut = false
        for (end in ends) {
            val first = (from..end).firstOrNull { !unsaid[it] }
            if (first != null) {
                val last = (from..end).last { !unsaid[it] }
                if (first != from || last != end) cut = true
                parts += breath(verse, index[first], index[last] + 1).taken(BooleanArray(last - first + 1) { unsaid[first + it] })
            }
            from = end + 1
        }
        if (!cut) return running
        val stopped = joined(parts)
        return if (Edits.distance(stopped.script, heard) <= Edits.distance(running.script, heard)) stopped else running
    }

    /** This with the words marked in [unsaid] taken out as they stand, and with them whatever rests on one of them from the word before (a nun merged into it). */
    private fun taken(unsaid: BooleanArray): Expected {
        if (unsaid.none { it }) return this
        val text = StringBuilder()
        val kept = ArrayList<Int>()
        val moved = IntArray(words) // how far back each word that stays has come
        val gaps = ArrayList<Int>()
        for (k in 0 until words) {
            if (unsaid[k]) {
                if (gaps.lastOrNull() != text.length) gaps += text.length
                continue
            }
            moved[k] = spans[2 * k] - text.length
            kept += k
            text.append(script, spans[2 * k], spans[2 * k + 1])
        }
        fun wordAt(x: Int) = (0 until words).first { spans[2 * it] <= x && x < spans[2 * it + 1] }
        val place = IntArray(words) { -1 }
        for ((j, k) in kept.withIndex()) place[k] = j
        // A breath ends on the last of its words that was said.
        val breaths = ArrayList<Int>()
        var from = 0
        for (end in ends) {
            (from..end).lastOrNull { !unsaid[it] }?.let { breaths += place[it] }
            from = end + 1
        }
        return Expected(
            text.toString(),
            IntArray(2 * kept.size) { spans[2 * kept[it / 2] + it % 2] - moved[kept[it / 2]] },
            // Where it is said decides how far it has moved: for a nun merged into the next word, that word.
            awaited.filter { u -> !unsaid[u.word] && (u.from until u.until).none { unsaid[wordAt(it)] } }
                .map { u -> moved[wordAt(u.from)].let { by -> Awaited(u.from - by, u.until - by, u.kind, place[u.word], u.counts, u.madd, u.symbol) } },
            IntArray(kept.size) { index[kept[it]] },
            breaths.toIntArray(),
            gaps.toIntArray(),
            verse,
        )
    }

    /**
     * Which word a reciter has reached who has so far been heard to say [heard]: for
     * lighting the word up while they recite. -1 before the first sound.
     */
    fun reached(heard: String): Int = wordAt(place(heard))

    /** How far through the script a reciter is who has so far been heard to say [heard], all of it from the start: a place in [script], 0 before the first sound. */
    fun place(heard: String): Int = Edits.reach(script, heard)

    /**
     * How far through the script a reciter is whose last few seconds were heard as [tail]:
     * the place in [script] where those sounds end, wherever in it they begin. [before] is
     * the place they were last known to have reached: the tail is looked for from a little
     * before it to as far past it as the tail is long, and if it isn't there, anywhere. Null
     * if what was heard is too unlike any stretch of the script to say.
     *
     * Hearing only the tail keeps the work the same however long the recitation has gone
     * on, so the place is known as soon after it is reached at the end of a long verse as
     * at its start.
     */
    fun place(tail: String, before: Int): Int? {
        if (tail.length < LEAST_TAIL) return null
        fun near(found: Edits.Found?) = found?.takeIf { it.cost * TAIL_PARTS <= tail.length * TAIL_OFF }?.until
        val from = (before - TAIL_BACK).coerceAtLeast(0)
        val until = (before + tail.length + TAIL_AHEAD).coerceAtMost(script.length)
        return near(Edits.within(script, tail, from, until, before)) ?: near(Edits.within(script, tail, after = before))
    }

    /** The word of the verse (counted from 0) that [place] in the script falls in; -1 before the first sound. */
    fun wordAt(place: Int): Int {
        if (place <= 0) return -1
        for (k in 0 until words) if (place <= spans[2 * k + 1]) return index[k]
        return index[words - 1]
    }

    /** How far through its word [place] is, 0..1: for telling which of the word's letters is being said. */
    fun partAt(place: Int): Float {
        if (place <= 0) return 0f
        for (k in 0 until words) if (place <= spans[2 * k + 1]) {
            val length = spans[2 * k + 1] - spans[2 * k]
            return if (length <= 0) 1f else ((place - spans[2 * k]).toFloat() / length).coerceIn(0f, 1f)
        }
        return 1f
    }

    companion object {
        private const val LONG = "اۥۦ"
        private const val VOWELS = "َُِ"

        /** The fewest sounds of a tail that say where a reciter is. */
        private const val LEAST_TAIL = 3

        /** A tail may differ from the script by this many sounds in every [TAIL_PARTS] and still be placed. */
        private const val TAIL_OFF = 2
        private const val TAIL_PARTS = 5

        /** How many sounds before the place last reached, and past where the tail would end, it is looked for first. */
        private const val TAIL_BACK = 24
        private const val TAIL_AHEAD = 24

        /** How far from a silence, in sounds, the end of a breath may be lined up and still be taken to end there. */
        private const val NEAR = 2

        /**
         * Whether the hidden mim that ends at [until] of [form], a way a word sounds, is the
         * word's own mim, hidden before a ب that opens the next word («هُم بِهِ»), and not a nun
         * or a tanween turned into one («مِنۢ بَعْدِ», «سَمِيعٌۢ بَصِيرٌ», «أَنۢبِئْهُم»). A nun
         * inside a word is always a turned one; at a word's end the reference file marks a
         * nun or a tanween that goes into the next word ([Form.merges]), and a mim it leaves
         * unmarked.
         */
        private fun ownMim(form: Form, until: Int): Boolean = until == form.script.length && !form.merges

        /** The words [from] until [until] of [verse] said in one breath. */
        fun breath(verse: List<WordForms>, from: Int, until: Int): Expected {
            val count = until - from
            val forms = List(count) { k ->
                val word = verse[from + k]
                when {
                    count == 1 -> word.alone
                    k == 0 -> word.first
                    k == count - 1 -> word.last
                    else -> word.inside
                }
            }
            val script = StringBuilder()
            val spans = IntArray(2 * count)
            for ((k, form) in forms.withIndex()) {
                spans[2 * k] = script.length
                script.append(form.script)
                spans[2 * k + 1] = script.length
            }
            val text = script.toString()
            fun wordAt(i: Int): Int {
                for (k in 0 until count) if (spans[2 * k] <= i && i < spans[2 * k + 1]) return k
                return count - 1
            }
            val awaited = ArrayList<Awaited>()
            val ruled = HashSet<Int>()
            // The madds the phonetizer tagged, and every echo of a qalqalah.
            for ((k, form) in forms.withIndex()) {
                for (madd in form.madds) {
                    val s = spans[2 * k] + madd.from
                    val e = spans[2 * k] + madd.until
                    awaited += Awaited(s, e, Listened.MADD, k, counts = e - s + if (madd.rule == Madd.LIN) 1 else 0, madd = madd.rule, symbol = text[s])
                    for (x in s until e) ruled += x
                }
            }
            for (q in text.indices) if (text[q] == 'ڇ') { awaited += Awaited(q, q + 1, Listened.QALQALAH, wordAt(q), symbol = 'ڇ'); ruled += q }
            // The rest is read off the script itself: runs of one symbol.
            var i = 0
            while (i < text.length) {
                var j = i
                while (j < text.length && text[j] == text[i]) j++
                val c = text[i]
                val n = j - i
                val w = wordAt(i)
                if (i !in ruled) {
                    val before = if (i > 0) wordAt(i - 1) else w
                    when {
                        c == 'ں' -> awaited += Awaited(i, j, Listened.IKHFA, w, n, symbol = c)
                        // A hidden mim before ب: a nun turned into one (iqlab), or a mim that was there all along (ikhfa shafawi).
                        c == '۾' -> awaited += Awaited(i, j, if (ownMim(forms[w], j - spans[2 * w])) Listened.IKHFA_SHAFAWI else Listened.IQLAB, w, n, symbol = c)
                        // ننننَ / ممممِ: a nun or mim with a shadda, or a nun merged into one.
                        (c == 'ن' || c == 'م') && n >= 3 -> {
                            val merged = before != w && forms[before].merges
                            awaited += Awaited(i, j, if (merged) Listened.IDGHAM_GHUNNAH else Listened.GHUNNAH, if (merged) before else w, n, symbol = c)
                        }
                        // «مَن يَقُولُ» → مَيييَقُ: a nun merged into ي or و, with its ghunnah.
                        (c == 'ي' || c == 'و') && n >= 3 -> awaited += Awaited(i, j, Listened.IDGHAM_GHUNNAH, w, n, symbol = c)
                        // A doubled letter: a shadda, or a nun merged away without ghunnah.
                        c !in LONG && c !in VOWELS && n == 2 ->
                            if (i == spans[2 * w] && before != w && forms[before].merges) awaited += Awaited(i, j, Listened.IDGHAM, before, 2, symbol = c)
                            else awaited += Awaited(i, j, Listened.SHADDA, w, 2, symbol = c)
                    }
                }
                i = j
            }
            awaited.sortBy { it.from }
            return Expected(text, spans, awaited, IntArray(count) { from + it }, intArrayOf(count - 1), verse = verse)
        }

        /** Several breaths, in the order they were recited, as one. */
        fun joined(parts: List<Expected>): Expected {
            val script = StringBuilder()
            val spans = ArrayList<Int>()
            val awaited = ArrayList<Awaited>()
            val index = ArrayList<Int>()
            val ends = ArrayList<Int>()
            val gaps = ArrayList<Int>()
            for (part in parts) {
                val o = script.length
                val w0 = index.size
                for (x in part.gaps) gaps += x + o
                for (x in part.spans) spans += x + o
                for (u in part.awaited) awaited += Awaited(u.from + o, u.until + o, u.kind, u.word + w0, u.counts, u.madd, u.symbol)
                for (x in part.index) index += x
                script.append(part.script)
                ends += index.size - 1
            }
            return Expected(script.toString(), spans.toIntArray(), awaited, index.toIntArray(), ends.toIntArray(), gaps.toIntArray(), parts.firstOrNull()?.verse)
        }

        /**
         * The verse as the reciter delivered it, going by what was [heard]: where they
         * stopped, so the word takes the form it has at a stop, and where they began again,
         * often a few words back. A breath is split wherever that brings the expected
         * script clearly closer to what was heard: by at least [margin] sounds.
         *
         * Many stops change less than that: a tanween read as an alif, the echo of a
         * qalqalah, a last vowel left off. So where the reciter was heard to fall silent
         * ([silences]: how many sounds had been heard at each, see [Silences.among]) one
         * sound is enough. Without a silence it is not: a nun not merged into the next
         * word is a mistake, and would pass for a stop.
         */
        fun recited(verse: List<WordForms>, heard: String, back: Int = 4, margin: Int = 3, silences: IntArray = IntArray(0)): Expected {
            val cache = HashMap<Long, Expected>()
            fun breathOf(a: Int, b: Int) = cache.getOrPut(a.toLong() shl 32 or b.toLong()) { breath(verse, a, b) }
            fun script(breaths: List<IntArray>): String = breaths.joinToString("") { breathOf(it[0], it[1]).script }
            // Whether breath [i] of [breaths] ends where a silence was heard, give or take a sound or two.
            fun endsInSilence(breaths: List<IntArray>, i: Int): Boolean {
                val end = script(breaths.subList(0, i + 1)).length
                for (c in Edits.between(script(breaths), heard)) {
                    if (end < c.from || end > c.until) continue
                    val at = when (c.kind) {
                        Edits.Kind.SAME, Edits.Kind.REPLACED -> c.toFrom + minOf(end - c.from, c.toUntil - c.toFrom)
                        Edits.Kind.ADDED -> c.toUntil
                        Edits.Kind.LEFT_OUT -> c.toFrom
                    }
                    return silences.any { abs(it - at) <= NEAR }
                }
                return false
            }
            class Tried(val cost: Int, val breaths: List<IntArray>, val split: Int)
            var breaths = listOf(intArrayOf(0, verse.size))
            var best = Edits.distance(script(breaths), heard)
            while (true) {
                val tried = ArrayList<Tried>()
                for ((i, breath) in breaths.withIndex()) {
                    val a = breath[0]
                    val b = breath[1]
                    for (k in a + 1 until b) {              // stop after word k - 1 ...
                        for (j in maxOf(a + 1, k - back)..k) { // ... and begin again from word j (before k: words said again)
                            val split = breaths.subList(0, i) + listOf(intArrayOf(a, k), intArrayOf(j, b)) + breaths.subList(i + 1, breaths.size)
                            val c = Edits.distance(script(split), heard)
                            if (c < best) tried += Tried(c, split, i)
                        }
                    }
                }
                // The closest first; of two as close, the one tried first.
                val chosen = tried.sortedBy { it.cost }.firstOrNull {
                    it.cost <= best - margin || (silences.isNotEmpty() && endsInSilence(it.breaths, it.split))
                } ?: break
                best = chosen.cost
                breaths = chosen.breaths
            }
            return joined(breaths.map { breathOf(it[0], it[1]) })
        }
    }
}
