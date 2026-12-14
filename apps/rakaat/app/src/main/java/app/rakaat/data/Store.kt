package app.rakaat.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** What the app keeps on the phone: the prayers counted, newest first, and which camera to use. */
object Store {
    private const val KEPT = 60
    private const val PREFS = "rakaat"
    private const val FRONT = "front"

    private val _prayers = MutableStateFlow<List<Prayer>>(emptyList())
    val prayers: StateFlow<List<Prayer>> = _prayers.asStateFlow()

    /** The front camera, so the count can be read off the screen while the phone watches. */
    private val _front = MutableStateFlow(true)
    val front: StateFlow<Boolean> = _front.asStateFlow()

    /** Where Prayer Times is asked, which may take a moment when that app has to be woken. */
    internal var worker: Executor = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(context.filesDir, "prayers.json")
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun open(context: Context) {
        val file = file(context)
        _prayers.value = if (file.exists()) Codec.read(file.readText()) else emptyList()
        _front.value = prefs(context).getBoolean(FRONT, true)
        name(context)
    }

    /** Keeps a prayer, in place of what was kept of it before. The oldest go once there are more than sixty. */
    fun add(context: Context, prayer: Prayer) {
        // What it was found to be called stays with it when it is kept again.
        val time = prayer.time ?: _prayers.value.firstOrNull { it.startedAt == prayer.startedAt }?.time
        save(context, (_prayers.value.filter { it.startedAt != prayer.startedAt } + prayer.copy(time = time)).sortedByDescending { it.startedAt }.take(KEPT))
        name(context)
    }

    /**
     * Asks Prayer Times whose time each prayer began in, for those it hasn't been asked
     * about or couldn't say, and keeps the answers. Asked again each time, since that app
     * may have been put on the phone, or told where the phone is, since the last.
     */
    private fun name(context: Context) {
        val app = context.applicationContext
        val unnamed = _prayers.value.filter { it.time == null }.map { it.startedAt }
        if (unnamed.isEmpty()) return
        worker.execute {
            val found = unnamed.mapNotNull { at -> Times.at(app, at)?.let { at to it } }.toMap()
            if (found.isNotEmpty()) save(app, _prayers.value.map { prayer -> found[prayer.startedAt]?.let { prayer.copy(time = it) } ?: prayer })
        }
    }

    fun remove(context: Context, prayer: Prayer) = save(context, _prayers.value.filter { it.startedAt != prayer.startedAt })

    fun useFront(context: Context, front: Boolean) {
        _front.value = front
        prefs(context).edit().putBoolean(FRONT, front).apply()
    }

    @Synchronized
    private fun save(context: Context, prayers: List<Prayer>) {
        _prayers.value = prayers
        file(context).writeText(Codec.write(prayers))
    }
}
