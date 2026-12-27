package app.safeguard.data

import app.safeguard.core.Change
import app.safeguard.core.Hours
import app.safeguard.core.Limit
import app.safeguard.core.Listed
import app.safeguard.core.Pending
import app.safeguard.core.Presets
import app.safeguard.core.Rules
import app.safeguard.core.Stamp
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

/** The rules and the waiting changes as JSON, which is how they are kept on the phone. */
internal object Codec {

    fun write(rules: Rules): JSONObject = JSONObject()
        .put("limits", JSONArray(rules.limits.map(::write)))
        .put("sites", JSONArray(rules.sites))
        .put("keywords", JSONArray(rules.keywords))
        .put("apps", JSONArray(rules.apps))
        .put("wait", rules.waitHours)
        .put("locked", rules.locked)
        .put("safe", rules.safeSearch)
        .putOpt("feed", rules.feedSwipes)
        // Written even when there are none, to tell that from rules written before there were any.
        .put("work", rules.work?.let(::write) ?: JSONObject.NULL)
        .put("forever", JSONObject().also { kept -> for ((list, values) in rules.forever) kept.put(list.name, JSONArray(values)) })

    fun rules(json: JSONObject): Rules = Rules(
        limits = json.getJSONArray("limits").objects().map(::limit),
        sites = json.getJSONArray("sites").strings(),
        keywords = json.getJSONArray("keywords").strings(),
        apps = json.getJSONArray("apps").strings(),
        waitHours = json.getInt("wait"),
        locked = json.getBoolean("locked"),
        // Neither is there in what an older version wrote.
        safeSearch = json.optBoolean("safe", false),
        feedSwipes = if (json.has("feed")) json.getInt("feed") else null,
        // Rules kept by a version that had no working hours get the ones a new install starts with.
        work = if (json.has("work")) json.optJSONObject("work")?.let(::hours) else Presets.working,
        forever = json.optJSONObject("forever")?.let { kept ->
            kept.keys().asSequence().associate { Listed.valueOf(it) to kept.getJSONArray(it).strings() }.filterValues { it.isNotEmpty() }
        }.orEmpty(),
    )

    private fun write(limit: Limit): JSONObject = JSONObject()
        .put("id", limit.id)
        .put("name", limit.name)
        .put("apps", JSONArray(limit.apps))
        .put("sites", JSONArray(limit.sites))
        .putOpt("minutes", limit.minutesPerDay)
        .putOpt("hours", limit.hours?.let(::write))

    private fun write(hours: Hours): JSONObject =
        JSONObject().put("from", hours.from).put("to", hours.to).put("days", JSONArray(hours.days.map(DayOfWeek::getValue)))

    private fun hours(json: JSONObject): Hours {
        val days = json.getJSONArray("days")
        return Hours(json.getInt("from"), json.getInt("to"), (0 until days.length()).map { DayOfWeek.of(days.getInt(it)) }.toSet())
    }

    private fun limit(json: JSONObject): Limit = Limit(
        id = json.getString("id"),
        name = json.getString("name"),
        apps = json.getJSONArray("apps").strings(),
        sites = json.getJSONArray("sites").strings(),
        minutesPerDay = if (json.has("minutes")) json.getInt("minutes") else null,
        hours = json.optJSONObject("hours")?.let(::hours),
    )

    fun write(pending: List<Pending>): JSONArray = JSONArray(
        pending.map {
            JSONObject()
                .put("change", write(it.change))
                .put("left", it.left)
                .put("wall", it.seen.wall)
                .put("elapsed", it.seen.elapsed)
                .put("boot", it.seen.boot)
        },
    )

    fun pending(json: JSONArray): List<Pending> = json.objects().map {
        Pending(change(it.getJSONObject("change")), it.getLong("left"), Stamp(it.getLong("wall"), it.getLong("elapsed"), it.getInt("boot")))
    }

    private fun write(change: Change): JSONObject = when (change) {
        is Change.Add -> JSONObject().put("do", "add").put("list", change.list.name).put("value", change.value)
        is Change.Drop -> JSONObject().put("do", "drop").put("list", change.list.name).put("value", change.value)
        is Change.Forever -> JSONObject().put("do", "forever").put("list", change.list.name).put("value", change.value)
        is Change.PutLimit -> JSONObject().put("do", "limit").put("limit", write(change.limit))
        is Change.DropLimit -> JSONObject().put("do", "unlimit").put("id", change.id)
        is Change.Wait -> JSONObject().put("do", "wait").put("hours", change.hours)
        is Change.Safe -> JSONObject().put("do", "safe").put("on", change.on)
        is Change.Feed -> JSONObject().put("do", "feed").putOpt("swipes", change.swipes)
        is Change.Work -> JSONObject().put("do", "work").putOpt("hours", change.hours?.let(::write))
        Change.Lock -> JSONObject().put("do", "lock")
        Change.Unlock -> JSONObject().put("do", "unlock")
    }

    private fun change(json: JSONObject): Change = when (val what = json.getString("do")) {
        "add" -> Change.Add(Listed.valueOf(json.getString("list")), json.getString("value"))
        "drop" -> Change.Drop(Listed.valueOf(json.getString("list")), json.getString("value"))
        "forever" -> Change.Forever(Listed.valueOf(json.getString("list")), json.getString("value"))
        "limit" -> Change.PutLimit(limit(json.getJSONObject("limit")))
        "unlimit" -> Change.DropLimit(json.getString("id"))
        "wait" -> Change.Wait(json.getInt("hours"))
        "safe" -> Change.Safe(json.getBoolean("on"))
        "feed" -> Change.Feed(if (json.has("swipes")) json.getInt("swipes") else null)
        "work" -> Change.Work(json.optJSONObject("hours")?.let(::hours))
        "lock" -> Change.Lock
        "unlock" -> Change.Unlock
        else -> error("unknown change $what")
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

    private fun JSONArray.strings(): Set<String> = (0 until length()).mapTo(LinkedHashSet(), ::getString)
}
