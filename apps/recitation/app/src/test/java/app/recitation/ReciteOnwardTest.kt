package app.recitation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Correction
import app.recitation.core.Fault
import app.recitation.core.SURAHS
import app.recitation.core.WordRecited
import app.recitation.data.Verse
import app.recitation.data.Word
import app.recitation.ui.FindVerseContent
import app.recitation.ui.RecitationTheme
import app.recitation.ui.ReciteContent
import app.recitation.ui.Reciting
import app.recitation.ui.faultless
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** In the Practise tab: a verse recited without fault leads on to the next, and a verse can be found by saying it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReciteOnwardTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    private val verse = Verse(listOf("ٱلْحَمْدُ", "لِلَّهِ", "رَبِّ", "ٱلْعَـٰلَمِينَ").map { Word(it, "") }, "")
    private fun sound(count: Int) = List(count) { WordRecited(it, false, emptyList(), emptyList()) }

    @Test
    fun onlyAVerseWithNothingToGoOverLeadsOn() {
        assertTrue(faultless(Reciting.Heard(sound(4))))
        // One thing to go over, of any kind, and the reader stays on the verse.
        val slip = sound(3) + WordRecited(3, false, listOf(Correction(Fault.GHUNNAH_SHORT, clear = false)), emptyList())
        assertFalse(faultless(Reciting.Heard(slip)))
        // Recited too fast for its lengths to be judged: not passed, so not gone on from.
        assertFalse(faultless(Reciting.Heard(sound(4), fast = true)))
        // Nothing heard, or not heard yet.
        assertFalse(faultless(Reciting.Heard(emptyList())))
        for (state in listOf(Reciting.Idle, Reciting.Listening, Reciting.Checking, Reciting.Failed("no"))) assertFalse(faultless(state))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVerseRecitedWithoutFaultSaysTheNextIsComing() {
        show("en-day-recite-onward") {
            ReciteContent(SURAHS[0], 2, verse, Reciting.Heard(sound(4)), needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {}, onward = true)
        }
        compose.onNodeWithTag("recite-onward").assertIsDisplayed()
        compose.onNodeWithText("Nothing to go over. On to the next verse…").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun atASurahsLastVerseOrWithSomethingToGoOverNothingIsSaidOfTheNext() {
        show("en-day-recite-stays") {
            ReciteContent(SURAHS[0], 7, verse, Reciting.Heard(sound(4)), needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {})
        }
        assertEquals(0, compose.onAllNodesWithTag("recite-onward").fetchSemanticsNodes().size)
    }

    @Composable
    private fun Find(state: Reciting, needsModel: Boolean = false, onMic: () -> Unit = {}) =
        androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { FindVerseContent(state, level = 0.6f, needsModel = needsModel, onMic = onMic) }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVerseIsFoundBySayingIt() {
        var pressed = 0
        show("en-day-find-verse") { Find(Reciting.Idle, onMic = { pressed++ }) }
        compose.onNodeWithText("Tap the microphone and recite any verse", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Recite").performClick()
        assertEquals(1, pressed)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun whileItListensTheBoxShowsThatItHears() {
        show("ar-night-find-listening") { Find(Reciting.Listening) }
        compose.onNodeWithTag("mic-level").assertIsDisplayed()
        compose.onNodeWithContentDescription("انتهيت").assertExists()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVerseThatCouldNotBeToldSaysSoAndTheMicrophoneWaitsForTheModel() {
        var pressed = 0
        show("en-day-find-unfound") { Find(Reciting.Failed("Couldn't tell which verse that was. Recite a few more words of it."), needsModel = true, onMic = { pressed++ }) }
        compose.onNodeWithText("Couldn't tell which verse that was. Recite a few more words of it.").assertIsDisplayed()
        // With no model on the phone there is nothing to listen with: the button does nothing yet.
        compose.onNodeWithContentDescription("Recite").performClick()
        assertEquals(0, pressed)
    }
}
