package app.recitation.core

import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The verses the exercises are made of, gone through for every rule: each really has the
 * rule it is offered for, and the same words are not offered twice.
 */
class DrillVersesTest {
    private val pool by lazy { File("../app/src/main/assets/tajweed_reference.bin").inputStream().use { TajweedReference.surahs(it, (78..114).toSet() + 1) } }

    private fun verse(surah: Int, verse: Int) = pool.getValue(surah)[verse - 1]

    private fun mims(surah: Int, verse: Int) = verse(surah, verse).let { Expected.breath(it, 0, it.size) }.awaited.filter { it.symbol == '۾' }.map { it.kind }

    /** [said] as the model would give it, sure of every sound. */
    private fun heard(said: String) = HeardScript(said, FloatArray(said.length) { 1f }, FloatArray(said.length + 1) { it * 0.2f })

    private fun faults(surah: Int, verse: Int, change: (String) -> String): List<Fault> {
        val expected = verse(surah, verse).let { Expected.breath(it, 0, it.size) }
        return Corrections.of(expected, heard(change(expected.script))).flatMap { word -> word.corrections.map { it.fault } }
    }

    @Test
    fun `a mim hidden before ب is the mim's own rule, and iqlab is a nun or a tanween turned`() {
        // «فَإِذَا هُم بِٱلسَّاهِرَةِ», «أَلَمْ يَعْلَم بِأَنَّ ٱللَّهَ يَرَىٰ»: a mim that was there all along.
        assertEquals(listOf(Listened.IKHFA_SHAFAWI), mims(79, 14))
        assertEquals(listOf(Listened.IKHFA_SHAFAWI), mims(96, 14))
        // «مِنۢ بَيْنِ», «يَوْمَئِذٍۭ بِجَهَنَّمَ», «فَأَنۢبَتْنَا»: a nun at a word's end, a tanween, a nun inside a word.
        assertEquals(listOf(Listened.IQLAB), mims(86, 7))
        assertEquals(listOf(Listened.IQLAB), mims(89, 23))
        assertEquals(listOf(Listened.IQLAB), mims(80, 27))
        // «رَبُّهُم بِذَنۢبِهِمْ» has one of each.
        assertEquals(listOf(Listened.IKHFA_SHAFAWI, Listened.IQLAB), mims(91, 14))
        assertFalse(Drills.has(verse(79, 14), Topic.IQLAB))
        assertTrue(Drills.has(verse(79, 14), Topic.IKHFA))
    }

    @Test
    fun `every verse offered for iqlab has a nun or a tanween before ب`() {
        val offered = Drills.pick(pool, Topic.IQLAB, Int.MAX_VALUE, Random(1)).map { "${it.surah}:${it.verse}" }.toSet()
        assertEquals(setOf("80:27", "81:9", "86:7", "89:23", "90:2", "91:12", "91:14", "92:8", "96:15", "104:4"), offered)
        assertTrue(offered.size >= Drills.GOES)
    }

    @Test
    fun `a mim said plainly before ب is told as the mim's, a nun said plainly as iqlab missed`() {
        assertEquals(listOf(Fault.MIM_CLEAR), faults(79, 14) { it.replace("۾۾۾", "م") }.filter { it == Fault.MIM_CLEAR || it == Fault.IQLAB_MISSED })
        assertEquals(listOf(Fault.IQLAB_MISSED), faults(86, 7) { it.replace("۾۾۾", "ن") }.filter { it == Fault.MIM_CLEAR || it == Fault.IQLAB_MISSED })
        // Said as written in the reference, neither is told.
        assertEquals(emptyList(), faults(79, 14) { it })
        assertEquals(Topic.IKHFA, Drills.topicOf(Correction(Fault.MIM_CLEAR, clear = false)))
    }

    @Test
    fun `the same words are offered once, whichever verses they are`() {
        for (topic in Topic.entries - Topic.LETTERS) {
            val said = Drills.pick(pool, topic, Int.MAX_VALUE, Random(7)).map { drill -> verse(drill.surah, drill.verse).joinToString(" ") { it.inside.script } }
            for (i in said.indices) for (j in i + 1 until said.size) {
                assertFalse(said[i].endsWith(said[j]) || said[j].endsWith(said[i]), "$topic: «${said[i]}» and «${said[j]}»")
            }
        }
        // «مَتَـٰعًا لَّكُمْ وَلِأَنْعَـٰمِكُمْ» is 79:33 and 80:32: one of the two is offered for its idgham.
        val idgham = Drills.pick(pool, Topic.IDGHAM, Int.MAX_VALUE, Random(7)).map { it.surah to it.verse }
        assertEquals(1, idgham.count { it == 79 to 33 || it == 80 to 32 })
        // And there are still enough verses for every exercise.
        for (topic in Topic.entries - Topic.LETTERS - Topic.MADD_LAZIM) assertTrue(Drills.pick(pool, topic, Drills.GOES, Random(3)).size == Drills.GOES, "$topic")
    }

    @Test
    fun `every verse offered for a rule has the rule in a word that is said when the verse is recited alone`() {
        for (topic in Topic.entries - Topic.LETTERS - Topic.STOP) {
            for (drill in Drills.pick(pool, topic, Int.MAX_VALUE, Random(5))) {
                val words = verse(drill.surah, drill.verse)
                val places = Drills.places(words, topic)
                assertTrue(places.isNotEmpty() && places.all { it in words.indices }, "$topic: ${drill.surah}:${drill.verse}")
            }
        }
    }
}
