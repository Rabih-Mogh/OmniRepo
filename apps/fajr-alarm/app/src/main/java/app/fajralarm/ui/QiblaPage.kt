package app.fajralarm.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.fajralarm.R
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.Directions
import app.fajralarm.core.Qibla
import app.fajralarm.core.Sky
import app.fajralarm.core.SkyPoint
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/** What the phone's compass says: where the top of the screen points from true north, and whether it is unsure. */
internal data class CompassReading(val heading: Float, val weak: Boolean)

/**
 * The phone's compass, read while the Qibla page is showing. It goes by the phone's own
 * fusing of its sensors where it has that, and by its magnet and its sense of down where it
 * hasn't; a phone with no magnet has no compass ([available]). What it gives is turned from
 * magnetic north to true north for the place, which the qibla is counted from.
 */
internal class PhoneCompass(
    private val context: Context,
    latitude: Double,
    longitude: Double,
    private val onReading: (CompassReading) -> Unit,
) : SensorEventListener {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val fused = sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val magnet = sensors?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val down = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** How far magnetic north is from true north here, east of it being more. */
    private val declination = GeomagneticField(latitude.toFloat(), longitude.toFloat(), 0f, System.currentTimeMillis()).declination

    private val pull = FloatArray(3)
    private val field = FloatArray(3)
    private var hasPull = false
    private var hasField = false
    private val matrix = FloatArray(9)
    private val turned = FloatArray(9)
    private var heading: Float? = null
    private var weak = false

    val available: Boolean get() = magnet != null && (fused != null || down != null)

    fun start() {
        if (!available) return
        heading = null
        if (fused != null) {
            sensors?.registerListener(this, fused, SensorManager.SENSOR_DELAY_UI)
            // The magnet is listened to as well, for how sure it is.
            sensors?.registerListener(this, magnet, SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            sensors?.registerListener(this, down, SensorManager.SENSOR_DELAY_UI)
            sensors?.registerListener(this, magnet, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensors?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                publish(share = 0.35f)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                blend(pull, event.values, hasPull)
                hasPull = true
                fromMagnet()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                weak = event.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                if (fused == null) {
                    blend(field, event.values, hasField)
                    hasField = true
                    fromMagnet()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) weak = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
    }

    private fun fromMagnet() {
        if (hasPull && hasField && SensorManager.getRotationMatrix(matrix, null, pull, field)) publish(share = 0.2f)
    }

    /** The raw readings shake, so each one moves the kept value a seventh of the way. */
    private fun blend(kept: FloatArray, next: FloatArray, started: Boolean) {
        for (i in 0..2) kept[i] = if (started) kept[i] + (next[i] - kept[i]) * 0.15f else next[i]
    }

    private fun publish(share: Float) {
        // The dial is drawn on the screen, so it is the top of the screen that points, whichever way the phone is turned.
        val (x, y) = when (ContextCompat.getDisplayOrDefault(context).rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        val from = if (SensorManager.remapCoordinateSystem(matrix, x, y, turned)) turned else matrix
        val next = Directions.fold(Directions.heading(from) + declination)
        val eased = heading?.let { Directions.ease(it, next, share) } ?: next
        heading = eased
        onReading(CompassReading(eased, weak))
    }
}

/**
 * The page that finds the qibla. Its dial has the direction the top of the phone points at
 * its top, the qibla marked on its rim, and the sun and the moon where they stand in the sky.
 * With the phone's compass the dial turns as the phone does, and the page says which way to
 * turn and when the phone faces the qibla. Without one, or when it is asked to, the dial
 * goes by the sky: it is drawn with the qibla at the top, and the phone is turned until the
 * sun or the moon on it is in line with the one in the sky. Without a location it asks for one.
 */
@Composable
internal fun QiblaPage(settings: AlarmSettings, tick: Int, onSetLocation: () -> Unit) {
    val context = LocalContext.current
    PageTitle(stringResource(R.string.tab_qibla))
    val latitude = settings.latitude
    val longitude = settings.longitude
    if (latitude == null || longitude == null) {
        Section(title = null) {
            Text(stringResource(R.string.qibla_no_location), style = MaterialTheme.typography.bodyLarge)
            FilledTonalButton(onClick = onSetLocation) { Text(stringResource(R.string.set_location)) }
        }
        return
    }
    Text(
        settings.locationName(context),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp),
    )

    val qibla = remember(latitude, longitude) { Qibla.bearing(latitude, longitude).toFloat() }
    var reading by remember { mutableStateOf<CompassReading?>(null) }
    val compass = remember(latitude, longitude) { PhoneCompass(context, latitude, longitude) { reading = it } }
    var askedForSky by rememberSaveable { mutableStateOf(false) }
    val bySky = askedForSky || !compass.available
    LifecycleResumeEffect(compass, bySky) {
        if (!bySky) compass.start()
        onPauseOrDispose {
            compass.stop()
            reading = null
        }
    }

    // The sun moves a degree in four minutes, so the sky is looked at again three times a minute.
    var now by remember(tick) { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            now = Instant.now()
        }
    }
    val sun = remember(now, latitude, longitude) { Sky.sun(now, latitude, longitude).takeIf { it.up } }
    val moon = remember(now, latitude, longitude) { Sky.moon(now, latitude, longitude).takeIf { it.up } }

    val heading = reading?.heading.takeIf { !bySky }
    val turn = heading?.let { Directions.turn(it, qibla) }
    // Once facing it, a small shake of the hand doesn't take it away again.
    val was = remember { booleanArrayOf(false) }
    val facing = turn != null && abs(turn) <= if (was[0]) Qibla.FACING_WITHIN * 2 else Qibla.FACING_WITHIN
    was[0] = facing
    val view = LocalView.current
    LaunchedEffect(facing) {
        if (facing) {
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
            )
        }
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (compass.available) QiblaBySwitch(bySky) { askedForSky = it }

            // What the dial is turned by: the phone's heading, and in the sky's way the qibla itself, which is then at the top.
            val top = heading ?: qibla
            val guide = if (bySky) sun ?: moon else null
            val headline = when {
                bySky && sun != null -> skyLine(sun, qibla, R.string.qibla_sun_right, R.string.qibla_sun_left, R.string.qibla_sun_ahead)
                bySky && moon != null -> skyLine(moon, qibla, R.string.qibla_moon_right, R.string.qibla_moon_left, R.string.qibla_moon_ahead)
                bySky -> stringResource(R.string.qibla_sky_none)
                turn == null -> stringResource(R.string.qibla_waiting)
                facing -> stringResource(R.string.qibla_facing)
                turn > 0 -> stringResource(R.string.qibla_turn_right, abs(turn).roundToInt())
                else -> stringResource(R.string.qibla_turn_left, abs(turn).roundToInt())
            }
            QiblaDial(
                top = top, qibla = qibla, facing = facing, sun = sun, moon = moon, guide = guide,
                description = stringResource(R.string.qibla_dial, headline),
                modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp).aspectRatio(1f),
            )

            Text(headline, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            val how = when {
                bySky && sun != null -> stringResource(R.string.qibla_sky_how_sun)
                bySky && moon != null -> stringResource(R.string.qibla_sky_how_moon)
                bySky -> stringResource(R.string.qibla_sky_none_how)
                sun != null || moon != null -> stringResource(R.string.qibla_compass_how) + " " + stringResource(R.string.qibla_compass_check)
                else -> stringResource(R.string.qibla_compass_how)
            }
            Text(
                how,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!bySky && reading?.weak == true) {
                Text(
                    stringResource(R.string.qibla_compass_weak),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            if (!compass.available) {
                Text(
                    stringResource(R.string.qibla_no_compass),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    // Where it is in figures, for a compass in the hand or a map.
    Section(title = null) {
        val points = stringArrayResource(R.array.qibla_points)
        Text(
            stringResource(R.string.qibla_bearing, qibla.roundToInt(), points[Directions.point(qibla.toDouble())]),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(
                R.string.qibla_distance,
                String.format(Locale.getDefault(), "%,d", Qibla.distanceKm(latitude, longitude).roundToInt()),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** How far to the right or the left of the qibla the sun or the moon stands, in words. */
@Composable
private fun skyLine(point: SkyPoint, qibla: Float, right: Int, left: Int, ahead: Int): String {
    val turn = Directions.turn(qibla, point.azimuth.toFloat())
    val degrees = abs(turn).roundToInt()
    return when {
        degrees == 0 -> stringResource(ahead)
        turn > 0 -> stringResource(right, degrees)
        else -> stringResource(left, degrees)
    }
}

/** The two ways the dial can go, side by side; the one in use is raised. */
@Composable
private fun QiblaBySwitch(bySky: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp),
    ) {
        listOf(false to R.string.qibla_by_compass, true to R.string.qibla_by_sky).forEach { (value, label) ->
            val on = value == bySky
            Box(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onChange(value) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The dial. The direction [top] is at its top, under a fixed mark that stands for the top of
 * the phone; north, east, south and west are lettered inside a ring of ticks five degrees
 * apart; the [qibla] is a filled marker on the rim with a needle from the middle towards it;
 * and the [sun] and the [moon] sit on the rim where they are in the sky, when they are up.
 * [facing] the qibla, the dial's face and ring take the accent. [guide] is the one of the two
 * the phone is turned by when it has no compass: a dotted line runs out to it.
 */
@Composable
private fun QiblaDial(
    top: Float,
    qibla: Float,
    facing: Boolean,
    sun: SkyPoint?,
    moon: SkyPoint?,
    guide: SkyPoint?,
    description: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val letters = listOf(R.string.compass_north, R.string.compass_east, R.string.compass_south, R.string.compass_west)
        .map { stringResource(it) }
    val letterStyle = MaterialTheme.typography.titleMedium
    val sunPainter = painterResource(R.drawable.ic_prayer_dhuhr)
    val moonPainter = painterResource(R.drawable.ic_prayer_isha)
    Canvas(modifier.semantics { contentDescription = description }) {
        val centre = Offset(size.width / 2, size.height / 2)
        val badge = 15.dp.toPx()
        // Outside the ring there is room for a marker that sits on it and for the fixed mark over that.
        val radius = size.minDimension / 2 - badge - 13.dp.toPx()
        fun at(direction: Float, distance: Float): Offset {
            val angle = Math.toRadians((direction - top).toDouble())
            return Offset(centre.x + distance * sin(angle).toFloat(), centre.y - distance * cos(angle).toFloat())
        }

        drawCircle(if (facing) scheme.primaryContainer else scheme.surfaceContainerHigh, radius, centre)
        drawCircle(if (facing) scheme.primary else scheme.outline, radius, centre, style = Stroke(1.5.dp.toPx()))

        for (degrees in 0 until 360 step 5) {
            val long = degrees % 30 == 0
            drawLine(
                color = if (long) scheme.onSurface.copy(alpha = 0.7f) else scheme.onSurfaceVariant.copy(alpha = 0.45f),
                start = at(degrees.toFloat(), radius - 5.dp.toPx()),
                end = at(degrees.toFloat(), radius - (if (long) 14 else 9).dp.toPx()),
                strokeWidth = (if (long) 2 else 1).dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        letters.forEachIndexed { i, letter ->
            val north = i == 0
            val text = measurer.measure(
                letter,
                letterStyle.merge(
                    TextStyle(color = if (north) scheme.onSurface else scheme.onSurfaceVariant, fontWeight = if (north) FontWeight.Bold else FontWeight.Medium),
                ),
            )
            val middle = at(i * 90f, radius - 30.dp.toPx())
            drawText(text, topLeft = Offset(middle.x - text.size.width / 2f, middle.y - text.size.height / 2f))
        }

        // The line to turn the sun or the moon onto, out from the middle.
        if (guide != null) {
            drawLine(
                color = scheme.onSurfaceVariant,
                start = centre,
                end = at(guide.azimuth.toFloat(), radius - badge),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
                cap = StrokeCap.Round,
            )
        }

        // The needle: wide at the middle and thin towards the qibla, stopping short of the letters.
        val tip = at(qibla, radius - 46.dp.toPx())
        val needle = Path().apply {
            val left = at(qibla - 90f, 6.dp.toPx())
            val right = at(qibla + 90f, 6.dp.toPx())
            moveTo(left.x, left.y)
            lineTo(tip.x, tip.y)
            lineTo(right.x, right.y)
            close()
        }
        drawPath(needle, scheme.primary)
        drawCircle(scheme.primary, 7.dp.toPx(), centre)
        drawCircle(if (facing) scheme.primaryContainer else scheme.surfaceContainerHigh, 2.5.dp.toPx(), centre)

        // On the rim: the moon and the sun, each on a disc of the card's own colour, and over them the qibla.
        fun onRim(point: SkyPoint, painter: Painter, lit: Boolean) {
            val middle = at(point.azimuth.toFloat(), radius)
            drawCircle(scheme.surfaceContainer, badge, middle)
            drawCircle(if (lit) scheme.onSurface else scheme.outline, badge, middle, style = Stroke((if (lit) 2 else 1).dp.toPx()))
            icon(painter, middle, 20.dp.toPx(), scheme.onSurface)
        }
        if (moon != null) onRim(moon, moonPainter, lit = guide === moon)
        if (sun != null) onRim(sun, sunPainter, lit = guide === sun)
        val target = at(qibla, radius)
        drawCircle(scheme.primary, badge, target)
        val side = 11.dp.toPx()
        drawRoundRect(
            scheme.onPrimary,
            topLeft = Offset(target.x - side / 2, target.y - side / 2),
            size = Size(side, side),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )

        // The top of the phone: a fixed mark pointing down at the rim.
        val markTip = centre.y - radius - badge - 2.dp.toPx()
        val mark = Path().apply {
            moveTo(centre.x, markTip)
            lineTo(centre.x - 7.dp.toPx(), markTip - 10.dp.toPx())
            lineTo(centre.x + 7.dp.toPx(), markTip - 10.dp.toPx())
            close()
        }
        drawPath(mark, if (facing) scheme.primary else scheme.onSurface)
    }
}

private fun DrawScope.icon(painter: Painter, middle: Offset, side: Float, tint: Color) {
    translate(middle.x - side / 2, middle.y - side / 2) {
        with(painter) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
    }
}
