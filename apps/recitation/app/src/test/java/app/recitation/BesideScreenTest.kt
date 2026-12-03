package app.recitation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Beside
import app.recitation.core.Correction
import app.recitation.core.Fault
import app.recitation.core.Pitch
import app.recitation.core.WordRecited
import app.recitation.data.Verse
import app.recitation.data.Voice
import app.recitation.data.Word
import app.recitation.ui.BesideCard
import app.recitation.ui.Clip
import app.recitation.ui.CorrectionsCard
import app.recitation.ui.RecitationTheme
import app.recitation.ui.beside
import app.recitation.ui.hearWord
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** The reader set beside a reciter after a verse: both heard one after the other, their pace, and each voice's line. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BesideScreenTest {
    @get:Rule
    val compose = createComposeRule()

    /** Notes one after another, each [seconds] long, at these many semitones above [base] Hz; null is a silence. */
    private fun sung(base: Float, seconds: Float, vararg semitones: Float?): FloatArray {
        val each = (seconds * Pitch.SAMPLE_RATE).toInt()
        val out = FloatArray(each * semitones.size)
        var phase = 0.0
        for ((n, note) in semitones.withIndex()) {
            if (note == null) continue
            val hz = base * 2.0.pow(note / 12.0)
            for (i in 0 until each) {
                phase += 2 * PI * hz / Pitch.SAMPLE_RATE
                out[n * each + i] = (0.3 * sin(phase)).toFloat()
            }
        }
        return out
    }

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column(Modifier.padding(16.dp)) { content() } } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    /** Six words. The reciter: slowly, rising and falling over nine semitones. The reader: twice as fast and flatter, the fifth word left out. */
    private fun both(): Beside.Both {
        val reciter = sung(120f, 0.8f, 0f, 3f, 7f, 5f, 2f, -2f)
        val reader = sung(210f, 0.4f, null, 0f, 1f, 3f, 2f, null, -1f)
        val theirs = List(6) { Beside.Span(it * 0.8f, (it + 1) * 0.8f) }
        val mine = List(6) { if (it == 4) null else Beside.Span((it + 1) * 0.4f, (it + 2) * 0.4f) }
        return Beside.both(reader, mine, reciter, theirs)!!
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theReaderIsSetBesideTheReciter() {
        var played = false
        show("en-day-beside") { BesideCard(both(), working = false, onBoth = { played = true }) }
        compose.onNodeWithText("Beside the reciter").assertIsDisplayed()
        // Both are heard, one after the other, at a press.
        compose.onNodeWithTag("beside-both").performClick()
        assertTrue(played)
        // The pace of each, and which was the faster; how far each voice moved; and the two lines.
        compose.onNodeWithTag("beside-pace").assertIsDisplayed()
        compose.onNodeWithText("You recited it faster than the reciter.").assertIsDisplayed()
        compose.onNodeWithTag("beside-range").assertIsDisplayed()
        compose.onNodeWithTag("beside-lines").assertIsDisplayed()
        compose.onNodeWithText("You").assertIsDisplayed()
        compose.onNodeWithText("Reciter").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun inArabicByNightAndBeforeTheTwoAreWorkedOut() {
        show("ar-night-beside") {
            BesideCard(both(), working = false, onBoth = {})
            // Meanwhile, and where the reader's sound is no longer at hand: no lines yet, no button.
            BesideCard(null, working = true, onBoth = null, modifier = Modifier.padding(top = 16.dp))
        }
        compose.onNodeWithText("تلوتها أسرع من القارئ.").assertIsDisplayed()
        compose.onNodeWithText("جارٍ وضع التلاوتين جنباً إلى جنب…").assertIsDisplayed()
        assertEquals(1, compose.onAllNodes(hasTestTag("beside-both")).fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aHeavyRaSaidLightIsToldInWordsWithItsRulesColour() {
        val word = WordRecited(2, false, listOf(Correction(Fault.RA_LIGHT, clear = false, wanted = "ر")), emptyList())
        show("en-day-ra-light") { CorrectionsCard(word) }
        compose.onNodeWithText("The ر sounded light; here it is heavy").assertIsDisplayed()
        // A fine point, under the family of the heavy letters, as on the page.
        compose.onNodeWithTag("rule-family", useUnmergedTree = true).assertExists()
        assertEquals(app.recitation.core.Family.HEAVY, word.corrections.single().family)
    }

    private fun heard(index: Int, from: Float, until: Float) = WordRecited(index, false, emptyList(), emptyList(), heardFrom = from, heardUntil = until)

    @Test
    fun theTwoAreLaidWordAgainstWordFromTheRecordingsTimingsAndWhereTheReaderWasHeard() {
        // The reciter's verse begins 5.2 s into the recording: three words of a second each, read from 200 ms before it.
        val voice = Voice(File("recording.m4a"), 5_000, 8_400, wordsMs = listOf(5_200, 6_200, 7_200))
        var asked: Pair<Int, Int>? = null
        val theirs = sung(130f, 0.2f, null) + sung(130f, 1f, 0f, 4f, 2f) + sung(130f, 0.2f, null)
        // The reader says them in half a second each, after half a second of silence.
        val take = sung(220f, 0.5f, null, 0f, 4f, 2f)
        val words = listOf(heard(0, 0.5f, 1f), heard(1, 1f, 1.5f), heard(2, 1.5f, 2f))
        val both = beside(take, words, voice, 3) { from, until -> asked = from to until; theirs }
        assertNotNull(both)
        assertEquals(5_000 to 8_400, asked)
        // The same melody at twice the pace: the lines agree word for word, and the reader took half as long.
        assertTrue("pace ${both!!.pace}", abs(both.pace - 0.5f) < 0.08f)
        for (word in 0 until 3) {
            val at = word * Beside.PER_WORD + Beside.PER_WORD / 2
            assertTrue("word $word: ${both.reader.line[at]} against ${both.reciter.line[at]}", abs(both.reader.line[at] - both.reciter.line[at]) < 0.5f)
        }
        // A recording that counts the verse's words otherwise can't be laid against the page.
        assertNull(beside(take, words, voice, 4) { _, _ -> theirs })
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aCorrectedWordCanBeHeardFromTheReciterToo() {
        var mine = false
        var theirs = false
        val word = WordRecited(1, false, listOf(Correction(Fault.GHUNNAH_SHORT, clear = false, wanted = "ن")), emptyList(), heardFrom = 1f, heardUntil = 1.6f)
        show("en-day-word-both") { CorrectionsCard(word, onPlayBack = { mine = true }, onHearReciter = { theirs = true }) }
        compose.onNodeWithText("Play back how you said it").performClick()
        compose.onNodeWithText("Hear the reciter say it").performClick()
        assertTrue(mine && theirs)
        // Only where a recording has the verse, with as many words as the page.
        val verse = Verse(listOf(Word("إِنَّ", ""), Word("ٱللَّهَ", "")), "")
        val clip = Clip()
        assertNull(hearWord(clip, null, verse))
        assertNull(hearWord(clip, Voice(File("r.m4a"), 0, 3_000, wordsMs = listOf(100, 900, 1_800)), verse))
        assertNotNull(hearWord(clip, Voice(File("r.m4a"), 0, 3_000, wordsMs = listOf(100, 900)), verse))
    }
}
