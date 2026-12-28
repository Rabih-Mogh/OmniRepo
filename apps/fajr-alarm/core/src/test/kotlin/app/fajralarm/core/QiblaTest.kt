package app.fajralarm.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QiblaTest {

    @Test
    fun `the qibla is the shortest way over the globe to the Kaaba`() {
        // Worked out a second way, from the Kaaba's place along each town's own east and north.
        assertEquals(161.88, Qibla.bearing(33.8938, 35.5018), 0.01) // Beirut
        assertEquals(118.99, Qibla.bearing(51.5074, -0.1278), 0.01) // London
        assertEquals(58.48, Qibla.bearing(40.7128, -74.0060), 0.01) // New York
        assertEquals(295.15, Qibla.bearing(-6.2088, 106.8456), 0.01) // Jakarta
        assertEquals(23.35, Qibla.bearing(-33.9249, 18.4241), 0.01) // Cape Town
        assertEquals(176.24, Qibla.bearing(24.4672, 39.6111), 0.01) // Medina

        assertEquals(1450.0, Qibla.distanceKm(33.8938, 35.5018), 1.0)
        assertEquals(4794.0, Qibla.distanceKm(51.5074, -0.1278), 1.0)
        assertEquals(10306.0, Qibla.distanceKm(40.7128, -74.0060), 1.0)
        assertEquals(0.0, Qibla.distanceKm(Qibla.KAABA_LATITUDE, Qibla.KAABA_LONGITUDE), 0.001)
    }

    @Test
    fun `turns go the shorter way round and a reading is eased past north`() {
        assertEquals(20f, Directions.turn(350f, 10f), 0.001f)
        assertEquals(-20f, Directions.turn(10f, 350f), 0.001f)
        assertEquals(180f, Directions.turn(0f, 180f), 0.001f)
        assertEquals(-90f, Directions.turn(90f, 0f), 0.001f)

        assertEquals(0f, Directions.ease(350f, 10f, 0.5f), 0.001f)
        assertEquals(355f, Directions.ease(10f, 340f, 0.5f), 0.001f)
        assertEquals(10f, Directions.ease(350f, 10f, 1f), 0.001f)

        assertEquals(0, Directions.point(359.0))
        assertEquals(0, Directions.point(22.0))
        assertEquals(1, Directions.point(23.0))
        assertEquals(4, Directions.point(161.88)) // Beirut's is nearer south than south-east
        assertEquals(7, Directions.point(161.88, points = 16)) // and south-south-east of sixteen
        assertEquals(3, Directions.point(118.99)) // London's is south-east
    }

    @Test
    fun `the phone points where its top does when flat and where its back faces when upright`() {
        // Turned by [heading] about the vertical, lying flat with its face up.
        fun flat(heading: Double): FloatArray {
            val a = Math.toRadians(heading)
            return floatArrayOf(
                cos(a).toFloat(), sin(a).toFloat(), 0f,
                -sin(a).toFloat(), cos(a).toFloat(), 0f,
                0f, 0f, 1f,
            )
        }
        for (heading in listOf(0.0, 45.0, 161.88, 270.0, 359.0)) {
            assertEquals(heading.toFloat(), Directions.heading(flat(heading)), 0.01f)
        }
        // Tilted up by 40 degrees towards the east it still goes by its top.
        val tilt = Math.toRadians(40.0)
        val tilted = floatArrayOf(
            0f, cos(tilt).toFloat(), -sin(tilt).toFloat(),
            -1f, 0f, 0f,
            0f, sin(tilt).toFloat(), cos(tilt).toFloat(),
        )
        assertEquals(90f, Directions.heading(tilted), 0.01f)
        // Stood upright with its back to the east: its top points at the sky, so its back says where.
        val upright = floatArrayOf(
            0f, 0f, -1f,
            -1f, 0f, 0f,
            0f, 1f, 0f,
        )
        assertEquals(90f, Directions.heading(upright), 0.01f)
    }

    @Test
    fun `the sun stands where the day's own times say it does`() {
        val beirut = PrayerCalcParams(33.8938, 35.5018, fajrAngle = 18.0)
        val zone = ZoneId.of("Asia/Beirut")
        for (date in listOf(LocalDate.of(2026, 6, 21), LocalDate.of(2026, 12, 21), LocalDate.of(2026, 3, 20))) {
            val day = PrayerTimeCalculator.compute(date, zone, beirut)
            // On the horizon at sunrise and sunset, by the 50 minutes of arc the times allow for its disc and the air.
            val rise = Sky.sun(day.sunrise!!.toInstant(), 33.8938, 35.5018)
            val set = Sky.sun(day.sunset!!.toInstant(), 33.8938, 35.5018)
            assertEquals(-0.833, rise.altitude, 0.25, "sunrise on $date")
            assertEquals(-0.833, set.altitude, 0.25, "sunset on $date")
            assertTrue(rise.azimuth in 55.0..125.0, "it rises in the east: ${rise.azimuth}")
            assertTrue(set.azimuth in 235.0..305.0, "it sets in the west: ${set.azimuth}")
            assertEquals(360.0, rise.azimuth + set.azimuth, 1.0, "as far north of east as of west")
        }
        // At the solstices it is at its highest due south, 90 less the latitude and the tilt of the earth either way.
        val june = highest(LocalDate.of(2026, 6, 21), zone)
        assertEquals(90 - 33.8938 + 23.44, june.altitude, 0.05)
        assertEquals(180.0, june.azimuth, 1.5)
        val december = highest(LocalDate.of(2026, 12, 21), zone)
        assertEquals(90 - 33.8938 - 23.44, december.altitude, 0.05)
        assertEquals(180.0, december.azimuth, 0.5)
        // And twice a year it passes straight over the Kaaba, when every shadow points away from the qibla.
        val over = Sky.sun(Instant.parse("2026-05-28T09:18:00Z"), Qibla.KAABA_LATITUDE, Qibla.KAABA_LONGITUDE)
        assertTrue(over.altitude > 89.0, "over the Kaaba: ${over.altitude}")
        val fromBeirut = Sky.sun(Instant.parse("2026-05-28T09:18:00Z"), 33.8938, 35.5018)
        assertEquals(Qibla.bearing(33.8938, 35.5018), fromBeirut.azimuth, 2.5)
    }

    @Test
    fun `the moon is before the sun in an eclipse of the sun and opposite it in one of the moon`() {
        // The eclipse of the sun on 8 April 2024, at its greatest over Mexico at 18:17 UT.
        val solar = Instant.parse("2024-04-08T18:17:00Z")
        val sun = Sky.sun(solar, 25.29, -104.14)
        val moon = Sky.moon(solar, 25.29, -104.14)
        assertTrue(sun.altitude > 60, "high in the sky there: ${sun.altitude}")
        assertTrue(Sky.apart(sun, moon) < 0.5, "the moon covers the sun: ${Sky.apart(sun, moon)}")

        // The eclipse of the moon on 7 September 2025, at its greatest at 18:12 UT, seen from Beirut.
        val lunar = Instant.parse("2025-09-07T18:12:00Z")
        val shadow = Sky.sun(lunar, 33.8938, 35.5018).let { SkyPoint(Directions.fold(it.azimuth + 180), -it.altitude) }
        val eclipsed = Sky.moon(lunar, 33.8938, 35.5018)
        assertTrue(eclipsed.up, "risen in Beirut: ${eclipsed.altitude}")
        // Seen from the ground the moon stands lower than from the middle of the earth, by up to a degree.
        assertTrue(Sky.apart(shadow, eclipsed) < 1.5, "the moon is in the earth's shadow: ${Sky.apart(shadow, eclipsed)}")
        assertTrue(abs(Directions.turn(shadow.azimuth.toFloat(), eclipsed.azimuth.toFloat())) < 1f)
    }

    private fun highest(date: LocalDate, zone: ZoneId): SkyPoint {
        val start = date.atTime(9, 0).atZone(zone).toInstant()
        return (0 until 6 * 60).map { Sky.sun(start.plusSeconds(it * 60L), 33.8938, 35.5018) }.maxBy { it.altitude }
    }
}
