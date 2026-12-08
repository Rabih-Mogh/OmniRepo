package app.rakaat.data

import app.rakaat.core.Figure
import app.rakaat.core.Rakaa
import app.rakaat.core.Ruku
import app.rakaat.core.Spot
import org.json.JSONArray
import org.json.JSONObject

/**
 * A prayer that was counted.
 *
 * @param startedAt when counting began, as the clock's milliseconds; also what tells one prayer from another
 * @param lengthMs how long it was counted for
 */
data class Prayer(val startedAt: Long, val lengthMs: Long, val rakaat: List<Rakaa>)

/** Prayers to and from the text they are kept as. */
object Codec {
    fun write(prayers: List<Prayer>): String = JSONArray().apply {
        prayers.forEach { prayer ->
            put(
                JSONObject()
                    .put("startedAt", prayer.startedAt)
                    .put("lengthMs", prayer.lengthMs)
                    .put("rakaat", JSONArray().apply { prayer.rakaat.forEach { put(rakaa(it)) } }),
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
                Prayer(o.getLong("startedAt"), o.getLong("lengthMs"), (0 until rakaat.length()).map { rakaa(rakaat.getJSONObject(it)) })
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
        .apply {
            rakaa.ruku?.let { ruku ->
                put(
                    "ruku",
                    JSONObject()
                        .put("tilt", ruku.tilt.toDouble())
                        .putOpt("knee", ruku.knee?.toDouble())
                        .putOpt("head", ruku.head?.toDouble())
                        .putOpt("reach", ruku.reach?.toDouble())
                        .put("holdMs", ruku.holdMs)
                        .put("figure", JSONArray().apply { ruku.figure.joints.forEach { put(it.x.toDouble()).put(it.y.toDouble()) } }),
                )
            }
        }

    private fun rakaa(o: JSONObject): Rakaa {
        val sujud = o.getJSONArray("sujud")
        return Rakaa(
            ruku = o.optJSONObject("ruku")?.let { r ->
                val at = r.getJSONArray("figure")
                fun spot(i: Int) = Spot(at.getDouble(2 * i).toFloat(), at.getDouble(2 * i + 1).toFloat())
                fun number(name: String) = if (r.has(name)) r.getDouble(name).toFloat() else null
                Ruku(
                    tilt = r.getDouble("tilt").toFloat(),
                    knee = number("knee"),
                    head = number("head"),
                    reach = number("reach"),
                    holdMs = r.getLong("holdMs"),
                    figure = Figure(spot(0), spot(1), spot(2), spot(3), spot(4), spot(5), spot(6), spot(7)),
                )
            },
            rose = o.getBoolean("rose"),
            sujud = (0 until sujud.length()).map { sujud.getLong(it) },
            sat = o.getBoolean("sat"),
        )
    }
}
