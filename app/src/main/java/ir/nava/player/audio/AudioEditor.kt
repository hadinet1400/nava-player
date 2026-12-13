package ir.nava.player.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor
import kotlin.math.roundToInt

data class EditConfig(
    val startMs: Long,
    val endMs: Long,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val gainDb: Float = 0f,
    val speed: Float = 1f
)

/**
 * Lossless audio editor: decodes the source with MediaCodec, applies trim,
 * fades, gain and speed, then writes a 16-bit WAV file.
 * Runs entirely offline and never touches the original file.
 */
object AudioEditor {

    suspend fun export(
        context: Context,
        source: Uri,
        output: File,
        config: EditConfig,
        onProgress: (Float) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        try {
            val result = runCatching {
                extractor = MediaExtractor()
                extractor!!.setDataSource(context, source, null)

                var trackIndex = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor!!.trackCount) {
                    val f = extractor!!.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        trackIndex = i
                        format = f
                        break
                    }
                }
                require(trackIndex >= 0 && format != null) { "فایل صوتی قابل خواندن نیست" }

                extractor!!.selectTrack(trackIndex)
                val mime = format!!.getString(MediaFormat.KEY_MIME)!!
                var sampleRate = format!!.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channels = format!!.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                val startUs = config.startMs.coerceAtLeast(0L) * 1000L
                val endUs = config.endMs.coerceAtLeast(config.startMs + 500L) * 1000L
                val speed = config.speed.coerceIn(0.25f, 3f)

                extractor!!.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

                codec = MediaCodec.createDecoderByType(mime)
                codec!!.configure(format, null, null, 0)
                codec!!.start()

                output.parentFile?.mkdirs()
                RandomAccessFile(output, "rw").use { raf ->
                    raf.setLength(0)
                    val writer = WavWriter(raf)
                    writer.writeHeader(sampleRate, channels, 0)

                    val info = MediaCodec.BufferInfo()
                    var inputDone = false
                    var outputDone = false
                    var pastEnd = false
                    var encoding = AudioFormat.ENCODING_PCM_16BIT
                    var pending = FloatArray(0)
                    var pendingFrames = 0
                    var baseFrame = 0L
                    var srcPos = 0.0
                    var outFrames = 0L
                    val gain = Math.pow(10.0, config.gainDb.toDouble() / 20.0).toFloat()
                    var fadeInFrames = (config.fadeInMs / 1000.0 * sampleRate / speed).toLong()
                    var fadeOutFrames = (config.fadeOutMs / 1000.0 * sampleRate / speed).toLong()
                    var totalFrames = (((endUs - startUs) / 1_000_000.0) * sampleRate / speed).toLong()
                    val outBuffer = ShortArray(16_384 * 8)
                    var outCount = 0
                    var iterations = 0

                    fun emitFrame(frameIndex: Long, value: Float, channel: Int) {
                        var g = gain
                        if (fadeInFrames > 0 && frameIndex < fadeInFrames) {
                            g *= frameIndex.toFloat() / fadeInFrames.toFloat()
                        }
                        val remaining = totalFrames - frameIndex
                        if (fadeOutFrames > 0 && remaining < fadeOutFrames) {
                            g *= (remaining.toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f)
                        }
                        val v = (value * g).coerceIn(-1f, 1f)
                        outBuffer[outCount + channel] = (v * 32767f).roundToInt()
                            .coerceIn(-32768, 32767).toShort()
                    }

                    fun flushPending() {
                        while (srcPos + 1.0 < (baseFrame + pendingFrames).toDouble()) {
                            if (outCount + channels > outBuffer.size) {
                                writer.writeSamples(outBuffer, outCount, channels)
                                outCount = 0
                            }
                            val local = srcPos - baseFrame
                            val i0 = local.toInt()
                            val frac = (local - i0).toFloat()
                            for (ch in 0 until channels) {
                                val a = pending[i0 * channels + ch]
                                val b = pending[(i0 + 1) * channels + ch]
                                emitFrame(outFrames, a + (b - a) * frac, ch)
                            }
                            outCount += channels
                            outFrames++
                            srcPos += speed
                        }
                        val consumed = (srcPos - baseFrame).toInt().coerceIn(0, pendingFrames)
                        if (consumed > 0) {
                            val remainingFrames = pendingFrames - consumed
                            val compacted = FloatArray(remainingFrames * channels)
                            System.arraycopy(
                                pending, consumed * channels,
                                compacted, 0, remainingFrames * channels
                            )
                            pending = compacted
                            pendingFrames = remainingFrames
                            baseFrame += consumed
                        }
                    }

                    fun appendChunk(chunk: FloatArray, frames: Int) {
                        if (frames <= 0) return
                        val merged = FloatArray((pendingFrames + frames) * channels)
                        System.arraycopy(pending, 0, merged, 0, pendingFrames * channels)
                        System.arraycopy(chunk, 0, merged, pendingFrames * channels, frames * channels)
                        pending = merged
                        pendingFrames += frames
                    }

                    while (!outputDone) {
                        if (++iterations % 64 == 0) {
                            ensureActive()
                        }

                        if (!inputDone) {
                            val inIndex = codec!!.dequeueInputBuffer(10_000L)
                            if (inIndex >= 0) {
                                if (pastEnd) {
                                    codec!!.queueInputBuffer(
                                        inIndex, 0, 0, 0,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    inputDone = true
                                } else {
                                    val inBuf = codec!!.getInputBuffer(inIndex)
                                    val sampleSize = if (inBuf != null) {
                                        extractor!!.readSampleData(inBuf, 0)
                                    } else -1
                                    if (sampleSize < 0) {
                                        codec!!.queueInputBuffer(
                                            inIndex, 0, 0, 0,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                        )
                                        inputDone = true
                                    } else {
                                        val pts = extractor!!.sampleTime
                                        codec!!.queueInputBuffer(inIndex, 0, sampleSize, pts, 0)
                                        extractor!!.advance()
                                        if (pts >= endUs) pastEnd = true
                                        onProgress(
                                            ((pts - startUs).toFloat() /
                                                (endUs - startUs).toFloat()).coerceIn(0f, 0.98f)
                                        )
                                    }
                                }
                            }
                        }

                        val outIndex = codec!!.dequeueOutputBuffer(info, 10_000L)
                        when {
                            outIndex >= 0 -> {
                                val outBuf = codec!!.getOutputBuffer(outIndex)
                                if (info.size > 0 && outBuf != null) {
                                    val chunkStartUs = info.presentationTimeUs
                                    val samples = decodePcm(outBuf, info, encoding, channels)
                                    val frames = samples.size / channels
                                    val chunkEndUs = chunkStartUs +
                                        (frames * (1_000_000.0 / sampleRate)).toLong()
                                    if (chunkEndUs > startUs && chunkStartUs < endUs && frames > 0) {
                                        val frameDurUs = 1_000_000.0 / sampleRate
                                        var from = 0
                                        var to = frames
                                        if (chunkStartUs < startUs) {
                                            from = (((startUs - chunkStartUs) / frameDurUs)
                                                .toInt() + 1).coerceIn(0, frames)
                                        }
                                        if (chunkEndUs > endUs) {
                                            to = (((endUs - chunkStartUs) / frameDurUs)
                                                .toInt()).coerceIn(0, frames)
                                        }
                                        if (to > from) {
                                            val trimmed = FloatArray((to - from) * channels)
                                            System.arraycopy(
                                                samples, from * channels,
                                                trimmed, 0, (to - from) * channels
                                            )
                                            appendChunk(trimmed, to - from)
                                            flushPending()
                                        }
                                    }
                                }
                                codec!!.releaseOutputBuffer(outIndex, false)
                                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                    outputDone = true
                                }
                            }
                            outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val outFormat = codec!!.outputFormat
                                sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                encoding = if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                    outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                } else {
                                    AudioFormat.ENCODING_PCM_16BIT
                                }
                                fadeInFrames = (config.fadeInMs / 1000.0 * sampleRate / speed).toLong()
                                fadeOutFrames = (config.fadeOutMs / 1000.0 * sampleRate / speed).toLong()
                                totalFrames =
                                    (((endUs - startUs) / 1_000_000.0) * sampleRate / speed).toLong()
                            }
                            else -> Unit
                        }
                    }

                    flushPending()
                    if (outCount > 0) {
                        writer.writeSamples(outBuffer, outCount, channels)
                        outCount = 0
                    }
                    writer.finish(sampleRate, channels)
                    onProgress(1f)
                }
            }
            if (result.isSuccess) Result.success(Unit) else Result.failure(result.exceptionOrNull()!!)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
        }
    }

    private fun decodePcm(
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        encoding: Int,
        channels: Int
    ): FloatArray {
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)
        buffer.order(ByteOrder.nativeOrder())
        return when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val fb = buffer.asFloatBuffer()
                val out = FloatArray(fb.remaining())
                fb.get(out)
                out
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val out = FloatArray(buffer.remaining())
                var i = 0
                while (buffer.hasRemaining()) {
                    out[i++] = ((buffer.get().toInt() and 0xFF) - 128) / 128f
                }
                out
            }
            else -> {
                val sb = buffer.asShortBuffer()
                val out = FloatArray(sb.remaining())
                for (i in out.indices) {
                    out[i] = sb.get(i) / 32768f
                }
                out
            }
        }
    }

    private class WavWriter(private val raf: RandomAccessFile) {
        private var dataBytes = 0L

        fun writeHeader(sampleRate: Int, channels: Int, dataSize: Int) {
            val byteRate = sampleRate * channels * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(36 + dataSize)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16)
            header.putShort(1)
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort((channels * 2).toShort())
            header.putShort(16)
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataSize)
            raf.seek(0)
            raf.write(header.array())
            raf.seek(44)
        }

        fun writeSamples(samples: ShortArray, count: Int, channels: Int) {
            if (count <= 0) return
            val bytes = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) bytes.putShort(samples[i])
            raf.write(bytes.array())
            dataBytes += count * 2L
        }

        fun finish(sampleRate: Int, channels: Int) {
            writeHeader(sampleRate, channels, dataBytes.toInt())
            raf.seek(raf.length())
        }
    }
}
