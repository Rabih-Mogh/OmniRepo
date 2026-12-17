package app.fajralarm.core

import java.time.ZonedDateTime

/** What a notification about a time of the day says. */
enum class NoticeKind {
    /** It arrives soon. */
    BEFORE,

    /** It has arrived. */
    START,

    /** Its time runs out soon. */
    ENDING,
}

/** One notification to give: [kind] about [moment], due [at]. */
data class PrayerNotice(
    val moment: PrayerMoment,
    val kind: NoticeKind,
    val at: ZonedDateTime,
    /** What it counts down to: the start for [NoticeKind.BEFORE], the end for [NoticeKind.ENDING]. */
    val target: ZonedDateTime,
    /** For [NoticeKind.ENDING]: what kind of end it is reminded of, the prayer's time or a point chosen inside it. */
    val ends: EndKind = EndKind.TIME,
)

object PrayerNotices {

    /**
     * Every notification the settings ask for over the days [state] covers, in the
     * order they come due; those already past are included, so that a caller can pick
     * out what fell due since it last looked. A reminder of an end comes only once the
     * prayer has started, and none comes for a time the settings leave out.
     */
    fun all(state: PrayerNow, settings: AlarmSettings): List<PrayerNotice> = state.spans.flatMap { (moment, ends, kind) ->
        val alert = settings.alerts[moment.prayer]?.forTime(moment.prayer) ?: return@flatMap emptyList()
        listOfNotNull(
            moment.at.minusMinutes(settings.alertBeforeMinutes.toLong()).takeIf { alert.before }
                ?.let { PrayerNotice(moment, NoticeKind.BEFORE, it, moment.at) },
            moment.at.takeIf { alert.atStart }?.let { PrayerNotice(moment, NoticeKind.START, it, it) },
            ends?.takeIf { alert.ending }?.minusMinutes(settings.alertEndingMinutes.toLong())
                // A time shorter than the warning gets it as it starts, not before.
                ?.let { if (it.isBefore(moment.at)) moment.at else it }
                ?.let { PrayerNotice(moment, NoticeKind.ENDING, it, ends, kind) },
        )
    }.sortedWith(compareBy<PrayerNotice> { it.at }.thenBy { it.kind })

    /**
     * The reminders out of [notices] that a countdown shown for [state] at [now] stands for:
     * those given already that count down to the very moment it counts down to, the end of
     * the current prayer or the start of the next one. With that countdown up there is one
     * notification for them and not two. The reminder of the current prayer's end is first.
     */
    fun carried(state: PrayerNow, notices: List<PrayerNotice>, now: ZonedDateTime): List<PrayerNotice> {
        val until = state.currentEnds ?: state.next.at
        return notices.filter {
            !it.at.isAfter(now) && now.isBefore(it.target) && it.target.isEqual(until) && when (it.kind) {
                NoticeKind.BEFORE -> true
                NoticeKind.ENDING -> it.moment == state.current
                NoticeKind.START -> false
            }
        }.sortedBy { if (it.kind == NoticeKind.ENDING) 0 else 1 }
    }
}
