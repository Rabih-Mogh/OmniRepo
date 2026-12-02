package app.recitation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.MORNING_ADHKAR
import app.recitation.core.Repeat
import app.recitation.core.Timings
import app.recitation.core.WordTiming
import app.recitation.core.surahOf
import app.recitation.data.QuranStore
import app.recitation.data.Script
import app.recitation.data.Track
import app.recitation.data.Verse
import app.recitation.ui.ADHKAR_TAB
import app.recitation.ui.AdhkarTab
import app.recitation.ui.HomeContent
import app.recitation.ui.ReaderContent
import app.recitation.ui.RecitationTheme
import app.recitation.ui.StatusActions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The morning adhkar: read and listened along with as a surah is, from the text that comes with the app. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdhkarTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: android.content.Context get() = ApplicationProvider.getApplicationContext()

    private fun adhkar(): List<Verse> = runBlocking { QuranStore(context, "http://nowhere.invalid").surah(MORNING_ADHKAR) }

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    /** Each word a second long from [fromMs], its letters reached evenly through it. */
    private fun words(verse: Verse, fromMs: Int) = verse.words.mapIndexed { i, word ->
        val n = word.arabic.length
        val ms = fromMs + i * 1000
        WordTiming(ms, intArrayOf(n / 3, ms, 2 * n / 3, ms + 330, n, ms + 660))
    }

    @Test
    fun theAdhkarComeWithTheAppAndNeedNoConnection() {
        val store = QuranStore(context, "http://nowhere.invalid")
        assertTrue(store.has(MORNING_ADHKAR) && store.onPhone(MORNING_ADHKAR))
        val all = adhkar()
        assertEquals(surahOf(MORNING_ADHKAR)!!.verses, all.size)
        // Ayat al-Kursi, with the words it is begun with.
        assertEquals("أَعُوذُ", all[1].words[0].arabic)
        assertTrue(all[1].words[1].arabic.startsWith("بِٱل"))
        // In place of a translation: how many times it is said, and where it is reported.
        assertTrue(all.all { it.words.isNotEmpty() && it.translation.isNotEmpty() })
        assertTrue(all[2].translation.startsWith("ثَلَاثُ"))
    }

    @Test
    fun aRecordingsVersesAreTheAdhkarItSaysInItsOwnOrder() {
        val all = adhkar()
        // This recording says the sixth dhikr, then the third; the third twice.
        val timings = Timings(listOf(words(all[5], 0), words(all[2], 60_000)), 0.95f, repeats = listOf(Repeat(all[5].words.size, words(all[2], 90_000))), order = intArrayOf(5, 2))
        val reading = Reading(MORNING_ADHKAR, all, Track("a", "أذكار الصباح", 1200, surah = MORNING_ADHKAR, ready = true, clarity = 0.95f), timings, Script.AMIRI)
        assertEquals(listOf(all[5], all[2]), reading.verses)
        assertEquals(all, reading.whole)
        // No rules of tajweed are marked on them: those are worked out for the Quran's script.
        assertTrue(reading.rules.all { verse -> verse.all { it.isEmpty() } })
        // Before the recording has been heard to the end nothing says its order: all of them, as in the book.
        assertEquals(all, Reading(MORNING_ADHKAR, all, null, Timings(emptyList(), 1f, heardMs = 0)).verses)
        assertEquals(all, Reading(MORNING_ADHKAR, all).verses)
    }

    private val recordings = listOf(
        Track("a", "أذكار الصباح بصوت مشاري العفاسي", 1265, surah = MORNING_ADHKAR, ready = true, clarity = 0.96f),
        Track("b", "أذكار الصباح", 1233, surah = MORNING_ADHKAR, ready = true, clarity = 0f),
    )

    @Composable
    private fun Home(tab: Int, onTab: (Int) -> Unit = {}, adhkar: @Composable (Modifier) -> Unit = {}) =
        HomeContent(tab, onTab, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, adhkar = adhkar)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theAdhkarHaveAPageOfTheirOwn() {
        var read = false
        var added = false
        var opened: Track? = null
        show("en-day-adhkar-page") {
            Home(ADHKAR_TAB) { modifier ->
                AdhkarTab(recordings, null, StatusActions(), onRead = { read = true }, onAdd = { added = true }, onOpen = { opened = it }, onGet = {}, onCancel = {}, onForget = {}, onListenAgain = {}, modifier = modifier)
            }
        }
        compose.onNodeWithText("Morning Adhkar · 26 adhkar").assertIsDisplayed()
        // They are read from here, and a video of them is added from here.
        compose.onNodeWithText("Read").performClick()
        compose.onNodeWithText("Add a video").performClick()
        assertTrue(read && added)
        // Their recordings are here, not among the Quran's playlists: each opens as a recording does.
        compose.onNodeWithText("أذكار الصباح بصوت مشاري العفاسي").performClick()
        assertEquals("a", opened?.id)
        // One in which none of them was found says so.
        compose.onNodeWithText("None of the adhkar were found in it.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theAdhkarsPageInArabicByNight() {
        show("ar-night-adhkar-page") {
            Home(ADHKAR_TAB) { modifier ->
                AdhkarTab(emptyList(), null, StatusActions(), onRead = {}, onAdd = {}, onOpen = {}, onGet = {}, onCancel = {}, onForget = {}, onListenAgain = {}, modifier = modifier)
            }
        }
        compose.onNodeWithText("إضافة مقطع").assertIsDisplayed()
        compose.onNodeWithText("الأذكار").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theQuransPageIsItsSurahsOrItsPlaylistsAndTheAdhkarAreNotAmongItsSurahs() {
        var tab = 0
        show("en-day-quran-views") { Home(0, onTab = { tab = it }) }
        // The surahs begin at Al-Fatihah: the adhkar are on their own page.
        compose.onNodeWithText("Al-Fatihah").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("Morning Adhkar").fetchSemanticsNodes().size)
        // Its playlists are one press away, at its top; and the adhkar have a tab.
        compose.onNodeWithText("Playlists").performClick()
        assertEquals(1, tab)
        compose.onNodeWithText("Adhkar").performClick()
        assertEquals(ADHKAR_TAB, tab)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theAdhkarAreReadAsTheBookHasThemUntilARecordingSaysOtherwise() {
        show("en-day-adhkar-read") {
            ReaderContent(
                reading = Reading(MORNING_ADHKAR, adhkar(), script = Script.AMIRI), showMeanings = false, playing = false,
                position = { 0 }, duration = 0, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        // Their own name and length, with nothing of a surah's: no "surah", no number, no place of revelation, no basmala.
        compose.onNodeWithText("Morning Adhkar · The remembrances said in the morning").assertIsDisplayed()
        compose.onNodeWithText("26 adhkar").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun aRecordingOfTheAdhkarLightsTheWordBeingSaid() {
        val all = adhkar()
        val timings = Timings(listOf(words(all[2], 0), words(all[16], 60_000)), 0.95f, repeats = listOf(Repeat(0, words(all[2], 20_000))), order = intArrayOf(2, 16))
        val track = Track("a", "أذكار الصباح", 1200, surah = MORNING_ADHKAR, ready = true, clarity = 0.95f)
        show("ar-night-adhkar-playing") {
            ReaderContent(
                reading = Reading(MORNING_ADHKAR, all, track, timings, Script.AMIRI), showMeanings = false, playing = true,
                position = { 22_500 }, duration = 1_200_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        // Under their own name, with no "surah" before it.
        compose.onAllNodesWithContentDescription("أذكار الصباح").onFirst().assertExists()
    }
}
