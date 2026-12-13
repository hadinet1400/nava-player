package ir.nava.player.ui.editor

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import ir.nava.player.audio.AudioEditor
import ir.nava.player.audio.EditConfig
import ir.nava.player.audio.OutputFormat
import ir.nava.player.audio.SupportedBitrates
import ir.nava.player.audio.estimateBytes
import ir.nava.player.data.AudioTrack
import ir.nava.player.ui.theme.NavaColors
import ir.nava.player.ui.theme.NavaTheme
import ir.nava.player.util.formatDuration
import ir.nava.player.util.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class EditorActivity : ComponentActivity() {

    private lateinit var exo: ExoPlayer
    private lateinit var sourceUri: Uri
    private var trackTitle: String = "آهنگ"
    private var initialDuration: Long = 0L

    private val exporting = mutableStateOf(false)
    private val progress = mutableStateOf(0f)
    private val statusMessage = mutableStateOf<String?>(null)
    private val exportDone = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val uriString = intent.getStringExtra(EXTRA_URI)
        if (uriString == null) {
            finish()
            return
        }
        sourceUri = Uri.parse(uriString)
        trackTitle = intent.getStringExtra(EXTRA_TITLE) ?: "آهنگ"
        initialDuration = intent.getLongExtra(EXTRA_DURATION, 0L)

        exo = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .build()
        exo.setMediaItem(MediaItem.fromUri(sourceUri))
        exo.prepare()

        setContent {
            NavaTheme(
                themeMode = ir.nava.player.data.LibraryStore(this).themeMode,
                accentId = ir.nava.player.data.LibraryStore(this).accentId
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EditorScreen(
                        initialFormat = OutputFormat.fromId(
                            ir.nava.player.data.LibraryStore(this).exportFormat
                        ),
                        initialBitrate = ir.nava.player.data.LibraryStore(this).exportBitrate,
                        title = trackTitle,
                        durationMs = initialDuration,
                        exo = exo,
                        exporting = exporting.value,
                        progress = progress.value,
                        statusMessage = statusMessage.value,
                        exportDone = exportDone.value,
                        onBack = { finish() },
                        onPreviewRange = { startMs ->
                            exo.seekTo(startMs)
                            exo.play()
                        },
                        onExport = { config -> startExport(config) }
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { exo.pause() }
    }

    override fun onDestroy() {
        runCatching { exo.release() }
        super.onDestroy()
    }

    private fun startExport(config: EditConfig) {
        if (exporting.value) return
        exporting.value = true
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ir.nava.player.data.LibraryStore(this).exportFormat = config.format.id
        ir.nava.player.data.LibraryStore(this).exportBitrate = config.bitrateKbps
        progress.value = 0f
        statusMessage.value = null
        exportDone.value = false
        runCatching { exo.pause() }

        lifecycleScope.launch {
            val tempFile = File(
                cacheDir,
                "nava_export_${System.currentTimeMillis()}.${config.format.extension}"
            )
            val result = withContext(Dispatchers.IO) {
                AudioEditor.export(this@EditorActivity, sourceUri, tempFile, config) { p ->
                    progress.value = p
                }
            }
            if (result.isSuccess) {
                val saved = withContext(Dispatchers.IO) {
                    publish(tempFile, config.format)
                }
                if (saved != null) {
                    statusMessage.value = "فایل ${config.format.label} ذخیره شد: Music/Nava"
                    exportDone.value = true
                    setResult(RESULT_OK)
                } else {
                    statusMessage.value = "فایل ساخته شد اما در کتابخانه ثبت نشد."
                    exportDone.value = true
                }
            } else {
                statusMessage.value = "ویرایش انجام نشد: ${result.exceptionOrNull()?.message ?: "خطای ناشناخته"}"
            }
            exporting.value = false
            progress.value = 0f
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun publish(tempFile: File, format: OutputFormat): Uri? {
        val displayName = buildFileName(format)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Nava")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = contentResolver.insert(collection, values) ?: return null
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    tempFile.inputStream().use { it.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            }.onFailure {
                runCatching { contentResolver.delete(uri, null, null) }
                return null
            }
            runCatching { tempFile.delete() }
            return uri
        }

        return runCatching {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "Nava"
            )
            dir.mkdirs()
            val dest = File(dir, displayName)
            tempFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(
                this,
                arrayOf(dest.absolutePath),
                arrayOf(format.mimeType),
                null
            )
            tempFile.delete()
            Uri.fromFile(dest)
        }.getOrNull()
    }

    private fun buildFileName(format: OutputFormat): String {
        val safe = trackTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(50)
        val base = safe.ifBlank { "nava" }
        val tag = if (format.lossless) "" else ""
        return "$base-edited$tag-${System.currentTimeMillis() / 1000}.${format.extension}"
    }

    companion object {
        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_DURATION = "extra_duration"

        fun intent(context: Context, track: AudioTrack): Intent =
            Intent(context, EditorActivity::class.java).apply {
                putExtra(EXTRA_URI, track.uri.toString())
                putExtra(EXTRA_TITLE, track.title)
                putExtra(EXTRA_DURATION, track.durationMs)
            }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorScreen(
    initialFormat: OutputFormat,
    initialBitrate: Int,
    title: String,
    durationMs: Long,
    exo: ExoPlayer,
    exporting: Boolean,
    progress: Float,
    statusMessage: String?,
    exportDone: Boolean,
    onBack: () -> Unit,
    onPreviewRange: (Long) -> Unit,
    onExport: (EditConfig) -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(durationMs) }
    var range by remember { mutableStateOf(0f..1f) }
    var rangeReady by remember { mutableStateOf(false) }
    var fadeInSec by remember { mutableFloatStateOf(0f) }
    var fadeOutSec by remember { mutableFloatStateOf(0f) }
    var gainDb by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var format by remember { mutableStateOf(initialFormat) }
    var bitrate by remember { mutableIntStateOf(initialBitrate) }

    LaunchedEffect(Unit) {
        while (true) {
            isPlaying = exo.isPlaying
            position = exo.currentPosition.coerceAtLeast(0L)
            val realDuration = exo.duration
            if (realDuration > 0) {
                duration = realDuration
                if (!rangeReady) {
                    range = 0f..realDuration.toFloat()
                    rangeReady = true
                }
            }
            if (rangeReady && exo.isPlaying && range.endInclusive < duration - 500f &&
                position >= range.endInclusive.toLong()
            ) {
                exo.pause()
            }
            delay(250)
        }
    }

    val startMs = range.start.toLong()
    val endMs = range.endInclusive.toLong()
    val outputDuration = ((endMs - startMs).coerceAtLeast(0L) / speed).toLong()
    val estimatedBytes = estimateBytes(outputDuration, format, bitrate, 44100, 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "بازگشت")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ویرایش آهنگ",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {

        Spacer(Modifier.height(8.dp))

        EditorCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(NavaColors.VioletDeep.copy(alpha = 0.16f))
                        .clickable {
                            if (exo.isPlaying) exo.pause() else exo.play()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("پیش‌نمایش", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${formatDuration(position)} از ${formatDuration(duration)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { onPreviewRange(startMs) }) {
                    Text("از شروع برش")
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        EditorCard {
            Text("برش", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "بازه‌ای که می‌خواهی نگه داری را انتخاب کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                RangeSlider(
                    value = range,
                    onValueChange = { range = it },
                    valueRange = 0f..(duration.coerceAtLeast(1L)).toFloat()
                )
            }
            Row {
                Text(
                    text = "شروع: ${formatDuration(startMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "پایان: ${formatDuration(endMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        EditorCard {
            Text("فید ورود و خروج", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            LabeledSlider(
                label = "فید ورود",
                valueText = "${fadeInSec.toInt()} ثانیه",
                value = fadeInSec,
                range = 0f..5f,
                onChange = { fadeInSec = it }
            )
            LabeledSlider(
                label = "فید خروج",
                valueText = "${fadeOutSec.toInt()} ثانیه",
                value = fadeOutSec,
                range = 0f..5f,
                onChange = { fadeOutSec = it }
            )
        }

        Spacer(Modifier.height(12.dp))

        EditorCard {
            Text("بلندی صدا", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            LabeledSlider(
                label = "گین",
                valueText = "${gainDb.toInt()} dB",
                value = gainDb,
                range = -12f..12f,
                onChange = { gainDb = it }
            )
        }

        Spacer(Modifier.height(12.dp))

        EditorCard {
            Text(
                text = "فرمت خروجی",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "MP3 برای اشتراک‌گذاری سریع، M4A کوچک‌تر و با کیفیت خوب، WAV بدون افت کیفیت.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutputFormat.entries.forEach { option ->
                    FilterChip(
                        selected = format == option,
                        onClick = { format = option },
                        label = { Text(option.label, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "کیفیت (بیت‌ریت)",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(6.dp))
            if (format.lossless) {
                Text(
                    text = "WAV فشرده نمی‌شود و بیت‌ریت ندارد؛ بهترین کیفیت را دارد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 3
                ) {
                    SupportedBitrates.forEach { option ->
                        FilterChip(
                            selected = bitrate == option,
                            onClick = { bitrate = option },
                            label = {
                                Text(
                                    text = when (option) {
                                        128 -> "۱۲۸ kbps"
                                        192 -> "۱۹۲ kbps"
                                        else -> "۳۲۰ kbps"
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when (bitrate) {
                        128 -> "۱۲۸ کیلوبیت: حجم کم، مناسب ارسال در پیام‌رسان."
                        192 -> "۱۹۲ کیلوبیت: تعادل خوب بین حجم و کیفیت."
                        else -> "۳۲۰ کیلوبیت: بالاترین کیفیت MP3، حجم بیشتر."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (format == OutputFormat.MP3) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "تبدیل به MP3 روی خود گوشی انجام می‌شود و کمی زمان می‌برد؛ تا پایان، برنامه را باز نگه دار.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        EditorCard {
            Text("سرعت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "سرعت بیشتر، زیر و بم صدا را هم بالاتر می‌برد (مثل نوار کاست).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3
            ) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { option ->
                    FilterChip(
                        selected = speed == option,
                        onClick = { speed = option },
                        label = {
                            Text(
                                text = formatSpeedLabel(option),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "خروجی: ${formatDuration(outputDuration)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "حدود ${formatSize(estimatedBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        if (exporting) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "در حال ساخت فایل… ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Button(
                onClick = {
                    onExport(
                        EditConfig(
                            startMs = startMs,
                            endMs = endMs,
                            fadeInMs = (fadeInSec * 1000).toLong(),
                            fadeOutMs = (fadeOutSec * 1000).toLong(),
                            gainDb = gainDb,
                            speed = speed,
                            format = format,
                            bitrateKbps = bitrate
                        )
                    )
                },
                enabled = endMs - startMs > 500L,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (format.lossless) {
                        "ساختن فایل ${format.label}"
                    } else {
                        "ساختن فایل ${format.label} · $bitrate kbps"
                    },
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        if (statusMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (exportDone) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
        }
        if (exportDone) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "فایل اصلی دست‌نخورده می‌ماند. نسخهٔ جدید در کتابخانه هم دیده می‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }
        }
    }
}

@Composable
private fun EditorCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(76.dp)
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Slider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp)
        )
    }
}

/** Persian label for a playback speed chip. */
private fun formatSpeedLabel(speed: Float): String = when (speed) {
    0.5f -> "۰٫۵×"
    0.75f -> "۰٫۷۵×"
    1f -> "عادی"
    1.25f -> "۱٫۲۵×"
    1.5f -> "۱٫۵×"
    2f -> "۲×"
    else -> "${speed}×"
}
