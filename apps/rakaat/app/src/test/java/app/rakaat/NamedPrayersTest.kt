package app.rakaat

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.data.Codec
import app.rakaat.data.Store
import app.rakaat.data.Times
import app.rakaat.ui.Words
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * A prayer is called by the prayer whose time it was made in, which is asked of the
 * Prayer Times app. Here a stand-in answers for that app, as it has been asked to:
 * `content://app.fajralarm.times/at/<millis>` gives the window that holds that moment.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NamedPrayersTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val now = System.currentTimeMillis()

    /** Prayer Times, as far as Rakaat is concerned. */
    class PrayerTimes : ContentProvider() {
        override fun onCreate() = true

        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
            val rows = MatrixCursor(arrayOf("prayer", "start", "end"))
            val at = uri.lastPathSegment!!.toLong()
            asked += at
            windows[at]?.let { rows.addRow(arrayOf<Any?>(it, at - 600_000, at + 3_600_000)) }
            return rows
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

        companion object {
            val windows = mutableMapOf<Long, String>()
            val asked = mutableListOf<Long>()
        }
    }

    @Before
    fun setUp() {
        PrayerTimes.windows.clear()
        PrayerTimes.asked.clear()
        // Asked there and then, so a test can look at the answer straight after.
        Store.worker = Executor { it.run() }
        val dir = File(context.filesDir, "reader").apply { mkdirs() }
        for (name in listOf("pose_detector.tflite", "pose_landmarks_detector.tflite")) File(dir, name).writeBytes(byteArrayOf(1))
    }

    @After
    fun tearDown() {
        Store.worker = Executors.newSingleThreadExecutor()
    }

    private fun installed() = Robolectric.setupContentProvider(PrayerTimes::class.java, "app.fajralarm.times")

    @Test
    fun `the time a moment was in is what Prayer Times says it was`() {
        installed()
        PrayerTimes.windows[now] = "MAGHRIB"
        assertEquals("MAGHRIB", Times.at(context, now))
        // A moment in no prayer's time.
        assertNull(Times.at(context, now + 1))
    }

    @Test
    fun `without Prayer Times on the phone the time isn't known and nothing breaks`() {
        assertNull(Times.at(context, now))
        Store.open(context)
        Store.add(context, Samples.four(now))
        assertNull(Store.prayers.value.single().time)
        assertNull(Words.name(context, Store.prayers.value.single()))
    }

    @Test
    fun `a prayer is asked about when it is kept, and its time is kept with it`() {
        installed()
        PrayerTimes.windows[now] = "DHUHR"
        Store.open(context)
        Store.add(context, Samples.four(now))
        assertEquals("DHUHR", Store.prayers.value.single().time)
        assertEquals("Dhuhr", Words.name(context, Store.prayers.value.single()))
        // Kept in the file too, and not asked about again.
        PrayerTimes.asked.clear()
        PrayerTimes.windows.clear()
        Store.open(context)
        assertEquals("DHUHR", Store.prayers.value.single().time)
        assertEquals(emptyList<Long>(), PrayerTimes.asked)
    }

    @Test
    fun `prayers kept before Prayer Times could say are asked about again when the app is opened`() {
        Store.open(context)
        Store.add(context, Samples.two(now - 86_400_000))
        assertNull(Store.prayers.value.single().time)
        installed()
        PrayerTimes.windows[now - 86_400_000] = "FAJR"
        Store.open(context)
        assertEquals("FAJR", Store.prayers.value.single().time)
    }

    @Test
    fun `the name goes by the time and the count`() {
        fun name(time: String, prayer: app.rakaat.data.Prayer) = Words.name(context, prayer.copy(time = time))
        assertEquals("Fajr", name("FAJR", Samples.two(now)))
        assertEquals("Isha", name("ISHA", Samples.four(now)))
        // Two rakaat in Dhuhr's time may be a sunnah or a traveller's Dhuhr: only the time is said.
        assertEquals("In the time of Dhuhr", name("DHUHR", Samples.two(now)))
        assertEquals("Duha", name("DUHA", Samples.two(now)))
        assertEquals("Night prayer", name("LAST_THIRD", Samples.two(now)))
        assertEquals("Witr", name("ISHA", Samples.four(now).let { it.copy(rakaat = it.rakaat.take(3)) }))
        // A time this version doesn't know the name of.
        assertNull(name("SOMETHING_NEW", Samples.two(now)))
    }

    @Test
    fun `the time survives being written and read`() {
        val kept = Codec.read(Codec.write(listOf(Samples.four(now).copy(time = "ASR"), Samples.two(now - 1))))
        assertEquals(listOf("ASR", null), kept.map { it.time })
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun `the first page lists each prayer by its name`() {
        installed()
        PrayerTimes.windows[now - 120_000] = "MAGHRIB"
        PrayerTimes.windows[now - 60_000] = "ISHA"
        Store.open(context)
        Store.add(context, Samples.two(now - 120_000))
        Store.add(context, Samples.four(now - 60_000))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("Isha").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("In the time of Maghrib").performScrollTo().assertIsDisplayed()
            captureScreenRoboImage("build/screens/en-home-named.png")
            compose.onNodeWithText("Isha").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Isha").assertIsDisplayed()
            captureScreenRoboImage("build/screens/en-review-named.png")
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-420dpi")
    fun `the same in Arabic`() {
        installed()
        PrayerTimes.windows[now - 120_000] = "MAGHRIB"
        PrayerTimes.windows[now - 60_000] = "ISHA"
        Store.open(context)
        Store.add(context, Samples.two(now - 120_000))
        Store.add(context, Samples.four(now - 60_000))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("العشاء").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("في وقت المغرب").performScrollTo().assertIsDisplayed()
            captureScreenRoboImage("build/screens/ar-home-named.png")
        }
    }
}
