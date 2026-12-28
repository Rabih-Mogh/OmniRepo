package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotedTest {
    private val level = Ruku(tilt = 0f, knee = 180f, head = 0f, reach = 0f, holdMs = 2000, figure = null)
    private val good = Rakaa(level, rose = true, sujud = listOf(2000, 2000), sat = true, restMs = 30_000)

    @Test
    fun `a prayer with nothing missed has nothing to note`() {
        assertTrue(noted(List(4) { good }, takbir = true, salam = true).isEmpty())
    }

    @Test
    fun `what is to note is every fault once, under the rakaa it was in and in the order it was made`() {
        val rakaat = listOf(
            good,
            // No ruku, and too short a sitting after it for the first tashahhud.
            good.copy(ruku = null, rose = false, restMs = 1000),
            // Bowed short of level and down again at once, with one sujud.
            good.copy(ruku = level.copy(tilt = 30f, holdMs = 300), sujud = listOf(2000)),
        )
        val noted = noted(rakaat, takbir = false, salam = false)
        assertEquals(
            listOf("1:TAKBIR", "2:RUKU", "2:TASHAHHUD_1", "3:BACK", "3:PAUSE", "3:SUJUD_2", "3:SALAM"),
            noted.map { it.key },
        )
        assertEquals(faults(rakaat, takbir = false, salam = false), noted.size)
        // What wasn't seen at all is told apart from what was seen and found short of something.
        assertEquals(listOf("1:TAKBIR", "2:RUKU", "2:TASHAHHUD_1", "3:SUJUD_2", "3:SALAM"), noted.filter { it.unseen }.map { it.key })
    }

    @Test
    fun `two rakaat have one tashahhud to sit for, and it belongs to the second`() {
        val noted = noted(listOf(good, good.copy(restMs = 1000)), takbir = true, salam = true)
        assertEquals(listOf("2:TASHAHHUD_2"), noted.map { it.key })
    }

    @Test
    fun `a prayer stopped before a rakaa was counted still has its takbir and its salam`() {
        assertEquals(listOf("1:TAKBIR", "1:SALAM"), noted(emptyList(), takbir = false, salam = false).map { it.key })
        assertEquals(faults(emptyList(), takbir = false, salam = false), 2)
    }
}
