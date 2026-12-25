package app.rakaat.camera

import app.rakaat.core.Check
import app.rakaat.core.Followed
import app.rakaat.core.Hint
import app.rakaat.core.Lesson
import app.rakaat.core.Pose
import app.rakaat.core.Posture
import app.rakaat.core.Session
import app.rakaat.core.Steps
import app.rakaat.core.Tape
import app.rakaat.core.Taught
import app.rakaat.core.body
import app.rakaat.core.Limits
import app.rakaat.core.shortfalls
import app.rakaat.data.Prayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The count in progress. It lives outside the screen, so it carries on through the phone
 * being turned, and it is fed from the camera's own thread.
 */
object Live {
    /** What the screen shows of it. */
    data class View(
        /** Whether the count is on the screen: a prayer is being made, or one has ended and the next hasn't begun. */
        val counting: Boolean = false,
        val hint: Hint = Hint.NOBODY,
        val ready: Float = 0f,
        /** Whether all is ready and the takbir is what is waited for. */
        val poised: Boolean = false,
        /** The rakaat of the prayer being made, or of the one just ended while the next hasn't begun. */
        val count: Int = 0,
        val posture: Posture = Posture.STANDING,
        val seeing: Boolean = false,
        /** What has been seen of the rakaa in progress. */
        val steps: Steps = Steps(),
        /** The same of the last rakaa finished, as it ended. Null before the first. */
        val finished: Steps? = null,
        /** Whether the prayer's opening takbir was seen. */
        val takbir: Boolean = false,
        /** Whether the body has sat, since the last rakaa finished, for as long as a tashahhud takes. */
        val tashahhud: Boolean = false,
        /** Whether the prayer on the screen ended with its salam. */
        val salam: Boolean = false,
        /** The last rakaa finished in this prayer that was short of something: its number and what. */
        val shortRakaa: Int = 0,
        val short: List<Check> = emptyList(),
        /** How long the prayer just ended took, to its salam. Null while a prayer is being made. */
        val endedMs: Long? = null,
        /** How many prayers have ended with their salam since counting began. */
        val ended: Int = 0,
        /** How long the prayer being made has taken so far. Null until something of it has been seen. */
        val elapsedMs: Long? = null,
        /** The last picture as it was read, to draw the body over the camera's view. */
        val pose: Pose? = null,
        /** Whether a prayer has ended and nobody has been in view for a while since: counting is over. */
        val left: Boolean = false,
        /** The position the pictures are showing that isn't believed yet, and how far through its wait it is. */
        val reading: Posture? = null,
        val sure: Float = 0f,
        /** Whether the four positions are being shown, and which is waited for once the body has stood ready. */
        val teaching: Boolean = false,
        val step: Lesson.Step? = null,
        /** How far through holding that position still, and whether it has been waited for too long. */
        val held: Float = 0f,
        val stuck: Boolean = false,
        /** How many positions have been taken since the camera opened, so each can be marked with a sound. */
        val shown: Int = 0,
        /** Whether positions are read by what was shown from where the phone stands. */
        val taught: Boolean = false,
    )

    private val _view = MutableStateFlow(View())
    val view: StateFlow<View> = _view.asStateFlow()

    private var session: Session? = null

    /**
     * The positions as they were last shown. They outlast a count, so a prayer made after
     * Finish is read by them too, until the phone is moved or the app is closed.
     */
    var taught: Taught? = null
        private set

    /** The clock's time at the camera's first picture, and that picture's own time. */
    private var clockAt = 0L
    private var firstAt = -1L

    /** What was shown is let go, as when the app is closed. */
    @Synchronized
    internal fun forget() {
        taught = null
    }

    /** @param careful whether every position is asked to last longer before it is believed */
    @Synchronized
    fun begin(careful: Boolean = false) {
        session = Session(careful, taught)
        firstAt = -1
        _view.value = View(taught = taught != null)
    }

    /** The four positions are to be shown, once the body has stood ready. Not while a prayer is being made. */
    @Synchronized
    fun teach() {
        val session = session ?: return
        session.teach()
        if (!session.teaching) return
        Trace.mark(Tape.Mark.TEACH)
        _view.value = _view.value.copy(teaching = true, step = null, held = 0f, stuck = false)
    }

    /** They aren't to be shown after all. */
    @Synchronized
    fun skip() {
        val session = session ?: return
        if (!session.teaching) return
        session.skip()
        Trace.mark(Tape.Mark.SKIP)
        _view.value = _view.value.copy(teaching = false, step = null, held = 0f, stuck = false)
    }

    /** The next picture: when it was taken, in milliseconds since the phone started, and what was made of it. */
    @Synchronized
    fun see(at: Long, pose: Pose?) {
        val session = session ?: return
        if (firstAt < 0) {
            firstAt = at
            clockAt = System.currentTimeMillis()
        }
        Trace.write(at, pose)
        session.see(at, pose)
        taught = session.taught
        val lesson = session.lesson
        // The prayer being made, from its takbir on.
        val tracker = session.tracker?.takeIf { it.active }
        val body = pose?.body()
        // After a salam the prayer it ended stays on the screen until the next one begins.
        val last = session.ended.lastOrNull()?.takeIf { tracker == null }
        val rakaat = last?.rakaat ?: tracker?.rakaat.orEmpty()
        val steps = tracker?.steps ?: Steps()
        val short = if (tracker == null) null else shortfalls(rakaat, more = steps.stood).lastOrNull()
        _view.value = View(
            counting = tracker != null || last != null,
            hint = session.hint,
            ready = session.ready,
            poised = session.poised && last == null,
            count = last?.rakaat?.size ?: tracker?.count ?: 0,
            posture = tracker?.posture ?: Posture.STANDING,
            seeing = body != null,
            steps = steps,
            finished = rakaat.lastOrNull()?.let { Steps(it.ruku != null, it.sujud.size, it.sat, stood = true, rose = it.rose) },
            takbir = last?.takbir ?: (tracker?.takbirAt != null),
            tashahhud = (rakaat.lastOrNull()?.restMs ?: 0) >= Limits.TASHAHHUD_MS,
            salam = last?.salam == true,
            shortRakaa = short?.first ?: 0,
            short = short?.second.orEmpty(),
            endedMs = last?.let { it.to - it.from },
            ended = session.ended.size,
            elapsedMs = tracker?.let { (at - it.from).coerceAtLeast(0) },
            pose = pose?.takeIf { body != null },
            left = session.left,
            reading = tracker?.pending?.takeIf { it != tracker.posture },
            sure = tracker?.sure ?: 0f,
            teaching = session.teaching,
            step = lesson?.step,
            held = lesson?.held ?: 0f,
            stuck = lesson?.stuck == true,
            shown = session.shown,
            taught = session.taught != null,
        )
    }

    /** The prayers that have ended with their salam so far, so they can be kept before Finish. */
    @Synchronized
    fun ended(): List<Prayer> = session?.ended.orEmpty().map(::prayer)

    /** Finish. Gives every prayer that had a rakaa counted, in the order they were made. */
    @Synchronized
    fun end(): List<Prayer> {
        val session = session ?: return emptyList()
        this.session = null
        return session.finish().map(::prayer)
    }

    private fun prayer(followed: Followed) = Prayer(
        startedAt = clockAt + (followed.from - firstAt),
        lengthMs = followed.to - followed.from,
        rakaat = followed.rakaat,
        takbir = followed.takbir,
        salam = followed.salam,
        course = followed.course,
    )
}
