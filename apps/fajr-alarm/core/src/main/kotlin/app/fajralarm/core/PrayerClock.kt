package app.fajralarm.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Where a moment falls among the prayers. */
data class PrayerNow(
    /**
     * The prayer whose time it is and when it started. Null when none is: between sunrise
     * and Dhuhr, and after the end chosen in the settings for Asr or Isha has passed.
     */
    val current: PrayerMoment?,
    /** When [current]'s time runs out, as chosen in the settings; null with no current prayer. */
    val currentEnds: ZonedDateTime?,
    /** The next of the five prayers. */
    val next: PrayerMoment,
    /** The next time of any kind, the optional ones included. */
    val nextEvent: PrayerMoment,
    /** The day [nextEvent] belongs to: the one to list. */
    val day: DailyTimes,
    /**
     * When the time of each of [day]'s prayers is shown as running out, the voluntary
     * ones included: for Asr and Isha that is the end chosen in the settings. Imsak,
     * sunrise and midnight have none.
     */
    val dayEnds: Map<PrayerTime, ZonedDateTime>,
    /** Every time still to come over the next two days or so, [nextEvent] first. */
    val upcoming: List<PrayerMoment>,
    /** The calendar day whose Hijri date is in force: the Islamic day starts at Maghrib, so from then on it is tomorrow's. */
    val hijriDay: LocalDate,
    /** Every time from yesterday's to those two days ahead, in order, each with when it runs out if it does. */
    val spans: List<PrayerSpan> = emptyList(),
    /** The moment all of this is true of. */
    val asOf: ZonedDateTime? = null,
) {
    /** When what is shown next goes out of date: at [nextEvent], or sooner if the countdown runs out first. */
    val nextChange: ZonedDateTime
        get() = currentEnds?.takeIf { it.isBefore(nextEvent.at) } ?: nextEvent.at

    /**
     * What the end shown for [moment] is: the end of its time, or, for a point chosen in
     * the settings inside Asr's or Isha's time, what that choice says it is. What is said
     * about the end goes by this, so that the end of a preferred time isn't called the
     * prayer's end.
     */
    fun endKind(moment: PrayerMoment?): EndKind =
        spans.firstOrNull { it.moment == moment }?.kind ?: EndKind.TIME

    /**
     * The prayer whose time [moment] is in, with where that time starts and where it is
     * over: what a prayer said then is to be called. A point chosen inside Asr's or Isha's
     * time doesn't end it here unless the choice is the end of the time itself, since a
     * prayer said after the preferred time is still that prayer. Where an obligatory
     * prayer's time and a voluntary one's both hold the moment (Isha running to Fajr, and
     * the last third of the night), the obligatory one is given. Null where no prayer's
     * time holds it: from sunrise to Duha, the minutes between Duha's end and Dhuhr, and
     * after Isha where the settings end its time at midnight. Good for moments within a
     * day or so of [asOf].
     */
    fun windowAt(moment: ZonedDateTime): PrayerWindow? {
        val holding = spans.indices.mapNotNull { i ->
            val span = spans[i]
            val prayer = span.moment.prayer
            val over = if (prayer.obligatory && span.kind != EndKind.TIME) {
                spans.drop(i + 1).firstOrNull { it.moment.prayer.obligatory }?.moment?.at
            } else {
                span.ends
            }
            over?.takeIf { prayer.hasEnd }?.let { PrayerWindow(prayer, span.moment.at, it) }
        }.filter { !moment.isBefore(it.start) && moment.isBefore(it.end) }
        return holding.firstOrNull { it.prayer.obligatory } ?: holding.firstOrNull()
    }
}

/** A prayer's time: from [start] up to, and not including, [end]. */
data class PrayerWindow(val prayer: PrayerTime, val start: ZonedDateTime, val end: ZonedDateTime)

/**
 * A time of the day and, for a prayer, when its time runs out as the settings have it,
 * with what [kind] of end that is.
 */
data class PrayerSpan(val moment: PrayerMoment, val ends: ZonedDateTime?, val kind: EndKind = EndKind.TIME)

object PrayerClock {

    /** Duha's time stops this long before Dhuhr, clear of the moment the sun is at its highest. */
    const val DUHA_BEFORE_DHUHR_MINUTES = 10L

    /** The sun is taken to turn yellow this long before it sets. */
    const val ASR_YELLOW_BEFORE_SUNSET_MINUTES = 20L

    /**
     * Fajr's time ends at sunrise and Isha's at the next Fajr; every other prayer's
     * ends when the next one starts. Asr and Isha can end earlier, at a point a school
     * sets within their time ([PrayerCalcParams.asrEnd], [PrayerCalcParams.ishaEnd]):
     * from then until the next prayer starts none is current. Of the voluntary
     * ones, Duha's ends shortly before Dhuhr and the night prayer's at Fajr. Null with
     * no times to go by (polar day or night).
     */
    fun at(now: ZonedDateTime, params: PrayerCalcParams, zone: ZoneId = now.zone): PrayerNow? {
        val today = now.withZoneSameInstant(zone).toLocalDate()
        val timeline = (-1..2L)
            .map { PrayerTimeCalculator.compute(today.plusDays(it), zone, params) }
            .flatMap { day -> day.moments().map { it to day } }
            .sortedBy { it.first.at }

        val (nextEvent, day) = timeline.firstOrNull { it.first.at.isAfter(now) } ?: return null
        val next = timeline.firstOrNull { it.first.prayer.obligatory && it.first.at.isAfter(now) }?.first ?: return null

        fun firstAfter(started: PrayerMoment, ends: (PrayerTime) -> Boolean): ZonedDateTime? =
            timeline.firstOrNull { (m, _) -> m.at.isAfter(started.at) && ends(m.prayer) }?.first?.at

        /** When the time of a prayer that [started] is over. */
        fun endOf(started: PrayerMoment): ZonedDateTime? = when (started.prayer) {
            PrayerTime.FAJR -> firstAfter(started) { it == PrayerTime.SUNRISE }
            PrayerTime.DUHA -> firstAfter(started) { it == PrayerTime.DHUHR }
                ?.minusMinutes(DUHA_BEFORE_DHUHR_MINUTES)?.takeIf { it.isAfter(started.at) }
            PrayerTime.LAST_THIRD -> firstAfter(started) { it == PrayerTime.FAJR }
            PrayerTime.IMSAK, PrayerTime.SUNRISE, PrayerTime.MIDNIGHT -> null
            else -> firstAfter(started) { it.obligatory }
        }

        /** The end chosen in the settings for Asr or Isha, where that falls inside the prayer's time, and what kind of end the choice says it is. */
        fun chosenEndOf(started: PrayerMoment, itsDay: DailyTimes): Pair<ZonedDateTime, EndKind>? {
            val end = endOf(started) ?: return null
            val (chosen, kind) = when (started.prayer) {
                PrayerTime.ASR -> when (params.asrEnd) {
                    AsrEnd.MAGHRIB -> null
                    AsrEnd.SHADOW_TWICE -> itsDay.asrShadowTwice
                    AsrEnd.SUN_YELLOWS, AsrEnd.SUN_YELLOWS_PREFERRED ->
                        itsDay.sunset?.minusMinutes(ASR_YELLOW_BEFORE_SUNSET_MINUTES)
                } to params.asrEnd.kind
                PrayerTime.ISHA -> when (params.ishaEnd) {
                    IshaEnd.FAJR -> null
                    IshaEnd.MIDNIGHT, IshaEnd.MIDNIGHT_PREFERRED, IshaEnd.MIDNIGHT_END -> itsDay.midnight
                    IshaEnd.FIRST_THIRD, IshaEnd.FIRST_THIRD_RECOMMENDED -> itsDay.firstThird
                } to params.ishaEnd.kind
                else -> return null
            }
            return chosen?.takeIf { it.isAfter(started.at) && it.isBefore(end) }?.let { it to kind }
        }

        /** When its time runs out here: at the end chosen in the settings where there is one, else when the time itself is over. */
        fun shownEndOf(started: PrayerMoment, itsDay: DailyTimes): ZonedDateTime? =
            chosenEndOf(started, itsDay)?.first ?: endOf(started)

        val started = timeline.lastOrNull { it.first.prayer.obligatory && !it.first.at.isAfter(now) }
        val ends = started?.let { shownEndOf(it.first, it.second) }
        val current = started?.first?.takeIf { ends != null && ends.isAfter(now) }
        val currentEnds = ends.takeIf { current != null }
        val dayEnds = day.moments().mapNotNull { m -> shownEndOf(m, day)?.let { m.prayer to it } }.toMap()
        val upcoming = timeline.map { it.first }.filter { it.at.isAfter(now) }
        val maghribToday = timeline.firstOrNull { (m, itsDay) -> itsDay.date == today && m.prayer == PrayerTime.MAGHRIB }?.first?.at
        val hijriDay = if (maghribToday != null && !now.isBefore(maghribToday)) today.plusDays(1) else today
        val spans = timeline.map { (m, itsDay) ->
            PrayerSpan(m, shownEndOf(m, itsDay), chosenEndOf(m, itsDay)?.second ?: EndKind.TIME)
        }
        return PrayerNow(current, currentEnds, next, nextEvent, day, dayEnds, upcoming, hijriDay, spans, now)
    }

    /** The prayer whose time [moment] is in, as [PrayerNow.windowAt] has it; null where none is, or with no times to go by. */
    fun windowAt(moment: ZonedDateTime, params: PrayerCalcParams, zone: ZoneId = moment.zone): PrayerWindow? =
        at(moment, params, zone)?.windowAt(moment)
}
