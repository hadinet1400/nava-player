package ir.nava.player.video

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.MediaFormatUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.muxer.Muxer
import androidx.media3.muxer.Muxer.MuxerException
import androidx.media3.muxer.Muxer.TrackToken
import com.google.common.collect.ImmutableList
import java.io.IOException
import java.nio.ByteBuffer

/**
 * Extra output containers for the video editor. The default Media3 muxer
 * writes MP4 only, so 3GP goes through the phone's own MediaMuxer with the
 * 3GPP output format. Same codecs (H.264 + AAC), just a lighter container.
 */
@UnstableApi
object ContainerMuxer {

    private val threeGpVideoMimeTypes: ImmutableList<String> = ImmutableList.of(
        MimeTypes.VIDEO_H264,
        MimeTypes.VIDEO_H263,
        MimeTypes.VIDEO_MP4V
    )

    private val threeGpAudioMimeTypes: ImmutableList<String> = ImmutableList.of(
        MimeTypes.AUDIO_AAC,
        MimeTypes.AUDIO_AMR_NB,
        MimeTypes.AUDIO_AMR_WB
    )

    fun threeGpFactory(): Muxer.Factory = object : Muxer.Factory {
        override fun create(path: String): Muxer {
            val mediaMuxer = try {
                MediaMuxer(path, MediaMuxer.OutputFormat.MUXER_OUTPUT_3GPP)
            } catch (error: IOException) {
                throw MuxerException("Error creating the 3GP muxer", error)
            }
            return ThreeGpMuxer(mediaMuxer)
        }

        override fun getSupportedSampleMimeTypes(trackType: Int): ImmutableList<String> =
            when (trackType) {
                C.TRACK_TYPE_VIDEO -> threeGpVideoMimeTypes
                C.TRACK_TYPE_AUDIO -> threeGpAudioMimeTypes
                else -> ImmutableList.of()
            }
    }

    private class ThreeGpMuxer(private val mediaMuxer: MediaMuxer) : Muxer {

        private var started = false
        private var released = false
        private val lastPresentationTimeUs = HashMap<TrackToken, Long>()
        private val presentationTimeOffsetUs = HashMap<TrackToken, Long>()

        override fun addTrack(format: Format): Muxer.TrackToken {
            val mime = format.sampleMimeType
                ?: throw MuxerException("Track without a MIME type", IllegalStateException())
            val mediaFormat = if (MimeTypes.isVideo(mime)) {
                MediaFormat.createVideoFormat(mime, format.width, format.height).also { mf ->
                    MediaFormatUtil.maybeSetColorInfo(mf, format.colorInfo)
                    runCatching { mediaMuxer.setOrientationHint(format.rotationDegrees) }
                }
            } else {
                MediaFormat.createAudioFormat(mime, format.sampleRate, format.channelCount).also { mf ->
                    MediaFormatUtil.maybeSetString(mf, MediaFormat.KEY_LANGUAGE, format.language)
                }
            }
            MediaFormatUtil.setCsdBuffers(mediaFormat, format.initializationData)
            val trackIndex = try {
                mediaMuxer.addTrack(mediaFormat)
            } catch (error: RuntimeException) {
                throw MuxerException("Failed to add track with format=$format", error)
            }
            return TrackTokenImpl(trackIndex)
        }

        override fun writeSampleData(
            trackToken: Muxer.TrackToken,
            byteBuffer: ByteBuffer,
            bufferInfo: MediaCodec.BufferInfo
        ) {
            if (released) {
                throw MuxerException("Muxer is already released", IllegalStateException())
            }
            var timeUs = bufferInfo.presentationTimeUs
            if (!started) {
                if (android.os.Build.VERSION.SDK_INT < 30 && timeUs < 0) {
                    presentationTimeOffsetUs[trackToken] = -timeUs
                }
                try {
                    mediaMuxer.start()
                } catch (error: RuntimeException) {
                    throw MuxerException("Failed to start the muxer", error)
                }
                started = true
            }
            timeUs += presentationTimeOffsetUs[trackToken] ?: 0L
            if (timeUs < 0L) timeUs = 0L
            val previous = lastPresentationTimeUs[trackToken]
            if (previous != null && timeUs < previous) timeUs = previous
            lastPresentationTimeUs[trackToken] = timeUs

            bufferInfo.set(bufferInfo.offset, bufferInfo.size, timeUs, bufferInfo.flags)
            val index = (trackToken as? TrackTokenImpl)?.trackIndex
                ?: throw MuxerException("Unknown track token", IllegalStateException())
            try {
                mediaMuxer.writeSampleData(index, byteBuffer, bufferInfo)
            } catch (error: RuntimeException) {
                throw MuxerException(
                    "Failed to write sample for presentationTimeUs=$timeUs, size=${bufferInfo.size}",
                    error
                )
            }
        }

        override fun addMetadataEntry(metadataEntry: Metadata.Entry) {
            // No location or other metadata is copied into edited videos.
        }

        override fun close() {
            if (released) return
            try {
                if (!started) {
                    try {
                        mediaMuxer.start()
                    } catch (error: RuntimeException) {
                        throw MuxerException("Failed to start the muxer", error)
                    }
                    started = true
                }
                try {
                    mediaMuxer.stop()
                } catch (error: RuntimeException) {
                    throw MuxerException("Failed to stop the muxer", error)
                }
            } finally {
                runCatching { mediaMuxer.release() }
                released = true
            }
        }
    }

    private class TrackTokenImpl(val trackIndex: Int) : Muxer.TrackToken
}
