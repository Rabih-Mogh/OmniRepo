package app.fajralarm.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import app.fajralarm.core.DayBand
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.min

/** The day as a band in the Current prayer widget, as on the app's first page. */
internal object BandMark {

    // How solid each part is, out of 255: the picture is white and is tinted where it is shown.
    private const val GONE_BY = 255
    private const val AHEAD = 150
    private const val PASSED = 110
    private const val TO_COME = 60
    private const val HATCH_GROUND = 26
    private const val HATCH_LINE = 140
    private const val HATCH_LINE_TO_COME = 80
    private const val MORNING = 100

    /**
     * The day from one Fajr to the next: each of the five prayers a length of it as long
     * as its time. What has gone by of the current prayer is solid, what is still ahead
     * of it paler, the prayers before it quieter and those to come quieter still, with a
     * mark at [now] that stands clear of the band. Where a prayer is counted down to a
     * point inside its time the band is hatched after that point. The morning, when no
     * prayer's time is on, is a row of dots. With [rtl] the day runs from the right.
     *
     * The picture is stretched to the widget's width. It is drawn for a narrow widget and
     * for a wide one, so it is never stretched to twice its width, which the rounded ends
     * of the lengths can take.
     */
    fun draw(band: DayBand, now: ZonedDateTime, widthPx: Int, heightPx: Int, rtl: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(max(widthPx, 1), max(heightPx, 1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        val thick = height * 0.5f
        val top = (height - thick) / 2
        val gap = max(height / 8f, 1f)
        val at = band.share(now)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun x(share: Float) = if (rtl) width * (1 - share) else width * share
        /** Fills the band between two shares of the day. */
        fun fill(from: Float, to: Float, alpha: Int) {
            if (to <= from) return
            paint.color = Color.argb(alpha, 255, 255, 255)
            canvas.drawRect(min(x(from), x(to)), top, max(x(from), x(to)), top + thick, paint)
        }
        /** Slanted lines over the band between two shares of the day; a stretch too short for lines is just faint. */
        fun hatch(from: Float, to: Float, alpha: Int) {
            if (to <= from) return
            val left = min(x(from), x(to))
            val right = max(x(from), x(to))
            if (right - left < thick * 2) {
                paint.color = Color.argb(alpha / 2, 255, 255, 255)
                canvas.drawRect(left, top, right, top + thick, paint)
                return
            }
            canvas.save()
            canvas.clipRect(left, top, right, top + thick)
            paint.color = Color.argb(HATCH_GROUND, 255, 255, 255)
            canvas.drawRect(left, top, right, top + thick, paint)
            paint.color = Color.argb(alpha, 255, 255, 255)
            paint.strokeWidth = max(thick / 4f, 1f)
            var line = left - thick
            while (line < right) {
                canvas.drawLine(line, top + thick, line + thick * 0.7f, top, paint)
                line += thick * 0.9f
            }
            canvas.restore()
        }

        var before: Float? = null
        band.segments.forEach { segment ->
            val start = band.share(segment.start)
            val end = band.share(segment.end)
            val chosen = segment.chosenEnd?.let(band::share) ?: end
            // The morning between sunrise and Dhuhr.
            before?.let { last ->
                val a = min(x(last), x(start))
                val b = max(x(last), x(start))
                if (b - a > thick * 3) {
                    paint.color = Color.argb(MORNING, 255, 255, 255)
                    var dot = a + thick * 1.2f
                    while (dot < b - thick) {
                        canvas.drawCircle(dot, height / 2, thick / 4.5f, paint)
                        dot += thick * 1.4f
                    }
                }
            }
            before = end
            // Each prayer's length has rounded ends, and a little left off each so that two that meet can be told apart.
            val left = min(x(start), x(end)) + gap / 2
            val right = max(x(start), x(end)) - gap / 2
            if (right <= left) return@forEach
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(RectF(left, top, right, top + thick), thick / 2, thick / 2, Path.Direction.CW) })
            val on = at > start && at < end
            if (on) {
                fill(start, min(at, chosen), GONE_BY)
                fill(at, chosen, AHEAD)
            } else {
                fill(start, chosen, if (end <= at) PASSED else TO_COME)
            }
            hatch(chosen, end, if (on || end <= at) HATCH_LINE else HATCH_LINE_TO_COME)
            canvas.restore()
        }

        // Now: a mark the full height of the picture, with a little cleared either side of it.
        val markHalf = max(height * 0.09f, 1f)
        val clear = markHalf + max(height * 0.14f, 1f)
        val nowX = x(at).coerceIn(markHalf, width - markHalf)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        canvas.drawRect(nowX - clear, 0f, nowX + clear, height, paint)
        paint.xfermode = null
        paint.color = Color.WHITE
        canvas.drawRect(nowX - markHalf, 0f, nowX + markHalf, height, paint)
        return bitmap
    }
}
