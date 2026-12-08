package app.rakaat.core

import kotlin.math.abs

/**
 * Follows a prayer one picture at a time and counts its rakaat.
 *
 * A position is taken up once it has been seen for [SETTLE_MS] without a break, so a
 * single misread picture changes nothing. A rakaa is counted at its second sujud, as long
 * as the body stood before it: the two sujud of forgetfulness, made from sitting, add
 * nothing. If only one sujud of a rakaa was made out, the rakaa is counted when the body
 * is standing again, provided its ruku was seen.
 *
 * @param stance how the body stood when counting began
 */
class Tracker(private val stance: Stance) {

    /** Rakaat counted so far. */
    var count = 0
        private set

    /** The position the body is in now. */
    var posture = Posture.STANDING
        private set

    /** Whether the last picture had a body that could be read. */
    var seeing = false
        private set

    /** The rakaat counted and finished, with what was measured in each. The one in progress isn't here yet. */
    val rakaat: List<Rakaa> get() = done

    private val done = mutableListOf<Rakaa>()
    private var draft = Draft(stood = true)
    private var span: Span? = null

    /** Pictures of a position not taken up yet, and which position that is. */
    private val waiting = mutableListOf<Sample>()
    private var rival: Posture? = null

    /** Every picture since the body was last in the position it is counted as being in. */
    private val away = mutableListOf<Sample>()
    private var lastSeen = 0L

    /** The next picture: when it was taken, in milliseconds, and the body in it, or null when none could be read. */
    fun feed(at: Long, body: Body?) {
        if (body == null) {
            seeing = false
            if (at - lastSeen > LOST_MS) {
                away.clear()
                waiting.clear()
                rival = null
                span?.release()
            }
            return
        }
        seeing = true
        lastSeen = at
        val sample = Sample(at, body, body.posture(stance))
        val current = span ?: Span(Posture.STANDING, at).also {
            span = it
            draft.spans += it
        }

        if (sample.posture == current.posture) {
            // Up from a sujud and straight back down, too quickly for the rise to be taken
            // up as a position: still two sujud, with nothing sat between them.
            val quickRise = current.posture == Posture.PROSTRATING && away.isNotEmpty() &&
                at - away.first().at >= RISE_MS && away.minOf { it.body.lean } < 70f
            if (quickRise) {
                open(Posture.MOVING, away.toList())
                open(Posture.PROSTRATING, listOf(sample))
            } else {
                current.add(sample, stance)
            }
            away.clear()
            waiting.clear()
            rival = null
            return
        }

        away += sample
        if (sample.posture != rival) {
            rival = sample.posture
            waiting.clear()
        }
        waiting += sample
        if (at - waiting.first().at >= SETTLE_MS) {
            open(sample.posture, waiting.toList())
            away.clear()
            waiting.clear()
            rival = null
        }
    }

    /** The prayer is over. Gives every rakaa counted, the last one included. */
    fun finish(): List<Rakaa> {
        span?.let { it.end = maxOf(it.end, lastSeen) }
        if (draft.counted) {
            seal()
        } else if (draft.stood && draft.hasRuku && draft.sujud == 1) {
            count++
            seal()
        }
        return done.toList()
    }

    /** Takes up a new position, from the first of the pictures that showed it. */
    private fun open(next: Posture, samples: List<Sample>) {
        val start = samples.first().at
        span?.end = start
        // The second sujud has just ended: that rakaa is whole.
        if (draft.counted) seal()
        when (next) {
            Posture.STANDING -> when {
                // Up from ruku.
                draft.hasRuku && draft.sujud == 0 -> Unit
                // Up for the next rakaa with only one sujud made out.
                draft.stood && draft.hasRuku && draft.sujud == 1 -> {
                    count++
                    seal()
                    draft = Draft(stood = true)
                }
                // The start of a rakaa. Whatever came before belongs to none.
                else -> draft = Draft(stood = true)
            }
            Posture.PROSTRATING -> if (draft.stood && draft.sujud == 1) {
                count++
                draft.counted = true
            }
            else -> Unit
        }
        val opened = Span(next, start)
        samples.forEach { opened.add(it, stance) }
        draft.spans += opened
        span = opened
        posture = next
    }

    private fun seal() {
        done += draft.rakaa()
        draft = Draft(stood = false)
    }

    private class Sample(val at: Long, val body: Body, val posture: Posture)

    /** A stretch of time in one position. */
    private class Span(val posture: Posture, val start: Long) {
        var end = start

        /** The longest the body stayed still in it. */
        var hold = 0L
            private set
        private var anchor: Point? = null
        private var anchoredAt = 0L

        /** The pictures of a ruku, kept to be measured when it is over. */
        val bodies = mutableListOf<Body>()

        val length: Long get() = end - start

        fun add(sample: Sample, stance: Stance) {
            end = sample.at
            if (posture == Posture.BOWING) bodies += sample.body
            // Still means the shoulder stays within a small circle. Its size allows for the
            // jitter there is in any camera's reading of a joint.
            val shoulder = sample.body.shoulder
            val held = anchor
            if (held == null || distance(held, shoulder) > STILL * stance.torso) {
                anchor = shoulder
                anchoredAt = sample.at
            }
            hold = maxOf(hold, sample.at - anchoredAt)
        }

        /** The body went out of sight: a stillness can't carry on through that. */
        fun release() {
            anchor = null
        }

        /** The ruku as measured where the back was lowest. Null when no picture of it was kept. */
        fun ruku(): Ruku? {
            if (bodies.isEmpty()) return null
            val lowest = bodies.maxOf { it.lean }
            val low = bodies.filter { it.lean >= lowest - 8f }
            val lean = median(low.map { it.lean })!!
            val shown = low.minBy { abs(it.lean - lean) }
            return Ruku(
                tilt = 90f - lean,
                knee = median(low.mapNotNull { it.knee180 }),
                head = median(low.mapNotNull { it.headDrop }),
                reach = median(low.mapNotNull { it.reach }),
                holdMs = hold,
                figure = shown.figure(if (shown.shoulder.x < shown.hip.x) -1 else 1),
            )
        }
    }

    /** A rakaa in progress. */
    private class Draft(var stood: Boolean) {
        val spans = mutableListOf<Span>()
        var counted = false

        val sujud: Int get() = spans.count { it.posture == Posture.PROSTRATING }
        val hasRuku: Boolean get() = rukuAt() != null

        /** The ruku is the longest bow before the first sujud. */
        private fun rukuAt(): Int? {
            val until = spans.indexOfFirst { it.posture == Posture.PROSTRATING }.let { if (it < 0) spans.size else it }
            return (0 until until).filter { spans[it].posture == Posture.BOWING }.maxByOrNull { spans[it].length }
        }

        fun rakaa(): Rakaa {
            val bow = rukuAt()
            val downs = spans.indices.filter { spans[it].posture == Posture.PROSTRATING }
            val firstDown = downs.firstOrNull() ?: spans.size
            val rose = bow != null && (bow + 1 until firstDown).any { spans[it].posture == Posture.STANDING }
            val sat = downs.size >= 2 && (downs[0] + 1 until downs[1]).any { spans[it].posture == Posture.SITTING }
            return Rakaa(
                ruku = bow?.let { spans[it].ruku() },
                rose = rose,
                sujud = downs.take(2).map { spans[it].hold },
                sat = sat,
            )
        }
    }

    companion object {
        /** How long a position has to be seen before it is taken up. */
        const val SETTLE_MS = 400L

        /** How long a rise out of sujud has to last to split it in two. */
        const val RISE_MS = 200L

        /** How long without a body before a half-seen change is dropped. */
        const val LOST_MS = 1500L

        /** How far the shoulder may wander and still be still, in lengths of the torso. */
        const val STILL = 0.12f
    }
}

private fun median(values: List<Float>): Float? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
}
