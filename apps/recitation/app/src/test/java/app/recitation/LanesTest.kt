package app.recitation

import app.recitation.prepare.Lanes
import app.recitation.prepare.Lanes.Waiting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What each lane of the background work takes up next. */
class LanesTest {
    private val waiting = listOf(Waiting("a", hasSound = false), Waiting("b", hasSound = true), Waiting("c", hasSound = false), Waiting("d", hasSound = true))

    @Test
    fun theSoundsAreFetchedInOrderTheOpenOneFirst() {
        assertEquals("a", Lanes.toFetch(waiting, open = null, online = true, refused = false))
        assertEquals("c", Lanes.toFetch(waiting, open = "c", online = true, refused = false))
        // The open one has its sound already: the rest in order.
        assertEquals("a", Lanes.toFetch(waiting, open = "d", online = true, refused = false))
    }

    @Test
    fun nothingIsFetchedWithNoConnectionOrWhileYouTubeRefuses() {
        assertNull(Lanes.toFetch(waiting, open = "c", online = false, refused = false))
        assertNull(Lanes.toFetch(waiting, open = "c", online = true, refused = true))
        assertNull(Lanes.toFetch(waiting.filter { it.hasSound }, open = null, online = true, refused = false))
    }

    @Test
    fun onlyTheOpenRecordingIsListenedToAndWhatWasAskedForByName() {
        // Nothing is open, and nothing was asked for: what is merely on the phone is not listened to by itself.
        assertNull(Lanes.toHear(waiting, open = null, online = true, fetching = null))
        // The open one, if its sound is here.
        assertEquals("d", Lanes.toHear(waiting, open = "d", online = true, fetching = null))
        // The open one's sound isn't here yet: nothing else is listened to in its place.
        assertNull(Lanes.toHear(waiting, open = "a", online = true, fetching = "a"))
        // One the reader asked for by name is listened to though it isn't open, after the open one.
        val named = waiting.map { if (it.id == "b") Waiting("b", hasSound = true, asked = true) else it }
        assertEquals("b", Lanes.toHear(named, open = null, online = true, fetching = null))
        assertEquals("d", Lanes.toHear(named, open = "d", online = true, fetching = null))
        assertEquals("b", Lanes.toHear(named, open = "a", online = true, fetching = "a"))
    }

    @Test
    fun aSoundThatHasOnlyJustArrivedIsLeftToTheFetchingUntilItIsDoneWithIt() {
        assertNull(Lanes.toHear(waiting, open = "b", online = true, fetching = "b"))
    }

    @Test
    fun theOpenRecordingIsListenedToWhileItsSoundIsStillArriving() {
        val coming = waiting.map { if (it.id == "a") Waiting("a", hasSound = false, arriving = true) else it }
        assertEquals("a", Lanes.toHear(coming, open = "a", online = true, fetching = "a"))
        // Only if it is the one that is open: another's sound arriving is nothing to the listening.
        assertEquals("d", Lanes.toHear(coming, open = "d", online = true, fetching = "a"))
        assertNull(Lanes.toHear(coming, open = null, online = true, fetching = "a"))
    }

    @Test
    fun withNoConnectionOnlyWhatNeedsNothingMoreFetchedIsListenedTo() {
        val some = listOf(Waiting("a", hasSound = true, needsFetched = true), Waiting("b", hasSound = true, asked = true))
        assertEquals("b", Lanes.toHear(some, open = "a", online = false, fetching = null))
        assertEquals("a", Lanes.toHear(some, open = "a", online = true, fetching = null))
        assertNull(Lanes.toHear(some.take(1), open = "a", online = false, fetching = null))
    }
}
