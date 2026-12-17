package ir.nava.player.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import kotlin.math.abs

/**
 * Records the microphone straight into a 16-bit mono WAV file.
 * Used by the "ضبط صدا" tool; the UI asks for the microphone permission first.
 */
class PcmRecorder(
    private val context: Context,
    private val file: File,
    private val sampleRate: Int = 44100
) {
    @Volatile
    var isRecording: Boolean = false
        private set

    /** Peak level between 0 and 1, for the level meter. */
    @Volatile
    var level: Float = 0f
        private set

    @Volatile
    var failure: Throwable? = null
        private set

    private var thread: Thread? = null

    private fun hasPermission(): Boolean =
        context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun start(): Boolean {
        if (isRecording) return true
        failure = null
        if (!hasPermission()) {
            failure = SecurityException("اجازهٔ دسترسی به میکروفون داده نشده است.")
            return false
        }
        val minBuffer = runCatching {
            AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        }.getOrDefault(4096).coerceAtLeast(4096)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2
            )
        } catch (t: Throwable) {
            failure = t
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            failure = IllegalStateException("میکروفون در دسترس نیست؛ شاید برنامهٔ دیگری از آن استفاده می‌کند.")
            return false
        }

        isRecording = true
        file.parentFile?.mkdirs()
        runCatching { file.delete() }

        thread = Thread {
            val sink = runCatching { WavSink(file, sampleRate, 1) }.getOrNull()
            if (sink == null) {
                failure = IllegalStateException("ساختن فایل ضبط ممکن نشد.")
                isRecording = false
                runCatching { record.release() }
                return@Thread
            }
            val buffer = ShortArray(4096)
            try {
                record.startRecording()
                while (isRecording) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var peak = 0
                        for (i in 0 until read) {
                            val a = abs(buffer[i].toInt())
                            if (a > peak) peak = a
                        }
                        level = (peak / 32768f).coerceIn(0f, 1f)
                        sink.write(buffer, read)
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (t: Throwable) {
                failure = t
            } finally {
                isRecording = false
                level = 0f
                runCatching { record.stop() }
                runCatching { record.release() }
                runCatching { sink.finish() }
            }
        }.also { it.start() }
        return true
    }

    fun stop() {
        if (!isRecording && thread == null) return
        isRecording = false
        runCatching { thread?.join(4000) }
        thread = null
    }
}
