package app.accentcoach.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TalkTest {

    private fun flow(seconds: Int, syllables: Int, pauses: Int = 0) = Flow(syllables, seconds * 1000, List(pauses) { Pause(0, 400, null) })

    @Test
    fun whatWasSaidIsTakenWordByWord() {
        assertEquals(listOf("well", "i", "don't", "know", "it's", "fine"), Talks.words("Well, I don't know... it's fine!"))
        assertTrue(Talks.words("").isEmpty())
    }

    @Test
    fun aConversationFullOfFillersIsToldToStopSilentlyInstead() {
        val turns = listOf(
            TalkTurn("Um, I work, um, in a bank.", "What do you do there?", fillers = listOf("um", "Um", "uh"), flow = flow(20, 70, 2)),
            TalkTurn("I, like, check the accounts.", "Is it busy?", fillers = listOf("like", "um"), better = "I check the accounts.", flow = flow(20, 80, 1)),
            TalkTurn("", "Could you say that again?", spoke = false),
        )
        val d = Talks.debrief(turns)
        assertEquals(2, d.turns)
        assertEquals(40_000, d.speakingMs)
        assertEquals(3.75f, d.rate)
        assertEquals(3, d.pauses)
        assertEquals(listOf("um" to 3, "uh" to 1, "like" to 1), d.fillers.sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenByDescending { it.first }))
        assertEquals(7.5f, d.fillersAMinute)
        assertEquals(listOf("I check the accounts."), d.better)
        assertTrue(d.focus.startsWith("Fillers: 5 of them, mostly \"um\"."), d.focus)
    }

    @Test
    fun wordsThatKeepComingOutUnclearAreTheOnesToTakeAway() {
        val turns = listOf(
            TalkTurn("a", "b", unclear = listOf("Thoroughly"), slurred = listOf("thoroughly", "rural"), flow = flow(30, 120)),
            TalkTurn("c", "d", slurred = listOf("rural", "sixths"), flow = flow(30, 120)),
        )
        val d = Talks.debrief(turns)
        // Each word once a turn, however many said so; the one in both turns first.
        assertEquals("rural", d.unclear.first())
        assertEquals(setOf("rural", "thoroughly", "sixths"), d.unclear.toSet())
        assertTrue(d.focus.startsWith("Clear words."), d.focus)
    }

    @Test
    fun aSlowOrHaltingConversationIsToldSoAndAGoodOneToGoFurther() {
        assertTrue(Talks.debrief(listOf(TalkTurn("a", "b", flow = flow(30, 70)))).focus.startsWith("Pace."))
        assertTrue(Talks.debrief(listOf(TalkTurn("a", "b", flow = flow(30, 130, pauses = 5)))).focus.startsWith("Longer runs."))
        assertTrue(Talks.debrief(listOf(TalkTurn("a", "b", flow = flow(30, 130, pauses = 1)))).focus.startsWith("Nothing stood out."))
        assertTrue(Talks.debrief(emptyList()).focus.startsWith("Nothing was heard."))
    }

    @Test
    fun aWordsPlainFormIsFoundUnderItsEnding() {
        assertTrue("meeting" to "s" in Inflect.stems("meetings"))
        assertTrue("try" to "s" in Inflect.stems("tries"))
        assertTrue("make" to "ing" in Inflect.stems("making"))
        assertTrue("run" to "ing" in Inflect.stems("running"))
        assertTrue("stop" to "ed" in Inflect.stems("stopped"))
        assertTrue("use" to "ed" in Inflect.stems("used"))
        assertTrue(Inflect.stems("is").isEmpty())
    }

    @Test
    fun anEndingIsSaidAsEnglishSaysItAfterTheSoundBefore() {
        assertEquals(listOf("k", "æ", "t", "s"), Inflect.add(listOf("k", "æ", "t"), "s"))
        assertEquals(listOf("d", "ɑː", "ɡ", "z"), Inflect.add(listOf("d", "ɑː", "ɡ"), "s"))
        assertEquals(listOf("b", "ʌ", "s", "ɪ", "z"), Inflect.add(listOf("b", "ʌ", "s"), "s"))
        assertEquals(listOf("s", "t", "ɑː", "p", "t"), Inflect.add(listOf("s", "t", "ɑː", "p"), "ed"))
        assertEquals(listOf("p", "l", "eɪ", "d"), Inflect.add(listOf("p", "l", "eɪ"), "ed"))
        assertEquals(listOf("w", "ɑː", "n", "t", "ɪ", "d"), Inflect.add(listOf("w", "ɑː", "n", "t"), "ed"))
        assertEquals(listOf("ɡ", "oʊ", "ɪ", "ŋ"), Inflect.add(listOf("ɡ", "oʊ"), "ing"))
    }

    @Test
    fun speechWithNoScriptIsMeasuredByItsSyllablesAndItsStops() {
        // Eight syllables in two runs of 0.8 s with a stop of 0.6 s between them.
        val heard = List(16) { i -> HeardPhoneme(if (i % 2 == 0) "t" else "ə", (if (i < 8) 0 else 1400) + (i % 8) * 100) }
        val loud = Loudness(FloatArray(220) { f -> if (f * 10 in 800 until 1400) -70f else -20f })
        val flow = assertNotNull(Fluency.free(heard, loud))
        assertEquals(8, flow.syllables)
        assertEquals(1, flow.pauses.size)
        assertEquals(1600, flow.speakingMs)
        assertNull(Fluency.free(heard.take(4), loud))
    }
}
