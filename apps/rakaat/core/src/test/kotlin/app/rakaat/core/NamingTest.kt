package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NamingTest {
    @Test
    fun `a prayer with as many rakaat as the prayer of its time is called by its name`() {
        assertEquals(Named(Kind.FARD, Window.FAJR), named(Window.FAJR, 2))
        assertEquals(Named(Kind.FARD, Window.DHUHR), named(Window.DHUHR, 4))
        assertEquals(Named(Kind.FARD, Window.ASR), named(Window.ASR, 4))
        assertEquals(Named(Kind.FARD, Window.MAGHRIB), named(Window.MAGHRIB, 3))
        assertEquals(Named(Kind.FARD, Window.ISHA), named(Window.ISHA, 4))
    }

    @Test
    fun `any other count is only said to be in that time`() {
        assertEquals(Named(Kind.WITHIN, Window.DHUHR), named(Window.DHUHR, 2))
        assertEquals(Named(Kind.WITHIN, Window.MAGHRIB), named(Window.MAGHRIB, 2))
        assertEquals(Named(Kind.WITHIN, Window.ISHA), named(Window.ISHA, 2))
        assertEquals(Named(Kind.WITHIN, Window.FAJR), named(Window.FAJR, 4))
    }

    @Test
    fun `an odd count in the night is the witr`() {
        assertEquals(Named(Kind.WITR, Window.ISHA), named(Window.ISHA, 3))
        assertEquals(Named(Kind.WITR, Window.ISHA), named(Window.ISHA, 1))
        assertEquals(Named(Kind.WITR, Window.LAST_THIRD), named(Window.LAST_THIRD, 3))
        // Three at Maghrib is Maghrib.
        assertEquals(Named(Kind.FARD, Window.MAGHRIB), named(Window.MAGHRIB, 3))
    }

    @Test
    fun `the forenoon and the last of the night have prayers of their own`() {
        assertEquals(Named(Kind.DUHA, Window.DUHA), named(Window.DUHA, 2))
        assertEquals(Named(Kind.DUHA, Window.DUHA), named(Window.DUHA, 4))
        assertEquals(Named(Kind.NIGHT, Window.LAST_THIRD), named(Window.LAST_THIRD, 2))
    }

    @Test
    fun `no time, no name`() {
        assertNull(named(null, 4))
        assertNull(named(Window.DHUHR, 0))
        assertNull(Window.of(null))
        assertNull(Window.of("SUNRISE"))
        assertEquals(Window.MAGHRIB, Window.of("MAGHRIB"))
    }
}
