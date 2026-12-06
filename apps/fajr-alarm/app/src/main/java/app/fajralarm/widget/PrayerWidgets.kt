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
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import app.fajralarm.R
import app.fajralarm.core.AlarmPlanner
import app.fajralarm.core.AlarmSettings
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
import app.fajralarm.ui.shortCountdown
import app.fajralarm.ui.shortLabel
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/** The home screen widget with every time of the day. */
class PrayerTimesWidget : PrayerWidget()

/** The home screen widget with the current prayer and its countdown. */
class CurrentPrayerWidget : PrayerWidget()

/**
 * Both widgets are drawn by [PrayerWidgets] from [PrayerTicker.refresh], which also
 * keeps them on the right prayer as the day goes on.
 */
abstract class PrayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = PrayerTicker.refresh(context)

    // Placed or resized. A home screen that doesn't choose between the sizes itself has to
    // be given the new one, and one that does may only now have said so.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        PrayerTicker.refresh(context)

    // The last widget is gone: the wake-ups may no longer be needed.
    override fun onDisabled(context: Context) = PrayerTicker.refresh(context)
}

/**
 * Draws the widgets. Each one shows the table of the day's times, and more of it the
 * bigger it is made: [TIMES_SIZES] and [CURRENT_SIZES] are the sizes where something
 * is added, and what is added is decided from the size alone. The colours come from
 * the theme chosen in the settings.
 */
object PrayerWidgets {

    private const val REQ_OPEN = 23

    // "All times", by height: under 250dp the ten times sit in two columns, from
    // 250dp in one. 170dp adds a countdown to the next prayer where the current one ends
    // before it starts (Fajr, or an end chosen in the settings), 330dp the next alarm.
    // In one column each prayer has its start and its end: as "4:52 – 6:20", or from
    // 340dp wide with AM and PM, "4:52 AM – 6:20 AM".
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
    internal val TIMES_SIZES = listOf(110f, ROOMIER_ROWS_HEIGHT, NEXT_LINE_HEIGHT).flatMap { height ->
        listOf(220f, YEAR_WIDTH, ROOMY_TWO_COLUMNS).map { SizeF(it, height) }
    } + listOf(ONE_COLUMN_HEIGHT, FOOTER_HEIGHT).flatMap { height ->
        listOf(220f, ROOMY_ONE_COLUMN, FULL_RANGE_WIDTH).map { SizeF(it, height) }
    }

    // "Current prayer": one cell holds the prayer's name and the countdown. From 110dp
    // wide the headline is a sentence, with the next prayer from 70dp tall and the two
    // dates from 125dp. Then the table: in two columns where it is 220dp wide, in one from
    // 290dp tall. In one column it has the prayers' ends too where it is 220dp wide.
    private const val CURRENT_SENTENCE_WIDTH = 110f
    private const val CURRENT_NEXT_HEIGHT = 70f

    // "Asr's preferred time ends in" is too long for one line of a widget two cells wide.
    // From this height it has a second line; lower than that it is the name and a word or two.
    private const val CURRENT_LONG_HEADLINE_HEIGHT = 88f
    // The day's band goes under the countdown from here, where there is no table to show the day instead.
    private const val CURRENT_BAND_HEIGHT = 100f
    private const val CURRENT_DATE_HEIGHT = 125f
    private const val CURRENT_TABLE_HEIGHT = 190f
    private const val CURRENT_TABLE_WIDTH = 220f
    private const val CURRENT_ONE_COLUMN_HEIGHT = 290f
    private const val CURRENT_ONE_COLUMN_WIDTH = 160f
    internal val CURRENT_SIZES = listOf(
        SizeF(40f, 40f),
        SizeF(CURRENT_SENTENCE_WIDTH, 40f), SizeF(CURRENT_SENTENCE_WIDTH, CURRENT_NEXT_HEIGHT),
        SizeF(CURRENT_SENTENCE_WIDTH, CURRENT_LONG_HEADLINE_HEIGHT),
        // The band is a picture stretched to the widget's width, so it has a drawing for a wide widget too.
        SizeF(CURRENT_SENTENCE_WIDTH, CURRENT_BAND_HEIGHT), SizeF(CURRENT_TABLE_WIDTH, CURRENT_BAND_HEIGHT),
        SizeF(CURRENT_SENTENCE_WIDTH, CURRENT_DATE_HEIGHT), SizeF(CURRENT_TABLE_WIDTH, CURRENT_DATE_HEIGHT),
        SizeF(CURRENT_TABLE_WIDTH, CURRENT_TABLE_HEIGHT),
        SizeF(CURRENT_ONE_COLUMN_WIDTH, CURRENT_ONE_COLUMN_HEIGHT), SizeF(CURRENT_TABLE_WIDTH, CURRENT_ONE_COLUMN_HEIGHT),
    )

    /** Whether either widget is on a home screen. */
    fun anyPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return providers(context).any { manager.getAppWidgetIds(it).isNotEmpty() }
    }

    /** Whether a Current prayer widget of this size has the table of the day's times. */
    private fun currentHasTable(size: SizeF): Boolean =
        (size.height >= CURRENT_ONE_COLUMN_HEIGHT && size.width >= CURRENT_ONE_COLUMN_WIDTH) ||
            (size.height >= CURRENT_TABLE_HEIGHT && size.width >= CURRENT_TABLE_WIDTH)

    /** Whether a Current prayer widget of this size has the day's band: tall enough for it, and with no table. */
    internal fun showsBand(size: SizeF): Boolean =
        size.width >= CURRENT_SENTENCE_WIDTH && size.height >= CURRENT_BAND_HEIGHT && !currentHasTable(size)

    /**
     * Whether a Current prayer widget that shows the band is on a home screen. The mark
     * on the band is where the day had got to when it was drawn, so such a widget is
     * drawn again every so often, which no other widget needs.
     */
    fun bandPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return manager.getAppWidgetIds(ComponentName(context, CurrentPrayerWidget::class.java)).any { id ->
            val options = manager.getAppWidgetOptions(id)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && choosesSize(options)) {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().any(::showsBand)
            } else {
                sizeOf(context, options)?.let(::showsBand) == true
            }
        }
    }

    /** Redraws every placed widget for [state]; null means there is no location to go by. */
    fun update(context: Context, state: PrayerNow?, settings: AlarmSettings) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val (times, current) = providers(context)
        draw(context, manager, times, TIMES_SIZES) { timesViews(context, state, settings, it) }
        draw(context, manager, current, CURRENT_SIZES) { currentViews(context, state, settings, it) }
    }

    private fun providers(context: Context) = listOf(
        ComponentName(context, PrayerTimesWidget::class.java),
        ComponentName(context, CurrentPrayerWidget::class.java),
    )

    private fun draw(
        context: Context,
        manager: AppWidgetManager,
        provider: ComponentName,
        sizes: List<SizeF>,
        views: (SizeF) -> RemoteViews,
    ) {
        for (id in manager.getAppWidgetIds(provider)) {
            val options = manager.getAppWidgetOptions(id)
            val drawing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && choosesSize(options)) {
                // One drawing for each size: the home screen shows the biggest that fits,
                // and changes between them by itself while the widget is resized.
                RemoteViews(sizes.associateWith(views))
            } else {
                views(sizeOf(context, options) ?: sizes.first())
            }
            manager.updateAppWidget(id, drawing)
        }
    }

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

    /** The "All times" widget as it is drawn at [size], in dp. */
    internal fun timesViews(context: Context, state: PrayerNow?, settings: AlarmSettings, size: SizeF): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_times).apply {
            val palette = WidgetPalette.of(settings)
            val oneColumn = size.height >= ONE_COLUMN_HEIGHT
            val footer = size.height >= FOOTER_HEIGHT
            setOnClickPendingIntent(R.id.widget_root, openApp(context))
            background(context, palette)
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
                    size, oneColumn,
                    rows = state.day.moments().count { it.prayer in settings.widgetTimes },
                    // The edges and the top line, then the lines that only some sizes have, and the
                    // band between two rows while no listed prayer's time is on.
                    taken = 32f + (if (nextLine) 16f else 0f) + (if (footer) 18f else 0f) +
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

    /** The same words with the last two held together, so that a sentence that wraps doesn't leave "in" alone on a line. */
    private fun String.lastWordTied(): String =
        lastIndexOf(' ').let { if (it < 0) this else replaceRange(it, it + 1, "\u00A0") }

    /** The "Current prayer" widget as it is drawn at [size], in dp. */
    internal fun currentViews(context: Context, state: PrayerNow?, settings: AlarmSettings, size: SizeF): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_current).apply {
            val palette = WidgetPalette.of(settings)
            val sentence = size.width >= CURRENT_SENTENCE_WIDTH
            val oneColumn = size.height >= CURRENT_ONE_COLUMN_HEIGHT && size.width >= CURRENT_ONE_COLUMN_WIDTH
            val table = currentHasTable(size)
            val band = state?.takeIf { showsBand(size) }?.let { s -> s.asOf?.let { now -> s.bandAt(now)?.let { it to now } } }
            setOnClickPendingIntent(R.id.widget_root, openApp(context))
            background(context, palette)
            paint(context, R.id.widget_headline, TEXT, palette.accent)
            paint(context, R.id.widget_countdown, TEXT, palette.text)
            paint(context, R.id.widget_next, TEXT, palette.muted)
            paint(context, R.id.widget_date, TEXT, palette.muted)
            paint(context, R.id.widget_hijri, TEXT, palette.muted)
            // One cell has no room to spare at its edges.
            val edge = context.resources.displayMetrics.density.let { ((if (sentence) CURRENT_EDGE else 3) * it).toInt() to (6 * it).toInt() }
            setViewPadding(R.id.widget_content, edge.first, edge.second, edge.first, edge.second)
            show(R.id.widget_countdown, state != null)
            // With no prayer current the next one is in the headline; its clock time is then in the table.
            show(
                R.id.widget_next,
                state != null && sentence && size.height >= CURRENT_NEXT_HEIGHT && (state.current != null || !table),
            )
            show(R.id.widget_band, band != null)
            show(R.id.widget_date, state != null && sentence && size.height >= CURRENT_DATE_HEIGHT)
            show(R.id.widget_hijri_line, state != null && sentence && size.height >= CURRENT_DATE_HEIGHT)
            show(R.id.widget_table, state != null && table)
            setTextViewTextSize(R.id.widget_headline, TypedValue.COMPLEX_UNIT_SP, if (sentence) 12f else 11f)
            if (state == null) {
                setTextViewText(R.id.widget_headline, context.getString(R.string.widget_set_location))
                clearTable()
                return@apply
            }
            val text = CurrentPrayerText.of(context, state)
            // In one cell just the prayer's name: the countdown under it is to its end, or to its start.
            // Where Asr or Isha is counted down to an end chosen inside its time the sentence says what
            // that end is, on two lines if it has to with its last word kept off a line of its own; a
            // widget too low for a second line has the name and a word or two, on one line whatever happens.
            val name = context.getString((state.current ?: state.next).shortLabel)
            val short = state.endKind(state.current).shortCountdown
            val low = sentence && short != null && size.height < CURRENT_LONG_HEADLINE_HEIGHT
            setInt(R.id.widget_headline, "setMaxLines", if (low) 1 else 2)
            setTextViewText(
                R.id.widget_headline,
                when {
                    !sentence -> name
                    short == null -> text.headline
                    low -> context.getString(short, name)
                    else -> text.headline.lastWordTied()
                },
            )
            setCountdown(R.id.widget_countdown, text.countsDownTo)
            // The day as a band under the countdown, in the colour of the text. It is drawn as wide as this
            // size's own content and stretched to the widget's.
            band?.let { (day, now) ->
                val density = context.resources.displayMetrics.density
                setImageViewBitmap(
                    R.id.widget_band,
                    BandMark.draw(
                        day, now,
                        widthPx = ((size.width - 2 * CURRENT_EDGE) * density).toInt(),
                        heightPx = (CURRENT_BAND_THICKNESS * density).toInt(),
                        rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL,
                    ),
                )
                paint(context, R.id.widget_band, TINT, palette.text)
            }
            // One cell tall there is little room over and under the countdown, one cell wide beside it.
            setTextViewTextSize(
                R.id.widget_countdown, TypedValue.COMPLEX_UNIT_SP,
                when {
                    !sentence -> 13f
                    size.height >= CURRENT_NEXT_HEIGHT -> 22f
                    else -> 18f
                },
            )
            setTextViewText(R.id.widget_next, text.next)
            setTextViewText(R.id.widget_date, state.day.date.format(dayFormat()))
            // The Hijri date under it, after tonight's moon.
            setTextViewText(
                R.id.widget_hijri,
                hijriDate(context, state.hijriDay, settings.hijriAdjustDays, withYear = size.width >= CURRENT_TABLE_WIDTH),
            )
            moon(context, state, settings, palette.muted)
            if (table) {
                fillTable(
                    context, state, settings, palette, oneColumn,
                    times = when {
                        !oneColumn -> Times.START_SHORT
                        size.width >= CURRENT_TABLE_WIDTH -> Times.RANGE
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

    /** The space at each side of the Current prayer widget where it has a sentence, and how tall the band's picture is, in dp. */
    private const val CURRENT_EDGE = 10
    private const val CURRENT_BAND_THICKNESS = 10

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
     * [countdown] on a slim band in the highlight colour, in the same frame and the same
     * column as the gold row's countdown, but with the frame only an outline and behind a
     * clock; without, the band is only a line, since the countdown is over the table.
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
            paint(context, R.id.wait_name, TEXT, palette.onGold)
            paint(context, R.id.wait_fill, TINT, palette.highlight)
            paint(context, R.id.wait_line, TINT, palette.highlight)
            // A wait, not time left: the frame is only an outline, behind a clock.
            setViewVisibility(R.id.row_left, View.VISIBLE)
            setCountdown(R.id.row_countdown, state.next.at)
            paint(context, R.id.row_left_frame, TINT, palette.onGold)
            setViewVisibility(R.id.row_left_fill, View.VISIBLE)
            paint(context, R.id.row_left_fill, TINT, palette.highlight)
            setViewVisibility(R.id.row_left_icon, if (roomy || oneColumn) View.VISIBLE else View.GONE)
            setImageViewResource(R.id.row_left_icon, R.drawable.ic_clock)
            paint(context, R.id.row_left_icon, TINT, palette.onGold)
            paint(context, R.id.row_countdown, TEXT, palette.onGold)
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
        val byHeight = when {
            rowHeight >= 28 -> LARGE_ICON
            rowHeight >= 23 -> MEDIUM_ICON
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

    /** A clock time without AM or PM, e.g. "4:31", for where two of them have to fit side by side. */
    private fun ZonedDateTime.shortClockTime(context: Context): String {
        val locale = Locale.getDefault()
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        return format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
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
