package app.rakaat.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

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

    private fun file(context: Context) = File(context.filesDir, "prayers.json")
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun open(context: Context) {
        val file = file(context)
        _prayers.value = if (file.exists()) Codec.read(file.readText()) else emptyList()
        _front.value = prefs(context).getBoolean(FRONT, true)
    }

    /** Keeps a prayer, in place of what was kept of it before. The oldest go once there are more than sixty. */
    fun add(context: Context, prayer: Prayer) =
        save(context, (_prayers.value.filter { it.startedAt != prayer.startedAt } + prayer).sortedByDescending { it.startedAt }.take(KEPT))

    fun remove(context: Context, prayer: Prayer) = save(context, _prayers.value.filter { it.startedAt != prayer.startedAt })

    fun useFront(context: Context, front: Boolean) {
        _front.value = front
        prefs(context).edit().putBoolean(FRONT, front).apply()
    }

    private fun save(context: Context, prayers: List<Prayer>) {
        _prayers.value = prayers
        file(context).writeText(Codec.write(prayers))
    }
}
