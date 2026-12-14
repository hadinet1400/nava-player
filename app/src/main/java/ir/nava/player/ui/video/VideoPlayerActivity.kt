package ir.nava.player.ui.video

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import ir.nava.player.data.OnlineSubtitles
import ir.nava.player.ai.AiTranslator
import android.app.PictureInPictureParams
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Rational
import android.util.TypedValue
import android.view.PixelCopy
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import ir.nava.player.data.LibraryStore
import ir.nava.player.data.VideoItem
import ir.nava.player.security.AppLock
import ir.nava.player.ui.theme.NavaTheme
import ir.nava.player.util.formatDuration
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

class VideoPlayerActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private lateinit var store: LibraryStore
    private var videoId: Long = -1L
    private var mediaUri: Uri = Uri.EMPTY
    private var mediaTitle: String = ""
    private val inPip = mutableStateOf(false)

    // External subtitle state, read by the Compose UI.
    internal val subtitleUri = mutableStateOf<Uri?>(null)
    internal val subtitleCharset = mutableStateOf("UTF-8")
    internal val subtitleShift = mutableStateOf(0L)
    internal val subtitleSize = mutableStateOf(18f)
    internal val subtitleColor = mutableStateOf(AndroidColor.WHITE)
    internal val subtitleOn = mutableStateOf(false)

    // Playback extras.
    internal val nightMode = mutableStateOf(false)
    internal val boostDb = mutableStateOf(0)
    internal val backgroundPlay = mutableStateOf(true)

    private var enhancer: LoudnessEnhancer? = null
    private val workScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Progress text shown next to the AI / online subtitle buttons. */
    internal val subtitleBusy = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val uriString = intent.getStringExtra(EXTRA_URI) ?: run {
            finish()
            return
        }
        mediaUri = Uri.parse(uriString)
        mediaTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        videoId = intent.getLongExtra(EXTRA_ID, -1L)
        store = LibraryStore(this)

        nightMode.value = store.nightMode
        boostDb.value = store.videoBoostDb
        backgroundPlay.value = store.backgroundPlayback

        player = ExoPlayer.Builder(this)
            .setRenderersFactory(ir.nava.player.playback.NavaRenderersFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()

        // Loudness boost follows whatever audio session ExoPlayer opens.
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int
            ) {
                attachEnhancer(audioSessionId)
            }
        })

        playerView = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(AndroidColor.BLACK)
            keepScreenOn = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            subtitleView?.setStyle(captionStyle(subtitleColor.value))
            subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_DIP, subtitleSize.value)
        }
        playerView.player = player

        // Restore the subtitle the user picked last time for this video.
        if (videoId > 0) {
            store.subtitleFor(videoId)?.let { saved ->
                subtitleUri.value = Uri.parse(saved)
                subtitleCharset.value = store.subtitleCharsetFor(videoId)
                subtitleOn.value = true
            }
        }

        buildMediaItem()
        if (videoId > 0) {
            val saved = store.positionFor(videoId)
            if (saved > 3_000L) player.seekTo(saved)
            store.lastVideoId = videoId
        }
        player.prepare()
        player.playWhenReady = true

        hideSystemBars()
        applyNightMode(nightMode.value)

        setContent {
            NavaTheme(
                themeMode = store.themeMode,
                accentId = store.accentId
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    VideoPlayerScreen(
                        activity = this,
                        player = player,
                        playerView = playerView,
                        title = mediaTitle,
                        inPip = inPip.value,
                        onBack = { finish() },
                        onSavePosition = { position ->
                            if (videoId > 0) store.savePosition(videoId, position)
                        },
                        onTogglePip = { enterPip() }
                    )
                }
            }
        }

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) updatePipParams()
            }
        })
    }

    /* ---------------- media + subtitles ---------------- */

    private fun buildMediaItem() {
        val builder = MediaItem.Builder()
            .setUri(mediaUri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(mediaTitle).build())

        val external = currentSubtitleFile()
        if (external != null) {
            builder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(external))
                        .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                        .setLanguage("fa")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                )
            )
        }
        player.setMediaItem(builder.build())
    }

    /** Re-encodes the picked subtitle with the current charset and delay. */
    private fun currentSubtitleFile(): File? {
        val uri = subtitleUri.value ?: return null
        return SubtitleTools.prepare(this, uri, subtitleCharset.value, subtitleShift.value)
    }

    /** Opens the video editor on the file being played. */
    internal fun openEditor() {
        val position = runCatching { player.currentPosition }.getOrDefault(0L)
        if (position > 0) {
            if (videoId > 0) store.savePosition(videoId, position)
        }
        runCatching {
            startActivity(
                ir.nava.player.ui.editor.VideoEditorActivity.intent(
                    context = this,
                    uri = mediaUri,
                    title = mediaTitle,
                    durationMs = runCatching { player.duration }.getOrDefault(0L)
                )
            )
        }
    }

    /** Turns a decoder error into one short sentence a person can act on. */
    internal fun friendlyPlaybackError(error: androidx.media3.common.PlaybackException): String {
        return when (error.errorCode) {
            androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                "این فرمت روی گوشی رمزگشا ندارد؛ نه سخت‌افزار و نه FFmpeg نتوانستند آن را بخوانند."

            androidx.media3.common.PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                "رمزگشای این فایل باز نشد. ممکن است فایل خراب یا رمزگذاری‌شده باشد."

            androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            androidx.media3.common.PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "فایل پیدا نشد یا اجازهٔ خواندنش را نداریم."

            else -> "پخش این فایل با موتور داخلی ممکن نشد."
        }
    }

    /** Hands the file to whatever video player the user has installed. */
    internal fun openWithAnotherPlayer() {
        val mime = runCatching { contentResolver.getType(mediaUri) }.getOrNull()
            ?: "video/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(mediaUri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "باز کردن با")
        runCatching { startActivity(chooser) }
            .onFailure {
                Toast.makeText(this, "برنامهٔ دیگری برای پخش ویدیو نصب نیست", Toast.LENGTH_LONG)
                    .show()
            }
    }

    /** Reloads the media item so a new or shifted subtitle takes effect. */    fun applySubtitle() {
        val position = player.currentPosition
        val wasPlaying = player.isPlaying
        buildMediaItem()
        player.seekTo(position)
        player.prepare()
        if (wasPlaying) player.play()
        subtitleOn.value = subtitleUri.value != null
    }

    fun setSubtitle(uri: Uri) {
        val file = SubtitleTools.prepare(this, uri, subtitleCharset.value, subtitleShift.value)
        if (file == null) {
            Toast.makeText(this, "این فایل زیرنویس خوانده نشد", Toast.LENGTH_SHORT).show()
            return
        }
        subtitleUri.value = uri
        subtitleOn.value = true
        if (videoId > 0) {
            store.setSubtitleFor(videoId, uri.toString())
            store.setSubtitleCharsetFor(videoId, subtitleCharset.value)
        }
        applySubtitle()
        Toast.makeText(this, "زیرنویس اضافه شد", Toast.LENGTH_SHORT).show()
    }

    fun clearSubtitle() {
        subtitleUri.value = null
        subtitleOn.value = false
        subtitleShift.value = 0L
        if (videoId > 0) store.setSubtitleFor(videoId, null)
        applySubtitle()
    }

    /** Translates the loaded subtitle with the user's AI key and reloads it. */
    fun translateSubtitleWithAi() {
        val source = subtitleUri.value ?: run {
            Toast.makeText(this, "اول یک فایل زیرنویس اضافه کن", Toast.LENGTH_SHORT).show()
            return
        }
        if (!AiTranslator.isConfigured(this)) {
            Toast.makeText(
                this,
                "کلید هوش مصنوعی را در تنظیمات ← هوش مصنوعی بگذار",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        if (subtitleBusy.value != null) return
        subtitleBusy.value = "در حال ترجمه…"
        workScope.launch {
            val target = store.aiTargetLanguage
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val text = SubtitleTools.readText(this@VideoPlayerActivity, source, subtitleCharset.value)
                        ?: error("فایل زیرنویس خوانده نشد")
                    val translated = AiTranslator.translateSrt(this@VideoPlayerActivity, text, target)
                    val dir = File(cacheDir, "subtitles").apply { mkdirs() }
                    val file = File(dir, "ai_${System.currentTimeMillis()}.srt")
                    file.writeText(translated, Charsets.UTF_8)
                    file
                }
            }
            subtitleBusy.value = null
            result.onSuccess { file ->
                subtitleShift.value = 0L
                subtitleUri.value = Uri.fromFile(file)
                subtitleOn.value = true
                if (videoId > 0) store.setSubtitleFor(videoId, subtitleUri.value.toString())
                applySubtitle()
                Toast.makeText(this@VideoPlayerActivity, "زیرنویس ترجمه شد", Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                Toast.makeText(
                    this@VideoPlayerActivity,
                    error.message ?: "ترجمه ناموفق بود",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /** Searches SubSource/SubDL for this video and loads the chosen file. */
    fun searchOnlineSubtitles(
        query: String,
        onResults: (List<OnlineSubtitles.Result>) -> Unit
    ) {
        if (subtitleBusy.value != null) return
        subtitleBusy.value = "در حال جست‌وجو…"
        workScope.launch {
            val results = runCatching {
                OnlineSubtitles.search(this@VideoPlayerActivity, query, store.onlineSubLanguage)
            }.getOrDefault(emptyList())
            subtitleBusy.value = null
            if (results.isEmpty()) {
                Toast.makeText(
                    this@VideoPlayerActivity,
                    "زیرنویسی پیدا نشد یا کلید سرویس تنظیم نشده",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                onResults(results)
            }
        }
    }

    fun loadOnlineSubtitle(result: OnlineSubtitles.Result) {
        if (subtitleBusy.value != null) return
        subtitleBusy.value = "در حال دانلود…"
        workScope.launch {
            val file = runCatching {
                OnlineSubtitles.download(this@VideoPlayerActivity, result)
            }.getOrNull()
            subtitleBusy.value = null
            if (file == null) {
                Toast.makeText(this@VideoPlayerActivity, "دانلود زیرنویس ناموفق بود", Toast.LENGTH_SHORT).show()
            } else {
                setSubtitle(Uri.fromFile(file))
            }
        }
    }

    fun setSubtitleCharset(name: String) {
        subtitleCharset.value = name
        if (videoId > 0) store.setSubtitleCharsetFor(videoId, name)
        if (subtitleUri.value != null) applySubtitle()
    }

    fun setSubtitleShift(ms: Long) {
        subtitleShift.value = ms
        if (subtitleUri.value != null) applySubtitle()
    }

    fun setSubtitleSize(size: Float) {
        subtitleSize.value = size
        playerView.subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_DIP, size)
    }

    fun setSubtitleColor(color: Int) {
        subtitleColor.value = color
        playerView.subtitleView?.setStyle(captionStyle(color))
    }

    private fun captionStyle(color: Int) = CaptionStyleCompat(
        color,
        AndroidColor.TRANSPARENT,
        AndroidColor.TRANSPARENT,
        CaptionStyleCompat.EDGE_TYPE_OUTLINE,
        AndroidColor.BLACK,
        null
    )

    /* ---------------- audio boost + night mode ---------------- */

    private fun attachEnhancer(audioSessionId: Int) {
        enhancer?.release()
        enhancer = null
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        val db = boostDb.value
        if (db <= 0) return
        enhancer = runCatching {
            LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(db * 100)
                enabled = true
            }
        }.getOrNull()
    }

    fun setBoost(db: Int) {
        boostDb.value = db
        store.videoBoostDb = db
        val session = runCatching { player.audioSessionId }.getOrDefault(0)
        attachEnhancer(session)
    }

    fun setNightMode(enabled: Boolean) {
        nightMode.value = enabled
        store.nightMode = enabled
        applyNightMode(enabled)
    }

    private fun applyNightMode(enabled: Boolean) {
        val lp = window.attributes
        lp.screenBrightness = if (enabled) 0.35f else -1f
        window.attributes = lp
    }

    fun setBackgroundPlayback(enabled: Boolean) {
        backgroundPlay.value = enabled
        store.backgroundPlayback = enabled
    }

    /* ---------------- screenshot ---------------- */

    fun captureFrame() {
        val view = window.decorView
        if (view.width <= 0 || view.height <= 0) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, "این قابلیت روی این نسخهٔ اندروید نیست", Toast.LENGTH_SHORT).show()
            return
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(window, bitmap, { result ->
            if (result == PixelCopy.SUCCESS) {
                saveBitmap(bitmap)
            } else {
                Toast.makeText(this, "گرفتن عکس ناموفق بود", Toast.LENGTH_SHORT).show()
            }
        }, Handler(Looper.getMainLooper()))
    }

    private fun saveBitmap(bitmap: Bitmap) {
        val name = "nava_${System.currentTimeMillis()}.jpg"
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Nava")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val target = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
            ) ?: return@runCatching
            contentResolver.openOutputStream(target)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(target, values, null, null)
            }
            Toast.makeText(this, "عکس در گالری ذخیره شد", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "ذخیرهٔ عکس ناموفق بود", Toast.LENGTH_SHORT).show()
        }
    }

    /* ---------------- window / lifecycle ---------------- */

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val size = player.videoSize
        val ratio = if (size.width > 0 && size.height > 0) {
            Rational(size.width, size.height)
        } else {
            Rational(16, 9)
        }
        val builder = PictureInPictureParams.Builder().setAspectRatio(ratio)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(player.isPlaying)
        }
        runCatching { setPictureInPictureParams(builder.build()) }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val size = player.videoSize
        val ratio = if (size.width > 0 && size.height > 0) {
            Rational(size.width, size.height)
        } else {
            Rational(16, 9)
        }
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (player.isPlaying) enterPip()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip.value = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        if (!store.backgroundPlayback) player.pause()
        if (videoId > 0) store.savePosition(videoId, player.currentPosition)
    }

    override fun onDestroy() {
        workScope.coroutineContext.cancelChildren()
        enhancer?.release()
        enhancer = null
        playerView.player = null
        player.release()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_ID = "extra_id"

        fun intent(context: Context, video: VideoItem): Intent =
            Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_URI, video.uri.toString())
                putExtra(EXTRA_TITLE, video.title)
                putExtra(EXTRA_ID, video.id)
            }

        /** Opens a direct video link from the built-in browser. */
        fun intentForUrl(context: Context, url: String, title: String): Intent =
            Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_URI, url)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ID, -1L)
            }

        /** Plays any video URI, used after the editor saves a new file. */
        fun intentForUri(context: Context, uri: android.net.Uri, title: String): Intent =
            Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_URI, uri.toString())
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ID, -1L)
            }
    }
}

private data class TrackOption(
    val group: Tracks.Group,
    val index: Int,
    val label: String
)

private data class VideoFacts(
    val resolution: String,
    val videoCodec: String,
    val frameRate: String,
    val videoBitrate: String,
    val audioCodec: String,
    val audioDetails: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoPlayerScreen(
    activity: VideoPlayerActivity,
    player: ExoPlayer,
    playerView: PlayerView,
    title: String,
    inPip: Boolean,
    onBack: () -> Unit,
    onSavePosition: (Long) -> Unit,
    onTogglePip: () -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val lock = remember { AppLock(context) }

    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    val currentSpeed by rememberUpdatedState(speed)
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var showSettings by remember { mutableStateOf(false) }
    var showTracks by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }
    var onlineResults by remember { mutableStateOf<List<OnlineSubtitles.Result>>(emptyList()) }
    var showOnline by remember { mutableStateOf(false) }
    var unlockPin by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf<String?>(null) }

    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var playError by remember { mutableStateOf<String?>(null) }
    var textOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var audioOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleOff by remember { mutableStateOf(true) }
    var rotation by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var abStart by remember { mutableStateOf<Long?>(null) }
    var abEnd by remember { mutableStateOf<Long?>(null) }

    val subtitlePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            activity.setSubtitle(uri)
        }
    }

    fun cycleOrientation() {
        when (activity.requestedOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                feedbackText = "حالت عمودی"
            }
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                feedbackText = "چرخش خودکار"
            }
            else -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                feedbackText = "حالت افقی"
            }
        }
    }

    var dragPreview by remember { mutableStateOf<Long?>(null) }
    var gestureMode by remember { mutableIntStateOf(0) }
    var startVolume by remember { mutableIntStateOf(0) }
    var maxVolume by remember { mutableIntStateOf(15) }
    var startBrightness by remember { mutableFloatStateOf(-1f) }
    var brightnessLevel by remember { mutableFloatStateOf(0.5f) }

    fun refreshTracks(tracks: Tracks) {
        val text = ArrayList<TrackOption>()
        val audio = ArrayList<TrackOption>()
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    text.add(
                        TrackOption(
                            group, i,
                            format.label ?: format.language ?: "زیرنویس ${text.size + 1}"
                        )
                    )
                }
            } else if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    audio.add(
                        TrackOption(
                            group, i,
                            format.label ?: format.language ?: "صدا ${audio.size + 1}"
                        )
                    )
                }
            }
        }
        textOptions = text
        audioOptions = audio
        subtitleOff = text.isEmpty() || text.none { it.group.isTrackSelected(it.index) }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) controlsVisible = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracks(tracks)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Both the hardware and the FFmpeg decoder gave up on this
                // file. Say it in plain words and offer another player.
                playError = activity.friendlyPlaybackError(error)
            }
        }
        player.addListener(listener)
        refreshTracks(player.currentTracks)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            delay(300)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            if (player.isPlaying) onSavePosition(player.currentPosition)
            delay(5_000)
        }
    }

    LaunchedEffect(abStart, abEnd) {
        while (true) {
            val start = abStart
            val end = abEnd
            if (start != null && end != null && player.currentPosition >= end) {
                player.seekTo(start)
            }
            delay(200)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, locked) {
        if (controlsVisible && isPlaying && !locked) {
            delay(3_500)
            controlsVisible = false
        }
    }

    LaunchedEffect(feedbackText) {
        if (feedbackText != null) {
            delay(900)
            feedbackText = null
        }
    }

    // Subtitle appearance follows the settings chosen in the sheet.
    SideEffect {
        playerView.subtitleView?.setFixedTextSize(
            TypedValue.COMPLEX_UNIT_DIP, activity.subtitleSize.value
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { playerView },
            modifier = Modifier
                .fillMaxSize()
                .rotate(rotation.toFloat())
                .scale(zoom)
        )

        // Night mode: amber wash over the picture, like a blue-light filter.
        if (activity.nightMode.value) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33FF9E2C))
            )
        }

        if (!inPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(locked) {
                        if (locked) return@pointerInput
                        coroutineScope {
                            var boosting = false
                            detectTapGestures(
                                onPress = {
                                    val boostJob = launch {
                                        delay(420)
                                        boosting = true
                                        player.setPlaybackSpeed(2f)
                                    }
                                    tryAwaitRelease()
                                    boostJob.cancel()
                                    if (boosting) {
                                        boosting = false
                                        player.setPlaybackSpeed(currentSpeed)
                                    }
                                },
                                onTap = {
                                    controlsVisible = !controlsVisible
                                },
                                onDoubleTap = { offset ->
                                    when {
                                        offset.x < size.width / 3f -> {
                                            player.seekTo(
                                                (player.currentPosition - 10_000)
                                                    .coerceAtLeast(0L)
                                            )
                                            feedbackText = "−۱۰ ثانیه"
                                        }
                                        offset.x > size.width * 2f / 3f -> {
                                            player.seekTo(
                                                (player.currentPosition + 10_000)
                                                    .coerceAtMost(duration)
                                            )
                                            feedbackText = "+۱۰ ثانیه"
                                        }
                                        else -> {
                                            if (player.isPlaying) player.pause() else player.play()
                                        }
                                    }
                                }
                            )
                        }
                    }
                    .pointerInput(locked) {
                        if (locked) return@pointerInput
                        var totalX = 0f
                        var totalY = 0f
                        var startPos = 0L
                        var startX = 0f
                        var preview = 0L
                        detectDragGestures(
                            onDragStart = { offset ->
                                gestureMode = 0
                                totalX = 0f
                                totalY = 0f
                                startPos = player.currentPosition
                                startX = offset.x
                                startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    .coerceAtLeast(1)
                                startBrightness = activity.window.attributes.screenBrightness
                                brightnessLevel = if (startBrightness < 0f) 0.6f else startBrightness
                                preview = startPos
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalX += dragAmount.x
                                totalY += dragAmount.y
                                if (gestureMode == 0) {
                                    if (abs(totalX) > 24f || abs(totalY) > 24f) {
                                        gestureMode = when {
                                            abs(totalX) > abs(totalY) -> 1
                                            startX < size.width / 2f -> 2
                                            else -> 3
                                        }
                                    }
                                }
                                when (gestureMode) {
                                    1 -> {
                                        val delta = (totalX / size.width * 90_000).toLong()
                                        preview = (startPos + delta)
                                            .coerceIn(0L, duration.coerceAtLeast(0L))
                                        dragPreview = preview
                                    }
                                    2 -> {
                                        val next = (brightnessLevel - totalY / size.height * 1.2f)
                                            .coerceIn(0.05f, 1f)
                                        brightnessLevel = next
                                        val lp = activity.window.attributes
                                        lp.screenBrightness = next
                                        activity.window.attributes = lp
                                        feedbackText = "روشنایی ${(next * 100).roundToInt()}٪"
                                    }
                                    3 -> {
                                        val next = (startVolume -
                                            (totalY / size.height * maxVolume * 1.5f).roundToInt())
                                            .coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(
                                            AudioManager.STREAM_MUSIC, next, 0
                                        )
                                        feedbackText = "صدا ${(next * 100) / maxVolume}٪"
                                    }
                                }
                            },
                            onDragEnd = {
                                if (gestureMode == 1) player.seekTo(preview)
                                gestureMode = 0
                                dragPreview = null
                            },
                            onDragCancel = {
                                gestureMode = 0
                                dragPreview = null
                            }
                        )
                    }
            )

            dragPreview?.let { preview ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 90.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${formatDuration(preview)} / ${formatDuration(duration)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            if (buffering) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                )
            }

            AnimatedVisibility(
                visible = controlsVisible && !locked,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.65f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.75f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Filled.ArrowForward,
                                contentDescription = "بازگشت",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { cycleOrientation() }) {
                            Icon(
                                imageVector = Icons.Filled.ScreenRotation,
                                contentDescription = "چرخش صفحه",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            if (lock.hasPin) {
                                locked = true
                                controlsVisible = false
                                feedbackText = "قفل کودک فعال شد"
                            } else {
                                feedbackText = "اول در تنظیمات امنیت رمز بگذار"
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "قفل کودک",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = onTogglePip) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = "تصویر در تصویر",
                                tint = Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        IconButton(
                            onClick = {
                                player.seekTo(
                                    (player.currentPosition - 10_000).coerceAtLeast(0L)
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastRewind,
                                contentDescription = "۱۰ ثانیه عقب",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .clickable {
                                    if (player.isPlaying) player.pause() else player.play()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause
                                else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "توقف" else "پخش",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                player.seekTo(
                                    (player.currentPosition + 10_000).coerceAtMost(duration)
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = "۱۰ ثانیه جلو",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatDuration(seekPreview ?: position),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                            CompositionLocalProvider(
                                LocalLayoutDirection provides LayoutDirection.Ltr
                            ) {
                                Slider(
                                    value = (seekPreview ?: position).toFloat()
                                        .coerceIn(0f, duration.coerceAtLeast(1L).toFloat()),
                                    onValueChange = { seekPreview = it.toLong() },
                                    onValueChangeFinished = {
                                        seekPreview?.let { player.seekTo(it) }
                                        seekPreview = null
                                    },
                                    valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color(0xFFA78BFA),
                                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                            }
                            Text(
                                text = formatDuration(duration),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { showTracks = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Subtitles,
                                    contentDescription = "زیرنویس",
                                    tint = if (!subtitleOff || activity.subtitleOn.value) {
                                        Color(0xFFA78BFA)
                                    } else Color.White
                                )
                            }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "تنظیمات",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = {
                                val start = abStart
                                when {
                                    start == null -> {
                                        abStart = player.currentPosition
                                        abEnd = null
                                        feedbackText = "نقطه A ثبت شد"
                                    }
                                    abEnd == null -> {
                                        val end = player.currentPosition
                                        if (end > start + 1_000L) {
                                            abEnd = end
                                            feedbackText = "تکرار A-B فعال شد"
                                        } else {
                                            abStart = null
                                            feedbackText = "بازه خیلی کوتاه بود"
                                        }
                                    }
                                    else -> {
                                        abStart = null
                                        abEnd = null
                                        feedbackText = "تکرار A-B خاموش شد"
                                    }
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.Repeat,
                                    contentDescription = "تکرار A-B",
                                    tint = if (abStart != null) Color(0xFF2DD4BF) else Color.White
                                )
                            }
                            if (activity.nightMode.value) {
                                Icon(
                                    imageVector = Icons.Filled.NightsStay,
                                    contentDescription = "حالت شب",
                                    tint = Color(0xFFFFB74D),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = if (speed != 1f) "${speed}×" else "",
                                color = Color(0xFFA78BFA),
                                style = MaterialTheme.typography.labelMedium
                            )
                            IconButton(onClick = { showSettings = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Speed,
                                    contentDescription = "سرعت",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (locked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable {
                            unlockPin = ""
                            unlockError = null
                            showUnlock = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = "باز کردن قفل",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            feedbackText?.let { text ->
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = text,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }

    /* ---------------- sheets ---------------- */

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF1A1F2A)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = "تنظیمات پخش",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(14.dp))
                SheetLabel("سرعت")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)) { option ->
                        FilterChip(
                            selected = speed == option,
                            onClick = {
                                speed = option
                                player.setPlaybackSpeed(option)
                            },
                            label = { Text("${option}×") }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                SheetLabel("نسبت تصویر")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AspectRatioFrameLayout.RESIZE_MODE_FIT to "اصلی",
                        AspectRatioFrameLayout.RESIZE_MODE_FILL to "پر کردن",
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "برش"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = resizeMode == mode,
                            onClick = {
                                resizeMode = mode
                                playerView.resizeMode = mode
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                SheetLabel("بزرگ‌نمایی تصویر")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(1f, 1.25f, 1.5f, 2f)) { option ->
                        FilterChip(
                            selected = zoom == option,
                            onClick = { zoom = option },
                            label = { Text("${option}×") }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                SheetLabel("چرخش تصویر")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { option ->
                        FilterChip(
                            selected = rotation == option,
                            onClick = { rotation = option },
                            label = { Text("$option°") }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                SheetDivider()
                Spacer(Modifier.height(14.dp))
                SheetLabel("زیرنویس")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            subtitlePicker.launch(
                                arrayOf(
                                    "application/x-subrip",
                                    "text/plain",
                                    "text/vtt",
                                    "text/x-ssa",
                                    "*/*"
                                )
                            )
                        },
                        label = { Text("انتخاب فایل زیرنویس") }
                    )
                    if (activity.subtitleUri.value != null) {
                        FilterChip(
                            selected = false,
                            onClick = { activity.clearSubtitle() },
                            label = { Text("حذف") }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            activity.searchOnlineSubtitles(title) {
                                onlineResults = it
                                showOnline = true
                            }
                        },
                        label = { Text("زیرنویس آنلاین") }
                    )
                    if (activity.subtitleUri.value != null) {
                        FilterChip(
                            selected = false,
                            onClick = { activity.translateSubtitleWithAi() },
                            label = { Text("ترجمه با هوش مصنوعی") }
                        )
                    }
                }
                activity.subtitleBusy.value?.let { busy ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = busy,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA78BFA)
                    )
                }
                if (activity.subtitleUri.value != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "فایل انتخاب‌شده برای این ویدیو یادآوری می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                    Spacer(Modifier.height(10.dp))
                    SheetLabel("انکودینگ متن")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SubtitleTools.charsets) { (value, label) ->
                            FilterChip(
                                selected = activity.subtitleCharset.value == value,
                                onClick = { activity.setSubtitleCharset(value) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SheetLabel("تأخیر زیرنویس")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(-500L, -200L, -100L, 100L, 200L, 500L).forEach { delta ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val next = (activity.subtitleShift.value + delta)
                                        .coerceIn(-30_000L, 30_000L)
                                    activity.setSubtitleShift(next)
                                },
                                label = {
                                    Text(if (delta > 0) "+${delta / 100}" else "${delta / 100}")
                                }
                            )
                        }
                        Text(
                            text = "جاری: ${activity.subtitleShift.value / 100}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA78BFA)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SheetLabel("اندازهٔ زیرنویس")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(14f to "کوچک", 18f to "متوسط", 22f to "بزرگ", 26f to "خیلی بزرگ")
                            .forEach { (size, label) ->
                                FilterChip(
                                    selected = activity.subtitleSize.value == size,
                                    onClick = { activity.setSubtitleSize(size) },
                                    label = { Text(label) }
                                )
                            }
                    }
                    Spacer(Modifier.height(10.dp))
                    SheetLabel("رنگ زیرنویس")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AndroidColor.WHITE to "سفید",
                            AndroidColor.YELLOW to "زرد",
                            AndroidColor.parseColor("#2DD4BF") to "فیروزه‌ای"
                        ).forEach { (color, label) ->
                            FilterChip(
                                selected = activity.subtitleColor.value == color,
                                onClick = { activity.setSubtitleColor(color) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                SheetDivider()
                Spacer(Modifier.height(14.dp))
                SheetLabel("صدا")
                if (audioOptions.size <= 1) {
                    Text(
                        text = "این ویدیو یک ترک صدا دارد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                } else {
                    audioOptions.forEach { option ->
                        val selected = option.group.isTrackSelected(option.index)
                        TrackRowItem(
                            label = option.label,
                            selected = selected,
                            onClick = {
                                val params = player.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setOverrideForType(
                                        TrackSelectionOverride(
                                            option.group.mediaTrackGroup,
                                            option.index
                                        )
                                    )
                                player.trackSelectionParameters = params.build()
                                showSettings = false
                            }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                SheetLabel("تقویت صدا")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "خاموش", 3 to "+۳", 6 to "+۶", 10 to "+۱۰").forEach { (db, label) ->
                        FilterChip(
                            selected = activity.boostDb.value == db,
                            onClick = { activity.setBoost(db) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                SheetDivider()
                Spacer(Modifier.height(10.dp))
                ToggleRow(
                    icon = Icons.Filled.NightsStay,
                    title = "حالت شب",
                    subtitle = "نور کم و فیلتر نور آبی برای تماشا در تاریکی",
                    checked = activity.nightMode.value,
                    onCheckedChange = { activity.setNightMode(it) }
                )
                ToggleRow(
                    icon = Icons.Filled.MusicNote,
                    title = "پخش در پس‌زمینه",
                    subtitle = "اگر از برنامه بیرون بروی، صدا ادامه پیدا می‌کند",
                    checked = activity.backgroundPlay.value,
                    onCheckedChange = { activity.setBackgroundPlayback(it) }
                )

                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            showSettings = false
                            onTogglePip()
                        },
                        label = { Text("تصویر در تصویر") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            activity.captureFrame()
                            showSettings = false
                        },
                        label = { Text("عکس از فریم") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showInfo = true },
                        label = { Text("اطلاعات ویدیو") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            showSettings = false
                            activity.openEditor()
                        },
                        label = { Text("ویرایش ویدیو") }
                    )
                }

                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تکرار بازه A-B",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = when {
                                abStart == null -> "در پخش، دکمهٔ تکرار را بزن تا نقطه A ثبت شود."
                                abEnd == null -> "نقطه A ثبت شد؛ برای ثبت نقطه B دوباره بزن."
                                else -> "تکرار بین ${formatDuration(abStart!!)} و ${formatDuration(abEnd!!)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                    if (abStart != null) {
                        Text(
                            text = "خاموش",
                            color = Color(0xFF2DD4BF),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    abStart = null
                                    abEnd = null
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    if (showTracks) {
        ModalBottomSheet(
            onDismissRequest = { showTracks = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = Color(0xFF1A1F2A)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = "زیرنویس",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            showTracks = false
                            subtitlePicker.launch(
                                arrayOf(
                                    "application/x-subrip",
                                    "text/plain",
                                    "text/vtt",
                                    "text/x-ssa",
                                    "*/*"
                                )
                            )
                        },
                        label = { Text("افزودن زیرنویس از فایل") }
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (textOptions.isEmpty() && activity.subtitleUri.value == null) {
                    Text(
                        text = "زیرنویسی داخل فایل نیست. با دکمهٔ بالا یک فایل .srt یا .vtt از گوشی انتخاب کن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                } else {
                    TrackRowItem(
                        label = "خاموش",
                        selected = subtitleOff && !activity.subtitleOn.value,
                        onClick = {
                            val params = player.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            player.trackSelectionParameters = params.build()
                            subtitleOff = true
                            activity.subtitleOn.value = false
                            showTracks = false
                        }
                    )
                    if (activity.subtitleUri.value != null) {
                        TrackRowItem(
                            label = "زیرنویس انتخابی (خارجی)",
                            selected = activity.subtitleOn.value,
                            onClick = {
                                activity.subtitleOn.value = true
                                activity.applySubtitle()
                                showTracks = false
                            }
                        )
                    }
                    textOptions.forEach { option ->
                        TrackRowItem(
                            label = option.label,
                            selected = !subtitleOff && option.group.isTrackSelected(option.index),
                            onClick = {
                                val params = player.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(
                                        TrackSelectionOverride(
                                            option.group.mediaTrackGroup,
                                            option.index
                                        )
                                    )
                                player.trackSelectionParameters = params.build()
                                subtitleOff = false
                                activity.subtitleOn.value = false
                                showTracks = false
                            }
                        )
                    }
                }
            }
        }
    }

    if (playError != null) {
        AlertDialog(
            onDismissRequest = { playError = null },
            title = { Text("این فایل پخش نشد") },
            text = {
                Column {
                    Text(playError!!, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "نوا همهٔ فرمت‌های رایج را با موتور خودش و FFmpeg می‌خواند. " +
                            "اگر فایل سالم باشد و باز هم پخش نشد، با یک پخش‌کنندهٔ دیگر بازش کن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    playError = null
                    activity.openWithAnotherPlayer()
                }) { Text("باز کردن با پخش‌کنندهٔ دیگر") }
            },
            dismissButton = {
                TextButton(onClick = { playError = null }) { Text("بستن") }
            }
        )
    }

    if (showOnline) {
        AlertDialog(
            onDismissRequest = { showOnline = false },
            title = { Text("زیرنویس‌های آنلاین") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (onlineResults.isEmpty()) {
                        Text(
                            text = "نتیجه‌ای نیست.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    onlineResults.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    showOnline = false
                                    activity.loadOnlineSubtitle(item)
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.provider} · ${item.language}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "دانلود",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOnline = false }) { Text("بستن") }
            }
        )
    }

    if (showInfo) {
        val videoFormat = player.videoFormat
        val audioFormat = player.audioFormat
        val facts = VideoFacts(
            resolution = if (videoFormat != null && videoFormat.width > 0) {
                "${videoFormat.width} × ${videoFormat.height}"
            } else "نامشخص",
            videoCodec = videoFormat?.codecs ?: videoFormat?.sampleMimeType ?: "نامشخص",
            frameRate = videoFormat?.frameRate?.takeIf { it > 0f }
                ?.let { "${it.roundToInt()} فریم" } ?: "نامشخص",
            videoBitrate = videoFormat?.bitrate?.takeIf { it > 0 }
                ?.let { "${it / 1000} kbps" } ?: "نامشخص",
            audioCodec = audioFormat?.codecs ?: audioFormat?.sampleMimeType ?: "ندارد",
            audioDetails = audioFormat?.let {
                "${it.channelCount} کانال · ${it.sampleRate} هرتز"
            } ?: "ندارد"
        )
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("اطلاعات ویدیو") },
            text = {
                Column {
                    FactRow("رزولوشن", facts.resolution)
                    FactRow("کدک تصویر", facts.videoCodec)
                    FactRow("نرخ فریم", facts.frameRate)
                    FactRow("بیت‌ریت تصویر", facts.videoBitrate)
                    FactRow("کدک صدا", facts.audioCodec)
                    FactRow("مشخصات صدا", facts.audioDetails)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) { Text("باشه") }
            }
        )
    }

    if (showUnlock) {
        AlertDialog(
            onDismissRequest = { showUnlock = false },
            title = { Text("باز کردن قفل کودک") },
            text = {
                Column {
                    Text(
                        text = "رمز چهاررقمی برنامه را وارد کن.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = unlockPin,
                        onValueChange = {
                            unlockPin = it.filter { c -> c.isDigit() }.take(4)
                            unlockError = null
                        },
                        label = { Text("رمز") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (unlockError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = unlockError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val remaining = lock.lockoutRemaining()
                    when {
                        remaining > 0 -> {
                            unlockError = "برای تلاش دوباره ${remaining / 1000 + 1} ثانیه صبر کن"
                        }
                        unlockPin.length == 4 && lock.verifyPin(unlockPin) -> {
                            lock.resetFailures()
                            locked = false
                            controlsVisible = true
                            showUnlock = false
                        }
                        else -> {
                            val blocked = lock.recordFailure()
                            unlockError = if (blocked) {
                                "پنج بار اشتباه شد؛ ۳۰ ثانیه صبر کن"
                            } else {
                                "رمز درست نیست"
                            }
                        }
                    }
                }) { Text("باز کن") }
            },
            dismissButton = {
                TextButton(onClick = { showUnlock = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SheetDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.10f))
    )
}

@Composable
private fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TrackRowItem(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFFA78BFA) else Color.White,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Text("✓", color = Color(0xFFA78BFA))
        }
    }
}
