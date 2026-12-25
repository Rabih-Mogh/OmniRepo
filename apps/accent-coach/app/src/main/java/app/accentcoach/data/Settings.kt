package app.accentcoach.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.accentcoach.core.Sessions

/** What the learner has chosen about how the app coaches, kept in the app's preferences. */
class Settings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Whether sounds that were understood but not native are marked too. Off, the app coaches clear speech only. */
    var accent by mutableStateOf(prefs.getBoolean(ACCENT, false))
        private set

    /** How long the day's session is, in minutes: one of [Sessions.SIZES]. */
    var minutes by mutableIntStateOf(prefs.getInt(MINUTES, Sessions.USUAL))
        private set

    /** Whether a drill says each word and listens by itself, moving on when it came out right. */
    var handsFree by mutableStateOf(prefs.getBoolean(HANDS_FREE, true))
        private set

    /** When in the day to be reminded, in minutes after midnight; [OFF] for never. */
    var reminder by mutableIntStateOf(prefs.getInt(REMINDER, OFF))
        private set

    /** The learner's own key for Google's Gemini, which the Talk page's partner needs; empty for none. */
    var geminiKey by mutableStateOf(prefs.getString(GEMINI, "").orEmpty())
        private set

    fun geminiKey(key: String) {
        geminiKey = key.trim()
        prefs.edit().putString(GEMINI, geminiKey).apply()
    }

    fun accent(on: Boolean) {
        accent = on
        prefs.edit().putBoolean(ACCENT, on).apply()
    }

    fun minutes(length: Int) {
        minutes = length
        prefs.edit().putInt(MINUTES, length).apply()
    }

    fun handsFree(on: Boolean) {
        handsFree = on
        prefs.edit().putBoolean(HANDS_FREE, on).apply()
    }

    fun reminder(minuteOfDay: Int) {
        reminder = minuteOfDay
        prefs.edit().putInt(REMINDER, minuteOfDay).apply()
    }

    companion object {
        const val OFF = -1
        private const val ACCENT = "accent"
        private const val MINUTES = "minutes"
        private const val HANDS_FREE = "handsFree"
        private const val REMINDER = "reminder"
        private const val GEMINI = "gemini"

        /** The reminder as it was last set, read without the rest: for when the phone starts. */
        fun reminder(context: Context): Int =
            context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE).getInt(REMINDER, OFF)
    }
}
