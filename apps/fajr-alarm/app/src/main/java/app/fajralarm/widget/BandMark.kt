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
import app.fajralarm.core.BandLabels
import app.fajralarm.core.DayBand
import app.fajralarm.core.PrayerTime
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.min

/** The day as a band in the Current prayer widget, as on the app's first page. */
internal object BandMark {

    /**
     * The band as two pictures of one size, one over the other. Both are white and are
     * tinted where they are shown: [plain] in the colour of the widget's text, [lit] in its
     * highlight colour. Only the prayer whose time is on is in [lit].
     */
    class Layers(val plain: Bitmap, val lit: Bitmap)

    /** The prayers' icons over the band: how big, how far over it, and the drawing of each. */
    class Icons(val sizePx: Int, val gapPx: Int, val of: (PrayerTime) -> Drawable?)

    /**
     * The clock times under the band: the room they have, how big they are written, and each
     * with the share of the day it is at. One that is [Time.lit] is the start of the prayer
     * whose time is on, and one that is [Time.counted] is what the countdown runs to.
     */
    class Times(val heightPx: Int, val textPx: Float, val of: List<Time>)

    class Time(val text: String, val share: Float, val lit: Boolean, val counted: Boolean)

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

    /**
     * The day from one Fajr to the next: each of the five prayers a length of it as long
     * as its time, [bandPx] high. With [on], the prayer whose time it is at [now] is in the
     * highlight colour: what has gone by of it solid, what is still ahead of it paler. The
     * prayers before it are quiet and those to come quieter still, with a mark at [now]
     * that stands clear of the band. Where a prayer is counted down to a point inside its
     * time the band is hatched after that point. The morning, when no prayer's time is on,
     * is a row of dots. With [icons] each prayer's icon is over where its length starts,
     * moved along where two would touch. With [times] the clock times are under it, each
     * where it is on the band: one that would crowd the one before is moved along a little
     * or left out. With [rtl] the day runs from the right.
     *
     * The pictures say how many dots to the inch they were drawn for, so that a view as
     * high as its picture is as high as was meant.
     */
    fun draw(
        band: DayBand,
        now: ZonedDateTime,
        widthPx: Int,
        bandPx: Int,
        rtl: Boolean,
        on: Boolean,
        densityDpi: Int,
        icons: Icons? = null,
        times: Times? = null,
    ): Layers {
        val over = icons?.let { it.sizePx + it.gapPx } ?: 0
        val layers = layers(widthPx, max(bandPx, 1) + over + (times?.heightPx ?: 0), densityDpi)
        val plain = Canvas(layers.plain)
        val lit = Canvas(layers.lit)
        val width = layers.plain.width.toFloat()
        val height = max(bandPx, 1).toFloat()
        val thick = height * 0.5f
        val top = over + (height - thick) / 2
        val gap = max(height / 8f, 1f)
        val at = band.share(now)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun x(share: Float) = if (rtl) width * (1 - share) else width * share
        /** Fills the band between two shares of the day. */
        fun Canvas.fill(from: Float, to: Float, alpha: Int) {
            if (to <= from) return
            paint.color = Color.argb(alpha, 255, 255, 255)
            drawRect(min(x(from), x(to)), top, max(x(from), x(to)), top + thick, paint)
        }
        /** Slanted lines over the band between two shares of the day; a stretch too short for lines is just faint. */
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

        var before: Float? = null
        var iconEdge: Float? = null
        band.segments.forEach { segment ->
            val start = band.share(segment.start)
            val end = band.share(segment.end)
            val chosen = segment.chosenEnd?.let(band::share) ?: end
            // Its time is on up to the point it is counted down to: after that the wait is for the next prayer.
            val isOn = on && at >= start && at < chosen
            // The morning between sunrise and Dhuhr.
            before?.let { last ->
                val a = min(x(last), x(start))
                val b = max(x(last), x(start))
                if (b - a > thick * 3) {
                    paint.color = Color.argb(MORNING, 255, 255, 255)
                    var dot = a + thick * 1.2f
                    while (dot < b - thick) {
                        plain.drawCircle(dot, over + height / 2, thick / 4.5f, paint)
                        dot += thick * 1.4f
                    }
                }
            }
            before = end
            icons?.let { set ->
                val size = set.sizePx.toFloat()
                // Where its length starts, but clear of the icon before it and inside the picture.
                val wanted = if (rtl) x(start) - gap / 2 - size else x(start) + gap / 2
                val clear = iconEdge?.let { edge -> if (rtl) min(wanted, edge - size - gap) else max(wanted, edge + gap) } ?: wanted
                val left = clear.coerceIn(0f, max(width - size, 0f))
                iconEdge = if (rtl) left else left + size
                set.of(segment.prayer)?.mutate()?.let { icon ->
                    icon.setBounds(left.toInt(), 0, left.toInt() + set.sizePx, set.sizePx)
                    icon.alpha = if (isOn) 255 else ICON
                    icon.draw(if (isOn) lit else plain)
                    icon.alpha = 255
                }
            }
            // Each prayer's length has rounded ends, and a little left off each so that two that meet can be told apart.
            val left = min(x(start), x(end)) + gap / 2
            val right = max(x(start), x(end)) - gap / 2
            if (right <= left) return@forEach
            val shape = Path().apply { addRoundRect(RectF(left, top, right, top + thick), thick / 2, thick / 2, Path.Direction.CW) }
            val canvas = if (isOn) lit else plain
            canvas.save()
            canvas.clipPath(shape)
            if (isOn) {
                canvas.fill(start, at, GONE_BY)
                canvas.fill(at, chosen, AHEAD)
                canvas.hatch(chosen, end, HATCH_LINE_LIT)
            } else {
                canvas.fill(start, chosen, if (chosen <= at) PASSED else TO_COME)
                canvas.hatch(chosen, end, if (chosen <= at) HATCH_LINE else HATCH_LINE_TO_COME)
            }
            canvas.restore()
        }

        // Now: a mark the full height of the band, with a little cleared either side of it.
        val markHalf = max(height * 0.09f, 1f)
        val clear = markHalf + max(height * 0.14f, 1f)
        val nowX = x(at).coerceIn(markHalf, width - markHalf)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        plain.drawRect(nowX - clear, over.toFloat(), nowX + clear, over + height, paint)
        lit.drawRect(nowX - clear, over.toFloat(), nowX + clear, over + height, paint)
        paint.xfermode = null
        paint.color = Color.WHITE
        plain.drawRect(nowX - markHalf, over.toFloat(), nowX + markHalf, over + height, paint)

        // The clock times, each starting under its place.
        times?.let { set ->
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = set.textPx
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val widths = set.of.map { text.measureText(it.text) }
            val lefts = BandLabels.place(
                width, set.of.map { width * it.share }, widths, set.of.map { it.lit || it.counted },
                gap = set.textPx * 0.45f, slack = (widths.maxOrNull() ?: 0f) * 0.6f,
            )
            val baseline = over + height + set.heightPx - text.fontMetrics.descent
            set.of.forEachIndexed { i, time ->
                val left = lefts[i] ?: return@forEachIndexed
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
