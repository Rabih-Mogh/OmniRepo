package app.fajralarm.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.DayStrip
import app.fajralarm.core.StripRows
import app.fajralarm.core.StripShape
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.YearBand
import app.fajralarm.core.YearDay
import app.fajralarm.core.YearSpan
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** The years the Gregorian calendar can be stepped through, about as far as the Hijri one goes. */
private val GREGORIAN_YEARS = 1900..2150

private val ROW = 1.2.dp
private val CHART_LABELS = 22.dp
private val CHART_BOTTOM = 6.dp
private val AXIS_ICON = 14.dp
private val AXIS_ICON_GAP = 2.dp
private val LENS = 22.dp
private val LENS_BAND = 7.dp

/** The five prayers, in the order of the day: what the card under the chart lists. */
private val PRAYERS = listOf(PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA)

/**
 * The chart's own colours: one green from its lightest at Dhuhr to its darkest at Isha, so
 * that day and night can be told apart without a key, and the rose of the voluntary
 * prayers' icons for Duha and the last third of the night. [line] is what the last third
 * is drawn in where it is a line inside the night, [onNight] a moment's mark over the
 * night's ribbons and [onDay] one over the morning.
 */
private class YearColors(
    val fajr: Color, val dhuhr: Color, val asr: Color, val maghrib: Color, val isha: Color, val dot: Color,
    val duha: Color, val lastThird: Color, val line: Color, val onNight: Color, val onDay: Color,
) {
    fun of(prayer: PrayerTime): Color = when (prayer) {
        PrayerTime.FAJR -> fajr
        PrayerTime.DHUHR -> dhuhr
        PrayerTime.ASR -> asr
        PrayerTime.MAGHRIB -> maghrib
        PrayerTime.DUHA -> duha
        PrayerTime.LAST_THIRD -> lastThird
        else -> isha
    }
}

private val YearLight = YearColors(
    fajr = Color(0xFF4FAF92), dhuhr = Color(0xFFC4E8DA), asr = Color(0xFF86CDB4),
    maghrib = Color(0xFF22906F), isha = Color(0xFF0B4D3C), dot = Color(0xFFA9B6B0),
    duha = Color(0xFFF2D3DD), lastThird = Color(0xFF7A4160), line = Color(0xFFE9A6C0),
    onNight = Color(0xFFF4FAF7), onDay = Color(0xFF08261D),
)
private val YearDark = YearColors(
    fajr = Color(0xFF2B8F70), dhuhr = Color(0xFFA6EBD2), asr = Color(0xFF5FD3AC),
    maghrib = Color(0xFF2FA37F), isha = Color(0xFF123F32), dot = Color(0xFF55615C),
    duha = Color(0xFFE9B9C9), lastThird = Color(0xFF6B3A55), line = Color(0xFFE9A6C0),
    onNight = Color(0xFFE6F2EC), onDay = Color(0xFFE6F2EC),
)

/** How much paler the part of Asr's or Isha's time after the point the settings count down to is. */
private const val AFTER_CHOSEN = 0.45f

/**
 * The day's strip over a whole year: a row for each day and a ribbon for each time that is
 * on the strip, on the clock from midnight to midnight with the hours ruled down it, so
 * that the way the times move through the seasons can be seen at once and a length read
 * off at any date. The year is the Gregorian one or the Hijri one, whose months slide
 * through the seasons from year to year. Today is the strip itself, set into its row on
 * the same hours; a tap on a day, or a hold and a drag, picks it, and the card under the
 * chart has its times. Today goes back to today from any day or year, and a day can be
 * chosen by its date.
 */
@Composable
internal fun YearPage(settings: AlarmSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val now = remember { ZonedDateTime.now(zone) }
    val today = now.toLocalDate()
    val adjust = settings.hijriAdjustDays
    val params = settings.calcParams()

    var hijri by rememberSaveable { mutableStateOf(false) }
    var gregorianYear by rememberSaveable { mutableIntStateOf(today.year) }
    var hijriYear by rememberSaveable { mutableIntStateOf(YearBand.hijriYearOf(today, adjust)) }
    var pickedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    // Counted up each time a day is gone to by its date, so the chart brings it into view.
    var seek by remember { mutableIntStateOf(0) }

    fun spanOf(inHijri: Boolean, year: Int) = if (inHijri) YearBand.hijri(year, adjust) else YearBand.gregorian(year)
    val span = remember(hijri, gregorianYear, hijriYear, adjust) { spanOf(hijri, if (hijri) hijriYear else gregorianYear) }
    val picked = LocalDate.ofEpochDay(pickedDay).takeIf { it in span } ?: span.start

    /** Shows another year or the other calendar. The day picked stays if it is in it, then today, then the same day of the year. */
    fun show(inHijri: Boolean, year: Int) {
        val to = spanOf(inHijri, year)
        pickedDay = when {
            picked in to -> picked
            today in to -> today
            else -> to.start.plusDays(min(span.indexOf(picked), to.days - 1).toLong())
        }.toEpochDay()
        hijri = inHijri
        if (inHijri) hijriYear = year else gregorianYear = year
    }

    /** Goes to [date]: the year it is in by the calendar showing, with it picked and brought into view. */
    fun goTo(date: LocalDate) {
        if (hijri) hijriYear = YearBand.hijriYearOf(date, adjust) else gregorianYear = date.year
        pickedDay = date.toEpochDay()
        seek++
    }

    PageTitle(stringResource(R.string.year_title), onBack)
    if (params == null) {
        Text(stringResource(R.string.location_none), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 8.dp))
        return
    }
    Text(
        settings.locationName(context) + " · " + stringResource(settings.method.label),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp),
    )

    CalendarSwitch(hijri) { show(it, if (it) hijriYear else gregorianYear) }
    val years = if (hijri) YearBand.HIJRI_YEARS else GREGORIAN_YEARS
    YearStepper(
        year = "%d".format(Locale.getDefault(), span.year),
        onPrevious = { show(hijri, span.year - 1) }.takeIf { span.year > years.first },
        onNext = { show(hijri, span.year + 1) }.takeIf { span.year < years.last },
        onToday = { goTo(today) }.takeIf { picked != today },
        onChooseDate = { choosing = true },
    )

    val rows = remember(span, params, zone) { YearBand.days(span, zone, params) }
    val months = if (hijri) {
        stringArrayResource(R.array.hijri_months).toList()
    } else {
        remember { Month.values().map { it.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()) } }
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        YearChart(
            span, rows, months,
            today = today.takeIf { it in span },
            nowMinutes = now.toLocalTime().toSecondOfDay() / 60f,
            picked = picked,
            seek = seek,
            shown = settings.stripTimes,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        ) { pickedDay = it.toEpochDay() }
    }

    val row = rows[span.indexOf(picked)]
    // Isha's time runs to the Fajr after it, which is the next row's, or the next year's first.
    val nextFajr = remember(picked, params, zone) {
        (rows.getOrNull(span.indexOf(picked) + 1)?.takeIf { it.date == picked.plusDays(1) } ?: YearBand.day(picked.plusDays(1), zone, params))?.fajr
    }
    DayCard(picked, picked == today, row, nextFajr, hijri, adjust)
    if (choosing) {
        DateDialog(
            hijri, adjust, picked, today, months,
            onPick = {
                choosing = false
                goTo(it)
            },
            onDismiss = { choosing = false },
        )
    }
    Text(
        stringResource(R.string.year_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

/** The two calendars side by side; the one showing is raised. */
@Composable
private fun CalendarSwitch(hijri: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp),
    ) {
        listOf(false to R.string.calendar_gregorian, true to R.string.calendar_hijri).forEach { (value, label) ->
            val on = value == hijri
            Box(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onChange(value) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The year showing, between a step back and a step on; a step that would leave the calendar
 * isn't there. Before it is the way to a day by its date, and after it the way back to
 * today, which is there to take when another day is picked.
 */
@Composable
private fun YearStepper(year: String, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, onToday: (() -> Unit)?, onChooseDate: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onChooseDate) {
            Icon(Icons.Rounded.DateRange, contentDescription = stringResource(R.string.year_pick_date))
        }
        StepRow(year, R.string.year_previous, R.string.year_next, onPrevious, onNext, Modifier.weight(1f))
        TextButton(onClick = { onToday?.invoke() }, enabled = onToday != null) { Text(stringResource(R.string.today)) }
    }
}

/** [text] between a step back and a step on, each there only where there is somewhere to step to. */
@Composable
private fun StepRow(text: String, previous: Int, next: Int, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onPrevious?.invoke() }, enabled = onPrevious != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(previous))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
        IconButton(onClick = { onNext?.invoke() }, enabled = onNext != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(next))
        }
    }
}

/**
 * A day chosen by its date, in the calendar the page is showing: a year and a month to step
 * through, and the month's days under the days of the week. The day picked is filled and
 * today is ringed; a tap on a day goes to it.
 */
@Composable
private fun DateDialog(
    hijri: Boolean,
    adjustDays: Int,
    picked: LocalDate,
    today: LocalDate,
    hijriMonths: List<String>,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = Locale.getDefault()
    val years = if (hijri) YearBand.HIJRI_YEARS else GREGORIAN_YEARS
    fun spanOf(year: Int) = if (hijri) YearBand.hijri(year, adjustDays) else YearBand.gregorian(year)
    var year by rememberSaveable { mutableIntStateOf(if (hijri) YearBand.hijriYearOf(picked, adjustDays) else picked.year) }
    var month by rememberSaveable { mutableIntStateOf(spanOf(year).months.last { !it.start.isAfter(picked) }.number) }
    val span = remember(hijri, year, adjustDays) { spanOf(year) }
    val start = span.months[month - 1].start
    val length = ChronoUnit.DAYS.between(start, span.months.getOrNull(month)?.start ?: span.end.plusDays(1)).toInt()
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val lead = (start.dayOfWeek.value - firstDay.value + 7) % 7
    val monthName = if (hijri) {
        hijriMonths.getOrNull(month - 1).orEmpty()
    } else {
        Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, locale)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 16.dp)) {
                Text(
                    stringResource(R.string.year_pick_date),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 4.dp),
                )
                StepRow(
                    "%d".format(locale, year), R.string.year_previous, R.string.year_next,
                    onPrevious = { year -= 1 }.takeIf { year > years.first },
                    onNext = { year += 1 }.takeIf { year < years.last },
                )
                StepRow(
                    monthName, R.string.month_previous, R.string.month_next,
                    onPrevious = {
                        if (month > 1) {
                            month -= 1
                        } else {
                            year -= 1
                            month = 12
                        }
                    }.takeIf { month > 1 || year > years.first },
                    onNext = {
                        if (month < 12) {
                            month += 1
                        } else {
                            year += 1
                            month = 1
                        }
                    }.takeIf { month < 12 || year < years.last },
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    repeat(7) {
                        Text(
                            firstDay.plus(it.toLong()).getDisplayName(TextStyle.NARROW, locale),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                        )
                    }
                }
                repeat((lead + length + 6) / 7) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { cell ->
                            val day = week * 7 + cell - lead
                            if (day !in 0 until length) {
                                Spacer(Modifier.weight(1f))
                                return@repeat
                            }
                            val date = start.plusDays(day.toLong())
                            val on = date == picked
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            on -> Modifier.background(MaterialTheme.colorScheme.primary)
                                            date == today -> Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            else -> Modifier
                                        },
                                    )
                                    .clickable(role = Role.Button) { onPick(date) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "%d".format(locale, day + 1),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onPick(today) }) { Text(stringResource(R.string.today)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
}

/**
 * The chart: the clock across the top, named every three hours and ruled down every row,
 * the months down the side, and a row for each day of [span] with the times in [shown] on
 * it. Over the clock each time's icon stands where its ribbon starts as the year begins,
 * in a second row where it would touch another. [today] and the day [picked] are each set
 * into their row as the day's strip, on the chart's own hours. A new [seek] brings the
 * picked day into view. In Arabic the clock runs from the right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun YearChart(
    span: YearSpan,
    rows: List<YearDay?>,
    months: List<String>,
    today: LocalDate?,
    nowMinutes: Float,
    picked: LocalDate,
    seek: Int,
    shown: Set<PrayerTime>,
    modifier: Modifier = Modifier,
    onPick: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scheme = MaterialTheme.colorScheme
    val colors = if (scheme.background.luminance() < 0.5f) YearDark else YearLight
    val measurer = rememberTextMeasurer()
    val small = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
    val locale = Locale.getDefault()

    // Each day as its strip: what is left of the night at its start is the day before's, and Isha runs to the day after's Fajr.
    val strips = remember(rows, shown) {
        rows.mapIndexed { i, row -> row?.let { DayStrip.of(it, rows.getOrNull(i - 1), rows.getOrNull(i + 1), shown) } }
    }
    // The icons over the clock: where each time on the strip starts on the first day that has times.
    val heads = remember(strips) {
        strips.firstOrNull { it != null }?.let { first ->
            first.pieces.filter { it.starts }.map { Triple(it.prayer, it.from, false) } + first.marks.map { Triple(it.prayer, it.at, true) }
        }.orEmpty()
    }
    val icons = heads.map { painterResource(it.first.icon) }

    // The months' names, on two lines where one is too long, and the labels of the two days set into the chart.
    val monthLabels = remember(months, small, density) {
        val widest = with(density) { 66.dp.roundToPx() }
        months.map {
            measurer.measure(it, small.copy(textAlign = TextAlign.End), softWrap = true, maxLines = 2, constraints = Constraints(maxWidth = widest))
        }
    }
    val pill = small.copy(fontWeight = FontWeight.SemiBold)
    val todayLabel = remember(pill) { measurer.measure(context.getString(R.string.today), pill) }
    val pickedLabel = remember(picked, span, months, pill) {
        val month = span.months.lastOrNull { !it.start.isAfter(picked) }
        val day = month?.let { (picked.toEpochDay() - it.start.toEpochDay()).toInt() + 1 } ?: picked.dayOfMonth
        measurer.measure(listOfNotNull("%d".format(locale, day), month?.let { months.getOrNull(it.number - 1) }).joinToString(" "), pill)
    }
    // The clock, every three hours: midnight and noon say which they are.
    val clock = remember(small) {
        val is24 = DateFormat.is24HourFormat(context)
        fun hour(hour: Int, named: Boolean): String = LocalTime.of(hour % 24, 0).format(
            DateTimeFormatter.ofPattern(if (is24) "H" else if (named) "h a" else "h", locale).withDecimalStyle(DecimalStyle.of(locale)),
        )
        (0..24 step 3).map { h ->
            val text = if (is24 && h == 24) "%d".format(locale, 24) else hour(h, named = h == 0 || h == 12)
            h to measurer.measure(text, small)
        }
    }
    val gutter = with(density) {
        max(monthLabels.maxOf { it.size.width }, max(todayLabel.size.width, pickedLabel.size.width) + 14.dp.roundToPx()) + 8.dp.roundToPx()
    }
    val description = stringResource(R.string.year_chart)
    val view = remember { BringIntoViewRequester() }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val overhangPx = with(density) { 4.dp.toPx() }
        val chartWidthPx = with(density) { maxWidth.toPx() } - gutter - overhangPx
        // Where the icons stand, from the start of the clock: a length's where it starts, a mark's over it.
        val headPlaces = remember(heads, chartWidthPx, density) {
            with(density) {
                val icon = AXIS_ICON.toPx()
                StripRows.place(
                    chartWidthPx, heads.map { (_, at, mark) -> chartWidthPx * at / DayStrip.DAY - if (mark) icon / 2 else 0f },
                    heads.map { icon }, heads.map { if (it.third) 1 else 0 }, rows = 2, gap = 1.dp.toPx(),
                )
            }
        }
        val headRows = max((headPlaces.maxOfOrNull { it?.row ?: -1 } ?: -1) + 1, 1)
        val chartTop = CHART_LABELS + (AXIS_ICON + AXIS_ICON_GAP) * headRows
        LaunchedEffect(seek) {
            if (seek == 0) return@LaunchedEffect
            with(density) {
                val row = chartTop.toPx() + ROW.toPx() * (span.indexOf(picked) + 0.5f)
                view.bringIntoView(Rect(0f, row - 96.dp.toPx(), 1f, row + 96.dp.toPx()))
            }
        }

        fun dayAt(y: Float): LocalDate = with(density) {
            span.start.plusDays(floor((y - chartTop.toPx()) / ROW.toPx()).toLong().coerceIn(0, span.days - 1L))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(chartTop + ROW * span.days + CHART_BOTTOM)
                .bringIntoViewRequester(view)
                .semantics { contentDescription = description }
                .pointerInput(span, chartTop) { detectTapGestures { onPick(dayAt(it.y)) } }
                .pointerInput(span, chartTop) {
                    detectDragGesturesAfterLongPress(onDragStart = { onPick(dayAt(it.y)) }) { change, _ ->
                        change.consume()
                        onPick(dayAt(change.position.y))
                    }
                },
        ) {
            val overhang = overhangPx
            val chartWidth = size.width - gutter - overhang
            // On whole pixels, so that one row meets the next without a seam.
            val top = floor(chartTop.toPx())
            val rowPx = ROW.toPx()
            val foot = top + floor(span.days * rowPx)
            fun x(minutes: Float): Float = (gutter + chartWidth * minutes / DayStrip.DAY).let { if (rtl) size.width - it else it }
            fun rowTop(index: Int) = top + floor(index * rowPx)
            fun rowHeight(index: Int) = floor((index + 1) * rowPx) - floor(index * rowPx)

            /** A stretch of one row between two minutes of its day. */
            fun stretch(from: Float, to: Float, y: Float, height: Float, color: Color) {
                if (to <= from) return
                drawRect(color, Offset(min(x(from), x(to)), y), Size(abs(x(to) - x(from)), height))
            }
            /** The colour of a moment's mark: light over the night's ribbons, dark over the morning. */
            fun markColor(prayer: PrayerTime) =
                if (prayer == PrayerTime.SUNRISE || PrayerTime.ISHA !in shown) colors.onDay else colors.onNight

            // A row for each day: a ribbon for each time on the strip, the part after a point chosen inside it paler.
            // The morning, when no prayer's time is on, is dotted, as on the strip.
            val seam = 0.5.dp.toPx()
            val dot = 1.dp.toPx()
            strips.forEachIndexed { i, strip ->
                if (strip == null) return@forEachIndexed
                val y = rowTop(i)
                val height = rowHeight(i)
                strip.pieces.forEach { piece ->
                    val color = colors.of(piece.prayer)
                    // A little of the card shows between two ribbons that meet, but not where one is cut at midnight.
                    val from = piece.from + if (piece.starts) seam * DayStrip.DAY / chartWidth else 0f
                    val to = piece.to - if (piece.ends) seam * DayStrip.DAY / chartWidth else 0f
                    val chosen = piece.chosen?.coerceIn(from, to) ?: to
                    stretch(from, chosen, y, height, color)
                    stretch(chosen, to, y, height, color.copy(alpha = AFTER_CHOSEN))
                }
                strip.marks.forEach { stretch(it.at - 0.6.dp.toPx() * DayStrip.DAY / chartWidth, it.at + 0.6.dp.toPx() * DayStrip.DAY / chartWidth, y, height, markColor(it.prayer)) }
                val morning = strip.morning
                if (morning != null && i % 4 == 0) {
                    var minutes = morning.from + 22f
                    while (minutes < morning.to - 10f) {
                        drawRect(colors.dot, Offset(x(minutes) - dot / 2, y), Size(dot, dot))
                        minutes += 34f
                    }
                }
            }

            // The clock across the top, and each of its hours ruled down the year: heavier every six, so a
            // length can be read off at any date. Each name is over its hour, the last one kept inside the
            // chart; where two would touch, only every sixth hour has one.
            fun nameLeft(i: Int): Float {
                val (hour, label) = clock[i]
                val at = x(hour * 60f)
                return when {
                    i < clock.lastIndex -> at - label.size.width / 2f
                    rtl -> at
                    else -> at - label.size.width
                }
            }
            val crowded = (0 until clock.lastIndex).any { i ->
                val (a, b) = listOf(nameLeft(i), nameLeft(i + 1)).let { if (rtl) it[1] to it[0] else it[0] to it[1] }
                a + clock[if (rtl) i + 1 else i].second.size.width + 3.dp.toPx() > b
            }
            clock.forEachIndexed { i, (hour, label) ->
                val six = hour % 6 == 0
                val at = x(hour * 60f)
                if (hour in 1..23) {
                    val wide = if (six) 1.dp.toPx() else 0.75.dp.toPx()
                    // Dark, to be seen on the card where a row is empty, then light, to be seen on the ribbons.
                    drawRect(scheme.onSurface.copy(alpha = if (six) 0.14f else 0.08f), Offset(at - wide / 2, top - 3.dp.toPx()), Size(wide, foot - top + 3.dp.toPx()))
                    drawRect(scheme.surfaceContainer.copy(alpha = if (six) 0.5f else 0.28f), Offset(at - wide / 2, top), Size(wide, foot - top))
                }
                if (crowded && !six) return@forEachIndexed
                drawText(label, color = scheme.onSurfaceVariant, topLeft = Offset(nameLeft(i), top - label.size.height - 4.dp.toPx()))
            }

            // The two days set into the chart, and the months down the side, clear of them.
            val lensHalf = LENS.toPx() / 2
            fun centre(index: Int) = (rowTop(index) + rowHeight(index) / 2).coerceIn(top + lensHalf, top + span.days * rowPx - lensHalf)
            val pickedIndex = span.indexOf(picked)
            val todayIndex = today?.let(span::indexOf)
            val lenses = listOfNotNull(centre(pickedIndex), todayIndex?.takeIf { it != pickedIndex }?.let(::centre))
            span.months.forEachIndexed { m, month ->
                val first = span.indexOf(month.start)
                val last = (span.months.getOrNull(m + 1)?.start?.let(span::indexOf) ?: span.days) - 1
                if (first > 0) {
                    drawLine(scheme.surfaceContainer.copy(alpha = 0.55f), Offset(x(0f), rowTop(first)), Offset(x(1440f), rowTop(first)), 1.dp.toPx())
                }
                val label = monthLabels.getOrNull(month.number - 1) ?: return@forEachIndexed
                val height = label.size.height.toFloat()
                val from = rowTop(first)
                val to = rowTop(last) + rowHeight(last)
                // In the middle of its month, or at its foot or its head where a day set into the chart is in the way.
                val place = listOf((from + to - height) / 2, to - height, from).firstOrNull { y ->
                    lenses.none { abs(y + height / 2 - it) < lensHalf + height / 2 + 2.dp.toPx() }
                } ?: return@forEachIndexed
                val left = if (rtl) size.width - gutter + 8.dp.toPx() else gutter - 8.dp.toPx() - label.size.width
                drawText(label, color = scheme.onSurfaceVariant, topLeft = Offset(left, place))
            }

            /** A day set into the chart as the day's strip, on the chart's own hours, with its label beside it. */
            fun lens(index: Int, label: TextLayoutResult, strong: Boolean, mark: Float?) {
                val strip = strips[index]
                val cy = centre(index)
                val left = min(x(0f), x(1440f)) - overhang
                drawRoundRect(scheme.surfaceContainer, Offset(left, cy - lensHalf), Size(chartWidth + 2 * overhang, LENS.toPx()), CornerRadius(lensHalf))
                drawRoundRect(
                    if (strong) scheme.primary else scheme.outline,
                    Offset(left, cy - lensHalf), Size(chartWidth + 2 * overhang, LENS.toPx()), CornerRadius(lensHalf),
                    style = Stroke(if (strong) 1.6.dp.toPx() else 1.dp.toPx()),
                )
                if (strip != null) {
                    val band = LENS_BAND.toPx()
                    val gap = 1.dp.toPx()
                    val y = cy - band / 2
                    strip.pieces.forEach { piece ->
                        // In Arabic the start is at the right. An end that is the piece's own is round; one cut at midnight is square.
                        val leftOwn = if (rtl) piece.ends else piece.starts
                        val rightOwn = if (rtl) piece.starts else piece.ends
                        val a = min(x(piece.from), x(piece.to)) + if (leftOwn) gap else 0f
                        val b = max(max(x(piece.from), x(piece.to)) - if (rightOwn) gap else 0f, a + gap)
                        if (piece.shape == StripShape.INNER) {
                            // The last third of the night: a line inside the night.
                            val line = band * 0.34f
                            drawRoundRect(colors.line, Offset(a, cy - line / 2), Size(b - a, line), CornerRadius(line / 2))
                            return@forEach
                        }
                        val round = CornerRadius(band / 2)
                        val shape = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    a, y, b, y + band,
                                    topLeftCornerRadius = if (leftOwn) round else CornerRadius.Zero,
                                    topRightCornerRadius = if (rightOwn) round else CornerRadius.Zero,
                                    bottomRightCornerRadius = if (rightOwn) round else CornerRadius.Zero,
                                    bottomLeftCornerRadius = if (leftOwn) round else CornerRadius.Zero,
                                ),
                            )
                        }
                        val color = colors.of(piece.prayer)
                        clipPath(shape) {
                            val chosen = piece.chosen ?: piece.to
                            stretch(piece.from, chosen, y, band, color)
                            stretch(chosen, piece.to, y, band, color.copy(alpha = AFTER_CHOSEN))
                        }
                    }
                    strip.marks.forEach {
                        val half = 0.75.dp.toPx()
                        drawRect(scheme.onSurface, Offset(x(it.at) - half, y - 2.dp.toPx()), Size(half * 2, band + 4.dp.toPx()))
                    }
                    strip.morning?.let { morning ->
                        var minutes = morning.from + 16f
                        while (minutes < morning.to - 8f) {
                            drawCircle(colors.dot, dot, Offset(x(minutes), cy))
                            minutes += 22f
                        }
                    }
                }
                mark?.let {
                    val half = 1.5.dp.toPx()
                    val tall = 18.dp.toPx()
                    drawRoundRect(scheme.surfaceContainer, Offset(x(it) - half * 2, cy - tall / 2), Size(half * 4, tall), CornerRadius(half * 2))
                    drawRoundRect(scheme.onSurface, Offset(x(it) - half, cy - tall / 2 + 1.dp.toPx()), Size(half * 2, tall - 2.dp.toPx()), CornerRadius(half))
                }
                val pad = 7.dp.toPx()
                val width = label.size.width + 2 * pad
                val pillHeight = 16.dp.toPx()
                val pillLeft = if (rtl) size.width - width else 0f
                drawRoundRect(
                    if (strong) scheme.primary else scheme.surfaceContainerHigh,
                    Offset(pillLeft, cy - pillHeight / 2), Size(width, pillHeight), CornerRadius(pillHeight / 2),
                )
                drawText(
                    label, color = if (strong) scheme.onPrimary else scheme.onSurface,
                    topLeft = Offset(pillLeft + pad, cy - label.size.height / 2f),
                )
            }
            if (todayIndex != null && todayIndex != pickedIndex) lens(todayIndex, todayLabel, strong = false, mark = null)
            lens(
                pickedIndex, if (todayIndex == pickedIndex) todayLabel else pickedLabel, strong = true,
                mark = nowMinutes.takeIf { todayIndex == pickedIndex },
            )

            // The icons over the clock, each where its ribbon starts as the year begins: the voluntary prayers' in their rose.
            val icon = AXIS_ICON.toPx()
            val step = icon + AXIS_ICON_GAP.toPx()
            heads.forEachIndexed { i, (prayer) ->
                val place = headPlaces.getOrNull(i) ?: return@forEachIndexed
                val start = gutter + place.start
                val left = if (rtl) size.width - start - icon else start
                translate(left, (headRows - 1 - place.row) * step) {
                    with(icons[i]) {
                        draw(Size(icon, icon), alpha = 0.86f, colorFilter = ColorFilter.tint(if (prayer.nafl) scheme.tertiary else scheme.onSurface))
                    }
                }
            }
        }
    }
}

/**
 * The day picked: its date in the calendar showing and in the other, when each prayer's
 * time starts and how long it runs, how long the sun is up, and how long it is from Fajr
 * to Maghrib. A day the sun doesn't rise or set on has no times to show.
 */
@Composable
private fun DayCard(date: LocalDate, isToday: Boolean, row: YearDay?, nextFajr: Float?, hijri: Boolean, adjustDays: Int) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val gregorian = remember(date) {
        date.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale).withDecimalStyle(DecimalStyle.of(locale)))
    }
    val hijriText = hijriDate(context, date, adjustDays)
    val first = (if (hijri) hijriText else gregorian).let { if (isToday) stringResource(R.string.year_today, it) else it }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(first, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (hijri) gregorian else hijriText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (row == null) {
                Text(stringResource(R.string.summary_polar), style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            val ends = listOf(row.sunrise, row.asr, row.asrChosen ?: row.maghrib, row.isha, row.ishaChosen ?: (1440f + (nextFajr ?: row.fajr)))
            val starts = listOf(row.fajr, row.dhuhr, row.asr, row.maghrib, row.isha)
            Row(Modifier.fillMaxWidth()) {
                PRAYERS.forEachIndexed { i, prayer ->
                    // Read out as one thing: "Asr, 2:11, 2 h 23 min".
                    Column(
                        Modifier.weight(1f).semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // The name is under the icon, so nothing is said by a picture alone.
                        Icon(painterResource(prayer.icon), contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(prayer.label),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Text(stripClock(context, starts[i]), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 3.dp))
                        Text(
                            length(context, ends[i] - starts[i]),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            // What the two lines of figures are. In a line of its own, not as names before the two
            // lines, which would take the width the five columns need for a night of eleven hours.
            Text(
                stringResource(R.string.year_legend),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    figure(R.string.year_daylight, length(context, row.sunset - row.sunrise)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    figure(R.string.year_fast, length(context, row.maghrib - row.fajr)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A sentence with a length of time in it, the length standing out from the words around it. */
@Composable
private fun figure(sentence: Int, value: String): AnnotatedString {
    val text = stringResource(sentence, value)
    val at = text.indexOf(value)
    val strong = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    return buildAnnotatedString {
        append(text)
        if (at >= 0) addStyle(strong, at, at + value.length)
    }
}

private fun length(context: android.content.Context, minutes: Float): String =
    Duration.ofMinutes(minutes.toLong().coerceAtLeast(0)).describe(context)
