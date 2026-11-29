package app.spark.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import app.spark.core.Chime
import app.spark.data.Store
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * The app's little sounds. They are worked out when the app starts ([Chime]) and kept in
 * its cache, so none ships with it. They play at the media volume, and keep quiet while
 * the phone is on silent or vibrate and when the user has turned them off.
 */
object Sounds {
    private const val VOLUME = 0.7f
    private const val SOFT = 0.3f

    private var opened = false
    internal var pool: SoundPool? = null
        private set
    private var audio: AudioManager? = null
    private val ids = ConcurrentHashMap<Chime, Int>()
    private val loaded: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    /** Gets the sounds ready, the first time it is called. Returns at once. */
    fun open(context: Context) {
        if (opened) return
        opened = true
        val app = context.applicationContext
        thread(name = "chimes") { load(app) }
    }

    internal fun load(context: Context) {
        opened = true
        pool?.release()
        ids.clear()
        loaded.clear()
        audio = context.getSystemService(AudioManager::class.java)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val made = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
        made.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded += id }
        pool = made
        try {
            for (chime in Chime.entries) {
                val file = file(context, chime)
                file.parentFile?.mkdirs()
                file.writeBytes(chime.wav())
                ids[chime] = made.load(file.path, 1)
            }
        } catch (_: Exception) {
            // No room in the cache: the app goes without the sounds it couldn't write.
        }
    }

    internal fun file(context: Context, chime: Chime) = File(File(context.cacheDir, "chimes"), chime.name.lowercase() + ".wav")

    /**
     * Plays [chime], unless sounds are off, the phone is on silent or vibrate, or it isn't
     * ready yet. A [rate] above 1 plays it faster, and so higher: a phone goes from half
     * speed to double. A [soft] one is played at under half the loudness, for what happens
     * by itself and often.
     */
    fun play(chime: Chime, rate: Float = 1f, soft: Boolean = false) {
        if (!Store.kept.value.sounds) return
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val id = ids[chime]?.takeIf(loaded::contains) ?: return
        val volume = if (soft) SOFT else VOLUME
        pool?.play(id, volume, volume, if (soft) 0 else 1, 0, rate.coerceIn(0.5f, 2f))
    }
}

/**
 * A way to mark a moment: its sound and a touch from the vibration motor. The touch
 * follows the phone's own setting for touch feedback; both stop when sounds are turned off.
 * What the user does is marked with both; what the page does by itself is only heard, softly.
 */
class Feel(private val view: View) {
    operator fun invoke(chime: Chime, rate: Float = 1f) {
        Sounds.play(chime, rate)
        if (Store.kept.value.sounds) view.performHapticFeedback(touch(chime))
    }

    /**
     * A slider crossing a notch, [along] its line from 0 to 1: the lightest touch, and a
     * tick that rises as the slider goes up.
     */
    fun tick(along: Float) {
        Sounds.play(Chime.TICK, Chime.pitch(along), soft = true)
        if (Store.kept.value.sounds) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** The sound alone, softly, for what the page does by itself: a line arriving, a shape drawn. */
    fun hear(chime: Chime, rate: Float = 1f) = Sounds.play(chime, rate, soft = true)
}

@Composable
fun rememberFeel(): Feel {
    val view = LocalView.current
    return remember(view) { Feel(view) }
}

private fun touch(chime: Chime): Int = when (chime) {
    Chime.TAP, Chime.REVEAL, Chime.TICK, Chime.NOTE, Chime.SLIDE, Chime.MORPH, Chime.POP -> HapticFeedbackConstants.CLOCK_TICK
    Chime.WRONG -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
    Chime.RIGHT, Chime.FINISH, Chime.GOAL, Chime.ARRIVE -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
}
