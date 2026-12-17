package ir.nava.player.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Arrays
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Every tool shown in the audio editor hub. */
enum class AudioTool(
    val id: String,
    val title: String,
    val hint: String
) {
    CONVERTER("converter", "تبدیل فرمت", "فایل صوتی را به MP3، M4A یا WAV تبدیل کن."),
    MERGER("merger", "ادغام", "چند فایل صوتی را پشت سر هم بچسبان."),
    CUTTER("cutter", "برش", "بازهٔ دلخواه را جدا کن و فایل تازه بساز."),
    TAG("tag", "ویرایش تگ", "نام آهنگ، خواننده، آلبوم و شمارهٔ قطعه را تغییر بده."),
    MIXER("mixer", "میکس", "دو یا چند صدا را با حجم و زمان دلخواه روی هم بیاور."),
    RECORDER("recorder", "ضبط صدا", "صدا را با میکروفون گوشی ضبط و ذخیره کن."),
    REVERSE("reverse", "معکوس", "صدا را از آخر به اول پخش کن."),
    SPLITTER("splitter", "تقسیم", "فایل را به چند بخش مساوی تقسیم کن."),
    REMOVE("remove", "حذف بخش", "یک بازه از صدا را کامل حذف کن."),
    MUTE("mute", "بی‌صدا کردن بخش", "یک بازه بی‌صدا شود بدون اینکه زمان فایل عوض شود."),
    VOLUME("volume", "تقویت صدا", "بلندی کل فایل را زیاد یا کم کن."),
    FADE("fade", "فید", "شروع و پایان صدا را آرام کم کن."),
    COMPRESS("compress", "فشرده‌ساز", "بلندی صدا را یکدست‌تر و رساتر کن."),
    PITCH("pitch", "زیر و بم", "زیر و بم صدا را بدون تغییر سرعت عوض کن."),
    SPEED("speed", "سرعت", "سرعت پخش را کم یا زیاد کن.");

    companion object {
        fun fromId(id: String?): AudioTool = entries.firstOrNull { it.id == id } ?: CUTTER
    }
}

/** One extra track that is laid over the main one in the mixer. */
data class MixSource(
    val uri: Uri,
    val volume: Float = 1f,
    val offsetMs: Long = 0L,
    val startMs: Long = 0L,
    val endMs: Long = -1L
)

/** Everything a tool needs to build its output files. */
data class AudioJob(
    val tool: AudioTool,
    val source: Uri?,
    val outputDir: File,
    val outputBaseName: String,
    val format: OutputFormat = OutputFormat.MP3,
    val bitrateKbps: Int = 192,
    val startMs: Long = 0L,
    val endMs: Long = -1L,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val gainDb: Float = 0f,
    val speed: Float = 1f,
    val pitchSemitones: Float = 0f,
    val keepPitch: Boolean = true,
    val thresholdDb: Float = -15f,
    val ratio: Float = 4f,
    val splitCount: Int = 2,
    val cutStartMs: Long = 0L,
    val cutEndMs: Long = -1L,
    /** Extra tracks for merge and mixer. */
    val layers: List<MixSource> = emptyList()
)

/** Stereo 16-bit PCM in memory, used between the steps of a job. */
class Pcm(val rate: Int, val data: ShortArray, val frames: Int) {
    val durationMs: Long
        get() = if (rate > 0) frames * 1000L / rate else 0L
}

private class MixLayerPcm(val pcm: Pcm, val volume: Float, val offsetFrames: Int)

/**
 * Offline audio workshop: decodes with MediaCodec, works on the samples and
 * encodes to MP3 / M4A / WAV with the existing sinks. Nothing is uploaded and
 * the source file is never touched.
 *
 * Long files are kept in memory while processing, so files longer than about
 * ten minutes are refused with a clear Persian message instead of crashing.
 */
object AudioLab {

    /** Roughly 110 MB of stereo samples. */
    private const val MAX_FRAMES = 28_000_000

    suspend fun process(
        context: Context,
        job: AudioJob,
        onProgress: (Float) -> Unit = {}
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        try {
            val files = buildOutputs(context, job, onProgress)
            onProgress(1f)
            Result.success(files)
        } catch (ce: CancellationException) {
            throw ce
        } catch (oom: OutOfMemoryError) {
            Result.failure(
                IllegalStateException("حافظهٔ گوشی برای این فایل کافی نبود؛ فایل کوتاه‌تری انتخاب کن.")
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun buildOutputs(
        context: Context,
        job: AudioJob,
        onProgress: (Float) -> Unit
    ): List<File> {
        val tool = job.tool
        val results: List<Pcm> = when (tool) {
            AudioTool.MERGER -> {
                val uris = ArrayList<Uri>()
                job.source?.let(uris::add)
                job.layers.forEach { uris.add(it.uri) }
                require(uris.size >= 2) { "برای ادغام حداقل دو فایل لازم است." }
                val parts = ArrayList<Pcm>()
                for ((i, uri) in uris.withIndex()) {
                    parts.add(decodeToPcm(context, uri, 0L, -1L, MAX_FRAMES) { })
                    onProgress(0.65f * (i + 1) / uris.size)
                }
                listOf(concatPcm(parts, parts.first().rate))
            }

            AudioTool.MIXER -> {
                val baseUri = job.source ?: throw IllegalStateException("فایل اصلی انتخاب نشده است.")
                val base = decodeToPcm(context, baseUri, 0L, -1L, MAX_FRAMES) {
                    onProgress(it * 0.3f)
                }
                val layers = ArrayList<MixLayerPcm>()
                layers.add(MixLayerPcm(base, 1f, 0))
                val extra = job.layers
                for ((i, layer) in extra.withIndex()) {
                    val part = decodeToPcm(
                        context, layer.uri, layer.startMs, layer.endMs, MAX_FRAMES
                    ) { }
                    layers.add(
                        MixLayerPcm(
                            part,
                            layer.volume,
                            (layer.offsetMs * base.rate / 1000L).toInt().coerceAtLeast(0)
                        )
                    )
                    onProgress(0.3f + 0.35f * (i + 1) / extra.size)
                }
                listOf(mixPcm(base.rate, layers))
            }

            else -> {
                val srcUri = job.source ?: throw IllegalStateException("فایل صوتی انتخاب نشده است.")
                val from = if (tool == AudioTool.CUTTER) job.startMs else 0L
                val to = if (tool == AudioTool.CUTTER) job.endMs else -1L
                val p = decodeToPcm(context, srcUri, from, to, MAX_FRAMES) {
                    onProgress(it * 0.65f)
                }
                when (tool) {
                    AudioTool.CONVERTER, AudioTool.CUTTER -> listOf(p)
                    AudioTool.REVERSE -> listOf(reversePcm(p))
                    AudioTool.VOLUME -> listOf(applyGain(p, job.gainDb))
                    AudioTool.FADE -> listOf(applyFades(p, job.fadeInMs, job.fadeOutMs))
                    AudioTool.COMPRESS -> listOf(compressPcm(p, job.thresholdDb, job.ratio))
                    AudioTool.PITCH -> listOf(speedPitch(p, 1f, job.pitchSemitones, keepPitch = true))
                    AudioTool.SPEED -> listOf(speedPitch(p, job.speed, 0f, job.keepPitch))
                    AudioTool.REMOVE -> listOf(removeRange(p, job.cutStartMs, job.cutEndMs))
                    AudioTool.MUTE -> listOf(muteRange(p, job.cutStartMs, job.cutEndMs))
                    AudioTool.SPLITTER -> splitPcm(p, job.splitCount)
                    else -> listOf(p)
                }
            }
        }

        val files = ArrayList<File>()
        try {
            job.outputDir.mkdirs()
            val stamp = System.currentTimeMillis() / 1000
            val baseName = safeBase(job.outputBaseName)
            for ((i, pcm) in results.withIndex()) {
                if (pcm.frames <= 0) throw IllegalStateException("صدایی برای ذخیره پیدا نشد.")
                val suffix = if (results.size > 1) "-${i + 1}" else ""
                val file = File(
                    job.outputDir,
                    "$baseName$suffix-$stamp.${job.format.extension}"
                )
                writePcm(pcm, file, job.format, job.bitrateKbps)
                files.add(file)
                onProgress(0.65f + 0.35f * (i + 1) / results.size)
            }
            return files
        } catch (t: Throwable) {
            files.forEach { runCatching { it.delete() } }
            throw t
        }
    }

    /* ---------------- decoding ---------------- */

    private suspend fun decodeToPcm(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        limitFrames: Int,
        onProgress: (Float) -> Unit
    ): Pcm {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        var buf = ShortArray(1 shl 16)
        var frames = 0
        var rate = 44100
        try {
            extractor = MediaExtractor()
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val trackMime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (trackMime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            require(trackIndex >= 0 && format != null) { "فایل صوتی قابل خواندن نیست." }
            extractor.selectTrack(trackIndex)
            rate = format!!.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val mime = format!!.getString(MediaFormat.KEY_MIME)!!

            val rangeStartUs = startMs.coerceAtLeast(0L) * 1000L
            val hasEnd = endMs > startMs
            val rangeEndUs = if (hasEnd) endMs * 1000L else Long.MAX_VALUE

            if (rangeStartUs > 0L) {
                extractor.seekTo(rangeStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var pastEnd = false
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var pcm = FloatArray(8192)
            var iterations = 0

            fun appendStereo(samples: FloatArray, ch: Int, from: Int, to: Int) {
                val count = to - from
                if (count <= 0) return
                if (frames + count > limitFrames) {
                    throw IllegalStateException(
                        "این فایل برای ویرایش خیلی بلند است (بیشتر از حدود ۱۰ دقیقه). " +
                            "فایل کوتاه‌تری انتخاب کن."
                    )
                }
                val need = (frames + count) * 2
                if (need > buf.size) {
                    var size = buf.size
                    while (size < need) size *= 2
                    buf = buf.copyOf(size)
                }
                var w = frames * 2
                for (f in from until to) {
                    val base = f * ch
                    val l = samples[base].coerceIn(-1f, 1f)
                    val r = (if (ch >= 2) samples[base + 1] else samples[base]).coerceIn(-1f, 1f)
                    buf[w++] = (l * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                    buf[w++] = (r * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                }
                frames += count
            }

            while (!outputDone) {
                if (++iterations % 24 == 0) currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000L)
                    if (inIndex >= 0) {
                        if (pastEnd) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val inBuf = codec.getInputBuffer(inIndex)
                            val sampleSize = if (inBuf != null) {
                                extractor.readSampleData(inBuf, 0)
                            } else -1
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime
                                codec.queueInputBuffer(inIndex, 0, sampleSize, pts, 0)
                                extractor.advance()
                                if (hasEnd && pts >= rangeEndUs) pastEnd = true
                                if (hasEnd && rangeEndUs > rangeStartUs) {
                                    onProgress(
                                        ((pts - rangeStartUs).toFloat() /
                                            (rangeEndUs - rangeStartUs).toFloat())
                                            .coerceIn(0f, 0.95f)
                                    )
                                }
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (info.size > 0 && outBuf != null) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.order(ByteOrder.nativeOrder())
                            val samples = when (encoding) {
                                AudioFormat.ENCODING_PCM_FLOAT -> outBuf.remaining() / 4
                                AudioFormat.ENCODING_PCM_8BIT -> outBuf.remaining()
                                else -> outBuf.remaining() / 2
                            }
                            if (samples > pcm.size) pcm = FloatArray(samples)
                            when (encoding) {
                                AudioFormat.ENCODING_PCM_FLOAT -> {
                                    val fb = outBuf.asFloatBuffer()
                                    fb.get(pcm, 0, samples)
                                }
                                AudioFormat.ENCODING_PCM_8BIT -> {
                                    for (i in 0 until samples) {
                                        pcm[i] = ((outBuf.get().toInt() and 0xFF) - 128) / 128f
                                    }
                                }
                                else -> {
                                    val sb = outBuf.asShortBuffer()
                                    for (i in 0 until samples) pcm[i] = sb.get(i) / 32768f
                                }
                            }
                            val framesIn = samples / channels
                            if (framesIn > 0) {
                                val chunkStartUs = info.presentationTimeUs
                                val frameDurUs = 1_000_000.0 / rate
                                val chunkEndUs = chunkStartUs + (framesIn * frameDurUs).toLong()
                                if (chunkEndUs > rangeStartUs && chunkStartUs < rangeEndUs) {
                                    var from = 0
                                    var to = framesIn
                                    if (chunkStartUs < rangeStartUs) {
                                        from = ((rangeStartUs - chunkStartUs) / frameDurUs)
                                            .toInt().coerceIn(0, framesIn)
                                    }
                                    if (chunkEndUs > rangeEndUs) {
                                        to = ((rangeEndUs - chunkStartUs) / frameDurUs)
                                            .toInt().coerceIn(0, framesIn)
                                    }
                                    if (to > from) appendStereo(pcm, channels, from, to)
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        rate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        encoding = if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        } else {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                    }
                }
            }
            if (frames == 0) throw IllegalStateException("صدایی در این فایل پیدا نشد.")
            return Pcm(rate, buf.copyOf(frames * 2), frames)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
        }
    }

    /* ---------------- transforms ---------------- */

    private fun slicePcm(p: Pcm, fromFrame: Int, toFrame: Int): Pcm {
        val from = fromFrame.coerceIn(0, p.frames)
        val to = toFrame.coerceIn(from, p.frames)
        val count = to - from
        val out = ShortArray(count * 2)
        if (count > 0) System.arraycopy(p.data, from * 2, out, 0, count * 2)
        return Pcm(p.rate, out, count)
    }

    private fun reversePcm(p: Pcm): Pcm {
        val out = ShortArray(p.frames * 2)
        for (f in 0 until p.frames) {
            val s = (p.frames - 1 - f) * 2
            out[f * 2] = p.data[s]
            out[f * 2 + 1] = p.data[s + 1]
        }
        return Pcm(p.rate, out, p.frames)
    }

    private fun applyGain(p: Pcm, gainDb: Float): Pcm {
        if (abs(gainDb) < 0.05f) return p
        val g = 10.0.pow(gainDb.toDouble() / 20.0)
        val out = ShortArray(p.frames * 2)
        for (i in out.indices) {
            out[i] = (p.data[i] * g).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        return Pcm(p.rate, out, p.frames)
    }

    private fun applyFades(p: Pcm, fadeInMs: Long, fadeOutMs: Long): Pcm {
        val inFrames = (fadeInMs.coerceAtLeast(0L) * p.rate / 1000L).toInt()
        val outFrames = (fadeOutMs.coerceAtLeast(0L) * p.rate / 1000L).toInt()
        if (inFrames <= 0 && outFrames <= 0) return p
        val out = p.data.copyOf()
        if (inFrames > 0) {
            val n = min(inFrames, p.frames)
            for (f in 0 until n) {
                val g = f.toFloat() / n
                out[f * 2] = (out[f * 2] * g).roundToInt().coerceIn(-32768, 32767).toShort()
                out[f * 2 + 1] = (out[f * 2 + 1] * g).roundToInt().coerceIn(-32768, 32767).toShort()
            }
        }
        if (outFrames > 0) {
            val n = min(outFrames, p.frames)
            for (i in 0 until n) {
                val f = p.frames - 1 - i
                val g = i.toFloat() / n
                out[f * 2] = (out[f * 2] * g).roundToInt().coerceIn(-32768, 32767).toShort()
                out[f * 2 + 1] = (out[f * 2 + 1] * g).roundToInt().coerceIn(-32768, 32767).toShort()
            }
        }
        return Pcm(p.rate, out, p.frames)
    }

    private fun compressPcm(p: Pcm, thresholdDb: Float, ratio: Float): Pcm {
        val r = ratio.coerceIn(1f, 20f).toDouble()
        if (r <= 1.01) return p
        val out = ShortArray(p.frames * 2)
        val attack = exp(-1.0 / (0.005 * p.rate))
        val release = exp(-1.0 / (0.120 * p.rate))
        var env = 0.0
        for (f in 0 until p.frames) {
            val l = p.data[f * 2] / 32768.0
            val rr = p.data[f * 2 + 1] / 32768.0
            val peak = max(abs(l), abs(rr))
            env = if (peak > env) attack * env + (1.0 - attack) * peak
            else release * env + (1.0 - release) * peak
            var g = 1.0
            if (env > 1e-6) {
                val levelDb = 20.0 * log10(env)
                val over = levelDb - thresholdDb
                if (over > 0.0) g = 10.0.pow(-over * (1.0 - 1.0 / r) / 20.0)
            }
            out[f * 2] = (p.data[f * 2] * g).roundToInt().coerceIn(-32768, 32767).toShort()
            out[f * 2 + 1] = (p.data[f * 2 + 1] * g).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        return Pcm(p.rate, out, p.frames)
    }

    /**
     * Overlap-add time stretch: changes the length by [factor] without
     * changing the pitch. The output keeps a fixed 50% overlap with a Hann
     * window (whose two halves sum back to one) while the read position in the
     * source moves by hop / factor, so the volume stays steady at any factor.
     */
    private fun stretchPcm(p: Pcm, factor: Double): Pcm {
        if (factor <= 0.0) return p
        if (abs(factor - 1.0) < 0.02) return p
        val rate = p.rate
        val rawLen = (rate * 0.04).roundToInt().coerceAtLeast(256)
        val frameLen = if (rawLen % 2 == 0) rawLen else rawLen + 1
        val hop = frameLen / 2
        val outFrames = (p.frames * factor).roundToInt().coerceAtLeast(1)
        val out = ShortArray(outFrames * 2)
        val win = FloatArray(frameLen) { i ->
            (0.5 - 0.5 * cos(2.0 * PI * i / (frameLen - 1))).toFloat()
        }
        val step = hop / factor
        var outPos = 0
        var readPos = 0.0
        while (outPos < outFrames && readPos < p.frames) {
            val inPos = readPos.roundToInt()
            val limit = min(frameLen, outFrames - outPos)
            for (i in 0 until limit) {
                val src = inPos + i
                if (src >= p.frames) break
                val w = win[i]
                val o = (outPos + i) * 2
                val s = src * 2
                val l = out[o] + p.data[s] * w
                val r = out[o + 1] + p.data[s + 1] * w
                out[o] = l.roundToInt().coerceIn(-32768, 32767).toShort()
                out[o + 1] = r.roundToInt().coerceIn(-32768, 32767).toShort()
            }
            outPos += hop
            readPos += step
        }
        return Pcm(rate, out, outFrames)
    }

    /** Linear resampling; [step] above one reads faster (shorter, higher pitch). */
    private fun resamplePcm(p: Pcm, step: Double): Pcm {
        if (step <= 0.0) return p
        if (abs(step - 1.0) < 1e-4) return p
        val outFrames = (p.frames / step).toInt().coerceAtLeast(1)
        val out = ShortArray(outFrames * 2)
        var pos = 0.0
        for (i in 0 until outFrames) {
            if (pos >= p.frames - 1) break
            val i0 = pos.toInt().coerceIn(0, p.frames - 1)
            val frac = (pos - i0).toFloat()
            val i1 = min(i0 + 1, p.frames - 1)
            val s0 = i0 * 2
            val s1 = i1 * 2
            for (ch in 0..1) {
                val a = p.data[s0 + ch].toFloat()
                val b = p.data[s1 + ch].toFloat()
                out[i * 2 + ch] = (a + (b - a) * frac)
                    .roundToInt().coerceIn(-32768, 32767).toShort()
            }
            pos += step
        }
        return Pcm(p.rate, out, outFrames)
    }

    /**
     * [speed] is the playback speed (2 = twice as fast). With [keepPitch] the
     * pitch stays the same; otherwise it follows the speed like a tape.
     * [semitones] shifts the pitch on its own, without touching the length.
     */
    private fun speedPitch(p: Pcm, speed: Float, semitones: Float, keepPitch: Boolean): Pcm {
        val sp = speed.coerceIn(0.25f, 4f).toDouble()
        if (abs(sp - 1.0) < 0.001 && abs(semitones) < 0.01f) return p
        val pitch = if (!keepPitch && abs(semitones) < 0.01f) {
            sp
        } else {
            2.0.pow(semitones / 12.0)
        }
        val stretch = pitch / sp
        val stretched = stretchPcm(p, stretch)
        return resamplePcm(stretched, pitch)
    }

    private fun removeRange(p: Pcm, startMs: Long, endMs: Long): Pcm {
        val from = (startMs.coerceAtLeast(0L) * p.rate / 1000L).toInt().coerceIn(0, p.frames)
        val to = (endMs.coerceAtLeast(0L) * p.rate / 1000L).toInt().coerceIn(from, p.frames)
        if (to <= from) return p
        val head = slicePcm(p, 0, from)
        val tail = slicePcm(p, to, p.frames)
        return concatPcm(listOf(head, tail), p.rate)
    }

    private fun muteRange(p: Pcm, startMs: Long, endMs: Long): Pcm {
        val from = (startMs.coerceAtLeast(0L) * p.rate / 1000L).toInt().coerceIn(0, p.frames)
        val to = (endMs.coerceAtLeast(0L) * p.rate / 1000L).toInt().coerceIn(from, p.frames)
        val out = p.data.copyOf()
        if (to > from) Arrays.fill(out, from * 2, to * 2, 0.toShort())
        return Pcm(p.rate, out, p.frames)
    }

    private fun concatPcm(parts: List<Pcm>, rate: Int): Pcm {
        val normalized = parts.map { part ->
            if (part.rate == rate) part
            else resamplePcm(part, part.rate.toDouble() / rate)
        }
        var total = 0
        for (part in normalized) total += part.frames
        val out = ShortArray(total * 2)
        var pos = 0
        for (part in normalized) {
            System.arraycopy(part.data, 0, out, pos * 2, part.frames * 2)
            pos += part.frames
        }
        return Pcm(rate, out, total)
    }

    private fun splitPcm(p: Pcm, count: Int): List<Pcm> {
        val n = count.coerceIn(2, 20)
        val per = (p.frames + n - 1) / n
        val out = ArrayList<Pcm>()
        for (i in 0 until n) {
            val from = i * per
            if (from >= p.frames) break
            val to = min(from + per, p.frames)
            out.add(slicePcm(p, from, to))
        }
        return out
    }

    private fun mixPcm(rate: Int, layers: List<MixLayerPcm>): Pcm {
        var total = 0
        val prepared = ArrayList<MixLayerPcm>()
        for (layer in layers) {
            val pcm = if (layer.pcm.rate == rate) layer.pcm
            else resamplePcm(layer.pcm, layer.pcm.rate.toDouble() / rate)
            val off = layer.offsetFrames.coerceAtLeast(0)
            total = max(total, off + pcm.frames)
            prepared.add(MixLayerPcm(pcm, layer.volume.coerceIn(0f, 4f), off))
        }
        if (total <= 0) return Pcm(rate, ShortArray(0), 0)
        val out = ShortArray(total * 2)
        for (layer in prepared) {
            val vol = layer.volume
            if (vol <= 0f) continue
            val pcm = layer.pcm
            for (f in 0 until pcm.frames) {
                val o = (layer.offsetFrames + f) * 2
                val s = f * 2
                out[o] = (out[o] + pcm.data[s] * vol).roundToInt()
                    .coerceIn(-32768, 32767).toShort()
                out[o + 1] = (out[o + 1] + pcm.data[s + 1] * vol).roundToInt()
                    .coerceIn(-32768, 32767).toShort()
            }
        }
        return Pcm(rate, out, total)
    }

    /* ---------------- encoding ---------------- */

    private suspend fun writePcm(p: Pcm, file: File, format: OutputFormat, bitrateKbps: Int) {
        val sink = createSink(file, format, p.rate, 2, bitrateKbps)
        var finished = false
        try {
            val chunkFrames = 8192
            val chunk = ShortArray(chunkFrames * 2)
            var pos = 0
            while (pos < p.frames) {
                currentCoroutineContext().ensureActive()
                val n = min(chunkFrames, p.frames - pos)
                System.arraycopy(p.data, pos * 2, chunk, 0, n * 2)
                sink.write(chunk, n * 2)
                pos += n
            }
            sink.finish()
            finished = true
        } finally {
            if (!finished) runCatching { sink.finish() }
        }
    }

    private fun safeBase(raw: String): String {
        val s = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(48)
        return s.ifBlank { "nava" }
    }
}
