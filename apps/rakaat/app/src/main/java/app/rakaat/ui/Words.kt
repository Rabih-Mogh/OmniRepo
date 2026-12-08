package app.rakaat.ui

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.annotation.StringRes
import app.rakaat.R
import app.rakaat.core.Check
import app.rakaat.core.Hint
import app.rakaat.core.Note
import app.rakaat.core.Posture
import app.rakaat.core.Verdict
import app.rakaat.data.Prayer
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** What the app says, worked out from what it measured. */
internal object Words {

    @StringRes
    fun check(check: Check): Int = when (check) {
        Check.RUKU -> R.string.check_ruku
        Check.BACK -> R.string.check_back
        Check.KNEES -> R.string.check_knees
        Check.HEAD -> R.string.check_head
        Check.HANDS -> R.string.check_hands
        Check.PAUSE -> R.string.check_pause
        Check.RISE -> R.string.check_rise
        Check.SUJUD_1 -> R.string.check_sujud_1
        Check.SIT -> R.string.check_sit
        Check.SUJUD_2 -> R.string.check_sujud_2
    }

    /** What a check found, with its measure where it has one. */
    fun note(context: Context, note: Note): String {
        val degrees = note.value?.roundToInt() ?: 0
        val seconds = String.format(locale(context), "%.1f", note.value ?: 0f)
        return when (note.check) {
            Check.RUKU -> context.getString(R.string.not_seen)
            Check.BACK -> when (note.verdict) {
                Verdict.HIGH -> context.getString(R.string.back_high, degrees)
                Verdict.LOW -> context.getString(R.string.back_low, degrees)
                else -> context.getString(R.string.back_good)
            }
            Check.KNEES -> if (note.fault) context.getString(R.string.knees_bent, degrees) else context.getString(R.string.knees_good)
            Check.HEAD -> when (note.verdict) {
                Verdict.HIGH -> context.getString(R.string.head_high)
                Verdict.LOW -> context.getString(R.string.head_low)
                else -> context.getString(R.string.head_good)
            }
            Check.HANDS -> context.getString(if (note.fault) R.string.hands_off else R.string.hands_good)
            Check.PAUSE, Check.SUJUD_1, Check.SUJUD_2 -> when (note.verdict) {
                Verdict.MISSING -> context.getString(R.string.not_seen)
                Verdict.SHORT -> context.getString(R.string.pause_short, seconds)
                else -> context.getString(R.string.pause_good, seconds)
            }
            Check.RISE -> context.getString(if (note.fault) R.string.rise_missing else R.string.rise_good)
            Check.SIT -> context.getString(if (note.fault) R.string.sit_missing else R.string.sit_good)
        }
    }

    /** The two lines shown while getting into view: what to do, and why. */
    fun hint(hint: Hint): Pair<Int, Int> = when (hint) {
        Hint.NOBODY -> R.string.hint_nobody to R.string.hint_nobody_more
        Hint.CUT_OFF -> R.string.hint_cut_off to R.string.hint_cut_off_more
        Hint.TOO_FAR -> R.string.hint_too_far to R.string.hint_too_far_more
        Hint.FACE_ON -> R.string.hint_face_on to R.string.hint_face_on_more
        Hint.NOT_STANDING -> R.string.hint_not_standing to R.string.hint_not_standing_more
        Hint.NO_ROOM -> R.string.hint_no_room to R.string.hint_no_room_more
        Hint.GOOD -> R.string.hint_good to R.string.hint_good_more
    }

    @StringRes
    fun posture(posture: Posture): Int = when (posture) {
        Posture.BOWING -> R.string.posture_bowing
        Posture.PROSTRATING -> R.string.posture_prostrating
        Posture.SITTING -> R.string.posture_sitting
        else -> R.string.posture_standing
    }

    /** A number in the digits of the language the app is shown in. */
    fun number(context: Context, value: Int): String = String.format(locale(context), "%d", value)

    private fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    /** "Today, 13:02". */
    fun whenStarted(context: Context, prayer: Prayer, now: Long = System.currentTimeMillis()): String {
        val day = DateUtils.getRelativeTimeSpanString(prayer.startedAt, now, DateUtils.DAY_IN_MILLIS).toString()
        val time = DateFormat.getTimeFormat(context).format(Date(prayer.startedAt))
        return context.getString(R.string.`when`, day, time)
    }

    fun rakaat(context: Context, count: Int): String = context.resources.getQuantityString(R.plurals.rakaat, count, count)

    fun minutes(context: Context, prayer: Prayer): String =
        context.getString(R.string.minutes, (prayer.lengthMs / 60_000f).roundToInt().coerceAtLeast(1))

    fun toNote(context: Context, faults: Int): String =
        if (faults == 0) context.getString(R.string.nothing_to_note) else context.resources.getQuantityString(R.plurals.to_note, faults, faults)
}
