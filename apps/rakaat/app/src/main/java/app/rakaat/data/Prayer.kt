package app.rakaat.data

import app.rakaat.core.Figure
import app.rakaat.core.Noted
import app.rakaat.core.Posture
import app.rakaat.core.Rakaa
import app.rakaat.core.Ruku
import app.rakaat.core.Spot
import app.rakaat.core.Stretch
import app.rakaat.core.noted
import org.json.JSONArray
import org.json.JSONObject

/**
 * A prayer that was counted.
 *
 * @param startedAt when it began, as the clock's milliseconds; also what tells one prayer from another
 * @param lengthMs how long it took
 * @param takbir whether it is timed from its takbir; from its first standing if not
 * @param salam whether it is timed to its salam; to when counting stopped if not
 * @param course the whole of it, position by position; empty for a prayer kept before this was
 * @param time whose prayer time it began in, as the Prayer Times app names it; null when that wasn't to be had
 * @param answers what whoever prayed has said of the parts the camera didn't see, by [Noted.key]:
 *   true that the part was made, false that it was left out. What the camera read is kept as it was
 */
data class Prayer(
    val startedAt: Long,
    val lengthMs: Long,
    val rakaat: List<Rakaa>,
    val takbir: Boolean = false,
    val salam: Boolean = false,
    val course: List<Stretch> = emptyList(),
    val time: String? = null,
    val answers: Map<String, Boolean> = emptyMap(),
) {
    /** Everything the camera found to note in it, in the order it was made. */
    val noted: List<Noted> get() = noted(rakaat, takbir, salam)

    /** How many things there are to note in it: what was found, less what was answered as made. */
    val faults: Int get() = noted.count { answers[it.key] != true }
}

/** Prayers to and from the text they are kept as. */
object Codec {
    fun write(prayers: List<Prayer>): String = JSONArray().apply {
        prayers.forEach { prayer ->
            put(
                JSONObject()
                    .put("startedAt", prayer.startedAt)
                    .put("lengthMs", prayer.lengthMs)
                    .put("takbir", prayer.takbir)
                    .put("salam", prayer.salam)
                    .putOpt("time", prayer.time)
                    .apply { if (prayer.answers.isNotEmpty()) put("answers", JSONObject().apply { prayer.answers.forEach { (key, made) -> put(key, made) } }) }
                    .put("rakaat", JSONArray().apply { prayer.rakaat.forEach { put(rakaa(it)) } })
                    // Each stretch as three numbers: the position, how long, and which rakaa.
                    .put("course", JSONArray().apply { prayer.course.forEach { put(it.posture.ordinal).put(it.ms).put(it.rakaa) } }),
            )
        }
    }.toString()

    /** Reads what [write] wrote. Anything that can't be read is left out. */
    fun read(text: String): List<Prayer> = try {
        val array = JSONArray(text)
        (0 until array.length()).mapNotNull { i ->
            try {
                val o = array.getJSONObject(i)
                val rakaat = o.getJSONArray("rakaat")
                Prayer(
                    startedAt = o.getLong("startedAt"),
                    lengthMs = o.getLong("lengthMs"),
                    rakaat = (0 until rakaat.length()).map { rakaa(rakaat.getJSONObject(it)) },
                    takbir = o.optBoolean("takbir"),
                    salam = o.optBoolean("salam"),
                    course = o.optJSONArray("course")?.let { at ->
                        val postures = Posture.entries
                        (0 until at.length() / 3).mapNotNull { n ->
                            postures.getOrNull(at.getInt(3 * n))?.let { Stretch(it, at.getLong(3 * n + 1), at.getInt(3 * n + 2)) }
                        }
                    }.orEmpty(),
                    time = if (o.has("time")) o.getString("time") else null,
                    answers = o.optJSONObject("answers")?.let { at -> at.keys().asSequence().associateWith { at.getBoolean(it) } }.orEmpty(),
                )
            } catch (_: Exception) {
                null
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun rakaa(rakaa: Rakaa) = JSONObject()
        .put("rose", rakaa.rose)
        .put("sat", rakaa.sat)
        .put("sujud", JSONArray(rakaa.sujud))
        .put("ms", rakaa.ms)
        .putOpt("stood", rakaa.stoodMs)
        .putOpt("roseMs", rakaa.roseMs)
        .putOpt("satMs", rakaa.satMs)
        .putOpt("rest", rakaa.restMs)
        .putOpt("spoke", rakaa.spokeMs)
        .putOpt("restSpoke", rakaa.restSpokeMs)
        .apply {
            rakaa.ruku?.let { ruku ->
                put(
                    "ruku",
                    JSONObject()
                        .putOpt("tilt", ruku.tilt?.toDouble())
                        .putOpt("knee", ruku.knee?.toDouble())
                        .putOpt("head", ruku.head?.toDouble())
                        .putOpt("reach", ruku.reach?.toDouble())
                        .put("holdMs", ruku.holdMs)
                        .put("about", ruku.about)
                        .putOpt("figure", ruku.figure?.let { figure -> JSONArray().apply { figure.joints.forEach { put(it.x.toDouble()).put(it.y.toDouble()) } } }),
                )
            }
        }

    private fun rakaa(o: JSONObject): Rakaa {
        val sujud = o.getJSONArray("sujud")
        fun time(name: String) = if (o.has(name)) o.getLong(name) else null
        return Rakaa(
            ruku = o.optJSONObject("ruku")?.let { r ->
                fun number(name: String) = if (r.has(name)) r.getDouble(name).toFloat() else null
                Ruku(
                    tilt = number("tilt"),
                    knee = number("knee"),
                    head = number("head"),
                    reach = number("reach"),
                    holdMs = r.getLong("holdMs"),
                    figure = r.optJSONArray("figure")?.let { at ->
                        fun spot(i: Int) = Spot(at.getDouble(2 * i).toFloat(), at.getDouble(2 * i + 1).toFloat())
                        Figure(spot(0), spot(1), spot(2), spot(3), spot(4), spot(5), spot(6), spot(7))
                    },
                    about = r.optBoolean("about"),
                )
            },
            rose = o.getBoolean("rose"),
            sujud = (0 until sujud.length()).map { sujud.getLong(it) },
            sat = o.getBoolean("sat"),
            ms = o.optLong("ms"),
            stoodMs = time("stood"),
            roseMs = time("roseMs"),
            satMs = time("satMs"),
            restMs = time("rest"),
            spokeMs = time("spoke"),
            restSpokeMs = time("restSpoke"),
        )
    }
}
