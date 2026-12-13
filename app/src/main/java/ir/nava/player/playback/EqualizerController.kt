package ir.nava.player.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import ir.nava.player.data.LibraryStore

/**
 * Wraps the platform 10-band equalizer around the player's audio session.
 * Settings survive app restarts and are re-applied whenever the session changes.
 */
object EqualizerController {

    data class Band(val index: Short, val centerHz: Int, val level: Short)

    data class EqState(
        val available: Boolean = false,
        val enabled: Boolean = false,
        val presetIndex: Int = -1,
        val presetNames: List<String> = emptyList(),
        val bands: List<Band> = emptyList(),
        val minLevel: Short = -1500,
        val maxLevel: Short = 1500,
        val bassStrength: Short = 0,
        val virtualizerStrength: Short = 0,
        val loudnessGainMb: Int = 0,
        val bassSupported: Boolean = false,
        val virtualizerSupported: Boolean = false,
        val loudnessSupported: Boolean = false
    )

    private var store: LibraryStore? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var player: ExoPlayer? = null
    private var analyticsListener: AnalyticsListener? = null

    fun init(context: Context) {
        store = LibraryStore(context.applicationContext)
    }

    fun attach(exoPlayer: ExoPlayer) {
        if (player === exoPlayer && equalizer != null) return
        detach()
        player = exoPlayer
        val listener = object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int
            ) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    bind(audioSessionId)
                }
            }
        }
        analyticsListener = listener
        exoPlayer.addAnalyticsListener(listener)
        val session = exoPlayer.audioSessionId
        if (session != C.AUDIO_SESSION_ID_UNSET && session != 0) bind(session)
    }

    fun detach() {
        analyticsListener?.let { player?.removeAnalyticsListener(it) }
        analyticsListener = null
        player = null
        release()
    }

    private fun bind(sessionId: Int) {
        release()
        runCatching {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            applyStored(eq)
        }
        runCatching { bassBoost = BassBoost(0, sessionId).also { applyBass(it) } }
        runCatching { virtualizer = Virtualizer(0, sessionId).also { applyVirtualizer(it) } }
        runCatching { loudness = LoudnessEnhancer(sessionId).also { applyLoudness(it) } }
    }

    private fun applyStored(eq: Equalizer) {
        val prefs = store ?: return
        runCatching {
            eq.enabled = false
            val preset = prefs.equalizerPreset
            if (preset >= 0 && preset < eq.numberOfPresets.toInt()) {
                eq.usePreset(preset.toShort())
            } else {
                prefs.equalizerBands.split(';').forEach { entry ->
                    val parts = entry.split(':')
                    if (parts.size == 2) {
                        val band = parts[0].toShortOrNull()
                        val level = parts[1].toShortOrNull()
                        if (band != null && level != null && band.toInt() < eq.numberOfBands.toInt()) {
                            eq.setBandLevel(band, level)
                        }
                    }
                }
            }
            eq.enabled = prefs.equalizerEnabled
        }
    }

    private fun applyBass(boost: BassBoost) {
        val prefs = store ?: return
        runCatching {
            boost.enabled = prefs.bassStrength > 0
            boost.setStrength(prefs.bassStrength)
        }
    }

    private fun applyVirtualizer(effect: Virtualizer) {
        val prefs = store ?: return
        runCatching {
            effect.setStrength(prefs.virtualizerStrength)
            effect.enabled = prefs.virtualizerStrength > 0
        }
    }

    private fun applyLoudness(enhancer: LoudnessEnhancer) {
        val prefs = store ?: return
        runCatching {
            enhancer.setTargetGain(prefs.loudnessGainMb)
            enhancer.enabled = prefs.loudnessGainMb > 0
        }
    }

    fun setBassStrength(value: Short) {
        store?.bassStrength = value
        bassBoost?.let { applyBass(it) }
    }

    fun setVirtualizerStrength(value: Short) {
        store?.virtualizerStrength = value
        virtualizer?.let { applyVirtualizer(it) }
    }

    fun setLoudnessGain(gainMb: Int) {
        store?.loudnessGainMb = gainMb
        loudness?.let { applyLoudness(it) }
    }

    /** Puts the equalizer and every extra effect back to neutral. */
    fun resetAll() {
        val prefs = store
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = false
                for (i in 0 until eq.numberOfBands.toInt()) {
                    eq.setBandLevel(i.toShort(), 0)
                }
            }
        }
        prefs?.equalizerBands = ""
        prefs?.equalizerPreset = -1
        setBassStrength(0)
        setVirtualizerStrength(0)
        setLoudnessGain(0)
    }

    private fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudness?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudness = null
    }

    fun setEnabled(enabled: Boolean) {
        store?.equalizerEnabled = enabled
        runCatching { equalizer?.enabled = enabled }
    }

    fun setPreset(index: Int) {
        val prefs = store ?: return
        val eq = equalizer ?: return
        runCatching {
            prefs.equalizerPreset = index
            eq.usePreset(index.toShort())
            persistBands(eq)
        }
    }

    fun setBandLevel(bandIndex: Short, level: Short) {
        val prefs = store ?: return
        val eq = equalizer ?: return
        runCatching {
            eq.setBandLevel(bandIndex, level)
            prefs.equalizerPreset = -1
            persistBands(eq)
        }
    }

    private fun persistBands(eq: Equalizer) {
        val prefs = store ?: return
        val text = (0 until eq.numberOfBands.toInt()).joinToString(";") { i ->
            val band = i.toShort()
            "$band:${eq.getBandLevel(band)}"
        }
        prefs.equalizerBands = text
    }

    fun snapshot(): EqState {
        val eq = equalizer
        val prefs = store
        if (eq == null) {
            return EqState(
                available = false,
                enabled = prefs?.equalizerEnabled ?: false,
                bassStrength = prefs?.bassStrength ?: 0,
                virtualizerStrength = prefs?.virtualizerStrength ?: 0,
                loudnessGainMb = prefs?.loudnessGainMb ?: 0
            )
        }
        return runCatching {
            val range = eq.bandLevelRange
            val bands = (0 until eq.numberOfBands.toInt()).map { i ->
                val band = i.toShort()
                Band(
                    index = band,
                    centerHz = eq.getCenterFreq(band) / 1000,
                    level = eq.getBandLevel(band)
                )
            }
            val presets = (0 until eq.numberOfPresets.toInt()).map { i ->
                persianPreset(eq.getPresetName(i.toShort()))
            }
            EqState(
                available = true,
                enabled = eq.enabled,
                presetIndex = prefs?.equalizerPreset ?: -1,
                presetNames = presets,
                bands = bands,
                minLevel = range[0],
                maxLevel = range[1],
                bassStrength = prefs?.bassStrength ?: 0,
                virtualizerStrength = prefs?.virtualizerStrength ?: 0,
                loudnessGainMb = prefs?.loudnessGainMb ?: 0,
                bassSupported = bassBoost != null,
                virtualizerSupported = virtualizer != null,
                loudnessSupported = loudness != null
            )
        }.getOrElse { EqState(available = false, enabled = prefs?.equalizerEnabled ?: false) }
    }

    private fun persianPreset(raw: String): String = when (raw.lowercase()) {
        "normal" -> "عادی"
        "classical" -> "کلاسیک"
        "dance" -> "دنس"
        "flat" -> "تخت"
        "folk" -> "فولک"
        "heavy metal" -> "متال"
        "hip hop" -> "هیپ‌هاپ"
        "jazz" -> "جاز"
        "pop" -> "پاپ"
        "rock" -> "راک"
        "vocal" -> "وکال"
        "bass boost" -> "بیس‌بوست"
        "treble boost" -> "تربل‌بوست"
        else -> raw
    }
}
