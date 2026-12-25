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
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The one download of the models that read the camera's pictures, against a server on
 * this machine standing in for Google's: a whole file unpacked into its two models, one
 * carried on from where it stopped, and one that isn't the file the app was written for.
 *
 * Google's file is a zip with two bytes in front of its first entry. Android's ZipFile
 * turns such a zip away, which this machine's doesn't, so the app reads the zip itself
 * and a file of that shape is among those unpacked here.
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
    fun `the larger models are fetched the same way and kept beside the others`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val was = Triple(Model.fullUrl, Model.fullSha256, Model.fullSize)
        Model.fullUrl = server.url("/pose_landmarker_full.task").toString()
        Model.fullSha256 = sha256(task)
        Model.fullSize = task.size.toLong()
        try {
            assertEquals(null, Model.carefulFiles(context))
            Model.prepareCareful(context)
            val until = System.currentTimeMillis() + 10_000
            while (Model.careful.value != Model.State.Ready && System.currentTimeMillis() < until) Thread.sleep(20)
            assertEquals(Model.State.Ready, Model.careful.value)
            val files = Model.carefulFiles(context)!!
            assertArrayEquals(landmarks, files.landmarks.readBytes())
            assertEquals("reader-full", files.landmarks.parentFile!!.name)
            // The usual ones are another matter.
            assertEquals(null, Model.files(context))
            // Ones that can't be loaded are thrown away, and said to be.
            Model.discardCareful(context)
            assertEquals(null, Model.carefulFiles(context))
            assertEquals(Model.State.Failed(Model.Why.Unusable), Model.careful.value)
        } finally {
            Model.fullUrl = was.first
            Model.fullSha256 = was.second
            Model.fullSize = was.third
        }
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
    fun `a file shaped as Google's, with two bytes before its first entry, is unpacked`() {
        published = stored(front = 2, "pose_detector.tflite" to detector, "pose_landmarks_detector.tflite" to landmarks)
        assertEquals(0, published[0].toInt())
        assertEquals('P'.code, published[2].toInt())
        Model.sha256 = sha256(published)
        Model.size = published.size.toLong()
        fetch()
        assertArrayEquals(detector, File(dir, "pose_detector.tflite").readBytes())
        assertArrayEquals(landmarks, File(dir, "pose_landmarks_detector.tflite").readBytes())
        assertEquals(setOf("pose_detector.tflite", "pose_landmarks_detector.tflite"), dir.list().orEmpty().toSet())
    }

    @Test
    fun `bytes put in front of a zip without moving its offsets along are stepped over`() {
        published = ByteArray(7) + task
        Model.sha256 = sha256(published)
        Model.size = published.size.toLong()
        fetch()
        assertArrayEquals(detector, File(dir, "pose_detector.tflite").readBytes())
        assertArrayEquals(landmarks, File(dir, "pose_landmarks_detector.tflite").readBytes())
    }

    @Test
    fun `a whole file that can't be unpacked is kept and not fetched a second time`() {
        published = zip("pose_detector.tflite" to detector, "something_else.tflite" to landmarks)
        Model.sha256 = sha256(published)
        Model.size = published.size.toLong()
        val first = assertThrows(Model.Unusable::class.java) { fetch() }
        assertEquals("pose_landmarks_detector.tflite isn't in the file.", first.message)
        assertTrue(part.exists())
        assertFalse(File(dir, "pose_landmarks_detector.tflite").exists())
        assertEquals(1, server.requestCount)
        assertThrows(Model.Unusable::class.java) { fetch() }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an entry that doesn't come out as the zip says it should is not kept as a model`() {
        // The same file with one byte of the first model changed and the zip's own check left as it was.
        published = stored(front = 2, "pose_detector.tflite" to detector, "pose_landmarks_detector.tflite" to landmarks)
            .also { it[2 + 30 + "pose_detector.tflite".length + 100] = 99 }
        Model.sha256 = sha256(published)
        Model.size = published.size.toLong()
        assertThrows(Model.Unusable::class.java) { fetch() }
        assertFalse(File(dir, "pose_detector.tflite").exists())
    }

    /**
     * The real download, from Google, through the app's own code: run with
     * RAKAAT_REAL_DOWNLOAD=1, since the other tests must pass with no network.
     */
    @Test
    fun `Google's file itself comes down and unpacks into the two models`() {
        assumeTrue(System.getenv("RAKAAT_REAL_DOWNLOAD") == "1")
        Model.url = was.first
        Model.sha256 = was.second
        Model.size = was.third
        fetch()
        assertEquals("46837eb883e6ec75b52c5f5ff6a9b78bd35e66c13f95e8c3566c582d146cb1d9", sha256(File(dir, "pose_detector.tflite").readBytes()))
        assertEquals("ad6cfd3c903eb31a4ee788b809e45ecf9fa69923b69b9f3f2d9ae616ff433e58", sha256(File(dir, "pose_landmarks_detector.tflite").readBytes()))
        assertEquals(setOf("pose_detector.tflite", "pose_landmarks_detector.tflite"), dir.list().orEmpty().toSet())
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

    /** A zip as Google's is written: entries stored as they are, [front] bytes before the first, offsets counted from the file's start. */
    private fun stored(front: Int, vararg files: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(ByteArray(front))
        fun little(size: Int, fill: ByteBuffer.() -> Unit) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(fill).array()
        val directory = ByteArrayOutputStream()
        for ((name, content) in files) {
            val at = out.size()
            val crc = CRC32().apply { update(content) }.value.toInt()
            out.write(little(30) {
                putInt(0x04034b50); putShort(20); putShort(0); putShort(0); putShort(0); putShort(0)
                putInt(crc); putInt(content.size); putInt(content.size); putShort(name.length.toShort()); putShort(0)
            })
            out.write(name.toByteArray())
            out.write(content)
            directory.write(little(46) {
                putInt(0x02014b50); putShort(0x0314); putShort(20); putShort(0); putShort(0); putShort(0); putShort(0)
                putInt(crc); putInt(content.size); putInt(content.size); putShort(name.length.toShort()); putShort(0); putShort(0)
                putShort(0); putShort(0); putInt(0); putInt(at)
            })
            directory.write(name.toByteArray())
        }
        val directoryAt = out.size()
        out.write(directory.toByteArray())
        out.write(little(22) {
            putInt(0x06054b50); putShort(0); putShort(0); putShort(files.size.toShort()); putShort(files.size.toShort())
            putInt(directory.size()); putInt(directoryAt); putShort(0)
        })
        return out.toByteArray()
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
