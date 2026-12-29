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

/** A khatma that was closed: its [number], the days it ran [from] (if known) and [to], and how many surahs were [heard] to their end and [completed] in it. */
class Khatma(val number: Int, val from: LocalDate?, val to: LocalDate, val heard: Int, val completed: Int)

/** How far the reader has got with a surah's completing: reciting it to the phone, or marking it by hand. */
enum class Completing { NONE, BEGUN, WHOLE }

/**
 * Where the reader stands with one surah in this khatma: how many of its [verses] have been
 * [heard] and how many [said] to the phone, and whether it was marked by hand as recited
 * ([marked]) or as listened to ([markedHeard]). The two marks are apart, as the hearing
 * and the reciting are: one doesn't give the other.
 */
class SurahProgress(val heard: Int = 0, val said: Int = 0, val verses: Int = 0, val marked: Boolean = false, val markedHeard: Boolean = false) {
    /** The part of it heard, 0 to 1: all of it where it was marked listened to by hand. */
    val heardShare: Float get() = if (markedHeard) 1f else if (verses > 0) heard.toFloat() / verses else 0f

    /** The part of it said to the phone, 0 to 1: all of it where it was marked recited by hand. */
    val saidShare: Float get() = if (marked) 1f else if (verses > 0) said.toFloat() / verses else 0f

    /** Heard to its end, or marked listened to by hand. */
    val heardWhole: Boolean get() = markedHeard || (verses > 0 && heard >= verses)

    /** Whether any of it has been heard, or it was marked listened to by hand. */
    val heardAny: Boolean get() = markedHeard || heard > 0

    val completing: Completing get() = when {
        marked || (verses > 0 && said >= verses) -> Completing.WHOLE
        said > 0 -> Completing.BEGUN
        else -> Completing.NONE
    }

    /** Whether anything at all has been done with it. */
    val begun: Boolean get() = heardAny || completing != Completing.NONE
}

/**
 * What has been listened to: how long on each day, and which verses of each surah
 * (numbered from 1) have been heard at least once. And what has been recited to the
 * phone: how many verses on each day ([recited]).
 *
 * What is kept of each surah belongs to the khatma the reader is in, the [khatma]th, begun
 * on [begun] (null where it began before khatmas were kept): the verses [heard], the verses
 * [said] to the phone, the surahs [marked] recited by hand and the surahs [markedHeard],
 * marked listened to by hand. A new khatma clears the four and puts the one left into
 * [past]; the days, and so the run of them, are not touched.
 *
 * [last] is the verse heard most recently in this khatma, whichever surah it is of: the
 * place the listening has got to. It is not known of what was heard before 1.174 kept it
 * (see [lastHeard]), and a new khatma has none until something is heard in it.
 */
class Listening(
    val days: Map<LocalDate, Long> = emptyMap(), val heard: Map<Int, Set<Int>> = emptyMap(), val recited: Map<LocalDate, Recited> = emptyMap(),
    val said: Map<Int, Set<Int>> = emptyMap(), val marked: Set<Int> = emptySet(), val khatma: Int = 1, val begun: LocalDate? = null, val past: List<Khatma> = emptyList(),
    val markedHeard: Set<Int> = emptySet(), val last: VerseRef? = null,
) {

    /** The same with what is given changed. */
    fun but(
        days: Map<LocalDate, Long> = this.days, heard: Map<Int, Set<Int>> = this.heard, recited: Map<LocalDate, Recited> = this.recited,
        said: Map<Int, Set<Int>> = this.said, marked: Set<Int> = this.marked, khatma: Int = this.khatma, begun: LocalDate? = this.begun, past: List<Khatma> = this.past,
        markedHeard: Set<Int> = this.markedHeard, last: VerseRef? = this.last,
    ) = Listening(days, heard, recited, said, marked, khatma, begun, past, markedHeard, last)

    /**
     * The last place listened to in this khatma: the verse heard most recently. Where that
     * wasn't kept (what was heard before 1.174), it is told from where a recitation was
     * [left], if anything of that surah has been heard in this khatma: the verse of it heard
     * that is nearest before that place, or failing one, the furthest heard. Null when there
     * is nothing to go by.
     */
    fun lastHeard(left: VerseRef? = null): VerseRef? {
        last?.let { return it }
        val verses = left?.let { heard[it.surah] }?.takeIf { it.isNotEmpty() } ?: return null
        return VerseRef(left.surah, verses.filter { it <= left.verse }.maxOrNull() ?: verses.max())
    }

    /** Where the reader stands with [surah]. */
    fun progress(surah: Int): SurahProgress =
        SurahProgress(heard[surah]?.size ?: 0, said[surah]?.size ?: 0, SURAHS.getOrNull(surah - 1)?.verses ?: 0, surah in marked, surah in markedHeard)

    /** The surahs completed, by number: every verse of each recited to the phone, or the surah marked by hand. */
    fun completed(): Set<Int> = marked + said.filter { (surah, verses) -> SURAHS.getOrNull(surah - 1)?.verses == verses.size }.keys

    /** Whether the khatma is whole: every surah heard to its end, or every surah completed. */
    val khatmaWhole: Boolean get() = heardInFull().size == SURAHS.size || completed().size == SURAHS.size

    /** The day the khatma began, as far as it is known: where it began before khatmas were kept, the first day anything was listened to or recited. */
    val khatmaBegun: LocalDate? get() = begun ?: (days.keys + recited.keys).minOrNull()?.takeIf { past.isEmpty() }

    /** The surahs heard to their end, by number: every verse of each has been heard at least once, or the surah was marked listened to by hand. */
    fun heardInFull(): Set<Int> = markedHeard + heard.filter { (surah, verses) -> SURAHS.getOrNull(surah - 1)?.verses == verses.size }.keys

    /** How many verses have been heard: every verse of a surah marked heard by hand, and those heard of the others. */
    fun versesHeard(): Int = SURAHS.sumOf { if (it.number in markedHeard) it.verses else heard[it.number]?.size ?: 0 }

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

    /**
     * Notes [ms] more of listening today, and that [verses] of [surah] (counted from 0) have been heard: through, from their
     * first word to their end (see [app.recitation.core.PlayedThrough]). Time listened is noted as it passes, with no verses.
     */
    @Synchronized
    fun listened(surah: Int, verses: Iterable<Int>, ms: Long) {
        val now = _listening.value
        val day = today()
        val more = verses.map { it + 1 }.filter { it in 1..(SURAHS.getOrNull(surah - 1)?.verses ?: 0) }
        val heard = if (more.isEmpty()) now.heard else now.heard + (surah to now.heard[surah].orEmpty() + more)
        // The furthest of them is where the listening has got to.
        val last = if (more.isEmpty()) now.last else VerseRef(surah, more.max())
        _listening.value = now.but(days = now.days + (day to (now.days[day] ?: 0L) + ms), heard = heard, last = last)
        save()
        if (!now.counts(day) && _listening.value.counts(day)) grew()
    }

    /**
     * Notes a verse recited to the phone today; [sound] if nothing in it was corrected. Where it is
     * known which it was, [verse] of [surah] (both counted from 1) is one more of that surah said.
     */
    @Synchronized
    fun recited(sound: Boolean, surah: Int = 0, verse: Int = 0) {
        val now = _listening.value
        val day = today()
        val before = now.recited[day] ?: Recited()
        val said = if (verse in 1..(SURAHS.getOrNull(surah - 1)?.verses ?: 0)) now.said + (surah to now.said[surah].orEmpty() + verse) else now.said
        _listening.value = now.but(recited = now.recited + (day to Recited(before.verses + 1, before.sound + if (sound) 1 else 0)), said = said)
        save()
        // The widget shows the day's target met as well as the day counting.
        grew()
    }

    /** Marks [surah] recited by hand ([on]), for one read or recited away from the phone; or takes that mark off. */
    @Synchronized
    fun markCompleted(surah: Int, on: Boolean) {
        if (surah !in 1..SURAHS.size) return
        val now = _listening.value
        _listening.value = now.but(marked = if (on) now.marked + surah else now.marked - surah)
        save()
    }

    /** Marks [surah] listened to by hand ([on]), for one heard away from the phone; or takes that mark off. It says nothing of reciting it. */
    @Synchronized
    fun markHeard(surah: Int, on: Boolean) {
        if (surah !in 1..SURAHS.size) return
        val now = _listening.value
        _listening.value = now.but(markedHeard = if (on) now.markedHeard + surah else now.markedHeard - surah)
        save()
    }

    /** Clears what is kept of [surah] in this khatma: what was heard of it, what was said, and its marks by hand. */
    @Synchronized
    fun clearSurah(surah: Int) {
        val now = _listening.value
        _listening.value = now.but(
            heard = now.heard - surah, said = now.said - surah, marked = now.marked - surah, markedHeard = now.markedHeard - surah,
            last = now.last?.takeIf { it.surah != surah },
        )
        save()
    }

    /**
     * Closes the khatma the reader is in, as it stands, and begins the next: what was heard, said
     * and marked of every surah is cleared. The days listened and recited on are kept, and so is their run.
     */
    @Synchronized
    fun newKhatma() {
        val now = _listening.value
        val day = today()
        val closed = Khatma(now.khatma, now.khatmaBegun, day, now.heardInFull().size, now.completed().size)
        _listening.value = now.but(heard = emptyMap(), said = emptyMap(), marked = emptySet(), khatma = now.khatma + 1, begun = day, past = now.past + closed, markedHeard = emptySet(), last = null)
        save()
    }

    private fun load(): Listening = if (!file.exists()) Listening() else try {
        val json = JSONObject(file.readText())
        val days = json.getJSONObject("days")
        val heard = json.getJSONObject("heard")
        val recited = json.optJSONObject("recited")
        // What 1.117 and earlier kept has none of these: it is the first khatma, begun before khatmas were kept.
        val said = json.optJSONObject("said")
        val marked = json.optJSONArray("marked")
        // What 1.140 and earlier kept has no such marks: the one mark there was is the mark for reciting.
        val markedHeard = json.optJSONArray("markedHeard")
        val past = json.optJSONArray("past")
        Listening(
            days.keys().asSequence().associate { LocalDate.parse(it) to days.getLong(it) },
            heard.keys().asSequence().associate { it.toInt() to ranges(heard.getString(it)) },
            recited?.keys()?.asSequence()?.associate { day -> recited.getJSONArray(day).let { LocalDate.parse(day) to Recited(it.getInt(0), it.getInt(1)) } }.orEmpty(),
            said?.keys()?.asSequence()?.associate { it.toInt() to ranges(said.getString(it)) }.orEmpty(),
            marked?.let { all -> (0 until all.length()).map(all::getInt).toSet() }.orEmpty(),
            json.optInt("khatma", 1).coerceAtLeast(1),
            json.optString("begun").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
            past?.let { all ->
                (0 until all.length()).map { i ->
                    val one = all.getJSONArray(i)
                    Khatma(one.getInt(0), one.getString(1).takeIf { it.isNotEmpty() }?.let(LocalDate::parse), LocalDate.parse(one.getString(2)), one.getInt(3), one.getInt(4))
                }
            }.orEmpty(),
            markedHeard?.let { all -> (0 until all.length()).map(all::getInt).toSet() }.orEmpty(),
            // What 1.173 and earlier kept has no such place.
            json.optJSONArray("last")?.takeIf { it.length() == 2 }?.let { VerseRef(it.getInt(0), it.getInt(1)) },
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
            .put("said", JSONObject().apply { for ((surah, verses) in now.said) put(surah.toString(), written(verses)) })
            .put("marked", org.json.JSONArray(now.marked.sorted()))
            .put("markedHeard", org.json.JSONArray(now.markedHeard.sorted()))
            .put("khatma", now.khatma)
            .put("begun", now.begun?.toString().orEmpty())
            .apply { now.last?.let { put("last", org.json.JSONArray().put(it.surah).put(it.verse)) } }
            .put("past", org.json.JSONArray().apply { for (one in now.past) put(org.json.JSONArray().put(one.number).put(one.from?.toString().orEmpty()).put(one.to.toString()).put(one.heard).put(one.completed)) })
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
