package app.recitation

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.data.Appearance
import app.recitation.data.Recited
import app.recitation.data.Settings
import app.recitation.data.Stats
import app.recitation.data.Summary
import app.recitation.widget.StreakWidget
import app.recitation.widget.StreakWidgets
import app.recitation.widget.WidgetShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** The widget on the home screen: the days in a row as the ornament, drawn for the room it has and again when the run changes. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StreakWidgetTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val friday = LocalDate.of(2026, 12, 4)

    /** A week ending on [friday]: [counted] says which of its days counted, oldest first; [verses] were recited today, of a target of five. */
    private fun summary(streak: Int, counted: List<Boolean>, verses: Int = 0) = Summary(
        today = if (counted.last() && verses == 0) 120_000 else 0,
        week = counted.mapIndexed { i, did -> friday.minusDays((6 - i).toLong()) to if (did && (i < 6 || verses == 0)) 120_000L else 0L },
        allTime = 3_600_000, streak = streak, versesHeard = 300, surahsHeard = 12, best = 30,
        recited = List(7) { if (it == 6) Recited(verses, verses) else Recited() }, target = 5,
    )

    private val growing = summary(12, listOf(true, true, true, true, true, true, true), verses = 5)
    private val waiting = summary(4, listOf(false, false, true, true, true, true, false))
    private val none = summary(0, listOf(true, false, false, false, false, false, false))

    /** The widget as the home screen would show it at [widthDp] by [heightDp], kept as a picture. */
    private fun shown(picture: String, summary: Summary, widthDp: Int, heightDp: Int): View {
        val shape = StreakWidgets.shapeOf(widthDp, heightDp)
        val view = StreakWidgets.views(context, summary, shape, widthDp, heightDp).apply(context, FrameLayout(context))
        val density = context.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        view.layoutDirection = context.resources.configuration.layoutDirection
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/screens").mkdirs()
        File("build/screens/$picture.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return view
    }

    private fun text(view: View, id: Int): String = view.findViewById<TextView>(id).text.toString()

    @Test
    fun whatItShowsGoesByTheRoomItHas() {
        // One row of the home screen, two cells across; one row, three cells or more; two rows, narrow; two rows, wide. A home screen that gives no size gets the one it is placed as.
        assertEquals(WidgetShape.SMALL, StreakWidgets.shapeOf(140, 56))
        assertEquals(WidgetShape.SMALL, StreakWidgets.shapeOf(179, 56))
        assertEquals(WidgetShape.ROW, StreakWidgets.shapeOf(180, 56))
        assertEquals(WidgetShape.ROW, StreakWidgets.shapeOf(270, 56))
        assertEquals(WidgetShape.TALL, StreakWidgets.shapeOf(160, 160))
        assertEquals(WidgetShape.TALL, StreakWidgets.shapeOf(249, 100))
        assertEquals(WidgetShape.WIDE, StreakWidgets.shapeOf(250, 100))
        assertEquals(WidgetShape.TALL, StreakWidgets.shapeOf(0, 0))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun theDaysStarsAreAsLargeAsTheWidgetHasRoomFor() {
        Settings.setAppearance(context, Appearance.LIGHT)
        val density = context.resources.displayMetrics.density
        fun weekOf(picture: String, width: Int, height: Int): ImageView {
            val week = shown(picture, growing, width, height).findViewById<ImageView>(R.id.widget_week)
            // Whatever its size, it is shown as it was drawn, whole.
            assertTrue("$picture: drawn ${week.drawable.intrinsicWidth} x ${week.drawable.intrinsicHeight} in ${week.width} x ${week.height}", week.drawable.intrinsicWidth <= week.width && week.drawable.intrinsicHeight <= week.height)
            return week
        }
        // Made wider and taller, a widget has larger stars: more than the 16 dp they stopped at.
        val wide = weekOf("en-day-widget-wide", 300, 120).drawable.intrinsicHeight
        val large = weekOf("en-day-widget-wide-large", 420, 220).drawable.intrinsicHeight
        assertTrue("wide $wide, large $large", large > wide * 1.3f && large > (16 + 16) * density)
        // In one row, the wider the row the larger they are, up to what the row's height lets them be.
        val row = weekOf("en-day-widget-row", 270, 56).drawable.intrinsicHeight
        val long = weekOf("en-day-widget-row-long", 400, 56).drawable.intrinsicHeight
        assertTrue("row $row, long $long", long > row && long <= (56 - 12) * density)
        // Narrow and tall, they are held by the width.
        weekOf("en-day-widget-tall", 160, 170)
        weekOf("en-day-widget-tall-large", 240, 300)
    }

    @Test
    fun theDaysAreNamedInShortWhereThereIsRoomAndByTheirLettersWhereThereIsNot() {
        val days = java.time.DayOfWeek.entries
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), StreakWidgets.named(days, java.util.Locale.ENGLISH) { true })
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), StreakWidgets.named(days, java.util.Locale.ENGLISH) { it.length < 3 })
        // In Arabic a day's short name is the whole word, which no widget has room for seven of: its letter stands for it.
        val arabic = StreakWidgets.named(days, java.util.Locale.forLanguageTag("ar")) { it.length < 3 }
        assertTrue(arabic.toString(), arabic.all { it.length <= 2 } && arabic.toSet().size >= 6)
    }

    @Test
    fun itSaysWhetherTodayCountsYet() {
        assertEquals(R.string.widget_today_done, StreakWidgets.today(growing))
        assertEquals(R.string.widget_today_left, StreakWidgets.today(waiting))
        assertEquals(R.string.widget_none, StreakWidgets.today(none))
    }

    @Test
    fun theNextDayBeginsAtMidnightWhereThePhoneIs() {
        val beirut = ZoneId.of("Asia/Beirut")
        assertEquals(friday.plusDays(1).atStartOfDay(beirut).toInstant().toEpochMilli(), StreakWidgets.nextDay(friday, beirut))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun wideItHasTheOrnamentTheDaysWhetherTodayCountsAndTheWeek() {
        Settings.setAppearance(context, Appearance.LIGHT)
        val view = shown("en-day-widget-wide", growing, 300, 120)
        assertEquals("12", text(view, R.id.widget_count))
        assertEquals("days in a row", text(view, R.id.widget_label))
        assertEquals("Today counts.", text(view, R.id.widget_today))
        assertNotNull(view.findViewById<ImageView>(R.id.widget_ornament).drawable)
        assertNotNull(view.findViewById<ImageView>(R.id.widget_week).drawable)
        // Read out as one thing: the run, and whether today counts.
        assertEquals("12 days in a row. Today counts.", view.contentDescription.toString())
        // A day that doesn't count yet: the same, said so.
        val left = shown("en-day-widget-wide-waiting", waiting, 300, 120)
        assertEquals("4", text(left, R.id.widget_count))
        assertEquals("Recite or listen today to gild it.", text(left, R.id.widget_today))
        val seed = shown("en-day-widget-wide-none", none, 300, 120)
        assertEquals("0", text(seed, R.id.widget_count))
        assertEquals("Recite or listen today and it begins.", text(seed, R.id.widget_today))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun narrowItIsTheOrnamentOverTheDaysAndTheWeekAndInOneRowTheOrnamentBesideTheDays() {
        Settings.setAppearance(context, Appearance.LIGHT)
        val tall = shown("en-day-widget-tall", growing, 160, 170)
        assertEquals("12", text(tall, R.id.widget_count))
        assertNotNull(tall.findViewById<ImageView>(R.id.widget_week))
        assertNull(tall.findViewById<View>(R.id.widget_today))
        val small = shown("en-day-widget-small", waiting, 170, 56)
        assertEquals("4", text(small, R.id.widget_count))
        assertEquals("days in a row", text(small, R.id.widget_label))
        assertNull(small.findViewById<View>(R.id.widget_week))
        // One day is a day.
        assertEquals("day in a row", text(shown("en-day-widget-small-one", summary(1, listOf(false, false, false, false, false, false, true)), 170, 56), R.id.widget_label))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun inOneRowThreeCellsAcrossItHasTheWeekBesideTheDays() {
        Settings.setAppearance(context, Appearance.LIGHT)
        // Three cells of a home screen with four across, and of one with five: the week is there in both, drawn smaller where the row is shorter.
        for ((picture, width) in listOf("en-day-widget-row" to 270, "en-day-widget-row-narrow" to 190)) {
            val row = shown(picture, growing, width, 56)
            assertEquals("12", text(row, R.id.widget_count))
            val week = row.findViewById<ImageView>(R.id.widget_week)
            assertNotNull(week.drawable)
            // The whole week is inside the widget, after the number, with room on both sides of it.
            val count = row.findViewById<View>(R.id.widget_count)
            assertTrue("week from ${week.left} to ${week.right} in ${row.width}, the number ends at ${count.right}", week.left >= count.right && week.right <= row.width && week.width > 0)
            // It was drawn for the room it has, so it is shown as drawn, not made smaller: the days' names under their marks stay as large as they were written.
            val density = context.resources.displayMetrics.density
            assertTrue("drawn ${week.drawable.intrinsicWidth} x ${week.drawable.intrinsicHeight} in ${week.width} x ${week.height}", week.drawable.intrinsicWidth <= week.width && week.drawable.intrinsicHeight <= week.height)
            assertTrue("${week.drawable.intrinsicHeight}", week.drawable.intrinsicHeight > 20 * density)
            // What the number counts is said to a screen reader, there being no room to write it.
            assertNull(row.findViewById<View>(R.id.widget_label))
            assertEquals("12 days in a row. Today counts.", row.contentDescription.toString())
        }
    }

    @Test
    @Config(qualifiers = "ar-rLB-w411dp-h891dp-night-420dpi")
    fun inArabicByNightItReadsFromTheRight() {
        Settings.setAppearance(context, Appearance.DARK)
        val wide = shown("ar-night-widget-wide", growing, 300, 120)
        assertEquals("يوماً على التوالي", text(wide, R.id.widget_label))
        assertEquals("اليوم محسوب.", text(wide, R.id.widget_today))
        // The ornament is at the right, where reading starts.
        assertTrue(wide.findViewById<View>(R.id.widget_ornament).left > wide.findViewById<View>(R.id.widget_count).left)
        shown("ar-night-widget-tall", waiting, 160, 170)
        shown("ar-night-widget-small", waiting, 170, 56)
        // In one row with the week, the week is at the left, the end reading goes to.
        val row = shown("ar-night-widget-row", waiting, 270, 56)
        assertTrue(row.findViewById<View>(R.id.widget_week).right <= row.findViewById<View>(R.id.widget_count).left)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun aWidgetOnTheHomeScreenGrowsWhenAVerseIsRecitedAndIsDrawnAgainWhenTheNextDayBegins() {
        val manager = AppWidgetManager.getInstance(context)
        val shadow = shadowOf(manager)
        val id = shadow.createWidget(StreakWidget::class.java, R.layout.widget_streak_tall)
        val stats = Stats.get(context)
        StreakWidgets.refresh(context)
        val before = stats.listening.value.summary(LocalDate.now())
        assertEquals(before.streak.toString(), text(shadow.getViewFor(id), R.id.widget_count))
        // A verse recited to the phone: the day counts, and the widget says so without being asked.
        stats.recited(sound = true)
        val after = stats.listening.value.summary(LocalDate.now())
        assertTrue(after.todayDone && after.streak >= 1)
        assertEquals(after.streak.toString(), text(shadow.getViewFor(id), R.id.widget_count))
        // And it is to be drawn again at the start of tomorrow, without waking the phone for it.
        val alarm = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.single()
        assertEquals(AlarmManager.RTC, alarm.type)
        assertEquals(StreakWidgets.nextDay(LocalDate.now(), ZoneId.systemDefault()) + 1_000, alarm.triggerAtMs)
        // With the last widget gone, nothing is left to draw then.
        StreakWidgets.rest(context)
        assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
    }

    @Test
    fun withNoWidgetOnTheHomeScreenNothingIsDrawnOrSet() {
        StreakWidgets.refresh(context)
        assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
    }
}
