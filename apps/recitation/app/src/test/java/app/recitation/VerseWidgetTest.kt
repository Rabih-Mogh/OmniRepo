package app.recitation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.surahOf
import app.recitation.data.Appearance
import app.recitation.data.DailyVerse
import app.recitation.data.Settings
import app.recitation.data.Verse
import app.recitation.data.VerseRef
import app.recitation.data.Word
import app.recitation.widget.DayVerse
import app.recitation.widget.VerseWidgets
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** The widget on the home screen with the verse of the day: what it shows goes by the room it has, and by whether the verse's surah is on the phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerseWidgetTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun verse(translation: String, vararg words: String) = Verse(words.map { Word(it, "", it) }, translation)

    /** Ash-Sharh 94:5: four words. */
    private val ease = DayVerse(VerseRef(94, 5), verse("For indeed, with hardship [will be] ease.", "فَإِنَّ", "مَعَ", "ٱلۡعُسۡرِ", "يُسۡرًا"))

    /** Al-Baqarah 2:153: a verse of middling length. */
    private val patience = DayVerse(
        VerseRef(2, 153),
        verse(
            "O you who have believed, seek help through patience and prayer. Indeed, Allah is with the patient.",
            "يَٰٓأَيُّهَا", "ٱلَّذِينَ", "ءَامَنُواْ", "ٱسۡتَعِينُواْ", "بِٱلصَّبۡرِ", "وَٱلصَّلَوٰةِۚ", "إِنَّ", "ٱللَّهَ", "مَعَ", "ٱلصَّٰبِرِينَ",
        ),
    )

    /** As long as a verse of the list gets: twenty-five words. */
    private val long = DayVerse(
        VerseRef(2, 186),
        Verse(List(25) { patience.verse!!.words[it % 10] }, "A translation as long as the verse is, which runs on over a good many lines and has to be cut short somewhere where there is not the room for all of it."),
    )

    /** The widget as the home screen would show it at [widthDp] by [heightDp], kept as a picture. */
    private fun shown(picture: String, today: DayVerse, widthDp: Int, heightDp: Int): View {
        val view = VerseWidgets.views(context, today, widthDp, heightDp).apply(context, FrameLayout(context))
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

    /** Whether the translation is all there, none of it cut short. */
    private fun whole(view: View): Boolean = view.findViewById<TextView>(R.id.widget_verse_translation).layout.let { it.getEllipsisCount(it.lineCount - 1) == 0 }

    private fun text(view: View, id: Int): String = view.findViewById<TextView>(id).text.toString()
    private fun seen(view: View, id: Int): Boolean = view.findViewById<View>(id)?.visibility == View.VISIBLE

    /** Everything the widget shows stands inside it, one thing under another, none cut off at the foot. */
    private fun assertAllInside(picture: String, view: View) {
        val shown = listOf(R.id.widget_verse_label, R.id.widget_verse_words, R.id.widget_verse_wait, R.id.widget_verse_translation, R.id.widget_verse_place)
            .mapNotNull { view.findViewById<View>(it) }.filter { it.visibility == View.VISIBLE }
        for (each in shown) assertTrue("$picture: ${context.resources.getResourceEntryName(each.id)} ${each.top}..${each.bottom} in ${view.height}", each.top >= 0 && each.bottom <= view.height && each.height > 0)
        // No line of the app's own words is cut off at its foot, and the translation is cut short only where the test says it may be.
        for (each in shown.filterIsInstance<TextView>()) {
            assertTrue("$picture: ${context.resources.getResourceEntryName(each.id)} lines ${each.layout.height} in ${each.height}", each.layout.height <= each.height - each.paddingTop - each.paddingBottom)
        }
        val words = view.findViewById<ImageView>(R.id.widget_verse_words)
        if (words.visibility == View.VISIBLE) {
            // The verse is shown as it was drawn, whole and not made smaller.
            assertTrue("$picture: drawn ${words.drawable.intrinsicWidth} x ${words.drawable.intrinsicHeight} in ${words.width} x ${words.height}", words.drawable.intrinsicWidth <= words.width && words.drawable.intrinsicHeight <= words.height)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun inTwoRowsOfAPhonesHomeScreenItHasTheVerseItsTranslationAndWhereItIsFrom() {
        Settings.setAppearance(context, Appearance.LIGHT)
        val view = shown("en-day-widget-verse", ease, 300, 190)
        assertAllInside("placed", view)
        assertTrue(seen(view, R.id.widget_verse_label) && seen(view, R.id.widget_verse_words) && seen(view, R.id.widget_verse_translation))
        assertTrue(!seen(view, R.id.widget_verse_wait))
        assertEquals("Verse of the day", text(view, R.id.widget_verse_label))
        assertEquals("For indeed, with hardship [will be] ease.", text(view, R.id.widget_verse_translation))
        assertEquals("${surahOf(94)!!.latin} 94:5", text(view, R.id.widget_verse_place))
        // A screen reader is told all of it as one thing.
        val says = view.contentDescription.toString()
        assertTrue(says, says.startsWith("Verse of the day. ${surahOf(94)!!.latin} 94:5.") && says.endsWith("For indeed, with hardship [will be] ease."))
        // A verse of middling length has its translation there too.
        val middling = shown("en-day-widget-verse-middling", patience, 300, 190)
        assertAllInside("middling", middling)
        assertTrue(seen(middling, R.id.widget_verse_label) && seen(middling, R.id.widget_verse_translation) && whole(middling))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whatTheRoomWillNotHoldGoesInOrderTheTranslationThenTheHeadingAndTheVerseLast() {
        Settings.setAppearance(context, Appearance.LIGHT)
        // The least room it is placed in, 250 by 110 dp. A short verse: the heading, the verse and its place, the translation gone.
        val short = shown("en-day-widget-verse-least", ease, 250, 110)
        assertAllInside("least, short", short)
        assertTrue(seen(short, R.id.widget_verse_label) && seen(short, R.id.widget_verse_words) && !seen(short, R.id.widget_verse_translation))
        // A verse of ten words: the heading goes too, and the whole verse is there, on two lines.
        val middling = shown("en-day-widget-verse-least-middling", patience, 250, 110)
        assertAllInside("least, middling", middling)
        assertTrue(!seen(middling, R.id.widget_verse_label) && !seen(middling, R.id.widget_verse_translation))
        val density = context.resources.displayMetrics.density
        // Ten words don't go on one line of 222 dp at any of its sizes, and a line at the smallest is under 30 dp.
        val drawn = middling.findViewById<ImageView>(R.id.widget_verse_words).drawable.intrinsicHeight
        assertTrue("two lines: $drawn", drawn > 30 * density)
        // The longest the list has: only there is the verse cut short, and its place is still under it.
        val cut = shown("en-day-widget-verse-least-long", long, 250, 110)
        assertAllInside("least, long", cut)
        assertTrue(seen(cut, R.id.widget_verse_words) && seen(cut, R.id.widget_verse_place) && !seen(cut, R.id.widget_verse_label))
        // Made taller and wider, it is whole, with its heading and its translation.
        val roomy = shown("en-day-widget-verse-long-large", long, 330, 260)
        assertAllInside("long, large", roomy)
        assertTrue(seen(roomy, R.id.widget_verse_label) && seen(roomy, R.id.widget_verse_translation))
        // In a widget of three rows there is room for all of both.
        val large = shown("en-day-widget-verse-long-larger", long, 330, 330)
        assertAllInside("long, larger", large)
        assertTrue(seen(large, R.id.widget_verse_translation) && whole(large))
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun inOneRowOfTheHomeScreenItIsTheVerseWithItsPlaceBesideItWhereThereIsRoom() {
        Settings.setAppearance(context, Appearance.LIGHT)
        val row = shown("en-day-widget-verse-row", ease, 300, 56)
        assertAllInside("row", row)
        assertTrue(seen(row, R.id.widget_verse_words) && seen(row, R.id.widget_verse_place))
        assertNull(row.findViewById<View>(R.id.widget_verse_label))
        // The place at the side reading starts from, the verse after it.
        val place = row.findViewById<View>(R.id.widget_verse_place)
        val words = row.findViewById<View>(R.id.widget_verse_words)
        assertTrue("place ${place.left}..${place.right}, words ${words.left}..${words.right}", place.right <= words.left)
        // A longer verse there is one line of it, cut short.
        assertAllInside("row, middling", shown("en-day-widget-verse-row-middling", patience, 300, 56))
        // Narrow, the verse has the row to itself.
        val narrow = shown("en-day-widget-verse-row-narrow", ease, 180, 56)
        assertAllInside("row, narrow", narrow)
        assertTrue(seen(narrow, R.id.widget_verse_words) && !seen(narrow, R.id.widget_verse_place))
        // While the verse's words are on their way the row says so, beside the place.
        val waiting = shown("en-day-widget-verse-row-waiting", DayVerse(VerseRef(94, 5), null), 300, 56)
        assertTrue(seen(waiting, R.id.widget_verse_wait) && seen(waiting, R.id.widget_verse_place) && !seen(waiting, R.id.widget_verse_words))
    }

    @Test
    fun theVerseIsWrittenAtTheLargestSizeThatFitsAndNotAtAllWhereTheWholeOfItMust() {
        val words = patience.verse!!.words.joinToString(" ") { it.madinah }
        val density = context.resources.displayMetrics.density
        val across = (222 * density).toInt()
        // The more room down, the taller it is written, and never taller than the room.
        val little = VerseWidgets.written(context, words, across, 60 * density, density, 0xFF000000.toInt(), whole = true)
        val much = VerseWidgets.written(context, words, across, 200 * density, density, 0xFF000000.toInt(), whole = true)
        assertNotNull(much)
        assertTrue(much!!.height <= 200 * density && much.width == across)
        if (little != null) assertTrue("little ${little.height}, much ${much.height}", little.height <= 60 * density && little.height <= much.height)
        // No room for the whole of it at any size: nothing where only the whole will do, and as many lines as fit where a part will.
        assertNull(VerseWidgets.written(context, words, across, 12 * density, density, 0xFF000000.toInt(), whole = true))
        val part = VerseWidgets.written(context, words, across, 12 * density, density, 0xFF000000.toInt(), whole = false)
        assertNotNull(part)
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-420dpi")
    fun inArabicAndByNightItNamesTheSurahInArabic() {
        Settings.setAppearance(context, Appearance.DARK)
        val view = shown("ar-night-widget-verse", patience, 300, 190)
        assertAllInside("arabic", view)
        assertEquals("آية اليوم", text(view, R.id.widget_verse_label))
        // The whole of the translation is under the verse, which is written smaller to leave it the room.
        assertTrue(seen(view, R.id.widget_verse_translation) && whole(view))
        val place = text(view, R.id.widget_verse_place)
        assertTrue(place, surahOf(2)!!.arabic in place && surahOf(2)!!.latin !in place)
        Settings.setAppearance(context, Appearance.LIGHT)
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-420dpi")
    fun whereTheVersesSurahIsNotOnThePhoneItSaysWhereTheVerseIsAndThatItsWordsAreOnTheirWay() {
        Settings.setAppearance(context, Appearance.LIGHT)
        val day = LocalDate.of(2026, 12, 29)
        val at = DailyVerse.of(day)
        File(context.filesDir, "quran").deleteRecursively()
        val waiting = VerseWidgets.today(context, day)
        assertEquals(at, waiting.at)
        assertNull(waiting.verse)
        val view = shown("en-day-widget-verse-waiting", waiting, 250, 110)
        assertAllInside("waiting", view)
        assertTrue(seen(view, R.id.widget_verse_wait) && !seen(view, R.id.widget_verse_words) && !seen(view, R.id.widget_verse_translation))
        assertEquals("${surahOf(at.surah)!!.latin} ${at.surah}:${at.verse}", text(view, R.id.widget_verse_place))

        // Once the surah is kept, the verse is read from it: its own verse, by its number.
        val kept = JSONArray()
        repeat(surahOf(at.surah)!!.verses) { i ->
            val word = JSONArray().put("كلمة").put("word").put("كلمة${i + 1}").put("").put("")
            kept.put(JSONObject().put("w", JSONArray().put(word)).put("t", "Translation of verse ${i + 1}"))
        }
        File(context.filesDir, "quran").mkdirs()
        File(context.filesDir, "quran/${at.surah}.v2.json").writeText(kept.toString())
        val here = VerseWidgets.today(context, day)
        assertEquals("Translation of verse ${at.verse}", here.verse?.translation)
        assertEquals("كلمة${at.verse}", here.verse?.words?.single()?.madinah)
        File(context.filesDir, "quran").deleteRecursively()
    }
}
