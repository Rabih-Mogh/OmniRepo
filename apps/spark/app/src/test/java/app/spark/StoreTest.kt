package app.spark

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Kind
import app.spark.core.Lesson
import app.spark.core.Reel
import app.spark.core.Watch
import app.spark.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** What the app remembers about its user, and that it is still there after the app is closed. */
@RunWith(AndroidJUnit4::class)
class StoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val today = 20_500L

    private fun reel(id: String, topic: String = "maths") = Reel(id, today, topic, listOf("probability"), Kind.IDEA, id, listOf("beat"), "takeaway", null, null, null)
    private fun lesson(id: String) = Lesson(id, today, "maths", listOf("probability"), id, "summary", emptyList())

    @Before
    fun setUp() {
        Store.today = { today }
        Store.load(context)
    }

    @Test
    fun `a new install starts with nothing and a goal of ten`() {
        assertEquals(Store.Kept(), Store.kept.value)
        assertEquals(10, Store.kept.value.goal)
    }

    @Test
    fun `everything kept is still there when the app is opened again`() {
        Store.welcomed()
        Store.goal(5)
        Store.sounds(false)
        Store.wish("  game   theory ")
        Store.wish("how transformers work")
        Store.like(reel("a"), true)
        Store.watched(reel("a"), Watch(1.0, liked = true), lessonsLeft = true)
        Store.watched(reel("b", "ideas"), Watch(0.05), lessonsLeft = true)
        Store.finished(lesson("l"), Store.Score(3, 4), lessonsLeft = false)
        val before = Store.kept.value

        Store.load(context)
        assertEquals(before, Store.kept.value)
        assertEquals(listOf("game theory", "how transformers work"), before.wishes)
        assertEquals(setOf("a", "b"), before.seen)
        assertEquals(Store.Score(3, 4), before.lessons["l"])
    }

    @Test
    fun `what an earlier version kept is still read, with sounds on`() {
        val old = """{"welcomed":true,"goal":5,"wishes":["game theory"],"topics":{},"tags":{},"seen":["a"],"liked":[],"lessons":{},"day":${today - 1},"reels":5,"lesson":true,"streak":4,"met":${today - 1}}"""
        context.getSharedPreferences("spark", Context.MODE_PRIVATE).edit().putString("kept", old).commit()
        Store.load(context)
        val kept = Store.kept.value
        assertEquals(5, kept.goal)
        assertEquals(listOf("game theory"), kept.wishes)
        assertTrue(kept.sounds)
        // The streak it had carries on: the last day its goal was met is the last day that counted.
        assertEquals(4, kept.days.streakOn(today))
        Store.finished(lesson("l"), Store.Score(1, 1), lessonsLeft = true)
        assertEquals(5, Store.kept.value.days.streakOn(today))
    }

    @Test
    fun `the streak and its day off are still there when the app is opened again`() {
        Store.finished(lesson("a"), Store.Score(1, 1), lessonsLeft = true)
        Store.today = { today + 2 }
        Store.finished(lesson("b"), Store.Score(1, 1), lessonsLeft = true)
        val before = Store.kept.value
        assertEquals(2, before.days.streakOn(today + 2))
        assertEquals(today + 1, before.days.rested)
        Store.load(context)
        assertEquals(before, Store.kept.value)
    }

    @Test
    fun `a reel watched counts towards the day and one flicked past doesn't`() {
        Store.watched(reel("a"), Watch(0.8), lessonsLeft = true)
        Store.watched(reel("b"), Watch(0.05), lessonsLeft = true)
        // The same reel left twice is one reel.
        Store.watched(reel("a"), Watch(0.8), lessonsLeft = true)
        val kept = Store.kept.value
        assertEquals(1, kept.days.reels)
        assertEquals(setOf("a", "b"), kept.seen)
        assertTrue(kept.taste.tags.getValue("probability").count == 3)
    }

    @Test
    fun `a lesson makes the day, which the reels alone do not`() {
        Store.goal(5)
        repeat(5) { Store.watched(reel("r$it"), Watch(1.0), lessonsLeft = true) }
        assertFalse(Store.kept.value.days.metOn(today))
        // The streak is kinder: the reels have already started it.
        assertEquals(1, Store.kept.value.days.streakOn(today))
        Store.finished(lesson("l"), Store.Score(1, 1), lessonsLeft = true)
        assertTrue(Store.kept.value.days.metOn(today))
        assertEquals(1, Store.kept.value.days.streakOn(today))
    }

    @Test
    fun `a wish is kept once, tidied, and can be taken back`() {
        Store.wish("Game theory")
        Store.wish("game theory")
        Store.wish("   ")
        assertEquals(listOf("Game theory"), Store.kept.value.wishes)
        Store.unwish("Game theory")
        assertTrue(Store.kept.value.wishes.isEmpty())
    }

    @Test
    fun `the first go at a lesson is the score that is kept`() {
        Store.finished(lesson("l"), Store.Score(1, 4), lessonsLeft = true)
        Store.finished(lesson("l"), Store.Score(4, 4), lessonsLeft = true)
        assertEquals(Store.Score(1, 4), Store.kept.value.lessons["l"])
    }

    @Test
    fun `questions asked about a reel are kept with their answers, the newest few`() {
        Store.asked(reel("a"), "  Why? ", " Because. ")
        for (i in 1..7) Store.asked(reel("b"), "Question $i", "Answer $i")
        val before = Store.kept.value
        assertEquals(listOf(Store.Asked("Why?", "Because.", today)), before.asked["a"])
        assertEquals(Store.ASKED, before.asked.getValue("b").size)
        assertEquals("Question 2", before.asked.getValue("b").first().question)
        assertEquals("Answer 7", before.asked.getValue("b").last().answer)
        Store.load(context)
        assertEquals(before, Store.kept.value)
        // They go when their reel does.
        Store.keepOnly(reels = setOf("a"), lessons = emptySet())
        assertEquals(setOf("a"), Store.kept.value.asked.keys)
    }

    @Test
    fun `asking for more like a reel, or fewer, moves the taste once and is remembered`() {
        val a = reel("a")
        fun leaning() = Store.kept.value.taste.topics[a.topic]?.value ?: 0.0
        Store.lean(a, true)
        val up = leaning()
        assertTrue(up > 0)
        assertEquals(setOf("a"), Store.kept.value.more)
        // Said twice, it is still said once.
        Store.lean(a, true)
        assertEquals(up, leaning(), 0.0)

        // Changing one's mind moves it the other way, and one reel is never on both lists.
        Store.lean(a, false)
        assertTrue(leaning() < up)
        assertEquals(setOf("a"), Store.kept.value.fewer)
        assertTrue(Store.kept.value.more.isEmpty())
        val before = Store.kept.value
        Store.load(context)
        assertEquals(before, Store.kept.value)

        // Taken back, the lists forget it; the taste stays where it was.
        val down = leaning()
        Store.lean(a, null)
        assertTrue(Store.kept.value.fewer.isEmpty())
        assertEquals(down, leaning(), 0.0)
        Store.lean(a, true)
        Store.keepOnly(reels = setOf("b"), lessons = emptySet())
        assertTrue(Store.kept.value.more.isEmpty())
    }

    @Test
    fun `what the library no longer has is forgotten`() {
        Store.watched(reel("a"), Watch(1.0), lessonsLeft = true)
        Store.watched(reel("b"), Watch(1.0), lessonsLeft = true)
        Store.like(reel("b"), true)
        Store.finished(lesson("l"), Store.Score(1, 1), lessonsLeft = true)
        Store.keepOnly(reels = setOf("a"), lessons = emptySet())
        val kept = Store.kept.value
        assertEquals(setOf("a"), kept.seen)
        assertTrue(kept.liked.isEmpty())
        assertTrue(kept.lessons.isEmpty())
    }
}
