package app.rakaat.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/**
 * Follows one prayer a picture at a time: its opening takbir, its rakaat, and its salam.
 *
 * A rakaa is one ruku and two sujud with a sitting between them. A position is taken up
 * once it has been seen for [SETTLE_MS] without a break, so a single misread picture
 * changes nothing. The rakaa is counted at its second sujud, as long as the body stood
 * before it: the two sujud of forgetfulness, made from sitting, add nothing. If only one
 * sujud of a rakaa was made out, the rakaa is counted when the body is standing again,
 * provided its ruku was seen. Whatever of the ruku, the second sujud and the sitting
 * wasn't seen is kept with the rakaa.
 *
 * A sujud is the position a camera reads worst, folded over with the head on the floor,
 * and from the front the hips are behind the shoulders. So a sujud doesn't have to be
 * read to be counted, where the order of the prayer leaves nothing else it could have
 * been: the body was standing after its ruku and is next made out sitting, or it sat
 * after one sujud, went unread for a while and is sitting again, or stands up after
 * longer than standing up takes. Such a sujud is counted and kept as not measured.
 *
 * The takbir is the first time a hand goes up to the shoulders while standing, before
 * anything else of the prayer. The salam is the head turning to the right in the sitting
 * that follows a rakaa; nothing is read after it.
 *
 * @param stance how the body stood when counting began
 * @param standing whether the body is standing as this begins; false straight after a salam
 * @param takbir when the hands were seen raised before this began, if they were
 */
class Tracker(val stance: Stance, standing: Boolean = true, takbir: Long? = null, private val careful: Boolean = false) {

    /** Rakaat counted so far. */
    var count = 0
        private set

    /** The position the body is in now. */
    var posture = if (standing) Posture.STANDING else Posture.SITTING
        private set

    /** Whether the last picture had a body that could be read. */
    var seeing = false
        private set

    /** The rakaat counted and finished, with what was measured in each. The one in progress isn't here yet. */
    val rakaat: List<Rakaa>
        get() = done.mapIndexed { index, rakaa -> rakaa.copy(restMs = rest(index + 1), restSpokeMs = restSpoke(index + 1)) }

    /** Whether the lips are seen moving now, standing or sitting, which is where something is recited that a camera in front can see. */
    val speaking: Boolean get() = speech.speaking && (posture == Posture.STANDING || posture == Posture.SITTING)

    /** Whether the position the body is in was told by the head end of the mat being covered, the body itself not being read. */
    var byMat = false
        private set

    /** What the last picture's body was read as by itself, before anything is believed of it. Null when it had none. */
    var read: Posture? = null
        private set

    /** What has been seen of the rakaa in progress. */
    val steps: Steps get() = draft.steps()

    /** When the hands went up for the opening takbir. Null when that wasn't seen. */
    var takbirAt: Long? = takbir
        private set

    /** When the head turned to the right for the salam, which is where the prayer ends. Null until that has been seen. */
    var salamAt: Long? = null
        private set

    /** Whether anything of a prayer has been seen yet: its takbir, a ruku or a rakaa. */
    val active: Boolean get() = takbirAt != null || count > 0 || (draft.stood && draft.hasRuku)

    /** When the prayer began: its takbir, or else the standing its first rakaa began with. */
    val from: Long get() = takbirAt ?: beganAt ?: firstAt

    /** When the prayer ended: its salam, or else the last the body was seen. */
    val to: Long get() = salamAt ?: lastSeen

    /**
     * The whole prayer from [from] to [to], position by position, each marked with the
     * rakaa it was part of.
     */
    val course: List<Stretch>
        get() = all.mapNotNull {
            val ms = minOf(it.end, to) - maxOf(it.start, from)
            if (ms > 0) Stretch(it.posture, ms, it.rakaa) else null
        }

    /**
     * How long the body sat after the last sujud of a rakaa, until it stood again or the
     * prayer ended: the sitting of a tashahhud, when it is long enough.
     */
    private fun rest(rakaa: Int): Long = resting(rakaa).sumOf { (minOf(it.end, to) - it.start).coerceAtLeast(0) }

    /** How long the lips were seen moving in that sitting. Null when they couldn't be read in it. */
    private fun restSpoke(rakaa: Int): Long? = resting(rakaa).takeIf { spans -> spans.any { it.lips } }?.sumOf { it.spokeMs }

    /** The sittings after the last sujud of a rakaa, until the body stood again. */
    private fun resting(rakaa: Int): List<Span> {
        val last = all.indexOfLast { it.rakaa == rakaa && it.posture == Posture.PROSTRATING }
        if (last < 0) return emptyList()
        val sittings = mutableListOf<Span>()
        for (at in last + 1 until all.size) {
            val next = all[at]
            if (next.posture == Posture.STANDING) break
            if (next.posture == Posture.SITTING) sittings += next
        }
        return sittings
    }

    private val done = mutableListOf<Rakaa>()
    private var draft = Draft(stood = standing, start = 0L)
    private var span: Span? = null

    /** Every position taken up, in order. */
    private val all = mutableListOf<Span>()

    /** Pictures of a position not taken up yet, and which position that is. */
    private val waiting = mutableListOf<Sample>()
    private var rival: Posture? = null

    /** Every picture since the body was last in the position it is counted as being in. */
    private val away = mutableListOf<Sample>()
    private var firstAt = -1L
    private var lastSeen = 0L
    private var beganAt: Long? = null
    private val raise = Raise(careful)
    private val turns = Turns()
    private val speech = Speech()

    /** The last body that was read, which stands in for the body while only the mat says where it is. */
    private var lastBody: Body? = null

    /** When the sitting the body is in began, a moment of something else in the middle of it not counted. */
    private var satSince = 0L

    /**
     * The next picture: when it was taken, in milliseconds, the body in it, or null when
     * none could be read, and what else the picture showed.
     *
     * A sujud is what the camera reads worst. So where the body can't be read, or is read
     * as no position at all with its hips down, and the head end of the mat is covered, it
     * is a sujud: only the head, the hands and the arms come down there, and only then. The body last read
     * stands in for the one that isn't, so nothing is measured of such a sujud but its time.
     */
    fun feed(at: Long, body: Body?, sight: Sight = Sight.NONE) {
        if (salamAt != null) return
        if (firstAt < 0) firstAt = at
        speech.see(at, sight.lips)
        val read = body?.posture(stance)
        this.read = read
        // A body that is read has to have its hips down as well: bowing they stay up, whatever lies on the mat.
        val low = body == null || (stance.ground - body.pelvis.y) / stance.hip < HIPS_DOWN
        val down = active && (sight.covered ?: 0f) >= COVERED && (body == null || read == Posture.MOVING) && low
        if (body != null) lastBody = body
        @Suppress("NAME_SHADOWING")
        val body = body ?: lastBody?.takeIf { down }
        if (body == null) {
            seeing = false
            byMat = false
            raise.see(at, false)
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
        byMat = down
        val sample = Sample(
            at, body, if (down) Posture.PROSTRATING else read!!, if (down) 0f else body.rise(stance),
            speaking = speech.speaking, lips = sight.lips != null,
        )
        val current = span ?: Span(posture, at).also {
            span = it
            draft.start = at
            draft.spans += it
            all += it
        }

        if (sample.posture == current.posture) {
            // Up from a sujud and straight back down, too quickly for the rise to be taken
            // up as a position: still two sujud, with nothing sat between them.
            val quickRise = current.posture == Posture.PROSTRATING && away.isNotEmpty() &&
                at - away.first().at >= RISE_MS && away.maxOf { it.rise } > 0.34f
            if (quickRise) {
                open(Posture.MOVING, away.toList())
                open(Posture.PROSTRATING, listOf(sample))
            } else if (unread(sample.posture, at)) {
                // Sitting, then unread for as long as a sujud takes, then sitting again.
                open(sample.posture, listOf(sample))
            } else {
                current.add(sample, stance)
                gestures(sample, current)
            }
            away.clear()
            waiting.clear()
            rival = null
            return
        }

        raise.see(at, false)
        away += sample
        // A picture read as nothing in particular, in the middle of a position being taken
        // up, doesn't start its wait again: a folded body is read as one thing and then
        // another from one picture to the next.
        val flicker = sample.posture == Posture.MOVING && rival != null && rival != Posture.MOVING &&
            waiting.isNotEmpty() && at - waiting.last().at <= FLICKER_MS
        if (flicker) return
        if (sample.posture != rival) {
            rival = sample.posture
            waiting.clear()
        }
        waiting += sample
        if (at - waiting.first().at >= settle(sample.posture, current)) {
            open(sample.posture, waiting.toList())
            away.clear()
            waiting.clear()
            rival = null
        }
    }

    /**
     * How long a position has to be seen without a break before it is taken up. A ruku
     * the picture has come to show plainly, the shoulders well down it or well nearer, is
     * believed as soon as any other position. One that rests on less is asked to last longer, since a ruku is
     * held; and where it comes before the standing has lasted as long as any recitation
     * takes, which is out of the prayer's order, longer still. Reading carefully, every
     * position is asked to last [CAREFUL_MS].
     */
    private fun settle(next: Posture, current: Span): Long {
        val least = if (careful) CAREFUL_MS else SETTLE_MS
        return when {
            next != Posture.BOWING -> least
            waiting.last().body.bow(stance) >= PLAIN -> least
            // Too soon after standing up for any recitation to be over, or the lips are still moving.
            current.posture == Posture.STANDING && (current.length < QIYAM_MS || speech.speaking) -> EARLY_MS
            else -> maxOf(BOW_MS, least)
        }
    }

    /** The position the pictures are showing that hasn't been taken up yet, if they show one. */
    val pending: Posture? get() = rival?.takeIf { it != Posture.MOVING && waiting.isNotEmpty() }

    /** How far through its wait that position is, 0 to 1. */
    val sure: Float
        get() {
            val next = pending ?: return 0f
            val wait = settle(next, span ?: return 0f)
            return ((waiting.last().at - waiting.first().at) / wait.toFloat()).coerceIn(0f, 1f)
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
        return rakaat
    }

    /** How long the body has sat since the last rakaa counted, while the next hasn't begun; 0 otherwise. */
    val resting: Long get() = if (done.isEmpty() || draft.stood) 0 else rest(done.size)

    /** The takbir while standing and the salam while sitting. */
    private fun gestures(sample: Sample, current: Span) {
        val at = sample.at
        if (current.posture == Posture.STANDING && takbirAt == null && count == 0 && draft.stood && !draft.hasRuku) {
            raise.see(at, sample.body.raised)?.let { takbirAt = it }
        }
        if (current.posture == Posture.SITTING) {
            val look = sample.body.look ?: return
            // A turn is the salam only in a sitting that has lasted: the one between the two
            // sujud is over sooner. Until then the pictures say where the head rests.
            val prayed = count > 0 || (draft.stood && draft.hasRuku && draft.sujud == 1)
            turns.see(at, look, armed = prayed && at - satSince >= SIT_MS)?.let { salamAt = it }
        }
    }

    /** Takes up a new position, from the first of the pictures that showed it. */
    private fun open(next: Posture, samples: List<Sample>) {
        val start = samples.first().at
        // Asked before the position being left is run on to here: what it ran to is what tells.
        val hidden = unread(next, start)
        // Sitting, a moment read as nothing in particular, and sitting again is one sitting.
        val resumed = next == Posture.SITTING && !hidden &&
            settled()?.let { it.posture == Posture.SITTING && start - it.end <= RESUME_MS } == true
        if (!hidden) span?.end = start
        if (next != Posture.MOVING && !resumed) {
            turns.reset()
            if (next == Posture.SITTING) satSince = start
        }
        // The second sujud has just ended: that rakaa is whole.
        if (draft.counted) seal()
        if (hidden) {
            hide(start)
            if (draft.counted) seal()
        }
        when (next) {
            Posture.STANDING -> when {
                // Up from ruku.
                draft.stood && draft.hasRuku && draft.sujud == 0 -> Unit
                // Up for the next rakaa with only one sujud made out.
                draft.stood && draft.hasRuku && draft.sujud == 1 -> {
                    count++
                    seal()
                    draft = Draft(stood = true, start = start)
                }
                // Still standing for the same rakaa, after a moment of something else.
                draft.stood && draft.sujud == 0 -> Unit
                // The start of a rakaa. Whatever came before belongs to none.
                else -> draft = Draft(stood = true, start = start)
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
        all += opened
        span = opened
        posture = next
    }

    /** The last position taken up in the rakaa in progress that was a position, and not the moving between two. */
    private fun settled(): Span? = draft.spans.lastOrNull { it.posture != Posture.MOVING }

    /**
     * Whether a sujud went by unread between the last position taken up and [next], taken
     * up at [at]: the order of the prayer leaves nothing else for that time to have been.
     */
    private fun unread(next: Posture, at: Long): Boolean {
        if (!draft.stood) return false
        val last = settled() ?: return false
        val gap = at - last.end
        val wasUp = last.posture == Posture.STANDING || last.posture == Posture.BOWING
        return when {
            // Down from standing and next seen sitting: nobody sits down from standing in a
            // prayer without a sujud first. Only once the prayer is plainly under way.
            next == Posture.SITTING && wasUp && draft.sujud == 0 && (draft.hasRuku || count > 0) -> gap >= HIDDEN_MS
            // Sitting after the first sujud, unread, and sitting again.
            next == Posture.SITTING && last.posture == Posture.SITTING && draft.sujud == 1 -> gap >= HIDDEN_MS
            // Sitting after the first sujud and then standing, after longer than standing up takes.
            next == Posture.STANDING && last.posture == Posture.SITTING && draft.sujud == 1 -> gap >= HIDDEN_RISE_MS
            else -> false
        }
    }

    /**
     * Puts a sujud that went by unread where it has to have been: from when the body was
     * last made out in a position until [until]. Whatever was read as moving in that time
     * was part of it.
     */
    private fun hide(until: Long) {
        val last = settled() ?: return
        while (draft.spans.last() !== last) {
            all -= draft.spans.removeAt(draft.spans.lastIndex)
        }
        if (draft.sujud == 1) {
            count++
            draft.counted = true
        }
        val sujud = Span(Posture.PROSTRATING, last.end, unseen = true)
        sujud.end = until
        draft.spans += sujud
        all += sujud
    }

    private fun seal() {
        if (beganAt == null) beganAt = draft.start
        done += draft.rakaa(stance, takbirAt)
        draft.spans.forEach { it.rakaa = done.size }
        draft = Draft(stood = false, start = lastSeen)
    }

    /**
     * @param speaking whether the lips were moving at the time
     * @param lips whether the picture had a face they could be read from
     */
    private class Sample(
        val at: Long,
        val body: Body,
        val posture: Posture,
        val rise: Float,
        val speaking: Boolean = false,
        val lips: Boolean = false,
    )

    /**
     * A stretch of time in one position.
     *
     * @param unseen a sujud that wasn't read, and is known only from what came before and after it
     */
    private class Span(val posture: Posture, val start: Long, val unseen: Boolean = false) {
        var end = start

        /** Which rakaa it turned out to be part of; 0 for none. */
        var rakaa = 0

        /** The longest the body stayed still in it. */
        var hold = 0L
            private set
        private var anchor: Point? = null
        private var anchoredAt = 0L

        /** The pictures of a ruku, kept to be measured when it is over. */
        val bodies = mutableListOf<Body>()

        /** How long the lips were seen moving in it, and whether they could be read in it at all. */
        var spokeMs = 0L
            private set
        var lips = false
            private set

        val length: Long get() = end - start

        fun add(sample: Sample, stance: Stance) {
            // A gap in the pictures isn't counted as speech all the way across.
            if (sample.speaking && sample.at > end) spokeMs += minOf(sample.at - end, GAP_MS)
            if (sample.lips) lips = true
            end = sample.at
            if (posture == Posture.BOWING) bodies += sample.body
            // Still means the shoulders stay within a small circle. Its size allows for the
            // jitter there is in any camera's reading of a joint.
            val chest = sample.body.chest
            val held = anchor
            if (held == null || distance(held, chest) > STILL * stance.torso) {
                anchor = chest
                anchoredAt = sample.at
            }
            hold = maxOf(hold, sample.at - anchoredAt)
        }

        /** The body went out of sight: a stillness can't carry on through that. */
        fun release() {
            anchor = null
        }

        /**
         * The ruku, where the back was lowest. From the side everything is measured in
         * the picture itself. From anywhere else only the back is, as an estimate.
         */
        fun ruku(stance: Stance): Ruku {
            if (bodies.isEmpty()) return Ruku(tilt = null, knee = null, head = null, reach = null, holdMs = hold, figure = null)
            if (!stance.side) {
                val tilts = bodies.map { it.tilt(stance) }
                val lowest = tilts.min()
                return Ruku(
                    tilt = median(tilts.filter { it <= lowest + 8f }),
                    knee = null, head = null, reach = null, holdMs = hold, figure = null, about = true,
                )
            }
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
    private class Draft(var stood: Boolean, var start: Long) {
        val spans = mutableListOf<Span>()
        var counted = false

        val sujud: Int get() = spans.count { it.posture == Posture.PROSTRATING }
        val hasRuku: Boolean get() = rukuAt() != null

        /**
         * The ruku is the longest bow before the first sujud that lasted long enough to be
         * one. A bow that goes straight on down, without standing up after it, has to last
         * longer: the body leans like that for a moment on its way to sujud.
         */
        private fun rukuAt(): Int? {
            val down = spans.indexOfFirst { it.posture == Posture.PROSTRATING }
            val until = if (down < 0) spans.size else down
            return (0 until until)
                .filter { at ->
                    val rose = down < 0 || (at + 1 until until).any { spans[it].posture == Posture.STANDING }
                    spans[at].posture == Posture.BOWING && spans[at].length >= if (rose) RUKU_MS else DOWN_MS
                }
                .maxByOrNull { spans[it].length }
        }

        private fun downs() = spans.indices.filter { spans[it].posture == Posture.PROSTRATING }

        private fun sat(downs: List<Int>) =
            downs.size >= 2 && (downs[0] + 1 until downs[1]).any { spans[it].posture == Posture.SITTING }

        /** Whether the body stood straight again after the ruku at [bow], before going down. */
        private fun rose(bow: Int?, downs: List<Int>): Boolean {
            val firstDown = downs.firstOrNull() ?: spans.size
            return bow != null && (bow + 1 until firstDown).any { spans[it].posture == Posture.STANDING }
        }

        fun steps(): Steps {
            if (!stood) return Steps()
            val downs = downs()
            // Sitting now, after the first sujud, shows as it happens.
            val sitting = downs.size == 1 && spans.last().posture == Posture.SITTING
            return Steps(
                ruku = hasRuku, sujud = min(downs.size, 2), sat = sitting || sat(downs),
                stood = true, rose = rose(rukuAt(), downs),
            )
        }

        fun rakaa(stance: Stance, takbir: Long?): Rakaa {
            val bow = rukuAt()
            val downs = downs()
            val firstDown = downs.firstOrNull() ?: spans.size
            val rose = rose(bow, downs)
            val last = downs.take(2).lastOrNull()?.let { spans[it].end } ?: start
            val from = maxOf(start, takbir ?: start)
            // The standing before the ruku, or before going down when no ruku was made out.
            val before = (0 until (bow ?: firstDown)).filter { spans[it].posture == Posture.STANDING }
            val between = if (downs.size >= 2) (downs[0] + 1 until downs[1]).filter { spans[it].posture == Posture.SITTING } else emptyList()
            return Rakaa(
                ruku = bow?.let { spans[it].ruku(stance) },
                rose = rose,
                sujud = downs.take(2).map { if (spans[it].unseen) Rakaa.UNSEEN else spans[it].hold },
                sat = sat(downs),
                ms = (last - from).coerceAtLeast(0),
                stoodMs = before.sumOf { (spans[it].end - maxOf(spans[it].start, from)).coerceAtLeast(0) },
                spokeMs = before.takeIf { stood -> stood.any { spans[it].lips } }?.sumOf { spans[it].spokeMs },
                roseMs = if (rose) (bow!! + 1 until firstDown).filter { spans[it].posture == Posture.STANDING }.maxOf { spans[it].hold } else null,
                satMs = between.maxOfOrNull { spans[it].hold },
            )
        }
    }

    /**
     * The head turning from where it rests in the sitting. One turn to the person's own
     * right, by [TURN] or more and held for [ALONE_MS], is the salam: the first of its two
     * is what ends a prayer.
     *
     * Where the turn to the right reads too small for that, the two turns together are
     * still taken: one of them by [TURN] or more and the other, to the other side, as
     * little as [TURN_BACK], since a camera in front reads one side's turn smaller than
     * the other's as often as not. Two turns of [TURN] to the same side are taken as well.
     *
     * Where the head rests is the middle of where it has been seen facing through the
     * sitting, not any one picture, so one misread picture at the start doesn't leave
     * every turn measured from the wrong place.
     */
    private class Turns {
        private class Turn(val side: Int, val wide: Boolean, val at: Long)

        // Where the head rests, as the sum of the directions it has been seen facing.
        private var across = 0.0
        private var along = 0.0
        private var side = 0
        private var since = -1L
        private var wide = false
        private var held = false
        private var before: Turn? = null

        fun reset() {
            across = 0.0
            along = 0.0
            side = 0
            since = -1
            wide = false
            held = false
            before = null
        }

        /**
         * The next picture. Gives when the salam was made, once it has been.
         *
         * @param armed whether a turn would be the salam yet; until then the pictures only
         *   say where the head rests
         */
        fun see(at: Long, look: Float, armed: Boolean): Long? {
            val angle = Math.toRadians(look.toDouble())
            if (across == 0.0 && along == 0.0) learn(angle, keep = 0.0)
            val rest = degrees(atan2(across, along).toFloat())
            // The shorter way round from where the head rests.
            val off = ((look - rest + 540f) % 360f) - 180f
            val far = abs(off)
            if (!armed) {
                learn(angle)
                return null
            }
            val now = if (far >= TURN_BACK) sign(off).toInt() else 0
            if (now == 0) {
                if (far < TURN_BACK / 2) {
                    // Facing forward again: the turn is over, and this is where the head rests, which may drift.
                    close()
                    learn(angle)
                }
                return null
            }
            if (now != side) {
                close()
                side = now
                since = at
            }
            if (far >= TURN) wide = true
            if (at - since > STUCK_MS) {
                // Nobody holds a turn of the salam this long: it is how the head rests now.
                learn(angle, keep = 0.0)
                side = 0
                wide = false
                held = false
                before = null
                return null
            }
            if (at - since < TURN_MS) return null
            held = true
            // The salam to the right ends the prayer, whether or not one to the left follows.
            if (side == RIGHT && wide && at - since >= ALONE_MS) return at
            val first = before ?: return null
            if (since - first.at > SALAM_MS) return null
            val made = if (first.side != side) first.wide || wide else first.wide && wide
            return if (made) at else null
        }

        private fun learn(angle: Double, keep: Double = KEEP) {
            across = keep * across + sin(angle)
            along = keep * along + cos(angle)
        }

        /** The turn the head was in is over. A wide one isn't forgotten for a slight one after it. */
        private fun close() {
            val last = before
            if (side != 0 && held && (wide || last == null || !last.wide || since - last.at > SALAM_MS)) {
                before = Turn(side, wide, since)
            }
            side = 0
            wide = false
            held = false
        }

        private companion object {
            /** How much of where the head rested is kept with each new picture of it. */
            const val KEEP = 0.97

            /**
             * The side that is the person's own right. [Body.look] grows as the head turns
             * that way, in a picture that isn't mirrored, wherever the camera stands.
             */
            const val RIGHT = 1
        }
    }

    /**
     * The hands held up. One picture of them up is not the takbir: they have to be up in
     * [PICTURES] pictures over [TAKBIR_MS], with no more than [GAP_MS] between two of them.
     */
    internal class Raise(careful: Boolean = false) {
        // The larger model reads fewer pictures a second, so two of them are further apart.
        private val gap = if (careful) SLOW_GAP_MS else GAP_MS
        private var since = -1L
        private var last = -1L
        private var seen = 0

        /** Whether the hands are up now, long enough or not. */
        val begun: Boolean get() = since >= 0

        fun reset() {
            since = -1
            last = -1
            seen = 0
        }

        /** The next picture. Gives when the hands went up, once they have stayed up long enough. */
        fun see(at: Long, raised: Boolean): Long? {
            if (!raised) {
                if (since >= 0 && at - last > gap) reset()
                return null
            }
            if (since < 0) since = at
            last = at
            seen++
            return since.takeIf { seen >= PICTURES && at - it >= TAKBIR_MS }
        }

        private companion object {
            const val PICTURES = 3
            const val GAP_MS = 200L
            const val SLOW_GAP_MS = 450L
        }
    }

    companion object {
        /** How long a position has to be seen before it is taken up. */
        const val SETTLE_MS = 400L

        /** The same when reading carefully: slower to follow, and less often wrong. */
        const val CAREFUL_MS = 700L

        /** How much of a bow the picture shows, by [Body.bow], in a ruku that needs no longer wait than any other position. */
        const val PLAIN = 2.5f

        /** How long a ruku the picture shows less plainly has to be seen before it is taken up. */
        const val BOW_MS = 800L

        /** The same for a ruku that comes before the standing has lasted [QIYAM_MS]. */
        const val EARLY_MS = 1500L

        /** The least a standing lasts before its ruku: no recitation is shorter. */
        const val QIYAM_MS = 4000L

        /** How much of the mat's head end has to be covered for a body that isn't read to be in sujud. */
        const val COVERED = 0.45f

        /** The hips are down when they are under this share of how high they stood, as in a sujud that is read. */
        const val HIPS_DOWN = 0.75f

        /** The longest stretch between two pictures that counts as the lips moving all through it. */
        const val GAP_MS = 500L

        /** How long a rise out of sujud has to last to split it in two. */
        const val RISE_MS = 200L

        /** How long without a body before a half-seen change is dropped. */
        const val LOST_MS = 1500L

        /** How long a picture read as nothing in particular may come after one of a position being taken up without starting its wait again. */
        const val FLICKER_MS = 300L

        /** The least time unread, between two positions that have a sujud between them, for that sujud to be counted. */
        const val HIDDEN_MS = 1500L

        /** The same between sitting and standing, where standing up alone takes a while. */
        const val HIDDEN_RISE_MS = 3500L

        /** How far the shoulder may wander and still be still, in lengths of the torso. */
        const val STILL = 0.12f

        /** The shortest bow that is a ruku. */
        const val RUKU_MS = 600L

        /** The shortest bow that is a ruku when the body goes straight down from it to sujud. */
        const val DOWN_MS = 1000L

        /** How long the hands have to stay up to be the takbir. */
        const val TAKBIR_MS = 250L

        /** The longest a sitting may be read as nothing in particular and still be the same sitting. */
        const val RESUME_MS = 1500L

        /** How long the sitting has to have lasted before a turn of the head is the salam. */
        const val SIT_MS = 4000L

        /** How far the head has to turn from where it rests, in degrees: to the right for the salam, or in one of two turns. */
        const val TURN = 30f

        /** How far it has to turn in the other, to the other side. */
        const val TURN_BACK = 18f

        /** How long a turn may be held; longer, and it is where the head rests. */
        const val STUCK_MS = 5000L

        /** How long the head has to stay turned. */
        const val TURN_MS = 200L

        /** How long it has to stay turned to the right for that turn to be the salam by itself. */
        const val ALONE_MS = 500L

        /** The longest from the first turn to the second. */
        const val SALAM_MS = 15_000L
    }
}

private fun median(values: List<Float>): Float? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
}
