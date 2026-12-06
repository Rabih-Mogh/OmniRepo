package app.recitation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.data.Playlist
import app.recitation.data.Track
import app.recitation.ui.RecitationTheme
import app.recitation.ui.RecordingsContent
import app.recitation.ui.StatusActions
import app.recitation.ui.stuck
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A recording whose sound is on the phone but whose listening went wrong plays, so the
 * button at its row's end is Play: trying the listening again is asked for in words, for
 * one of them or for all that failed.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StuckRecordingsTest {
    @get:Rule
    val compose = createComposeRule()

    private val wrong = "Something went wrong: CodecException"
    private val failed = listOf(
        Track("f41", "سورة فصلت برواية حفص عن عاصم", 1226, surah = 41, playable = true, error = wrong),
        Track("f43", "سورة الزخرف برواية حفص عن عاصم", 1467, surah = 43, playable = true, error = wrong),
        Track("f44", "سورة الدخان برواية حفص عن عاصم", 703, surah = 44, playable = true, error = wrong),
    )
    private val ready = Track("r1", "سورة الفاتحة برواية حفص عن عاصم", 74, surah = 1, ready = true, playable = true, clarity = 0.9f)

    // One that failed with no sound on the phone has the round Try again it always had, and is asked for with the rest that wait.
    private val unfetched = Track("u6", "سورة الأنعام برواية حفص عن عاصم", 4301, surah = 6, error = "Couldn't download it. Check the connection and try again.")
    private val playlist = Playlist("https://www.youtube.com/playlist?list=x", "القرآن الكريم كاملاً", "Alafasy", listOf(ready) + failed + unfetched)

    @Test
    fun whichRecordingsAreStuck() {
        assertTrue(failed.all(::stuck))
        assertTrue(!stuck(ready) && !stuck(unfetched))
        // In line again, or heard at last: no longer stuck.
        assertTrue(!stuck(failed[0].copy(wanted = true, error = null)))
        assertTrue(!stuck(failed[0].copy(ready = true, error = null)))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theOnesThatFailedCanBeTriedAgainOneByOneOrAllAtOnce() {
        val asked = ArrayList<List<Track>>()
        compose.setContent {
            RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                RecordingsContent(playlist, null, StatusActions(), {}, {}, { asked += it }, {}, { _, _ -> }, {}, {})
            } }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-night-stuck-recordings.png")
        // All three in one press, from the card at the top.
        compose.onNodeWithText("Try all 3 failed again").assertExists()
        compose.onNodeWithTag("try-all-again").performClick()
        assertEquals(listOf(failed), asked)
        // Or one at a time, from its own row; the one that is ready has no such button.
        compose.onAllNodesWithTag("try-again").onFirst().performScrollTo().performClick()
        assertEquals(listOf(failed[0]), asked.last())
        assertTrue(compose.onAllNodesWithTag("try-again").fetchSemanticsNodes().size in 1..3)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNothingStuckThereIsNoSuchButton() {
        compose.setContent {
            RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                RecordingsContent(Playlist(playlist.url, playlist.title, playlist.channel, listOf(ready, unfetched)), null, StatusActions(), {}, {}, {}, {}, { _, _ -> }, {}, {})
            } }
        }
        compose.onAllNodesWithTag("try-all-again").assertCountEquals(0)
        compose.onAllNodesWithTag("try-again").assertCountEquals(0)
    }
}
