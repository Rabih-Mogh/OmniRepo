package app.rakaat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rakaat.R
import app.rakaat.core.Check
import app.rakaat.core.Note
import app.rakaat.core.Noted
import app.rakaat.core.Posture
import app.rakaat.core.Rakaa
import app.rakaat.core.Rank
import app.rakaat.core.Stretch
import app.rakaat.core.firstTashahhudDue
import app.rakaat.core.parts
import app.rakaat.core.shortfalls
import app.rakaat.core.notes
import app.rakaat.data.Prayer
import kotlin.math.roundToInt

/**
 * A prayer looked back at. The header says how many rakaat and how long. Then everything
 * there is to note, as one list: the parts the camera didn't see before the ones it saw
 * and found short of something, and in each a rukn before a sunnah. A part that wasn't
 * seen opens to what the camera read where it would have been, and can be answered: it
 * was made, or it was left out. One answered as made leaves the count of things to note
 * and stands under the list, said to be an answer; what the camera read is kept as it was.
 *
 * After the list come where the time went and each ruku drawn as it was read, and then
 * the prayer rakaa by rakaa: each as the row of its parts on a floor line, the ones to
 * note on amber, with every part's own line behind Each part.
 *
 * @param onAnswer what was said of a part not seen, by its key: made, left out, or null to take the answer back
 */
@Composable
internal fun ReviewScreen(prayer: Prayer, onBack: () -> Unit, onDelete: () -> Unit, onAnswer: (key: String, made: Boolean?) -> Unit = { _, _ -> }) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val faults = prayer.faults
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    var asking by remember { mutableStateOf(false) }
    // The part that is opened, by its key, and the rakaat whose every part is on show.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val whole = remember { mutableStateListOf<Int>() }
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(tones.field).statusBarsPadding().then(sides), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = onBack) { Icon(Icons.Back, contentDescription = stringResource(R.string.back), tint = tones.onField) }
                    IconButton(onClick = { asking = true }) { Icon(Icons.Delete, contentDescription = stringResource(R.string.delete), tint = tones.onFieldQuiet) }
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                    // What it is called, from whose time it was made in.
                    Words.name(context, prayer)?.let { Text(it, style = MaterialTheme.typography.headlineMedium, color = tones.onField) }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Words.number(context, prayer.rakaat.size), style = MaterialTheme.typography.displayLarge, color = tones.onField)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.padding(bottom = 16.dp)) {
                            Text(
                                pluralStringResource(R.plurals.rakaat_word, prayer.rakaat.size),
                                style = MaterialTheme.typography.headlineMedium,
                                color = tones.onField,
                            )
                            Text(Words.whenStarted(context, prayer), style = MaterialTheme.typography.bodyMedium, color = tones.onFieldQuiet)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(Words.length(context, prayer.lengthMs), style = MaterialTheme.typography.headlineMedium, color = tones.onField)
                    Text(stringResource(Words.timed(prayer)), style = MaterialTheme.typography.bodyMedium, color = tones.onFieldQuiet)
                }
            }
        }

        Box(Modifier.fillMaxWidth().then(sides).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 20.dp)) {
                // What there is to note comes before everything measured, as one list.
                val noted = prayer.noted
                val answers = prayer.answers
                // A rukn before a sunnah, each in the order it was made.
                val open_ = noted.filter { answers[it.key] != true }.sortedBy { it.note.check.rank.ordinal }
                Heading(Words.toNote(context, faults), top = 20.dp)
                if (shortfalls(prayer.rakaat).isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.all_seen), style = MaterialTheme.typography.bodyMedium, color = quiet)
                }
                val groups = listOf(
                    R.string.noted_unseen to open_.filter { it.unseen },
                    R.string.noted_seen to open_.filter { !it.unseen },
                    R.string.noted_answered to noted.filter { answers[it.key] == true },
                )
                groups.forEach { (title, items) ->
                    if (items.isEmpty()) return@forEach
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = quiet)
                    Spacer(Modifier.height(2.dp))
                    items.forEach { item ->
                        val said = answers[item.key]
                        val opened = open == item.key
                        NotedRow(item, said, opened, onClick = if (item.unseen) ({ open = if (opened) null else item.key }) else null)
                        if (opened && item.unseen) Opened(prayer, item, said) { onAnswer(item.key, it) }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (prayer.course.isNotEmpty()) {
                    Heading(stringResource(R.string.time_title))
                    Spacer(Modifier.height(16.dp))
                    CourseChart(
                        prayer.course,
                        numbers = { Words.number(context, it) },
                        description = stringResource(R.string.course_drawing),
                        modifier = Modifier.fillMaxWidth().height(132.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        Posture.STANDING to R.string.time_standing,
                        Posture.BOWING to R.string.time_ruku,
                        Posture.PROSTRATING to R.string.time_sujud,
                        Posture.SITTING to R.string.time_sitting,
                        Posture.MOVING to R.string.time_moving,
                    ).forEach { (posture, name) ->
                        val ms = prayer.course.filter { it.posture == posture }.sumOf { it.ms }
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text(stringResource(name), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(1f))
                            Text(Words.length(context, ms), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Every ruku that could be read, two to a row, so one can be set against the next.
                val read = prayer.rakaat.withIndex().filter { it.value.ruku?.tilt != null }
                if (read.isNotEmpty()) {
                    Heading(stringResource(R.string.your_ruku))
                    if (read.any { it.value.ruku?.about == true }) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.ruku_about), style = MaterialTheme.typography.bodyMedium, color = quiet)
                    }
                    Spacer(Modifier.height(4.dp))
                    read.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            pair.forEach { (index, rakaa) -> RukuTile(index + 1, rakaa, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // The prayer from its takbir to its salam. What belongs to the whole of it
                // stands where it was made: the takbir opens the first rakaa, the first
                // tashahhud closes the second, the last tashahhud and the salam close the last.
                val across = parts(prayer.rakaat, prayer.takbir, prayer.salam)
                fun whole(check: Check) = across.firstOrNull { it.check == check }
                prayer.rakaat.forEachIndexed { index, rakaa ->
                    val number = index + 1
                    val last = index == prayer.rakaat.lastIndex
                    Heading(stringResource(R.string.rakaa_number, number), if (rakaa.ms > 0) Words.length(context, rakaa.ms) else null)
                    Spacer(Modifier.height(12.dp))
                    // The rakaa at a glance: its parts in a row, the ones to note on amber.
                    val here = noted.filter { it.rakaa == number && answers[it.key] != true }
                    fun marked(vararg checks: Check) = here.any { it.note.check in checks }
                    val row = buildList {
                        if (index == 0) add(Part(Sign.TAKBIR, marked(Check.TAKBIR)))
                        add(Part(Sign.QIYAM, marked(Check.QIYAM)))
                        add(Part(Sign.RUKU, marked(Check.RUKU, Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS, Check.PAUSE)))
                        add(Part(Sign.ITIDAL, marked(Check.RISE)))
                        add(Part(Sign.SUJUD, marked(Check.SUJUD_1)))
                        add(Part(Sign.JALSA, marked(Check.SIT)))
                        add(Part(Sign.SUJUD, marked(Check.SUJUD_2)))
                        if (last || (index == 1 && firstTashahhudDue(prayer.rakaat.size))) {
                            add(Part(Sign.TASHAHHUD, marked(Check.TASHAHHUD_1, Check.TASHAHHUD_2)))
                        }
                        if (last) add(Part(Sign.SALAM, marked(Check.SALAM)))
                    }
                    PartsRow(row, stringResource(R.string.parts_drawing, number), Modifier.fillMaxWidth().height(60.dp))
                    val shown = number in whole
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        // A rakaa with nothing to note says nothing: its row with no amber in it does.
                        Text(if (here.isEmpty()) "" else Words.toNote(context, here.size), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = { if (shown) whole.remove(number) else whole.add(number) },
                            contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 0.dp, bottom = 8.dp),
                        ) {
                            Text(stringResource(if (shown) R.string.each_part_hide else R.string.each_part), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (!shown) return@forEachIndexed
                    // How long the lips were seen moving, where they were read and did.
                    fun lips(ms: Long?) = ms?.takeIf { it >= 1000 }?.let { context.getString(R.string.lips_moved_for, Words.length(context, it)) }
                    if (index == 0) whole(Check.TAKBIR)?.let { Line(it) }
                    val notes = rakaa.notes()
                    // The ruku's own line comes before how it was made.
                    val how = setOf(Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS)
                    notes.filter { it.check == Check.QIYAM }.forEach { Line(it, lips(rakaa.spokeMs)) }
                    notes.filter { it.check == Check.RUKU || it.check == Check.PAUSE }.forEach { Line(it) }
                    notes.filter { it.check in how }.forEach { Line(it) }
                    notes.filter { it.check != Check.QIYAM && it.check != Check.RUKU && it.check != Check.PAUSE && it.check !in how }.forEach { Line(it) }
                    if (index == 1) whole(Check.TASHAHHUD_1)?.let { Line(it, lips(rakaa.restSpokeMs).takeUnless { _ -> it.fault }) }
                    if (last) {
                        whole(Check.TASHAHHUD_2)?.let { Line(it, lips(rakaa.restSpokeMs).takeUnless { _ -> it.fault }) }
                        whole(Check.SALAM)?.let { Line(it) }
                    }
                }

                Spacer(Modifier.height(32.dp))
                Text(stringResource(R.string.about_notes), style = MaterialTheme.typography.bodySmall, color = quiet)
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.delete_ask)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.delete_yes), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The start of a part of the page: its name over a heavy rule, with a measure at the far end when it has one. */
@Composable
private fun Heading(text: String, measure: String? = null, top: Dp = 36.dp) {
    Spacer(Modifier.height(top))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        if (measure != null) Text(measure, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)
}

/** One rakaa's ruku: the drawing, then its number and how far off level the back was. */
@Composable
private fun RukuTile(number: Int, rakaa: Rakaa, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ruku = rakaa.ruku ?: return
    val back = rakaa.notes().firstOrNull { it.check == Check.BACK }
    val off = back?.fault == true
    Column(modifier) {
        RukuDrawing(ruku, off, stringResource(R.string.ruku_drawing, number), Modifier.fillMaxWidth().height(112.dp))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Words.number(context, number), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(10.dp))
            val degrees = (back?.value ?: 0f).roundToInt()
            when {
                !off -> Text(stringResource(R.string.back_good), style = MaterialTheme.typography.bodyMedium)
                else -> Plate(
                    stringResource(if (ruku.about) R.string.degrees_about else R.string.degrees, degrees),
                    MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/**
 * Something to note, in the list at the top of the page: its pictogram on an amber plate,
 * which rakaa it is in over what was found, and rukn or sunnah at the line's end. One
 * that can be opened has a small arrow beside the tag, and what was answered of it is
 * said under it. One answered as made has no amber left.
 */
@Composable
private fun NotedRow(item: Noted, said: Boolean?, opened: Boolean, onClick: (() -> Unit)?) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val ink = MaterialTheme.colorScheme.onBackground
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val made = said == true
    // The four ways the ruku is made have no figure of their own: they stand under the ruku's.
    val sign = item.note.check.sign() ?: Sign.RUKU
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartIcon(
            sign,
            if (made) ink else tones.onSignal,
            Modifier.size(44.dp).then(if (made) Modifier else Modifier.background(tones.signal, MaterialTheme.shapes.small)).padding(5.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Words.where(context, item), style = MaterialTheme.typography.bodySmall, color = quiet)
            Text(
                Words.noted(context, item.note),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (made) FontWeight.Normal else FontWeight.SemiBold,
                color = ink,
            )
            if (said != null) Text(stringResource(if (made) R.string.said_made else R.string.said_left), style = MaterialTheme.typography.bodyMedium, color = quiet)
        }
        Spacer(Modifier.width(12.dp))
        RankTag(item.note.check.rank)
        if (onClick != null) {
            Spacer(Modifier.width(10.dp))
            // Open or shut, as an arrow that points the way the line will go.
            Canvas(Modifier.size(12.dp)) {
                val edge = 1.dp.toPx()
                val tip = if (opened) size.height * 0.28f else size.height * 0.72f
                val base = size.height - tip
                val arrow = Path().apply {
                    moveTo(edge, base)
                    lineTo(size.width / 2, tip)
                    lineTo(size.width - edge, base)
                }
                drawPath(arrow, quiet, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * A part the camera didn't see, opened under its line: the stretch of the prayer it
 * belongs to as the camera read it, with a line where the part would have been, what was
 * read there in a sentence, and the question, answered by one of two buttons. The answer
 * given is the filled one, and can be taken back.
 */
@Composable
private fun Opened(prayer: Prayer, item: Noted, said: Boolean?, onAnswer: (Boolean?) -> Unit) {
    val context = LocalContext.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val check = item.note.check
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(stringResource(R.string.read_title), style = MaterialTheme.typography.titleMedium)
        val read = read(prayer.course, item)
        if (read != null) {
            Spacer(Modifier.height(10.dp))
            CourseChart(
                read.first,
                numbers = { Words.number(context, it) },
                description = stringResource(R.string.read_drawing),
                modifier = Modifier.fillMaxWidth().height(96.dp),
                mark = read.second,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(Words.read(check)), style = MaterialTheme.typography.bodyMedium)
        if (read != null) Text(stringResource(R.string.read_mark), style = MaterialTheme.typography.bodyMedium, color = quiet)
        Spacer(Modifier.height(14.dp))
        Text(stringResource(Words.ask(check)), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(true to R.string.answer_made, false to R.string.answer_left).forEach { (made, label) ->
                val chosen = said == made
                val shape = MaterialTheme.shapes.medium
                val grown = Modifier.weight(1f).height(52.dp).semantics { selected = chosen }
                if (chosen) {
                    Button(onClick = { onAnswer(made) }, modifier = grown, shape = shape) {
                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onAnswer(made) },
                        modifier = grown,
                        shape = shape,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                    ) { Text(stringResource(label), style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
        if (said != null) {
            TextButton(onClick = { onAnswer(null) }) { Text(stringResource(R.string.answer_clear), style = MaterialTheme.typography.labelLarge) }
        } else {
            Spacer(Modifier.height(10.dp))
        }
        Text(stringResource(R.string.answer_kept), style = MaterialTheme.typography.bodySmall, color = quiet)
    }
}

/** How much of the prayer is drawn either side of where a part that wasn't seen would have been. */
private const val AROUND_MS = 15_000L

/**
 * The prayer just before and after where a part that wasn't seen would have been,
 * position by position, and how far along that the part would have been, in
 * milliseconds. It is cut from the part's own rakaa, with the sitting after it for a
 * tashahhud and the salam, to [AROUND_MS] either side, so a sujud of two seconds isn't
 * a hairline beside a standing of a minute. Null for a prayer kept before its course was.
 */
internal fun read(course: List<Stretch>, item: Noted): Pair<List<Stretch>, Long>? {
    val first = course.indexOfFirst { it.rakaa == item.rakaa }
    if (first < 0) return null
    val last = course.indexOfLast { it.rakaa == item.rakaa }
    val own = course.subList(first, last + 1)
    val check = item.note.check
    // What follows a rakaa and is part of none is the sitting after it, where a tashahhud and the salam are made.
    val after = when (check) {
        Check.TASHAHHUD_1, Check.TASHAHHUD_2, Check.SALAM -> course.drop(last + 1).takeWhile { it.rakaa == 0 }
        else -> emptyList()
    }
    fun until(index: Int) = own.take(index).sumOf { it.ms }
    fun after(posture: Posture) = own.indexOfFirst { it.posture == posture }.takeIf { it >= 0 }?.let { until(it + 1) }
    val whole = own.sumOf { it.ms }
    val down = own.indexOfFirst { it.posture == Posture.PROSTRATING }.takeIf { it >= 0 }?.let { until(it) }
    val mark = when (check) {
        Check.TAKBIR -> 0L
        // Between the standing and the first sujud.
        Check.RUKU -> after(Posture.STANDING)?.takeIf { down == null || it <= down } ?: down ?: whole
        // Between the ruku and the first sujud.
        Check.RISE -> after(Posture.BOWING) ?: down ?: whole
        // After the first sujud.
        Check.SIT -> after(Posture.PROSTRATING) ?: whole
        Check.SALAM -> whole + after.sumOf { it.ms }
        else -> whole
    }
    // Cut to what is near, and as one piece: no rakaa's number belongs under a part of one.
    val from = (mark - AROUND_MS).coerceAtLeast(0)
    val to = mark + AROUND_MS
    var at = 0L
    val near = buildList {
        (own + after).forEach { stretch ->
            val ms = minOf(at + stretch.ms, to) - maxOf(at, from)
            if (ms > 0) add(Stretch(stretch.posture, ms))
            at += stretch.ms
        }
    }
    return if (near.isEmpty()) null else near to mark - from
}

/** The pictogram of a part of the prayer. The four ways the ruku is made have none: they are set in under it. */
private fun Check.sign(): Sign? = when (this) {
    Check.TAKBIR -> Sign.TAKBIR
    Check.QIYAM -> Sign.QIYAM
    Check.RUKU, Check.PAUSE -> Sign.RUKU
    Check.RISE -> Sign.ITIDAL
    Check.SUJUD_1, Check.SUJUD_2 -> Sign.SUJUD
    Check.SIT -> Sign.JALSA
    Check.TASHAHHUD_1, Check.TASHAHHUD_2 -> Sign.TASHAHHUD
    Check.SALAM -> Sign.SALAM
    Check.BACK, Check.KNEES, Check.HEAD, Check.HANDS -> null
}

/**
 * One part of the prayer: its pictogram, its name over what was found, and rukn or sunnah
 * at the line's end, where the tags stand under one another and can be run down by eye.
 * Something to note has its pictogram on an amber plate and its finding set heavier.
 */
@Composable
private fun Line(note: Note, more: String? = null) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val ink = MaterialTheme.colorScheme.onBackground
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val sign = note.check.sign()
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            when {
                sign != null -> PartIcon(
                    sign,
                    if (note.fault) tones.onSignal else ink,
                    Modifier.fillMaxSize().then(if (note.fault) Modifier.background(tones.signal, MaterialTheme.shapes.small) else Modifier).padding(5.dp),
                )
                note.fault -> Canvas(Modifier.size(10.dp)) { drawRect(tones.signal) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(Words.check(note.check)), style = MaterialTheme.typography.bodySmall, color = quiet)
            Text(
                Words.note(context, note),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (note.fault) FontWeight.SemiBold else FontWeight.Normal,
                color = ink,
            )
            if (more != null) Text(more, style = MaterialTheme.typography.bodyMedium, color = quiet)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.padding(top = 2.dp)) { RankTag(note.check.rank) }
    }
}

/**
 * Rukn or sunnah. The two are told apart by form, not colour, which is kept for what is
 * to be noted: a rukn is a solid tag, a sunnah an outlined one.
 */
@Composable
private fun RankTag(rank: Rank) {
    val ink = MaterialTheme.colorScheme.onBackground
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(3.dp)
    val solid = rank == Rank.RUKN
    Text(
        stringResource(Words.rank(rank)),
        style = MaterialTheme.typography.labelSmall,
        color = if (solid) MaterialTheme.colorScheme.background else quiet,
        modifier = (if (solid) Modifier.background(ink, shape) else Modifier.border(1.dp, quiet, shape)).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}
