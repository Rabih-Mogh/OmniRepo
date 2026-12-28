package app.accentcoach.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The app's own icons: one 2 px line with round ends, on a 24 px grid. */
object CoachIcons {
    /** The day's session: a target. */
    val Today = icon("Today", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0", filled = "M9.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0")

    /** Reading sentences aloud: a speech bubble with lines in it. */
    val Read = icon("Read", "M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-4 3.5V17H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M7.5 9.5h9M7.5 12.5h6")

    /** The sounds: the vowel chart, with two sounds on it. */
    val Sounds = icon(
        "Sounds", "M3.5 5.5h17l-3.5 13H9z",
        filled = "M8.3 10a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0M14.3 13.5a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0",
    )

    /** The learner's own words: a bookmark to add to. */
    val Words = icon("My words", "M7 3.5h10a1 1 0 0 1 1 1V20l-6-4-6 4V4.5a1 1 0 0 1 1-1z", "M12 7.5v5M9.5 10h5")

    val Mic = icon("Record", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M6 11a6 6 0 0 0 12 0M12 17v4M9 21h6")

    /** Telling sounds apart by ear. */
    val Ear = icon("By ear", "M6 9a6 6 0 0 1 12 0c0 4-4 4.5-4 8a3 3 0 0 1-5.5 1.6", "M9.5 9a2.5 2.5 0 0 1 5 0")

    /** Building a long word up from its end: each line longer than the one before. */
    val BuildUp = icon("Build up", "M20 18h-4M20 12h-9M20 6H4")

    /** Talking without a script: two people's speech, one answering the other. */
    val Talk = icon("Talk", "M4 4h9a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H9l-3 2.5V12H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M18 10h2a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2v2.5L15 18h-3a2 2 0 0 1-2-2")

    /** How it has been going: bars of different heights. */
    val Progress = icon("Progress", "M5 20v-7M12 20V5M19 20v-11")

    val Share = icon("Share", "M12 15V4M8 8l4-4 4 4M5 13v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5")

    val Close = icon("Close", "M6 6l12 12M18 6L6 18")

    val Play = icon("Play", filled = "M8 5.5v13l10.5-6.5z")

    val Back = icon("Back", "M19 12H5M11 6l-6 6 6 6")

    /** Leads on to another page. */
    val Chevron = icon("Open", "M9 6l6 6-6 6")

    val ChevronLeft = icon("Previous", "M15 6l-6 6 6 6")

    val Check = icon("Done", "M5 12.5l4.5 4.5L19 7.5")

    val Plus = icon("Add", "M12 5v14M5 12h14")

    val Trash = icon("Remove", "M5 7h14M10 7V4.5h4V7M7 7l1 12.5h8L17 7")

    /** The settings: two sliders. */
    val Settings = icon("Settings", "M4 7h9M17 7h3M4 17h3M11 17h9", "M13 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0", "M7 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0")

    /** Hearing the native voice. */
    val Speaker = icon("Listen", "M4 9.5v5h3.5L12 18V6L7.5 9.5z", "M15.5 9a4 4 0 0 1 0 6M18 6.5a7.5 7.5 0 0 1 0 11")

    private fun icon(name: String, vararg lines: String, filled: String? = null): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (line in lines) {
                addPath(
                    addPathNodes(line),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
            filled?.let { addPath(addPathNodes(it), fill = SolidColor(Color.Black)) }
        }.build()
}
