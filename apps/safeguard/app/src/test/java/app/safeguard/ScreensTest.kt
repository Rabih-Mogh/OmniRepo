package app.safeguard

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.safeguard.core.Change
import app.safeguard.core.Listed
import app.safeguard.core.Why
import app.safeguard.data.Store
import app.safeguard.ui.BlockActivity
import app.safeguard.ui.Words
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/**
 * Opens the real screens on the JVM in English and in Arabic, checks each shows that
 * language and lays out from the matching side, walks from the first page into each of
 * the others, and saves a picture of each to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /**
     * The three limits a new install has, something on each list, added long enough ago to
     * be past taking back at once, and a few minutes of YouTube used.
     */
    @Before
    fun setUp() {
        Store.load(context)
        Store.ask(context, Change.Add(Listed.APP, "TikTok"))
        Store.ask(context, Change.Add(Listed.SITE, "reddit.com"))
        Store.ask(context, Change.Add(Listed.KEYWORD, "casino"))
        ShadowSystemClock.advanceBy(Duration.ofMinutes(6))
        Store.tick(context)
        Store.spend(context, "youtube", 12 * 60_000L)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun firstPageInEnglish() {
        open<MainActivity>("en-main") {
            compose.onNodeWithText("Safeguard").assertIsDisplayed()
            // Nothing is switched on in a test, and the first page says so before anything else.
            compose.onNodeWithText("Safeguard isn't watching").assertIsDisplayed()
            compose.onNodeWithText("Setup").assertIsDisplayed()
            compose.onNodeWithText("Still to switch on: Accessibility, Device admin, Updates").assertIsDisplayed()
            compose.onNodeWithText("Rules").assertIsDisplayed()
            compose.onNodeWithText("Time limits").assertIsDisplayed()
            compose.onNodeWithText("YouTube, Facebook, Instagram").assertIsDisplayed()
            compose.onNodeWithText("Blocked apps").assertIsDisplayed()
            compose.onNodeWithText("Blocked websites").assertIsDisplayed()
            compose.onNodeWithText("Blocked words").assertIsDisplayed()
            // What is blocked is counted, never named, on the first page.
            compose.onAllNodesWithText("1 entry").assertCountEquals(3)
            compose.onNodeWithText("TikTok").assertDoesNotExist()
            compose.onNodeWithText("reddit.com").assertDoesNotExist()
            compose.onNodeWithText("casino").assertDoesNotExist()
            compose.onNodeWithText("Protection").assertIsDisplayed()
            compose.onNodeWithText("Locking").assertIsDisplayed()
            compose.onNodeWithText("Unlocked").assertIsDisplayed()
            compose.onNodeWithText("Waiting period: 1 day").assertIsDisplayed()
            compose.onNodeWithText("Check for updates").assertIsDisplayed()
            // What belongs to the other pages isn't here.
            compose.onNodeWithText("Add a limit").assertDoesNotExist()
            compose.onNodeWithText("Choose from this phone").assertDoesNotExist()
            assertTrue("the title starts from the left", !startsFromTheRight("Safeguard"))
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1000dp-420dpi")
    fun firstPageInArabic() {
        open<MainActivity>("ar-main") {
            compose.onNodeWithText("الحارس").assertIsDisplayed()
            compose.onNodeWithText("الإعداد").assertIsDisplayed()
            compose.onNodeWithText("القواعد").assertIsDisplayed()
            compose.onNodeWithText("حدود الوقت").assertIsDisplayed()
            compose.onNodeWithText("التطبيقات المحظورة").assertIsDisplayed()
            compose.onNodeWithText("المواقع المحظورة").assertIsDisplayed()
            compose.onNodeWithText("الكلمات المحظورة").assertIsDisplayed()
            compose.onAllNodesWithText("عنصر واحد").assertCountEquals(3)
            compose.onNodeWithText("القفل").assertIsDisplayed()
            compose.onNodeWithText("غير مقفل").assertIsDisplayed()
            compose.onNodeWithText("البحث عن تحديثات").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("الحارس"))

            page("حدود الوقت", "ar-limits", back = "رجوع") {
                compose.onNodeWithText("YouTube").assertIsDisplayed()
                compose.onNodeWithText("إضافة حدّ").assertIsDisplayed()
                assertTrue("the page's name starts from the right", startsFromTheRight("حدود الوقت"))
            }
            page("المواقع المحظورة", "ar-sites", back = "رجوع") {
                compose.onNodeWithText("مخفية").assertIsDisplayed()
                compose.onNodeWithText("reddit.com").assertDoesNotExist()
                compose.onNodeWithText("إظهار").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("reddit.com").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun eachKindOfRuleHasItsOwnPage() {
        open<MainActivity>("en-main-again") {
            page("Time limits", "en-limits") {
                compose.onNodeWithText("YouTube").assertIsDisplayed()
                compose.onNodeWithText("12 of 30 min used today").assertIsDisplayed()
                compose.onAllNodesWithText("Closed Mon–Fri", substring = true).onFirst().assertIsDisplayed()
                compose.onNodeWithText("Add a limit").assertIsDisplayed()
                compose.onNodeWithText("TikTok").assertDoesNotExist()
            }
            page("Blocked apps", "en-apps-hidden") {
                // Out of sight until the phone's lock is entered: counted, not named.
                compose.onNodeWithText("1 entry").assertIsDisplayed()
                compose.onNodeWithText("Hidden").assertIsDisplayed()
                compose.onNodeWithText("TikTok").assertDoesNotExist()
                compose.onNodeWithText("Choose from this phone").assertIsDisplayed()
            }
            page("Blocked apps", "en-apps") {
                // A test phone has no lock to ask for, so Show shows.
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("TikTok").assertIsDisplayed()
                compose.onNodeWithContentDescription("Remove TikTok").assertIsDisplayed()
                compose.onNodeWithText("Hide").assertIsDisplayed()
                compose.onNodeWithText("reddit.com").assertDoesNotExist()
            }
            // Once shown, the other lists are in sight too, until the app is left.
            page("Blocked websites", "en-sites") {
                compose.onNodeWithText("reddit.com").assertIsDisplayed()
                compose.onNodeWithText("example.com").assertIsDisplayed()
                compose.onNodeWithText("casino").assertDoesNotExist()
            }
            page("Blocked words", "en-words") {
                compose.onNodeWithText("casino").assertIsDisplayed()
                compose.onNodeWithText("Word or phrase").assertIsDisplayed()
                // And out of sight again on asking.
                compose.onNodeWithText("Hide").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("casino").assertDoesNotExist()
                compose.onNodeWithText("Hidden").assertIsDisplayed()
            }
            page("Locking", "en-lock") {
                compose.onNodeWithText("Unlocked").assertIsDisplayed()
                compose.onNodeWithText("Lock").assertIsDisplayed()
                compose.onNodeWithText("Waiting period").assertIsDisplayed()
                compose.onNodeWithText("7 days").assertIsDisplayed()
            }
            page("Setup", "en-setup") {
                compose.onNodeWithText("Safeguard isn't watching").assertIsDisplayed()
                compose.onNodeWithText("Make it a device admin app").assertIsDisplayed()
                compose.onNodeWithText("Allow updates").assertIsDisplayed()
            }
            // And back on the first page.
            compose.onNodeWithText("Blocked apps").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun whatIsBlockedStaysHiddenOnAPhoneWithALockUntilItIsEntered() {
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        open<MainActivity>("en-main-secure") {
            page("Blocked words", "en-words-hidden") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                // The phone's own prompt is up, and nothing in a test answers it.
                compose.onNodeWithText("casino").assertDoesNotExist()
                compose.onNodeWithText("Hidden").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun takingAnEntryOffIsSlowOnPurpose() {
        open<MainActivity>("en-main-removal") {
            page("Blocked words", "en-words-leaving") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Taking an entry off takes 1 day", substring = true).assertIsDisplayed()
                byHand {
                    compose.onNodeWithContentDescription("Remove casino").performClick()
                    pass(500)

                    // Unlocked as it is, the entry doesn't just go: a page stands in the way.
                    compose.onNodeWithText("Stop blocking “casino”?").assertIsDisplayed()
                    compose.onNodeWithText("Taking it off takes 1 day from now", substring = true).assertIsDisplayed()
                    compose.onNodeWithText("I have decided to stop blocking this").assertIsDisplayed()
                    compose.onNodeWithText("Wait 30 s").assertIsNotEnabled()
                    captureScreenRoboImage("build/screens/en-removal.png")

                    // Sitting out the half minute isn't enough without the sentence...
                    pass(31_000)
                    compose.onNodeWithText("Stop blocking").assertIsNotEnabled()
                    // ...and it has to be the sentence.
                    val box = compose.onAllNodes(hasSetTextAction()).onLast()
                    box.performTextInput("stop blocking this")
                    pass(500)
                    compose.onNodeWithText("Stop blocking").assertIsNotEnabled()
                    assertTrue(Store.book.value.pending.isEmpty())
                    // The big button is the one that keeps it.
                    compose.onNodeWithText("Keep it blocked").performClick()
                    pass(500)
                    compose.onNodeWithText("Stop blocking “casino”?").assertDoesNotExist()
                }
            }
            page("Blocked words", "en-words-waiting") {
                byHand {
                    compose.onNodeWithContentDescription("Remove casino").performClick()
                    pass(500)
                    // Typed in full, it still waits for the count to run out.
                    compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("I have decided to stop blocking this.")
                    pass(500)
                    compose.onNodeWithText("Wait", substring = true).assertIsNotEnabled()
                    pass(31_000)
                    compose.onNodeWithText("Stop blocking").assertIsEnabled().performClick()
                    pass(500)
                }
                compose.waitForIdle()

                // And then the entry is still blocked, for the whole waiting period.
                assertTrue("casino" in Store.book.value.rules.keywords)
                compose.onNodeWithText("casino").assertIsDisplayed()
                compose.onNodeWithText("Comes off in 24 h 0 min").assertIsDisplayed()
                compose.onNodeWithContentDescription("Remove casino").assertDoesNotExist()
                captureScreenRoboImage("build/screens/en-words-coming-off.png")

                // One tap keeps it.
                compose.onNodeWithText("Keep").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.pending.isEmpty())
                compose.onNodeWithContentDescription("Remove casino").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun anEntryAddedAMomentAgoComesOffAtOnce() {
        Store.ask(context, Change.Add(Listed.KEYWORD, "the"))
        open<MainActivity>("en-main-fresh") {
            page("Blocked words", "en-words-fresh") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Just added: it can still come off at once").assertIsDisplayed()
                compose.onNodeWithContentDescription("Remove the").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Stop blocking “the”?").assertDoesNotExist()
                assertTrue("the" !in Store.book.value.rules.keywords)
                compose.onNodeWithText("casino").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1000dp-420dpi")
    fun removalDialogInArabic() {
        open<MainActivity>("ar-main-removal") {
            page("الكلمات المحظورة", "ar-words", back = "رجوع") {
                compose.onNodeWithText("إظهار").performClick()
                compose.waitForIdle()
                byHand {
                    compose.onNodeWithContentDescription("إزالة casino").performClick()
                    pass(500)
                    compose.onNodeWithText("إيقاف حظر «casino»؟").assertIsDisplayed()
                    compose.onNodeWithText("قررت إيقاف حظر هذا").assertIsDisplayed()
                    captureScreenRoboImage("build/screens/ar-removal.png")
                    // Typed the way Arabic often is, without the hamza under the alif.
                    compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("قررت ايقاف حظر هذا")
                    pass(31_000)
                    compose.onNodeWithText("إيقاف الحظر").assertIsEnabled().performClick()
                    pass(500)
                }
                compose.waitForIdle()
                compose.onNodeWithText("إبقاء").assertIsDisplayed()
                assertTrue(Store.book.value.pending.single().change == Change.Drop(Listed.KEYWORD, "casino"))
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun lockedWithChangesWaiting() {
        Store.ask(context, Change.Lock)
        Store.ask(context, Change.Unlock)
        Store.ask(context, Change.Drop(Listed.SITE, "reddit.com"))
        open<MainActivity>("en-main-locked") {
            compose.onNodeWithText("Locked").assertIsDisplayed()
            // Out of sight, a waiting change doesn't name what it is about.
            compose.onNodeWithText("Waiting: Unlock Safeguard, Stop blocking a website").assertIsDisplayed()

            page("Locking", "en-locked") {
                compose.onNodeWithText("Locked").assertIsDisplayed()
                compose.onNodeWithText("Ask to unlock").assertIsDisplayed()
                compose.onNodeWithText("Waiting").assertIsDisplayed()
                compose.onNodeWithText("Unlock Safeguard").assertIsDisplayed()
                compose.onNodeWithText("Stop blocking a website").assertIsDisplayed()
                compose.onNodeWithText("Stop blocking reddit.com").assertDoesNotExist()
                compose.onAllNodesWithText("in 24 h 0 min").onFirst().assertIsDisplayed()
            }
            // In sight, it does, and the entry is still on its list while it waits.
            page("Blocked websites", "en-sites-leaving") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("reddit.com").assertIsDisplayed()
            }
            page("Locking", "en-locked-shown") {
                compose.onNodeWithText("Stop blocking reddit.com").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1600dp-420dpi")
    fun aLimitOpensToBeChanged() {
        open<MainActivity>("en-limit") {
            compose.onNodeWithText("Time limits").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("YouTube").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Daily allowance").assertIsDisplayed()
            compose.onNodeWithText("30").assertIsDisplayed()
            compose.onNodeWithText("Closed hours").assertIsDisplayed()
            compose.onNodeWithText("youtube.com, youtu.be").assertIsDisplayed()
            compose.onNodeWithText("Save").assertIsDisplayed()
            compose.onNodeWithText("Remove").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun blockScreenInArabic() {
        val reason = Words.why(context, Why.Spent("YouTube", 30))
        open("ar-block", BlockActivity.intent(context, reason, leave = true)) {
            compose.onNodeWithText("أغلقه «الحارس»").assertIsDisplayed()
            compose.onNodeWithText(reason).assertIsDisplayed()
            compose.onNodeWithText("حسناً").assertIsDisplayed()
        }
    }

    private inline fun <reified A : Activity> open(picture: String, check: () -> Unit) =
        open(picture, Intent(context, A::class.java), check)

    private inline fun open(picture: String, intent: Intent, check: () -> Unit) {
        ActivityScenario.launch<Activity>(intent).use {
            compose.waitForIdle()
            check()
            compose.waitForIdle()
            captureScreenRoboImage("build/screens/$picture.png")
        }
    }

    /** Opens the page behind [row] of the first page, checks it, saves its picture, and goes back. */
    private inline fun page(row: String, picture: String, back: String = "Back", check: () -> Unit) {
        compose.onNodeWithText(row).performClick()
        compose.waitForIdle()
        check()
        captureScreenRoboImage("build/screens/$picture.png")
        compose.onNodeWithContentDescription(back).performClick()
        compose.waitForIdle()
    }

    /**
     * Runs [steps] with the test's clock moved only by [pass], which is how the half minute
     * of the removal page is sat out, and keeps a blinking cursor from holding the test up.
     */
    private inline fun byHand(steps: () -> Unit) {
        compose.mainClock.autoAdvance = false
        try {
            steps()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun pass(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun startsFromTheRight(text: String): Boolean {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val node = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        return node.center.x > root.center.x
    }
}
