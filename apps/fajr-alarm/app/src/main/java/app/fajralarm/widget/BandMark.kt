package app.fajralarm.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import app.fajralarm.core.DayStrip
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.StripPiece
import app.fajralarm.core.StripRows
import app.fajralarm.core.StripShape
import kotlin.math.max
import kotlin.math.min

/** The day as a strip in the widgets, as on the app's first page. */
internal object BandMark {

    /**
     * The strip as two pictures of one size, one over the other. Both are white and are
     * tinted where they are shown: [plain] in the colour of the widget's text, [lit] in its
     * highlight colour. Only the prayer whose time is on is in [lit].
     */
    class Layers(val plain: Bitmap, val lit: Bitmap)

    /**
     * The icons over the strip: how big, how far over it, how many [rows] of them there may
     * be, and the drawing of each. With two rows an icon that would touch another stands
     * over it; with one it is left out.
     */
    class Icons(val sizePx: Int, val gapPx: Int, val rows: Int = 2, val of: (PrayerTime) -> Drawable?)

    /**
     * The clock times under the strip: the room they have, how big they are written, and
     * each with the share of the day it is at. One that is [Time.lit] is the start of the
     * prayer whose time is on, one that is [Time.counted] is what the countdown runs to,
     * and one that is a [Time.mark] is a moment's and not a length's.
     */
    class Times(val heightPx: Int, val textPx: Float, val of: List<Time>)

    class Time(val text: String, val share: Float, val lit: Boolean, val counted: Boolean, val mark: Boolean = false)

    // How solid each part is, out of 255.
    private const val GONE_BY = 255
    private const val AHEAD = 95
    private const val PASSED = 100
    private const val TO_COME = 48
    private const val HATCH_GROUND = 26
    private const val HATCH_LINE = 140
    private const val HATCH_LINE_LIT = 175
    private const val HATCH_LINE_TO_COME = 80
    private const val MORNING = 100
    private const val ICON = 150
    private const val TIME = 170
    private const val TRACK = 48
    private const val WAITED = 150
    private const val DAY = 24
    private const val OUTLINE_PASSED = 150
    private const val OUTLINE_TO_COME = 100
    private const val INNER = 235
    private const val INNER_PASSED = 170
    private const val MOMENT = 220
    private const val TICK = 80
    private const val TICK_SIX = 150

    /**
     * The day from midnight to midnight, every hour as wide as the next, [bandPx] high:
     * each prayer on [strip] a length as long as its time, at its own place on the clock.
     * With [on], the prayer whose time it is at [nowMinutes] is in the highlight colour:
     * what has gone by of it solid, what is still ahead of it paler. The lengths before it
     * are quiet and those to come quieter still, with a mark at now that stands clear of
     * the strip. Where a prayer is counted down to a point inside its time the length is
     * hatched after that point. The morning, when no prayer's time is on, is a row of dots,
     * or Duha in outline; the last third of the night is a line inside the night; Imsak,
     * sunrise and midnight are marks across the strip. Under it is a tick for every six
     * hours, and one for each hour where they have room. A time taken off leaves its place
     * empty, on the faint line that is the whole day.
     *
     * Nothing is moved along to make room. With [icons] each time's icon is over where it
     * starts. One that would touch another stands in a second row over it, which makes the
     * pictures higher, or is left out where there may be only one row: the icon of the
     * prayer that is on has its place first, then the other lengths', then the marks'. With [times] the clock times are under the strip, each where it
     * is: one that would touch another is left out, what the count runs to first of all.
     * With [rtl] the day runs from the right.
     *
     * The pictures say how many dots to the inch they were drawn for, so that a view as
     * high as its picture is as high as was meant.
     */
    fun draw(
        strip: DayStrip,
        nowMinutes: Float,
        widthPx: Int,
        bandPx: Int,
        rtl: Boolean,
        on: Boolean,
        densityDpi: Int,
        icons: Icons? = null,
        times: Times? = null,
    ): Layers {
        val width = max(widthPx, 1).toFloat()
        val height = max(bandPx, 1).toFloat()
        val thick = height * 0.5f
        val gap = max(height / 8f, 1f)
        val at = nowMinutes.coerceIn(0f, DayStrip.DAY)
        fun along(minutes: Float) = width * minutes / DayStrip.DAY
        fun x(minutes: Float) = if (rtl) width - along(minutes) else along(minutes)
        /** Whether a length's time is on: up to the point it is counted down to, after which the wait is for the next prayer. */
        fun isOn(piece: StripPiece) =
            on && piece.shape == StripShape.LENGTH && at >= piece.from && at < (piece.chosen ?: piece.to)

        // Where the icons go: each where its time starts, or over its mark. Two may stand edge to edge, but not over each other.
        val marked = strip.pieces.filter { it.starts }.map { Triple(it.prayer, it.from, it) } + strip.marks.map { Triple(it.prayer, it.at, null) }
        val places = icons?.let { set ->
            StripRows.place(
                width, marked.map { (_, minutes, piece) -> along(minutes) + if (piece == null) -set.sizePx / 2f else gap / 2 },
                marked.map { set.sizePx.toFloat() },
                marked.map { (_, _, piece) ->
                    when {
                        piece == null -> 2
                        isOn(piece) -> 0
                        else -> 1
                    }
                },
                rows = set.rows, gap = 0f,
            )
        }
        val rows = max((places?.maxOfOrNull { it?.row ?: -1 } ?: -1) + 1, 1)
        val between = gap.toInt()
        val lift = icons?.let { (rows - 1) * (it.sizePx + between) } ?: 0
        val over = icons?.let { it.sizePx + it.gapPx + lift } ?: 0

        val layers = layers(widthPx, max(bandPx, 1) + over + (times?.heightPx ?: 0), densityDpi)
        val plain = Canvas(layers.plain)
        val lit = Canvas(layers.lit)
        val top = over + (height - thick) / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        /** Fills the strip between two minutes of the day. */
        fun Canvas.fill(from: Float, to: Float, alpha: Int) {
            if (to <= from) return
            paint.color = Color.argb(alpha, 255, 255, 255)
            drawRect(min(x(from), x(to)), top, max(x(from), x(to)), top + thick, paint)
        }
        /** Slanted lines over the strip between two minutes of the day; a stretch too short for lines is just faint. */
        fun Canvas.hatch(from: Float, to: Float, alpha: Int) {
            if (to <= from) return
            val left = min(x(from), x(to))
            val right = max(x(from), x(to))
            if (right - left < thick * 2) {
                paint.color = Color.argb(alpha / 2, 255, 255, 255)
                drawRect(left, top, right, top + thick, paint)
                return
            }
            save()
            clipRect(left, top, right, top + thick)
            paint.color = Color.argb(HATCH_GROUND, 255, 255, 255)
            drawRect(left, top, right, top + thick, paint)
            paint.color = Color.argb(alpha, 255, 255, 255)
            paint.strokeWidth = max(thick / 4f, 1f)
            var line = left - thick
            while (line < right) {
                drawLine(line, top + thick, line + thick * 0.7f, top, paint)
                line += thick * 0.9f
            }
            restore()
        }
        /** A piece's own shape: round at an end that is its own, with a little left off it, and square where it is cut at midnight. */
        fun shape(piece: StripPiece): Path? {
            val leftOwn = if (rtl) piece.ends else piece.starts
            val rightOwn = if (rtl) piece.starts else piece.ends
            val left = min(x(piece.from), x(piece.to)) + if (leftOwn) gap / 2 else 0f
            val right = max(x(piece.from), x(piece.to)) - if (rightOwn) gap / 2 else 0f
            if (right <= left) return null
            val l = if (leftOwn) thick / 2 else 0f
            val r = if (rightOwn) thick / 2 else 0f
            return Path().apply {
                addRoundRect(RectF(left, top, right, top + thick), floatArrayOf(l, l, r, r, r, r, l, l), Path.Direction.CW)
            }
        }

        // The whole day, faintly, so that a time taken off leaves its place to be seen.
        paint.color = Color.argb(DAY, 255, 255, 255)
        plain.drawRect(0f, top, width, top + thick, paint)
        // The morning between sunrise and Dhuhr.
        strip.morning?.let { morning ->
            val a = min(x(morning.from), x(morning.to))
            val b = max(x(morning.from), x(morning.to))
            if (b - a > thick * 3) {
                paint.color = Color.argb(MORNING, 255, 255, 255)
                var dot = a + thick * 1.2f
                while (dot < b - thick) {
                    plain.drawCircle(dot, over + height / 2, thick / 4.5f, paint)
                    dot += thick * 1.4f
                }
            }
        }
        strip.pieces.forEach { piece ->
            val gone = piece.to <= at
            when (piece.shape) {
                StripShape.LENGTH -> {
                    val shape = shape(piece) ?: return@forEach
                    val chosen = piece.chosen ?: piece.to
                    val isOn = isOn(piece)
                    val canvas = if (isOn) lit else plain
                    // Its own place is cleared of the day's faint line first, so that the two don't add up.
                    plain.drawPath(shape, clear)
                    canvas.save()
                    canvas.clipPath(shape)
                    if (isOn) {
                        canvas.fill(piece.from, at, GONE_BY)
                        canvas.fill(at, chosen, AHEAD)
                        canvas.hatch(chosen, piece.to, HATCH_LINE_LIT)
                    } else {
                        canvas.fill(piece.from, chosen, if (chosen <= at) PASSED else TO_COME)
                        canvas.hatch(chosen, piece.to, if (chosen <= at) HATCH_LINE else HATCH_LINE_TO_COME)
                    }
                    canvas.restore()
                }
                // Duha: a length that is only its outline.
                StripShape.OUTLINE -> shape(piece)?.let { shape ->
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(thick / 5f, 1f)
                    paint.color = Color.argb(if (gone) OUTLINE_PASSED else OUTLINE_TO_COME, 255, 255, 255)
                    plain.drawPath(shape, clear)
                    plain.drawPath(shape, paint)
                    paint.style = Paint.Style.FILL
                }
                // The last third of the night: a line inside the night, with a little cleared round it to stand clear of Isha.
                StripShape.INNER -> {
                    val left = min(x(piece.from), x(piece.to)) + gap / 2
                    val right = max(x(piece.from), x(piece.to)) - gap / 2
                    if (right <= left) return@forEach
                    val line = max(thick * 0.3f, 1f)
                    val room = max(thick * 0.14f, 1f)
                    val middle = over + height / 2
                    val channel = RectF(left - room, middle - line / 2 - room, right + room, middle + line / 2 + room)
                    plain.drawRoundRect(channel, line / 2 + room, line / 2 + room, clear)
                    lit.drawRoundRect(channel, line / 2 + room, line / 2 + room, clear)
                    paint.color = Color.argb(if (gone) INNER_PASSED else INNER, 255, 255, 255)
                    plain.drawRoundRect(RectF(left, middle - line / 2, right, middle + line / 2), line / 2, line / 2, paint)
                }
                StripShape.MARK -> Unit
            }
        }
        // Imsak, sunrise and midnight: a thin mark across the strip, with a little cleared either side of it.
        strip.marks.forEach { moment ->
            val half = max(height * 0.05f, 0.5f)
            val room = half + max(height * 0.08f, 1f)
            val reach = (height - thick) / 4
            val place = x(moment.at).coerceIn(half, width - half)
            plain.drawRect(place - room, top - reach, place + room, top + thick + reach, clear)
            lit.drawRect(place - room, top - reach, place + room, top + thick + reach, clear)
            paint.color = Color.argb(MOMENT, 255, 255, 255)
            plain.drawRect(place - half, top - reach, place + half, top + thick + reach, paint)
        }
        // The hours, in the room under the strip: a tick every six, and one for each hour where they aren't crowded.
        val tick = max(height / 14f, 1f)
        val room = (height - thick) / 2
        val hourly = width / 24f >= tick * 4
        for (hour in 0..24) {
            val six = hour % 6 == 0
            if (!six && !hourly) continue
            val left = (x(hour * 60f) - tick / 2).coerceIn(0f, width - tick)
            paint.color = Color.argb(if (six) TICK_SIX else TICK, 255, 255, 255)
            plain.drawRect(left, top + thick + room * 0.3f, left + tick, top + thick + room * (if (six) 1f else 0.65f), paint)
        }

        // The icons, the one of the prayer that is on in the highlight colour.
        if (icons != null && places != null) {
            marked.forEachIndexed { i, (prayer, _, piece) ->
                val place = places[i] ?: return@forEachIndexed
                val left = (if (rtl) width - place.start - icons.sizePx else place.start).toInt()
                val iconTop = (rows - 1 - place.row) * (icons.sizePx + between)
                val isOn = piece != null && isOn(piece)
                icons.of(prayer)?.mutate()?.let { icon ->
                    icon.setBounds(left, iconTop, left + icons.sizePx, iconTop + icons.sizePx)
                    icon.alpha = if (isOn) 255 else ICON
                    icon.draw(if (isOn) lit else plain)
                    icon.alpha = 255
                }
            }
        }

        // Now: a mark the full height of the strip, with a little cleared either side of it.
        val markHalf = max(height * 0.09f, 1f)
        val clearHalf = markHalf + max(height * 0.14f, 1f)
        val nowX = x(at).coerceIn(markHalf, width - markHalf)
        plain.drawRect(nowX - clearHalf, over.toFloat(), nowX + clearHalf, over + height, clear)
        lit.drawRect(nowX - clearHalf, over.toFloat(), nowX + clearHalf, over + height, clear)
        paint.color = Color.WHITE
        plain.drawRect(nowX - markHalf, over.toFloat(), nowX + markHalf, over + height, paint)

        // The clock times, each starting under its place: what the count runs to has its place first, then the
        // start of the prayer that is on, then the other lengths, then the marks.
        times?.let { set ->
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = set.textPx
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val widths = set.of.map { text.measureText(it.text) }
            val lefts = StripRows.place(
                width, set.of.map { width * it.share }, widths,
                set.of.map {
                    when {
                        it.counted -> 0
                        it.lit -> 1
                        it.mark -> 3
                        else -> 2
                    }
                },
                rows = 1, gap = set.textPx * 0.45f,
            )
            val baseline = over + height + set.heightPx - text.fontMetrics.descent
            set.of.forEachIndexed { i, time ->
                val left = lefts[i]?.start ?: return@forEachIndexed
                text.color = Color.argb(if (time.lit || time.counted) 255 else TIME, 255, 255, 255)
                (if (time.lit) lit else plain).drawText(time.text, if (rtl) width - left - widths[i] else left, baseline, text)
            }
        }
        return layers
    }

    /**
     * One line for a widget of one cell: how much has gone by, as a [share], of what the
     * countdown is counting. With [on] that is a prayer's time and is in the highlight
     * colour; otherwise it is the wait for the next prayer, in the colour of the text.
     */
    fun progress(share: Float, widthPx: Int, heightPx: Int, rtl: Boolean, on: Boolean, densityDpi: Int): Layers {
        val layers = layers(widthPx, heightPx, densityDpi)
        val width = layers.plain.width.toFloat()
        val height = layers.plain.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val gone = width * share.coerceIn(0f, 1f)
        fun Canvas.length(from: Float, to: Float, alpha: Int) {
            if (to <= from) return
            paint.color = Color.argb(alpha, 255, 255, 255)
            save()
            clipPath(Path().apply { addRoundRect(RectF(0f, 0f, width, height), height / 2, height / 2, Path.Direction.CW) })
            if (rtl) drawRect(width - to, 0f, width - from, height, paint) else drawRect(from, 0f, to, height, paint)
            restore()
        }
        Canvas(layers.plain).apply {
            length(gone, width, TRACK)
            if (!on) length(0f, gone, WAITED)
        }
        if (on) Canvas(layers.lit).length(0f, gone, GONE_BY)
        return layers
    }

    private fun layers(widthPx: Int, heightPx: Int, densityDpi: Int): Layers {
        fun picture() = Bitmap.createBitmap(max(widthPx, 1), max(heightPx, 1), Bitmap.Config.ARGB_8888).apply { density = densityDpi }
        return Layers(picture(), picture())
    }
}
