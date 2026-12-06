package app.accentcoach.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.accentcoach.core.Lesson
import app.accentcoach.core.MyWord
import app.accentcoach.core.PhonemeResult
import app.accentcoach.core.Practice
import app.accentcoach.core.Sentence
import app.accentcoach.core.Session
import app.accentcoach.core.Sessions
import app.accentcoach.core.SoundTry
import app.accentcoach.core.Streak
import app.accentcoach.core.Verdict
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate

/** Keeps [Practice] in a small file on the phone, added to as recordings are scored. */
class Progress(private val file: File, private val today: () -> LocalDate = LocalDate::now) {

    var practice by mutableStateOf(load())
        private set

    val streak: Streak get() = practice.streak(today())

    /** Notes one more scored recording today, and how each of its native sounds in [sounds] came out. */
    fun recorded(sounds: List<PhonemeResult> = emptyList()) {
        practice = practice.recorded(today()).heard(sounds)
        save()
    }

    /** Notes a finished drill of [lesson], [native] of its items native. */
    fun drilled(lesson: String, native: Int) {
        practice = practice.drilled(lesson, native).did(Session.DRILL.takeIf { practice.session?.lesson == lesson } ?: "")
        save()
    }

    /** Notes a finished listening round of [lesson], [right] of its answers right. */
    fun listened(lesson: String, right: Int) {
        practice = practice.listened(lesson, right).did(Session.LISTEN.takeIf { practice.session?.lesson == lesson } ?: "")
        save()
    }

    /** Notes that the step [key] of the day's session is done, if it is one of its steps. */
    fun did(key: String) {
        val next = practice.did(key)
        if (next != practice) {
            practice = next
            save()
        }
    }

    /** The day's session: the one planned earlier today, or a new one planned now from what has been going badly. */
    fun session(lessons: List<Lesson>, sentences: List<Sentence>, words: List<MyWord>): Session? {
        practice.session?.takeIf { it.day == today() && lessons.any { l -> l.id == it.lesson } }?.let { return it }
        val planned = Sessions.plan(today(), lessons, sentences, practice, words) ?: return null
        practice = practice.copy(session = planned)
        save()
        return planned
    }

    private fun load(): Practice = if (!file.exists()) Practice() else try {
        val json = JSONObject(file.readText())
        val days = json.getJSONObject("days")
        val drills = json.getJSONObject("drills")
        // The rest came with later versions, so a file from before them hasn't got it.
        val listens = json.optJSONObject("listens") ?: JSONObject()
        val sounds = json.optJSONObject("sounds") ?: JSONObject()
        Practice(
            days.keys().asSequence().associate { LocalDate.parse(it) to days.getInt(it) },
            drills.keys().asSequence().associateWith { drills.getInt(it) },
            listens.keys().asSequence().associateWith { listens.getInt(it) },
            sounds.keys().asSequence().associateWith { sound -> sounds.getJSONArray(sound).let { tries -> List(tries.length()) { soundTry(tries.getString(it)) } } },
            json.optJSONObject("session")?.let(::session),
        )
    } catch (_: Exception) {
        // One that can't be read: start counting afresh, keeping it beside in case it can be mended.
        file.renameTo(File(file.path + ".unread"))
        Practice()
    }

    private fun save() {
        val json = JSONObject()
            .put("days", JSONObject().apply { for ((day, count) in practice.days) put(day.toString(), count) })
            .put("drills", JSONObject().apply { for ((lesson, native) in practice.drills) put(lesson, native) })
            .put("listens", JSONObject().apply { for ((lesson, right) in practice.listens) put(lesson, right) })
            .put("sounds", JSONObject().apply { for ((sound, tries) in practice.sounds) put(sound, JSONArray(tries.map(::written))) })
        practice.session?.let { s ->
            json.put(
                "session",
                JSONObject().put("day", s.day.toString()).put("lesson", s.lesson).put("why", s.why.name)
                    .put("steps", JSONArray(s.steps)).put("done", JSONArray(s.done.toList())).apply { s.word?.let { put("word", it) } },
            )
        }
        // Written beside and moved into place, so a write cut short doesn't lose what was there.
        // With the storage full it can't be kept; the next recording tries again.
        try {
            val beside = File(file.path + ".new")
            beside.writeText(json.toString())
            if (!beside.renameTo(file)) throw IOException("couldn't replace ${file.name}")
        } catch (_: IOException) {
        }
    }

    private fun session(json: JSONObject): Session {
        val steps = json.getJSONArray("steps")
        val done = json.getJSONArray("done")
        return Session(
            day = LocalDate.parse(json.getString("day")),
            lesson = json.getString("lesson"),
            why = Session.Why.valueOf(json.getString("why")),
            steps = List(steps.length()) { steps.getString(it) },
            word = if (json.has("word")) json.getString("word") else null,
            done = List(done.length()) { done.getString(it) }.toSet(),
        )
    }

    /** A try as it is kept: the first letter of how it went, then what was heard, if anything was. */
    private fun written(t: SoundTry): String = t.verdict.name.take(1) + (t.heard?.let { ":$it" } ?: "")

    private fun soundTry(written: String): SoundTry =
        SoundTry(Verdict.entries.first { it.name.startsWith(written.take(1)) }, written.substringAfter(':', "").ifEmpty { null })
}
