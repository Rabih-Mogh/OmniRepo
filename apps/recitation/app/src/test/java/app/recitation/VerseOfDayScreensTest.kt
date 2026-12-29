package app.recitation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.SURAHS
import app.recitation.core.surahOf
import app.recitation.data.Appearance
import app.recitation.data.Kind
import app.recitation.data.Pack
import app.recitation.data.Script
import app.recitation.data.Verse
import app.recitation.data.Word
import app.recitation.ui.Choosing
import app.recitation.ui.ExplanationContent
import app.recitation.ui.Explaining
import app.recitation.ui.HomeContent
import app.recitation.ui.LocalChoosing
import app.recitation.ui.MenuContent
import app.recitation.ui.RecitationTheme
import app.recitation.ui.StatusActions
import app.recitation.ui.VerseOfTheDay
import app.recitation.ui.shortName
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The verse of the day in the first screen's menu, and the row on the page of explanations
 * that reads one explainer alone and sets the size of what they say: drawn on the JVM, in
 * English and Arabic, by day and by night, with a picture of each in app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerseOfDayScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: android.content.Context get() = androidx.test.core.app.ApplicationProvider.getApplicationContext()

    /** Ash-Sharh 94:5, as the Madinah mushaf writes it. */
    private val ease = Verse(
        listOf(Word("فَإِنَّ", "So indeed", "فَإِنَّ"), Word("مَعَ", "with", "مَعَ"), Word("ٱلْعُسْرِ", "the hardship", "ٱلۡعُسۡرِ"), Word("يُسْرًا", "(is) ease", "يُسۡرًا")),
        "For indeed, with hardship [will be] ease.",
    )
    private val sharh = surahOf(94)!!

    private val chosen = mapOf(Kind.SCRIPT to Pack.of(Script.MADINAH), Kind.MEANINGS to Pack.ENGLISH, Kind.TRANSLATION to Pack.SAHEEH, Kind.EXEGESIS to null)

    /** The first screen with its menu open and the verse of the day in it. */
    private fun menu(picture: String, opened: Boolean = false, onOpen: () -> Unit = {}, onListen: (() -> Unit)? = {}, onExplain: () -> Unit = {}) {
        compose.setContent {
            RecitationTheme {
                CompositionLocalProvider(LocalChoosing provides Choosing(chosen) {}) {
                    HomeContent(0, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, menu = {
                        MenuContent(Appearance.AUTO, {}, verse = { VerseOfTheDay(sharh, 5, ease, opened, onOpen, onListen, onExplain) }) { Text("Version 1.170") }
                    })
                }
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.menu)).performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theMenuHasTheVerseOfTheDayUnderTheAppsOpeningLine() {
        var opened = 0
        var listened = 0
        var explained = 0
        menu("en-night-menu-verse", onOpen = { opened++ }, onListen = { listened++ }, onExplain = { explained++ })
        // Its heading, its words, its translation, and where it is from.
        compose.onNodeWithText("Verse of the day").assertIsDisplayed()
        compose.onNodeWithTag("verse-of-day-words", useUnmergedTree = true).assertTextEquals("فَإِنَّ مَعَ ٱلۡعُسۡرِ يُسۡرًا")
        compose.onNodeWithText("For indeed, with hardship [will be] ease.").assertIsDisplayed()
        compose.onNodeWithTag("verse-of-day-place", useUnmergedTree = true).assertTextEquals("${sharh.latin} 94:5")
        // It stands over what the menu had: the opening line above it, how the app looks under it.
        val line = compose.onNodeWithText("Read the Quran word by word, and follow a recitation as you listen.").fetchSemanticsNode().boundsInRoot
        val verse = compose.onNodeWithTag("verse-of-day").fetchSemanticsNode().boundsInRoot
        val looks = compose.onNodeWithText("Appearance").fetchSemanticsNode().boundsInRoot
        assertTrue("line $line, verse $verse, appearance $looks", line.bottom <= verse.top && verse.bottom <= looks.top)
        // Nothing is marked before it has been done.
        compose.onNodeWithTag("verse-of-day-opened").assertDoesNotExist()
        // The three things to do with it: open it in its surah, recite on from it, read its explanation.
        compose.onNodeWithTag("verse-of-day-words", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Recite on from this verse").performClick()
        compose.onNodeWithContentDescription("Read its explanation").performClick()
        assertEquals(listOf(1, 1, 1), listOf(opened, listened, explained))
        // The rest of the menu is still there under it.
        compose.onNodeWithText("Version 1.170").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun onceItHasBeenOpenedTodayAGildedTickStandsByItsHeading() {
        menu("en-day-menu-verse-opened", opened = true, onListen = null)
        compose.onNodeWithTag("verse-of-day-opened", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Opened today").assertExists()
        // With no recitation of its surah on the phone there is nothing to play.
        compose.onNodeWithTag("verse-of-day-listen").assertDoesNotExist()
        compose.onNodeWithTag("verse-of-day-explain").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w360dp-h740dp-night-420dpi")
    fun inArabicTheSurahsNameIsItsCalligraphyAndTheVersesNumberStandsByIt() {
        menu("ar-night-menu-verse", opened = true)
        compose.onNodeWithText("آية اليوم").assertIsDisplayed()
        compose.onNodeWithTag("verse-of-day-words", useUnmergedTree = true).assertIsDisplayed()
        // No Latin name and no 94:5 where the calligraphy is read.
        val place = compose.onNodeWithTag("verse-of-day-place", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { it.text }
        assertTrue(place, sharh.latin !in place && "94" !in place)
        compose.onNodeWithTag("verse-of-day-listen").assertIsDisplayed()
    }

    private val ibnKathir = Pack(Kind.EXEGESIS, "169", "Ibn Kathir (Abridged)", "english", "Hafiz Ibn Kathir")
    private val maarif = Pack(Kind.EXEGESIS, "168", "Ma'arif al-Qur'an", "english", "Mufti Muhammad Shafi")
    private val saadi = Pack(Kind.EXEGESIS, "91", "تفسير السعدي", "arabic", "السعدي", rtl = true)

    private fun verse(translation: String, vararg words: String) = Verse(words.map { Word(it, "") }, translation)

    private val fatihah = listOf(
        verse("In the name of Allah, the Entirely Merciful, the Especially Merciful.", "بِسْمِ", "ٱللَّهِ", "ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ"),
        verse("[All] praise is [due] to Allah, Lord of the worlds -", "ٱلْحَمْدُ", "لِلَّهِ", "رَبِّ", "ٱلْعَـٰلَمِينَ"),
    )
    private val says = mapOf(
        ibnKathir to listOf("<p>What Ibn Kathir says of the first verse, which is a sentence or two and no more than that.</p>", "<p>What Ibn Kathir says of the second.</p>"),
        maarif to listOf("<p>What the Ma'arif says of the first verse.</p>", "<p>What the Ma'arif says of the second.</p>"),
        saadi to listOf("<p>أي: أبتدئ بكل اسم لله تعالى.</p>", "<p>الحمد هو الثناء على الله بصفات الكمال.</p>"),
    )

    private fun explanations(picture: String, explainers: List<Pack>, content: @Composable (List<Pack>) -> Unit = { Explanations(it) }) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content(explainers) } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    @Composable
    private fun Explanations(explainers: List<Pack>, scale: Float = 1f, onScale: (Float) -> Unit = {}) = ExplanationContent(
        SURAHS[0], fatihah, 1, explainers, state = { Explaining.Here(says.getValue(it)) }, onBack = {}, onAdd = {}, onRetry = {}, onOpen = {}, scale = scale, onScale = onScale,
    )

    private val isChosen = SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
    private val isNotChosen = SemanticsMatcher.expectValue(SemanticsProperties.Selected, false)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun oneExplainerIsReadAloneFromTheRowUnderTheBar() {
        explanations("en-day-explanation-chips", listOf(ibnKathir, maarif, saadi))
        // A chip for all of them, with how many, and one for each by its name without what is in brackets after it.
        assertEquals("Ibn Kathir", shortName(ibnKathir))
        compose.onNodeWithTag("explanation-chip-all").assertTextEquals("All 3").assert(isChosen)
        compose.onNodeWithTag("explanation-chip-${ibnKathir.key}").assertTextEquals("Ibn Kathir").assert(isNotChosen)
        compose.onNodeWithTag("explanation-chip-${saadi.key}").assertTextEquals("تفسير السعدي")
        // To begin with every explainer stands under each verse.
        compose.onNodeWithText("What Ibn Kathir says of the first verse", substring = true).assertIsDisplayed()
        compose.onNodeWithText("What the Ma'arif says of the first verse.").assertIsDisplayed()
        compose.onNodeWithText("أي: أبتدئ بكل اسم لله تعالى.").assertIsDisplayed()
        // One chosen: only its words are under the verses, both of which now fit on the page.
        compose.onNodeWithTag("explanation-chip-${maarif.key}").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-explanation-one-chosen.png")
        compose.onNodeWithTag("explanation-chip-${maarif.key}").assert(isChosen)
        compose.onNodeWithTag("explanation-chip-all").assert(isNotChosen)
        compose.onNodeWithText("What the Ma'arif says of the first verse.").assertIsDisplayed()
        compose.onNodeWithText("What the Ma'arif says of the second.").assertIsDisplayed()
        compose.onNodeWithText("What Ibn Kathir says of the first verse", substring = true).assertDoesNotExist()
        compose.onNodeWithText("أي: أبتدئ بكل اسم لله تعالى.").assertDoesNotExist()
        compose.onAllNodesWithTag("explanation-said").assertCountEquals(2)
        // And all of them again.
        compose.onNodeWithTag("explanation-chip-all").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("What Ibn Kathir says of the first verse", substring = true).assertIsDisplayed()
        compose.onNodeWithText("أي: أبتدئ بكل اسم لله تعالى.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withOneExplainerTheRowNamesItAndWithNoneThereIsNoRow() {
        explanations("en-day-explanation-one-explainer", listOf(ibnKathir))
        compose.onNodeWithTag("explanation-one").assertTextEquals("Ibn Kathir (Abridged)")
        compose.onNodeWithTag("explanation-chip-all").assertDoesNotExist()
        compose.onNodeWithTag("explanation-size").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNoExplainerChosenThereIsNoRow() {
        explanations("en-day-explanation-no-row", emptyList())
        compose.onNodeWithTag("explanation-whose").assertDoesNotExist()
        compose.onNodeWithTag("explanation-add").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theExplanationsAreWrittenLargerOrSmallerFromTheLettersAtTheRowsEnd() {
        var scale by mutableFloatStateOf(1f)
        var asked by mutableStateOf(listOf<Float>())
        explanations("en-day-explanation-size-usual", listOf(ibnKathir, saadi)) { Explanations(it, scale) { asked = asked + it; scale = it } }
        fun firstText() = compose.onAllNodesWithTag("explanation-start").onFirst().fetchSemanticsNode().boundsInRoot.height
        fun verse() = compose.onAllNodesWithTag("explanation-verse").onFirst().fetchSemanticsNode().boundsInRoot.height
        val usual = firstText()
        val card = verse()
        compose.onNodeWithContentDescription("Text size of the explanations").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("100%").assertIsDisplayed()
        repeat(4) { compose.onNodeWithContentDescription("Larger").performClick() }
        compose.waitForIdle()
        compose.onNodeWithText("140%").assertIsDisplayed()
        compose.onAllNodes(isRoot()).onFirst().captureRoboImage("build/screens/en-day-explanation-size-larger.png")
        assertEquals(4, asked.size)
        assertEquals(1.4f, scale, 0.001f)
        // What the explainers say is larger; the verse over it is as it was.
        assertTrue("usual $usual, now ${firstText()}", firstText() > usual * 1.3f)
        assertEquals(card, verse(), 0.5f)
        compose.onNodeWithContentDescription("Smaller").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("130%").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w360dp-h740dp-night-420dpi")
    fun inArabicTheRowRunsFromTheRight() {
        explanations("ar-night-explanation-chips", listOf(saadi, ibnKathir)) { Explanations(it, scale = 1.2f) }
        compose.onNodeWithTag("explanation-chip-all").assertTextEquals(context.getString(R.string.explanation_everyone, 2))
        val all = compose.onNodeWithTag("explanation-chip-all").fetchSemanticsNode().boundsInRoot
        val first = compose.onNodeWithTag("explanation-chip-${saadi.key}").fetchSemanticsNode().boundsInRoot
        val size = compose.onNodeWithTag("explanation-size").fetchSemanticsNode().boundsInRoot
        assertTrue("all $all, first $first, size $size", all.left > first.right && size.right < first.left)
        compose.onAllNodesWithText("تفسير السعدي").assertCountEquals(3)
    }
}
