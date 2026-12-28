package app.accentcoach

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.MutableState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import app.accentcoach.core.Assessor
import app.accentcoach.core.Drills
import app.accentcoach.core.Flow
import app.accentcoach.core.HeardPhoneme
import app.accentcoach.core.Pause
import app.accentcoach.core.Phonemes
import app.accentcoach.core.Said
import app.accentcoach.core.StressNote
import app.accentcoach.core.TalkTurn
import app.accentcoach.core.Talks
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Opens the real screens on the JVM, checks what each shows, and saves a picture of each
 * to app/build/screens. The speech model can't run here, so nothing is recorded: where a
 * screen needs a result, the one the model would have led to is put in by hand.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
class ScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val progress: File get() = File(context.filesDir, "progress.json")
    private val words: File get() = File(context.filesDir, "words.json")

    /**
     * Three full days before today and two recordings today; one lesson learned and one
     * tried; a TH that has mostly come out as "s" and an R that has gone well; two words of
     * the learner's own, the first of them heard from the phone's voice.
     */
    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val today = LocalDate.now()
        progress.writeText(
            """{"days":{"${today.minusDays(3)}":5,"${today.minusDays(2)}":7,"${today.minusDays(1)}":5,"$today":2},"drills":{"th":8,"r":4},""" +
                """"sounds":{"θ":["O","W:s","W:s","W:s","O","W:s","M","W:s","O","W:s"],"ɹ":["O","O","O","O","O","W:r"],"ɪ":["O","O","C:i","O","O","C:i","O"]}}""",
        )
        // Most of these screens are of the app coaching the accent too; the ones about clear speech alone turn it off.
        coachAccent(true)
        words.writeText(
            """[{"text":"undisablable","heard":true,"words":[{"text":"undisablable","phonemes":["ʌ","n","d","ɪ","s","eɪ","b","l","ə","b","ə","l"]}]},""" +
                """{"text":"squirrel","heard":false,"best":62,"words":[{"text":"squirrel","phonemes":["s","k","w","ɜː","l"]}]}]""",
        )
    }

    /**
     * View models are made with the first application the process saw, which in a real
     * process is the only one. Each test here has its own, with its own files, so the
     * one that was kept is let go of.
     */
    @After
    fun tearDown() {
        ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)
    }

    private fun coachAccent(on: Boolean) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("accent", on).commit()
    }

    @Test
    fun aNewInstallOpensOnTheDownload() {
        open("setup") {
            compose.onNodeWithText("Download · 318 MB").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1700dp-420dpi")
    fun theAppOpensOnTheDaysSessionOnTheSoundGoingWorst() {
        open("today-lesson") { vm ->
            vm.ready()
            compose.onNodeWithText("Today's sound").assertIsDisplayed()
            compose.onNodeWithText("5 steps").assertIsDisplayed()
            compose.onNodeWithText("TH as in think").assertIsDisplayed()
            compose.onNodeWithText("Native in 3 of your last 10 tries. You often say /s/.").assertIsDisplayed()
            compose.onNodeWithText("Hear the difference").assertIsDisplayed()
            compose.onNodeWithText("Say it").assertIsDisplayed()
            // Every session ends on talking without a script.
            compose.onNodeWithText("Talk freely").assertIsDisplayed()
            assertEquals(2, vm.session!!.steps.count { it.startsWith("s:") })
            compose.onNodeWithText("Start · 7 min").assertIsDisplayed()

            // Every sound that has come up often enough, the worst first.
            compose.onNodeWithText("Weakest sounds").assertIsDisplayed()
            compose.onNodeWithContentDescription("TH as in think: native 3 of the last 10, you often say /s/").assertIsDisplayed()
            compose.onNodeWithContentDescription("Short i as in sit: native 5 of the last 7, you often say /i/").assertIsDisplayed()
            compose.onNodeWithContentDescription("American R: native 5 of the last 6").assertIsDisplayed()
            // The streak is a chip at the top; tapping it shows the week.
            compose.onNodeWithContentDescription("Streak: 3 days in a row, 2 of 5 recordings today").assertIsDisplayed()
            captureScreenRoboImage("build/screens/today.png")

            // A step is done from the session and leads back to it.
            compose.onNodeWithText("Say it").performClick()
            compose.onNodeWithText("Say the word").assertIsDisplayed()
            compose.onNodeWithText("think").assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("Today's session").assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("Today's sound").assertIsDisplayed()
            // Nothing was said, so no step is ticked and the session is still to start.
            compose.onNodeWithText("Start · 7 min").assertExists()

            // A sound's row opens its lesson.
            compose.onNodeWithContentDescription("American R: native 5 of the last 6").performScrollTo().performClick()
            compose.onNodeWithText("How it's made").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun atNightThePaperIsDeepInk() {
        open("today-night") { vm ->
            vm.ready()
            compose.onNodeWithText("Today's sound").assertIsDisplayed()
            compose.onNodeWithText("TH as in think").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-night-420dpi")
    fun atNightTheMarksOnAResultAndOnTheMapStillStandApart() {
        open("sound-map-night") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            // An "s" for the first TH and the last sound left out, as in the result by day.
            val native = Phonemes.normalize(vm.sentence.words.flatMap { it.phonemes })
            val heard = native.dropLast(1).mapIndexed { i, p -> HeardPhoneme(if (i == 1) "s" else p, i * 80) }
            vm.put("stage", Stage.Done(Assessor.assessTimed(vm.sentence, heard), Detail(heard, flow = Flow(8, 3_000, listOf(Pause(900, 500, "think"))))))
            compose.waitForIdle()
            compose.onNodeWithText("Mostly clear").assertIsDisplayed()
            compose.onNodeWithText("/m/ dropped").performScrollTo().assertIsDisplayed()
            captureScreenRoboImage("build/screens/result-night.png")

            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("Sounds").performClick()
            compose.onNodeWithContentDescription("TH as in think, today's sound").assertIsDisplayed()
        }
    }

    @Test
    fun theSessionCanBeMadeShortForADayWithNoTime() {
        open("today-short") { vm ->
            vm.ready()
            compose.onNodeWithText("5 steps").assertIsDisplayed()
            compose.onNodeWithText("2 min").performClick()
            // A short drill and one sentence, on the same sound.
            compose.onNodeWithText("2 steps").assertIsDisplayed()
            compose.onNodeWithText("5 words").assertIsDisplayed()
            compose.onNodeWithText("TH as in think").assertIsDisplayed()
            assertTrue("the length is kept", progress.readText().contains("\"minutes\":2"))

            compose.onNodeWithText("Say it").performClick()
            compose.onNodeWithText("1 of 5").assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("12 min").performClick()
            // The long one ends on a passage to read.
            compose.onNodeWithText("7 steps").assertIsDisplayed()
            compose.onNodeWithText("Your word: undisablable").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-420dpi")
    fun aResultLeadsWithHowClearItWasAndLeavesTheAccentAlone() {
        coachAccent(false)
        open("clarity-result-accent") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            // An "s" for the first TH, which is understood all the same, and the last sound of the sentence left out.
            val native = Phonemes.normalize(vm.sentence.words.flatMap { it.phonemes })
            val heard = native.dropLast(1).mapIndexed { i, p -> HeardPhoneme(if (i == 1) "s" else p, i * 80) }
            vm.put("stage", Stage.Done(Assessor.assessTimed(vm.sentence, heard), Detail(heard)))
            compose.waitForIdle()
            compose.onNodeWithText("94%").assertIsDisplayed()
            compose.onNodeWithText("Mostly clear").assertIsDisplayed()
            compose.onNodeWithText("/m/ dropped").performScrollTo().assertIsDisplayed()
            // Nothing is said of the TH, nor of how native it sounded.
            compose.onAllNodesWithText("/θ/").assertCountEquals(0)
            compose.onAllNodesWithText("Native").assertCountEquals(0)
            captureScreenRoboImage("build/screens/clarity-result.png")

            // With accent notes on, the same result says both.
            compose.onNode(isToggleable()).performScrollTo().performClick()
            compose.onNodeWithText("88%").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Native").assertIsDisplayed()
            compose.onNodeWithText("/θ/").performScrollTo().assertIsDisplayed()
            assertTrue(vm.settings.accent)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-420dpi")
    fun progressShowsTheWeeksAndHowTheAppCoaches() {
        val today = LocalDate.now()
        progress.writeText(
            """{"days":{"${today.minusDays(3)}":5,"${today.minusDays(2)}":7,"${today.minusDays(1)}":5,"$today":2},"drills":{"th":8},""" +
                """"scores":{"${today.minusDays(8)}":[2,150,120],"$today":[1,90,70]}}""",
        )
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        open("settings") { vm ->
            vm.ready()
            compose.onNodeWithText("Progress").performClick()
            compose.onNodeWithText("3 days in a row").assertIsDisplayed()
            compose.onNodeWithContentDescription("Clarity by week, oldest first: nothing, nothing, nothing, nothing, nothing, nothing, 75%, 90%").assertIsDisplayed()

            captureScreenRoboImage("build/screens/progress.png")
            // How the app coaches is a page of its own, behind Settings.
            compose.onNodeWithText("Settings").performScrollTo().performClick()
            compose.onNodeWithText("Daily session").assertIsDisplayed()
            compose.onNodeWithText("2 min").performScrollTo().performClick()
            assertEquals(2, vm.session!!.minutes)

            // The key can be checked where it is typed, and what Google said stands under it.
            compose.onNodeWithText("Check the key").performScrollTo().performClick()
            compose.onNodeWithText("There is no key to check.").assertIsDisplayed()
            captureScreenRoboImage("build/screens/settings-key-refused.png")
            vm.put("checked", vm.settings.geminiKey to "Google accepts the key. The partner will be gemini-2.5-flash.")
            compose.waitForIdle()
            compose.onNodeWithText("Google accepts the key. The partner will be gemini-2.5-flash.").assertIsDisplayed()
            assertEquals(2, vm.session!!.steps.size)

            // A reminder is asked of Android for the time picked, and taken away again with Off.
            val alarms = shadowOf(context.getSystemService(android.app.AlarmManager::class.java))
            compose.onNodeWithText("19:00").performScrollTo().performClick()
            assertEquals(19 * 60, vm.settings.reminder)
            assertEquals(1, alarms.scheduledAlarms.size)
            compose.onNodeWithText("Off").performClick()
            assertTrue(alarms.scheduledAlarms.isEmpty())
            compose.onNodeWithText("19:00").performClick()
        }
    }

    @Test
    fun talkAsksAndKeepsAskingWithNoPartnerBehindIt() {
        open("talk-turn") { vm ->
            vm.ready()
            compose.onNodeWithText("Talk").performClick()
            compose.onNodeWithText("Talking by yourself").assertIsDisplayed()
            compose.onNodeWithText("Pick a scene").assertIsDisplayed()
            captureScreenRoboImage("build/screens/talk.png")

            compose.onNodeWithText("Your day").performClick()
            compose.onNodeWithText("How has your day been so far?").assertIsDisplayed()
            compose.onNodeWithText("Tap to answer in your own words").assertIsDisplayed()
            // The conversation takes the whole screen.
            compose.onAllNodesWithText("Read").assertCountEquals(0)

            // After an answer of twelve syllables in three seconds, the next question is a general one.
            val run = vm.talk!!
            assertTrue(run.solo)
            vm.put("talk", run.copy(turns = listOf(TalkTurn("", Talks.FOLLOW_UPS[0], flow = Flow(12, 3_000, emptyList())))))
            compose.waitForIdle()
            compose.onNodeWithText("Why is that?").assertIsDisplayed()
            compose.onNodeWithText("4.0 syllables a second, with no stops.").assertIsDisplayed()
            captureScreenRoboImage("build/screens/talk-answer.png")

            // A turn the partner didn't answer still comes, with why it was measured on the phone under the question.
            val why = "Google's address couldn't be found. The phone is offline, or something on it is blocking generativelanguage.googleapis.com. " +
                "This answer was measured on the phone only, and the next question is a general one."
            vm.put("talk", vm.talk!!.copy(solo = false, error = why))
            compose.waitForIdle()
            compose.onNodeWithText(why).assertIsDisplayed()
            compose.onNodeWithText("Why is that?").assertIsDisplayed()
            compose.onNodeWithText("4.0 syllables a second, with no stops.").assertIsDisplayed()
            captureScreenRoboImage("build/screens/talk-trouble.png")
            vm.put("talk", vm.talk!!.copy(solo = true, error = null))
            compose.waitForIdle()

            compose.onNodeWithText("Finish and see how it went").performClick()
            compose.onNodeWithText("3 seconds").assertIsDisplayed()
            compose.onNodeWithText("For next time").assertIsDisplayed()
            compose.onNodeWithText("Talk again").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1400dp-420dpi")
    fun afterAConversationWithAPartnerItSaysWhatToWorkOn() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("gemini", "a-key").commit()
        open("talk-debrief") { vm ->
            vm.ready()
            compose.onNodeWithText("Talk").performClick()
            compose.onNodeWithText("Talking with a partner").assertIsDisplayed()
            compose.onNodeWithText("Explaining your work").performClick()
            assertFalse(vm.talk!!.solo)
            val turns = listOf(
                TalkTurn("Um, I work, um, in a bank.", "What do you do there?", listOf("um", "um", "uh"), flow = Flow(70, 20_000, listOf(Pause(900, 500, null))), slurred = listOf("thoroughly")),
                TalkTurn("I, like, check the accounts thoroughly.", "Is it busy?", listOf("like", "um"), "I check the accounts carefully.", flow = Flow(80, 20_000, emptyList()), slurred = listOf("thoroughly")),
            )
            vm.put("talk", vm.talk!!.copy(turns = turns, finished = true))
            compose.waitForIdle()
            compose.onNodeWithText("40 seconds").assertIsDisplayed()
            compose.onNodeWithText("of speaking, over 2 answers.").assertIsDisplayed()
            for (filler in listOf("um ×3", "uh ×1", "like ×1")) compose.onNodeWithText(filler).assertIsDisplayed()
            compose.onNodeWithText("Fillers: 5 of them, mostly \"um\".", substring = true).assertIsDisplayed()
            compose.onNodeWithText("I check the accounts carefully.").performScrollTo().assertIsDisplayed()

            // A word that was hard to make out goes into My words with a tap.
            compose.onNodeWithText("thoroughly").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Add to My words").performClick()
            until { vm.words.size == 3 }
            compose.onNodeWithText("In My words").assertIsDisplayed()
        }
    }

    @Test
    fun aSentenceOfTheSessionIsTickedOnceItHasBeenRead() {
        open("today-sentence") { vm ->
            vm.ready()
            val step = vm.session!!.steps.first { it.startsWith("s:") }
            vm.start(step)
            compose.waitForIdle()
            assertTrue(vm.guided)
            assertEquals(step, "s:" + vm.sentence.id)
            compose.onNodeWithText(vm.sentence.text).assertIsDisplayed()
            compose.onNodeWithText("Tap to read it aloud").assertIsDisplayed()
        }
    }

    @Test
    fun aListeningRoundAsksWhichWordOfAPairWasPlayed() {
        open("listen-drill") { vm ->
            vm.ready()
            compose.onNodeWithText("Sounds").performClick()
            // On the map today's sound is the one in ink.
            compose.onNodeWithContentDescription("TH as in think, today's sound").performClick()
            compose.onNodeWithText("By ear first").performClick()
            compose.onNodeWithText("Which word did you hear?").assertIsDisplayed()
            compose.onNodeWithText("1 of 8").assertIsDisplayed()

            // The first is taken for the other word of its pair; the rest are heard right.
            val first = vm.listening!!.question!!
            compose.onNodeWithText(first.options.first { it != first.said }.text).performClick()
            compose.onNodeWithText("It was \"${first.said.text}\".").assertIsDisplayed()
            captureScreenRoboImage("build/screens/listen.png")
            compose.onNodeWithText("Next").performClick()
            repeat(7) { i ->
                compose.onNodeWithText(vm.listening!!.question!!.said.text).performClick()
                compose.onNodeWithText("Right.").assertIsDisplayed()
                compose.onNodeWithText(if (i == 6) "Finish" else "Next").performClick()
            }
            compose.onNodeWithText("7 of 8 right").assertIsDisplayed()
            compose.onNodeWithText("You can hear the difference. Now make it: start the drill.").assertIsDisplayed()
            assertTrue("the round's best go is kept", progress.readText().contains("\"listens\":{\"th\":7}"))
            assertTrue("the session's step is ticked", "listen" in vm.session!!.done)
            captureScreenRoboImage("build/screens/listen-end.png")

            compose.onNodeWithText("Start the drill").performClick()
            compose.onNodeWithText("Say the word").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1900dp-420dpi")
    fun aSentencesResultSaysWhereTheStressFellAndHowItFlowed() {
        open("sentence-result") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            // Read natively but for an "s" the recogniser wasn't sure of in place of the first TH.
            val heard = Phonemes.normalize(vm.sentence.words.flatMap { it.phonemes }).mapIndexed { i, p ->
                if (i == 1) HeardPhoneme("s", i * 80, 0.6f, "θ", 0.38f) else HeardPhoneme(p, i * 80)
            }
            val stress = listOf(StressNote("about", listOf("ɐ", "baʊt"), expected = 1, heard = 0, beats = emptyList()))
            val flow = Flow(8, 3_000, listOf(Pause(900, 500, "think")))
            vm.put("stage", Stage.Done(Assessor.assessTimed(vm.sentence, heard), Detail(heard, stress, flow)))
            compose.waitForIdle()
            compose.onNodeWithText("s?", substring = true).assertIsDisplayed()
            compose.onNodeWithText("A sound with a ? was hard to tell from the native one, so it counts as slightly off.").assertIsDisplayed()
            compose.onNodeWithText("Stress").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("You leaned on ɐ·baʊt").assertIsDisplayed()
            compose.onNodeWithText("Lean on ɐ·baʊt").assertIsDisplayed()
            compose.onNodeWithText("Flow").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("2.7 syllables a second").assertIsDisplayed()
            compose.onNodeWithText("You stopped in mid-phrase after \"think\". Keep going until the comma or the full stop.").assertIsDisplayed()
            compose.onNodeWithText("Share this result").performScrollTo().assertIsDisplayed()
            assertTrue(vm.report()!!.contains("Stress about: ɐ·baʊt native 2, heard 1"))
        }
    }

    @Test
    fun aLongWordIsBuiltUpFromItsEnd() {
        open("build-up-next") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            compose.onNodeWithText("My words").performClick()
            compose.onNodeWithText("undisablable").performClick()
            compose.onNodeWithText("Build it up from the end").performClick()
            until { vm.build?.preparing == false }
            compose.onNodeWithText("Say only the marked part").assertIsDisplayed()
            // A block for each syllable of the word.
            for (syllable in listOf("ʌn", "dɪ", "seɪ", "blə", "bəl")) compose.onNodeWithText(syllable).assertIsDisplayed()
            compose.onNodeWithText("1 of 5").assertIsDisplayed()
            // The speech model can't run here, so there is no voice to cut a piece from.
            compose.onNodeWithText("The phone's voice couldn't be cut into pieces, so this plays the whole word.").assertIsDisplayed()
            assertEquals(listOf("b", "ə", "l"), vm.build!!.piece.phonemes)
            captureScreenRoboImage("build/screens/build-up.png")

            val piece = app.accentcoach.core.Sentence("build", "Build-up", "bəl", listOf(vm.build!!.piece))
            vm.put("stage", Stage.Done(Assessor.assess(piece, listOf("b", "ə", "l"), mirrored = true)))
            compose.waitForIdle()
            // How clear it was, and how native: both whole.
            compose.onAllNodesWithText("100%").assertCountEquals(2)
            compose.onNodeWithText("Add the syllable before").performClick()
            compose.onNodeWithText("2 of 5").assertIsDisplayed()
            assertEquals(listOf("b", "l", "ə", "b", "ə", "l"), vm.build!!.piece.phonemes)

            // Back leaves the build-up for the word's own page.
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("My word").assertIsDisplayed()
        }
    }

    @Test
    fun theSentencesPageShowsTheStreak() {
        open("sentences") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            // The page's name at the top, and its place in the bar at the bottom.
            compose.onAllNodesWithText("Read").assertCountEquals(2)
            compose.onNodeWithText("I think there are three of them.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Tap to read it aloud").assertIsDisplayed()
            captureScreenRoboImage("build/screens/read.png")

            // While it listens, the sentence stands alone with the sounds heard so far under it.
            vm.put("live", listOf("aɪ", "θ", "ɪ", "ŋ", "k"))
            vm.put("stage", Stage.Recording)
            compose.waitForIdle()
            compose.onNodeWithText("Hearing").assertIsDisplayed()
            compose.onNodeWithText("Tap when you're done").assertIsDisplayed()
            captureScreenRoboImage("build/screens/read-recording.png")
            vm.put("stage", Stage.Idle)
            vm.put("live", emptyList<String>())
            compose.waitForIdle()

            // The streak is a chip on every page; tapping it goes to Progress, where the week is.
            compose.onNodeWithContentDescription("Streak: 3 days in a row, 2 of 5 recordings today").performClick()
            compose.onNodeWithText("3 days in a row").assertIsDisplayed()
            compose.onNodeWithText("3 more today to keep it going.").assertIsDisplayed()
            compose.onNodeWithContentDescription("2 of 5 recordings today").assertIsDisplayed()
            compose.onNodeWithText("3 of 6 days this week. One day off a week doesn't end the run.").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h2000dp-420dpi")
    fun theSoundsPageListsEveryLesson() {
        open("sounds") { vm ->
            vm.ready()
            compose.onNodeWithText("Sounds").performClick()
            compose.onNodeWithText("List").performClick()
            assertEquals(29, vm.lessons.size)
            for (group in listOf("Consonants", "Vowels", "Endings and consonants together")) compose.onNodeWithText(group).performScrollTo().assertIsDisplayed()
            for (lesson in vm.lessons) compose.onNodeWithText(lesson.title).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("1 of 29 learned").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Learned. Best: 8 of 9").assertIsDisplayed()
            compose.onNodeWithText("Best so far: 4 of 9").assertIsDisplayed()
            compose.onAllNodesWithText("Not tried yet").assertCountEquals(27)
        }
    }

    @Test
    fun aLessonTeachesTheSoundThenStartsItsDrill() {
        open("sounds-after-lesson") { vm ->
            vm.ready()
            compose.onNodeWithText("Sounds").performClick()
            // Every lesson has a place on the map, and none is left over.
            for (lesson in vm.lessons) compose.onNodeWithContentDescription(lesson.title, substring = true).assertExists()
            compose.onAllNodesWithText("More").assertCountEquals(0)
            captureScreenRoboImage("build/screens/sound-map.png")
            compose.onNodeWithContentDescription("American R, tried").performClick()
            compose.onNodeWithText("How it's made").assertIsDisplayed()
            compose.onNodeWithText("The usual slip").assertIsDisplayed()
            compose.onNodeWithText("right or light").performScrollTo().assertIsDisplayed()
            // The bar at the bottom gives way to the lesson's own way back.
            compose.onAllNodesWithText("Read").assertCountEquals(0)
            compose.onNodeWithText("Hands-free drill").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Best so far: 4 of 9.").performScrollTo().assertIsDisplayed()
            captureScreenRoboImage("build/screens/lesson.png")

            compose.onNodeWithText("Start the drill").performClick()
            compose.onNodeWithText("Say the word").assertIsDisplayed()
            compose.onNodeWithText("red").assertIsDisplayed()
            compose.onNodeWithText("/ɹɛd/").assertIsDisplayed()
            compose.onNodeWithText("1 of 9").assertIsDisplayed()
            compose.onNodeWithText("Tap to say it").assertIsDisplayed()
            captureScreenRoboImage("build/screens/drill-word.png")

            // Back goes to the lesson, then to the list.
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("How it's made").assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("Read").assertIsDisplayed()
        }
    }

    @Test
    fun aWordWithAnotherSoundInItsPlaceIsNotYet() {
        open("drill-next-word") { vm ->
            vm.ready()
            vm.show(Page.SOUNDS)
            val th = vm.lessons.first { it.id == "th" }
            val result = Drills.judge(th, th.items[0], listOf("t", "ɪ", "ŋ", "k"))
            vm.put("lesson", th)
            vm.put("drill", DrillRun(th, 0, mapOf(0 to result)))
            vm.put("stage", Stage.Done(result.assessment))
            compose.waitForIdle()
            compose.onNodeWithText("Not yet").assertIsDisplayed()
            compose.onNodeWithText("I heard /t/ where /θ/ belongs.").assertIsDisplayed()
            compose.onNodeWithText("Only the /θ/ counts here. Everything I heard: /tɪŋk/").assertIsDisplayed()
            compose.onNodeWithText("Try again").assertIsDisplayed()
            captureScreenRoboImage("build/screens/drill-not-yet.png")

            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("2 of 9").assertIsDisplayed()
            compose.onNodeWithText("thank").assertIsDisplayed()
        }
    }

    @Test
    fun aPairToldApartIsNative() {
        open("drill-pair") { vm ->
            vm.ready()
            vm.show(Page.SOUNDS)
            val th = vm.lessons.first { it.id == "th" }
            val at = th.items.indexOfFirst { it.isPair }
            val result = Drills.judge(th, th.items[at], th.items[at].words.flatMap { it.phonemes })
            vm.put("lesson", th)
            vm.put("drill", DrillRun(th, at, mapOf(at to result)))
            vm.put("stage", Stage.Done(result.assessment))
            compose.waitForIdle()
            compose.onNodeWithText("Say both, one after the other").assertIsDisplayed()
            compose.onNodeWithText("think, sink").assertIsDisplayed()
            compose.onNodeWithText("Native").assertIsDisplayed()
            compose.onNodeWithText("Native voice").assertIsDisplayed()
            compose.onNodeWithText("The two words came out different, each with its own sound.").assertIsDisplayed()
        }
    }

    @Test
    fun aDrillThatWentWellMakesItsLessonLearned() {
        open("lesson-learned") { vm ->
            vm.ready()
            vm.show(Page.SOUNDS)
            val r = vm.lessons.first { it.id == "r" }
            // Every item as a native speaker says it, but the fourth with a rolled R.
            val results = r.items.indices.associateWith { i ->
                val native = Phonemes.normalize(r.items[i].words.flatMap { it.phonemes })
                Drills.judge(r, r.items[i], if (i == 3) native.map { if (it == "ɹ") "r" else it } else native)
            }
            assertEquals(Said.OFF, results.getValue(3).said)
            val last = r.items.lastIndex
            vm.put("lesson", r)
            vm.put("drill", DrillRun(r, last, results))
            vm.put("stage", Stage.Done(results.getValue(last).assessment))
            compose.waitForIdle()

            compose.onNodeWithText("Finish").performClick()
            compose.onNodeWithText("8 of 9 native").assertIsDisplayed()
            compose.onNodeWithText("That is three in four or better, so this lesson is learned.").assertIsDisplayed()
            compose.onNodeWithText("Not yet").assertIsDisplayed()
            assertTrue("the drill's best go is kept", progress.readText().contains("\"r\":8"))
            captureScreenRoboImage("build/screens/drill-end.png")

            compose.onNodeWithText("Back to the lesson").performClick()
            compose.onNodeWithText("Learned. Best: 8 of 9.").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun aWordIsAddedWithItsSoundsFromTheDictionary() {
        open("words") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            compose.onNodeWithText("My words").performClick()
            compose.onNodeWithText("2 words").assertIsDisplayed()
            compose.onNodeWithText("/skwɜːl/").assertIsDisplayed()
            compose.onNodeWithText("Best: 62%").assertIsDisplayed()
            compose.onNodeWithText("Not tried yet").assertIsDisplayed()

            compose.onNodeWithText("A word or short phrase").performTextInput(" Rural juror? ")
            compose.onNodeWithText("Add").performClick()
            until { vm.words.size == 3 }
            compose.onNodeWithText("Rural juror").assertIsDisplayed()
            // From the dictionary a word comes with its stress.
            compose.onNodeWithText("/ˈɹʊɹ·ɹəl ˈdʒjʊɹ·ɹəɹ/").assertIsDisplayed()
            compose.onNodeWithText("3 words").assertIsDisplayed()
            assertTrue("the word is kept", words.readText().contains("Rural juror"))

            // What can't be said is turned away, and says why.
            compose.onNodeWithText("A word or short phrase").performTextInput("route 66")
            compose.onNodeWithText("Add").performClick()
            compose.onNodeWithText("Type a word or a short phrase: letters only, up to 6 words.").assertIsDisplayed()

            compose.onNodeWithContentDescription("Remove squirrel").performClick()
            compose.onAllNodesWithText("squirrel").assertCountEquals(0)
            assertTrue("the word is forgotten", !words.readText().contains("squirrel"))
        }
    }

    @Test
    fun aWordNotInTheDictionaryNeedsTheSpeechModelToWorkItOut() {
        open("words-not-added") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            compose.onNodeWithText("My words").performClick()
            compose.onNodeWithText("A word or short phrase").performTextInput("unfoobarable")
            compose.onNodeWithText("Add").performClick()
            until { vm.addError != null }
            // The model can't run here; on a phone it has started by the time this page shows.
            compose.onNodeWithText("\"unfoobarable\" isn't in the dictionary", substring = true).assertIsDisplayed()
            assertEquals(2, vm.words.size)
        }
    }

    @Test
    fun aWordOfOnesOwnIsPractisedLikeASentence() {
        open("words-after-practice") { vm ->
            vm.ready()
            compose.onNodeWithText("Read").performClick()
            compose.onNodeWithText("My words").performClick()
            compose.onNodeWithText("undisablable").performClick()
            compose.onNodeWithText("My word").assertIsDisplayed()
            compose.onNodeWithText("/ʌndɪseɪbləbəl/").assertIsDisplayed()
            compose.onNodeWithText("This isn't in the app's dictionary", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Tap to say it").assertIsDisplayed()
            compose.onAllNodesWithText("Read").assertCountEquals(0)
            captureScreenRoboImage("build/screens/word.png")

            // Said with the first vowel as "a" and the last L left out.
            val word = vm.word!!
            val said = listOf("a", "n", "d", "ɪ", "s", "eɪ", "b", "l", "ə", "b", "ə")
            vm.put("stage", Stage.Done(Assessor.assess(word.sentence, said, mirrored = word.heard)))
            compose.waitForIdle()
            compose.onNodeWithText("/l/ dropped").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Try again").assertIsDisplayed()
            captureScreenRoboImage("build/screens/word-result.png")

            // The way back at the top, and the button at the bottom.
            compose.onAllNodesWithText("My words")[1].performClick()
            compose.onNodeWithText("2 words").assertIsDisplayed()
        }
    }

    private fun open(picture: String, check: (PracticeViewModel) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var vm: PracticeViewModel
            scenario.onActivity { vm = ViewModelProvider(it)[PracticeViewModel::class.java] }
            compose.waitForIdle()
            check(vm)
            captureScreenRoboImage("build/screens/$picture.png")
        }
    }

    /** Waits for work that goes off the main thread and comes back to it, as adding a word does. */
    private fun until(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!done()) {
            assertTrue("it never happened", System.currentTimeMillis() < deadline)
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idle()
        }
        compose.waitForIdle()
    }

    /** As if the speech model had been downloaded and had started. */
    private fun PracticeViewModel.ready() {
        put("model", ModelState.Ready)
        compose.waitForIdle()
    }

    /** Sets a piece of the view model's state that only it may set, by the name of its property. */
    private fun PracticeViewModel.put(name: String, value: Any?) {
        val field = PracticeViewModel::class.java.getDeclaredField("$name\$delegate").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (field.get(this) as MutableState<Any?>).value = value
    }
}
