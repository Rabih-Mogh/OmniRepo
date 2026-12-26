package app.spark.data

import android.content.Context
import app.spark.core.Course
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The learner's paths: for each thing they asked to learn, the lessons planned for it and
 * how many of them have been written. Kept in a file of the app's own, since a path
 * outlives the packs its lessons arrive in.
 */
object Courses {
    private val _all = MutableStateFlow<List<Course>>(emptyList())

    /** Every path, in the order they were planned. One with no parts stands for a wish that needs none. */
    val all: StateFlow<List<Course>> = _all.asStateFlow()

    private var file: File? = null

    /** Reads the paths kept, the first time it is called. */
    fun open(context: Context) {
        if (file == null) load(context)
    }

    internal fun load(context: Context) {
        val kept = File(context.applicationContext.filesDir, "paths.json")
        file = kept
        _all.value = try {
            val all = JSONArray(kept.readText())
            (0 until all.length()).map { i ->
                val json = all.getJSONObject(i)
                val parts = json.getJSONArray("parts")
                Course(
                    id = json.getString("id"),
                    wish = json.getString("wish"),
                    title = json.getString("title"),
                    parts = (0 until parts.length()).map { parts.getJSONObject(it).let { part -> Course.Part(part.getString("title"), part.getString("aim")) } },
                    written = json.getInt("written"),
                )
            }
        } catch (_: Exception) {
            // No file yet, or one that can't be read: start with no paths sooner than not start.
            emptyList()
        }
    }

    /** Keeps a path newly planned. It takes the place of any path planned for the same wish. */
    @Synchronized
    fun add(course: Course) = save(_all.value.filterNot { it.wish.equals(course.wish, ignoreCase = true) } + course)

    /** Notes that [part] of the path [id] has been written, so the part after it is the next. */
    @Synchronized
    fun wrote(id: String, part: Int) = save(_all.value.map { if (it.id == id && part > it.written) it.copy(written = part) else it })

    private fun save(all: List<Course>) {
        _all.value = all
        val json = JSONArray(
            all.map { course ->
                JSONObject().put("id", course.id).put("wish", course.wish).put("title", course.title).put("written", course.written)
                    .put("parts", JSONArray(course.parts.map { JSONObject().put("title", it.title).put("aim", it.aim) }))
            },
        )
        try {
            file?.writeText(json.toString())
        } catch (_: Exception) {
            // No room to write: the paths are kept for as long as the app stays open.
        }
    }
}
