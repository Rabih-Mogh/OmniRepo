package app.recitation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Timings
import app.recitation.core.WordTiming
import app.recitation.data.Track
import app.recitation.data.Verse
import app.recitation.data.Word
import app.recitation.ui.PlayChoices
import app.recitation.ui.ReaderContent
import app.recitation.ui.RecitationTheme
import app.recitation.ui.ToPlay
import app.recitation.ui.playChip
import app.recitation.ui.worthSaying
import app.recitation.ui.playSays
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What to play: a surah or some of its verses, a number of times, stopping at the surah's
 * end or going on. The sheet that chooses it, opened by holding the play button; what the
 * player's bar says of it; and the verses chosen, marked on the page. Drawn on the JVM,
 * with pictures saved to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlaySheetTest {
    @get:Rule
    val compose = createComposeRule()

    private fun verse(vararg words: String) = Verse(words.map { Word(it, "") }, "")

    private val fatihah = listOf(
        verse("بِسْمِ", "ٱللَّهِ", "ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ"),
        verse("ٱلْحَمْدُ", "لِلَّهِ", "رَبِّ", "ٱلْعَـٰلَمِينَ"),
        verse("ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ"),
        verse("مَـٰلِكِ", "يَوْمِ", "ٱلدِّينِ"),
        verse("إِيَّاكَ", "نَعْبُدُ", "وَإِيَّاكَ", "نَسْتَعِينُ"),
        verse("ٱهْدِنَا", "ٱلصِّرَٰطَ", "ٱلْمُسْتَقِيمَ"),
        verse("صِرَٰطَ", "ٱلَّذِينَ", "أَنْعَمْتَ", "عَلَيْهِمْ", "غَيْرِ", "ٱلْمَغْضُوبِ", "عَلَيْهِمْ", "وَلَا", "ٱلضَّآلِّينَ"),
    )

    private val track = Track("a", "سورة الفاتحة | Surah Al-Fatiha", 74, surah = 1, ready = true, clarity = 0.9f)

    /** Each word a second long. */
    private fun timings(verses: List<Verse>): Timings {
        var ms = 0
        return Timings(verses.map { verse -> verse.words.map { word -> WordTiming(ms, intArrayOf(word.arabic.length, ms)).also { ms += 1000 } } }, 0.9f)
    }

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theWholeSurahIsSaidSomeTimesAndStopsOrGoesOn() {
        var stop by mutableStateOf(false)
        var played: Pair<IntRange?, Int>? = null
        show("en-day-play-whole") {
            PlayChoices("Al-Fatihah", fatihah, at = 4, playing = ToPlay(null, 1, stop), passages = false, onStopAtEnd = { stop = it }, onPlay = { range, times -> played = range to times }, modifier = Modifier.padding(24.dp))
        }
        // As it stands: the whole surah, once, and on to the next. The button says what it will do.
        compose.onNodeWithTag("play-whole").assertIsSelected()
        compose.onNodeWithTag("play-times-1").assertIsSelected()
        compose.onNodeWithTag("play-stop-at-end").assertIsOff()
        compose.onNodeWithText("Play Al-Fatihah").assertIsDisplayed()
        // Three times: a bare 3 is said to a screen reader with what it counts.
        compose.onNodeWithContentDescription("3 times").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Play Al-Fatihah 3 times").assertIsDisplayed()
        // Stopping at the surah's end is the reader's standing wish: it is told at once, not when play is pressed.
        compose.onNodeWithTag("play-stop-at-end").performClick()
        compose.waitForIdle()
        assertTrue(stop)
        compose.onNodeWithTag("play-stop-at-end").assertIsOn()
        compose.onNodeWithText("Kept for every surah, until you turn it off").assertIsDisplayed()
        compose.onNodeWithText("Play Al-Fatihah 3 times, then stop").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/en-day-play-whole-three-stop.png")
        // Until stopped, there is no "then".
        compose.onNodeWithText("Until stopped").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Play Al-Fatihah until stopped").performClick()
        assertEquals(null to 0, played)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun someVersesAreChosenFromWhereTheRecitationIsAndByTheirWords() {
        var played: Pair<IntRange?, Int>? = null
        show("en-day-play-some-first") {
            PlayChoices("Al-Fatihah", fatihah, at = 4, playing = ToPlay(null, 1, false), passages = false, onStopAtEnd = {}, onPlay = { range, times -> played = range to times }, modifier = Modifier.padding(24.dp))
        }
        compose.onNodeWithTag("play-some").performClick()
        compose.waitForIdle()
        // Before any were chosen: the verse the recitation is at, by itself. Stopping at the surah's end is not asked: some verses stop anyway.
        compose.onNodeWithText("Only verse 5").assertIsSelected()
        compose.onNodeWithText("Play verse 5").assertIsDisplayed()
        compose.onAllNodesWithTag("play-stop-at-end").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        // Each end is told by the words its verse opens with.
        compose.onNodeWithTag("play-from-words", useUnmergedTree = true).assertTextEquals("إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ")
        // From there to the end, at one tap; a long verse's opening is cut short.
        compose.onNodeWithText("Verse 5 to the end").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("play-to-words", useUnmergedTree = true).assertTextEquals("صِرَٰطَ ٱلَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ …")
        compose.onNodeWithText("Play verses 5 – 7").assertIsDisplayed()
        // Or an end at a time: the start two verses earlier, the end one earlier.
        repeat(2) { compose.onAllNodesWithContentDescription("The one before")[0].performClick() }
        compose.onAllNodesWithContentDescription("The one before")[1].performClick()
        compose.onNodeWithContentDescription("3 times").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("play-from-words", useUnmergedTree = true).assertTextEquals("ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ")
        compose.onRoot().captureRoboImage("build/screens/en-day-play-some.png")
        compose.onNodeWithText("Play verses 3 – 6, 3 times").performClick()
        assertEquals(2..5 to 3, played)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theChoicesByNightInArabic() {
        show("ar-night-play-some") {
            PlayChoices("سورة الفاتحة", fatihah, at = 4, playing = ToPlay(2..4, 3, false), passages = false, onStopAtEnd = {}, onPlay = { _, _ -> }, modifier = Modifier.padding(24.dp))
        }
        compose.onNodeWithText("تشغيل الآيات ٣ – ٥، ٣ مرّات").assertIsDisplayed()
        compose.onNodeWithText("الآية ٥ فقط").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theWholeSurahByNightInArabic() {
        show("ar-night-play-whole") {
            PlayChoices("سورة الفاتحة", fatihah, at = 0, playing = ToPlay(null, 2, true), passages = false, onStopAtEnd = {}, onPlay = { _, _ -> }, modifier = Modifier.padding(24.dp))
        }
        // Twice has a word of its own in Arabic.
        compose.onNodeWithText("تشغيل سورة الفاتحة مرّتين ثم التوقّف").assertIsDisplayed()
        compose.onNodeWithText("التوقّف عند نهاية السورة").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whatWillBePlayedIsSaidInAFewWords() {
        val says = mutableListOf<String>()
        compose.setContent {
            RecitationTheme {
                says += playSays("Al-Fatihah", ToPlay(null, 1, true))
                says += playSays("Al-Fatihah", ToPlay(null, 2, false))
                says += playSays("Al-Fatihah", ToPlay(4..4, 0, false))
                says += playSays("Morning adhkar", ToPlay(1..3, 5, false), passages = true)
                // In the bar: nothing chosen, verses, verses said over (the second time of three), a verse on repeat, a whole surah said over.
                says += playChip(ToPlay(null, 1, false), 0)
                says += playChip(ToPlay(1..3, 1, false), 0)
                says += playChip(ToPlay(1..3, 3, false), 1)
                says += playChip(ToPlay(4..4, 0, false), 7)
                says += playChip(ToPlay(null, 3, true), 2)
                // However many times the player says it has been said, the bar never counts past the last.
                says += playChip(ToPlay(null, 3, true), 9)
                says += playChip(ToPlay(1..3, 1, false), 0, spoken = true)
            }
        }
        compose.waitForIdle()
        assertEquals(
            listOf(
                "Play Al-Fatihah, then stop", "Play Al-Fatihah 2 times", "Play verse 5 until stopped", "Play adhkar 2 – 4, 5 times",
                "Once", "2 – 4", "2 – 4 · 2 of 3", "Verse 5 · on repeat", "3 of 3", "3 of 3", "Verses 2 – 4",
            ),
            says.take(11),
        )
    }

    @Composable
    private fun Reader(
        range: IntRange = 0..6, repeats: Int = 1, said: Int = 0, playing: Boolean = false, hint: Boolean = false, stop: Boolean = false, followed: Boolean = true,
        onRange: (IntRange) -> Unit = {}, onRepeats: (Int) -> Unit = {}, onPlayPause: () -> Unit = {}, onHintSeen: () -> Unit = {},
    ) = ReaderContent(
        reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = false, playing = playing,
        position = { 12_500 }, duration = 29_000, onBack = {}, onMeanings = {}, onPlayPause = onPlayPause, onSeek = {},
        range = range, onRange = onRange, repeats = repeats, onRepeats = onRepeats, timesSaid = said, holdHint = hint, onHoldHintSeen = onHintSeen,
        stopAtEnd = stop, nextFollows = followed,
    )

    /** The mark on the play button that says which time through this is. */
    private val counted = SemanticsMatcher("has a count on the play button") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("play-count") == true }

    private fun page(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun holdingThePlayButtonOpensWhatToPlayAndTheBarSaysSoOnce() {
        var seen = 0
        var started = 0
        var range: IntRange? = null
        var repeats = -1
        page("en-day-reader-hold-hint") { Reader(hint = true, onHintSeen = { seen++ }, onPlayPause = { started++ }, onRange = { range = it }, onRepeats = { repeats = it }) }
        // Nothing chosen, and the playlist's next surah follows: the bar says it is the whole surah, on the chip that opens the choosing,
        // with no cross beside it. Nothing is marked on the page, and nothing counted on the button.
        compose.onNodeWithTag("play-chip").assertIsDisplayed()
        compose.onNodeWithContentDescription("What to play: Whole surah").assertIsDisplayed()
        compose.onNodeWithTag("play-chip-end").assertDoesNotExist()
        compose.onNodeWithText("Hold for verses and repeats").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithTag("verse-chosen").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(counted, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        // A tap on the button still only plays.
        compose.onNodeWithTag("play-button").performClick()
        assertEquals(1, started)
        // Held, it opens what to play, and the hint has done its work.
        compose.onNodeWithTag("play-button").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(1, seen)
        compose.onNodeWithText("Hold for verses and repeats").assertDoesNotExist()
        compose.onNodeWithText("What to play").assertIsDisplayed()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-reader-play-sheet.png")
        // The whole surah, twice: said from the sheet's button, which also starts the recitation.
        compose.onNodeWithContentDescription("2 times").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Play Al-Fatihah 2 times").performClick()
        compose.waitForIdle()
        assertEquals(0..6, range)
        assertEquals(2, repeats)
        assertEquals(2, started)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theHintGoesByItselfAndIsNotShownAgain() {
        var seen = 0
        page("en-day-reader-hold-hint-shown") { Reader(hint = true, onHintSeen = { seen++ }) }
        compose.onNodeWithTag("hold-hint").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(9_000)
        compose.waitForIdle()
        compose.onNodeWithTag("hold-hint").assertDoesNotExist()
        assertEquals(1, seen)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theBarSaysWhatIsBeingPlayedAndTheVersesChosenAreMarked() {
        var range by mutableStateOf(2..4)
        var repeats by mutableIntStateOf(3)
        page("en-day-reader-playing-some") { Reader(range = range, repeats = repeats, said = 1, playing = true, onRange = { range = it }, onRepeats = { repeats = it }) }
        // Verses 3 to 5, the second time of three: in the bar and, in short, on the button. The three verses are marked on the page.
        compose.onNodeWithContentDescription("What to play: Verses 3 – 5 · 2 of 3").assertIsDisplayed()
        // Which surah it is stands on the player itself, which stays when the top bar has slid away: inside the player, over
        // its time line, and the player is no taller for it.
        compose.onNodeWithTag("surah-title").assertIsNotDisplayed()
        val name = compose.onNodeWithTag("playing-name", useUnmergedTree = true).assertIsDisplayed().assertContentDescriptionEquals("1 · الفاتحة · Al-Fatihah").fetchSemanticsNode().boundsInRoot
        val player = compose.onNodeWithTag("player", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val times = compose.onNodeWithTag("play-times", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        with(compose.density) { assertEquals(72f, player.height.toDp().value, 0.6f) }
        // (The calligraphy's own line is taller than its letters and reaches past its row, so it is the name's middle that is asked about.)
        assertTrue("the name is inside the player, over the times", name.center.y > player.top && name.center.y < times.top)
        // And it is the only place the name is: nothing lies over the page.
        assertEquals(1, compose.onAllNodesWithTag("playing-name", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("play-count:2/3", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(3, compose.onAllNodesWithTag("verse-chosen").fetchSemanticsNodes().size)
        // The cross beside it goes back to the whole surah, once.
        compose.onNodeWithContentDescription("Back to the whole of it, once").performClick()
        compose.waitForIdle()
        assertEquals(0..6, range)
        assertEquals(1, repeats)
        // The chip stays, saying the whole surah again; the cross has gone.
        compose.onNodeWithTag("play-chip").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to the whole of it, once").assertDoesNotExist()
        assertTrue(compose.onAllNodesWithTag("verse-chosen").fetchSemanticsNodes().isEmpty())
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theBarSaysOnceOnlyWhereTheRecitationStopsAfterTheSurah() {
        var stop by mutableStateOf(false)
        var followed by mutableStateOf(true)
        page("en-day-reader-goes-on") { Reader(playing = true, stop = stop, followed = followed) }
        // The whole surah, once, and the playlist's next surah after it: "Once" would be said of a recitation that goes on.
        // The chip says only that it is the whole surah.
        compose.onNodeWithContentDescription("What to play: Whole surah").assertIsDisplayed()
        compose.onNodeWithText("Once").assertDoesNotExist()
        // It is to stop when the surah ends: said once, and the bar says so.
        stop = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("What to play: Once").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-once.png")
        // Not asked to stop, and no recording after it in the playlist: it is said once all the same.
        stop = false
        followed = false
        compose.waitForIdle()
        compose.onNodeWithContentDescription("What to play: Once").assertIsDisplayed()
        // With nothing chosen, what to play is still chosen by holding the play button as well.
        followed = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("What to play: Once").assertDoesNotExist()
        compose.onNodeWithContentDescription("What to play: Whole surah").assertIsDisplayed()
        compose.onNodeWithTag("play-button").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("What to play").assertIsDisplayed()
        // The rule by itself: verses chosen, or more times than one, are always said.
        assertEquals(
            listOf(false, true, true, true, true),
            listOf(ToPlay(null, 1, false).worthSaying(true), ToPlay(null, 1, true).worthSaying(true), ToPlay(null, 1, false).worthSaying(false), ToPlay(2..4, 1, false).worthSaying(true), ToPlay(null, 3, false).worthSaying(true)),
        )
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theBarByNightInArabic() {
        page("ar-night-reader-playing-some") { Reader(range = 2..4, repeats = 0, playing = true) }
        compose.onNodeWithContentDescription("خيارات التشغيل: الآيات ٣ – ٥ · تكرار").assertIsDisplayed()
        compose.onNodeWithTag("play-count:∞", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("playing-name", useUnmergedTree = true).assertIsDisplayed()
    }
}
