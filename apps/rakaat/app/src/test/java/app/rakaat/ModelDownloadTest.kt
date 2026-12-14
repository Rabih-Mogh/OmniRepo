package app.rakaat

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rakaat.pose.Model
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The one download of the models that read the camera's pictures, against a server on
 * this machine standing in for Google's: a whole file unpacked into its two models, one
 * carried on from where it stopped, and one that isn't the file the app was written for.
 */
@RunWith(AndroidJUnit4::class)
class ModelDownloadTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val detector = ByteArray(40_000) { (it * 7 % 253).toByte() }
    private val landmarks = ByteArray(90_000) { (it * 13 % 251).toByte() }
    private val task = zip("pose_detector.tflite" to detector, "pose_landmarks_detector.tflite" to landmarks)

    private var published = task
    private val was = Triple(Model.url, Model.sha256, Model.size)

    private val dir get() = File(folder.root, "reader")
    private val part get() = File(dir, "${Model.sha256}.part")

    @Before
    fun serve() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val from = request.getHeader("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt()
                return when {
                    from == null -> MockResponse().setBody(Buffer().write(published))
                    from >= published.size -> MockResponse().setResponseCode(416)
                    else -> MockResponse().setResponseCode(206).setBody(Buffer().write(published, from, published.size - from))
                }
            }
        }
        server.start()
        Model.url = server.url("/pose_landmarker_lite.task").toString()
        Model.sha256 = sha256(task)
        Model.size = task.size.toLong()
    }

    @After
    fun stop() {
        server.shutdown()
        Model.url = was.first
        Model.sha256 = was.second
        Model.size = was.third
    }

    private fun fetch(onProgress: (Float) -> Unit = {}) = runBlocking { Model.fetch(dir, onProgress) }

    @Test
    fun `the file is unpacked into its two models and not kept itself`() {
        var progress = 0f
        fetch { progress = it }
        assertEquals(1f, progress)
        assertArrayEquals(detector, File(dir, "pose_detector.tflite").readBytes())
        assertArrayEquals(landmarks, File(dir, "pose_landmarks_detector.tflite").readBytes())
        assertEquals(setOf("pose_detector.tflite", "pose_landmarks_detector.tflite"), dir.list().orEmpty().toSet())
    }

    @Test
    fun `a download that stopped carries on from the bytes on the phone`() {
        dir.mkdirs()
        val had = task.size / 3
        part.writeBytes(task.copyOf(had))
        fetch()
        assertEquals("bytes=$had-", server.takeRequest().getHeader("Range"))
        assertArrayEquals(detector, File(dir, "pose_detector.tflite").readBytes())
        assertArrayEquals(landmarks, File(dir, "pose_landmarks_detector.tflite").readBytes())
    }

    @Test
    fun `a file that isn't the one the app was written for is thrown away`() {
        published = task.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        assertThrows(Model.Mismatch::class.java) { fetch() }
        assertFalse(part.exists())
        assertFalse(File(dir, "pose_detector.tflite").exists())
        // And the right one is taken the next time.
        published = task
        fetch()
        assertTrue(File(dir, "pose_detector.tflite").exists())
    }

    @Test
    fun `a server that says no is an error and leaves nothing`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(404)
        }
        val error = assertThrows(Model.HttpError::class.java) { fetch() }
        assertEquals(404, error.code)
        assertTrue(dir.list().orEmpty().none { it.endsWith(".tflite") })
    }

    @Test
    fun `the build is written for the file Google publishes`() {
        assertEquals(64, was.second.length)
        assertTrue(was.first.startsWith("https://storage.googleapis.com/mediapipe-models/pose_landmarker/"))
        assertEquals(5_777_746L, was.third)
    }

    private fun zip(vararg files: Pair<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            for ((name, content) in files) {
                out.putNextEntry(ZipEntry(name))
                out.write(content)
                out.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
