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
import app.recitation.player.Skips
import app.recitation.player.StopAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A dhikr its reciter says again is played once: the player jumps over the stretches a
 * recording's timings give for that, by its own doing, as with the phone locked. The
 * player here is Media3's own, run on the test's clock, with ten-second recordings.
 */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class SkipsTest {
    private val player = TestExoPlayerBuilder(ApplicationProvider.getApplicationContext<Context>())
        .setMediaSourceFactory(FakeMediaSourceFactory())
        .build().apply {
            setMediaItems(listOf("adhkar", "surah").map { MediaItem.Builder().setMediaId(it).setUri("https://example.org/$it").build() })
            prepare()
        }
    private var wanted = true

    // Where the player was moved from and to, other than by playing on.
    private val jumps = ArrayList<Pair<Long, Long>>()

    init {
        player.addListener(object : Player.Listener {
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) jumps += old.positionMs to new.positionMs
            }
        })
        // The first recording says a dhikr again from the second second to the sixth; the other is a surah.
        Skips(player, { if (it == "adhkar") listOf(2_000 until 6_000) else emptyList() }) { wanted }
    }

    private fun playTo(ms: Long) {
        StopAt(player).set("adhkar", ms)
        player.play()
        TestPlayerRunHelper.runUntilPlayWhenReady(player, false)
    }

    @Test
    fun whatIsSaidAgainIsJumpedOverAsItPlays() {
        playTo(8_000)
        assertEquals(1, jumps.size)
        assertTrue("jumped from ${jumps[0].first}", jumps[0].first in 2_000..2_300)
        assertEquals(6_000L, jumps[0].second)
        assertTrue("stopped at ${player.currentPosition}", player.currentPosition in 8_000..8_300)
    }

    @Test
    fun notWhenTheListenerWantsAllOfIt() {
        wanted = false
        playTo(8_000)
        assertTrue(jumps.isEmpty())
    }

    @Test
    fun aPlaceGoneToByHandInsideSuchAStretchIsPlayedFromThere() {
        player.seekTo(3_000)
        jumps.clear()
        playTo(8_000)
        assertTrue("no jump but the reader's own: $jumps", jumps.isEmpty())
    }

    @Test
    fun aRecordingWithNothingSaidAgainPlaysThrough() {
        player.seekTo(1, 0)
        jumps.clear()
        player.play()
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)
        assertTrue(jumps.isEmpty())
    }
}
