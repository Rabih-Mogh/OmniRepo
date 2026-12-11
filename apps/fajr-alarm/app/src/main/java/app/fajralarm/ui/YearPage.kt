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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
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
private val CHART_TOP = 38.dp
private val CHART_BOTTOM = 6.dp
private val AXIS_ICON = 14.dp
private val LENS = 22.dp
private val LENS_BAND = 7.dp
private val LENS_ICON = 12.dp
private val LENS_CHIP = 8.dp

/** What an icon is drawn in on one of the chart's lighter greens. */
private val INK = Color(0xFF08261D)

/** The five prayers of the band, in the order of the day. */
private val PRAYERS = listOf(PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA)

/**
 * The chart's own colours: one green from its lightest at Dhuhr to its darkest at Isha, so
 * that day and night can be told apart without a key.
 */
private class YearColors(val fajr: Color, val dhuhr: Color, val asr: Color, val maghrib: Color, val isha: Color, val dot: Color) {
    fun of(prayer: PrayerTime): Color = when (prayer) {
        PrayerTime.FAJR -> fajr
        PrayerTime.DHUHR -> dhuhr
        PrayerTime.ASR -> asr
        PrayerTime.MAGHRIB -> maghrib
        else -> isha
    }
}

private val YearLight = YearColors(
    fajr = Color(0xFF4FAF92), dhuhr = Color(0xFFC4E8DA), asr = Color(0xFF86CDB4),
    maghrib = Color(0xFF22906F), isha = Color(0xFF0B4D3C), dot = Color(0xFFA9B6B0),
)
private val YearDark = YearColors(
    fajr = Color(0xFF2B8F70), dhuhr = Color(0xFFA6EBD2), asr = Color(0xFF5FD3AC),
    maghrib = Color(0xFF2FA37F), isha = Color(0xFF123F32), dot = Color(0xFF55615C),
)

/**
 * The middle of each prayer's stretch on [row]'s clock, in the order of [PRAYERS]. Isha's
 * is the evening's, or the night's before Fajr where the evening has little of it.
 */
private fun middles(row: YearDay): List<Float> = listOf(
    (row.fajr + row.sunrise) / 2,
    (row.dhuhr + row.asr) / 2,
    (row.asr + row.maghrib) / 2,
    (row.maghrib + min(row.isha, 1440f)) / 2,
    if (1440f - row.isha >= 60f) (row.isha + 1440f) / 2 else row.fajr / 2,
)

/** How much paler the part of Asr's or Isha's time after the point the settings count down to is. */
private const val AFTER_CHOSEN = 0.45f

/**
 * The day's band over a whole year: a row for each day and a ribbon for each prayer's time,
 * on the clock from midnight to midnight, so that the way the times move through the
 * seasons can be seen at once. The year is the Gregorian one or the Hijri one, whose months
 * slide through the seasons from year to year. Today is the band itself, set into its row;
 * a tap on a day, or a hold and a drag, picks it, and the card under the chart has its times.
 * Today goes back to today from any day or year, and a day can be chosen by its date.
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
 * The chart: the clock across the top with each prayer's icon over the middle of its
 * ribbon where the year begins, the months down the side, and a row for each day of
 * [span]. [today] and the day [picked] are each set into their row as the app's band, and
 * the picked day has the icons again over it, each over the middle of its stretch. A new
 * [seek] brings the picked day into view. In Arabic the clock runs from the right.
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
    val icons = PRAYERS.map { painterResource(it.icon) }
    val locale = Locale.getDefault()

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
    // The clock: midnight, six, noon, six, midnight.
    val clock = remember(small) {
        val is24 = DateFormat.is24HourFormat(context)
        fun hour(hour: Int, named: Boolean): String = LocalTime.of(hour % 24, 0).format(
            DateTimeFormatter.ofPattern(if (is24) "H" else if (named) "h a" else "h", locale).withDecimalStyle(DecimalStyle.of(locale)),
        )
        listOf(0, 6, 12, 18, 24).map { h ->
            val text = if (is24 && h == 24) "%d".format(locale, 24) else hour(h, named = h == 0 || h == 12)
            h * 60f to measurer.measure(text, small)
        }
    }
    val gutter = with(density) {
        max(monthLabels.maxOf { it.size.width }, max(todayLabel.size.width, pickedLabel.size.width) + 14.dp.roundToPx()) + 8.dp.roundToPx()
    }
    val description = stringResource(R.string.year_chart)
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(seek) {
        if (seek == 0) return@LaunchedEffect
        with(density) {
            val row = CHART_TOP.toPx() + ROW.toPx() * (span.indexOf(picked) + 0.5f)
            view.bringIntoView(Rect(0f, row - 96.dp.toPx(), 1f, row + 96.dp.toPx()))
        }
    }

    fun dayAt(y: Float): LocalDate = with(density) {
        span.start.plusDays(floor((y - CHART_TOP.toPx()) / ROW.toPx()).toLong().coerceIn(0, span.days - 1L))
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(CHART_TOP + ROW * span.days + CHART_BOTTOM)
            .bringIntoViewRequester(view)
            .semantics { contentDescription = description }
            .pointerInput(span) { detectTapGestures { onPick(dayAt(it.y)) } }
            .pointerInput(span) {
                detectDragGesturesAfterLongPress(onDragStart = { onPick(dayAt(it.y)) }) { change, _ ->
                    change.consume()
                    onPick(dayAt(change.position.y))
                }
            },
    ) {
        val overhang = 4.dp.toPx()
        val chartWidth = size.width - gutter - overhang
        // On whole pixels, so that one row meets the next without a seam.
        val top = floor(CHART_TOP.toPx())
        val rowPx = ROW.toPx()
        fun x(minutes: Float): Float = (gutter + chartWidth * minutes / 1440f).let { if (rtl) size.width - it else it }
        fun rowTop(index: Int) = top + floor(index * rowPx)
        fun rowHeight(index: Int) = floor((index + 1) * rowPx) - floor(index * rowPx)

        /** A stretch of one row between two times of its day; one that runs past midnight comes back in at the start. */
        fun stretch(from: Float, to: Float, y: Float, height: Float, color: Color, inset: Float, round: Float = 0f) {
            if (to <= from) return
            if (from >= 1440f) return stretch(from - 1440f, to - 1440f, y, height, color, inset, round)
            if (to > 1440f) {
                stretch(from, 1440f, y, height, color, inset, round)
                return stretch(0f, to - 1440f, y, height, color, inset, round)
            }
            val left = min(x(from), x(to)) + inset
            val width = abs(x(to) - x(from)) - 2 * inset
            if (width <= 0f) return
            if (round > 0f) {
                drawRoundRect(color, Offset(left, y), Size(max(width, round), height), CornerRadius(round))
            } else {
                drawRect(color, Offset(left, y), Size(width, height))
            }
        }

        /** One day as its stretches: the night before Fajr, the five prayers, and Isha to midnight. */
        fun day(row: YearDay, y: Float, height: Float, inset: Float, round: Float = 0f, edge: Float = 0f) {
            val after = AFTER_CHOSEN
            // The night until Fajr is Isha's time still, less solid after the point chosen inside it.
            val chosenNight = row.ishaChosen?.let { it - 1440f }
            when {
                chosenNight == null -> stretch(edge, row.fajr, y, height, colors.isha, inset, round)
                chosenNight <= edge -> stretch(edge, row.fajr, y, height, colors.isha.copy(alpha = after), inset, round)
                else -> {
                    stretch(edge, min(chosenNight, row.fajr), y, height, colors.isha, inset, round)
                    stretch(chosenNight, row.fajr, y, height, colors.isha.copy(alpha = after), inset, round)
                }
            }
            stretch(row.fajr, row.sunrise, y, height, colors.fajr, inset, round)
            stretch(row.dhuhr, row.asr, y, height, colors.dhuhr, inset, round)
            stretch(row.asr, row.asrChosen ?: row.maghrib, y, height, colors.asr, inset, round)
            row.asrChosen?.let { stretch(it, row.maghrib, y, height, colors.asr.copy(alpha = after), inset, round) }
            stretch(row.maghrib, row.isha, y, height, colors.maghrib, inset, round)
            val evening = row.ishaChosen?.takeIf { it < 1440f - edge }
            stretch(row.isha, evening ?: (1440f - edge), y, height, colors.isha, inset, round)
            evening?.let { stretch(it, 1440f - edge, y, height, colors.isha.copy(alpha = after), inset, round) }
        }

        // The clock across the top.
        clock.forEachIndexed { i, (minutes, label) ->
            val at = x(minutes)
            val left = when {
                (i == 0) != rtl && (i == 0 || i == clock.lastIndex) -> at
                i == 0 || i == clock.lastIndex -> at - label.size.width
                else -> at - label.size.width / 2f
            }
            drawText(label, color = scheme.onSurfaceVariant, topLeft = Offset(left, top - label.size.height - 3.dp.toPx()))
        }

        // A row for each day. The morning, when no prayer's time is on, is dotted, as on the band.
        val gap = 0.5.dp.toPx()
        val dot = 1.dp.toPx()
        rows.forEachIndexed { i, row ->
            if (row == null) return@forEachIndexed
            day(row, rowTop(i), rowHeight(i), gap)
            if (i % 4 == 0) {
                var minutes = row.sunrise + 22f
                while (minutes < row.dhuhr - 10f) {
                    drawRect(colors.dot, Offset(x(minutes) - dot / 2, rowTop(i)), Size(dot, dot))
                    minutes += 34f
                }
            }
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

        /** A day set into the chart as the app's band, with its label beside it and, for the picked one, the icons over it. */
        fun lens(index: Int, label: TextLayoutResult, strong: Boolean, mark: Float?) {
            val row = rows[index]
            val cy = centre(index)
            val left = min(x(0f), x(1440f)) - overhang
            drawRoundRect(scheme.surfaceContainer, Offset(left, cy - lensHalf), Size(chartWidth + 2 * overhang, LENS.toPx()), CornerRadius(lensHalf))
            drawRoundRect(
                if (strong) scheme.primary else scheme.outline,
                Offset(left, cy - lensHalf), Size(chartWidth + 2 * overhang, LENS.toPx()), CornerRadius(lensHalf),
                style = Stroke(if (strong) 1.6.dp.toPx() else 1.dp.toPx()),
            )
            if (row != null) {
                val band = LENS_BAND.toPx()
                day(row, cy - band / 2, band, 1.dp.toPx(), round = band / 2, edge = 6f)
                var minutes = row.sunrise + 16f
                while (minutes < row.dhuhr - 8f) {
                    drawCircle(colors.dot, dot, Offset(x(minutes), cy))
                    minutes += 22f
                }
            }
            mark?.let {
                val half = 1.5.dp.toPx()
                val tall = 18.dp.toPx()
                drawRoundRect(scheme.surfaceContainer, Offset(x(it) - half * 2, cy - tall / 2), Size(half * 4, tall), CornerRadius(half * 2))
                drawRoundRect(scheme.onSurface, Offset(x(it) - half, cy - tall / 2 + 1.dp.toPx()), Size(half * 2, tall - 2.dp.toPx()), CornerRadius(half))
            }
            if (strong && row != null) {
                // Each icon over the middle of its stretch, on a spot of its ribbon's own green: over the day,
                // or under it where the day is at the head of the year and there is no chart over it.
                val icon = LENS_ICON.toPx()
                val chip = LENS_CHIP.toPx()
                val over = cy - lensHalf - 2.dp.toPx() - chip
                val at = if (over - chip >= top) over else cy + lensHalf + 2.dp.toPx() + chip
                middles(row).forEachIndexed { i, minutes ->
                    val fill = colors.of(PRAYERS[i])
                    drawCircle(fill, chip, Offset(x(minutes), at))
                    translate(x(minutes) - icon / 2, at - icon / 2) {
                        with(icons[i]) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(if (fill.luminance() > 0.25f) INK else Color.White)) }
                    }
                }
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

        // The prayers' icons over the clock, each over the middle of its ribbon where the year begins, moved along where two would touch.
        rows.firstOrNull { it != null }?.let { row ->
            val icon = AXIS_ICON.toPx()
            var edge: Float? = null
            middles(row).withIndex().sortedBy { it.value }.forEach { (i, minutes) ->
                val wanted = x(minutes) - icon / 2
                val left = edge?.let { if (rtl) min(wanted, it - icon - 1.dp.toPx()) else max(wanted, it + 1.dp.toPx()) } ?: wanted
                edge = if (rtl) left else left + icon
                translate(left, 0f) {
                    with(icons[i]) { draw(Size(icon, icon), alpha = 0.86f, colorFilter = ColorFilter.tint(scheme.onSurface)) }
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
                        Icon(
                            painterResource(prayer.icon),
                            contentDescription = stringResource(prayer.label),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(clock(context, starts[i]), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 3.dp))
                        Text(
                            length(context, ends[i] - starts[i]),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    stringResource(R.string.year_daylight, length(context, row.sunset - row.sunrise)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.year_fast, length(context, row.maghrib - row.fajr)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A time of the day given in minutes after midnight, as the clock shows it without AM or PM. */
private fun clock(context: android.content.Context, minutes: Float): String {
    val locale = Locale.getDefault()
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    return LocalTime.ofSecondOfDay((minutes.toLong().mod(1440L)) * 60)
        .format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
}

private fun length(context: android.content.Context, minutes: Float): String =
    Duration.ofMinutes(minutes.toLong().coerceAtLeast(0)).describe(context)
