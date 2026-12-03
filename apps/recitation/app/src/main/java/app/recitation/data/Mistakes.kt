package app.recitation.data

import android.content.Context
import app.recitation.core.Drill
import app.recitation.core.Drills
import app.recitation.core.Topic
import app.recitation.core.Went
import app.recitation.core.WordRecited
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate

/** A verse that was put right, to be recited again on [on]: it has come back [step] times already. */
class Due(val drill: Drill, val step: Int, val on: LocalDate)

/** A lesson learned, whose exercise is to be done again on [on]: it has come back [step] times already. */
class Pass(val step: Int, val on: LocalDate)

/**
 * What the reader has been corrected on: how often each topic came up ([counts]), and
 * the verses in which one did and hasn't been put right since ([open], the latest first),
 * each as the go of an exercise that practises it. And the lessons learned ([learned]),
 * with the best each lesson's exercise has gone so far ([best]: the goes that were sound,
 * and of how many).
 *
 * What was put right once is not known yet: it comes back, after a day, then three, a
 * week and three weeks ([later]), and only a verse that was sound each time is let go.
 * A lesson learned comes back too, after three days, a week, three weeks and then every
 * two months ([passed]); it stays learned meanwhile.
 */
class Tally(
    val counts: Map<Topic, Int> = emptyMap(),
    val open: List<Drill> = emptyList(),
    val learned: Set<String> = emptySet(),
    val best: Map<String, Pair<Int, Int>> = emptyMap(),
    val later: List<Due> = emptyList(),
    val passed: Map<String, Pass> = emptyMap(),
) {
    /** The verses put right that are to be recited again by [today], the longest overdue first. */
    fun due(today: LocalDate): List<Drill> = later.filter { !it.on.isAfter(today) }.sortedBy { it.on }.map { it.drill }

    /** The verses to go over on [today]: those not put right yet, then those that have come back. */
    fun toGoOver(today: LocalDate): List<Drill> = (open + due(today)).distinct()

    /** Whether the lesson on [topic] (with its [letters]) was learned and its exercise is to be done again by [today]. */
    fun again(topic: Topic, letters: String = "", today: LocalDate): Boolean =
        Mistakes.key(topic, letters).let { key -> key in learned && passed[key]?.let { !it.on.isAfter(today) } == true }

    /** When the next verse put right comes back, if none is due by [today]; null if none is waiting. */
    fun next(today: LocalDate): LocalDate? = later.map { it.on }.filter { it.isAfter(today) }.minOrNull()

    /** Whether the lesson on [topic] (for letters, on the pair [letters]) has been learned: an exercise on it was done and went well. */
    fun learned(topic: Topic, letters: String = ""): Boolean = Mistakes.key(topic, letters) in learned

    /** The best the exercise on [topic] has gone: how many goes were sound, of how many. Null before it has been tried. */
    fun best(topic: Topic, letters: String = ""): Pair<Int, Int>? = best[Mistakes.key(topic, letters)]

    /** The topics corrected most often, the most first: where the reader is weakest. */
    val weakest: List<Pair<Topic, Int>> get() = counts.entries.filter { it.value > 0 }.sortedByDescending { it.value }.map { it.key to it.value }
}

/**
 * Keeps a [Tally] in a small file on the phone. Every verse recited to the phone is noted:
 * what was corrected in it is added, and what was corrected in it before and is sound now
 * is taken off the list of verses to go over. What was corrected in a word that this time
 * wasn't said stays on the list: it wasn't put right.
 */
class Mistakes(private val file: File, private val today: () -> LocalDate = LocalDate::now) {
    private val _tally = MutableStateFlow(load())
    val tally: StateFlow<Tally> = _tally.asStateFlow()

    /**
     * Notes how [verse] of [surah] (both from 1) went: [words] as it was heard. Recited for
     * an exercise on one thing ([only]), only that thing is noted: whatever else was heard
     * in the verse is neither counted against the reader nor taken as put right.
     */
    @Synchronized
    fun note(surah: Int, verse: Int, words: List<WordRecited>, only: Drill? = null) {
        val now = _tally.value
        val counts = HashMap(now.counts)
        val missed = LinkedHashSet<Drill>()
        for (correction in words.flatMap { it.corrections }) {
            val topic = Drills.topicOf(correction) ?: continue
            // A letter said for another is practised only where the two are a pair that is drilled.
            val letters = if (topic == Topic.LETTERS) Drills.pairOf(correction) else ""
            if (topic == Topic.LETTERS && letters.isEmpty()) continue
            if (only != null && (topic != only.topic || (topic == Topic.LETTERS && letters != only.letters))) continue
            missed += Drill(surah, verse, topic, letters)
        }
        for (drill in missed) counts[drill.topic] = (counts[drill.topic] ?: 0) + 1
        val day = today()
        // What this recital says something about: this verse's, and in an exercise on one thing only that thing's.
        fun judged(drill: Drill) = drill.surah == surah && drill.verse == verse && (only == null || drill.topic == only.topic)
        // Recited again: what was to go over in it stands if it still is, or if the words that carry it weren't said this time.
        // What was sound this time is put right, for now: it comes back tomorrow.
        val still = ArrayList<Drill>()
        val later = ArrayList<Due>()
        for (drill in now.open) {
            when {
                drill in missed -> {}
                !judged(drill) || Drills.went(drill, words) != Went.SOUND -> still += drill
                else -> later += Due(drill, 0, day.plusDays(GAPS[0].toLong()))
            }
        }
        // And one that had come back: missed, it is to go over again from the start; sound on or after its day, it
        // comes back once more, further off, until it has been sound every time; recited before its day, it waits.
        val again = LinkedHashSet<Drill>()
        for (due in now.later) {
            val went = if (judged(due.drill)) Drills.went(due.drill, words) else Went.UNHEARD
            when {
                due.drill in missed -> {}
                went == Went.MISSED -> again += due.drill
                went == Went.UNHEARD || due.on.isAfter(day) -> later += due
                due.step + 1 < GAPS.size -> later += Due(due.drill, due.step + 1, day.plusDays(GAPS[due.step + 1].toLong()))
            }
        }
        val open = (missed + again + still).distinct().take(KEPT)
        val waiting = later.filter { it.drill !in open }.distinctBy { it.drill }.takeLast(KEPT_LATER)
        if (missed.isEmpty() && open == now.open && waiting.size == now.later.size && waiting.indices.all { waiting[it].drill == now.later[it].drill && waiting[it].on == now.later[it].on }) return
        _tally.value = Tally(counts, open, now.learned, now.best, waiting, now.passed)
        save()
    }

    /** Notes that the lesson on [topic] (with its [letters]) has been learned. */
    @Synchronized
    fun learned(topic: Topic, letters: String = "") {
        val now = _tally.value
        if (now.learned(topic, letters)) return
        val key = key(topic, letters)
        _tally.value = Tally(now.counts, now.open, now.learned + key, now.best, now.later, now.passed + (key to Pass(0, today().plusDays(RULE_GAPS[0].toLong()))))
        save()
    }

    /**
     * Notes how far an exercise on [topic] (with its [letters]) has got: [sound] of its [of]
     * goes were sound. The best it has gone is kept, and the lesson counts as learned once
     * three goes in four are sound in one exercise (see [Drills.needed]).
     */
    @Synchronized
    fun scored(topic: Topic, letters: String, sound: Int, of: Int) {
        if (of <= 0) return
        val now = _tally.value
        val key = key(topic, letters)
        val before = now.best[key]
        // The better share; of two alike, the longer exercise.
        val better = before == null || sound * before.second > before.first * of || (sound * before.second == before.first * of && of > before.second)
        val learned = sound >= Drills.needed(of)
        // Gone well: learned, and to be done again in three days. Gone well again on or after its day: further off each time.
        val day = today()
        val passedBefore = now.passed[key]
        val pass = when {
            !learned -> null
            key !in now.learned || passedBefore == null -> Pass(0, day.plusDays(RULE_GAPS[0].toLong()))
            !passedBefore.on.isAfter(day) -> minOf(passedBefore.step + 1, RULE_GAPS.lastIndex).let { Pass(it, day.plusDays(RULE_GAPS[it].toLong())) }
            else -> null
        }
        if (!better && pass == null) return
        _tally.value = Tally(
            now.counts, now.open, if (learned) now.learned + key else now.learned, if (better) now.best + (key to (sound to of)) else now.best,
            now.later, if (pass != null) now.passed + (key to pass) else now.passed,
        )
        save()
    }

    private fun load(): Tally = if (!file.exists()) Tally() else try {
        val json = JSONObject(file.readText())
        val counts = json.getJSONObject("counts")
        val open = json.getJSONArray("open")
        fun drill(o: JSONObject) = Topic.entries.firstOrNull { it.name == o.getString("topic") }?.let { Drill(o.getInt("surah"), o.getInt("verse"), it, o.optString("letters")) }
        val learned = json.optJSONArray("learned")?.let { all -> List(all.length()) { all.getString(it) }.toSet() }.orEmpty()
        val passed = json.optJSONObject("passed")?.let { all -> all.keys().asSequence().mapNotNull { key -> all.optJSONArray(key)?.takeIf { it.length() == 2 }?.let { key to Pass(it.getInt(0), LocalDate.parse(it.getString(1))) } }.toMap() }.orEmpty()
        // A lesson learned before its coming back was kept: nothing says when, so it comes back as one just learned does.
        val first = today().plusDays(RULE_GAPS[0].toLong())
        Tally(
            counts.keys().asSequence().mapNotNull { name -> Topic.entries.firstOrNull { it.name == name }?.let { it to counts.getInt(name) } }.toMap(),
            List(open.length()) { open.getJSONObject(it) }.mapNotNull(::drill),
            learned,
            json.optJSONObject("best")?.let { best -> best.keys().asSequence().mapNotNull { key -> best.optJSONArray(key)?.takeIf { it.length() == 2 }?.let { key to (it.getInt(0) to it.getInt(1)) } }.toMap() }.orEmpty(),
            json.optJSONArray("later")?.let { all -> List(all.length()) { all.getJSONObject(it) }.mapNotNull { o -> drill(o)?.let { Due(it, o.getInt("step"), LocalDate.parse(o.getString("on"))) } } }.orEmpty(),
            learned.associateWith { passed[it] ?: Pass(0, first) },
        )
    } catch (_: Exception) {
        // One that can't be read: start afresh, but not by writing over it.
        file.setAside()
        Tally()
    }

    private fun save() {
        val now = _tally.value
        val json = JSONObject()
            .put("counts", JSONObject().apply { for ((topic, count) in now.counts) put(topic.name, count) })
            .put("learned", JSONArray().apply { for (key in now.learned) put(key) })
            .put("best", JSONObject().apply { for ((key, score) in now.best) put(key, JSONArray().put(score.first).put(score.second)) })
            .put("open", JSONArray().apply { for (d in now.open) put(JSONObject().put("surah", d.surah).put("verse", d.verse).put("topic", d.topic.name).put("letters", d.letters)) })
            .put("later", JSONArray().apply { for (l in now.later) put(JSONObject().put("surah", l.drill.surah).put("verse", l.drill.verse).put("topic", l.drill.topic.name).put("letters", l.drill.letters).put("step", l.step).put("on", l.on.toString())) })
            .put("passed", JSONObject().apply { for ((key, pass) in now.passed) put(key, JSONArray().put(pass.step).put(pass.on.toString())) })
        // With the storage full it can't be kept; the next note tries again.
        try {
            file.writeWhole(json.toString())
        } catch (_: IOException) {
        }
    }

    companion object {
        /** A lesson's name in the file: the topic, and for letters the pair. */
        internal fun key(topic: Topic, letters: String = ""): String = if (letters.isEmpty()) topic.name else "${topic.name}:$letters"

        /** How many verses to go over are kept: the latest. */
        private const val KEPT = 40

        /** And how many of those put right and waiting to come back. */
        private const val KEPT_LATER = 80

        /** After how many days a verse that was put right comes back: each time it is sound again, the next. Sound at the last, it is let go. */
        internal val GAPS = intArrayOf(1, 3, 7, 21)

        /** After how many days a lesson learned comes back: each time its exercise goes well again, the next; the last over and over. */
        internal val RULE_GAPS = intArrayOf(3, 7, 21, 60)

        @Volatile private var instance: Mistakes? = null

        fun get(context: Context): Mistakes =
            instance ?: synchronized(this) { instance ?: Mistakes(File(context.applicationContext.filesDir, "mistakes.json")).also { instance = it } }
    }
}
