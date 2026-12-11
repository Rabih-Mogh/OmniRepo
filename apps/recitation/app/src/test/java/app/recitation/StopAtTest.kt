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
import app.recitation.player.StopAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The recitation stops at the end of the last verse chosen, by the player's own doing: with
 * no screen watching how far it has got, as when the phone is locked. The player here is
 * Media3's own, run on the test's clock, with three ten-second recordings.
 */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class StopAtTest {
    private val player = TestExoPlayerBuilder(ApplicationProvider.getApplicationContext<Context>())
        .setMediaSourceFactory(FakeMediaSourceFactory())
        .build().apply {
            setMediaItems(listOf("a", "b", "c").map { MediaItem.Builder().setMediaId(it).setUri("https://example.org/$it").build() })
            prepare()
        }
    // What the screens are told of a stretch being said over: of which recording, and how many times through so far.
    private val counted = mutableListOf<Pair<String?, Int>>()
    private val stop = StopAt(player) { track, said -> counted += track to said }

    private fun playUntilItStops() {
        player.play()
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
    }

    @Test
    fun itPausesWhereToldInTheRecordingNamed() {
        stop.set("b", 3_000)
        playUntilItStops()
        assertEquals("b", player.currentMediaItem!!.mediaId)
        assertTrue("stopped at ${player.currentPosition}", player.currentPosition in 3_000..3_300)

        // Played again from there it carries on, as the reader pressing play at the end would have it.
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        assertEquals("c", player.currentMediaItem!!.mediaId)
    }

    @Test
    fun goingBackAndRecitingTheSameVersesStopsThereAgain() {
        stop.set("a", 4_000)
        playUntilItStops()
        player.seekTo(1_000)
        playUntilItStops()
        assertTrue("stopped at ${player.currentPosition}", player.currentPosition in 4_000..4_300)
    }

    @Test
    fun theStopIsTakenAwayOrMovedWhenAskedAndStaysWhenRecordingsAreQueuedAround() {
        stop.set("a", 4_000)
        stop.set("a", -1)
        stop.set("b", 2_000)
        stop.set("b", 6_000)
        // As when the rest of a playlist is queued around the recording being played.
        player.addMediaItems(0, listOf(MediaItem.Builder().setMediaId("before").setUri("https://example.org/before").build()))
        playUntilItStops()
        assertEquals("b", player.currentMediaItem!!.mediaId)
        assertTrue("stopped at ${player.currentPosition}", player.currentPosition in 6_000..6_300)
    }

    @Test
    fun aRecordingThePlayerDoesNotHaveStopsNothing() {
        stop.set("elsewhere", 1_000)
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        assertFalse(player.isPlaying)
        assertEquals("c", player.currentMediaItem!!.mediaId)
    }

    @Test
    fun versesToBeSaidThreeTimesAreGoneBackToTwiceAndThenItStops() {
        var wentBack = 0
        player.addListener(object : Player.Listener {
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) wentBack++
            }
        })
        stop.set("a", 4_000, backTo = 1_000, times = 3)
        playUntilItStops()
        assertEquals(2, wentBack)
        assertTrue("stopped at ${player.currentPosition}", player.currentPosition in 4_000..4_300)
        // Played from their start once more, they are said three times again.
        player.seekTo(1_000)
        playUntilItStops()
        assertEquals(5, wentBack) // the reader's own going back, and two more of the player's
    }

    @Test
    fun aWholeRecordingSaidThreeTimesIsGoneBackToFromItsEndAndThenTheNextFollows() {
        var wentBack = 0
        player.addListener(object : Player.Listener {
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK && new.mediaItemIndex == 0) wentBack++
            }
        })
        // Its end, not a place in it: the whole of it, from its start.
        stop.set("a", -1, backTo = 0, times = 3)
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        // Twice gone back to, and then on through the other two recordings, which are said once each.
        assertEquals(2, wentBack)
        assertEquals("c", player.currentMediaItem!!.mediaId)
        // The screens were told each time it had been said through, and that the count was over.
        assertEquals(listOf("a" to 1, "a" to 2, "a" to 0), counted)
    }

    @Test
    fun toldToStopAtARecordingsEndItDoesNotGoOnToTheNext() {
        stop.atEnd = true
        stop.set("a", -1, backTo = 0, times = 2)
        playUntilItStops()
        // Said twice, and stopped at its very end; the next was never begun.
        assertEquals("a", player.currentMediaItem!!.mediaId)
        assertTrue("stopped at ${player.currentPosition} of ${player.duration}", player.currentPosition >= player.duration - 300)
        // And so for a recording nothing was asked of: pressed again, the next plays to its end and stops there.
        player.play()
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
        assertEquals("b", player.currentMediaItem!!.mediaId)
        assertTrue("stopped at ${player.currentPosition} of ${player.duration}", player.currentPosition >= player.duration - 300)
        // Told to go on again, it runs to the end of the last.
        stop.atEnd = false
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        assertEquals("c", player.currentMediaItem!!.mediaId)
    }

    @Test
    fun versesThatRunToTheRecordingsEndAreSaidOverFromTheirFirst() {
        var wentBackTo = mutableListOf<Long>()
        player.addListener(object : Player.Listener {
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) wentBackTo += new.positionMs
            }
        })
        stop.atEnd = true
        stop.set("b", -1, backTo = 6_000, times = 2)
        player.seekTo(1, 6_000)
        wentBackTo.clear()
        playUntilItStops()
        assertEquals(listOf(6_000L), wentBackTo)
        assertEquals("b", player.currentMediaItem!!.mediaId)
    }

    @Test
    fun versesChosenThatRunToTheEndStopThereThoughTheRecitationGoesOnElsewhere() {
        // Not told to stop at a surah's end; but these are verses that were chosen, said once.
        stop.set("a", -1, backTo = 6_000, thenStop = true)
        player.seekTo(0, 6_000)
        playUntilItStops()
        assertEquals("a", player.currentMediaItem!!.mediaId)
        // The whole of the next, asked for once, runs on into the last as ever.
        stop.set("b", -1, backTo = 0)
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        assertEquals("c", player.currentMediaItem!!.mediaId)
    }

    @Test
    fun askedForAgainJustAsItStandsTheCountIsKept() {
        stop.set("a", 3_000, backTo = 500, times = 3)
        player.play()
        TestPlayerRunHelper.runUntilPositionDiscontinuity(player, Player.DISCONTINUITY_REASON_SEEK)
        // As when the surah's screen is left and come back to, which asks for the same again.
        stop.set("a", 3_000, backTo = 500, times = 3)
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
        assertEquals(listOf(1, 2, 0), counted.map { it.second })
    }

    @Test
    fun versesSaidUntilStoppedKeepBeingGoneBackTo() {
        stop.set("a", 3_000, backTo = 500, times = 0)
        player.play()
        repeat(4) { TestPlayerRunHelper.runUntilPositionDiscontinuity(player, Player.DISCONTINUITY_REASON_SEEK) }
        assertTrue(player.playWhenReady)
        assertEquals("a", player.currentMediaItem!!.mediaId)
        // And how many times is a plain sum.
        assertTrue(StopAt.saidAgain(times = 0, said = 99))
        assertTrue(StopAt.saidAgain(times = 3, said = 2) && !StopAt.saidAgain(times = 3, said = 3) && !StopAt.saidAgain(times = 1, said = 1))
    }
}
