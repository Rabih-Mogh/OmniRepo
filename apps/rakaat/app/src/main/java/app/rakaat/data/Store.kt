package app.rakaat.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** What the app keeps on the phone: the prayers counted, newest first, which camera to use and how it reads. */
object Store {
    private const val KEPT = 60
    private const val PREFS = "rakaat"
    private const val FRONT = "front"
    private const val CAREFUL = "careful"
    private const val RECORD = "record"
    private const val LIPS = "lips"
    private const val MAT = "mat"

    private val _prayers = MutableStateFlow<List<Prayer>>(emptyList())
    val prayers: StateFlow<List<Prayer>> = _prayers.asStateFlow()

    /** The front camera, so the count can be read off the screen while the phone watches. */
    private val _front = MutableStateFlow(true)
    val front: StateFlow<Boolean> = _front.asStateFlow()

    /** Reading with the larger model and believing a change later: slower, and surer. */
    private val _careful = MutableStateFlow(false)
    val careful: StateFlow<Boolean> = _careful.asStateFlow()

    /** Whether the next prayer is to be recorded, as numbers (see Trace). */
    private val _record = MutableStateFlow(false)
    val record: StateFlow<Boolean> = _record.asStateFlow()

    /** Whether the lips are watched, for which the camera's pictures are read finer. */
    private val _lips = MutableStateFlow(true)
    val lips: StateFlow<Boolean> = _lips.asStateFlow()

    /** Whether the prayer mat is looked for, so that its head end can say when the body is down on it. */
    private val _mat = MutableStateFlow(true)
    val mat: StateFlow<Boolean> = _mat.asStateFlow()

    /** Where Prayer Times is asked, which may take a moment when that app has to be woken. */
    internal var worker: Executor = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(context.filesDir, "prayers.json")
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun open(context: Context) {
        val file = file(context)
        _prayers.value = if (file.exists()) Codec.read(file.readText()) else emptyList()
        _front.value = prefs(context).getBoolean(FRONT, true)
        _careful.value = prefs(context).getBoolean(CAREFUL, false)
        _record.value = prefs(context).getBoolean(RECORD, false)
        _lips.value = prefs(context).getBoolean(LIPS, true)
        _mat.value = prefs(context).getBoolean(MAT, true)
        name(context)
    }

    /** Keeps a prayer, in place of what was kept of it before. The oldest go once there are more than sixty. */
    fun add(context: Context, prayer: Prayer) {
        // What it was found to be called stays with it when it is kept again.
        val before = _prayers.value.firstOrNull { it.startedAt == prayer.startedAt }
        val time = prayer.time ?: before?.time
        val answers = prayer.answers.ifEmpty { before?.answers.orEmpty() }
        save(context, (_prayers.value.filter { it.startedAt != prayer.startedAt } + prayer.copy(time = time, answers = answers)).sortedByDescending { it.startedAt }.take(KEPT))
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

    /**
     * Keeps what whoever prayed says of a part the camera didn't see: that it was made,
     * that it was left out, or nothing where [made] is null, which takes an answer back.
     */
    fun answer(context: Context, prayer: Prayer, key: String, made: Boolean?) = save(
        context,
        _prayers.value.map { kept ->
            when {
                kept.startedAt != prayer.startedAt -> kept
                made == null -> kept.copy(answers = kept.answers - key)
                else -> kept.copy(answers = kept.answers + (key to made))
            }
        },
    )

    fun remove(context: Context, prayer: Prayer) = save(context, _prayers.value.filter { it.startedAt != prayer.startedAt })

    fun useFront(context: Context, front: Boolean) {
        _front.value = front
        prefs(context).edit().putBoolean(FRONT, front).apply()
    }

    fun readCarefully(context: Context, careful: Boolean) {
        _careful.value = careful
        prefs(context).edit().putBoolean(CAREFUL, careful).apply()
    }

    fun recordNext(context: Context, record: Boolean) {
        _record.value = record
        prefs(context).edit().putBoolean(RECORD, record).apply()
    }

    fun watchLips(context: Context, lips: Boolean) {
        _lips.value = lips
        prefs(context).edit().putBoolean(LIPS, lips).apply()
    }

    fun useMat(context: Context, mat: Boolean) {
        _mat.value = mat
        prefs(context).edit().putBoolean(MAT, mat).apply()
    }

    @Synchronized
    private fun save(context: Context, prayers: List<Prayer>) {
        _prayers.value = prayers
        file(context).writeText(Codec.write(prayers))
    }
}
