package ir.nava.player.playback

import android.annotation.SuppressLint
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.sqrt

/**
 * Current loudness of what is playing, from 0 (silence) to 1 (loud).
 * The DJ skin reads it to make its lights, bars and glow move up and down
 * with the music. No microphone and no extra permission is needed: the
 * value is measured from the decoded audio right before it leaves the
 * phone's speaker.
 */
object AudioLevel {
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    internal fun publish(value: Float) {
        _level.value = value.coerceIn(0f, 1f)
    }

    /** Called when playback stops so the lights settle down. */
    fun reset() {
        _level.value = 0f
    }
}

/**
 * Sits in the player's audio pipeline and passes every sample through
 * untouched while measuring how loud the current moment is.
 */
@UnstableApi
class AudioLevelTap : BaseAudioProcessor() {

    private var smoothed = 0f
    private var lastPublishAt = 0L

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        return if (encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    @SuppressLint("ByteBufferBackingArray")
    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val output = replaceOutputBuffer(remaining)
        measure(inputBuffer, remaining)
        // Pass the audio through unchanged.
        output.put(inputBuffer)
        output.flip()
    }

    private fun measure(inputBuffer: ByteBuffer, remaining: Int) {
        val encoding = inputAudioFormat.encoding
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val sampleCount = remaining / bytesPerSample
        if (sampleCount <= 0) return

        val view = inputBuffer.duplicate().order(inputBuffer.order())
        var sum = 0.0
        try {
            if (encoding == C.ENCODING_PCM_FLOAT) {
                for (i in 0 until sampleCount) {
                    val sample = view.getFloat(i * 4).toDouble()
                    sum += sample * sample
                }
            } else {
                for (i in 0 until sampleCount) {
                    val sample = view.getShort(i * 2).toDouble() / 32768.0
                    sum += sample * sample
                }
            }
        } catch (_: RuntimeException) {
            return
        }
        val rms = sqrt(sum / sampleCount).toFloat()

        // Music usually sits around 0.05–0.3 RMS, so lift it into 0..1 and
        // use a fast rise / slow fall so lights jump on beats and fade softly.
        val target = (rms * 3.4f).coerceIn(0f, 1f)
        smoothed = if (target > smoothed) {
            smoothed + (target - smoothed) * 0.55f
        } else {
            smoothed + (target - smoothed) * 0.10f
        }

        // Publish roughly 30 times a second, not for every tiny buffer.
        val now = System.nanoTime()
        if (now - lastPublishAt >= 33_000_000L) {
            lastPublishAt = now
            AudioLevel.publish(smoothed)
        }
    }

    override fun onFlush() {
        // Keep the smoothing value so the lights don't blink on seeks.
    }

    override fun onReset() {
        smoothed = 0f
        lastPublishAt = 0L
        AudioLevel.reset()
    }
}
