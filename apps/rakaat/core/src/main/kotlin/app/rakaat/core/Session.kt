package app.rakaat.core

/**
 * One go at counting, from the phone being stood up to Finish. Nothing has to be touched
 * in between: a prayer begins at its opening takbir and ends at its salam.
 *
 * First it waits for the body to be standing in view with room for sujud, facing any way.
 * Once that has held for [READY_MS] it takes the stance, and from then on it is [poised]:
 * the hands going up for the takbir begin the prayer. A prayer whose takbir wasn't seen
 * begins at its first ruku instead, timed from when the body stood for it. For as long as
 * nothing has begun, the stance is taken again every time the body has stood ready for
 * another [READY_MS], so stepping nearer or further before the takbir does no harm.
 *
 * The salam ends the prayer, and the next one begins at its own takbir, so several prayers
 * made one after the other each come out on their own. When a prayer has ended and nobody
 * has been in view for [LEAVE_MS], there is nothing more to wait for: [left].
 *
 * Between prayers the four positions can be shown once ([teach]): standing, a bow, a
 * sujud and a sitting, each held still. From then on a position is told by which of those
 * the picture is like, until the phone is leant another way, which is taken for its
 * having been moved.
 *
 * @param careful whether every position is asked to last longer before it is believed,
 *   and the pictures are taken to come slower
 * @param taught the positions as shown before from where the phone still stands
 */
class Session(private val careful: Boolean = false, taught: Taught? = null) {
    /** The prayer being followed or waited for. Null until the body has stood ready. */
    var tracker: Tracker? = null
        private set

    /** The four positions as they were shown from where the phone stands. Null until they have been, and again once the phone is moved. */
    var taught: Taught? = taught
        private set

    /** The positions being shown, while they are. */
    var lesson: Lesson? = null
        private set

    /** Whether the positions are to be shown: from [teach] until the last is, or [skip]. */
    var teaching = false
        private set

    /** How many positions have been shown since counting began, so each can be marked with a sound. */
    var shown = 0
        private set

    /** What is in the way of counting. Only looked at while no prayer is being followed. */
    var hint = Hint.NOBODY
        private set

    /** How far through the wait for the stance, 0 to 1. Stays at 1 once it has been taken. */
    var ready = 0f
        private set

    /** The prayers that have ended with their salam, in the order they were made. */
    val ended: List<Followed> get() = closed

    /** Whether a prayer is being followed: its takbir has been seen, or failing that its first ruku. */
    val counting: Boolean get() = tracker?.active == true

    /** Whether everything is ready and the takbir is all that is waited for. */
    val poised: Boolean get() = tracker != null && !counting

    /** Whether a prayer has ended and nobody has been in view since for [LEAVE_MS]. */
    val left: Boolean get() = closed.isNotEmpty() && !counting && now - seenAt > LEAVE_MS

    private val closed = mutableListOf<Followed>()
    private var goodSince = -1L
    private var badSince = -1L
    private var raisedAt: Long? = null
    private val raise = Tracker.Raise()
    private val stances = mutableListOf<Stance>()
    private var now = 0L
    private var seenAt = 0L

    /** Whether the lips are seen moving in the prayer being made. */
    val speaking: Boolean get() = tracker?.takeIf { it.active }?.speaking == true

    /** The next picture: when it was taken, in milliseconds, what was made of it, and what else it showed. */
    fun see(at: Long, pose: Pose?, sight: Sight = Sight.NONE) {
        // Everything is read from the picture as a level camera would have taken it.
        val seen = pose?.upright()
        val body = seen?.body()
        now = at
        if (body != null || closed.isEmpty()) seenAt = at
        moved(pose)
        if (teaching && !counting) {
            teach(at, pose, seen, body)
            return
        }
        tracker?.let {
            it.feed(at, body, sight)
            if (it.salamAt != null) {
                close(it)
                // The next prayer is waited for from where this one ended, sitting.
                tracker = Tracker(it.stance, standing = false, careful = careful)
                restart(at)
                return
            }
            if (it.active) return
        }
        await(at, pose, seen, body)
    }

    /** No prayer is being followed: looks for the body standing ready, and takes its stance. */
    private fun await(at: Long, pose: Pose?, seen: Pose?, body: Body?) {
        // What fits in the picture is asked of the picture as it was taken.
        val found = pose.hint()
        val standing = body?.takeIf { found == Hint.GOOD }?.let {
            Stance.of(it, seen?.spread() ?: 0f, seen?.toward(), seen?.level, seen?.focal ?: (LENS * maxOf(seen?.width ?: 0f, seen?.height ?: 0f)))
        }
        if (body == null || standing == null) {
            // One misread picture doesn't start the wait again.
            if (badSince < 0) badSince = at
            if (goodSince < 0 || at - badSince > GRACE_MS) {
                hint = if (found == Hint.GOOD) Hint.CUT_OFF else found
                goodSince = -1
                raisedAt = null
                raise.reset()
                stances.clear()
                if (tracker == null) ready = 0f
            }
            return
        }
        badSince = -1
        hint = Hint.GOOD
        if (goodSince < 0) goodSince = at
        // A takbir made while still waiting is the prayer's all the same. The hands have to
        // stay up as long here as anywhere: one picture misread while getting into place is none.
        val up = raise.see(at, body.raised)
        if (raisedAt == null) raisedAt = up
        stances += standing
        if (tracker == null) ready = ((at - goodSince) / READY_MS.toFloat()).coerceIn(0f, 1f)
        if (at - goodSince < READY_MS) return
        // With a stance already taken and the hands on their way up, this is no time to take another.
        if (tracker == null || (raisedAt == null && !raise.begun)) {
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
                span = middle(stances.map { it.span }),
                taught = taught,
            )
            tracker = Tracker(taken, takbir = raisedAt, careful = careful)
            ready = 1f
        }
        restart(at)
    }

    /** The positions are to be shown now. Nothing happens while a prayer is being followed. */
    fun teach() {
        if (counting) return
        teaching = true
        lesson = null
    }

    /** They aren't to be shown after all. What was shown before, if anything, stays. */
    fun skip() {
        teaching = false
        lesson = null
    }

    /** Showing the positions: first the stance is taken as for a prayer, then each is waited for. */
    private fun teach(at: Long, pose: Pose?, seen: Pose?, body: Body?) {
        val stance = tracker?.stance
        if (stance == null) {
            await(at, pose, seen, body)
            // A takbir made meanwhile is a prayer begun, and the showing is off.
            if (counting) teaching = false
            return
        }
        // The lesson starts from the plain stance, whatever was shown before.
        val lesson = lesson ?: Lesson(stance.copy(taught = null)).also { lesson = it }
        if (lesson.see(at, body)) shown++
        val learnt = lesson.taught ?: return
        taught = learnt.copy(lift = pose?.lift)
        teaching = false
        this.lesson = null
        // The next prayer is waited for afresh, standing, with what was shown.
        tracker = null
        ready = 0f
        hint = Hint.NOT_STANDING
        restart(at)
    }

    /** A phone leant another way than when the positions were shown has been moved: they are let go. */
    private fun moved(pose: Pose?) {
        val then = taught?.lift ?: return
        val lift = pose?.lift ?: return
        if (kotlin.math.abs(lift - then) > MOVED) taught = null
    }

    /** Starts the wait for the next stance from this picture. */
    private fun restart(at: Long) {
        goodSince = -1
        badSince = -1
        raisedAt = null
        raise.reset()
        stances.clear()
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
        /** How long the body has to stand ready before its stance is taken. */
        const val READY_MS = 2000L

        /** How long a misreading may last without starting that wait again. */
        const val GRACE_MS = 300L

        /** How long nobody has to be in view, after a prayer has ended, for counting to be over. */
        const val LEAVE_MS = 90_000L

        /**
         * A phone camera's lens is about this far from its picture, in lengths of the
         * picture's longer side. Used when the phone doesn't say.
         */
        const val LENS = 0.85f

        /** How many degrees the phone's lean may change before it is taken to have been moved. */
        const val MOVED = 4f
    }
}
