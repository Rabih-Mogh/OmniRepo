package app.spark.data

import android.content.Context
import android.os.SystemClock
import app.spark.core.Check
import app.spark.core.Course
import app.spark.core.Letter
import app.spark.core.Pace
import app.spark.core.Packs
import app.spark.core.Prompt
import app.spark.core.Supply
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate

/**
 * Writes a pack on the phone when the feed needs one, by asking a Gemini model with the
 * user's own key: first for the reels, with the last days' news to draw on, then for the
 * lessons. It is asked only when the feed is running out or what it has is old
 * ([Supply.low]), and at most once a day. Each answer is checked as any pack is, for its
 * form, and then by the model itself asked a second time, for its facts; it is sent back
 * once with what was found. What still breaks a rule or is still found wrong after that
 * is left out.
 *
 * The key is kept in a file of the app's that Android leaves out of backups, and goes
 * nowhere but to Google with each request.
 */
object Writer {

    sealed interface State {
        data object Idle : State

        /** Asking Google whether it accepts a key just given. */
        data object Checking : State

        /** It does. */
        data object Works : State

        /**
         * At work on [stage], since [since] on the phone's running clock ([clock]); the
         * whole pack was begun at [began]. [Pace] turns these into how full a bar is.
         */
        data class Working(val stage: Pace.Stage, val since: Long, val began: Long) : State
        data class Done(val reels: Int, val lessons: Int) : State

        /** [said] is the service's own explanation, when it gave one. */
        data class Failed(val why: Why, val said: String? = null) : State
    }

    enum class Why { OFFLINE, KEY, QUOTA, EMPTY, OTHER }

    private const val RESTING_MS = 60 * 60 * 1000L
    private const val BRIEF = "GENERATE.md"
    private const val STARTER = "starter.json"

    /** Today. Tests set their own. */
    internal var today: () -> LocalDate = LocalDate::now

    /** The phone's running clock, in milliseconds: what the stages of the work are timed on. */
    var clock: () -> Long = SystemClock::elapsedRealtime
        internal set

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _key = MutableStateFlow<String?>(null)

    /** The user's key, or null when they have given none. */
    val key: StateFlow<String?> = _key.asStateFlow()

    /** Puts the writer in [state]. For tests of the screens that show it. */
    internal fun show(state: State) {
        _state.value = state
    }

    private var opened = false
    private var tried = 0L
    private val working = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Reads the key, the first time it is called. */
    fun open(context: Context) {
        if (!opened) load(context)
    }

    internal fun load(context: Context) {
        opened = true
        tried = 0
        _state.value = State.Idle
        _key.value = try {
            file(context).readText().trim().takeIf { it.isNotEmpty() }
        } catch (_: IOException) {
            null
        }
    }

    /**
     * Keeps [key] as the user's, or forgets the one kept when it is blank. A key given is
     * tried on Google at once, and if it is accepted and the feed is low, set to work.
     */
    fun key(context: Context, key: String) {
        val app = context.applicationContext
        val clean = key.filterNot { it.isWhitespace() }
        if (clean.isEmpty()) file(app).delete() else file(app).writeText(clean)
        _key.value = clean.takeIf { it.isNotEmpty() }
        _state.value = State.Idle
        tried = 0
        if (clean.isNotEmpty()) scope.launch { check(app, clean) }
    }

    internal suspend fun check(app: Context, key: String) {
        _state.value = State.Checking
        val found = try {
            withContext(Dispatchers.IO) { Gemini.models(key) }
            State.Works
        } catch (e: Gemini.Refused) {
            State.Failed(if (e.why == Gemini.Why.KEY) Why.KEY else Why.OTHER, e.said)
        } catch (_: IOException) {
            State.Failed(Why.OFFLINE)
        }
        // The key may have been taken back, or another given, while Google was asked.
        if (_key.value != key) return
        _state.value = found
        if (found == State.Works) write(app, quiet = true)
    }

    /** Whether today's pack has been written. */
    fun written(context: Context): Boolean = Library.made(context, today().toString())

    /** Whether there is no lesson left to take, or the feed is running out or has gone old, so that a pack is worth asking for. */
    fun needed(): Boolean {
        val shelf = Library.shelf.value
        val kept = Store.kept.value
        val newest = shelf.reels.values.maxOfOrNull { it.day } ?: return true
        // The lessons are what the day is for: with every one taken, tomorrow has nothing to offer.
        if (shelf.lessons.keys.none { it !in kept.lessons }) return true
        return Supply.low(shelf.reels.keys.count { it !in kept.seen }, kept.goal, newest, today().toEpochDay())
    }

    /**
     * Sets about writing today's pack, unless there is no key or it is already written or
     * being written. A [quiet] start, the app's own, also holds back while the feed has
     * enough that is fresh, and for an hour after a try. Carries on when the screen that
     * asked is closed.
     */
    fun start(context: Context, quiet: Boolean) {
        val app = context.applicationContext
        scope.launch { write(app, quiet) }
    }

    internal suspend fun write(app: Context, quiet: Boolean, now: Long = System.currentTimeMillis()) {
        val key = _key.value ?: return
        val date = today()
        if (Library.made(app, date.toString())) return
        if (quiet && (now - tried < RESTING_MS || !needed())) return
        if (!working.tryLock()) return
        try {
            tried = now
            val kept = Store.kept.value
            val shelf = Library.shelf.value
            val began = clock()
            _state.value = State.Working(Pace.Stage.NEWS, began, began)
            _state.value = try {
                withContext(Dispatchers.IO) {
                    val reader = Letter.reader(kept.wishes, kept.taste, shelf.reels.values.filter { it.id in kept.more }, shelf.reels.values.filter { it.id in kept.fewer })
                    Draft(app, key, date, reader, shelf, kept.wishes).write { _state.value = State.Working(it, clock(), began) }
                }
            } catch (e: Gemini.Refused) {
                when (e.why) {
                    Gemini.Why.KEY -> State.Failed(Why.KEY, e.said)
                    Gemini.Why.QUOTA -> State.Failed(Why.QUOTA, e.said)
                    else -> State.Failed(Why.OTHER, e.said)
                }
            } catch (_: IOException) {
                State.Failed(Why.OFFLINE)
            }
        } finally {
            working.unlock()
        }
    }

    private fun file(context: Context) = File(context.applicationContext.noBackupFilesDir, "gemini.key")

    /** One day's pack in the making. */
    private class Draft(val app: Context, val key: String, val date: LocalDate, val reader: String, val shelf: Library.Shelf, val wishes: List<String>) {
        val day = date.toString()
        val brief = app.assets.open(BRIEF).bufferedReader().use { it.readText() }
        val starter = JSONObject(app.assets.open(STARTER).bufferedReader().use { it.readText() })
        var models = emptyList<String>()

        // Whether every answer kept has had its facts gone over. One check that couldn't be made leaves the pack unchecked.
        var checked = true

        // The parts of paths that today's lessons are to be: only these may say they belong to a path.
        var turns = emptyList<Course.Turn>()

        fun write(stage: (Pace.Stage) -> Unit): State {
            val stories = News.fetch()
            models = Gemini.models(key)

            stage(Pace.Stage.PATHS)
            plan()

            stage(Pace.Stage.REELS)
            val hooks = shelf.reels.values.map { it.hook }
            val reels = part(Prompt.system(brief, examples(lessons = false)), Prompt.reels(day, reader, hooks, stories), stories, { stage(Pace.Stage.REELS_CHECK) }) { stage(Pace.Stage.REELS_AGAIN) }

            stage(Pace.Stage.LESSONS)
            val used = shelf.lessons.values.map { it.title } + list(reels, "reels").map { it.optString("hook") }
            // The next part of each path whose turn it is, with what the parts before it taught.
            turns = Course.turns(Courses.all.value, wishes, Prompt.LESSONS).mapNotNull { course ->
                val earlier = shelf.lessons.values.filter { it.path == course.id }.sortedBy { it.part }.map { it.title + ": " + it.summary }
                course.next?.let { Course.Turn(course, it, earlier) }
            }
            val lessons = plain(part(Prompt.system(brief, examples(lessons = true)), Prompt.lessons(day, reader, used, turns), emptyList(), { stage(Pace.Stage.LESSONS_CHECK) }) { stage(Pace.Stage.LESSONS_AGAIN) })

            stage(Pace.Stage.PICTURES)
            pictured(reels)
            pictured(lessons)

            val pack = pack(list(reels, "reels") + list(lessons, "reels"), list(lessons, "lessons"))
            val read = Packs.read(pack).pack
            if (read == null || read.reels.isEmpty()) return State.Failed(Why.EMPTY)
            Library.keep(app, day, pack, date.minusDays(Library.KEPT_DAYS).toString())
            // Each path moves on by the part that was written and kept.
            for (lesson in read.lessons) lesson.path?.let { path -> lesson.part?.let { Courses.wrote(path, it) } }
            return State.Done(read.reels.size, read.lessons.size)
        }

        /**
         * Plans a path for the first thing on the list that has none: one a day, so a long
         * list doesn't spend the day's allowance on plans. A plan that doesn't come, or
         * can't be read, is asked for again the next day.
         */
        private fun plan() {
            val had = Courses.all.value
            val wish = wishes.firstOrNull { wanted -> had.none { it.wish.equals(wanted, ignoreCase = true) } } ?: return
            val plan = try {
                Course.read(ask(Prompt.PLANNER, Prompt.plan(wish, had.filter { it.parts.isNotEmpty() }.map { it.title })))
            } catch (_: IOException) {
                null
            } ?: return
            Courses.add(Course(Course.id(plan.title.ifEmpty { wish }, day), wish, plan.title, plan.parts))
        }

        /**
         * One of the pack's two answers. It is checked twice over: by the program, for its
         * form, and by the model asked a second time, for its facts. An answer either one
         * faults is sent back once with what was found, and the better of the two is kept
         * and its facts checked again. What is still found wrong is left out, and what
         * couldn't be confirmed is kept with a note saying so. News that doesn't point at
         * one of the [stories] it was given is left out: a link nobody handed the model is
         * a link it made up. [checking] and [again] are told as each begins.
         */
        private fun part(system: String, ask: String, stories: List<Prompt.Story>, checking: () -> Unit, again: () -> Unit): JSONObject {
            val urls = stories.map { it.url }.toSet()
            val answer = ask(system, ask)
            val first = read(answer)
            val faults = first?.let { faults(it, urls) } ?: listOf("the answer wasn't one JSON object")
            checking()
            var doubts = first?.let { doubts(it, stories) }
            var best = first
            if (faults.isNotEmpty() || !doubts.isNullOrEmpty()) {
                again()
                // A second answer that never comes leaves the first to stand.
                val second = try {
                    read(ask(system, Prompt.again(ask, answer, faults + Prompt.doubts(doubts.orEmpty()))))
                } catch (_: IOException) {
                    null
                }
                if (second != null && (first == null || faults(second, urls).size <= faults.size)) {
                    best = second
                    doubts = doubts(second, stories)
                }
            }
            val kept = best ?: throw Gemini.Refused(Gemini.Why.OTHER, "The model's answer could not be read.")
            if (doubts == null) checked = false
            val wrong = doubts.orEmpty().filter { it.wrong }.map { it.id }.toSet()
            val unsure = doubts.orEmpty().filterNot { it.wrong }.associate { it.id to it.what }
            val reels = JSONArray()
            for (reel in list(kept, "reels")) {
                val id = reel.optString("id")
                // Only the check says what it couldn't confirm: nothing the writer put there counts.
                reel.remove("doubt")
                unsure[id]?.let { reel.put("doubt", it) }
                if (sourced(reel, urls) && id !in wrong) reels.put(reel)
            }
            kept.put("reels", reels)
            if (kept.has("lessons")) kept.put("lessons", JSONArray(list(kept, "lessons").filter { it.optString("id") !in wrong }))
            return kept
        }

        /**
         * What a second look finds wrong or unconfirmed in the facts of an answer. Each
         * reel and lesson is checked against the opening of the Wikipedia article it names
         * as its basis, and a news reel against the story it is about. Null when the check
         * couldn't be made: the answer then stands unchecked.
         */
        private fun doubts(answer: JSONObject, stories: List<Prompt.Story>): List<Check.Problem>? {
            val items = list(answer, "reels") + list(answer, "lessons")
            if (items.isEmpty()) return emptyList()
            val extracts = Images.extracts(items.map { it.optString("basis") })
            val told = stories.associateBy { it.url }
            val evidence = items.mapNotNull { item ->
                val story = item.optJSONObject("source")?.optString("url")?.let(told::get)
                val text = story?.let { it.title + ". " + it.summary } ?: extracts[item.optString("basis").trim()]
                text?.let { item.optString("id") to it }
            }
            val asked = JSONObject().put("reels", JSONArray(list(answer, "reels"))).put("lessons", JSONArray(list(answer, "lessons"))).toString()
            return try {
                Check.read(ask(Prompt.CHECKER, Prompt.check(asked, evidence)))
            } catch (_: IOException) {
                null
            }
        }

        /**
         * A scene is the hardest thing in a pack to get right, and the one a lesson can
         * best do without. A lesson the checker still turns down is offered once more with
         * its scenes taken out: better the lesson without its film than no lesson.
         */
        private fun plain(answer: JSONObject): JSONObject {
            val lessons = list(answer, "lessons")
            val passed = Packs.read(pack(list(answer, "reels"), lessons)).pack?.lessons.orEmpty().map { it.id }.toSet()
            for (lesson in lessons) {
                if (lesson.optString("id") in passed) continue
                val steps = lesson.optJSONArray("steps") ?: continue
                for (i in 0 until steps.length()) {
                    val step = steps.optJSONObject(i) ?: continue
                    for (place in listOf("visual", "reveal")) if (step.optJSONObject(place)?.optString("kind") == "scene") step.remove(place)
                }
            }
            return answer
        }

        /**
         * Looks up every photograph the answer names, which also fetches it, so the feed
         * has it at hand. One that Wikipedia has no picture for is taken out: the reel or
         * step reads the same without it.
         */
        private fun pictured(answer: JSONObject) {
            val holders = list(answer, "reels") + list(answer, "lessons").flatMap { lesson -> lesson.optJSONArray("steps")?.let { steps -> (0 until steps.length()).mapNotNull(steps::optJSONObject) }.orEmpty() }
            for (holder in holders) {
                for (place in listOf("visual", "reveal")) {
                    val visual = holder.optJSONObject(place) ?: continue
                    if (visual.optString("kind") == "image" && Images.find(app, visual.optString("wiki")) == null) holder.remove(place)
                }
                // The picture behind a reel, the same way.
                val behind = holder.opt("background") ?: continue
                if (behind !is String || Images.find(app, behind, Images.BACKDROP) == null) holder.remove("background")
            }
        }

        // The first model that answers is the one the rest of the pack is asked of.
        private fun ask(system: String, text: String): String {
            var last: Gemini.Refused? = null
            for (model in models) {
                try {
                    return Gemini.ask(key, model, system, text).also { models = listOf(model) }
                } catch (e: Gemini.Refused) {
                    if (e.why == Gemini.Why.KEY) throw e
                    last = e
                }
            }
            throw last ?: Gemini.Refused(Gemini.Why.OTHER, "No model to ask.")
        }

        /** The JSON object in [answer], whatever was put around it. */
        private fun read(answer: String): JSONObject? {
            val from = answer.indexOf('{')
            val to = answer.lastIndexOf('}')
            if (from < 0 || to < from) return null
            return try {
                JSONObject(answer.substring(from, to + 1)).also(::pathed)
            } catch (_: Exception) {
                null
            }
        }

        /**
         * A lesson belongs to a path only as the part it was asked to be, and no two
         * lessons as the same part. One that claims anything else is kept as a lesson on
         * its own.
         */
        private fun pathed(answer: JSONObject) {
            val given = turns.associate { it.course.id to it.part }.toMutableMap()
            for (lesson in list(answer, "lessons")) {
                val path = lesson.optString("path")
                if (lesson.has("path") && given[path] == lesson.optInt("part", -1)) {
                    given.remove(path)
                } else {
                    lesson.remove("path")
                    lesson.remove("part")
                }
            }
        }

        /** What the checker finds wrong with an answer, read as the pack it is part of. */
        private fun faults(answer: JSONObject, urls: Set<String>): List<String> {
            val unsourced = list(answer, "reels").filterNot { sourced(it, urls) }
                .map { "${it.optString("id")}: a news reel's \"source\" must be one of the stories given, its \"url\" exactly as given" }
            return unsourced + Packs.read(pack(list(answer, "reels"), list(answer, "lessons"))).problems
        }

        // Only news has a source, and only one it was handed.
        private fun sourced(reel: JSONObject, urls: Set<String>): Boolean {
            if (reel.optString("kind") != "news") {
                reel.remove("source")
                return true
            }
            return reel.optJSONObject("source")?.optString("url") in urls
        }

        private fun pack(reels: List<JSONObject>, lessons: List<JSONObject>): String =
            JSONObject().put("format", Packs.FORMAT).put("day", day).put("by", models.firstOrNull()).put("checked", checked).put("reels", JSONArray(reels)).put("lessons", JSONArray(lessons)).toString()

        private fun list(json: JSONObject, name: String): List<JSONObject> {
            val array = json.optJSONArray(name) ?: return emptyList()
            return (0 until array.length()).mapNotNull(array::optJSONObject)
        }

        /**
         * Reels, or a lesson with the reel that leads to it, from the pack the app ships
         * with: what the model is shown as the standard to match. A different few each day.
         */
        private fun examples(lessons: Boolean): String {
            val reels = list(starter, "reels")
            val turn = date.toEpochDay().toInt()
            val shown = JSONObject()
            if (lessons) {
                val lesson = list(starter, "lessons").let { it[turn.mod(it.size)] }
                shown.put("reels", JSONArray(reels.filter { it.optString("lesson") == lesson.optString("id") }))
                shown.put("lessons", JSONArray(listOf(lesson)))
            } else {
                val alone = reels.filterNot { it.has("lesson") }
                val puzzles = alone.filter { it.optString("kind") == "puzzle" }
                val ideas = alone.filter { it.optString("kind") == "idea" }
                shown.put("reels", JSONArray(listOf(puzzles[turn.mod(puzzles.size)], ideas[turn.mod(ideas.size)], ideas[(turn + ideas.size / 2).mod(ideas.size)])))
            }
            return shown.toString(1)
        }
    }
}
