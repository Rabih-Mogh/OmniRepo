package app.spark.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaceTest {

    @Test
    fun `the stages fill the bar from end to end, each starting where the last could have stopped`() {
        val stages = Pace.Stage.entries
        assertEquals(0.0, stages.first().from)
        for (i in 1 until stages.size) assertEquals(stages[i - 1].to, stages[i].from)
        assertTrue(stages.last().to < 1.0)
        assertEquals(Pace.Stage.PICTURES, stages.last())
    }

    @Test
    fun `inside a stage the bar keeps moving and never reaches the stage's end`() {
        for (stage in Pace.Stage.entries) {
            assertEquals(stage.from, Pace.share(stage, 0))
            assertEquals(stage.from, Pace.share(stage, -500))
            var last = stage.from
            for (seconds in listOf(1, 5, 20, 60, 180, 600)) {
                val share = Pace.share(stage, seconds * 1000L)
                assertTrue(share >= last, "$stage at $seconds s")
                if (seconds <= stage.usual) assertTrue(share > last, "$stage at $seconds s")
                assertTrue(share < stage.to, "$stage at $seconds s")
                last = share
            }
        }
    }

    @Test
    fun `a stage is about two thirds through after the time it usually takes`() {
        val stage = Pace.Stage.REELS
        val along = (Pace.share(stage, stage.usual * 1000L) - stage.from) / (stage.to - stage.from)
        assertEquals(0.63, along, 0.01)
    }
}
