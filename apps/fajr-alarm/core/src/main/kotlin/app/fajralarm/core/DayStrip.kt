package app.fajralarm.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** How a time of the day is drawn on the day's strip. */
enum class StripShape {
    /** A filled length, as long as the prayer's time. */
    LENGTH,

    /** A length in outline: Duha, a voluntary prayer in the morning, when no obligatory prayer's time is on. */
    OUTLINE,

    /** A line inside the night: its last third, which is within Isha's time. */
    INNER,

    /** A mark across the strip, for a time that is a moment and has no length: Imsak, sunrise, midnight. */
    MARK,
}

/** How [this] time is drawn on the strip. */
val PrayerTime.stripShape: StripShape
    get() = when (this) {
        PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA -> StripShape.LENGTH
        PrayerTime.DUHA -> StripShape.OUTLINE
        PrayerTime.LAST_THIRD -> StripShape.INNER
        PrayerTime.IMSAK, PrayerTime.SUNRISE, PrayerTime.MIDNIGHT -> StripShape.MARK
    }

/**
 * A prayer's time on the strip, [from] one minute of the day [to] another. [chosen] is the
 * point inside it that the settings count down to, where there is one: at [from] when the
 * whole of the piece comes after that point. A time that started the day before, or runs
 * on into the next, is cut at midnight: [starts] and [ends] say whether its own start and
 * end are in this day.
 */
data class StripPiece(
    val prayer: PrayerTime,
    val from: Float,
    val to: Float,
    val chosen: Float?,
    val shape: StripShape,
    val starts: Boolean,
    val ends: Boolean,
)

/** A time that is a moment, [at] a minute of the day. */
data class StripMark(val prayer: PrayerTime, val at: Float)

/** A stretch of the day between two of its minutes. */
data class StripSpan(val from: Float, val to: Float)

/**
 * A clock time to write under the strip, [at] a minute of the day: the time that [starts]
 * then, where one does, whether that is a moment and not a length ([mark]), and whether it
 * is what the countdown runs to.
 */
data class StripTime(val at: Float, val starts: PrayerTime?, val mark: Boolean, val counted: Boolean)

/**
 * One calendar day as a strip, from midnight to midnight, every hour as wide as the next:
 * the times chosen to be on it, each where it is on the clock. The night before Fajr is
 * the evening before's Isha, and the evening's Isha runs off the end towards tomorrow's
 * Fajr. [morning] is the stretch from sunrise to Dhuhr when no prayer's time is on, where
 * Duha isn't there to be drawn in it.
 */
data class DayStrip(
    val date: LocalDate,
    val pieces: List<StripPiece>,
    val marks: List<StripMark>,
    val morning: StripSpan?,
) {
    /** Where [moment] is on this day's clock, in minutes after its midnight; it can be off either end. */
    fun minutes(moment: ZonedDateTime): Float = minutes(date, moment)

    /** The filled length that holds the minute [at], where one does. */
    fun lengthAt(at: Float): StripPiece? =
        pieces.firstOrNull { it.shape == StripShape.LENGTH && at >= it.from && at < it.to }

    /**
     * The clock times to write under the strip, in the order they come: when each time on
     * it starts, and the moment the countdown runs to ([counted], a minute of the day),
     * which is marked. That is one of the starts unless it is the end of a time, or a
     * point chosen inside one. A moment off the day isn't on its strip.
     */
    fun times(counted: Float?): List<StripTime> {
        fun same(a: Float, b: Float?) = b != null && abs(a - b) < 0.02f
        val starts = pieces.filter { it.starts }.map { StripTime(it.from, it.prayer, mark = false, counted = same(it.from, counted)) } +
            marks.map { StripTime(it.at, it.prayer, mark = true, counted = same(it.at, counted)) }
        val other = counted
            ?.takeIf { it >= 0f && it <= DAY && starts.none { time -> time.counted } }
            ?.let { StripTime(it, starts = null, mark = false, counted = true) }
        return (starts + listOfNotNull(other)).sortedBy { it.at }
    }

    companion object {
        /** The minutes in a day. */
        const val DAY = 1440f

        /** The times on the strip until others are chosen: the five prayers. */
        val DEFAULT_TIMES: Set<PrayerTime> = PrayerTime.values().filter { it.obligatory }.toSet()

        /** Where [moment] is on the clock of [date], in minutes after its midnight, by the clock on the wall. */
        fun minutes(date: LocalDate, moment: ZonedDateTime): Float =
            ChronoUnit.DAYS.between(date, moment.toLocalDate()) * DAY + (moment.toLocalTime().toNanoOfDay() / 60e9).toFloat()

        /**
         * The strip of the day [now] is in, with the times in [shown] on it; null on a day
         * that has no times, as in a polar summer or winter.
         */
        fun at(now: ZonedDateTime, params: PrayerCalcParams, shown: Set<PrayerTime>, zone: ZoneId = now.zone): DayStrip? {
            val date = now.withZoneSameInstant(zone).toLocalDate()
            val day = YearBand.day(date, zone, params) ?: return null
            return of(day, YearBand.day(date.minusDays(1), zone, params), YearBand.day(date.plusDays(1), zone, params), shown)
        }

        /**
         * The strip of [day] with the times in [shown] on it. What is left of the night at
         * its start comes from the day [before], and Isha runs to the Fajr of the day
         * [after]; without one of them the day's own times stand in, which are a minute or
         * so out.
         */
        fun of(day: YearDay, before: YearDay?, after: YearDay?, shown: Set<PrayerTime>): DayStrip {
            val pieces = mutableListOf<StripPiece>()
            val marks = mutableListOf<StripMark>()
            fun piece(prayer: PrayerTime, from: Float?, to: Float?, chosen: Float? = null) {
                if (prayer !in shown || from == null || to == null) return
                val start = max(from, 0f)
                val end = min(to, DAY)
                if (end <= start) return
                pieces += StripPiece(
                    prayer, start, end,
                    chosen = chosen?.takeIf { it < end }?.coerceAtLeast(start),
                    shape = prayer.stripShape, starts = from >= 0f, ends = to <= DAY,
                )
            }
            fun mark(prayer: PrayerTime, at: Float?) {
                if (prayer in shown && at != null && at >= 0f && at < DAY) marks += StripMark(prayer, at)
            }
            /** The times of [of], which is [shift] minutes from this day, with the Fajr after it at [nextFajr]. */
            fun lay(of: YearDay, shift: Float, nextFajr: Float) {
                piece(PrayerTime.FAJR, of.fajr + shift, of.sunrise + shift)
                piece(PrayerTime.DUHA, of.duha?.plus(shift), of.duhaEnd?.plus(shift))
                piece(PrayerTime.DHUHR, of.dhuhr + shift, of.asr + shift)
                piece(PrayerTime.ASR, of.asr + shift, of.maghrib + shift, of.asrChosen?.plus(shift))
                piece(PrayerTime.MAGHRIB, of.maghrib + shift, of.isha + shift)
                piece(PrayerTime.ISHA, of.isha + shift, nextFajr, of.ishaChosen?.plus(shift))
                piece(PrayerTime.LAST_THIRD, of.lastThird?.plus(shift), nextFajr)
                mark(PrayerTime.IMSAK, of.imsak?.plus(shift))
                mark(PrayerTime.SUNRISE, of.sunrise + shift)
                mark(PrayerTime.MIDNIGHT, of.midnight?.plus(shift))
            }
            lay(before ?: day, -DAY, day.fajr)
            lay(day, 0f, (after ?: day).fajr + DAY)
            return DayStrip(
                day.date, pieces.sortedBy { it.from }, marks.sortedBy { it.at },
                morning = StripSpan(day.sunrise, day.dhuhr).takeIf { PrayerTime.DUHA !in shown && it.to > it.from },
            )
        }
    }
}

/**
 * Sets things out along a strip in rows, each at its own place on it: none is moved along
 * to make room for another, so where a thing stands is where its time is.
 */
object StripRows {

    /** Where a thing went: which [row], counted from the one nearest the strip, and where it starts along it. */
    data class Place(val row: Int, val start: Float)

    /**
     * Where each of a set of things goes along a strip [width] wide, or null for one that
     * is left out. Thing i wants to start at [wanted] i and is [widths] i wide. It is put
     * in the first of [rows] rows where it stands [gap] clear of what is already there, and
     * left out if it is clear in none. The things are taken in the order of their [rank],
     * the lowest first, so one that matters more has its place before one that matters
     * less; within a rank, in the order they come along the strip. A thing is moved only
     * to keep it inside the strip at its ends.
     */
    fun place(width: Float, wanted: List<Float>, widths: List<Float>, rank: List<Int>, rows: Int, gap: Float): List<Place?> {
        val placed = arrayOfNulls<Place>(wanted.size)
        val taken = List(rows) { mutableListOf<StripSpan>() }
        wanted.indices.sortedWith(compareBy({ rank[it] }, { wanted[it] })).forEach { i ->
            val start = wanted[i].coerceIn(0f, max(width - widths[i], 0f))
            val end = start + widths[i]
            if (end > width + 0.5f) return@forEach
            val row = taken.indexOfFirst { there -> there.none { start < it.to + gap && end + gap > it.from } }
            if (row < 0) return@forEach
            taken[row] += StripSpan(start, end)
            placed[i] = Place(row, start)
        }
        return placed.toList()
    }
}
