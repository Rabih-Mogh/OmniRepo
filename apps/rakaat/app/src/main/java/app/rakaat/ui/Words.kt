package app.rakaat.ui

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.annotation.StringRes
import app.rakaat.R
import app.rakaat.core.Check
import app.rakaat.core.Kind
import app.rakaat.core.Hint
import app.rakaat.core.Lesson
import app.rakaat.core.Posture
import app.rakaat.core.Note
import app.rakaat.core.Noted
import app.rakaat.core.Rank
import app.rakaat.core.Verdict
import app.rakaat.core.Window
import app.rakaat.core.named
import app.rakaat.data.Prayer
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** What the app says, worked out from what it measured. */
internal object Words {

    @StringRes
    fun check(check: Check): Int = when (check) {
        Check.TAKBIR -> R.string.check_takbir
        Check.QIYAM -> R.string.check_qiyam
        Check.TASHAHHUD_1 -> R.string.check_tashahhud_1
        Check.TASHAHHUD_2 -> R.string.check_tashahhud_2
        Check.SALAM -> R.string.check_salam
        Check.RUKU -> R.string.check_ruku
        Check.BACK -> R.string.check_back
        Check.KNEES -> R.string.check_knees
        Check.HEAD -> R.string.check_head
        Check.HANDS -> R.string.check_hands
        // The ruku's own line says how long it was still.
        Check.PAUSE -> R.string.check_ruku
        Check.RISE -> R.string.check_rise
        Check.SUJUD_1 -> R.string.check_sujud_1
        Check.SIT -> R.string.check_sit
        Check.SUJUD_2 -> R.string.check_sujud_2
    }

    @StringRes
    fun rank(rank: Rank): Int = if (rank == Rank.RUKN) R.string.rank_rukn else R.string.rank_sunnah

    /** What a check found, with its measure where it has one. */
    fun note(context: Context, note: Note): String {
        val degrees = note.value?.roundToInt() ?: 0
        val seconds = String.format(locale(context), "%.1f", note.value ?: 0f)
        val took = length(context, ((note.value ?: 0f) * 1000).toLong())
        return when (note.check) {
            Check.TAKBIR, Check.SALAM -> context.getString(if (note.fault) R.string.not_seen else R.string.seen)
            Check.QIYAM -> context.getString(R.string.stood_for, took)
            Check.TASHAHHUD_1, Check.TASHAHHUD_2 -> if (note.fault) context.getString(R.string.not_seen) else context.getString(R.string.sat_for, took)
            Check.RUKU -> context.getString(R.string.not_seen)
            Check.BACK -> when (note.verdict) {
                Verdict.HIGH -> context.getString(if (note.about) R.string.back_high_about else R.string.back_high, degrees)
                Verdict.LOW -> context.getString(if (note.about) R.string.back_low_about else R.string.back_low, degrees)
                else -> context.getString(R.string.back_good)
            }
            Check.KNEES -> if (note.fault) context.getString(R.string.knees_bent, degrees) else context.getString(R.string.knees_good)
            Check.HEAD -> when (note.verdict) {
                Verdict.HIGH -> context.getString(R.string.head_high)
                Verdict.LOW -> context.getString(R.string.head_low)
                else -> context.getString(R.string.head_good)
            }
            Check.HANDS -> context.getString(if (note.fault) R.string.hands_off else R.string.hands_good)
            Check.PAUSE, Check.SUJUD_1, Check.SUJUD_2 -> when {
                note.verdict == Verdict.MISSING -> context.getString(R.string.not_seen)
                note.verdict == Verdict.SHORT -> context.getString(R.string.pause_short, seconds)
                // A sujud counted from what came before and after it, with nothing of it measured.
                note.value == null -> context.getString(R.string.sujud_unread)
                else -> context.getString(R.string.pause_good, seconds)
            }
            Check.RISE -> when {
                note.verdict == Verdict.MISSING -> context.getString(R.string.rise_missing)
                note.value == null -> context.getString(R.string.rise_good)
                note.fault -> context.getString(R.string.pause_short, seconds)
                else -> context.getString(R.string.pause_good, seconds)
            }
            Check.SIT -> when {
                note.verdict == Verdict.MISSING -> context.getString(R.string.sit_missing)
                note.value == null -> context.getString(R.string.sit_good)
                note.fault -> context.getString(R.string.pause_short, seconds)
                else -> context.getString(R.string.pause_good, seconds)
            }
        }
    }

    /** Something to note in words that stand without the part's name beside them: "No ruku seen". */
    fun noted(context: Context, note: Note): String = if (note.verdict != Verdict.MISSING) {
        note(context, note)
    } else {
        when (note.check) {
            Check.RUKU -> context.getString(R.string.noted_ruku)
            Check.SUJUD_1, Check.SUJUD_2 -> context.getString(R.string.noted_sujud)
            Check.RISE -> context.getString(R.string.noted_rise)
            Check.SIT -> context.getString(R.string.noted_sit)
            Check.TAKBIR -> context.getString(R.string.noted_takbir)
            Check.SALAM -> context.getString(R.string.noted_salam)
            Check.TASHAHHUD_1 -> context.getString(R.string.noted_tashahhud_1)
            Check.TASHAHHUD_2 -> context.getString(R.string.noted_tashahhud_2)
            else -> note(context, note)
        }
    }

    /** Where something noted was: "Rakaa 3", and the part too where the words don't name it: "Rakaa 3, rising from ruku". */
    fun where(context: Context, item: Noted): String {
        val rakaa = context.getString(R.string.rakaa_number, item.rakaa)
        val part = if (item.unseen) {
            null
        } else {
            when (item.note.check) {
                Check.BACK -> R.string.where_back
                Check.KNEES -> R.string.where_knees
                Check.HEAD -> R.string.where_head
                Check.HANDS -> R.string.where_hands
                Check.PAUSE -> R.string.where_pause
                Check.RISE -> R.string.where_rise
                Check.SUJUD_1 -> R.string.where_sujud_1
                Check.SIT -> R.string.where_sit
                Check.SUJUD_2 -> R.string.where_sujud_2
                else -> null
            }
        }
        return if (part == null) rakaa else context.getString(R.string.joined, rakaa, context.getString(part))
    }

    /** What the camera read where a part wasn't seen. */
    @StringRes
    fun read(check: Check): Int = when (check) {
        Check.TAKBIR -> R.string.read_takbir
        Check.RISE -> R.string.read_rise
        Check.SIT -> R.string.read_sit
        Check.SUJUD_1, Check.SUJUD_2 -> R.string.read_sujud
        Check.TASHAHHUD_1, Check.TASHAHHUD_2 -> R.string.read_tashahhud
        Check.SALAM -> R.string.read_salam
        else -> R.string.read_ruku
    }

    /** What whoever prayed is asked about a part that wasn't seen. */
    @StringRes
    fun ask(check: Check): Int = when (check) {
        Check.TAKBIR -> R.string.ask_takbir
        Check.RISE -> R.string.ask_rise
        Check.SIT -> R.string.ask_sit
        Check.SUJUD_1, Check.SUJUD_2 -> R.string.ask_sujud
        Check.TASHAHHUD_1, Check.TASHAHHUD_2 -> R.string.ask_tashahhud
        Check.SALAM -> R.string.ask_salam
        else -> R.string.ask_ruku
    }

    /** The two lines shown while getting into view: what to do, and why. [poised] once all is ready and the takbir is waited for. */
    fun hint(hint: Hint, poised: Boolean = false): Pair<Int, Int> = when (hint) {
        Hint.GOOD -> if (poised) R.string.hint_poised to R.string.hint_poised_more else R.string.hint_good to R.string.hint_good_more
        Hint.NOBODY -> R.string.hint_nobody to R.string.hint_nobody_more
        Hint.CUT_OFF -> R.string.hint_cut_off to R.string.hint_cut_off_more
        Hint.TOO_FAR -> R.string.hint_too_far to R.string.hint_too_far_more
        Hint.NOT_STANDING -> R.string.hint_not_standing to R.string.hint_not_standing_more
        Hint.NO_ROOM -> R.string.hint_no_room to R.string.hint_no_room_more
    }

    /**
     * What the count is going by: the body always, the lips where they are watched, and
     * the prayer mat once one has been made out. Where a mat is looked for and none has
     * been, that is said.
     */
    fun goingBy(context: Context, lips: Boolean, mat: Boolean, found: Boolean): String = context.getString(
        when {
            mat && found -> if (lips) R.string.going_body_lips_mat else R.string.going_body_mat
            mat -> if (lips) R.string.going_body_lips_no_mat else R.string.going_body_no_mat
            else -> if (lips) R.string.going_body_lips else R.string.going_body
        },
    )

    /** A position the pictures are showing that isn't believed yet, as a question. */
    @StringRes
    fun reading(posture: Posture): Int = when (posture) {
        Posture.BOWING -> R.string.reading_bowing
        Posture.PROSTRATING -> R.string.reading_prostrating
        Posture.SITTING -> R.string.reading_sitting
        else -> R.string.reading_standing
    }

    /** The two lines shown while a position is waited for in showing the four of them. */
    fun teach(step: Lesson.Step): Pair<Int, Int> = when (step) {
        Lesson.Step.STAND -> R.string.teach_stand to R.string.teach_stand_more
        Lesson.Step.BOW -> R.string.teach_bow to R.string.teach_bow_more
        Lesson.Step.PROSTRATE -> R.string.teach_prostrate to R.string.teach_prostrate_more
        Lesson.Step.SIT -> R.string.teach_sit to R.string.teach_sit_more
    }

    /** A number in the digits of the language the app is shown in. */
    fun number(context: Context, value: Int): String = String.format(locale(context), "%d", value)

    private fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    /**
     * What a prayer is called, from whose time it began in and how many rakaat it had:
     * "Maghrib", "Witr", "In Dhuhr's time". Null when its time isn't known.
     */
    fun name(context: Context, prayer: Prayer): String? {
        val named = named(Window.of(prayer.time), prayer.rakaat.size) ?: return null
        val time = when (named.window) {
            Window.FAJR -> R.string.prayer_fajr
            Window.DUHA -> R.string.prayer_duha
            Window.DHUHR -> R.string.prayer_dhuhr
            Window.ASR -> R.string.prayer_asr
            Window.MAGHRIB -> R.string.prayer_maghrib
            Window.ISHA -> R.string.prayer_isha
            Window.LAST_THIRD -> R.string.prayer_night
        }
        return when (named.kind) {
            Kind.FARD, Kind.DUHA, Kind.NIGHT -> context.getString(time)
            Kind.WITR -> context.getString(R.string.prayer_witr)
            Kind.WITHIN -> context.getString(R.string.prayer_within, context.getString(time))
        }
    }

    /** "Today, 13:02". */
    fun whenStarted(context: Context, prayer: Prayer, now: Long = System.currentTimeMillis()): String = whenAt(context, prayer.startedAt, now)

    /** The same for any moment. */
    fun whenAt(context: Context, at: Long, now: Long = System.currentTimeMillis()): String {
        val day = DateUtils.getRelativeTimeSpanString(at, now, DateUtils.DAY_IN_MILLIS).toString()
        val time = DateFormat.getTimeFormat(context).format(Date(at))
        return context.getString(R.string.`when`, day, time)
    }

    fun rakaat(context: Context, count: Int): String = context.resources.getQuantityString(R.plurals.rakaat, count, count)

    /** How long something took: "6 min 20 s", "3 min" on the minute, "45 s" under one. */
    fun length(context: Context, ms: Long): String {
        val seconds = (ms / 1000f).roundToInt()
        return when {
            seconds < 60 -> context.getString(R.string.length_s, seconds)
            seconds % 60 == 0 -> context.getString(R.string.length_min, seconds / 60)
            else -> context.getString(R.string.length_min_s, seconds / 60, seconds % 60)
        }
    }

    /** Time as a clock counts it up, "4:07", in the digits of the language the app is shown in. */
    fun clock(context: Context, ms: Long): String {
        val seconds = ms / 1000
        return String.format(locale(context), "%d:%02d", seconds / 60, seconds % 60)
    }

    /** What a prayer's time runs from and to. */
    @StringRes
    fun timed(prayer: Prayer): Int = when {
        prayer.takbir && prayer.salam -> R.string.timed_both
        prayer.takbir -> R.string.timed_no_salam
        prayer.salam -> R.string.timed_no_takbir
        else -> R.string.timed_neither
    }

    /** What a rakaa was short of in as few words as say it, for large type: "No ruku". */
    fun miss(context: Context, missed: List<Check>): String = missed.map {
        context.getString(
            when (it) {
                Check.RUKU -> R.string.miss_ruku
                Check.SIT -> R.string.miss_sit
                Check.TASHAHHUD_1 -> R.string.miss_tashahhud
                else -> R.string.miss_sujud
            },
        )
    }.reduce { all, next -> context.getString(R.string.joined, all, next) }

    fun toNote(context: Context, faults: Int): String =
        if (faults == 0) context.getString(R.string.nothing_to_note) else context.resources.getQuantityString(R.plurals.to_note, faults, faults)
}
