package app.safeguard

import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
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
import app.safeguard.guard.Dns
import app.safeguard.guard.Watch
import app.safeguard.ui.BlockActivity
import app.safeguard.ui.Words
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowToast
import java.time.Duration
import java.time.LocalDateTime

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
    @After
    fun tearDown() {
        Dns.probe = null
        Store.clock = LocalDateTime::now
    }

    @Before
    fun setUp() {
        // A Saturday morning, outside any working hours.
        Store.clock = { LocalDateTime.of(2026, 11, 28, 11, 0) }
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
            compose.onNodeWithText("Not watching").assertIsDisplayed()
            compose.onNodeWithText("Finish setup, 0 of 3").assertIsDisplayed()
            compose.onNodeWithText("Locking").assertIsDisplayed()
            compose.onNodeWithText("Unlocked").assertIsDisplayed()
            // Today's use is on the first page, not a tap away.
            compose.onNodeWithText("Today").assertIsDisplayed()
            compose.onNodeWithText("YouTube").assertIsDisplayed()
            compose.onNodeWithText("12 of 30 min").assertIsDisplayed()
            compose.onNodeWithText("Change limits").assertIsDisplayed()
            // What is blocked is counted, never named, on the first page.
            compose.onNodeWithText("Blocked").assertIsDisplayed()
            compose.onNodeWithContentDescription("Blocked apps").assertIsDisplayed()
            compose.onNodeWithContentDescription("Blocked websites").assertIsDisplayed()
            compose.onNodeWithContentDescription("Blocked words").assertIsDisplayed()
            compose.onNodeWithText("TikTok").assertDoesNotExist()
            compose.onNodeWithText("reddit.com").assertDoesNotExist()
            compose.onNodeWithText("casino").assertDoesNotExist()
            // Nothing is waiting, so nothing says so.
            compose.onNodeWithText("waiting", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Check for updates").assertIsDisplayed()
            // What belongs to the other pages isn't here.
            compose.onNodeWithText("Add a limit").assertDoesNotExist()
            compose.onNodeWithText("Choose from this phone").assertDoesNotExist()
            assertTrue("the title starts from the left", !startsFromTheRight("Safeguard"))
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-night-420dpi")
    fun firstPageAtNight() {
        watching()
        Store.ask(context, Change.Lock)
        Store.ask(context, Change.Drop(Listed.KEYWORD, "casino"))
        open<MainActivity>("en-main-night") {
            compose.onNodeWithText("Watching and locked").assertIsDisplayed()
            compose.onNodeWithText("1 change waiting").assertIsDisplayed()
            page("Blocked words", "en-words-night") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Comes off in 24 h 0 min").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1000dp-420dpi")
    fun firstPageInArabic() {
        open<MainActivity>("ar-main") {
            compose.onNodeWithText("الحارس").assertIsDisplayed()
            compose.onNodeWithText("لا يراقب").assertIsDisplayed()
            compose.onNodeWithText("أكمل الإعداد، ٠ من ٣").assertIsDisplayed()
            compose.onNodeWithText("اليوم").assertIsDisplayed()
            compose.onNodeWithText("تعديل الحدود").assertIsDisplayed()
            compose.onNodeWithText("المحظور").assertIsDisplayed()
            compose.onNodeWithContentDescription("التطبيقات المحظورة").assertIsDisplayed()
            compose.onNodeWithContentDescription("المواقع المحظورة").assertIsDisplayed()
            compose.onNodeWithContentDescription("الكلمات المحظورة").assertIsDisplayed()
            compose.onNodeWithText("القفل").assertIsDisplayed()
            compose.onNodeWithText("غير مقفل").assertIsDisplayed()
            compose.onNodeWithText("البحث عن تحديثات").assertIsDisplayed()
            assertTrue("the title starts from the right", startsFromTheRight("الحارس"))

            page("تعديل الحدود", "ar-limits", back = "رجوع") {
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
            page("Change limits", "en-limits") {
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
                // The waiting periods stand on one row, written short and said in full.
                compose.onNodeWithContentDescription("1 hour").assertIsDisplayed()
                compose.onNodeWithContentDescription("7 days").assertIsDisplayed()
                compose.onNodeWithText("Setup").assertIsDisplayed()
                compose.onNodeWithText("0 of 3 switched on").assertIsDisplayed()
            }
            page("Finish setup, 0 of 3", "en-setup") {
                // Three steps; the first that is off stands open.
                compose.onNodeWithText("0 of 3 switched on").assertIsDisplayed()
                compose.onNodeWithText("Let Safeguard watch").assertIsDisplayed()
                compose.onNodeWithText("Open Accessibility settings").assertIsDisplayed()
                compose.onNodeWithText("Open the app's info page").assertDoesNotExist()
                compose.onNodeWithText("The switch is greyed out?").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Open the app's info page").assertIsDisplayed()
                // The others open when tapped.
                compose.onNodeWithText("Let it update itself").assertIsDisplayed()
                compose.onNodeWithText("Allow updates").assertDoesNotExist()
                compose.onNodeWithText("Stop it being uninstalled").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Make it a device admin app").assertIsDisplayed()
                compose.onNodeWithText("Open Accessibility settings").assertDoesNotExist()
            }
            // And back on the first page.
            compose.onNodeWithContentDescription("Blocked apps").assertIsDisplayed()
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
                compose.onNodeWithText("Taking one off takes 1 day", substring = true).assertIsDisplayed()
                byHand {
                    compose.onNodeWithContentDescription("Remove casino").performClick()
                    pass(500)

                    // Unlocked as it is, the entry doesn't just go: a page stands in the way.
                    compose.onNodeWithText("Stop blocking “casino”?").assertIsDisplayed()
                    compose.onNodeWithText("Taking it off takes 1 day from now", substring = true).assertIsDisplayed()
                    compose.onNodeWithText("I have decided to stop blocking this").assertIsDisplayed()
                    compose.onNodeWithText("Type this sentence").assertIsDisplayed()
                    compose.onNodeWithText("Stop blocking in 30 s").assertIsNotEnabled()
                    captureScreenRoboImage("build/screens/en-removal.png")

                    // Sitting out the half minute isn't enough without the sentence...
                    pass(31_000)
                    compose.onNodeWithText("Stop blocking").assertIsNotEnabled()
                    // ...and it has to be the sentence.
                    val box = compose.onAllNodes(hasSetTextAction()).onLast()
                    box.performTextInput("stop blocking this")
                    pass(500)
                    compose.onNodeWithText("Stop blocking").assertIsNotEnabled()
                    compose.onNodeWithText("That isn't the sentence. Type it as it is written.").assertIsDisplayed()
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
                    compose.onNodeWithText("Stop blocking in", substring = true).assertIsNotEnabled()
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
                compose.onNodeWithText("Added just now").assertIsDisplayed()
                compose.onNodeWithText("Undo").assertIsDisplayed()
                compose.onNodeWithContentDescription("Remove the").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Stop blocking “the”?").assertDoesNotExist()
                assertTrue("the" !in Store.book.value.rules.keywords)
                compose.onNodeWithText("casino").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun anEntryCanBeBlockedForGood() {
        watching()
        open<MainActivity>("en-main-forever") {
            page("Blocked words", "en-words-forever") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                byHand {
                    compose.onNodeWithContentDescription("Block casino for good").performClick()
                    pass(500)
                    // A page says what it means, in full, before anything starts.
                    compose.onNodeWithText("Block “casino” for good?").assertIsDisplayed()
                    compose.onNodeWithText("For the next 72 hours nothing changes, and you can withdraw this.").assertIsDisplayed()
                    compose.onNodeWithText("can never be taken off the list", substring = true).assertIsDisplayed()
                    compose.onNodeWithText("stays locked and can't be unlocked", substring = true).assertIsDisplayed()
                    compose.onNodeWithText("Start the 72 hours").assertIsNotEnabled()
                    captureScreenRoboImage("build/screens/en-forever.png")
                    // The entry is typed out to go on.
                    compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("casino")
                    pass(500)
                    compose.onNodeWithText("Start the 72 hours").assertIsEnabled().performClick()
                    pass(500)
                }
                compose.waitForIdle()

                // For 72 hours it only warms up: nothing is locked, and it can be withdrawn.
                assertTrue(Store.book.value.pending.single().change == Change.Forever(Listed.KEYWORD, "casino"))
                assertTrue(!Store.book.value.rules.locked)
                compose.onNodeWithText("For good in 72 h 0 min").assertIsDisplayed()
                compose.onNodeWithText("Withdraw").assertIsDisplayed()
                compose.onNodeWithContentDescription("Remove casino").assertDoesNotExist()
                captureScreenRoboImage("build/screens/en-words-warming.png")

                // After that it is there for good, with nothing left to ask.
                ShadowSystemClock.advanceBy(Duration.ofHours(72))
                Store.tick(context)
                compose.waitForIdle()
                compose.onNodeWithText("Blocked for good").assertIsDisplayed()
                compose.onNodeWithText("Withdraw").assertDoesNotExist()
                compose.onNodeWithContentDescription("Remove casino").assertDoesNotExist()
                compose.onNodeWithContentDescription("Block casino for good").assertDoesNotExist()
            }
            // And Safeguard has locked with it, for good.
            assertTrue(Store.book.value.rules.locked)
            compose.onNodeWithText("Something is blocked for good, so it stays locked").assertIsDisplayed()
            page("Watching and locked", "en-locked-forever") {
                compose.onNodeWithText("stays locked and can't be unlocked", substring = true).assertIsDisplayed()
                compose.onNodeWithText("Ask to unlock").assertDoesNotExist()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1200dp-420dpi")
    fun safeSearchRestsOnThePhonesPrivateDns() {
        Dns.probe = { Dns.Reading(Dns.State.OFF) }
        open<MainActivity>("en-main-safe") {
            compose.onNodeWithText("Safe search").assertIsDisplayed()
            compose.onNodeWithText("Off").assertIsDisplayed()
            page("Safe search", "en-safe-unset") {
                // Switched on while the phone isn't set up for it, the page says how to set it.
                compose.onNodeWithContentDescription("Keep safe search on").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.rules.safeSearch)
                compose.onNodeWithText("Not set. Nothing forces searches to be safe.").assertIsDisplayed()
                compose.onNodeWithText("family-filter-dns.cleanbrowsing.org").assertIsDisplayed()
                compose.onNodeWithText("Copy").assertIsDisplayed()
                compose.onNodeWithText("Open network settings").assertIsDisplayed()
                compose.onNodeWithText("Choose Private DNS provider hostname, paste the name, and save.").assertIsDisplayed()
            }
            // And the first page says so too.
            compose.onNodeWithText("On, but the phone's Private DNS isn't set").assertIsDisplayed()

            // Once the phone names the filter, the steps go.
            Dns.probe = { Dns.Reading(Dns.State.SAFE, "family-filter-dns.cleanbrowsing.org") }
            page("Safe search", "en-safe-set") {}
        }
        open<MainActivity>("en-main-safe-set") {
            compose.onNodeWithText("On").assertIsDisplayed()
            page("Safe search", "en-safe") {
                compose.onNodeWithText("Safe results are forced on Google, Bing and YouTube.", substring = true).assertIsDisplayed()
                compose.onNodeWithText("Open network settings").assertDoesNotExist()
                // Switching it off waits, unlocked as it is, and can be withdrawn.
                compose.onNodeWithContentDescription("Keep safe search on").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.rules.safeSearch)
                compose.onNodeWithText("Switches off in 24 h 0 min").assertIsDisplayed()
                compose.onNodeWithText("Withdraw").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.pending.isEmpty())
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1200dp-420dpi")
    fun safeSearchInArabic() {
        Dns.probe = { Dns.Reading(Dns.State.OFF) }
        Store.ask(context, Change.Safe(true))
        open<MainActivity>("ar-main-safe") {
            compose.onNodeWithText("مشغَّل، لكن «DNS الخاص» في الهاتف غير مضبوط").assertIsDisplayed()
            page("البحث الآمن", "ar-safe", back = "رجوع") {
                compose.onNodeWithText("غير مضبوط. لا شيء يفرض أن يكون البحث آمناً.").assertIsDisplayed()
                compose.onNodeWithText("فتح إعدادات الشبكة").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1200dp-420dpi")
    fun scrollingThroughShortVideosHasALimit() {
        open<MainActivity>("en-main-feed") {
            compose.onNodeWithText("Short videos").assertIsDisplayed()
            compose.onNodeWithText("Scrolling isn't limited").assertIsDisplayed()
            page("Short videos", "en-feed") {
                compose.onNodeWithContentDescription("Limit scrolling").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.rules.feedSwipes == 10)
                compose.onNodeWithText("Scrolled on today: 0 of 10").assertIsDisplayed()
                compose.onNodeWithText("YouTube Shorts and Instagram Reels, in their apps").assertIsDisplayed()
                // Fewer is at once.
                compose.onNodeWithContentDescription("3 a day").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.rules.feedSwipes == 3)
                // More, once the moment for putting a slip right has passed, waits.
                ShadowSystemClock.advanceBy(Duration.ofMinutes(6))
                Store.tick(context)
                compose.onNodeWithContentDescription("30 a day").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.rules.feedSwipes == 3)
                compose.onNodeWithText("Raise the scroll limit to 30 a day, in 24 h 0 min").assertIsDisplayed()
                compose.onNodeWithText("Withdraw").assertIsDisplayed()
            }
            compose.onNodeWithText("Scrolled on today: 0 of 3").assertIsDisplayed()
            compose.onNodeWithText("1 change waiting").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1300dp-420dpi")
    fun nothingLoosensInWorkingHours() {
        open<MainActivity>("en-main-work") {
            page("Locking", "en-lock-work") {
                compose.onNodeWithText("Working hours").assertIsDisplayed()
                compose.onNodeWithText("Nothing loosens in working hours").assertIsDisplayed()
                compose.onNodeWithText("Mon–Fri, 9:00 AM to 5:00 PM", substring = true).assertIsDisplayed()
                compose.onNodeWithText("It is working hours now", substring = true).assertDoesNotExist()
            }
            // Monday at ten: asking for an entry to come off is turned away before its page.
            Store.clock = { LocalDateTime.of(2026, 11, 23, 10, 0) }
            page("Blocked words", "en-words-work") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithContentDescription("Remove casino").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Stop blocking “casino”?").assertDoesNotExist()
                // The test's Monday isn't today, so the day is named with the time.
                val said = ShadowToast.getTextOfLatestToast()
                assertTrue(said, said.startsWith("Not during working hours. Rules can be loosened again from") && "5:00" in said)
                assertTrue(Store.book.value.pending.isEmpty())
                // Adding is as ever.
                compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("poker")
                compose.onNodeWithText("Add").performClick()
                compose.waitForIdle()
                assertTrue("poker" in Store.book.value.rules.keywords)
            }
            page("Locking", "en-lock-working") {
                compose.onNodeWithText("It is working hours now, until", substring = true).assertIsDisplayed()
                // Dropping the working hours is a loosening too.
                compose.onNodeWithContentDescription("Nothing loosens in working hours").performClick()
                compose.waitForIdle()
                assertTrue(Store.book.value.rules.work != null)
                assertTrue(Store.book.value.pending.isEmpty())
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1200dp-420dpi")
    fun shortVideosInArabic() {
        Store.ask(context, Change.Feed(10))
        open<MainActivity>("ar-main-feed") {
            compose.onNodeWithText("التمرير اليوم: ٠ من ١٠").assertIsDisplayed()
            page("الفيديوهات القصيرة", "ar-feed", back = "رجوع") {
                compose.onNodeWithText("تحديد التمرير").assertIsDisplayed()
            }
            page("القفل", "ar-lock-work", back = "رجوع") {
                compose.onNodeWithText("ساعات العمل").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h1000dp-420dpi")
    fun blockingForGoodInArabic() {
        open<MainActivity>("ar-main-forever") {
            page("الكلمات المحظورة", "ar-words-forever", back = "رجوع") {
                compose.onNodeWithText("إظهار").performClick()
                compose.waitForIdle()
                byHand {
                    compose.onNodeWithContentDescription("حظر casino نهائياً").performClick()
                    pass(500)
                    compose.onNodeWithText("حظر «casino» نهائياً؟").assertIsDisplayed()
                    compose.onNodeWithText("بدء مهلة ٧٢ ساعة").assertIsNotEnabled()
                    captureScreenRoboImage("build/screens/ar-forever.png")
                    compose.onNodeWithText("إلغاء").performClick()
                    pass(500)
                }
                compose.waitForIdle()
                assertTrue(Store.book.value.pending.isEmpty())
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
        watching()
        Store.ask(context, Change.Lock)
        Store.ask(context, Change.Unlock)
        Store.ask(context, Change.Drop(Listed.SITE, "reddit.com"))
        open<MainActivity>("en-main-locked") {
            // Watching and locked, the band says so, and counts what is waiting.
            compose.onNodeWithText("Watching and locked").assertIsDisplayed()
            compose.onNodeWithText("Loosening anything takes 1 day").assertIsDisplayed()
            compose.onNodeWithText("2 changes waiting").assertIsDisplayed()
            compose.onNodeWithText("next in 24 h 0 min").assertIsDisplayed()
            compose.onNodeWithText("Not watching").assertDoesNotExist()
            // Device admin and updates are still off, which is said quietly.
            compose.onNodeWithText("Still to switch on: Device admin, Updates").assertIsDisplayed()

            page("2 changes waiting", "en-waiting") {
                compose.onNodeWithText("Waiting").assertIsDisplayed()
                compose.onNodeWithText("Unlock Safeguard").assertIsDisplayed()
                compose.onNodeWithText("Withdraw").assertIsDisplayed()
                // Out of sight, a waiting change doesn't name what it is about.
                compose.onNodeWithText("Stop blocking a website").assertIsDisplayed()
                compose.onNodeWithText("Stop blocking reddit.com").assertDoesNotExist()
                compose.onNodeWithText("Keep").assertIsDisplayed()
                compose.onAllNodesWithText("in 24 h 0 min").onFirst().assertIsDisplayed()
            }
            page("Watching and locked", "en-locked") {
                compose.onNodeWithText("Locked").assertIsDisplayed()
                // Already asked for, the unlock's time stands where the button was.
                compose.onNodeWithText("Ask to unlock").assertDoesNotExist()
                compose.onNodeWithText("Unlocks in 24 h 0 min").assertIsDisplayed()
                compose.onNodeWithText("Withdraw").assertIsDisplayed()
            }
            // In sight, it does, and the entry is still on its list while it waits.
            page("Blocked websites", "en-sites-leaving") {
                compose.onNodeWithText("Show").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("reddit.com").assertIsDisplayed()
            }
            page("2 changes waiting", "en-waiting-shown") {
                compose.onNodeWithText("Stop blocking reddit.com").assertIsDisplayed()
                // Withdrawn, the unlock is gone from here, and Locking offers it again.
                compose.onNodeWithText("Withdraw").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Unlock Safeguard").assertDoesNotExist()
            }
            compose.onNodeWithText("1 change waiting").assertIsDisplayed()
            page("Watching and locked", "en-locked-again") {
                compose.onNodeWithText("Ask to unlock").assertIsDisplayed()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun watchingAndNotLockedOffersToLock() {
        watching()
        open<MainActivity>("en-main-watching") {
            compose.onNodeWithText("Watching, not locked").assertIsDisplayed()
            compose.onNodeWithText("Lock").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Lock Safeguard?").assertIsDisplayed()
            compose.onAllNodesWithText("Lock").onLast().performClick()
            compose.waitForIdle()
            assertTrue(Store.book.value.rules.locked)
            compose.onNodeWithText("Watching and locked").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1600dp-420dpi")
    fun aLimitOpensToBeChanged() {
        open<MainActivity>("en-limit") {
            // Straight from the first page.
            compose.onNodeWithText("YouTube").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Daily allowance").assertIsDisplayed()
            compose.onNodeWithText("30").assertIsDisplayed()
            compose.onNodeWithText("Closed hours").assertIsDisplayed()
            compose.onNodeWithText("youtube.com, youtu.be").assertIsDisplayed()
            // The week stands on one row, each day said in full to a screen reader.
            compose.onNodeWithContentDescription("Monday").assertIsDisplayed()
            compose.onNodeWithContentDescription("Sunday").assertIsDisplayed()
            compose.onNodeWithText("Save").assertIsDisplayed()
            compose.onNodeWithText("Delete this limit").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun blockScreenInArabic() {
        val why = Why.Spent("YouTube", 30)
        open("ar-block", BlockActivity.intent(context, Words.why(context, why), leave = true, Words.opens(context, why), Words.opensNote(context, why))) {
            // What opens again by itself says when, largest.
            compose.onNodeWithText("يُفتح YouTube مجدداً").assertIsDisplayed()
            compose.onNodeWithText("غداً").assertIsDisplayed()
            compose.onNodeWithText("انتهت دقائق اليوم الـ٣٠.").assertIsDisplayed()
            compose.onNodeWithText("حسناً").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun blockScreenSaysWhenItOpensAgain() {
        val why = Why.Hours("YouTube", LocalDateTime.now().withHour(17).withMinute(0))
        open("en-block-hours", BlockActivity.intent(context, Words.why(context, why), leave = true, Words.opens(context, why), Words.opensNote(context, why))) {
            compose.onNodeWithText("YouTube opens again at").assertIsDisplayed()
            compose.onNodeWithText("5:00", substring = true).assertIsDisplayed()
            compose.onNodeWithText("OK").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun blockScreenForWhatNeverOpens() {
        val why = Why.Site("reddit.com")
        open("en-block-site", BlockActivity.intent(context, Words.why(context, why), leave = false, Words.opens(context, why), Words.opensNote(context, why))) {
            compose.onNodeWithText("Closed by Safeguard").assertIsDisplayed()
            compose.onNodeWithText("reddit.com is on your list of blocked websites.").assertIsDisplayed()
        }
    }

    /** Has the phone say Safeguard's accessibility service is switched on. */
    private fun watching() {
        Settings.Secure.putString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ComponentName(context, Watch::class.java).flattenToString(),
        )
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

    /** Opens the page behind [row] of the first page, which is found by what it says or by what it is called, checks it, saves its picture, and goes back. */
    private inline fun page(row: String, picture: String, back: String = "Back", check: () -> Unit) {
        compose.onNode(hasText(row) or hasContentDescription(row)).performClick()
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
