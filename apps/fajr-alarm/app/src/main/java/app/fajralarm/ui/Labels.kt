package app.fajralarm.ui

import android.content.Context
import android.text.BidiFormatter
import android.text.TextDirectionHeuristics
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.fajralarm.R
import app.fajralarm.core.AlarmAnchor
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.AlertSound
import app.fajralarm.core.AsrEnd
import app.fajralarm.core.EndKind
import app.fajralarm.core.AsrRule
import app.fajralarm.core.CalculationMethod
import app.fajralarm.core.DismissMission
import app.fajralarm.core.HighLatitudeRule
import app.fajralarm.core.IshaEnd
import app.fajralarm.core.LockScreenCountdown
import app.fajralarm.core.MoonPhaseName
import app.fajralarm.core.PrayerAlert
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.WidgetTheme
import app.fajralarm.data.StopReason
import java.time.DayOfWeek
import java.time.Duration
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import java.time.ZonedDateTime
import java.util.Date

// The text for every settings value, in the phone's language. The values themselves
// (in the core module and in storage) carry no text.

@get:StringRes
val AlarmAnchor.label: Int
    get() = when (this) {
        AlarmAnchor.FAJR -> R.string.anchor_fajr
        AlarmAnchor.SUNRISE -> R.string.anchor_sunrise
    }

@get:StringRes
val DismissMission.label: Int
    get() = when (this) {
        DismissMission.NONE -> R.string.mission_none
        DismissMission.MATH -> R.string.mission_sum
        DismissMission.SINK_PHOTO -> R.string.mission_sink
    }

/** The picture for a mission; none where the alarm turns off with a button. */
@get:DrawableRes
val DismissMission.icon: Int?
    get() = when (this) {
        DismissMission.NONE -> null
        DismissMission.MATH -> R.drawable.ic_mission_sum
        DismissMission.SINK_PHOTO -> R.drawable.ic_mission_sink
    }

@get:StringRes
val DismissMission.summary: Int
    get() = when (this) {
        DismissMission.NONE -> R.string.mission_none_summary
        DismissMission.MATH -> R.string.mission_sum_summary
        DismissMission.SINK_PHOTO -> R.string.mission_sink_summary
    }

@get:StringRes
val CalculationMethod.label: Int
    get() = when (this) {
        CalculationMethod.DAR_AL_FATWA_LEBANON -> R.string.method_dar_al_fatwa
        CalculationMethod.MUSLIM_WORLD_LEAGUE -> R.string.method_mwl
        CalculationMethod.ISNA -> R.string.method_isna
        CalculationMethod.EGYPTIAN -> R.string.method_egyptian
        CalculationMethod.UMM_AL_QURA -> R.string.method_umm_al_qura
        CalculationMethod.KARACHI -> R.string.method_karachi
        CalculationMethod.TEHRAN -> R.string.method_tehran
        CalculationMethod.DUBAI -> R.string.method_dubai
        CalculationMethod.GULF -> R.string.method_gulf
        CalculationMethod.KUWAIT -> R.string.method_kuwait
        CalculationMethod.QATAR -> R.string.method_qatar
        CalculationMethod.SINGAPORE -> R.string.method_singapore
        CalculationMethod.TURKEY -> R.string.method_turkey
        CalculationMethod.FRANCE_UOIF -> R.string.method_france
        CalculationMethod.CUSTOM -> R.string.method_custom
    }

@get:StringRes
val HighLatitudeRule.label: Int
    get() = when (this) {
        HighLatitudeRule.ANGLE_BASED -> R.string.high_latitude_angle
        HighLatitudeRule.ONE_SEVENTH -> R.string.high_latitude_seventh
        HighLatitudeRule.MIDDLE_OF_NIGHT -> R.string.high_latitude_middle
        HighLatitudeRule.NONE -> R.string.high_latitude_none
    }

@get:StringRes
val AsrRule.label: Int
    get() = when (this) {
        AsrRule.STANDARD -> R.string.asr_standard
        AsrRule.HANAFI -> R.string.asr_hanafi
    }

@get:StringRes
val PrayerTime.label: Int
    get() = when (this) {
        PrayerTime.FAJR -> R.string.anchor_fajr
        PrayerTime.IMSAK -> R.string.prayer_imsak
        PrayerTime.SUNRISE -> R.string.anchor_sunrise
        PrayerTime.DUHA -> R.string.prayer_duha
        PrayerTime.DHUHR -> R.string.prayer_dhuhr
        PrayerTime.ASR -> R.string.prayer_asr
        PrayerTime.MAGHRIB -> R.string.prayer_maghrib
        PrayerTime.ISHA -> R.string.prayer_isha
        PrayerTime.MIDNIGHT -> R.string.prayer_midnight
        PrayerTime.LAST_THIRD -> R.string.prayer_last_third
    }

/** The picture that goes with a time of the day. */
@get:DrawableRes
val PrayerTime.icon: Int
    get() = when (this) {
        PrayerTime.IMSAK -> R.drawable.ic_time_imsak
        PrayerTime.SUNRISE -> R.drawable.ic_time_shuruq
        PrayerTime.MIDNIGHT -> R.drawable.ic_time_midnight
        PrayerTime.FAJR -> R.drawable.ic_prayer_fajr
        PrayerTime.DUHA -> R.drawable.ic_prayer_duha
        PrayerTime.DHUHR -> R.drawable.ic_prayer_dhuhr
        PrayerTime.ASR -> R.drawable.ic_prayer_asr
        PrayerTime.MAGHRIB -> R.drawable.ic_prayer_maghrib
        PrayerTime.ISHA -> R.drawable.ic_prayer_isha
        PrayerTime.LAST_THIRD -> R.drawable.ic_prayer_qiyam
    }

/** The same picture over a wide ring of dashes at half strength, none of it drawn yet: a time that is about to start. */
@get:DrawableRes
val PrayerTime.startingIcon: Int
    get() = when (this) {
        PrayerTime.IMSAK -> R.drawable.ic_time_imsak_starting
        PrayerTime.SUNRISE -> R.drawable.ic_time_shuruq_starting
        PrayerTime.MIDNIGHT -> R.drawable.ic_time_midnight_starting
        PrayerTime.FAJR -> R.drawable.ic_prayer_fajr_starting
        PrayerTime.DUHA -> R.drawable.ic_prayer_duha_starting
        PrayerTime.DHUHR -> R.drawable.ic_prayer_dhuhr_starting
        PrayerTime.ASR -> R.drawable.ic_prayer_asr_starting
        PrayerTime.MAGHRIB -> R.drawable.ic_prayer_maghrib_starting
        PrayerTime.ISHA -> R.drawable.ic_prayer_isha_starting
        PrayerTime.LAST_THIRD -> R.drawable.ic_prayer_qiyam_starting
    }

/**
 * The same picture over a wide ring at half strength, drawn three quarters of the way round
 * with fainter dashes for the rest: a prayer whose time is about to run out. Imsak, sunrise
 * and midnight are moments with no end and keep their own icon.
 */
@get:DrawableRes
val PrayerTime.endingIcon: Int
    get() = when (this) {
        PrayerTime.IMSAK, PrayerTime.SUNRISE, PrayerTime.MIDNIGHT -> icon
        PrayerTime.FAJR -> R.drawable.ic_prayer_fajr_ending
        PrayerTime.DUHA -> R.drawable.ic_prayer_duha_ending
        PrayerTime.DHUHR -> R.drawable.ic_prayer_dhuhr_ending
        PrayerTime.ASR -> R.drawable.ic_prayer_asr_ending
        PrayerTime.MAGHRIB -> R.drawable.ic_prayer_maghrib_ending
        PrayerTime.ISHA -> R.drawable.ic_prayer_isha_ending
        PrayerTime.LAST_THIRD -> R.drawable.ic_prayer_qiyam_ending
    }

@get:StringRes
val MoonPhaseName.label: Int
    get() = when (this) {
        MoonPhaseName.NEW -> R.string.moon_new
        MoonPhaseName.WAXING_CRESCENT -> R.string.moon_waxing_crescent
        MoonPhaseName.FIRST_QUARTER -> R.string.moon_first_quarter
        MoonPhaseName.WAXING_GIBBOUS -> R.string.moon_waxing_gibbous
        MoonPhaseName.FULL -> R.string.moon_full
        MoonPhaseName.WANING_GIBBOUS -> R.string.moon_waning_gibbous
        MoonPhaseName.LAST_QUARTER -> R.string.moon_last_quarter
        MoonPhaseName.WANING_CRESCENT -> R.string.moon_waning_crescent
    }

@get:StringRes
val AsrEnd.label: Int
    get() = when (this) {
        AsrEnd.MAGHRIB -> R.string.asr_end_maghrib
        AsrEnd.SHADOW_TWICE -> R.string.asr_end_shadow_twice
        AsrEnd.SUN_YELLOWS_PREFERRED -> R.string.asr_end_sun_yellows_preferred
        AsrEnd.SUN_YELLOWS -> R.string.asr_end_sun_yellows
    }

@get:StringRes
val IshaEnd.label: Int
    get() = when (this) {
        IshaEnd.FAJR -> R.string.isha_end_fajr
        IshaEnd.FIRST_THIRD -> R.string.isha_end_first_third
        IshaEnd.FIRST_THIRD_RECOMMENDED -> R.string.isha_end_first_third_recommended
        IshaEnd.MIDNIGHT_PREFERRED -> R.string.isha_end_midnight_preferred
        IshaEnd.MIDNIGHT -> R.string.isha_end_midnight
        IshaEnd.MIDNIGHT_END -> R.string.isha_end_midnight_end
    }

// How the moment a prayer is counted down to is put into words, by what kind of end it is:
// the end of its time, of its preferred or recommended time, or the start of its disliked time.

/** Before a countdown: "Asr ends in", "Asr's preferred time ends in". %1$s the prayer. */
@get:StringRes
val EndKind.countdown: Int
    get() = when (this) {
        EndKind.TIME -> R.string.now_ends_in
        EndKind.PREFERRED -> R.string.now_preferred_ends_in
        EndKind.RECOMMENDED -> R.string.now_recommended_ends_in
        EndKind.DISLIKED -> R.string.now_disliked_starts_in
    }

/** The same in a word or two, under the prayer's name in a widget one row high: "preferred time". */
@get:StringRes
val EndKind.shortLeft: Int
    get() = when (this) {
        EndKind.TIME -> R.string.strip_time
        EndKind.PREFERRED -> R.string.strip_preferred
        EndKind.RECOMMENDED -> R.string.strip_recommended
        EndKind.DISLIKED -> R.string.strip_disliked
    }

/** Without a countdown: "Asr until 4:31 PM". %1$s the prayer, %2$s the clock time. */
@get:StringRes
val EndKind.plain: Int
    get() = when (this) {
        EndKind.TIME -> R.string.now_until
        EndKind.PREFERRED -> R.string.now_preferred_until
        EndKind.RECOMMENDED -> R.string.now_recommended_until
        EndKind.DISLIKED -> R.string.now_disliked_from
    }

/** The title of the reminder before it: "Asr ends at 4:31 PM". %1$s the prayer, %2$s the clock time. */
@get:StringRes
val EndKind.reminder: Int
    get() = when (this) {
        EndKind.TIME -> R.string.remind_ending_title
        EndKind.PREFERRED -> R.string.remind_preferred_ending_title
        EndKind.RECOMMENDED -> R.string.remind_recommended_ending_title
        EndKind.DISLIKED -> R.string.remind_disliked_title
    }

/** Over the list, under the current prayer's name: "2 h left". %1$s how long. */
@get:StringRes
val EndKind.timeLeft: Int
    get() = when (this) {
        EndKind.TIME -> R.string.left_time
        EndKind.PREFERRED -> R.string.left_preferred
        EndKind.RECOMMENDED -> R.string.left_recommended
        EndKind.DISLIKED -> R.string.left_disliked
    }

/** In the list, under a prayer's start: "until 4:31 PM". %1$s the clock time. */
@get:StringRes
val EndKind.untilTime: Int
    get() = when (this) {
        EndKind.TIME -> R.string.until_time
        EndKind.PREFERRED -> R.string.until_time_preferred
        EndKind.RECOMMENDED -> R.string.until_time_recommended
        EndKind.DISLIKED -> R.string.until_time_disliked
    }

/** In a bell's menu: "15 minutes before it ends". %1$s how long. */
@get:StringRes
val EndKind.whenEnding: Int
    get() = when (this) {
        EndKind.TIME -> R.string.alert_when_ending
        EndKind.PREFERRED -> R.string.alert_when_preferred_ending
        EndKind.RECOMMENDED -> R.string.alert_when_recommended_ending
        EndKind.DISLIKED -> R.string.alert_when_disliked
    }

@get:StringRes
val LockScreenCountdown.label: Int
    get() = when (this) {
        LockScreenCountdown.OFF -> R.string.lock_notice_off
        LockScreenCountdown.ALWAYS -> R.string.lock_notice_always
        LockScreenCountdown.ENDING -> R.string.lock_notice_ending
    }

/** The picture for what the phone does at a time: nothing when [this] is null. */
@get:DrawableRes
val PrayerAlert?.soundIcon: Int
    get() = when (this?.sound) {
        null -> R.drawable.ic_alert_off
        AlertSound.SOUND -> R.drawable.ic_alert_sound
        AlertSound.VIBRATE -> R.drawable.ic_alert_vibrate
        AlertSound.SILENT -> R.drawable.ic_alert_silent
    }

@get:StringRes
val AlertSound.label: Int
    get() = when (this) {
        AlertSound.SOUND -> R.string.alert_sound_sound
        AlertSound.VIBRATE -> R.string.alert_sound_vibrate
        AlertSound.SILENT -> R.string.alert_sound_silent
    }

/** The same in a word, where three of them stand side by side. */
@get:StringRes
val AlertSound.shortLabel: Int
    get() = if (this == AlertSound.VIBRATE) R.string.alert_sound_vibrate_short else label

@get:StringRes
val WidgetTheme.label: Int
    get() = when (this) {
        WidgetTheme.NIGHT -> R.string.widget_theme_night
        WidgetTheme.BLACK -> R.string.widget_theme_black
        WidgetTheme.LIGHT -> R.string.widget_theme_light
        WidgetTheme.GLASS -> R.string.widget_theme_glass
        WidgetTheme.FROST -> R.string.widget_theme_frost
        WidgetTheme.COBALT -> R.string.widget_theme_cobalt
        WidgetTheme.EMERALD -> R.string.widget_theme_emerald
        WidgetTheme.SYSTEM -> R.string.widget_theme_system
        WidgetTheme.CUSTOM -> R.string.widget_theme_custom
    }

/**
 * The name of a time on its own day: Dhuhr is Jumu'ah on a Friday. Settings that hold
 * for every day keep calling it Dhuhr.
 */
@get:StringRes
val PrayerMoment.label: Int
    get() = if (isJumuah) R.string.prayer_jumuah else prayer.label

/** The same where there is little room, as in a widget. */
@get:StringRes
val PrayerMoment.shortLabel: Int
    get() = if (isJumuah) R.string.prayer_jumuah else prayer.shortLabel

private val PrayerMoment.isJumuah: Boolean
    get() = prayer == PrayerTime.DHUHR && at.dayOfWeek == DayOfWeek.FRIDAY

/** The name where there is little room, as in a widget. */
@get:StringRes
val PrayerTime.shortLabel: Int
    get() = if (this == PrayerTime.LAST_THIRD) R.string.prayer_last_third_short else label

/** What the notification says when this time arrives. */
@get:StringRes
val PrayerTime.alertText: Int
    get() = when (this) {
        PrayerTime.IMSAK -> R.string.alert_imsak
        PrayerTime.SUNRISE -> R.string.alert_sunrise
        PrayerTime.DUHA -> R.string.alert_duha
        PrayerTime.MIDNIGHT -> R.string.alert_midnight
        PrayerTime.LAST_THIRD -> R.string.alert_last_third
        else -> R.string.alert_pray
    }

/** A clock time the way the phone shows times, e.g. "4:31 PM" or "16:31". */
fun ZonedDateTime.clockTime(context: Context): String =
    android.text.format.DateFormat.getTimeFormat(context).format(Date.from(toInstant()))

/** A clock time without AM or PM, e.g. "4:31", for where several of them have to fit side by side. */
fun ZonedDateTime.shortClockTime(context: Context): String {
    val locale = java.util.Locale.getDefault()
    val pattern = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    return format(java.time.format.DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(java.time.format.DecimalStyle.of(locale)))
}

/** e.g. "1 h 12 min", "12 min". Rounded up, so it never says 0 min before the time has come. */
fun Duration.describe(context: Context): String {
    val minutes = (seconds + 59) / 60
    return if (minutes >= 60) {
        context.getString(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
    } else {
        context.getString(R.string.duration_minutes, minutes)
    }
}

/** The whole "Last alarm" sentence for an alarm that stopped this way. */
@get:StringRes
val StopReason.sentence: Int
    get() = when (this) {
        StopReason.SINK -> R.string.last_sink
        StopReason.SUM -> R.string.last_sum
        StopReason.BUTTON -> R.string.last_button
        StopReason.NOTIFICATION -> R.string.last_notification
        StopReason.SNOOZED -> R.string.last_snoozed
        StopReason.TIMED_OUT_SNOOZED -> R.string.last_timed_out_snoozed
        StopReason.TIMED_OUT -> R.string.last_timed_out
        StopReason.STOPPED_BY_ANDROID -> R.string.last_stopped_by_android
    }

/** e.g. "15 min before Fajr", "At Sunrise". */
fun AlarmSettings.describeOffset(context: Context): String {
    val name = context.getString(anchor.label)
    return when {
        offsetMinutes == 0 -> context.getString(R.string.offset_at, name)
        offsetMinutes < 0 ->
            context.resources.getQuantityString(R.plurals.offset_before, -offsetMinutes, -offsetMinutes, name)
        else -> context.resources.getQuantityString(R.plurals.offset_after, offsetMinutes, offsetMinutes, name)
    }
}

/** The days the alarm rings on, in a few words: "Every day", "No days", or their short names in the week's own order. */
fun AlarmSettings.describeDays(context: Context): String = when {
    days.size == 7 -> context.getString(R.string.days_every)
    days.isEmpty() -> context.getString(R.string.days_none)
    else -> {
        val locale = Locale.getDefault()
        val first = WeekFields.of(locale).firstDayOfWeek
        (0L until 7L).map { first.plus(it) }.filter { it in days }
            .joinToString(context.getString(R.string.list_separator)) { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}

/**
 * Where the alarm is set for, e.g. "Current location". The label is stored as the
 * English text older versions saved, so it is matched here rather than shown as it is.
 */
fun AlarmSettings.locationName(context: Context): String = context.getString(
    when (locationLabel) {
        LOCATION_CURRENT -> R.string.location_current
        LOCATION_MANUAL -> R.string.location_manual
        else -> R.string.location_saved
    },
)

const val LOCATION_CURRENT = "Current location"
const val LOCATION_MANUAL = "Manual"

/**
 * Keeps left-to-right text, such as coordinates or a signed number, in one piece and
 * in its own order when it sits inside right-to-left text. Does nothing in English.
 */
fun String.leftToRight(): String = BidiFormatter.getInstance().unicodeWrap(this, TextDirectionHeuristics.LTR)
