package app.recitation.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import app.recitation.MainActivity
import app.recitation.R
import app.recitation.core.Surah
import app.recitation.core.surahOf
import app.recitation.data.DailyVerse
import app.recitation.data.Extras
import app.recitation.data.Kind
import app.recitation.data.Pack
import app.recitation.data.QuranStore
import app.recitation.data.Script
import app.recitation.data.Settings
import app.recitation.data.Verse
import app.recitation.data.VerseRef
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors
import kotlin.math.ceil

/**
 * The widget for the home screen with the verse of the day (see [DailyVerse]): the verse
 * as the Madinah mushaf writes it, its translation where there is room, and the surah it
 * is from with its number. A tap opens the app at the verse. It is drawn by [VerseWidgets].
 */
class VerseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    // Placed or made another size: what it shows goes by the room it has.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)

    // The last one is taken off the home screen: nothing is left to wake for at midnight.
    override fun onDisabled(context: Context) = VerseWidgets.rest(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // A new day has a new verse; a clock, zone or language that changed may too, or read differently.
        when (intent.action) {
            VerseWidgets.NEW_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED -> refresh(context)
        }
    }

    // The surah is read from the phone's storage, off the main thread: Android is told to wait for it.
    private fun refresh(context: Context) {
        val waiting = goAsync()
        VerseWidgets.refresh(context) { waiting.finish() }
    }
}

/** What a verse widget shows of the verse of the day: where it is, and its words and translation once they have been read. */
internal class DayVerse(val at: VerseRef, val verse: Verse?)

/**
 * Draws every [VerseWidget] on the home screen. It is asked to when the app is opened,
 * when the look of the app is changed, and by the widget itself: when it is placed or
 * resized, at the start of each day, and every few hours besides.
 *
 * The verse's words come from the surah as it is kept on the phone. Where the surah isn't
 * there yet the widget names the verse's place and says the words are on their way, and
 * the surah is asked for from Quran.com there and then; with no connection it is asked
 * for again the next time the widget is drawn.
 */
object VerseWidgets {
    internal const val NEW_DAY = "app.recitation.widget.VERSE_NEW_DAY"

    /** What a tap on the widget asks the app for: the verse of the day, in its surah. Its place rides along as [SURAH] and [VERSE]. */
    const val OPEN_VERSE = "app.recitation.widget.OPEN_VERSE"
    const val SURAH = "surah"
    const val VERSE = "verse"

    private const val REQ_OPEN = 43
    private const val REQ_NEW_DAY = 44

    /** Under this height, in dp, a widget is one row of the home screen: the verse with its place beside it, and no heading or translation. */
    internal const val TALL_FROM = 100

    /** The room a widget is taken to have where the home screen doesn't say, in dp: four cells by two, as it is placed. */
    private const val WIDTH_DP = 250
    private const val HEIGHT_DP = 110

    /** The sizes the verse is tried at, largest first, in sp: the largest at which the whole of it fits is the one it is written at. */
    private val SIZES = listOf(26f, 24f, 22f, 20f, 18f, 16f)

    /**
     * What stands round the verse, in dp: the widget's margins at its sides and at its top and foot, and, at the usual
     * size of type, the heading's line, the place's, and a line of the translation.
     */
    private const val MARGIN_DP = 14f
    private const val EDGE_DP = 12f
    private const val LABEL_DP = 17f
    private const val PLACE_DP = 20f
    private const val LINE_DP = 18f

    /** The size the translation is written at, in sp, and the room the line said while waiting keeps over and under it, in dp: as the layout has them. */
    private const val TRANSLATION_SP = 13f
    private const val WAIT_EDGE_DP = 8f

    /** In one row: the size the place is written at, in sp, the row's margins at its top and foot (less than a taller widget's, for a line of the verse to have its height), the gap between the place and the verse, the least the verse is left across for the place to stand beside it, and what is kept back of the verse's room. */
    private const val PLACE_SP = 13f
    private const val ROW_EDGE_DP = 8f
    private const val GAP_DP = 12f
    private const val BESIDE_DP = 110f
    private const val SLACK_DP = 4f

    /** One thread for reading surahs: a widget is never drawn twice at once. */
    private val reading = Executors.newSingleThreadExecutor()

    /** Draws them all again, off the main thread, and sees to it that they are drawn again when the next day begins; [done] is called when they are. Nothing is done with none on the home screen. */
    fun refresh(context: Context, done: () -> Unit = {}) {
        val app = context.applicationContext
        if (ids(app).isEmpty()) return done()
        reading.execute {
            try {
                if (!draw(app)) {
                    // Its surah isn't on the phone: asked for now, and drawn again if it comes.
                    done()
                    val at = DailyVerse.of(LocalDate.now())
                    if (runCatching { runBlocking { QuranStore(app).surah(at.surah) } }.isSuccess) draw(app)
                    return@execute
                }
            } catch (_: Exception) {
                // A widget that can't be drawn is left as it was.
            }
            done()
        }
    }

    private fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, VerseWidget::class.java)) ?: IntArray(0)

    /** Draws every widget from what is on the phone, there and then; whether the verse's words were there to draw. */
    internal fun draw(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return true
        val today = today(context, LocalDate.now())
        for (id in ids(context)) {
            val options = manager.getAppWidgetOptions(id)
            // Held upright a widget is as narrow and as tall as it gets: the room it is sure to have across, and the most it has down.
            manager.updateAppWidget(id, views(context, today, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)))
        }
        wakeAtNewDay(context)
        return today.verse != null
    }

    /** The verse of [day] as the reader has chosen to see verses, if its surah is on the phone. */
    internal fun today(context: Context, day: LocalDate): DayVerse {
        val at = DailyVerse.of(day)
        val verse = runCatching {
            QuranStore(context).kept(at.surah)?.let { verses ->
                Extras.get(context).dress(
                    verses, at.surah, Script.MADINAH,
                    Settings.pack(context, Kind.MEANINGS) ?: Pack.ENGLISH, Settings.pack(context, Kind.TRANSLATION) ?: Pack.SAHEEH,
                ).getOrNull(at.verse - 1)
            }
        }.getOrNull()
        return DayVerse(at, verse)
    }

    /**
     * One widget's picture of [today]; [widthDp] is how wide it is sure to be and [heightDp] how tall (0 where the home
     * screen doesn't say).
     *
     * Two rows of the home screen or more, it is the heading, the verse, its translation and its place, one under
     * another. The verse is written at the largest of its sizes that leaves room for the whole of its translation,
     * and what the room won't hold goes in this order: the end of the translation, down to two lines of it; then the
     * translation; then the heading; and only then is the verse itself cut short, at its smallest size. One row, it is the verse with its place beside it, the place only where it leaves the verse
     * [BESIDE_DP] across.
     */
    internal fun views(context: Context, today: DayVerse, widthDp: Int = 0, heightDp: Int = 0): RemoteViews {
        val colors = StreakWidgets.colors(context)
        val density = context.resources.displayMetrics.density
        val width = if (widthDp > 0) widthDp else WIDTH_DP
        val height = if (heightDp > 0) heightDp else HEIGHT_DP
        val tall = height >= TALL_FROM
        val arabic = context.resources.configuration.locales[0].language == "ar"
        val place = placeOf(context, surahOf(today.at.surah), today.at.verse, arabic)
        val verse = today.verse
        // The app's own words are as large as the phone's setting makes them; the verse grows with it a little way only.
        val setting = context.resources.configuration.fontScale
        val sp = density * setting.coerceIn(1f, 1.3f)
        val words = verse?.words?.joinToString(" ") { it.madinah }.orEmpty()
        return RemoteViews(context.packageName, if (tall) R.layout.widget_verse else R.layout.widget_verse_row).apply {
            setInt(R.id.widget_verse_root, "setBackgroundResource", if (colors === StreakWidgets.Night) R.drawable.widget_ground_night else R.drawable.widget_ground)
            setTextViewText(R.id.widget_verse_place, place)
            setTextColor(R.id.widget_verse_place, colors.content)
            setViewVisibility(R.id.widget_verse_wait, if (verse == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_verse_words, if (verse == null) View.GONE else View.VISIBLE)
            if (verse == null) {
                // Its words aren't on the phone yet: its place, and that they are on their way.
                setTextViewText(R.id.widget_verse_wait, context.getString(R.string.widget_verse_wait))
                setTextColor(R.id.widget_verse_wait, colors.quiet)
                setContentDescription(R.id.widget_verse_root, context.getString(R.string.widget_verse_says, place, context.getString(R.string.widget_verse_wait)))
            } else {
                // Read aloud in everyday spelling, which a screen reader says better than the mushaf's.
                val said = verse.words.joinToString(" ") { it.everyday }
                setContentDescription(R.id.widget_verse_root, context.getString(R.string.widget_verse_says, place, listOf(said, verse.translation).filter { it.isNotEmpty() }.joinToString(". ")))
            }
            val inside = width - 2 * MARGIN_DP
            if (tall) {
                setTextColor(R.id.widget_verse_label, colors.quiet)
                // What is left for the verse down the widget once its place has its line, and once its heading has too.
                val bare = height - 2 * EDGE_DP - PLACE_DP * setting
                val headed = bare - LABEL_DP * setting
                // A pixel or two under the room across, which the home screen rounds its own way: the picture is never made smaller to fit.
                val across = ((inside * density).toInt() - 2).coerceAtLeast(1)
                // How many lines the translation comes to: the verse is written at the largest size that leaves room for all of
                // them, and where no size does, for two of them, with the rest cut short.
                val lines = if (verse != null && verse.translation.isNotEmpty()) linesOf(verse.translation, across, TRANSLATION_SP * density * setting) else 0
                val all = if (lines > 0) written(context, words, across, (headed - lines * LINE_DP * setting) * density, sp, colors.content, whole = true) else null
                val both = all ?: if (lines > 2) written(context, words, across, (headed - 2 * LINE_DP * setting) * density, sp, colors.content, whole = true) else null
                val under = both ?: if (verse != null) written(context, words, across, headed * density, sp, colors.content, whole = true) else null
                val shown = under ?: if (verse != null) written(context, words, across, bare * density, sp, colors.content, whole = false) else null
                setViewVisibility(R.id.widget_verse_label, if (verse == null || under != null) View.VISIBLE else View.GONE)
                // What is said while the verse's words are on their way has the lines there is room for, three at most.
                if (verse == null) setInt(R.id.widget_verse_wait, "setMaxLines", ((headed - WAIT_EDGE_DP) / (LINE_DP * setting)).toInt().coerceIn(1, 3))
                if (shown != null) setImageViewBitmap(R.id.widget_verse_words, shown)
                if (both != null && verse != null) {
                    setViewVisibility(R.id.widget_verse_translation, View.VISIBLE)
                    setTextViewText(R.id.widget_verse_translation, verse.translation)
                    setTextColor(R.id.widget_verse_translation, colors.quiet)
                    // All of it, or as many lines of it as the verse leaves room for.
                    setInt(R.id.widget_verse_translation, "setMaxLines", if (all != null) lines else ((headed - both.height / density) / (LINE_DP * setting)).toInt().coerceIn(2, lines))
                } else {
                    setViewVisibility(R.id.widget_verse_translation, View.GONE)
                }
            } else {
                // How wide the place is written, to know what it leaves the verse.
                val wide = TextPaint().apply { textSize = PLACE_SP * density * setting; typeface = Typeface.DEFAULT_BOLD }.measureText(place) / density
                val left = inside - wide - GAP_DP
                val beside = verse == null || left >= BESIDE_DP
                setViewVisibility(R.id.widget_verse_place, if (beside) View.VISIBLE else View.GONE)
                if (verse != null) {
                    // A little under what is left, so that the picture is never made smaller to fit.
                    val across = (((if (beside) left else inside) - SLACK_DP) * density).toInt().coerceAtLeast(1)
                    setImageViewBitmap(R.id.widget_verse_words, written(context, words, across, (height - 2 * ROW_EDGE_DP) * density - 1, sp, colors.content, whole = false))
                }
            }
            val open = Intent(context, MainActivity::class.java).setAction(OPEN_VERSE)
                .putExtra(SURAH, today.at.surah).putExtra(VERSE, today.at.verse).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setOnClickPendingIntent(R.id.widget_verse_root, PendingIntent.getActivity(context, REQ_OPEN, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }

    /** Where the verse is, in words: "Ash-Sharh 94:5", and in Arabic the surah's name and the verse's number. */
    internal fun placeOf(context: Context, surah: Surah?, verse: Int, arabic: Boolean): String = when {
        surah == null -> ""
        arabic -> context.getString(R.string.continue_place, surah.arabic, verse)
        else -> context.getString(R.string.verse_day_place, surah.latin, surah.number, verse)
    }

    /** How many lines [text] comes to in the phone's own type at [size] px, [across] px wide. */
    private fun linesOf(text: String, across: Int, size: Float): Int {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = size }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, across).build().lineCount
    }

    /**
     * [words] in the Madinah mushaf's font, from the right, [across] px wide and as tall as
     * they come to: at the largest of [SIZES] at which all of them fit in [down] px. Where
     * they fit at none, null if only the [whole] verse will do; otherwise at the smallest,
     * with as many lines as there is room for and the last cut short.
     */
    internal fun written(context: Context, words: String, across: Int, down: Float, sp: Float, color: Int, whole: Boolean): Bitmap? {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.uthmanic_hafs)
            this.color = color
        }
        fun laid(size: Float, lines: Int): StaticLayout {
            paint.textSize = size * sp
            return StaticLayout.Builder.obtain(words, 0, words.length, paint, across)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, LINE_HEIGHT).setIncludePad(true).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
        }
        val fits = SIZES.firstNotNullOfOrNull { size -> laid(size, Int.MAX_VALUE).takeIf { it.height <= down } }
        val layout = fits ?: if (whole) return null else {
            val one = laid(SIZES.last(), 1).height.coerceAtLeast(1)
            laid(SIZES.last(), (down / one).toInt().coerceAtLeast(1))
        }
        val bitmap = Bitmap.createBitmap(across, ceil(layout.height.toFloat()).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        layout.draw(Canvas(bitmap))
        return bitmap
    }

    /** How far apart the verse's lines stand, of what the font asks for: its marks over and under the letters need the room. */
    private const val LINE_HEIGHT = 1.0f

    private fun newDay(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REQ_NEW_DAY, Intent(context, VerseWidget::class.java).setAction(NEW_DAY), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    // Not to the minute, and the phone isn't woken for it: a widget is only looked at with the screen on.
    private fun wakeAtNewDay(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.set(AlarmManager.RTC, StreakWidgets.nextDay(LocalDate.now(), ZoneId.systemDefault()) + 1_000, newDay(context))
    }

    /** No widget is left: nothing is drawn at the start of a day. */
    internal fun rest(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(newDay(context))
    }
}
