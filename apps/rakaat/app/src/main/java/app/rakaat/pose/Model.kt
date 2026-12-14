package app.rakaat.pose

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

/**
 * The two models that find a body's joints in a picture. They aren't part of the app's
 * own file: the app downloads them once, 6 MB, from where Google publishes them, checks
 * that the file is byte for byte the one it was written for, and keeps them on the
 * phone. After that nothing more is fetched, and the camera's pictures never leave the
 * phone either way.
 *
 * A download that stops halfway carries on from the bytes already on the phone.
 */
object Model {
    /** Google's MediaPipe pose landmarker, "lite", as published on 27 April 2023 (Apache licence 2.0). */
    internal var url = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task"
    internal var sha256 = "59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a"
    internal var size = 5_777_746L

    // The file is a zip of the two models.
    private const val DETECTOR = "pose_detector.tflite"
    private const val LANDMARKS = "pose_landmarks_detector.tflite"

    sealed interface State {
        /** Not on the phone, and not being fetched. */
        data object Missing : State
        data class Downloading(val progress: Float) : State
        data object Ready : State

        /** The download didn't finish. [offline] when the phone couldn't reach it at all. */
        data class Failed(val offline: Boolean) : State
    }

    /** The two models on the phone. */
    class Files(val detector: File, val landmarks: File)

    private val _state = MutableStateFlow<State>(State.Missing)
    val state: StateFlow<State> = _state.asStateFlow()

    // Outlives the screen, so leaving the app doesn't stop the download.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val working = Mutex()

    private fun folder(context: Context) = File(context.filesDir, "reader")

    /** The models, when they are on the phone. */
    fun files(context: Context): Files? {
        val dir = folder(context.applicationContext)
        val files = Files(File(dir, DETECTOR), File(dir, LANDMARKS))
        return files.takeIf { it.detector.length() > 0 && it.landmarks.length() > 0 }
    }

    /** Says whether the models are on the phone, and starts fetching them if they aren't. */
    fun prepare(context: Context) {
        val app = context.applicationContext
        if (files(app) != null) {
            _state.value = State.Ready
            return
        }
        if (_state.value is State.Downloading) return
        _state.value = State.Downloading(0f)
        scope.launch {
            // One download at a time, however often it is asked for.
            working.withLock {
                if (files(app) != null) {
                    _state.value = State.Ready
                    return@withLock
                }
                _state.value = try {
                    fetch(folder(app)) { _state.value = State.Downloading(it) }
                    State.Ready
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpError) {
                    State.Failed(offline = false)
                } catch (e: Mismatch) {
                    State.Failed(offline = false)
                } catch (e: Exception) {
                    State.Failed(offline = true)
                }
            }
        }
    }

    // Whether the models were thrown away once already since the app was opened.
    @Volatile
    private var discarded = false

    /**
     * Throws the models away so that they are fetched again, for when they are on the
     * phone but can't be loaded. Only once each time the app is opened, so that a phone
     * that can't load them at all doesn't download them over and over.
     */
    fun discard(context: Context) {
        if (discarded) return
        discarded = true
        folder(context.applicationContext).listFiles()?.forEach { it.delete() }
        _state.value = State.Missing
    }

    internal class HttpError(val code: Int) : IOException("HTTP $code")

    /** The downloaded file isn't the one this build was written for. */
    internal class Mismatch : IOException("checksum mismatch")

    /** Downloads the file into [dir], checks it and unpacks the two models beside it. */
    internal suspend fun fetch(dir: File, onProgress: (Float) -> Unit = {}) {
        dir.mkdirs()
        val part = File(dir, "$sha256.part")
        if (part.length() > size) part.delete()
        var have = part.length()
        onProgress((have.toFloat() / size).coerceIn(0f, 1f))
        if (have < size) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                // Unzipped, so byte positions mean the same here and on the server.
                setRequestProperty("Accept-Encoding", "identity")
                if (have > 0) setRequestProperty("Range", "bytes=$have-")
            }
            try {
                when (val code = conn.responseCode) {
                    HttpURLConnection.HTTP_PARTIAL -> Unit
                    // The server sent the whole file again; start over.
                    HttpURLConnection.HTTP_OK -> have = 0
                    416 -> {
                        part.delete()
                        throw Mismatch()
                    }
                    else -> throw HttpError(code)
                }
                conn.inputStream.use { input ->
                    FileOutputStream(part, have > 0).use { out ->
                        val buf = ByteArray(1 shl 16)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            have += n
                            onProgress((have.toFloat() / size).coerceIn(0f, 1f))
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
        if (part.length() < size) throw IOException("The download stopped early.")
        if (part.length() > size || sha256(part) != sha256) {
            part.delete()
            throw Mismatch()
        }
        // Each model is written under another name and given its own only when whole, so a
        // half-written one is never taken for the model.
        try {
            ZipFile(part).use { zip ->
                for (name in listOf(DETECTOR, LANDMARKS)) {
                    val entry = zip.getEntry(name) ?: throw Mismatch()
                    val unpacking = File(dir, "$name.part")
                    zip.getInputStream(entry).use { input -> FileOutputStream(unpacking).use { input.copyTo(it) } }
                    val model = File(dir, name)
                    model.delete()
                    if (!unpacking.renameTo(model)) throw IOException("Couldn't keep the download.")
                }
            }
        } finally {
            part.delete()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
