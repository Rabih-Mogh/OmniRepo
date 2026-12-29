package app.recitation.ui

import androidx.compose.foundation.border
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.rememberCoroutineScope
import app.recitation.data.ReadingOf
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TextButton
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.scale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import app.recitation.data.VerseRef
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.StrokeCap
import app.recitation.core.WordRecited
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import app.recitation.R
import app.recitation.data.Appearance
import app.recitation.data.Script
import app.recitation.Reading
import app.recitation.core.Family
import app.recitation.core.Link
import app.recitation.core.Tajweed
import app.recitation.core.Mark
import app.recitation.core.Neighbour
import app.recitation.core.Sounded
import app.recitation.core.Step
import app.recitation.core.Walk
import app.recitation.core.Recital
import app.recitation.core.surahOf
import app.recitation.core.inPassages
import app.recitation.core.SURAHS
import app.recitation.core.Surah
import app.recitation.core.Timings
import app.recitation.core.WordTiming
import app.recitation.data.Verse
import app.recitation.data.Word

/**
 * Finds the word being recited at a moment of the recording. Words are counted through the
 * whole surah, [sizes] being how many each verse has; while the recording is still being
 * listened to, only the first of them have a time yet.
 */
internal class WordIndex(timings: Timings, sizes: List<Int>) {
    val starts: IntArray = timings.verses.flatMap { verse -> verse.map { it.startMs } }.toIntArray()
    val firstOfVerse: IntArray
    private val verseOf: IntArray

    init {
        val first = ArrayList<Int>()
        val of = ArrayList<Int>()
        for ((v, size) in sizes.withIndex()) {
            first += of.size
            repeat(size) { of += v }
        }
        firstOfVerse = first.toIntArray()
        verseOf = of.toIntArray()
    }

    // Every time a word is said, in the order they are said: each word once, and once more
    // for every passage the reciter went back over.
    private val saidAt: IntArray
    private val saidWord: IntArray
    private val saidTiming: List<WordTiming>

    init {
        val said = ArrayList<Triple<Int, Int, WordTiming>>()
        timings.verses.flatten().forEachIndexed { word, timing -> said += Triple(timing.startMs, word, timing) }
        for (repeat in timings.repeats) repeat.words.forEachIndexed { i, timing -> said += Triple(timing.startMs, repeat.first + i, timing) }
        said.sortBy { it.first }
        saidAt = IntArray(said.size) { said[it].first }
        saidWord = IntArray(said.size) { said[it].second }
        saidTiming = said.map { it.third }
    }

    // While the recording is still being listened to, words are placed only this far, and
    // in the stretches that were heard out of turn because they were being played.
    private val placedUntil = if (timings.complete) Int.MAX_VALUE else timings.heardMs
    private val ahead = timings.ahead

    /** Which saying of a word is under way at [ms]: the last to have started; -1 before the first, or past where words have been placed. */
    fun said(ms: Int): Int {
        val stretch = if (ms > placedUntil) ahead.firstOrNull { ms in it } ?: return -1 else null
        var lo = 0
        var hi = saidAt.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (saidAt[mid] <= ms) { found = mid; lo = mid + 1 } else hi = mid - 1
        }
        // In a stretch heard out of turn, only its own words count: not the last word placed before it.
        if (stretch != null && found >= 0 && saidAt[found] < stretch.first) return -1
        return found
    }

    // Whether saying [said] begins a passage said again: he goes back to an earlier word, or says
    // the word he has just said once more. The same word placed twice at one moment is one
    // saying; and so is a word carried on with after it was broken off, which the timings
    // also hold as a second saying of it, but one that begins further into the word than
    // its first letter. Said twice, it begins again where it began.
    private fun back(said: Int): Boolean {
        if (said !in 1 until saidWord.size) return false
        if (saidWord[said] < saidWord[said - 1]) return true
        if (saidWord[said] != saidWord[said - 1] || saidAt[said] - saidAt[said - 1] < SAID_TWICE_MS) return false
        val begins = saidTiming[said].letters.firstOrNull() ?: return false
        val began = saidTiming[said - 1].letters.firstOrNull() ?: return false
        return begins <= began
    }

    /**
     * The words the reciter goes back over when saying [said] begins, if it begins a passage
     * said again: from the word he goes back to, to the word he had got to. One word, where
     * he says a word twice.
     */
    fun goesBack(said: Int): IntRange? = if (back(said)) saidWord[said]..saidWord[said - 1] else null

    /**
     * A passage being said again: the words gone back over, when the reciter went back to
     * the first of them, and when he has said them all again and goes on past them, in ms.
     */
    data class GoneBack(val block: IntRange, val atMs: Int, val untilMs: Int)

    // The sayings that begin a passage said again, in order.
    private val backs = (1 until saidWord.size).filter(::back).toIntArray()

    /** The passage said again that the reciter most lately went back over, as of [ms]; null before the first. */
    fun goneBack(ms: Int): GoneBack? {
        val now = said(ms)
        val back = backs.lastOrNull { it <= now } ?: return null
        val block = saidWord[back]..saidWord[back - 1]
        val past = (back + 1 until saidWord.size).firstOrNull { saidWord[it] > block.last }
        return GoneBack(block, saidAt[back], past?.let { saidAt[it] } ?: Int.MAX_VALUE)
    }

    /** The word being said at [ms]; -1 as for [said]. */
    fun at(ms: Int): Int = saidWord.getOrElse(said(ms)) { -1 }

    /** The timing of that saying of the word, and when the next thing is said. */
    fun timing(said: Int): WordTiming? = saidTiming.getOrNull(said)
    fun ends(said: Int): Int = saidAt.getOrElse(said + 1) { Int.MAX_VALUE }

    fun verse(word: Int): Int = verseOf.getOrElse(word) { -1 }

    // When each verse starts: by its first word where that is placed, in order or out of
    // turn; otherwise roughly, by the quick look taken over the recording; -1 if not at all.
    private val verseStarts = IntArray(firstOfVerse.size) { v ->
        val word = firstOfVerse[v]
        starts.getOrNull(word)
            ?: timings.repeats.firstNotNullOfOrNull { again -> again.words.getOrNull(word - again.first)?.startMs?.takeIf { word >= starts.size } }
            ?: timings.sketch?.getOrNull(v) ?: -1
    }

    /** When [verse] starts, exactly or roughly; null if nothing says. */
    fun startOfVerse(verse: Int): Int? = verseStarts.getOrNull(verse)?.takeIf { it >= 0 }

    /** The verse being recited at [ms], going by when the verses start: for where no word is placed. -1 if nothing says. */
    fun verseAt(ms: Int): Int {
        var found = -1
        for (v in verseStarts.indices) if (verseStarts[v] in 0..ms) found = v
        return found
    }
}

/**
 * The reading screen: every verse as a row of word tiles, each with its meaning underneath.
 * The word being recited is framed, a light glides under its letters, and the page scrolls to keep
 * its verse in view. [position] is where the recording is, in ms; it is read as often as
 * the screen redraws, so it is a function rather than a value.
 */
@Composable
fun ReaderContent(
    reading: Reading,
    showMeanings: Boolean,
    playing: Boolean,
    position: () -> Int,
    duration: Int,
    onBack: () -> Unit,
    onMeanings: (Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Int) -> Unit,
    withoutRecitation: @Composable () -> Unit = {},
    suggestion: @Composable () -> Unit = {},
    textScale: Float = 1f,
    onTextScale: (Float) -> Unit = {},
    range: IntRange? = null,
    listening: Boolean = true,
    onRange: (IntRange) -> Unit = {},
    repeats: Int = 1,
    onRepeats: (Int) -> Unit = {},
    timesSaid: Int = 0,
    stopAtEnd: Boolean = false,
    nextFollows: Boolean = true,
    onStopAtEnd: (Boolean) -> Unit = {},
    holdHint: Boolean = false,
    onHoldHintSeen: () -> Unit = {},
    script: Script = Script.MADINAH,
    indopak: FontFamily? = null,
    startVerse: Int? = null,
    marks: VerseMarks = VerseMarks(),
    onMark: (Int) -> Unit = {},
    appearance: Appearance = Appearance.AUTO,
    onAppearance: (Appearance) -> Unit = {},
    tajweed: Boolean = true,
    onTajweed: (Boolean) -> Unit = {},
    speed: Float = 0f,
    waiting: Boolean = false,
    listeningAt: Int = -1,
    recital: PageRecital? = LocalPageRecital.current,
    onSurah: ((Int) -> Unit)? = null,
    onVerse: ((surah: Int, verse: Int) -> Unit)? = null,
) {
    val surah = surahOf(reading.surah) ?: SURAHS[0]
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    // The adhkar are counted as adhkar.
    val verses = lengthOf(surah, if (inPassages(surah.number)) reading.verses.size else surah.verses)
    // Also while the reader recites to the phone: their eyes are on the page, not their hands.
    KeepScreenOn(playing || recital?.state == Reciting.Listening)
    // With no recording there are no timings: the words are simply shown, and nothing is lit.
    val index = remember(reading) { reading.timings?.let { WordIndex(it, reading.verses.map { verse -> verse.words.size }) } }
    val current by remember(index) { derivedStateOf { index?.at(position()) ?: -1 } }
    // A passage said again has timings of its own: which saying of the word this is.
    val said by remember(index) { derivedStateOf { index?.said(position()) ?: -1 } }
    // Where no word is placed yet, the verse being played is still known, roughly.
    val unheardVerse by remember(index) { derivedStateOf { if (index == null || index.at(position()) >= 0) -1 else index.verseAt(position()) } }
    val currentVerse = if (current >= 0) index?.verse(current) ?: -1 else unheardVerse
    // When the reciter goes back to say a passage again, all the words he goes back over are
    // marked for as long as he is saying them again: faintly tinted, with a stream flowing
    // back under them, the way he went. The word being uttered is lit on top of that as ever.
    // The wave goes by the recording's own clock, not the phone's: it is where the
    // recitation is that says how far it has got, so it runs whatever the phone does with
    // animations, however the page is drawn again meanwhile, and again if that place is gone back to.
    val back by remember(index) { derivedStateOf { index?.goneBack(position())?.takeIf { position() < it.untilMs } } }
    // How strongly a word is marked as being said again, 0..1: it comes up when he goes back and fades as he goes on past the passage.
    val wash = remember(index) {
        { word: Int ->
            val gone = back
            if (gone == null || word !in gone.block) 0f else {
                val ms = position()
                minOf((ms - gone.atMs) / STREAM_IN_MS, (gone.untilMs - ms) / STREAM_OUT_MS, 1f).coerceAtLeast(0f)
            }
        }
    }
    // Where a word is in the saying again of its passage, -1..1 (see [wave]). For the first
    // moment after he goes back a crest runs back over the passage from its end, the way
    // he went: how far it has come over this word is given below zero. After that a word said
    // the second time is given one, the one being said a half, and one yet to be said nought.
    val refill = remember(index) {
        { word: Int ->
            val gone = back
            if (gone == null || word !in gone.block) 0f else {
                val ms = position()
                val running = (ms - gone.atMs) / THREAD_BACK_MS
                if (running < 1f) -(running * gone.block.count() - (gone.block.last - word)).coerceIn(0f, 1f)
                else {
                    val at = index?.at(ms) ?: -1
                    if (at < 0 || word < at) 1f else if (word == at) 0.5f else 0f
                }
            }
        }
    }
    // Where each verse's first word is among all the surah's words, whether or not there is a recording.
    val firsts = remember(reading) { IntArray(reading.verses.size).also { var n = 0; for (v in it.indices) { it[v] = n; n += reading.verses[v].words.size } } }
    // Reciting to the phone: the word the reader is heard to be at is the one the page follows.
    val reciting = recital?.takeIf { it.state == Reciting.Listening && it.verse in 1..reading.verses.size && it.reached >= 0 }
    val lead by rememberUpdatedState(if (reciting != null) firsts[reciting.verse - 1] + reciting.reached else current)
    val above = 1 // the surah's title page comes before the first verse in the list
    // Opened at a verse (from a pin or a collection): that verse is at the top of the page.
    val list = rememberLazyListState(initialFirstVisibleItemIndex = startVerse?.let { it + above } ?: 0)
    // The IndoPak script needs its own font, which is fetched; until it is here, the Madinah mushaf's.
    // Kept from one drawing to the next: every word is handed it, and a new one would have them all drawn again.
    // The adhkar have the one spelling, drawn in the hand that suits everyday spelling.
    val hand = remember(script, indopak, reading.surah) {
        hand(if (inPassages(reading.surah)) Script.AMIRI else if (script == Script.INDOPAK && indopak == null) Script.MADINAH else script, indopak)
    }

    // The page follows the recitation until the reader scrolls it themselves. Opened at a
    // verse the recitation can't be moved to, it stays on that verse instead.
    var follow by remember { mutableStateOf(startVerse == null || index?.startOfVerse(startVerse) != null) }
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) follow = false }
    }
    // The word being recited is kept at the middle of the page, always in the same place
    // for a quick glance. The page glides after it like a camera: it speeds up and slows
    // down gently and never restarts when the next word comes. A jump too far to glide
    // (a seek to another part of the surah) is made out of sight instead: the page fades,
    // is moved, and comes back drifting the last of the way from the side it travelled.
    val place = remember { WordPlace() }
    // The top bar slides away once the page goes on down the surah, whether the reader's
    // finger moves it or the recitation carries it, so the verses have the room. It is
    // back when the reader pulls the page back, when the recitation is paused, and at the
    // surah's start. While the page follows the recitation only going on counts: a passage
    // said again takes the page back a line or two, and the bar isn't to come and go with
    // that. The page lies under the bar, so nothing is laid out again as it slides. With
    // the note that the recording isn't this surah, the bar stays.
    val bar = remember { SlidingBar() }
    val barStays = reading.timings?.matches == false
    place.top = if (barStays) 0f else bar.strip.toFloat()
    val enoughToTell = with(LocalDensity.current) { 24.dp.toPx() }
    val going by rememberUpdatedState(playing || reciting != null)
    LaunchedEffect(list, barStays) {
        if (barStays) {
            bar.away = false
            return@LaunchedEffect
        }
        var before = emptyMap<Int, Int>() // where each item on the page was, by its number
        var firstBefore = 0
        var gone = 0f // how far the page has gone the one way since it last turned
        snapshotFlow { list.layoutInfo.visibleItemsInfo }.collect { showing ->
            val first = showing.firstOrNull() ?: return@collect
            // Measured on an item that was on the page before and still is; with none, the page jumped.
            val same = showing.firstOrNull { it.index in before }
            val moved = when {
                same != null -> (before.getValue(same.index) - same.offset).toFloat()
                before.isEmpty() -> 0f
                first.index > firstBefore -> enoughToTell
                else -> -enoughToTell
            }
            before = showing.associate { it.index to it.offset }
            firstBefore = first.index
            gone = if (moved * gone < 0) moved else gone + moved
            when {
                // At the surah's start, where the bar would only uncover the empty room it stood on.
                first.index == 0 && -first.offset < bar.height - bar.strip -> bar.away = false
                // Not for the page settling on its word while nothing is being recited.
                gone >= enoughToTell -> if (going || list.isScrollInProgress) bar.away = true
                gone <= -enoughToTell && !follow -> bar.away = false
            }
        }
    }
    // Paused, the bar is back: that is when the way out and the menu are wanted.
    LaunchedEffect(playing) { if (!playing) bar.away = false }
    with(LocalDensity.current) {
        place.margin = 4.dp.toPx()
        // Between a verse's last line and the next verse's first there is the rule with its star, and perhaps a translation.
        place.gap = 120.dp.toPx()
    }
    val fade = remember { Animatable(1f) }
    val drift = remember { Animatable(0f) }
    val travel = with(LocalDensity.current) { 28.dp.toPx() }
    val verseHead = with(LocalDensity.current) { 56.dp.toPx() }
    suspend fun travelTo(onward: Boolean, move: suspend () -> Unit) {
        try {
            fade.animateTo(0f, tween(Motion.FAST))
            move()
            drift.snapTo(if (onward) travel else -travel)
            coroutineScope {
                launch { fade.animateTo(1f, tween(Motion.SLOW)) }
                launch { drift.animateTo(0f, tween(Motion.SLOW, easing = LinearOutSlowInEasing)) }
            }
        } finally {
            // Cut short by another jump: never left faded out.
            withContext(NonCancellable) {
                fade.snapTo(1f)
                drift.snapTo(0f)
            }
        }
    }
    fun onward(item: Int) = item > (list.layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: 0)
    // How fast the page is gliding, in px per second: kept from one word to the next, and
    // through the timings changing under it while the recording is still being listened to.
    val gliding = remember { floatArrayOf(0f) }
    // The verse of the word the page last followed: where its words run out, the page stays with it.
    val followed = remember(reading.surah) { intArrayOf(-1) }
    LaunchedEffect(follow, index, firsts) {
        if (!follow) {
            fade.snapTo(1f)
            gliding[0] = 0f
            return@LaunchedEffect
        }
        fun verseOf(word: Int) = firsts.indexOfLast { it <= word }
        snapshotFlow { lead }.collectLatest { word ->
            if (word < 0) return@collectLatest
            followed[0] = verseOf(word)
            var last = 0L
            var waited = 0
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0.001f, 0.05f)
                last = now
                val off = place.offCentre(word)
                if (off == null) {
                    // Its verse isn't on the page yet (it is far away): go there out of sight.
                    if (++waited < 3) continue
                    travelTo(onward(verseOf(word) + above)) {
                        list.scrollToItem(verseOf(word) + above)
                        repeat(4) { if (place.offCentre(word) == null) withFrameNanos { } }
                        place.offCentre(word)?.let { list.scrollBy(it) }
                    }
                    gliding[0] = 0f
                    break
                }
                waited = 0
                if (abs(off) > place.pageHeight() * 1.5f) {
                    travelTo(off > 0) { list.scrollBy(off) }
                    gliding[0] = 0f
                    break
                }
                if (fade.value < 1f) fade.snapTo(1f)
                if (abs(off) < 1f && abs(gliding[0]) < 8f) break // there
                // A critically damped spring: pulled toward the word, never overshooting.
                gliding[0] += (STIFFNESS * STIFFNESS * off - 2 * STIFFNESS * gliding[0]) * dt
                val step = gliding[0] * dt
                if (abs(list.dispatchRawDelta(step)) < abs(step) * 0.5f) {
                    gliding[0] = 0f // the page can't scroll any further that way
                    break
                }
            }
        }
    }

    // With no word to follow, the page goes to the verse being played and shows all of it:
    // in the middle of the page if it fits there, from the top bar's foot down if it is
    // taller. On to the next verse it glides; anywhere further it travels out of sight.
    // The verse whose words the page was following is another matter: where its words run
    // out the page never goes back up to its start. It only goes on down, as far as shows
    // the rest of the verse without losing the line that was being recited.
    LaunchedEffect(follow, unheardVerse) {
        if (!follow || unheardVerse < 0) return@LaunchedEffect
        val item = unheardVerse + above
        // How far the page has to move for the verse to be where it should; null if it isn't on the page.
        fun off(onwardOnly: Boolean): Float? {
            val info = list.layoutInfo
            val shown = info.visibleItemsInfo.firstOrNull { it.index == item } ?: return null
            val top = (shown.offset - info.viewportStartOffset).toFloat()
            val head = (if (barStays) 0 else if (bar.away) bar.strip else bar.height) + verseHead / 4
            val foot = info.viewportEndOffset - info.viewportStartOffset - verseHead / 4
            val wanted = if (shown.size <= foot - head) head + (foot - head - shown.size) / 2 else head
            val by = top - wanted
            return if (onwardOnly) by.coerceIn(0f, ((place.lineTop() ?: head) - head).coerceAtLeast(0f)) else by
        }
        if (unheardVerse == followed[0]) {
            off(onwardOnly = true)?.takeIf { it >= 1f }?.let { list.animateScrollBy(it) }
            return@LaunchedEffect
        }
        followed[0] = -1
        val showing = list.layoutInfo.visibleItemsInfo
        if (showing.any { it.index == item || it.index == item - 1 }) {
            if (showing.none { it.index == item }) list.animateScrollToItem(item)
            off(onwardOnly = false)?.let { list.animateScrollBy(it) }
        } else {
            travelTo(onward(item)) {
                list.scrollToItem(item)
                withFrameNanos { }
                off(onwardOnly = false)?.let { list.scrollBy(it) }
            }
        }
    }

    // Whether the word being recited is above where the page now is: the way the follow button points.
    val recitedAbove by remember(index, firsts) {
        derivedStateOf {
            val item = (if (lead >= 0) firsts.indexOfLast { it <= lead } else -1) + above
            val showing = list.layoutInfo.visibleItemsInfo
            when {
                item < above || showing.isEmpty() -> false
                item < showing.first().index -> true
                item > showing.last().index -> false
                else -> (place.offCentre(lead) ?: 0f) < 0f
            }
        }
    }

    // A verse's translation shows when the verse is tapped, and goes away by itself after
    // long enough to read it. Tapping again while it shows starts the wait afresh.
    var translated by remember(reading.surah) { mutableStateOf<Int?>(null) }
    var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(translated, taps) {
        val verse = translated ?: return@LaunchedEffect
        delay(readingTime(reading.verses.getOrNull(verse)?.translation.orEmpty()))
        translated = null
    }

    fun seekToVerse(verse: Int) {
        val words = index?.takeIf { it.firstOfVerse.isNotEmpty() } ?: return
        // A verse the listening hasn't reached yet has no place to jump to.
        val start = words.startOfVerse(verse.coerceIn(0, words.firstOfVerse.size - 1)) ?: return
        onSeek(start)
        follow = true
    }

    // What to play is chosen in a sheet: opened by holding the play button, from the player's bar, or from the reading's sheet.
    var choosing by remember { mutableStateOf(false) }
    val whole = 0..reading.verses.lastIndex
    // As the reader has it: all of the surah or the verses chosen, how many times, and whether it stops at the surah's end.
    // Verses were chosen only where they leave some of the surah out.
    val toPlay = ToPlay(range?.takeIf { it.first > whole.first || it.last < whole.last }, repeats, stopAtEnd)
    // That holding the play button opens it is said once, over the button, and put away when it has been read or acted on.
    var hinting by remember { mutableStateOf(holdHint) }
    fun hintSeen() {
        if (hinting) onHoldHintSeen()
        hinting = false
    }
    LaunchedEffect(hinting) {
        if (hinting) {
            delay(HOLD_HINT_MS)
            hintSeen()
        }
    }
    // What belongs to reading a surah is in a panel that comes in from the page's far side under a finger swept across
    // the page, or at a tap on the handle at that edge: light or dark and how bright first, then which verses to
    // recite and how the verses are shown. (Until 1.171 it was a sheet from the foot of the screen, opened by the
    // sliders at the bar's end, with a moon or a sun beside them for light or dark.)
    var menu by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    if (picking && onSurah != null) {
        SurahPicker(onPick = { picking = false; if (it != reading.surah) onSurah(it) }, onDismiss = { picking = false }, current = reading.surah)
    }
    // Where in the surah the page is, in the bar: the verse being recited, or failing a recitation the one at the top of the page.
    val topVerse by remember(list) { derivedStateOf { list.firstVisibleItemIndex - above } }
    val verseAt = (if (currentVerse >= 0) currentVerse else topVerse).coerceIn(0, (reading.verses.size - 1).coerceAtLeast(0))
    if (choosing && range != null) {
        PlaySheet(
            name = if (arabic) surah.arabic else surah.latin, verses = reading.verses, at = verseAt, playing = toPlay, passages = inPassages(surah.number),
            onStopAtEnd = onStopAtEnd,
            onPlay = { chosen, times ->
                choosing = false
                // Where the recitation is already among the verses chosen it carries on from where it is; otherwise it goes to their first.
                onRange(chosen ?: whole)
                onRepeats(times)
                if (!playing) onPlayPause()
            },
            onDismiss = { choosing = false },
        )
    }
    // It is also the way to another verse: a tap opens the verses' numbers. The page goes to the
    // one chosen, and the recitation with it where that verse has been heard.
    var navigating by remember { mutableStateOf(false) }
    val jumps = rememberCoroutineScope()
    fun goToVerse(verse: Int) {
        if (index?.startOfVerse(verse) != null) seekToVerse(verse) else follow = false
        jumps.launch { list.scrollToItem(verse + above) }
    }
    // Asked for from the page of explanations, which is over this one: the verse it was left at.
    val asked = LocalVerseAsked.current
    LaunchedEffect(asked?.value) {
        asked?.value?.let { verse ->
            asked.value = null
            if (verse in reading.verses.indices) goToVerse(verse)
        }
    }
    // Or the verse is said to the phone, which finds it: in this surah the page goes to it, in another that surah opens at it.
    var saying by remember { mutableStateOf(false) }
    if (navigating) {
        VerseNavigatorDialog(
            surahName(surah), reading.verses.size, verseAt, marks.pins, marks.later,
            onGo = { verse -> navigating = false; goToVerse(verse) },
            onDismiss = { navigating = false },
            onSay = if (onVerse == null) null else ({ navigating = false; if (playing) onPlayPause(); saying = true }),
        )
    }
    if (saying && onVerse != null) {
        FindVerseDialog(
            onFound = { found, verse ->
                saying = false
                if (found == reading.surah && verse in 1..reading.verses.size) goToVerse(verse - 1) else onVerse(found, verse)
            },
            onDismiss = { saying = false },
        )
    }
    SidePanel(
        open = menu, onClose = { menu = false }, title = stringResource(R.string.reading), fromEnd = true, tag = "reader-menu",
        onOpen = { menu = true }, handle = stringResource(R.string.reading_settings),
        panel = {
            LookChoices(appearance, onAppearance)
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            // Reciting the surah to the phone: it finds the verse by itself, follows it down the page, and goes over each verse as it ends.
            if (recital != null) {
                Row(
                    Modifier.fillMaxWidth().testTag("recite-to-phone").clickable(role = Role.Button) {
                        menu = false
                        // The reader's own voice is listened to, not the recording's: that is paused first.
                        if (!recital.active) {
                            if (playing) onPlayPause()
                            follow = true
                        }
                        recital.onToggle()
                    }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (recital.active) AppIcons.Stop else AppIcons.Mic, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(if (recital.active) R.string.recite_stop else R.string.recite_to_phone), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            // (Not for the adhkar: they have no verses to choose a stretch of. One of them can be played by itself from its own menu.)
            if (range != null) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { menu = false; hintSeen(); choosing = true }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Range, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.play_what), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (toPlay.range == null && repeats == 1) stringResource(if (inPassages(surah.number)) R.string.play_all else R.string.range_whole) else playChip(toPlay, timesSaid, passages = inPassages(surah.number)),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            ReadingChoices(showMeanings, onMeanings, textScale, onTextScale, look = false, tajweed = tajweed, onTajweed = onTajweed)
        },
    ) {
            Scaffold(
                topBar = {
                    Banner(bar) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                            val onBanner = LocalBanner.current.content
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                // The surah's name is also the way to another surah: a tap opens the list of them.
                                Row(
                                    if (onSurah == null) Modifier else Modifier.clip(RoundedCornerShape(Corner.medium))
                                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.choose_surah)) { picking = true }.testTag("surah-switch"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SurahTitle(surah, 24.sp, onBanner, Modifier.testTag("surah-title"), withWord = true)
                                    if (onSurah != null) Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(20.dp), tint = LocalBanner.current.quiet)
                                }
                                if (inPassages(surah.number) || reading.verses.isEmpty()) {
                                    // (The adhkar are not numbered: under their name is the name again in Latin letters, and how many they are.)
                                    Text(if (arabic) verses else stringResource(R.string.name_and_verses, surah.latin, verses), style = MaterialTheme.typography.bodySmall, color = LocalBanner.current.quiet)
                                } else {
                                    // Under the name: which verse of how many the page is at, and the way to another.
                                    Row(
                                        Modifier.clip(RoundedCornerShape(Corner.medium)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.verse_go_title)) { navigating = true }
                                            .padding(horizontal = 6.dp).testTag("verse-switch"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            if (arabic) stringResource(R.string.verse_place_short, verseAt + 1, reading.verses.size) else stringResource(R.string.verse_place, surah.latin, verseAt + 1, reading.verses.size),
                                            style = MaterialTheme.typography.bodySmall, color = LocalBanner.current.quiet, maxLines = 1,
                                        )
                                        Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(16.dp), tint = LocalBanner.current.quiet)
                                    }
                                }
                            }
                            // What is being done to other surahs meanwhile: out of the player's way, up here.
                            DoingChip(size = 26.dp, apartFrom = reading.surah)
                            // As much room as the way back takes at the other end, so the name stands in the middle. (What
                            // belongs to reading, and light or dark, are in the panel at the page's side: see above.)
                            Spacer(Modifier.width(48.dp))
                        }
                    }
                },
                bottomBar = {
                    Column {
                        suggestion()
                        if (recital?.active == true) {
                            ReciteBar(recital)
                        } else if (index == null) {
                            withoutRecitation()
                        } else PlayerBar(
                            // Which surah this is, and where in it: the top bar has slid away by the time it is wanted.
                            title = surah,
                            place = if (inPassages(surah.number) || reading.verses.isEmpty()) null else stringResource(R.string.verse_place_short, verseAt + 1, reading.verses.size),
                            // Still being listened to: say how far the words can light up.
                            placedUntil = reading.timings?.takeIf { !it.complete }?.heardMs, listening = listening,
                            heard = reading.timings?.takeIf { !it.complete }?.let { listOf(0..it.heardMs) + it.ahead }, speed = speed, waiting = waiting,
                            surah = reading.surah, listeningAt = listeningAt,
                            verseStarts = remember(index) { (1 until reading.verses.size).mapNotNull(index::startOfVerse) },
                            // What will be played, under the time line: a tap on it, like holding the play button, opens the choosing of it.
                            // A whole surah said once with the playlist's next recording after it is said in two words: the whole of it.
                            chip = when {
                                range == null -> null
                                toPlay.worthSaying(nextFollows) -> playChip(toPlay, timesSaid, passages = inPassages(surah.number))
                                else -> stringResource(if (inPassages(surah.number)) R.string.play_all else R.string.range_whole)
                            },
                            // Aloud it says the same as it shows: "once" is not said of a recitation that goes on to the next recording.
                            chipSays = when {
                                range == null -> ""
                                toPlay.worthSaying(nextFollows) -> stringResource(R.string.play_chip_says, playChip(toPlay, timesSaid, spoken = true, passages = inPassages(surah.number)))
                                else -> stringResource(R.string.play_chip_says, stringResource(if (inPassages(surah.number)) R.string.play_all else R.string.range_whole))
                            },
                            canChoose = range != null,
                            chipIcon = if (repeats == 1 && toPlay.range != null) AppIcons.Range else AppIcons.Repeat,
                            changed = toPlay.range != null || repeats != 1,
                            // On the play button itself: which time through this is, of how many.
                            count = when {
                                repeats == 0 -> "∞"
                                repeats > 1 -> stringResource(R.string.play_count_short, (timesSaid + 1).coerceIn(1, repeats), repeats)
                                else -> null
                            },
                            onChooseRange = { hintSeen(); choosing = true },
                            onWhole = { onRange(whole); onRepeats(1) },
                            playing = playing, position = position, duration = duration, onPlayPause = onPlayPause,
                            onSeek = { onSeek(it); follow = true },
                            onPrevious = {
                                // Back to the start of this verse, or to the one before if it has only just begun.
                                val start = index.startOfVerse(currentVerse) ?: 0
                                seekToVerse(if (position() - start > 2_000) currentVerse else currentVerse - 1)
                            },
                            onNext = { seekToVerse(currentVerse + 1) },
                        )
                    }
                },
                floatingActionButton = {
                    if (!follow && (index != null || reciting != null)) FollowButton(up = recitedAbove, onClick = { follow = true })
                },
            ) { padding ->
                // The verses run up under the top bar, which slides off them; only the note stands below it.
                val top = padding.calculateTopPadding()
                // A finger drawn up or down one edge of the page sets how bright the screen is.
                BrightnessSwipe(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                Column(Modifier.fillMaxSize()) {
                    if (barStays) {
                        Text(
                            stringResource(R.string.mismatch, surahName(surah)),
                            Modifier.padding(top = top).padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(Corner.medium))
                                .background(MaterialTheme.colorScheme.errorContainer).padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Verses(if (barStays) 0.dp else top, with(LocalDensity.current) { place.top.toDp() }, reading, index, list, current, currentVerse, index?.timing(said), index?.ends(said) ?: Int.MAX_VALUE, position, showMeanings, textScale, hand, tajweed, marks, onMark, place, { fade.value }, { drift.value }, wash, refill, translated, { translated = it; taps++ },
                        recital = recital, firsts = firsts, chosen = toPlay.range,
                        // Reciting from a verse outside the verses chosen to be recited takes the whole surah again.
                        onPlayFrom = { verse ->
                            if (range != null && verse !in range) onRange(0..reading.verses.lastIndex)
                            seekToVerse(verse)
                            if (!playing) onPlayPause()
                        },
                        onOnly = if (range == null) null else { verse: Int ->
                            onRange(verse..verse)
                            seekToVerse(verse)
                            if (!playing) onPlayPause()
                        },
                    ) { verse, ms ->
                        // Held, a word is where the recitation goes on from, playing: like the button on its verse, but from the word.
                        if (range != null && verse !in range) onRange(0..reading.verses.lastIndex)
                        onSeek(ms)
                        follow = true
                        if (!playing) onPlayPause()
                    }
                }
                // Over the page's foot, by the play button it is about; only while the player's bar is the one on show.
                if (hinting && index != null && range != null && recital?.active != true) {
                    HoldHint(Modifier.align(Alignment.BottomStart).padding(start = 12.dp), onClick = { hintSeen() })
                }
                }
            }
    }
}

/**
 * Keeps the phone's screen from dimming and turning off while [on]: while a recitation is
 * playing with its words on show. Someone glancing at the words as they drive can't keep
 * tapping the screen awake. Paused, or with the surah left, the phone sleeps as usual.
 */
@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * Takes up following the recitation again, after the page was scrolled away from it: a
 * disc in the app's colour with lines of text on it and, beside them, an arrow for the
 * way to the word being recited ([up] the page, or down it).
 */
@Composable
fun FollowButton(up: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.follow)
    Box(
        Modifier.size(60.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(54.dp)) { drawCircle(colors.primary) }
        Icon(if (up) AppIcons.FollowUp else AppIcons.FollowDown, null, Modifier.size(30.dp), tint = colors.onPrimary)
    }
}

/** Where the word being recited sits on the page, so the page can be moved to centre it. */
private class WordPlace {
    var list: LayoutCoordinates? = null
    private var word = -1
    private var tile: LayoutCoordinates? = null

    /** A word on the line that was being recited just before the line the word is on now. */
    private var lineBefore: LayoutCoordinates? = null

    /** The room kept between a line and the edge of the page, and the most that may lie between two lines for one to count as the line before the other, in px. */
    var margin = 0f
    var gap = 0f

    /** How much of the page's top is always covered: the strip behind the phone's status bar, in px. */
    var top = 0f

    fun placed(word: Int, tile: LayoutCoordinates) {
        val page = list
        val old = this.tile
        if (page != null && old != null && old !== tile && page.isAttached && old.isAttached && tile.isAttached) {
            val was = page.localBoundingBoxOf(old, clipBounds = false)
            val now = page.localBoundingBoxOf(tile, clipBounds = false)
            when {
                now.top - was.top > was.height / 2 -> lineBefore = old // on to the next line
                was.top - now.top > was.height / 2 -> lineBefore = null // gone back: the line above wasn't just read
            }
        }
        this.word = word
        this.tile = tile
    }

    fun pageHeight(): Float = list?.size?.height?.toFloat() ?: 0f

    /** How far down the page the top of the line last recited is, in px; null if it isn't laid out. */
    fun lineTop(): Float? {
        val page = list?.takeIf { it.isAttached } ?: return null
        val tile = tile?.takeIf { it.isAttached } ?: return null
        return page.localBoundingBoxOf(tile, clipBounds = false).top
    }

    /** How far down the page its middle is: the middle of what is never covered. */
    fun middle(): Float = (pageHeight() + top) / 2

    /**
     * How far the page has to move for [word] to be where it should: at the middle of
     * the page, or lower than that when a short page (a phone on its side) would
     * otherwise push the line just read off the top. That line stays on the page too, as
     * long as the line being recited still fits under it. In px; null if the word isn't
     * laid out.
     */
    fun offCentre(word: Int): Float? {
        val page = list?.takeIf { it.isAttached } ?: return null
        val tile = tile?.takeIf { this.word == word && it.isAttached } ?: return null
        val now = page.localBoundingBoxOf(tile, clipBounds = false)
        val centred = now.center.y - middle()
        val before = lineBefore?.takeIf { it.isAttached }?.let { page.localBoundingBoxOf(it, clipBounds = false) } ?: return centred
        // Only the line right above counts: after a jump, what was recited before is somewhere else.
        if (before.top >= now.top || now.top - before.bottom > gap) return centred
        if (before.top - centred >= top + margin) return centred
        return maxOf(before.top - top - margin, now.bottom - (page.size.height - margin))
    }
}

@Composable
private fun Verses(
    top: Dp,
    covered: Dp,
    reading: Reading,
    index: WordIndex?,
    list: androidx.compose.foundation.lazy.LazyListState,
    current: Int,
    currentVerse: Int,
    now: WordTiming?,
    nowEnds: Int,
    position: () -> Int,
    showMeanings: Boolean,
    textScale: Float,
    hand: Hand,
    tajweed: Boolean,
    marks: VerseMarks,
    onMark: (Int) -> Unit,
    place: WordPlace,
    fade: () -> Float,
    drift: () -> Float,
    wash: (Int) -> Float,
    refill: (Int) -> Float,
    translated: Int?,
    onTranslate: (Int) -> Unit,
    recital: PageRecital?,
    firsts: IntArray,
    chosen: IntRange?,
    onPlayFrom: (Int) -> Unit,
    onOnly: ((Int) -> Unit)?,
    onPlayWord: (Int, Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The page lies under the top bar, [top] tall, of which [covered] never slides away.
        // With a recitation, the title page fills the page down to its middle, so the first
        // verse starts there, where the word being recited is kept; and half a page of room
        // below the last verse lets its words reach the middle too.
        val middle = (maxHeight + covered) / 2
        val room = if (index != null) (middle - top - 40.dp).coerceAtLeast(0.dp) else 0.dp
        val below = if (index != null) (maxHeight - middle - 40.dp).coerceAtLeast(0.dp) else 0.dp
        // The basmala is one very wide glyph, 11.5 times as wide as its font size: sized to span the page.
        val basmalaSize = with(LocalDensity.current) { ((maxWidth - 32.dp) / 11.5f).toSp() }
        LazyColumn(
            Modifier.fillMaxSize().testTag("verses").onGloballyPositioned { place.list = it }.graphicsLayer { alpha = fade(); translationY = drift() },
            state = list,
            contentPadding = PaddingValues(top = top, bottom = below + 24.dp),
        ) {
            item { TitlePage(surahOf(reading.surah) ?: SURAHS[0], minHeight = room, basmalaSize = basmalaSize, count = reading.verses.size) }
            val passages = inPassages(reading.surah)
            itemsIndexed(reading.verses, contentType = { _, _ -> "verse" }) { v, verse ->
                val first = firsts.getOrElse(v) { 0 }
                VerseBlock(
                    number = v + 1,
                    verse = verse,
                    timings = reading.timings?.verses?.getOrElse(v) { emptyList() }.orEmpty(),
                    // The word of this verse being recited; -1 when the recitation is elsewhere.
                    current = if (currentVerse == v) current - first else -1,
                    now = if (currentVerse == v) now else null,
                    // Only the verse being recited is told when its word ends, so only it is drawn again as the words go by.
                    nowEnds = if (currentVerse == v) nowEnds else Int.MAX_VALUE,
                    playingUnheard = current < 0 && currentVerse == v,
                    position = position,
                    showMeanings = showMeanings,
                    textScale = textScale,
                    hand = hand,
                    // The rules of recitation in each of the verse's words, when their colours are wanted.
                    rules = if (tajweed) reading.rules.getOrNull(v).orEmpty() else emptyList(),
                    // With them, the letters that run into the one after them: a wave is hung between the two as they are recited.
                    links = if (tajweed) reading.links.getOrNull(v).orEmpty() else emptyList(),
                    // Reciting it to the phone: where that stands if this is the verse, and what was heard of it.
                    listening = recital?.state == Reciting.Listening && recital.verse == v + 1,
                    reached = if (recital?.verse == v + 1) recital.reached else -1,
                    heard = recital?.heard?.get(v + 1),
                    // The letters a correction points at are found by their rules, whether the colours show or not.
                    allRules = if (recital?.heard?.containsKey(v + 1) == true) reading.rules.getOrNull(v).orEmpty() else emptyList(),
                    onForget = { recital?.onForget(v + 1) },
                    pins = marks.pins[v].orEmpty(),
                    saved = v in marks.saved,
                    later = v in marks.later,
                    onMark = { onMark(v) },
                    chosen = chosen != null && v in chosen,
                    showTranslation = translated == v,
                    onPlaced = { w, tile -> place.placed(first + w, tile) },
                    wash = { w -> wash(first + w) },
                    refill = { w -> refill(first + w) },
                    // A dhikr is told by where it is reported, not by a number: it has none.
                    reference = if (passages) listOf(surahName(surahOf(reading.surah) ?: SURAHS[0]), verse.source).filter { it.isNotEmpty() }.joinToString(" · ") else verseName(VerseRef(reading.surah, v + 1)),
                    // What a dhikr has in place of a verse's number: how often it is said.
                    dhikr = if (passages) Dhikr(verse.count, verse.times) else null,
                    // Only where the recording can be moved to: a verse whose start is known, exactly or roughly.
                    onPlayFrom = if (index?.startOfVerse(v) != null) ({ onPlayFrom(v) }) else null,
                    onOnly = if (onOnly != null && index?.startOfVerse(v) != null) ({ onOnly(v) }) else null,
                    onTap = { onTranslate(v) },
                    // A tap on a word is a tap on its verse: the recitation stays where it is, so a finger that
                    // lands on a word while reading or scrolling moves nothing. Held, the word is recited from,
                    // where the recording can be moved to it: a word that has been placed.
                    onHoldWord = { w -> index?.starts?.getOrNull(first + w)?.let { onPlayWord(v, it) } != null },
                )
            }
        }
    }
}

/**
 * What a dhikr has where a verse has its number: how many times it is said ([count], and
 * [times], the same in words as its source gives it).
 */
class Dhikr(val count: Int, val times: String)

/** How many times a dhikr is said, on the rule above it: in words where the phone is in Arabic, as its source has them. */
@Composable
private fun DhikrCount(dhikr: Dhikr, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val says = if (arabic && dhikr.times.isNotEmpty()) dhikr.times else pluralStringResource(R.plurals.dhikr_times, maxOf(1, dhikr.count), maxOf(1, dhikr.count))
    Row(
        modifier.background(colors.primary.faded(0.14f, colors.background)).padding(horizontal = 10.dp, vertical = 5.dp).testTag("dhikr-count"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(AppIcons.Retry, null, Modifier.size(14.dp), tint = colors.primary)
        Text(says, style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
    }
}

/**
 * Under a recording that is in another reading than Hafs's ([of]): which, where that is
 * known, and what it means for the page, whose words and rules are Hafs's.
 */
@Composable
fun ReadingNoteBar(of: ReadingOf, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp).testTag("reading-note"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            of.riwaya?.let { stringResource(R.string.reading_note, readingName(it)) } ?: stringResource(R.string.reading_note_sound), Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        IconButton(onClick = onDismiss) { Icon(AppIcons.Close, stringResource(R.string.close), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
    }
}

/**
 * A small round button on a verse's rule, no taller than the verse's number. What is pressed is wider than
 * what is drawn: a finger's width, so that two buttons side by side are never under one fingertip.
 */
@Composable
private fun VerseButton(icon: ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, onClick: () -> Unit) {
    val presses = remember { MutableInteractionSource() }
    Box(
        Modifier.width(VERSE_BUTTON_ROOM).height(VERSE_BUTTON).clickable(interactionSource = presses, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // The press shows on the circle, not on the room round it.
        Box(Modifier.size(VERSE_BUTTON).clip(CircleShape).background(MaterialTheme.colorScheme.background).indication(presses, LocalIndication.current), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(20.dp), tint = tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerseBlock(
    number: Int,
    verse: Verse,
    timings: List<WordTiming>,
    current: Int,
    now: WordTiming?,
    nowEnds: Int,
    playingUnheard: Boolean,
    position: () -> Int,
    showMeanings: Boolean,
    textScale: Float,
    hand: Hand,
    rules: List<List<Mark>>,
    links: List<List<Link>> = emptyList(),
    listening: Boolean,
    reached: Int,
    heard: List<WordRecited>?,
    allRules: List<List<Mark>>,
    onForget: () -> Unit,
    pins: List<String>,
    saved: Boolean,
    later: Boolean,
    onMark: () -> Unit,
    chosen: Boolean,
    showTranslation: Boolean,
    onPlaced: (Int, LayoutCoordinates) -> Unit,
    wash: (Int) -> Float,
    refill: (Int) -> Float,
    reference: String,
    onPlayFrom: (() -> Unit)?,
    onOnly: (() -> Unit)?,
    onTap: () -> Unit,
    onHoldWord: (Int) -> Boolean,
    dhikr: Dhikr? = null,
) {
    // What was heard when the reader recited this verse to the phone, by its words; and the
    // word whose corrections show under the verse: the first with any, until another is tapped.
    val byWord = remember(heard, verse.words.size) { byWord(heard, verse.words.size) }
    var picked by remember(heard) { mutableIntStateOf(byWord.entries.filter { !it.value.sound }.minOfOrNull { it.key } ?: -1) }
    val correcting = byWord[picked]?.takeIf { !it.sound && !listening }
    // What stands right under the verse's words, which their blocks then stop short of.
    val under = showTranslation || correcting != null
    // The whole verse answers a tap, quietly: no ripple across a block of scripture. A long
    // press, like a tap on its number, opens its pins and collections.
    val marking = MaterialTheme.colorScheme.primary
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(
        Modifier.fillMaxWidth()
            // One of the verses chosen to be played: a breath of the theme's colour over all of it, and a line down the
            // edge reading starts from. Laid over the verse, not under it, so its buttons and its number take it evenly.
            .then(
                if (chosen) {
                    Modifier.testTag("verse-chosen").drawWithContent {
                        drawContent()
                        drawRect(marking.copy(alpha = 0.05f))
                        val edge = 3.dp.toPx()
                        drawRect(marking, Offset(if (rtl) size.width - edge else 0f, 0f), Size(edge, size.height))
                    }
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                // Said by a screen reader, which otherwise only says that the verse can be tapped.
                onClickLabel = stringResource(if (showTranslation) R.string.verse_translation_hide else R.string.verse_translation_show),
                onLongClickLabel = stringResource(R.string.marks_open),
                onClick = onTap, onLongClick = onMark,
            ),
    ) {
        // The verse's number sits on the rule above it, at the left in every language. A dhikr has
        // no number: it is no verse of anything, and is said in whatever order one likes. In the
        // number's place stands how many times it is said.
        val label = if (dhikr != null) stringResource(R.string.dhikr) else stringResource(R.string.verse, number)
        val direction = LocalLayoutDirection.current
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // Drawn over the words' blocks, not under them: a filled block reaches up to the rule,
            // and the star, which is solid, covers the corner of it.
            Row(Modifier.fillMaxWidth().zIndex(1f).padding(start = 12.dp, end = 12.dp, top = ABOVE_RULE), verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.width(8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                if (dhikr != null) {
                    DhikrCount(dhikr, Modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(50)).clickable(onClickLabel = stringResource(R.string.marks_open), onClick = onMark))
                } else {
                    // With an olive bough round it: its leaves gold once the verse has been heard in this khatma, its olives and the ring once recited.
                    val khatma = LocalKhatmaVerses.current
                    val heard = khatma.heard(number)
                    val said = khatma.said(number)
                    val says = wreathSays(heard, said)
                    VerseNumber(
                        number, heard, said,
                        size = STAR,
                        modifier = Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(50)).clickable(onClickLabel = stringResource(R.string.marks_open), onClick = onMark)
                            .testTag("verse-number-$number")
                            .semantics { contentDescription = label; if (says != null) stateDescription = says },
                    )
                }
                // What can be done with the verse, right beside its number: keep it (pins and collections;
                // the bookmark is filled once it is in a collection), and more. Reciting from it is under
                // "more", and by holding its first word: the one play button is the player's.
                // The verse's exegesis, in the one the reader has chosen (or the choosing of one).
                LocalExplain.current?.let { explain -> VerseButton(AppIcons.Exegesis, stringResource(R.string.verse_exegesis, number)) { explain(number) } }
                // Saving it for later is one press, on a mark of its own: a flag, gold once the verse is saved.
                LocalSaveLater.current?.takeIf { dhikr == null }?.let { save ->
                    VerseButton(
                        if (later) AppIcons.Flag else AppIcons.FlagOutline, stringResource(if (later) R.string.later_saved else R.string.later_save),
                        tint = if (later) gilding() else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) { save(number, !later) }
                }
                VerseButton(
                    if (saved) AppIcons.Bookmark else AppIcons.BookmarkOutline,
                    stringResource(if (saved) R.string.saved_mark else R.string.marks_open),
                    tint = if (saved || pins.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onMark,
                )
                Box {
                    var more by remember { mutableStateOf(false) }
                    VerseButton(Icons.Filled.MoreVert, if (dhikr != null) stringResource(R.string.dhikr_more) else stringResource(R.string.verse_more, number)) { more = true }
                    // The menu reads the way the page does, not left to right like the rule it hangs from.
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        val context = LocalContext.current
                        val clipboard = LocalClipboardManager.current
                        // The verse as it is written, its translation, and where it is from.
                        val text = listOf(verse.words.joinToString(" ") { it.arabic }, verse.translation, reference).filter { it.isNotEmpty() }.joinToString("\n")
                        DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                            if (onPlayFrom != null) {
                                DropdownMenuItem(text = { Text(stringResource(if (dhikr != null) R.string.dhikr_play_from else R.string.verse_play_from)) }, onClick = { more = false; onPlayFrom() })
                            }
                            if (onOnly != null) {
                                DropdownMenuItem(text = { Text(stringResource(if (dhikr != null) R.string.dhikr_only else R.string.verse_only)) }, onClick = { more = false; onOnly() })
                            }
                            if (verse.translation.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (dhikr != null) (if (showTranslation) R.string.dhikr_source_hide else R.string.dhikr_source_show)
                                                else if (showTranslation) R.string.verse_translation_hide else R.string.verse_translation_show,
                                            ),
                                        )
                                    },
                                    onClick = { more = false; onTap() },
                                )
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.verse_copy)) }, onClick = { more = false; clipboard.setText(AnnotatedString(text)) })
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.verse_share)) },
                                onClick = {
                                    more = false
                                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                                    runCatching { context.startActivity(Intent.createChooser(send, null)) }
                                },
                            )
                        }
                    }
                }
                // How the verse went when it was recited to the phone: how many of its words were sound. A tap takes the corrections off the page.
                if (heard != null && !listening) {
                    val sound = byWord.values.count { it.sound }
                    val says = stringResource(R.string.recite_sound_words, sound, byWord.size)
                    Row(
                        Modifier.padding(start = 2.dp).testTag("recited").clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.recite_forget), onClick = onForget)
                            // Solid, like the buttons beside it: a marked word's block may lie under it.
                            .background(MaterialTheme.colorScheme.primary.faded(0.12f, MaterialTheme.colorScheme.background)).padding(horizontal = 8.dp, vertical = 3.dp)
                            .semantics(mergeDescendants = true) { contentDescription = says },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(if (sound == byWord.size) AppIcons.Check else AppIcons.Ear, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("$sound/${byWord.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
                Spacer(Modifier.width(4.dp))
                // What marks the verse: each pin left on it, by name.
                for (pin in pins) {
                    Row(
                        Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Pin, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(4.dp))
                        // Cut short with dots where the buttons leave it too little of the rule: a narrow phone, a long name.
                        Text(pin, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        // Arabic runs from the right, whatever the phone's language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            // Which words are on the verse's first row and which on its last, as the blocks were
            // last laid out: those blocks' fill reaches on to the rule above and the rule below.
            var firstRowEnds by remember { mutableIntStateOf(Int.MAX_VALUE) }
            var lastRowStarts by remember { mutableIntStateOf(0) }
            // The blocks of the verse: a word each, but neighbours given one and the same meaning stand in one block over it.
            val blocks = remember(verse, showMeanings) { phrases(verse.words, showMeanings) }
            // While the reader recites this verse to the phone, the word lit is the one they have reached.
            val at = if (listening) reached else current
            // Where the verse's words tell each other where their letters are: the light passes from
            // one word to the next by it, and a letter is linked to the one it runs into in the next word.
            val board = remember { LightBoard() }
            // For each word, the letters of the word before that run into its first, and when they are uttered.
            val arriving = remember(verse, timings, links) {
                List(verse.words.size) { w ->
                    val before = timings.getOrNull(w - 1)
                    val its = timings.getOrNull(w)
                    if (before == null || its == null) emptyList() else links.getOrNull(w - 1).orEmpty().filter { it.word == 1 }.map { link ->
                        val spelt = verse.words[w - 1].arabic
                        // A merged letter that is given no time of its own is passed as this word begins.
                        Arriving(link, before.heldOver(link.from, link.to, its.startMs) ?: (its.startMs..its.startMs), sign = (link.from until minOf(link.to, spelt.length)).all { spelt[it].isMark() })
                    }
                }
            }
            // How long a count lasts as this verse is recited: a long vowel's crests go by it.
            val countMs = remember(timings, rules) {
                if (rules.isEmpty()) Walk.USUAL_COUNT_MS
                else Walk.countMs(timings.mapIndexed { w, timing -> timing.sounds(timings.getOrNull(w + 1)?.startMs ?: Int.MAX_VALUE) }, rules)
            }
            // The recitation is in this verse, or has only just left it: what its letters let go is let finish.
            val reciting = current >= 0 && !listening
            var lingering by remember { mutableStateOf(false) }
            LaunchedEffect(reciting) {
                if (reciting) lingering = true else if (lingering) { delay(LINGER_MS); lingering = false }
            }
            val tile: @Composable (Int, PhraseRows?, Int) -> Unit = { w, phrase, place ->
                    val word = verse.words[w]
                    val result = byWord[w]?.takeIf { !listening }
                    WordTile(
                        word = word,
                        index = w,
                        board = board,
                        links = links.getOrNull(w).orEmpty(),
                        arriving = arriving.getOrNull(w).orEmpty(),
                        countMs = countMs,
                        reciting = reciting || lingering,
                        // The word being recited goes by this saying of it, which may be a second one.
                        // The reader's own word has no timing: its block is lit, not its letters.
                        timing = if (listening) null else if (w == current && now != null) now else timings.getOrNull(w),
                        state = when {
                            at < 0 -> WordState.RESTING
                            w < at -> WordState.RECITED
                            w == at -> WordState.CURRENT
                            else -> WordState.RESTING
                        },
                        // Something to go over in it: its block takes the colour of the rule, and the rule's letters are pointed at.
                        mark = result?.colour(),
                        whole = playingUnheard,
                        picked = w == picked,
                        pointed = result?.corrections?.flatMap { it.rules }?.toSet()?.let { broken -> allRules.getOrNull(w).orEmpty().filter { it.rule in broken } }.orEmpty(),
                        position = position,
                        // The word's last sound runs until the next word begins.
                        endMs = if (w == current && now != null) nowEnds else timings.getOrNull(w + 1)?.startMs ?: Int.MAX_VALUE,
                        showMeaning = showMeanings,
                        // In a block with its neighbour, the meaning under them both is the block's to write.
                        shared = phrase != null,
                        within = { phrase?.left ?: 0f },
                        // The meaning is of both words: its row is lit under them both while either is recited.
                        meaningLit = phrase != null && at in phrase.words,
                        meaningFrom = { phrase?.under(place) ?: Float.NaN },
                        textScale = textScale,
                        hand = hand,
                        rules = rules.getOrNull(w).orEmpty(),
                        // Up to this verse's rule, and down to the next verse's, each short of it by a
                        // hair. Not down over what stands under the verse: its translation, or what to go over in it.
                        // In a block whose words had to go onto two rows, only the upper reaches up and the lower down.
                        reachUp = { if (w <= firstRowEnds && (phrase == null || phrase.row[place] == 0)) RULE_TO_WORDS - RULE_MARGIN else 0.dp },
                        reachDown = { if (w >= lastRowStarts && !under && (phrase == null || phrase.row[place] == phrase.last)) WORDS_TO_NEXT_RULE - RULE_MARGIN else 0.dp },
                        onPlaced = { onPlaced(w, it) },
                        wash = { wash(w) },
                        refill = { refill(w) },
                        // A marked word shows what to go over in it; any other, the verse's translation.
                        tapSays = stringResource(if (showTranslation) R.string.verse_translation_hide else R.string.verse_translation_show),
                        onClick = { if (result != null && !result.sound) picked = w else onTap() },
                        // Held, it is recited from; where it can't be (no recording, or not heard yet), the verse's pins and collections open, as for the rest of the verse.
                        onLongClick = { if (!onHoldWord(w)) onMark() },
                    )
            }
            // The verse being played where none of its words is placed yet: all of it is lit, softly.
            WordBlocks(
                Modifier.fillMaxWidth().padding(horizontal = EDGE_MARGIN).then(if (playingUnheard) Modifier.testTag("verse-lit") else Modifier),
                onRows = { firstEnds, lastStarts -> firstRowEnds = blocks.getOrNull(firstEnds)?.last ?: Int.MAX_VALUE; lastRowStarts = blocks.getOrNull(lastStarts)?.first ?: 0 },
            ) {
                for (block in blocks) {
                    if (block.first == block.last) {
                        tile(block.first, null, 0)
                    } else {
                        // The meaning is in the colour of the word being recited while either word is.
                        PhraseBlock(verse.words[block.first].meaning, block, lit = at in block, textScale = textScale) { rows ->
                            for ((place, w) in block.withIndex()) tile(w, rows, place)
                        }
                    }
                }
            }
        }
        // What reciting it to the phone came to: what to go over in the word picked, or why it couldn't be done.
        AnimatedVisibility(visible = correcting != null, enter = fadeIn(tween(Motion.BASE)) + expandVertically(tween(Motion.BASE)), exit = fadeOut(tween(Motion.BASE)) + shrinkVertically(tween(Motion.BASE))) {
            // Kept while it closes, so it doesn't empty first.
            var last by remember { mutableStateOf(correcting) }
            if (correcting != null) last = correcting
            last?.let { CorrectionsCard(it, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("corrections"), switch = true) }
        }
        // The verse's translation opens and closes softly rather than popping in.
        AnimatedVisibility(
            visible = showTranslation && verse.translation.isNotEmpty(),
            enter = fadeIn(tween(Motion.BASE)) + expandVertically(tween(Motion.BASE)),
            exit = fadeOut(tween(Motion.SLOW)) + shrinkVertically(tween(Motion.SLOW)),
        ) {
            Text(
                verse.translation, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                // From the side its own language is written from: a translation may be in any.
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                fontSize = 14.sp * textScale, lineHeight = 20.sp * textScale,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Lays a verse's words out as blocks that take up all of the verse's room between them:
 * rows are filled from the side reading starts from, each row's whole width is shared out
 * among its words (every word gets its own width plus an equal share of what is left
 * over), and every block in a row is as tall as the tallest. The blocks touch: there is no
 * gap between one block's edge and the next, nor between rows. [onRows] is told the last
 * word of the first row and the first word of the last row.
 */
@Composable
private fun WordBlocks(modifier: Modifier = Modifier, onRows: (firstRowEnds: Int, lastRowStarts: Int) -> Unit = { _, _ -> }, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val natural = measurables.map { minOf(it.maxIntrinsicWidth(Constraints.Infinity), width) }
        // As many words to a row as fit at their own widths.
        val rows = ArrayList<IntRange>()
        var first = 0
        var used = 0
        for (i in measurables.indices) {
            if (i > first && used + natural[i] > width) {
                rows += first until i
                first = i
                used = 0
            }
            used += natural[i]
        }
        if (measurables.isNotEmpty()) rows += first until measurables.size
        if (rows.isNotEmpty()) onRows(rows.first().last, rows.last().first)

        val widths = IntArray(measurables.size)
        val heights = IntArray(rows.size)
        val placeables = arrayOfNulls<Placeable>(measurables.size)
        for ((r, row) in rows.withIndex()) {
            val spare = width - row.sumOf { natural[it] }
            val share = spare / row.count()
            var odd = spare - share * row.count()
            for (i in row) widths[i] = natural[i] + share + if (odd-- > 0) 1 else 0
            heights[r] = row.maxOf { measurables[it].maxIntrinsicHeight(widths[it]) }
            for (i in row) placeables[i] = measurables[i].measure(Constraints.fixed(widths[i], heights[r]))
        }
        layout(width, heights.sum()) {
            var y = 0
            for ((r, row) in rows.withIndex()) {
                var x = 0
                for (i in row) {
                    placeables[i]?.placeRelative(x, y)
                    x += widths[i]
                }
                y += heights[r]
            }
        }
    }
}

/**
 * The verse's words as they stand in blocks, each block the words it holds: a word by
 * itself, except that neighbours given one and the same meaning stand together, where
 * meanings are shown. Quran.com's word-by-word gives the meaning of a phrase to each of its
 * words: «مِن دُونِهِۦٓ» is "besides Him" under «مِن» and "besides Him" again under «دُونِهِۦٓ»,
 * «يَـٰبَنِىٓ ءَادَمَ» is "O Children of Adam" twice. Written twice, it reads as two words that
 * each mean the whole; until 1.143 it was. A meaning with no letter in it (the "…" that
 * stands for "see the word before") joins nothing.
 */
internal fun phrases(words: List<Word>, meanings: Boolean): List<IntRange> {
    val blocks = ArrayList<IntRange>()
    var from = 0
    for (i in 1..words.size) {
        val joins = meanings && i < words.size && words[i].meaning == words[from].meaning && words[i].meaning.any { it.isLetter() }
        if (!joins) {
            blocks += from until i
            from = i
        }
    }
    return blocks
}

/**
 * Where the words of a [PhraseBlock] were last laid out, for what they draw: the row each
 * is on and the last row there is (one row, unless the words are too wide to stand side by
 * side), and how far along the verse's row the block starts.
 */
private class PhraseRows(val words: IntRange) {
    val row = IntArray(words.count())
    var last = 0
    var left = 0f

    /** How far down the words of the last row the meaning's row starts: they are as tall as their letters and the meaning under them. */
    var meaningFrom = 0f

    /** Where the meaning's row starts in the word at [place], or NaN where it has none of it: a word that isn't on the last row. */
    fun under(place: Int) = if (row[place] == last) meaningFrom else Float.NaN
}

/**
 * One block for neighbouring words that are given one meaning: the words side by side,
 * each still its own block to light, hold and mark, and the meaning once, centred under
 * them all. [of] are the verse's words it holds and [words] their blocks, in order. The block is one of the verse's
 * ([WordBlocks]), so its words are never parted onto two of the verse's rows; where they
 * are too wide to stand side by side at all, at a large size of text, they go one under
 * the other inside the block, with the meaning under the last.
 */
@Composable
private fun PhraseBlock(meaning: String, of: IntRange, lit: Boolean, textScale: Float, words: @Composable (PhraseRows) -> Unit) {
    val rows = remember(of) { PhraseRows(of) }
    val gap = 3.dp * textScale
    Layout(
        content = {
            words(rows)
            Meaning(meaning, lit, textScale, Modifier.padding(horizontal = 8.dp * textScale).testTag("phrase-meaning"))
        },
        modifier = Modifier.onPlaced { rows.left = it.positionInParent().x }.testTag("phrase"),
        measurePolicy = remember(rows, gap) { PhrasePolicy(rows, gap) },
    )
}

/** Lays a [PhraseBlock] out: its last child is the meaning, the others the words. */
private class PhrasePolicy(private val rows: PhraseRows, private val gap: Dp) : MeasurePolicy {
    /** The words as rows, as many to a row as fit at their own widths: one row, all but always. */
    private fun rowsOf(natural: List<Int>, width: Int): List<IntRange> {
        val out = ArrayList<IntRange>()
        var first = 0
        var used = 0
        for (i in natural.indices) {
            if (i > first && used + natural[i] > width) {
                out += first until i
                first = i
                used = 0
            }
            used += natural[i]
        }
        if (natural.isNotEmpty()) out += first until natural.size
        return out
    }

    /** Each word's width in its row: its own, and an equal share of what the row has over. */
    private fun widthsOf(natural: List<Int>, laid: List<IntRange>, width: Int): IntArray {
        val widths = IntArray(natural.size)
        for (row in laid) {
            val spare = (width - row.sumOf { natural[it] }).coerceAtLeast(0)
            val share = spare / row.count()
            var odd = spare - share * row.count()
            for (i in row) widths[i] = minOf(natural[i], width) + share + if (odd-- > 0) 1 else 0
        }
        return widths
    }

    private fun wide(measurables: List<IntrinsicMeasurable>) =
        maxOf(measurables.dropLast(1).sumOf { it.maxIntrinsicWidth(Constraints.Infinity) }, measurables.last().maxIntrinsicWidth(Constraints.Infinity))

    private fun tall(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val words = measurables.dropLast(1)
        val natural = words.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val laid = rowsOf(natural, width)
        val widths = widthsOf(natural, laid, width)
        // The meaning starts where a word's own would: right under its letters, in the room the word leaves at its foot.
        return laid.sumOf { row -> row.maxOf { words[it].maxIntrinsicHeight(widths[it]) } } + measurables.last().maxIntrinsicHeight(width)
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = wide(measurables)
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = wide(measurables)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = tall(measurables, width)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = tall(measurables, width)

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val words = measurables.dropLast(1)
        val natural = words.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else wide(measurables)
        val laid = rowsOf(natural, width)
        val widths = widthsOf(natural, laid, width)
        val heights = IntArray(laid.size) { r -> laid[r].maxOf { words[it].maxIntrinsicHeight(widths[it]) } }
        val said = measurables.last().measure(Constraints(maxWidth = width))
        val height = (heights.sum() + said.height).coerceIn(constraints.minHeight, maxOf(constraints.minHeight, constraints.maxHeight))
        // The words of the last row are as tall as their row and the meaning under it, and whatever the
        // verse's row gives the block over that: lit, a word's fill takes in the meaning, as a word's own does.
        val under = height - heights.sum()
        val placeables = arrayOfNulls<Placeable>(words.size)
        for ((r, row) in laid.withIndex()) {
            for (i in row) {
                rows.row[i] = r
                placeables[i] = words[i].measure(Constraints.fixed(widths[i], heights[r] + if (r == laid.lastIndex) under else 0))
            }
        }
        rows.last = laid.lastIndex
        rows.meaningFrom = (heights.last() - gap.roundToPx()).toFloat()
        return layout(width, height) {
            var y = 0
            for ((r, row) in laid.withIndex()) {
                var x = 0
                for (i in row) {
                    placeables[i]?.placeRelative(x, y)
                    x += widths[i]
                }
                y += heights[r]
            }
            said.placeRelative((width - said.width) / 2, y - gap.roundToPx())
        }
    }
}

/** The star a verse's number sits in, on the rule above the verse; the rule runs through its middle. */
private val STAR = 38.dp

/** The buttons beside a verse's number: as big as fits on the rule without moving the verses apart. */
private val VERSE_BUTTON = 36.dp

/** From one of those buttons to the next: the width of a fingertip, so the circles stand apart and each has room of its own to be pressed in. */
private val VERSE_BUTTON_ROOM = 48.dp

/** The room above a verse's rule. */
private val ABOVE_RULE = 6.dp

/** From a verse's rule down to the top of its first row of words: the lower half of the star. */
private val RULE_TO_WORDS = STAR / 2

/** From the bottom of a verse's last row of words down to the next verse's rule. */
private val WORDS_TO_NEXT_RULE = ABOVE_RULE + STAR / 2

/** How far short of the screen's edges the word blocks stop. */
private val EDGE_MARGIN = 6.dp

/** How far short of a rule the filled block stops. */
private val RULE_MARGIN = 3.dp

private enum class WordState { RESTING, RECITED, CURRENT }

/** How long after the recitation has left a verse its letters' rings and waves are let finish, in ms. */
private const val LINGER_MS = 900L

/** How far over a letter's baseline the middle of its light is. */
private val LIGHT_UP = 8.dp

/** How far the glow of a word that has been recited spreads from its letters, at the usual size of text. */
private val GLOW = 9.dp

/** How eagerly the page follows the word: higher is quicker. At 8 it settles in about two thirds of a second. */
private const val STIFFNESS = 8f

/** How long a translation stays up, in ms: time to read it, between 6 and 25 seconds. */
internal fun readingTime(translation: String): Long = (3_000L + 70L * translation.length).coerceIn(6_000L, 25_000L)

/**
 * A wave along the foot of a word's block, flowing back the way the words are read from:
 * for a passage the reciter is saying again. Two swells, one over the other, the nearer the
 * slower. [left] is where the block stands in its row, so the swells run on from one block
 * to the next; [ms] is where the recitation is, which is what moves them; [bottom] is the
 * block's foot. [path] is the tile's own, used afresh each time.
 *
 * [filled] says where the block is in the saying again. Below zero a crest is still
 * running back over the passage, the way he went: it has come this far over the block
 * from the side reading ends at. The water itself is under every word of the passage from
 * the moment he goes back, the first of them included, which is the one he is saying: the
 * crest runs over it and doesn't bring it. (Until 1.141 the water came with the crest, so
 * the word he had gone back to, which the crest reaches last, had none while it was said.)
 * At zero the word is yet to be said the second time, and the wave runs at its full
 * height. Above zero the word is being said again (half) or has been (one): the water
 * under it settles, lower and fainter, so the wave is seen to be used up as he goes.
 */
private fun DrawScope.wave(path: Path, color: Color, strength: Float, filled: Float, left: Float, ms: Int, bottom: Float) {
    val rtl = layoutDirection == LayoutDirection.Rtl
    val back = if (rtl) 1f else -1f
    val turn = ms / STREAM_MS * 2 * PI.toFloat()
    val step = 2.dp.toPx()
    // How far over the block the crest has come, and where it is. Reading ends at the left in Arabic.
    val sweeping = filled < 0f
    val reach = if (sweeping) -filled * size.width else size.width
    val from = 0f
    val until = size.width
    val head = if (rtl) reach else size.width - reach
    val crest = 26.dp.toPx()
    // Water that has been said over lies lower and fainter.
    val settled = if (filled >= 1f) 0.35f else if (filled > 0f) 0.65f else 1f
    for (layer in 0..1) {
        val long = (if (layer == 0) 64.dp else 44.dp).toPx()
        val deep = (if (layer == 0) 12.dp else 7.dp).toPx() * (0.55f + 0.45f * settled)
        val swell = (if (layer == 0) 3.2.dp else 2.4.dp).toPx() * settled
        path.rewind()
        path.moveTo(from, bottom)
        var x = from
        while (true) {
            // At the head of the sweep the water stands up: a crest, that falls away behind it.
            val lift = if (sweeping && reach < size.width) 1f + 1.1f * kotlin.math.exp(-((x - head) / crest) * ((x - head) / crest)) else 1f
            path.lineTo(x, bottom - deep * lift + swell * lift * sin((left + x) / long * 2 * PI.toFloat() - back * turn * (1f + 0.5f * layer) + 2.1f * layer))
            if (x >= until) break
            x = minOf(x + step, until)
        }
        path.lineTo(until, bottom)
        path.close()
        drawPath(path, color.copy(alpha = (if (layer == 0) 0.15f else 0.24f) * strength * (0.6f + 0.4f * settled)))
    }
}

/** A soft round light that fades to nothing at its edge, squashed to [flatten] of its height and stretched to [widen] times its width. */
internal fun DrawScope.spot(color: Color, center: Offset, radius: Float, flatten: Float, widen: Float = 1f) {
    scale(scaleX = widen, scaleY = flatten, pivot = center) {
        drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center = center, radius = radius), radius = radius, center = center)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordTile(
    word: Word,
    /** The word's place in its verse, and where the verse's words tell each other where their letters are. */
    index: Int,
    board: LightBoard,
    /** Its letters that run into the one after them, and the letters of the word before that run into its first. */
    links: List<Link>,
    arriving: List<Arriving>,
    /** How long a count lasts in the verse, in ms. */
    countMs: Int,
    /** The recitation is in the word's verse, or has only just left it. */
    reciting: Boolean,
    timing: WordTiming?,
    state: WordState,
    position: () -> Int,
    endMs: Int,
    showMeaning: Boolean,
    textScale: Float,
    hand: Hand,
    rules: List<Mark>,
    mark: Color?,
    /** It stands in a [PhraseBlock], which writes the one meaning under it and its neighbours. */
    shared: Boolean = false,
    /** How far along the verse's row the block it stands in starts, where that isn't the verse's own row. */
    within: () -> Float = { 0f },
    /** In a [PhraseBlock]: it or a neighbour it shares the meaning with is the word being recited. */
    meaningLit: Boolean = false,
    /** In a [PhraseBlock]: how far down it the shared meaning's row starts, or NaN where none of that row is under it. */
    meaningFrom: () -> Float = { Float.NaN },
    whole: Boolean,
    picked: Boolean,
    pointed: List<Mark>,
    reachUp: () -> Dp,
    reachDown: () -> Dp,
    onPlaced: (LayoutCoordinates) -> Unit,
    wash: () -> Float,
    refill: () -> Float,
    tapSays: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val water = remember { Path() }
    val strand = remember { Path() }
    var left by remember { mutableFloatStateOf(0f) }
    val spelt = word.shownIn(hand.script)
    // The signs for pausing are taken off the word and written after it, where they can be read (see PauseSign).
    // The IndoPak script has signs of its own, in its own font: it is left as it is.
    val pausing = remember(word, hand.script) { if (hand.script == Script.INDOPAK) "" else pauseSigns(word.arabic) }
    val written = remember(spelt, pausing) { if (pausing.isEmpty()) spelt else withoutPauseSigns(spelt) }
    val isCurrent = state == WordState.CURRENT
    // Nothing switches on or off: the block's fill and the light fade from one word to the
    // next, and a word keeps a glow round it once it has been recited.
    val lit by animateFloatAsState(if (isCurrent) 1f else 0f, tween(if (isCurrent) 220 else 420), label = "lit")
    // A meaning written once under it and its neighbour is lit while either is recited: the light
    // moves from one word to the other over it, and the meaning isn't cut in two by it.
    val under by animateFloatAsState(if (meaningLit) 1f else 0f, tween(if (meaningLit) 220 else 420), label = "under")
    // Its verse is being recited but its words aren't placed yet: every block of the verse is lit, more softly than a word is.
    val soft by animateFloatAsState(if (whole) 1f else 0f, tween(Motion.SLOW), label = "soft")
    val glowing by animateFloatAsState(if (state == WordState.RECITED) 1f else 0f, tween(Motion.SLOW), label = "glowing")
    Column(
        // The word's block is as large as the verse gives it (see WordBlocks). The block of the
        // word being recited is filled, its meaning included, with no frame round it, and
        // tells the page where it is so the page can keep it in the middle. The space inside
        // the block is the word's own: it is what keeps neighbouring words apart.
        (if (isCurrent) Modifier.onGloballyPositioned(onPlaced) else Modifier)
            // On the verse's first and last rows the fill carries on past the block, to the
            // rules above and below the verse, so the block stands the full height between them.
            .then(
                if (lit > 0f || under > 0f) {
                    Modifier.drawBehind {
                        val up = reachUp().toPx()
                        val down = reachDown().toPx()
                        val split = meaningFrom()
                        if (split.isNaN()) {
                            drawRect(colors.primary.copy(alpha = 0.2f * lit), Offset(0f, -up), Size(size.width, size.height + up + down))
                        } else {
                            // Its own part down to the shared meaning, and its part of the meaning's row.
                            if (lit > 0f) drawRect(colors.primary.copy(alpha = 0.2f * lit), Offset(0f, -up), Size(size.width, split + up))
                            if (under > 0f) drawRect(colors.primary.copy(alpha = 0.2f * under), Offset(0f, split), Size(size.width, size.height - split + down))
                        }
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (soft > 0f) {
                    Modifier.drawBehind {
                        val up = reachUp().toPx()
                        drawRect(colors.primary.copy(alpha = 0.11f * soft), Offset(0f, -up), Size(size.width, size.height + up + reachDown().toPx()))
                    }
                } else {
                    Modifier
                },
            )
            // Something to go over in it, from reciting the verse to the phone: the block in the
            // colour of what is to go over, stronger on the word whose corrections are showing.
            .then(
                if (mark != null) {
                    Modifier.drawBehind {
                        val up = reachUp().toPx()
                        // Over a meaning it shares with its neighbour the colour stops: what is to go over is in this word.
                        val split = meaningFrom()
                        drawRect(mark.copy(alpha = if (picked) 0.26f else 0.13f), Offset(0f, -up), Size(size.width, if (split.isNaN()) size.height + up + reachDown().toPx() else split + up))
                    }.testTag(if (picked) "marked-word-picked" else "marked-word")
                } else {
                    Modifier
                },
            )
            // A passage being said again: its blocks tinted, more faintly than the word being
            // uttered, and a wave along their foot. It sweeps back over them as he goes back,
            // flows back the way he went while he says them again, and settles under each word
            // once it has been said the second time. Read as it is drawn, so nothing is laid
            // out again while it flows. Where the block stands in its row is kept, so the wave
            // runs on unbroken from one block to the next.
            .onPlaced { left = it.positionInParent().x }
            .drawBehind {
                val strength = wash()
                if (strength > 0f) {
                    val up = reachUp().toPx()
                    val tall = size.height + up + reachDown().toPx()
                    drawRect(colors.primary.copy(alpha = 0.07f * strength), Offset(0f, -up), Size(size.width, tall))
                    wave(water, colors.primary, strength, refill(), left + within(), position(), tall - up)
                }
            }
            .combinedClickable(
                onClickLabel = tapSays, onLongClickLabel = stringResource(R.string.word_tap),
                onClick = onClick, onLongClick = onLongClick,
            )
            .padding(horizontal = (if (showMeaning) 8.dp else 14.dp) * textScale, vertical = 3.dp * textScale),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The letters themselves are never recoloured: recolouring part of a joined-up word
        // makes Android shape it again, and the letters visibly shift. Colour is painted over
        // them instead: the rules of recitation once, and the letter being uttered afresh every
        // frame, with nothing laid out again.
        var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
        val amber = LocalHighlight.current
        val tajweed = LocalTajweed.current
        // The glow of a word that has been recited: a light spread out behind its letters,
        // which keep their ink, and the rules their colours.
        val aura = LocalGlow.current
        val halo = with(LocalDensity.current) { GLOW.toPx() } * textScale
        val context = LocalContext.current
        val letterSize = with(LocalDensity.current) { (hand.size * textScale).toPx() }
        val spelling = remember(word, hand.script) { Spelling(word.arabic, written) }
        // Single letters and signs can be painted only where the shown spelling has the Uthmani
        // one's letters and its font is at hand; otherwise the light falls on the letter's width.
        val repaint = remember(written, hand.script, letterSize, spelling) {
            if (spelling.exact) Typefaces.of(context, hand.script)?.let { Repaint(written, it, letterSize) } else null
        }
        val coloured = if (repaint != null) rules else emptyList()
        // What each rule's letters are written in: its family's colour, but for a letter that is merged, which is grey (see Tajweed.inked).
        val inked = remember(coloured, word) { coloured.flatMap { Tajweed.inked(word.arabic, it) } }
        val lettering = remember(written, spelling, repaint) { Letters(written, word.arabic.length, spelling, repaint) }
        // The word's sounds, each with the letters it is written by and when it is said; and the way the
        // light goes among them, standing only on the ones that are said.
        val sounds = remember(timing, endMs) { timing?.sounds(endMs).orEmpty() }
        val walk = remember(sounds, rules, word) { if (sounds.isEmpty()) null else Walk(sounds, BooleanArray(sounds.size) { unsaid(word.arabic, sounds[it], rules) }) }
        // What else moves with the recitation: a wave between a letter and the one it runs into, a hum, a
        // long vowel's crests, an echo's rings. Only where each letter can be found exactly.
        val effects = remember(sounds, coloured, links, arriving, countMs, repaint != null) {
            if (repaint == null) Effects.NONE else Effects.of(sounds, coloured, links, arriving, countMs)
        }
        // The recitation is where one of them shows: the word is drawn afresh as it goes, the word being recited or not.
        val busy by remember(effects, reciting) { derivedStateOf { reciting && effects.window?.let { position() in it } == true } }
        fun familyOf(sound: Sounded?): Family? = if (sound == null) null else coloured.firstOrNull { it.from < sound.to && sound.from < it.to }?.rule?.family
        fun lightOf(family: Family?): Color = family?.let(tajweed::light) ?: amber
        val place = remember(board, index) { board.of(index) }
        DisposableEffect(board, index) { onDispose { board.forget(index, place) } }
        SideEffect {
            place.lettering = lettering
            place.leaving = walk?.leaving
            place.entering = walk?.entering
            place.leavingLight = walk?.leaving?.let { lightOf(familyOf(it.sound)) }
            place.enteringLight = walk?.entering?.let { lightOf(familyOf(it.sound)) }
            place.leavingWide = familyOf(walk?.leaving?.sound).long
        }
        Row(verticalAlignment = Alignment.Top) {
        Text(
            written, fontFamily = hand.font, fontSize = hand.size * textScale, lineHeight = hand.line * textScale, color = colors.onSurface,
            style = if (glowing > 0f) LocalTextStyle.current.copy(shadow = Shadow(aura.copy(alpha = glowing), Offset.Zero, halo)) else LocalTextStyle.current,
            onTextLayout = { layout = it; place.placed = it },
            modifier = Modifier.onPlaced { place.coords = it }.then(
                if (coloured.isEmpty() && pointed.isEmpty() && ((lit == 0f && !isCurrent) || walk == null) && effects.none) Modifier else Modifier.drawWithContent {
                val placed = layout
                val moving = busy
                val lighting = (lit > 0f || isCurrent) && walk != null
                val ms = if (lighting || moving) position() else null
                if (placed == null || (repaint == null && !lighting && pointed.isEmpty())) {
                    drawContent()
                    return@drawWithContent
                }
                val edge = placed.getLineRight(0)
                val baseline = placed.firstBaseline
                val room = 12.dp.toPx()
                val box = android.graphics.RectF(-room, -room, size.width + room, size.height + room)
                val rtl = layoutDirection == LayoutDirection.Rtl

                // The rules' colours, painted over the letters; and the letters of a rule the reader is to go over, a line under them in the rule's colour.
                fun inks(native: android.graphics.Canvas) {
                    for (ink in inked) {
                        val family = ink.family ?: continue
                        repaint?.draw(native, lettering.shown(ink.from), lettering.shown(ink.to), edge, baseline, box, tajweed.ink(family))
                    }
                }
                fun pointers() {
                    for (rule in pointed) {
                        val (left, right) = lettering.across(placed, lettering.letters(lettering.shown(rule.from), lettering.shown(rule.to)))
                        val y = size.height - 2.dp.toPx()
                        drawLine(tajweed.ink(rule.rule.family), Offset(left, y), Offset(maxOf(right, left + 6.dp.toPx()), y), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
                // Behind the letters: the rings a letter with an echo lets go as it ends.
                fun rings() {
                    if (ms == null || !moving) return
                    for (held in effects.rings) {
                        val at = lettering.middle(placed, held.mark.from, held.mark.to)
                        echoRings(held, ms, at.copy(y = at.y - LIGHT_UP.toPx()), tajweed.light(Family.ECHO))
                    }
                }
                // Over the letters, hung under them: the wave between a letter and the one it runs into, the hum
                // of a doubled n or m, and a long vowel's crests. Each is placed by the letters themselves.
                fun waves() {
                    if (ms == null || !moving) return
                    for (tie in effects.ties) {
                        if (ms !in tie.shows) continue
                        val to = lettering.middle(placed, tie.link.intoFrom, tie.link.intoTo)
                        val from = if (tie.fromBefore) board.seenFrom(place.coords, index - 1, tie.link.from, tie.link.to) ?: continue
                        else lettering.middle(placed, tie.link.from, tie.link.to)
                        linkWave(strand, tie, ms, from, to, letterSize, size.height, tajweed.light(Family.NASAL), tajweed.light(Family.QUIET), rtl, tight = showMeaning)
                    }
                    for (held in effects.hums) hum(strand, held, ms, lettering.middle(placed, held.mark.from, held.mark.to), letterSize, tajweed.light(Family.NASAL), rtl, tight = showMeaning)
                    for (held in effects.crests) {
                        crests(strand, held, ms, lettering.middle(placed, held.mark.from, held.mark.to), letterSize, tajweed.light(held.mark.rule.family), rtl, tight = showMeaning)
                    }
                }

                // The light passes to and from the words beside this one where they stand in its row, the one
                // before it only while this is the word being recited (or its first letter is lit early, below).
                val mine = place.coords
                var before: Neighbour? = null
                var beforeAt = Offset.Zero
                var after: Neighbour? = null
                var afterAt = Offset.Zero
                // A letter merged into this word's first without a trace: the light is on that first letter
                // while the word before is still the one being recited, and the letter is lit by this word.
                val early = !lighting && moving && effects.early && walk != null && ms != null && ms < sounds.first().startMs
                if (ms != null && walk != null && (lighting || early)) {
                    if (isCurrent || early) {
                        val leaving = board.peek(index - 1)?.leaving
                        val at = leaving?.let { board.seenFrom(mine, index - 1, it.sound.from, it.sound.to) }
                        if (at != null && abs(at.y - baseline) < size.height / 2) {
                            before = leaving
                            beforeAt = at
                        }
                    }
                    val entering = board.peek(index + 1)?.entering
                    val at = entering?.let { board.seenFrom(mine, index + 1, it.sound.from, it.sound.to) }
                    if (at != null && abs(at.y - baseline) < size.height / 2) {
                        after = entering
                        afterAt = at
                    }
                }
                val found = if (ms != null && walk != null && (lighting || early)) walk.at(ms, before, after) else null
                // Once the next word has the light, this one has none of it; and lit early, only the letter the light is coming to.
                val step = when {
                    found == null -> null
                    !isCurrent && found.to == Step.WORD_AFTER -> null
                    early && found.from != Step.WORD_BEFORE -> null
                    else -> found
                }

                if (step == null) {
                    rings()
                    drawContent()
                    drawIntoCanvas { inks(it.nativeCanvas) }
                    pointers()
                    waves()
                    return@drawWithContent
                }

                // The sound the light is on or coming to, and the one it comes from; neither where it is the next word's or the word before's.
                val target = sounds.getOrNull(step.to)
                val origin = sounds.getOrNull(step.from)
                val along = step.walk
                val from = lettering.shown((target ?: origin)!!.from)
                val to = lettering.shown((target ?: origin)!!.to)
                // A stretch that is only signs: the vowel of the letter just uttered.
                val signs = target != null && repaint != null && repaint.signsApart && to > from && (from until to).all { written[it].isMark() }
                // The rule the stretch falls under gives the light its colour and its motion; on the way from one letter to another it turns from the one's colour to the other's.
                val family = familyOf(target)
                val toLight = if (target != null) lightOf(family) else board.peek(index + 1)?.enteringLight ?: lightOf(familyOf(origin))
                val fromLight = when (step.from) {
                    Step.NOWHERE -> toLight
                    Step.WORD_BEFORE -> board.peek(index - 1)?.leavingLight ?: toLight
                    else -> lightOf(familyOf(origin))
                }
                // Quickly, in the middle of the way: two colours far apart are grey for as long as they are mixed.
                val glow = lerp(fromLight, toLight, smooth((along - 0.35f) / 0.3f))
                val now = lettering.letters(from, to)
                val was = if (target != null && origin != null) lettering.letters(lettering.shown(origin.from), lettering.shown(origin.to)) else now
                val (nowLeft, nowRight) = lettering.across(placed, now)
                val (wasLeft, wasRight) = lettering.across(placed, was)
                var left = wasLeft + (nowLeft - wasLeft) * along
                var right = wasRight + (nowRight - wasRight) * along
                // A hairline of a letter still gets a light wide enough to see.
                val least = 9.dp.toPx()
                if (right - left < least) {
                    val middle = (left + right) / 2
                    left = middle - least / 2
                    right = middle + least / 2
                }
                // Full strength over the body of the letter, easing off across each end, where it joins its neighbours.
                val ease = ((right - left) * 0.45f).coerceIn(3.dp.toPx(), 10.dp.toPx())
                val whole = right - left + ease
                // A word the light is handed to has it at once and whole: it doesn't come on again.
                val came = before
                val handed = came != null && sounds.first().startMs - came.edgeMs <= Walk.BREATH_MS
                val strength = if ((isCurrent || early) && handed) 1f else lit
                // One light, that walks: from the letter it was on to the one being said, over the letters
                // between that aren't said and over the gap between two words, a little higher on a long step.
                val up = LIGHT_UP.toPx()
                val here = Offset((nowLeft + nowRight) / 2, baseline - up)
                val goal = if (target != null) here else Offset(afterAt.x, afterAt.y - up)
                val start = when {
                    step.from == Step.NOWHERE -> goal
                    step.from == Step.WORD_BEFORE -> Offset(beforeAt.x, beforeAt.y - up)
                    target != null -> Offset((wasLeft + wasRight) / 2, baseline - up)
                    else -> here
                }
                val lift = if (step.far) 6.dp.toPx() else 0f
                val pool = Offset(start.x + (goal.x - start.x) * along, start.y + (goal.y - start.y) * along - lift * sin(PI.toFloat() * along))
                // A light that leaves a long vowel is still spread out, and draws itself in on the way.
                val spread = when (step.from) {
                    Step.NOWHERE -> false
                    Step.WORD_BEFORE -> board.peek(index - 1)?.leavingWide == true
                    else -> familyOf(origin).long
                }
                rings()
                // A soft pool of light behind the letter, moving as its rule asks, with a wake behind it as it
                // walks; then the word; then the letter itself lit up. Lit early, the pool is the word before's to draw.
                if (!early) {
                    wake(step, start, goal, lift, glow, strength)
                    lightPool(if (target != null) family else null, glow, pool, step.fraction, strength, rtl, carried = if (spread) SPREAD * (1f - along) else 0f)
                }
                drawContent()
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    inks(native)
                    // The letter is painted once more in the light's colour, exactly over itself: it
                    // isn't laid out again and gets no bloom, so it neither moves nor looks any bigger.
                    // While its vowel sign is being uttered the letter stays half lit under it. A letter
                    // the light is coming to from another word is lit as it arrives, and one it is leaving
                    // for another word goes out as it leaves.
                    val margin = room
                    canvas.saveLayer(Rect(-margin, -margin, size.width + margin, size.height + margin), Paint())
                    if (repaint != null) {
                        if (along < 1f && was != now) repaint.draw(native, was.first, was.last + 1, edge, baseline, box, glow)
                        repaint.draw(native, now.first, now.last + 1, edge, baseline, box, glow)
                    } else {
                        drawText(placed, color = glow)
                    }
                    val reached = if (target == null) 1f - along else if (step.from == Step.WORD_BEFORE) along else 1f
                    val full = strength * reached * if (signs) 0.5f else 1f
                    drawRect(
                        Brush.horizontalGradient(
                            0f to Color.Transparent, ease / whole to Color.Black.copy(alpha = full),
                            1f - ease / whole to Color.Black.copy(alpha = full), 1f to Color.Transparent,
                            startX = left - ease / 2, endX = right + ease / 2,
                        ),
                        topLeft = Offset(-margin, -margin), size = Size(size.width + 2 * margin, size.height + 2 * margin),
                        blendMode = BlendMode.DstIn,
                    )
                    canvas.restore()
                    // The vowel sign itself, with a small light of its own round it.
                    if (signs) repaint?.draw(native, from, to, edge, baseline, box, glow.copy(alpha = strength * along), glow = 1.6.dp.toPx())
                }
                waves()
            }),
        )
        if (pausing.isNotEmpty()) PauseSign(pausing, hand.size * textScale * PAUSE_SIGN_SCALE, hand.line * textScale, colors.primary)
        }
        if (showMeaning && !shared) Meaning(word.meaning, state == WordState.CURRENT, textScale)
    }
}

/** A word's meaning, under it: in the colour of the word being recited while [lit], and grey otherwise. */
@Composable
private fun Meaning(meaning: String, lit: Boolean, textScale: Float, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val ink by animateColorAsState(if (lit) colors.primary else colors.onSurfaceVariant, tween(Motion.SLOW), label = "meaning")
    // In Arabic letters (Arabic, Urdu, Persian) a meaning is set a little larger, for the signs on its
    // letters; and one that is a whole sentence, as the Arabic ones can be, is given more room across.
    val arabicLetters = meaning.firstOrNull { it.isLetter() }?.let { it in '\u0600'..'\u06FF' } == true
    Text(
        meaning, modifier.noWiderThan((if (meaning.length > 48) 196.dp else 132.dp) * textScale).padding(bottom = 4.dp), textAlign = TextAlign.Center,
        style = TextStyle(
            fontSize = (if (arabicLetters) 14.sp else 12.sp) * textScale, lineHeight = (if (arabicLetters) 22.sp else 15.sp) * textScale,
            // From the side its own language reads from, whatever the phone's.
            textDirection = TextDirection.Content,
        ),
        color = ink,
    )
}

/**
 * Keeps what it is on no wider than [most], and says so too when it is asked how tall it
 * would be at a width, which `widthIn` doesn't: asked that, `widthIn` answers for the whole
 * width offered. A word's block is given the height its parts say they need at the block's
 * width ([WordBlocks]), so a meaning that had to go onto a second line inside its own
 * narrower width was given the height of one, and the second was cut off: until 1.142
 * «ٱلْقَيُّومُ» read "the Sustainer of all that" with "exists" gone.
 */
private fun Modifier.noWiderThan(most: Dp): Modifier = layout { measurable, constraints ->
    val cap = most.roundToPx()
    val placed = measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, cap), maxWidth = minOf(constraints.maxWidth, cap)))
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

/**
 * The player, on the bottom bar: previous verse, play, next verse, each a fingertip across or more, and the
 * time line. Under the line, from its start: the time gone and the whole time, side by side; then, in pictures,
 * what is being done to this recording and how fast the listening goes, or how far it got before it was left off;
 * and at its end what will be played ([chip]: the whole surah, or the verses chosen and how many times), which
 * opens the choosing of it, with a cross beside it once something has been chosen ([changed]).
 * What is being done to other surahs isn't in it: that stands in the top bar.
 * Over the time line is the name of the surah being recited ([title]): the top bar slides away while the page is
 * carried on, and the player doesn't, so the name is here to be seen at a glance. It is fitted into the height the
 * player already had, 72 dp: the three rows beside the buttons are each a little lower for it, and the player is no
 * taller. On its side, where there is width to spare, the name stands in the buttons' own row with the verse the
 * recitation is at under it ([place]; none for the adhkar). (Until 1.169 the name was nowhere on the screen while a
 * surah was recited.)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerBar(
    title: Surah,
    place: String?,
    placedUntil: Int?,
    listening: Boolean,
    heard: List<IntRange>?,
    speed: Float,
    waiting: Boolean,
    surah: Int,
    listeningAt: Int,
    verseStarts: List<Int>,
    chip: String?,
    chipSays: String,
    canChoose: Boolean,
    chipIcon: ImageVector,
    changed: Boolean,
    count: String?,
    onChooseRange: () -> Unit,
    onWhole: () -> Unit,
    playing: Boolean,
    position: () -> Int,
    duration: Int,
    onPlayPause: () -> Unit,
    onSeek: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    // Four steps a second is plenty for a slider and a clock.
    val shown by remember { derivedStateOf { position() / 250 * 250 } }
    var dragged by remember { mutableStateOf<Float?>(null) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val band = LocalBanner.current
    val doing = LocalDoing.current
    val here = (doing?.status as? Status.Working)?.takeIf { it.surah == surah }
    // On its side the phone has little height to give: there the name stands in the buttons' own row, and the player is no taller for it.
    val onItsSide = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp && it.screenWidthDp >= 600 }
    BottomBand {
        Column {
        Row(Modifier.testTag("player").padding(start = 4.dp, end = 12.dp).padding(vertical = if (onItsSide) 8.dp else 3.dp), verticalAlignment = Alignment.CenterVertically) {
            // Previous verse on the side reading starts from, next verse on the other; the arrows turn round with them.
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                Icon(AppIcons.SkipPrevious, stringResource(R.string.previous_verse), Modifier.size(28.dp).scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f), tint = band.content)
            }
            PlayButton(playing, onPlayPause, onHold = if (canChoose) onChooseRange else null, count = count, across = 56.dp)
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(AppIcons.SkipNext, stringResource(R.string.next_verse), Modifier.size(28.dp).scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f), tint = band.content)
            }
            Spacer(Modifier.width(8.dp))
            if (onItsSide) PlayingBeside(title, place)
            // The time line runs left to right in every language, as on other players: a thin
            // line with a small bead on it, and under it the time gone and the whole time.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.weight(1f)) {
                    // Which surah this is, from the side its language reads from, in a row of a set height: the calligraphy's own
                    // line is taller than its letters, and is let reach past the row so the player stays as tall as it was.
                    if (!onItsSide) CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        PlayingName(
                            title, 22.sp, MaterialTheme.typography.titleSmall,
                            Modifier.fillMaxWidth().height(22.dp).wrapContentHeight(unbounded = true).testTag("playing-name"),
                            smaller = MaterialTheme.typography.labelMedium,
                        )
                    }
                    val line = SliderDefaults.colors(
                        thumbColor = band.content, activeTrackColor = band.content,
                        inactiveTrackColor = band.content.faded(0.25f, band.background),
                    )
                    Slider(
                        value = dragged ?: if (duration > 0) (shown.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { dragged = it },
                        onValueChangeFinished = {
                            dragged?.let { onSeek((it * duration).toInt()) }
                            dragged = null
                        },
                        modifier = Modifier.fillMaxWidth().height(if (onItsSide) 22.dp else 18.dp),
                        colors = line,
                        // The bead is drawn with the line, round the line's own middle, so it can't sit
                        // above or below it; the slider only keeps the room for it. (Left to the slider
                        // to place, it came out a little above the line.)
                        thumb = { Spacer(Modifier.size(BEAD)) },
                        track = { state ->
                            // Grey where the recording hasn't been heard yet; the band's colour where it
                            // has, faint ahead of the bead and full behind it. The line is cut where
                            // each verse begins, so it reads verse by verse.
                            val ready = band.content.faded(0.5f, band.background)
                            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                                val played = state.value.coerceIn(0f, 1f) * size.width
                                drawRect(UNHEARD, size = size)
                                val ranges = heard?.takeIf { duration > 0 } ?: listOf(0..maxOf(duration, 1))
                                for (range in ranges) {
                                    val from = (range.first.toFloat() / maxOf(duration, 1)).coerceIn(0f, 1f) * size.width
                                    val to = (range.last.toFloat() / maxOf(duration, 1)).coerceIn(0f, 1f) * size.width
                                    if (to <= from) continue
                                    drawRect(ready, Offset(from, 0f), Size(to - from, size.height))
                                    if (played > from) drawRect(band.content, Offset(from, 0f), Size(minOf(to, played) - from, size.height))
                                }
                                // Verses too short to tell apart on the line share a piece of it.
                                var cut = 0f
                                for (start in verseStarts) {
                                    val x = start.toFloat() / maxOf(duration, 1) * size.width
                                    if (x - cut < NARROWEST.toPx() || size.width - x < NARROWEST.toPx()) continue
                                    drawRect(band.background, Offset(x - CUT.toPx() / 2, 0f), Size(CUT.toPx(), size.height))
                                    cut = x
                                }
                                // Where the listening is right now: a small mark standing on the line.
                                if (listeningAt in 0..duration && duration > 0) {
                                    val x = listeningAt.toFloat() / duration * size.width
                                    drawRect(band.content, Offset(x - 1.dp.toPx(), -5.dp.toPx()), Size(2.dp.toPx(), size.height + 5.dp.toPx()))
                                    drawCircle(band.content, 2.5.dp.toPx(), Offset(x, -5.dp.toPx()))
                                }
                                drawCircle(band.content, BEAD.toPx() / 2, Offset(played, size.height / 2))
                            }
                        },
                    )
                    Row(Modifier.fillMaxWidth().heightIn(min = if (onItsSide) 28.dp else 26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val small = MaterialTheme.typography.labelMedium
                        // The time gone and the whole time, side by side where the line starts: one place to look, in figures that can be read at arm's length.
                        Text(
                            stringResource(R.string.time_of, clock(dragged?.let { (it * duration).toInt() } ?: shown), clock(duration)),
                            Modifier.testTag("play-times"), style = small, color = band.quiet, maxLines = 1,
                        )
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            // The line above is grey where the recording hasn't been heard yet. Here, in
                            // pictures: what is being done to it, how fast the listening goes, or how far it got.
                            when {
                                // A verse that hasn't been heard was asked for: the recitation waits for the listening to get there.
                                waiting -> WorkIcon(Picture(AppIcons.Ear), stringResource(R.string.listening_first), size = 16.dp, color = band.content, ground = band.background)
                                placedUntil == null -> {}
                                here != null -> {
                                    WorkIcon(here.picture(), here.says(), size = 16.dp, color = band.content, ground = band.background)
                                    if (here.progress.speed > 0f) Text(times(here.progress.speed), style = small, color = band.quiet)
                                }
                                listening && speed > 0f -> {
                                    Icon(AppIcons.Ear, stringResource(R.string.listening_at_speed, String.format(java.util.Locale.getDefault(), "%.1f", speed)), Modifier.size(14.dp), tint = band.content)
                                    Text(times(speed), style = small, color = band.quiet)
                                }
                                // Waiting its turn: what the work is on meanwhile is in the top bar.
                                listening -> Icon(AppIcons.Hourglass, stringResource(R.string.queued), Modifier.size(13.dp), tint = band.quiet)
                                else -> {
                                    val says = if (placedUntil > 0) stringResource(R.string.listening_stopped, clock(placedUntil)) else stringResource(R.string.listening_stopped_none)
                                    Icon(AppIcons.SoundPart, says, Modifier.size(14.dp), tint = band.quiet)
                                    if (placedUntil > 0) Text(clock(placedUntil), style = small, color = band.quiet)
                                }
                            }
                        }
                        // What will be played: the whole surah, or which verses and how many times. Always here, so the choosing of it is
                        // one tap away and not only under a held play button. The cross beside it, there once something has been chosen,
                        // goes back to the whole surah, once.
                        if (chip != null) {
                            Row(
                                Modifier.clip(CircleShape).border(1.dp, band.content.copy(alpha = 0.55f), CircleShape)
                                    .clickable(role = Role.Button, onClick = onChooseRange).heightIn(min = if (onItsSide) 26.dp else 24.dp).padding(start = 8.dp, end = if (changed) 9.dp else 4.dp)
                                    .testTag("play-chip").clearAndSetSemantics { contentDescription = chipSays },
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(chipIcon, null, Modifier.size(14.dp), tint = band.content)
                                Text(chip, Modifier.weight(1f, fill = false), style = small, color = band.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                // It opens upward, over the page: the small arrow says so, and gives its place to the cross once something is chosen.
                                if (!changed) Icon(Icons.Filled.KeyboardArrowUp, null, Modifier.size(16.dp), tint = band.content)
                            }
                            if (changed) {
                                Icon(
                                    AppIcons.Close, stringResource(R.string.play_whole_again),
                                    Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onWhole).padding(4.dp).size(16.dp).testTag("play-chip-end"), tint = band.content,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Which surah is being recited, for a phone on its side, where the player has width to spare: the name with the
 * verse the recitation is at under it, to stand in the buttons' own row. It only says: the way to another surah or
 * verse is in the top bar, which is back as soon as the recitation is paused.
 */
@Composable
private fun PlayingBeside(surah: Surah, place: String?) {
    val band = LocalBanner.current
    val says = if (place == null) surahName(surah) else stringResource(R.string.name_and_verses, surahName(surah), place)
    Column(Modifier.widthIn(max = 260.dp).padding(start = 4.dp, end = 16.dp).testTag("playing-name").clearAndSetSemantics { contentDescription = says }) {
        PlayingName(surah, 26.sp, MaterialTheme.typography.titleSmall, smaller = MaterialTheme.typography.labelLarge)
        if (place != null) Text(place, style = MaterialTheme.typography.labelMedium, color = band.quiet, maxLines = 1)
    }
}

/**
 * The play button: a disc of the bar's accent inside a thin ring of it. The ring and the disc
 * are drawn together, round one centre, so they can't sit askew of each other. (As a ring
 * drawn round a separate button they came out a pixel or two off on some screens, because
 * each was rounded to whole pixels on its own.)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlayButton(playing: Boolean, onClick: () -> Unit, onHold: (() -> Unit)? = null, count: String? = null, across: Dp = 44.dp) {
    val band = LocalBanner.current
    Box(Modifier.padding(horizontal = 4.dp)) {
        Box(
            Modifier.size(across).clip(CircleShape)
                .drawBehind {
                    val ring = 1.2.dp.toPx()
                    drawCircle(band.accent, radius = size.minDimension / 2 - ring / 2, style = Stroke(ring))
                    drawCircle(band.accent, radius = size.minDimension / 2 - 4.dp.toPx())
                }
                // Held, where there is something to choose: what to play, and how many times.
                .combinedClickable(role = Role.Button, onLongClickLabel = if (onHold != null) stringResource(R.string.play_what) else null, onLongClick = onHold, onClick = onClick)
                .testTag("play-button"),
            contentAlignment = Alignment.Center,
        ) {
            // The picture grows with the button: a little over half its width.
            val picture = Modifier.size(across * 0.55f)
            if (playing) {
                Icon(AppIcons.Pause, stringResource(R.string.pause), picture, tint = band.onAccent)
            } else {
                Icon(AppIcons.Play, stringResource(R.string.play), picture, tint = band.onAccent)
            }
        }
        // Said more than once: which time through this is, on the button's shoulder. In figures of a set size: it is a mark on a button, not a line to read.
        if (count != null) {
            Text(
                count,
                Modifier.align(Alignment.TopEnd).offset(x = 7.dp).clip(CircleShape).background(band.background).padding(1.2.dp).clip(CircleShape).background(band.accent)
                    .padding(horizontal = 4.dp).testTag("play-count:$count").clearAndSetSemantics { },
                color = band.onAccent, fontSize = with(LocalDensity.current) { 10.dp.toSp() }, lineHeight = with(LocalDensity.current) { 13.dp.toSp() },
                fontWeight = FontWeight.Bold, maxLines = 1,
            )
        }
    }
}

/** The hint that holding the play button opens what to play: a small dark bubble over the button, pointing down at it. */
@Composable
private fun HoldHint(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Text(
        stringResource(R.string.play_hold_hint),
        modifier.padding(bottom = 7.dp)
            .drawBehind {
                // Its point, under it, over the middle of the play button.
                val x = (if (rtl) size.width - HINT_POINT_AT.toPx() else HINT_POINT_AT.toPx())
                val point = Path().apply {
                    moveTo(x - 7.dp.toPx(), size.height - 1f)
                    lineTo(x, size.height + 6.dp.toPx())
                    lineTo(x + 7.dp.toPx(), size.height - 1f)
                    close()
                }
                drawPath(point, colors.inverseSurface)
            }
            .clip(RoundedCornerShape(Corner.small + 2.dp)).background(colors.inverseSurface).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp).testTag("hold-hint"),
        color = colors.inverseOnSurface, style = MaterialTheme.typography.labelLarge, maxLines = 1,
    )
}

/** How far along the hint's bubble its point is: over the middle of the play button, which is that far from the bar's edge, less the bubble's margin. */
private val HINT_POINT_AT = 56.dp

/** How long the hint about holding the play button stays up, in ms. */
private const val HOLD_HINT_MS = 8_000L

/**
 * The surah's title page, above its first verse: between two hairlines that run nearly
 * from edge to edge, its name in calligraphy, what the name means, how long it is and
 * where it was revealed; and then the basmala drawn as one piece. It is at least
 * [minHeight] tall.
 */
@Composable
private fun TitlePage(surah: Surah, minHeight: Dp, basmalaSize: TextUnit, count: Int = surah.verses) {
    val colors = MaterialTheme.colorScheme
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val quran = !inPassages(surah.number)
    // Behind a surah's title, in the whole of its space: olive boughs, as a mist of themselves, that come in from off the screen, go round
    // the name and its lines, and fill what room is left above and below. Where the title stands in its space is told to them as it is
    // laid out: how far down the rule above the name is, the rule under the name's lines, and the foot of the last line. The adhkar are
    // not a surah, and have none.
    val space = remember { TitleSpace() }
    Column(
        Modifier.fillMaxWidth().heightIn(min = minHeight)
            .onGloballyPositioned { space.block = it }
            .then(if (quran) Modifier.oliveBoughs(surah.number, { space.name }, { space.lines }, { space.text }).testTag("title-boughs") else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().onGloballyPositioned {
                space.name = space.down(it) ?: return@onGloballyPositioned
                space.lines = space.name + it.size.height
                if (!space.basmala) space.text = space.lines
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        // The rules are as wide as the rules between the verses below, so the page lines up.
        HeadingRule(Modifier.fillMaxWidth().padding(horizontal = 8.dp))
        SurahTitle(surah, 54.sp, colors.primary, Modifier.padding(top = 12.dp, bottom = 10.dp), withWord = true)
        if (!arabic) {
            Text(stringResource(R.string.name_and_meaning, if (quran) stringResource(R.string.surah_chip, surah.number, surah.latin) else surah.latin, surah.meaning), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Text(
            // The adhkar were not revealed, and are not counted in verses.
            if (!quran) lengthOf(surah, count) else stringResource(
                R.string.surah_details,
                pluralStringResource(R.plurals.verses, surah.verses, surah.verses),
                stringResource(if (surah.madinan) R.string.revealed_madinah else R.string.revealed_makkah),
                surah.revealed,
            ),
            Modifier.padding(top = 4.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        HeadingRule(Modifier.fillMaxWidth().padding(horizontal = 8.dp))
        }
        // A surah opens with the basmala: all but At-Tawbah, which has none, and Al-Fatihah,
        // whose first verse it is, so that it isn't on the page twice.
        space.basmala = quran && surah.number != 9 && surah.number != 1
        if (space.basmala) {
            Text(
                "\uFDFD", Modifier.fillMaxWidth().padding(top = 18.dp).onGloballyPositioned { space.text = (space.down(it) ?: return@onGloballyPositioned) + it.size.height }.semantics { contentDescription = Recital.BASMALA },
                textAlign = TextAlign.Center, fontFamily = QuranFont, fontSize = basmalaSize, lineHeight = basmalaSize * 2,
                maxLines = 1, softWrap = false, color = colors.primary,
            )
        }
    }
}

/** The play bar's line where the recording hasn't been listened to yet. */
private val UNHEARD = Color(0xFF8C8C8C).copy(alpha = 0.5f)

/** How long the stream under a passage said again takes to come up and to fade, and how long one of its swells takes to pass a place, in ms. */
private const val STREAM_IN_MS = 160f
private const val STREAM_OUT_MS = 400f
/** How long the swells of the wave take to run their own length, in ms of recitation. */
private const val STREAM_MS = 1_800f

/** How long after a word was said the same word, coming next, is that word said twice, and not one saying of it placed twice, in ms. */
private const val SAID_TWICE_MS = 200

/** How long the wave's crest takes to run back over a passage the reciter goes back to say again, in ms. */
private const val THREAD_BACK_MS = 400f

/** How wide the bead on the play line is. */
private val BEAD = 12.dp

/** The gap in the play line where a verse begins, and the shortest piece of line left between two gaps. */
private val CUT = 1.5.dp
private val NARROWEST = 5.dp

/** The sizes the verses can be drawn at, as multiples of the usual size. */
val TEXT_SCALES = 0.7f..2.0f

/** The font a script is drawn in, and how large, so that the scripts come out about the same size on the page. */
/**
 * How much larger than the mushaf's font draws them a word's signs for pausing are written, beside it: a touch,
 * for standing alone in their own colour. Any larger and they are out of proportion with the words, and reach
 * the row above.
 */
private const val PAUSE_SIGN_SCALE = 1.15f

private class Hand(val script: Script, val font: FontFamily, val size: TextUnit, val line: TextUnit)

private fun hand(script: Script, indopak: FontFamily?): Hand = when (script) {
    Script.MADINAH -> Hand(script, MadinahFont, 27.sp, 50.sp)
    Script.AMIRI -> Hand(script, QuranFont, 26.sp, 46.sp)
    Script.INDOPAK -> Hand(script, indopak ?: QuranFont, 27.sp, 54.sp)
    Script.EVERYDAY -> Hand(script, QuranFont, 26.sp, 46.sp)
}

/** What marks the verses of the open surah: the names of the pins on each verse (counted from 0), the verses kept in a collection the reader named, and the verses saved for later. */
class VerseMarks(val pins: Map<Int, List<String>> = emptyMap(), val saved: Set<Int> = emptySet(), val later: Set<Int> = emptySet())

/** Smaller, the size as a percentage, larger. */
@Composable
fun TextSizeControls(scale: Float, onScale: (Float) -> Unit) {
    // Left to right in every language: smaller on the left, larger on the right.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onScale(step(scale, -1)) }, enabled = scale > TEXT_SCALES.start + 0.01f) {
                Icon(AppIcons.Remove, stringResource(R.string.smaller))
            }
            Text(
                stringResource(R.string.percent, (scale * 100).roundToInt()), Modifier.width(64.dp),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = { onScale(step(scale, +1)) }, enabled = scale < TEXT_SCALES.endInclusive - 0.01f) {
                Icon(AppIcons.Add, stringResource(R.string.larger))
            }
        }
    }
}

/** One step smaller or larger: a tenth of the usual size, kept within [TEXT_SCALES]. */
private fun step(scale: Float, direction: Int): Float =
    (((scale * 10).roundToInt() + direction) / 10f).coerceIn(TEXT_SCALES.start, TEXT_SCALES.endInclusive)

/** Chooses a first and a last verse: a stepper for each end, and for long surahs a bar to drag either end along. Verses are counted from 0 in [range], shown from 1. */
@Composable
fun RangeChooser(verses: Int, range: IntRange, onChange: (IntRange) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        VerseStepper(stringResource(R.string.range_from), range.first, 0..range.last) { onChange(it..range.last) }
        VerseStepper(stringResource(R.string.range_to), range.last, range.first..verses - 1) { onChange(range.first..it) }
        if (verses > 2) {
            // Drag either end, then fine-tune with the buttons above.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                RangeSlider(
                    value = range.first.toFloat()..range.last.toFloat(),
                    onValueChange = {
                        val first = it.start.roundToInt().coerceIn(0, verses - 1)
                        val moved = first..it.endInclusive.roundToInt().coerceIn(first, verses - 1)
                        if (moved != range) onChange(moved)
                    },
                    valueRange = 0f..(verses - 1).toFloat(),
                )
            }
        }
    }
}

@Composable
private fun VerseStepper(label: String, verse: Int, allowed: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = { onChange(verse - 1) }, enabled = verse > allowed.first) { Icon(AppIcons.Remove, stringResource(R.string.smaller)) }
        Text(stringResource(R.string.number, verse + 1), Modifier.width(44.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = { onChange(verse + 1) }, enabled = verse < allowed.last) { Icon(AppIcons.Add, stringResource(R.string.larger)) }
    }
}

/** Offers to go back to where the recitation was left. [verse] is the verse it had reached. */
@Composable
fun LastReadBar(verse: Int?, onGo: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The adhkar have no verses to name the place by ([verse] is null for them).
        Text(if (verse == null) stringResource(R.string.last_read_plain) else stringResource(R.string.last_read_at, verse), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        ThemeButton(stringResource(R.string.move_to_last_read), onGo, icon = AppIcons.Bookmark, filled = true)
        IconButton(onClick = onDismiss) { Icon(AppIcons.Close, stringResource(R.string.close)) }
    }
}

/**
 * What sits where the player would be when a surah is open without a recording: a line
 * saying how its recitation stands, and a button when there is something to do about it.
 */
@Composable
fun NoRecitationBar(text: String, action: String? = null, icon: ImageVector? = null, onAction: () -> Unit = {}) {
    BottomBand {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            DoingChip()
            if (action != null) {
                Spacer(Modifier.width(12.dp))
                ThemeButton(action, onAction, icon = icon, filled = true, onBand = true)
            }
        }
    }
}

/**
 * The same bar while the surah's recitation is being got ready or is waiting for that: in
 * pictures, not words. [status] is what the app is at; [here] is whether that is this
 * surah's recording. When it isn't, this one waits its turn; what is being done
 * meanwhile stands in the top bar.
 */
@Composable
fun RecitationComingBar(status: Status?, here: Boolean) {
    val band = LocalBanner.current
    BottomBand {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val working = (status as? Status.Working)?.takeIf { here }
            if (working != null) {
                WorkIcon(working.picture(), working.says(), size = 36.dp, color = band.content, ground = band.background)
                Stages(working.progress.step, color = band.accent, onColor = band.onAccent, faint = band.content.faded(0.45f, band.background))
                if (working.progress.speed > 0f) Text(times(working.progress.speed), style = MaterialTheme.typography.labelMedium, color = band.quiet)
                Spacer(Modifier.weight(1f))
            } else {
                Icon(AppIcons.Hourglass, stringResource(if (status == Status.Paused) R.string.paused else R.string.queued), Modifier.size(24.dp), tint = band.content)
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * The bar while the reader recites the surah to the phone, in the player's place: the
 * microphone in its turning ring, the verse they are heard to be at, how many of the words
 * gone over so far were sound, and the button that says they are done. When they are, the
 * ear in its ring while the last verse is gone over. What couldn't be done is said here too.
 */
@Composable
fun ReciteBar(recital: PageRecital) {
    val band = LocalBanner.current
    BottomBand {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("recite-bar"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            when (val state = recital.state) {
                is Reciting.Failed -> {
                    Icon(AppIcons.Warning, null, Modifier.size(24.dp), tint = band.content)
                    Text(state.message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = band.content)
                    IconButton(onClick = recital.onToggle) { Icon(AppIcons.Close, stringResource(R.string.cancel), tint = band.content) }
                }
                is Reciting.Fetching -> {
                    val known = state.fraction.takeIf { it >= 0f }
                    WorkIcon(Picture(AppIcons.Mic, AppIcons.Download, known), stringResource(state.what, ((known ?: 0f) * 100).toInt()), size = 36.dp, color = band.content, ground = band.background)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = recital.onToggle) { Icon(AppIcons.Close, stringResource(R.string.cancel), tint = band.content) }
                }
                else -> {
                    val checking = state == Reciting.Checking
                    WorkIcon(
                        Picture(if (checking) AppIcons.Ear else AppIcons.Mic), stringResource(if (checking) R.string.recite_checking else R.string.recite_listening),
                        size = 36.dp, color = band.content, ground = band.background,
                    )
                    // The verse the reader is heard to be at, once that is known.
                    if (recital.verse > 0) {
                        val label = stringResource(R.string.verse, recital.verse)
                        // Plain, in the band's own colours: what has been heard and recited of it is told on the page.
                        VerseNumber(
                            recital.verse, heard = false, said = false, Modifier.testTag("recite-verse").semantics { contentDescription = label }, size = 34.dp,
                            color = band.content, ground = band.background, ink = band.content, mist = BoughTints.on(band.background, band.content),
                        )
                    }
                    // How the verses gone over so far went: how many of their words were sound.
                    val words = recital.heard.values.flatMap { byWord(it, (it.maxOfOrNull { word -> word.index } ?: -1) + 1).values }
                    if (words.isNotEmpty()) {
                        val sound = words.count { it.sound }
                        val says = stringResource(R.string.recite_sound_words, sound, words.size)
                        Row(
                            Modifier.testTag("recite-tally").semantics(mergeDescendants = true) { contentDescription = says },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(if (sound == words.size) AppIcons.Check else AppIcons.Ear, null, Modifier.size(16.dp), tint = band.content)
                            Text("$sound/${words.size}", style = MaterialTheme.typography.labelLarge, color = band.content, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (!checking) {
                        val label = stringResource(R.string.recite_stop)
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(band.accent).clickable(role = Role.Button, onClickLabel = label, onClick = recital.onToggle).testTag("recite-stop"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(AppIcons.Stop, label, Modifier.size(20.dp), tint = band.onAccent)
                        }
                    }
                }
            }
        }
    }
}

/** While a surah's words load, or when they couldn't be fetched ([failed]). */
@Composable
fun ReaderLoading(failed: Boolean, onRetry: () -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Banner {
            IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
            }
        }
        if (failed) {
            Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.surah_failed), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                ThemeButton(stringResource(R.string.try_again), onRetry, icon = AppIcons.Retry)
            }
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

/** 75_000 → "1:15", 3_725_000 → "1:02:05". */
fun clock(ms: Int): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/**
 * Where a surah's title stands in its space, in px from the space's top, as it was last laid
 * out: the rule above the name, the rule under the name's lines, and the foot of its last
 * line. They are the same while the page is scrolled, so the boughs are not grown again.
 */
private class TitleSpace {
    /** The space itself, to measure the rest from. */
    var block: LayoutCoordinates? = null

    /** How far down the space [part] of it begins; null while the space isn't on the page. */
    fun down(part: LayoutCoordinates): Float? = block?.takeIf { it.isAttached && part.isAttached }?.localPositionOf(part, Offset.Zero)?.y
    var basmala = false
    var name by mutableFloatStateOf(0f)
    var lines by mutableFloatStateOf(0f)
    var text by mutableFloatStateOf(0f)
}
