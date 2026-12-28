package app.rakaat.camera

import android.content.Context
import app.rakaat.core.Point
import app.rakaat.core.Pose
import app.rakaat.core.Sight
import app.rakaat.core.Tape
import app.rakaat.core.Taught
import app.rakaat.data.Store
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * A recording of what the camera's pictures were read as, for finding out afterwards why
 * a part of a prayer was missed: for each picture its time and the joints made of it, as
 * numbers (see Tape). No picture is in it.
 *
 * It is off until "Record the next prayer" is switched on, and that switches itself off
 * again once a recording has been kept. One is kept when it ran for [KEEP_MS] or more, in
 * the app's folder on the phone's shared storage, from where it can be shared or fetched
 * by a computer; the newest [KEPT] stay. A computer the phone is plugged into can also
 * turn it on until the app is closed, by opening the app with `--ez trace true`.
 */
object Trace {
    /** A recording kept: where it is, when it began, and how long it ran, or null where that isn't known. */
    class Recording(val file: File, val startedAt: Long, val ms: Long?)

    @Volatile
    var wanted = false

    private var out: DataOutputStream? = null
    private var file: File? = null
    private var firstAt = -1L
    private var lastAt = 0L

    private fun folder(context: Context): File =
        context.getExternalFilesDir("traces") ?: File(context.filesDir, "traces").apply { mkdirs() }

    /**
     * The camera opens: a new recording, when one is wanted.
     *
     * @param careful whether the count reads carefully
     * @param taught the positions as they were shown before, when they were
     */
    @Synchronized
    fun begin(context: Context, careful: Boolean = false, taught: Taught? = null) {
        end(context)
        if (!wanted && !Store.record.value) return
        try {
            val file = File(folder(context), "$PREFIX${System.currentTimeMillis()}$OPEN")
            val out = DataOutputStream(BufferedOutputStream(FileOutputStream(file)))
            Tape.begin(out)
            if (careful) Tape.mark(out, 0, Tape.Mark.CAREFUL)
            if (taught != null) Tape.mark(out, 0, Tape.Mark.TAUGHT, taught)
            this.file = file
            this.out = out
            firstAt = -1
        } catch (_: Exception) {
            out = null
            file = null
        }
    }

    /**
     * The next picture: when it was taken, what was made of it, or null when nobody was
     * found, and what else was seen in it: the lips and the mat, as a number each.
     */
    @Synchronized
    fun write(at: Long, pose: Pose?, sight: Sight = Sight.NONE) {
        val out = out ?: return
        try {
            Tape.write(out, at, pose, sight)
            if (firstAt < 0) firstAt = at
            lastAt = at
        } catch (_: Exception) {
            drop()
        }
    }

    /** Something asked of the count, so that it is asked again when the recording is played back. */
    @Synchronized
    fun mark(mark: Tape.Mark, mat: List<Point>? = null) {
        val out = out ?: return
        try {
            Tape.mark(out, if (firstAt < 0) 0 else lastAt, mark, mat = mat)
        } catch (_: Exception) {
            drop()
        }
    }

    /** The camera closes. The recording is kept when it ran long enough to hold a prayer. */
    @Synchronized
    fun end(context: Context) {
        val file = file
        val ms = if (firstAt < 0) 0 else lastAt - firstAt
        drop()
        if (file == null) return
        if (ms < KEEP_MS && !wanted) {
            file.delete()
            return
        }
        file.renameTo(File(file.parentFile, file.name.removeSuffix(OPEN) + "-${ms / 1000}s$CLOSED"))
        // It was the next prayer that was asked for, not every one after it.
        Store.recordNext(context, false)
        recordings(context).drop(KEPT).forEach { it.file.delete() }
    }

    /** The recordings kept, newest first. */
    fun recordings(context: Context): List<Recording> =
        folder(context).listFiles().orEmpty().mapNotNull { file ->
            val name = file.name
            if (!name.startsWith(PREFIX)) return@mapNotNull null
            // "rakaat-<when it began>-<seconds>s.rkt", or without the seconds when the app was closed on it.
            val parts = name.removePrefix(PREFIX).removeSuffix(CLOSED).removeSuffix(OPEN).split("-")
            val startedAt = parts.firstOrNull()?.toLongOrNull() ?: return@mapNotNull null
            Recording(file, startedAt, parts.getOrNull(1)?.removeSuffix("s")?.toLongOrNull()?.times(1000))
        }.filter { it.file != file }.sortedByDescending { it.startedAt }

    private fun drop() {
        try {
            out?.close()
        } catch (_: Exception) {
            // Nothing to be done about a recording that can't be closed.
        }
        out = null
        file = null
        firstAt = -1
    }

    private const val PREFIX = "rakaat-"
    private const val OPEN = ".part"
    private const val CLOSED = ".rkt"

    /** The shortest recording worth keeping. */
    const val KEEP_MS = 30_000L

    /** How many are kept. */
    const val KEPT = 5
}
