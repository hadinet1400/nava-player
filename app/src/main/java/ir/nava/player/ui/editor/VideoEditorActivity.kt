package ir.nava.player.ui.editor

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import ir.nava.player.audio.AudioEditor
import ir.nava.player.audio.EditConfig
import ir.nava.player.audio.OutputFormat
import ir.nava.player.data.LibraryStore
import ir.nava.player.playback.NavaRenderersFactory
import ir.nava.player.ui.theme.NavaTheme
import ir.nava.player.util.formatDuration
import ir.nava.player.video.TextPosition
import ir.nava.player.video.VideoEditConfig
import ir.nava.player.video.VideoEditor
import ir.nava.player.video.VideoFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The video editor. Every change is previewed live in the player and the
 * final file is rendered on the phone, saved to Movies/Nava and never
 * uploaded anywhere.
 */
class VideoEditorActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var sourceUri: Uri
    private var sourceTitle: String = "ویدیو"
    private var durationHint: Long = 0L
    private var exportJob: Job? = null

    private val exporting = mutableStateOf(false)
    private val progress = mutableStateOf(0f)
    private val status = mutableStateOf<String?>(null)
    private val doneUri = mutableStateOf<Uri?>(null)
    private val doneIsAudio = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val uriString = intent.getStringExtra(EXTRA_URI) ?: run {
            finish()
            return
        }
        sourceUri = Uri.parse(uriString)
        sourceTitle = intent.getStringExtra(EXTRA_TITLE) ?: "ویدیو"
        durationHint = intent.getLongExtra(EXTRA_DURATION, 0L)

        player = ExoPlayer.Builder(this)
            .setRenderersFactory(NavaRenderersFactory(this))
            .build()
        player.setMediaItem(MediaItem.fromUri(sourceUri))
        player.prepare()

        val store = LibraryStore(this)
        setContent {
            NavaTheme(themeMode = store.themeMode, accentId = store.accentId) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    VideoEditorScreen(
                        activity = this,
                        player = player,
                        title = sourceTitle,
                        durationHint = durationHint,
                        exporting = exporting.value,
                        progress = progress.value,
                        status = status.value,
                        doneUri = doneUri.value,
                        doneIsAudio = doneIsAudio.value,
                        onBack = { finish() },
                        onExport = { config -> startExport(config) },
                        onCancelExport = { exportJob?.cancel() },
                        onDismissDone = { doneUri.value = null }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        exportJob?.cancel()
        player.release()
        super.onDestroy()
    }

    /* ---------------- export ---------------- */

    private fun startExport(config: VideoEditConfig) {
        if (exporting.value) return
        exporting.value = true
        progress.value = 0f
        status.value = null
        doneUri.value = null
        runCatching { player.pause() }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        exportJob = lifecycleScope.launch {
            val stamp = System.currentTimeMillis()
            val temp = File(cacheDir, "nava_edit_$stamp.mp4")
            val result = VideoEditor.export(this@VideoEditorActivity, sourceUri, temp, config) { p ->
                progress.value = p
            }

            if (result.isFailure) {
                status.value = result.exceptionOrNull()?.message ?: "ویرایش انجام نشد"
                exporting.value = false
                progress.value = 0f
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                return@launch
            }

            var finalFile = temp
            var mime = if (config.audioOnly) "audio/mp4" else "video/mp4"
            var extension = if (config.audioOnly) "m4a" else "mp4"

            if (config.audioOnly && config.audioMp3) {
                val mp3 = File(cacheDir, "nava_edit_$stamp.mp3")
                val converted = withContext(Dispatchers.IO) {
                    AudioEditor.export(
                        this@VideoEditorActivity,
                        Uri.fromFile(temp),
                        mp3,
                        EditConfig(
                            startMs = 0L,
                            endMs = 24L * 60 * 60 * 1000,
                            format = OutputFormat.MP3,
                            bitrateKbps = 192
                        )
                    )
                }
                if (converted.isSuccess) {
                    runCatching { temp.delete() }
                    finalFile = mp3
                    mime = "audio/mpeg"
                    extension = "mp3"
                }
            }

            val saved = withContext(Dispatchers.IO) {
                publish(finalFile, mime, extension, config.audioOnly)
            }
            exporting.value = false
            progress.value = 0f
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            if (saved != null) {
                doneIsAudio.value = config.audioOnly
                doneUri.value = saved
                status.value = if (config.audioOnly) {
                    "صدا در پوشهٔ Music/Nava ذخیره شد"
                } else {
                    "ویدیو در پوشهٔ Movies/Nava ذخیره شد"
                }
                setResult(RESULT_OK)
            } else {
                status.value = "فایل ساخته شد اما در گالری ثبت نشد."
            }
        }
    }

    private fun publish(temp: File, mime: String, extension: String, audio: Boolean): Uri? {
        val displayName = buildFileName(extension)
        val directory = if (audio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$directory/Nava")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = if (audio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val uri = contentResolver.insert(collection, values) ?: return null
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    temp.inputStream().use { it.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            }.onFailure {
                runCatching { contentResolver.delete(uri, null, null) }
                return null
            }
            runCatching { temp.delete() }
            return uri
        }

        return runCatching {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(directory),
                "Nava"
            )
            dir.mkdirs()
            val dest = File(dir, displayName)
            temp.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(
                this,
                arrayOf(dest.absolutePath),
                arrayOf(mime),
                null
            )
            temp.delete()
            Uri.fromFile(dest)
        }.getOrNull()
    }

    private fun buildFileName(extension: String): String {
        val safe = sourceTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(50)
        val base = safe.ifBlank { "nava" }
        return "$base-edited-${System.currentTimeMillis() / 1000}.$extension"
    }

    /** Opens the finished file in the built-in player (or a music app for audio). */
    fun playResult(uri: Uri, audio: Boolean) {
        val intent = if (audio) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "audio/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            ir.nava.player.ui.video.VideoPlayerActivity.intentForUri(this, uri, sourceTitle)
        }
        runCatching { startActivity(intent) }
    }

    fun shareResult(uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(intent, "هم‌رسانی ویدیو"))
        }
    }

    companion object {
        const val EXTRA_URI = "video_uri"
        const val EXTRA_TITLE = "video_title"
        const val EXTRA_DURATION = "video_duration"

        fun intent(context: Context, uri: Uri, title: String, durationMs: Long): Intent =
            Intent(context, VideoEditorActivity::class.java).apply {
                putExtra(EXTRA_URI, uri.toString())
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_DURATION, durationMs)
            }
    }
}

/* ======================== screen ======================== */

private enum class Tool(val label: String, val icon: ImageVector) {
    SPEED("سرعت", Icons.Filled.Speed),
    SIZE("اندازه", Icons.Filled.Movie),
    ASPECT("نسبت", Icons.Filled.AspectRatio),
    ROTATE("چرخش", Icons.Filled.RotateRight),
    FILTER("فیلتر", Icons.Filled.Tune),
    CAPTION("متن", Icons.Filled.TextFields),
    AUDIO("صدا", Icons.Filled.VolumeUp),
    APPEND("چسباندن", Icons.Filled.Merge)
}

private val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private val sizeOptions = listOf(
    null to "اصلی",
    1080 to "1080p",
    720 to "720p",
    480 to "480p"
)
private val aspectOptions = listOf(
    null to "اصلی",
    16f / 9f to "16:9",
    9f / 16f to "9:16",
    1f to "1:1",
    4f / 3f to "4:3"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoEditorScreen(
    activity: VideoEditorActivity,
    player: ExoPlayer,
    title: String,
    durationHint: Long,
    exporting: Boolean,
    progress: Float,
    status: String?,
    doneUri: Uri?,
    doneIsAudio: Boolean,
    onBack: () -> Unit,
    onExport: (VideoEditConfig) -> Unit,
    onCancelExport: () -> Unit,
    onDismissDone: () -> Unit
) {
    val context = LocalContext.current

    var duration by remember { mutableLongStateOf(if (durationHint > 0) durationHint else 1L) }
    var startFraction by remember { mutableFloatStateOf(0f) }
    var endFraction by remember { mutableFloatStateOf(1f) }

    var speed by remember { mutableFloatStateOf(1f) }
    var targetHeight by remember { mutableStateOf<Int?>(null) }
    var aspectRatio by remember { mutableStateOf<Float?>(null) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var flip by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(VideoFilter.NONE) }
    var caption by remember { mutableStateOf("") }
    var captionPosition by remember { mutableStateOf(TextPosition.BOTTOM) }
    var captionScale by remember { mutableFloatStateOf(1.6f) }
    var captionColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var mute by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(1f) }
    var audioOnly by remember { mutableStateOf(false) }
    var audioMp3 by remember { mutableStateOf(false) }
    var appendUri by remember { mutableStateOf<Uri?>(null) }
    var appendTitle by remember { mutableStateOf("") }

    var activeTool by remember { mutableStateOf<Tool?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }

    val startMs = (duration * startFraction).toLong()
    val endMs = (duration * endFraction).toLong().coerceAtLeast(startMs + 300L)

    val config = VideoEditConfig(
        startMs = startMs,
        endMs = endMs,
        speed = speed,
        rotationDegrees = rotation,
        flipHorizontal = flip,
        aspectRatio = aspectRatio,
        targetHeight = targetHeight,
        filter = filter,
        mute = mute,
        volume = volume,
        caption = caption.ifBlank { null },
        captionPosition = captionPosition,
        captionScale = captionScale,
        captionColor = captionColor,
        audioOnly = audioOnly,
        audioMp3 = audioMp3,
        appendUri = appendUri
    )

    val appendPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            appendUri = uri
            appendTitle = queryName(context, uri)
        }
    }

    BackHandler {
        if (!exporting) onBack()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && player.duration > 0) {
                    duration = player.duration
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // Keep the preview inside the trimmed range and refresh the clock.
    LaunchedEffect(player, isPlaying, startMs, endMs) {
        while (true) {
            if (player.isPlaying) {
                if (player.currentPosition >= endMs) player.seekTo(startMs)
            }
            position = player.currentPosition
            delay(150)
        }
    }

    // Live preview of rotation, colour and caption while the user tweaks them.
    LaunchedEffect(rotation, flip, filter, caption, captionPosition, captionScale, captionColor) {
        runCatching {
            player.setVideoEffects(VideoEditor.previewEffects(config))
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            /* ---- top bar ---- */
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, enabled = !exporting) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "بازگشت",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ویرایش ویدیو",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            /* ---- preview ---- */
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            surfaceType = PlayerView.SURFACE_TYPE_TEXTURE_VIEW
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(AndroidColor.BLACK)
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable {
                            if (player.isPlaying) {
                                player.pause()
                            } else {
                                if (player.currentPosition !in startMs..endMs) {
                                    player.seekTo(startMs)
                                }
                                player.play()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "توقف" else "پخش",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = "${formatDuration(position)} / ${formatDuration(endMs - startMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            /* ---- trim ---- */
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "برش",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${formatDuration(startMs)} تا ${formatDuration(endMs)} · " +
                            formatDuration(endMs - startMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                RangeSlider(
                    value = startFraction..endFraction,
                    onValueChange = { range ->
                        startFraction = range.start.coerceIn(0f, range.endInclusive)
                        endFraction = range.endInclusive.coerceIn(startFraction, 1f)
                        if (!player.isPlaying) {
                            player.seekTo((duration * startFraction).toLong())
                        }
                    },
                    valueRange = 0f..1f
                )
            }

            /* ---- tools ---- */
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(Tool.entries) { tool ->
                    val selected = activeTool == tool
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable {
                                activeTool = if (selected) null else tool
                            }
                            .padding(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            /* ---- tool panel ---- */
            AnimatedVisibility(
                visible = activeTool != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (activeTool) {
                        Tool.SPEED -> {
                            PanelTitle("سرعت پخش")
                            ChipRow(
                                options = speedOptions.map { it to "${it}×" },
                                selected = speed,
                                onSelect = { speed = it }
                            )
                            Hint("سرعت صدا و تصویر با هم تغییر می‌کند تا هماهنگ بمانند.")
                        }

                        Tool.SIZE -> {
                            PanelTitle("اندازهٔ خروجی")
                            ChipRow(
                                options = sizeOptions,
                                selected = targetHeight,
                                onSelect = { targetHeight = it }
                            )
                            Hint("«اصلی» یعنی همان کیفیت فایل ورودی.")
                        }

                        Tool.ASPECT -> {
                            PanelTitle("نسبت تصویر")
                            ChipRow(
                                options = aspectOptions,
                                selected = aspectRatio,
                                onSelect = { aspectRatio = it }
                            )
                            Hint("برای استوری و ریلز، ۹:۱۶ انتخاب کن. تصویر برش می‌خورد، کشیده نمی‌شود.")
                        }

                        Tool.ROTATE -> {
                            PanelTitle("چرخش")
                            ChipRow(
                                options = listOf(0f to "۰°", 90f to "۹۰°", 180f to "۱۸۰°", 270f to "۲۷۰°"),
                                selected = rotation,
                                onSelect = { rotation = it }
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { flip = !flip }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "آینه‌ای کردن افقی",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(checked = flip, onCheckedChange = { flip = it })
                            }
                        }

                        Tool.FILTER -> {
                            PanelTitle("فیلتر رنگ")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VideoFilter.entries.forEach { item ->
                                    FilterChip(
                                        selected = filter == item,
                                        onClick = { filter = item },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }

                        Tool.CAPTION -> {
                            PanelTitle("نوشته روی ویدیو")
                            OutlinedTextField(
                                value = caption,
                                onValueChange = { caption = it.take(120) },
                                placeholder = { Text("مثلاً: نوا پلیر") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            PanelSubtitle("جای متن")
                            ChipRow(
                                options = TextPosition.entries.map { it to it.label },
                                selected = captionPosition,
                                onSelect = { captionPosition = it }
                            )
                            Spacer(Modifier.height(4.dp))
                            PanelSubtitle("اندازه: ${(captionScale * 10).toInt()}")
                            Slider(
                                value = captionScale,
                                onValueChange = { captionScale = it },
                                valueRange = 0.6f..4f
                            )
                            PanelSubtitle("رنگ")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                VideoEditor.captionColors.forEach { (label, color) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                                .border(
                                                    width = if (captionColor == color) 3.dp else 1.dp,
                                                    color = if (captionColor == color) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outline
                                                    },
                                                    shape = CircleShape
                                                )
                                                .clickable { captionColor = color }
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Tool.AUDIO -> {
                            PanelTitle("صدا")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "قطع کردن صدای ویدیو",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(checked = mute, onCheckedChange = { mute = it })
                            }
                            Spacer(Modifier.height(4.dp))
                            PanelSubtitle("بلندی صدا: ${(volume * 100).toInt()}٪")
                            Slider(
                                value = volume,
                                onValueChange = { volume = it },
                                valueRange = 0f..2f,
                                enabled = !mute
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "فقط صدا را استخراج کن",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = audioOnly,
                                    onCheckedChange = { audioOnly = it }
                                )
                            }
                            if (audioOnly) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "خروجی MP3",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = audioMp3,
                                        onCheckedChange = { audioMp3 = it }
                                    )
                                }
                            }
                        }

                        Tool.APPEND -> {
                            PanelTitle("چسباندن ویدیوی دوم")
                            Text(
                                text = if (appendUri == null) {
                                    "ویدیوی دیگری انتخاب کن تا بعد از این ویدیو پخش شود."
                                } else {
                                    "بعد از این ویدیو: $appendTitle"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { appendPicker.launch(arrayOf("video/*")) }) {
                                    Text(if (appendUri == null) "انتخاب ویدیو" else "تغییر")
                                }
                                if (appendUri != null) {
                                    TextButton(onClick = {
                                        appendUri = null
                                        appendTitle = ""
                                    }) { Text("حذف") }
                                }
                            }
                        }

                        null -> Unit
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (status != null && !exporting) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Button(
                    onClick = { onExport(config) },
                    enabled = !exporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = if (audioOnly) "ساخت فایل صوتی" else "ذخیرهٔ ویدیوی ویرایش‌شده",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "خروجی در پوشهٔ ${if (audioOnly) "Music" else "Movies"}/Nava ذخیره می‌شود و فایل اصلی دست‌نخورده می‌ماند.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        /* ---- export overlay ---- */
        if (exporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(progress = { progress })
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "در حال ساخت ویدیو… ${(progress * 100).toInt()}٪",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "گوشی را روشن نگه دار؛ ساخت ویدیو ممکن است چند دقیقه طول بکشد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onCancelExport) { Text("لغو") }
                }
            }
        }
    }

    if (doneUri != null) {
        AlertDialog(
            onDismissRequest = onDismissDone,
            title = { Text("آماده شد") },
            text = {
                Text(
                    if (doneIsAudio) "فایل صوتی ساخته و در پوشهٔ Music/Nava ذخیره شد."
                    else "ویدیوی ویرایش‌شده در پوشهٔ Movies/Nava ذخیره شد."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    activity.playResult(doneUri, doneIsAudio)
                    onDismissDone()
                }) { Text("پخش") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        activity.shareResult(
                            doneUri,
                            if (doneIsAudio) "audio/*" else "video/*"
                        )
                    }) { Text("هم‌رسانی") }
                    TextButton(onClick = onDismissDone) { Text("بستن") }
                }
            }
        )
    }
}

/* ======================== small pieces ======================== */

@Composable
private fun PanelTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PanelSubtitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Hint(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) }
            )
        }
    }
}

private fun queryName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val index = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && c.moveToFirst()) c.getString(index) else null
        }
    }.getOrNull()?.substringBeforeLast('.') ?: "ویدیوی دوم"
}
