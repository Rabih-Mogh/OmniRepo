package app.spark

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Chime
import app.spark.core.Packs
import app.spark.data.Store
import app.spark.ui.LessonScreen
import app.spark.ui.ReelPage
import app.spark.ui.Sounds
import app.spark.ui.SparkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The app's sounds: that each is made and loaded, that the moments of a lesson play theirs,
 * and that nothing plays with sounds off or the phone on silent. What they sound like is
 * for a phone to say.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class SoundsTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val audio get() = context.getSystemService(AudioManager::class.java)
    private val pool get() = shadowOf(Sounds.pool)

    private fun path(chime: Chime) = Sounds.file(context, chime).path
    private fun played(chime: Chime) = pool.getPathPlaybacks(path(chime)).size

    @Before
    fun setUp() {
        Store.load(context)
        Sounds.load(context)
        for (chime in Chime.entries) pool.notifyPathLoaded(path(chime), true)
    }

    @Test
    fun `every sound is written to the cache as a WAV`() {
        for (chime in Chime.entries) {
            val bytes = Sounds.file(context, chime).readBytes()
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertTrue(bytes.size > 1000)
        }
    }

    @Test
    fun `a sound plays once it has loaded, and not before`() {
        Sounds.play(Chime.RIGHT)
        assertEquals(1, played(Chime.RIGHT))

        Sounds.load(context) // Loading again: nothing has finished loading yet.
        Sounds.play(Chime.RIGHT)
        assertEquals(0, played(Chime.RIGHT))
    }

    @Test
    fun `nothing plays with sounds turned off`() {
        Store.sounds(false)
        Sounds.play(Chime.RIGHT)
        assertEquals(0, played(Chime.RIGHT))
        Store.sounds(true)
        Sounds.play(Chime.RIGHT)
        assertEquals(1, played(Chime.RIGHT))
    }

    @Test
    fun `nothing plays while the phone is on silent or vibrate`() {
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        Sounds.play(Chime.FINISH)
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        Sounds.play(Chime.FINISH)
        assertEquals(0, played(Chime.FINISH))
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        Sounds.play(Chime.FINISH)
        assertEquals(1, played(Chime.FINISH))
    }

    @Test
    fun `right answers in a row climb a note each`() {
        val lesson = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
        compose.setContent { SparkTheme { LessonScreen(lesson) {} } }
        fun tap(text: String) = compose.onNodeWithText(text).performClick()
        fun rates() = pool.getPathPlaybacks(path(Chime.RIGHT)).map { it.rate }

        // The opening guess, right: heard, but not the start of a run.
        tap("6")
        tap("Check")
        compose.waitForIdle()
        tap("Continue")
        tap("Continue")
        for (item in listOf("5 people", "10 people", "23 people")) tap(item)
        tap("Check")
        compose.waitForIdle()
        assertEquals(listOf(1f, 1f), rates())
        tap("Continue")
        compose.onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(23f) }
        tap("Check")
        compose.waitForIdle()
        assertEquals(listOf(1f, 1f, Chime.climb(1)), rates())
        assertTrue(Chime.climb(1) > 1f)

        // A curve given up on isn't called wrong: the answer is shown, with no sound of a miss.
        tap("Continue")
        compose.onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(1.6f) }
        tap("Show me")
        compose.waitForIdle()
        assertEquals(0, played(Chime.WRONG))
    }

    @Test
    fun `an opening guess that misses is shown the answer on a plain note, not the sound of a mistake`() {
        val lesson = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
        compose.setContent { SparkTheme { LessonScreen(lesson) {} } }
        compose.onNodeWithText("8").performClick()
        compose.onNodeWithText("Check").performClick()
        compose.waitForIdle()
        assertEquals(1, played(Chime.REVEAL))
        assertEquals(0, played(Chime.WRONG))
        assertEquals(0, played(Chime.RIGHT))
    }

    @Test
    fun `things picked in order climb a note each, a page turns with a breath, and a slider ticks higher as it rises`() {
        val lesson = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
        compose.setContent { SparkTheme { LessonScreen(lesson) {} } }
        fun tap(text: String) = compose.onNodeWithText(text).performClick()
        fun rates(chime: Chime) = pool.getPathPlaybacks(path(chime)).map { it.rate }

        tap("6")
        tap("Check")
        assertEquals(0, played(Chime.SLIDE))
        tap("Continue")
        assertEquals(1, played(Chime.SLIDE))
        tap("Continue")

        // Three picked, one taken back and picked again.
        tap("5 people")
        tap("10 people")
        tap("23 people")
        assertEquals(listOf(1f, Chime.tune(2), Chime.tune(3), Chime.tune(4)), rates(Chime.TAP))
        assertEquals(0, played(Chime.POP))
        tap("23 people")
        assertEquals(1, played(Chime.POP))
        tap("23 people")
        assertEquals(Chime.tune(4), rates(Chime.TAP).last())
        tap("Check")
        tap("Continue")

        // The slider: low on its line, then high. Each crossing ticks, softly, and the second is higher.
        compose.waitForIdle()
        val before = played(Chime.TICK)
        val slider = compose.onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))
        slider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(20f) }
        slider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(90f) }
        val ticks = pool.getPathPlaybacks(path(Chime.TICK)).drop(before)
        assertEquals(2, ticks.size)
        assertTrue(ticks[1].rate > ticks[0].rate)
        Sounds.play(Chime.RIGHT)
        assertTrue(ticks[0].leftVolume < pool.getPathPlaybacks(path(Chime.RIGHT)).last().leftVolume)
    }

    @Test
    fun `each line of a reel is heard as it comes up, and a reel already played is silent`() {
        val reel = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.reels.first()
        assertEquals(2, reel.beats.size)
        var played by mutableStateOf(false)
        compose.setContent { SparkTheme { key(played) { ReelPage(reel, active = true, played = played, liked = false, lessonDone = null, {}, {}, {}, {}, {}) } } }
        compose.waitForIdle()
        // Two beats and the takeaway, each a step up the tune. The hook comes with the swipe and has no note.
        val notes = pool.getPathPlaybacks(path(Chime.NOTE))
        assertEquals(listOf(Chime.tune(2), Chime.tune(3), Chime.tune(4)), notes.map { it.rate })
        assertEquals(1f, Chime.tune(2))
        Sounds.play(Chime.RIGHT)
        assertTrue(notes[0].leftVolume < pool.getPathPlaybacks(path(Chime.RIGHT)).single().leftVolume / 2)

        played = true
        compose.waitForIdle()
        assertEquals(3, played(Chime.NOTE))
    }

    @Test
    fun `a scene in a lesson is heard as it plays, and not with sounds off`() {
        val lesson = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
        Store.sounds(false)
        compose.setContent { SparkTheme { LessonScreen(lesson) {} } }
        fun tap(text: String) = compose.onNodeWithText(text).performClick()
        tap("6")
        tap("Check")
        tap("Continue")
        tap("Continue")
        for (item in listOf("5 people", "10 people", "23 people")) tap(item)
        tap("Check")
        Store.sounds(true)
        assertEquals(0, Chime.entries.sumOf(::played))
        tap("Continue")
        compose.waitForIdle()
        // The film on the fourth step: four beats draw something, each a note up from the last, and its flash is a note at the top.
        assertEquals(listOf(Chime.tune(0), Chime.tune(1), Chime.tune(2), Chime.tune(3), 2f), pool.getPathPlaybacks(path(Chime.NOTE)).map { it.rate })
    }

    @Test
    fun `a lesson plays a sound for a pick, a right answer, a wrong one and the end`() {
        val lesson = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single()
        compose.setContent { SparkTheme { LessonScreen(lesson) {} } }
        fun tap(text: String) = compose.onNodeWithText(text).performClick()

        assertEquals(0, Chime.entries.sumOf(::played))
        tap("6")
        assertEquals(1, played(Chime.TAP))
        tap("Check")
        compose.waitForIdle()
        assertEquals(1, played(Chime.RIGHT))
        tap("Continue")
        tap("Continue")

        tap("23 people")
        tap("10 people")
        tap("5 people")
        tap("Check")
        compose.waitForIdle()
        assertEquals(1, played(Chime.WRONG))
        assertEquals(1, played(Chime.RIGHT))
        // Another go, right this time: heard as right.
        tap("Try again")
        for (item in listOf("5 people", "10 people", "23 people")) tap(item)
        tap("Check")
        compose.waitForIdle()
        assertEquals(2, played(Chime.RIGHT))
        tap("Continue")

        // Wrong, then shown the answer: the reveal's sound, not a second wrong.
        tap("Check")
        tap("Show me")
        compose.waitForIdle()
        assertEquals(2, played(Chime.WRONG))
        tap("Continue")
        tap("Show me")
        tap("Finish")
        compose.waitForIdle()
        assertEquals(1, played(Chime.FINISH))
        assertEquals(0, played(Chime.GOAL))
    }
}
