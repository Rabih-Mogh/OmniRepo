package app.rakaat.camera

import app.rakaat.core.Body
import app.rakaat.core.Hint
import app.rakaat.core.Pose
import app.rakaat.core.Posture
import app.rakaat.core.Session
import app.rakaat.core.body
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
        val count: Int = 0,
        val posture: Posture = Posture.STANDING,
        val seeing: Boolean = false,
        /** The body in the last picture and the picture's size, to draw it over the camera's view. */
        val body: Body? = null,
        val width: Float = 0f,
        val height: Float = 0f,
    )

    private val _view = MutableStateFlow(View())
    val view: StateFlow<View> = _view.asStateFlow()

    private var session: Session? = null
    private var startedAt = 0L
    private var firstAt = 0L
    private var lastAt = 0L

    @Synchronized
    fun begin() {
        session = Session()
        _view.value = View()
    }

    /** The next picture: when it was taken, in milliseconds since the phone started, and what was made of it. */
    @Synchronized
    fun see(at: Long, pose: Pose?) {
        val session = session ?: return
        val was = session.counting
        session.see(at, pose)
        if (!was && session.counting) {
            startedAt = System.currentTimeMillis()
            firstAt = at
        }
        lastAt = at
        val tracker = session.tracker
        val body = pose?.body()
        _view.value = View(
            counting = session.counting,
            hint = session.hint,
            ready = session.ready,
            count = tracker?.count ?: 0,
            posture = tracker?.posture ?: Posture.STANDING,
            seeing = body != null,
            body = body,
            width = pose?.width ?: 0f,
            height = pose?.height ?: 0f,
        )
    }

    /** Finish. Gives the prayer, or null when no rakaa was counted. */
    @Synchronized
    fun end(): Prayer? {
        val session = session ?: return null
        this.session = null
        val rakaat = session.finish()
        return if (rakaat.isEmpty()) null else Prayer(startedAt, lastAt - firstAt, rakaat)
    }
}
