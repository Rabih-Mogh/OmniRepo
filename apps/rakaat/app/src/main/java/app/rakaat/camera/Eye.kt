package app.rakaat.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rakaat.core.Grey
import app.rakaat.core.Joint
import app.rakaat.core.Lips
import app.rakaat.core.Point
import app.rakaat.core.Pose
import app.rakaat.data.Store
import app.rakaat.pose.Landmark
import app.rakaat.pose.Model
import app.rakaat.pose.Picture
import app.rakaat.pose.Reader
import java.util.concurrent.Executors
import kotlin.math.asin
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The camera's view, and the body found in each picture of it. Each picture is read on
 * the phone and dropped: none is kept, and none leaves the phone. The models that read
 * them have to be on the phone already (see Model); without them nobody is ever found.
 *
 * @param front the front camera; the back one if not, or if the phone hasn't the one asked for
 * @param whole whether the whole picture is shown, with bands where the view's shape isn't
 *   the picture's; if not, the picture fills the view and what overhangs is cut off
 * @param onPose called off the main thread with the time of each picture, the body in it,
 *   or null where none was found, and the picture itself to take more out of, which is
 *   only good until the call returns
 */
@Composable
fun Eye(front: Boolean, whole: Boolean = false, modifier: Modifier = Modifier, onPose: (at: Long, pose: Pose?, scene: Scene?) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val report by rememberUpdatedState(onPose)
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    // Reading carefully, the larger models are what reads, once they are on the phone.
    val careful by Store.careful.collectAsStateWithLifecycle()
    val full by Model.careful.collectAsStateWithLifecycle()
    val larger = careful && full == Model.State.Ready
    // The lips are a few pixels of the picture, so reading them asks for a finer one.
    val fine by Store.lips.collectAsStateWithLifecycle()

    DisposableEffect(front, owner, larger, fine) {
        val worker = Executors.newSingleThreadExecutor()
        // How the phone is leant and how wide its camera sees, which is what lets a bow
        // toward the camera be measured from wherever the phone stands.
        val lean = Lean(context)
        var lens: Lens? = null
        var facesUser = front
        // Made on the worker's thread with the first picture, since loading the models takes a moment.
        var large = if (larger) Model.carefulFiles(context) else null
        var models = large ?: Model.files(context)
        var reader: Reader? = null
        var unreadable = false
        var failures = 0
        var bytes = ByteArray(0)
        // The camera's view and the pictures that are read have the same shape, so a body
        // drawn over the view lands where the body is.
        val shape = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(if (fine) Size(1280, 960) else Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
            )
            .build()
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(shape)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(worker) { picture ->
            // Follows the phone being turned, which doesn't start the screen again.
            view.display?.rotation?.let { if (analysis.targetRotation != it) analysis.targetRotation = it }
            val at = SystemClock.elapsedRealtime()
            var scene: Scene? = null
            val found = try {
                val turn = picture.imageInfo.rotationDegrees
                val plane = picture.planes[0]
                val pixels = plane.buffer
                if (bytes.size != pixels.remaining()) bytes = ByteArray(pixels.remaining())
                pixels.get(bytes)
                val upright = Picture(bytes, picture.width, picture.height, plane.rowStride, turn)
                val using = models
                if (reader == null && using != null && !unreadable) {
                    try {
                        reader = Reader(using.detector, using.landmarks)
                    } catch (e: Exception) {
                        if (large != null) {
                            // The larger models can't be loaded: the usual ones read on from the next picture.
                            large = null
                            models = Model.files(context)
                            Model.discardCareful(context)
                        } else {
                            // The models on the phone can't be loaded: they are fetched afresh, once.
                            unreadable = true
                            Model.discard(context)
                        }
                    } catch (e: LinkageError) {
                        // A phone the model runner wasn't built for. Nobody is ever found.
                        unreadable = true
                    }
                }
                // The screen's side looks up as far as the phone leans back; the other side looks down by as much.
                val lift = lean.degrees?.let { if (facesUser) it else -it }
                val focal = lens?.focal(upright.width.toFloat(), upright.height.toFloat())
                val joints = reader?.read(upright, at)
                scene = object : Scene {
                    override fun face(): FloatArray? = joints?.face(upright)
                    override fun grey(wide: Int): Grey {
                        val tall = (wide * upright.height / upright.width).coerceAtLeast(1)
                        return Grey(wide, tall, upright.small(wide, tall))
                    }
                }
                joints?.pose(upright.width.toFloat(), upright.height.toFloat(), lift, focal)
            } catch (e: Exception) {
                // A picture that can't be read is a picture with nobody in it. Said in the
                // phone's log the first time and now and then after, so it can be found out.
                if (failures++ % 200 == 0) Log.w("Rakaat", "A picture couldn't be read", e)
                null
            }
            // The picture is still in hand while what was made of it is taken in.
            try {
                report(at, found, scene)
            } finally {
                picture.close()
            }
        }

        val cameras = ProcessCameraProvider.getInstance(context)
        var bound: ProcessCameraProvider? = null
        cameras.addListener({
            // No camera that can be opened: the screen keeps saying nobody is in view.
            val provider = try {
                cameras.get()
            } catch (_: Exception) {
                return@addListener
            }
            bound = provider
            val preview = Preview.Builder()
                .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build())
                .build()
            preview.surfaceProvider = view.surfaceProvider
            val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val other = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            try {
                provider.unbindAll()
                val has = provider.hasCamera(wanted)
                val camera = provider.bindToLifecycle(owner, if (has) wanted else other, preview, analysis)
                facesUser = front == has
                lens = Lens.of(camera.cameraInfo)
            } catch (_: Exception) {
                // The same.
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            lean.stop()
            bound?.unbindAll()
            analysis.clearAnalyzer()
            // After the picture being read, if one is.
            worker.execute { reader?.close() }
            worker.shutdown()
        }
    }

    AndroidView(
        factory = { view },
        modifier = modifier,
        update = { it.scaleType = if (whole) PreviewView.ScaleType.FIT_CENTER else PreviewView.ScaleType.FILL_CENTER },
    )
}

/**
 * How far back the phone leans, from the pull of gravity on it: 0 standing upright, 90
 * lying on its back with the screen up, negative leaning forward. It is the same however
 * the phone is turned, upright or on its side.
 */
private class Lean(context: Context) : SensorEventListener {
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    /** Null on a phone that can't feel gravity, and until it first has. */
    @Volatile
    var degrees: Float? = null
        private set

    init {
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor != null) sensors?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensors?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val pull = sqrt(x * x + y * y + z * z)
        if (pull < 1f) return
        // The pull along the line out of the screen, as a share of all of it.
        val now = Math.toDegrees(asin((z / pull).coerceIn(-1f, 1f)).toDouble()).toFloat()
        // Smoothed, since a phone shakes a little even when it is stood against something.
        degrees = degrees?.let { it + 0.1f * (now - it) } ?: now
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/** A camera's lens: how far it is from the sensor, and the sensor's size, all in millimetres. */
private class Lens(private val length: Float, private val long: Float, private val short: Float) {

    /**
     * How far the lens is from a picture of this size, in the picture's pixels. The
     * picture is taken to be the largest of its shape that fits on the sensor. Null when
     * the answer isn't one a phone camera could have.
     */
    fun focal(width: Float, height: Float): Float? {
        val longSide = max(width, height)
        val shortSide = min(width, height)
        if (shortSide <= 0f) return null
        val focal = if (long / short >= longSide / shortSide) length / short * shortSide else length / long * longSide
        return focal.takeIf { it / longSide in 0.45f..1.8f }
    }

    companion object {
        /** Null when the phone doesn't say. */
        @OptIn(ExperimentalCamera2Interop::class)
        fun of(info: androidx.camera.core.CameraInfo): Lens? = try {
            val camera = Camera2CameraInfo.from(info)
            val length = camera.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
            val sensor = camera.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            if (length == null || sensor == null || length <= 0f || sensor.width <= 0f || sensor.height <= 0f) {
                null
            } else {
                Lens(length, max(sensor.width, sensor.height), min(sensor.width, sensor.height))
            }
        } catch (_: Exception) {
            null
        }
    }
}

/** What can still be taken out of the picture a body was read from, while that picture is in hand. */
interface Scene {
    /** The face as [Lips] reads it, or null where it can't be made out well enough for that. */
    fun face(): FloatArray?

    /** The whole picture made small and grey, [wide] across. */
    fun grey(wide: Int): Grey
}

/**
 * The face cut out of [picture] for the lips to be read from: both eyes and both corners
 * of the mouth have to be read, the face upright in the picture and turned no further
 * than half way to the side, and large enough for a mouth to be more than a pixel or two.
 */
private fun List<Landmark>.face(picture: Picture): FloatArray? {
    val leftEye = this[2]
    val rightEye = this[5]
    val leftMouth = this[9]
    val rightMouth = this[10]
    if (listOf(leftEye, rightEye, leftMouth, rightMouth).any { it.presence < 0.5f || it.visibility < 0.5f }) return null
    val eyeX = (leftEye.x + rightEye.x) / 2
    val eyeY = (leftEye.y + rightEye.y) / 2
    val mouthX = (leftMouth.x + rightMouth.x) / 2
    val mouthY = (leftMouth.y + rightMouth.y) / 2
    val length = sqrt((eyeX - mouthX) * (eyeX - mouthX) + (eyeY - mouthY) * (eyeY - mouthY))
    if (length < 8f || (mouthY - eyeY) / length < 0.7f) return null
    val apart = sqrt((leftEye.x - rightEye.x) * (leftEye.x - rightEye.x) + (leftEye.y - rightEye.y) * (leftEye.y - rightEye.y))
    if (apart / length !in 0.5f..1.8f) return null
    return picture.face(eyeX, eyeY, mouthX, mouthY, Lips.WIDE, Lips.TALL, Lips.ACROSS, Lips.ABOVE, Lips.DOWN)
}

/**
 * The joints the reader found, as the app's own body. They are numbered as BlazePose
 * numbers them. How sure a joint is, is how sure the model is that it is in the picture.
 */
private fun List<Landmark>.pose(width: Float, height: Float, lift: Float?, focal: Float?): Pose {
    fun point(index: Int): Point = this[index].let { Point(it.x, it.y, it.presence, it.z) }
    return Pose(
        width = width,
        height = height,
        nose = point(0),
        left = mapOf(
            Joint.EAR to point(7), Joint.SHOULDER to point(11), Joint.ELBOW to point(13), Joint.WRIST to point(15),
            Joint.HIP to point(23), Joint.KNEE to point(25), Joint.ANKLE to point(27), Joint.HEEL to point(29),
            Joint.TOE to point(31),
        ),
        right = mapOf(
            Joint.EAR to point(8), Joint.SHOULDER to point(12), Joint.ELBOW to point(14), Joint.WRIST to point(16),
            Joint.HIP to point(24), Joint.KNEE to point(26), Joint.ANKLE to point(28), Joint.HEEL to point(30),
            Joint.TOE to point(32),
        ),
        lift = lift,
        focal = focal,
    )
}
