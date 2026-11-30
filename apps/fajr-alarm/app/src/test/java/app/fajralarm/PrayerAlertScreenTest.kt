package app.fajralarm

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerTime
import app.fajralarm.ui.FajrTheme
import app.fajralarm.ui.PRAYER_VERSE
import app.fajralarm.ui.PrayerAlert
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The full-screen notice on a screen the size of a phone's: the verse over one of the five
 * prayers, with its meaning where the phone isn't in Arabic, and no verse over any other time.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrayerAlertScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val shown = mutableStateOf(PrayerTime.ASR)

    private fun show(prayer: PrayerTime) {
        shown.value = prayer
        compose.waitForIdle()
    }

    /** Whether the verse is drawn whole, with none of it past the edge of its line. */
    private fun verseIsWhole(): Boolean {
        val drawn = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(PRAYER_VERSE).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(drawn)
        // Written without wrapping, it is whole when the width it wants is no more than the width it was given.
        val verse = drawn.single()
        return verse.lineCount == 1 && verse.multiParagraph.intrinsics.maxIntrinsicWidth <= verse.layoutInput.constraints.maxWidth
    }

    private fun open() = compose.setContent {
        FajrTheme {
            PrayerAlert(PrayerMoment(shown.value, ZonedDateTime.of(2026, 11, 25, 14, 12, 0, 0, ZoneId.of("Asia/Beirut")))) {}
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theVerseIsOverTheFivePrayersOnlyWithItsMeaningInEnglish() {
        open()
        for (prayer in PrayerTime.values()) {
            show(prayer)
            val verse = compose.onNodeWithText(PRAYER_VERSE)
            val meaning = compose.onNodeWithText("And establish prayer for My remembrance.")
            val source = compose.onNodeWithText("Qur'an · Ta-Ha 14")
            if (prayer.obligatory) {
                verse.assertIsDisplayed()
                meaning.assertIsDisplayed()
                source.assertIsDisplayed()
            } else {
                verse.assertDoesNotExist()
                meaning.assertDoesNotExist()
                source.assertDoesNotExist()
            }
        }
        show(PrayerTime.ASR)
        assertTrue(verseIsWhole())
        captureScreenRoboImage("build/screens/en-prayer-alert-verse.png")
        show(PrayerTime.DUHA)
        captureScreenRoboImage("build/screens/en-prayer-alert-plain.png")
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-420dpi")
    fun inArabicTheVerseStandsWithoutATranslation() {
        open()
        compose.onNodeWithText(PRAYER_VERSE).assertIsDisplayed()
        compose.onNodeWithText("سورة طه · الآية ١٤").assertIsDisplayed()
        compose.onNodeWithText("And establish prayer for My remembrance.").assertDoesNotExist()
        captureScreenRoboImage("build/screens/ar-prayer-alert-verse.png")
    }

    /** Neither a narrow screen nor the phone's text size cuts the verse: it is sized to the screen. */
    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-420dpi", fontScale = 1.5f)
    fun theVerseFitsANarrowPhoneWithLargeText() {
        open()
        compose.onNodeWithText(PRAYER_VERSE).assertIsDisplayed()
        assertTrue(verseIsWhole())
        compose.onNodeWithText("OK").assertIsDisplayed()
        captureScreenRoboImage("build/screens/en-prayer-alert-narrow.png")
    }
}
