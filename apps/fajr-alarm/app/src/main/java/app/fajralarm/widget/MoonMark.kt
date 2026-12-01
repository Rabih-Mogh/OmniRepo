package app.fajralarm.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The small moon before the Hijri date in the widgets. */
internal object MoonMark {

    /**
     * The lit part of the moon's disc in white, to be tinted where it is shown: nothing at the
     * new moon, the right half at the first quarter, all of it at the full moon, the left half at
     * the last quarter. [elongation] is how far the moon is ahead of the sun, 0 to 360 degrees.
     * South of the equator the moon is seen the other way up, so [southern] turns it round.
     */
    fun lit(elongation: Double, southern: Boolean, px: Int = 48): Bitmap {
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val centre = px / 2f
        val radius = px / 2f
        val waxing = elongation < 180.0
        // Where the edge of the shadow crosses the middle of the disc: the right limb at the new
        // moon, the middle at a quarter, the left limb at the full moon. Waning is the mirror of waxing.
        val edge = cos((if (waxing) elongation else 360.0 - elongation) * PI / 180).toFloat()
        val path = Path().apply {
            moveTo(centre, centre - radius)
            for (step in 0..36) {
                val angle = -PI / 2 + PI * step / 36
                lineTo(centre + radius * cos(angle).toFloat(), centre + radius * sin(angle).toFloat())
            }
            for (step in 0..36) {
                val angle = PI / 2 - PI * step / 36
                lineTo(centre + radius * edge * cos(angle).toFloat(), centre + radius * sin(angle).toFloat())
            }
            close()
        }
        if (!waxing) canvas.scale(-1f, 1f, centre, centre)
        if (southern) canvas.rotate(180f, centre, centre)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        return bitmap
    }
}
