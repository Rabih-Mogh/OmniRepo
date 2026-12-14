package app.fajralarm.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Process
import app.fajralarm.core.PrayerClock
import app.fajralarm.core.PrayerWindow
import java.time.Instant
import java.time.ZoneId

/**
 * Tells another app of the same maker whose prayer time a moment is in, so that it
 * doesn't work the times out again by a location and a method of its own.
 *
 * `content://app.fajralarm.times/at/<epoch millis>` answers with one row where a prayer's
 * time holds that moment, by the settings and the place as they are now: [COL_PRAYER],
 * the name of its [app.fajralarm.core.PrayerTime], and [COL_START] and [COL_END] in epoch
 * milliseconds, the time running from the first up to and not including the second. No
 * row where no prayer's time holds it, with no place set, or for an address that isn't
 * one of these. What a time is, and when it is over, is [app.fajralarm.core.PrayerNow.windowAt]'s.
 *
 * The times give away roughly where the phone is, so only an app signed with this app's
 * own certificate is answered; any other gets no rows, the same as a moment in no
 * prayer's time. That is checked here and not by a permission in the manifest, which
 * would be lost to an app installed before this one. Nothing can be written.
 */
class TimesProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val columns = projection?.filter { it in COLUMNS }?.toTypedArray() ?: COLUMNS
        val rows = MatrixCursor(columns, 1)
        val context = context ?: return rows
        if (!sameSigner(context, Binder.getCallingUid())) return rows
        val window = momentOf(uri)?.let { windowAt(context, it) } ?: return rows
        rows.addRow(
            columns.map { column ->
                when (column) {
                    COL_PRAYER -> window.prayer.name
                    COL_START -> window.start.toInstant().toEpochMilli()
                    else -> window.end.toInstant().toEpochMilli()
                }
            },
        )
        return rows
    }

    override fun getType(uri: Uri): String? = momentOf(uri)?.let { "vnd.android.cursor.item/vnd.$AUTHORITY.window" }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "app.fajralarm.times"
        const val COL_PRAYER = "prayer"
        const val COL_START = "start"
        const val COL_END = "end"
        private val COLUMNS = arrayOf(COL_PRAYER, COL_START, COL_END)

        /** The address to ask about the moment [epochMillis]. */
        fun uriAt(epochMillis: Long): Uri = Uri.parse("content://$AUTHORITY/at/$epochMillis")

        /** The moment an address asks about; null for one that isn't `/at/<epoch millis>`, or names a moment out of all range. */
        internal fun momentOf(uri: Uri): Instant? {
            val path = uri.pathSegments
            if (uri.authority != AUTHORITY || path.size != 2 || path[0] != "at") return null
            return path[1].toLongOrNull()
                ?.takeIf { it in 0..MAX_MILLIS }
                ?.let(Instant::ofEpochMilli)
        }

        /** The prayer whose time [moment] is in by the settings saved on this phone; null where none is, or with no place set. */
        internal fun windowAt(context: Context, moment: Instant, zone: ZoneId = ZoneId.systemDefault()): PrayerWindow? {
            val params = SettingsStore(context).load().calcParams() ?: return null
            return runCatching { PrayerClock.windowAt(moment.atZone(zone), params, zone) }.getOrNull()
        }

        /**
         * Whether the app calling as [uid] is this one or one signed with the same certificate.
         * An app the phone can't name, or doesn't let this one see, is not.
         */
        internal fun sameSigner(context: Context, uid: Int): Boolean {
            if (uid == Process.myUid()) return true
            val packages = context.packageManager
            val callers = packages.getPackagesForUid(uid)?.takeIf { it.isNotEmpty() } ?: return false
            // Apps that share a uid are signed alike, so this is one check however many there are.
            return callers.all { packages.checkSignatures(context.packageName, it) == PackageManager.SIGNATURE_MATCH }
        }

        /** The end of the year 9999: past it a moment has no date to work the times out for. */
        private const val MAX_MILLIS = 253_402_300_799_999L
    }
}
