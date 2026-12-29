package app.recitation.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import app.recitation.MainActivity
import app.recitation.R
import app.recitation.data.Appearance
import app.recitation.data.Settings
import app.recitation.data.Stats
import app.recitation.data.Summary
import app.recitation.ui.drawDayMark
import app.recitation.ui.drawShamsa
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil

/**
 * The widget for the home screen: the days in a row that counted, as the ornament the app
 * draws for them, with the last seven days under it where there is room. A tap opens the
 * app. It is drawn by [StreakWidgets].
 */
class StreakWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = StreakWidgets.refresh(context)

    // Placed or made another size: what it shows goes by the room it has.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = StreakWidgets.refresh(context)

    // The last one is taken off the home screen: nothing is left to wake for at midnight.
    override fun onDisabled(context: Context) = StreakWidgets.rest(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // A new day, or a clock, zone or language that changed: the run and its words may read differently now.
        when (intent.action) {
            StreakWidgets.NEW_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED -> StreakWidgets.refresh(context)
        }
    }
}

/** The colours a widget is drawn in, as ARGB: the app's bar, by day and by night. */
internal class WidgetColors(val ground: Int, val content: Int, val quiet: Int, val ink: Int, val gold: Int, val faint: Int)

/**
 * What a widget shows for the room it has: [SMALL] is one row of the home screen and narrow,
 * [ROW] one row with room for the week beside the number of days, [TALL] more than one row,
 * and [WIDE] has room for words beside the ornament.
 */
internal enum class WidgetShape { SMALL, ROW, TALL, WIDE }

/**
 * Draws every [StreakWidget] on the home screen from what [Stats] holds. It is asked to
 * when a day begins to count, when the look of the app is changed, when the app is
 * opened, and by the widget itself: when it is placed or resized, at the start of each
 * day, and every few hours besides.
 */
object StreakWidgets {
    internal const val NEW_DAY = "app.recitation.widget.NEW_DAY"
    private const val REQ_OPEN = 41
    private const val REQ_NEW_DAY = 42

    /** Under this height, in dp, a widget is one row: the ornament and the number of days side by side. */
    internal const val TALL_FROM = 100

    /** From this width, in dp, a widget of more than one row has its words beside the ornament. */
    internal const val WIDE_FROM = 250

    /** From this width, in dp, a widget of one row has the last seven days beside the number: three cells of a home screen, on any grid. */
    internal const val ROW_FROM = 180

    internal val Day = WidgetColors(
        ground = 0xFF0E5E6F.toInt(), content = 0xFFFFFFFF.toInt(), quiet = 0xFFCFDFE2.toInt(),
        ink = 0xFFFFFFFF.toInt(), gold = 0xFFFFC24A.toInt(), faint = 0xFF86AEB7.toInt(),
    )
    internal val Night = WidgetColors(
        ground = 0xFF0F2B31.toInt(), content = 0xFFF5F5F5.toInt(), quiet = 0xFFC7CDCE.toInt(),
        ink = 0xFF5EDCCB.toInt(), gold = 0xFFFFB627.toInt(), faint = 0xFF6F8286.toInt(),
    )

    internal fun shapeOf(widthDp: Int, heightDp: Int): WidgetShape = when {
        heightDp in 1 until TALL_FROM -> if (widthDp >= ROW_FROM) WidgetShape.ROW else WidgetShape.SMALL
        widthDp >= WIDE_FROM -> WidgetShape.WIDE
        else -> WidgetShape.TALL
    }

    /** What is said under the number of days: whether today counts yet. */
    internal fun today(summary: Summary): Int = when {
        summary.todayDone -> R.string.widget_today_done
        summary.streak > 0 -> R.string.widget_today_left
        else -> R.string.widget_none
    }

    /** Draws them all again, and sees to it that they are drawn again when the next day begins. Nothing is done with none on the home screen. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, StreakWidget::class.java))
        if (ids.isEmpty()) return
        val summary = Stats.get(app).listening.value.summary(LocalDate.now(), Settings.reciteTarget(app))
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            // Held upright a widget is as narrow and as tall as it gets: the room it is sure to have across, and the most it has down.
            val shape = shapeOf(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
            manager.updateAppWidget(id, views(app, summary, shape, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)))
        }
        wakeAtNewDay(app)
    }

    /** One widget's picture of [summary]; [widthDp] is how wide it is sure to be and [heightDp] how tall (0 where the home screen doesn't say). */
    internal fun views(context: Context, summary: Summary, shape: WidgetShape, widthDp: Int = 0, heightDp: Int = 0): RemoteViews {
        val colors = colors(context)
        val density = context.resources.displayMetrics.density
        val layout = when (shape) {
            WidgetShape.SMALL -> R.layout.widget_streak_small
            WidgetShape.ROW -> R.layout.widget_streak_row
            WidgetShape.TALL -> R.layout.widget_streak_tall
            WidgetShape.WIDE -> R.layout.widget_streak_wide
        }
        val days = context.resources.getQuantityString(R.plurals.stats_streak, summary.streak, summary.streak)
        val today = context.getString(today(summary))
        return RemoteViews(context.packageName, layout).apply {
            setInt(R.id.widget_root, "setBackgroundResource", if (colors === Night) R.drawable.widget_ground_night else R.drawable.widget_ground)
            setContentDescription(R.id.widget_root, "$days. $today")
            // In one row it is small: its shapes alone, as in the app's top bar.
            setImageViewBitmap(R.id.widget_ornament, ornament(summary, colors, (ORNAMENT_DP * density).toInt(), flat = shape == WidgetShape.SMALL || shape == WidgetShape.ROW))
            setTextViewText(R.id.widget_count, context.getString(R.string.number, summary.streak))
            setTextColor(R.id.widget_count, if (summary.todayDone) colors.content else colors.quiet)
            // In one row with the week there is no room for what the number counts: the widget's description says it.
            if (shape != WidgetShape.ROW) {
                setTextViewText(R.id.widget_label, context.resources.getQuantityString(R.plurals.widget_days, summary.streak))
                setTextColor(R.id.widget_label, colors.quiet)
            }
            if (shape != WidgetShape.SMALL) {
                val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                // The room the week has across, in dp: the widget's width less its margins and what stands beside the week.
                val room = when {
                    widthDp <= 0 -> Float.MAX_VALUE
                    shape == WidgetShape.WIDE -> widthDp - 24f - 80f - 12f - 2f
                    shape == WidgetShape.ROW -> widthDp - 20f - ROW_ORNAMENT_DP - 6f - context.getString(R.string.number, summary.streak).length * ROW_DIGIT_DP - 10f
                    else -> widthDp - 24f - 2f
                }
                // And the room it has down: the row's own height; beside the ornament, what the number and the words leave; under it, a third of the widget.
                val tall = when {
                    heightDp <= 0 -> Float.MAX_VALUE
                    shape == WidgetShape.ROW -> heightDp - 12f
                    shape == WidgetShape.WIDE -> heightDp - 24f - 66f
                    else -> heightDp * 0.34f
                }
                setImageViewBitmap(R.id.widget_week, week(summary, colors, density, rtl, room, context.resources.configuration.locales[0], context.resources.configuration.fontScale, tall))
            }
            if (shape == WidgetShape.WIDE) {
                setTextViewText(R.id.widget_today, today)
                setTextColor(R.id.widget_today, colors.content)
            }
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, REQ_OPEN, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }

    /** Light or dark as the reader chose in the app's menu; as the phone is set, until they do. */
    internal fun colors(context: Context): WidgetColors = when (Settings.appearance(context)) {
        Appearance.LIGHT -> Day
        Appearance.DARK -> Night
        Appearance.AUTO ->
            if (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) Night else Day
    }

    private const val ORNAMENT_DP = 96

    private fun ornament(summary: Summary, colors: WidgetColors, px: Int, flat: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        drawShamsa(Canvas(bitmap), px.toFloat(), px.toFloat(), summary.streak, summary.todayDone, colors.ink, colors.gold, colors.faint, flat)
        return bitmap
    }

    /** How large a day's mark is, and how much room the day has across, where the home screen doesn't say how large the widget is: in dp. */
    private const val DAY_DP = 16f
    private const val SLOT_DP = 26f

    /** The most room a day is given across, however wide the widget, and the least its mark is drawn at: in dp. */
    private const val SLOT_MOST_DP = 60f
    private const val DAY_LEAST_DP = 7f

    /** The size a day's name is written at, in sp, from the least to the most: larger where the days have more room, and where the phone is set to large text. */
    private const val NAME_SP = 9.5f
    private const val NAME_MOST_SP = 13f

    /** In one row: how wide the ornament is, and each figure of the number, in dp. */
    private const val ROW_ORNAMENT_DP = 44f
    private const val ROW_DIGIT_DP = 15f

    /**
     * The last seven days as the app's own card has them, today at the end reading goes
     * to, each marked as a verse's end is (a gilded star if the day counted, with the dot
     * at its heart if its target of verses was recited; the star not gilded if it didn't,
     * today's the heavier) and named under its mark, today's name the brighter.
     *
     * It is drawn for the room it has, [room] across and [tall] down, in dp, so nothing in
     * it is scaled afterwards, and the marks are as large as that room lets them be: on a
     * widget made wide the days stand further apart and their stars are larger, with their
     * names a little larger too; with little room the days stand closer and their stars
     * are smaller, and the names stay as large as they were. (Until 1.122 a star was never
     * more than 16 dp, however large the widget.) A day is named in short ("Mon") where
     * every name fits the room a day has, and by its letter where one wouldn't, as in Arabic.
     */
    internal fun week(
        summary: Summary, colors: WidgetColors, density: Float, rtl: Boolean, room: Float = Float.MAX_VALUE,
        locale: Locale = Locale.getDefault(), fontScale: Float = 1f, tall: Float = Float.MAX_VALUE,
    ): Bitmap {
        val n = summary.week.size
        val across = if (room == Float.MAX_VALUE) SLOT_DP else minOf(SLOT_MOST_DP, room / n)
        // A whole number of pixels, so that no day is cut at its edge.
        val slot = floor(across * density).coerceAtLeast(1f)
        val name = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (across * 0.36f).coerceIn(NAME_SP, NAME_MOST_SP) * density * fontScale.coerceIn(1f, 1.3f)
            textAlign = Paint.Align.CENTER
        }
        val today = Paint(name).apply { typeface = Typeface.DEFAULT_BOLD; color = colors.content }
        name.color = colors.quiet
        val names = named(summary.week.map { it.first.dayOfWeek }, locale) { today.measureText(it) <= slot - 2 * density }
        val line = name.fontMetrics
        val under = ceil(3 * density)
        // As large as the day's room across lets it be, and as what is left down once its name is under it.
        val down = if (tall == Float.MAX_VALUE) (if (room == Float.MAX_VALUE) DAY_DP * density else Float.MAX_VALUE) else tall * density - under - (line.descent - line.ascent)
        val day = floor(minOf(slot * 0.85f, down)).coerceAtLeast(minOf(floor(DAY_LEAST_DP * density), floor(slot * 0.85f)))
        val bitmap = Bitmap.createBitmap((n * slot).toInt(), ceil(day + under + line.descent - line.ascent).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        for (i in 0 until n) {
            val place = if (rtl) n - 1 - i else i
            val cx = place * slot + slot / 2
            drawDayMark(canvas, cx, day / 2, day, summary.counted(i), i == n - 1, summary.met(i), colors.ink, colors.gold, colors.faint)
            canvas.drawText(names[i], cx, day + under - line.ascent, if (i == n - 1) today else name)
        }
        return bitmap
    }

    /** What [days] are called under their marks in [locale]: in short ("Mon") if every one of them [fits], and by their letters if one doesn't. */
    internal fun named(days: List<DayOfWeek>, locale: Locale, fits: (String) -> Boolean): List<String> {
        val short = days.map { it.getDisplayName(TextStyle.SHORT, locale) }
        return if (short.all(fits)) short else days.map { it.getDisplayName(TextStyle.NARROW, locale) }
    }

    private fun newDay(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REQ_NEW_DAY, Intent(context, StreakWidget::class.java).setAction(NEW_DAY), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** When the next day begins, in ms: what counted yesterday is a day back then, and today hasn't begun to count. */
    internal fun nextDay(today: LocalDate, zone: ZoneId): Long = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    // Not to the minute, and the phone isn't woken for it: a widget is only looked at with the screen on.
    private fun wakeAtNewDay(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.set(AlarmManager.RTC, nextDay(LocalDate.now(), ZoneId.systemDefault()) + 1_000, newDay(context))
    }

    /** No widget is left: nothing is drawn at the start of a day. */
    internal fun rest(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(newDay(context))
    }
}
