package ir.nava.player.ui.video

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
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
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import ir.nava.player.data.LibraryStore
import ir.nava.player.data.VideoItem
import ir.nava.player.ui.theme.NavaTheme
import ir.nava.player.util.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

class VideoPlayerActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private lateinit var store: LibraryStore
    private var videoId: Long = -1L
    private val inPip = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val uriString = intent.getStringExtra(EXTRA_URI) ?: run {
            finish()
            return
        }
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        videoId = intent.getLongExtra(EXTRA_ID, -1L)
        store = LibraryStore(this)

        player = ExoPlayer.Builder(this)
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

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
            .build()
        player.setMediaItem(mediaItem)
        if (videoId > 0) {
            val saved = store.positionFor(videoId)
            if (saved > 3_000L) player.seekTo(saved)
            store.lastVideoId = videoId
        }
        player.prepare()
        player.playWhenReady = true

        playerView = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            keepScreenOn = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            subtitleView?.setStyle(
                CaptionStyleCompat(
                    android.graphics.Color.WHITE,
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    android.graphics.Color.BLACK,
                    null
                )
            )
        }
        playerView.player = player

        hideSystemBars()

        setContent {
            NavaTheme(
                themeMode = LibraryStore(this).themeMode,
                accentId = LibraryStore(this).accentId
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    VideoPlayerScreen(
                        player = player,
                        playerView = playerView,
                        title = title,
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
        if (videoId > 0) store.savePosition(videoId, player.currentPosition)
    }

    override fun onDestroy() {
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
    }
}

private data class TrackOption(
    val group: Tracks.Group,
    val index: Int,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoPlayerScreen(
    player: ExoPlayer,
    playerView: PlayerView,
    title: String,
    inPip: Boolean,
    onBack: () -> Unit,
    onSavePosition: (Long) -> Unit,
    onTogglePip: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var showSettings by remember { mutableStateOf(false) }
    var showTracks by remember { mutableStateOf(false) }

    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackIcon by remember { mutableStateOf(0) }
    var textOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var audioOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleOff by remember { mutableStateOf(true) }
    var rotation by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var abStart by remember { mutableStateOf<Long?>(null) }
    var abEnd by remember { mutableStateOf<Long?>(null) }

    fun cycleOrientation() {
        val act = activity ?: return
        when (act.requestedOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE -> {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                feedbackText = "حالت عمودی"
            }
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT -> {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                feedbackText = "چرخش خودکار"
            }
            else -> {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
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
            if (player.isPlaying) {
                onSavePosition(player.currentPosition)
            }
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

        if (!inPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(locked) {
                        detectTapGestures(
                            onTap = {
                                if (locked) {
                                    feedbackText = "صفحه قفل است"
                                } else {
                                    controlsVisible = !controlsVisible
                                }
                            },
                            onDoubleTap = { offset ->
                                if (!locked) {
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
                            }
                        )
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
                                startBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
                                if (startBrightness < 0f) {
                                    brightnessLevel = 0.6f
                                } else {
                                    brightnessLevel = startBrightness
                                }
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
                                        activity?.window?.let { window ->
                                            val lp = window.attributes
                                            lp.screenBrightness = next
                                            window.attributes = lp
                                        }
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
                                if (gestureMode == 1) {
                                    player.seekTo(preview)
                                }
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
                        IconButton(onClick = { locked = true; controlsVisible = false }) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "قفل صفحه",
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
                                    tint = if (!subtitleOff) Color(0xFFA78BFA) else Color.White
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
                        .pointerInput(Unit) {
                            detectTapGestures(onLongPress = {
                                locked = false
                                controlsVisible = true
                            })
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

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = Color(0xFF1A1F2A)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = "تنظیمات پخش",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(14.dp))
                Text("سرعت", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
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
                Text("نسبت تصویر", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT,
                        onClick = {
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            playerView.resizeMode = resizeMode
                        },
                        label = { Text("اصلی") }
                    )
                    FilterChip(
                        selected = resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL,
                        onClick = {
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                            playerView.resizeMode = resizeMode
                        },
                        label = { Text("پر کردن") }
                    )
                    FilterChip(
                        selected = resizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                        onClick = {
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            playerView.resizeMode = resizeMode
                        },
                        label = { Text("برش") }
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text("بزرگ‌نمایی تصویر", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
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
                Text("چرخش تصویر", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { option ->
                        FilterChip(
                            selected = rotation == option,
                            onClick = { rotation = option },
                            label = { Text("$option°") }
                        )
                    }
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

                Spacer(Modifier.height(16.dp))
                Text("صدا", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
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

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable {
                            showSettings = false
                            onTogglePip()
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureInPictureAlt,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("تصویر در تصویر", color = Color.White)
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = "زیرنویس",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))
                if (textOptions.isEmpty()) {
                    Text(
                        text = "زیرنویسی برای این ویدیو پیدا نشد. فایل .srt یا .vtt کنار ویدیو بگذار.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                } else {
                    TrackRowItem(
                        label = "خاموش",
                        selected = subtitleOff,
                        onClick = {
                            val params = player.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            player.trackSelectionParameters = params.build()
                            subtitleOff = true
                            showTracks = false
                        }
                    )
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
                                showTracks = false
                            }
                        )
                    }
                }
            }
        }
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
