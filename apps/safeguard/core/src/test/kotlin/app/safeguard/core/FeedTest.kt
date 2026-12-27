package app.safeguard.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedTest {

    @Test
    fun `a short video on the web is told by its address, and the next one from it`() {
        val one = Feed.video("https://m.youtube.com/shorts/abc123XYZ_-?feature=share")
        assertEquals("youtube.com/shorts/abc123xyz_-", one)
        assertEquals(one, Feed.video("m.youtube.com/shorts/abc123XYZ_-"))
        assertNotEquals(one, Feed.video("m.youtube.com/shorts/other"))
        assertTrue(Feed.video("www.instagram.com/reel/Cxyz123/") != null)
        assertTrue(Feed.video("instagram.com/reels/Cxyz123/") != null)
        assertTrue(Feed.video("https://www.facebook.com/reel/1234567890") != null)
        assertTrue(Feed.video("www.tiktok.com/@someone/video/7300000000000000000") != null)
    }

    @Test
    fun `any other address is not one`() {
        assertNull(Feed.video("m.youtube.com/watch?v=abc123"))
        assertNull(Feed.video("youtube.com/shorts/"))
        assertNull(Feed.video("www.instagram.com/someone/"))
        assertNull(Feed.video("notyoutube.com/shorts/abc"))
        assertNull(Feed.video("shorts"))
        assertNull(Feed.video(null))
    }

    @Test
    fun `the short-video player of an app is told by what the app calls its parts`() {
        val youtube = "com.google.android.youtube"
        assertTrue(Feed.playing(youtube, listOf("$youtube:id/toolbar", "$youtube:id/reel_recycler")))
        assertTrue(Feed.playing(youtube, listOf("$youtube:id/reel_player_page_container")))
        assertFalse(Feed.playing(youtube, listOf("$youtube:id/toolbar", "$youtube:id/watch_player")))
        assertTrue(Feed.playing("com.instagram.android", listOf("com.instagram.android:id/clips_viewer_view_pager")))
        // The tab that leads to Reels is on every page of Instagram, and is not the player.
        assertFalse(Feed.playing("com.instagram.android", listOf("com.instagram.android:id/clips_tab")))
        assertFalse(Feed.playing("com.whatsapp", listOf("com.whatsapp:id/reel_recycler")))
    }

    @Test
    fun `a burst of scrolling is one swipe`() {
        val swipes = Swipes()
        assertTrue(swipes.next(10_000))
        assertFalse(swipes.next(10_100))
        assertFalse(swipes.next(10_600))
        assertFalse(swipes.next(11_200))
        assertTrue(swipes.next(12_500))
    }
}
