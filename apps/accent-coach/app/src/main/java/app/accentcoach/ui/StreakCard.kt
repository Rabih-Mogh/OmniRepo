package app.accentcoach.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.accentcoach.core.Streak
import java.time.format.TextStyle
import java.util.Locale

/**
 * The streak: how many days in a row the day's recordings were done, the number large,
 * with today's count as a ring that closes at [Streak.GOAL], and the last seven days
 * as circles, ticked where the day was done.
 */
@Composable
fun StreakCard(streak: Streak) {
    val title = when (streak.days) {
        0 -> "No streak yet"
        1 -> "1 day in a row"
        else -> "${streak.days} days in a row"
    }
    val left = Streak.GOAL - streak.today
    val note = when {
        streak.todayDone && streak.best > streak.days -> "Today's ${Streak.GOAL} recordings are done. Longest: ${streak.best} days."
        streak.todayDone -> "Today's ${Streak.GOAL} recordings are done."
        streak.days > 0 -> "$left more today to keep it going."
        else -> "$left more today to start one."
    }
    // The ring moves on as each recording is scored, and closes on the day's last.
    val part by animateFloatAsState((streak.today.toFloat() / Streak.GOAL).coerceIn(0f, 1f), tween(500), label = "today")
    Card(gap = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // The number and its words are one thing to read: "3 days in a row".
            Row(
                Modifier.weight(1f).clearAndSetSemantics {
                    text = AnnotatedString(title)
                    heading()
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("${streak.days}", style = MaterialTheme.typography.displayLarge)
                Text(
                    when (streak.days) {
                        0 -> "No streak yet"
                        1 -> "day\nin a row"
                        else -> "days\nin a row"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            val track = palette.fill
            val done = palette.voice
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp).clearAndSetSemantics {
                    contentDescription = "${streak.today.coerceAtMost(Streak.GOAL)} of ${Streak.GOAL} recordings today"
                },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val width = 6.dp.toPx()
                    val topLeft = Offset(width / 2, width / 2)
                    val ring = Size(size.width - width, size.height - width)
                    drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = ring, style = Stroke(width))
                    if (part > 0f) drawArc(done, -90f, 360f * part, useCenter = false, topLeft = topLeft, size = ring, style = Stroke(width, cap = StrokeCap.Round))
                }
                Text("${streak.today.coerceAtMost(Streak.GOAL)}/${Streak.GOAL}", style = MaterialTheme.typography.titleSmall)
            }
        }
        Note(note)
        Week(streak)
        Note(
            "${streak.weekDone} of ${Streak.WEEK} days this week. " +
                (streak.dayOff?.let { "The week's day off was ${it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)}." } ?: "One day off a week doesn't end the run."),
        )
    }
}

/** The last seven days, oldest first: green and ticked where the day's recordings were done, the count where some were. */
@Composable
private fun Week(streak: Streak) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for ((day, count) in streak.week) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(
                        when {
                            count >= Streak.GOAL -> palette.voice
                            count > 0 -> palette.voiceTint
                            else -> palette.fill
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        count >= Streak.GOAL -> Icon(CoachIcons.Check, contentDescription = null, tint = palette.onVoice, modifier = Modifier.size(18.dp))
                        count > 0 -> Text("$count", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.onVoiceTint)
                    }
                }
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.US),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
