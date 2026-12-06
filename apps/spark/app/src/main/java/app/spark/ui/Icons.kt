package app.spark.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The few icons the app uses, so it needn't carry an icon library. They are one family:
 * drawn in outline on a 24 by 24 grid, with a line of one weight and rounded ends. The
 * filled ones are states (a reel liked, the tab you are on) and the app's own mark, the spark.
 */
object AppIcons {
    private const val LINE = 1.9f

    /** An icon in outline. [filled] parts are drawn solid as well. */
    private fun icon(name: String, outline: String, filled: String? = null, mirrored: Boolean = false): ImageVector {
        val builder = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirrored)
        filled?.let { builder.addPath(addPathNodes(it), fill = SolidColor(Color.Black)) }
        if (outline.isNotEmpty()) {
            builder.addPath(addPathNodes(outline), stroke = SolidColor(Color.Black), strokeLineWidth = LINE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
        return builder.build()
    }

    private const val HEART = "M12,20 C12,20 4,14.6 4,9.2 A4.4,4.4 0 0 1 12,6.7 A4.4,4.4 0 0 1 20,9.2 C20,14.6 12,20 12,20 Z"

    val HeartOutline = icon("HeartOutline", HEART)
    val Heart = icon("Heart", HEART, filled = HEART)

    /** The app's mark, and the streak: a four-pointed spark, the one at the heart of its home-screen icon. */
    val Spark = icon("Spark", "", filled = "M12,2 C12.7,8 16,11.3 22,12 C16,12.7 12.7,16 12,22 C11.3,16 8,12.7 2,12 C8,11.3 11.3,8 12,2 Z")

    val Close = icon("Close", "M6,6 L18,18 M18,6 L6,18")
    val Check = icon("Check", "M5,12.5 L10,17.5 L19,7")
    val Back = icon("Back", "M19,12 H5 M11,6 L5,12 L11,18", mirrored = true)

    /** Play it again: most of a circle, with an arrowhead where it starts. */
    val Replay = icon("Replay", "M4.5,4.5 V9 H9 M5.1,8.5 A8,8 0 1 1 4,12")

    /** Not for me: a circle with a line through it. */
    val Less = icon("Less", "M12,3.5 A8.5,8.5 0 1 0 12,20.5 A8.5,8.5 0 1 0 12,3.5 Z M6.2,6.2 L17.8,17.8")

    /** More about this: three dots. */
    val More = icon("More", "", filled = "M5,10.4 A1.6,1.6 0 1 0 5,13.6 A1.6,1.6 0 1 0 5,10.4 Z M12,10.4 A1.6,1.6 0 1 0 12,13.6 A1.6,1.6 0 1 0 12,10.4 Z M19,10.4 A1.6,1.6 0 1 0 19,13.6 A1.6,1.6 0 1 0 19,10.4 Z")

    /** There is more under here. */
    val Down = icon("Down", "M6,9.5 L12,15.5 L18,9.5")

    /** Settings: two sliders. */
    val Sliders = icon("Sliders", "M4,7.5 H12.5 M17.5,7.5 H20 M12.5,7.5 A2.5,2.5 0 1 0 17.5,7.5 A2.5,2.5 0 1 0 12.5,7.5 Z M4,16.5 H6.5 M11.5,16.5 H20 M6.5,16.5 A2.5,2.5 0 1 0 11.5,16.5 A2.5,2.5 0 1 0 6.5,16.5 Z")

    // The tabs, each in outline and, for the one you are on, filled.
    private const val REELS = "M7,4 H17 A2.5,2.5 0 0 1 19.5,6.5 V13.5 A2.5,2.5 0 0 1 17,16 H7 A2.5,2.5 0 0 1 4.5,13.5 V6.5 A2.5,2.5 0 0 1 7,4 Z"
    private const val BOOK = "M12,7 C10,5.2 7,5 4,5.6 V18.2 C7,17.6 10,17.8 12,19.6 C14,17.8 17,17.6 20,18.2 V5.6 C17,5 14,5.2 12,7 Z"
    private const val HEAD = "M8,8 A4,4 0 1 0 16,8 A4,4 0 1 0 8,8 Z"
    private const val SHOULDERS = "M4.5,20 C4.5,16.4 7.6,14.5 12,14.5 C16.4,14.5 19.5,16.4 19.5,20"

    /** The feed: a reel on top of the ones to come. */
    val Reels = icon("Reels", "$REELS M7.5,20 H16.5")
    val ReelsFilled = icon("ReelsFilled", "$REELS M7.5,20 H16.5", filled = REELS)
    val Books = icon("Books", "$BOOK M12,7 V19.6")
    val BooksFilled = icon("BooksFilled", BOOK, filled = BOOK)
    val Person = icon("Person", "$HEAD $SHOULDERS")
    val PersonFilled = icon("PersonFilled", "$HEAD $SHOULDERS", filled = "$HEAD $SHOULDERS Z")
}
