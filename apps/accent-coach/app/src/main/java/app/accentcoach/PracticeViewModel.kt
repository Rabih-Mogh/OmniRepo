package app.accentcoach

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.accentcoach.core.Assessment
import app.accentcoach.core.Assessor
import app.accentcoach.core.Clarity
import app.accentcoach.core.Inflect
import app.accentcoach.core.Scene
import app.accentcoach.core.Slip
import app.accentcoach.core.TalkTurn
import app.accentcoach.core.Talks
import app.accentcoach.core.BuildUp
import app.accentcoach.core.DrillItem
import app.accentcoach.core.DrillResult
import app.accentcoach.core.DayScore
import app.accentcoach.core.Drills
import app.accentcoach.core.EndPointer
import app.accentcoach.core.Flow
import app.accentcoach.core.Fluency
import app.accentcoach.core.HeardPhoneme
import app.accentcoach.core.Lesson
import app.accentcoach.core.ListenRun
import app.accentcoach.core.Listening
import app.accentcoach.core.Loudness
import app.accentcoach.core.MyWord
import app.accentcoach.core.MyWords
import app.accentcoach.core.Phonemes
import app.accentcoach.core.PhonemeResult
import app.accentcoach.core.Practice
import app.accentcoach.core.Report
import app.accentcoach.core.Said
import app.accentcoach.core.Sentence
import app.accentcoach.core.Session
import app.accentcoach.core.Sessions
import app.accentcoach.core.SoundReport
import app.accentcoach.core.Streak
import app.accentcoach.core.Stress
import app.accentcoach.core.StressNote
import app.accentcoach.core.Word
import app.accentcoach.data.Dictionary
import app.accentcoach.data.Gemini
import app.accentcoach.data.Progress
import app.accentcoach.data.References
import app.accentcoach.data.SentenceBank
import app.accentcoach.data.Settings
import app.accentcoach.data.Wordbook
import app.accentcoach.remind.Reminder
import app.accentcoach.speech.ModelDownloadWorker
import app.accentcoach.speech.ModelStore
import app.accentcoach.speech.PhonemeRecognizer
import app.accentcoach.speech.Playback
import app.accentcoach.speech.Recorder
import app.accentcoach.speech.SAMPLE_RATE
import app.accentcoach.speech.Wav
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed interface ModelState {
    data object Missing : ModelState
    /** [waiting] is true while the download waits for a connection to come back. */
    data class Downloading(val progress: Float, val waiting: Boolean = false) : ModelState
    data class Failed(val message: String) : ModelState
    data object Loading : ModelState
    data object Ready : ModelState
}

sealed interface Stage {
    data object Idle : Stage
    data object Recording : Stage
    data object Analysing : Stage
    data class Done(val assessment: Assessment, val detail: Detail = Detail()) : Stage
}

/**
 * What was measured in a recording besides its sounds: everything the recogniser wrote
 * down ([raw]), where the stress fell in its longer words, and how it flowed.
 */
data class Detail(val raw: List<HeardPhoneme> = emptyList(), val stress: List<StressNote> = emptyList(), val flow: Flow? = null)

/** The parts of the app: the day's session, reading sentences, the lessons on sounds, and the learner's own words. */
enum class Page { TODAY, SENTENCES, SOUNDS, WORDS, PROGRESS, TALK }

/**
 * A conversation under way: its setting and its turns so far. [solo] is one with no
 * partner behind it: the questions are general ones and only the flow is measured.
 * [error] is why the partner couldn't answer the last recording.
 */
data class TalkRun(val scene: Scene, val solo: Boolean, val turns: List<TalkTurn> = emptyList(), val finished: Boolean = false, val error: String? = null) {
    /** What the partner said last, which is what is to be answered. */
    val line: String get() = turns.lastOrNull()?.reply ?: scene.opener
    val spoken: Int get() = turns.count { it.spoke }
}

/**
 * One of the learner's words being built up from its end: [steps] are where each piece
 * starts in its sounds, and [at] the one at hand. [voice] is the phone's voice saying
 * the whole word and [times] when each of its sounds comes in that, once they are
 * ready ([preparing] until then), so that a piece can be played on its own.
 */
data class BuildRun(
    val word: MyWord,
    val steps: List<Int>,
    val at: Int = 0,
    val voice: FloatArray? = null,
    val times: List<Int?> = emptyList(),
    val preparing: Boolean = true,
) {
    val from: Int get() = steps[at]
    val whole: Boolean get() = from == 0
    val piece: Word get() = BuildUp.piece(word.words, from)
}

/**
 * A lesson's drill under way: which of its items is [at] hand, and how each one went the
 * last time it was said. It is finished once [at] is past the last item.
 */
data class DrillRun(
    val lesson: Lesson,
    val at: Int = 0,
    val results: Map<Int, DrillResult> = emptyMap(),
    /** What the drill asks for: all of the lesson's items, or the first few of them in a short session. */
    val items: List<DrillItem> = lesson.items,
) {
    val item: DrillItem? get() = items.getOrNull(at)
    val result: DrillResult? get() = results[at]
    val finished: Boolean get() = at >= items.size

    /** Whether this is the lesson's whole drill, whose result counts towards learning it. */
    val whole: Boolean get() = items.size == lesson.items.size
    val native: Int get() = results.values.count { it.said == Said.NATIVE }
}

class PracticeViewModel(app: Application) : AndroidViewModel(app) {

    private val store = ModelStore(app)
    private val vocab = SentenceBank.vocab(app)
    val sentences: List<Sentence> = SentenceBank.sentences(app)
    val focuses: List<String> = sentences.map { it.focus }.distinct()
    val lessons: List<Lesson> = SentenceBank.lessons(app)
    private val progress = Progress(File(app.filesDir, "progress.json"))
    val settings = Settings(app)
    private val wordbook = Wordbook(File(app.filesDir, "words.json"))
    private val dictionary = Dictionary { app.assets.open("dictionary.txt") }
    private val references = References(dictionary, ::hearFromVoice)

    var model by mutableStateOf<ModelState>(if (store.isReady) ModelState.Loading else ModelState.Missing)
        private set
    var focus by mutableStateOf<String?>(null)
        private set
    var index by mutableStateOf(0)
        private set
    var page by mutableStateOf(Page.TODAY)
        private set
    /** True while a step of the day's session is being done, so that the way back leads to the session. */
    var guided by mutableStateOf(false)
        private set
    /** The open lesson's listening round, once it has been started. */
    var listening by mutableStateOf<ListenRun?>(null)
        private set
    /** The conversation on the Talk page, once one has been started. */
    var talk by mutableStateOf<TalkRun?>(null)
        private set
    /** The partner's models that answer with the key in use, the one that answered last first. */
    private var talkModels: List<String>? = null
    /** The key those models were listed for: another key gets its own list. */
    private var talkModelsKey: String? = null
    /** The open word being built up from its end, once that has been started. */
    var build by mutableStateOf<BuildRun?>(null)
        private set
    /** The lesson that is open on the Sounds page, if one is. */
    var lesson by mutableStateOf<Lesson?>(null)
        private set
    /** The open lesson's drill, once it has been started. */
    var drill by mutableStateOf<DrillRun?>(null)
        private set
    /** The text of the learner's own word that is open on the My words page, if one is. */
    private var opened by mutableStateOf<String?>(null)
    /** True while the native sounds of a word being added are worked out. */
    var adding by mutableStateOf(false)
        private set
    /** Why the last word couldn't be added. */
    var addError by mutableStateOf<String?>(null)
        private set
    var stage by mutableStateOf<Stage>(Stage.Idle)
        private set
    /** Phonemes heard so far while recording, refreshed as you speak. */
    var live by mutableStateOf<List<String>>(emptyList())
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var recognizer: PhonemeRecognizer? = null
    private val recorder = Recorder()
    private var lastRecording = FloatArray(0)
    private var liveJob: Job? = null
    private var analysis: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    /** Words the voice is saying into a file, by utterance, each waiting to hear how it went. */
    private val voicing = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private var voiced = 0
    /** The utterance that is saying a hands-free drill's item, after which listening starts. */
    @Volatile private var prompting: String? = null
    private var prompts = 0

    val visible: List<Sentence> get() = focus?.let { f -> sentences.filter { it.focus == f } } ?: sentences
    val sentence: Sentence get() = visible[index.coerceIn(0, visible.lastIndex)]
    val hasRecording: Boolean get() = lastRecording.isNotEmpty()
    val practice: Practice get() = progress.practice
    val streak: Streak get() = progress.streak
    val words: List<MyWord> get() = wordbook.words
    val word: MyWord? get() = opened?.let { text -> wordbook.words.firstOrNull { it.text == text } }

    /** The day's session, once it has been planned. */
    val session: Session? get() = practice.session
    val sessionLesson: Lesson? get() = session?.let { s -> lessons.firstOrNull { it.id == s.lesson } }

    /** How each sound has been coming out, the ones going worst first. */
    val sounds: List<SoundReport> get() = practice.report(settings.accent)

    /** The average clarity of each of the last eight weeks, oldest first. */
    val weekly: List<DayScore?> get() = progress.weekly

    /** The lesson to go to for [sound], if there is one. */
    fun lessonFor(sound: String): Lesson? = lessons.firstOrNull { it.single && it.teaches(sound) } ?: lessons.firstOrNull { it.teaches(sound) }

    /** What is to be said next: a piece of a word being built up, the drill's item when a drill is under way, the open word of the learner's own, or the sentence. */
    private val saying: Sentence
        get() {
            val run = drill
            val item = run?.item
            val built = build
            return when {
                built != null -> Sentence("build", "Build-up", if (built.whole) built.word.text else built.piece.text, if (built.whole) built.word.words else listOf(built.piece))
                run != null && item != null -> Drills.sentence(run.lesson, item)
                else -> word?.sentence ?: sentence
            }
        }

    init {
        plan()
        // An update or a restart clears the reminder, so it is set again each time the app opens.
        Reminder.schedule(app, settings.reminder)
        if (store.isReady) loadModel() else watchDownload()
        tts = TextToSpeech(app) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            tts?.language = Locale.US
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                voicing.remove(utteranceId)?.complete(true)
                prompted(utteranceId)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                voicing.remove(utteranceId)?.complete(false)
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                voicing.remove(utteranceId)?.complete(false)
            }
        })
    }

    /** Starts the background download; [watchDownload] follows it from here. */
    fun downloadModel() {
        model = ModelState.Downloading(store.partialProgress)
        ModelDownloadWorker.start(getApplication())
    }

    /** Mirrors the background download, which keeps going while the app is closed. */
    private fun watchDownload() {
        viewModelScope.launch {
            WorkManager.getInstance(getApplication())
                .getWorkInfosForUniqueWorkFlow(ModelDownloadWorker.WORK_NAME)
                .collect { infos ->
                    val info = infos.lastOrNull() ?: return@collect
                    if (model == ModelState.Loading || model == ModelState.Ready) return@collect
                    model = when (info.state) {
                        WorkInfo.State.RUNNING -> ModelState.Downloading(
                            info.progress.getFloat(ModelDownloadWorker.PROGRESS, store.partialProgress),
                        )
                        // Queued again after a dropped connection, or waiting for one.
                        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED ->
                            ModelState.Downloading(store.partialProgress, waiting = info.runAttemptCount > 0)
                        WorkInfo.State.SUCCEEDED -> {
                            if (store.isReady) loadModel()
                            return@collect
                        }
                        WorkInfo.State.FAILED -> ModelState.Failed(
                            info.outputData.getString(ModelDownloadWorker.ERROR) ?: "Download failed",
                        )
                        WorkInfo.State.CANCELLED -> ModelState.Missing
                    }
                }
        }
    }

    private fun loadModel() {
        model = ModelState.Loading
        viewModelScope.launch {
            try {
                recognizer = withContext(Dispatchers.Default) { PhonemeRecognizer(store.modelFile, vocab) }
                model = ModelState.Ready
            } catch (e: Exception) {
                model = ModelState.Failed("The speech model couldn't start: ${e.message}")
            }
        }
    }

    fun chooseFocus(f: String?) {
        focus = f
        index = 0
        reset()
    }

    fun next() {
        index = (index + 1) % visible.size
        reset()
    }

    fun previous() {
        index = (index - 1 + visible.size) % visible.size
        reset()
    }

    fun show(p: Page) {
        page = p
        guided = false
        lesson = null
        drill = null
        listening = null
        build = null
        talk = null
        opened = null
        addError = null
        if (p == Page.TODAY) plan()
        reset()
    }

    /** Plans the day's session if today hasn't got one yet. The passages are too long to be a step of it. */
    private fun plan() {
        val (passages, plain) = sentences.partition { it.focus == PASSAGES }
        progress.session(lessons, plain, wordbook.words, settings.minutes, settings.accent, passages)
    }

    /** Makes the day's session [minutes] long. What was done of it stays done. */
    fun size(minutes: Int) {
        settings.minutes(minutes)
        plan()
    }

    /** Sets the daily reminder for [minuteOfDay] minutes after midnight, or takes it away for [Settings.OFF]. */
    fun remindAt(minuteOfDay: Int) {
        settings.reminder(minuteOfDay)
        Reminder.schedule(getApplication(), minuteOfDay)
    }

    /** Goes to [step] of the day's session; the way back from it leads to the session again. */
    fun start(step: String) {
        val s = session ?: return
        val l = sessionLesson ?: return
        when {
            step == Session.LISTEN -> {
                show(Page.SOUNDS)
                lesson = l
                startListening()
            }
            step == Session.DRILL -> {
                show(Page.SOUNDS)
                lesson = l
                startDrill(short = s.shortDrill)
            }
            step == Session.WORD -> {
                val mine = words.firstOrNull { it.text == s.word } ?: return
                show(Page.WORDS)
                open(mine)
            }
            step == Session.TALK -> {
                show(Page.TALK)
                // A different setting each day.
                startTalk(Talks.SCENES[(LocalDate.now().toEpochDay() % Talks.SCENES.size).toInt()])
            }
            else -> {
                val at = sentences.indexOfFirst { Session.sentence(it.id) == step }
                if (at < 0) return
                show(Page.SENTENCES)
                focus = null
                index = at
            }
        }
        guided = true
    }

    /**
     * Starts a conversation in [scene]: the partner's first line is said, and then the app
     * listens. With a Gemini key the partner answers what is said; without one the
     * questions are general ones.
     */
    fun startTalk(scene: Scene) {
        talk = TalkRun(scene, solo = settings.geminiKey.isBlank())
        reset()
        sayThenListen(scene.opener)
    }

    /** Ends the conversation and shows what it showed. With enough said, it is the day's talk. */
    fun finishTalk() {
        val run = talk ?: return
        if (run.spoken >= Talks.ENOUGH) progress.did(Session.TALK)
        talk = run.copy(finished = true)
        reset()
    }

    /** Says the partner's line again. */
    fun sayLine() {
        listen(slow = false, text = talk?.line ?: return)
    }

    /** Says [text] as the partner and, where the microphone is already allowed, listens once it has been said. */
    private fun sayThenListen(text: String) {
        val t = tts?.takeIf { ttsReady } ?: return
        val id = "prompt-${prompts++}"
        prompting = id.takeIf { micAllowed() }
        t.setSpeechRate(0.95f)
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    /** One turn of a conversation: what was just recorded is measured here and, with a partner, answered by it. */
    private suspend fun talkTurn(run: TalkRun, rec: PhonemeRecognizer, audio: FloatArray) {
        try {
            val spoken = trimSilence(audio)
            val heard = withContext(Dispatchers.Default) { rec.recognizeLong(spoken) }
            live = heard.map { it.symbol }
            val flow = withContext(Dispatchers.Default) { Fluency.free(heard, Loudness.of(spoken, SAMPLE_RATE)) }
            // What the phone can do by itself: the next question a general one, and the flow measured.
            val alone = TalkTurn("", Talks.FOLLOW_UPS[run.spoken % Talks.FOLLOW_UPS.size], flow = flow)
            var why: String? = null
            val turn = when {
                heard.isEmpty() -> TalkTurn("", "I didn't hear anything. Could you say that again?", spoke = false)
                run.solo -> alone
                else -> try {
                    val answer = withContext(Dispatchers.IO) { ask(run, Wav.write(spoken)) }
                    val slurred = withContext(Dispatchers.IO) { slurred(answer.said, heard) }
                    TalkTurn(answer.said, answer.reply, answer.fillers, answer.better, answer.unclear, flow, slurred, spoke = answer.said.isNotBlank())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The partner not answering doesn't end the conversation: this turn is measured here, and it says why.
                    why = Gemini.explain(e) + " This answer was measured on the phone only, and the next question is a general one."
                    alone
                }
            }
            talk = run.copy(turns = run.turns + turn, error = why)
            if (turn.spoke) progress.recorded()
            stage = Stage.Idle
            sayThenListen(turn.reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            talk = run.copy(error = "The recording couldn't be measured (${e.javaClass.simpleName}: ${e.message?.take(120)}). Say it again.")
            stage = Stage.Idle
        }
    }

    /** The key that was last checked, and what the check found. */
    private var checked by mutableStateOf<Pair<String, String>?>(null)

    /** What checking the key found, to show under it; null before it has been checked, and again once the key is changed. */
    val keyCheck: String? get() = checked?.takeIf { it.first == settings.geminiKey }?.second

    /** Asks Google whether it accepts the key, without sending anything else, and says what it answered. */
    fun checkKey() {
        val key = settings.geminiKey
        if (key.isBlank()) {
            checked = key to "There is no key to check."
            return
        }
        checked = key to "Asking Google…"
        viewModelScope.launch {
            val found = try {
                val models = withContext(Dispatchers.IO) { Gemini.models(key) }
                talkModels = models
                talkModelsKey = key
                "Google accepts the key. The partner will be ${models.first()}."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Gemini.explain(e)
            }
            checked = key to found
        }
    }

    /** Asks the partner what it made of [wav], trying the key's models in turn until one answers. */
    private fun ask(run: TalkRun, wav: ByteArray): Gemini.Heard {
        val key = settings.geminiKey
        val models = talkModels?.takeIf { talkModelsKey == key } ?: Gemini.models(key).also {
            talkModels = it
            talkModelsKey = key
        }
        val before = listOf(Gemini.Line(true, run.scene.opener)) +
            run.turns.filter { it.spoke }.flatMap { listOf(Gemini.Line(false, it.said), Gemini.Line(true, it.reply)) }
        var last: Exception? = null
        // Three at most: each wait can be a long one, and the conversation carries on without the partner anyway.
        for (model in models.take(3)) {
            try {
                return Gemini.turn(key, model, Talks.system(run.scene), before, wav).also { talkModels = listOf(model) + (models - model) }
            } catch (e: Gemini.Refused) {
                // A key that isn't accepted is the same for every model; anything else may be this model's alone.
                if (e.why == Gemini.Why.KEY) throw e
                last = e
            } catch (e: java.net.SocketTimeoutException) {
                // A model that takes too long may be a busy or a slow one: a lighter one may answer in time.
                last = e
            }
        }
        throw last ?: IOException("no model answered")
    }

    /**
     * The words of what was [said] whose sounds weren't all there in what the phone
     * itself [heard]: each word's native sounds, from the dictionary, are held against
     * the recording. Nothing is said when too few of the words are known to line them up.
     */
    private fun slurred(said: String, heard: List<HeardPhoneme>): List<String> {
        val words = Talks.words(said)
        if (words.isEmpty()) return emptyList()
        val stems = words.associateWith(Inflect::stems)
        val known = dictionary.lookup(words.toSet() + stems.values.flatten().map { it.first })
        val found = words.mapNotNull { w ->
            known[w]?.copy(text = w) ?: stems.getValue(w).firstNotNullOfOrNull { (stem, ending) -> known[stem]?.let { Word(w, Inflect.add(it.phonemes, ending)) } }
        }
        if (found.size * 10 < words.size * 7) return emptyList()
        return Assessor.assessTimed(Sentence("talk", "Talk", said, found), heard).words
            .filter { w -> w.phonemes.count { Clarity.slip(it) == Slip.CLARITY } >= 2 }
            .map { it.word.text }.distinct()
    }

    /** Opens the lesson of the day's session to read. */
    fun openSessionLesson() {
        val l = sessionLesson ?: return
        show(Page.SOUNDS)
        lesson = l
        guided = true
    }

    /** Opens one of the learner's own words to practise. */
    fun open(w: MyWord) {
        opened = w.text
        reset()
    }

    /**
     * Adds what was [typed] to the learner's own words, with its native sounds: from the
     * dictionary where it has the word, heard from the phone's voice where it hasn't.
     * [onAdded] is called once it is in the list.
     */
    fun addWord(typed: String, onAdded: () -> Unit = {}) {
        if (adding) return
        val text = MyWords.clean(typed)
        if (text == null) {
            addError = "Type a word or a short phrase: letters only, up to ${MyWords.MAX_WORDS} words."
            return
        }
        adding = true
        addError = null
        viewModelScope.launch {
            try {
                wordbook.add(withContext(Dispatchers.IO) { references.of(text) })
                onAdded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                addError = e.message ?: "\"$text\" couldn't be added."
            } finally {
                adding = false
            }
        }
    }

    fun removeWord(w: MyWord) {
        wordbook.remove(w.text)
    }

    /**
     * The native sounds of a [word] the dictionary doesn't have: the phone's voice says
     * it into a file and the recogniser writes down what it hears there.
     */
    private suspend fun hearFromVoice(word: String): List<String> {
        if (recognizer == null) error("\"$word\" isn't in the dictionary, and the speech model that would work it out hasn't started.")
        if (tts == null || !ttsReady) {
            error("\"$word\" isn't in the dictionary. Working it out needs an American English voice: add one in Settings → Text-to-speech.")
        }
        val heard = voice(word, 0.95f)?.second?.let { Phonemes.normalize(it.map { p -> p.symbol }) }.orEmpty()
        if (heard.isEmpty()) error("\"$word\" isn't in the dictionary, and the phone's voice couldn't be heard saying it.")
        return heard
    }

    /** The phone's voice saying [text], as sound, and the sounds the recogniser hears in it; null if either can't be had. */
    private suspend fun voice(text: String, rate: Float): Pair<FloatArray, List<HeardPhoneme>>? {
        val rec = recognizer ?: return null
        val t = tts?.takeIf { ttsReady } ?: return null
        val id = "voiced-${voiced++}"
        val file = File(getApplication<Application>().cacheDir, "$id.wav")
        val done = CompletableDeferred<Boolean>()
        voicing[id] = done
        try {
            t.setSpeechRate(rate)
            val said = t.synthesizeToFile(text, null, file, id) == TextToSpeech.SUCCESS &&
                withTimeoutOrNull(VOICE_TIMEOUT_MS) { done.await() } == true
            val audio = (if (said && file.exists()) Wav.read(file.readBytes()) else null)?.let(::trimSilence) ?: return null
            return audio to rec.recognizeLong(audio)
        } finally {
            voicing.remove(id)
            file.delete()
        }
    }

    fun open(l: Lesson) {
        lesson = l
        drill = null
        listening = null
        reset()
    }

    /** Starts the open lesson's listening round and plays its first word. */
    fun startListening() {
        val l = lesson ?: return
        if (l.pairs.isEmpty()) return
        drill = null
        listening = ListenRun(l, Listening.round(l))
        reset()
        sayQuestion()
    }

    /** Plays the word the question at hand is about. */
    fun sayQuestion() {
        listen(slow = false, text = listening?.question?.said?.text ?: return)
    }

    /** Answers the question at hand: [word] is the one the learner took it for. The first answer is the one that counts. */
    fun answer(word: Word) {
        val run = listening ?: return
        if (run.finished || run.answer != null) return
        listening = run.copy(answers = run.answers + (run.at to word))
    }

    /** Moves on to the next question and plays it; past the last one the round is over and its result is kept. */
    fun nextQuestion() {
        val run = listening ?: return
        if (run.finished) return
        val next = run.copy(at = run.at + 1)
        if (next.finished) progress.listened(run.lesson.id, run.right)
        listening = next
        if (!next.finished) sayQuestion()
    }

    /**
     * Starts building the open word up from its last syllable. Meanwhile the phone's
     * voice says the whole word into a file, and the recogniser finds when each sound
     * comes in it, so that each piece can be played on its own.
     */
    fun startBuildUp() {
        val mine = word ?: return
        val run = BuildRun(mine, BuildUp.steps(mine.words))
        build = run
        reset()
        viewModelScope.launch {
            val said = try {
                withContext(Dispatchers.Default) { voice(mine.text, 0.8f) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val now = build?.takeIf { it.word.text == mine.text } ?: return@launch
            build = if (said == null) {
                now.copy(preparing = false)
            } else {
                // Lined up kindly: it is the native voice, whatever the recogniser makes of it.
                val times = Assessor.assessTimed(mine.sentence, said.second, mirrored = true).words
                    .flatMap { w -> w.phonemes.filter { it.expected != null }.map { it.timeMs } }
                now.copy(voice = said.first, times = times, preparing = false)
            }
        }
    }

    /** Plays the piece at hand: cut from the phone's voice saying the whole word, or the whole word where it can't be cut. */
    fun listenPiece(slow: Boolean = false) {
        val run = build ?: return
        val voice = run.voice
        if (run.whole || voice == null) {
            listen(slow, run.word.text)
            return
        }
        tts?.stop()
        val from = (BuildUp.cutMs(run.times, run.from).toLong() * SAMPLE_RATE / 1000).toInt().coerceIn(0, voice.size)
        Playback.play(voice.copyOfRange(from, voice.size))
    }

    /** Adds the syllable before to the piece at hand; past the whole word the build-up is over. */
    fun nextPiece() {
        val run = build ?: return
        build = if (run.whole) null else run.copy(at = run.at + 1)
        reset()
    }

    /** Starts the open lesson's drill, from its first item. */
    fun startDrill(short: Boolean = false) {
        val l = lesson ?: return
        drill = DrillRun(l, items = if (short) l.items.take(Sessions.SHORT_DRILL) else l.items)
        listening = null
        reset()
        prompt()
    }

    /**
     * In a hands-free drill: says the item at hand, then listens for it by itself. Not
     * without the microphone already allowed, since only the screen can ask for it.
     */
    private fun prompt() {
        val run = drill ?: return
        val item = run.item ?: return
        if (!settings.handsFree || recognizer == null || !micAllowed()) return
        val t = tts
        if (t == null || !ttsReady) {
            startRecording()
            return
        }
        val id = "prompt-${prompts++}"
        prompting = id
        t.setSpeechRate(0.95f)
        t.speak(Drills.sentence(run.lesson, item).text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    /** The voice has finished saying [utterance]: if it is the drill's item at hand, listening starts. */
    private fun prompted(utterance: String?) {
        if (utterance == null || utterance != prompting) return
        viewModelScope.launch {
            // Long enough for the speaker to fall quiet, so that the voice isn't heard as the learner's.
            delay(150)
            if (prompting == utterance && stage == Stage.Idle && (drill?.item != null || talk?.finished == false)) startRecording()
        }
    }

    private fun micAllowed() =
        ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Opens [l] on the Sounds page, from anywhere. */
    fun openLesson(l: Lesson) {
        show(Page.SOUNDS)
        open(l)
    }

    /** Moves on to the drill's next item; past the last one the drill is over and its result is kept. */
    fun nextItem() {
        val run = drill ?: return
        if (run.finished) return
        val next = run.copy(at = run.at + 1)
        // Only the whole drill says whether the lesson is learned; a short one is a step of the day's session all the same.
        if (next.finished) {
            if (run.whole) progress.drilled(run.lesson.id, run.native) else if (session?.lesson == run.lesson.id) progress.did(Session.DRILL)
        }
        drill = next
        reset()
        prompt()
    }

    /** Steps back from a drill to its lesson, or from a lesson or a word to its list; false when there is nowhere to step back to. */
    fun back(): Boolean {
        when {
            talk != null && !guided -> talk = null
            build != null -> build = null
            listening != null -> listening = null
            drill != null -> drill = null
            guided -> {
                show(Page.TODAY)
                return true
            }
            lesson != null -> lesson = null
            opened != null -> opened = null
            else -> return false
        }
        reset()
        return true
    }

    private fun reset() {
        if (recorder.isRecording) recorder.stop()
        liveJob?.cancel()
        analysis?.cancel()
        Playback.stop()
        stage = Stage.Idle
        live = emptyList()
        lastRecording = FloatArray(0)
        error = null
        prompting = null
    }

    /** Says [text], by default what is to be said next, with the phone's American English voice. */
    fun listen(slow: Boolean, text: String = saying.text) {
        val t = tts ?: return
        if (!ttsReady) {
            error = "No American English voice is installed. Add one in Settings → Text-to-speech."
            return
        }
        prompting = null
        t.setSpeechRate(if (slow) 0.6f else 0.95f)
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "listen")
    }

    fun startRecording() {
        val rec = recognizer ?: return
        Playback.stop()
        tts?.stop()
        error = null
        live = emptyList()
        try {
            // A passage takes far longer to read than a sentence.
            val passage = build == null && drill == null && word == null && sentence.focus == PASSAGES
            recorder.start(if (passage || talk != null) PASSAGE_SECONDS else SECONDS, onLimit = { viewModelScope.launch { stopRecording() } })
        } catch (e: Exception) {
            error = e.message
            return
        }
        stage = Stage.Recording
        // Re-hear everything said so far whenever the last pass has finished, so the
        // symbols appear while you speak. Each pass covers the whole recording, so the
        // final result never depends on where a pass happened to cut. Of a long
        // recording only the last stretch is heard again, to keep up with the voice.
        liveJob = viewModelScope.launch {
            launch {
                // The recording stops by itself once the voice has fallen quiet: soon after a word, later
                // after a sentence, where a breath in the middle is not the end. A passage is stopped by hand.
                val end = when {
                    // In talk a stop to think is part of it, so it waits longer before taking the turn as over.
                    talk != null -> EndPointer(TALK_QUIET_MS)
                    build == null && drill == null && word == null -> if (sentence.focus == PASSAGES) null else EndPointer(SENTENCE_QUIET_MS)
                    else -> EndPointer(WORD_QUIET_MS)
                }
                while (isActive && recorder.isRecording) {
                    level = recorder.level
                    if (end?.heard(level) == true) {
                        stopRecording()
                        break
                    }
                    delay(50)
                }
            }
            while (isActive && recorder.isRecording) {
                val all = recorder.snapshot()
                val audio = if (all.size > LIVE_SAMPLES) all.copyOfRange(all.size - LIVE_SAMPLES, all.size) else all
                if (audio.size > SAMPLE_STEP) {
                    val heard = withContext(Dispatchers.Default) { rec.recognize(audio) }
                    if (isActive && recorder.isRecording) live = heard.map { it.symbol }
                }
                delay(150)
            }
        }
    }

    fun stopRecording() {
        if (stage != Stage.Recording) return
        val audio = recorder.stop()
        liveJob?.cancel()
        level = 0f
        lastRecording = audio
        val rec = recognizer ?: return
        stage = Stage.Analysing
        val conversation = talk
        if (conversation != null && !conversation.finished) {
            analysis = viewModelScope.launch { talkTurn(conversation, rec, audio) }
            return
        }
        val target = saying
        val run = drill
        val item = run?.item
        val mine = word
        val built = build
        // Cancelled when the sentence or the drill's item is left, so a late result never lands on another one.
        analysis = viewModelScope.launch {
            // The times of the sounds heard are counted from where the quiet lead-in was cut.
            val spoken = trimSilence(audio)
            val heard = withContext(Dispatchers.Default) { rec.recognizeLong(spoken) }
            live = heard.map { it.symbol }
            // The sounds that go into the record of how each sound has been coming out.
            var sounds = emptyList<PhonemeResult>()
            val assessment = when {
                built != null -> Assessor.assessTimed(target, heard, mirrored = built.word.heard).also {
                    if (built.whole && it.heard.isNotEmpty()) wordbook.scored(built.word.text, it.score)
                }
                run != null && item != null -> {
                    val result = Drills.judgeTimed(run.lesson, item, heard)
                    drill = run.copy(results = run.results + (run.at to result))
                    sounds = result.judged
                    result.assessment
                }
                mine != null -> Assessor.assessTimed(target, heard, mirrored = mine.heard).also {
                    if (it.heard.isNotEmpty()) wordbook.scored(mine.text, it.score)
                    // Sounds worked out from the phone's voice aren't sure enough to keep a record by.
                    if (!mine.heard) sounds = it.words.flatMap { w -> w.phonemes }
                    if (!mine.heard && it.heard.isNotEmpty()) progress.scored(it.clarity, it.score)
                }
                else -> Assessor.assessTimed(target, heard).also {
                    sounds = it.words.flatMap { w -> w.phonemes }
                    if (it.heard.isNotEmpty()) progress.scored(it.clarity, it.score)
                }
            }
            val loud = withContext(Dispatchers.Default) { Loudness.of(spoken, SAMPLE_RATE) }
            // Stress is only weighed against a reference that carries it: not a piece of a word, nor one heard from the phone's voice.
            val stress = if (built == null || built.whole) Stress.notes(assessment, loud) else emptyList()
            stage = Stage.Done(assessment, Detail(heard, stress, Fluency.of(assessment, loud)))
            // A recording with nothing in it isn't practice.
            if (assessment.heard.isNotEmpty()) {
                progress.recorded(sounds)
                when {
                    built != null || run != null -> Unit
                    mine != null -> if (mine.text == session?.word) progress.did(Session.WORD)
                    else -> progress.did(Session.sentence(target.id))
                }
            }
            // Hands-free, a word that came out native needs no looking at: on to the next.
            if (settings.handsFree && run != null && drill?.result?.said == Said.NATIVE && micAllowed()) {
                delay(ADVANCE_MS)
                nextItem()
            }
        }
    }

    /** The result on screen written out in full as text, to send to whoever is tuning the app; null when there is none. */
    fun report(): String? {
        val done = stage as? Stage.Done ?: return null
        val app = getApplication<Application>()
        val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "?"
        val kind = when {
            build != null -> "build-up"
            drill != null -> "drill ${drill?.lesson?.id}"
            word != null -> if (word?.heard == true) "own word, heard from the voice" else "own word"
            else -> "sentence"
        }
        return Report.text(version, kind, done.assessment, done.detail.raw, done.detail.stress, done.detail.flow)
    }

    fun playMine() = Playback.play(lastRecording)

    fun tryAgain() {
        reset()
        prompt()
    }

    override fun onCleared() {
        if (recorder.isRecording) recorder.stop()
        Playback.stop()
        tts?.shutdown()
        recognizer?.close()
    }

    private companion object {
        const val SAMPLE_STEP = 8_000

        /** The focus the passages are listed under. */
        const val PASSAGES = "Passages"

        /** How long a recording may run, and how long one of a passage may. */
        const val SECONDS = 12
        const val PASSAGE_SECONDS = 45

        /** How long the voice has to have been quiet for a word, and for a sentence, to be over. */
        const val WORD_QUIET_MS = 900
        const val SENTENCE_QUIET_MS = 1_600
        const val TALK_QUIET_MS = 2_200

        /** How long a native result stays up in a hands-free drill before the next word. */
        const val ADVANCE_MS = 900L

        /** How much of a long recording is heard again while it is still being made: its last eight seconds. */
        const val LIVE_SAMPLES = 8 * SAMPLE_RATE

        /** How long the phone's voice gets to say a word into a file. */
        const val VOICE_TIMEOUT_MS = 15_000L

        /** Cuts quiet lead-in and tail (below 2% of the peak), so silence isn't heard as sounds. */
        fun trimSilence(audio: FloatArray): FloatArray {
            if (audio.isEmpty()) return audio
            val peak = audio.maxOf { kotlin.math.abs(it) }
            val threshold = peak * 0.02f
            val first = audio.indexOfFirst { kotlin.math.abs(it) > threshold }.coerceAtLeast(0)
            val last = audio.indexOfLast { kotlin.math.abs(it) > threshold }.coerceAtLeast(first)
            val pad = 3_200 // 0.2 s either side keeps soft first and last sounds
            return audio.copyOfRange((first - pad).coerceAtLeast(0), (last + pad).coerceAtMost(audio.size))
        }
    }
}
