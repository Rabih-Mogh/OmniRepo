package app.safeguard.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import app.safeguard.core.Book
import app.safeguard.core.Change
import app.safeguard.core.Presets
import app.safeguard.core.Rules
import app.safeguard.core.Stamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * What the app remembers: the rules, the changes waiting to loosen them, the entries that
 * were only just added, and how long each limit has been used today. Kept in the app's own preferences file; the screens and the
 * watching service both read it from here. Used from the main thread only.
 */
object Store {

    /** Today's use of each limit, in milliseconds, by the limit's id. */
    data class Used(val day: String, val millis: Map<String, Long>)

    private val _book = MutableStateFlow(Book())
    val book: StateFlow<Book> = _book.asStateFlow()

    private val _used = MutableStateFlow(Used("", emptyMap()))
    val used: StateFlow<Used> = _used.asStateFlow()

    private var prefs: SharedPreferences? = null

    /** The time of day, which the working hours go by. Replaced in tests. */
    internal var clock: () -> LocalDateTime = LocalDateTime::now

    // The moment last looked at, and the running time at which the waits were last written down.
    private var last: Stamp? = null
    private var written = 0L

    /** Reads what was kept, the first time it is called. */
    fun open(context: Context) {
        if (prefs == null) load(context)
    }

    internal fun load(context: Context) {
        val p = context.applicationContext.getSharedPreferences("safeguard", Context.MODE_PRIVATE)
        prefs = p
        val kept = p.getString("rules", null)?.let { Codec.rules(JSONObject(it)) }
        _book.value = if (kept == null) {
            // A first run starts with the three limits most people come for and the usual working
            // hours, and gives an hour in which those limits can be set as one wants them.
            Book.starting(Rules(limits = Presets.limits, work = Presets.working), now(context))
        } else {
            val pending = p.getString("pending", null)?.let { Codec.pending(JSONArray(it)) }.orEmpty()
            val fresh = p.getString("fresh", null)?.let { Codec.pending(JSONArray(it)) }.orEmpty()
            Book(kept, pending, fresh)
        }
        _used.value = p.getString("used", null)?.let { text ->
            val json = JSONObject(text)
            val millis = json.getJSONObject("millis")
            Used(json.getString("day"), millis.keys().asSequence().associateWith(millis::getLong))
        } ?: Used("", emptyMap())
        last = null
        written = 0
    }

    /**
     * Asks for [change]. One that has to wait joins the waiting changes instead of
     * happening, and the answer is whether this one did.
     */
    fun ask(context: Context, change: Change): Boolean {
        open(context)
        val before = _book.value.at(now(context), clock())
        val after = before.ask(change, now(context), clock())
        _book.value = after
        write()
        return after.pending.any { it.change == change } && before.pending.none { it.change == change }
    }

    /**
     * Whether [change] would be turned away just now for loosening something during the
     * working hours.
     */
    fun held(context: Context, change: Change): Boolean {
        open(context)
        // As things stand this moment: what could be put back a moment ago may no longer be.
        return _book.value.at(now(context), clock()).held(change, clock())
    }

    /** When the working hours that hold just now end; null when none do. */
    fun workEnds(): LocalDateTime? = clock().let { now -> _book.value.rules.work?.takeIf { it.holds(now) }?.until(now) }

    /** Withdraws a waiting [change]. */
    fun cancel(context: Context, change: Change) {
        open(context)
        _book.value = _book.value.cancel(change)
        write()
    }

    /** Moves the waiting changes on to this moment, and applies the ones whose wait is over. */
    fun tick(context: Context) {
        open(context)
        val before = _book.value
        if (before.pending.isEmpty() && before.fresh.isEmpty()) return
        val now = now(context)
        val after = before.at(now, clock())
        _book.value = after
        // The clock was set by hand if it moved differently from the phone's running time.
        val jumped = last?.let { it.boot == now.boot && abs((now.wall - it.wall) - (now.elapsed - it.elapsed)) > 5_000 } ?: false
        last = now
        // Written down when something changed, right after the clock is set (or a restart
        // would count the jump as time waited), and otherwise twice a minute.
        val changed = after.rules != before.rules || after.pending.size != before.pending.size || after.fresh.size != before.fresh.size
        if (changed || jumped || now.elapsed - written > 30_000 || now.elapsed < written) write()
    }

    fun usedSeconds(limit: String): Long = (today().millis[limit] ?: 0) / 1000

    /** How many times today something kept under [name] was counted: scrolling on through short videos, say. */
    fun counted(name: String): Long = today().millis[name] ?: 0

    /** Counts one more of what is kept under [name] for today. It shares the day's record with the limits' time. */
    fun count(context: Context, name: String) = spend(context, name, 1)

    /** Adds [millis] of use to [limit]'s day. */
    fun spend(context: Context, limit: String, millis: Long) {
        open(context)
        if (millis <= 0) return
        val used = today()
        _used.value = used.copy(millis = used.millis + (limit to (used.millis[limit] ?: 0) + millis))
        prefs?.edit()?.putString("used", JSONObject().put("day", _used.value.day).put("millis", JSONObject(_used.value.millis)).toString())?.apply()
    }

    // A new day starts from nothing.
    private fun today(): Used {
        val day = LocalDate.now().toString()
        return _used.value.takeIf { it.day == day } ?: Used(day, emptyMap()).also { _used.value = it }
    }

    private fun write() {
        val book = _book.value
        prefs?.edit()
            ?.putString("rules", Codec.write(book.rules).toString())
            ?.putString("pending", Codec.write(book.pending).toString())
            ?.putString("fresh", Codec.write(book.fresh).toString())
            ?.apply()
        written = SystemClock.elapsedRealtime()
    }

    private fun now(context: Context) = Stamp(
        wall = System.currentTimeMillis(),
        elapsed = SystemClock.elapsedRealtime(),
        boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0),
    )
}
