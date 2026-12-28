package app.fajralarm.core

import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the qibla is from a place: the direction of the shortest way over the globe to the
 * Kaaba, as degrees clockwise from true north, and how far that way is.
 */
object Qibla {

    const val KAABA_LATITUDE = 21.422487
    const val KAABA_LONGITUDE = 39.826206

    /** Facing the qibla counts as being within this many degrees of it. */
    const val FACING_WITHIN = 3f

    private const val EARTH_RADIUS_KM = 6371.0088

    /** Degrees clockwise from true north, 0 up to 360. */
    fun bearing(latitude: Double, longitude: Double): Double {
        val lat = rad(latitude)
        val kaaba = rad(KAABA_LATITUDE)
        val east = rad(KAABA_LONGITUDE - longitude)
        val y = sin(east) * cos(kaaba)
        val x = cos(lat) * sin(kaaba) - sin(lat) * cos(kaaba) * cos(east)
        return Directions.fold(deg(atan2(y, x)))
    }

    fun distanceKm(latitude: Double, longitude: Double): Double {
        val lat = rad(latitude)
        val kaaba = rad(KAABA_LATITUDE)
        val a = sin((kaaba - lat) / 2).let { it * it } +
            cos(lat) * cos(kaaba) * sin(rad(KAABA_LONGITUDE - longitude) / 2).let { it * it }
        return 2 * EARTH_RADIUS_KM * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    private fun rad(degrees: Double) = degrees * PI / 180
    private fun deg(radians: Double) = radians * 180 / PI
}

/** Directions round the horizon, in degrees clockwise from north. */
object Directions {

    /** [degrees] folded into 0 up to 360. */
    fun fold(degrees: Double): Double = degrees - 360 * floor(degrees / 360)

    fun fold(degrees: Float): Float = degrees - 360 * floor(degrees / 360)

    /** The shorter way round from [from] to [to]: to the right as far as 180, to the left as far as -180. */
    fun turn(from: Float, to: Float): Float {
        val d = fold(to - from)
        return if (d > 180) d - 360 else d
    }

    /**
     * A reading [next] taken up after [previous], eased by [share] of the way so the dial
     * doesn't shake with the sensor, going the shorter way round past north.
     */
    fun ease(previous: Float, next: Float, share: Float): Float = fold(previous + turn(previous, next) * share)

    /** Which of [points] equal parts of the horizon [degrees] is in, north being 0: 8 for N, NE, E and so on. */
    fun point(degrees: Double, points: Int = 8): Int = (floor(fold(degrees) / (360.0 / points) + 0.5).toInt()) % points

    /**
     * Which way the phone points, in degrees clockwise from the north its sensors go by, from
     * the nine numbers of its rotation matrix [r] (row by row, as Android gives it: east, north
     * and up across the phone's right, top and face). Lying flat or tilted it is the way its
     * top points; held upright, where the top points at the sky, it is the way its back faces.
     */
    fun heading(r: FloatArray): Float {
        val flat = abs(r[8]) >= UPRIGHT
        val east = if (flat) r[1] else -r[2]
        val north = if (flat) r[4] else -r[5]
        return fold((atan2(east.toDouble(), north.toDouble()) * 180 / PI).toFloat())
    }

    /** The cosine of the tilt past which the phone counts as held upright: 60 degrees from flat. */
    private const val UPRIGHT = 0.5f
}

/** Where something in the sky is: degrees clockwise from true north, and degrees above the horizon. */
data class SkyPoint(val azimuth: Double, val altitude: Double) {
    /** High enough to be seen and to turn towards. */
    val up: Boolean get() = altitude > 0
}

/**
 * Where the sun and the moon stand over a place at one moment, from their low-precision
 * positions: the sun to about a hundredth of a degree, the moon to about half a degree,
 * seen from the place itself and not from the middle of the earth.
 */
object Sky {

    fun sun(instant: Instant, latitude: Double, longitude: Double): SkyPoint {
        val d = days(instant)
        val g = 357.529 + 0.98560028 * d
        val l = 280.459 + 0.98564736 * d + 1.915 * s(g) + 0.020 * s(2 * g)
        return horizon(d, l, 0.0, 0.0, latitude, longitude)
    }

    fun moon(instant: Instant, latitude: Double, longitude: Double): SkyPoint {
        val d = days(instant)
        val t = d / 36_525.0
        val l = 218.32 + 481_267.881 * t +
            6.29 * s(135.0 + 477_198.87 * t) -
            1.27 * s(259.3 - 413_335.36 * t) +
            0.66 * s(235.7 + 890_534.22 * t) +
            0.21 * s(269.9 + 954_397.74 * t) -
            0.19 * s(357.5 + 35_999.05 * t) -
            0.11 * s(186.5 + 966_404.03 * t)
        val b = 5.13 * s(93.3 + 483_202.02 * t) +
            0.28 * s(228.2 + 960_400.89 * t) -
            0.28 * s(318.3 + 6_003.15 * t) -
            0.17 * s(217.6 - 407_332.21 * t)
        val parallax = 0.9508 +
            0.0518 * c(135.0 + 477_198.87 * t) +
            0.0095 * c(259.3 - 413_335.36 * t) +
            0.0078 * c(235.7 + 890_534.22 * t) +
            0.0028 * c(269.9 + 954_397.74 * t)
        return horizon(d, l, b, parallax, latitude, longitude)
    }

    /** The angle between two points of the sky, in degrees. */
    fun apart(a: SkyPoint, b: SkyPoint): Double {
        val cosine = s(a.altitude) * s(b.altitude) + c(a.altitude) * c(b.altitude) * c(a.azimuth - b.azimuth)
        return Math.toDegrees(kotlin.math.acos(cosine.coerceIn(-1.0, 1.0)))
    }

    /**
     * From a place on the ecliptic ([longitude] along it and [latitude] off it, in degrees)
     * to a place over the horizon. [parallax] is how much lower the thing stands at the
     * horizon for being seen from the earth's surface: nothing for the sun, about a degree for the moon.
     */
    private fun horizon(d: Double, longitude: Double, latitude: Double, parallax: Double, lat: Double, lng: Double): SkyPoint {
        val tilt = 23.439 - 0.00000036 * d
        val x = c(latitude) * c(longitude)
        val y = c(tilt) * c(latitude) * s(longitude) - s(tilt) * s(latitude)
        val z = s(tilt) * c(latitude) * s(longitude) + c(tilt) * s(latitude)
        val rightAscension = Math.toDegrees(atan2(y, x))
        val declination = Math.toDegrees(asin(z.coerceIn(-1.0, 1.0)))
        // How far west of the meridian it is, from the turn of the earth since the start of 2000.
        val hour = 280.46061837 + 360.98564736629 * d + lng - rightAscension
        val altitude = Math.toDegrees(asin((s(lat) * s(declination) + c(lat) * c(declination) * c(hour)).coerceIn(-1.0, 1.0)))
        val azimuth = Math.toDegrees(atan2(-c(declination) * s(hour), s(declination) * c(lat) - c(declination) * c(hour) * s(lat)))
        return SkyPoint(Directions.fold(azimuth), altitude - parallax * c(altitude))
    }

    /** Days from the start of 2000 (J2000.0). */
    private fun days(instant: Instant): Double = (instant.epochSecond - 946_728_000L) / 86_400.0

    private fun s(degrees: Double) = sin(degrees * PI / 180)
    private fun c(degrees: Double) = cos(degrees * PI / 180)
}
