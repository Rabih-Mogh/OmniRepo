package app.recitation

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import app.recitation.core.SURAHS
import app.recitation.data.Extras
import app.recitation.data.Kind
import app.recitation.data.Library
import app.recitation.data.Pack
import app.recitation.data.Settings
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import app.recitation.data.Playlist
import app.recitation.data.Track
import app.recitation.prepare.PrepareWorker
import app.recitation.prepare.Sounds
import app.recitation.speech.EngineStore
import app.recitation.speech.TajweedStore
import app.recitation.yt.YouTube
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.io.RandomAccessFile
import java.time.Duration
import java.util.Collections

/**
 * The sounds are fetched beside the listening, not in its way: a recording whose sound is
 * on the phone is taken up while another's is still being downloaded, and the recording
 * the reader opens has its sound fetched first. YouTube is stood in for; the sound, the
 * model and the engine are stand-ins too, so the listening itself fails. That each
 * recording got as far as it could is the point.
 */
@RunWith(AndroidJUnit4::class)
class PrepareLanesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val real = PrepareWorker.sounds

    /** An empty file of the right length: enough to count as being on the phone. */
    private fun standIn(file: File, bytes: Long) {
        file.parentFile!!.mkdirs()
        RandomAccessFile(file, "rw").use { it.setLength(bytes) }
    }

    /** YouTube, stood in for: [onDownload] is what happens while a recording's sound is being downloaded. */
    private fun sounds(asked: MutableList<String>, onDownload: (id: String, stillWanted: () -> Boolean) -> Unit) = object : Sounds {
        override val gapMs = 0L
        override fun audio(id: String) = YouTube.Audio("https://example.org/$id", "m4a", 128)
        override fun download(audio: YouTube.Audio, part: File, sizeNote: File, stillWanted: () -> Boolean, onProgress: (Float) -> Unit) {
            val id = audio.url.substringAfterLast('/')
            asked += id
            onProgress(0.5f)
            onDownload(id, stillWanted)
            if (!stillWanted()) throw InterruptedException()
            standIn(part, 1_000)
            onProgress(1f)
        }
    }

    /** The recordings of the test under way: the library is one for all the tests, and may hold what another left waiting. */
    private var mine = emptySet<String>()

    private fun library(vararg tracks: Track): Library {
        mine = tracks.map { it.id }.toSet()
        val library = Library.get(context)
        library.add(Playlist("https://example.org/lanes-${tracks.first().id}", "Lanes", "Test", tracks.toList()))
        File(context.filesDir, "quran").mkdirs()
        File(context.filesDir, "quran/1.v2.json").writeText(List(7) { """{"w":[["قُلْ","Say"]],"t":"Say"}""" }.joinToString(",", "[", "]"))
        standIn(File(context.filesDir, "tajweed/${TajweedStore.NAME}"), TajweedStore.BYTES)
        for (part in EngineStore.PARTS) standIn(File(context.filesDir, "engine/${EngineStore.VERSION}/${part.name}"), part.bytes)
        return library
    }

    @Before
    fun online() {
        // The app is open, unless a test closes it: closed, nothing is listened to.
        PrepareWorker.seen(true)
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, capabilities)
    }

    @After
    fun restore() {
        PrepareWorker.preferred = null
        PrepareWorker.asked.clear()
        PrepareWorker.sounds = real
        PrepareWorker.preferred = null
        PrepareWorker.seen(false)
    }

    /** Closes the app, and lets enough time go by for it to count as closed rather than glanced away from. */
    private fun closeTheApp() {
        PrepareWorker.seen(false)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(30))
    }

    private fun unused() = WorkManager.getInstance(context).getWorkInfosForUniqueWork(PrepareWorker.UNUSED_NAME).get()

    /** Runs the work to its end; a run that doesn't end is a failure, not a test that hangs. */
    private fun run() = runBlocking { withTimeout(120_000) { TestListenableWorkerBuilder<PrepareWorker>(context).build().doWork() } }

    private fun wait(what: () -> Boolean): Boolean {
        val until = System.currentTimeMillis() + 30_000
        while (!what()) {
            if (System.currentTimeMillis() > until) return false
            Thread.sleep(20)
        }
        return true
    }

    @Test
    fun theOpenRecordingIsListenedToWhileAnothersSoundIsStillBeingDownloaded() {
        val library = library(
            Track("lanes-far", "Far", 60, 1, wanted = true),
            Track("lanes-here", "Here", 60, 1, wanted = true),
            Track("lanes-farther", "Farther", 60, 1, wanted = true),
        )
        standIn(File(library.audioPart("lanes-here", "m4a").path.removeSuffix(".part")), 1_000)
        // The reader has the one with its sound open.
        PrepareWorker.preferred = "lanes-here"

        val asked = Collections.synchronizedList(ArrayList<String>())
        var takenUpMeanwhile = false
        var shownMeanwhile = false
        // The first download doesn't end until the recording that has its sound has been taken up and dealt with.
        PrepareWorker.sounds = sounds(asked) { id, _ ->
            if (id == "lanes-far") {
                shownMeanwhile = PrepareWorker.fetching.value?.let { it.trackId == id && it.fraction == 0.5f } == true
                takenUpMeanwhile = wait { library.track("lanes-here")?.error != null }
            }
        }
        run()

        assertTrue("the open one was listened to while the other's sound was being downloaded", takenUpMeanwhile)
        assertTrue("and the download showed as its own line of work meanwhile", shownMeanwhile)
        assertEquals("the sounds were fetched one after another, in order", listOf("lanes-far", "lanes-farther"), asked.filter { it in mine })
        for (id in listOf("lanes-far", "lanes-farther")) {
            val track = library.track(id)!!
            assertNotNull("$id has its sound on the phone", library.audio(id))
            assertTrue("$id can be played before it has been listened to", track.playable)
            assertTrue("and has the timings to play by", library.timings(id, 1).exists())
            // It is listened to when it is opened, not before: nothing more is wanted of it, and nothing was tried on it.
            assertNull("$id was not taken up by the listening", track.error)
            assertTrue("$id is in no line", !track.wanted && !track.ready)
        }
        assertNull("nothing is left showing as being fetched", PrepareWorker.fetching.value)
        assertNull(PrepareWorker.progress.value)
        assertEquals("no run is left for a phone charging and unused", emptyList<WorkInfo>(), unused())
    }

    @Test
    fun aRecordingThatIsMerelyOnThePhoneIsNotListenedToByItself() {
        val library = library(Track("lanes-idle", "Idle", 60, 1, wanted = true))
        standIn(File(library.audioPart("lanes-idle", "m4a").path.removeSuffix(".part")), 1_000)
        PrepareWorker.sounds = sounds(Collections.synchronizedList(ArrayList())) { _, _ -> }
        // The app is open, on another screen: nobody has the recording open.
        run()
        assertNull("it was not taken up", library.track("lanes-idle")!!.error)
        assertNull(PrepareWorker.progress.value)
        assertEquals(emptyList<WorkInfo>(), unused())
        // Asked for by name (to be listened to again, say), it is, though it isn't open.
        PrepareWorker.asked += "lanes-idle"
        run()
        // The stand-in engine can't listen, so it fails: that it was taken up is the point.
        assertNotNull("it was taken up", library.track("lanes-idle")!!.error)
        assertTrue("and the asking is done with", "lanes-idle" !in PrepareWorker.asked)
    }

    @Test
    fun theOpenRecordingIsTakenUpWhileItsOwnSoundIsStillArriving() {
        val library = library(Track("lanes-arriving", "Arriving", 60, 1, wanted = true))
        PrepareWorker.preferred = "lanes-arriving"
        var takenUpMeanwhile = false
        // The download doesn't end until the listening has taken the recording up, on what has arrived of it.
        PrepareWorker.sounds = sounds(Collections.synchronizedList(ArrayList())) { id, _ ->
            standIn(library.audioPart(id, "m4a"), 500)
            takenUpMeanwhile = wait { library.track(id)?.error != null }
        }
        run()
        // The stand-in engine can't listen, so it fails: that it was taken up before its sound was all here is the point.
        assertTrue("the listening began on it while its sound was still arriving", takenUpMeanwhile)
    }

    @Test
    fun withTheAppClosedSoundsAreStillFetchedButNothingIsListenedTo() {
        val library = library(Track("lanes-closed-far", "Far", 60, 1, wanted = true), Track("lanes-closed-here", "Here", 60, 1, wanted = true))
        standIn(File(library.audioPart("lanes-closed-here", "m4a").path.removeSuffix(".part")), 1_000)
        // Even the one that was open when the app was closed.
        PrepareWorker.preferred = "lanes-closed-here"
        val asked = Collections.synchronizedList(ArrayList<String>())
        PrepareWorker.sounds = sounds(asked) { _, _ -> }
        closeTheApp()
        run()

        assertEquals("the sound still to come was fetched", listOf("lanes-closed-far"), asked.filter { it in mine })
        assertNotNull(library.audio("lanes-closed-far"))
        for (id in mine) {
            val track = library.track(id)!!
            assertNull("$id was not taken up by the listening", track.error)
            assertTrue("$id has not been listened to", !track.ready)
        }
        assertTrue("the open one is taken up when the app is opened again", library.track("lanes-closed-here")!!.wanted)
        assertNull(PrepareWorker.progress.value)
        // No run is left to listen with the phone charging and unused, and none asking for a connection it has.
        assertEquals(emptyList<WorkInfo>(), unused())
        assertEquals(emptyList<WorkInfo.State>(), WorkManager.getInstance(context).getWorkInfosForUniqueWork(PrepareWorker.WAITING_NAME).get().map { it.state })
    }

    @Test
    fun aGlanceAwayFromTheAppDoesNotStopTheListening() {
        val library = library(Track("lanes-glance", "Glance", 60, 1, wanted = true))
        standIn(File(library.audioPart("lanes-glance", "m4a").path.removeSuffix(".part")), 1_000)
        PrepareWorker.sounds = sounds(Collections.synchronizedList(ArrayList())) { _, _ -> }
        PrepareWorker.preferred = "lanes-glance"
        // Off the screen this very moment: not yet long enough to count as closed.
        PrepareWorker.seen(false)
        run()
        assertNotNull("it was taken up", library.track("lanes-glance")!!.error)
        assertEquals(emptyList<WorkInfo>(), unused())
    }

    @Test
    fun whatTheReaderChoseForThePageIsFetchedInTheBackgroundTheSurahBeingReadFirst() {
        // A small server on this machine stands in for Quran.com: any surah's translation, a line a verse.
        val asked = Collections.synchronizedList(ArrayList<Int>())
        val server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val surah = request.requestUrl!!.queryParameter("chapter_number")!!.toInt()
                    asked += surah
                    return MockResponse().setBody(List(SURAHS[surah - 1].verses) { """{"text":"$surah:${it + 1}"}""" }.joinToString(",", """{"translations":[""", "]}"))
                }
            }
            start()
        }
        val before = Extras.api
        val french = Pack(Kind.TRANSLATION, "131", "Hamidullah", "french")
        val extras = Extras.get(context)
        // A recording waits too, and the reader has paused the recordings' work: it is left alone.
        val library = library(Track("lanes-paused", "Paused", 60, 1, wanted = true))
        standIn(File(library.audioPart("lanes-paused", "m4a").path.removeSuffix(".part")), 1_000)
        try {
            Extras.api = server.url("/").toString().trimEnd('/')
            Extras.reading = 36
            Settings.setPaused(context, true)
            extras.want(french)
            closeTheApp()
            run()
            assertTrue("all of it is on the phone", extras.complete(french))
            assertEquals("each surah was asked for once, the one being read first", listOf(36) + (1..114).filter { it != 36 }, asked.toList())
            assertEquals("2:255", extras.texts(french, 2)!![254])
            assertEquals(emptyList<Pack>(), extras.wanted.value)
            assertNull(extras.progress.value)
            assertNull("the paused recording was not taken up", library.track("lanes-paused")!!.error)
            assertEquals("and nothing is left waiting", emptyList<WorkInfo>(), unused())
        } finally {
            Extras.api = before
            Extras.reading = 0
            Settings.setPaused(context, false)
            extras.delete(french)
            server.shutdown()
        }
    }

    @Test
    fun theSoundOfTheRecordingTheReaderOpensIsFetchedFirst() {
        val library = library(Track("lanes-first", "First", 60, 1, wanted = true), Track("lanes-opened", "Opened", 60, 1, wanted = true))

        val asked = Collections.synchronizedList(ArrayList<String>())
        var steppedAside = false
        var opened = false
        // The reader opens the second recording while the first one's sound is being downloaded.
        PrepareWorker.sounds = sounds(asked) { id, stillWanted ->
            if (id == "lanes-first" && !opened) {
                opened = true
                PrepareWorker.preferred = "lanes-opened"
                steppedAside = wait { !stillWanted() }
            }
        }
        run()

        assertTrue("the download under way stepped aside", steppedAside)
        assertEquals("the opened one's sound came next, and then the first one's again", listOf("lanes-first", "lanes-opened", "lanes-first"), asked.filter { it in mine }.take(3))
        assertNotNull(library.audio("lanes-first"))
    }
}
