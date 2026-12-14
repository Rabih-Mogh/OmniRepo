package app.rakaat.camera

import android.content.Context
import app.rakaat.core.Joint
import app.rakaat.core.Point
import app.rakaat.core.Pose
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * A record of what the camera's pictures were read as, for finding out afterwards why a
 * part of a prayer was missed: for each picture its time and the joints made of it, as
 * numbers. No picture is in it.
 *
 * It is off, and nothing in the app turns it on. It is turned on from a computer the
 * phone is plugged into, by opening the app with `--ez trace true`, and stays on until
 * the app is closed. Each count is then written to a file of its own in the app's folder
 * on the phone's shared storage, where the computer can fetch it.
 */
object Trace {
    @Volatile
    var wanted = false

    private var out: DataOutputStream? = null

    /** A count begins: a new file, when a record is wanted. */
    @Synchronized
    fun begin(context: Context) {
        end()
        if (!wanted) return
        out = try {
            val dir = context.getExternalFilesDir("traces") ?: return
            DataOutputStream(BufferedOutputStream(FileOutputStream(File(dir, "trace-${System.currentTimeMillis()}.rkt")))).apply {
                writeInt(MAGIC)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** The next picture: when it was taken and what was made of it, or null when nobody was found. */
    @Synchronized
    fun write(at: Long, pose: Pose?) {
        val out = out ?: return
        try {
            out.writeLong(at)
            out.writeBoolean(pose != null)
            if (pose == null) return
            out.writeFloat(pose.width)
            out.writeFloat(pose.height)
            out.writeFloat(pose.lift ?: Float.NaN)
            out.writeFloat(pose.focal ?: Float.NaN)
            point(out, pose.nose)
            for (side in listOf(pose.left, pose.right)) Joint.entries.forEach { point(out, side[it] ?: Point(0f, 0f, 0f)) }
        } catch (_: Exception) {
            end()
        }
    }

    @Synchronized
    fun end() {
        try {
            out?.close()
        } catch (_: Exception) {
            // Nothing to be done about a record that can't be closed.
        }
        out = null
    }

    private fun point(out: DataOutputStream, point: Point) {
        out.writeFloat(point.x)
        out.writeFloat(point.y)
        out.writeFloat(point.sure)
        out.writeFloat(point.z)
    }

    /** "RKT1", which a file of this kind begins with. */
    const val MAGIC = 0x524B5431
}
