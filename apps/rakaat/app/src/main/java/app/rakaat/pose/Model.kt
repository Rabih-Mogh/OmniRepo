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
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.Inflater
import kotlin.coroutines.coroutineContext

/**
 * The two models that find a body's joints in a picture. They aren't part of the app's
 * own file: the app downloads them once, 6 MB, from where Google publishes them, checks
 * that the file is byte for byte the one it was written for, and keeps them on the
 * phone. After that nothing more is fetched, unless careful reading is asked for, which
 * fetches a larger pair once in the same way; and the camera's pictures never leave the
 * phone either way.
 *
 * A download that stops halfway carries on from the bytes already on the phone.
 */
object Model {
    /** Google's MediaPipe pose landmarker, "lite", as published on 27 April 2023 (Apache licence 2.0). */
    internal var url = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task"
    internal var sha256 = "59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a"
    internal var size = 5_777_746L

    /**
     * The same landmarker, "full": half as large again, slower, and surer of where a
     * joint is. It is fetched only when careful reading is asked for, 9 MB, and kept
     * beside the other, which goes on being used until this one is whole.
     */
    internal var fullUrl = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_full/float16/1/pose_landmarker_full.task"
    internal var fullSha256 = "5134a3aad27a58b93da0088d431f366da362b44e3ccfbe3462b3827a839011b1"
    internal var fullSize = 9_398_198L

    // The file is a zip of the two models.
    private const val DETECTOR = "pose_detector.tflite"
    private const val LANDMARKS = "pose_landmarks_detector.tflite"

    sealed interface State {
        /** Not on the phone, and not being fetched. */
        data object Missing : State
        data class Downloading(val progress: Float) : State
        data object Ready : State

        /** The models aren't on the phone, and why; [detail] is the fault as the phone gave it. */
        data class Failed(val why: Why, val detail: String = "") : State
    }

    enum class Why {
        /** The phone couldn't reach the file, or the connection dropped. */
        Offline,

        /** The file was reached but not given, or isn't the one this build was written for. */
        Refused,

        /** The file is whole and on the phone, and the models couldn't be taken out of it. */
        Unusable,
    }

    /** The two models on the phone. */
    class Files(val detector: File, val landmarks: File)

    private val _state = MutableStateFlow<State>(State.Missing)
    val state: StateFlow<State> = _state.asStateFlow()

    /** The same for the larger models. */
    private val _careful = MutableStateFlow<State>(State.Missing)
    val careful: StateFlow<State> = _careful.asStateFlow()

    // Outlives the screen, so leaving the app doesn't stop the download.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val working = Mutex()

    private fun folder(context: Context) = File(context.filesDir, "reader")
    private fun fullFolder(context: Context) = File(context.filesDir, "reader-full")

    private fun kept(dir: File): Files? {
        val files = Files(File(dir, DETECTOR), File(dir, LANDMARKS))
        return files.takeIf { it.detector.length() > 0 && it.landmarks.length() > 0 }
    }

    /** The models, when they are on the phone. */
    fun files(context: Context): Files? = kept(folder(context.applicationContext))

    /** The larger models, when they are on the phone. */
    fun carefulFiles(context: Context): Files? = kept(fullFolder(context.applicationContext))

    /** Says whether the models are on the phone, and starts fetching them if they aren't. */
    fun prepare(context: Context) {
        val dir = folder(context.applicationContext)
        prepare(_state, dir) { fetch(dir, it) }
    }

    /** The same for the larger models, which are asked for only when reading carefully. */
    fun prepareCareful(context: Context) {
        val dir = fullFolder(context.applicationContext)
        prepare(_careful, dir) { fetch(dir, fullUrl, fullSha256, fullSize, it) }
    }

    private fun prepare(state: MutableStateFlow<State>, dir: File, fetch: suspend ((Float) -> Unit) -> Unit) {
        if (kept(dir) != null) {
            state.value = State.Ready
            return
        }
        if (state.value is State.Downloading) return
        state.value = State.Downloading(0f)
        scope.launch {
            // One download at a time, however often it is asked for.
            working.withLock {
                if (kept(dir) != null) {
                    state.value = State.Ready
                    return@withLock
                }
                state.value = try {
                    fetch { state.value = State.Downloading(it) }
                    State.Ready
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpError) {
                    State.Failed(Why.Refused, said(e))
                } catch (e: Mismatch) {
                    State.Failed(Why.Refused, said(e))
                } catch (e: Unusable) {
                    State.Failed(Why.Unusable, said(e.cause ?: e))
                } catch (e: IOException) {
                    State.Failed(Why.Offline, said(e))
                } catch (e: Exception) {
                    State.Failed(Why.Unusable, said(e))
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

    /** The larger models can't be loaded: they are thrown away, and the usual ones read on. */
    fun discardCareful(context: Context) {
        fullFolder(context.applicationContext).listFiles()?.forEach { it.delete() }
        _careful.value = State.Failed(Why.Unusable)
    }

    internal class HttpError(val code: Int) : IOException("HTTP $code")

    /** The downloaded file isn't the one this build was written for. */
    internal class Mismatch : IOException("checksum mismatch")

    /** The file is the right one, and the models couldn't be taken out of it or kept. */
    internal class Unusable(cause: Throwable) : IOException(cause.message, cause)

    // The fault in the phone's own words, short enough for one line under the message.
    private fun said(e: Throwable) = listOfNotNull(e.javaClass.simpleName, e.message).joinToString(": ").take(140)

    /** Downloads the file into [dir], checks it and unpacks the two models beside it. */
    internal suspend fun fetch(dir: File, onProgress: (Float) -> Unit = {}) = fetch(dir, url, sha256, size, onProgress)

    /** The same for the file at [url], which has to be [size] bytes long and hash to [sha256]. */
    internal suspend fun fetch(dir: File, url: String, sha256: String, size: Long, onProgress: (Float) -> Unit = {}) {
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
        // The file is kept until the models are out of it, so a fault here doesn't fetch it again.
        try {
            unpack(part, dir)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw Unusable(e)
        }
        part.delete()
    }

    /**
     * Takes the two models out of [task], which is a zip of them, into [dir].
     *
     * The zip is read here and not by ZipFile: Google's file has two bytes in front of its
     * first entry, and Android's ZipFile turns away any zip that doesn't begin with one
     * ("Entry at offset zero has invalid LFH signature"), though the desktop's reads it.
     * What is read: the directory at the file's end, which says where each entry is, and
     * then each wanted entry, stored as it is or deflated, checked against its CRC.
     */
    internal fun unpack(task: File, dir: File) {
        RandomAccessFile(task, "r").use { file ->
            val entries = entries(file)
            for (name in listOf(DETECTOR, LANDMARKS)) {
                val entry = entries[name] ?: throw IOException("$name isn't in the file.")
                // Each model is written under another name and given its own only when whole,
                // so a half-written one is never taken for the model.
                val unpacking = File(dir, "$name.part")
                FileOutputStream(unpacking).use { copy(file, entry, it) }
                val model = File(dir, name)
                model.delete()
                if (!unpacking.renameTo(model)) throw IOException("Couldn't keep $name.")
            }
        }
    }

    private class Entry(val header: Long, val method: Int, val crc: Long, val packed: Long, val size: Long)

    private const val END_SIGNATURE = 0x06054b50
    private const val DIRECTORY_SIGNATURE = 0x02014b50
    private const val ENTRY_SIGNATURE = 0x04034b50

    // The entries by name, from the directory at the end of the zip.
    private fun entries(file: RandomAccessFile): Map<String, Entry> {
        val length = file.length()
        // The end record is 22 bytes and may be followed by a comment of up to 65 535.
        val tail = ByteArray(minOf(length, 22L + 65_535L).toInt())
        file.seek(length - tail.size)
        file.readFully(tail)
        val end = (tail.size - 22 downTo 0).firstOrNull { little(tail, it).int == END_SIGNATURE } ?: throw IOException("Not a zip: no end record.")
        val record = little(tail, end)
        val count = record.getShort(end + 10).toInt() and 0xFFFF
        val directorySize = record.getInt(end + 12).toLong() and 0xFFFFFFFFL
        val directoryOffset = record.getInt(end + 16).toLong() and 0xFFFFFFFFL
        val directoryAt = length - tail.size + end - directorySize
        if (directoryAt < 0 || directorySize > 1 shl 20) throw IOException("Not a zip: bad directory.")
        // Where the directory is against where it says it is: bytes put in front of a zip
        // without its offsets being moved along. Nothing, in Google's file.
        val shift = directoryAt - directoryOffset
        val directory = ByteArray(directorySize.toInt())
        file.seek(directoryAt)
        file.readFully(directory)
        val found = HashMap<String, Entry>()
        var at = 0
        repeat(count) {
            if (at + 46 > directory.size) throw IOException("Not a zip: short directory.")
            val row = little(directory, at)
            if (row.int != DIRECTORY_SIGNATURE) throw IOException("Not a zip: bad directory entry.")
            val nameLength = row.getShort(at + 28).toInt() and 0xFFFF
            val extraLength = row.getShort(at + 30).toInt() and 0xFFFF
            val commentLength = row.getShort(at + 32).toInt() and 0xFFFF
            if (at + 46 + nameLength > directory.size) throw IOException("Not a zip: short directory.")
            found[String(directory, at + 46, nameLength, Charsets.UTF_8)] = Entry(
                header = (row.getInt(at + 42).toLong() and 0xFFFFFFFFL) + shift,
                method = row.getShort(at + 10).toInt() and 0xFFFF,
                crc = row.getInt(at + 16).toLong() and 0xFFFFFFFFL,
                packed = row.getInt(at + 20).toLong() and 0xFFFFFFFFL,
                size = row.getInt(at + 24).toLong() and 0xFFFFFFFFL,
            )
            at += 46 + nameLength + extraLength + commentLength
        }
        return found
    }

    // Writes one entry's bytes to [out], inflating them if they were deflated, and checks them.
    private fun copy(file: RandomAccessFile, entry: Entry, out: FileOutputStream) {
        val header = ByteArray(30)
        file.seek(entry.header)
        file.readFully(header)
        val row = little(header, 0)
        if (row.int != ENTRY_SIGNATURE) throw IOException("Not a zip: bad entry.")
        // The name and extra field are given again before the bytes, and can be of another length here.
        file.seek(entry.header + 30 + (row.getShort(26).toInt() and 0xFFFF) + (row.getShort(28).toInt() and 0xFFFF))
        val crc = CRC32()
        val packed = ByteArray(1 shl 16)
        var left = entry.packed
        var written = 0L
        when (entry.method) {
            0 -> while (left > 0) {
                val n = file.read(packed, 0, minOf(left, packed.size.toLong()).toInt())
                if (n < 0) throw IOException("The file ends inside an entry.")
                out.write(packed, 0, n)
                crc.update(packed, 0, n)
                written += n
                left -= n
            }
            8 -> {
                val inflater = Inflater(true)
                try {
                    val plain = ByteArray(1 shl 16)
                    while (!inflater.finished()) {
                        if (inflater.needsInput()) {
                            if (left <= 0) throw IOException("The file ends inside an entry.")
                            val n = file.read(packed, 0, minOf(left, packed.size.toLong()).toInt())
                            if (n < 0) throw IOException("The file ends inside an entry.")
                            inflater.setInput(packed, 0, n)
                            left -= n
                        }
                        val n = inflater.inflate(plain)
                        out.write(plain, 0, n)
                        crc.update(plain, 0, n)
                        written += n
                    }
                } finally {
                    inflater.end()
                }
            }
            else -> throw IOException("Packed in a way this app can't unpack (${entry.method}).")
        }
        if (written != entry.size || crc.value != entry.crc) throw IOException("An entry didn't come out whole.")
    }

    // Read from [at] on with the lowest byte first, as a zip has its numbers. A number asked
    // for by its place is counted from the start of [bytes], not from [at].
    private fun little(bytes: ByteArray, at: Int): ByteBuffer =
        ByteBuffer.wrap(bytes, at, bytes.size - at).order(ByteOrder.LITTLE_ENDIAN)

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
