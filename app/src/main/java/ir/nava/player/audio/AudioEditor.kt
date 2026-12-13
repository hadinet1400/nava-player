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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow
import kotlin.math.roundToInt

data class EditConfig(
    val startMs: Long,
    val endMs: Long,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val gainDb: Float = 0f,
    val speed: Float = 1f,
    val format: OutputFormat = OutputFormat.MP3,
    val bitrateKbps: Int = 192
)

/**
 * Audio editor: decodes with MediaCodec, applies trim, fades, gain and speed,
 * then encodes straight into MP3, M4A or WAV. The original file is never
 * touched and nothing leaves the device.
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
        var sink: SampleSink? = null
        var sinkClosed = false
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
                val segmentSeconds = (endUs - startUs) / 1_000_000.0

                extractor!!.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

                codec = MediaCodec.createDecoderByType(mime)
                codec!!.configure(format, null, null, 0)
                codec!!.start()

                output.parentFile?.mkdirs()
                output.delete()

                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var pastEnd = false
                var encoding = AudioFormat.ENCODING_PCM_16BIT

                // Absolute frame index of pending[pendingHead].
                var pending = FloatArray(1 shl 15)
                var pendingFrames = 0
                var pendingHead = 0
                var baseFrame = 0L
                var srcPos = 0.0
                var outFrames = 0L

                var step = speed.toDouble()
                var gain = 10.0.pow(config.gainDb.toDouble() / 20.0).toFloat()
                var fadeInFrames = 0L
                var fadeOutFrames = 0L
                var totalFrames = 0L

                val outBuffer = ShortArray(16_384 * 4)
                var outCount = 0
                var pcm = FloatArray(8192)
                var iterations = 0

                fun startSink() {
                    if (sink != null) return
                    val created = createSink(
                        output,
                        config.format,
                        sampleRate,
                        channels,
                        config.bitrateKbps
                    )
                    sink = created
                    // Everything downstream works in the sink's own frame rate,
                    // so speed and sample-rate conversion become a single step.
                    step = speed * (sampleRate.toDouble() / created.sampleRate.toDouble())
                    fadeInFrames = (config.fadeInMs / 1000.0 * created.sampleRate / speed).toLong()
                    fadeOutFrames = (config.fadeOutMs / 1000.0 * created.sampleRate / speed).toLong()
                    totalFrames = (segmentSeconds * created.sampleRate / speed).toLong()
                }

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

                fun drainOutBuffer() {
                    if (outCount == 0) return
                    startSink()
                    sink!!.write(outBuffer, outCount)
                    outCount = 0
                }

                fun flushPending() {
                    while (srcPos + 1.0 < (baseFrame + pendingFrames).toDouble()) {
                        if (outCount + channels > outBuffer.size) drainOutBuffer()
                        val local = (srcPos - baseFrame).toInt()
                        val i0 = pendingHead + local
                        val frac = (srcPos - baseFrame - local).toFloat()
                        for (ch in 0 until channels) {
                            val a = pending[i0 * channels + ch]
                            val b = pending[(i0 + 1) * channels + ch]
                            emitFrame(outFrames, a + (b - a) * frac, ch)
                        }
                        outCount += channels
                        outFrames++
                        srcPos += step
                    }
                    val consumed = (srcPos - baseFrame).toInt().coerceIn(0, pendingFrames)
                    if (consumed > 0) {
                        pendingHead += consumed
                        pendingFrames -= consumed
                        baseFrame += consumed
                        if (pendingFrames == 0) {
                            pendingHead = 0
                            srcPos -= baseFrame.toDouble()
                            baseFrame = 0L
                        }
                    }
                }

                fun appendChunk(chunk: FloatArray, frames: Int) {
                    if (frames <= 0) return
                    val used = (pendingHead + pendingFrames) * channels
                    val needed = used + frames * channels
                    if (needed > pending.size) {
                        if (pendingHead > 0) {
                            System.arraycopy(
                                pending, pendingHead * channels,
                                pending, 0, pendingFrames * channels
                            )
                            pendingHead = 0
                        }
                        if (pendingFrames * channels + frames * channels > pending.size) {
                            var size = pending.size
                            while (size < (pendingFrames + frames) * channels) size *= 2
                            pending = pending.copyOf(size)
                        }
                    }
                    System.arraycopy(
                        chunk, 0,
                        pending, (pendingHead + pendingFrames) * channels,
                        frames * channels
                    )
                    pendingFrames += frames
                }

                fun decodeInto(buffer: ByteBuffer, size: Int, enc: Int, ch: Int): Int {
                    buffer.position(info.offset)
                    buffer.limit(info.offset + size)
                    buffer.order(ByteOrder.nativeOrder())
                    val samples = when (enc) {
                        AudioFormat.ENCODING_PCM_FLOAT -> buffer.remaining() / 4
                        AudioFormat.ENCODING_PCM_8BIT -> buffer.remaining()
                        else -> buffer.remaining() / 2
                    }
                    if (samples > pcm.size) pcm = FloatArray(samples)
                    when (enc) {
                        AudioFormat.ENCODING_PCM_FLOAT -> {
                            val fb = buffer.asFloatBuffer()
                            fb.get(pcm, 0, samples)
                        }
                        AudioFormat.ENCODING_PCM_8BIT -> {
                            for (i in 0 until samples) {
                                pcm[i] = ((buffer.get().toInt() and 0xFF) - 128) / 128f
                            }
                        }
                        else -> {
                            val sb = buffer.asShortBuffer()
                            for (i in 0 until samples) pcm[i] = sb.get(i) / 32768f
                        }
                    }
                    return samples
                }

                while (!outputDone) {
                    if (++iterations % 32 == 0) ensureActive()

                    if (!inputDone) {
                        val inIndex = codec!!.dequeueInputBuffer(10_000L)
                        if (inIndex >= 0) {
                            if (pastEnd) {
                                codec!!.queueInputBuffer(
                                    inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val inBuf = codec!!.getInputBuffer(inIndex)
                                val sampleSize = if (inBuf != null) {
                                    extractor!!.readSampleData(inBuf, 0)
                                } else -1
                                if (sampleSize < 0) {
                                    codec!!.queueInputBuffer(
                                        inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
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
                                val sampleCount = decodeInto(outBuf, info.size, encoding, channels)
                                val frames = sampleCount / channels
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
                                        if (from == 0 && to == frames) {
                                            appendChunk(pcm, frames)
                                        } else {
                                            val trimmed = FloatArray((to - from) * channels)
                                            System.arraycopy(
                                                pcm, from * channels,
                                                trimmed, 0, (to - from) * channels
                                            )
                                            appendChunk(trimmed, to - from)
                                        }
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
                        }
                    }
                }

                flushPending()
                drainOutBuffer()
                startSink()
                sink!!.finish()
                sinkClosed = true
                onProgress(1f)
            }
            if (result.isSuccess) {
                Result.success(Unit)
            } else {
                runCatching { output.delete() }
                Result.failure(result.exceptionOrNull()!!)
            }
        } catch (ce: CancellationException) {
            runCatching { output.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { output.delete() }
            Result.failure(t)
        } finally {
            if (!sinkClosed) runCatching { sink?.finish() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
        }
    }
}
