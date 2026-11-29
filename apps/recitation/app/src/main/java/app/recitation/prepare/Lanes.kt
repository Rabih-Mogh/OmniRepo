package app.recitation.prepare

/**
 * The two lanes of the background work, and what each takes up next. Fetching a
 * recording's sound takes the connection and hardly any of the phone's strength;
 * listening to it takes all of that strength and no connection. So the two go on side by
 * side: the sounds are fetched one after another, and meanwhile the listening goes on.
 *
 * The listening is live: it is for the recording the reader has open, as they play it,
 * and for one they have asked by name to have listened to. It doesn't work its way
 * through whatever else is on the phone. It may begin on the open recording while that
 * one's sound is still arriving. In both lanes the open recording goes first.
 */
object Lanes {
    /**
     * A recording that still has something to be done to it. [hasSound] is whether its sound
     * is on the phone, all of it; [needsFetched] whether something else it can't be
     * listened to without is still to be fetched: its surah's words, the speech model or
     * the engine. [arriving] is whether its sound is being downloaded this moment, in a form
     * that can be listened to as it comes; [asked] whether the reader asked for it to be
     * listened to, whether or not they have it open.
     */
    class Waiting(val id: String, val hasSound: Boolean, val needsFetched: Boolean = false, val arriving: Boolean = false, val asked: Boolean = false)

    /**
     * The recording whose sound is fetched next; null when there is none to fetch, or none
     * that can be: there is no connection, or YouTube has [refused] this phone for now.
     */
    fun toFetch(waiting: List<Waiting>, open: String?, online: Boolean, refused: Boolean): String? {
        if (!online || refused) return null
        val without = waiting.filter { !it.hasSound }
        return (without.firstOrNull { it.id == open } ?: without.firstOrNull())?.id
    }

    /**
     * The recording listened to next; null when none is to be, or none can be yet. Only the
     * one the reader has [open], and after it those they asked for: nothing else is
     * listened to by itself. One whose sound is all here, but not the one [fetching], whose
     * sound has only just arrived and is still being looked over, unless it can be listened
     * to as it arrives; and with no connection, only those that need nothing more fetched.
     */
    fun toHear(waiting: List<Waiting>, open: String?, online: Boolean, fetching: String?): String? {
        val here = waiting.filter { (it.id == open || it.asked) && ((it.hasSound && it.id != fetching) || it.arriving) && (online || !it.needsFetched) }
        return (here.firstOrNull { it.id == open } ?: here.firstOrNull())?.id
    }
}
