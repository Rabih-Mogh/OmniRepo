package app.rakaat.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.os.SystemClock
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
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
import app.rakaat.core.Joint
import app.rakaat.core.Point
import app.rakaat.core.Pose
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import kotlin.math.asin
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import com.google.mlkit.vision.pose.Pose as Found

/**
 * The camera's view, and the body found in each picture of it. Each picture is read on
 * the phone and dropped: none is kept, and none leaves the phone.
 *
 * @param front the front camera; the back one if not, or if the phone hasn't the one asked for
 * @param onPose called off the main thread with the time of each picture and the body in it,
 *   or null where none was found
 */
@Composable
fun Eye(front: Boolean, modifier: Modifier = Modifier, onPose: (at: Long, pose: Pose?) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val report by rememberUpdatedState(onPose)
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(front, owner) {
        val worker = Executors.newSingleThreadExecutor()
        // How the phone is leant and how wide its camera sees, which is what lets a bow
        // toward the camera be measured from wherever the phone stands.
        val lean = Lean(context)
        var lens: Lens? = null
        var facesUser = front
        val detector = PoseDetection.getClient(
            PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build(),
        )
        // The camera's view and the pictures that are read have the same shape, so a body
        // drawn over the view lands where the body is.
        val shape = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(shape)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(worker) @OptIn(ExperimentalGetImage::class) { picture ->
            // Follows the phone being turned, which doesn't start the screen again.
            view.display?.rotation?.let { if (analysis.targetRotation != it) analysis.targetRotation = it }
            val image = picture.image
            if (image == null) {
                picture.close()
                return@setAnalyzer
            }
            val at = SystemClock.elapsedRealtime()
            val turn = picture.imageInfo.rotationDegrees
            val sideways = turn % 180 != 0
            val width = (if (sideways) picture.height else picture.width).toFloat()
            val height = (if (sideways) picture.width else picture.height).toFloat()
            // The screen's side looks up as far as the phone leans back; the other side looks down by as much.
            val lift = lean.degrees?.let { if (facesUser) it else -it }
            val focal = lens?.focal(width, height)
            detector.process(InputImage.fromMediaImage(image, turn))
                .addOnSuccessListener(worker) { found -> report(at, found.pose(width, height, lift, focal)) }
                .addOnFailureListener(worker) { report(at, null) }
                .addOnCompleteListener(worker) { picture.close() }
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
            detector.close()
            worker.shutdown()
        }
    }

    AndroidView(factory = { view }, modifier = modifier)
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

/** What the detector found, as the app's own body. Null when it found nobody. */
private fun Found.pose(width: Float, height: Float, lift: Float?, focal: Float?): Pose? {
    if (allPoseLandmarks.isEmpty()) return null
    fun point(type: Int): Point =
        getPoseLandmark(type)?.let { Point(it.position3D.x, it.position3D.y, it.inFrameLikelihood, it.position3D.z) } ?: Point(0f, 0f, 0f)
    return Pose(
        width = width,
        height = height,
        nose = point(PoseLandmark.NOSE),
        left = mapOf(
            Joint.EAR to point(PoseLandmark.LEFT_EAR), Joint.SHOULDER to point(PoseLandmark.LEFT_SHOULDER),
            Joint.ELBOW to point(PoseLandmark.LEFT_ELBOW), Joint.WRIST to point(PoseLandmark.LEFT_WRIST),
            Joint.HIP to point(PoseLandmark.LEFT_HIP), Joint.KNEE to point(PoseLandmark.LEFT_KNEE),
            Joint.ANKLE to point(PoseLandmark.LEFT_ANKLE), Joint.HEEL to point(PoseLandmark.LEFT_HEEL),
            Joint.TOE to point(PoseLandmark.LEFT_FOOT_INDEX),
        ),
        right = mapOf(
            Joint.EAR to point(PoseLandmark.RIGHT_EAR), Joint.SHOULDER to point(PoseLandmark.RIGHT_SHOULDER),
            Joint.ELBOW to point(PoseLandmark.RIGHT_ELBOW), Joint.WRIST to point(PoseLandmark.RIGHT_WRIST),
            Joint.HIP to point(PoseLandmark.RIGHT_HIP), Joint.KNEE to point(PoseLandmark.RIGHT_KNEE),
            Joint.ANKLE to point(PoseLandmark.RIGHT_ANKLE), Joint.HEEL to point(PoseLandmark.RIGHT_HEEL),
            Joint.TOE to point(PoseLandmark.RIGHT_FOOT_INDEX),
        ),
        lift = lift,
        focal = focal,
    )
}
