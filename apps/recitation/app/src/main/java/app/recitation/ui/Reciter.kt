package app.recitation.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import app.recitation.R
import app.recitation.core.Corrections
import app.recitation.core.Drill
import app.recitation.core.Ending
import app.recitation.core.Expected
import app.recitation.core.VerseFinder
import app.recitation.core.Follower
import app.recitation.core.Mel
import app.recitation.core.SecondHearing
import app.recitation.core.Silences
import app.recitation.core.TajweedReference
import app.recitation.core.HeardScript
import app.recitation.core.Trail
import app.recitation.core.WordForms
import app.recitation.core.WordRecited
import app.recitation.data.Mistakes
import app.recitation.data.Stats
import app.recitation.speech.EngineStore
import app.recitation.speech.Mic
import app.recitation.speech.TajweedEar
import app.recitation.speech.TajweedStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Listens to the reader reciting to the phone and corrects them, all on the phone. Either
 * one verse it is told ([toggle]): the microphone is opened, the word being recited is
 * found as it goes, and when the reader is done (they fall silent, or press the button
 * again) the tajweed model listens and the corrections are worked out. Or a surah, from wherever the reader begins ([follow]): the
 * verse and the word are found by what is heard, and each verse is gone over as the reader
 * goes on to the next (see [Follower]). The verses recited before keep what was heard of
 * them. It lives as long as the screen that made it, and lets go of the microphone with it.
 */
@Stable
class Reciter(private val context: Context, private val scope: CoroutineScope, private val says: Says) {
    /** What it says when it can't: the microphone not allowed, or not to be had; nothing heard; a verse it has no reference for; anything else (takes the reason). */
    class Says(val refused: String, val busy: String, val nothing: String, val unknown: String, val failed: String, val unfound: String = "")

    /** The verse, counted from 1, that is being recited or was recited last; 0 before any. */
    var verse by mutableIntStateOf(0)
        private set

    /** Where reciting that verse stands. */
    var state by mutableStateOf<Reciting>(Reciting.Idle)
        private set

    /** The word of that verse being recited, counted from 0, while the microphone is open; -1 before the first sound. */
    var reached by mutableIntStateOf(-1)
        private set

    /** How far through that word the reader is, 0..1, as far as can be told: for lighting the letter being said. */
    var reachedPart by mutableFloatStateOf(0f)
        private set

    /** How loud the microphone hears the reader this moment, 0..1: shown while it listens, so they can see that it does. */
    var level by mutableFloatStateOf(0f)
        private set

    /** Every verse recited so far as it was heard the last time, by its number. */
    val heard = mutableStateMapOf<Int, List<WordRecited>>()

    val listening: Boolean get() = state == Reciting.Listening

    /** The verse a reader recited to be taken to (see [find]), once it has been found; null before, and after it has been taken. */
    var found by mutableStateOf<VerseFinder.Found?>(null)
        private set

    /** Asks the reader to allow the microphone; [allowed] is told the answer. Set by the screen. */
    var ask: () -> Unit = {}

    // What was last recited for one verse, as the microphone took it, and which verse: for playing a word of it back.
    private var take: FloatArray? = null
    private var takeOf = 0
    private val player = TakePlayer()

    /** Whether [word], of the verse recited last, can be played back as the reader said it. */
    fun canPlay(word: WordRecited): Boolean = take != null && takeOf == verse && word.heardFrom >= 0f && word.heardUntil > word.heardFrom

    /** Plays [word] back as the reader said it, with a moment either side: they hear what the phone heard. */
    fun play(word: WordRecited) {
        val sound = take ?: return
        if (canPlay(word)) player.play(sound, word.heardFrom - BEFORE_SECONDS, word.heardUntil + AFTER_SECONDS)
    }

    /** The verse recited last as the microphone took it, while it is the one on show; null otherwise. Nothing of it is kept beyond the screen. */
    val lastTake: FloatArray? get() = take?.takeIf { takeOf == verse }

    /** Plays the whole of it back, from the first of [words] that was heard to the last; false if there is nothing to play. */
    fun playAll(words: List<WordRecited>): Boolean {
        val sound = lastTake ?: return false
        val heard = words.filter { it.heardFrom >= 0f && it.heardUntil > it.heardFrom }
        if (heard.isEmpty()) return false
        player.play(sound, heard.minOf { it.heardFrom } - BEFORE_SECONDS, heard.maxOf { it.heardUntil } + AFTER_SECONDS)
        return true
    }

    /** Stops what is being played back. */
    fun hush() = player.stop()

    /** Lets go of what it holds for playing back: when its screen goes. */
    fun release() {
        player.stop()
        take = null
    }

    private var surah = 0
    private var only: Drill? = null
    private var kept = true
    private var done = false
    private var job: Job? = null
    private var waiting: Pair<Int, Int>? = null

    // The reciter's pace, kept from verse to verse: a short verse may have no natural madd to count by.
    private val tempo = ArrayList<Float>()

    /**
     * [words], what was made of [sound], with its remarks about the wording stood on a second
     * hearing of it (see [SecondHearing]): the model is given the sound again, played a
     * little faster, and a remark it doesn't make that time too is left out. Only a
     * recitation with such a remark in it is heard twice.
     */
    private fun confirmed(words: List<WordRecited>, sound: FloatArray, forms: List<WordForms>): List<WordRecited> {
        val again = SecondHearing.sound(sound)
        val script = Ears.get(context).hear(again)
        if (script.symbols.length < 2) return words
        // The pace is the first hearing's to set: this one is played faster.
        return Corrections.confirmed(words, Corrections.of(Expected.recited(forms, script.symbols, silences = Silences.among(script, again)), script, tempo = ArrayList(tempo)))
    }

    /**
     * The microphone button of [verse] of [surah]: opens the microphone on it, or, with the
     * microphone open, says the reader is done. Asks for the microphone the first time.
     * Recited for an exercise on one thing ([only]), only that thing is kept of what was
     * corrected (see [Mistakes.note]). A go that isn't [kept] leaves no trace: nothing of it
     * is kept to go over, and it isn't counted among the day's verses (a mistake made on
     * purpose, to feel the difference, is not a mistake to come back to).
     */
    fun toggle(surah: Int, verse: Int, only: Drill? = null, kept: Boolean = true) {
        this.only = only
        this.kept = kept
        when {
            listening -> done = true
            state == Reciting.Checking -> {}
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> recite(surah, verse)
            else -> {
                waiting = surah to verse
                ask()
            }
        }
    }

    /** The reader's answer to being asked for the microphone. */
    fun allowed(granted: Boolean) {
        val (surah, verse) = waiting ?: return
        waiting = null
        if (granted) {
            if (surah == FIND) findVerse() else if (verse == 0) followFrom(surah) else recite(surah, verse)
        } else {
            this.verse = verse
            state = Reciting.Failed(says.refused)
        }
    }

    /**
     * The page's microphone: opens it on [surah], to follow the reader from whichever
     * verse they begin at; with it open, says the reader is done; and after something
     * couldn't be done, puts that away. Asks for the microphone the first time.
     */
    fun follow(surah: Int) {
        when {
            listening -> done = true
            state == Reciting.Checking -> {}
            state is Reciting.Failed -> rest()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> followFrom(surah)
            else -> {
                waiting = surah to 0
                ask()
            }
        }
    }

    /**
     * The microphone for finding a verse by saying it: opens it, and when the reader falls
     * silent (or presses again) has the model listen and looks what it heard up among all
     * the verses of the Quran (see [VerseFinder]); the verse is then in [found]. Asks for the
     * microphone the first time.
     */
    fun find() {
        when {
            listening -> done = true
            state == Reciting.Checking -> {}
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> findVerse()
            else -> {
                waiting = FIND to 0
                ask()
            }
        }
    }

    private fun findVerse() {
        job?.cancel()
        player.stop()
        take = null
        verse = 0
        found = null
        state = Reciting.Listening
        reached = -1
        done = false
        job = scope.launch {
            // Every verse of the Quran as it sounds is read from the reference while the reader recites: it takes a moment the first time.
            val finder = async(Dispatchers.Default) { runCatching { finder(context) }.getOrNull() }
            val blocks = ArrayList<FloatArray>()
            var samples = 0
            try {
                val ending = Ending()
                Mic.sound().takeWhile { !done }.collect { block ->
                    blocks += block
                    samples += block.size
                    ending.add(block)
                    level = maxOf(loudness(block), level * LEVEL_FALL)
                    // Done when they fall silent after reciting, when no voice comes at all, or at as much as the model takes at once.
                    if (samples >= LONGEST || ending.over(Ending.MID_VERSE, found = false)) done = true
                }
            } catch (e: Mic.Unavailable) {
                finder.cancel()
                state = Reciting.Failed(says.busy)
                return@launch
            }
            level = 0f
            state = Reciting.Checking
            state = try {
                withContext(Dispatchers.Default) {
                    val sound = FloatArray(samples)
                    var at = 0
                    for (block in blocks) { System.arraycopy(block, 0, sound, at, block.size); at += block.size }
                    val script = Ears.get(context).hear(sound)
                    val all = finder.await()
                    when {
                        script.symbols.length < 2 -> Reciting.Failed(says.nothing)
                        all == null -> Reciting.Failed(says.unknown)
                        else -> all.find(script.symbols)?.let { found = it; Reciting.Idle } ?: Reciting.Failed(says.unfound)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Reciting.Failed(says.failed.format(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    /** The verse found has been gone to: it is not found a second time. */
    fun took() {
        found = null
    }

    /** Forgets what was heard of [verse]. */
    fun forget(verse: Int) {
        heard.remove(verse)
        if (verse == this.verse && !listening && state != Reciting.Checking) state = Reciting.Idle
    }

    /** Lets go of whatever it is at: for the screen moving to another verse. */
    fun rest() {
        player.stop()
        job?.cancel()
        state = Reciting.Idle
        reached = -1
        reachedPart = 0f
        level = 0f
    }

    private fun recite(surah: Int, verse: Int) {
        if (surah != this.surah) {
            tempo.clear()
            heard.clear()
            this.surah = surah
        }
        job?.cancel()
        player.stop()
        take = null
        this.verse = verse
        heard.remove(verse)
        state = Reciting.Listening
        reached = -1
        done = false
        job = scope.launch {
            val forms = withContext(Dispatchers.Default) {
                runCatching { context.assets.open(REFERENCE).use { TajweedReference.surah(it, surah) }.getOrNull(verse - 1) }.getOrNull()
            }
            val blocks = ArrayList<FloatArray>()
            var samples = 0
            fun soFar(): FloatArray {
                val sound = FloatArray(samples)
                var at = 0
                for (block in blocks) { System.arraycopy(block, 0, sound, at, block.size); at += block.size }
                return sound
            }
            /** The last [count] samples of what has been recited. */
            fun tail(count: Int): FloatArray {
                val sound = FloatArray(count)
                var at = count
                for (block in blocks.asReversed()) {
                    val take = minOf(at, block.size)
                    System.arraycopy(block, block.size - take, sound, at - take, take)
                    at -= take
                    if (at == 0) break
                }
                return sound
            }
            val trail = forms?.let { Trail(Expected.breath(it, 0, it.size)) }
            // What was recited, gone over ahead of its end: begun as soon as the reader falls quiet,
            // so that if they are done the answer is that much nearer. Dropped if they go on.
            val outer = this
            var early: Deferred<Pair<FloatArray, HeardScript>?>? = null
            var earlyAt = 0
            try {
                coroutineScope {
                    // The model listens to the last few seconds of what is being recited, over and over, as
                    // fast as it can, only to find the word and the letter that have been reached, which are
                    // lit. Only the last few seconds, so that it is as quick at the end of a long verse as at
                    // its start. It judges nothing yet.
                    val following = launch {
                        var looked = 0
                        while (trail != null) {
                            delay(LOOK_GAP_MS)
                            // Not while what was recited is being gone over ahead of its end: the two would only slow each other.
                            if (samples < Mel.SAMPLE_RATE / 2 || samples == looked || early != null) continue
                            looked = samples
                            val fromTheStart = samples <= TAIL
                            val sound = if (fromTheStart) soFar() else tail(TAIL)
                            val symbols = withContext(Dispatchers.Default) { runCatching { Ears.get(context).hear(sound).symbols }.getOrNull() } ?: continue
                            trail.heard(symbols, fromTheStart)
                            reached = trail.word
                            reachedPart = trail.part
                        }
                    }
                    // Until the reader is done, or the model has as much as it takes at once. The reader needn't say
                    // so: they are done when they fall silent after reciting, the sooner the nearer the verse's end
                    // they have been heard to be, and when no voice has come at all (see Ending and Trail).
                    val ending = Ending()
                    Mic.sound().takeWhile { !done }.collect { block ->
                        blocks += block
                        samples += block.size
                        ending.add(block)
                        level = maxOf(loudness(block), level * LEVEL_FALL)
                        val quiet = ending.quiet()
                        // The reader went on after falling quiet: what was begun on is of no use.
                        if (early != null && quiet < (samples - earlyAt).toFloat() / Mel.SAMPLE_RATE) {
                            early?.cancel()
                            early = null
                        }
                        if (early == null && forms != null && quiet >= EARLY_SECONDS) {
                            earlyAt = samples
                            val taken = soFar()
                            early = outer.async(Dispatchers.Default) { runCatching { taken to Ears.get(context).hear(taken) }.getOrNull() }
                        }
                        if (samples >= LONGEST || ending.over(trail?.wait() ?: Ending.MID_VERSE, found = (trail?.place ?: 0) > 0)) done = true
                    }
                    following.cancel()
                }
            } catch (e: Mic.Unavailable) {
                early?.cancel()
                state = Reciting.Failed(says.busy)
                return@launch
            }
            level = 0f
            state = Reciting.Checking
            // If it was begun on while the reader was quiet, and they stayed quiet, that is the answer.
            val ahead = early?.await()
            val sound = ahead?.first ?: soFar()
            state = try {
                withContext(Dispatchers.Default) {
                    if (forms == null) Reciting.Failed(says.unknown) else {
                        val script = ahead?.second ?: Ears.get(context).hear(sound)
                        if (script.symbols.length < 2) Reciting.Failed(says.nothing)
                        // Where the reciter fell silent, a word may have been stopped on: not a mistake.
                        else {
                            val words = Corrections.of(Expected.recited(forms, script.symbols, silences = Silences.among(script, sound)), script, tempo = tempo)
                            Reciting.Heard(if (Corrections.wording(words)) confirmed(words, sound, forms) else words, Corrections.fast(script))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Reciting.Failed(says.failed.format(e.message ?: e.javaClass.simpleName))
            }
            (state as? Reciting.Heard)?.let {
                // Kept in memory until the next verse is recited, so a word of it can be played back.
                take = sound
                takeOf = verse
                heard[verse] = it.words
                if (kept) {
                    // Kept for the exercises: what was corrected, and what has been put right.
                    Mistakes.get(context).note(surah, verse, it.words, only)
                    // And for the day: a verse recited, sound or not.
                    // And, said through (no word of it left unsaid) and not for an exercise on one thing, it is one more verse of its surah said.
                    if (it.words.isNotEmpty()) Stats.get(context).recited(it.words.all { word -> word.sound }, if (only == null && Corrections.saidThrough(it.words)) surah else 0, verse)
                }
            }
        }
    }

    private fun followFrom(surah: Int) {
        if (surah != this.surah) {
            tempo.clear()
            heard.clear()
            this.surah = surah
        }
        job?.cancel()
        verse = 0
        state = Reciting.Listening
        reached = -1
        done = false
        job = scope.launch {
            val verses = withContext(Dispatchers.Default) {
                runCatching { context.assets.open(REFERENCE).use { TajweedReference.surah(it, surah) } }.getOrNull().orEmpty()
            }
            val follower = withContext(Dispatchers.Default) {
                runCatching {
                    // The basmala a reader begins with is a verse of Al-Fatihah alone, and At-Tawbah has none.
                    val opening = if (surah == 1 || surah == 9) null else context.assets.open(REFERENCE).use { TajweedReference.surah(it, 1) }.firstOrNull()
                    Follower(verses, opening, tempo).takeIf { verses.isNotEmpty() }
                }.getOrNull()
            }
            if (follower == null) {
                state = Reciting.Failed(says.unknown)
                return@launch
            }
            // The sound not yet heard for good, and how much has been: a stretch is handed on
            // where the reader falls silent, and what is left is heard again at every look.
            val blocks = ArrayList<FloatArray>()
            var samples = 0
            var taken = 0L
            var failed: String? = null
            // The sound heard for good is kept a while longer, each stretch with where it began: a verse whose
            // wording is remarked on is heard a second time, as a verse recited by itself is (see SecondHearing).
            val kept = ArrayList<Pair<Long, FloatArray>>()
            /** The sound recited [from] until [until], in seconds, with a little either side; null if it is no longer kept, or is more than the model takes at once. */
            fun soundOf(from: Float, until: Float): FloatArray? {
                val first = kept.firstOrNull()?.first ?: return null
                val a = maxOf(first, (from * Mel.SAMPLE_RATE).toLong() - SPAN_MARGIN)
                val b = minOf(kept.last().let { it.first + it.second.size }, (until * Mel.SAMPLE_RATE).toLong() + SPAN_MARGIN)
                if ((from * Mel.SAMPLE_RATE).toLong() < first || b - a < LEAST || b - a > LONGEST) return null
                val sound = FloatArray((b - a).toInt())
                for ((start, stretch) in kept) {
                    val lo = maxOf(a, start)
                    val hi = minOf(b, start + stretch.size)
                    if (hi > lo) System.arraycopy(stretch, (lo - start).toInt(), sound, (lo - a).toInt(), (hi - lo).toInt())
                }
                return sound
            }
            suspend fun look(last: Boolean) {
                val sound = FloatArray(samples)
                var at = 0
                for (block in blocks) { System.arraycopy(block, 0, sound, at, block.size); at += block.size }
                val (cut, finished) = withContext(Dispatchers.Default) {
                    val ear = Ears.get(context)
                    val cut = (if (last) sound.size else Breaths.end(sound)).takeIf { it >= LEAST } ?: 0
                    if (cut > 0) {
                        val stretch = sound.copyOf(cut)
                        follower.add(ear.hear(stretch), taken.toFloat() / Mel.SAMPLE_RATE, Silences.of(stretch))
                        kept += taken to stretch
                        while (kept.size > 1 && kept.sumOf { it.second.size } > KEPT) kept.removeAt(0)
                    }
                    val pending = if (!last && sound.size - cut >= LEAST) ear.hear(sound.copyOfRange(cut, sound.size)) else null
                    // A remark about the wording stands only if a second hearing of the verse makes it too.
                    cut to follower.look(pending, last).map { verse ->
                        val again = if (Corrections.wording(verse.words)) soundOf(verse.from, verse.until) else null
                        val forms = verses.getOrNull(verse.verse)
                        if (again == null || forms == null) verse else Follower.Finished(verse.verse, confirmed(verse.words, again, forms), verse.from, verse.until)
                    }
                }
                for (verse in finished) {
                    heard[verse.verse + 1] = verse.words
                    Mistakes.get(context).note(surah, verse.verse + 1, verse.words)
                    // One more verse of the surah said only where it was said through: a verse with a word left unsaid counts for the day, and no more.
                    if (verse.words.isNotEmpty()) Stats.get(context).recited(verse.words.all { it.sound }, if (Corrections.saidThrough(verse.words)) surah else 0, verse.verse + 1)
                }
                // Dropped from the front of what is kept; more has come in at the back meanwhile.
                var drop = cut
                while (drop > 0 && blocks.isNotEmpty()) {
                    val first = blocks[0]
                    if (first.size <= drop) { drop -= first.size; blocks.removeAt(0) } else { blocks[0] = first.copyOfRange(drop, first.size); drop = 0 }
                }
                samples -= cut
                taken += cut
                verse = follower.verse + 1
                reached = follower.word
            }
            try {
                coroutineScope {
                    // About once a second: where the reader is, and any verse they have finished.
                    val looking = launch {
                        var waited = 0L
                        while (!done) {
                            delay(LOOK_STEP_MS)
                            waited += LOOK_STEP_MS
                            if (waited < FOLLOW_EVERY_MS) continue
                            waited = 0
                            try {
                                look(last = false)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                failed = says.failed.format(e.message ?: e.javaClass.simpleName)
                                done = true
                            }
                        }
                    }
                    // Until the reader says they are done.
                    Mic.sound().takeWhile { !done }.collect { block ->
                        blocks += block
                        samples += block.size
                    }
                    // A look under way is let finish: what it took in is taken in once.
                    looking.join()
                }
            } catch (e: Mic.Unavailable) {
                state = Reciting.Failed(says.busy)
                return@launch
            }
            failed?.let {
                state = Reciting.Failed(it)
                return@launch
            }
            state = Reciting.Checking
            state = try {
                look(last = true)
                if (taken == 0L || (heard.isEmpty() && follower.verse < 0)) Reciting.Failed(says.nothing) else Reciting.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Reciting.Failed(says.failed.format(e.message ?: e.javaClass.simpleName))
            }
            reached = -1
        }
    }
}

/**
 * Where a stretch of sound still being recited can be handed on to be heard for good:
 * in the middle of the last silence the reader has made in it, so no word is cut in two.
 */
internal object Breaths {
    /** The shortest stretch handed on, and the longest one kept waiting for a silence, in seconds: the model takes under half a minute at once. */
    private const val SHORTEST = 0.8f
    private const val LONGEST = 24

    /** How long a silence the reader is still in has to have lasted to end a stretch, in seconds. */
    private const val STILL_SILENT = 0.7f

    /** How many samples from the start of [sound] the stretch ends; 0 if it isn't to end yet. */
    fun end(sound: FloatArray): Int {
        val seconds = sound.size.toFloat() / Mel.SAMPLE_RATE
        val silences = Silences.of(sound)
        for (s in silences.size / 2 - 1 downTo 0) {
            val from = silences[2 * s]
            val until = silences[2 * s + 1]
            if (from < SHORTEST) break
            // Over, the reader reciting again; or still going on, and long enough to be a breath.
            if (until < seconds - 0.1f || until - from >= STILL_SILENT) return ((from + until) / 2 * Mel.SAMPLE_RATE).toInt()
        }
        return if (seconds > LONGEST) LONGEST * Mel.SAMPLE_RATE else 0
    }
}

/** A [Reciter] for the screen on show. */
@Composable
fun rememberReciter(): Reciter {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val says = Reciter.Says(
        refused = stringResource(R.string.voice_no_mic), busy = stringResource(R.string.voice_mic_busy),
        nothing = stringResource(R.string.recite_nothing_heard), unknown = stringResource(R.string.recite_no_reference),
        failed = stringResource(R.string.recite_failed, "%s"), unfound = stringResource(R.string.recite_unfound),
    )
    val reciter = remember { Reciter(context, scope, says) }
    DisposableEffect(reciter) { onDispose { reciter.release() } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { reciter.allowed(it) }
    reciter.ask = { ask.launch(Manifest.permission.RECORD_AUDIO) }
    return reciter
}

/**
 * Reciting to the phone on the page of a surah: what the page shows of it. [verse]
 * (counted from 1; 0 until it is known) is the verse the reader is heard to be at, [state]
 * where the reciting stands, [reached] the word of that verse being recited while the
 * microphone is open, and [heard] every verse gone over so far as it was heard, by its
 * number. [onToggle] opens the microphone, or with it open says the reader is done;
 * [onForget] takes a verse's corrections off the page.
 */
class PageRecital(
    val verse: Int,
    val state: Reciting,
    val reached: Int,
    val heard: Map<Int, List<WordRecited>>,
    val onToggle: () -> Unit,
    val onForget: (verse: Int) -> Unit,
) {
    /** Whether the reader is reciting to the phone, or that is being got ready, gone over, or couldn't be done: the bar for it shows. */
    val active: Boolean get() = state != Reciting.Idle && state !is Reciting.Heard
}

/** Reciting to the phone on the page of the surah on show; null where that isn't offered. */
val LocalPageRecital = compositionLocalOf<PageRecital?> { null }

/**
 * Reciting to the phone on the page of [surah]. The model it checks with is fetched by the
 * background work: [fetching] is how far that has got (null when it isn't being fetched
 * now), and [onWant] asks for it: by itself when the page opens, or because reciting was
 * asked for before it was here, in which case the microphone opens as soon as it is.
 */
@Composable
fun rememberPageRecital(surah: Int, fetching: Float?, onWant: (pressed: Boolean) -> Unit): PageRecital {
    val context = LocalContext.current.applicationContext
    val reciter = rememberReciter()
    val store = remember { TajweedStore(context) }
    val engine = remember { EngineStore(context) }
    // Looked at again whenever the fetching moves: it ends with the model on the phone.
    val ready = remember(fetching) { store.isReady && engine.isReady }
    // Reciting was asked for before the model was here: the fetching shows, and the microphone opens when it is.
    var wanted by remember(surah) { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!ready) onWant(false) }
    LaunchedEffect(ready, wanted) {
        if (ready && wanted) {
            wanted = false
            reciter.follow(surah)
        }
    }
    return PageRecital(
        verse = if (ready) reciter.verse else 0,
        state = when {
            ready -> reciter.state
            wanted -> Reciting.Fetching(R.string.recite_getting_model, fetching ?: Reciting.Fetching.UNKNOWN)
            else -> Reciting.Idle
        },
        reached = reciter.reached,
        heard = reciter.heard,
        onToggle = {
            when {
                ready -> reciter.follow(surah)
                // Asked for again while it is being fetched: not wanted after all.
                wanted -> wanted = false
                else -> {
                    wanted = true
                    onWant(true)
                }
            }
        },
        onForget = reciter::forget,
    )
}

/** The tajweed model, opened once and kept for as long as the app runs: opening it takes a moment. */
internal object Ears {
    private var ear: TajweedEar? = null

    @Synchronized
    fun get(context: Context): TajweedEar {
        val file = TajweedStore(context).file
        // Opened on the file that was here before a newer one was fetched: that one is opened in its place.
        ear?.let { if (it.model == file) return it else runCatching { it.close() } }
        EngineStore(context).start()
        return TajweedEar(file).also { ear = it }
    }
}

/** The longest a recitation is listened to in one go, in samples: what the model takes at once. */
private const val LONGEST = TajweedEar.LONGEST_SECONDS * Mel.SAMPLE_RATE

/** How often, while the reader recites a surah, the word they have reached is looked for. */
private const val FOLLOW_EVERY_MS = 900L

/** In place of a surah's number: the microphone was asked for to find a verse by saying it. */
private const val FIND = -1

/** Every verse of the Quran as it sounds, read from the reference once and kept: for finding a verse by saying it. */
@Volatile private var verseFinder: VerseFinder? = null
private fun finder(context: Context): VerseFinder = verseFinder ?: synchronized(Reciter::class.java) {
    verseFinder ?: VerseFinder(context.assets.open(REFERENCE).use { TajweedReference.surahs(it, (1..114).toSet()) }).also { verseFinder = it }
}

/** How much of the sound a surah is followed in is kept for a second hearing of a verse, in samples (two minutes); and how much either side of a verse goes with it (a fifth of a second). */
private const val KEPT = 120 * Mel.SAMPLE_RATE
private const val SPAN_MARGIN = Mel.SAMPLE_RATE / 5

/** How long is left between two looks for the word and letter reached in a verse: they follow one another as fast as the model answers. */
private const val LOOK_GAP_MS = 150L

/** How much of the end of what is being recited is listened to at each look, in samples: three and a half seconds. */
private const val TAIL = 7 * Mel.SAMPLE_RATE / 2

/** How long the reader has to have been quiet before what they recited is gone over ahead of its end, in seconds. */
private const val EARLY_SECONDS = 0.35f

/** How fast the level shown falls back between two blocks of sound. */
private const val LEVEL_FALL = 0.85f

/** How loud a block of sound is, 0..1: from a whisper's level to a full voice's, by ear (in decibels). */
private fun loudness(block: FloatArray): Float {
    var sum = 0.0
    for (sample in block) sum += sample.toDouble() * sample
    val rms = kotlin.math.sqrt(sum / block.size.coerceAtLeast(1))
    return (((20 * kotlin.math.log10(rms + 1e-6)) + 55) / 45).toFloat().coerceIn(0f, 1f)
}

/** How much is played either side of a word played back, in seconds: enough to hear how it was come to and left. */
private const val BEFORE_SECONDS = 0.15f
private const val AFTER_SECONDS = 0.25f

/** How often, between two looks, it is asked whether the reader is done. */
private const val LOOK_STEP_MS = 100L

/** The least sound worth hearing, in samples: half a second. */
private const val LEAST = Mel.SAMPLE_RATE / 2

/** The reference file in the app's package: what a correct recitation of every word sounds like. Gzipped, but not named so: Android's build would unpack it. */
internal const val REFERENCE = "tajweed_reference.bin"
