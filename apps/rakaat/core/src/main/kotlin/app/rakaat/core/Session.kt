package app.rakaat.core

/**
 * One go at counting, from the phone being stood up to Finish. First it waits for the body
 * to be standing in view with room for sujud, facing any way; once that has held for
 * [READY_MS] it takes the stance and follows the prayer from there. A salam ends that
 * prayer and the next one is followed from the same stance, so several prayers made one
 * after the other each come out on their own.
 */
class Session {
    /** The prayer being followed. Null until counting has begun. */
    var tracker: Tracker? = null
        private set

    /** What is in the way of counting. Only looked at before it begins. */
    var hint = Hint.NOBODY
        private set

    /** How far through the wait before counting begins, 0 to 1. */
    var ready = 0f
        private set

    /** The prayers that have ended with their salam, in the order they were made. */
    val ended: List<Followed> get() = closed

    val counting: Boolean get() = tracker != null

    private val closed = mutableListOf<Followed>()
    private var stance: Stance? = null
    private var goodSince = -1L
    private var badSince = -1L
    private var raisedAt: Long? = null
    private val stances = mutableListOf<Stance>()

    /** The next picture: when it was taken, in milliseconds, and what was made of it. */
    fun see(at: Long, pose: Pose?) {
        // Everything is read from the picture as a level camera would have taken it.
        val seen = pose?.upright()
        tracker?.let {
            it.feed(at, seen?.body())
            if (it.salamAt != null) {
                close(it)
                tracker = Tracker(stance!!, standing = false)
            }
            return
        }
        // What fits in the picture is asked of the picture as it was taken.
        val found = pose.hint()
        val body = if (found == Hint.GOOD) seen?.body() else null
        val standing = body?.let {
            Stance.of(it, seen?.spread() ?: 0f, seen?.toward(), seen?.level, seen?.focal ?: (LENS * maxOf(seen?.width ?: 0f, seen?.height ?: 0f)))
        }
        if (standing == null) {
            // One misread picture doesn't start the wait again.
            if (badSince < 0) badSince = at
            if (goodSince < 0 || at - badSince > GRACE_MS) {
                hint = if (found == Hint.GOOD) Hint.CUT_OFF else found
                goodSince = -1
                raisedAt = null
                stances.clear()
                ready = 0f
            }
            return
        }
        badSince = -1
        hint = Hint.GOOD
        if (goodSince < 0) goodSince = at
        // A takbir made while still waiting is the prayer's all the same.
        if (body.raised && raisedAt == null) raisedAt = at
        stances += standing
        ready = ((at - goodSince) / READY_MS.toFloat()).coerceIn(0f, 1f)
        if (at - goodSince >= READY_MS) {
            val taken = Stance(
                ground = middle(stances.map { it.ground }),
                hip = middle(stances.map { it.hip }),
                shoulder = middle(stances.map { it.shoulder }),
                torso = middle(stances.map { it.torso }),
                spread = middle(stances.map { it.spread }),
                toward = stances.count { it.toward == true }.let { yes ->
                    val no = stances.count { it.toward == false }
                    if (yes == no) null else yes > no
                },
                level = standing.level,
                focal = standing.focal,
            )
            stance = taken
            tracker = Tracker(taken, takbir = raisedAt)
        }
    }

    /** Counting is over. Every prayer followed that had a rakaa in it, the one in progress included. */
    fun finish(): List<Followed> {
        tracker?.let(::close)
        tracker = null
        return closed.toList()
    }

    private fun close(tracker: Tracker) {
        val rakaat = tracker.finish()
        if (rakaat.isNotEmpty()) {
            closed += Followed(
                rakaat, tracker.from, tracker.to,
                takbir = tracker.takbirAt != null, salam = tracker.salamAt != null, course = tracker.course,
            )
        }
    }

    private fun middle(values: List<Float>): Float = values.sorted()[values.size / 2]

    companion object {
        /** How long the body has to stand ready before counting begins. */
        const val READY_MS = 2000L

        /** How long a misreading may last without starting that wait again. */
        const val GRACE_MS = 300L

        /**
         * A phone camera's lens is about this far from its picture, in lengths of the
         * picture's longer side. Used when the phone doesn't say.
         */
        const val LENS = 0.85f
    }
}
