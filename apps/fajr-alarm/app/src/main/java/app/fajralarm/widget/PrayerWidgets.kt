package app.fajralarm.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import app.fajralarm.R
import app.fajralarm.core.AlarmPlanner
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.DayStrip
import app.fajralarm.core.Moon
import app.fajralarm.core.PrayerMoment
import app.fajralarm.core.PrayerNow
import app.fajralarm.prayer.CurrentPrayerText
import app.fajralarm.prayer.PrayerTicker
import app.fajralarm.prayer.setCountdown
import app.fajralarm.ui.MainActivity
import app.fajralarm.ui.clockTime
import app.fajralarm.ui.hijriDate
import app.fajralarm.ui.icon
import app.fajralarm.ui.label
import app.fajralarm.ui.shortClockTime
import app.fajralarm.ui.shortLabel
import app.fajralarm.ui.shortLeft
import app.fajralarm.ui.stripClock
import app.fajralarm.ui.timeLeft
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/**
 * The home screen widget. The widget list has it once, "All times", starting four cells by
 * two as the table of every time of the day; made smaller it is the current prayer and its
 * countdown. It is drawn by [PrayerWidgets] from [PrayerTicker.refresh], which also keeps it
 * on the right prayer as the day goes on.
 */
class PrayerTimesWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = PrayerTicker.refresh(context)

    // Placed or resized. A home screen that doesn't choose between the sizes itself has to
    // be given the new one, and one that does may only now have said so.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        PrayerTicker.refresh(context)

    // The last widget is gone: the wake-ups may no longer be needed.
    override fun onDisabled(context: Context) = PrayerTicker.refresh(context)
}

/**
 * Draws the widget. There is one: from four cells by two it is the table of every time of
 * the day, "All times" ([timesViews]), and smaller than that the current prayer and its
 * countdown ([currentViews]). It shows more the bigger it is made: [SIZES] are sizes
 * where something is added, and what is added is decided from the size alone. The
 * colours come from the theme chosen in the settings.
 */
object PrayerWidgets {

    private const val REQ_OPEN = 23

    // From 220dp wide and 110dp tall the widget is "All times", the table of every time.
    private const val ALL_TIMES_WIDTH = 220f
    private const val ALL_TIMES_HEIGHT = 110f

    // "All times", by height: under 250dp the ten times sit in two columns, from
    // 250dp in one. 170dp adds a countdown to the next prayer where the current one ends
    // before it starts (Fajr, or an end chosen in the settings), 330dp the next alarm.
    // In one column each prayer has its start and its end: as "4:52 – 6:20", or from
    // 340dp wide with AM and PM, "4:52 AM – 6:20 AM".
    //
    // Under the dates is the day as a band, as "Current prayer" has it, but only where the
    // rows have room to spare, and it is given what they can spare: first room over and
    // under it, then the prayers' icons over it, then the clock times under it, then all
    // of it bigger. See TimesBand.
    //
    // By width: the Hijri date has its year from 280dp. The gold row has the time left
    // at its right, the size of the clock times. Where the widget is narrower than
    // ROOMY_* that takes the place of the row's clock time.
    //
    // The icons grow with the room a row has: see iconSize.
    private const val ROOMIER_ROWS_HEIGHT = 140f
    private const val NEXT_LINE_HEIGHT = 170f
    private const val ONE_COLUMN_HEIGHT = 250f
    private const val FOOTER_HEIGHT = 330f
    private const val YEAR_WIDTH = 280f
    private const val ROOMY_TWO_COLUMNS = 360f
    private const val ROOMY_ONE_COLUMN = 280f
    private const val FULL_RANGE_WIDTH = 340f
    // Smaller than "All times" it is "Current prayer": everything starts from one side. One cell holds the prayer's name,
    // the countdown and, from 56dp tall, a line of how much of what is counted has gone by;
    // from 72dp wide the prayer's icon too. From 110dp wide it has the day as a band: one
    // row high the name and the countdown side by side over it, and from 84dp tall the
    // name, the countdown and what it counts one under the other. From 100dp tall there is
    // a line under the band, the next prayer, and from 125dp the two dates. From 220dp wide
    // the next prayer is at the other end from the name, the two dates share the line under
    // the band. Two cells wide and from 290dp tall it has the table under its countdown, in
    // one column. (Drawn on its own, as a test may, it carries on past 110dp tall where it
    // is 220dp wide: the prayers' icons over the band from 125dp, then the table in two columns.)
    private const val CURRENT_BAND_WIDTH = 110f
    private const val CURRENT_CELL_LINE_HEIGHT = 56f
    private const val CURRENT_CELL_ICON_WIDTH = 72f
    private const val CURRENT_STACK_HEIGHT = 84f
    private const val CURRENT_NEXT_HEIGHT = 100f
    private const val CURRENT_DATE_HEIGHT = 125f
    private const val CURRENT_TABLE_HEIGHT = 190f
    private const val CURRENT_TABLE_WIDTH = 220f
    private const val CURRENT_ONE_COLUMN_HEIGHT = 290f
    private const val CURRENT_ONE_COLUMN_WIDTH = 160f
    // The Hijri date has its year where the two dates and it fit on one line.
    private const val CURRENT_YEAR_WIDTH = 300f
    // The sizes where the widget changes. Not every one: a home screen from Android 12 is
    // also given a drawing for the size the widget really has, so these are for while it is resized.
    internal val SIZES = listOf(
        SizeF(40f, 40f), SizeF(40f, CURRENT_CELL_LINE_HEIGHT),
        SizeF(CURRENT_BAND_WIDTH, 40f),
        SizeF(CURRENT_BAND_WIDTH, CURRENT_STACK_HEIGHT), SizeF(CURRENT_TABLE_WIDTH, CURRENT_STACK_HEIGHT),
        SizeF(CURRENT_BAND_WIDTH, CURRENT_NEXT_HEIGHT), SizeF(CURRENT_TABLE_WIDTH, CURRENT_NEXT_HEIGHT),
        SizeF(CURRENT_BAND_WIDTH, CURRENT_DATE_HEIGHT),
        SizeF(CURRENT_ONE_COLUMN_WIDTH, CURRENT_ONE_COLUMN_HEIGHT),
        SizeF(ALL_TIMES_WIDTH, ALL_TIMES_HEIGHT), SizeF(ROOMY_TWO_COLUMNS, ALL_TIMES_HEIGHT),
        SizeF(ALL_TIMES_WIDTH, NEXT_LINE_HEIGHT),
        SizeF(ALL_TIMES_WIDTH, ONE_COLUMN_HEIGHT),
        SizeF(ALL_TIMES_WIDTH, FOOTER_HEIGHT),
    )

    // What a widget is drawn as before the home screen has said how big it is: the size it starts at in the widget list.
    private val START = SizeF(250f, 110f)

    // A home screen can be given a drawing for each of 16 sizes at most. The sizes it says a widget
    // really has come first, so that the band is drawn as wide as it is shown; the rest are for while it is resized.
    private const val MOST_SIZES = 16
    private const val MOST_OWN_SIZES = 4

    /** Whether a widget is on a home screen. */
    fun anyPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return manager.getAppWidgetIds(provider(context)).isNotEmpty()
    }

    /** Whether a Current prayer widget of this size has the table of the day's times. */
    private fun currentHasTable(size: SizeF): Boolean =
        (size.height >= CURRENT_ONE_COLUMN_HEIGHT && size.width >= CURRENT_ONE_COLUMN_WIDTH) ||
            (size.height >= CURRENT_TABLE_HEIGHT && size.width >= CURRENT_TABLE_WIDTH)

    /** Whether a widget of this size is "All times", the table of every time of the day. */
    internal fun hasAllTimes(size: SizeF): Boolean = size.width >= ALL_TIMES_WIDTH && size.height >= ALL_TIMES_HEIGHT

    /**
     * Whether a widget of this size has the day's band, or in one cell the line that stands for it.
     * "All times" has it where its table, of [rows] times, has room to spare.
     */
    internal fun showsBand(size: SizeF, rows: Int): Boolean =
        if (hasAllTimes(size)) timesHasBand(size, rows) else size.width >= CURRENT_BAND_WIDTH || size.height >= CURRENT_CELL_LINE_HEIGHT

    /**
     * How the day's band of "All times" is set out, in dp, from the least room to the most:
     * the room [over] it, the prayers' icons ([icon] high, none at 0) and the [gap] under
     * them, the [band] itself, the clock times under it ([time] high, none at 0), and the
     * room [under] that. Each is for a table whose rows would still be [row] high with it
     * over them: the rows don't need more than that, so what they can spare goes to the band
     * before they grow themselves. The roomier ways ask for rows that still hold their
     * biggest icons.
     */
    internal enum class TimesBand(
        val over: Int, val icon: Int, val gap: Int, val band: Int, val time: Int, val under: Int, val row: Float,
    ) {
        /** The band alone, with room over and under it. */
        BAR(over = 4, icon = 0, gap = 0, band = 10, time = 0, under = 4, row = 17f),

        /** The prayers' icons over it, each where its time starts. */
        ICONS(over = 3, icon = 12, gap = 1, band = 8, time = 0, under = 3, row = 17f),

        /** And the clock times under it, each where it is on the band. */
        TIMES(over = 4, icon = 12, gap = 2, band = 8, time = 11, under = 3, row = 18f),

        /** The same with more room. */
        TIMES_ROOMY(over = 5, icon = 14, gap = 3, band = 10, time = 12, under = 5, row = 21.5f),

        /** The same again. */
        TIMES_LARGE(over = 7, icon = 16, gap = 3, band = 12, time = 13, under = 7, row = 23.5f),

        /** And the tallest widgets' way. */
        TIMES_LARGEST(over = 8, icon = 20, gap = 4, band = 14, time = 15, under = 9, row = 27f);

        /** The height it takes from the rows. */
        val room: Int get() = over + icon + gap + band + time + under
    }

    /**
     * How "All times" at this size has the day's band under its dates, or null where it has
     * none: the roomiest way that leaves every row of a table of [rows] times as high as that
     * way asks, with the wait for the next prayer between two rows. It goes by the size and
     * the times listed alone, so the band doesn't come and go, or change, through the day.
     */
    internal fun timesBand(size: SizeF, rows: Int): TimesBand? {
        val oneColumn = size.height >= ONE_COLUMN_HEIGHT
        val perColumn = (if (oneColumn) rows else (rows + 1) / 2).coerceAtLeast(1)
        val left = size.height - TIMES_TAKEN - WAIT_BAND - (if (size.height >= FOOTER_HEIGHT) TIMES_FOOTER else 0f)
        return TimesBand.values().lastOrNull { (left - it.room) / perColumn >= it.row }
    }

    /** Whether "All times" at this size has the day's band. */
    internal fun timesHasBand(size: SizeF, rows: Int): Boolean = timesBand(size, rows) != null

    /**
     * Whether a widget that shows the band, or the line of one cell, is on a home screen.
     * The mark on the band is where the day had got to when it was drawn, so such a widget
     * is drawn again every so often, which one at a size without the band doesn't need.
     */
    fun bandPlaced(context: Context, settings: AlarmSettings): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        val rows = settings.widgetTimes.size
        fun showsBand(size: SizeF) = showsBand(size, rows)
        return manager.getAppWidgetIds(provider(context)).any { id ->
            val options = manager.getAppWidgetOptions(id)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && choosesSize(options)) {
                listedSizes(options).any(::showsBand)
            } else {
                sizeOf(context, options)?.let(::showsBand) == true
            }
        }
    }

    /** Redraws every placed widget for [state]; null means there is no location to go by. */
    fun update(context: Context, state: PrayerNow?, settings: AlarmSettings) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        draw(context, manager, provider(context), START) { views(context, state, settings, it) }
    }

    /**
     * The widget as it is drawn at [size], in dp: the table of every time of the day where
     * there is room for it, and where there isn't, the current prayer and its countdown.
     */
    internal fun views(context: Context, state: PrayerNow?, settings: AlarmSettings, size: SizeF): RemoteViews =
        if (hasAllTimes(size)) timesViews(context, state, settings, size) else currentViews(context, state, settings, size)

    private fun provider(context: Context) = ComponentName(context, PrayerTimesWidget::class.java)

    /**
     * Draws every placed widget of [provider]. A widget also has a drawing for each size
     * the home screen says it really has, for what is drawn to the width. One whose size
     * the home screen hasn't said is drawn at [start], the size it begins at.
     */
    private fun draw(
        context: Context,
        manager: AppWidgetManager,
        provider: ComponentName,
        start: SizeF,
        views: (SizeF) -> RemoteViews,
    ) {
        for (id in manager.getAppWidgetIds(provider)) {
            val options = manager.getAppWidgetOptions(id)
            val drawing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && choosesSize(options)) {
                // One drawing for each size: the home screen shows the biggest that fits,
                // and changes between them by itself while the widget is resized.
                RemoteViews(drawnSizes(options, SIZES).associateWith(views))
            } else {
                views(sizeOf(context, options) ?: start)
            }
            manager.updateAppWidget(id, drawing)
        }
    }

    /** The sizes a widget is given a drawing for: the ones the home screen lists for it first, then [sizes]. */
    internal fun drawnSizes(options: Bundle, sizes: List<SizeF>): List<SizeF> =
        (listedSizes(options).take(MOST_OWN_SIZES) + sizes).distinct().take(MOST_SIZES)

    /** The sizes, in dp, a home screen from Android 12 says a widget has: one for each way the phone is held. */
    @Suppress("DEPRECATION")
    private fun listedSizes(options: Bundle): List<SizeF> =
        options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
            .filter { it.width > 0 && it.height > 0 }

    /**
     * Whether the home screen picks among several drawings by the widget's size, as
     * those from Android 12 do: they say so by listing the sizes the widget can have.
     */
    internal fun choosesSize(options: Bundle): Boolean = options.containsKey(AppWidgetManager.OPTION_APPWIDGET_SIZES)

    /** The size, in dp, the home screen gave a widget; null where it doesn't say. */
    internal fun sizeOf(context: Context, options: Bundle): SizeF? {
        // The home screen reports the narrow and tall extremes of both orientations.
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val width = options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
        )
        val height = options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
        )
        return if (width > 0 && height > 0) SizeF(width.toFloat(), height.toFloat()) else null
    }

    /** The widget as "All times", as it is drawn at [size], in dp: from four cells by two. */
    internal fun timesViews(context: Context, state: PrayerNow?, settings: AlarmSettings, size: SizeF): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_times).apply {
            val palette = WidgetPalette.of(settings)
            val oneColumn = size.height >= ONE_COLUMN_HEIGHT
            val footer = size.height >= FOOTER_HEIGHT
            val density = context.resources.displayMetrics.density
            fun px(dp: Number) = (dp.toFloat() * density).toInt()
            // The day's band is only for a table whose rows have room to spare, and has what they can spare.
            val rows = state?.day?.moments()?.count { it.prayer in settings.widgetTimes } ?: 0
            val form = timesBand(size, rows)
            val day = state?.asOf?.takeIf { form != null }?.let { now ->
                settings.calcParams()?.let { DayStrip.at(now, it, settings.stripTimes) }?.let { it to now }
            }
            setOnClickPendingIntent(R.id.widget_root, openApp(context))
            background(context, palette)
            show(R.id.widget_band_box, day != null)
            paint(context, R.id.widget_headline, TEXT, palette.accent)
            for (id in listOf(R.id.widget_date, R.id.widget_next, R.id.widget_next_countdown, R.id.widget_footer)) {
                paint(context, id, TEXT, palette.muted)
            }
            // Only where it says something the gold row doesn't: the next prayer, when the current one ends before it starts.
            val nextLine = state?.currentEnds != null && state.currentEnds != state.next.at && size.height >= NEXT_LINE_HEIGHT
            show(R.id.widget_next_line, nextLine)
            show(R.id.widget_footer, state != null && footer)
            show(R.id.widget_moon, state != null)
            if (state == null) {
                setTextViewText(R.id.widget_headline, context.getString(R.string.widget_set_location))
                setTextViewText(R.id.widget_date, "")
                clearTable()
                return@apply
            }
            // The top line is tonight's moon and the two dates. The time left is in the table, so it isn't repeated here.
            moon(context, state, settings, palette.accent)
            setTextViewText(
                R.id.widget_headline,
                hijriDate(context, state.hijriDay, settings.hijriAdjustDays, withYear = size.width >= YEAR_WIDTH),
            )
            setTextViewText(R.id.widget_date, state.day.date.format(dayFormat()))
            // The day as a strip under the dates, as wide as the top line: midnight to midnight, the times
            // chosen for it in the colour of the text, and over them the prayer whose time is on in the
            // highlight colour. Where the rows can spare the room each time's icon is over where it
            // starts, in one row: one that would touch another is left out, since the table names them all.
            // The clock times are under it: each start, and what the countdown runs to.
            if (day != null && form != null) {
                val (span, now) = day
                val layers = BandMark.draw(
                    span, span.minutes(now),
                    widthPx = px(size.width - 2 * (TIMES_SIDE + TIMES_INSET)),
                    bandPx = px(form.band),
                    rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL,
                    on = state.current != null,
                    densityDpi = context.resources.displayMetrics.densityDpi,
                    icons = form.takeIf { it.icon > 0 }?.let {
                        BandMark.Icons(px(it.icon), px(it.gap), rows = 1) { prayer -> ContextCompat.getDrawable(context, prayer.icon) }
                    },
                    times = form.takeIf { it.time > 0 }?.let {
                        val until = state.currentEnds.takeIf { state.current != null } ?: state.next.at
                        BandMark.Times(
                            px(it.time), (it.time - 2) * density,
                            span.times(span.minutes(until)).map { time ->
                                BandMark.Time(
                                    stripClock(context, time.at), time.at / DayStrip.DAY,
                                    lit = !time.mark && time.starts != null && time.starts == state.current?.prayer,
                                    counted = time.counted, mark = time.mark,
                                )
                            },
                        )
                    },
                )
                setViewPadding(R.id.widget_band_box, px(TIMES_INSET), px(form.over), px(TIMES_INSET), px(form.under))
                setImageViewBitmap(R.id.widget_band, layers.plain)
                setImageViewBitmap(R.id.widget_band_on, layers.lit)
                paint(context, R.id.widget_band, TINT, palette.text)
                paint(context, R.id.widget_band_on, TINT, palette.accent)
            }
            setTextViewText(R.id.widget_next, context.getString(R.string.next_prayer_in, context.getString(state.next.label)))
            setCountdown(R.id.widget_next_countdown, state.next.at)
            if (footer) setTextViewText(R.id.widget_footer, footerText(context, settings))
            fillTable(
                context, state, settings, palette,
                oneColumn = oneColumn,
                times = when {
                    !oneColumn -> Times.START_SHORT
                    size.width >= FULL_RANGE_WIDTH -> Times.RANGE_FULL
                    else -> Times.RANGE
                },
                countdown = true,
                roomy = size.width >= if (oneColumn) ROOMY_ONE_COLUMN else ROOMY_TWO_COLUMNS,
                iconDp = iconSize(
                    size, oneColumn, rows,
                    // The edges and the top line, the day's band, then the lines that only some sizes
                    // have, and the wait between two rows while no listed prayer's time is on.
                    taken = TIMES_TAKEN + (if (day != null && form != null) form.room else 0) +
                        (if (nextLine) 16f else 0f) + (if (footer) TIMES_FOOTER else 0f) +
                        (if (marked(state, settings) == null) WAIT_BAND else 0f),
                ),
                // Two columns stay at the smaller size, or the framed time left would crowd the prayer's name.
                textSp = when {
                    footer -> 14f
                    oneColumn -> 13f
                    else -> 12f
                },
                narrow = !oneColumn && size.width < YEAR_WIDTH,
            )
        }

    /**
     * The widget as "Current prayer", as it is drawn at [size], in dp: smaller than "All times". The name is the prayer's
     * alone, with its icon before it; what the countdown under it counts is said in the
     * words the app's first page uses. The highlight colour is kept for a prayer whose time
     * is on: its icon and its stretch of the band. While the wait is for the next prayer
     * there is none.
     */
    internal fun currentViews(context: Context, state: PrayerNow?, settings: AlarmSettings, size: SizeF): RemoteViews {
        val cell = size.width < CURRENT_BAND_WIDTH
        // The height in lines of Latin text: the same lines of Arabic need more of it.
        val height = size.height / lineScale(context)
        val strip = !cell && height < CURRENT_STACK_HEIGHT
        val layout = when {
            cell -> R.layout.widget_current_cell
            strip -> R.layout.widget_current_strip
            else -> R.layout.widget_current
        }
        return RemoteViews(context.packageName, layout).apply {
            val palette = WidgetPalette.of(settings)
            val wide = size.width >= CURRENT_TABLE_WIDTH
            val oneColumn = height >= CURRENT_ONE_COLUMN_HEIGHT && size.width >= CURRENT_ONE_COLUMN_WIDTH
            val table = currentHasTable(SizeF(size.width, height))
            val stack = !cell && !strip
            val density = context.resources.displayMetrics.density
            fun px(dp: Number) = (dp.toFloat() * density).toInt()
            setOnClickPendingIntent(R.id.widget_root, openApp(context))
            background(context, palette)
            for (id in listOf(R.id.widget_headline, R.id.widget_countdown, R.id.widget_then_time)) paint(context, id, TEXT, palette.text)
            for (id in listOf(
                R.id.widget_caption, R.id.widget_next, R.id.widget_then_name, R.id.widget_date, R.id.widget_date_alone, R.id.widget_hijri,
            )) {
                paint(context, id, TEXT, palette.muted)
            }
            // One cell has no room to spare at its edges; a wide widget has more to give.
            val edge = when {
                cell -> CURRENT_CELL_EDGE
                wide -> CURRENT_WIDE_EDGE
                else -> CURRENT_EDGE
            }
            val over = if (strip) 3 else 5
            setViewPadding(R.id.widget_content, px(edge), px(over), px(edge), px(over))

            val day = state?.asOf?.let { now ->
                settings.calcParams()?.let { DayStrip.at(now, it, settings.stripTimes) }?.let { it to now }
            }
            val band = day != null && (!cell || size.height >= CURRENT_CELL_LINE_HEIGHT)
            // The line under the band: the next prayer, or in a wide widget, where that is at the other end, the two dates.
            val next = state != null && stack && !wide && !table && height >= CURRENT_NEXT_HEIGHT
            val dates = state != null && stack && height >= if (wide) CURRENT_NEXT_HEIGHT else CURRENT_DATE_HEIGHT
            show(R.id.widget_countdown, state != null)
            show(R.id.widget_icon, state != null && (!cell || size.width >= CURRENT_CELL_ICON_WIDTH))
            show(R.id.widget_caption, state != null)
            show(R.id.widget_then, state != null && wide)
            show(R.id.widget_band_box, band)
            show(R.id.widget_next, next)
            show(R.id.widget_date_alone, dates && !wide)
            show(R.id.widget_foot, dates)
            show(R.id.widget_date, wide)
            show(R.id.widget_table, state != null && table)
            setTextViewTextSize(
                R.id.widget_headline, TypedValue.COMPLEX_UNIT_SP,
                when {
                    cell -> 11f
                    wide && stack -> 14f
                    else -> 13f
                },
            )
            if (state == null) {
                setInt(R.id.widget_headline, "setMaxLines", if (stack) 3 else 2)
                setTextViewText(R.id.widget_headline, context.getString(R.string.widget_set_location))
                clearTable()
                return@apply
            }

            val text = CurrentPrayerText.of(context, state)
            val on = state.current
            val shown = on ?: state.next
            setInt(R.id.widget_headline, "setMaxLines", 1)
            setTextViewText(R.id.widget_headline, context.getString(shown.shortLabel))
            setImageViewResource(R.id.widget_icon, shown.prayer.icon)
            paint(context, R.id.widget_icon, TINT, if (on != null) palette.accent else palette.muted)
            // What the countdown counts: in one row there is room for a word or two of it.
            val kind = state.endKind(on)
            setTextViewText(
                R.id.widget_caption,
                context.getString(
                    when {
                        on == null -> if (strip) R.string.strip_until_start else R.string.left_until_start
                        strip -> kind.shortLeft
                        else -> kind.timeLeft
                    },
                ),
            )
            setCountdown(R.id.widget_countdown, text.countsDownTo)
            // The countdown is as big as the widget has room for under the name, or beside it in one row.
            setTextViewTextSize(
                R.id.widget_countdown, TypedValue.COMPLEX_UNIT_SP,
                when {
                    cell -> 13f
                    strip -> if (wide) 22f else 19f
                    !wide || height < CURRENT_NEXT_HEIGHT -> 26f
                    table || height < CURRENT_DATE_HEIGHT -> 28f
                    else -> 32f
                },
            )
            setTextViewText(R.id.widget_then_name, context.getString(R.string.next_prayer_name, context.getString(state.next.label)))
            setTextViewText(R.id.widget_then_time, state.next.at.clockTime(context))
            setTextViewTextSize(
                R.id.widget_then_time, TypedValue.COMPLEX_UNIT_SP, if (!table && height >= CURRENT_DATE_HEIGHT) 20f else 18f,
            )
            setTextViewText(R.id.widget_next, text.next)

            // The day as a strip from midnight to midnight, drawn as wide as this size's own content: the
            // times chosen for it in the colour of the text, and over them the prayer that is on in the highlight colour.
            if (band && day != null) {
                val (span, now) = day
                val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                val dpi = context.resources.displayMetrics.densityDpi
                val layers = if (cell) {
                    // What is counted runs from the prayer's start, or from where the wait began, to where the countdown ends.
                    val from = on?.at
                        ?: state.spans.filter { it.moment.prayer.obligatory }.mapNotNull { it.ends }.filter { !it.isAfter(now) }.maxOrNull()
                        ?: now
                    val whole = Duration.between(from, text.countsDownTo).toMillis().coerceAtLeast(1)
                    BandMark.progress(
                        share = Duration.between(from, now).toMillis().toFloat() / whole,
                        widthPx = px(size.width - 2 * (CURRENT_CELL_EDGE + CURRENT_CELL_LINE_INSET)),
                        heightPx = px(CURRENT_CELL_LINE),
                        rtl = rtl, on = on != null, densityDpi = dpi,
                    )
                } else {
                    // The times' icons are over it where the widget is wide and has no table to name them: in a
                    // second row where two would touch, if the widget is tall enough for one.
                    val icons = if (wide && !table && height >= CURRENT_DATE_HEIGHT) {
                        BandMark.Icons(
                            px(CURRENT_BAND_ICON), px(CURRENT_BAND_ICON_GAP),
                            rows = if (height >= CURRENT_DATE_HEIGHT + CURRENT_BAND_ICON + CURRENT_BAND_ICON_GAP) 2 else 1,
                        ) { ContextCompat.getDrawable(context, it.icon) }
                    } else {
                        null
                    }
                    BandMark.draw(
                        span, span.minutes(now),
                        widthPx = px(size.width - 2 * edge),
                        bandPx = px(if (strip) CURRENT_STRIP_BAND else CURRENT_BAND),
                        rtl = rtl, on = on != null, densityDpi = dpi, icons = icons,
                    )
                }
                setImageViewBitmap(R.id.widget_band, layers.plain)
                setImageViewBitmap(R.id.widget_band_on, layers.lit)
                paint(context, R.id.widget_band, TINT, palette.text)
                paint(context, R.id.widget_band_on, TINT, palette.accent)
            }

            val date = state.day.date.format(dayFormat())
            setTextViewText(R.id.widget_date, date)
            setTextViewText(R.id.widget_date_alone, date)
            // The Hijri date at the other end of the bottom line, after tonight's moon.
            setTextViewText(
                R.id.widget_hijri,
                hijriDate(context, state.hijriDay, settings.hijriAdjustDays, withYear = size.width >= CURRENT_YEAR_WIDTH),
            )
            moon(context, state, settings, palette.muted)
            if (table) {
                fillTable(
                    context, state, settings, palette, oneColumn,
                    times = when {
                        !oneColumn -> Times.START_SHORT
                        wide -> Times.RANGE
                        else -> Times.START
                    },
                    // The big countdown is right above the table.
                    countdown = false,
                    roomy = false,
                    iconDp = SMALL_ICON,
                    textSp = if (oneColumn) 13f else 12f,
                )
            } else {
                clearTable()
            }
        }
    }

    /**
     * How much taller a line of the phone's language is than a line of Latin text of the same
     * size. Arabic's letters and figures stand higher and hang lower, so the same lines need
     * more of a widget's height before one more is added.
     */
    private fun lineScale(context: Context): Float =
        if (context.resources.configuration.locales[0].language == "ar") 1.2f else 1f

    // The space at each side of the Current prayer widget, and the heights of the band's pictures, in dp.
    private const val CURRENT_CELL_EDGE = 3
    private const val CURRENT_EDGE = 10
    private const val CURRENT_WIDE_EDGE = 13
    private const val CURRENT_BAND = 10
    private const val CURRENT_STRIP_BAND = 8
    private const val CURRENT_BAND_ICON = 12
    private const val CURRENT_BAND_ICON_GAP = 2
    private const val CURRENT_CELL_LINE = 3
    private const val CURRENT_CELL_LINE_INSET = 5

    // "All times", in dp: the space at its sides, how far the top line and the band stand in from
    // them, the height its edges and its top line take, and its bottom line's.
    private const val TIMES_SIDE = 10
    private const val TIMES_INSET = 4
    private const val TIMES_TAKEN = 32f
    private const val TIMES_FOOTER = 18f

    private const val TEXT = "setTextColor"
    private const val TINT = "setColorFilter"

    /**
     * Colours the view [viewId] through its setter [method]. A tone with a colour of
     * its own for dark mode is handed over as the pair from Android 12, so the home
     * screen switches by itself; before that the one for the phone's mode right now is used.
     */
    private fun RemoteViews.paint(context: Context, viewId: Int, method: String, tone: Tone) {
        when {
            tone.light == tone.dark -> setInt(viewId, method, tone.light)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> setColorInt(viewId, method, tone.light, tone.dark)
            else -> {
                val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                    Configuration.UI_MODE_NIGHT_YES
                setInt(viewId, method, if (night) tone.dark else tone.light)
            }
        }
    }

    private fun RemoteViews.background(context: Context, palette: WidgetPalette) {
        paint(context, R.id.widget_background, TINT, palette.background)
        setInt(R.id.widget_background, "setImageAlpha", palette.backgroundAlpha)
    }

    /**
     * Tonight's moon before the Hijri date: its lit part in [tone] over the whole disc, which is
     * the same colour faded. It is the moon of the time the table is drawn for.
     */
    private fun RemoteViews.moon(context: Context, state: PrayerNow, settings: AlarmSettings, tone: Tone) {
        val phase = Moon.phaseAt(state.nextEvent.at.toInstant())
        setImageViewBitmap(R.id.widget_moon_lit, MoonMark.lit(phase.elongation, southern = (settings.latitude ?: 0.0) < 0))
        paint(context, R.id.widget_moon_lit, TINT, tone)
        paint(context, R.id.widget_moon_disc, TINT, tone)
        setInt(R.id.widget_moon_disc, "setImageAlpha", MOON_DISC_ALPHA)
    }

    /** How faint the unlit part of the moon is, out of 255. */
    private const val MOON_DISC_ALPHA = 60

    private fun RemoteViews.show(viewId: Int, shown: Boolean, otherwise: Int = View.GONE) =
        setViewVisibility(viewId, if (shown) View.VISIBLE else otherwise)

    private fun RemoteViews.clearTable() {
        removeAllViews(R.id.table_start)
        removeAllViews(R.id.table_end)
    }

    /** How much of a time's clock times a row of the table has room for. */
    private enum class Times {
        /** When it starts, cut to "4:31". */
        START_SHORT,

        /** When it starts, with AM or PM. */
        START,

        /** When a prayer starts and ends, as "4:52 – 6:20". */
        RANGE,

        /** The same with AM or PM: "4:52 AM – 6:20 AM". */
        RANGE_FULL,
    }

    /**
     * Fills the table with the times of the listed day, in the order they come. In two
     * columns they read down the first and then down the second. In one column there is
     * room for when each prayer ends.
     * Each time has its icon before its name, pink for a voluntary prayer. The prayer
     * whose time it is has the gold row, and with [countdown] the time it has left, to the
     * end chosen for it, at the row's right on a pill behind an hourglass; unless the row
     * is [roomy] that takes the place of its clock time.
     * While no listed prayer's time is on no row is gold. The day has then got to a point
     * between two rows, and that is where the wait for the next prayer goes: with
     * [countdown] on a slim band, in the same frame and the same column as the gold row's
     * countdown, but with the frame only an outline and behind a clock; without, the band
     * is only a line, since the countdown is over the table. The highlight colour is the
     * current prayer's alone: the wait is in the colour of the text, on a faint ground of it.
     * [narrow] is for columns with hardly room for a name beside the countdown.
     */
    private fun RemoteViews.fillTable(
        context: Context,
        state: PrayerNow,
        settings: AlarmSettings,
        palette: WidgetPalette,
        oneColumn: Boolean,
        times: Times,
        countdown: Boolean,
        roomy: Boolean,
        iconDp: Int,
        textSp: Float,
        narrow: Boolean = false,
    ) {
        clearTable()
        show(R.id.table_end, !oneColumn)
        val layout = R.layout.widget_times_row
        fun row(name: String, time: String, size: Float, nameTone: Tone, timeTone: Tone) =
            RemoteViews(context.packageName, layout).apply {
                setTextViewText(R.id.row_name, name)
                setTextViewText(R.id.row_time, time)
                for ((id, tone) in listOf(R.id.row_name to nameTone, R.id.row_time to timeTone)) {
                    setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size)
                    paint(context, id, TEXT, tone)
                }
            }

        // Only the times chosen for the widgets. The gold row is the prayer whose time it is.
        // With none, when it isn't listed, or late at night when it is still last evening's
        // Isha, no row is gold: the wait for the next prayer goes between the rows instead,
        // before the first time that is still to come.
        val moments = listed(state, settings)
        val marked = marked(state, settings)
        val firstColumn = if (oneColumn) moments.size else (moments.size + 1) / 2
        val waitBefore = if (marked == null) {
            moments.indexOfFirst { !it.at.isBefore(state.nextEvent.at) }.takeIf { it >= 0 } ?: moments.size
        } else {
            -1
        }
        fun timeOf(moment: PrayerMoment) = when (times) {
            Times.START_SHORT -> moment.at.shortClockTime(context)
            Times.RANGE -> listOfNotNull(moment.at, state.dayEnds[moment.prayer]).joinToString(" – ") { it.shortClockTime(context) }
            Times.RANGE_FULL -> listOfNotNull(moment.at, state.dayEnds[moment.prayer]).joinToString(" – ") { it.clockTime(context) }
            Times.START -> moment.at.clockTime(context)
        }
        /** The room an icon of the rows takes, on the band. */
        val gap = when (iconDp) {
            LARGE_ICON -> R.id.wait_gap_large
            MEDIUM_ICON -> R.id.wait_gap_medium
            else -> R.id.wait_gap
        }
        /**
         * The band with the wait on it, set out as the gold row is: the name where the rows' names
         * start and the countdown in its frame in the rows' column, before the room of a clock time.
         * [blank] takes its room and shows nothing, to keep the other column level.
         */
        fun wait(blank: Boolean) = RemoteViews(context.packageName, R.layout.widget_times_wait).apply {
            show(R.id.wait_band, countdown, otherwise = View.GONE)
            show(R.id.wait_line, !countdown)
            // In the narrowest columns the name needs all the room there is: it starts at the edge and stands alone.
            if (!narrow) setViewVisibility(gap, View.INVISIBLE)
            val name = context.getString(state.next.shortLabel)
            setTextViewText(R.id.wait_name, if (narrow) name else context.getString(R.string.widget_wait, name))
            // What the row under the band would have after its countdown if it were gold.
            setTextViewText(R.id.wait_time, if (roomy) timeOf(moments.getOrNull(waitBefore) ?: moments.last()) else "")
            for (id in listOf(R.id.wait_name, R.id.wait_time, R.id.row_countdown)) {
                setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, textSp)
            }
            // No prayer's time is on, so nothing here is in the highlight colour: the text's own, on a faint ground of it.
            paint(context, R.id.wait_name, TEXT, palette.text)
            paint(context, R.id.wait_fill, TINT, palette.text)
            setInt(R.id.wait_fill, "setImageAlpha", WAIT_GROUND)
            paint(context, R.id.wait_line, TINT, palette.muted)
            // A wait, not time left: the frame is only an outline, behind a clock.
            setViewVisibility(R.id.row_left, View.VISIBLE)
            setCountdown(R.id.row_countdown, state.next.at)
            setImageViewResource(R.id.row_left_frame, R.drawable.widget_chip_outline)
            paint(context, R.id.row_left_frame, TINT, palette.text)
            setViewVisibility(R.id.row_left_icon, if (roomy || oneColumn) View.VISIBLE else View.GONE)
            setImageViewResource(R.id.row_left_icon, R.drawable.ic_clock)
            paint(context, R.id.row_left_icon, TINT, palette.text)
            paint(context, R.id.row_countdown, TEXT, palette.text)
            if (blank) setViewVisibility(R.id.wait, View.INVISIBLE)
        }
        // In two columns the other column is given the band's room at the same height, over the row
        // that is level with the one under the band, so the rows of the two stay level.
        val roomBefore = when {
            oneColumn || waitBefore < 0 || waitBefore == moments.size -> -1
            waitBefore < firstColumn -> waitBefore + firstColumn
            else -> waitBefore - firstColumn
        }
        fun column(index: Int) = if (index < firstColumn) R.id.table_start else R.id.table_end
        moments.forEachIndexed { index, moment ->
            if (index == waitBefore) addView(column(index), wait(blank = false))
            if (index == roomBefore) addView(column(index), wait(blank = true))
            val isMarked = moment == marked
            // Everything before the next time of the day has been and gone.
            val passed = !isMarked && moment.at.isBefore(state.nextEvent.at)
            val faded = palette.passed.takeIf { passed }
            val onGold = palette.onGold.takeIf { isMarked }
            // The gold row counts down to the end of its prayer's time.
            val until = state.currentEnds
            val counting = isMarked && countdown && until != null
            val cell = row(
                name = context.getString(moment.shortLabel),
                time = if (counting && !roomy) "" else timeOf(moment),
                size = textSp,
                nameTone = onGold ?: faded ?: if (moment.prayer.obligatory) palette.text else palette.muted,
                timeTone = onGold ?: faded ?: palette.text,
            ).apply {
                if (isMarked) {
                    setViewVisibility(R.id.row_highlight, View.VISIBLE)
                    paint(context, R.id.row_highlight, TINT, palette.highlight)
                }
                // Its icon, at the size the row has room for: pink for a voluntary prayer, quiet
                // for the times that are not prayers.
                val mark = when (iconDp) {
                    LARGE_ICON -> R.id.row_mark_large
                    MEDIUM_ICON -> R.id.row_mark_medium
                    else -> R.id.row_mark
                }
                setViewVisibility(mark, View.VISIBLE)
                setImageViewResource(mark, moment.prayer.icon)
                paint(
                    context, mark, TINT,
                    when {
                        moment.prayer.nafl -> if (passed) palette.naflPassed else palette.nafl
                        else -> onGold ?: faded ?: if (moment.prayer.obligatory) palette.text else palette.muted
                    },
                )
                if (counting && until != null) {
                    setViewVisibility(R.id.row_left, View.VISIBLE)
                    setCountdown(R.id.row_countdown, until)
                    // As big as the clock times it sits among.
                    setTextViewTextSize(R.id.row_countdown, TypedValue.COMPLEX_UNIT_SP, textSp)
                    // Time left, not a wait: behind an hourglass, on a pill filled with the colour of the row's text.
                    paint(context, R.id.row_left_frame, TINT, palette.onGold)
                    setImageViewResource(R.id.row_left_icon, R.drawable.ic_hourglass)
                    // In a tight row of two columns the pill alone marks it: the icon would cost the name its room.
                    setViewVisibility(R.id.row_left_icon, if (roomy || oneColumn) View.VISIBLE else View.GONE)
                    paint(context, R.id.row_left_icon, TINT, palette.highlight)
                    paint(context, R.id.row_countdown, TEXT, palette.highlight)
                }
            }
            addView(column(index), cell)
        }
        // The row level with the one under the band is the empty one that fills the shorter column.
        if (roomBefore == moments.size) addView(R.id.table_end, wait(blank = true))
        // An empty row under the shorter column keeps the two columns' rows level.
        if (!oneColumn) {
            repeat(2 * firstColumn - moments.size) {
                addView(R.id.table_end, RemoteViews(context.packageName, layout))
            }
        }
        // Every listed time has been: the day has got to the foot of the table.
        if (waitBefore == moments.size) {
            addView(if (oneColumn) R.id.table_start else R.id.table_end, wait(blank = false))
            if (!oneColumn) addView(R.id.table_start, wait(blank = true))
        }
    }

    /** The times of the listed day that are chosen for the widgets. */
    private fun listed(state: PrayerNow, settings: AlarmSettings) =
        state.day.moments().filter { it.prayer in settings.widgetTimes }

    /** The row that is gold: the prayer whose time it is, where it is listed. */
    private fun marked(state: PrayerNow, settings: AlarmSettings) =
        state.current?.takeIf { it in listed(state, settings) }

    /** The height, in dp, the band with the wait takes from the rows. */
    private const val WAIT_BAND = 18f

    /** How solid the ground under the wait is, out of 255. */
    private const val WAIT_GROUND = 30

    private const val SMALL_ICON = 16
    private const val MEDIUM_ICON = 20
    private const val LARGE_ICON = 24

    /**
     * How big the rows' icons are, in dp: as big as the height of a row allows, held back
     * where the widget is too narrow for a bigger icon beside the name and the times.
     * [rows] is how many times are listed and [taken] the height the rest of the widget uses.
     */
    private fun iconSize(size: SizeF, oneColumn: Boolean, rows: Int, taken: Float): Int {
        val perColumn = (if (oneColumn) rows else (rows + 1) / 2).coerceAtLeast(1)
        val rowHeight = (size.height - taken) / perColumn
        // An icon with a little to spare in its row.
        val byHeight = when {
            rowHeight >= 25 -> LARGE_ICON
            rowHeight >= 21 -> MEDIUM_ICON
            else -> SMALL_ICON
        }
        val byWidth = when {
            oneColumn -> if (size.width >= ROOMY_ONE_COLUMN) LARGE_ICON else MEDIUM_ICON
            size.width >= ROOMY_TWO_COLUMNS -> LARGE_ICON
            size.width >= YEAR_WIDTH -> MEDIUM_ICON
            else -> SMALL_ICON
        }
        return minOf(byHeight, byWidth)
    }

    /** The bottom line of the tallest widget: the next alarm. */
    private fun footerText(context: Context, settings: AlarmSettings): String {
        val alarm = AlarmPlanner.nextAlarm(settings, ZonedDateTime.now())?.triggerAt
            ?: return context.getString(R.string.widget_alarm_off)
        val day = alarm.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        return context.getString(R.string.widget_alarm, "$day ${alarm.clockTime(context)}")
    }

    private fun dayFormat(): DateTimeFormatter {
        val locale = Locale.getDefault()
        return DateTimeFormatter.ofPattern("EEE d MMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    }

    private fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, REQ_OPEN,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
