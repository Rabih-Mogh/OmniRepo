package app.rakaat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.core.Rakaa
import app.rakaat.data.Codec
import app.rakaat.data.Prayer
import app.rakaat.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun aPrayerComesBackAsItWasWritten() {
        val prayers = listOf(
            Samples.four(1_700_000_000_000),
            // A rakaa whose ruku wasn't seen, and a ruku with parts that weren't read.
            Prayer(1_600_000_000_000, 60_000, listOf(Rakaa(null, rose = false, sujud = listOf(1500), sat = false))),
            Prayer(1_500_000_000_000, 60_000, listOf(Rakaa(Samples.ruku().copy(knee = null, head = null, reach = null), true, listOf(2000, 2000), true))),
            // Seen from the front: rukus that were only timed, and no salam.
            Samples.fromTheFront(1_400_000_000_000),
            // One with what was said of two parts the camera didn't see.
            Samples.four(1_300_000_000_000).copy(answers = mapOf("4:SIT" to true, "3:RISE" to false)),
        )
        assertEquals(prayers, Codec.read(Codec.write(prayers)))
    }

    @Test
    fun whatIsSaidOfAPartNotSeenIsKeptWithItsPrayer() {
        Store.open(context)
        val four = Samples.four(2000)
        Store.add(context, Samples.two(1000))
        Store.add(context, four)
        assertEquals(7, four.faults)
        assertEquals(listOf("3:RISE", "4:SIT"), four.noted.filter { it.unseen }.map { it.key })

        // Said to have been made, it is no longer one of the things to note; what was read is as it was.
        Store.answer(context, four, "4:SIT", true)
        val answered = Store.prayers.value.first()
        assertEquals(mapOf("4:SIT" to true), answered.answers)
        assertEquals(6, answered.faults)
        assertEquals(four.rakaat, answered.rakaat)
        assertEquals(four.noted, answered.noted)
        assertTrue(Store.prayers.value.last().answers.isEmpty())

        // Said to have been left out, it still is.
        Store.answer(context, four, "3:RISE", false)
        assertEquals(6, Store.prayers.value.first().faults)

        // Answers survive the app closing, and the prayer being kept again.
        Store.open(context)
        assertEquals(mapOf("4:SIT" to true, "3:RISE" to false), Store.prayers.value.first().answers)
        Store.add(context, four)
        assertEquals(mapOf("4:SIT" to true, "3:RISE" to false), Store.prayers.value.first().answers)

        // And one can be taken back.
        Store.answer(context, four, "4:SIT", null)
        assertEquals(mapOf("3:RISE" to false), Store.prayers.value.first().answers)
        assertEquals(7, Store.prayers.value.first().faults)
    }

    @Test
    fun whatCannotBeReadIsLeftOut() {
        assertTrue(Codec.read("not json").isEmpty())
        val one = Codec.write(listOf(Samples.two(1)))
        assertEquals(1, Codec.read(one.replaceFirst("[", "[{\"startedAt\":\"x\"},")).size)
    }

    @Test
    fun prayersAreKeptNewestFirstAndSurviveTheAppClosing() {
        Store.open(context)
        assertTrue(Store.prayers.value.isEmpty())
        Store.add(context, Samples.two(1000))
        Store.add(context, Samples.four(2000))
        assertEquals(listOf(2000L, 1000L), Store.prayers.value.map { it.startedAt })

        Store.open(context)
        assertEquals(listOf(2000L, 1000L), Store.prayers.value.map { it.startedAt })

        Store.remove(context, Samples.four(2000))
        Store.open(context)
        assertEquals(listOf(1000L), Store.prayers.value.map { it.startedAt })
    }

    @Test
    fun aPrayerKeptTwiceIsThereOnce() {
        Store.open(context)
        Store.add(context, Samples.two(1000))
        Store.add(context, Samples.four(2000))
        // Kept when its salam ended it, and again at Finish.
        Store.add(context, Samples.two(1000))
        assertEquals(listOf(2000L, 1000L), Store.prayers.value.map { it.startedAt })
    }

    @Test
    fun whatWasKeptBeforePrayersWereTimedStillReads() {
        val old = """[{"startedAt":5,"lengthMs":60000,"rakaat":[{"rose":true,"sat":true,"sujud":[2000,2000]}]}]"""
        val prayer = Codec.read(old).single()
        assertFalse(prayer.takbir || prayer.salam)
        assertEquals(0L, prayer.rakaat.single().ms)
    }

    @Test
    fun onlyTheLastSixtyAreKept() {
        Store.open(context)
        for (i in 1..65L) Store.add(context, Samples.two(i))
        assertEquals(60, Store.prayers.value.size)
        assertEquals(65L, Store.prayers.value.first().startedAt)
        assertEquals(6L, Store.prayers.value.last().startedAt)
    }

    @Test
    fun theLipsAndTheMatAreWatchedUntilSwitchedOffAndThatIsRemembered() {
        Store.open(context)
        assertTrue(Store.lips.value)
        assertTrue(Store.mat.value)
        Store.watchLips(context, false)
        Store.useMat(context, false)
        Store.open(context)
        assertFalse(Store.lips.value)
        assertFalse(Store.mat.value)
        Store.watchLips(context, true)
        Store.useMat(context, true)
    }

    @Test
    fun theCameraChosenIsRemembered() {
        Store.open(context)
        assertTrue(Store.front.value)
        Store.useFront(context, false)
        Store.open(context)
        assertFalse(Store.front.value)
    }
}
