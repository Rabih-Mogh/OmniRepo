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
        assertEquals(Family.HEAVY, Correction(Fault.RA_LIGHT, clear = false, wanted = "ر").family)
        // Every fault is placed, and every family has a fault that leads to it: the heavy letters too, by a heavy ر said light.
        val reached = Fault.entries.flatMap { fault -> Madd.entries.mapNotNull { Correction(fault, clear = false, madd = it, wanted = "ي").family } + listOfNotNull(Correction(fault, clear = false, wanted = "ل").family) }.toSet()
        assertEquals(Family.entries.toSet(), reached)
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

    /** [said] as the model would give it, sure of every sound, each sound lasting [each] seconds but those in [lasting], which are given their own. */
    private fun timed(said: String, each: Float, lasting: Map<Int, Float> = emptyMap()): HeardScript {
        val times = FloatArray(said.length + 1)
        for (i in said.indices) times[i + 1] = times[i] + (lasting[i] ?: each)
        return HeardScript(said, FloatArray(said.length) { 1f }, times)
    }

    private fun verse(name: String) = TajweedReference.verse(cases().first { it.name.contains(" $name as recited") }.reference)

    private fun faultsOf(words: List<WordRecited>) = words.flatMap { w -> w.corrections.map { "${w.index}:${it.fault}" } }

    @Test
    fun `a long vowel the model wrote short is not called missing if by the clock it was held`() {
        val (expected, script) = second()
        // «لِلَّهِ» with its alif not written: the fatha before it is the thirteenth sound.
        val said = script.replaceFirst("لَاا", "لَ")
        // It lasted no longer than the reciter's other short vowels: not lengthened.
        assertEquals(listOf("1:MADD_MISSING"), faultsOf(Corrections.of(expected, timed(said, 0.2f))))
        // It lasted half as long again: the model wrote it short, but it was held.
        assertEquals(emptyList(), faultsOf(Corrections.of(expected, timed(said, 0.2f, mapOf(12 to 0.3f)))))
        // The rule engine goes by what is written alone.
        assertEquals(listOf("1:MADD_MISSING"), faultsOf(Corrections.of(expected, timed(said, 0.2f, mapOf(12 to 0.3f)), care = Corrections.Care.ENGINE)))
        // Written as its letter, a ي after the kasra: held all the same.
        assertEquals(emptyList(), faultsOf(Corrections.of(expected, timed(script.replaceFirst("ۦۦۦۦ", "يي"), 0.2f))))
    }

    @Test
    fun `recited fast, long vowels and doubled letters are not judged, and that is told`() {
        val (expected, script) = second()
        // The alif of «لِلَّهِ» not written, and «رَبِّ» with one ب.
        val said = script.replaceFirst("لَاا", "لَ").replaceFirst("بب", "ب")
        val slow = timed(said, 0.2f)
        assertEquals(listOf("1:MADD_MISSING", "2:SHADDA_MISSING"), faultsOf(Corrections.of(expected, slow)))
        assertEquals(false, Corrections.fast(slow))
        // Sixteen sounds a second, which no expert reciter comes near: the model doesn't hear lengths at that pace.
        val fast = timed(said, 0.061f)
        assertEquals(emptyList(), faultsOf(Corrections.of(expected, fast)))
        assertEquals(true, Corrections.fast(fast))
        // A word or two is too little to tell the pace by.
        assertEquals(false, Corrections.fast(timed(said.take(8), 0.061f)))
        // Sounds that weren't timed have no pace.
        assertEquals(false, Corrections.fast(HeardScript(said, FloatArray(said.length) { 1f }, FloatArray(0))))
    }

    @Test
    fun `a doubled letter written once is not judged where the sounds beside it were heard differently too`() {
        val (expected, script) = second()
        assertEquals(listOf("2:SHADDA_MISSING"), faultsOf(Corrections.of(expected, timed(script.replaceFirst("رَببِ", "رَبِ"), 0.2f))))
        // The vowel before it wasn't heard either: that word wasn't heard well enough to say its ب was said once.
        assertEquals(emptyList(), faultsOf(Corrections.of(expected, timed(script.replaceFirst("رَببِ", "ربِ"), 0.2f))))
        assertEquals(listOf("2:SHADDA_MISSING"), faultsOf(Corrections.of(expected, timed(script.replaceFirst("رَببِ", "ربِ"), 0.2f), care = Corrections.Care.ENGINE)))
    }

    @Test
    fun `a vowel said for another is told only when the model is very sure`() {
        val (expected, script) = second()
        // The damma of «ٱلْحَمْدُ» heard as a kasra.
        assertEquals(emptyList(), faultsOf(Corrections.of(expected, misheard(script, 'ُ', 'ِ', sure = 0.9f))))
        assertEquals(listOf("0:VOWEL"), faultsOf(Corrections.of(expected, misheard(script, 'ُ', 'ِ', sure = 0.99f))))
        assertEquals(listOf("0:VOWEL"), faultsOf(Corrections.of(expected, misheard(script, 'ُ', 'ِ', sure = 0.9f), care = Corrections.Care.ENGINE)))
    }

    @Test
    fun `a hamza alone left out between two words is not told`() {
        // Al-Fatihah's fifth verse: «وَإِيَّاكَ» heard without its hamza and the hamza's vowel.
        val words = verse("1:5")
        val expected = Expected.breath(words, 0, words.size)
        val said = expected.script.replaceFirst("وَءِ", "وَ")
        assertEquals(emptyList(), faultsOf(Corrections.of(expected, timed(said, 0.2f))))
        assertEquals(listOf("2:DROPPED"), faultsOf(Corrections.of(expected, timed(said, 0.2f), care = Corrections.Care.ENGINE)))
    }

    @Test
    fun `a letter of qalqalah a breath ends on, heard as another letter, is an echo left off and nothing more`() {
        // «ٱلْحَمْدُ» stopped on: its د is to be echoed. The model heard a ت, as it does of a د that isn't.
        val words = verse("1:2")
        val expected = Expected.breath(words, 0, 1)
        assertEquals("ءَلحَمدڇ", expected.script)
        assertEquals(listOf("0:QALQALAH_MISSING"), faultsOf(Corrections.of(expected, timed("ءَلحَمت", 0.2f))))
        assertTrue(faultsOf(Corrections.of(expected, timed("ءَلحَمت", 0.2f), care = Corrections.Care.ENGINE)).size > 1)
        // The letter not heard at all is a letter left out as well.
        assertEquals(listOf("0:DROPPED", "0:QALQALAH_MISSING"), faultsOf(Corrections.of(expected, timed("ءَلحَم", 0.2f))).sorted())
    }

    @Test
    fun `an opening heard as something else, and a last vowel the recording was cut on, are not judged`() {
        // Ya-Sin's first verse with «يَا» heard as two other sounds: its alif is not called missing.
        val words = verse("36:1")
        val expected = Expected.breath(words, 0, words.size)
        val said = "عع" + expected.script.drop(4)
        assertEquals("يَاا", expected.script.take(4))
        assertTrue(faultsOf(Corrections.of(expected, timed(said, 0.2f))).none { it.endsWith("MADD_MISSING") })
        assertTrue(faultsOf(Corrections.of(expected, timed(said, 0.2f), care = Corrections.Care.ENGINE)).any { it.endsWith("MADD_MISSING") })
        // An-Naba's sixth verse as a recording cut at its last sound gave it: «مِهَٰدًا» without the alif it is stopped on,
        // and its last fatha over almost as soon as it began.
        val heard = cases().first { it.name.contains("r3_s78 78:6 as recited") }.heard.symbols
        val whole = verse("78:6")
        val recited = Expected.recited(whole, heard)
        val last = whole.size - 1
        val cut = timed(heard, 0.2f, mapOf(heard.length - 1 to 0.02f))
        assertEquals(listOf("$last:MADD_MISSING"), faultsOf(Corrections.of(recited, cut, care = Corrections.Care.ENGINE)))
        assertEquals(emptyList(), faultsOf(Corrections.of(recited, cut)))
        // Said to its end and no longer than any other short vowel, it was not lengthened.
        assertEquals(listOf("$last:MADD_MISSING"), faultsOf(Corrections.of(recited, timed(heard, 0.2f))))
    }

    @Test
    fun `a remark about the wording stands only if a second hearing makes it too`() {
        val (expected, script) = second()
        // The first hearing: «ٱلْحَمْدُ» with a ه for its ح, the alif of «لِلَّهِ» not written, and the last madd held far too long.
        val first = Corrections.of(expected, timed(misheard(script, 'ح', 'ه').symbols.replaceFirst("لَاا", "لَ").replaceFirst("ۦۦۦۦ", "ۦۦۦۦۦۦۦۦ"), 0.2f))
        assertEquals(listOf("0:LETTER", "1:MADD_MISSING", "3:MADD_LONG"), faultsOf(first))
        assertTrue(Corrections.wording(first))
        // A second hearing that makes the same of the first word and hears the alif: the letter stands, the alif is no longer missing.
        val again = Corrections.of(expected, timed(misheard(script, 'ح', 'ه').symbols, 0.2f))
        val stood = Corrections.confirmed(first, again)
        // What is told of a rule (the madd held too long) is the first hearing's alone to tell.
        assertEquals(listOf("0:LETTER", "3:MADD_LONG"), faultsOf(stood))
        // The word let off is sound, and what was listened for in it is told as kept.
        assertTrue(stood[1].sound && stood[1].measures.isNotEmpty() && stood[1].measures.all { it.fault == null && it.heard == it.wanted })
        // A second hearing with nothing to say leaves only the rule.
        assertEquals(listOf("3:MADD_LONG"), faultsOf(Corrections.confirmed(first, Corrections.of(expected, timed(script, 0.2f)))))
        // Nothing about the wording in it: nothing to stand on a second hearing.
        assertEquals(false, Corrections.wording(Corrections.confirmed(first, Corrections.of(expected, timed(script, 0.2f)))))
    }

    @Test
    fun `a word the first hearing took for unsaid and the second heard is told as said`() {
        val (expected, script) = second()
        // «رَبِّ» not heard at all the first time, and heard the second.
        val first = Corrections.of(expected, timed(script.replaceFirst("رَببِ", ""), 0.2f))
        assertEquals(listOf("2:WORD_MISSING"), faultsOf(first))
        val stood = Corrections.confirmed(first, Corrections.of(expected, timed(script, 0.2f)))
        assertEquals(emptyList(), faultsOf(stood))
        assertEquals(false, stood[2].unsaid)
        // Not heard either time, it was not said.
        assertEquals(listOf("2:WORD_MISSING"), faultsOf(Corrections.confirmed(first, first)))
        // A verse with a word left unsaid has not been said through; said whole it has, corrected or not; and nothing said is no verse.
        assertEquals(false, Corrections.saidThrough(first))
        assertEquals(true, Corrections.saidThrough(stood))
        assertEquals(true, Corrections.saidThrough(listOf(WordRecited(0, false, listOf(Correction(Fault.MADD_SHORT, clear = true)), emptyList()))))
        assertEquals(false, Corrections.saidThrough(emptyList()))
    }

    @Test
    fun `the second hearing is the same sound played a tenth faster`() {
        val sound = FloatArray(16_000) { it.toFloat() }
        val faster = SecondHearing.sound(sound)
        assertEquals(14_545, faster.size)
        // Each sample is taken from between the two it falls among: a steady climb stays one, a tenth steeper.
        assertEquals(0f, faster[0])
        assertEquals(1.1f, faster[1], 0.001f)
        assertEquals(11_000f, faster[10_000], 0.01f)
        assertEquals(0, SecondHearing.sound(FloatArray(0)).size)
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

    @Test
    fun `a nun written as hidden was said clearly if the model gave a clear nun more chance than it gives a hidden one`() {
        // «تَنزِيلَ», as an expert recited it and the model wrote it: its nun hidden.
        val case = cases().first { it.name.contains("r7_s36 36:5 as recited") }
        val expected = Expected.recited(TajweedReference.verse(case.reference), case.heard.symbols)
        // What the model gave a clear nun over each frame of the hidden one, in logs; two frames a sound.
        fun heard(clear: Float?): HeardScript {
            val h = case.heard
            val times = h.times + floatArrayOf(h.times.last() + 0.1f)
            if (clear == null) return HeardScript(h.symbols, h.sureness, times)
            val nuns = FloatArray(h.symbols.length) { 2 * (if (h.symbols[it] == 'ں') clear else -40f) }
            return HeardScript(h.symbols, h.sureness, times, FloatArray(0), nuns, IntArray(h.symbols.length) { 2 })
        }
        fun clearly(script: HeardScript, care: Corrections.Care = Corrections.Care.USUAL) = "0:IKHFA_CLEAR" in faultsOf(Corrections.of(expected, script, care = care))
        // As little chance as it gives one over a nun that was hidden: nothing to say.
        assertEquals(false, clearly(heard(-30f)))
        // Markedly more: the nun was said clearly, though the model wrote it as hidden.
        assertEquals(true, clearly(heard(-20f)))
        // Not where that wasn't kept, nor for the rule engine the corrections were written after.
        assertEquals(false, clearly(heard(null)))
        assertEquals(false, clearly(heard(-20f), Corrections.Care.ENGINE))
    }
}
