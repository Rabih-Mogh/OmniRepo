package app.recitation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Drill
import app.recitation.core.Rule
import app.recitation.core.SURAHS
import app.recitation.core.Timings
import app.recitation.core.Topic
import app.recitation.core.Went
import app.recitation.core.WordRecited
import app.recitation.core.WordTiming
import app.recitation.data.Track
import app.recitation.data.Verse
import app.recitation.data.Word
import app.recitation.ui.DrillGuide
import app.recitation.ui.DrillVerdict
import app.recitation.ui.LessonContent
import app.recitation.ui.PAUSE_SIGNS
import app.recitation.ui.ReaderContent
import app.recitation.ui.RecitationTheme
import app.recitation.ui.ReciteContent
import app.recitation.ui.Reciting
import app.recitation.ui.TajweedRules
import app.recitation.ui.WrongVerdict
import app.recitation.ui.lessonOf
import app.recitation.ui.pauseSign
import app.recitation.ui.pauseSigns
import app.recitation.ui.withoutPauseSigns
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule as JRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What a learner is shown and asked: every lesson opens with what its rule is and how to
 * tell it without colours, a practice verse is said wrong on purpose and then right, the
 * reciter can be heard after a verse as well as before it; and what the page shows of the
 * mushaf's own signs: those for stopping written where they can be read, each explained,
 * and its colours those of a mushaf, whatever a recording's waits.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PracticeAndSignsTest {
    @get:JRule
    val compose = createComposeRule()

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent { RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    /** 2:5 as Quran.com sends it: each word in the Uthmani spelling and as the Madinah mushaf's text has it, its sign for stopping on the word. */
    private val guided = listOf(
        Verse(
            listOf(
                Word("أُو۟لَـٰٓئِكَ", "", madinah = "أُوْلَٰٓئِكَ"), Word("عَلَىٰ", ""), Word("هُدًۭى", "", madinah = "هُدٗى"), Word("مِّن", ""),
                Word("رَّبِّهِمْ ۖ", "", madinah = "رَّبِّهِمۡۖ"), Word("وَأُو۟لَـٰٓئِكَ", "", madinah = "وَأُوْلَٰٓئِكَ"), Word("هُمُ", ""), Word("ٱلْمُفْلِحُونَ", "", madinah = "ٱلۡمُفۡلِحُونَ"),
            ),
            "",
        ),
    )

    @Test
    fun aWordsSignsForStoppingAreToldFromItsLetters() {
        assertEquals("ۖ", pauseSigns("رَّبِّهِمْ ۖ"))
        assertEquals("رَّبِّهِمْ", withoutPauseSigns("رَّبِّهِمْ ۖ"))
        assertEquals("رَّبِّهِمۡ", withoutPauseSigns("رَّبِّهِمۡۖ"))
        assertEquals("", pauseSigns("هُدًۭى"))
        assertEquals("هُدًۭى", withoutPauseSigns("هُدًۭى"))
        // Every one of them has its name and what it says.
        for (sign in PAUSE_SIGNS) assertNotNull(sign.toString(), pauseSign(sign))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aSignForStoppingIsWrittenAfterItsWordAndSaysWhatItMeans() {
        show("en-day-pause-signs") {
            ReaderContent(reading = Reading(2, guided), showMeanings = false, playing = false, position = { 0 }, duration = 0, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {})
        }
        compose.onAllNodesWithTag("pause-sign", useUnmergedTree = true).onFirst().assertExists()
        compose.onNode(hasContentDescription("الوصل أولى", substring = true), useUnmergedTree = true).assertExists()
        // In proportion with the words: about the size the mushaf's font draws it beside letters of 27sp, not half as large again.
        val drawn = ArrayList<TextLayoutResult>()
        compose.onAllNodesWithTag("pause-sign", useUnmergedTree = true).onFirst().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(drawn)
        val size = drawn.single().layoutInput.style.fontSize.value
        assertTrue("the sign is written at ${size}sp", size in 27f..27f * 1.25f)
    }

    @Test
    fun thePagesColoursAreAMushafsWhateverTheRecordingsWaits() {
        // The reciter waits two seconds after «مِّن»: the page still has its nun merged into the ر after it.
        var ms = 0
        val timings = Timings(guided.map { verse -> verse.words.mapIndexed { w, word -> WordTiming(ms, intArrayOf(word.arabic.length, ms)).also { ms += if (w == 3) 2_600 else 600 } } }, 0.9f)
        val track = Track("a", "سورة البقرة", 74, surah = 2, ready = true, clarity = 0.9f)
        val plain = Reading(2, guided).rules
        val recorded = Reading(2, guided, track, timings).rules
        assertEquals(plain, recorded)
        assertTrue(plain[0][3].any { it.rule == Rule.IDGHAM_BILA_GHUNNAH })
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theRulesPageExplainsTheSignsOfTheMushaf() {
        show("en-day-rules-top") { TajweedRules() }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Signs for stopping"))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-mushaf-signs.png")
        compose.onNodeWithText("Signs for stopping").assertIsDisplayed()
        compose.onNodeWithText("You may stop, but going on is better.").assertExists()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Other signs of the mushaf"))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-mushaf-signs-other.png")
        compose.onNodeWithText("A verse of prostration", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1400dp-420dpi")
    fun everyLessonOpensWithWhatItIsAndHowToTellItWithoutColours() {
        for (topic in Topic.entries) {
            val lesson = lessonOf(topic, if (topic == Topic.LETTERS) "قك" else "")
            assertNotNull("$topic", lesson.what)
            if (topic != Topic.LETTERS) assertNotNull("$topic", lesson.spot)
        }
        show("en-day-lesson-what") { LessonContent(Topic.IQLAB, "", emptyList(), learned = false, onHear = {}, onPractise = {}, onBack = {}) }
        // The first step is what it is; the next, how to spot it.
        compose.onNodeWithTag("lesson-what").assertIsDisplayed()
        compose.onNodeWithTag("lesson-next").performClick()
        compose.onNodeWithText("How to spot it without colours").assertIsDisplayed()
        compose.onNodeWithTag("lesson-spot").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h1400dp-420dpi")
    fun inArabicTooALessonOpensWithWhatItIs() {
        show("ar-day-lesson-what") { LessonContent(Topic.IDGHAM, "", emptyList(), learned = false, onHear = {}, onPractise = {}, onBack = {}) }
        compose.onNodeWithTag("lesson-what").assertIsDisplayed()
        compose.onNodeWithTag("lesson-next").performClick()
        compose.onNodeWithText("كيف تعرفه في المصحف بلا ألوان").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPracticeVerseIsFirstSaidWrongOnPurposeAndTheRulesStripIsFoldedAway() {
        show("en-day-drill-go-wrong") { Column(Modifier.padding(16.dp)) { DrillGuide(Topic.IKHFA, "", MaterialTheme.colorScheme.primary, go = 1) } }
        compose.onNodeWithTag("go-wrong").assertIsDisplayed()
        compose.onNodeWithText("Say the coloured ن plainly", substring = true).assertIsDisplayed()
        compose.onNodeWithText("This go isn't counted or kept.", substring = true).assertIsDisplayed()
        // The rule laid out in time is the lesson's: here it is a tap away.
        compose.onNodeWithTag("strip").assertDoesNotExist()
        compose.onNodeWithTag("drill-remind").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("strip").assertExists()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thenItIsSaidRight() {
        show("en-day-drill-go-right") { Column(Modifier.padding(16.dp)) { DrillGuide(Topic.IKHFA, "", MaterialTheme.colorScheme.primary, go = 2) } }
        compose.onNodeWithTag("go-right").assertIsDisplayed()
        compose.onNodeWithText("Keep the tongue off the gum", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Only this is judged here.", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theMistakeMadeOnPurposeIsToldAsHeardAndLeadsToSayingItRight() {
        var right = 0
        show("en-day-drill-wrong-heard") { Column(Modifier.padding(16.dp)) { WrongVerdict(Drill(1, 2, Topic.QALQALAH), Went.MISSED, null, emptyList()) { right++ } } }
        compose.onNodeWithText("That is the mistake, and it was heard: Qalqalah. Now say it right.").assertIsDisplayed()
        compose.onNodeWithTag("say-right").performClick()
        assertEquals(1, right)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aMistakeThatWasNotHeardIsSaidSoAndTheWayOnIsStillThere() {
        show("en-day-drill-wrong-not-heard") { Column(Modifier.padding(16.dp)) { WrongVerdict(Drill(1, 2, Topic.QALQALAH), Went.SOUND, null, emptyList()) {} } }
        compose.onNodeWithText("No mistake was heard in Qalqalah", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("say-right").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theReciterCanBeHeardAfterAVerseIsRecitedAsWellAsBefore() {
        var heard = 0
        val words = guided[0].words
        val sound = Reciting.Heard(List(words.size) { WordRecited(it, false, emptyList(), emptyList()) })
        show("en-day-recite-hear-after") {
            ReciteContent(SURAHS[1], 5, guided[0], sound, needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {}, onHear = { heard++ })
        }
        compose.onNodeWithTag("hear-reciter").performClick()
        assertEquals(1, heard)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whileTheMicrophoneIsOpenTheReciterIsNotOffered() {
        compose.setContent {
            RecitationTheme { ReciteContent(SURAHS[1], 5, guided[0], Reciting.Listening, needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {}, onHear = {}) }
        }
        compose.onNodeWithTag("hear-reciter").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aSoundGoCanStillBeHeardInTheRecitersVoice() {
        var heard = 0
        show("en-day-drill-sound-hear") { Column(Modifier.padding(16.dp)) { DrillVerdict(Drill(1, 2, Topic.QALQALAH), Went.SOUND, onHear = { heard++ }) } }
        compose.onNodeWithTag("hear-it").performClick()
        assertEquals(1, heard)
    }
}
