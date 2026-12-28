package app.rakaat.core

import kotlin.math.abs

/** A joint of a drawn figure: in lengths of the torso from the ankle, x forward and y up. */
data class Spot(val x: Float, val y: Float)

/** A body as it was in one picture, turned to face right, kept for drawing. No picture is kept. */
data class Figure(
    val ear: Spot,
    val shoulder: Spot,
    val elbow: Spot,
    val wrist: Spot,
    val hip: Spot,
    val knee: Spot,
    val ankle: Spot,
    val toe: Spot,
) {
    val joints: List<Spot> get() = listOf(ear, shoulder, elbow, wrist, hip, knee, ankle, toe)
}

/** The body as a figure. It faces the way [forward] says: 1 right in the picture, -1 left. */
fun Body.figure(forward: Int): Figure {
    val flip = if (forward < 0) -1f else 1f
    val unit = torso
    fun spot(p: Point) = Spot((p.x - ankle.x) * flip / unit, (ankle.y - p.y) / unit)
    return Figure(spot(ear), spot(shoulder), spot(elbow), spot(wrist), spot(hip), spot(knee), spot(ankle), spot(toe))
}

/**
 * A ruku as it was seen, where the back was lowest. From the side all of it is measured.
 * From the front, the back or between, only how far the back was off level is, as an
 * estimate, and how long it was held: the knees, the head and the hands can't be told
 * from there.
 *
 * @param tilt degrees the shoulders were above level with the hips, negative below level; null when it couldn't be made out
 * @param knee the angle at the knee, 180 straight; null when the leg wasn't read well or it wasn't seen from the side
 * @param head degrees the head hung below the line of the back, negative above; null when not read
 * @param reach how far the hand was from the knee, in lengths of the thigh; null when not read
 * @param holdMs the longest the body stayed still in it
 * @param figure the body as it was, for drawing; null when not seen from the side
 * @param about whether [tilt] is an estimate, made from somewhere other than the side
 */
data class Ruku(
    val tilt: Float?,
    val knee: Float?,
    val head: Float?,
    val reach: Float?,
    val holdMs: Long,
    val figure: Figure?,
    val about: Boolean = false,
)

/**
 * One rakaa as it was seen.
 *
 * @param ruku null when no ruku was seen
 * @param rose whether the body stood straight again between the ruku and the sujud
 * @param sujud the longest the body stayed still in each sujud, at most two; [UNSEEN]
 *   for one that wasn't read itself and is known from what came before and after it
 * @param sat whether the body sat up between the two sujud
 * @param ms how long it took, from standing up for it to the end of its last sujud; 0 when not timed
 * @param stoodMs how long the body stood before its ruku, which is where the Fatiha is recited
 * @param roseMs the longest the body stayed still standing after the ruku
 * @param satMs the longest the body stayed still sitting between the two sujud
 * @param restMs how long the body sat after its second sujud, before standing for the next
 *   rakaa or ending the prayer: the sitting of a tashahhud when it is long enough
 *
 * The last four are null in a rakaa kept before they were measured.
 */
data class Rakaa(
    val ruku: Ruku?,
    val rose: Boolean,
    val sujud: List<Long>,
    val sat: Boolean,
    val ms: Long = 0,
    val stoodMs: Long? = null,
    val roseMs: Long? = null,
    val satMs: Long? = null,
    val restMs: Long? = null,
    val spokeMs: Long? = null,
    val restSpokeMs: Long? = null,
) {
    companion object {
        /** In [sujud]: a sujud that was made and not measured. */
        const val UNSEEN = -1L
    }
}

/**
 * What has been seen so far of the rakaa in progress.
 *
 * @param stood whether the body has stood for it
 * @param rose whether it stood straight again after the ruku
 */
data class Steps(
    val ruku: Boolean = false,
    val sujud: Int = 0,
    val sat: Boolean = false,
    val stood: Boolean = false,
    val rose: Boolean = false,
)

/**
 * A prayer as it was followed, with its times in the camera's milliseconds.
 *
 * @param from the opening takbir, or the first standing when the takbir wasn't seen
 * @param to the salam, or the last the body was seen when the salam wasn't
 * @param course the whole of it from [from] to [to], position by position in the order they were taken up
 */
data class Followed(
    val rakaat: List<Rakaa>,
    val from: Long,
    val to: Long,
    val takbir: Boolean,
    val salam: Boolean,
    val course: List<Stretch> = emptyList(),
)

/**
 * A stretch of a prayer spent in one position, or moving between two.
 *
 * @param rakaa which rakaa it was part of, counted from 1; 0 for what is part of none, like the last sitting
 */
data class Stretch(val posture: Posture, val ms: Long, val rakaa: Int = 0)

/**
 * How a part of the prayer is counted: a rukn, which the prayer doesn't stand without, or
 * a sunnah, which it is better for. They are marked as the Shafi'i school counts them,
 * which the Maliki and Hanbali schools mostly share. The schools differ on a few: the
 * Hanafi and the Hanbali count the first tashahhud as wajib, and the Hanafi count the
 * rising from ruku, the sitting between the two sujud and the salam as wajib too.
 */
enum class Rank { RUKN, SUNNAH }

/**
 * The things looked at in a prayer, in the order they happen. [BACK] to [HANDS] are how
 * the ruku is made and [PAUSE] is its stillness; [RISE] is standing straight again after
 * it and [SIT] is sitting up between the two sujud.
 */
enum class Check(val rank: Rank) {
    TAKBIR(Rank.RUKN),
    QIYAM(Rank.RUKN),
    RUKU(Rank.RUKN),
    BACK(Rank.SUNNAH),
    KNEES(Rank.SUNNAH),
    HEAD(Rank.SUNNAH),
    HANDS(Rank.SUNNAH),
    PAUSE(Rank.RUKN),
    RISE(Rank.RUKN),
    SUJUD_1(Rank.RUKN),
    SIT(Rank.RUKN),
    SUJUD_2(Rank.RUKN),
    TASHAHHUD_1(Rank.SUNNAH),
    TASHAHHUD_2(Rank.RUKN),
    SALAM(Rank.RUKN),
}

enum class Verdict {
    GOOD,

    /** The back or the head: above where it should be. */
    HIGH,

    /** The back or the head: below where it should be. */
    LOW,

    /** The knees. */
    BENT,

    /** The hands: not on the knees. */
    OFF,

    /** No pause: moved on in under a second. */
    SHORT,

    /** Not seen at all. */
    MISSING,
}

/**
 * What a check found. [value] is the measure behind it: degrees for the back, knees and
 * head, seconds for the pauses, nothing for the rest. [about] says that measure is an
 * estimate.
 */
data class Note(val check: Check, val verdict: Verdict, val value: Float? = null, val about: Boolean = false) {
    val fault: Boolean get() = verdict != Verdict.GOOD
}

/** Where a good position ends and a note begins. Generous, because a phone camera is not a ruler. */
object Limits {
    /** How far down the picture the shoulders have to have come, as a share of how high they stood, for a bow to be one. */
    const val BOW_DROP = 0.08f

    /** Or how much wider they have to look than they did standing, having come nearer the camera. */
    const val BOW_WIDER = 1.12f

    /** Degrees the line from hips to shoulders may be off level in ruku. */
    const val BACK = 20f

    /** The same where the angle is an estimate, which is all it is from anywhere but the side. */
    const val BACK_ABOUT = 30f

    /** Degrees the knees may be bent in ruku. */
    const val KNEES = 25f

    /** Degrees the head may be off the line of the back in ruku. */
    const val HEAD = 40f

    /** How far the hand may be from the knee in ruku, in lengths of the thigh. */
    const val REACH = 0.6f

    /** The shortest stillness that counts as a pause, in ruku and in sujud. */
    const val PAUSE_MS = 1000L

    /** The same standing after the ruku and sitting between the two sujud, which are brief by nature. */
    const val REST_MS = 500L

    /**
     * The shortest sitting after a rakaa that is taken as the sitting of a tashahhud. The
     * moment some sit before standing up for the next rakaa is over much sooner.
     */
    const val TASHAHHUD_MS = 5000L
}

/** What was found in this rakaa, good and not, in the order it happened. */
fun Rakaa.notes(): List<Note> = buildList {
    val ruku = ruku
    stoodMs?.let { add(Note(Check.QIYAM, Verdict.GOOD, it / 1000f)) }
    if (ruku == null) {
        add(Note(Check.RUKU, Verdict.MISSING))
    } else {
        ruku.tilt?.let {
            val limit = if (ruku.about) Limits.BACK_ABOUT else Limits.BACK
            add(
                when {
                    it > limit -> Note(Check.BACK, Verdict.HIGH, it, ruku.about)
                    it < -limit -> Note(Check.BACK, Verdict.LOW, -it, ruku.about)
                    else -> Note(Check.BACK, Verdict.GOOD, abs(it), ruku.about)
                },
            )
        }
        ruku.knee?.let {
            val bent = (180f - it).coerceAtLeast(0f)
            add(Note(Check.KNEES, if (bent > Limits.KNEES) Verdict.BENT else Verdict.GOOD, bent))
        }
        ruku.head?.let {
            add(
                when {
                    it > Limits.HEAD -> Note(Check.HEAD, Verdict.LOW, it)
                    it < -Limits.HEAD -> Note(Check.HEAD, Verdict.HIGH, -it)
                    else -> Note(Check.HEAD, Verdict.GOOD, abs(it))
                },
            )
        }
        ruku.reach?.let { add(Note(Check.HANDS, if (it > Limits.REACH) Verdict.OFF else Verdict.GOOD)) }
        add(pause(Check.PAUSE, ruku.holdMs))
        add(if (!rose) Note(Check.RISE, Verdict.MISSING) else roseMs?.let { pause(Check.RISE, it, Limits.REST_MS) } ?: Note(Check.RISE, Verdict.GOOD))
    }
    // A sujud that wasn't read itself has no stillness to judge.
    fun sujud(check: Check, heldMs: Long) = if (heldMs == Rakaa.UNSEEN) Note(check, Verdict.GOOD) else pause(check, heldMs)
    sujud.getOrNull(0)?.let { add(sujud(Check.SUJUD_1, it)) }
    if (sujud.size >= 2) {
        add(if (!sat) Note(Check.SIT, Verdict.MISSING) else satMs?.let { pause(Check.SIT, it, Limits.REST_MS) } ?: Note(Check.SIT, Verdict.GOOD))
        add(sujud(Check.SUJUD_2, sujud[1]))
    } else {
        add(Note(Check.SUJUD_2, Verdict.MISSING))
    }
}

private fun pause(check: Check, heldMs: Long, least: Long = Limits.PAUSE_MS) =
    Note(check, if (heldMs < least) Verdict.SHORT else Verdict.GOOD, heldMs / 1000f)

/**
 * What this rakaa is short of, out of one ruku and two sujud with a sitting between them:
 * [Check.RUKU], [Check.SUJUD_2] and [Check.SIT], whichever weren't seen.
 */
fun Rakaa.missed(): List<Check> = buildList {
    if (ruku == null) add(Check.RUKU)
    if (sujud.size < 2) add(Check.SUJUD_2) else if (!sat) add(Check.SIT)
}

/** Whether the first tashahhud is due in a prayer of this many rakaat: after the second, when there is a third. */
fun firstTashahhudDue(rakaat: Int): Boolean = rakaat >= 3

/**
 * What was found of the parts that belong to the prayer as a whole rather than to one
 * rakaa: its opening takbir, the sitting for the first tashahhud where there is one, the
 * sitting for the last, and the salam. A sitting's measure is how long it lasted, in
 * seconds. The sittings are left out of a prayer kept before they were measured.
 */
fun parts(rakaat: List<Rakaa>, takbir: Boolean, salam: Boolean): List<Note> = buildList {
    add(Note(Check.TAKBIR, if (takbir) Verdict.GOOD else Verdict.MISSING))
    if (firstTashahhudDue(rakaat.size)) rakaat[1].restMs?.let { add(sitting(Check.TASHAHHUD_1, it)) }
    rakaat.lastOrNull()?.restMs?.let { add(sitting(Check.TASHAHHUD_2, it)) }
    add(Note(Check.SALAM, if (salam) Verdict.GOOD else Verdict.MISSING))
}

private fun sitting(check: Check, ms: Long) =
    Note(check, if (ms >= Limits.TASHAHHUD_MS) Verdict.GOOD else Verdict.MISSING, ms / 1000f)

/**
 * What each rakaa fell short of, by its number: what [Rakaa.missed] gives, and for the
 * second rakaa the sitting for the first tashahhud, where the prayer went on to a third
 * without it. Rakaat short of nothing are left out.
 *
 * @param more whether the prayer is going on past the rakaat given, when they aren't all of it yet
 */
fun shortfalls(rakaat: List<Rakaa>, more: Boolean = false): List<Pair<Int, List<Check>>> =
    rakaat.mapIndexedNotNull { index, rakaa ->
        val due = index == 1 && (firstTashahhudDue(rakaat.size) || more)
        val rest = rakaa.restMs
        val short = rakaa.missed() + if (due && rest != null && rest < Limits.TASHAHHUD_MS) listOf(Check.TASHAHHUD_1) else emptyList()
        if (short.isEmpty()) null else index + 1 to short
    }

/**
 * Something to note in a prayer, and the rakaa it is in, counted from 1. What belongs to
 * the whole prayer is given the rakaa it is made in: the takbir the first, the first
 * tashahhud the second, the last tashahhud and the salam the last.
 */
data class Noted(val rakaa: Int, val note: Note) {
    /** What tells it from every other thing noted in the same prayer. */
    val key: String get() = "$rakaa:${note.check.name}"

    /** Whether the part wasn't seen at all, rather than seen and found short of something. */
    val unseen: Boolean get() = note.verdict == Verdict.MISSING
}

/** Everything to note in a prayer, in the order it was made. */
fun noted(rakaat: List<Rakaa>, takbir: Boolean, salam: Boolean): List<Noted> = buildList {
    val whole = parts(rakaat, takbir, salam)
    fun whole(check: Check, rakaa: Int) = whole.firstOrNull { it.check == check && it.fault }?.let { add(Noted(rakaa, it)) }
    rakaat.forEachIndexed { index, rakaa ->
        if (index == 0) whole(Check.TAKBIR, 1)
        rakaa.notes().filter { it.fault }.forEach { add(Noted(index + 1, it)) }
        if (index == 1) whole(Check.TASHAHHUD_1, 2)
        if (index == rakaat.lastIndex) {
            whole(Check.TASHAHHUD_2, index + 1)
            whole(Check.SALAM, index + 1)
        }
    }
    // A prayer with no rakaa counted still has its takbir and its salam.
    if (rakaat.isEmpty()) {
        whole(Check.TAKBIR, 1)
        whole(Check.SALAM, 1)
    }
}

/** How many notes in these rakaat are faults. */
fun List<Rakaa>.faults(): Int = sumOf { rakaa -> rakaa.notes().count { it.fault } }

/** How many notes in a prayer are faults, its rakaat and the parts that belong to the whole of it. */
fun faults(rakaat: List<Rakaa>, takbir: Boolean, salam: Boolean): Int =
    rakaat.faults() + parts(rakaat, takbir, salam).count { it.fault }
