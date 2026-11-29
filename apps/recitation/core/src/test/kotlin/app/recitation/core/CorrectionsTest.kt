package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The corrections against those of the rule engine they were written after (imam.py, with
 * the HisnLabs Tajweed v2 model): real verses as the model heard expert reciters, and the
 * same with mistakes written into what was heard. Each case in corrections.txt has the
 * verse's reference line (R), what was heard (H) with the model's sureness (P) and times
 * (T), and for each word as recited (N): its place in the verse, whether the reciter
 * stopped on it, its faults, and its madds as heard.
 */
class CorrectionsTest {
    private class Case(val name: String, val reference: String, val heard: HeardScript, val words: List<String>)

    private fun cases(): List<Case> {
        val text = javaClass.getResourceAsStream("/corrections.txt")!!.bufferedReader().readText()
        return text.trim().split("\n\n").map { block ->
            val lines = block.split('\n')
            fun of(key: Char) = lines.first { it.startsWith("$key ") }.substring(2)
            val symbols = of('H')
            Case(
                of('C'), of('R'),
                HeardScript(symbols, of('P').split(' ').map { it.toFloat() }.toFloatArray(), of('T').split(' ').map { it.toFloat() }.toFloatArray()),
                lines.filter { it.startsWith("N ") }.map { it.substring(2) },
            )
        }
    }

    private fun told(words: List<WordRecited>): List<String> = words.map { w ->
        "${w.index} ${if (w.stopped) 1 else 0} ${w.corrections.map { it.fault.name }.sorted().joinToString(",")};${w.madds.joinToString(",") { "${it.rule.name}=${it.counts}" }}"
    }

    @Test
    fun `the word reached is known while the verse is still being recited`() {
        // Al-Fatihah's second verse: four words.
        val line = cases().first { it.name.contains(" 1:2 as recited") }.reference
        val whole = Expected.breath(TajweedReference.verse(line), 0, 4)
        assertEquals(-1, whole.reached(""))
        assertEquals(0, whole.reached("ءَلحَم"))
        assertEquals(1, whole.reached("ءَلحَمدُلِللَا"))
        assertEquals(2, whole.reached("ءَلحَمدُلِللَااهِرَب"))
        assertEquals(3, whole.reached("ءَلحَمدُلِللَااهِرَببِلعَاالَ"))
    }

    @Test
    fun `a correction names the rules it is about, which give it its colour`() {
        // A madd by its kind; the nasal rules; the echo. A mistake in the wording has no rule.
        assertEquals(Family.MADD_WAJIB, Correction(Fault.MADD_SHORT, clear = false, madd = Madd.MUTTASIL).family)
        assertEquals(Family.MADD_JAIZ, Correction(Fault.MADD_LONG, clear = false, madd = Madd.ARID).family)
        assertEquals(setOf(Rule.MADD_LAZIM), Correction(Fault.MADD_MISSING, clear = true, madd = Madd.LAZIM).rules)
        assertEquals(Family.MADD_TABII, Correction(Fault.MADD_MISSING, clear = true, madd = Madd.NATURAL).family)
        assertEquals(setOf(Rule.IKHFA, Rule.IKHFA_SHAFAWI), Correction(Fault.IKHFA_CLEAR, clear = false).rules)
        assertEquals(Family.NASAL, Correction(Fault.IDGHAM_MISSED, clear = false, wanted = "ي").family)
        assertEquals(Family.QUIET, Correction(Fault.IDGHAM_MISSED, clear = false, wanted = "ر").family)
        assertEquals(Family.ECHO, Correction(Fault.QALQALAH_MISSING, clear = false, wanted = "ب").family)
        assertEquals(null, Correction(Fault.LETTER, clear = true, wanted = "ق", heard = "ك").family)
        // Every fault is placed, and every family but the heavy letters, which the model doesn't judge, has a fault that leads to it.
        val reached = Fault.entries.flatMap { fault -> Madd.entries.mapNotNull { Correction(fault, clear = false, madd = it, wanted = "ي").family } + listOfNotNull(Correction(fault, clear = false, wanted = "ل").family) }.toSet()
        assertEquals(Family.entries.toSet() - Family.HEAVY, reached)
    }

    @Test
    fun `says what the rule engine it follows says`() {
        val cases = cases()
        assertTrue(cases.size > 200)
        val differing = ArrayList<String>()
        for (case in cases) {
            val verse = TajweedReference.verse(case.reference)
            val expected = Expected.recited(verse, case.heard.symbols)
            // As the engine tells them: the app itself is more careful about a letter said for another (see Corrections.Care).
            val got = told(Corrections.of(expected, case.heard, care = Corrections.Care.ENGINE))
            if (got != case.words) differing += "${case.name}\n  want ${case.words}\n  got  $got"
        }
        assertEquals(emptyList(), differing.take(5), "${differing.size} of ${cases.size} cases differ")
    }

    /** A real verse as the model heard an expert recite it (follow.txt, see [FollowerTest]). */
    private class Said(val name: String, val forms: List<WordForms>, val heard: HeardScript, val silences: FloatArray) {
        /** Where in what was heard each word of the verse begins, and after the last, where it all ends. */
        val begins: IntArray by lazy {
            val whole = Expected.breath(forms, 0, forms.size)
            val at = IntArray(whole.script.length + 1)
            for (c in Edits.between(whole.script, heard.symbols)) {
                for (k in c.from..c.until) at[k] = c.toFrom + if (c.until > c.from) Math.rint((k - c.from).toDouble() * (c.toUntil - c.toFrom) / (c.until - c.from)).toInt() else 0
            }
            IntArray(forms.size + 1) { if (it == forms.size) heard.symbols.length else at[whole.spans[2 * it]] }
        }

        /** How it goes with the sounds [from] until [until] never heard. */
        fun without(from: Int, until: Int): List<WordRecited>? {
            val left = HeardScript(
                heard.symbols.removeRange(from, until),
                heard.sureness.filterIndexed { i, _ -> i !in from until until }.toFloatArray(),
                heard.times.filterIndexed { i, _ -> i !in from until until }.toFloatArray(),
            )
            if (left.symbols.length < 2) return null
            return Corrections.of(Expected.recited(forms, left.symbols, silences = Silences.among(left.times, silences)), left)
        }
    }

    private fun said(): List<Said> = javaClass.getResourceAsStream("/follow.txt")!!.bufferedReader().readText().trim().split("\n\n").map { block ->
        val lines = block.split('\n')
        fun of(key: Char) = lines.first { it.startsWith("$key ") || it == "$key" }.drop(2)
        fun numbers(key: Char) = of(key).split(' ').filter { it.isNotEmpty() }.map { it.toFloat() }.toFloatArray()
        Said(of('C'), TajweedReference.verse(of('R')), HeardScript(of('H'), numbers('P'), numbers('T')), numbers('Q'))
    }

    private fun faults(word: WordRecited) = word.corrections.map { it.fault }

    @Test
    fun `each thing listened for is told as it was heard, and what is corrected is what was measured`() {
        var measured = 0
        var faulted = 0
        for (case in cases()) {
            val words = Corrections.of(Expected.recited(TajweedReference.verse(case.reference), case.heard.symbols), case.heard)
            for (word in words) {
                // A word that wasn't said has nothing measured in it; one that was has every thing listened for measured.
                if (word.unsaid) assertTrue(word.measures.isEmpty(), case.name)
                assertEquals(word.listened.size, word.measures.size, case.name)
                for (m in word.measures) {
                    measured++
                    if (m.fault == null) {
                        // Nothing to correct: it is told as held for what it is due.
                        assertEquals(m.wanted, m.heard, case.name)
                    } else {
                        faulted++
                        assertTrue(word.corrections.any { it.fault == m.fault }, "${case.name}: ${m.fault} measured but not corrected")
                        assertTrue(m.heard != m.wanted || m.awaited.kind != Listened.MADD, "${case.name}: a madd held as due is corrected")
                    }
                }
                // And the other way: a correction about a rule's place is one of the things measured there.
                for (c in word.corrections) {
                    if (Drills.topicOf(c) == null || c.fault in setOf(Fault.LETTER, Fault.MADD_UNEVEN, Fault.MADD_ADDED)) continue
                    assertTrue(word.measures.any { it.fault == c.fault }, "${case.name}: ${c.fault} corrected but not measured")
                }
            }
        }
        assertTrue(measured > 2_000 && faulted > 50, "$measured measured, $faulted of them to correct")
        // Al-Fatihah's second verse as an expert recites it: the madd it ends on, held for one of its lengths.
        val fatihah = cases().first { it.name.contains(" 1:2 as recited") }
        val last = Corrections.of(Expected.recited(TajweedReference.verse(fatihah.reference), fatihah.heard.symbols), fatihah.heard).last()
        val madd = last.measures.single { it.awaited.madd == Madd.ARID }
        assertTrue(madd.fault == null && madd.heard in Madd.ARID.allowed, "held for ${madd.heard}")
    }

    @Test
    fun `each word that was said is placed in what was recited, for playing it back`() {
        /** The case as the app hears it: with when its last sound ended, which the cases' own times leave out. */
        fun timed(heard: HeardScript) = HeardScript(heard.symbols, heard.sureness, heard.times + floatArrayOf((heard.times.lastOrNull() ?: 0f) + 0.1f))
        var placed = 0
        for (case in cases()) {
            val heard = timed(case.heard)
            val words = Corrections.of(Expected.recited(TajweedReference.verse(case.reference), heard.symbols), heard)
            val end = heard.times.last()
            var before = -1f
            for (word in words) {
                if (word.unsaid) {
                    // Nothing of a word that wasn't said can be played.
                    assertEquals(-1f, word.heardFrom, case.name)
                    continue
                }
                // In the take, and not before the word before it (a reciter who goes back says a word again later on).
                assertTrue(word.heardFrom >= 0f && word.heardUntil <= end + 0.001f && word.heardUntil >= word.heardFrom, "${case.name}: ${word.heardFrom}..${word.heardUntil} of $end")
                assertTrue(word.heardFrom >= before - 0.001f, "${case.name}: a word begins before the one before it")
                before = word.heardFrom
                placed++
            }
            // Without a time for every sound and for the end, as the cases come, nothing is placed.
            assertTrue(Corrections.of(Expected.recited(TajweedReference.verse(case.reference), case.heard.symbols), case.heard).all { it.heardFrom == -1f }, case.name)
        }
        assertTrue(placed > 2_000, "$placed words placed")
        // Al-Fatihah's second verse: four words, one after another, the last ending where the recitation does.
        val fatihah = cases().first { it.name.contains(" 1:2 as recited") }
        val heard = timed(fatihah.heard)
        val words = Corrections.of(Expected.recited(TajweedReference.verse(fatihah.reference), heard.symbols), heard)
        assertEquals(4, words.size)
        for (k in 1..3) assertEquals(words[k - 1].heardUntil, words[k].heardFrom, 0.001f)
        assertEquals(heard.times.last(), words[3].heardUntil, 0.001f)
    }

    /** Al-Fatihah's second verse, said in one breath, and how it sounds when said right. */
    private fun second(): Pair<Expected, String> {
        val verse = TajweedReference.verse(cases().first { it.name.contains(" 1:2 as recited") }.reference)
        val expected = Expected.breath(verse, 0, verse.size)
        return expected to expected.script
    }

    /** [script] heard with [was] in place of the first [wanted] in it, the model [sure] of that sound and giving its twin a chance of [rival]. */
    private fun misheard(script: String, wanted: Char, was: Char, sure: Float = 0.99f, rival: Float = 0f): HeardScript {
        val at = script.indexOf(wanted)
        val said = script.substring(0, at) + was + script.substring(at + 1)
        return HeardScript(said, FloatArray(said.length) { if (it == at) sure else 1f }, FloatArray(0), FloatArray(said.length) { if (it == at) rival else 0f })
    }

    private fun letters(words: List<WordRecited>) = words.flatMap { w -> w.corrections.filter { it.fault == Fault.LETTER }.map { it.wanted + ">" + it.heard } }

    @Test
    fun `a letter said for its twin is told, unless the model nearly heard the right one`() {
        val (expected, script) = second()
        // «ٱلْحَمْدُ» said with a ه: the two are made close together, and a reciter does say one for the other.
        assertEquals(listOf("ح>ه"), letters(Corrections.of(expected, misheard(script, 'ح', 'ه'))))
        // The model wrote ه but gave ح one chance in ten at that moment: it was torn, and the reciter isn't corrected for it.
        assertEquals(emptyList(), letters(Corrections.of(expected, misheard(script, 'ح', 'ه', rival = 0.1f))))
        // One chance in a hundred is no doubt worth the name: told.
        assertEquals(listOf("ح>ه"), letters(Corrections.of(expected, misheard(script, 'ح', 'ه', rival = 0.01f))))
        // The rule engine the corrections follow knows nothing of this, and tells it either way.
        assertEquals(listOf("ح>ه"), letters(Corrections.of(expected, misheard(script, 'ح', 'ه', rival = 0.1f), care = Corrections.Care.ENGINE)))
    }

    @Test
    fun `two letters nothing alike are told only when the model is very sure`() {
        val (expected, script) = second()
        // A م heard as a ج: no reciter says that, so it takes more than the usual sureness to be told.
        assertEquals(emptyList(), letters(Corrections.of(expected, misheard(script, 'م', 'ج', sure = 0.9f))))
        assertEquals(listOf("م>ج"), letters(Corrections.of(expected, misheard(script, 'م', 'ج', sure = 0.99f))))
        // Letters a reciter does mix up are told at the usual sureness.
        assertEquals(listOf("ح>ه"), letters(Corrections.of(expected, misheard(script, 'ح', 'ه', sure = 0.9f))))
        assertEquals(listOf("د>ذ"), letters(Corrections.of(expected, misheard(script, 'د', 'ذ', sure = 0.9f))))
        // The echo of a qalqalah, or a sign of length, heard where a letter stands is not a letter said for another.
        assertEquals(emptyList(), letters(Corrections.of(expected, misheard(script, 'م', 'ڇ'))))
        assertEquals(listOf("م>ڇ"), letters(Corrections.of(expected, misheard(script, 'م', 'ڇ'), care = Corrections.Care.ENGINE)))
        // As the engine tells them, every one is told at the one sureness.
        assertEquals(listOf("م>ج"), letters(Corrections.of(expected, misheard(script, 'م', 'ج', sure = 0.9f), care = Corrections.Care.ENGINE)))
    }

    @Test
    fun `the place a reciter has reached is found from the last few seconds heard`() {
        // Every expert verse of three words or more, followed as it is recited: a look every 0.4 s at the last 3.5 s of sound.
        var looks = 0
        var same = 0
        var lost = 0
        for (case in cases().filter { it.name.contains("as recited") }) {
            val verse = TajweedReference.verse(case.reference)
            if (verse.size < 3) continue
            val whole = Expected.breath(verse, 0, verse.size)
            val symbols = case.heard.symbols
            val times = case.heard.times
            var before = 0
            var t = 1.0f
            while (t <= times[symbols.length - 1] + 0.4f) {
                val said = symbols.indices.count { times[it] <= t }
                val from = symbols.indices.count { times[it] <= t - 3.5f }
                // Until there is more than the tail's length of sound, all of it is heard, from the start.
                val at = if (from == 0) whole.place(symbols.substring(0, said)) else whole.place(symbols.substring(from, said), before)
                looks++
                if (at == null) lost++ else {
                    before = at
                    if (whole.wordAt(at) == whole.wordAt(whole.place(symbols.substring(0, said)))) same++
                }
                t += 0.4f
            }
        }
        // The word it finds is the word hearing everything from the start finds, all but once in a hundred looks.
        assertTrue(looks > 500, "$looks looks")
        assertTrue(same * 100 >= looks * 97, "$same of $looks looks found the same word; $lost found none")
        // The place in a word: nothing of it at its start, all of it at its end.
        val whole = Expected.breath(TajweedReference.verse(cases().first { it.name.contains(" 1:2 as recited") }.reference), 0, 4)
        assertEquals(-1, whole.wordAt(0))
        assertEquals(0f, whole.partAt(0))
        assertEquals(3, whole.wordAt(whole.script.length))
        assertEquals(1f, whole.partAt(whole.script.length))
        assertTrue(whole.partAt(whole.spans[3] + 1) in 0.01f..0.5f)
        // A tail unlike anything in the verse says nothing.
        assertEquals(null, whole.place("ققققققققققق", 5))
        assertEquals(null, whole.place("قق", 5))
    }

    @Test
    fun `a word that was not said is told as not said, and judged for nothing`() {
        var tried = 0
        var blamed = 0
        for (verse in said()) {
            val whole = Corrections.of(Expected.recited(verse.forms, verse.heard.symbols, silences = Silences.among(verse.heard.times, verse.silences)), verse.heard).associate { it.index to faults(it) }
            // Every word of it in turn, passed over.
            for (k in verse.forms.indices) {
                val words = verse.without(verse.begins[k], verse.begins[k + 1]) ?: continue
                tried++
                val passed = words.single { it.index == k }
                assertEquals(listOf(Fault.WORD_MISSING), faults(passed), "${verse.name} without word $k")
                assertTrue(passed.unsaid && passed.madds.isEmpty() && passed.listened.isEmpty(), "${verse.name} without word $k: something was still listened for in it")
                // And the words that were said aren't corrected for it.
                if (words.any { it.index != k && (faults(it) - whole.getValue(it.index).toSet()).isNotEmpty() }) blamed++
            }
        }
        assertTrue(tried > 150)
        // But where the sounds taken out here took one of a neighbour's with them: a handful.
        assertTrue(blamed * 50 <= tried, "a word that was said was corrected for one that wasn't in $blamed of $tried")
    }

    @Test
    fun `a verse recited only in part has the rest told as not said`() {
        var tried = 0
        var blamed = 0
        for (verse in said()) {
            val whole = Corrections.of(Expected.recited(verse.forms, verse.heard.symbols, silences = Silences.among(verse.heard.times, verse.silences)), verse.heard).associate { it.index to faults(it) }
            for (k in 1 until verse.forms.size) {
                val words = verse.without(verse.begins[k], verse.heard.symbols.length) ?: continue
                tried++
                for (word in words) {
                    if (word.index >= k) assertTrue(faults(word) == listOf(Fault.WORD_MISSING) && word.madds.isEmpty() && word.listened.isEmpty(), "${verse.name}, $k words said: word ${word.index} was told ${faults(word)}")
                    else assertTrue(!word.unsaid, "${verse.name}, $k words said: word ${word.index} was said")
                }
                if (words.any { it.index < k && (faults(it) - whole.getValue(it.index).toSet()).isNotEmpty() }) blamed++
            }
        }
        assertTrue(tried > 150)
        assertTrue(blamed * 50 <= tried, "a word that was said was corrected for those that weren't in $blamed of $tried")
    }

    @Test
    fun `a reader who stops in the middle of a verse is held to how the word sounds at a stop`() {
        // 67:5 as its reciter said it: he stops after its eighth word, «لِّلشَّيَـٰطِينِ», and says it as it sounds at a
        // stop, its madd long. Left there, the verse's last word, which ends on a long madd too, isn't taken for said.
        val verse = said().first { it.name.endsWith(" 67:5") }
        val words = verse.without(verse.begins[8], verse.heard.symbols.length)!!
        assertEquals(List(8) { emptyList<Fault>() } + List(4) { listOf(Fault.WORD_MISSING) }, words.map(::faults))
        assertEquals(listOf(7), words.filter { it.stopped }.map { it.index })
    }
}
