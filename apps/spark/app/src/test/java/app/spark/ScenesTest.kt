package app.spark

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.spark.core.Act
import app.spark.core.Chime
import app.spark.core.Move
import app.spark.core.Packs
import app.spark.core.Point
import app.spark.core.Scene
import app.spark.core.Thing
import app.spark.core.Tint
import app.spark.data.Library
import app.spark.data.Store
import app.spark.ui.SceneView
import app.spark.ui.Sounds
import app.spark.ui.SparkTheme
import app.spark.ui.sound
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A scene played on the JVM: stopped part of the way through and at its end, with the line
 * under it, the sound each beat makes, and a tap to play it again. Saves pictures of it,
 * and of every scene in the starter lessons at its end, to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class ScenesTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val pool get() = shadowOf(Sounds.pool)
    private fun path(chime: Chime) = Sounds.file(context, chime).path
    private fun rates(chime: Chime) = pool.getPathPlaybacks(path(chime)).map { it.rate }

    private val pairs = Packs.read(javaClass.getResource("/pack.json")!!.readText()).pack!!.lessons.single().steps[3].picture!!.visual as Scene

    // A square pushed along, turned into a circle and marked: one of each thing a scene can do.
    private val morph = Scene(
        listOf(
            Thing.box("sq", Point(2.5, 3.2), 2.0, 2.0, Tint.BLUE, filled = true),
            Thing.circle("ring", Point(7.0, 3.2), 1.3, Tint.TEAL, filled = true),
            Thing.line("v", Point(4.0, 3.2), Point(5.4, 3.2), Tint.GREY, arrow = true),
            Thing.polygon("tri", listOf(Point(0.6, 0.5), Point(2.0, 0.5), Point(0.6, 1.5)), Tint.GOLD),
            Thing.text("t", Point(5.0, 5.4), "Same edge, more room", tint = Tint.YELLOW),
            Thing.dot("p", Point(9.2, 0.8), Tint.RED),
        ),
        listOf(
            Move(Act.DRAW, "sq", say = "A square."),
            Move(Act.FADE, "tri", together = true),
            Move(Act.DRAW, "v"),
            Move(Act.DRAW, "p", together = true),
            Move(Act.MOVE, "sq", by = Point(0.5, 0.0), say = "Push it along."),
            Move(Act.TURN, "sq", amount = 45.0),
            Move(Act.MORPH, "sq", into = "ring", say = "Bend it into a circle."),
            Move(Act.DRAW, "t"),
            Move(Act.COLOR, "ring", tint = Tint.PURPLE),
            Move(Act.FLASH, "ring"),
            Move(Act.HIDE, "tri"),
        ),
    )

    @Before
    fun setUp() {
        Store.load(context)
        Sounds.load(context)
        for (chime in Chime.entries) pool.notifyPathLoaded(path(chime), true)
    }

    private fun show(scene: Scene) {
        compose.mainClock.autoAdvance = false
        compose.setContent { SparkTheme { Surface { Column(Modifier.padding(16.dp)) { SceneView(scene) } } } }
    }

    /** Runs the film on to [ms] milliseconds from its start. */
    private var at = 0L
    private fun runTo(ms: Int) {
        compose.mainClock.advanceTimeBy(ms - at)
        at = ms.toLong()
    }

    private fun picture(name: String) = compose.onRoot().captureRoboImage("build/screens/scene-$name.png")

    @Test
    fun `a scene plays a beat at a time, with its line under it`() {
        assertEquals(emptyList<String>(), pairs.faults())
        show(pairs)
        runTo(pairs.beats[1].starts + Scene.MOVE_MS / 2)
        compose.onNodeWithText("Join each to the next: four pairs.").assertIsDisplayed()
        picture("pairs-half")
        runTo(pairs.length + 200)
        compose.onNodeWithText("Six pairs from four people.").assertIsDisplayed()
        picture("pairs")
    }

    @Test
    fun `a shape is moved, turned, bent into another and marked`() {
        assertEquals(emptyList<String>(), morph.faults())
        show(morph)
        runTo(morph.beats[4].starts + Scene.MOVE_MS / 2)
        compose.onNodeWithText("Bend it into a circle.").assertIsDisplayed()
        picture("morph-half")
        runTo(morph.beats[7].starts + Scene.MOVE_MS / 2)
        picture("morph-flash")
        runTo(morph.length + 200)
        picture("morph")
    }

    @Test
    fun `each beat is heard as it starts, softly, and things drawn climb a tune`() {
        show(morph)
        runTo(morph.length + 200)
        // Three beats draw something: three notes going up. The flash is a note at the top.
        val notes = rates(Chime.NOTE)
        assertEquals(listOf(Chime.tune(0), Chime.tune(1), Chime.tune(2), 2f), notes)
        assertTrue(notes[0] < notes[1] && notes[1] < notes[2])
        assertEquals(listOf(1f, 1f), rates(Chime.SLIDE))
        assertEquals(1, rates(Chime.MORPH).size)
        assertEquals(1, rates(Chime.TAP).size)
        assertEquals(1, rates(Chime.POP).size)
        // What plays by itself is quieter than an answer's chime.
        Sounds.play(Chime.RIGHT)
        val loud = pool.getPathPlaybacks(path(Chime.RIGHT)).single().leftVolume
        for (playback in pool.getPathPlaybacks(path(Chime.NOTE))) assertTrue(playback.leftVolume < loud / 2)
        assertEquals(morph.beats.size, Chime.entries.sumOf { rates(it).size } - 1)
    }

    @Test
    fun `the sound of a beat follows what it does`() {
        assertEquals(Chime.NOTE to Chime.tune(0), sound(morph, 0))
        assertEquals(Chime.NOTE to Chime.tune(1), sound(morph, 1))
        assertEquals(Chime.SLIDE to 1f, sound(morph, 2))
        assertEquals(Chime.SLIDE to 1f, sound(morph, 3))
        assertEquals(Chime.MORPH to 1f, sound(morph, 4))
        assertEquals(Chime.NOTE to Chime.tune(2), sound(morph, 5))
        assertEquals(Chime.TAP to 1f, sound(morph, 6))
        assertEquals(Chime.NOTE to 2f, sound(morph, 7))
        assertEquals(Chime.POP to 1f, sound(morph, 8))
    }

    @Test
    fun `a tap plays the scene again from its start`() {
        show(pairs)
        runTo(pairs.length + 200)
        assertEquals(pairs.beats.size, Chime.entries.sumOf { rates(it).size })
        compose.onNode(hasClickAction()).performClick()
        compose.mainClock.advanceTimeBy(pairs.beats[0].starts + 100L)
        compose.onNodeWithText("Four people.").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(pairs.length.toLong())
        assertEquals(pairs.beats.size * 2, Chime.entries.sumOf { rates(it).size })
    }

    /** Every scene in the starter lessons, half way through and at its end. A scene that could not play would have kept its lesson out of the app. */
    @Test
    fun `the starter lessons' scenes play to their ends`() {
        Library.base = null
        Library.load(context)
        val scenes = Library.shelf.value.lessons.values.flatMap { lesson ->
            lesson.steps.flatMap { listOfNotNull(it.picture, it.reveal) }.filter { it.visual is Scene }.map { lesson to it }
        }
        // Every starter lesson has a film in it, since each is shown to the model as the standard to match.
        assertEquals(Library.shelf.value.lessons.keys, scenes.map { it.first.id }.toSet())

        var showing by mutableStateOf(scenes.first().second.visual as Scene)
        compose.mainClock.autoAdvance = false
        compose.setContent { SparkTheme { Surface { Column(Modifier.padding(16.dp)) { key(showing) { SceneView(showing) } } } } }
        for ((lesson, picture) in scenes) {
            val scene = picture.visual as Scene
            val name = lesson.id.substringAfter("-").substringAfter("-").substringAfter("-")
            assertEquals(lesson.id, emptyList<String>(), scene.faults())
            assertTrue(lesson.id, scene.beats.count { it.say != null } >= 3)
            assertTrue("${lesson.id} runs ${scene.length} ms", scene.length in 8_000..40_000)
            showing = scene
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(scene.length / 2L)
            picture("$name-half")
            compose.mainClock.advanceTimeBy(scene.length / 2L + 300)
            compose.onNodeWithText(scene.beats.last { it.say != null }.say!!).assertIsDisplayed()
            picture(name)
        }
    }
}
