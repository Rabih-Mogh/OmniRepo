package app.recitation.data

import android.content.Context
import org.json.JSONObject

/** Where a recitation was left: which recording, of which surah, how far in, and the verse that was being recited. */
data class Place(val trackId: String, val surah: Int, val ms: Int, val verse: Int)

/** Whether the app is light or dark: as the phone is set, or one of them whatever the phone says. */
/** The edge of a surah's page along which a finger drawn up or down makes the screen brighter or dimmer; [OFF] for neither. */
enum class BrightnessEdge(val key: String) {
    OFF("off"), LEFT("left"), RIGHT("right");

    companion object {
        fun of(key: String?): BrightnessEdge = entries.firstOrNull { it.key == key } ?: LEFT
    }
}

enum class Appearance(val key: String) {
    AUTO("auto"), LIGHT("light"), DARK("dark");

    companion object {
        fun of(key: String?): Appearance = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/** The user's choices, and the place they reached, kept from one opening of the app to the next. */
object Settings {
    private fun store(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** How the speech engine was found to run fastest on this phone, as `Tuning` writes it; null until that has been tried. */
    fun tuning(context: Context): String? = store(context).getString("tuning", null)

    fun setTuning(context: Context, tuning: String) = store(context).edit().putString("tuning", tuning).apply()

    /** The language the lessons and corrections are in ("ar" or "en"), where the reader chose one for them; null to follow the app's. */
    fun teaching(context: Context): String? = store(context).getString("teaching", null)

    fun setTeaching(context: Context, language: String) = store(context).edit().putString("teaching", language).apply()

    /** Whether each word's meaning shows under it; [byDefault] until the user has chosen. */
    fun wordMeanings(context: Context, byDefault: Boolean): Boolean = store(context).getBoolean("word_meanings", byDefault)

    fun setWordMeanings(context: Context, shown: Boolean) = store(context).edit().putBoolean("word_meanings", shown).apply()

    /** How large the verses are drawn: 1 is the usual size. */
    fun textScale(context: Context): Float = store(context).getFloat("text_scale", 1f)

    fun setTextScale(context: Context, scale: Float) = store(context).edit().putFloat("text_scale", scale).apply()

    /** How large the explanations are written, on their own page: 1 is the usual size. */
    fun explanationScale(context: Context): Float = store(context).getFloat("explanation_scale", 1f)

    fun setExplanationScale(context: Context, scale: Float) = store(context).edit().putFloat("explanation_scale", scale).apply()

    /**
     * The day whose verse of the day the reader last opened, listened to from, or read the
     * explanation of, as [java.time.LocalDate.toEpochDay] counts days; -1 until one is.
     */
    fun verseOpened(context: Context): Long = store(context).getLong("verse_opened", -1)

    fun setVerseOpened(context: Context, day: Long) = store(context).edit().putLong("verse_opened", day).apply()

    /** The script the verses are written in: the Madinah mushaf's until the user chooses another. */
    fun script(context: Context): Script = Script.of(store(context).getString("script", null))

    fun setScript(context: Context, script: Script) = store(context).edit().putString("script", script.key).apply()

    /**
     * What the reader has chosen of [kind] (see [Pack]): the script as above; word meanings
     * in English and the Saheeh International translation until they choose others; and
     * no exegesis until they choose one.
     */
    fun pack(context: Context, kind: Kind): Pack? = when (kind) {
        Kind.SCRIPT -> Pack.of(script(context))
        else -> store(context).getString("pack_${kind.key}", null)?.let { kept -> runCatching { Pack.of(org.json.JSONObject(kept)) }.getOrNull() }
            ?: when (kind) {
                Kind.MEANINGS -> Pack.ENGLISH
                Kind.TRANSLATION -> Pack.SAHEEH
                else -> null
            }
    }

    fun setPack(context: Context, pack: Pack) {
        if (pack.kind == Kind.SCRIPT) setScript(context, Script.of(pack.id)) else store(context).edit().putString("pack_${pack.kind.key}", pack.json().toString()).apply()
    }

    /**
     * The exegeses the reader has chosen, in the order they stand under a verse. Several
     * can be: until 1.143 there was one, which is the first of them and is still kept as
     * the exegesis [pack] gives.
     */
    fun explainers(context: Context): List<Pack> =
        store(context).getString("explainers", null)?.let { kept ->
            runCatching { org.json.JSONArray(kept).let { all -> List(all.length()) { all.getJSONObject(it) }.mapNotNull(Pack::of) } }.getOrNull()
        } ?: listOfNotNull(pack(context, Kind.EXEGESIS))

    fun setExplainers(context: Context, packs: List<Pack>) {
        store(context).edit().putString("explainers", org.json.JSONArray().also { out -> for (pack in packs) out.put(pack.json()) }.toString()).apply()
        packs.firstOrNull()?.let { setPack(context, it) } ?: clearPack(context, Kind.EXEGESIS)
    }

    /** Back to what [kind] is until something is chosen. */
    fun clearPack(context: Context, kind: Kind) {
        if (kind == Kind.SCRIPT) setScript(context, Script.MADINAH) else store(context).edit().remove("pack_${kind.key}").apply()
    }

    /** Whether letters are coloured by the rule of recitation they fall under. */
    fun tajweed(context: Context): Boolean = store(context).getBoolean("tajweed", true)

    fun setTajweed(context: Context, shown: Boolean) = store(context).edit().putBoolean("tajweed", shown).apply()

    /** Light, dark, or following the phone: the phone, until the user chooses. */
    /** Whether the tajweed model, which checks the reader's own recitation, is to be fetched by the background work. */
    fun tajweedWanted(context: Context): Boolean = store(context).getBoolean("tajweed_wanted", false)

    fun setTajweedWanted(context: Context, wanted: Boolean) = store(context).edit().putBoolean("tajweed_wanted", wanted).apply()

    /** The best a voice exercise has come to so far, by the exercise's name; 0 before the first go. */
    fun voiceBest(context: Context, exercise: String): Float = store(context).getFloat("voice_best_$exercise", 0f)

    fun setVoiceBest(context: Context, exercise: String, value: Float) = store(context).edit().putFloat("voice_best_$exercise", value).apply()

    /** How many verses the reader means to recite to the phone each day: five until they choose; 0 for no target. */
    fun reciteTarget(context: Context): Int = store(context).getInt("recite_target", 5)

    fun setReciteTarget(context: Context, verses: Int) = store(context).edit().putInt("recite_target", verses).apply()

    /** Whether the reader is reminded on a day whose reciting isn't done: not until they ask to be. */
    fun reminder(context: Context): Boolean = store(context).getBoolean("reminder", false)

    fun setReminder(context: Context, on: Boolean) = store(context).edit().putBoolean("reminder", on).apply()

    /** When in the day the reminder comes, in minutes past midnight: eight in the evening until they choose. */
    fun reminderAt(context: Context): Int = store(context).getInt("reminder_at", 20 * 60)

    fun setReminderAt(context: Context, minutes: Int) = store(context).edit().putInt("reminder_at", minutes).apply()

    fun appearance(context: Context): Appearance = Appearance.of(store(context).getString("appearance", null))

    fun setAppearance(context: Context, appearance: Appearance) = store(context).edit().putString("appearance", appearance.key).apply()

    /** How bright the screen is while the app is on it, [DIMMEST] to 1; below zero it is left as the phone has it. */
    fun brightness(context: Context): Float = store(context).getFloat("brightness", -1f).let { if (it < 0f) -1f else it.coerceIn(DIMMEST, 1f) }

    fun setBrightness(context: Context, brightness: Float) = store(context).edit().putFloat("brightness", if (brightness < 0f) -1f else brightness.coerceIn(DIMMEST, 1f)).apply()

    /** The dimmest the app sets the screen: not black, so the way back to brighter can still be seen. */
    const val DIMMEST = 0.01f

    /** Which edge of a surah's page is drawn along to make the screen brighter or dimmer: the left one until they choose. */
    fun brightnessEdge(context: Context): BrightnessEdge = BrightnessEdge.of(store(context).getString("brightness_edge", null))

    fun setBrightnessEdge(context: Context, edge: BrightnessEdge) = store(context).edit().putString("brightness_edge", edge.key).apply()

    /** Whether the recitation stops when a surah's recording ends, rather than going on to the playlist's next. */
    fun stopAtEnd(context: Context): Boolean = store(context).getBoolean("stop_at_end", false)

    fun setStopAtEnd(context: Context, stop: Boolean) = store(context).edit().putBoolean("stop_at_end", stop).apply()

    /** Whether the reader has been told, once, that holding the play button opens what to play. */
    fun holdHintSeen(context: Context): Boolean = store(context).getBoolean("hold_hint_seen", false)

    fun setHoldHintSeen(context: Context) = store(context).edit().putBoolean("hold_hint_seen", true).apply()

    /** Whether the user paused the downloads. Paused work isn't picked up again until they say so. */
    fun paused(context: Context): Boolean = store(context).getBoolean("paused", false)

    fun setPaused(context: Context, paused: Boolean) = store(context).edit().putBoolean("paused", paused).apply()

    /** Remembers how far a recording has been listened to, and that it was the last one listened to. */
    fun savePlace(context: Context, place: Place) {
        val places = places(context)
        places.put(place.trackId, JSONObject().put("surah", place.surah).put("ms", place.ms).put("verse", place.verse))
        store(context).edit().putString("places", places.toString()).putString("last", place.trackId).apply()
    }

    /** Forgets a recording's place, once it has been heard to the end. */
    fun clearPlace(context: Context, trackId: String) {
        val places = places(context)
        places.remove(trackId)
        val edit = store(context).edit().putString("places", places.toString())
        if (store(context).getString("last", null) == trackId) edit.remove("last")
        edit.apply()
    }

    /** Where [trackId] was left, if it was. */
    fun place(context: Context, trackId: String): Place? {
        val saved = places(context).optJSONObject(trackId) ?: return null
        return Place(trackId, saved.getInt("surah"), saved.getInt("ms"), saved.getInt("verse"))
    }

    /** The place in the recording listened to most recently. */
    fun lastRead(context: Context): Place? = store(context).getString("last", null)?.let { place(context, it) }

    private fun places(context: Context): JSONObject =
        runCatching { JSONObject(store(context).getString("places", "{}")!!) }.getOrDefault(JSONObject())
}
