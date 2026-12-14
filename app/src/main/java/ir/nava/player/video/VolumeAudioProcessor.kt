package ir.nava.player.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer

/**
 * Simple volume stage for the exporter: multiplies 16-bit PCM samples by a
 * gain factor. Anything that is not 16-bit PCM is passed through untouched,
 * so an unexpected input format can never break an export.
 */
class VolumeAudioProcessor(private val gain: Float) : BaseAudioProcessor() {

    private val safeGain: Float = gain.coerceIn(0f, 4f)

    protected override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        inputAudioFormat

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return

        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            val out = replaceOutputBuffer(size)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(size)
        val shorts = out.asShortBuffer()
        val count = size / 2
        for (i in 0 until count) {
            val sample = inputBuffer.short.toFloat() * safeGain
            shorts.put(sample.coerceIn(-32768f, 32767f).toInt().toShort())
        }
        // A stray trailing byte is copied as-is.
        if (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }
}
