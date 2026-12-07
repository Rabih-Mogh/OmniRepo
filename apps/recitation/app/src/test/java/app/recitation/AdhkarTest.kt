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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.MORNING_ADHKAR
import app.recitation.core.SurahMatcher
import app.recitation.core.surahOf
import app.recitation.data.Library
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

/** The morning adhkar: read from the text that comes with the app, each with how many times it is said; no recording goes with them. */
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
        // And each by itself, for the page: a dhikr has a count and a source where a verse has a number.
        assertEquals(3, all[2].count)
        assertTrue(all[2].times.startsWith("ثَلَاثُ") && all[2].source.isNotEmpty())
        assertTrue(all.all { it.count >= 1 })
    }

    @Test
    fun thePageIsTheAdhkarAsTheBookHasThemWithNoRulesOfTajweedMarked() {
        val all = adhkar()
        val read = Reading(MORNING_ADHKAR, all)
        assertEquals(all, read.verses)
        // No rules of tajweed are marked on them: those are worked out for the Quran's script.
        assertTrue(read.rules.all { verse -> verse.all { it.isEmpty() } })
    }

    @Test
    fun aRecordingIsNotTakenForTheAdhkarAndOneAnEarlierVersionKeptForThemIsLetGoOf() {
        // By its title a recording of the adhkar is no surah, whichever surahs it names; nor is it the adhkar's.
        assertEquals(null, SurahMatcher.match("أذكار الصباح بصوت مشاري العفاسي"))
        assertEquals(null, SurahMatcher.match("أذكار الصباح كاملة - آية الكرسي وسورة الإخلاص"))
        // What 1.107 and earlier kept: a recording lined up with the adhkar, ready to play, beside one of a surah.
        val kept = """[{"url":"u","title":"t","channel":"c","tracks":[
            {"id":"a","title":"أذكار الصباح","seconds":1200,"surah":$MORNING_ADHKAR,"wanted":true,"ready":true,"clarity":0.9,"error":null,"playable":true},
            {"id":"b","title":"سورة الفاتحة","seconds":70,"surah":1,"wanted":true,"ready":true,"clarity":0.9,"error":null,"playable":true}]}]"""
        val gone = ArrayList<String>()
        val tracks = Library.read(kept, gone::add).single().tracks
        // It is a recording the app can't name now, not wanted and not to be played; its files are deleted. The surah's is as it was.
        assertEquals(listOf(0, 1), tracks.map { it.surah })
        assertTrue(!tracks[0].wanted && !tracks[0].ready && !tracks[0].canPlay)
        assertTrue(tracks[1].wanted && tracks[1].ready && tracks[1].canPlay)
        assertEquals(listOf("a"), gone)
    }

    @Composable
    private fun Home(tab: Int, onTab: (Int) -> Unit = {}, adhkar: @Composable (Modifier) -> Unit = {}) =
        HomeContent(tab, onTab, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, adhkar = adhkar)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theAdhkarHaveAPageOfTheirOwnToReadThemFrom() {
        var read = false
        var opened = 0
        val all = adhkar()
        show("en-day-adhkar-page") { Home(ADHKAR_TAB) { modifier -> AdhkarTab(onRead = { read = true }, modifier = modifier, adhkar = all, onOpen = { opened = it }) } }
        compose.onNodeWithText("Morning Adhkar · 26 adhkar").assertIsDisplayed()
        compose.onNodeWithText("Read").performClick()
        assertTrue(read)
        // Under that are the adhkar themselves, each by how it begins, under how many times it is said: a press opens the page at it.
        compose.onNodeWithTag("dhikr-0").assertIsDisplayed()
        compose.onNodeWithTag("dhikr-2").performClick()
        assertEquals(3, opened)
        // No video is added for them, and no recording is listed with them.
        assertEquals(0, compose.onAllNodesWithText("Add a video").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Recordings").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theAdhkarsPageInArabicByNight() {
        show("ar-night-adhkar-page") { Home(ADHKAR_TAB) { modifier -> AdhkarTab(onRead = {}, modifier = modifier) } }
        compose.onNodeWithText("قراءة").assertIsDisplayed()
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
        // The page's two lists are on one track at its top; what was saved is not a third of them: it has a tab of its own.
        compose.onNodeWithTag("quran-view-0").assertIsDisplayed()
        compose.onNodeWithTag("quran-view-1").assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("quran-view-2")).fetchSemanticsNodes().size)
        compose.onNodeWithText("Saved").performClick()
        assertEquals(app.recitation.ui.SAVED_TAB, tab)
        // The tab showing has its icon in a pill: one of the five, and it is the Quran's, at the side reading starts from.
        val chosen = compose.onNodeWithTag("tab-chosen", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("pill at $chosen in $root", chosen.right < root.width / 5 && chosen.width > 0f)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theAdhkarAreReadAsTheBookHasThem() {
        show("en-day-adhkar-read") {
            ReaderContent(
                reading = Reading(MORNING_ADHKAR, adhkar(), script = Script.AMIRI), showMeanings = false, playing = false,
                position = { 0 }, duration = 0, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        // Their own name and length, with nothing of a surah's: no "surah", no number, no place of revelation, no basmala.
        compose.onNodeWithText("Morning Adhkar · The remembrances said in the morning").assertIsDisplayed()
        compose.onNodeWithText("26 adhkar").assertIsDisplayed()
        // Nor are they numbered as verses are: each has, where a verse has its number, how many times it is said.
        assertEquals(0, compose.onAllNodesWithContentDescription("Verse 1").fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("dhikr-count"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }
}
