package app.recitation.speech

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import app.recitation.core.Hearing
import app.recitation.core.Samples
import app.recitation.core.stretch
import java.io.File
import java.nio.ByteOrder

private const val SAMPLE_RATE = Hearing.SAMPLE_RATE

/** The sound of [file] from [fromMs] until [untilMs], as 16 kHz mono samples: a verse of a recording, to be looked at by itself. */
fun soundOf(file: File, fromMs: Int, untilMs: Int): FloatArray =
    AudioDecoder(file).use { it.stretch(fromMs.toLong() * SAMPLE_RATE / 1000, untilMs.toLong() * SAMPLE_RATE / 1000) }

/** Whether the decoder called [name] is one of Android's own, in software, which every phone has: not the phone maker's. */
internal fun isPlatformDecoder(name: String): Boolean = name.startsWith("c2.android.") || name.startsWith("OMX.google.")

/**
 * The order in which the phone's decoders for a kind of sound ([all], by name, as the
 * phone lists them) are tried once one of them has broken off in the middle of a
 * recording ([distrusted]): those that haven't, Android's own software ones first, since
 * they read whatever the format allows; then, if there is nothing else, those that have.
 */
internal fun decoderOrder(all: List<String>, distrusted: Set<String>): List<String> {
    val names = all.distinct().sortedBy { !isPlatformDecoder(it) }
    return names.filter { it !in distrusted } + names.filter { it in distrusted }
}

/**
 * Reads a downloaded recording as 16 kHz mono samples, the form the speech model takes,
 * a block at a time so a two-hour surah never has to fit in memory.
 */
class AudioDecoder private constructor(open: (MediaExtractor) -> Unit) : Samples, AutoCloseable {

    constructor(file: File) : this({ it.setDataSource(file.path) })

    /** A recording read from wherever [source] has it, such as one still arriving (see [Arriving]). */
    constructor(source: MediaDataSource) : this({ it.setDataSource(source) })

    private val extractor = MediaExtractor()
    private val format: MediaFormat
    private var codec: MediaCodec

    /** The decoder's name, taken while it is sound: one that has failed may not say it any more. */
    private var decoderName: String? = null
    private val info = MediaCodec.BufferInfo()
    private var inputDone = false
    private var outputDone = false
    private var sourceRate: Int
    private var channels: Int
    private var float = false

    // Resampling carries on across blocks: where the next output sample falls between two source samples.
    private var phase = 0.0
    private var lastSample = 0f

    override val total: Long

    override var position = 0L
        private set
    private var positioned = false

    init {
        var decoder: MediaCodec? = null
        try {
            open(extractor)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
            } ?: error("No sound in this file")
            extractor.selectTrack(track)
            format = extractor.getTrackFormat(track)
            sourceRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            total = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) * SAMPLE_RATE / 1_000_000 else 0
            decoder = started(format)
        } catch (e: Throwable) {
            // It couldn't be opened, so nobody will be closing it: let go of what was taken hold of.
            decoder?.release()
            extractor.release()
            throw e
        }
        codec = decoder
        decoderName = runCatching { decoder.name }.getOrNull()
    }

    /**
     * The decoder broke off in the middle of the recording: it is not gone back to while
     * the phone has another. Whoever reads the recording opens it afresh (see
     * [app.recitation.core.Steady]), and that is then done with another decoder: opened
     * with the same one, it would break off at the same place.
     */
    private fun <T> trusting(work: () -> T): T = try {
        work()
    } catch (e: IllegalStateException) {
        // MediaCodec.CodecException is one of these, and so is what a decoder that has given up answers with.
        decoderName?.let { distrusted += it }
        throw e
    }

    override fun seekTo(sample: Long) {
        extractor.seekTo(sample * 1_000_000 / SAMPLE_RATE, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        // A decoder that was told the sound had ended can't be counted on to take more of it
        // after being emptied, nor can one that won't be emptied: a new one is started instead.
        if (inputDone || runCatching { codec.flush() }.isFailure) {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            codec = started(format)
            decoderName = runCatching { codec.name }.getOrNull()
        }
        inputDone = false
        outputDone = false
        positioned = false
        phase = 0.0
    }

    override fun read(): FloatArray? = trusting { decoded() }

    private fun decoded(): FloatArray? {
        while (!outputDone) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val index = codec.dequeueOutputBuffer(info, 10_000)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                // What the decoder really produces; it can differ from what the file's header says.
                val out = codec.outputFormat
                sourceRate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                float = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            } else if (index >= 0) {
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                var block: FloatArray? = null
                if (info.size > 0) {
                    if (!positioned) {
                        position = info.presentationTimeUs * SAMPLE_RATE / 1_000_000
                        positioned = true
                    }
                    val buffer = codec.getOutputBuffer(index)!!.order(ByteOrder.nativeOrder())
                    buffer.limit(info.offset + info.size).position(info.offset)
                    block = resample(mono(buffer))
                    position += block.size
                }
                codec.releaseOutputBuffer(index, false)
                if (block != null && block.isNotEmpty()) return block
            }
        }
        return null
    }

    private fun mono(buffer: java.nio.ByteBuffer): FloatArray {
        if (float) {
            val samples = buffer.asFloatBuffer()
            return FloatArray(samples.remaining() / channels) { var sum = 0f; repeat(channels) { sum += samples.get() }; sum / channels }
        }
        val samples = buffer.asShortBuffer()
        return FloatArray(samples.remaining() / channels) { var sum = 0; repeat(channels) { sum += samples.get() }; sum / (32768f * channels) }
    }

    /** To 16 kHz, by drawing a straight line between neighbouring samples: plenty for speech. */
    private fun resample(input: FloatArray): FloatArray {
        if (sourceRate == SAMPLE_RATE || input.isEmpty()) return input
        val step = sourceRate.toDouble() / SAMPLE_RATE
        val out = FloatArray(((input.size - phase) / step).toInt().coerceAtLeast(0) + 1)
        var n = 0
        // `phase` counts from the last sample of the block before, which sits at -1 here.
        while (phase < input.size) {
            val i = phase.toInt()
            val a = if (i == 0) lastSample else input[i - 1]
            val b = input[i]
            out[n++] = a + (b - a) * (phase - i).toFloat()
            phase += step
        }
        phase -= input.size
        lastSample = input.last()
        return if (n == out.size) out else out.copyOf(n)
    }

    override fun close() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        extractor.release()
    }

    private companion object {
        /** The decoders that broke off in the middle of a recording, by name, for as long as the app runs. */
        val distrusted: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

        /**
         * A decoder for [format], started. The one Android picks first; if that one can't
         * be set up or started (some phones' own decoders refuse a sound they claim to
         * read), each of the phone's other decoders for this kind of sound in turn. Once a
         * decoder has broken off in the middle of a recording, the others come before it
         * (see [decoderOrder]).
         */
        fun started(format: MediaFormat): MediaCodec {
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            fun start(make: () -> MediaCodec): MediaCodec {
                val decoder = make()
                try {
                    decoder.configure(format, null, null, 0)
                    decoder.start()
                    return decoder
                } catch (e: Exception) {
                    decoder.release()
                    throw e
                }
            }
            val bad = synchronized(distrusted) { distrusted.toSet() }
            if (bad.isNotEmpty()) {
                val all = runCatching {
                    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                        .filter { info -> !info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
                        .map { it.name }
                }.getOrDefault(emptyList())
                for (name in decoderOrder(all, bad)) runCatching { start { MediaCodec.createByCodecName(name) } }.getOrNull()?.let { return it }
            }
            var first: String? = null
            return try {
                start { MediaCodec.createDecoderByType(mime).also { first = runCatching { it.name }.getOrNull() } }
            } catch (e: Exception) {
                val others = runCatching {
                    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                        .filter { info -> !info.isEncoder && info.name != first && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
                        .map { it.name }
                }.getOrDefault(emptyList())
                for (name in others) runCatching { start { MediaCodec.createByCodecName(name) } }.getOrNull()?.let { return it }
                throw e
            }
        }
    }
}
