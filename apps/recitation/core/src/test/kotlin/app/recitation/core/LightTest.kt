package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the light is in a word, which letters are linked, and how many counts a long vowel shows. */
class LightTest {

    /** The letters linked in [verse] (words apart by " | "), as "letters>letters=RULE", for a reciter who stops after the words in [stops] and at the end. */
    private fun linked(verse: String, vararg stops: Int): List<String> {
        val words = verse.split(" | ")
        val stopping = BooleanArray(words.size) { it in stops || it == words.lastIndex }
        return Tajweed.links(words, stopping).flatMapIndexed { w, links ->
            links.map { "${words[w].substring(it.from, it.to)}>${words[w + it.word].substring(it.intoFrom, it.intoTo)}=${it.rule}" }
        }
    }

    @Test
    fun `a merged n is linked to the letter it is merged into, in the next word`() {
        // 2:5 "hudan min rabbihim": the tanween into the m, through the nose; the n into the r, without.
        assertEquals(listOf("ًۭ>مِّ=IDGHAM_GHUNNAH", "ن>رَّ=IDGHAM_BILA_GHUNNAH"), linked("هُدًۭى | مِّن | رَّبِّهِمْ"))
        // 2:8 "man yaqulu".
        assertEquals(listOf("ن>يَ=IDGHAM_GHUNNAH"), linked("مَن | يَقُولُ"))
    }

    @Test
    fun `a hidden or turned n is linked to nothing, in its word or the next, and a merged one is`() {
        // 113:2 "min sharri", across two words; 2:4 "unzila" and 56:46 "al-hinthi", inside one; 56:32 "fakihatin kathiratin", a tanween before k.
        assertEquals(emptyList(), linked("مِن | شَرِّ"))
        assertEquals(emptyList(), linked("أُنزِلَ"))
        assertEquals(emptyList(), linked("ٱلْحِنثِ"))
        assertEquals(emptyList(), linked("وَفَـٰكِهَةٍۢ | كَثِيرَةٍۢ", 1))
        assertEquals(emptyList(), linked("مِنۢ | بَيْنِ"))
        // Each still has its mark, and is held on itself.
        assertTrue(Tajweed.marks(listOf("مِن", "شَرِّ"), booleanArrayOf(false, true))[0].any { it.rule == Rule.IKHFA && it.rule.heldOnItself })
        assertTrue(Tajweed.marks(listOf("مِنۢ", "بَيْنِ"), booleanArrayOf(false, true))[0].any { it.rule == Rule.IQLAB && it.rule.heldOnItself })
        // 56:34 "wa furushin marfu'atin": the tanween is merged into the m, through the nose.
        val merged = Tajweed.links(listOf("وَفُرُشٍۢ", "مَّرْفُوعَةٍ"), booleanArrayOf(false, true))[0].single()
        assertEquals(Rule.IDGHAM_GHUNNAH, merged.rule)
        assertTrue(merged.nasal && !merged.rule.heldOnItself)
    }

    /** What the letters under the rules of [verse] are written in, as "letters=FAMILY" ("PLAIN" for the page's own ink), for the marks under [rules]. */
    private fun inked(verse: String, vararg rules: Rule): List<String> {
        val words = verse.split(" | ")
        val stops = BooleanArray(words.size) { it == words.lastIndex }
        return Tajweed.marks(words, stops).flatMapIndexed { w, marks ->
            marks.filter { it.rule in rules }.sortedBy { it.from }.flatMap { Tajweed.inked(words[w], it) }.map { "${words[w].substring(it.from, it.to)}=${it.family ?: "PLAIN"}" }
        }
    }

    @Test
    fun `a merged letter is written grey and the green is on the letter the nose sounds on`() {
        // 2:8 "man yaqulu": the n is merged, so grey; the y it is merged into is green.
        assertEquals(listOf("ن=QUIET", "يَ=NASAL"), inked("مَن | يَقُولُ", Rule.IDGHAM_GHUNNAH))
        // 56:34 "wa furushin marfu'atin": the tanween grey; the doubled m is green by its own doubling.
        assertEquals(listOf("ٍۢ=QUIET"), inked("وَفُرُشٍۢ | مَّرْفُوعَةٍ", Rule.IDGHAM_GHUNNAH))
        assertEquals(listOf("مَّ=NASAL"), inked("وَفُرُشٍۢ | مَّرْفُوعَةٍ", Rule.GHUNNAH))
        // 2:256 "wa yu'min billah": the n turned to an m is grey, and the small m over it green; 2:10 "alimun bima", the same of a tanween.
        assertEquals(listOf("ن=QUIET", "ۢ=NASAL"), inked("وَيُؤْمِنۢ | بِٱللَّهِ", Rule.IQLAB))
        assertEquals(listOf("ٌ=QUIET", "ۢ=NASAL"), inked("أَلِيمٌۢ | بِمَا", Rule.IQLAB))
        // 2:10 "qulubihim marad": the first m is left as the page writes it; the doubled m after it is the green one.
        assertEquals(listOf("م=PLAIN"), inked("قُلُوبِهِم | مَّرَضٌ", Rule.IDGHAM_SHAFAWI))
        assertEquals(listOf("مَّ=NASAL"), inked("قُلُوبِهِم | مَّرَضٌ", Rule.GHUNNAH))
        // A hidden n or tanween is said, through the nose, and stays green: 56:32 "fakihatin kathiratin", 56:46 "al-hinthi", 105:4 "tarmihim bi-hijaratin".
        assertEquals(listOf("ٍۢ=NASAL"), inked("وَفَـٰكِهَةٍۢ | كَثِيرَةٍۢ", Rule.IKHFA))
        assertEquals(listOf("ن=NASAL"), inked("ٱلْحِنثِ", Rule.IKHFA))
        assertEquals(listOf("م=NASAL"), inked("تَرْمِيهِم | بِحِجَارَةٍۢ", Rule.IKHFA_SHAFAWI))
        // Every other rule is written in its own family's colour: an n merged into r without a trace was grey already.
        assertEquals(listOf("ن=QUIET"), inked("مِّن | رَّبِّهِمْ", Rule.IDGHAM_BILA_GHUNNAH))
    }

    @Test
    fun `nothing is linked across a stop, and the l of al- is not a link`() {
        assertEquals(emptyList(), linked("مِّن | رَّبِّهِمْ", 0))
        assertEquals(emptyList(), linked("ٱلرَّحْمَـٰنِ"))
        // Every link has a mark of its own under the same rule.
        val words = listOf("هُدًۭى", "مِّن", "رَّبِّهِمْ")
        val stops = booleanArrayOf(false, false, true)
        val marks = Tajweed.marks(words, stops)
        for ((w, links) in Tajweed.links(words, stops).withIndex()) for (link in links) assertTrue(Mark(link.from, link.to, link.rule) in marks[w])
    }

    @Test
    fun `a word's sounds, and when a stretch of its letters is held`() {
        // Letters 0-2 from 1000 ms, 2-4 from 1200 ms, 4-9 from 1500 ms; the next word starts at 2000 ms.
        val word = WordTiming(1000, intArrayOf(2, 1000, 4, 1200, 9, 1500))
        assertEquals(listOf(Sounded(0, 2, 1000, 1200), Sounded(2, 4, 1200, 1500), Sounded(4, 9, 1500, 2000)), word.sounds(2000))
        assertEquals(1200..1500, word.heldOver(2, 4, 2000))
        assertEquals(1000..2000, word.heldOver(1, 5, 2000))
        assertNull(word.heldOver(9, 9, 2000))
        // A long breath after the word is not part of its last sound.
        assertEquals(1500..2700, word.heldOver(4, 9, 11_000))
        assertEquals(emptyList(), WordTiming(1000, intArrayOf()).sounds(2000))
    }

    @Test
    fun `the light walks over a letter that isn't said`() {
        // A said sound, a letter that isn't sounded for 60 ms, and a long said sound.
        val walk = Walk(listOf(Sounded(0, 2, 1000, 1200), Sounded(2, 3, 1200, 1260), Sounded(3, 5, 1260, 1700)), booleanArrayOf(false, true, false))
        val standing = walk.at(1100)!!
        assertEquals(0, standing.to)
        assertEquals(Step.NOWHERE, standing.from)
        assertEquals(1f, standing.walk)
        assertEquals(0.5f, standing.fraction)
        // Over the unsaid letter it is already on its way to the next, from the one before, and it takes the longest a step may:
        // it doesn't wait the unsaid letter out.
        val crossing = walk.at(1230)!!
        assertEquals(2, crossing.to)
        assertEquals(0, crossing.from)
        assertTrue(crossing.far)
        assertEquals(1200f, crossing.setOutMs)
        assertEquals(1200f + Walk.LONGEST_FAR_STEP_MS, crossing.arrivesMs)
        assertTrue(crossing.walk > 0f && crossing.walk < 0.1f, "walk ${crossing.walk}")
        assertEquals(0f, crossing.fraction)
        assertEquals(1f, walk.at(1470)!!.walk)
        // Its wake: where it was a moment ago on the same step.
        val later = walk.at(1400)!!
        assertTrue(later.walkAt(1400 - 52) < later.walk)
        // From one said letter straight to the next it sets out as the first ends.
        val plain = Walk(listOf(Sounded(0, 2, 1000, 1200), Sounded(2, 4, 1200, 1400)), booleanArrayOf(false, false))
        assertEquals(0f, plain.at(1200)!!.walk)
        assertEquals(1f, plain.at(1200 + 110)!!.walk)
        assertEquals(false, plain.at(1250)!!.far)
    }

    @Test
    fun `the light passes from one word to the next, and both words say the same of it`() {
        // "min rabbihim": the m and its vowel are said, then the n is held unsaid for 400 ms; the next word opens on the r.
        val from = Walk(listOf(Sounded(0, 2, 1000, 1200), Sounded(2, 3, 1200, 1600)), booleanArrayOf(false, true))
        val into = Walk(listOf(Sounded(0, 3, 1600, 1900), Sounded(3, 6, 1900, 2100)), booleanArrayOf(false, false))
        val last = from.leaving!!
        val first = into.entering!!
        assertEquals(Neighbour(Sounded(0, 2, 1000, 1200), 1600), last)
        assertEquals(Neighbour(Sounded(0, 3, 1600, 1900), 1600), first)
        // The n is given the time the r is held for, so the light leaves for the r as the hold begins, and is on it well before the next word is.
        assertEquals(0f, from.at(1200, after = first)!!.walk)
        val leaving = from.at(1300, after = first)!!
        assertEquals(Step.WORD_AFTER, leaving.to)
        assertEquals(0, leaving.from)
        assertEquals(1200f, leaving.setOutMs)
        assertEquals(1365f, leaving.arrivesMs)
        assertTrue(leaving.walk > 0f && leaving.walk < 1f, "walk ${leaving.walk}")
        assertEquals(1f, from.at(1500, after = first)!!.walk)
        val arriving = into.at(1650, before = last)!!
        assertEquals(0, arriving.to)
        assertEquals(Step.WORD_BEFORE, arriving.from)
        // The two words agree on the way, so the light doesn't jump as the one hands it to the other.
        assertEquals(leaving.setOutMs, arriving.setOutMs)
        assertEquals(leaving.arrivesMs, arriving.arrivesMs)
        assertEquals(from.at(1600, after = first)!!.walk, into.at(1600, before = last)!!.walk)
        assertEquals(leaving.walk, into.at(1300, before = last)!!.walk)
        // Across a short wait with nothing unsaid in it, the light drifts over the wait and arrives once the next word's sound has begun.
        val pause = Walk(listOf(Sounded(0, 2, 1000, 1200)), booleanArrayOf(false))
        val then = Walk(listOf(Sounded(0, 3, 1400, 1700)), booleanArrayOf(false))
        val drifting = pause.at(1300, after = then.entering)!!
        assertEquals(1200f, drifting.setOutMs)
        assertEquals(1400f + 165f, drifting.arrivesMs)
        assertEquals(drifting.arrivesMs, then.at(1450, before = pause.leaving)!!.arrivesMs)
        // With no word to pass it to, or to take it from, it stays and comes on where it is.
        assertEquals(0, from.at(1500)!!.to)
        assertEquals(1f, from.at(1500)!!.walk)
        assertEquals(Step.NOWHERE, into.at(1650)!!.from)
    }

    @Test
    fun `the light doesn't cross a breath, and a word of unsaid letters has none`() {
        val from = Walk(listOf(Sounded(0, 2, 1000, 1200)), booleanArrayOf(false))
        val into = Walk(listOf(Sounded(0, 1, 2000, 2050), Sounded(1, 3, 2050, 2250)), booleanArrayOf(true, false))
        assertEquals(1, into.firstSaid)
        // 850 ms between the one's last sound and the other's first: a breath.
        assertEquals(0, from.at(1900, after = into.entering)!!.to)
        assertEquals(Step.NOWHERE, into.at(2000, before = from.leaving)!!.from)
        // "ad-din" run on: the joining alif and the l aren't said, so the light is on its way to the d as the word begins.
        val runOn = into.at(2000, before = Neighbour(Sounded(0, 2, 1800, 2000), 2000))!!
        assertEquals(1, runOn.to)
        assertEquals(Step.WORD_BEFORE, runOn.from)
        assertEquals(0f, runOn.walk)
        assertNull(Walk(listOf(Sounded(0, 1, 1000, 1050)), booleanArrayOf(true)).at(1000, before = from.leaving))
    }

    @Test
    fun `a long vowel shows the counts it is held for`() {
        assertEquals(6, Walk.counts(Rule.MADD_LAZIM, 300, 200))
        assertEquals(4, Walk.counts(Rule.MADD_MUTTASIL, 300, 200))
        // One that may be two, four or six goes by how long it was held.
        assertEquals(2, Walk.counts(Rule.MADD_ARID, 400, 200))
        assertEquals(4, Walk.counts(Rule.MADD_ARID, 800, 200))
        assertEquals(6, Walk.counts(Rule.MADD_MUNFASIL, 1300, 200))
        assertEquals(2, Walk.counts(Rule.MADD_TABII, 2000, 200))
    }

    @Test
    fun `a count is as long as the verse's plain sounds`() {
        val words = listOf(
            listOf(Sounded(0, 2, 0, 180), Sounded(2, 4, 180, 400), Sounded(4, 6, 400, 1400)),
            listOf(Sounded(0, 2, 1400, 1600), Sounded(2, 4, 1600, 2600), Sounded(4, 6, 2600, 2790), Sounded(6, 8, 2790, 4000)),
        )
        // The second word's second sound is a long vowel under a rule; each word's last sound is left out.
        val marks = listOf(emptyList(), listOf(Mark(2, 4, Rule.MADD_MUTTASIL)))
        assertEquals(200, Walk.countMs(words, marks))
        assertEquals(Walk.USUAL_COUNT_MS, Walk.countMs(words.take(1), marks))
    }
}
