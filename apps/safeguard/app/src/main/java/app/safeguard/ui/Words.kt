package app.safeguard.ui

import android.content.Context
import app.safeguard.R
import app.safeguard.core.Book
import app.safeguard.core.Change
import app.safeguard.core.Hours
import app.safeguard.core.Listed
import app.safeguard.core.Rules
import app.safeguard.core.Why
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** Times, days, waits and reasons put into words, in the app's language. */
object Words {

    private fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    /** A length of time given in hours: "6 hours", or "2 days" when it comes to whole days. */
    fun period(context: Context, hours: Int): String =
        if (hours % 24 == 0) {
            context.resources.getQuantityString(R.plurals.days, hours / 24, hours / 24)
        } else {
            context.resources.getQuantityString(R.plurals.hours, hours, hours)
        }

    /** How long blocking an entry for good warms up, in words: "72 hours". */
    fun warmUp(context: Context): String = context.resources.getQuantityString(R.plurals.hours, Book.WARM_UP_HOURS, Book.WARM_UP_HOURS)

    /** What is left of a wait: "23 h 12 min". */
    fun left(context: Context, millis: Long): String {
        val minutes = (millis + 59_999) / 60_000
        return when {
            // Over, and held by the working hours.
            millis <= 0 -> context.getString(R.string.left_held)
            millis < 60_000 -> context.getString(R.string.left_soon)
            minutes < 60 -> context.getString(R.string.left_m, minutes)
            else -> context.getString(R.string.left_hm, minutes / 60, minutes % 60)
        }
    }

    /** A time of day given in minutes from midnight, as the phone writes times. */
    fun time(context: Context, minute: Int): String =
        LocalTime.of(minute / 60 % 24, minute % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale(context)))

    fun day(context: Context, day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, locale(context))

    /** A day in full, and in a letter: the letter is what fits when the week stands on one row. */
    fun dayName(context: Context, day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, locale(context))

    fun initial(context: Context, day: DayOfWeek): String = day.getDisplayName(TextStyle.NARROW, locale(context))

    /** A length of time given in hours, as short as it goes: "6 h", "2 d". */
    fun stop(context: Context, hours: Int): String =
        if (hours % 24 == 0) context.getString(R.string.stop_days, hours / 24) else context.getString(R.string.stop_hours, hours)

    /** A moment something opens again: the time, and the day too when that isn't today. */
    fun at(context: Context, until: LocalDateTime): String {
        val time = time(context, until.hour * 60 + until.minute)
        return if (until.toLocalDate() == LocalDate.now()) time else "${dayName(context, until.dayOfWeek)} $time"
    }

    /** "every day", "Mon–Fri" for a run of days, or the days one by one. */
    fun days(context: Context, days: Set<DayOfWeek>): String {
        val sorted = days.sorted()
        return when {
            sorted.size == 7 -> context.getString(R.string.every_day)
            sorted.size >= 3 && sorted.last().value - sorted.first().value == sorted.size - 1 ->
                day(context, sorted.first()) + "–" + day(context, sorted.last())
            else -> sorted.joinToString(context.getString(R.string.comma)) { day(context, it) }
        }
    }

    /** Hours of the week, in a line: "Mon–Fri, 9:00 AM to 5:00 PM". */
    fun span(context: Context, hours: Hours): String =
        if (hours.from == hours.to) {
            context.getString(R.string.work_all_day, days(context, hours.days))
        } else {
            context.getString(R.string.work_span, days(context, hours.days), time(context, hours.from), time(context, hours.to))
        }

    fun hours(context: Context, hours: Hours?): String = when {
        hours == null || hours.days.isEmpty() -> context.getString(R.string.limit_no_hours)
        hours.from == hours.to -> context.getString(R.string.limit_hours_all_day, days(context, hours.days))
        else -> context.getString(R.string.limit_hours, days(context, hours.days), time(context, hours.from), time(context, hours.to))
    }

    /** A waiting change, as a line in the list of them. [hidden], it doesn't name what is blocked. */
    fun change(context: Context, change: Change, rules: Rules, hidden: Boolean = false): String = when (change) {
        Change.Unlock -> context.getString(R.string.change_unlock)
        is Change.Drop ->
            if (hidden) {
                context.getString(
                    when (change.list) {
                        Listed.SITE -> R.string.change_drop_a_site
                        Listed.KEYWORD -> R.string.change_drop_a_keyword
                        Listed.APP -> R.string.change_drop_an_app
                    },
                )
            } else {
                context.getString(
                    when (change.list) {
                        Listed.SITE -> R.string.change_drop_site
                        Listed.KEYWORD -> R.string.change_drop_keyword
                        Listed.APP -> R.string.change_drop_app
                    },
                    change.value,
                )
            }
        is Change.Forever ->
            if (hidden) {
                context.getString(
                    when (change.list) {
                        Listed.SITE -> R.string.change_forever_a_site
                        Listed.KEYWORD -> R.string.change_forever_a_keyword
                        Listed.APP -> R.string.change_forever_an_app
                    },
                )
            } else {
                context.getString(
                    when (change.list) {
                        Listed.SITE -> R.string.change_forever_site
                        Listed.KEYWORD -> R.string.change_forever_keyword
                        Listed.APP -> R.string.change_forever_app
                    },
                    change.value,
                )
            }
        is Change.DropLimit ->
            context.getString(R.string.change_drop_limit, rules.limits.firstOrNull { it.id == change.id }?.name ?: change.id)
        is Change.PutLimit -> context.getString(R.string.change_put_limit, change.limit.name)
        is Change.Wait -> context.getString(R.string.change_wait, period(context, change.hours))
        is Change.Feed -> change.swipes?.let { context.getString(R.string.change_feed, it) } ?: context.getString(R.string.change_feed_off)
        is Change.Work -> change.hours?.let { context.getString(R.string.change_work, span(context, it)) } ?: context.getString(R.string.change_work_off)
        // Switching it on never waits.
        is Change.Safe -> if (change.on) "" else context.getString(R.string.change_safe_off)
        // These never wait.
        is Change.Add, Change.Lock -> ""
    }

    /** Why something was closed, for the screen that comes up over it. */
    fun why(context: Context, why: Why): String = when (why) {
        is Why.Hours -> {
            val until = why.until
            if (until == null) {
                context.getString(R.string.why_hours_always, why.name)
            } else {
                context.getString(R.string.why_hours, why.name, at(context, until))
            }
        }
        is Why.Spent -> context.getString(R.string.why_spent, why.name, why.minutes)
        is Why.Never -> context.getString(R.string.why_never, why.name)
        is Why.Site -> context.getString(R.string.why_site, why.site)
        is Why.Keyword -> context.getString(R.string.why_keyword, why.word)
        Why.Guarded -> context.getString(R.string.why_guarded)
        Why.SafeSearch -> context.getString(R.string.why_safe)
        is Why.Feed -> if (why.limit > 0) context.getString(R.string.why_feed, why.limit) else context.getString(R.string.why_feed_none)
    }

    /**
     * What the screen over a closed app or page says largest, when what was closed opens
     * again by itself: a line to lead in, then the time, or "Tomorrow". Null for what
     * doesn't open again by waiting: a blocked app, website or word.
     */
    fun opens(context: Context, why: Why): Pair<String, String>? = when (why) {
        is Why.Hours -> why.until?.let { until ->
            val today = until.toLocalDate() == LocalDate.now()
            val lead = if (today) context.getString(R.string.opens_at, why.name) else context.getString(R.string.opens_on, why.name, dayName(context, until.dayOfWeek))
            lead to time(context, until.hour * 60 + until.minute)
        }
        is Why.Spent -> context.getString(R.string.opens_again, why.name) to context.getString(R.string.tomorrow)
        is Why.Feed -> if (why.limit > 0) context.getString(R.string.opens_scrolling) to context.getString(R.string.tomorrow) else null
        else -> null
    }

    /** What that screen says under the time, when the time doesn't say it all. */
    fun opensNote(context: Context, why: Why): String? = when (why) {
        is Why.Spent -> context.getString(R.string.why_spent_short, why.minutes)
        is Why.Feed -> if (why.limit > 0) context.getString(R.string.feed_block_note) else null
        else -> null
    }
}
