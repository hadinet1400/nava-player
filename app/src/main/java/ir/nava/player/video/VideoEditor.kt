package ir.nava.player.video

import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/** Something went wrong while exporting; [message] is already in Persian. */
class VideoEditException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Renders an edited video on the phone with Media3 Transformer: trimming,
 * speed, crop and aspect, rotation and mirroring, colour filters, a caption,
 * volume, audio extraction and joining two clips. The source file is never
 * modified and nothing is uploaded anywhere.
 */
object VideoEditor {

    /** Video effects for the live preview (everything except output size). */
    fun previewEffects(config: VideoEditConfig): List<Effect> {
        val effects = ArrayList<Effect>()
        rotationEffect(config)?.let(effects::add)
        colorEffect(config.filter)?.let(effects::add)
        captionEffect(config)?.let(effects::add)
        return effects
    }

    suspend fun export(
        context: Context,
        source: Uri,
        output: File,
        config: VideoEditConfig,
        onProgress: (Float) -> Unit = {}
    ): Result<Unit> {
        output.parentFile?.mkdirs()
        output.delete()

        return withContext(Dispatchers.Main) {
            var progressJob: Job? = null
            try {
                suspendCancellableCoroutine { continuation ->
                    val transformer = Transformer.Builder(context.applicationContext)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .setListener(object : Transformer.Listener {
                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {
                                if (continuation.isActive) continuation.resume(Result.success(Unit))
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (continuation.isActive) {
                                    continuation.resume(
                                        Result.failure(
                                            VideoEditException(
                                                describe(exportException),
                                                exportException
                                            )
                                        )
                                    )
                                }
                            }
                        })
                        .build()

                    val composition = try {
                        buildComposition(source, config)
                    } catch (error: Exception) {
                        if (continuation.isActive) {
                            continuation.resume(
                                Result.failure(
                                    VideoEditException(
                                        error.message ?: "ساختن پروژهٔ ویرایش ممکن نشد",
                                        error
                                    )
                                )
                            )
                        }
                        return@suspendCancellableCoroutine
                    }

                    progressJob = CoroutineScope(Dispatchers.Main).launch {
                        val holder = ProgressHolder()
                        while (isActive) {
                            runCatching {
                                transformer.getProgress(holder)
                                onProgress(holder.progress / 100f)
                            }
                            delay(200)
                        }
                    }

                    transformer.start(composition, output.absolutePath)

                    continuation.invokeOnCancellation {
                        runCatching { transformer.cancel() }
                        progressJob?.cancel()
                    }
                }
            } finally {
                progressJob?.cancel()
            }
        }
    }

    /* ---------------- composition ---------------- */

    private fun buildComposition(source: Uri, config: VideoEditConfig): Composition {
        val audioProcessors = ArrayList<AudioProcessor>()
        val videoEffects = ArrayList<Effect>()

        if (config.speed != 1f && !config.audioOnly) {
            // One effect changes the audio speed and the video timestamps
            // together, which is what keeps sound and picture in sync.
            val speedProvider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = config.speed
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
            }
            val pair = Effects.createExperimentalSpeedChangingEffect(speedProvider)
            audioProcessors.add(pair.first)
            videoEffects.add(pair.second)
        }

        rotationEffect(config)?.let(videoEffects::add)

        if (config.aspectRatio != null) {
            videoEffects.add(
                Presentation.createForAspectRatio(
                    config.aspectRatio,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            )
        } else if (config.targetHeight != null) {
            videoEffects.add(Presentation.createForHeight(config.targetHeight))
        }

        colorEffect(config.filter)?.let(videoEffects::add)
        captionEffect(config)?.let(videoEffects::add)

        if (config.mute) {
            // nothing to process; the audio track is dropped below
        } else if (config.volume != 1f) {
            audioProcessors.add(VolumeAudioProcessor(config.volume))
        }

        // A removed track has nothing to apply effects to, and passing them
        // anyway makes Transformer reject the project.
        if (config.audioOnly) videoEffects.clear()
        if (config.mute) audioProcessors.clear()

        val effects = Effects(audioProcessors, videoEffects)

        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(config.startMs.coerceAtLeast(0L))
            .setEndPositionMs(
                if (config.endMs > config.startMs) config.endMs else C.TIME_UNSET
            )
            .build()

        val items = ArrayList<EditedMediaItem>()
        items.add(
            EditedMediaItem.Builder(
                MediaItem.Builder()
                    .setUri(source)
                    .setClippingConfiguration(clipping)
                    .build()
            )
                .setEffects(effects)
                .setRemoveAudio(config.mute || config.audioOnly)
                .setRemoveVideo(config.audioOnly)
                .build()
        )

        config.appendUri?.let { second ->
            items.add(
                EditedMediaItem.Builder(MediaItem.fromUri(second))
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .setRemoveAudio(config.mute || config.audioOnly)
                    .setRemoveVideo(config.audioOnly)
                    .build()
            )
        }

        val sequence = EditedMediaItemSequence.Builder(items).build()
        val builder = Composition.Builder(sequence)
        if (config.speed != 1f && !config.audioOnly) {
            // Needed so the speed effect has an audio timeline to follow when
            // the clip itself has no sound.
            builder.experimentalSetForceAudioTrack(true)
        }
        return builder.build()
    }

    private fun rotationEffect(config: VideoEditConfig): Effect? {
        if (config.rotationDegrees == 0f && !config.flipHorizontal) return null
        val builder = ScaleAndRotateTransformation.Builder()
            .setRotationDegrees(config.rotationDegrees)
        if (config.flipHorizontal) builder.setScale(-1f, 1f)
        return builder.build()
    }

    private fun colorEffect(filter: VideoFilter): Effect? = when (filter) {
        VideoFilter.NONE -> null
        VideoFilter.VIVID -> HslAdjustment.Builder()
            .adjustSaturation(35f)
            .adjustLightness(4f)
            .build()

        VideoFilter.WARM -> HslAdjustment.Builder()
            .adjustHue(-8f)
            .adjustSaturation(12f)
            .build()

        VideoFilter.COOL -> HslAdjustment.Builder()
            .adjustHue(12f)
            .adjustSaturation(8f)
            .build()

        VideoFilter.MONO -> HslAdjustment.Builder()
            .adjustSaturation(-100f)
            .build()

        VideoFilter.CONTRAST -> HslAdjustment.Builder()
            .adjustLightness(-6f)
            .adjustSaturation(14f)
            .build()

        VideoFilter.SOFT -> HslAdjustment.Builder()
            .adjustLightness(6f)
            .adjustSaturation(-10f)
            .build()
    }

    private fun captionEffect(config: VideoEditConfig): Effect? {
        val text = config.caption?.trim().orEmpty()
        if (text.isEmpty()) return null
        val styled = SpannableString(text).apply {
            setSpan(
                ForegroundColorSpan(config.captionColor),
                0,
                length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        val settings = OverlaySettings.Builder()
            .setBackgroundFrameAnchor(0f, config.captionPosition.anchorY)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(config.captionScale, config.captionScale)
            .setAlphaScale(1f)
            .build()
        return OverlayEffect(listOf(TextOverlay.createStaticTextOverlay(styled, settings)))
    }

    private fun describe(error: ExportException): String = when (error.errorCode) {
        ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        ExportException.ERROR_CODE_DECODER_INIT_FAILED ->
            "رمزگشای این ویدیو باز نشد. ممکن است فایل خراب یا با کدک ناشناخته باشد."

        ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
            "گوشی نمی‌تواند ویدیوی خروجی را رمزگذاری کند."

        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            "فایل ورودی پیدا نشد."

        ExportException.ERROR_CODE_MUXING_FAILED ->
            "نوشتن فایل خروجی کامل نشد. فضای خالی گوشی را بررسی کن."

        else -> "ویرایش ویدیو انجام نشد. با تنظیمات ساده‌تر دوباره امتحان کن."
    }

    /** A sensible default colour list used by the caption tool. */
    val captionColors: List<Pair<String, Int>> = listOf(
        "سفید" to Color.WHITE,
        "زرد" to Color.parseColor("#FFD54F"),
        "فیروزه‌ای" to Color.parseColor("#2DD4BF"),
        "نارنجی" to Color.parseColor("#FF8A65"),
        "صورتی" to Color.parseColor("#F48FB1")
    )
}
