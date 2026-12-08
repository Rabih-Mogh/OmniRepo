package app.rakaat.core

/**
 * One go at counting a prayer, from the phone being stood up to Finish. First it waits
 * for the body to be standing in view from the side, with room for sujud; once that has
 * held for [READY_MS] it takes the stance and counts from there.
 */
class Session {
    /** Null until counting has begun. */
    var tracker: Tracker? = null
        private set

    /** What is in the way of counting. Only looked at before it begins. */
    var hint = Hint.NOBODY
        private set

    /** How far through the wait before counting begins, 0 to 1. */
    var ready = 0f
        private set

    val counting: Boolean get() = tracker != null

    private var goodSince = -1L
    private var badSince = -1L
    private val stances = mutableListOf<Stance>()

    /** The next picture: when it was taken, in milliseconds, and what was made of it. */
    fun see(at: Long, pose: Pose?) {
        tracker?.let {
            it.feed(at, pose?.body())
            return
        }
        val found = pose.hint()
        val stance = if (found == Hint.GOOD) pose?.body()?.let(Stance::of) else null
        if (stance == null) {
            // One misread picture doesn't start the wait again.
            if (badSince < 0) badSince = at
            if (goodSince < 0 || at - badSince > GRACE_MS) {
                hint = if (found == Hint.GOOD) Hint.CUT_OFF else found
                goodSince = -1
                stances.clear()
                ready = 0f
            }
            return
        }
        badSince = -1
        hint = Hint.GOOD
        if (goodSince < 0) goodSince = at
        stances += stance
        ready = ((at - goodSince) / READY_MS.toFloat()).coerceIn(0f, 1f)
        if (at - goodSince >= READY_MS) {
            tracker = Tracker(
                Stance(
                    ground = middle(stances.map { it.ground }),
                    hip = middle(stances.map { it.hip }),
                    shoulder = middle(stances.map { it.shoulder }),
                    torso = middle(stances.map { it.torso }),
                ),
            )
        }
    }

    /** The prayer is over. Every rakaa counted; none if counting never began. */
    fun finish(): List<Rakaa> = tracker?.finish().orEmpty()

    private fun middle(values: List<Float>): Float = values.sorted()[values.size / 2]

    companion object {
        /** How long the body has to stand ready before counting begins. */
        const val READY_MS = 2000L

        /** How long a misreading may last without starting that wait again. */
        const val GRACE_MS = 300L
    }
}
