package app.rakaat.core

/**
 * The stretch of the day a prayer was made in: the time of one of the five, or of the
 * forenoon, or the last third of the night. Which one it was is asked of the Prayer Times
 * app, which knows where the phone is and how its owner reckons the times.
 *
 * @param fard how many rakaat the obligatory prayer of that time has; null where there is none
 */
enum class Window(val fard: Int?) {
    FAJR(2), DUHA(null), DHUHR(4), ASR(4), MAGHRIB(3), ISHA(4), LAST_THIRD(null);

    companion object {
        /** The window of this name, as Prayer Times gives it. Null for none, or for a name this app doesn't know. */
        fun of(name: String?): Window? = entries.firstOrNull { it.name == name }
    }
}

/** What a prayer is called. */
enum class Kind {
    /** The prayer of its time: as many rakaat as that prayer has. */
    FARD,

    /** An odd number of rakaat in the night, after Isha has come in. */
    WITR,

    /** A prayer of the forenoon. */
    DUHA,

    /** A prayer in the last third of the night. */
    NIGHT,

    /** Anything else: a prayer made in that time, and no more is said of it. */
    WITHIN,
}

data class Named(val kind: Kind, val window: Window)

/**
 * What to call a prayer of this many rakaat made in this window. It goes by the time and
 * the count alone, which is all a camera can tell: a prayer with as many rakaat as the
 * prayer of its time is called by that prayer's name, and so the two rakaat before Fajr
 * are called Fajr as well. A count that fits nothing is only said to be in that time,
 * since it may be a sunnah, a prayer shortened on a journey, or one made up. Null when
 * the time isn't known.
 */
fun named(window: Window?, rakaat: Int): Named? = when {
    window == null || rakaat <= 0 -> null
    rakaat == window.fard -> Named(Kind.FARD, window)
    (window == Window.ISHA || window == Window.LAST_THIRD) && rakaat % 2 == 1 -> Named(Kind.WITR, window)
    window == Window.DUHA -> Named(Kind.DUHA, window)
    window == Window.LAST_THIRD -> Named(Kind.NIGHT, window)
    else -> Named(Kind.WITHIN, window)
}
