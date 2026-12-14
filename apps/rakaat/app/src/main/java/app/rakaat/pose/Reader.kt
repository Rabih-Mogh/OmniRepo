package app.rakaat.pose

import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Reads the body's joints out of the camera's pictures, one after another, with the two
 * models the app downloaded (see Model). Everything runs on the phone.
 *
 * The detector looks over a whole picture only when no body is being followed. After
 * that each picture is read in the square the one before it gave, which is both faster
 * and steadier. The body is lost when the landmark model is no longer sure its square
 * holds one; the next picture starts again from the detector.
 *
 * Not safe to use from two threads at once: the camera hands it one picture at a time.
 */
class Reader(detector: File, landmarks: File) : Closeable {
    private val detector = Interpreter(map(detector), options())
    private val landmarks = Interpreter(map(landmarks), options())

    private val detectorPixels = FloatArray(BlazePose.DETECTOR_SIZE * BlazePose.DETECTOR_SIZE * 3)
    private val detectorIn = floats(detectorPixels.size)
    private val boxes = FloatArray(BlazePose.ANCHORS * BlazePose.BOX_VALUES)
    private val boxesOut = floats(boxes.size)
    private val scores = FloatArray(BlazePose.ANCHORS)
    private val scoresOut = floats(scores.size)

    private val landmarkPixels = FloatArray(BlazePose.LANDMARK_SIZE * BlazePose.LANDMARK_SIZE * 3)
    private val landmarkIn = floats(landmarkPixels.size)
    private val raw = FloatArray(BlazePose.POINTS * 5)
    private val rawOut = floats(raw.size)
    private val flagOut = floats(1)
    private val heatmap = FloatArray(BlazePose.HEATMAP_SIZE * BlazePose.HEATMAP_SIZE * BlazePose.POINTS)
    private val heatmapOut = floats(heatmap.size)

    // Which of each model's outputs is which, told by how many numbers each holds.
    private val detectorOutputs = mapOf<Int, Any>(
        output(this.detector, boxes.size) to boxesOut,
        output(this.detector, scores.size) to scoresOut,
    )
    private val landmarkOutputs = mapOf<Int, Any>(
        output(this.landmarks, raw.size) to rawOut,
        output(this.landmarks, 1) to flagOut,
        output(this.landmarks, heatmap.size) to heatmapOut,
    )

    // The square to read the next picture in, and what steadies the joints, while a body is followed.
    private var following: Roi? = null
    private var steady = Steady()

    /** The 33 joints of the body in [picture], taken at [at] milliseconds, in its pixels. Null when nobody is found. */
    fun read(picture: Picture, at: Long): List<Landmark>? {
        val roi = following ?: find(picture) ?: return null
        picture.read(roi, BlazePose.LANDMARK_SIZE, black = false, low = 0f, high = 1f, out = landmarkPixels)
        fill(landmarkIn, landmarkPixels)
        landmarkOutputs.values.forEach { (it as ByteBuffer).rewind() }
        landmarks.runForMultipleInputsOutputs(arrayOf<Any>(landmarkIn), landmarkOutputs)
        if (take(flagOut) <= BlazePose.MIN_PRESENCE) {
            following = null
            steady = Steady()
            return null
        }
        take(rawOut, raw)
        take(heatmapOut, heatmap)
        val joints = BlazePose.joints(raw, heatmap, roi)
        following = joints.next
        return steady.next(at, joints.landmarks, joints.next)
    }

    /** The square round the body the detector is surest of in the whole picture. */
    private fun find(picture: Picture): Roi? {
        picture.read(BlazePose.whole(picture.width, picture.height), BlazePose.DETECTOR_SIZE, black = true, low = -1f, high = 1f, out = detectorPixels)
        fill(detectorIn, detectorPixels)
        detectorOutputs.values.forEach { (it as ByteBuffer).rewind() }
        detector.runForMultipleInputsOutputs(arrayOf<Any>(detectorIn), detectorOutputs)
        take(boxesOut, boxes)
        take(scoresOut, scores)
        return BlazePose.detect(boxes, scores, picture.width, picture.height)?.roi
    }

    override fun close() {
        detector.close()
        landmarks.close()
    }

    private companion object {
        fun options() = Interpreter.Options().setNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))

        fun map(file: File): ByteBuffer = RandomAccessFile(file, "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, file.length()) }

        fun floats(count: Int): ByteBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())

        fun fill(buffer: ByteBuffer, values: FloatArray) {
            buffer.rewind()
            buffer.asFloatBuffer().put(values)
        }

        fun take(buffer: ByteBuffer, into: FloatArray) {
            buffer.rewind()
            buffer.asFloatBuffer().get(into)
        }

        fun take(buffer: ByteBuffer): Float {
            buffer.rewind()
            return buffer.asFloatBuffer().get(0)
        }

        fun output(model: Interpreter, numbers: Int): Int =
            (0 until model.outputTensorCount).first { model.getOutputTensor(it).numElements() == numbers }
    }
}
