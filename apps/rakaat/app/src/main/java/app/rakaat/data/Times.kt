package app.rakaat.data

import android.content.Context
import android.net.Uri

/**
 * Whose prayer time it was at a given moment, asked of the Prayer Times app when it is on
 * the phone. That app knows where the phone is and how its owner reckons the times, so
 * nothing of that is asked for here or worked out again. Without it, or where it hasn't
 * been told where the phone is, the answer is that it isn't known.
 */
object Times {
    private val at = Uri.parse("content://app.fajralarm.times/at")

    /** The name of the window that held [millis], as Prayer Times calls it (FAJR, DHUHR, ...). Null when it can't say. */
    fun at(context: Context, millis: Long): String? = try {
        context.contentResolver.query(at.buildUpon().appendPath(millis.toString()).build(), null, null, null, null)?.use { row ->
            if (row.moveToFirst()) row.getString(row.getColumnIndexOrThrow("prayer")) else null
        }
    } catch (_: Exception) {
        // Not on the phone, or an older one that doesn't answer this.
        null
    }
}
