package app.recitation.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.key
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import app.recitation.data.Verse
import app.recitation.data.Marks
import app.recitation.widget.StreakWidgets
import app.recitation.widget.VerseWidgets
import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.recitation.AppModel
import app.recitation.R
import app.recitation.Reading
import app.recitation.Screen
import app.recitation.core.inPassages
import app.recitation.core.surahOf
import app.recitation.core.MORNING_ADHKAR
import app.recitation.core.PlayedThrough
import app.recitation.core.SURAHS
import app.recitation.core.Timings
import app.recitation.core.Topic
import app.recitation.data.Place
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import app.recitation.data.Appearance
import app.recitation.data.BrightnessEdge
import app.recitation.data.DailyVerse
import app.recitation.data.IndoPakFont
import app.recitation.data.Kind
import app.recitation.data.Pack
import app.recitation.data.Pin
import app.recitation.data.Playlist
import app.recitation.data.Script
import app.recitation.data.Settings
import app.recitation.data.Space
import androidx.compose.runtime.produceState
import java.time.LocalDate
import app.recitation.data.SurahNames
import app.recitation.data.Track
import app.recitation.data.VerseCollection
import app.recitation.data.VerseRef
import app.recitation.player.Artwork
import app.recitation.player.PlaybackService
import app.recitation.prepare.Playing
import app.recitation.prepare.PrepareWorker
import app.recitation.prepare.Progress
import app.recitation.prepare.Step
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The whole app: which screen shows, and the pop-ups over it. */
@Composable
fun App(model: AppModel, choices: Choices) {
    BackHandler(enabled = model.screen != Screen.Home || model.query != null) { model.back() }
    UpdateDialog()

    // The surahs' names in calligraphy, once that font has been fetched; plainer calligraphy until then.
    val surahNames by SurahNames.font.collectAsStateWithLifecycle()
    // The rules of recitation open over whatever is showing, which stays as it was underneath.
    var rules by rememberSaveable { mutableStateOf(false) }
    // What the page is made of (script, word meanings, translation, exegesis) is chosen from
    // lists that open over whatever is showing; so does a verse's exegesis.
    var picking by remember { mutableStateOf<Kind?>(null) }
    var explaining by remember { mutableStateOf<VerseRef?>(null) }
    val choosing = remember(model.chosen, model.explainers, choices.script) { Choosing(model.chosen + (Kind.SCRIPT to Pack.of(choices.script)), model.explainers.size) { picking = it } }
    val explain: (Int) -> Unit = { verse -> model.reading?.let { explaining = VerseRef(it.surah, verse) } }
    // A verse the surah's page is asked to go to, from the page of explanations.
    val asked = remember { mutableStateOf<Int?>(null) }
    val teaching = remember(model.teaching) { Teaching(model.teaching, model::teachIn) }
    CompositionLocalProvider(
        LocalSurahNames provides surahNames, LocalTajweedRules provides { rules = true }, LocalChoosing provides choosing, LocalExplain provides explain, LocalTeaching provides teaching, LocalVerseAsked provides asked,
    ) {
        Screens(
            model, choices, explaining, onExplained = { explaining = null }, onExplainers = { picking = Kind.EXEGESIS },
            onVerse = { verse -> explaining = null; asked.value = verse - 1 },
            // From the verse of the day: its surah opens at it, and the explanations over that once the surah is read.
            onExplain = { verse -> model.openVerse(verse); explaining = verse },
        )
        // Back at the first screen with a surah that never opened: its explanations aren't left waiting for it.
        LaunchedEffect(model.screen) { if (model.screen == Screen.Home) explaining = null }
        AnimatedVisibility(rules, enter = fadeIn() + slideInVertically { it / 12 }, exit = fadeOut() + slideOutVertically { it / 12 }) {
            TajweedRulesPage(onBack = { rules = false })
        }
        picking?.let { kind -> PackPicker(kind, model, choices.script, choices::write, onMeanings = { choices.show(true) }, onDismiss = { picking = null }) }
    }
}

@Composable
private fun Screens(
    model: AppModel, choices: Choices, explaining: VerseRef?, onExplained: () -> Unit, onExplainers: () -> Unit, onVerse: (Int) -> Unit,
    onExplain: (VerseRef) -> Unit = {},
) {
    val context = LocalContext.current
    val playlists by model.library.playlists.collectAsStateWithLifecycle()
    val progress by PrepareWorker.progress.collectAsStateWithLifecycle()
    val fetching by PrepareWorker.fetching.collectAsStateWithLifecycle()

    val indopak by IndoPakFont.font.collectAsStateWithLifecycle()

    // One line to the player for the whole app, so leaving a surah, or the app, doesn't stop the recitation.
    val playback = rememberPlayback(onMovedOn = model::playing)

    // Preparing shows its progress in a notification; Android 13+ wants a yes for that. It runs either way.
    var asked by remember { mutableStateOf<List<Track>?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        asked?.let(model::want)
        asked = null
    }
    val get: (List<Track>) -> Unit = { tracks ->
        val needsAsking = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) {
            asked = tracks
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            model.want(tracks)
        }
    }

    val pins by model.marks.pins.collectAsStateWithLifecycle()
    val collections by model.marks.collections.collectAsStateWithLifecycle()
    val listening by model.stats.listening.collectAsStateWithLifecycle()
    // For what is written to the phone at a press: a surah marked, its marks cleared, a new khatma begun.
    val scope = rememberCoroutineScope()
    // How many verses the reader means to recite each day: the streak, the Stats tab and the Practise tab all show it.
    var target by remember { mutableIntStateOf(Settings.reciteTarget(context)) }
    val mistakes by model.mistakes.tally.collectAsStateWithLifecycle()

    // One line of truth about the background work, so nothing ever just sits there unexplained.
    val tracks = playlists.flatMap { it.tracks }
    // The listening comes first in it; a sound being downloaded meanwhile stands beside that, or alone when nothing else is going on.
    fun work(progress: Progress) = tracks.firstOrNull { it.id == progress.trackId }.let { Status.Working(progress, it?.title, it?.surah ?: 0) }
    val working = progress ?: fetching
    val status: Status? = when {
        working != null -> work(working).copy(fetching = fetching?.takeIf { it !== working }?.let(::work))
        tracks.none { it.wanted && !it.ready } -> null
        model.paused -> Status.Paused
        model.refusedForNow -> Status.Refused
        model.waitingForNetwork -> Status.WaitingForNetwork
        else -> Status.Starting
    }
    val actions = remember(model) { StatusActions(model::pause, model::resume, model::cancel) }

    // What is reciting in the background, on the screens that aren't its surah.
    val nowPlaying: @Composable () -> Unit = {
        val reciting = playback.trackId?.let { id -> tracks.firstOrNull { it.id == id } }
        val player = playback.controller
        if (reciting != null && player != null) {
            // Where the recitation is, looked at twice a second: enough for a line and a clock.
            var at by remember(reciting.id) { mutableIntStateOf(player.currentPosition.toInt()) }
            LaunchedEffect(player, reciting.id, playback.playing) {
                while (true) {
                    at = player.currentPosition.toInt()
                    delay(if (playback.playing) 500 else 1_500)
                }
            }
            // When each verse starts, exactly or roughly, for the verse being recited and the buttons that go from verse to verse.
            val starts = verseStarts(model, reciting)
            val verse = starts.indexOfLast { it != null && it <= at }
            fun goTo(ms: Int) {
                player.seekTo(ms.toLong())
                at = ms
            }
            NowPlayingBar(
                surah = surahOf(reciting.surah) ?: SURAHS[0],
                playing = playback.playing,
                position = at, duration = playback.duration,
                verse = verse + 1,
                verses = if (inPassages(reciting.surah)) 0 else starts.size,
                onPlayPause = { if (player.reciting) player.pause() else player.recite() },
                // Back to the start of this verse, or to the one before if it has only just begun.
                onPrevious = if (verse < 0) null else ({
                    val start = starts[verse] ?: 0
                    goTo(if (at - start > 2_000 || verse == 0) start else starts.take(verse).lastOrNull { it != null } ?: 0)
                }),
                onNext = starts.drop(verse + 1).firstOrNull { it != null }?.let { next -> { goTo(next) } },
                // From the page of explanations too, which is over the surah: it closes.
                onOpen = { onExplained(); model.openSurah(reciting.surah, prefer = reciting) },
                onStop = { player.stop(); player.clearMediaItems() },
            )
        }
    }

    // Asked for by a tap on the recitation's notification.
    LaunchedEffect(model.showReciting, playback.trackId) {
        val reciting = playback.trackId?.let { id -> tracks.firstOrNull { it.id == id } }
        if (model.showReciting && reciting != null) {
            model.showReciting = false
            if ((model.screen as? Screen.Surah)?.trackId != reciting.id) model.openSurah(reciting.surah, prefer = reciting)
        }
    }

    // The first screen is kept as it was left while another is open: how far down its lists were, which of them was
    // filtered, whether its menu was out. (Until 1.171 it came back at the top of its list of surahs each time a surah was left.)
    val kept = rememberSaveableStateHolder()
    // What the app is at goes down to every screen, each of which shows it in one of its bars.
    CompositionLocalProvider(LocalDoing provides status?.let { Doing(it, actions) }) {
    // A screen gone to comes in from the side reading goes to. Only it is drawn while it does: the one left is gone at once.
    ScreenEntering(model.screen::class) {
    when (val screen = model.screen) {
        Screen.Home -> kept.SaveableStateProvider("home") { HomeContent(
            tab = model.tab,
            onTab = { model.tab = it },
            playlists = playlists,
            status = status,
            actions = actions,
            recited = tracks.filter { it.canPlay }.map { it.surah }.toSet(),
            unheard = tracks.filter { it.canPlay }.map { it.surah }.toSet() - tracks.filter { it.ready }.map { it.surah }.toSet(),
            queued = tracks.filter { it.wanted && !it.ready }.map { it.surah }.toSet(),
            onSurah = { model.openSurah(it) },
            onOpen = model::open,
            onAdd = { model.link = "" },
            onPlay = { model.openSurah(it.surah, prefer = it) },
            onGet = get,
            adhkar = { modifier ->
                // Their text comes with the app: read once, when the tab is first shown.
                val adhkar by produceState(emptyList<Verse>()) { value = model.adhkar() }
                AdhkarTab(onRead = { model.openSurah(MORNING_ADHKAR) }, modifier = modifier, adhkar = adhkar, onOpen = { model.openVerse(VerseRef(MORNING_ADHKAR, it)) })
            },
            nowPlaying = nowPlaying,
            // The surah in the player is lit in the list, so it is found there at a glance.
            inPlayer = playback.trackId?.takeIf { playback.controller != null }?.let { id -> tracks.firstOrNull { it.id == id } }?.surah,
            playerGoing = playback.playing,
            // Not offered while that very recording is the one playing. Whether its sound is
            // still on the phone is looked up when the place or the playlists change, not
            // each time the screen is drawn.
            streak = listening.summary(LocalDate.now(), target),
            // The reader's own marks on the surahs, of the khatma they are in.
            listening = listening,
            onMark = { surah, on -> scope.launch(Dispatchers.IO) { model.stats.markCompleted(surah, on) } },
            onMarkHeard = { surah, on -> scope.launch(Dispatchers.IO) { model.stats.markHeard(surah, on) } },
            onRemovePlaylist = model::remove,
            onClear = { surah -> scope.launch(Dispatchers.IO) { model.stats.clearSurah(surah) } },
            lastRead = remember(model.lastRead, playlists) { model.lastReadable() }
                ?.takeIf { it.trackId != playback.trackId }?.let { place ->
                    // The verse's own words are read from the phone, a moment after the card is up; the adhkar are not named by a verse.
                    val words by produceState("", place.surah, place.verse) { value = if (inPassages(place.surah)) "" else model.wordsOf(place.surah, place.verse) }
                    surahOf(place.surah)?.let { LastRead(it, place.verse, words) }
                },
            onLastRead = { model.lastReadable()?.let(model::continueFrom) },
            onLastListen = { model.lastReadable()?.let { model.continueFrom(it, reciting = true) } },
            saved = { modifier ->
                SavedTab(
                    pins, collections, onVerse = model::openVerse, onRemovePin = { model.marks.removePin(it.id) }, onCollection = model::open, modifier = modifier,
                    onForget = { model.marks.setSaved(Marks.LATER, it, false) },
                )
            },
            stats = { modifier ->
                // Measured afresh each time the tab is opened: downloads come and go.
                val space by produceState<Space?>(null) { value = model.space() }
                StatsTab(
                    listening.summary(LocalDate.now(), target),
                    RecordingStats(tracks.count { it.ready }, tracks.size, tracks.filter { it.ready }.sumOf { it.seconds * 1000L }),
                    SavedStats(pins.size, collections.size, collections.sumOf { it.verses.size }),
                    space, modifier,
                    // The khatma the reader is in, and the surahs with a recitation: one of it can be played.
                    listening = listening, has = tracks.filter { it.canPlay }.map { it.surah }.toSet(),
                    onNewKhatma = { scope.launch(Dispatchers.IO) { model.stats.newKhatma() } },
                )
            },
            practice = { modifier ->
                // Which surah to recite from is chosen first; its verses are stepped through on the next screen.
                var choosing by remember { mutableStateOf(false) }
                var daily by remember { mutableStateOf(false) }
                // Opening the tab is reason enough to have the tajweed model fetched, so it is there when a verse is chosen.
                LaunchedEffect(Unit) { model.wantTajweed() }
                PracticeTab(
                    Exercise.entries.associateWith { Settings.voiceBest(context, it.name) },
                    onRecite = { choosing = true }, onExercise = { model.openExercise(it.ordinal) }, modifier = modifier,
                    tally = mistakes, canEcho = tracks.any { it.ready },
                    onLesson = model::openLesson, onWeak = model::openWeak, onMadd = { model.openMadd() }, onSpot = model::openSpot, onEcho = model::openEcho,
                    summary = listening.summary(LocalDate.now(), target), onDaily = { daily = true },
                )
                // The day's target of verses, and the reminder of it.
                if (daily) DailyDialog(target, onTarget = { target = it }, onDismiss = { daily = false })
                // Or the verse is found by saying it: recited to the phone, looked up in the whole Quran, and gone to.
                var finding by remember { mutableStateOf(false) }
                if (choosing) SurahPicker(onPick = { choosing = false; model.openRecite(VerseRef(it, 1)) }, onDismiss = { choosing = false }, onRecite = { choosing = false; finding = true })
                if (finding) FindVerseDialog(onFound = { surah, verse -> finding = false; model.openRecite(VerseRef(surah, verse)) }, onDismiss = { finding = false })
            },
            query = model.query,
            onQuery = model::search,
            hits = model.hits,
            onVerse = model::openVerse,
            menu = {
                // The verse of the day: looked up each time the menu is opened, its words read from the phone a moment after.
                val today = remember { LocalDate.now() }
                val at = remember(today) { DailyVerse.of(today) }
                val verse by produceState<Verse?>(null, at, model.chosen) { value = model.verse(at) }
                // Recited on from it only where a recitation of its surah is on the phone and says when the verse begins.
                val place by produceState<Place?>(null, at, playlists) { value = model.placeOf(at) }
                var opened by remember { mutableStateOf(Settings.verseOpened(context) == today.toEpochDay()) }
                val open = {
                    Settings.setVerseOpened(context, today.toEpochDay())
                    opened = true
                }
                MenuContent(
                    appearance = choices.appearance, onAppearance = choices::look,
                    verse = {
                        val shown = verse
                        val surah = surahOf(at.surah)
                        if (shown != null && surah != null) {
                            VerseOfTheDay(
                                surah, at.verse, shown, opened,
                                onOpen = { open(); model.openVerse(at) },
                                onListen = place?.let { from -> { open(); model.continueFrom(from, reciting = true) } },
                                onExplain = { open(); onExplain(at) },
                            )
                        }
                    },
                    footer = {
                        VersionFooter()
                        CopyReport()
                    },
                )
            },
        ) }
        is Screen.Collection -> {
            val collection = collections.firstOrNull { it.id == screen.id }
            if (collection == null) {
                LaunchedEffect(Unit) { model.back() }
            } else {
                CollectionContent(
                    collection, text = model::verse, onBack = { model.back() }, onVerse = model::openVerse,
                    onRemove = { model.marks.setSaved(collection.id, it, false) },
                    onDelete = { model.marks.removeCollection(collection.id) },
                )
            }
        }
        is Screen.Recordings -> {
            val playlist = playlists.firstOrNull { it.url == screen.url }
            if (playlist == null) {
                LaunchedEffect(Unit) { model.back() }
            } else {
                RecordingsContent(
                    playlist = playlist,
                    status = status,
                    actions = actions,
                    onBack = { model.back() },
                    onOpen = { model.openSurah(it.surah, prefer = it) },
                    onGet = get,
                    onCancel = model::cancel,
                    onSurah = model::setSurah,
                    onForget = model::forget,
                    onListenAgain = { get(listOf(model.listenAgain(it))) },
                    onListenToVerses = model::listenAgain,
                    onReading = model::setReading,
                    onRemove = { model.remove(playlist) },
                    nowPlaying = nowPlaying,
                )
            }
        }
        // A verse of the surah on show can be recited to the phone right on its page, from the microphone beside its number.
        is Screen.Surah -> {
            val recital = rememberPageRecital(
                screen.number,
                // The model it checks with comes by the background work, like everything else that is fetched.
                fetching = progress?.takeIf { it.trackId == null && (it.step == Step.TAJWEED || it.step == Step.ENGINE) }?.fraction,
                // A microphone tapped is a wish to fetch it now, even with the downloads paused.
                onWant = { pressed -> model.wantTajweed(); if (pressed && model.paused) model.resume() },
            )
            // The adhkar are not checked as the reader recites them (the rules are the Quran's), and have no exegesis.
            val quran = !inPassages(screen.number)
            // (A dhikr is not saved for later one press at a time: it has no number to go back to.)
            val later: ((Int, Boolean) -> Unit)? = if (quran) ({ verse, on -> model.marks.setSaved(Marks.LATER, VerseRef(screen.number, verse), on) }) else null
            // A verse's number wears what has been heard and recited of it in this khatma (a dhikr has no number).
            val verses = if (quran) listening.verses(screen.number) else KhatmaVerses()
            CompositionLocalProvider(
                LocalPageRecital provides recital.takeIf { quran }, LocalExplain provides LocalExplain.current.takeIf { quran }, LocalSaveLater provides later,
                LocalKhatmaVerses provides verses,
            ) {
                SurahScreen(model, screen, playlists, status, playback, get, pins, collections, choices, indopak)
            }
        }
        is Screen.Recite -> ReciteScreen(
            surahOf(screen.surah) ?: SURAHS[0], screen.verse, verseOf = { model.verse(VerseRef(screen.surah, it)) },
            // The model it checks with comes by the background work, like everything else that is fetched.
            fetching = progress?.takeIf { it.trackId == null && (it.step == Step.TAJWEED || it.step == Step.ENGINE) }?.fraction,
            // Pressing its button is a wish to fetch it now, even with the downloads paused.
            onWant = { pressed -> model.wantTajweed(); if (pressed && model.paused) model.resume() }, onBack = { model.back() },
            // A recording of the surah on the phone gives the reciter to be heard beside.
            voiceOf = { model.voiceOf(screen.surah, it) },
        )
        is Screen.Voice -> ExerciseScreen(Exercise.entries[screen.exercise], onBack = { model.back() })
        is Screen.Drills -> {
            // The reciter is heard a verse at a time here: the recitation that was playing is paused for it.
            LaunchedEffect(Unit) { playback.controller?.pause() }
            DrillScreen(
                title = when (screen.topic) {
                    null -> stringResource(R.string.practice_weak_title)
                    Topic.LETTERS -> stringResource(R.string.practice_pairs_title)
                    Topic.STOP -> stringResource(R.string.practice_stops_title)
                    else -> screen.topic.named()
                },
                drills = screen.drills, verseOf = { model.verse(it) },
                fetching = progress?.takeIf { it.trackId == null && (it.step == Step.TAJWEED || it.step == Step.ENGINE) }?.fraction,
                onWant = { pressed -> model.wantTajweed(); if (pressed && model.paused) model.resume() }, onBack = { model.back() },
                // How its exercise stands is kept: a lesson is learned once three goes in four are sound.
                onScore = { sound, of -> screen.topic?.let { model.mistakes.scored(it, screen.letters, sound, of) } },
                voiceOf = model::voiceOf,
            )
        }
        is Screen.Lesson -> {
            LaunchedEffect(Unit) { playback.controller?.pause() }
            LessonScreen(
                screen.topic, screen.letters, screen.hears, learned = mistakes.learned(screen.topic, screen.letters),
                onPractise = { model.openDrill(screen.topic, screen.letters) }, onBack = { model.back() },
                onCount = { model.openMadd(screen.topic.countsToHold() ?: 4) },
            )
        }
        is Screen.Madd -> {
            LaunchedEffect(Unit) { playback.controller?.pause() }
            MaddScreen(onBack = { model.back() }, hearOf = model::hearOf, counts = screen.counts)
        }
        is Screen.Spots -> {
            // The words are played apart from the recitation, which is paused for them.
            LaunchedEffect(Unit) { playback.controller?.pause() }
            SpotScreen(screen.spots, onBack = { model.back() })
        }
        is Screen.Echoes -> {
            LaunchedEffect(Unit) { playback.controller?.pause() }
            EchoScreen(
                screen.echoes, verseOf = { model.verse(it) },
                fetching = progress?.takeIf { it.trackId == null && (it.step == Step.TAJWEED || it.step == Step.ENGINE) }?.fraction,
                onWant = { pressed -> model.wantTajweed(); if (pressed && model.paused) model.resume() }, onBack = { model.back() },
            )
        }
    }
    }
    }

    // The explanations of the surah being read open as a page over it, which stays as it was underneath:
    // back from them is back at the verse the surah was left at.
    val explained = explaining?.takeIf { it.surah == model.reading?.surah }
    AnimatedVisibility(explained != null, enter = fadeIn() + slideInVertically { it / 12 }, exit = fadeOut() + slideOutVertically { it / 12 }) {
        // Kept while it leaves, so it doesn't empty first.
        var last by remember { mutableStateOf(explained) }
        if (explained != null) last = explained
        val verse = last
        val reading = model.reading
        if (verse != null && reading != null) {
            val player = playback.controller
            val reciting = playback.trackId?.let { id -> tracks.firstOrNull { it.id == id } }.takeIf { player != null }
            // Recited from a verse only where this surah's recitation is the one in the player and says when the verse starts.
            val starts = reciting?.takeIf { it.surah == verse.surah }?.let { verseStarts(model, it) }.orEmpty()
            ExplanationPage(
                verse, reading.verses, model, onChoose = onExplainers, onBack = onExplained, onOpen = onVerse,
                onPlay = if (player == null || starts.none { it != null }) null else ({ number ->
                    starts.getOrNull(number - 1)?.let { start ->
                        player.seekTo(start.toLong())
                        if (!player.reciting) player.recite()
                    }
                }),
                bottom = if (reciting != null) nowPlaying else null,
            )
        }
    }

    model.link?.let { link ->
        AddPlaylistDialog(
            link = link, busy = model.adding, error = model.addError,
            onChange = { model.link = it },
            onConfirm = { model.add(link) },
            onDismiss = { if (!model.adding) model.dropLink() },
        )
    }
}

/** When each verse of [reciting]'s surah starts in it, exactly or roughly; null for a verse it doesn't say, and none until the timings are read. */
@Composable
private fun verseStarts(model: AppModel, reciting: Track): List<Int?> {
    val starts by produceState<List<Int?>>(emptyList(), reciting.id, reciting.surah, reciting.ready) {
        value = withContext(Dispatchers.IO) {
            runCatching { Timings.decode(model.library.timings(reciting.id, reciting.surah).readText()) }.getOrNull()
                ?.let { timings -> List(surahOf(reciting.surah)?.verses ?: 0) { timings.startOfVerse(it) } }.orEmpty()
        }
    }
    return starts
}

/** A surah open to read: with its recitation playing along when one is ready, and on its own when not. */
@Composable
private fun SurahScreen(
    model: AppModel,
    screen: Screen.Surah,
    playlists: List<Playlist>,
    status: Status?,
    playback: Playback,
    get: (List<Track>) -> Unit,
    pins: List<Pin>,
    collections: List<VerseCollection>,
    choices: Choices,
    indopak: FontFamily?,
) {
    val meanings = choices.meanings
    val setMeanings: (Boolean) -> Unit = choices::show
    val textScale = choices.textScale
    val setTextScale: (Float) -> Unit = choices::size
    // The verse to open at, when the surah was opened from a pin or a collection.
    val startVerse = remember(screen.number) { model.takeStartVerse() }
    // What marks this surah's verses, and the verse whose pins and collections are open.
    val marks = remember(pins, collections, screen.number) {
        fun onPage(number: Int) = number - 1
        VerseMarks(
            pins.filter { it.at.surah == screen.number }.groupBy({ onPage(it.at.verse) }, { it.name }),
            // Kept in a collection the reader named; and, apart from those, saved for later.
            collections.filter { !it.builtIn }.flatMap { it.verses }.filter { it.surah == screen.number }.map { onPage(it.verse) }.toSet(),
            collections.filter { it.builtIn }.flatMap { it.verses }.filter { it.surah == screen.number }.map { onPage(it.verse) }.toSet(),
        )
    }
    var marking by remember(screen.number) { mutableStateOf<Int?>(null) }
    val page = Page(
        meanings, setMeanings, textScale, setTextScale,
        // The script chosen, where this surah can be shown in it: the Madinah mushaf's until its spelling and its font are here.
        (model.reading?.script ?: choices.script).let { if (it == Script.INDOPAK && indopak == null) Script.MADINAH else it },
        indopak, startVerse, marks, { marking = it }, choices.appearance, choices::look,
        choices.tajweed, choices::colour,
    )
    marking?.let { verse ->
        val here = VerseRef(screen.number, verse + 1)
        VerseMarksDialog(
            here, pins, collections,
            MarkActions(
                newPin = { model.marks.addPin(it, here) },
                movePin = { model.marks.movePin(it.id, here) },
                removePin = { model.marks.removePin(it.id) },
                keep = { collection, kept -> model.marks.setSaved(collection.id, here, kept) },
                newCollection = { model.marks.setSaved(model.marks.addCollection(it).id, here, true) },
            ),
            onDismiss = { marking = null },
        )
    }
    val reading = model.reading
    val track = reading?.track
    when {
        reading == null || reading.surah != screen.number ->
            ReaderLoading(failed = model.readingFailed, onRetry = model::reload, onBack = { model.back() })
        track != null && reading.timings != null -> PlayingReader(model, reading, track, playlists, playback, page)
        else -> ReaderContent(
            reading = reading, showMeanings = meanings && !inPassages(reading.surah), playing = false, position = { 0 }, duration = 0,
            onBack = { model.back() }, onMeanings = setMeanings, onPlayPause = {}, onSeek = {},
            textScale = textScale, onTextScale = setTextScale,
            script = page.script, indopak = page.indopak,
            startVerse = page.startVerse, marks = page.marks, onMark = page.onMark,
            appearance = page.appearance, onAppearance = page.onAppearance,
            tajweed = page.tajweed, onTajweed = page.onTajweed,
            onSurah = { model.openSurah(it) },
            onVerse = { surah, verse -> model.openVerse(VerseRef(surah, verse)) },
            withoutRecitation = {
                // Looked up afresh each time the playlists change, so the bar keeps up with the download.
                val recording = remember(playlists, screen.number) { model.anyRecordingOf(screen.number) }
                val working = (status as? Status.Working)?.on(recording?.id)
                when {
                    recording == null -> NoRecitationBar(stringResource(R.string.no_recitation))
                    recording.canPlay -> NoRecitationBar(stringResource(R.string.recitation_ready), stringResource(R.string.play), AppIcons.Play) { model.openSurah(screen.number, recording) }
                    working != null -> RecitationComingBar(working, here = true)
                    recording.wanted -> RecitationComingBar(status, here = false)
                    recording.error != null -> NoRecitationBar(recording.error, stringResource(R.string.try_again), AppIcons.Retry) { get(listOf(recording)) }
                    else -> NoRecitationBar(stringResource(R.string.recitation_not_ready), stringResource(R.string.get), AppIcons.Download) { get(listOf(recording)) }
                }
            },
        )
    }
}

/**
 * How the reader likes the app, kept from one opening of it to the next: light or dark,
 * whether each word's meaning shows, how large the verses are, and the script they are
 * written in. Word meanings are in English, so they start hidden when the phone is in Arabic.
 */
class Choices(private val context: Context, arabic: Boolean) {
    var meanings by mutableStateOf(Settings.wordMeanings(context, byDefault = !arabic))
        private set
    var textScale by mutableFloatStateOf(Settings.textScale(context))
        private set
    var script by mutableStateOf(Settings.script(context))
        private set
    var appearance by mutableStateOf(Settings.appearance(context))
        private set
    var tajweed by mutableStateOf(Settings.tajweed(context))
        private set

    /** How bright the screen is while the app is on it; below zero, as the phone has it. */
    var brightness by mutableFloatStateOf(Settings.brightness(context))
        private set
    var brightnessEdge by mutableStateOf(Settings.brightnessEdge(context))
        private set

    /** Sets how bright the screen is, and with [keep] has it so the next time the app is opened too. */
    fun light(brightness: Float, keep: Boolean) {
        this.brightness = if (brightness < 0f) -1f else brightness.coerceIn(Settings.DIMMEST, 1f)
        if (keep) Settings.setBrightness(context, this.brightness)
    }

    fun lightEdge(edge: BrightnessEdge) {
        brightnessEdge = edge
        Settings.setBrightnessEdge(context, edge)
    }

    fun colour(tajweed: Boolean) {
        this.tajweed = tajweed
        Settings.setTajweed(context, tajweed)
    }

    fun look(appearance: Appearance) {
        this.appearance = appearance
        Settings.setAppearance(context, appearance)
        // The widgets on the home screen are light or dark with the app.
        runCatching { StreakWidgets.refresh(context) }
        runCatching { VerseWidgets.refresh(context) }
    }

    fun show(meanings: Boolean) {
        this.meanings = meanings
        Settings.setWordMeanings(context, meanings)
    }

    fun size(scale: Float) {
        textScale = scale
        Settings.setTextScale(context, scale)
    }

    fun write(script: Script) {
        this.script = script
        Settings.setScript(context, script)
    }
}

/** A verse gone to counts as heard when the listening has got this far past its start. */
private const val HEARD_AHEAD_MS = 2_000

/** How long the recitation waits for a verse to be heard before playing regardless. */
private const val WAIT_AT_MOST_MS = 90_000L

/** How often, while a recitation plays, its place is kept and the listening noted. */
private const val NOTE_EVERY_MS = 4_000

/** How often the player is asked where it is while it sounds, to know which verses have been played through, in ms. */
private const val HEAR_EVERY_MS = 250L

/** How long after the playback service couldn't be reached it is tried again. */
private const val RECONNECT_AFTER_MS = 2_000L

/** How the reader has set the page up, and what marks its verses: the same whether or not a recitation plays along. */
private class Page(
    val meanings: Boolean,
    val onMeanings: (Boolean) -> Unit,
    val textScale: Float,
    val onTextScale: (Float) -> Unit,
    val script: Script,
    val indopak: FontFamily?,
    val startVerse: Int?,
    val marks: VerseMarks,
    val onMark: (Int) -> Unit,
    val appearance: Appearance,
    val onAppearance: (Appearance) -> Unit,
    val tajweed: Boolean,
    val onTajweed: (Boolean) -> Unit,
)

/**
 * Whether the player is reciting or means to be: so also while it is held up for a moment,
 * by a phone call or directions being read out, and will carry on by itself.
 */
private val Player.reciting: Boolean
    get() = playWhenReady && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED

/** Starts the recitation where the player is; a recording that had run to its end starts again. */
private fun Player.recite() {
    if (playbackState == Player.STATE_IDLE) prepare()
    if (playbackState == Player.STATE_ENDED) seekTo(0)
    play()
}

/** Recording [trackId] being listened to: [through] says which of its verses have been played through, by [timings]; [onHeard] marks them. */
class Hearing(val trackId: String, val through: PlayedThrough, val timings: Timings, val onHeard: (List<Int>) -> Unit)

/** The line to the playback service, and what it is playing. */
class Playback {
    var controller by mutableStateOf<MediaController?>(null)

    /** Reciting, or held up for a moment and about to carry on: what the play button goes by. */
    var playing by mutableStateOf(false)

    /** Sound is coming out right now. */
    var sounding by mutableStateOf(false)
    var duration by mutableIntStateOf(0)

    /** The recording loaded in the player, playing or paused; null when there is none. */
    var trackId by mutableStateOf<String?>(null)

    /** Of a stretch being said over: of which recording, and how many times it has been said through so far (see [PlaybackService.SAID]). */
    var said by mutableStateOf<Pair<String?, Int>>(null to 0)

    /**
     * The recording whose verses are being marked as they are heard, and what marks them: set by the surah's
     * page while it has the recording. Kept here, and not on the page, so the recording's running out is acted
     * on the moment the player says so, before the page has been drawn again, or with the app off the screen.
     */
    var hearing: Hearing? = null

    /** The player came to the end of the recording it was playing, by itself: its last verse has been heard, if it was played through. */
    fun ranOut() {
        val now = hearing?.takeIf { it.trackId == trackId } ?: return
        val heard = now.through.ranOut(now.timings)
        if (heard.isNotEmpty()) now.onHeard(heard)
    }

    fun read(extras: Bundle) {
        said = extras.getString(PlaybackService.TRACK) to extras.getInt(PlaybackService.SAID, 0)
    }

    fun read(player: Player) {
        playing = player.reciting
        sounding = player.isPlaying
        duration = player.duration.coerceAtLeast(0).toInt()
        trackId = player.currentMediaItem?.mediaId
    }
}

/**
 * Connects to the playback service for as long as the app's screen exists. The service
 * itself outlives the screen while it is reciting. [onMovedOn] is told when the player
 * goes on to the next recording.
 */
@Composable
private fun rememberPlayback(onMovedOn: (String) -> Unit): Playback {
    val context = LocalContext.current.applicationContext
    val playback = remember { Playback() }
    // Counts up when the service goes away (Android stopped it while nothing was playing), to connect afresh.
    var connection by remember { mutableIntStateOf(0) }
    DisposableEffect(connection) {
        var open = true
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = playback.read(player)

            // The recording ran out, each way it can: the player goes on to the next one, stops for good, or pauses at
            // the end to go back or to stay. These are told before what the player now is has been read, above.
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) playback.ranOut()
                mediaItem?.mediaId?.let(onMovedOn)
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) playback.ranOut()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) playback.ranOut()
            }
        }
        val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java)))
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    if (!open) return // this screen let go of it itself
                    playback.controller = null
                    playback.playing = false
                    playback.sounding = false
                    playback.trackId = null
                    connection++
                }

                override fun onExtrasChanged(controller: MediaController, extras: Bundle) = playback.read(extras)
            })
            .buildAsync()
        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull()
                if (open && controller != null) {
                    controller.addListener(listener)
                    playback.controller = controller
                    playback.read(controller)
                    playback.read(controller.sessionExtras)
                } else if (open) {
                    // The service couldn't be reached. Rather than wait on it for ever: once more, shortly.
                    Handler(Looper.getMainLooper()).postDelayed({ if (open) connection++ }, RECONNECT_AFTER_MS)
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            open = false
            playback.controller?.removeListener(listener)
            playback.controller = null
            MediaController.releaseFuture(future)
        }
    }
    return playback
}

/** Plays a recording and shows its words. When it ends, the playlist's next prepared recording follows. */
@Composable
private fun PlayingReader(
    model: AppModel,
    reading: Reading,
    track: Track,
    playlists: List<Playlist>,
    playback: Playback,
    page: Page,
) {
    val controller = playback.controller
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    // Until the player has switched to this recording, what it reports belongs to the one before.
    val mine = playback.trackId == track.id
    val playing = mine && playback.playing
    val sounding = mine && playback.sounding
    // Play was pressed before the player had been given this recording: it starts once it has.
    // Or the surah was opened by the play button of the place last read: it recites on as soon as it is loaded.
    var playWhenLoaded by remember(track.id) { mutableStateOf(model.takeStartReciting()) }
    val scope = rememberCoroutineScope()
    // Opened at a verse: the recitation is moved to where that verse begins, if the listening has reached it.
    val startMs = remember(track.id) { page.startVerse?.let { reading.timings?.verses?.getOrNull(it)?.firstOrNull()?.startMs } }
    var moved by remember(track.id) { mutableStateOf(false) }
    val position = remember { mutableIntStateOf(startMs ?: 0) }
    val context = LocalContext.current
    // The picture Android's own media player is given follows the app's light or dark, not the phone's.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Where this recording was left last time, read before listening now overwrites it.
    val left = remember(track.id) { Settings.place(context, track.id) }
    // Set when the recording starts from the beginning though it was left further in: offer to go there.
    var offer by remember(track.id) { mutableStateOf<Place?>(null) }

    LaunchedEffect(controller, track.id, playWhenLoaded) {
        val player = controller ?: return@LaunchedEffect
        if (player.currentMediaItem?.mediaId == track.id) {
            // Already loaded: only the place changes, and only once.
            if (startMs != null && !moved) player.seekTo(startMs.toLong())
            moved = true
            return@LaunchedEffect
        }
        // Another surah is being recited: opening this one to read doesn't stop it. It is
        // given up for this one's recording only when play is pressed here.
        if (player.reciting && !playWhenLoaded) return@LaunchedEffect
        val playlist = playlists.firstOrNull { p -> p.tracks.any { it.id == track.id } } ?: return@LaunchedEffect
        // Each comes with a picture in the theme's colours; Android's own media player takes its colours from it.
        fun item(queued: Track): MediaItem? {
            val file = model.library.audio(queued.id) ?: return null
            val surah = surahOf(queued.surah) ?: return null
            val metadata = MediaMetadata.Builder().setTitle(if (arabic) surah.arabic else arabicThenLatin(surah)).setArtist(playlist.channel)
                .setArtworkData(Artwork.of(context, surah, dark = dark), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            return MediaItem.Builder().setMediaId(queued.id).setUri(Uri.fromFile(file)).setMediaMetadata(metadata.build()).build()
        }
        val own = withContext(Dispatchers.Default) { item(track) } ?: return@LaunchedEffect
        val startAt = startMs?.takeIf { !moved } ?: model.takeStartAt()
        moved = true
        // Loaded and waiting: the recitation starts when the reader presses play, not on opening the surah.
        player.pause()
        player.setMediaItems(listOf(own), 0, startAt.toLong())
        player.prepare()
        if (playWhenLoaded) player.play()
        if (startAt == 0 && left != null && left.ms > 10_000) offer = left
        // Then the rest of the playlist the recording is from is queued around it, so listening
        // carries on after it. A picture is drawn for each, which for a long playlist takes a
        // while: the recording itself doesn't wait for that. Leaving the surah meanwhile
        // doesn't leave the queue half made.
        withContext(NonCancellable) {
            val all = playlist.tracks.filter { it.canPlay }
            val at = all.indexOfFirst { it.id == track.id }
            val (before, after) = withContext(Dispatchers.Default) { all.take(at).mapNotNull(::item) to all.drop(at + 1).mapNotNull(::item) }
            // Unless the player has been given something else since.
            if (player.mediaItemCount == 1 && player.currentMediaItem?.mediaId == track.id) {
                player.addMediaItems(0, before)
                player.addMediaItems(after)
            }
        }
    }

    // Remember the place: every few seconds while reciting, when it pauses, and on leaving.
    // Not while the offer is up, or the place it offers would be overwritten before it is answered.
    val keepPlace by rememberUpdatedState {
        val player = controller
        val timings = reading.timings
        if (player != null && timings != null && mine && offer == null) {
            val ms = player.currentPosition.toInt()
            val whole = player.duration
            when {
                whole > 0 && ms > whole - 3_000 -> Settings.clearPlace(context, track.id) // heard to the end
                ms > 3_000 -> Settings.savePlace(context, Place(track.id, reading.surah, ms, timings.verseAt(ms) + 1))
            }
        }
    }
    // For the stats: every few seconds of reciting, the time listened.
    val noteListening by rememberUpdatedState {
        // Kept on the phone each time, which isn't for the thread that draws the page to wait on.
        if (controller != null && reading.timings != null && mine) scope.launch(Dispatchers.IO) { model.stats.listened(reading.surah, emptyList(), NOTE_EVERY_MS.toLong()) }
    }
    // And for the khatma, the verses heard: each only after the fact, once the recitation has played through it from its first word to
    // its end. Being in a verse is not hearing it: one begun in the middle, left before its end or jumped over is not marked. The player
    // is asked where it is a few times a second while it sounds, and once more where it stops.
    val through = remember(track.id) { PlayedThrough() }
    val askedAt = remember(track.id) { longArrayOf(0L) }
    val noteHeard by rememberUpdatedState {
        val player = controller
        val timings = reading.timings
        // Asked of the player itself, not only of what the page last drew: with the app off the screen the page isn't
        // drawn again when the player goes on to the next recording, and that one's places are not this surah's.
        if (player != null && timings != null && mine && player.currentMediaItem?.mediaId == track.id) {
            val now = SystemClock.elapsedRealtime()
            val heard = through.at(player.currentPosition.toInt(), now - askedAt[0], player.playbackParameters.speed, timings, player.duration.coerceIn(-1L, Int.MAX_VALUE.toLong()).toInt())
            askedAt[0] = now
            if (heard.isNotEmpty()) scope.launch(Dispatchers.IO) { model.stats.listened(reading.surah, heard, 0L) }
        }
    }
    LaunchedEffect(controller, sounding, track.id) {
        if (!sounding) {
            keepPlace()
            return@LaunchedEffect
        }
        while (true) {
            delay(NOTE_EVERY_MS.toLong())
            keepPlace()
            noteListening()
        }
    }
    // The recording's running out is told by the player the moment it happens (see [Playback.ranOut]).
    val surah = reading.surah
    DisposableEffect(track.id, reading.timings, mine) {
        val timings = reading.timings
        val mark = if (mine && timings != null) Hearing(track.id, through, timings) { heard -> scope.launch(Dispatchers.IO) { model.stats.listened(surah, heard, 0L) } } else null
        if (mark != null) playback.hearing = mark
        onDispose { if (mark != null && playback.hearing === mark) playback.hearing = null }
    }
    LaunchedEffect(controller, sounding, track.id) {
        if (!sounding) {
            // Where it stopped is as far as it got: a verse it was stopped at the end of has been heard.
            noteHeard()
            through.paused()
            return@LaunchedEffect
        }
        while (true) {
            noteHeard()
            delay(HEAR_EVERY_MS)
        }
    }
    DisposableEffect(track.id) { onDispose { keepPlace() } }
    // While the recording is open, the listening is told where it is being played, and goes
    // there if it hasn't got that far (see PrepareWorker).
    LaunchedEffect(controller, track.id) {
        while (true) {
            val player = controller
            if (player != null && player.currentMediaItem?.mediaId == track.id) PrepareWorker.playing = Playing(track.id, player.currentPosition.toInt())
            delay(1_500)
        }
    }
    DisposableEffect(track.id) { onDispose { PrepareWorker.playing = null } }
    LaunchedEffect(offer) {
        if (offer != null) {
            delay(20_000)
            offer = null
        }
    }

    val working by PrepareWorker.progress.collectAsStateWithLifecycle()
    // Whether the rest of it is still being listened to, or is waiting its turn for that.
    val listening = !model.paused && playlists.any { p -> p.tracks.any { it.id == track.id && it.wanted } }

    // Going to a verse that hasn't been heard yet: the listening is sent there at once, with
    // nothing else in its way, and the recitation waits until it has been there, so the words
    // light up from the verse's first. Pressing play doesn't wait.
    var waitingAt by remember(track.id) { mutableStateOf<Int?>(null) }
    fun heard(ms: Int): Boolean {
        val timings = reading.timings ?: return true
        return timings.complete || ms <= timings.heardMs || timings.ahead.any { ms in it }
    }
    fun goTo(ms: Int) {
        val player = controller ?: return
        // Until the player has been given this recording, a place gone to would be one in the recording before.
        if (!mine) return
        player.seekTo(ms.toLong())
        through.moved()
        position.intValue = ms
        PrepareWorker.playing = Playing(track.id, ms)
        if (heard(ms + HEARD_AHEAD_MS)) {
            waitingAt = null
            return
        }
        // A recording whose listening was left off is taken up again, unless everything was paused.
        if (!listening && !model.paused && !track.ready) model.want(listOf(track))
        if (listening || (!model.paused && !track.ready)) {
            player.pause()
            waitingAt = ms
        }
    }
    LaunchedEffect(waitingAt, reading.timings) {
        val at = waitingAt ?: return@LaunchedEffect
        if (heard(at + HEARD_AHEAD_MS)) {
            waitingAt = null
            controller?.play()
        }
    }
    LaunchedEffect(waitingAt) {
        val at = waitingAt ?: return@LaunchedEffect
        // The model may be busy starting up, or not there at all: after long enough, play regardless.
        delay(WAIT_AT_MOST_MS)
        if (waitingAt == at) {
            waitingAt = null
            controller?.play()
        }
    }
    // Which verses to recite: the whole surah unless the reader chooses a first and a last verse.
    // While the recording is still being listened to, only the first verses have a place yet.
    val verses = reading.timings?.verses.orEmpty()
    var range by remember(track.id) { mutableStateOf(0..reading.verses.lastIndex.coerceAtLeast(0)) }
    // The first verse starts at the very beginning, so the opening formulas are heard with it.
    // A verse whose words aren't placed yet is gone to by the rough start the quick look gave it.
    fun startOf(r: IntRange): Int = if (r.first == 0) 0 else reading.timings?.startOfVerse(r.first) ?: 0
    // The stretch ends where the verse after its last one begins; the last verse runs to the end.
    fun endOf(r: IntRange): Int = reading.timings?.startOfVerse(r.last + 1) ?: Int.MAX_VALUE
    // Whether the recitation stops when a surah ends, where it would go on to the playlist's next: chosen once, and kept for every surah.
    var stopAtEnd by remember { mutableStateOf(Settings.stopAtEnd(context)) }

    // The player is told where the last verse to recite ends, and stops there by itself: this
    // screen can only see how far the recitation has got while it is on show, and the
    // recitation carries on with the phone locked.
    val stopAt = endOf(range)
    // How many times the verses chosen are said: once, some times over, or (0) until stopped by hand. The player goes back by itself,
    // from the recording's end too: a whole surah, or verses that run to its last, are said over as any others are.
    var repeats by remember(track.id) { mutableIntStateOf(1) }
    val backTo = startOf(range)
    // Verses chosen stop when they have been said, also where they run to the surah's last: it is they that were asked for, not the next surah.
    val some = range != 0..reading.verses.lastIndex.coerceAtLeast(0)
    LaunchedEffect(controller, mine, stopAt, backTo, repeats, stopAtEnd, some) {
        if (controller != null && mine) {
            controller.sendCustomCommand(PlaybackService.STOP_AT, PlaybackService.stopAt(track.id, if (stopAt == Int.MAX_VALUE) -1L else stopAt.toLong(), backTo.toLong(), repeats, stopAtEnd, thenStop = some))
        }
    }

    // Follow the player closely while it plays, so words light up on time; loosely when it's paused.
    LaunchedEffect(controller, playing, mine) {
        val player = controller ?: return@LaunchedEffect
        while (true) {
            position.intValue = if (mine) player.currentPosition.toInt() else startMs ?: 0
            // The last verse asked for has been recited: stop there.
            // (Said more than once, the player sees to it itself: it goes back there, and pauses after the last time.)
            if (playing && mine && repeats == 1 && position.intValue >= endOf(range)) player.pause()
            if (playing) withFrameMillis { } else delay(200)
        }
    }

    if (controller == null) {
        ReaderLoading(failed = false, onRetry = {}, onBack = { model.back() })
    } else {
        ReaderContent(
            reading = reading,
            showMeanings = page.meanings && !inPassages(reading.surah),
            playing = playing || (!mine && playWhenLoaded),
            position = { position.intValue },
            duration = if (mine) playback.duration else 0,
            onBack = { model.back() },
            onMeanings = page.onMeanings,
            onPlayPause = {
                waitingAt = null
                when {
                    // What the player has is still the recording before: this one plays once it is loaded.
                    !mine -> playWhenLoaded = !playWhenLoaded
                    controller.reciting -> controller.pause()
                    else -> {
                        // Outside the chosen verses (before them, or stopped at their end), or
                        // at the end of the recording: begin at the first.
                        // (The player pauses at the recording's very end where it is to stop there, without having ended.)
                        val at = controller.currentPosition.toInt()
                        val whole = controller.duration
                        if (at < startOf(range) - 500 || at >= endOf(range) - 300 || (whole > 0 && at >= whole - 300) || controller.playbackState == Player.STATE_ENDED) {
                            controller.seekTo(startOf(range).toLong())
                            position.intValue = startOf(range)
                        }
                        controller.recite()
                    }
                }
            },
            onSeek = ::goTo,
            textScale = page.textScale,
            onTextScale = page.onTextScale,
            script = page.script, indopak = page.indopak,
            startVerse = page.startVerse, marks = page.marks, onMark = page.onMark,
            appearance = page.appearance, onAppearance = page.onAppearance,
            tajweed = page.tajweed, onTajweed = page.onTajweed,
            onSurah = { model.openSurah(it) },
            onVerse = { surah, verse -> model.openVerse(VerseRef(surah, verse)) },
            listening = listening,
            speed = working?.takeIf { it.trackId == track.id }?.speed ?: 0f,
            listeningAt = working?.takeIf { it.trackId == track.id && it.step == Step.LISTEN }?.atMs ?: -1,
            waiting = waitingAt != null,
            repeats = repeats, onRepeats = { repeats = it },
            timesSaid = playback.said.takeIf { it.first == track.id }?.second ?: 0,
            stopAtEnd = stopAtEnd,
            // Whether the playlist has a recording after this one for the recitation to go on to.
            nextFollows = remember(playlists, track.id) {
                val queue = playlists.firstOrNull { p -> p.tracks.any { it.id == track.id } }?.tracks.orEmpty().filter { it.canPlay }
                queue.indexOfFirst { it.id == track.id } in 0 until queue.lastIndex
            },
            onStopAtEnd = {
                stopAtEnd = it
                Settings.setStopAtEnd(context, it)
            },
            holdHint = remember { !Settings.holdHintSeen(context) }, onHoldHintSeen = { Settings.setHoldHintSeen(context) },
            range = range,
            onRange = { chosen ->
                range = chosen
                val at = controller.currentPosition.toInt()
                if (mine && (at < startOf(chosen) || at >= endOf(chosen))) goTo(startOf(chosen))
            },
            suggestion = {
                // A recording in another reading than the page's says so, until the note is put away.
                val of = remember(track, playlists) { model.readingOf(track) }
                var noted by remember(track.id) { mutableStateOf(false) }
                if (!of.hafs && !noted) ReadingNoteBar(of, onDismiss = { noted = true })
                offer?.let { place ->
                    LastReadBar(
                        verse = place.verse,
                        onGo = {
                            controller.seekTo(place.ms.toLong())
                            position.intValue = place.ms
                            offer = null
                        },
                        onDismiss = { offer = null },
                    )
                }
            },
        )
    }
}

/**
 * A screen as it is gone to: it comes in over a quarter of a second, from a little to the
 * side reading goes to, growing solid as it comes. [which] tells one kind of screen from
 * another: going from a surah to another surah is no change of screen. The screen left is
 * not kept on show while this one comes in, so nothing in it runs beside its successor.
 * With the phone's animations turned off it is simply there.
 */
@Composable
private fun ScreenEntering(which: Any, content: @Composable () -> Unit) {
    key(which) {
        val come = remember { Animatable(0f) }
        LaunchedEffect(Unit) { come.animateTo(1f, tween(Motion.BASE)) }
        val way = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = come.value; translationX = way * (1f - come.value) * 28.dp.toPx() }) { content() }
    }
}
