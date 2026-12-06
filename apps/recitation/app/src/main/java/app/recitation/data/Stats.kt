package app.recitation.data

import android.content.Context
import app.recitation.core.SURAHS
import app.recitation.widget.StreakWidgets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate

/** The verses recited to the phone on a day: how many, and how many of them had nothing to correct. */
class Recited(val verses: Int = 0, val sound: Int = 0)

/**
 * What has been listened to: how long on each day, and which verses of each surah
 * (numbered from 1) have been heard at least once. And what has been recited to the
 * phone: how many verses on each day ([recited]).
 */
class Listening(val days: Map<LocalDate, Long> = emptyMap(), val heard: Map<Int, Set<Int>> = emptyMap(), val recited: Map<LocalDate, Recited> = emptyMap()) {

    /** The surahs heard to their end, by number: every verse of each has been heard at least once. */
    fun heardInFull(): Set<Int> = heard.filter { (surah, verses) -> SURAHS.getOrNull(surah - 1)?.verses == verses.size }.keys

    /** Whether [day] counts towards the run of days: a minute of listening, or a verse recited. */
    fun counts(day: LocalDate): Boolean = (days[day] ?: 0L) >= A_MINUTE || (recited[day]?.verses ?: 0) > 0

    /** The figures the Stats tab shows, as they stand on [today]; [target] is how many verses the reader means to recite a day. */
    fun summary(today: LocalDate, target: Int = 0): Summary {
        val week = List(7) { today.minusDays((6 - it).toLong()) }.map { it to (days[it] ?: 0L) }
        // Days in a row that count, up to today; a day not yet begun doesn't break the run.
        var streak = 0
        var day = if (counts(today)) today else today.minusDays(1)
        while (counts(day)) {
            streak++
            day = day.minusDays(1)
        }
        // The longest such run there has been.
        var best = 0
        var run = 0
        var before: LocalDate? = null
        for (counted in (days.keys + recited.keys).filter(::counts).sorted()) {
            run = if (before != null && counted == before.plusDays(1)) run + 1 else 1
            best = maxOf(best, run)
            before = counted
        }
        return Summary(
            today = days[today] ?: 0L,
            week = week,
            allTime = days.values.sum(),
            streak = streak,
            best = best,
            versesHeard = heard.values.sumOf { it.size },
            surahsHeard = heard.count { (surah, verses) -> SURAHS.getOrNull(surah - 1)?.verses == verses.size },
            recited = week.map { recited[it.first] ?: Recited() },
            recitedAll = Recited(recited.values.sumOf { it.verses }, recited.values.sumOf { it.sound }),
            target = target,
        )
    }

    private companion object {
        const val A_MINUTE = Summary.A_DAYS_LISTENING
    }
}

/**
 * [week]: the last seven days, oldest first, each with its listening time in ms, and
 * [recited] what was recited to the phone on each of them. [streak] is how many days in a
 * row have counted (a minute listened or a verse recited), up to today or yesterday, and
 * [best] the longest such run there has been. [recitedAll] is all that was ever recited,
 * and [target] how many verses the reader means to recite each day (0 for no target).
 */
class Summary(
    val today: Long, val week: List<Pair<LocalDate, Long>>, val allTime: Long, val streak: Int, val versesHeard: Int, val surahsHeard: Int, val best: Int = streak,
    val recited: List<Recited> = week.map { Recited() }, val recitedAll: Recited = Recited(), val target: Int = 0,
) {
    val thisWeek: Long get() = week.sumOf { it.second }

    /** The verses recited today, and how many of them were sound. */
    val recitedToday: Recited get() = recited.lastOrNull() ?: Recited()

    /** The verses recited over the seven days, and how many of them were sound. */
    val recitedWeek: Recited get() = Recited(recited.sumOf { it.verses }, recited.sumOf { it.sound })

    /** Whether day [i] of the week counts towards the run. */
    fun counted(i: Int): Boolean = week[i].second >= A_DAYS_LISTENING || (recited.getOrNull(i)?.verses ?: 0) > 0

    /** Whether day [i] of the week had its target of verses recited. */
    fun met(i: Int): Boolean = target > 0 && (recited.getOrNull(i)?.verses ?: 0) >= target

    /** Whether today counts already: until it does, the run stands but hasn't grown. */
    val todayDone: Boolean get() = today >= A_DAYS_LISTENING || recitedToday.verses > 0

    companion object {
        /** How much listening makes a day count, in ms: a minute. */
        const val A_DAYS_LISTENING = 60_000L
    }
}

/**
 * Keeps [Listening] in a small file on the phone, added to while a recitation plays.
 * [grew] is called when today begins to count towards the run of days.
 */
class Stats(private val file: File, private val grew: () -> Unit = {}, private val today: () -> LocalDate = LocalDate::now) {

    private val _listening = MutableStateFlow(load())
    val listening: StateFlow<Listening> = _listening.asStateFlow()

    /** Notes [ms] more of listening today, and that [verses] of [surah] (counted from 0) have been heard. */
    @Synchronized
    fun listened(surah: Int, verses: IntRange, ms: Long) {
        val now = _listening.value
        val day = today()
        val heard = now.heard[surah].orEmpty() + verses.map { it + 1 }.filter { it in 1..(SURAHS.getOrNull(surah - 1)?.verses ?: 0) }
        _listening.value = Listening(now.days + (day to (now.days[day] ?: 0L) + ms), now.heard + (surah to heard), now.recited)
        save()
        if (!now.counts(day) && _listening.value.counts(day)) grew()
    }

    /** Notes a verse recited to the phone today; [sound] if nothing in it was corrected. */
    @Synchronized
    fun recited(sound: Boolean) {
        val now = _listening.value
        val day = today()
        val before = now.recited[day] ?: Recited()
        _listening.value = Listening(now.days, now.heard, now.recited + (day to Recited(before.verses + 1, before.sound + if (sound) 1 else 0)))
        save()
        // The widget shows the day's target met as well as the day counting.
        grew()
    }

    private fun load(): Listening = if (!file.exists()) Listening() else try {
        val json = JSONObject(file.readText())
        val days = json.getJSONObject("days")
        val heard = json.getJSONObject("heard")
        val recited = json.optJSONObject("recited")
        Listening(
            days.keys().asSequence().associate { LocalDate.parse(it) to days.getLong(it) },
            heard.keys().asSequence().associate { it.toInt() to ranges(heard.getString(it)) },
            recited?.keys()?.asSequence()?.associate { day -> recited.getJSONArray(day).let { LocalDate.parse(day) to Recited(it.getInt(0), it.getInt(1)) } }.orEmpty(),
        )
    } catch (_: Exception) {
        // One that can't be read: start counting afresh, but not by writing over it.
        file.setAside()
        Listening()
    }

    private fun save() {
        val now = _listening.value
        val json = JSONObject()
            .put("days", JSONObject().apply { for ((day, ms) in now.days) put(day.toString(), ms) })
            .put("heard", JSONObject().apply { for ((surah, verses) in now.heard) put(surah.toString(), written(verses)) })
            .put("recited", JSONObject().apply { for ((day, done) in now.recited) put(day.toString(), org.json.JSONArray().put(done.verses).put(done.sound)) })
        // With the storage full it can't be kept; the next note tries again. The recitation isn't stopped for it.
        try {
            file.writeWhole(json.toString())
        } catch (_: IOException) {
        }
    }

    companion object {
        /** Verse numbers as runs, to keep the file small: "1-7,9,12-20". */
        internal fun written(verses: Set<Int>): String {
            val sorted = verses.sorted()
            val runs = ArrayList<String>()
            var i = 0
            while (i < sorted.size) {
                var j = i
                while (j + 1 < sorted.size && sorted[j + 1] == sorted[j] + 1) j++
                runs += if (j > i) "${sorted[i]}-${sorted[j]}" else "${sorted[i]}"
                i = j + 1
            }
            return runs.joinToString(",")
        }

        internal fun ranges(written: String): Set<Int> = written.split(',').filter { it.isNotEmpty() }.flatMap { run ->
            val ends = run.split('-')
            (ends.first().toInt()..ends.last().toInt()).toList()
        }.toSet()

        @Volatile private var instance: Stats? = null

        fun get(context: Context): Stats =
            instance ?: synchronized(this) {
                val app = context.applicationContext
                // The widget on the home screen, if there is one, grows with the ornament in the app.
                instance ?: Stats(File(app.filesDir, "stats.json"), grew = { runCatching { StreakWidgets.refresh(app) } }).also { instance = it }
            }
    }
}

/** How much room the app's files take on the phone, in bytes. */
class Space(val recordings: Long, val engine: Long, val model: Long, val other: Long)
