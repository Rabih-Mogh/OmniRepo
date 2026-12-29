package app.recitation.data

import java.time.LocalDate

/**
 * The verse of the day: one verse for each day, the same on every phone, shown in the
 * first screen's menu and on a widget for the home screen. No service names one (Quran.com
 * has a verse of the day on its own pages and offers only a verse at random to apps), so
 * the app chooses it itself, by the date, from its own list of verses. Only the verses'
 * places are kept here: their words and translation are read from the surah, as the
 * reader has chosen to see it, which the app fetches and keeps like any other.
 *
 * The list is of verses that are short enough for a widget (25 words at most) and stand
 * on their own: a supplication, a promise, a command, a reminder. Each was looked up at
 * Quran.com when the list was made, to be sure the place is the verse meant. A verse that
 * is the middle of a sentence, a ruling, or one that needs the verses round it to be
 * understood, is left out.
 */
object DailyVerse {
    internal val VERSES: List<VerseRef> = (
        "1:2 1:5 1:6 2:21 2:45 2:110 2:115 2:152 2:153 2:155 2:163 2:186 2:201 2:238 2:263 2:269 3:8 3:31 " +
            "3:92 3:102 3:133 3:139 3:160 3:173 3:200 4:28 4:86 4:110 4:147 5:35 6:17 6:103 6:160 6:162 7:23 " +
            "7:31 7:55 7:56 7:180 7:199 7:204 7:205 8:2 8:46 9:51 9:119 9:129 10:57 10:62 11:6 11:114 11:115 " +
            "12:86 12:87 13:28 14:7 14:40 14:41 15:9 15:49 15:99 16:18 16:53 16:90 16:97 16:125 16:127 16:128 " +
            "17:9 17:24 17:36 17:70 17:80 17:82 18:10 18:46 18:109 20:8 20:14 20:25 20:46 20:114 20:130 20:132 " +
            "21:35 21:83 21:87 21:107 22:77 23:1 23:115 23:118 25:58 25:63 25:74 26:80 26:83 27:62 28:24 28:56 " +
            "29:2 29:45 29:69 30:21 30:60 31:17 31:18 32:17 33:3 33:21 33:41 33:56 33:70 35:2 35:3 35:15 36:58 " +
            "36:82 38:29 39:10 39:53 40:44 40:60 41:30 41:33 41:34 42:19 42:25 42:30 42:43 46:13 47:7 47:19 " +
            "47:24 49:10 49:13 50:16 50:18 51:55 51:56 51:58 52:48 53:39 54:17 55:13 55:60 57:3 59:10 59:18 " +
            "59:21 59:22 62:10 63:9 64:11 64:16 67:1 67:2 67:15 68:4 70:5 71:10 73:8 76:9 87:1 87:14 87:17 91:9 " +
            "93:3 93:4 93:5 93:11 94:5 94:6 94:8 95:4 96:1 97:3 99:7 110:3 112:1"
        ).split(' ').map { place -> place.split(':').let { VerseRef(it[0].toInt(), it[1].toInt()) } }

    /**
     * How far along the list one day is from the day before. It shares no factor with the
     * list's length, so every verse has its day before any comes round again, and two days
     * running are far apart in the Quran, not one surah after another.
     */
    internal const val STEP = 73L

    /** The verse of [day]. */
    fun of(day: LocalDate): VerseRef = VERSES[Math.floorMod(day.toEpochDay() * STEP, VERSES.size.toLong()).toInt()]
}
