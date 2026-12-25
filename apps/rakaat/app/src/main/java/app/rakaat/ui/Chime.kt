package app.rakaat.ui

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * A short note, for when a position has been taken while showing the four of them: the
 * person is holding it and can't look at the screen.
 */
internal object Chime {
    private var tone: ToneGenerator? = null

    fun play() {
        try {
            val tone = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 80).also { tone = it }
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
        } catch (_: RuntimeException) {
            // A phone that can't make the sound shows the same on its screen.
        }
    }
}
