package app.rakaat.camera

import app.rakaat.core.Check
import app.rakaat.core.Followed
import app.rakaat.core.Hint
import app.rakaat.core.Pose
import app.rakaat.core.Posture
import app.rakaat.core.Session
import app.rakaat.core.Steps
import app.rakaat.core.body
import app.rakaat.core.missed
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
        val counting: Boolean = false,
        val hint: Hint = Hint.NOBODY,
        val ready: Float = 0f,
        /** The rakaat of the prayer being made, or of the one just ended while the next hasn't begun. */
        val count: Int = 0,
        val posture: Posture = Posture.STANDING,
        val seeing: Boolean = false,
        /** What has been seen of the rakaa in progress. */
        val steps: Steps = Steps(),
        /** The same of the last rakaa finished, as it ended. Null before the first. */
        val finished: Steps? = null,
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
    )

    private val _view = MutableStateFlow(View())
    val view: StateFlow<View> = _view.asStateFlow()

    private var session: Session? = null

    /** The clock's time at the camera's first picture, and that picture's own time. */
    private var clockAt = 0L
    private var firstAt = -1L

    @Synchronized
    fun begin() {
        session = Session()
        firstAt = -1
        _view.value = View()
    }

    /** The next picture: when it was taken, in milliseconds since the phone started, and what was made of it. */
    @Synchronized
    fun see(at: Long, pose: Pose?) {
        val session = session ?: return
        if (firstAt < 0) {
            firstAt = at
            clockAt = System.currentTimeMillis()
        }
        session.see(at, pose)
        val tracker = session.tracker
        val body = pose?.body()
        // After a salam the prayer it ended stays on the screen until the next one begins.
        val last = session.ended.lastOrNull()?.takeIf { tracker?.active == false }
        val short = tracker?.rakaat?.withIndex()?.lastOrNull { it.value.missed().isNotEmpty() }
        _view.value = View(
            counting = session.counting,
            hint = session.hint,
            ready = session.ready,
            count = last?.rakaat?.size ?: tracker?.count ?: 0,
            posture = tracker?.posture ?: Posture.STANDING,
            seeing = body != null,
            steps = if (last != null) Steps() else tracker?.steps ?: Steps(),
            finished = (last?.rakaat ?: tracker?.rakaat)?.lastOrNull()?.let { Steps(it.ruku != null, it.sujud.size, it.sat) },
            shortRakaa = if (last != null || short == null) 0 else short.index + 1,
            short = if (last != null || short == null) emptyList() else short.value.missed(),
            endedMs = last?.let { it.to - it.from },
            ended = session.ended.size,
            elapsedMs = if (last != null) null else tracker?.takeIf { it.active }?.let { (at - it.from).coerceAtLeast(0) },
            pose = pose?.takeIf { body != null },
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
