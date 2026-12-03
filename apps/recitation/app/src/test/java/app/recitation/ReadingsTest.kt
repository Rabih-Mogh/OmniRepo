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
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Riwaya
import app.recitation.data.Library
import app.recitation.data.Playlist
import app.recitation.data.ReadingOf
import app.recitation.data.Track
import app.recitation.data.readingOf
import app.recitation.ui.ReadingNoteBar
import app.recitation.ui.RecitationTheme
import app.recitation.ui.RecordingsContent
import app.recitation.ui.RiwayaList
import app.recitation.ui.StatusActions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Which reading a recording is in: said by hand, named in a title, or told by its sound; and what the app does with one that isn't Hafs's. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReadingsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun track(title: String, reading: String? = null, hamzas: Float = -1f, ready: Boolean = true, clarity: Float = 0.95f, id: String = "t") =
        Track(id, title, 600, surah = 67, ready = ready, clarity = clarity, playable = true, reading = reading, hamzas = hamzas)

    @Test
    fun aRecordingsReadingIsWhatTheListenerSaidElseWhatATitleNamesElseWhatItSoundsLike() {
        // Nothing says: taken for Hafs.
        val plain = readingOf(track("سورة الملك - مشاري العفاسي"))
        assertEquals(ReadingOf.By.UNSTATED, plain.by)
        assertTrue(plain.hafs)
        // Its own title names it; or its playlist's does.
        val titled = readingOf(track("سورة الملك برواية ورش عن نافع"))
        assertEquals(Riwaya.WARSH to ReadingOf.By.TITLE, titled.riwaya to titled.by)
        assertFalse(titled.hafs)
        assertEquals(Riwaya.QALUN, readingOf(track("سورة الملك"), playlist = "المصحف المرتل برواية قالون").riwaya)
        // What the listener said stands over both, Hafs too.
        val said = readingOf(track("سورة الملك برواية ورش عن نافع", reading = "hafs"))
        assertEquals(Riwaya.HAFS to ReadingOf.By.HAND, said.riwaya to said.by)
        assertTrue(said.hafs)
        assertEquals(Riwaya.SUSI, readingOf(track("سورة الملك", reading = "susi")).riwaya)
    }

    @Test
    fun aRecordingThatEasesManyHamzasSoundsLikeAnotherReadingButOnlyOnceItHasBeenHeardAndIsPlainlyItsSurah() {
        // As the two recordings of Warsh came out: under eight hamzas in ten said as hamzas.
        val eased = readingOf(track("سورة الملك", hamzas = 0.78f))
        assertEquals(ReadingOf.By.SOUND, eased.by)
        assertNull(eased.riwaya)
        assertFalse(eased.hafs)
        // As recordings of Hafs came out: all, or all but a few in a hundred.
        assertTrue(readingOf(track("سورة الملك", hamzas = 0.96f)).hafs)
        assertTrue(readingOf(track("سورة الملك", hamzas = 1f)).hafs)
        // Not known (too few hamzas, or placed before this was counted); not heard to the end; or not plainly this surah: nothing is said.
        assertTrue(readingOf(track("سورة الملك", hamzas = -1f)).hafs)
        assertTrue(readingOf(track("سورة الملك", hamzas = 0.5f, ready = false)).hafs)
        assertTrue(readingOf(track("سورة الملك", hamzas = 0.45f, clarity = 0.4f)).hafs)
        // A title that says Hafs is believed over the sound.
        assertTrue(readingOf(track("سورة الملك برواية حفص", hamzas = 0.7f)).hafs)
    }

    @Test
    fun whatWasSaidOfARecordingIsKept() {
        val library = Library.get(ApplicationProvider.getApplicationContext())
        library.add(Playlist("https://example.org/readings", "Readings", "Test", listOf(track("سورة الملك", id = "kept"))))
        library.update("kept") { it.copy(reading = Riwaya.WARSH.key, hamzas = 0.78f) }
        val kept = library.track("kept")!!
        assertEquals("warsh" to 0.78f, kept.reading to kept.hamzas)
        library.update("kept") { it.copy(reading = null) }
        assertNull(library.track("kept")!!.reading)
    }

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRecordingInAnotherReadingSaysSoAndItsReadingCanBeSaidByHand() {
        val playlist = Playlist(
            "https://example.org/p", "Recitations", "Channel",
            listOf(
                track("سورة الملك - مشاري العفاسي", id = "a"),
                track("سورة الملك برواية ورش عن نافع", id = "b"),
                track("سورة الملك", hamzas = 0.78f, id = "c"),
            ),
        )
        var said: Pair<String, Riwaya?>? = null
        show("en-day-recordings-readings") {
            RecordingsContent(playlist, null, StatusActions(), {}, {}, {}, {}, { _, _ -> }, {}, {}, onReading = { t, r -> said = t.id to r })
        }
        // The one whose title names Warsh, and the one that sounds unlike Hafs; nothing on the one nothing is said of.
        compose.onAllNodesWithContentDescription("Warsh from Nafiʿ").onFirst().assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Sounds unlike Hafs").onFirst().assertIsDisplayed()
        assertEquals(2, compose.onAllNodes(hasTestTag("reading"), useUnmergedTree = true).fetchSemanticsNodes().size)
        // From its menu, its reading is said: here, that the third is Qalun's.
        compose.onAllNodesWithContentDescription("More").onLast().performClick()
        compose.onNodeWithText("Its reading").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Which reading is this recording in?").assertIsDisplayed()
        compose.onNodeWithTag("reading-qalun").performClick()
        assertEquals("c" to Riwaya.QALUN, said)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theReadingsToChooseFromAreTheTwentyAndNotStated() {
        var picked: Riwaya? = Riwaya.HAFS
        show("ar-night-readings") { Column(Modifier.padding(16.dp)) { RiwayaList(Riwaya.WARSH, onPick = { picked = it }) } }
        compose.onNodeWithText("غير مذكورة (تُعدّ حفصًا)").assertIsDisplayed()
        compose.onNodeWithText("ورش عن نافع").assertIsDisplayed()
        compose.onNodeWithText("غير مذكورة (تُعدّ حفصًا)").performClick()
        assertNull(picked)
        // The last of the twenty is there to scroll to.
        compose.onNodeWithTag("readings").performScrollToNode(hasTestTag("reading-idris"))
        compose.onNodeWithText("إدريس عن خلف العاشر").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePageUnderSuchARecordingSaysWhatThatMeans() {
        var away = false
        show("en-day-reading-note") {
            Column {
                ReadingNoteBar(ReadingOf(Riwaya.WARSH, ReadingOf.By.TITLE), onDismiss = { away = true })
                ReadingNoteBar(ReadingOf(null, ReadingOf.By.SOUND), onDismiss = {})
            }
        }
        compose.onNodeWithText("This recording is in the reading of Warsh from Nafiʿ. The page has the words of Hafs: where the two differ the light may be off, and this recording is not used in the lessons.").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("This recording sounds like another reading than Hafs", substring = true).fetchSemanticsNodes().isNotEmpty())
        compose.onAllNodesWithContentDescription("Close").onFirst().performClick()
        assertTrue(away)
    }
}
