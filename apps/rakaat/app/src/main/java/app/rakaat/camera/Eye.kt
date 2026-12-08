package app.rakaat.camera

import android.os.SystemClock
import android.util.Size
import androidx.annotation.OptIn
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
            detector.process(InputImage.fromMediaImage(image, turn))
                .addOnSuccessListener(worker) { found -> report(at, found.pose(width, height)) }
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
                provider.bindToLifecycle(owner, if (provider.hasCamera(wanted)) wanted else other, preview, analysis)
            } catch (_: Exception) {
                // The same.
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            bound?.unbindAll()
            analysis.clearAnalyzer()
            detector.close()
            worker.shutdown()
        }
    }

    AndroidView(factory = { view }, modifier = modifier)
}

/** What the detector found, as the app's own body. Null when it found nobody. */
private fun Found.pose(width: Float, height: Float): Pose? {
    if (allPoseLandmarks.isEmpty()) return null
    fun point(type: Int): Point =
        getPoseLandmark(type)?.let { Point(it.position.x, it.position.y, it.inFrameLikelihood) } ?: Point(0f, 0f, 0f)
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
    )
}
