package app.recitation

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.FakeMediaSourceFactory
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.core.Timings
import app.recitation.core.WordTiming
import app.recitation.player.CountHeard
import app.recitation.player.Placed
import app.recitation.player.StopAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What is listened to is counted by the player's owner, with no screen there: the verses
 * played through, of whichever recording the player has got to, and the time. The player
 * is Media3's own, run on the test's clock, with three recordings of a thousand seconds
 * that it begins two seconds into: "a" is the first surah and "b" the second, each with
 * four verses beginning at 3, 5, 7 and 9 seconds, and nothing is known of "c".
 */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class CountHeardTest {
    private val player = TestExoPlayerBuilder(ApplicationProvider.getApplicationContext<Context>())
        .setMediaSourceFactory(FakeMediaSourceFactory())
        .build().apply {
            setMediaItems(listOf("a", "b", "c").map { MediaItem.Builder().setMediaId(it).setUri("https://example.org/$it").build() })
            prepare()
        }

    /** All four verses; or, of a recording still being listened to, the first two. */
    private fun timings(complete: Boolean = true) = Timings(
        listOf(3_000, 5_000, 7_000, 9_000).mapIndexed { v, start -> if (complete || v < 2) listOf(WordTiming(start, IntArray(0))) else emptyList() },
        clarity = 0.9f, heardMs = if (complete) Timings.COMPLETE else 6_500,
    )

    private val all = listOf(0, 1, 2, 3)

    // What was counted: each verse heard, as its surah and its number from 0, in the order they were told; and the time, in ms.
    private val verses = mutableListOf<Pair<Int, Int>>()
    private var time = 0L

    private fun count(placed: (String) -> Placed? = { id -> listOf("a", "b").indexOf(id).takeIf { it >= 0 }?.let { Placed(it + 1, timings()) } }) =
        CountHeard(player, { it.run() }, placed) { surah, heard, ms ->
            verses += heard.map { surah to it }
            time += ms
        }

    // What pauses the recitation at a place, as in the app; made before the counting, as the playback service makes it.
    private val stop = StopAt(player)

    /** Plays on to [ms] of the first recording, where the player pauses itself. */
    private fun playTo(ms: Long) {
        stop.set("a", ms)
        player.play()
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
    }

    @Test
    fun everyVerseOfEveryRecordingPlayedIsCountedAndTheLastWhenTheRecordingRunsOut() {
        count()
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        // The second surah's too, though nothing but the player went on to it; and each surah's last verse.
        assertEquals(all.map { 1 to it } + all.map { 2 to it }, verses)
        // The time of the two recordings there are timings for, 998 seconds of each, told of every four or so.
        assertTrue("counted $time ms", time in 1_990_000..1_996_500)
    }

    @Test
    fun aVerseBegunInTheMiddleIsNotCountedAndNorIsOneLeftBeforeItsEnd() {
        count()
        player.seekTo(0, 4_000)
        playTo(7_800)
        assertEquals("the first was begun in its middle and the third not played to its end", listOf(1 to 1), verses)

        verses.clear()
        player.seekTo(0, 2_500)
        playTo(4_000)
        // Left in the first verse for the start of the third: the first wasn't heard to its end, the second not at all.
        player.seekTo(0, 7_000)
        playTo(8_800)
        assertEquals(listOf(1 to 2), verses)
    }

    @Test
    fun aVersePausedInAndTakenUpWhereItStoppedIsCounted() {
        count()
        playTo(4_000)
        assertEquals(emptyList<Pair<Int, Int>>(), verses)
        playTo(5_800)
        assertEquals(listOf(1 to 0), verses)
    }

    @Test
    fun aRecitationThatStopsAtTheSurahsEndHasItsLastVerseCountedAndNothingOfTheNext() {
        stop.atEnd = true
        count()
        player.play()
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
        assertEquals("a", player.currentMediaItem!!.mediaId)
        assertEquals(all.map { 1 to it }, verses)
    }

    @Test
    fun aSurahSaidTwiceIsCountedEachTimeItIsSaid() {
        stop.atEnd = true
        stop.set("a", -1, backTo = 0, times = 2)
        count()
        player.play()
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
        assertEquals(all.map { 1 to it } + all.map { 1 to it }, verses)
    }

    @Test
    fun versesPlayedBeforeTheirTimingsWereThereAreCountedOnceTheyAre() {
        // A recording still being listened to: nothing of it at first, then its first two verses, then all of it.
        var asked = 0
        count { id -> if (id != "a") null else when (asked++) {
            0 -> null
            1 -> Placed(1, timings(complete = false))
            else -> Placed(1, timings())
        } }
        playTo(5_500)
        assertEquals("its timings aren't there yet", emptyList<Pair<Int, Int>>(), verses)
        playTo(12_500)
        assertEquals(all.map { 1 to it }, verses)
    }
}
