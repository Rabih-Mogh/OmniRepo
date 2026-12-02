package app.recitation.core

/**
 * The morning adhkar are read and listened along with as a surah is, so they are given a
 * number of their own, past the Quran's 114, and stand where a surah stands: a recording
 * is "of" them, a place in them is a "verse" (one dhikr). What they are not is recited in
 * one order: see [Passages].
 */
const val MORNING_ADHKAR = 201

private val ADHKAR = Surah(MORNING_ADHKAR, "أذكار الصباح", "Morning Adhkar", "The remembrances said in the morning", 26, madinan = false, revealed = 0)

/** The surah numbered [number], or the text that stands as one (see [MORNING_ADHKAR]); null if there is none. */
fun surahOf(number: Int): Surah? = SURAHS.getOrNull(number - 1) ?: ADHKAR.takeIf { number == MORNING_ADHKAR }

/** Whether [number] is a text said passage by passage in an order of the reciter's own, and not a surah of the Quran. */
fun inPassages(number: Int): Boolean = number == MORNING_ADHKAR
