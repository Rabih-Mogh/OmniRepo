package app.recitation.data

import app.recitation.core.Riwaya
import app.recitation.core.Timings

/**
 * Which reading a recording is in, and how that is known: the listener said so ([By.HAND]);
 * its title or its playlist's names one ([By.TITLE]); or neither does, and it sounds like
 * another reading than Hafs ([By.SOUND]: which, the sound doesn't say, so [riwaya] is
 * null). Otherwise nothing says ([By.UNSTATED]), and it is taken for Hafs, as nearly every
 * recording is.
 */
class ReadingOf(val riwaya: Riwaya?, val by: By) {
    enum class By { HAND, TITLE, SOUND, UNSTATED }

    /** Whether it is taken for Hafs: the reading everything the app teaches is in. */
    val hafs: Boolean get() = by == By.UNSTATED || riwaya == Riwaya.HAFS
}

/**
 * A recording that says fewer of the text's hamzas than this share as hamzas eases the
 * hamza, which Hafs does not. Through the app's own placing of the words, sixteen
 * recordings of Hafs said 96 to 100 in 100 of theirs and two of Warsh 78 and 79.
 */
const val EASED = 0.9f

/** The reading [track] is in; [playlist] is the title of the playlist it is in, which may name it where the recording's own title doesn't. */
fun readingOf(track: Track, playlist: String = ""): ReadingOf {
    Riwaya.of(track.reading)?.let { return ReadingOf(it, ReadingOf.By.HAND) }
    (Riwaya.named(track.title) ?: Riwaya.named(playlist))?.let { return ReadingOf(it, ReadingOf.By.TITLE) }
    // By its sound, only once all of it has been heard and it is plainly the surah it is taken for.
    val eased = track.ready && track.hamzas >= 0f && track.hamzas < EASED && track.clarity >= Timings.GOOD_ENOUGH
    return if (eased) ReadingOf(null, ReadingOf.By.SOUND) else ReadingOf(null, ReadingOf.By.UNSTATED)
}
