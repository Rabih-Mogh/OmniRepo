package app.recitation

import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.recitation.ui.phrases
import app.recitation.ui.verses
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import java.time.LocalDate
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import android.view.View
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.foundation.layout.height
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import app.recitation.ui.LocalScreenLight
import app.recitation.ui.ScreenLight
import app.recitation.data.BrightnessEdge
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Phonemizer
import app.recitation.core.Timings
import app.recitation.core.SURAHS
import app.recitation.core.WordTiming
import app.recitation.data.Hear
import app.recitation.ui.LessonContent
import app.recitation.ui.lessonOf
import app.recitation.core.Drill
import app.recitation.core.Drills
import app.recitation.core.Family
import app.recitation.core.Topic
import app.recitation.data.Spot
import app.recitation.data.Tally
import app.recitation.ui.DrillOver
import app.recitation.ui.DrillVerdict
import app.recitation.ui.MaddContent
import app.recitation.ui.MaddsBeside
import app.recitation.ui.SpotContent
import app.recitation.data.Appearance
import app.recitation.data.Hit
import app.recitation.data.Listening
import app.recitation.data.Marks
import app.recitation.data.Pin
import app.recitation.data.Playlist
import app.recitation.data.Script
import app.recitation.data.Space
import app.recitation.data.VerseCollection
import app.recitation.data.VerseRef
import app.recitation.data.Track
import app.recitation.data.Verse
import app.recitation.data.Word
import app.recitation.player.Artwork
import app.recitation.prepare.Progress
import app.recitation.prepare.Step
import app.recitation.core.Correction
import app.recitation.core.Listened
import app.recitation.core.Awaited
import app.recitation.core.Went
import app.recitation.core.Fault
import app.recitation.core.Madd
import app.recitation.core.MaddHeard
import app.recitation.core.VoiceTake
import app.recitation.core.WordRecited
import app.recitation.ui.Exercise
import app.recitation.ui.ExerciseContent
import app.recitation.ui.PracticeTab
import app.recitation.ui.PageRecital
import app.recitation.ui.ReciteContent
import app.recitation.ui.Reciting
import app.recitation.ui.Choices
import app.recitation.ui.Doing
import app.recitation.ui.LocalDoing
import app.recitation.ui.ClearOfTheSides
import app.recitation.ui.CollectionContent
import app.recitation.ui.FollowButton
import app.recitation.ui.HomeContent
import app.recitation.ui.LastRead
import app.recitation.ui.LastReadBar
import app.recitation.ui.LocalSurahNames
import app.recitation.ui.MarkActions
import app.recitation.ui.MenuContent
import app.recitation.ui.NoRecitationBar
import app.recitation.ui.NowPlayingBar
import app.recitation.ui.RangeChooser
import app.recitation.ui.ReadingChoices
import app.recitation.ui.named
import app.recitation.ui.rule
import app.recitation.ui.focusOf
import app.recitation.ui.DrillGuide
import app.recitation.ui.DrillPips
import app.recitation.ui.CorrectionsCard
import app.recitation.ui.Teaching
import app.recitation.ui.LocalTeaching
import app.recitation.core.Case
import app.recitation.core.Measure
import androidx.compose.ui.test.assertTextEquals
import app.recitation.ui.RulePicture
import app.recitation.ui.ink
import app.recitation.ui.TajweedRulesPage
import app.recitation.ui.LocalTajweedRules
import app.recitation.ui.ReaderContent
import app.recitation.ui.OliveBoughs
import app.recitation.ui.RecitationTheme
import app.recitation.ui.RecordingsContent
import app.recitation.ui.RecordingStats
import app.recitation.ui.SavedStats
import app.recitation.ui.SavedTab
import app.recitation.ui.Shamsa
import app.recitation.ui.StatsTab
import app.recitation.ui.stageOf
import app.recitation.ui.Choosing
import app.recitation.ui.ChoiceRows
import app.recitation.ui.ExplanationContent
import app.recitation.ui.Explaining
import app.recitation.ui.LocalChoosing
import app.recitation.ui.LocalExplain
import app.recitation.ui.PackState
import app.recitation.ui.PickerContent
import app.recitation.data.Explained
import app.recitation.data.Kind
import app.recitation.data.Pack
import app.recitation.ui.Status
import app.recitation.ui.StatusActions
import app.recitation.ui.TextSizeControls
import app.recitation.ui.AppIcons
import app.recitation.ui.says
import app.recitation.ui.picture
import app.recitation.ui.WorkIcon
import app.recitation.ui.VerseMarks
import app.recitation.ui.VerseMarksContent
import com.github.takahirom.roborazzi.captureRoboImage
import kotlin.math.abs
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the real screens on the JVM (no phone needed) with made-up recordings, in English
 * and Arabic and in the day and night themes, checks what they show, and saves a picture
 * of each to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: android.content.Context get() = ApplicationProvider.getApplicationContext()

    private fun verse(translation: String, vararg words: Pair<String, String>) = Verse(words.map { Word(it.first, it.second) }, translation)

    private val fatihah = listOf(
        verse(
            "In the name of Allah, the Entirely Merciful, the Especially Merciful.",
            "بِسْمِ" to "In (the) name", "ٱللَّهِ" to "(of) Allah", "ٱلرَّحْمَـٰنِ" to "the Most Gracious", "ٱلرَّحِيمِ" to "the Most Merciful",
        ),
        verse(
            "[All] praise is [due] to Allah, Lord of the worlds -",
            "ٱلْحَمْدُ" to "All praises and thanks", "لِلَّهِ" to "(be) to Allah", "رَبِّ" to "the Lord", "ٱلْعَـٰلَمِينَ" to "of the universe",
        ),
        verse("The Entirely Merciful, the Especially Merciful,", "ٱلرَّحْمَـٰنِ" to "The Most Gracious", "ٱلرَّحِيمِ" to "the Most Merciful"),
        verse("Sovereign of the Day of Recompense.", "مَـٰلِكِ" to "(The) Master", "يَوْمِ" to "(of the) Day", "ٱلدِّينِ" to "(of) [the] Judgment"),
        verse(
            "It is You we worship and You we ask for help.",
            "إِيَّاكَ" to "You Alone", "نَعْبُدُ" to "we worship", "وَإِيَّاكَ" to "and You Alone", "نَسْتَعِينُ" to "we ask for help",
        ),
    )

    private val track = Track("a", "سورة الفاتحة | Surah Al-Fatiha", 74, surah = 1, ready = true, clarity = 0.9f)

    private val playlist = Playlist(
        "https://www.youtube.com/playlist?list=x", "القرآن الكريم كاملاً", "Alafasy",
        listOf(
            track,
            Track("b", "سورة البقرة | Surah Al-Baqarah", 8927, surah = 2, wanted = true),
            Track("c", "سورة آل عمران | Surah Al-imran", 5253, surah = 3, wanted = true),
            Track("d", "سورة النساء | Surah An-Nisa'", 5389, surah = 4),
            Track("e", "تلاوة خاشعة", 600, surah = 0),
            Track("f", "سورة الأنعام | Surah Al-An'am", 4301, surah = 6, error = "Couldn't download it. Check the connection and try again."),
            Track("g", "سورة الأعراف | Surah Al-A'raf", 5021, surah = 7, ready = true, clarity = 0.4f),
        ),
    )

    /**
     * The surah-name calligraphy the app fetches from Quran.com isn't in the repo. Point
     * SURA_NAMES_FONT at a copy to see it in the pictures; without it the names are drawn in
     * the bundled hand, as on a phone that hasn't fetched it yet.
     */
    private val surahNames = System.getenv("SURA_NAMES_FONT")?.let(::File)?.takeIf { it.exists() }?.let { FontFamily(Font(it)) }

    private fun show(picture: String, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalSurahNames provides surahNames) {
                RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$picture.png")
    }

    /** Each word a second long, its letters reached evenly through it. */
    private fun timings(verses: List<Verse>, clarity: Float = 0.9f): Timings {
        var ms = 0
        return Timings(
            verses.map { verse ->
                verse.words.map { word ->
                    val n = word.arabic.length
                    WordTiming(ms, intArrayOf(n / 3, ms, 2 * n / 3, ms + 330, n, ms + 660)).also { ms += 1000 }
                }
            },
            clarity,
        )
    }

    @Composable
    private fun Reader(
        positionMs: Int, meanings: Boolean = true, clarity: Float = 0.9f, verses: List<Verse> = fatihah, playing: Boolean = true, onAppearance: (Appearance) -> Unit = {},
    ) = ReaderContent(
        reading = Reading(1, verses, track, timings(verses, clarity)), showMeanings = meanings, playing = playing,
        position = { positionMs }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, onAppearance = onAppearance,
    )

    @Composable
    private fun Recordings(status: Status?, actions: StatusActions = StatusActions(), onCancel: (Track) -> Unit = {}) =
        RecordingsContent(playlist, status, actions, {}, {}, {}, onCancel, { _, _ -> }, {}, {})

    @Composable
    private fun Home(tab: Int, playlists: List<Playlist> = emptyList(), status: Status? = null) =
        HomeContent(tab, {}, playlists, status, StatusActions(), recited = setOf(1, 3, 4, 8), onSurah = {}, onOpen = {}, onAdd = {}, unheard = setOf(4), queued = setOf(5))

    /** What the app is at is shown in pictures: every step and every state of waiting has one of its own. */
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun everyKindOfWorkHasItsOwnPicture() {
        val steps = Step.entries.map { Status.Working(Progress("b", it, 0.6f), null, surah = 2) }
        val states = listOf(Status.Starting, Status.Paused, Status.WaitingForNetwork, Status.Refused)
        val all: List<Status> = steps + states
        // No two look alike: the icon and the small one at its corner together tell them apart.
        assertEquals(all.size, all.map { it.picture().let { p -> p.icon.name to p.badge?.name } }.toSet().size)
        compose.setContent {
            RecitationTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (status in all) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                WorkIcon(status.picture(), null, size = 40.dp)
                                Text(status.says(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        // The marks under a surah's number, and beside a recording.
                        for ((icon, says) in listOf(AppIcons.Sound to "Listened to the end", AppIcons.SoundPart to "Listening left off part-way", AppIcons.Hourglass to "Waiting its turn")) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary) }
                                Text(says, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/doing-legend.png")
    }

    /** Every icon the app draws, each with a number and its name, on one sheet to look them over. */
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun everyIconInTheApp() {
        val own = AppIcons::class.java.declaredFields.filter { it.type == androidx.compose.ui.graphics.vector.ImageVector::class.java }
            .map { it.isAccessible = true; it.name to it.get(AppIcons) as androidx.compose.ui.graphics.vector.ImageVector }
        val stock = listOf("Back" to Icons.AutoMirrored.Filled.ArrowBack, "More" to Icons.Filled.MoreVert)
        val all = own + stock
        assertTrue("found ${all.size}", all.size > 30)
        compose.setContent {
            RecitationTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (row in all.withIndex().chunked(5)) {
                            Row(Modifier.fillMaxWidth()) {
                                for ((i, icon) in row) {
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(icon.second, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge)
                                        Text(icon.first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/every-icon.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePractiseTabOffersRecitingAndTheVoiceExercises() {
        var recite = false
        var chosen: Exercise? = null
        show("en-day-practise") {
            HomeContent(
                4, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {},
                practice = { modifier ->
                    PracticeTab(mapOf(Exercise.BREATH to 14.2f, Exercise.STEADY to 18f), onRecite = { recite = true }, onExercise = { chosen = it }, modifier = modifier)
                },
            )
        }
        compose.onNodeWithText("Practise").assertIsDisplayed()
        // Reciting a verse and being corrected heads the tab, larger than anything under it.
        compose.onNodeWithText("Recite and be corrected").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("recite-go").performScrollTo().performClick()
        assertTrue(recite)
        // The voice is trained under its condition, and without any melody being taught.
        // The voice exercises come after the tajweed ones, further down the tab.
        compose.onNodeWithText("Tajweed comes first", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("14.2 s").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("± 18 cents").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("A steady note").performScrollTo().performClick()
        assertTrue(chosen == Exercise.STEADY)
    }

    /** A voice holding a note about 196 Hz, wavering a little, for some seconds, as the looks at it would read. */
    private fun heldNote(looks: Int = 320) = FloatArray(looks) { 196f * Math.pow(2.0, 0.012 * kotlin.math.sin(it / 9.0)).toFloat() }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVoiceExerciseDrawsTheVoiceAndSaysHowSteadyItWas() {
        val pitches = heldNote()
        var toggled = false
        show("en-day-voice-steady") {
            ExerciseContent(
                Exercise.STEADY, listening = false, pitches = pitches.toList(), take = VoiceTake(pitches, FloatArray(pitches.size) { 0.1f }),
                best = 12f, problem = null, onToggle = { toggled = true }, onBack = {},
            )
        }
        compose.onNodeWithText("A steady note").assertIsDisplayed()
        // The note strayed about a seventh of a semitone: steady, and said so.
        compose.onNodeWithText("± 10 cents").assertIsDisplayed()
        compose.onNodeWithText("Very steady").assertIsDisplayed()
        compose.onNodeWithText("Best so far: ± 12 cents").assertIsDisplayed()
        compose.onNodeWithContentDescription("Start").performClick()
        assertTrue(toggled)
    }

    @Test
    @Config(qualifiers = "ar-rSA-w411dp-h891dp-night-420dpi")
    fun theRangeExerciseInArabicByNight() {
        val slide = FloatArray(300) { 110f * Math.pow(2.0, 17.0 / 12 * it / 300).toFloat() }
        show("ar-night-voice-range") {
            ExerciseContent(
                Exercise.RANGE, listening = true, pitches = slide.toList(), take = VoiceTake(slide, FloatArray(slide.size) { 0.1f }),
                best = 0f, problem = null, onToggle = {}, onBack = {},
            )
        }
        compose.onNodeWithText("مدى الصوت").assertIsDisplayed()
        compose.onNodeWithText("القرار").assertIsDisplayed()
        compose.onNodeWithText("الجواب").assertIsDisplayed()
        // While it listens the button is the one that stops it.
        compose.onNodeWithContentDescription("توقّف").assertIsDisplayed()
    }

    /** 1:2 as recited with two things to go over: ح said as ه in its first word, and the madd of its last word not held. */
    private val recitedWithMistakes = listOf(
        WordRecited(0, false, listOf(Correction(Fault.LETTER, clear = true, wanted = "ح", heard = "ه")), emptyList()),
        WordRecited(1, false, emptyList(), emptyList()),
        WordRecited(2, false, emptyList(), emptyList()),
        WordRecited(3, false, listOf(Correction(Fault.MADD_SHORT, clear = false, madd = Madd.MUTTASIL, wantedCounts = 4, heardCounts = 2)), listOf(MaddHeard(Madd.ARID, 4))),
    )

    @Composable
    private fun Recite(state: Reciting, needsModel: Boolean = false, verse: Int = 2, reached: Int = -1, onMic: () -> Unit = {}, onFetch: () -> Unit = {}) = ReciteContent(
        app.recitation.core.SURAHS[0], verse, fatihah[verse - 1], state, needsModel, onMic, onFetch, onPrevious = {}, onNext = {}, onBack = {}, reached = reached,
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-420dpi")
    fun thePractiseTabOffersTheTajweedExercises() {
        var drilled: Pair<Topic, String>? = null
        var started = ""
        val tally = Tally(
            mapOf(Topic.IKHFA to 5, Topic.MADD_MUTTASIL to 3, Topic.LETTERS to 1), listOf(Drill(78, 2, Topic.IKHFA), Drill(1, 6, Topic.LETTERS, "صس")),
            learned = setOf("GHUNNAH", "QALQALAH", "LETTERS:قك"), best = mapOf("IKHFA" to (5 to 8), "GHUNNAH" to (7 to 8)),
        )
        show("en-day-practise-tajweed") {
            HomeContent(
                4, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {},
                practice = { modifier ->
                    PracticeTab(
                        emptyMap(), onRecite = {}, onExercise = {}, modifier = modifier, tally = tally, canEcho = true,
                        onLesson = { topic, letters -> drilled = topic to letters }, onWeak = { started = "weak" }, onMadd = { started = "madd" },
                        onSpot = { started = "spot" }, onEcho = { started = "echo" },
                    )
                },
            )
        }
        // A lesson for each rule, by the rule's own name with the dot of its colour, ticked once it is learned; and one for each pair of letters.
        compose.onNodeWithTag("lesson-IKHFA").assertIsDisplayed()
        compose.onNodeWithText("2 of 10 learned").assertIsDisplayed()
        // What the count counts is said when asked for, and a rule not yet learned shows the best its exercise has gone.
        compose.onNodeWithTag("learned-how").assertDoesNotExist()
        compose.onNodeWithTag("learned-how-open").performScrollTo().performClick()
        compose.onNodeWithText("A rule is ticked once 6 of the 8 verses of its exercise are sound in one sitting.", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("best-IKHFA", useUnmergedTree = true).assertTextEquals("5/8")
        compose.onNodeWithTag("best-GHUNNAH", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("lesson-QALQALAH").performClick()
        assertEquals(Topic.QALQALAH to "", drilled)
        compose.onNodeWithTag("pair-قك").performScrollTo().performClick()
        assertEquals(Topic.LETTERS to "قك", drilled)
        compose.onNodeWithTag("stops-go").performScrollTo().performClick()
        assertEquals(Topic.STOP to "", drilled)
        // What the reader has been corrected on most, and the way to go over it.
        compose.onNodeWithTag("weak-go").performScrollTo().performClick()
        assertEquals("weak", started)
        for (go in listOf("madd", "spot", "echo")) {
            compose.onNodeWithTag("$go-go").performScrollTo().performClick()
            assertEquals(go, started)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-420dpi")
    fun theLessonsCardAndTheWeakSpotsBesideItTurnToArabicAndTheRestOfTheTabStaysAsThePhoneIs() {
        var language: String? by mutableStateOf(null)
        show("en-day-practise-in-arabic") {
            CompositionLocalProvider(LocalTeaching provides Teaching(language) { language = it }) {
                PracticeTab(emptyMap(), onRecite = {}, onExercise = {}, tally = Tally(learned = setOf("GHUNNAH")), canEcho = false)
            }
        }
        // As the phone is, to begin with: the rules by their names in Latin letters.
        compose.onNodeWithText("Learn tajweed").assertIsDisplayed()
        compose.onNodeWithText("Iqlab").assertIsDisplayed()
        compose.onNodeWithTag("teach-switch").assertTextEquals("العربية").performClick()
        assertEquals("ar", language)
        // The card is in Arabic now, the rules by their own names, and reads from the right.
        compose.onNodeWithText("تعلَّم التجويد").assertIsDisplayed()
        compose.onNodeWithText("الإقلاب").assertIsDisplayed()
        compose.onNodeWithText("Iqlab").assertDoesNotExist()
        val arabic = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(java.util.Locale("ar")) })
        compose.onNodeWithTag("learned-count").assertTextEquals(arabic.getString(R.string.practice_learned, 1, 10))
        assertTrue(compose.onNodeWithTag("teach-switch").fetchSemanticsNode().boundsInRoot.left < compose.onNodeWithText("تعلَّم التجويد").fetchSemanticsNode().boundsInRoot.left)
        // So do the first two exercises under it, the second of which names the rules too.
        compose.onNodeWithText(arabic.getString(R.string.practice_weak_title)).performScrollTo().assertIsDisplayed()
        // The rest stays in the phone's language.
        compose.onNodeWithText(context.getString(R.string.practice_stops_title)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.practice_pairs_title)).performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/en-day-practise-in-arabic.png")
        compose.onNodeWithTag("teach-switch").assertTextEquals("English").performClick()
        assertEquals("en", language)
        compose.onNodeWithText("Iqlab").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h2300dp-420dpi")
    fun aRuleIsTaughtBeforeItIsPractised() {
        var heard: Hear? = null
        var practise = false
        val hears = listOf(
            Hear("مِن قَبْلِ", File("a.m4a"), 12_000, 14_000, Case(app.recitation.core.Rule.IKHFA, "مِن", "ن", "ق", heavy = true)),
            Hear("أَنتُمْ", File("a.m4a"), 40_000, 41_500, Case(app.recitation.core.Rule.IKHFA, "أَنتُمْ", "ن", "ت", stopped = true)),
        )
        // The lesson's third step, seeing and hearing it.
        show("en-day-lesson") { LessonContent(Topic.IKHFA, "", hears, learned = true, onHear = { heard = it }, onPractise = { practise = true }, onBack = {}, startStep = 2) }
        // The rule in pictures comes first: the mouth as it is made, beside the mouth of a clear nun, and the example laid out in time.
        val pictureAt = compose.onNodeWithTag("rule-picture").fetchSemanticsNode().boundsInRoot.top
        assertEquals(2, compose.onAllNodesWithTag("mouth").fetchSemanticsNodes().size)
        compose.onNodeWithText("The hidden nun").assertIsDisplayed()
        // What each part of the mouth does is said beside it: the tongue's tip and its back, the lips, the nose, and for how long.
        compose.onNodeWithText("What each part of the mouth does").assertIsDisplayed()
        for (part in listOf("Back of the tongue", "Lips", "For how long")) compose.onNodeWithText(part).assertIsDisplayed()
        assertEquals(2, compose.onAllNodesWithText("Tip of the tongue").fetchSemanticsNodes().size)
        compose.onNodeWithText("Apart. They never close.").assertIsDisplayed()
        compose.onNodeWithTag("strip").assertIsDisplayed()
        // Then the reciter's voice, before anything is said about the rule.
        val hearAt = compose.onAllNodesWithTag("lesson-hear").onFirst().fetchSemanticsNode().boundsInRoot.top
        assertTrue(pictureAt < hearAt)
        // Then how it is said, and the slip most often made.
        compose.onNodeWithText("shape the mouth for the letter that follows", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The common slip").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Learned").assertIsDisplayed()
        // Words from the reader's own recordings that show it, each played at a tap. Nothing is said of them before that.
        compose.onNodeWithTag("lesson-case").assertDoesNotExist()
        compose.onAllNodesWithTag("lesson-hear").onFirst().performScrollTo().performClick()
        assertEquals(12_000, heard?.fromMs)
        // Once one is played, what makes those very words an example stands under it: which letter, before which, and what that asks.
        compose.onNodeWithTag("lesson-case").assertTextEquals(
            "«مِن»: its nun comes before ق, one of the fifteen letters of ikhfa. The nun is hidden: two counts in the nose, with the tongue kept off the gum. ق is a heavy letter, so the nasal sound before it is heavy too.",
        )
        // And the other's own, when that one is played.
        compose.onAllNodesWithTag("lesson-hear")[1].performClick()
        compose.onNodeWithTag("lesson-case").assertTextEquals(
            "«أَنتُمْ»: its nun comes before ت, one of the fifteen letters of ikhfa. The nun is hidden: two counts in the nose, with the tongue kept off the gum.",
        )
        compose.onRoot().captureRoboImage("build/screens/en-day-lesson-case.png")
        // After the third step comes saying it: the rule's exercise.
        compose.onNodeWithTag("lesson-practise").performClick()
        assertTrue(practise)
        // The first step says what the rule is and when it comes; the steps are gone between from the top, or by Next and Back.
        compose.onNodeWithTag("lesson-step-0").performClick()
        compose.onNodeWithTag("lesson-what").assertIsDisplayed()
        compose.onNodeWithText("When").assertIsDisplayed()
        compose.onNodeWithTag("lesson-next").performClick()
        compose.onNodeWithTag("lesson-spot").assertIsDisplayed()
        compose.onNodeWithTag("lesson-examples").assertExists()
        compose.onNodeWithTag("lesson-back").performClick()
        compose.onNodeWithTag("lesson-what").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h4300dp-420dpi")
    fun everyNasalRuleAndTheEchoHaveTheirPictures() {
        show("en-day-pictures-nasal") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                for (topic in listOf(Topic.GHUNNAH, Topic.IKHFA, Topic.IQLAB, Topic.IDGHAM, Topic.QALQALAH)) {
                    Text(topic.named(), style = MaterialTheme.typography.titleSmall)
                    RulePicture(topic, "", topic.ink()!!)
                }
            }
        }
        // A mouth for each of the two letters of the ghunnah, two for the hidden nun beside the clear one, one for the nun
        // turned, two for the nun merged (with its nasal sound and without), one for the echo.
        assertEquals(8, compose.onAllNodesWithTag("mouth").fetchSemanticsNodes().size)
        // And beside every one of them, what each part of the mouth does.
        assertEquals(8, compose.onAllNodesWithTag("mouth-parts").fetchSemanticsNodes().size)
        compose.onNodeWithText("Pressed on the gum behind the upper front teeth, and kept there.").assertIsDisplayed()
        compose.onNodeWithText("Near the gum and not touching it. It waits close to where the next letter is made.").assertIsDisplayed()
        compose.onNodeWithText("Closed lightly, as for a mim, without pressing. Then they open on the ب.").assertIsDisplayed()
        compose.onNodeWithText("Nothing. All of the sound leaves by the mouth.").assertIsDisplayed()
        compose.onNodeWithText("It springs open at once. That is the bounce.").assertIsDisplayed()
        // An example in time for each, two where the rule has two cases.
        assertEquals(7, compose.onAllNodesWithTag("strip").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h5200dp-420dpi")
    fun everyMaddIsLaidOutInItsCounts() {
        show("en-day-pictures-madd") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                for (topic in listOf(Topic.MADD_NATURAL, Topic.MADD_MUNFASIL, Topic.MADD_MUTTASIL, Topic.MADD_LAZIM, Topic.MADD_ARID)) {
                    Text(topic.named(), style = MaterialTheme.typography.titleSmall)
                    RulePicture(topic, "", topic.ink()!!)
                }
            }
        }
        assertEquals(5, compose.onAllNodesWithTag("strip").fetchSemanticsNodes().size)
        // Every madd is held in one of three mouths, each with what its parts do: an alif, a و and a ي.
        assertEquals(15, compose.onAllNodesWithTag("mouth").fetchSemanticsNodes().size)
        assertEquals(5, compose.onAllNodesWithText("Rounded and pushed forward, and they stay so.").fetchSemanticsNodes().size)
        assertEquals(5, compose.onAllNodesWithText("Drops. The mouth is open.").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h2500dp-night-420dpi")
    fun everyPairOfLettersHasItsTwoMouthsByNightInArabic() {
        show("ar-night-pictures-pairs") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                for (pair in Drills.PAIRS) RulePicture(Topic.LETTERS, pair, MaterialTheme.colorScheme.primary)
            }
        }
        assertEquals(14, compose.onAllNodesWithTag("mouth").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h2300dp-night-420dpi")
    fun aLessonByNightInArabic() {
        var counted = false
        // Its third step: how it looks, sounds and is said.
        show("ar-night-lesson") { LessonContent(Topic.MADD_LAZIM, "", emptyList(), learned = false, onHear = {}, onPractise = {}, onBack = {}, onCount = { counted = true }, startStep = 2) }
        compose.onNodeWithText("ستّ حركات دائماً", substring = true).assertIsDisplayed()
        // A madd is laid out in its counts, and can be counted aloud from its lesson.
        compose.onNodeWithTag("strip").assertIsDisplayed()
        compose.onNodeWithTag("lesson-count").performClick()
        assertTrue(counted)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h2100dp-420dpi")
    fun aLessonAndItsCorrectionsCanBeHadInArabicOnAPhoneInEnglish() {
        var language: String? by mutableStateOf(null)
        show("en-day-lesson-in-arabic") {
            CompositionLocalProvider(LocalTeaching provides Teaching(language) { language = it }) {
                LessonContent(Topic.IQLAB, "", emptyList(), learned = false, onHear = {}, onPractise = {}, onBack = {})
            }
        }
        // In the app's language until the reader chooses: the switch offers Arabic.
        compose.onNodeWithText("When").assertIsDisplayed()
        compose.onNodeWithTag("teach-switch").assertTextEquals("العربية").performClick()
        assertEquals("ar", language)
        // Now the lesson is in Arabic, laid out from the right, and the switch offers English.
        compose.onNodeWithText("متى").assertIsDisplayed()
        compose.onNodeWithText("When").assertDoesNotExist()
        assertTrue(compose.onNodeWithTag("teach-switch").fetchSemanticsNode().boundsInRoot.left < compose.onNodeWithText("متى").fetchSemanticsNode().boundsInRoot.left)
        compose.onRoot().captureRoboImage("build/screens/en-day-lesson-in-arabic.png")
        // So is how it is said, on the lesson's third step.
        compose.onNodeWithTag("lesson-step-2").performClick()
        compose.onNodeWithText("انطق ميماً مكان النون", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("lesson-step-0").performClick()
        compose.onNodeWithTag("teach-switch").assertTextEquals("English").performClick()
        assertEquals("en", language)
        compose.onNodeWithText("When").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whileTheReaderRecitesTheLetterBeingSaidIsLitAndTheLevelOfTheirVoiceShows() {
        // 1:2, the reader half way through its third word.
        show("en-day-recite-live") {
            ReciteContent(
                app.recitation.core.SURAHS[0], 2, fatihah[1], Reciting.Listening, needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {},
                reached = 2, reachedPart = 0.6f, level = 0.7f,
            )
        }
        compose.onNodeWithTag("reciting-word").assertIsDisplayed()
        // How loud the phone hears them, and that it stops by itself.
        compose.onNodeWithTag("mic-level").assertIsDisplayed()
        compose.onNodeWithText("It stops by itself when you fall silent", substring = true).assertIsDisplayed()
        // The letter being said in «رَبِّ»: the second, with its signs.
        assertEquals("بِّ", app.recitation.core.Spoken.letter("رَبِّ", 0.6f)?.let { "رَبِّ".substring(it.first, it.last + 1) })
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aWordToGoOverCanBePlayedBackAsTheReaderSaidIt() {
        // 1:2 recited with its last madd held short: that word is where it is in the take, from 3.1 s to 4.4 s.
        val heard = List(4) { w ->
            WordRecited(
                w, false, if (w == 3) listOf(Correction(Fault.MADD_SHORT, clear = false, madd = Madd.ARID, wantedCounts = 4, heardCounts = 1)) else emptyList(), emptyList(),
                heardFrom = if (w == 3) 3.1f else w.toFloat(), heardUntil = if (w == 3) 4.4f else w + 1f,
            )
        }
        var played: WordRecited? = null
        show("en-day-recite-play-back") {
            ReciteContent(
                app.recitation.core.SURAHS[0], 2, fatihah[1], Reciting.Heard(heard), needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {},
                onPlayBack = { played = it },
            )
        }
        compose.onNodeWithText("Play back how you said it").performClick()
        assertEquals(3, played?.index)
        assertEquals(3.1f, played?.heardFrom)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whereTheReadersVoiceIsNotAtHandThereIsNothingToPlayBack() {
        // On the page of a surah the card stands by itself, with no take to play from; and a word whose place in the take isn't known has none.
        val word = WordRecited(1, false, listOf(Correction(Fault.GHUNNAH_SHORT, clear = false, wanted = "ن")), emptyList())
        compose.setContent { RecitationTheme { Column { CorrectionsCard(word) } } }
        compose.onNodeWithTag("play-back").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aCorrectionIsInTheLanguageChosenForTeaching() {
        val word = WordRecited(1, false, listOf(Correction(Fault.GHUNNAH_SHORT, clear = false, wanted = "ن")), emptyList())
        show("en-day-correction-in-arabic") {
            CompositionLocalProvider(LocalTeaching provides Teaching("ar")) { Column(Modifier.padding(16.dp)) { CorrectionsCard(word, switch = true) } }
        }
        // What is to go over, and how, in Arabic; and the way back to English on the card itself.
        val arabic = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(java.util.Locale("ar")) })
        compose.onNodeWithText(arabic.getString(R.string.fault_ghunnah_short)).assertIsDisplayed()
        compose.onNodeWithText(arabic.getString(R.string.fault_ghunnah_short_how)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.fault_ghunnah_short)).assertDoesNotExist()
        compose.onNodeWithTag("teach-switch").assertTextEquals("English")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1500dp-420dpi")
    fun twoLettersMadeCloseTogetherAreTaughtSideBySide() {
        show("en-day-lesson-pair") { LessonContent(Topic.LETTERS, "قك", emptyList(), learned = false, onHear = {}, onPractise = {}, onBack = {}, startStep = 2) }
        // The two mouths side by side, each with its letter; then where each is made, and how they differ.
        assertEquals(2, compose.onAllNodesWithTag("mouth").fetchSemanticsNodes().size)
        compose.onNodeWithText("Very back of the tongue").assertIsDisplayed()
        compose.onNodeWithText("ق is the deepest part of the tongue", substring = true).assertIsDisplayed()
        compose.onNodeWithText("ك is the back of the tongue", substring = true).assertIsDisplayed()
        compose.onNodeWithText("How they differ").assertIsDisplayed()
    }

    @Test
    fun everyTopicHasALesson() {
        for (topic in Topic.entries) {
            if (topic == Topic.LETTERS) for (pair in Drills.PAIRS) assertTrue(lessonOf(topic, pair).examples.isNotEmpty()) else assertTrue(lessonOf(topic).examples.isNotEmpty())
        }
        // The seven pairs have seven lessons, no two the same.
        assertEquals(7, Drills.PAIRS.map { lessonOf(Topic.LETTERS, it).how }.toSet().size)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVerseCanBeHeardFromTheReciterBeforeItIsRecited() {
        var heard = 0
        show("en-day-drill-hear") {
            ReciteContent(
                app.recitation.core.SURAHS[0], 2, fatihah[1], Reciting.Idle, needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {},
                title = "Ghunnah of a doubled n or m", how = "Recite this verse. Only Ghunnah of a doubled n or m is judged.", onHear = { heard++ },
            )
        }
        compose.onNodeWithText("Hear the reciter").performClick()
        assertEquals(1, heard)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whereNoRecordingHasTheVerseThereIsNothingToHear() {
        compose.setContent {
            RecitationTheme {
                ReciteContent(app.recitation.core.SURAHS[0], 2, fatihah[1], Reciting.Idle, needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {})
            }
        }
        compose.onNodeWithTag("hear-reciter").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theRecitersMaddsCanBeHeardFromTheTableOfTheirLengths() {
        var asked: Topic? = null
        show("en-day-madd-hear") {
            MaddContent(4, 0.5f, listening = false, seconds = 0f, holds = emptyList(), problem = null, onTarget = {}, onPace = {}, onToggle = {}, onBack = {}, onHearMadd = { asked = it })
        }
        compose.onNodeWithTag("madd-row-MADD_LAZIM").performClick()
        assertEquals(Topic.MADD_LAZIM, asked)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aGoThatWasNotSoundIsTaughtAgainThereAndThen() {
        val drill = Drill(1, 2, Topic.QALQALAH)
        var heard = 0
        show("en-day-drill-taught") { Column(Modifier.padding(16.dp)) { DrillVerdict(drill, Went.MISSED, onHear = { heard++ }) } }
        compose.onNodeWithText("To go over: Qalqalah").assertIsDisplayed()
        compose.onNodeWithText("It is not a vowel", substring = true).assertIsDisplayed()
        // And in the reciter's voice: the words it was about, as he says them.
        compose.onNodeWithText("Hear how the reciter says it").performClick()
        assertEquals(1, heard)
    }

    /** A drill's page as [DrillScreen] puts it together, with what was heard given. */
    @Composable
    private fun Drilled(drill: Drill, verse: Verse, heard: List<WordRecited>?, results: Map<Int, Went> = emptyMap(), at: Int = 2) {
        val ink = drill.topic.ink() ?: MaterialTheme.colorScheme.primary
        val focus = focusOf(context, drill, verse)
        val seen = heard?.let { Drills.only(drill, it) }
        ReciteContent(
            app.recitation.core.SURAHS[drill.surah - 1], drill.verse, verse, seen?.let { Reciting.Heard(it) } ?: Reciting.Idle,
            needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {},
            title = drill.topic.named(drill.letters), subtitle = "3 of 8 · verse ${drill.verse}",
            verdict = { DrillVerdict(drill, Drills.went(drill, heard.orEmpty()), verse = verse, words = seen.orEmpty()) },
            stopAfter = drill.stopAfter, canPrevious = true, canNext = true, focus = focus, focusInk = ink,
            top = { DrillPips(results, 8, at) }, guide = { DrillGuide(drill.topic, drill.letters, ink) },
            summary = false, card = drill.topic.rule() == null,
        )
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun beforeAVerseIsRecitedForARuleItsLettersAreInTheRulesColourAndTheRuleIsShown() {
        // 112:3 for its echo: «يَلِدْ» and «يُولَدْ» end on a د that is let go with a bounce.
        val drill = Drill(112, 3, Topic.QALQALAH)
        assertEquals(listOf(emptyList(), listOf("يَلِدْ".length - 2..<"يَلِدْ".length), emptyList(), listOf("يُولَدْ".length - 2..<"يُولَدْ".length)), focusOf(context, drill, ruled[3]))
        show("en-day-drill-before") { Drilled(drill, ruled[3], null, mapOf(0 to Went.SOUND, 1 to Went.MISSED)) }
        // What to do, in a line, and that nothing else is judged. The rule's example in time is the lesson's: a tap away here.
        compose.onNodeWithText("Let each coloured letter go with a small bounce, and no vowel.").assertIsDisplayed()
        compose.onNodeWithText("Only this is judged here.", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("strip").assertDoesNotExist()
        compose.onNodeWithTag("drill-remind").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("strip").assertExists()
        // How the exercise stands, and how many sound goes make the rule learned.
        compose.onNodeWithText("1 sound, 6 needed").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun aDrillJudgesAVerseForItsRuleAlone() {
        // 1:2 recited for its ghunnah, which was sound; the madd it ends on was held short, and a vowel was said for another.
        val ghunnah = Awaited(0, 4, Listened.GHUNNAH, 1, 4, symbol = 'ل')
        val arid = Awaited(4, 8, Listened.MADD, 3, 4, Madd.ARID, 'ي')
        val heard = List(4) { w ->
            when (w) {
                1 -> WordRecited(w, false, emptyList(), emptyList(), listened = listOf(ghunnah), measures = listOf(Measure(ghunnah, 4, 4, null)))
                2 -> WordRecited(w, false, listOf(Correction(Fault.VOWEL, clear = true, wanted = "َ", heard = "ِ")), emptyList())
                3 -> WordRecited(w, false, listOf(Correction(Fault.MADD_SHORT, clear = false, madd = Madd.ARID, wantedCounts = 4, heardCounts = 1)), listOf(MaddHeard(Madd.ARID, 2)), listened = listOf(arid), measures = listOf(Measure(arid, 1, 4, Fault.MADD_SHORT)))
                else -> WordRecited(w, false, emptyList(), emptyList())
            }
        }
        show("en-day-drill") { Drilled(Drill(1, 2, Topic.GHUNNAH), fatihah[1], heard, mapOf(2 to Went.SOUND)) }
        compose.onNodeWithText("Sound: Ghunnah of a doubled n or m").assertIsDisplayed()
        // The place of the ghunnah, as it was heard.
        compose.onNodeWithTag("rule-results").assertIsDisplayed()
        compose.onNodeWithText("held in full").assertIsDisplayed()
        // Nothing of the madd or of the vowel: no word is marked for them, none is counted, and nothing is said of them.
        compose.onNodeWithText("words sound", substring = true).assertDoesNotExist()
        compose.onNodeWithText("held too short", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("rule-family").assertDoesNotExist()
        compose.onNodeWithText("Tap a marked word", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1100dp-420dpi")
    fun aRuleThatWasMissedIsShownPlaceByPlaceAsItWasHeard() {
        // 1:2 recited for the madd it ends on, which was held for one count of the four it is due.
        val arid = Awaited(4, 8, Listened.MADD, 3, 4, Madd.ARID, 'ي')
        val heard = List(4) { w ->
            if (w == 3) WordRecited(w, false, listOf(Correction(Fault.MADD_SHORT, clear = false, madd = Madd.ARID, wantedCounts = 4, heardCounts = 1)), listOf(MaddHeard(Madd.ARID, 2)), listened = listOf(arid), measures = listOf(Measure(arid, 1, 4, Fault.MADD_SHORT)))
            else WordRecited(w, false, emptyList(), emptyList())
        }
        show("en-day-drill-missed") { Drilled(Drill(1, 2, Topic.MADD_ARID), fatihah[1], heard, mapOf(0 to Went.SOUND, 1 to Went.SOUND, 2 to Went.MISSED)) }
        compose.onNodeWithText("To go over: Madd ‘arid lis-sukun").assertIsDisplayed()
        compose.onNodeWithText("1 of 4 counts").assertIsDisplayed()
        // It is taught again there and then, with its example in time under it.
        compose.onNodeWithTag("drill-teach").assertIsDisplayed()
        compose.onNodeWithText("2 sound, 6 needed").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1000dp-420dpi")
    fun aDrillOnAPairOfLettersTellsOnlyOfThatPair() {
        // 1:6 recited for ص and س: a س was said for the ص, and a madd was held short besides.
        val heard = List(3) { w ->
            when (w) {
                1 -> WordRecited(w, false, listOf(Correction(Fault.LETTER, clear = true, wanted = "ص", heard = "س"), Correction(Fault.MADD_SHORT, clear = false, madd = Madd.NATURAL, wantedCounts = 2, heardCounts = 0)), emptyList(), wanted = "صصِرَااطَ")
                else -> WordRecited(w, false, emptyList(), emptyList())
            }
        }
        val verse = verse("Guide us to the straight path -", "ٱهْدِنَا" to "Guide us", "ٱلصِّرَٰطَ" to "(to) the path", "ٱلْمُسْتَقِيمَ" to "the straight")
        show("en-day-drill-letters") { Drilled(Drill(1, 6, Topic.LETTERS, "صس"), verse, heard) }
        compose.onNodeWithText("To go over: ص · س").assertIsDisplayed()
        // The letter said for another is told as for any verse; the madd is not.
        compose.onNodeWithText("Clear mistake").assertIsDisplayed()
        compose.onNodeWithText("Fine point").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRuleInAWordThatWasNotSaidIsNotJudged() {
        // 1:2 recited for its ghunnah, but only its first word was said: the word with the ghunnah wasn't, so
        // there is nothing to say of the ghunnah. The words not said are told as that, and as nothing else.
        val unsaid = listOf(Correction(Fault.WORD_MISSING, clear = true))
        val heard = List(4) { w -> WordRecited(w, false, if (w == 0) emptyList() else unsaid, emptyList()) }
        val drill = Drill(1, 2, Topic.GHUNNAH)
        assertEquals(Went.UNHEARD, Drills.went(drill, heard))
        show("en-day-drill-unheard") { Drilled(drill, fatihah[1], heard) }
        compose.onNodeWithText("Not heard: Ghunnah of a doubled n or m.", substring = true).assertIsDisplayed()
        // Nothing is taught over it: there was no mistake.
        compose.onNodeWithTag("drill-teach").assertDoesNotExist()
        compose.onNodeWithTag("hear-it").assertDoesNotExist()
        compose.onNodeWithTag("rule-family").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aStopIsMarkedOnTheWordToStopOn() {
        // 2:8, to be stopped in after its fifth word.
        val drill = Drill(2, 8, Topic.STOP, stopAfter = 4)
        show("en-day-drill-stop") {
            ReciteContent(
                app.recitation.core.SURAHS[1], 8, ruled[1], Reciting.Idle, needsModel = false, onMic = {}, onFetch = {}, onPrevious = {}, onNext = {}, onBack = {},
                title = "Stopping on a word", how = "Recite this verse and stop on the marked word; then carry on, from a word or two back if you like.", stopAfter = drill.stopAfter,
            )
        }
        compose.onNodeWithTag("stop-here", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("stop on the marked word", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun anExerciseEndsWithHowManyOfItsVersesWereSound() {
        var again = false
        val drills = listOf(Drill(78, 2, Topic.IKHFA), Drill(78, 5, Topic.IKHFA), Drill(79, 3, Topic.IKHFA))
        show("en-day-drill-over") { DrillOver("Ikhfa’ haqiqi", drills, mapOf(0 to Went.SOUND, 1 to Went.MISSED, 2 to Went.UNHEARD), onAgain = { again = true }, onBack = {}) }
        compose.onNodeWithText("1 of 3 sound").assertIsDisplayed()
        // And whether that makes the rule learned: three in four, so all three here.
        compose.onNodeWithText("1 of 3 sound. It takes 3 for the rule to count as learned.").assertIsDisplayed()
        compose.onNodeWithText("Once more").performClick()
        assertTrue(again)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aMaddIsCountedAsItIsHeld() {
        var target = 4
        // Aiming for four counts at half a second a count; two holds so far, and the third 1.6 s in.
        show("en-day-madd-holding") {
            MaddContent(4, 0.5f, listening = true, seconds = 1.6f, holds = listOf(2.1f, 1.4f), problem = null, onTarget = { target = it }, onPace = {}, onToggle = {}, onBack = {})
        }
        compose.onNodeWithText("3.2 counts").assertIsDisplayed()
        compose.onNodeWithTag("madd-6").performClick()
        assertEquals(6, target)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aHoldThatEndsIsJudgedAgainstTheCountsAimedFor() {
        show("en-day-madd-held") {
            MaddContent(4, 0.5f, listening = true, seconds = 0f, holds = listOf(2.1f, 1.4f, 2.0f, 2.9f), problem = null, onTarget = {}, onPace = {}, onToggle = {}, onBack = {})
        }
        // The last hold was 2.9 s: nearly six counts, past the four aimed for.
        compose.onNodeWithText("5.8 counts").assertIsDisplayed()
        compose.onNodeWithText("Past 4").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theRuleInAWordIsSpottedAmongFour() {
        val spots = listOf(
            Spot(2, 8, ruled[1].words[4].arabic, Family.MADD_TABII, listOf(Family.NASAL, Family.MADD_TABII, Family.ECHO, Family.HEAVY), rule = app.recitation.core.Rule.MADD_TABII),
            Spot(1, 2, fatihah[1].words[2].arabic, Family.HEAVY, listOf(Family.HEAVY, Family.NASAL, Family.ECHO, Family.MADD_WAJIB)),
        )
        show("en-day-spot") { SpotContent(spots, onPlay = {}, onBack = {}) }
        compose.onNodeWithText("Which rule is in this word?").assertIsDisplayed()
        // A wrong answer shows the right one, and what that family of rules is.
        compose.onNodeWithTag("spot-NASAL").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-spot-answered.png")
        compose.onNodeWithTag("spot-note", useUnmergedTree = true).assertIsDisplayed()
        // It is taught: the rule by its name, and what the rule is.
        compose.onAllNodesWithText("Madd tabi‘i", useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithTag("spot-next").performClick()
        compose.onNodeWithTag("spot-HEAVY").performClick()
        compose.onNodeWithTag("spot-next").performClick()
        compose.onNodeWithText("1 of 2 sound").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theRecitersMaddsStandBesideTheReaders() {
        // 2:8, stopped on: the reciter held the madd of its last word for four counts, the reader for two.
        fun words(counts: Int) = List(11) { w -> WordRecited(w, false, emptyList(), if (w == 10) listOf(MaddHeard(Madd.ARID, counts)) else emptyList()) }
        show("en-day-echo-madds") {
            Column(Modifier.padding(16.dp)) { MaddsBeside(ruled[1], words(4), words(2)) }
        }
        compose.onNodeWithText("Reciter 4").assertIsDisplayed()
        compose.onNodeWithText("You 2").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theWordBeingRecitedIsLitWhileTheMicrophoneIsOpen() {
        // The reader has got to the third word of the verse.
        show("en-day-recite-listening") { Recite(Reciting.Listening, reached = 2) }
        val lit = compose.onNodeWithTag("reciting-word", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val word = compose.onNodeWithText(fatihah[1].words[2].arabic).fetchSemanticsNode().boundsInRoot
        assertTrue("lit $lit, the third word $word", lit.overlaps(word))
        // While it listens the button is the one that ends the recitation.
        compose.onNodeWithContentDescription("Done reciting").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun atASurahsFirstVerseThereIsNoGoingBack() {
        show("en-day-recite-first-verse") { Recite(Reciting.Idle, verse = 1) }
        compose.onNodeWithContentDescription("Previous verse").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next verse").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whileTheModelIsFetchedInTheBackgroundRecitingShowsHowFar() {
        show("en-day-recite-fetching") { Recite(Reciting.Fetching(R.string.recite_getting_model, 0.4f), needsModel = true) }
        // A picture with its ring, the words behind it; and no button to press, as it is on its way.
        compose.onNodeWithContentDescription("Fetching the tajweed model… 40%").assertIsDisplayed()
        compose.onNodeWithText("Download it").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVerseRecitedFastSaysItsLengthsWereNotChecked() {
        // Recited too fast for the model to hear lengths in: the long vowels and doubled letters weren't judged, and that is said.
        var fast by mutableStateOf(true)
        show("en-day-recite-fast") { Recite(Reciting.Heard(recitedWithMistakes, fast = fast)) }
        compose.onNodeWithTag("recite-fast").assertIsDisplayed()
        compose.onNodeWithText("You recited fast", substring = true).assertIsDisplayed()
        // At a pace it can follow, nothing of the kind.
        fast = false
        compose.waitForIdle()
        compose.onNodeWithTag("recite-fast").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun recitingAVerseMarksWhatToGoOverAndTeachesIt() {
        show("en-day-recite-heard") { Recite(Reciting.Heard(recitedWithMistakes)) }
        compose.onNodeWithText("2 of 4 words sound").assertIsDisplayed()
        // The first marked word is opened: what was said in place of what, and how the letter is made.
        compose.onNodeWithText("Clear mistake").assertIsDisplayed()
        compose.onNodeWithText("ه said in place of ح").assertIsDisplayed()
        compose.onNodeWithText("middle of the throat", substring = true).assertIsDisplayed()
        // Tapping the other marked word shows its own: a fine point, with the lengths.
        compose.onNodeWithText("ٱلْعَـٰلَمِينَ").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-recite-madd.png")
        compose.onNodeWithText("Fine point").assertIsDisplayed()
        compose.onNodeWithText("Joined madd (muttasil) held too short").assertIsDisplayed()
        compose.onNodeWithText("It was held for 2 counts and is due 4.", substring = true).assertIsDisplayed()
        // It never claims to be a teacher.
        compose.onNodeWithText("This can be wrong.", substring = true).assertExists()
        compose.onNodeWithContentDescription("Recite it again").assertIsDisplayed()
    }

    /**
     * 2:8 as recited to the phone on its own page, with something to go over in four of its
     * words: the ghunnah of «ٱلنَّاسِ» cut short, the nun of «مَن» not merged into the ي after
     * it, ق said as ك in «يَقُولُ», and the madd of the last word, stopped on, held too short.
     */
    private val recitedOnThePage = List(11) { w ->
        WordRecited(
            w, false,
            when (w) {
                1 -> listOf(Correction(Fault.GHUNNAH_SHORT, clear = false, wanted = "ن"))
                2 -> listOf(Correction(Fault.IDGHAM_MISSED, clear = false, wanted = "ي"))
                3 -> listOf(Correction(Fault.LETTER, clear = true, wanted = "ق", heard = "ك"))
                10 -> listOf(Correction(Fault.MADD_SHORT, clear = false, madd = Madd.ARID, wantedCounts = 4, heardCounts = 1))
                else -> emptyList()
            },
            emptyList(),
        )
    }

    @Composable
    private fun PageRecited(
        recital: PageRecital?, playing: Boolean = false, tajweed: Boolean = true, onPlayPause: () -> Unit = {},
    ) = ReaderContent(
        reading = Reading(2, ruled), showMeanings = false, playing = playing, position = { 0 }, duration = 0,
        onBack = {}, onMeanings = {}, onPlayPause = onPlayPause, onSeek = {}, tajweed = tajweed, recital = recital,
    )

    private fun recital(verse: Int = 0, state: Reciting = Reciting.Idle, reached: Int = -1, heard: Map<Int, List<WordRecited>> = emptyMap(), onToggle: () -> Unit = {}, onForget: (Int) -> Unit = {}) =
        PageRecital(verse, state, reached, heard, onToggle, onForget)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun recitingToThePhoneIsAskedForFromTheSurahsMenu() {
        var asked = 0
        var paused = false
        compose.setContent { RecitationTheme { PageRecited(recital(onToggle = { asked++ }), playing = true, onPlayPause = { paused = true }) } }
        // No microphone beside the verses: the phone finds the verse by itself.
        compose.onAllNodesWithTag("verse-mic-open").assertCountEquals(0)
        compose.onNodeWithTag("recite-bar").assertDoesNotExist()
        compose.onNodeWithContentDescription("Reading settings").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-reader-menu-recite.png")
        compose.onNodeWithText("Recite to the phone").assertIsDisplayed()
        compose.onNodeWithTag("recite-to-phone").performClick()
        assertEquals(1, asked)
        // It is the reader's voice that is listened to: the recording stops.
        assertTrue(paused)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whereRecitingIsNotOfferedTheMenuHasNoneOfIt() {
        compose.setContent { RecitationTheme { PageRecited(null) } }
        compose.onNodeWithContentDescription("Reading settings").performClick()
        compose.onNodeWithTag("recite-to-phone").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theVerseAndTheWordBeingRecitedToThePhoneAreFollowed() {
        var asked = 0
        // The reader has recited 2:7, which was gone over as they went on, and is on the fourth word of 2:8.
        val first = List(ruled[0].words.size) { WordRecited(it, false, if (it == 2) listOf(Correction(Fault.GHUNNAH_SHORT, clear = false, wanted = "ن")) else emptyList(), emptyList()) }
        show("en-day-page-reciting") { PageRecited(recital(verse = 2, state = Reciting.Listening, reached = 3, heard = mapOf(1 to first), onToggle = { asked++ })) }
        // In the player's place: the microphone, the verse they are at, how the words so far went, and the button that ends it.
        compose.onNodeWithTag("recite-bar").assertIsDisplayed()
        compose.onNodeWithContentDescription("Listening to you recite").assertIsDisplayed()
        compose.onNodeWithTag("recite-verse").assertIsDisplayed()
        compose.onNodeWithTag("recite-tally").assertIsDisplayed()
        compose.onNodeWithTag("recite-stop").performClick()
        assertEquals(1, asked)
        // The verse gone over has its mark on the page already.
        assertEquals(1, compose.onAllNodesWithTag("marked-word").fetchSemanticsNodes().size + compose.onAllNodesWithTag("marked-word-picked").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-night-420dpi")
    fun recitingToThePhoneByNightInArabic() {
        show("ar-night-page-reciting") { PageRecited(recital(verse = 2, state = Reciting.Listening, reached = 3, heard = mapOf(1 to recitedOnThePage.take(ruled[0].words.size)))) }
        compose.onNodeWithTag("recite-bar").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whenTheReaderIsDoneTheLastVerseIsGoneOver() {
        show("en-day-page-reciting-done") { PageRecited(recital(verse = 2, state = Reciting.Checking)) }
        compose.onNodeWithContentDescription("Listening to what you recited").assertIsDisplayed()
        compose.onNodeWithTag("recite-stop").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whatToGoOverIsMarkedOnThePageInTheColoursOfTheRules() {
        var rules = false
        var forgot = 0
        compose.setContent {
            CompositionLocalProvider(LocalSurahNames provides surahNames, LocalTajweedRules provides { rules = true }) {
                RecitationTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        PageRecited(recital(verse = 2, state = Reciting.Heard(recitedOnThePage), heard = mapOf(2 to recitedOnThePage), onForget = { forgot = it }))
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-page-recited.png")
        // Beside the verse's number: how many of its words were sound.
        compose.onNodeWithContentDescription("7 of 11 words sound").assertIsDisplayed()
        // Four words are marked, and the first of them is open under the verse: a point of
        // tajweed, headed by its family of rules as the legend of the colours names it.
        assertEquals(4, compose.onAllNodesWithTag("marked-word").fetchSemanticsNodes().size + compose.onAllNodesWithTag("marked-word-picked").fetchSemanticsNodes().size)
        compose.onNodeWithText("Ghunnah cut short").assertIsDisplayed()
        compose.onNodeWithText("Ghunnah").assertIsDisplayed()
        // The family's name leads to the page that sets the rules out.
        compose.onNodeWithTag("rule-family").performClick()
        assertTrue(rules)
        // Another marked word shows its own: a mistake in the wording, with no rule to name.
        compose.onNodeWithText(ruled[1].words[3].madinah, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-page-recited-letter.png")
        compose.onNodeWithText("ك said in place of ق").assertIsDisplayed()
        compose.onNodeWithTag("rule-family").assertDoesNotExist()
        // A tap on the verse's result takes the corrections off the page.
        compose.onNodeWithTag("recited").performClick()
        assertEquals(2, forgot)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-night-420dpi")
    fun whatToGoOverIsMarkedOnThePageByNightInArabic() {
        show("ar-night-page-recited") { PageRecited(recital(verse = 2, state = Reciting.Heard(recitedOnThePage), heard = mapOf(2 to recitedOnThePage))) }
        compose.onNodeWithText("الغُنَّة").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theMarksKeepTheRulesColoursWithTheColoursOfThePageOff() {
        show("en-day-page-recited-plain") { PageRecited(recital(verse = 2, state = Reciting.Heard(recitedOnThePage), heard = mapOf(2 to recitedOnThePage)), tajweed = false) }
        compose.onNodeWithText("Ghunnah cut short").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun recitingAskedForBeforeTheModelIsHereShowsItBeingFetched() {
        show("en-day-page-fetching") { PageRecited(recital(state = Reciting.Fetching(R.string.recite_getting_model, 0.4f))) }
        compose.onNodeWithContentDescription("Fetching the tajweed model… 40%").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRecitationThatCouldNotBeHeardSaysSoInItsBar() {
        var put = 0
        show("en-day-page-not-heard") { PageRecited(recital(state = Reciting.Failed("Nothing was heard. Recite a little louder, closer to the phone."), onToggle = { put++ })) }
        compose.onNodeWithText("Nothing was heard.", substring = true).assertIsDisplayed()
        // Its cross puts it away.
        compose.onNodeWithContentDescription("Cancel").performClick()
        assertEquals(1, put)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun beforeItsModelIsFetchedRecitingAsksForIt() {
        var fetched = false
        var mic = false
        show("en-day-recite-model") { Recite(Reciting.Idle, needsModel = true, onMic = { mic = true }, onFetch = { fetched = true }) }
        compose.onNodeWithText("Checking a recitation needs a small tajweed model (23 MB), fetched once and kept on the phone.").assertIsDisplayed()
        // The microphone does nothing until the model is there.
        compose.onNodeWithContentDescription("Start").performClick()
        assertTrue(!mic)
        compose.onNodeWithText("Download it").performClick()
        assertTrue(fetched)
    }

    @Test
    @Config(qualifiers = "ar-rSA-w411dp-h891dp-night-420dpi")
    fun recitingInArabicByNight() {
        show("ar-night-recite-heard") { Recite(Reciting.Heard(recitedWithMistakes)) }
        compose.onNodeWithText("لحن جليّ").assertIsDisplayed()
        compose.onNodeWithText("نُطق ه بدل ح").assertIsDisplayed()
        compose.onNodeWithText("الحاء من وسط الحلق", substring = true).assertIsDisplayed()
    }

    /** What every word should sound like is in the app's package, for all 114 surahs, and reads as the checker needs it. */
    @Test
    fun theReferenceForEveryVerseIsInThePackage() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        var verses = 0
        var words = 0
        for (surah in app.recitation.core.SURAHS) {
            val forms = context.assets.open("tajweed_reference.bin").use { app.recitation.core.TajweedReference.surah(it, surah.number) }
            assertEquals("surah ${surah.number}", surah.verses, forms.size)
            verses += forms.size
            words += forms.sumOf { it.size }
            assertTrue(forms.all { verse -> verse.isNotEmpty() && verse.all { it.inside.script.isNotEmpty() || it.first.script.isNotEmpty() } })
        }
        assertEquals(6236, verses)
        assertEquals(77433, words)
        // Al-Fatihah's second verse, said in one breath: its last word in the form it takes at a stop, its madd four counts long.
        val verse = context.assets.open("tajweed_reference.bin").use { app.recitation.core.TajweedReference.surah(it, 1) }[1]
        assertEquals(fatihah[1].words.size, verse.size)
        assertEquals("ءَلحَمدُلِللَااهِرَببِلعَاالَمِۦۦۦۦن", app.recitation.core.Expected.breath(verse, 0, verse.size).script)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whileTheModelListensItIsShownAsAPicture() {
        show("en-day-recite-checking") { Recite(Reciting.Checking) }
        compose.onNodeWithContentDescription("Listening to what you recited").assertIsDisplayed()
        compose.onNodeWithText("Listening to what you recited").assertDoesNotExist()
    }

    private fun startsFromTheRight(text: String): Boolean {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val node = compose.onAllNodesWithText(text).onFirst().fetchSemanticsNode().boundsInRoot
        return node.center.x > root.center.x
    }

    /** The picture Android's own media player shows, and takes its colours from. */
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun thePictureForAndroidsMediaPlayerByNight() {
        val font = System.getenv("SURA_NAMES_FONT")?.let(::File)?.takeIf { it.exists() }
        val png = Artwork.of(ApplicationProvider.getApplicationContext(), app.recitation.core.SURAHS[17], font)
        File("build/screens").mkdirs()
        File("build/screens/artwork-night.png").writeBytes(png)
        assertTrue(png.size > 2_000)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePictureForAndroidsMediaPlayerByDay() {
        val font = System.getenv("SURA_NAMES_FONT")?.let(::File)?.takeIf { it.exists() }
        val png = Artwork.of(ApplicationProvider.getApplicationContext(), app.recitation.core.SURAHS[17], font)
        File("build/screens/artwork-day.png").writeBytes(png)
        assertTrue(png.size > 2_000)
    }

    /**
     * The launcher icon as phones show it: cut to a rounded square, and to a circle. Under
     * them, in one colour as Android's themed icons draw it, and the small one for the
     * status bar, enlarged.
     */
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theAppIcon() {
        show("icon") {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    for (shape in listOf(RoundedCornerShape(22.dp), CircleShape)) {
                        // Launchers show the middle 72 of the icon's 108 units.
                        Box(Modifier.size(144.dp).clip(shape), contentAlignment = Alignment.Center) {
                            Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(216.dp))
                            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(216.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Box(Modifier.size(144.dp).clip(CircleShape).background(Color(0xFF2B3033)), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.requiredSize(216.dp))
                    }
                    Box(Modifier.size(144.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF2B3033)), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.ic_notification), null, Modifier.size(96.dp))
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun readingInEnglishByDay() {
        // 7.5 s in: half way through the last word of the second verse.
        show("en-day-reader") { Reader(7_500) }
        // It is reciting, and the page has gone on with it: the top bar has slid out of the way.
        compose.onNodeWithTag("surah-title").assertIsNotDisplayed().assertContentDescriptionEquals("سورة الفاتحة")
        compose.onNodeWithText("1 · Al-Fatihah · 7 verses").assertIsNotDisplayed()
        // The bar has gone, and the surah's name with it: the player, which stays, says which surah is being recited.
        compose.onNodeWithTag("playing-name", useUnmergedTree = true).assertIsDisplayed().assertContentDescriptionEquals("1 · الفاتحة · Al-Fatihah")
        compose.onNodeWithContentDescription("Verse 2").assertIsDisplayed()
        compose.onNodeWithText("of the universe").assertIsDisplayed()
        // A verse's translation stays out of the way until the verse is tapped.
        compose.onNodeWithText("[All] praise is [due] to Allah, Lord of the worlds -").assertDoesNotExist()
        assertTrue("a verse's first word sits on the right", startsFromTheRight("ٱلْحَمْدُ"))
        // The player's buttons carry no words: they are named for screen readers only.
        compose.onNodeWithContentDescription("Previous verse").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next verse").assertIsDisplayed()
        compose.onNodeWithText("Previous verse").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun tappingAVerseShowsItsTranslationForAWhile() {
        val translation = "[All] praise is [due] to Allah, Lord of the worlds -"
        compose.setContent {
            RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Reader(7_500) } }
        }
        compose.onNodeWithText("رَبِّ", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(translation).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-translation.png")
        // Left alone, it goes away by itself.
        compose.mainClock.advanceTimeBy(30_000)
        compose.waitForIdle()
        compose.onNodeWithText(translation).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun wordMeaningsCanBeHidden() {
        show("en-day-reader-no-meanings") { Reader(7_500, meanings = false, playing = false) }
        compose.onNodeWithText("of the universe").assertDoesNotExist()
        // Showing them again is in the surah's menu, with the text size and the script.
        compose.onNodeWithContentDescription("Reading settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Word meanings").assertDoesNotExist()
        // The verse's translation is still a tap away.
        compose.onNodeWithText("رَبِّ", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("[All] praise is [due] to Allah, Lord of the worlds -").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVerseLongerThanTheScreenScrollsWithTheWord() {
        // One verse of 120 words, several screens tall, followed by a short one.
        val words = fatihah.flatMap { it.words }
        val long = Verse(List(120) { Word(words[it % words.size].arabic, "word ${it + 1}") }, "A very long verse.")
        // 90.5 s in: the 91st word, far below the first screen.
        show("en-day-reader-long-verse") { Reader(90_500, verses = listOf(long, fatihah[2])) }
        compose.onNodeWithText("word 91").assertIsDisplayed()
        compose.onNodeWithText("word 1").assertIsNotDisplayed()
        assertTrue("the word being recited is at the middle of the page, off by ${offCentre("word 91")} px", abs(offCentre("word 91")) < 60f)
    }

    /** How far the middle of the tile showing [meaning] is below the middle of the page of verses, in px. */
    private fun offCentre(meaning: String): Float {
        val page = compose.onNodeWithTag("verses").fetchSemanticsNode().boundsInRoot
        val word = compose.onNodeWithText(meaning).fetchSemanticsNode().boundsInRoot
        return word.center.y - page.center.y
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theFirstAndLastWordsAreCentredToo() {
        // There is nothing above the first word or below the last, yet both sit in the middle.
        show("en-day-reader-first-word") { Reader(200) }
        // The title page fills the room above it with the surah's details. The basmala isn't
        // drawn on it for Al-Fatihah: it is the surah's first verse, and would be there twice.
        compose.onNodeWithText("1 · Al-Fatihah · The Opener").assertIsDisplayed()
        compose.onNodeWithText("7 verses · Meccan · No. 5 in order of revelation").assertIsDisplayed()
        compose.onNodeWithContentDescription("بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ").assertDoesNotExist()
        assertTrue("first word off by ${offCentre("In (the) name")} px", abs(offCentre("In (the) name")) < 60f)
        // At the surah's start the top bar is in its place.
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theTopBarIsOutOfTheWayWhileItRecitesAndBackWhenPaused() {
        var playing by mutableStateOf(true)
        show("en-day-reader-reciting") {
            ReaderContent(
                reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = playing,
                position = { 17_500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        compose.onNodeWithContentDescription("Back").assertIsNotDisplayed()
        // The handle of the reading's settings is at the page's side, not in the bar: it stays.
        compose.onNodeWithContentDescription("Reading settings").assertIsDisplayed()
        playing = false
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-paused.png")
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithContentDescription("Reading settings").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w384dp-h700dp-300dpi")
    fun aMeaningTooLongForOneLineIsShownWholeOnTwo() {
        // 3:2 as Quran.com gives it. Its last word stands alone on a row, in a block as wide as the
        // page, and its meaning is wider than a meaning is let be: it goes onto a second line.
        val verses = listOf(
            verse("Alif, Lam, Meem.", "الٓمٓ" to "Alif Laam Meem"),
            verse(
                "Allah - there is no deity except Him, the Ever-Living, the Sustainer of existence.",
                "ٱللَّهُ" to "Allah", "لَآ" to "(there is) no", "إِلَـٰهَ" to "God", "إِلَّا" to "except", "هُوَ" to "Him",
                "ٱلْحَىُّ" to "the Ever-Living", "ٱلْقَيُّومُ" to "the Sustainer of all that exists",
            ),
        )
        var scale by mutableStateOf(1f)
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(3, verses), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, textScale = scale,
                )
            }
        }
        // At the usual size of text and at a larger one.
        for (size in listOf(1f, 1.3f)) {
            scale = size
            compose.waitForIdle()
            if (size == 1f) compose.onRoot().captureRoboImage("build/screens/en-day-reader-long-meaning.png")
            val meaning = compose.onNodeWithText("the Sustainer of all that exists", useUnmergedTree = true).fetchSemanticsNode()
            val laid = ArrayList<TextLayoutResult>().also { meaning.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.single()
            assertEquals(2, laid.lineCount)
            // Both lines have room: the block is as tall as the meaning is at the width it is given.
            assertTrue("the meaning's second line is cut off at text size $size", !laid.didOverflowHeight && laid.multiParagraph.height <= meaning.size.height + 0.5f)
        }
    }

    /** The end of 18:14 and of 18:82 as Quran.com gives them: a phrase's meaning under each of its two words. */
    private val phrased = listOf(
        verse(
            "Never will we invoke besides Him any deity.",
            "لَن" to "Never", "نَّدْعُوَا۟" to "we will invoke", "مِن" to "besides Him", "دُونِهِۦٓ" to "besides Him", "إِلَـٰهًا" to "any god",
        ),
        verse(
            "It belonged to two orphan boys in the city.",
            "فَكَانَ" to "it was", "لِغُلَـٰمَيْنِ" to "for two orphan boys", "يَتِيمَيْنِ" to "for two orphan boys", "فِى" to "in", "ٱلْمَدِينَةِ" to "the town",
        ),
    )

    /** Where a thing is laid out, whether or not all of it is on the screen. */
    private fun box(node: androidx.compose.ui.semantics.SemanticsNode) =
        androidx.compose.ui.geometry.Rect(node.positionInRoot, androidx.compose.ui.geometry.Size(node.size.width.toFloat(), node.size.height.toFloat()))

    private fun boxOf(text: String) = box(compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode())

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun inABlockOfTwoOnlyTheWordBeingRecitedIsLit() {
        // A second to a word: the third word of the first verse is the first of the two, the fourth the second.
        var ms by mutableStateOf(2_500)
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(1, phrased, track, timings(phrased)), showMeanings = true, playing = false,
                    position = { ms }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                )
            }
        }
        for ((at, name) in listOf(2_500 to "first", 3_500 to "second")) {
            ms = at
            compose.waitForIdle()
            val picture = "en-day-reader-phrase-$name-lit"
            compose.onRoot().captureRoboImage("build/screens/$picture.png")
            val block = compose.onAllNodesWithTag("phrase", useUnmergedTree = true).fetchSemanticsNodes().map { box(it) }.first()
            val one = boxOf("مِن")
            val other = boxOf("دُونِهِۦٓ")
            // Just inside the block's top and just inside its foot, beside the meaning: over each word and under it.
            val over = block.top.toInt() + 3
            val foot = block.bottom.toInt() - 3
            val page = dot(picture, 4, over)
            val (lit, unlit) = if (name == "first") one to other else other to one
            // The word being recited is filled and its neighbour isn't; the row of the meaning, which is of
            // both, is filled from one end of the block to the other, in the very same colour.
            val filled = dot(picture, lit.center.x.toInt(), over)
            assertTrue("the word being recited isn't lit ($name)", filled != page)
            assertEquals("the word beside it is lit too ($name)", page, dot(picture, unlit.center.x.toInt(), over))
            assertEquals("the meaning's row isn't lit at its right end ($name)", filled, dot(picture, block.right.toInt() - 4, foot))
            assertEquals("the meaning's row isn't lit at its left end ($name)", filled, dot(picture, block.left.toInt() + 4, foot))
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h780dp-420dpi")
    fun twoWordsTooWideToStandSideBySideGoOneUnderTheOtherInTheirBlock() {
        // Made up for the test: the Quran's own pairs fit side by side even here, at the largest size on a narrow phone.
        val long = listOf(verse("", "فَكَانَ" to "it was", "وَٱلْمُسْتَضْعَفِينَ" to "and those held to be weak", "وَٱلْمُسْتَغْفِرِينَ" to "and those held to be weak", "فِى" to "in"))
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(18, long), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, textScale = 2f,
                )
            }
        }
        compose.onNodeWithText("and those held to be weak", useUnmergedTree = true).performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-phrase-meaning-stacked.png")
        val one = boxOf("وَٱلْمُسْتَضْعَفِينَ")
        val other = boxOf("وَٱلْمُسْتَغْفِرِينَ")
        val under = boxOf("and those held to be weak")
        // The second under the first, the meaning once under the second, and nothing else of the verse beside them.
        assertTrue(other.top >= one.bottom - 1f)
        assertTrue(under.top >= other.bottom - 1f)
        compose.onAllNodesWithText("and those held to be weak", useUnmergedTree = true).assertCountEquals(1)
        val block = compose.onAllNodesWithTag("phrase", useUnmergedTree = true).fetchSemanticsNodes().map { box(it) }.single { it.contains(under.center) }
        assertTrue(boxOf("فَكَانَ").bottom <= block.top + 1f && boxOf("فِى").top >= block.bottom - 1f)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aMeaningGivenToTwoWordsRunningStandsOnceUnderThemBoth() {
        val verses = phrased
        var meanings by mutableStateOf(true)
        var scale by mutableStateOf(1f)
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(18, verses), showMeanings = meanings, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, textScale = scale,
                )
            }
        }
        fun at(text: String) = boxOf(text)
        // At the usual size of text, and at the largest, where the two long words of the second can't stand side by side.
        for (size in listOf(1f, 2f)) {
            scale = size
            compose.waitForIdle()
            if (size > 1f) compose.onNodeWithText("for two orphan boys", useUnmergedTree = true).performScrollTo()
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/screens/en-day-reader-phrase-meaning${if (size == 1f) "" else "-large"}.png")
            for ((first, second, meaning) in listOf(Triple("مِن", "دُونِهِۦٓ", "besides Him"), Triple("لِغُلَـٰمَيْنِ", "يَتِيمَيْنِ", "for two orphan boys"))) {
                // Written once, not under each.
                compose.onAllNodesWithText(meaning, useUnmergedTree = true).assertCountEquals(1)
                val said = compose.onNodeWithText(meaning, useUnmergedTree = true).fetchSemanticsNode()
                val under = box(said)
                val one = at(first)
                val other = at(second)
                // Under both words, and across the middle of the two together.
                assertTrue("$meaning is not under its words at size $size", under.top >= maxOf(one.bottom, other.bottom) - 1f)
                val block = compose.onAllNodesWithTag("phrase", useUnmergedTree = true).fetchSemanticsNodes().map { box(it) }.single { it.contains(under.center) }
                assertEquals(block.center.x, under.center.x, 1f)
                assertTrue(block.left <= minOf(one.left, other.left) && block.right >= maxOf(one.right, other.right) && block.bottom >= under.bottom)
                // The words in their order, from the right; the second beside the first where there is room, else under it.
                if (other.top < one.bottom) assertTrue(other.right <= one.left + 1f) else assertTrue("the words of $meaning were parted with room to spare", size > 1f)
                // All of it is there to read.
                val laid = ArrayList<TextLayoutResult>().also { said.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.single()
                // (Its width is the block's to give: the layout handed back here is made afresh at the widest it was allowed.)
                assertTrue("$meaning is cut off at size $size", !laid.didOverflowHeight && laid.multiParagraph.height <= said.size.height + 0.5f && under.left >= block.left && under.right <= block.right)
            }
            // The two short words stand side by side at any size.
            assertTrue(at("دُونِهِۦٓ").top < at("مِن").bottom)
        }
        // A tap on the meaning is a tap on the word above it: the verse's translation opens.
        scale = 1f
        compose.waitForIdle()
        compose.onNodeWithText("besides Him", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Never will we invoke besides Him any deity.").assertExists()
        // With the meanings off the words are blocks of their own again.
        meanings = false
        compose.waitForIdle()
        compose.onAllNodesWithTag("phrase", useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("besides Him", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun onlyNeighboursWithOneMeaningThatSaysSomethingShareABlock() {
        fun blocks(vararg meanings: String, shown: Boolean = true) = phrases(meanings.map { Word("كلمة", it) }, shown).map { it.first..it.last }
        assertEquals(listOf(0..0, 1..1, 2..3, 4..4), blocks("Never", "we will invoke", "besides Him", "besides Him", "any god"))
        // The same meaning further on in the verse, with a word between, is its own.
        assertEquals(listOf(0..0, 1..1, 2..2), blocks("and", "they", "and"))
        // A phrase of three, and two phrases running.
        assertEquals(listOf(0..2, 3..4), blocks("O Children of Adam", "O Children of Adam", "O Children of Adam", "besides", "besides"))
        // The Arabic meanings' "see the word before", a word with no meaning, and meanings that differ by a letter: none joins.
        assertEquals(listOf(0..0, 1..1, 2..2, 3..3, 4..4, 5..5, 6..6), blocks("معنى", "…", "…", "", "", "besides Him", "besides him"))
        // With the meanings hidden nothing joins, and a verse with no words has no blocks.
        assertEquals(listOf(0..0, 1..1), blocks("besides Him", "besides Him", shown = false))
        assertEquals(emptyList<IntRange>(), blocks())
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theTopBarSlidesAwayAsThePageIsScrolledOnAndIsBackWhenItIsPulledBack() {
        // A surah read by hand, with nothing reciting: forty verses, several screens of them.
        val many = List(40) { fatihah[it % fatihah.size] }
        show("en-day-reader-top") {
            ReaderContent(
                reading = Reading(2, many), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithTag("verses").performTouchInput { swipeUp(startY = bottom - 200f, endY = top + 200f) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-scrolled-on.png")
        compose.onNodeWithContentDescription("Back").assertIsNotDisplayed()
        compose.onNodeWithTag("surah-title").assertIsNotDisplayed()
        // A short pull back is enough, wherever in the surah the page is.
        compose.onNodeWithTag("verses").performTouchInput { swipeDown(startY = centerY, endY = centerY + 300f) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-pulled-back.png")
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithTag("surah-title").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theLastWordIsCentred() {
        show("en-day-reader-last-word") { Reader(17_500) }
        assertTrue("last word off by ${offCentre("we ask for help")} px", abs(offCentre("we ask for help")) < 60f)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aSurahsNameHasTwoOliveBoughsRoundItAsAMistOfThemselves() {
        show("en-day-title-boughs") { Reader(0, playing = false) }
        // They are behind the whole of the title's space, and take no room of their own.
        val boughs = compose.onNodeWithTag("title-boughs").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val name = compose.onNodeWithText("1 · Al-Fatihah · The Opener").fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("boughs $boughs, name $name", boughs.top < name.top && boughs.bottom > name.bottom && boughs.width == screen.width)
        // Each surah grows its own from its number, the same every time; no two are alike.
        val kahf = OliveBoughs.leaves(18)
        val again = OliveBoughs.leaves(18)
        assertTrue(kahf.size > 100 && kahf.size == again.size && kahf.indices.all { kahf[it].turned == again[it].turned && kahf[it].length == again[it].length })
        val baqarah = OliveBoughs.leaves(2)
        assertTrue(baqarah.zip(kahf).any { (a, b) -> a.turned != b.turned })
        // A leaf is a leaf: none longer than the longest a bough is given, none a speck.
        assertTrue(kahf.all { it.length in 5f..27f && it.width < it.length * 0.3f })
        // Each of the two boughs round the name divides once, late, and its side branch flows with it: it leaves going nearly the bough's
        // own way, nowhere turns far from that, and has no leaf where it is still beside the bough.
        for (surah in listOf(1, 2, 18, 114)) for (boughs in OliveBoughs.grown(surah).take(2)) {
            assertEquals(2, boughs.size)
            val (bough, branch) = boughs
            val foot = branch.line.first()
            val at = bough.line.indexOfFirst { it.x == foot.x && it.y == foot.y }
            assertTrue("leaves at $at of ${bough.line.size}", at > bough.line.size * 0.6f && at < bough.line.size * 0.75f)
            fun way(from: app.recitation.ui.Pt, to: app.recitation.ui.Pt) = Math.toDegrees(kotlin.math.atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble()))
            fun off(a: Double, b: Double) = abs((a - b + 540.0) % 360.0 - 180.0)
            val going = way(bough.line[at - 1], bough.line[at + 1])
            val turns = (0 until branch.line.size - 1).map { off(way(branch.line[it], branch.line[it + 1]), going) }
            assertTrue("sets off ${turns.first()}°", turns.first() < 16.0)
            assertTrue("turns ${turns.max()}°", turns.max() < 28.0)
            val tip = branch.line.last()
            assertTrue(branch.leaves.all { kotlin.math.hypot(it.x - foot.x, it.y - foot.y) > 12f })
            assertTrue(bough.line.all { kotlin.math.hypot(it.x - tip.x, it.y - tip.y) > 14f })
        }
        // Two boughs go round the name. Where the title's space has more room above the name or below its lines, more come in to fill it;
        // the space is not made larger for them, and where there is no room there are the two alone.
        assertEquals(2, OliveBoughs.boughs(OliveBoughs.Space(name = 42f, lines = 210f, text = 210f, foot = 250f)))
        val roomy = OliveBoughs.Space(name = 110f, lines = 278f, text = 278f, foot = 470f)
        assertTrue("${OliveBoughs.boughs(roomy)}", OliveBoughs.boughs(roomy) >= 5)
        val filled = OliveBoughs.leaves(18, roomy)
        assertTrue(filled.any { it.y < 60f } && filled.any { it.y > 400f } && filled.all { it.y < 470f + 30f })
        // Behind the name they are thinned to about a third, at the screen's edge they are whole, and at the foot of the space they are gone.
        val space = OliveBoughs.Space()
        assertEquals(0.36f, OliveBoughs.shows(205.5f, 126f, space), 0.01f)
        assertEquals(1f, OliveBoughs.shows(4f, 60f, space), 0.001f)
        assertEquals(0f, OliveBoughs.shows(200f, 340f, space), 0.001f)
        assertTrue(OliveBoughs.shows(4f, 332f, space) < 0.3f)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theBoughsByNightInArabic() {
        show("ar-night-title-boughs") { Reader(0, meanings = false, playing = false) }
        compose.onNodeWithTag("title-boughs").assertIsDisplayed()
    }

    /** Verses' numbers in every state their bough has, one figure to three, for the picture. */
    @Composable
    private fun Wreaths() = Column(Modifier.padding(24.dp).testTag("wreaths"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for ((heard, said) in listOf(false to false, true to false, false to true, true to true)) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                for (number in listOf(7, 42, 286)) app.recitation.ui.VerseNumber(number, heard, said, Modifier.testTag("wreath-$number-$heard-$said"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            for (number in listOf(7, 42, 286)) app.recitation.ui.VerseNumber(number, heard = true, said = true, size = 56.dp)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVersesNumberIsInAnOliveWreathThatTellsWhatWasHeardAndRecitedOfIt() {
        val khatma = app.recitation.ui.KhatmaVerses(heard = setOf(1, 2), said = setOf(2, 3))
        show("en-day-reader-wreaths") {
            CompositionLocalProvider(app.recitation.ui.LocalKhatmaVerses provides khatma) { Reader(0, playing = false) }
        }
        // The bough's leaves are the hearing, its olives and the ring the reciting; one who cannot see them is told the same.
        fun says(verse: Int) = compose.onNodeWithTag("verse-number-$verse").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals("Heard in this khatma", says(1))
        assertEquals("Heard and recited in this khatma", says(2))
        assertEquals("Recited in this khatma", says(3))
        // It is still the verse's number, and still opens the verse's marks.
        compose.onNodeWithTag("verse-number-1").assertContentDescriptionEquals("Verse 1").assertHasClickAction()
        // Wider than it is tall, for the bough's tip; and no taller than the star it first took the place of.
        val frame = compose.onNodeWithTag("verse-number-1").fetchSemanticsNode().size
        val density = compose.density.density
        assertEquals(38f, frame.height / density, 0.6f)
        assertTrue("${frame.width / density}", frame.width / density in 46f..50f)
        // A surah marked completed by hand counts every verse of it as recited, as its own mark does; a verse of another surah is not this one's.
        val listening = Listening(heard = mapOf(2 to setOf(255)), said = mapOf(2 to setOf(1)), marked = setOf(112))
        assertTrue(listening.verses(2).heard(255) && !listening.verses(2).said(255) && listening.verses(2).said(1))
        assertTrue(listening.verses(112).said(3) && !listening.verses(112).heard(3))
        assertTrue(!listening.verses(3).heard(255) && !listening.verses(3).said(1))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aNumberOfThreeFiguresHasRoomInItsWreathHoweverLargeTheReadersText() {
        var scale by mutableStateOf(1f)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                RecitationTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Wreaths() } }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-verse-wreaths.png")
        for (text in listOf(1f, 1.3f, 2f)) {
            scale = text
            compose.waitForIdle()
            val frame = compose.onNodeWithTag("wreath-286-true-true").fetchSemanticsNode().boundsInRoot
            val figures = compose.onAllNodesWithText("286", useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
            // The ring's inside is 24 of the frame's 42 across for three figures; the figures stay clear of its line.
            val inside = frame.height * 24f / 42f
            assertTrue("at $text: figures ${figures.width} in $inside", figures.width < inside * 0.92f && figures.height < inside * 0.8f)
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theWreathsByNightInArabic() {
        show("ar-night-verse-wreaths") { Wreaths() }
        // The bough goes round the same way in Arabic.
        compose.onNodeWithTag("wreaths").assertIsDisplayed()
    }

    @Test
    fun eachVersesBoughIsItsOwnAndKeepsToItsPlace() {
        fun grow(number: Int) = app.recitation.ui.VerseBough.grow(number, number > 99, 1f, 0f, 0f)
        // Grown from the verse's number: the same every time, and not the next verse's.
        assertEquals(grow(7).lit.getBounds(), grow(7).lit.getBounds())
        assertTrue(grow(7).lit.getBounds() != grow(8).lit.getBounds())
        // Whatever the verse, all of it is inside what it is drawn in: as tall as its reach, and 1.26 of that wide.
        val tall = app.recitation.ui.VerseBough.REACH / 2
        val wide = tall * 1.26f
        for (number in 1..286) {
            val bough = grow(number)
            assertTrue("verse $number has ${bough.leaves} leaves", bough.leaves in 16..44)
            for (shape in listOf(bough.stem, bough.dark, bough.lit, bough.paleDark, bough.paleLit)) {
                val bounds = shape.getBounds()
                assertTrue("verse $number: $bounds", bounds.top >= -tall && bounds.bottom <= tall && bounds.left >= -wide && bounds.right <= wide)
            }
            for (olive in bough.olives) {
                assertTrue("verse $number: an olive at ${olive.at}", kotlin.math.abs(olive.at.y) + 2.2f <= tall && kotlin.math.abs(olive.at.x) + 2.2f <= wide)
            }
            // Its foot is behind the number: the stem begins inside the ring.
            val foot = bough.stem.getBounds()
            assertTrue("verse $number", foot.left < 0f && foot.right > 0f)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun readingInEnglishByNight() {
        show("en-night-reader") { Reader(7_500) }
        compose.onNodeWithText("of the universe").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun readingInArabicByNight() {
        // Meanings are English, so they're off when the phone is in Arabic.
        show("ar-night-reader") { Reader(12_400, meanings = false, playing = false) }
        compose.onNodeWithTag("surah-title").assertIsDisplayed().assertContentDescriptionEquals("سورة الفاتحة")
        // Under the name is which verse of how many the page is at, which is also the way to another verse. Numbers follow the phone's language too.
        compose.onNodeWithTag("verse-switch").assertIsDisplayed()
        assertTrue(compose.onAllNodes(hasText("من ٥", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithContentDescription("الآية ٤").assertIsDisplayed()
    }

    private val ikhlas = listOf(
        verse("Say, \"He is Allah, [who is] One,", "قُلْ" to "Say", "هُوَ" to "He", "ٱللَّهُ" to "(is) Allah", "أَحَدٌ" to "the One"),
        verse("Allah, the Eternal Refuge.", "ٱللَّهُ" to "Allah", "ٱلصَّمَدُ" to "the Eternal, the Absolute"),
        verse("He neither begets nor is born,", "لَمْ" to "Not", "يَلِدْ" to "He begets", "وَلَمْ" to "and not", "يُولَدْ" to "He is begotten"),
        verse(
            "Nor is there to Him any equivalent.\"",
            "وَلَمْ" to "And not", "يَكُن" to "is", "لَّهُۥ" to "for Him", "كُفُوًا" to "equivalent", "أَحَدٌۢ" to "any [one]",
        ),
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theBasmalaIsOneCalligraphicPiece() {
        // Any surah but Al-Fatihah (whose first verse it is) and At-Tawbah opens with it.
        show("en-night-reader-basmala") {
            ReaderContent(
                reading = Reading(112, ikhlas, track.copy(surah = 112), timings(ikhlas)), showMeanings = true, playing = true,
                position = { 200 }, duration = 33_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        compose.onNodeWithContentDescription("بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ").assertIsDisplayed()
        // The verse's number is above the verse, at the left.
        val page = compose.onNodeWithTag("verses").fetchSemanticsNode().boundsInRoot
        val number = compose.onNodeWithContentDescription("Verse 1", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val firstWord = compose.onNodeWithText("Say").fetchSemanticsNode().boundsInRoot
        assertTrue("the number is at the left", number.center.x < page.left + page.width / 6)
        assertTrue("the number is above the verse", number.bottom <= firstWord.top)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun readingARecordingOfAnotherSurah() {
        show("en-day-reader-mismatch") { Reader(0, clarity = 0.4f) }
        compose.onNodeWithText("doesn't sound like Surah الفاتحة · Al-Fatihah", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun readingASurahWithNoRecitation() {
        var asked = false
        show("en-day-reader-no-recitation") {
            ReaderContent(
                reading = Reading(1, fatihah), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                withoutRecitation = { NoRecitationBar("A recitation of this surah isn't downloaded yet.", "Get ready") { asked = true } },
            )
        }
        // The words and meanings are all there to read; there is just no player.
        compose.onNodeWithContentDescription("Verse 1").assertIsDisplayed()
        compose.onNodeWithText("In (the) name").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next verse").assertDoesNotExist()
        compose.onNodeWithText("Get ready").performClick()
        assertTrue(asked)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theQuranTabListsEverySurah() {
        val status = Status.Working(Progress("b", Step.DOWNLOAD, 0.2f), "Surah Al-Baqarah", surah = 2)
        show("en-day-quran") { CompositionLocalProvider(LocalDoing provides Doing(status, StatusActions())) { Home(tab = 0, playlists = listOf(playlist), status = status) } }
        compose.onNodeWithText("Quran").assertIsDisplayed()
        compose.onNodeWithText("Al-Fatihah").assertIsDisplayed()
        compose.onNodeWithText("The Opener · 7 verses").assertIsDisplayed()
        compose.onNodeWithText("Al-Baqarah").assertIsDisplayed()
        // The surahs can be read while a download is under way. What is being done is shown as a
        // picture in two places: in the top bar, and under the number of the surah it is for.
        // The list itself is the surahs': the card with the buttons opens from the top bar.
        compose.onAllNodesWithContentDescription("Downloading the sound… 20%", useUnmergedTree = true).assertCountEquals(2)
        compose.onAllNodesWithText("Downloading the sound… 20%").assertCountEquals(0)
        // A surah waiting its turn has an hourglass under its number.
        compose.onNodeWithContentDescription("Waiting its turn", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRecitationCarriesOnWhileOtherScreensAreOpen() {
        var opened = false
        var toggled = false
        var stepped = 0
        show("en-day-now-reciting") {
            HomeContent(
                0, {}, listOf(playlist), null, StatusActions(), recited = setOf(1, 2), onSurah = {}, onOpen = {}, onAdd = {},
                nowPlaying = {
                    NowPlayingBar(
                        SURAHS[1], playing = true, position = 3_725_000, duration = 8_927_000, verse = 120, verses = 286,
                        onPlayPause = { toggled = true }, onPrevious = { stepped-- }, onNext = { stepped++ }, onOpen = { opened = true }, onStop = {},
                    )
                },
                inPlayer = 2, playerGoing = true,
            )
        }
        // Which surah it is can be read at a glance: its name large on the bar, with its number and its name in Latin letters.
        compose.onNodeWithTag("now-playing-name", useUnmergedTree = true).assertIsDisplayed().assertContentDescriptionEquals("2 · البقرة · Al-Baqarah")
        // And in the list its row is lit, and only its row: a screen reader is told it is the one reciting.
        compose.onNodeWithTag("surah-2").assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Reciting now"))
        assertEquals(1, compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription) and hasTestTagStartingWith("surah-")).fetchSemanticsNodes().size)
        // It does what the surah's player does: the verse being recited, the time, and from verse to verse. A long surah in a
        // recording hours long is too much for the bar to also say how many verses there are: that is what is left out, as before.
        compose.onNodeWithText("Verse 120", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1:02:05 / 2:28:47", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Verse 120 of 286", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Next verse").performClick()
        assertEquals(1, stepped)
        // That it is reciting is a picture, the bars of sound; the words are for a screen reader.
        compose.onNodeWithContentDescription("Reciting now").assertIsDisplayed()
        compose.onNodeWithText("Reciting now").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pause").performClick()
        assertTrue(toggled)
        // Tapping the bar goes back to the surah being recited.
        compose.onNodeWithContentDescription("Reciting now").performClick()
        assertTrue(opened)
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h640dp-420dpi")
    fun theSurahInThePlayerIsNamedOnANarrowPhoneToo() {
        // A long name, a long surah and a long recording, paused, on a narrow phone: the name is whole, and under it the verse
        // and the time gone; the whole time is what the line along the bar's top says anyway.
        show("en-day-now-reciting-narrow") {
            HomeContent(
                0, {}, listOf(playlist), null, StatusActions(), recited = setOf(1, 3), onSurah = {}, onOpen = {}, onAdd = {},
                nowPlaying = {
                    NowPlayingBar(
                        SURAHS[2], playing = false, position = 3_725_000, duration = 8_927_000, verse = 120, verses = 200,
                        onPlayPause = {}, onPrevious = {}, onNext = {}, onOpen = {}, onStop = {},
                    )
                },
                inPlayer = 3, playerGoing = false,
            )
        }
        compose.onNodeWithTag("now-playing-name", useUnmergedTree = true).assertIsDisplayed().assertContentDescriptionEquals("3 · آل عمران · Ali 'Imran")
        compose.onNodeWithText("Verse 120", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1:02:05", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1:02:05 / 2:28:47", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("surah-3").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recitation paused"))
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theSurahInThePlayerIsNamedAndLitInArabicByNight() {
        show("ar-night-now-reciting") {
            HomeContent(
                0, {}, listOf(playlist), null, StatusActions(), recited = setOf(1, 2), onSurah = {}, onOpen = {}, onAdd = {},
                nowPlaying = {
                    NowPlayingBar(
                        SURAHS[1], playing = true, position = 725_000, duration = 8_927_000, verse = 20, verses = 286,
                        onPlayPause = {}, onPrevious = {}, onNext = {}, onOpen = {}, onStop = {},
                    )
                },
                inPlayer = 2, playerGoing = true,
            )
        }
        // In Arabic the calligraphy is the name: there is no Latin spelling beside it.
        compose.onNodeWithText("2 · Al-Baqarah", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("now-playing-name", useUnmergedTree = true).assertIsDisplayed()
        // Where there is room, the verse is said of how many, beside the time gone and the whole time.
        compose.onNodeWithText("الآية ٢٠ من ٢٨٦", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("surah-2").assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "تُتلى الآن"))
    }

    /** A node whose test tag begins with [start]. */
    private fun hasTestTagStartingWith(start: String) = SemanticsMatcher("TestTag starts with '$start'") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(start) == true
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideThePlayerNamesTheSurahInItsButtonsRow() {
        // There is little height to give on a phone on its side: the name and the verse stand beside the buttons, and the player is no taller.
        show("en-day-reader-on-its-side-playing") { Reader(10_500, meanings = false) }
        compose.onNodeWithTag("playing-name").assertIsDisplayed()
        assertEquals(1, compose.onAllNodesWithTag("playing-name", useUnmergedTree = true).fetchSemanticsNodes().size)
        val name = compose.onNodeWithTag("playing-name").fetchSemanticsNode().boundsInRoot
        val play = compose.onNodeWithTag("play-button", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("the name is in the play button's row", name.top >= play.top && name.bottom <= play.bottom)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun offersToMoveToTheLastPlaceRead() {
        var moved = false
        var listened = false
        show("en-night-last-read") {
            HomeContent(
                0, {}, listOf(playlist), null, StatusActions(), recited = setOf(1, 2), onSurah = {}, onOpen = {}, onAdd = {},
                lastRead = LastRead(app.recitation.core.SURAHS[0], 5, fatihah[4].words.joinToString(" ") { it.madinah }), onLastRead = { moved = true }, onLastListen = { listened = true },
            )
        }
        // The card heads the list: what it is, the surah and the verse, and the verse's own words.
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Al-Fatihah · verse 5", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("continue-words", useUnmergedTree = true).assertIsDisplayed()
        // A screen reader is told the place in one sentence.
        compose.onNodeWithContentDescription("Last read: الفاتحة · Al-Fatihah, verse 5").assertIsDisplayed()
        // A tap on the card opens the surah there; its play button opens it reciting.
        compose.onNodeWithTag("continue").performClick()
        assertTrue(moved && !listened)
        compose.onNodeWithContentDescription("Continue listening from here").performClick()
        assertTrue(listened)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun offersTheLastPlaceInsideASurahToo() {
        var moved = false
        show("en-day-reader-last-read") {
            ReaderContent(
                reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = true,
                position = { 200 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                suggestion = { LastReadBar(verse = 5, onGo = { moved = true }, onDismiss = {}) },
            )
        }
        compose.onNodeWithText("You stopped at verse 5.").assertIsDisplayed()
        compose.onNodeWithText("Move to last read").performClick()
        assertTrue(moved)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theRecitationWaitsAndSaysWhichVersesItWillRecite() {
        show("en-day-reader-range") {
            ReaderContent(
                reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = false,
                position = { 0 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                range = 1..3,
            )
        }
        // Not playing: the recitation waits for the reader. The bar says which verses it will recite.
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        compose.onNodeWithContentDescription("What to play: Verses 2 – 4").assertIsDisplayed()
        // Choosing them is in the surah's menu, which says which are chosen; from there the chooser opens.
        compose.onNodeWithContentDescription("Reading settings").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-reader-menu-range.png")
        compose.onNodeWithText("2 – 4").assertIsDisplayed()
        // (The chooser itself isn't opened here: its slider, inside a dialog, never comes to rest under these tests.)
        compose.onNodeWithText("What to play").assertHasClickAction()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun choosingTheFirstAndLastVerse() {
        var range = 1..3
        compose.setContent {
            var shown by remember { mutableStateOf(range) }
            RecitationTheme { Surface(color = MaterialTheme.colorScheme.background) { RangeChooser(7, shown) { shown = it; range = it } } }
        }
        compose.onNodeWithText("Start at verse").assertIsDisplayed()
        compose.onNodeWithText("End after verse").assertIsDisplayed()
        // One verse earlier at the start, one later at the end.
        compose.onAllNodesWithContentDescription("Smaller").onFirst().performClick()
        compose.onAllNodesWithContentDescription("Larger")[1].performClick()
        compose.waitForIdle()
        assertTrue("got $range", range == 0..4)
        compose.onRoot().captureRoboImage("build/screens/en-day-range-chooser.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theTextCanBeMadeLarger() {
        fun wordHeight() = compose.onNodeWithText("ٱلْعَـٰلَمِينَ", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height
        var scale by mutableFloatStateOf(1f)
        compose.setContent {
            RecitationTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ReaderContent(
                        reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = false,
                        position = { 7_500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                        textScale = scale,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Reading settings").assertIsDisplayed()
        val before = wordHeight()
        scale = 1.5f
        compose.waitForIdle()
        assertTrue("the words are drawn larger", wordHeight() > before * 1.3f)
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-large-text.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theTextSizeControlsStepByTenths() {
        var scale by mutableFloatStateOf(1f)
        compose.setContent { RecitationTheme { Surface(color = MaterialTheme.colorScheme.background) { TextSizeControls(scale) { scale = it } } } }
        compose.onNodeWithText("100%").assertIsDisplayed()
        repeat(5) { compose.onNodeWithContentDescription("Larger").performClick() }
        compose.onNodeWithText("150%").assertIsDisplayed()
        repeat(20) { compose.onNodeWithContentDescription("Smaller").performClick() }
        // It stops at the smallest size rather than shrinking to nothing.
        compose.onNodeWithText("70%").assertIsDisplayed()
    }

    /** A recording being listened to and another whose sound is being downloaded meanwhile. */
    private val twoLanes = Status.Working(
        Progress("b", Step.LISTEN, 0.43f, speed = 1.1f), "Surah Al-Baqarah", surah = 2,
        fetching = Status.Working(Progress("c", Step.DOWNLOAD, 0.2f), "Surah Al-imran", surah = 3),
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aSoundBeingDownloadedShowsBesideTheListening() {
        show("en-day-recordings-two-lanes") { Recordings(twoLanes) }
        // On the card: the listening, and under it the download with the surah it is for. On the list: each recording's own ring.
        compose.onNodeWithTag("fetching-beside").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Listening to the recitation… 43%").assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Downloading the sound… 20%").assertCountEquals(2)
        // The one being downloaded isn't shown as waiting its turn.
        compose.onAllNodesWithContentDescription("Waiting its turn").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun inTheListOfSurahsBothTheOneListenedToAndTheOneDownloadedShowTheirRings() {
        show("en-day-quran-two-lanes") { Home(tab = 0, playlists = listOf(playlist), status = twoLanes) }
        compose.onNodeWithContentDescription("Listening to the recitation… 43%").assertIsDisplayed()
        compose.onNodeWithContentDescription("Downloading the sound… 20%").assertIsDisplayed()
    }

    @Test
    fun theWorkOnARecordingIsFoundWhicheverLaneItIsIn() {
        assertEquals(Step.LISTEN, twoLanes.on("b")?.progress?.step)
        assertEquals(Step.DOWNLOAD, twoLanes.on("c")?.progress?.step)
        assertNull(twoLanes.on("d"))
        assertNull(twoLanes.on(null))
        assertEquals(Step.DOWNLOAD, twoLanes.onSurah(3)?.progress?.step)
        assertNull(twoLanes.onSurah(0))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun recordingsInEnglishByDay() {
        var cancelled: Track? = null
        show("en-day-recordings") { Recordings(Status.Working(Progress("b", Step.LISTEN, 0.43f, speed = 1.1f), "Surah Al-Baqarah", surah = 2), onCancel = { cancelled = it }) }
        // What is being done is said in words, on the card at the top; the pictures beside the recording say the same to a screen reader.
        compose.onNodeWithContentDescription("2 of 7 ready").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Listening to the recitation… 43%").assertCountEquals(2)
        compose.onAllNodesWithText("Listening to the recitation… 43%").assertCountEquals(1)
        compose.onAllNodesWithText("1.1×").assertCountEquals(2)
        compose.onNodeWithContentDescription("Waiting its turn").assertIsDisplayed()
        // Each recording is laid out like a surah in the Quran tab: its number with its mark, and under its name the recording's own title.
        compose.onNodeWithText("سورة البقرة | Surah Al-Baqarah").assertIsDisplayed()
        compose.onNodeWithText("Choose surah").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        // The cross on a queued recording takes just that one out. (The first cross is the card's, which calls everything off.)
        compose.onAllNodesWithContentDescription("Cancel")[1].performClick()
        assertTrue(cancelled?.id == "b")
    }

    /** The first [words] words placed, each a second long, with the listening [heardMs] into the recording. */
    private fun timingsSoFar(words: Int, heardMs: Int): Timings {
        var left = words
        val placed = timings(fatihah).verses.map { verse -> verse.take(left).also { left -= it.size } }.filter { it.isNotEmpty() }
        return Timings(placed, 1f, heardMs)
    }

    @Composable
    private fun HalfHeardReader(positionMs: Int, listening: Boolean = true, speed: Float = 0f, sketch: IntArray? = null, listeningAt: Int = -1, playing: Boolean = true, onSeek: (Int) -> Unit = {}, onPlayPause: () -> Unit = {}) = ReaderContent(
        reading = Reading(1, fatihah, track.copy(ready = false, playable = true, wanted = listening), timingsSoFar(words = 8, heardMs = 8_000).sketched(sketch)),
        showMeanings = true, playing = playing, position = { positionMs }, duration = 74_000,
        onBack = {}, onMeanings = {}, onPlayPause = onPlayPause, onSeek = onSeek, listening = listening, speed = speed, listeningAt = listeningAt,
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theReaderShowsWhatIsBeingDoneToItsRecordingAndWhere() {
        // It is being listened to, at 0:20 of it: the ear in its ring and the speed are over the line, and a mark stands on the line there.
        val here = Status.Working(Progress("a", Step.LISTEN, 0.27f, speed = 1.2f, atMs = 20_000), "Al-Fatihah", surah = 1)
        show("en-day-reader-doing-here") {
            CompositionLocalProvider(LocalDoing provides Doing(here, StatusActions())) { HalfHeardReader(6_500, speed = 1.2f, listeningAt = 20_000) }
        }
        compose.onNodeWithContentDescription("Listening to the recitation… 27%").assertIsDisplayed()
        compose.onNodeWithText("1.2×").assertIsDisplayed()
        compose.onNodeWithText("Listening to the recitation… 27%").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whileAnotherSurahIsWorkedOnTheReaderShowsWhich() {
        // This recording waits its turn: an hourglass over the line. What is being done meanwhile, and for which surah,
        // isn't in the player: it is at the end of the top bar, which is there whenever the recitation is paused.
        val there = Status.Working(Progress("b", Step.DOWNLOAD, 0.4f), "Al-Baqarah", surah = 2)
        var paused = false
        show("en-day-reader-doing-elsewhere") {
            CompositionLocalProvider(LocalDoing provides Doing(there, StatusActions(pause = { paused = true }))) { HalfHeardReader(6_500, playing = false) }
        }
        compose.onNodeWithContentDescription("Waiting its turn").assertIsDisplayed()
        compose.onNodeWithContentDescription("Downloading the sound… 40%").assertIsDisplayed()
        // Tapping it opens the whole of it: the words for the picture, and the buttons.
        compose.onNodeWithContentDescription("Downloading the sound… 40%").performClick()
        compose.onNodeWithText("Downloading the sound… 40%").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Pause").onLast().performClick()
        assertTrue(paused)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRecordingPlaysWhileItIsStillListenedTo() {
        // The first two verses have been placed; the recitation is in the second.
        var sought: Int? = null
        show("en-day-reader-listening") { HalfHeardReader(6_500, speed = 1.34f, onSeek = { sought = it }) }
        // How fast the listening is going; how far it has got is the line's colour, not a sentence.
        compose.onNodeWithContentDescription("Listening · 1.3× as fast as it plays").assertIsDisplayed()
        compose.onNodeWithText("1.3×").assertIsDisplayed()
        compose.onNodeWithText("Still listening to this recording: words light up as far as 0:08.").assertDoesNotExist()
        // A tap on a word moves nothing: it is a tap on its verse, as when a finger lands on a word while reading.
        compose.onNodeWithText("ٱلْحَمْدُ", useUnmergedTree = true).performClick()
        assertTrue(sought == null)
        // Held, a word that has a place is recited from; one the listening hasn't reached can't be yet.
        compose.onNodeWithText("ٱلْحَمْدُ", useUnmergedTree = true).performTouchInput { longClick() }
        assertTrue(sought == 4_000)
        sought = null
        compose.onNodeWithText("مَـٰلِكِ", useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Next verse").performClick()
        assertTrue(sought == null)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aWordIsRecitedFromWhenItIsHeldAndNotWhenItIsTapped() {
        // Paused in the second verse, with the first two verses placed.
        var sought: Int? = null
        var pressed = 0
        show("en-day-reader-word-tapped") { HalfHeardReader(6_500, playing = false, onSeek = { sought = it }, onPlayPause = { pressed++ }) }
        // A tap opens the verse's translation and leaves the recitation where it is, and paused.
        compose.onNodeWithText("ٱلْحَمْدُ", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(sought == null && pressed == 0)
        compose.onNodeWithText("[All] praise is [due] to Allah", substring = true).assertExists()
        // A finger that moves off while it is down is scrolling the page, not holding the word.
        compose.onNodeWithText("ٱلْحَمْدُ", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(0f, -120f))
            advanceEventTime(900)
            up()
        }
        compose.waitForIdle()
        assertTrue(sought == null && pressed == 0)
        // Held still, the recitation goes to the word and plays from it.
        compose.onNodeWithText("ٱلْحَمْدُ", useUnmergedTree = true).performTouchInput { longClick() }
        compose.waitForIdle()
        assertTrue(sought == 4_000 && pressed == 1)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePlayLineIsCutIntoVersesAndShowsEveryStretchHeard() {
        // Heard in order as far as 0:08, and out of turn from 0:40 to 0:55; the verses begin where the quick look put them.
        val there = app.recitation.core.Repeat(20, listOf(WordTiming(41_000, intArrayOf(3, 41_000))))
        val soFar = timingsSoFar(words = 8, heardMs = 8_000)
        val timings = Timings(soFar.verses, soFar.clarity, soFar.heardMs, listOf(there), listOf(40_000 until 55_000), intArrayOf(0, 4_000, 14_000, 24_000, 34_000, 47_000, 60_000))
        show("en-day-reader-bar-verses") {
            ReaderContent(
                reading = Reading(1, fatihah, track.copy(ready = false, playable = true, wanted = true), timings),
                showMeanings = true, playing = true, position = { 6_500 }, duration = 74_000,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, speed = 1.1f,
            )
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun pastWhatHasBeenHeardNoWordIsLit() {
        // The recitation has run ahead of the listening: the words are there to read, none framed.
        show("en-night-reader-ahead-of-listening") { HalfHeardReader(20_000) }
        compose.onNodeWithText("Still listening to this recording: words light up as far as 0:08.").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun aVerseNotHeardYetCanBeGoneToByTheQuickLookOverTheRecording() {
        // Two verses placed, as far as 8 s; a quick look over the recording says roughly where all five begin.
        var sought: Int? = null
        val sketch = intArrayOf(0, 4_000, 9_000, 14_000, 21_000)
        show("en-night-reader-unheard-verse") { HalfHeardReader(10_000, sketch = sketch, onSeek = { sought = it }) }
        // None of its words is placed, so all of it is lit rather than its number alone, and all of it is on the page.
        compose.onNodeWithTag("verse-lit", useUnmergedTree = true).assertIsDisplayed()
        // The recitation is in the third verse, which hasn't been heard: the verses either side are still within reach.
        compose.onNodeWithContentDescription("Next verse").performClick()
        assertTrue("went to $sought", sought == 14_000)
        compose.onNodeWithContentDescription("Previous verse").performClick()
        assertTrue("went to $sought", sought == 4_000)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRecordingWhoseListeningWasStoppedSaysSo() {
        show("en-day-reader-listening-stopped") { HalfHeardReader(6_500, listening = false) }
        compose.onNodeWithContentDescription("Not listened to the end yet: words light up as far as 0:08.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aRecordingCanBePlayedWhileItIsListenedTo() {
        val tracks = listOf(
            track,
            Track("b", "سورة البقرة | Surah Al-Baqarah", 8927, surah = 2, wanted = true, playable = true),
            Track("c", "سورة آل عمران | Surah Al-imran", 5253, surah = 3, playable = true),
        )
        var opened: Track? = null
        var asked: List<Track>? = null
        show("en-day-recordings-listening") {
            RecordingsContent(
                playlist.copy(tracks = tracks), Status.Working(Progress("b", Step.LISTEN, 0.43f), "Surah Al-Baqarah", surah = 2), StatusActions(),
                {}, { opened = it }, { asked = it }, {}, { _, _ -> }, {}, {},
            )
        }
        // Its sound is here, so it has a play button while the listening goes on.
        compose.onAllNodesWithContentDescription("Listening to the recitation… 43%").onFirst().assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Play")[1].performClick()
        assertTrue(opened?.id == "b")
        // One that is on the phone and hasn't been listened to the end says so, and is played like any
        // other: it is listened to as it plays, so there is nothing to ask for first.
        compose.onNodeWithContentDescription("Has a recitation on the phone, not listened to the end yet").assertIsDisplayed()
        compose.onNodeWithContentDescription("Get ready").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("Play")[2].performClick()
        assertTrue(opened?.id == "c")
        assertNull(asked)
    }

    /** Al-Fatihah as each script writes it: the Madinah mushaf's, the IndoPak one, and everyday spelling. */
    private class S(val madinah: String, val indopak: String, val everyday: String)

    private val fatihahInEveryScript = listOf(
        listOf(S("بِسۡمِ", "بِسۡمِ", "بِسْمِ"), S("ٱللَّهِ", "اللهِ", "اللَّهِ"), S("ٱلرَّحۡمَٰنِ", "الرَّحۡمٰنِ", "الرَّحْمَٰنِ"), S("ٱلرَّحِيمِ", "الرَّحِيۡمِ", "الرَّحِيمِ")),
        listOf(S("ٱلۡحَمۡدُ", "اَلۡحَمۡدُ", "الْحَمْدُ"), S("لِلَّهِ", "لِلّٰهِ", "لِلَّهِ"), S("رَبِّ", "رَبِّ", "رَبِّ"), S("ٱلۡعَٰلَمِينَ", "الۡعٰلَمِيۡنَۙ‏", "الْعَالَمِينَ")),
        listOf(S("ٱلرَّحۡمَٰنِ", "الرَّحۡمٰنِ", "الرَّحْمَٰنِ"), S("ٱلرَّحِيمِ", "الرَّحِيۡمِۙ‏", "الرَّحِيمِ")),
        listOf(S("مَٰلِكِ", "مٰلِكِ", "مَالِكِ"), S("يَوۡمِ", "يَوۡمِ", "يَوْمِ"), S("ٱلدِّينِ", "الدِّيۡنِؕ‏", "الدِّينِ")),
        listOf(S("إِيَّاكَ", "اِيَّاكَ", "إِيَّاكَ"), S("نَعۡبُدُ", "نَعۡبُدُ", "نَعْبُدُ"), S("وَإِيَّاكَ", "وَاِيَّاكَ", "وَإِيَّاكَ"), S("نَسۡتَعِينُ", "نَسۡتَعِيۡنُؕ‏", "نَسْتَعِينُ")),
        listOf(S("ٱهۡدِنَا", "اِهۡدِنَا", "اهْدِنَا"), S("ٱلصِّرَٰطَ", "الصِّرَاطَ", "الصِّرَاطَ"), S("ٱلۡمُسۡتَقِيمَ", "الۡمُسۡتَقِيۡمَۙ‏", "الْمُسْتَقِيمَ")),
        listOf(
            S("صِرَٰطَ", "صِرَاطَ", "صِرَاطَ"), S("ٱلَّذِينَ", "الَّذِيۡنَ", "الَّذِينَ"), S("أَنۡعَمۡتَ", "اَنۡعَمۡتَ", "أَنْعَمْتَ"), S("عَلَيۡهِمۡ", "عَلَيۡهِمۡ ۙ‏", "عَلَيْهِمْ"),
            S("غَيۡرِ", "غَيۡرِ", "غَيْرِ"), S("ٱلۡمَغۡضُوبِ", "الۡمَغۡضُوۡبِ", "الْمَغْضُوبِ"), S("عَلَيۡهِمۡ", "عَلَيۡهِمۡ", "عَلَيْهِمْ"), S("وَلَا", "وَلَا", "وَلَا"), S("ٱلضَّآلِّينَ", "الضَّآلِّيۡنَ‏", "الضَّالِّينَ"),
        ),
    ).let { scripts ->
        fatihah.mapIndexed { v, verse -> Verse(verse.words.mapIndexed { w, word -> scripts[v][w].let { Word(word.arabic, word.meaning, it.madinah, it.indopak, it.everyday) } }, verse.translation) }
    }

    /** The IndoPak font is fetched by the app, not kept in the repo: point INDOPAK_FONT at a copy to draw that script. */
    private val indopak = System.getenv("INDOPAK_FONT")?.let(::File)?.takeIf { it.exists() }?.let { FontFamily(Font(it)) }

    @Composable
    private fun ReaderIn(script: Script, meanings: Boolean = false) = ReaderContent(
        reading = Reading(1, fatihahInEveryScript, track, timings(fatihah)), showMeanings = meanings, playing = true,
        position = { 7_500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
        script = script, indopak = indopak,
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theVersesInTheMadinahMushafsScript() {
        show("en-day-script-madinah") { ReaderIn(Script.MADINAH) }
        // The Madinah mushaf writes the alif that isn't pronounced with a wasla, and its sukun as a small open head.
        compose.onNodeWithText("ٱلۡحَمۡدُ", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theVersesInTheAmiriHand() {
        show("en-day-script-amiri") { ReaderIn(Script.AMIRI) }
        compose.onNodeWithText("ٱلْحَمْدُ", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theVersesInEverydaySpelling() {
        show("en-day-script-everyday") { ReaderIn(Script.EVERYDAY) }
        // "العالمين" with its alif written out, as at school.
        compose.onNodeWithText("الْعَالَمِينَ", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theVersesInTheIndoPakScript() {
        show("en-day-script-indopak") { ReaderIn(Script.INDOPAK) }
        // Without its font on the phone the script isn't used: the Madinah mushaf's stands in.
        compose.onNodeWithText(if (indopak != null) "اَلۡحَمۡدُ" else "ٱلۡحَمۡدُ", useUnmergedTree = true).assertIsDisplayed()
    }

    private val hamidullah = Pack(Kind.TRANSLATION, "131", "Hamidullah", "french", "Muhammad Hamidullah")
    private val maududi = Pack(Kind.TRANSLATION, "97", "Tafheem e Qur'an", "urdu", "Syed Abu Ali Maududi", rtl = true)
    private val haleem = Pack(Kind.TRANSLATION, "85", "M.A.S. Abdel Haleem", "english", "Abdul Haleem")
    private val jalalayn = Pack(Kind.TRANSLATION, "74", "Al-Jalalayn", "arabic", "Jalal ad-Din al-Mahalli")
    private val ibnKathir = Pack(Kind.EXEGESIS, "169", "Ibn Kathir (Abridged)", "english", "Hafiz Ibn Kathir")

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whatThePageIsMadeOfIsChosenFromFourRows() {
        var opened: Kind? = null
        val chosen = mapOf(Kind.SCRIPT to Pack.of(Script.MADINAH), Kind.MEANINGS to Pack.ENGLISH, Kind.TRANSLATION to hamidullah, Kind.EXEGESIS to null)
        show("en-day-choices") {
            CompositionLocalProvider(LocalChoosing provides Choosing(chosen) { opened = it }) { Column(Modifier.padding(vertical = 12.dp)) { ChoiceRows() } }
        }
        // Each row says what is chosen now; no exegesis until one is.
        compose.onNodeWithText("Uthmani · Madinah mushaf").assertIsDisplayed()
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithText("Hamidullah").assertIsDisplayed()
        compose.onNodeWithText("None").assertIsDisplayed()
        compose.onNodeWithText("Explanation (tafsir)").performClick()
        assertEquals(Kind.EXEGESIS, opened)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aTranslationIsChosenFromAListThatSaysWhereEachOneIs() {
        var picked: Pack? = null
        var deleted: Pack? = null
        val states = mapOf(
            Pack.SAHEEH.key to PackState.InApp, hamidullah.key to PackState.OnPhone(1_240_000), maududi.key to PackState.Fetching(0.4f),
            haleem.key to PackState.Waiting, jalalayn.key to PackState.ToFetch,
        )
        show("en-day-pick-translation") {
            PickerContent(
                Kind.TRANSLATION, listOf(hamidullah, maududi, Pack.SAHEEH, haleem, jalalayn), listed = true, chosen = Pack.SAHEEH,
                stateOf = { states.getValue(it.key) }, onPick = { picked = it }, onNone = null, onDelete = { deleted = it }, modifier = Modifier.padding(16.dp),
            )
        }
        // Under their languages: the phone's own first, then Arabic, then the rest by name.
        val tops = listOf("English", "Arabic", "French", "Urdu").map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }
        assertEquals(tops.sorted(), tops)
        compose.onNodeWithText("With the app").assertIsDisplayed()
        compose.onNodeWithContentDescription("Chosen").assertIsDisplayed()
        compose.onNodeWithContentDescription("Downloading… 40%").assertIsDisplayed()
        compose.onNodeWithContentDescription("Waiting to be downloaded").assertIsDisplayed()
        // One not on the phone is fetched by choosing it; one that is, and isn't in use, can be taken off.
        compose.onNodeWithContentDescription("Not on the phone: a tap downloads it").assertIsDisplayed()
        compose.onNodeWithText("Al-Jalalayn").performClick()
        assertEquals(jalalayn, picked)
        compose.onNodeWithContentDescription("Take Hamidullah off the phone").performClick()
        assertEquals(hamidullah, deleted)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theLanguagesOfWordMeaningsHaveArabicAmongThem() {
        var picked: Pack? = null
        show("en-day-pick-meanings") {
            PickerContent(
                Kind.MEANINGS, Pack.MEANINGS, listed = true, chosen = Pack.ENGLISH,
                stateOf = { if (it.inApp) PackState.InApp else PackState.ToFetch }, onPick = { picked = it }, onNone = null, onDelete = {}, modifier = Modifier.padding(16.dp),
            )
        }
        // Arabic, with where its meanings are from, right under the one that comes with the app.
        compose.onNodeWithText("معاني الكلمات · QuranEnc.com").assertIsDisplayed()
        assertTrue(compose.onNodeWithText("العربية").fetchSemanticsNode().boundsInRoot.top < compose.onNodeWithText("اردو").fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("العربية").performClick()
        assertEquals(Pack.ARABIC, picked)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun wordMeaningsInArabicStandUnderTheWordsThatWantExplaining() {
        // Al-Fatihah's first five verses with QuranEnc.com's meanings, each put under its word.
        val told = listOf(
            "بِسْمِ اللهِ: أَيْ: أَبْتَدِئُ قِرَاءَتِي مُسْتَعِينًا بِاسْمِ اللهِ.\r\nالرَّحْمنِ: الَّذِي وَسِعَتْ رَحْمَتُهُ جَمِيعَ الْخَلْقِ.\r\nالرَّحِيمِ: الَّذِي يَرْحَمُ المُؤمِنِينَ.",
            "رَبِّ: الرَّبُّ: المُرَبِّي لِخَلْقِهِ بِنِعَمِهِ.\nالْعَالَمِينَ: كُلِّ مَنْ سِوَى اللهِ تَعَالَى.",
            "",
            "يَوْمِ الدِّينِ: يَوْمِ الجَزَاءِ وَالحِسَابِ.",
            "إِيَّاكَ نَعْبُدُ: لَا نَعْبُدُ إِلَّا أَنْتَ.\nوإِيَّاكَ نَسْتَعِينُ: لَا نَسْتَعِينُ فِي قَضَاءِ حَوَائِجِنَا إِلَّا بِكَ.",
        )
        val placed = app.recitation.core.Glosses.place(fatihah.map { verse -> verse.words.map { it.arabic } }, told)
        val verses = fatihah.mapIndexed { v, verse -> Verse(verse.words.mapIndexed { k, word -> Word(word.arabic, placed[v][k]) }, verse.translation) }
        show("en-day-reader-arabic-meanings") { Reader(0, verses = verses, playing = false) }
        // The words that want explaining have their meaning, found though the page spells them as the mushaf does.
        compose.onNodeWithText("كُلِّ مَنْ سِوَى اللهِ تَعَالَى.").assertIsDisplayed()
        // (Further down the page since 1.142, a meaning on two lines above it having room for both.)
        compose.onNodeWithText("يَوْمِ الجَزَاءِ وَالحِسَابِ.").performScrollTo().assertIsDisplayed()
        // A word every reader knows has nothing under it, and nothing in English either.
        assertEquals("", verses[1].words[0].meaning)
        compose.onNodeWithText("All praises and thanks").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theScriptsInArabicByNightWithTheOneToBeFetched() {
        var picked: Pack? = null
        show("ar-night-pick-script") {
            PickerContent(
                Kind.SCRIPT, Pack.SCRIPTS, listed = true, chosen = Pack.of(Script.MADINAH),
                stateOf = { if (it.inApp) PackState.InApp else PackState.ToFetch }, onPick = { picked = it }, onNone = null, onDelete = {}, modifier = Modifier.padding(16.dp),
            )
        }
        compose.onNodeWithText("عثماني · مصحف المدينة").assertIsDisplayed()
        compose.onNodeWithText("إندوباك (شبه القارة الهندية)").performClick()
        assertEquals(Pack.INDOPAK, picked)
        // The IndoPak script is the one that has to be fetched.
        assertEquals(1, compose.onAllNodesWithContentDescription("ليس على الهاتف: يُنزَّل بنقرة").fetchSemanticsNodes().size)
    }

    private val saadi = Pack(Kind.EXEGESIS, "91", "تفسير السعدي", "arabic", "السعدي", rtl = true)
    private val muyassar = Pack(Kind.EXEGESIS, "16", "التفسير الميسر", "arabic", "مجمع الملك فهد", rtl = true)

    /** Ibn Kathir on the first three verses of Al-Fatihah, cut short: a long one with headings and a footnote mark, a short one, and one explained with the verse before it. */
    private val kathirSays = listOf(
        "<h2>The meaning of Al-Fatihah and its various names</h2><p>This Surah is called Al-Fatihah, that is, the Opener of the Book, the Surah with which prayers are begun<sup foot_note=1>1</sup>.</p>" +
            "<p>It is also called Umm Al-Kitab, the Mother of the Book, according to the majority of the scholars.</p>" +
            List(12) { "<p>Paragraph ${it + 1} of the explanation, which runs on for a good while so that there is more of it than a few lines can show under the verse.</p>" }.joinToString("") +
            "<h2>The virtues of Al-Fatihah</h2><p>The last paragraph of them all.</p>",
        "<p>All praise and thanks are due to Allah alone.</p>",
        "",
    )
    private val saadiSays = listOf("<p>أي: أبتدئ بكل اسم لله تعالى.</p>", "<p>الحمد هو الثناء على الله بصفات الكمال.</p>", "<p>اسمان دالان على أنه تعالى ذو الرحمة الواسعة العظيمة.</p>")

    @Composable
    private fun Explanations(
        explainers: List<Pack> = listOf(ibnKathir, saadi, muyassar), verses: List<Verse> = fatihah.take(3), start: Int = 1,
        state: (Pack) -> Explaining = { if (it == ibnKathir) Explaining.Here(kathirSays) else if (it == saadi) Explaining.Here(saadiSays) else Explaining.Fetching },
        onAdd: () -> Unit = {}, onRetry: (Pack) -> Unit = {}, onOpen: (Int) -> Unit = {}, onPlay: ((Int) -> Unit)? = null, onBack: () -> Unit = {},
    ) = ExplanationContent(SURAHS[0], verses, start, explainers, state, onBack = onBack, onAdd = onAdd, onRetry = onRetry, onOpen = onOpen, onPlay = onPlay)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePageOfExplanationsHasEveryExplainerUnderEachVerse() {
        var added = 0
        var opened = 0
        var back = 0
        show("en-day-explanation") { Explanations(onAdd = { added++ }, onOpen = { opened = it }, onBack = { back++ }) }
        compose.onNodeWithText("Explanation").assertIsDisplayed()
        compose.onNodeWithText("Al-Fatihah, verse 1 of 3").assertIsDisplayed()
        // The verse, then each explainer by name in the order chosen, with the start of what it says.
        compose.onNodeWithText("In the name of Allah, the Entirely Merciful, the Especially Merciful.").assertIsDisplayed()
        val names = compose.onAllNodesWithTag("explanation-name", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.top }
        assertTrue(names.size >= 3 && names[0] < names[1] && names[1] < names[2])
        compose.onAllNodesWithText("Ibn Kathir (Abridged)").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("تفسير السعدي").onFirst().assertIsDisplayed()
        compose.onNodeWithText("The meaning of Al-Fatihah and its various names", substring = true).assertIsDisplayed()
        compose.onNodeWithText("أي: أبتدئ بكل اسم لله تعالى.").assertIsDisplayed()
        // One that is on its way says so, and the others are there to read meanwhile.
        compose.onAllNodesWithText("Fetching this explanation…").onFirst().assertExists()
        // A short one has no more to open; the long one has, and its last paragraph isn't on the page until it is opened.
        compose.onNodeWithText("The last paragraph of them all.").assertDoesNotExist()
        compose.onAllNodesWithTag("explanation-all").assertCountEquals(1)
        compose.onNodeWithTag("explanation-all").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("This Surah is called Al-Fatihah, that is, the Opener of the Book, the Surah with which prayers are begun.").assertIsDisplayed()
        compose.onNodeWithTag("explanations").performScrollToNode(hasText("The last paragraph of them all."))
        compose.onRoot().captureRoboImage("build/screens/en-day-explanation-open.png")
        // Deep in it, with its name gone off the top, the bar says whose words these are.
        compose.onNodeWithTag("explanation-title", useUnmergedTree = true).assertTextEquals("Ibn Kathir (Abridged)")
        compose.onNodeWithText("The last paragraph of them all.").assertIsDisplayed()
        // Closed at its foot, the page is back where the explanation began.
        compose.onNodeWithTag("explanation-less").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("The last paragraph of them all.").assertDoesNotExist()
        compose.onNodeWithTag("explanation-all").assertIsDisplayed()
        compose.onNodeWithTag("explanation-title", useUnmergedTree = true).assertTextEquals("Explanation")
        // A verse explained with the one before it says so.
        compose.onNodeWithTag("explanations").performScrollToNode(hasText("Explained together with verse 2"))
        compose.onNodeWithText("Explained together with verse 2").assertIsDisplayed()
        // The ways out: to the verse in the surah, to the list of explainers, and back. No reciting where nothing recites.
        compose.onNodeWithContentDescription("Open verse 3 in the surah").performClick()
        assertEquals(3, opened)
        compose.onAllNodesWithContentDescription("Recite from verse 3").assertCountEquals(0)
        // With explainers chosen, the plus in the bar is the one way to another: the page begins with the verse.
        compose.onNodeWithTag("explanation-add").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add an explanation").performClick()
        assertEquals(1, added)
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, back)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePageOfExplanationsOpensAtTheVerseAskedForAndGoesToTheOthers() {
        // Forty verses, each with one short explanation.
        val many = List(40) { fatihah[it % fatihah.size] }
        val says = List(40) { "<p>What is said of verse ${it + 1}.</p>" }
        var recited = 0
        show("en-day-explanation-at") { Explanations(listOf(ibnKathir), many, start = 20, state = { Explaining.Here(says) }, onPlay = { recited = it }) }
        compose.onNodeWithText("Al-Fatihah, verse 20 of 40").assertIsDisplayed()
        compose.onNodeWithText("What is said of verse 20.").assertIsDisplayed()
        // Where the surah's recitation is in the player, a verse is recited from here.
        compose.onNodeWithContentDescription("Recite from verse 20").performClick()
        assertEquals(20, recited)
        // The verses before it are a scroll away, and the bar says where the page is.
        compose.onNodeWithTag("explanations").performTouchInput { swipeDown(startY = top + 300f, endY = bottom - 100f) }
        compose.waitForIdle()
        assertTrue((1..19).any { compose.onAllNodesWithText("What is said of verse $it.").fetchSemanticsNodes().isNotEmpty() })
        compose.onAllNodesWithText("Al-Fatihah, verse 20 of 40").assertCountEquals(0)
        // Or the bar is tapped and a verse chosen by its number.
        compose.onNodeWithTag("explanation-at", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Go to a verse").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNoExplainerChosenThePageOffersTheAddingOfOneAndOneThatFailedIsAskedForAgain() {
        var added = 0
        var explainers by mutableStateOf(emptyList<Pack>())
        var retried: Pack? = null
        show("en-day-explanation-none") { Explanations(explainers, state = { Explaining.Failed }, onAdd = { added++ }, onRetry = { retried = it }) }
        compose.onNodeWithText("No explanation has been chosen yet.", substring = true).assertIsDisplayed()
        // The verses are there all the same.
        compose.onNodeWithText("In the name of Allah, the Entirely Merciful, the Especially Merciful.").assertIsDisplayed()
        compose.onNodeWithText("Add an explanation").performClick()
        assertEquals(1, added)
        // One that couldn't be fetched says so under its name, and a tap asks again.
        explainers = listOf(saadi)
        compose.waitForIdle()
        compose.onAllNodesWithText("No explanation has been chosen yet.", substring = true).assertCountEquals(0)
        // Nor does the page offer to add one any more: that is the plus in the bar.
        compose.onNodeWithTag("explanation-add").assertDoesNotExist()
        compose.onAllNodesWithTag("explanation-failed").onFirst().performClick()
        assertEquals(saadi, retried)
    }

    @Test
    @Config(qualifiers = "ar-rSA-w411dp-h891dp-420dpi")
    fun thePageOfExplanationsInArabic() {
        show("ar-day-explanation") { Explanations(listOf(saadi, ibnKathir)) }
        compose.onNodeWithText("التفسير").assertIsDisplayed()
        compose.onNodeWithContentDescription("أضف تفسيراً").assertIsDisplayed()
        // The English explainer reads from the left under the Arabic one, which reads from the right.
        val arabic = compose.onNodeWithText("أي: أبتدئ بكل اسم لله تعالى.").fetchSemanticsNode()
        val english = compose.onAllNodesWithTag("explanation-start", useUnmergedTree = true).fetchSemanticsNodes()[1]
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Rtl, arabic.layoutInfo.layoutDirection)
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Ltr, english.layoutInfo.layoutDirection)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun severalExegesesCanBeChosenAtOnce() {
        var picked: Pack? = null
        show("en-day-exegeses-chosen") {
            PickerContent(
                Kind.EXEGESIS, listOf(ibnKathir, saadi, muyassar), listed = true, chosen = ibnKathir,
                stateOf = { if (it == muyassar) PackState.ToFetch else PackState.OnPhone(2_000_000) }, onPick = { picked = it }, onNone = {}, onDelete = {},
                modifier = Modifier.padding(16.dp), chosenToo = listOf(ibnKathir, saadi),
            )
        }
        compose.onNodeWithText("Choose as many as you like", substring = true).assertIsDisplayed()
        // Both chosen ones are ticked, and neither can be taken off the phone while it is in use.
        compose.onAllNodesWithContentDescription("Chosen").assertCountEquals(2)
        compose.onAllNodesWithContentDescription("off the phone", substring = true).assertCountEquals(0)
        compose.onNodeWithText("التفسير الميسر").performClick()
        assertEquals(muyassar, picked)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun everyVerseHasAButtonForItsExegesis() {
        var asked = 0
        show("en-day-reader-exegesis") { CompositionLocalProvider(LocalExplain provides { asked = it }) { Reader(7_500, playing = false) } }
        compose.onNodeWithContentDescription("Explanation of verse 2").performClick()
        assertEquals(2, asked)
    }

    private val pinned = listOf(Pin("p1", "Reading", VerseRef(1, 2)), Pin("p2", "Memorising", VerseRef(2, 255)))
    private val kept = listOf(
        VerseCollection(Marks.LATER, "", listOf(VerseRef(1, 5), VerseRef(2, 255))),
        VerseCollection("c1", "Verses of mercy", listOf(VerseRef(1, 3))),
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun eachVerseHasItsButtonsBesideItsNumber() {
        var sought: Int? = null
        var started = 0
        var marking: Int? = null
        var chosen: IntRange? = null
        show("en-day-reader-verse-buttons") {
            ReaderContent(
                reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = false,
                position = { 500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = { started++ }, onSeek = { sought = it },
                marks = VerseMarks(mapOf(1 to listOf("Reading")), setOf(2)), onMark = { marking = it },
                range = 0..6, onRange = { chosen = it },
            )
        }
        // A verse has no play button of its own: reciting from it is under its third button. From the third verse,
        // the recitation goes to its first word (the ninth, a second a word) and starts.
        compose.onAllNodesWithContentDescription("Recite from this verse").assertCountEquals(0)
        compose.onNodeWithContentDescription("More for verse 3").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Recite from this verse").performClick()
        compose.waitForIdle()
        assertTrue("sought $sought, started $started", sought == 8_000 && started == 1)
        // The bookmark opens the verse's pins and collections; it says so when the verse is already kept.
        compose.onAllNodesWithContentDescription("Pins and collections")[0].performClick()
        assertTrue(marking == 0)
        compose.onNodeWithContentDescription("Kept in a collection").assertIsDisplayed()
        // The rest is under the third button.
        compose.onNodeWithContentDescription("More for verse 2").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Copy verse").assertIsDisplayed()
        compose.onNodeWithText("Share verse").assertIsDisplayed()
        compose.onNodeWithText("Show translation").assertIsDisplayed()
        compose.onNodeWithText("Recite this verse only").performClick()
        assertTrue("chosen $chosen, sought $sought", chosen == 1..1 && sought == 4_000 && started == 2)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theVerseButtonsInArabic() {
        show("ar-night-reader-verse-buttons") {
            ReaderContent(
                reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = false, playing = false,
                position = { 500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, range = 0..6,
            )
        }
        compose.onNodeWithContentDescription("المزيد للآية ٢").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("نسخ الآية").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNoRecordingAVerseHasNoReciteButton() {
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(1, fatihah), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                )
            }
        }
        compose.onAllNodesWithContentDescription("Pins and collections")[0].assertIsDisplayed()
        compose.onNodeWithContentDescription("More for verse 2").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Copy verse").assertIsDisplayed()
        compose.onAllNodesWithText("Recite from this verse").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun pinsAndKeptVersesAreMarkedOnThePage() {
        var marking: Int? = null
        show("en-night-reader-marks") {
            ReaderContent(
                reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = false,
                position = { 7_500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                marks = VerseMarks(mapOf(1 to listOf("Reading")), setOf(2, 4)), onMark = { marking = it },
            )
        }
        compose.onNodeWithText("Reading").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Kept in a collection").onFirst().assertIsDisplayed()
        // A verse's number opens its pins and collections.
        compose.onNodeWithContentDescription("Verse 3").performClick()
        assertTrue(marking == 2)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h420dp-420dpi")
    fun aSurahOpensAtThePinnedVerse() {
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(1, fatihah), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, startVerse = 4,
                )
            }
        }
        compose.waitForIdle()
        // Verse 5 is at the top of the page; the title page and the first verses are above it, out of sight.
        compose.onNodeWithContentDescription("Verse 5").assertIsDisplayed()
        compose.onNodeWithContentDescription("Verse 1").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-opened-at-verse.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aVersesPinsAndCollections() {
        var moved: Pin? = null
        var added: String? = null
        var keeping: Pair<VerseCollection, Boolean>? = null
        show("en-day-verse-marks") {
            Column(Modifier.padding(24.dp)) {
                VerseMarksContent(
                    VerseRef(1, 2), pinned, kept,
                    MarkActions(newPin = { added = it }, movePin = { moved = it }, keep = { collection, on -> keeping = collection to on }),
                )
            }
        }
        // The pin on this verse can be taken off; the one elsewhere can be moved here.
        compose.onNodeWithText("On this verse").assertIsDisplayed()
        compose.onNodeWithText("البقرة · Al-Baqarah · verse 255").assertIsDisplayed()
        compose.onNodeWithText("Move here").performClick()
        assertTrue(moved?.id == "p2")
        // A pin left without a name gets one.
        compose.onNodeWithContentDescription("Pin this verse").performClick()
        assertTrue(added == "Pin 3")
        // Saving for later is a switch of its own, apart from the pins and the collections.
        compose.onNodeWithText("For later").assertIsDisplayed()
        compose.onNodeWithText("Save this verse for later").performScrollTo().performClick()
        assertTrue(keeping?.first?.id == Marks.LATER && keeping?.second == true)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-night-420dpi")
    fun aVersesPinsAndCollectionsInArabic() {
        show("ar-night-verse-marks") { Column(Modifier.padding(24.dp)) { VerseMarksContent(VerseRef(1, 2), pinned, kept, MarkActions()) } }
        compose.onNodeWithText("لوقتٍ لاحق").assertIsDisplayed()
        compose.onNodeWithText("البقرة · الآية ٢٥٥").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theSavedTabListsPinsAndCollections() {
        var opened: VerseRef? = null
        var collection: VerseCollection? = null
        show("en-night-saved") {
            HomeContent(2, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, saved = { modifier ->
                SavedTab(pinned, kept, onVerse = { opened = it }, onRemovePin = {}, onCollection = { collection = it }, modifier = modifier)
            })
        }
        compose.onNodeWithText("Saved").assertIsDisplayed()
        compose.onNodeWithText("الفاتحة · Al-Fatihah · verse 2").assertIsDisplayed()
        compose.onNodeWithText("Memorising").performClick()
        assertTrue(opened == VerseRef(2, 255))
        compose.onNodeWithText("2 verses").assertIsDisplayed()
        compose.onNodeWithText("Verses of mercy").performClick()
        assertTrue(collection?.id == "c1")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aCollectionShowsItsVerses() {
        var opened: VerseRef? = null
        var removed: VerseRef? = null
        show("en-day-collection") {
            CollectionContent(
                VerseCollection(Marks.LATER, "", listOf(VerseRef(1, 2), VerseRef(1, 5))),
                text = { fatihahInEveryScript[it.verse - 1] }, onBack = {}, onVerse = { opened = it }, onRemove = { removed = it }, onDelete = {},
            )
        }
        compose.onNodeWithText("For later").assertIsDisplayed()
        compose.onNodeWithText("It is You we worship and You we ask for help.").assertIsDisplayed()
        compose.onNodeWithText("الفاتحة · Al-Fatihah · verse 5").performClick()
        assertTrue(opened == VerseRef(1, 5))
        compose.onAllNodesWithContentDescription("Take out").onFirst().performClick()
        assertTrue(removed == VerseRef(1, 2))
        // The collection that comes with the app can't be deleted.
        compose.onNodeWithContentDescription("Delete collection").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theTitleBandHasTheNameAMenuButtonAndASearchButton() {
        var searching: String? = null
        show("en-day-title-band") {
            HomeContent(0, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, onQuery = { searching = it })
        }
        compose.onNodeWithText("Tilawah").assertIsDisplayed()
        compose.onNodeWithContentDescription("Menu").assertIsDisplayed()
        // The name is at the left, right beside the menu button.
        val name = compose.onNodeWithText("Tilawah").fetchSemanticsNode().boundsInRoot
        val menu = compose.onNodeWithContentDescription("Menu").fetchSemanticsNode().boundsInRoot
        assertTrue(name.left >= menu.right && name.left - menu.right < 60f)
        // No emblem and no second line: the band is the name between its two buttons.
        compose.onNodeWithText("Read the Quran word by word, and follow a recitation as you listen.").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search").performClick()
        assertTrue(searching == "")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theMenuButtonOpensTheMenu() {
        var appearance: Appearance? = null
        var opened: Kind? = null
        val chosen = mapOf(Kind.SCRIPT to Pack.of(Script.MADINAH), Kind.MEANINGS to Pack.ENGLISH, Kind.TRANSLATION to Pack.SAHEEH, Kind.EXEGESIS to null)
        compose.setContent {
            RecitationTheme {
                CompositionLocalProvider(LocalChoosing provides Choosing(chosen) { opened = it }) {
                    HomeContent(0, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, menu = {
                        MenuContent(Appearance.AUTO, { appearance = it }) { Text("Version 1.41") }
                    })
                }
            }
        }
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-night-menu.png")
        // What belongs to the whole app is here: how it looks, and its version.
        compose.onNodeWithText("Read the Quran word by word, and follow a recitation as you listen.").assertIsDisplayed()
        compose.onNodeWithText("Dark").performClick()
        assertTrue(appearance == Appearance.DARK)
        compose.onNodeWithText("Version 1.41").assertIsDisplayed()
        // What every surah's page is made of is chosen here, once for the whole app: each row opens its list.
        compose.onNodeWithText("Script").assertIsDisplayed()
        compose.onNodeWithText("Saheeh International").assertIsDisplayed()
        compose.onNodeWithText("Translation").performClick()
        assertEquals(Kind.TRANSLATION, opened)
        // What is turned to while reading is in a surah's own menu, not here as well.
        compose.onNodeWithText("Word meanings").assertDoesNotExist()
        compose.onNodeWithText("Text size").assertDoesNotExist()
        // The panel stands beside the page, which has gone aside by the panel's width: nothing of it lies under the panel.
        val panel = compose.onNodeWithTag("menu").fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithContentDescription("Menu").fetchSemanticsNode().boundsInRoot
        assertTrue("panel $panel, the page's menu button $button", panel.left <= 1f && button.left >= panel.right)
        // Its cross closes it, and the page comes back.
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("menu").assertDoesNotExist()
        assertTrue(compose.onNodeWithContentDescription("Menu").fetchSemanticsNode().boundsInRoot.left < 40f)
    }

    @Composable
    private fun Searching(query: String, hits: List<Hit> = emptyList(), onSurah: (Int) -> Unit = {}, onVerse: (VerseRef) -> Unit = {}) =
        HomeContent(0, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = onSurah, onOpen = {}, onAdd = {}, query = query, hits = hits, onVerse = onVerse)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun searchingFindsSurahsAndAVerseByItsNumbers() {
        var surah: Int? = null
        var verse: VerseRef? = null
        show("en-day-search") { Searching("kahf 10", onSurah = { surah = it }, onVerse = { verse = it }) }
        // The tabs step aside while searching.
        compose.onNodeWithText("Playlists").assertDoesNotExist()
        compose.onNodeWithText("الكهف · Al-Kahf · verse 10").performClick()
        assertTrue(verse == VerseRef(18, 10))
        compose.onNodeWithText("Al-Kahf").performClick()
        assertTrue(surah == 18)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun searchingFindsWordsInTheVerses() {
        var verse: VerseRef? = null
        val hits = listOf(
            Hit(VerseRef(1, 2), "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ", "[All] praise is [due] to Allah, Lord of the worlds -"),
            Hit(VerseRef(1, 5), "إِيَّاكَ نَعۡبُدُ وَإِيَّاكَ نَسۡتَعِينُ", "It is You we worship and You we ask for help."),
        )
        show("en-night-search-words") { Searching("worship", hits, onVerse = { verse = it }) }
        compose.onNodeWithText("In the verses").assertIsDisplayed()
        compose.onNodeWithText("الفاتحة · Al-Fatihah · verse 5").performClick()
        assertTrue(verse == VerseRef(1, 5))
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun searchingInArabic() {
        show("ar-night-search") { Searching("البقرة ٢٥٥") }
        compose.onNodeWithText("البقرة · الآية ٢٥٥").assertIsDisplayed()
        compose.onNodeWithContentDescription("البقرة").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun searchSaysWhatCanBeTypedAndWhenNothingIsFound() {
        var query by mutableStateOf("")
        compose.setContent { RecitationTheme { Searching(query) } }
        compose.onNodeWithText("Type a surah's name or number, a verse such as 2:255, or words from a verse or its translation.").assertIsDisplayed()
        query = "zzzz"
        compose.waitForIdle()
        compose.onNodeWithText("Nothing found.").assertIsDisplayed()
        compose.onNodeWithText("Words are looked for in the surahs already on the phone.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theScreenStaysOnWhileTheRecitationPlays() {
        var playing by mutableStateOf(true)
        var open by mutableStateOf(true)
        lateinit var screen: View
        compose.setContent {
            screen = LocalView.current
            RecitationTheme {
                if (open) {
                    ReaderContent(
                        reading = Reading(1, fatihah, track, timings(fatihah)), showMeanings = true, playing = playing,
                        position = { 7_500 }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        assertTrue(screen.keepScreenOn)
        // Paused, the phone may dim and sleep as usual.
        playing = false
        compose.waitForIdle()
        assertTrue(!screen.keepScreenOn)
        // Playing again, then the surah is left while it plays: the lists don't hold the screen on.
        playing = true
        compose.waitForIdle()
        assertTrue(screen.keepScreenOn)
        open = false
        compose.waitForIdle()
        assertTrue(!screen.keepScreenOn)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theFollowButtonPointsTheWayToTheRecitedWord() {
        var followed = 0
        show("en-night-follow-button") {
            Row(Modifier.padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                FollowButton(up = true) { followed++ }
                FollowButton(up = false) {}
            }
        }
        compose.onAllNodesWithContentDescription("Follow the recitation").onFirst().performClick()
        assertTrue(followed == 1)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theWordsBlocksShareAllOfTheVersesWidth() {
        compose.setContent { RecitationTheme { Reader(7_500, meanings = false) } }
        compose.waitForIdle()
        // The second verse's four words sit on one row; their blocks touch, and reach the page's edges but for a small margin.
        val blocks = listOf("ٱلْحَمْدُ", "لِلَّهِ", "رَبِّ", "ٱلْعَـٰلَمِينَ").map { word ->
            compose.onNodeWithText(word, useUnmergedTree = true).fetchSemanticsNode().parent!!.boundsInRoot
        }
        val page = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val margin = 6 * 420 / 160f
        assertTrue(abs(page.right - blocks.first().right - margin) < 1.5f && abs(blocks.last().left - page.left - margin) < 1.5f)
        for ((right, left) in blocks.zipWithNext()) assertTrue(abs(right.left - left.right) < 1f)
        assertTrue(blocks.all { abs(it.height - blocks.first().height) < 1f })
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theSurahsBarHasItsNameAndWhereThePageIs() {
        show("en-day-reader-bar") { Reader(7_500, playing = false) }
        // Back at one end; the surah's name in the middle of the bar, and under it which verse the page is at. Light or
        // dark and the reading's settings are no longer buttons at the other end: they are in the panel at the page's side.
        val back = compose.onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithTag("surah-title").fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(title.left > back.right)
        assertTrue("title $title on $screen", abs((title.left + title.right) / 2 - screen.width / 2) < 40f)
        compose.onNodeWithContentDescription("Dark page").assertDoesNotExist()
        val handle = compose.onNodeWithContentDescription("Reading settings").fetchSemanticsNode().boundsInRoot
        assertTrue("handle $handle", handle.top > back.bottom && handle.right >= screen.right - 1f)
        assertTrue(compose.onAllNodes(hasText("of 5", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        // The verse it is at opens the verses' numbers, to go to another.
        compose.onNodeWithTag("verse-switch").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("verse-navigator").assertIsDisplayed()
        compose.onNodeWithText("Go to a verse").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Text size").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun aSurahsMenuHoldsTheMeaningsTheSizeAndLightOrDark() {
        var meanings: Boolean? = null
        var scale: Float? = null
        var appearance: Appearance? = null
        show("en-night-reader-choices") {
            Column(Modifier.padding(24.dp).width(280.dp)) {
                ReadingChoices(true, { meanings = it }, 1f, { scale = it }, Appearance.AUTO, { appearance = it })
            }
        }
        compose.onNodeWithText("Word meanings").performClick()
        assertTrue(meanings == false)
        compose.onNodeWithContentDescription("Larger").performClick()
        assertTrue(scale == 1.1f)
        // Light or dark is right under the size of the text, above the colours of tajweed.
        val size = compose.onNodeWithText("Text size").fetchSemanticsNode().boundsInRoot
        val look = compose.onNodeWithText("Appearance").fetchSemanticsNode().boundsInRoot
        val colours = compose.onNodeWithText("Tajweed colours").fetchSemanticsNode().boundsInRoot
        assertTrue("size $size, appearance $look, colours $colours", size.bottom <= look.top && look.bottom < colours.top)
        compose.onNodeWithText("Dark").performClick()
        assertTrue(appearance == Appearance.DARK)
        // The script is the whole app's: it is in the first screen's menu, not here.
        compose.onNodeWithText("Everyday spelling").assertDoesNotExist()
        compose.onNodeWithText("Script").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theChoiceOfLightOrDarkIsKept() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        // The phone decides until the reader does.
        assertTrue(Choices(context, arabic = false).appearance == Appearance.AUTO)
        Choices(context, arabic = false).look(Appearance.DARK)
        assertTrue(Choices(context, arabic = false).appearance == Appearance.DARK)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun darkCanBeChosenWhileThePhoneIsLight() {
        // The phone is in its light mode; the app draws dark because that is what was chosen.
        compose.setContent { RecitationTheme(dark = true) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Reader(7_500) } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-dark-chosen-on-a-light-phone.png")
        compose.onNodeWithText("of the universe").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideThePageKeepsTheLineJustReadInViewToo() {
        // One verse of 40 words, several lines long even on a phone held on its side.
        val all = fatihah.flatMap { it.words }
        val long = Verse(List(40) { Word(all[it % all.size].arabic, "word ${it + 1}") }, "A long verse.")
        val words = long.words
        val firstOfVerse = 0
        var position by mutableIntStateOf(500)
        compose.setContent {
            CompositionLocalProvider(LocalSurahNames provides surahNames) {
                RecitationTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ReaderContent(
                            reading = Reading(1, listOf(long), track, timings(listOf(long))), showMeanings = true, playing = true,
                            position = { position }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        // Where the block of the verse's [w]th word is.
        fun block(w: Int) = compose.onNodeWithText("word ${w + 1}").fetchSemanticsNode().boundsInRoot
        var linesTurned = 0
        for (w in 1 until words.size) {
            position = (firstOfVerse + w) * 1000 + 500
            compose.waitForIdle()
            val page = compose.onNodeWithTag("verses").fetchSemanticsNode().boundsInRoot
            val now = block(w)
            val before = block(w - 1)
            if (now.top > before.top + 1f) {
                linesTurned++
                if (linesTurned == 1) compose.onRoot().captureRoboImage("build/screens/en-day-reader-on-its-side.png")
                // The recitation has gone on to the next line: the line it left is still wholly on the page...
                assertTrue("the line just read starts at ${before.top}, above the page's top at ${page.top}", before.top >= page.top - 1f)
                // ...and so is the line being recited.
                assertTrue(now.bottom <= page.bottom + 1f)
            }
        }
        assertTrue("the verse was meant to run over more than one line", linesTurned >= 1)
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun nothingLiesUnderACameraCutOutAtTheSide() {
        lateinit var screen: View
        compose.setContent {
            screen = LocalView.current
            RecitationTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { ClearOfTheSides { Reader(7_500, meanings = false, playing = false) } }
            }
        }
        compose.waitForIdle()
        fun leftmost() = compose.onAllNodesWithText("ٱلْعَـٰلَمِينَ", useUnmergedTree = true).onFirst().fetchSemanticsNode().parent!!.boundsInRoot.left
        val without = leftmost()
        // The phone reports a camera hole 120 px deep at its left edge.
        val cutOut = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(120, 0, 0, 0)).build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(screen, cutOut) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-cut-out.png")
        assertTrue("the leftmost word starts at ${leftmost()}, was at $without", leftmost() >= 120f && leftmost() >= without + 119f)
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        assertTrue(compose.onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot.left >= 120f)
    }

    /** The colour of one dot of a picture saved to app/build/screens. */
    private fun dot(picture: String, x: Int, y: Int): Int = android.graphics.BitmapFactory.decodeFile("build/screens/$picture.png").getPixel(x, y)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun thePhonesButtonsStandOnThePlayersColourAndNotOnThePage() {
        lateinit var screen: View
        var band = Color.Unspecified
        compose.setContent {
            screen = LocalView.current
            RecitationTheme(dark = false) {
                band = app.recitation.ui.LocalBanner.current.background
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { ClearOfTheSides { Reader(7_500, meanings = false, playing = false) } }
            }
        }
        // The phone reports its three buttons in a strip 126 px tall along the bottom.
        val buttons = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 126)).build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(screen, buttons) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-phone-buttons.png")
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // The player keeps clear of them, and its colour runs on down under them: by day the page there would be white under white buttons.
        assertTrue(compose.onNodeWithTag("play-button").fetchSemanticsNode().boundsInRoot.bottom <= root.bottom - 126f)
        for (x in listOf(20, root.width.toInt() / 2, root.width.toInt() - 20)) for (y in listOf(root.height.toInt() - 120, root.height.toInt() - 4)) {
            assertEquals("the strip under the player at $x, $y", band.toArgb(), dot("en-day-reader-phone-buttons", x, y))
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w891dp-h411dp-land-420dpi")
    fun onItsSideThePhonesButtonsStandOnTheBarsColourToo() {
        lateinit var screen: View
        var band = Color.Unspecified
        compose.setContent {
            screen = LocalView.current
            RecitationTheme(dark = false) {
                band = app.recitation.ui.LocalBanner.current.background
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { ClearOfTheSides { Reader(7_500, meanings = false, playing = false) } }
            }
        }
        // On its side the phone has its three buttons in a strip 126 px wide down the right.
        val buttons = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 126, 0)).build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(screen, buttons) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-phone-buttons-side.png")
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // Nothing of the page or the player lies under them, and the strip is the bars' colour from top to bottom.
        assertTrue(compose.onNodeWithContentDescription("Reading settings").fetchSemanticsNode().boundsInRoot.right <= root.right - 126f)
        for (y in listOf(4, root.height.toInt() / 2, root.height.toInt() - 4)) for (x in listOf(root.width.toInt() - 120, root.width.toInt() - 4)) {
            assertEquals("the strip at the side at $x, $y", band.toArgb(), dot("en-day-reader-phone-buttons-side", x, y))
        }
    }

    /** A word as the Uthmani text and the Madinah mushaf's text write it, with its meaning. */
    private class T(val uthmani: String, val madinah: String, val meaning: String)

    /** Five verses rich in rules of recitation (2:5, 2:8, 2:10, 112:3, 113:1), as Quran.com gives them. */
    private val ruled = listOf(
        listOf(T("\u0623\u064F\u0648\u06DF\u0644\u064E\u0640\u0670\u0653\u0626\u0650\u0643\u064E", "\u0623\u064F\u0648\u0652\u0644\u064E\u0670\u0653\u0626\u0650\u0643\u064E", "Those"), T("\u0639\u064E\u0644\u064E\u0649\u0670", "\u0639\u064E\u0644\u064E\u0649\u0670", "(are) on"), T("\u0647\u064F\u062F\u064B\u06ED\u0649", "\u0647\u064F\u062F\u0657\u0649", "Guidance"), T("\u0645\u0651\u0650\u0646", "\u0645\u0651\u0650\u0646", "from"), T("\u0631\u0651\u064E\u0628\u0651\u0650\u0647\u0650\u0645\u0652 \u06D6", "\u0631\u0651\u064E\u0628\u0651\u0650\u0647\u0650\u0645\u06E1\u06D6", "their Lord"), T("\u0648\u064E\u0623\u064F\u0648\u06DF\u0644\u064E\u0640\u0670\u0653\u0626\u0650\u0643\u064E", "\u0648\u064E\u0623\u064F\u0648\u0652\u0644\u064E\u0670\u0653\u0626\u0650\u0643\u064E", "and those "), T("\u0647\u064F\u0645\u064F", "\u0647\u064F\u0645\u064F", "they"), T("\u0671\u0644\u0652\u0645\u064F\u0641\u0652\u0644\u0650\u062D\u064F\u0648\u0646\u064E", "\u0671\u0644\u06E1\u0645\u064F\u0641\u06E1\u0644\u0650\u062D\u064F\u0648\u0646\u064E", "(are) the successful ones")), // 2:5
        listOf(T("\u0648\u064E\u0645\u0650\u0646\u064E", "\u0648\u064E\u0645\u0650\u0646\u064E", "And of"), T("\u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650", "\u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650", "the people"), T("\u0645\u064E\u0646", "\u0645\u064E\u0646", "(are some) who"), T("\u064A\u064E\u0642\u064F\u0648\u0644\u064F", "\u064A\u064E\u0642\u064F\u0648\u0644\u064F", "say"), T("\u0621\u064E\u0627\u0645\u064E\u0646\u0651\u064E\u0627", "\u0621\u064E\u0627\u0645\u064E\u0646\u0651\u064E\u0627", "We believed"), T("\u0628\u0650\u0671\u0644\u0644\u0651\u064E\u0647\u0650", "\u0628\u0650\u0671\u0644\u0644\u0651\u064E\u0647\u0650", "in Allah"), T("\u0648\u064E\u0628\u0650\u0671\u0644\u0652\u064A\u064E\u0648\u0652\u0645\u0650", "\u0648\u064E\u0628\u0650\u0671\u0644\u06E1\u064A\u064E\u0648\u06E1\u0645\u0650", "and in the Day"), T("\u0671\u0644\u0652\u0640\u0654\u064E\u0627\u062E\u0650\u0631\u0650", "\u0671\u0644\u06E1\u0623\u0653\u062E\u0650\u0631\u0650", "[the] Last"), T("\u0648\u064E\u0645\u064E\u0627", "\u0648\u064E\u0645\u064E\u0627", "but not"), T("\u0647\u064F\u0645", "\u0647\u064F\u0645", "they"), T("\u0628\u0650\u0645\u064F\u0624\u0652\u0645\u0650\u0646\u0650\u064A\u0646\u064E", "\u0628\u0650\u0645\u064F\u0624\u06E1\u0645\u0650\u0646\u0650\u064A\u0646\u064E", "(are) believers (at all)")), // 2:8
        listOf(T("\u0641\u0650\u0649", "\u0641\u0650\u064A", "In"), T("\u0642\u064F\u0644\u064F\u0648\u0628\u0650\u0647\u0650\u0645", "\u0642\u064F\u0644\u064F\u0648\u0628\u0650\u0647\u0650\u0645", "their hearts"), T("\u0645\u0651\u064E\u0631\u064E\u0636\u064C\u06ED", "\u0645\u0651\u064E\u0631\u064E\u0636\u065E", "(is) a disease"), T("\u0641\u064E\u0632\u064E\u0627\u062F\u064E\u0647\u064F\u0645\u064F", "\u0641\u064E\u0632\u064E\u0627\u062F\u064E\u0647\u064F\u0645\u064F", "so has increased them"), T("\u0671\u0644\u0644\u0651\u064E\u0647\u064F", "\u0671\u0644\u0644\u0651\u064E\u0647\u064F", "Allah"), T("\u0645\u064E\u0631\u064E\u0636\u064B\u06ED\u0627 \u06D6", "\u0645\u064E\u0631\u064E\u0636\u0657\u0627\u06D6", "(in) disease"), T("\u0648\u064E\u0644\u064E\u0647\u064F\u0645\u0652", "\u0648\u064E\u0644\u064E\u0647\u064F\u0645\u06E1", "and for them"), T("\u0639\u064E\u0630\u064E\u0627\u0628\u064C", "\u0639\u064E\u0630\u064E\u0627\u0628\u064C", "(is) a punishment"), T("\u0623\u064E\u0644\u0650\u064A\u0645\u064C\u06E2", "\u0623\u064E\u0644\u0650\u064A\u0645\u064F\u06E2", "painful"), T("\u0628\u0650\u0645\u064E\u0627", "\u0628\u0650\u0645\u064E\u0627", "because"), T("\u0643\u064E\u0627\u0646\u064F\u0648\u0627\u06DF", "\u0643\u064E\u0627\u0646\u064F\u0648\u0627\u0652", "they used to"), T("\u064A\u064E\u0643\u0652\u0630\u0650\u0628\u064F\u0648\u0646\u064E", "\u064A\u064E\u0643\u06E1\u0630\u0650\u0628\u064F\u0648\u0646\u064E", "[they] lie")), // 2:10
        listOf(T("\u0644\u064E\u0645\u0652", "\u0644\u064E\u0645\u06E1", "Not"), T("\u064A\u064E\u0644\u0650\u062F\u0652", "\u064A\u064E\u0644\u0650\u062F\u06E1", "He begets"), T("\u0648\u064E\u0644\u064E\u0645\u0652", "\u0648\u064E\u0644\u064E\u0645\u06E1", "and not"), T("\u064A\u064F\u0648\u0644\u064E\u062F\u0652", "\u064A\u064F\u0648\u0644\u064E\u062F\u06E1", "He is begotten")), // 112:3
        listOf(T("\u0642\u064F\u0644\u0652", "\u0642\u064F\u0644\u06E1", "Say"), T("\u0623\u064E\u0639\u064F\u0648\u0630\u064F", "\u0623\u064E\u0639\u064F\u0648\u0630\u064F", "I seek refuge"), T("\u0628\u0650\u0631\u064E\u0628\u0651\u0650", "\u0628\u0650\u0631\u064E\u0628\u0651\u0650", "in (the) Lord"), T("\u0671\u0644\u0652\u0641\u064E\u0644\u064E\u0642\u0650", "\u0671\u0644\u06E1\u0641\u064E\u0644\u064E\u0642\u0650", "(of) the dawn")), // 113:1
    ).map { verse -> Verse(verse.map { Word(it.uthmani, it.meaning, madinah = it.madinah) }, "") }

    /** Every sound of every word 150 ms after the one before, as an alignment would time them. */
    private fun sounded(verses: List<Verse>): Timings {
        var ms = 1000
        return Timings(
            verses.map { verse ->
                verse.words.mapIndexed { i, word ->
                    val start = ms
                    val reached = ArrayList<Int>()
                    for (phone in Phonemizer.word(word.arabic, verse.words.getOrNull(i + 1)?.arabic)) {
                        if (phone.optional) continue
                        if (reached.isEmpty() || phone.upTo > reached[reached.size - 2]) {
                            reached += phone.upTo
                            reached += ms
                        }
                        ms += 150
                    }
                    WordTiming(start, reached.toIntArray())
                }
            },
            0.9f,
        )
    }

    /** A moment inside the stretch of word [w] of verse [v] that falls under [rule], in [reading]'s own timings. */
    private fun whenUttered(reading: Reading, v: Int, w: Int, rule: app.recitation.core.Rule): Int {
        val mark = reading.rules[v][w].first { it.rule == rule }
        val letters = reading.timings!!.verses[v][w].letters
        var from = 0
        for (k in letters.indices step 2) {
            if (from < mark.to && mark.from < letters[k]) return letters[k + 1] + 60
            from = letters[k]
        }
        error("no stretch of the word falls under $rule")
    }

    @Composable
    private fun Ruled(
        position: Int, script: Script = Script.MADINAH, tajweed: Boolean = true, reading: Reading = Reading(2, ruled, track, sounded(ruled)), moving: (() -> Int)? = null,
    ) = ReaderContent(
        // [moving] is for a recitation that goes on while the page is on show: the page reads it afresh each time.
        reading = reading, showMeanings = false, playing = true, position = moving ?: { position }, duration = 74_000,
        onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, script = script, tajweed = tajweed,
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun lettersAreColouredByTheirRuleOfRecitation() {
        // No recitation: the reciter is taken to stop at the end of each verse.
        show("en-day-tajweed") {
            ReaderContent(
                reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        compose.onNodeWithText(ruled[0].words[0].madinah, useUnmergedTree = true).assertIsDisplayed()
    }

    /** 56:32 to 56:34 and 2:256, as Quran.com sends them: a tanween hidden before k, tanweens merged into w and m, an n merged into y, and an n turned to an m. */
    private val merged = listOf(
        listOf(Word("وَفَـٰكِهَةٍۢ", "And fruit", madinah = "وَفَٰكِهَةٖ"), Word("كَثِيرَةٍۢ", "abundant", madinah = "كَثِيرَةٖ")),
        listOf(Word("لَّا", "Not", madinah = "لَّا"), Word("مَقْطُوعَةٍۢ", "limited", madinah = "مَقۡطُوعَةٖ"), Word("وَلَا", "and not", madinah = "وَلَا"), Word("مَمْنُوعَةٍۢ", "forbidden", madinah = "مَمۡنُوعَةٖ")),
        listOf(Word("وَفُرُشٍۢ", "And (on) couches", madinah = "وَفُرُشٖ"), Word("مَّرْفُوعَةٍ", "raised", madinah = "مَّرۡفُوعَةٍ")),
        listOf(
            Word("فَمَن", "Then whoever", madinah = "فَمَن"), Word("يَكْفُرْ", "disbelieves", madinah = "يَكۡفُرۡ"), Word("بِٱلطَّـٰغُوتِ", "in false deities", madinah = "بِٱلطَّٰغُوتِ"),
            Word("وَيُؤْمِنۢ", "and believes", madinah = "وَيُؤۡمِنۢ"), Word("بِٱللَّهِ", "in Allah", madinah = "بِٱللَّهِ"),
        ),
    ).map { Verse(it, "") }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aMergedLetterIsGreyAndTheGreenIsWhereTheNoseSounds() {
        // The reciter is taken to run each of these verses into the next, as the mushaf's colours take it, but for the last.
        show("en-day-tajweed-merged") {
            ReaderContent(
                reading = Reading(56, merged), showMeanings = true, playing = false, position = { 0 }, duration = 0,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
        compose.onNodeWithText(merged[2].words[1].madinah, useUnmergedTree = true).assertExists()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun lettersAreColouredByTheirRuleOfRecitationByNight() {
        show("en-night-tajweed") {
            ReaderContent(
                reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
            )
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theColoursCanBeTurnedOff() {
        show("en-day-tajweed-off") {
            ReaderContent(
                reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, tajweed = false,
            )
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theLightTakesTheColourOfTheRuleBeingRecited() {
        val reading = Reading(2, ruled, track, sounded(ruled))
        // 2:8 "man yaqulu": the n merged into the y, through the nose.
        show("en-day-tajweed-light-nasal") { Ruled(whenUttered(reading, 1, 2, app.recitation.core.Rule.IDGHAM_GHUNNAH), reading = reading) }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun aLongVowelsLightSpreadsAsItIsHeld() {
        val reading = Reading(2, ruled, track, sounded(ruled))
        // 2:5 "ula'ika": the long a before the hamza.
        show("en-night-tajweed-light-madd") { Ruled(whenUttered(reading, 0, 0, app.recitation.core.Rule.MADD_MUTTASIL) + 60, reading = reading) }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theLightFallsOnAVowelSignToo() {
        val reading = Reading(2, ruled, track, sounded(ruled))
        // 112:3 "lam yalid": the fatha of the first l, the moment after the letter itself.
        val lam = reading.timings!!.verses[3][0].letters
        show("en-night-light-on-a-sign") { Ruled(lam[3] + 40, reading = reading) }
    }

    /**
     * As [sounded], with every sound given the time a reciter holds it for: a count is 220 ms,
     * a sound through the nose and an ordinary long vowel two counts, a long vowel before a
     * hamza four and one before a doubled letter six; any other sound 180 ms.
     */
    private fun held(verses: List<Verse>): Timings {
        val rules = Reading(2, verses).rules
        var ms = 1000
        return Timings(
            verses.mapIndexed { v, verse ->
                verse.words.mapIndexed { i, word ->
                    val start = ms
                    val reached = ArrayList<Int>()
                    for (phone in Phonemizer.word(word.arabic, verse.words.getOrNull(i + 1)?.arabic)) {
                        if (phone.optional) continue
                        val from = reached.getOrNull(reached.size - 2) ?: 0
                        if (reached.isEmpty() || phone.upTo > from) {
                            reached += phone.upTo
                            reached += ms
                            ms += when (rules[v][i].firstOrNull { it.from < phone.upTo && from < it.to }?.rule?.family) {
                                Family.NASAL, Family.MADD_TABII -> 440
                                Family.MADD_WAJIB, Family.MADD_JAIZ -> 880
                                Family.MADD_LAZIM -> 1320
                                else -> 180
                            }
                        } else {
                            ms += 180
                        }
                    }
                    WordTiming(start, reached.toIntArray())
                }
            },
            0.9f,
        )
    }

    /** The reader with the rules' colours on, at each of [moments] of a recitation of [reading] in turn, each kept as a picture by its name. */
    private fun moments(reading: Reading, dark: Boolean = false, meanings: Boolean = false, moments: List<Pair<String, Int>>) {
        var at by mutableIntStateOf(moments.first().second)
        compose.setContent {
            CompositionLocalProvider(LocalSurahNames provides surahNames) {
                RecitationTheme(dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ReaderContent(
                            reading = reading, showMeanings = meanings, playing = true, position = { at }, duration = 74_000,
                            onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, tajweed = true,
                        )
                    }
                }
            }
        }
        for ((name, ms) in moments) {
            at = ms
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/screens/$name.png")
        }
    }

    /** When word [w] of verse [v] begins in [reading], and when its stretch under [rule] does. */
    private fun starts(reading: Reading, v: Int, w: Int): Int = reading.timings!!.verses[v][w].startMs
    private fun starts(reading: Reading, v: Int, w: Int, rule: app.recitation.core.Rule): Int = whenUttered(reading, v, w, rule) - 60

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aLetterIsLinkedToTheOneItIsMergedIntoAndAHiddenOneHumsWhereItStands() {
        val reading = Reading(2, ruled, track, held(ruled))
        moments(
            reading,
            moments = listOf(
                // 2:5 "hudan min": the tanween merged into the m through the nose. The wave is drawn across, trembles through the hold, and fades.
                "light-link-nasal-1-begins" to starts(reading, 0, 3) - 40,
                "light-link-nasal-2-held" to starts(reading, 0, 3) + 220,
                "light-link-nasal-3-fading" to starts(reading, 0, 3) + 700,
                // 2:5 "min rabbihim": the n merged into the r without a trace. Flat, grey and quick, and the light goes over the n.
                "light-link-plain-1" to starts(reading, 0, 4) + 60,
                "light-link-plain-2" to starts(reading, 0, 4) + 260,
                // 2:8 "man yaqulu": the n merged into the y through the nose, held on the n.
                "light-link-man-yaqulu-1" to starts(reading, 1, 2, app.recitation.core.Rule.IDGHAM_GHUNNAH) + 120,
                "light-link-man-yaqulu-2" to starts(reading, 1, 2, app.recitation.core.Rule.IDGHAM_GHUNNAH) + 360,
                // 2:10 "qulubihim marad": an m merged into an m.
                "light-link-mim-mim" to starts(reading, 2, 2) + 200,
                // "maradun fa-zadahum": a tanween hidden before the f. "alimun bima": a tanween turned to an m before the b. Neither is
                // merged into the letter after it, so nothing links them to it: each hums under its own letter, as a doubled n does.
                "light-hum-ikhfa" to starts(reading, 2, 2, app.recitation.core.Rule.IKHFA) + 260,
                "light-hum-iqlab" to starts(reading, 2, 8, app.recitation.core.Rule.IQLAB) + 260,
            ),
        )
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theLightWalksAndTheRulesMoveWithIt() {
        val reading = Reading(2, ruled, track, held(ruled))
        moments(
            reading,
            moments = listOf(
                // 2:5 "ula'ika": a long vowel before a hamza, four counts: a crest a count, at one count, two and a half, and the end.
                "light-crests-1" to starts(reading, 0, 0, app.recitation.core.Rule.MADD_MUTTASIL) + 220,
                "light-crests-2" to starts(reading, 0, 0, app.recitation.core.Rule.MADD_MUTTASIL) + 550,
                "light-crests-3" to starts(reading, 0, 0, app.recitation.core.Rule.MADD_MUTTASIL) + 860,
                // 2:8 "wa-mina n-nas": the light passes from one word to the next over the joining alif and the l, with its wake; then the doubled n hums.
                "light-walk-between-words" to starts(reading, 1, 1) + 70,
                "light-hum-1" to starts(reading, 1, 1, app.recitation.core.Rule.GHUNNAH) + 150,
                "light-hum-2" to starts(reading, 1, 1, app.recitation.core.Rule.GHUNNAH) + 380,
                // 112:3 "lam yalid wa-lam": the d's echo, as the letter ends and a little after.
                "light-rings-1" to starts(reading, 3, 1, app.recitation.core.Rule.QALQALAH) + 150,
                "light-rings-2" to starts(reading, 3, 1, app.recitation.core.Rule.QALQALAH) + 320,
            ),
        )
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-420dpi")
    fun aLinkAcrossTheEndOfARowLeavesForTheMarginAndComesInOnTheNextRow() {
        val reading = Reading(2, ruled, track, held(ruled))
        moments(
            reading,
            moments = listOf(
                // On a narrow phone 2:5 breaks after "min": the n is at the end of one row and the r it is merged into at the start of the next.
                "light-link-row-end-1" to starts(reading, 0, 4) - 300,
                "light-link-row-end-2" to starts(reading, 0, 4) - 100,
                "light-link-row-end-3" to starts(reading, 0, 4) + 60,
            ),
        )
    }

    /**
     * The recitation of 2:5 and of 112:3 as a run of pictures, 25 to the second, for making a
     * film of how the light and the waves move: only when LIGHT_FILM names a folder to put
     * them in. The phone's own clock goes on 40 ms with each, so what fades, fades as it would.
     */
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theLightAsAFilm() {
        val folder = System.getenv("LIGHT_FILM")?.let(::File) ?: return
        val reading = Reading(2, ruled, track, held(ruled))
        val dark = System.getenv("LIGHT_FILM_DARK") != null
        val meanings = System.getenv("LIGHT_FILM_MEANINGS") != null
        val from = starts(reading, 0, 0) - 200
        var at by mutableIntStateOf(from)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalSurahNames provides surahNames) {
                RecitationTheme(dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ReaderContent(
                            reading = reading, showMeanings = meanings, playing = true, position = { at }, duration = 74_000,
                            onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, tajweed = true,
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2_000)
        val scenes = listOf("a" to (from..starts(reading, 0, 5) + 300), "b" to (starts(reading, 1, 0) - 200..starts(reading, 1, 5)), "c" to (starts(reading, 2, 1) - 200..starts(reading, 2, 4)), "d" to (starts(reading, 3, 0) - 200..starts(reading, 4, 0) + 400))
        for ((scene, span) in scenes) {
            File(folder, scene).mkdirs()
            at = span.first
            compose.mainClock.advanceTimeBy(1_500)
            var n = 0
            for (ms in span step 40) {
                at = ms
                compose.mainClock.advanceTimeBy(40)
                compose.onRoot().captureRoboImage(File(File(folder, scene), "%04d.png".format(n++)).path)
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theWavesByNightAndOverTheMeanings() {
        val reading = Reading(2, ruled, track, held(ruled))
        moments(
            reading, dark = true, meanings = true,
            moments = listOf(
                "night-light-link-nasal" to starts(reading, 0, 3) + 220,
                "night-light-link-plain" to starts(reading, 0, 4) + 160,
                "night-light-crests" to starts(reading, 0, 0, app.recitation.core.Rule.MADD_MUTTASIL) + 550,
                "night-light-hum" to starts(reading, 1, 1, app.recitation.core.Rule.GHUNNAH) + 300,
                "night-light-rings" to starts(reading, 3, 1, app.recitation.core.Rule.QALQALAH) + 200,
            ),
        )
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theMenuNamesTheColoursAndLeadsToTheRules() {
        var shown: Boolean? = null
        var rules = false
        show("en-day-tajweed-legend") {
            CompositionLocalProvider(LocalTajweedRules provides { rules = true }) {
                Column(Modifier.padding(24.dp).width(300.dp)) {
                    ReadingChoices(true, {}, 1f, {}, tajweed = true) { shown = it }
                }
            }
        }
        // Each colour by the family's Arabic name, with the same in Latin letters.
        compose.onNodeWithText("القلقلة").assertIsDisplayed()
        compose.onNodeWithText("Qalqalah").assertIsDisplayed()
        compose.onNodeWithText("المدّ اللازم").assertIsDisplayed()
        compose.onNodeWithText("All the rules").performClick()
        assertTrue(rules)
        compose.onNodeWithText("Tajweed colours").performClick()
        assertTrue(shown == false)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h1600dp-420dpi")
    fun thePageOfRulesSetsOutEveryRuleByItsArabicName() {
        var back = false
        show("en-day-tajweed-rules") { TajweedRulesPage(onBack = { back = true }) }
        compose.onNodeWithText("The rules of tajweed").assertIsDisplayed()
        compose.onNodeWithText("الإخفاء الحقيقي").assertIsDisplayed()
        compose.onNodeWithText("Ikhfa’ haqiqi").assertIsDisplayed()
        // Every rule the verses can be coloured by has a name, a meaning and an example.
        for (rule in app.recitation.core.Rule.entries) assertTrue(rule.named().arabic.isNotBlank() && rule.named().example.isNotBlank())
        compose.onNodeWithContentDescription("Back").performClick()
        assertTrue(back)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h1600dp-night-420dpi")
    fun thePageOfRulesInArabic() {
        show("ar-night-tajweed-rules") { TajweedRulesPage(onBack = {}) }
        compose.onNodeWithText("أحكام التجويد").assertIsDisplayed()
        compose.onNodeWithText("الإخفاء الشفوي").assertIsDisplayed()
        // No Latin names where the app is in Arabic.
        compose.onNodeWithText("Ikhfa’ haqiqi").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theSurahsSettingsComeInFromThePagesSide() {
        var meanings: Boolean? = null
        var light by mutableStateOf(ScreenLight(-1f, BrightnessEdge.LEFT, { 0.4f }, { _, _ -> }, {}))
        light = ScreenLight(-1f, BrightnessEdge.LEFT, { 0.4f }, { value, _ -> light = ScreenLight(value, light.edge, light.phones, light.onBrightness, light.onEdge) }, { light = ScreenLight(light.brightness, it, light.phones, light.onBrightness, light.onEdge) })
        compose.setContent {
            CompositionLocalProvider(LocalScreenLight provides light) {
                RecitationTheme {
                    ReaderContent(
                        reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                        onBack = {}, onMeanings = { meanings = it }, onPlayPause = {}, onSeek = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-handle.png")
        // A handle at the middle of the page's far edge, where the bar's button was.
        val handle = compose.onNodeWithTag("reader-menu-handle").fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("handle $handle on $screen", handle.right >= screen.right - 1f && abs((handle.top + handle.bottom) / 2 - screen.height / 2) < screen.height * 0.15f)
        compose.onNodeWithTag("reader-menu").assertDoesNotExist()
        compose.onNodeWithContentDescription("Reading settings").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-menu.png")
        // A panel down the screen's right side, from top to bottom, with some of the page left beside it: not a sheet from the foot.
        val panel = compose.onNodeWithTag("reader-menu").fetchSemanticsNode().boundsInRoot
        assertTrue("panel at $panel on $screen", panel.right >= screen.right - 1f && panel.left > screen.width * 0.1f && panel.height >= screen.height * 0.95f)
        compose.onNodeWithText("Reading").assertIsDisplayed()
        // Light or dark is the first thing in it, with how bright the screen is under it, before anything of the reading's.
        val look = compose.onNodeWithText("Appearance").fetchSemanticsNode().boundsInRoot
        val bright = compose.onNodeWithText("Brightness").fetchSemanticsNode().boundsInRoot
        val first = compose.onNodeWithText("Word meanings").fetchSemanticsNode().boundsInRoot
        assertTrue("appearance $look, brightness $bright, meanings $first", look.bottom <= bright.top && bright.bottom <= first.top)
        // The screen is as the phone has it until it is set here; an edge of the page is chosen, or neither.
        compose.onNodeWithText("Phone's own").assertIsDisplayed()
        compose.onNodeWithText("Right edge").performClick()
        compose.waitForIdle()
        assertEquals(BrightnessEdge.RIGHT, light.edge)
        compose.onNodeWithText("Word meanings").performClick()
        assertTrue(meanings == true)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theSurahsMenuSwitchesToDarkAndBack() {
        var chosen: Appearance? = null
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, appearance = Appearance.LIGHT, onAppearance = { chosen = it },
                )
            }
        }
        compose.onNodeWithContentDescription("Reading settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Appearance").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(Appearance.DARK, chosen)
        compose.onNodeWithText("Auto").performClick()
        assertEquals(Appearance.AUTO, chosen)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-night-420dpi")
    fun inArabicTheSurahsSettingsComeInFromTheLeft() {
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                )
            }
        }
        compose.onNodeWithContentDescription("إعدادات القراءة").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/ar-night-reader-menu.png")
        compose.onNodeWithTag("reader-menu").assertIsDisplayed()
        // The far side of an Arabic page is its left.
        assertTrue(compose.onNodeWithTag("reader-menu").fetchSemanticsNode().boundsInRoot.left <= 1f)
        compose.onNodeWithText("القراءة").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPassageSaidAgainIsFollowedASecondTime() {
        // Each word a second long; after the fourth word of 2:5 the reciter goes back to its second and third.
        val once = timings(ruled)
        val again = app.recitation.core.Repeat(1, listOf(WordTiming(3300, intArrayOf(ruled[0].words[1].arabic.length, 3300)), WordTiming(3600, intArrayOf(ruled[0].words[2].arabic.length, 3600))))
        val reading = Reading(2, ruled, track, Timings(once.verses, once.clarity, repeats = listOf(again)))
        show("en-day-reader-said-again") { Ruled(3450, reading = reading) }
        compose.onNodeWithText(ruled[0].words[1].madinah, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aWaveRunsOverTheWordsGoneBackOver() {
        theWave("en-day", dark = false)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun theWaveByNight() {
        theWave("en-night", dark = true)
    }

    /** The recitation has just gone back from the sixth word of 2:5 to its second, which begins the verse's second row. */
    private fun theWave(look: String, dark: Boolean) {
        val once = timings(ruled)
        val again = app.recitation.core.Repeat(1, (1..5).map { w -> (5050 + 150 * w).let { WordTiming(it, intArrayOf(ruled[0].words[w].arabic.length, it)) } })
        val reading = Reading(2, ruled, track, Timings(once.verses, once.clarity, repeats = listOf(again)))
        var at by mutableIntStateOf(5_210)
        compose.setContent {
            CompositionLocalProvider(LocalSurahNames provides surahNames) {
                RecitationTheme(dark) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Ruled(0, reading = reading, moving = { at }) } }
            }
        }
        // All the words gone back over are marked, with a wave along their foot, until he has said them again (at 6 s).
        // The wave sweeps back over them the way he went, with a crest at its head, then flows back while he says them
        // again and settles under each word once it has been said the second time. It goes by where the recitation is,
        // not by the phone's clock: 150 ms after he went back (at 5.2 s), then 350, 550 and 750.
        for (ms in listOf(150, 350, 550, 750)) {
            at = 5_200 + ms
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/screens/$look-reader-said-again-wave-$ms.png")
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h560dp-420dpi")
    fun whereAVersesWordsRunOutThePageDoesNotGoBackUpToItsStart() {
        // 2:5 placed, and the first eight words of 2:8, a second a word; the listening is 16 s in. A quick look says roughly where every verse begins.
        val all = timings(ruled)
        val placed = Timings(listOf(all.verses[0], all.verses[1].take(8)), 1f, heardMs = 16_000).sketched(intArrayOf(0, 8_000, 19_000, 31_000, 35_000))
        var at by mutableIntStateOf(15_500)
        compose.setContent {
            RecitationTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ReaderContent(
                        reading = Reading(2, ruled, track.copy(ready = false, playable = true, wanted = true), placed), showMeanings = true, playing = true,
                        position = { at }, duration = 74_000, onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, textScale = 1.6f,
                    )
                }
            }
        }
        compose.waitForIdle()
        // The eighth word of 2:8 is being recited, some lines down the verse, and the page has followed it there.
        fun top() = compose.onNodeWithText(ruled[1].words[0].madinah, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        val before = top()
        // The recitation goes on past the last word placed. The verse is lit whole, and stays where it is or moves on: never back down the page.
        at = 17_000
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-words-run-out.png")
        compose.onNodeWithTag("verse-lit", useUnmergedTree = true).assertExists()
        assertTrue("the verse's start went from $before to ${top()}", top() <= before + 1f)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theSurahsNameInTheTopBarLeadsToAnotherSurah() {
        var picked = 0
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {}, onSurah = { picked = it },
                )
            }
        }
        compose.onNodeWithTag("surah-switch").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-reader-switch-surah.png")
        // The list opens at the surah that is open, with the ones round it within reach.
        compose.onNodeWithText("Choose surah").assertIsDisplayed()
        compose.onNodeWithText("Ali 'Imran").performClick()
        assertEquals(3, picked)
    }

    private val week = LocalDate.of(2026, 11, 20).let { friday ->
        Listening(
            days = mapOf(
                friday to 24 * 60_000L, friday.minusDays(1) to 41 * 60_000L, friday.minusDays(2) to 8 * 60_000L,
                friday.minusDays(4) to 65 * 60_000L, friday.minusDays(5) to 15 * 60_000L, friday.minusDays(30) to 600 * 60_000L,
            ),
            heard = mapOf(1 to (1..7).toSet(), 2 to (1..141).toSet(), 112 to (1..4).toSet()),
        ).summary(friday)
    }

    @Composable
    private fun StatsOnHome(space: Space?) = HomeContent(
        3, {}, emptyList(), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {},
        stats = { modifier ->
            StatsTab(
                week, RecordingStats(12, 114, 9 * 3_600_000L + 20 * 60_000L), SavedStats(2, 3, 17), space, modifier,
                listening = Listening(heard = mapOf(1 to (1..7).toSet(), 2 to (1..141).toSet(), 112 to (1..4).toSet())), has = setOf(1, 2, 3, 18, 36, 67, 112, 113, 114),
            )
        },
    )

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theDaysInARowAreAnOrnamentInTheTopBar() {
        show("en-day-streak-chip") {
            HomeContent(0, {}, listOf(playlist), null, StatusActions(), recited = setOf(1), onSurah = {}, onOpen = {}, onAdd = {}, streak = week)
        }
        compose.onNodeWithContentDescription("3 days in a row").assertIsDisplayed()
        // A tap opens the whole of it: what today asks for, and the last seven days.
        compose.onNodeWithTag("streak").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-streak.png")
        compose.onNodeWithText("3 days in a row").assertIsDisplayed()
        compose.onNodeWithText("Today counts, and it is gilded.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theOrnamentGrowsWithTheRunAndIsGildedOnceTodayCounts() {
        // The dot, a band round it, the star at three days, petals at a week, pearls at a fortnight, finials at a month.
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5), listOf(0, 1, 2, 3, 6, 7, 13, 14, 29, 30, 365).map(::stageOf))
        compose.setContent {
            RecitationTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (flat in listOf(false, true)) for (gilded in listOf(true, false)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (days in listOf(0, 1, 3, 7, 14, 30)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Shamsa(days, gilded, Modifier.size(if (flat) 28.dp else 58.dp), flat = flat)
                                        Text("$days", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-ornaments.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theStatsTab() {
        show("en-day-stats") { StatsOnHome(Space(1_240_000_000, 34_331_256, 0, 21_400_000)) }
        compose.onNodeWithText("Progress").assertIsDisplayed()
        compose.onNodeWithText("3 days in a row").assertIsDisplayed()
        compose.onNodeWithText("Verses recited today: 0").assertIsDisplayed()
        // Under the run, the whole Quran at a glance: a star for each surah, read out as how many were heard to the end.
        compose.onNodeWithTag("surah-stars").assertIsDisplayed().assertContentDescriptionEquals("2 of 114 surahs heard in full")
        // The figures are further down the page: listening, reciting, what the phone holds.
        for (further in listOf("152 of 6236 verses", "24 min", "2 h 33 min", "12 of 114")) {
            compose.onNodeWithTag("stats").performScrollToNode(androidx.compose.ui.test.hasText(further))
            compose.onNodeWithText(further).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theStatsTabInArabicByNight() {
        show("ar-night-stats") { StatsOnHome(null) }
        compose.onNodeWithText("التقدّم").assertIsDisplayed()
        compose.onNodeWithText("٣ أيام على التوالي").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun pausedDownloads() {
        var resumed = false
        show("en-day-paused") { Recordings(Status.Paused, StatusActions(resume = { resumed = true })) }
        compose.onNodeWithContentDescription("Downloads are paused. What was fetched so far is kept.").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Paused").onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("Resume").performClick()
        assertTrue(resumed)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theMenuOffersAReportToCopy() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        compose.setContent {
            RecitationTheme {
                Surface {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        MenuContent {
                            Text("Version 1.55")
                            app.recitation.ui.CopyReport()
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("For when something isn't working: the phone, the queue and what the app did lately. It goes nowhere unless you paste it somewhere.").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/en-day-menu-report.png")
        compose.onNodeWithText("Copy a report").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Copied. Paste it into a message.").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theFirstListeningSaysItIsFindingTheFastestWay() {
        show("en-day-tuning") { Recordings(Status.Working(Progress(null, Step.TUNE, 0.5f), null)) }
        compose.onAllNodesWithContentDescription("Finding the fastest way to listen on this phone… 50%").onFirst().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whenYouTubeRefusesTheQueueSaysSoAndWaits() {
        show("en-day-refused") { Recordings(Status.Refused) }
        compose.onNodeWithContentDescription("YouTube isn't letting recitations be downloaded right now. They will be tried again in a while; what is already on the phone carries on.").assertIsDisplayed()
        // Each recording still in the queue says the same in short, and none is marked as failed.
        compose.onAllNodesWithContentDescription("YouTube is refusing for now. Trying again in a while…").onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun whenYouTubeRefusesInArabic() {
        show("ar-day-refused") { Recordings(Status.Refused) }
        compose.onNodeWithContentDescription("يوتيوب لا يسمح بتنزيل التلاوات حالياً. ستُعاد المحاولة بعد قليل، ويستمر العمل على ما هو موجود في الهاتف.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun queuedRecordingsSayWhatTheyAreWaitingFor() {
        // While the speech model is fetched, a queued recording shows that, not a bare "waiting".
        show("en-day-model-download") { Recordings(Status.Working(Progress(null, Step.MODEL_DOWNLOAD, 0.37f), null)) }
        compose.onAllNodesWithContentDescription("Downloading the speech model (23 MB)… 37%").assertCountEquals(3)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun recordingsInArabicByNight() {
        show("ar-night-recordings") { Recordings(null) }
        compose.onNodeWithContentDescription("٢ من ٧ جاهزة").assertIsDisplayed()
        compose.onNodeWithText("سورة البقرة | Surah Al-Baqarah").assertIsDisplayed()
        assertTrue("titles start from the right", startsFromTheRight("القرآن الكريم كاملاً"))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun firstOpenInEnglishByDay() {
        show("en-day-empty") { Home(tab = 1) }
        compose.onNodeWithText("Add a playlist to begin").assertIsDisplayed()
        compose.onNodeWithText("Add playlist").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun playlistsInArabicByNight() {
        show("ar-night-playlists") { Home(tab = 1, playlists = listOf(playlist), status = Status.Working(Progress(null, Step.MODEL_DOWNLOAD, 0.6f), null)) }
        compose.onNodeWithContentDescription("التلاوة").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("جارٍ تنزيل نموذج الصوت", substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aPlaylistIsRemovedFromThePlaylistsTabAfterBeingAskedAboutByName() {
        val other = playlist.copy(url = "https://www.youtube.com/playlist?list=PLadhkar", title = "Morning adhkar")
        var removed: Playlist? = null
        compose.setContent {
            RecitationTheme {
                HomeContent(
                    1, {}, listOf(playlist, other), null, StatusActions(), recited = emptySet(), onSurah = {}, onOpen = {}, onAdd = {},
                    onRemovePlaylist = { removed = it },
                )
            }
        }
        // The menu on the second card: the one thing in it is removing the playlist.
        compose.onAllNodesWithTag("playlist-more")[1].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Remove playlist").performClick()
        compose.waitForIdle()
        // Nothing is removed before it is asked about, by the playlist's name.
        assertNull(removed)
        compose.onAllNodesWithText("Morning adhkar").assertCountEquals(2)
        compose.onNodeWithText("The playlist and everything downloaded for it will be removed from this phone.").assertIsDisplayed()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/en-day-playlist-remove.png")
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        assertNull(removed)
        // A long press on a card opens the same menu.
        compose.onAllNodesWithTag("playlist-card")[1].performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Remove playlist").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("playlist-remove-sure").performClick()
        compose.waitForIdle()
        assertEquals(other.url, removed?.url)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun theQuranTabInArabicByNight() {
        show("ar-night-quran") { Home(tab = 0) }
        compose.onNodeWithText("القرآن").assertIsDisplayed()
        compose.onNodeWithContentDescription("البقرة").assertIsDisplayed()
        compose.onNodeWithText("٢٨٦ آية").assertIsDisplayed()
    }

    // The app is for readers whose first language is Arabic and whose second is English: the
    // Arabic name comes before the Latin one in both languages, each the way its page runs.
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun inEnglishThePageRunsFromTheLeftAndTheArabicNameComesFirst() {
        compose.setContent { CompositionLocalProvider(LocalSurahNames provides surahNames) { RecitationTheme { Home(tab = 0) } } }
        compose.waitForIdle()
        val arabic = compose.onNodeWithContentDescription("البقرة", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val latin = compose.onNodeWithText("Al-Baqarah", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val number = compose.onNodeWithText("2", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("number $number, Arabic $arabic, Latin $latin", number.right <= arabic.left && arabic.left < latin.left)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun surahsWithARecitationDownloadedAreToldApart() {
        // Four of the first eight have one; the bars of sound are under their numbers, but for
        // the fourth, whose recitation hasn't been listened to the end: an hourglass is under its.
        compose.setContent { CompositionLocalProvider(LocalSurahNames provides surahNames) { RecitationTheme { Home(tab = 0) } } }
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Has a recitation on the phone", useUnmergedTree = true).assertCountEquals(3)
        compose.onAllNodesWithContentDescription("Has a recitation on the phone, not listened to the end yet", useUnmergedTree = true).assertCountEquals(1)
        // The number is still there to read, and the others keep theirs plain.
        compose.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun inArabicThePageRunsFromTheRightAndTheArabicNameComesFirst() {
        compose.setContent { CompositionLocalProvider(LocalSurahNames provides surahNames) { RecitationTheme { Home(tab = 0) } } }
        compose.waitForIdle()
        val arabic = compose.onNodeWithContentDescription("البقرة", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val latin = compose.onNodeWithText("Al-Baqarah", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val number = compose.onNodeWithText("٢", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("number $number, Arabic $arabic, Latin $latin", number.left >= arabic.right && arabic.right > latin.right)
    }

    @Test
    @Config(qualifiers = "ar-rLB-w891dp-h411dp-land-night-420dpi")
    fun inArabicOnItsSideTheReaderStillRunsFromTheRight() {
        show("ar-night-reader-on-its-side") { Reader(7_500, meanings = false, playing = false) }
        val back = compose.onNodeWithContentDescription("رجوع").fetchSemanticsNode().boundsInRoot
        val menu = compose.onNodeWithContentDescription("إعدادات القراءة").fetchSemanticsNode().boundsInRoot
        assertTrue("back $back, menu $menu", back.left > menu.right)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aSwipeAcrossThePageBringsTheSurahsSettingsInAndSendsThemOut() {
        compose.setContent {
            RecitationTheme {
                ReaderContent(
                    reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                    onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("reader-menu").assertDoesNotExist()
        // From the middle of the page toward the left: the panel comes after the finger from the right.
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.1f) }
        compose.waitForIdle()
        compose.onNodeWithTag("reader-menu").assertIsDisplayed()
        // And back toward the right, on what is left of the page: it goes out again.
        compose.onRoot().performTouchInput { swipeRight(startX = width * 0.02f, endX = width * 0.7f) }
        compose.waitForIdle()
        compose.onNodeWithTag("reader-menu").assertDoesNotExist()
        // A short pull that is let go is not enough to bring it in.
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.7f, durationMillis = 800) }
        compose.waitForIdle()
        compose.onNodeWithTag("reader-menu").assertDoesNotExist()
        // Nor does going down the page, which scrolls it.
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        compose.waitForIdle()
        compose.onNodeWithTag("reader-menu").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aFingerDrawnUpThePagesEdgeMakesTheScreenBrighter() {
        val set = ArrayList<Float>()
        var kept: Float? = null
        var light by mutableStateOf(ScreenLight(0.3f, BrightnessEdge.LEFT, { 0.3f }, { _, _ -> }, {}))
        light = ScreenLight(0.3f, BrightnessEdge.LEFT, { 0.3f }, { value, keep -> set += value; if (keep) kept = value; light = ScreenLight(value, light.edge, light.phones, light.onBrightness, light.onEdge) }, {})
        compose.setContent {
            CompositionLocalProvider(LocalScreenLight provides light) {
                RecitationTheme {
                    ReaderContent(
                        reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                        onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        // Up the left edge: brighter at every step, and kept once the finger is off.
        compose.onRoot().performTouchInput {
            down(Offset(12f, height * 0.7f))
            for (step in 1..8) moveBy(Offset(0f, -height * 0.04f))
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/en-day-reader-brightness.png")
        compose.onNodeWithTag("brightness-gauge").assertIsDisplayed()
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertTrue("set $set", set.size > 3 && set.zipWithNext().all { (a, b) -> b >= a } && set.last() > 0.5f)
        assertEquals(set.last(), kept)
        // Down it: dimmer, and never to nothing.
        val before = light.brightness
        compose.onRoot().performTouchInput {
            down(Offset(12f, height * 0.2f))
            for (step in 1..20) moveBy(Offset(0f, height * 0.035f))
            up()
        }
        compose.waitForIdle()
        assertTrue("was $before, is ${light.brightness}", light.brightness < before && light.brightness >= 0.01f)
        // Away from the edge the page scrolls and the screen stays as it is.
        val here = light.brightness
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        compose.waitForIdle()
        assertEquals(here, light.brightness)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun withNoEdgeChosenTheScreenIsNotMadeBrighterByAFinger() {
        var touched = false
        compose.setContent {
            CompositionLocalProvider(LocalScreenLight provides ScreenLight(0.3f, BrightnessEdge.OFF, { 0.3f }, { _, _ -> touched = true }, {})) {
                RecitationTheme {
                    ReaderContent(
                        reading = Reading(2, ruled), showMeanings = false, playing = false, position = { 0 }, duration = 0,
                        onBack = {}, onMeanings = {}, onPlayPause = {}, onSeek = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            down(Offset(12f, height * 0.7f))
            for (step in 1..8) moveBy(Offset(0f, -height * 0.04f))
            up()
        }
        compose.waitForIdle()
        assertTrue(!touched)
        compose.onNodeWithTag("brightness-gauge").assertDoesNotExist()
    }
}
