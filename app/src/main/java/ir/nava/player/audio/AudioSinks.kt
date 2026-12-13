package ir.nava.player.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.VbrMode
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ln

/** Container and codec the user picks before exporting. */
enum class OutputFormat(
    val id: String,
    val label: String,
    val extension: String,
    val mimeType: String,
    val lossless: Boolean
) {
    MP3("mp3", "MP3", "mp3", "audio/mpeg", false),
    M4A("m4a", "M4A (AAC)", "m4a", "audio/mp4", false),
    WAV("wav", "WAV", "wav", "audio/wav", true);

    companion object {
        fun fromId(id: String?): OutputFormat =
            entries.firstOrNull { it.id == id } ?: MP3
    }
}

/** Bitrates offered for the lossy formats, in kbps. */
val SupportedBitrates = listOf(128, 192, 320)

/**
 * Receives interleaved 16-bit PCM and writes an encoded file.
 * Used from a single background thread.
 */
interface SampleSink {
    val sampleRate: Int

    /** Channels actually written to the file (surround sources fold to stereo). */
    val channels: Int

    /** Channels in the PCM handed to [write]. */
    val sourceChannels: Int

    fun write(samples: ShortArray, count: Int)

    fun finish()
}

/** Sample rates the pure-Java LAME encoder accepts. */
private val mp3Rates = intArrayOf(8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000)

private fun nearestRate(requested: Int, allowed: IntArray): Int {
    if (requested in allowed) return requested
    return allowed.minByOrNull { abs(ln(it.toDouble()) - ln(requested.toDouble())) } ?: 44100
}

/** Writes a plain 16-bit PCM WAV file, byte-for-byte lossless. */
class WavSink(
    file: File,
    override val sampleRate: Int,
    override val channels: Int
) : SampleSink {

    override val sourceChannels: Int = channels

    private val raf = RandomAccessFile(file, "rw").apply {
        setLength(0)
        write(ByteArray(44))
        seek(44)
    }
    private var dataBytes = 0L
    private val buffer = ByteArray(16_384 * 2)

    override fun write(samples: ShortArray, count: Int) {
        if (count <= 0) return
        var offset = 0
        while (offset < count) {
            val chunk = minOf(count - offset, buffer.size / 2)
            var b = 0
            for (i in 0 until chunk) {
                val v = samples[offset + i].toInt()
                buffer[b++] = (v and 0xFF).toByte()
                buffer[b++] = ((v shr 8) and 0xFF).toByte()
            }
            raf.write(buffer, 0, b)
            dataBytes += b
            offset += chunk
        }
    }

    override fun finish() {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        val byteRate = sampleRate * channels * 2
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes.toInt())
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
        header.putInt(dataBytes.toInt())
        raf.seek(0)
        raf.write(header.array())
        raf.seek(raf.length())
        raf.close()
    }
}

/**
 * Real MP3 encoding through the pure-Java LAME port, so no native library
 * or network download is needed. Constant bitrate at 128/192/320 kbps.
 */
class Mp3Sink(
    file: File,
    sourceRate: Int,
    override val sourceChannels: Int,
    bitrateKbps: Int
) : SampleSink {

    override val channels: Int = sourceChannels.coerceIn(1, 2)
    override val sampleRate: Int = nearestRate(sourceRate, mp3Rates)

    private val lame = Lame()
    private val flags: LameGlobalFlags = lame.lame_init()
    private val out = file.outputStream().buffered(64 * 1024)

    private val blockFrames = 1152 * 8
    private val left = IntArray(blockFrames)
    private val right = IntArray(blockFrames)
    private var filledFrames = 0
    private val mp3Buffer = ByteArray((1.25 * blockFrames + 7200).toInt())

    init {
        flags.num_channels = channels
        flags.in_samplerate = sampleRate
        flags.out_samplerate = sampleRate
        flags.brate = bitrateKbps
        flags.VBR = VbrMode.vbr_off
        flags.mode = if (channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
        flags.quality = if (bitrateKbps >= 320) 2 else 3
        flags.bWriteVbrTag = false
        flags.write_id3tag_automatic = false
        val result = lame.lame_init_params(flags)
        require(result >= 0) { "سازندهٔ MP3 روی این گوشی راه نیفتاد." }
    }

    override fun write(samples: ShortArray, count: Int) {
        if (count <= 0) return
        val frames = count / sourceChannels
        var frame = 0
        while (frame < frames) {
            val room = blockFrames - filledFrames
            val take = minOf(room, frames - frame)
            for (i in 0 until take) {
                val base = (frame + i) * sourceChannels
                val l = samples[base].toInt() shl 16
                val r = if (sourceChannels == 1) l else samples[base + 1].toInt() shl 16
                left[filledFrames + i] = l
                right[filledFrames + i] = r
            }
            filledFrames += take
            frame += take
            if (filledFrames == blockFrames) encodeBlock(blockFrames)
        }
    }

    private fun encodeBlock(frames: Int) {
        val size = lame.lame_encode_buffer_int(
            flags, left, right, frames, mp3Buffer, 0, mp3Buffer.size
        )
        if (size > 0) out.write(mp3Buffer, 0, size)
        filledFrames = 0
    }

    override fun finish() {
        if (filledFrames > 0) encodeBlock(filledFrames)
        val flushSize = lame.lame_encode_flush(flags, mp3Buffer, 0, mp3Buffer.size)
        if (flushSize > 0) out.write(mp3Buffer, 0, flushSize)
        out.flush()
        out.close()
        lame.lame_close(flags)
    }
}

/**
 * AAC in an M4A container using the device's hardware encoder, which is
 * much faster than the MP3 path on phones with an AAC block.
 */
class M4aSink(
    file: File,
    sourceRate: Int,
    override val sourceChannels: Int,
    bitrateKbps: Int
) : SampleSink {

    override val channels: Int = sourceChannels.coerceIn(1, 2)
    override val sampleRate: Int = sourceRate.coerceIn(8000, 48000)

    private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
    private val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private var trackIndex = -1
    private var muxerStarted = false
    private val info = MediaCodec.BufferInfo()
    private var framesFed = 0L

    init {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32 * 1024)
        }
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
    }

    override fun write(samples: ShortArray, count: Int) {
        if (count <= 0) return
        var offset = 0
        while (offset < count) {
            val inIndex = codec.dequeueInputBuffer(10_000L)
            if (inIndex < 0) {
                drain(false)
                continue
            }
            val input = codec.getInputBuffer(inIndex) ?: continue
            input.clear()
            input.order(ByteOrder.nativeOrder())
            val shorts = input.asShortBuffer()

            val framesLeft = (count - offset) / sourceChannels
            val framesFit = shorts.remaining() / channels
            val take = minOf(framesLeft, framesFit)
            if (take <= 0) {
                codec.queueInputBuffer(inIndex, 0, 0, 0, 0)
                drain(false)
                continue
            }

            if (sourceChannels == channels) {
                shorts.put(samples, offset, take * channels)
            } else {
                // Fold a surround source into the first two channels.
                for (i in 0 until take) {
                    val base = offset + i * sourceChannels
                    shorts.put(samples[base])
                    shorts.put(samples[base + 1])
                }
            }

            input.position(0)
            input.limit(take * channels * 2)
            val pts = framesFed * 1_000_000L / sampleRate
            codec.queueInputBuffer(inIndex, 0, take * channels * 2, pts, 0)
            framesFed += take
            offset += take * sourceChannels
            drain(false)
        }
    }

    private fun drain(endOfStream: Boolean) {
        while (true) {
            val outIndex = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> return
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
                outIndex >= 0 -> {
                    val buffer = codec.getOutputBuffer(outIndex)
                    if (buffer != null && info.size > 0 &&
                        info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 &&
                        muxerStarted
                    ) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, buffer, info)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    override fun finish() {
        val inIndex = codec.dequeueInputBuffer(50_000L)
        if (inIndex >= 0) {
            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        }
        drain(true)
        runCatching { codec.stop() }
        runCatching { codec.release() }
        if (muxerStarted) runCatching { muxer.stop() }
        runCatching { muxer.release() }
    }
}

/** Picks the right sink for the chosen format. */
fun createSink(
    file: File,
    format: OutputFormat,
    sourceRate: Int,
    sourceChannels: Int,
    bitrateKbps: Int
): SampleSink = when (format) {
    OutputFormat.WAV -> WavSink(file, sourceRate, sourceChannels)
    OutputFormat.MP3 -> Mp3Sink(file, sourceRate, sourceChannels, bitrateKbps)
    OutputFormat.M4A -> M4aSink(file, sourceRate, sourceChannels, bitrateKbps)
}

/** Rough file size estimate used in the editor UI. */
fun estimateBytes(
    durationMs: Long,
    format: OutputFormat,
    bitrateKbps: Int,
    sampleRate: Int,
    channels: Int
): Long {
    val seconds = durationMs / 1000.0
    return when (format) {
        OutputFormat.WAV -> (seconds * sampleRate * channels * 2).toLong()
        else -> (seconds * bitrateKbps * 1000.0 / 8.0).toLong()
    }.coerceAtLeast(0L)
}
