package app.safeguard.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.safeguard.R

/**
 * Comes up over whatever was just closed and says why. It is the app's one bold screen:
 * deep green in light and dark alike, so that it never looks like the app it closed, with
 * the app's shield, whose tick draws itself once as it appears. When what was closed opens again by itself, the
 * time it does is what the screen says largest. Leaving it goes to the home screen when
 * a whole app was closed, and back to the app when only a page of it was.
 */
class BlockActivity : ComponentActivity() {

    private var reason by mutableStateOf("")
    private var lead by mutableStateOf<String?>(null)
    private var head by mutableStateOf<String?>(null)
    private var note by mutableStateOf<String?>(null)
    private var leave = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The bars' icons are light, for the dark screen under them.
        enableEdgeToEdge(SystemBarStyle.dark(TRANSPARENT), SystemBarStyle.dark(TRANSPARENT))
        read(intent)
        setContent {
            SafeguardTheme {
                BackHandler(onBack = ::done)
                Surface(Modifier.fillMaxSize(), color = Hue.Deep, contentColor = Hue.OnDeep) {
                    Column(
                        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Shield(Modifier.size(132.dp, 145.dp))
                        Spacer(Modifier.height(12.dp))
                        val time = head
                        if (time != null) {
                            Text(lead.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = Hue.OnDeepSoft, textAlign = TextAlign.Center)
                            Text(time, style = figures(52.sp, FontWeight.Light), textAlign = TextAlign.Center)
                            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Hue.OnDeepSoft, textAlign = TextAlign.Center) }
                        } else {
                            Text(stringResource(R.string.block_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Text(reason, style = MaterialTheme.typography.bodyLarge, color = Hue.OnDeepSoft, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = ::done, modifier = Modifier.widthIn(min = 160.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Hue.OnDeep, contentColor = Hue.Deep),
                        ) { Text(stringResource(R.string.ok)) }
                    }
                }
            }
        }
    }

    // Already up when something else is closed: say the new reason.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        reason = intent.getStringExtra(REASON).orEmpty()
        lead = intent.getStringExtra(LEAD)
        head = intent.getStringExtra(HEAD)
        note = intent.getStringExtra(NOTE)
        leave = intent.getBooleanExtra(LEAVE, true)
    }

    private fun done() {
        if (leave) startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        private const val REASON = "reason"
        private const val LEAD = "lead"
        private const val HEAD = "head"
        private const val NOTE = "note"
        private const val LEAVE = "leave"

        /**
         * [reason] is why, as a sentence. [opens], when what was closed opens again by
         * itself, is the line that leads in and the time to say largest, with [note] under it.
         */
        fun intent(context: Context, reason: String, leave: Boolean, opens: Pair<String, String>? = null, note: String? = null): Intent =
            Intent(context, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(REASON, reason)
                .putExtra(LEAD, opens?.first)
                .putExtra(HEAD, opens?.second)
                .putExtra(NOTE, note)
                .putExtra(LEAVE, leave)
    }
}

/**
 * The app's shield, large. Its tick draws itself once as the screen appears; with the
 * phone's animations switched off it is simply there.
 */
@Composable
private fun Shield(modifier: Modifier = Modifier) {
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        val u = size.width / 160f
        val shield = Path().apply {
            moveTo(80f * u, 8f * u)
            lineTo(140f * u, 32f * u)
            lineTo(140f * u, 82f * u)
            cubicTo(140f * u, 124f * u, 112f * u, 154f * u, 80f * u, 168f * u)
            cubicTo(48f * u, 154f * u, 20f * u, 124f * u, 20f * u, 82f * u)
            lineTo(20f * u, 32f * u)
            close()
        }
        drawPath(shield, Hue.Raised)
        val tick = Path().apply {
            moveTo(54f * u, 88f * u)
            lineTo(73f * u, 107f * u)
            lineTo(108f * u, 68f * u)
        }
        val measure = PathMeasure().apply { setPath(tick, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * drawn.value, part, true)
        drawPath(part, Hue.OnDeep, style = Stroke(9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
