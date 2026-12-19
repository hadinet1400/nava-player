package ir.nava.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import ir.nava.player.R
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import ir.nava.player.data.LinkEntry
import ir.nava.player.data.LinkProbe
import ir.nava.player.data.StreamPlaylist
import ir.nava.player.playback.NavaRenderersFactory
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.theme.LocalNavaGradient
import ir.nava.player.ui.theme.LocalOnNavaGradient
import ir.nava.player.ui.theme.NavaColors
import ir.nava.player.ui.video.VideoPlayerActivity
import ir.nava.player.ui.video.faDigits
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

private val linkFilters = listOf(
    "all" to "همه",
    LinkEntry.KIND_AUDIO to "صدا",
    LinkEntry.KIND_VIDEO to "ویدیو",
    LinkEntry.KIND_HLS to "پخش زنده",
    LinkEntry.KIND_DASH to "DASH"
)

/** A video that is currently playing inside the browser (not in the full player). */
private data class VideoRequest(
    val url: String,
    val title: String,
    val mime: String?,
    val kind: String
)

@Composable
fun BrowserScreen(
    library: LibraryViewModel,
    player: PlayerViewModel,
    onOpenPlayer: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val links by library.links.collectAsState()
    val playerState by player.state.collectAsState()

    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var confirmClear by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var probeInfo by remember { mutableStateOf<LinkProbe.Result?>(null) }
    var videoNow by remember { mutableStateOf<VideoRequest?>(null) }

    val trimmed = input.trim()
    val kind = remember(trimmed) {
        if (trimmed.isBlank()) null else LinkEntry.detectKind(trimmed)
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    val scope = rememberCoroutineScope()

    fun openFull(url: String, title: String, entryKind: String, mime: String?) {
        error = null
        if (entryKind == LinkEntry.KIND_AUDIO) {
            player.playUrl(url, title)
            onOpenPlayer()
        } else {
            context.startActivity(
                VideoPlayerActivity.intentForUrl(
                    context = context,
                    url = url,
                    title = title,
                    mime = mime ?: mimeForKind(entryKind)
                )
            )
        }
    }

    /** Sends the link to the right in-app player (audio bar or video dialog). */
    fun startPlayback(
        url: String,
        title: String,
        entryKind: String,
        mime: String?,
        size: Long?,
        openFullPlayer: Boolean = false
    ) {
        library.addLink(
            LinkEntry(
                url = url,
                title = title.ifBlank { LinkEntry.titleFor(url) },
                kind = entryKind,
                mime = mime,
                sizeBytes = size
            )
        )
        if (openFullPlayer) {
            openFull(url, title, entryKind, mime)
            return
        }
        if (entryKind == LinkEntry.KIND_AUDIO) {
            // Audio keeps playing in the background service while the user
            // stays in the browser; a control card appears on this screen.
            videoNow = null
            player.playUrl(url, title)
            toast("پخش صدا شروع شد")
        } else {
            // Video plays right inside the browser in a full-screen dialog.
            player.pause()
            videoNow = VideoRequest(
                url = url,
                title = title.ifBlank { LinkEntry.titleFor(url) },
                mime = mime ?: mimeForKind(entryKind),
                kind = entryKind
            )
        }
    }

    /**
     * Checks the link first: follows redirects, reads the real content type
     * and title, then plays it in-app. Web pages (HTML) are reported clearly
     * instead of opening a black player.
     */
    fun play(rawUrl: String, titleHint: String = "", openFullPlayer: Boolean = false) {
        val url = LinkEntry.withScheme(rawUrl)
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            error = "لینک باید با http یا https شروع شود."
            return
        }
        error = null
        probeInfo = null
        checking = true
        scope.launch {
            var target = url
            var title = titleHint.ifBlank { LinkEntry.titleFor(target) }
            // Radio stations hand out a small .pls/.xspf/.m3u file; open it first.
            if (StreamPlaylist.isPlaylistFile(target)) {
                val resolved = StreamPlaylist.resolve(target)
                if (resolved == null) {
                    error = "این فایل پلی‌لیست خوانده نشد."
                    checking = false
                    return@launch
                }
                target = resolved
                title = LinkEntry.titleFor(resolved).ifBlank { title }
            }
            val probe = LinkProbe.probe(target)
            checking = false
            if (probe == null) {
                // Server did not answer the probe (hotlink guard, timeout...).
                // If the address clearly ends in a media file, still try it.
                if (LinkEntry.hasKnownExtension(target)) {
                    startPlayback(
                        target,
                        title,
                        LinkEntry.detectKind(target),
                        mimeForKind(LinkEntry.detectKind(target)),
                        null,
                        openFullPlayer
                    )
                } else {
                    error = "به این آدرس وصل نشدیم؛ اینترنت و لینک را بررسی کن."
                }
                return@launch
            }
            if (probe.kind == LinkProbe.KIND_HTML) {
                error = "این آدرس یک صفحهٔ وب است، نه فایل مستقیم صدا یا فیلم. " +
                    "لینک مستقیم (مثل …/song.mp3 یا …/video.mp4) را وارد کن."
                return@launch
            }
            if (probe.kind == LinkProbe.KIND_ERROR && !LinkEntry.hasKnownExtension(target)) {
                error = "سرور این لینک را نداد (کد ${faDigits(probe.httpCode.toString())}). " +
                    "ممکن است لینک منقضی یا محدود شده باشد."
                return@launch
            }
            val finalKind = if (probe.kind == LinkProbe.KIND_ERROR) LinkEntry.detectKind(target) else probe.kind
            val finalTitle = probe.title?.takeIf { it.isNotBlank() } ?: title
            probeInfo = probe
            startPlayback(
                probe.finalUrl,
                finalTitle,
                finalKind,
                probe.mime,
                probe.sizeBytes,
                openFullPlayer
            )
        }
    }

    fun save(rawUrl: String) {
        val url = LinkEntry.withScheme(rawUrl)
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            error = "لینک باید با http یا https شروع شود."
            return
        }
        error = null
        library.addLink(
            LinkEntry(
                url = url,
                title = LinkEntry.titleFor(url),
                kind = LinkEntry.detectKind(url)
            )
        )
        toast("لینک ذخیره شد")
    }

    fun share(url: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, url)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "هم‌رسانی لینک"))
        }
    }

    fun openExternal(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { toast("مرورگری برای باز کردن این لینک پیدا نشد") }
    }

    fun copy(url: String) {
        clipboard.setText(AnnotatedString(url))
        toast("لینک کپی شد")
    }

    val filteredLinks = remember(links, query, filter) {
        links.filter { entry ->
            val kindOk = filter == "all" || entry.kind == filter
            val queryOk = query.isBlank() ||
                entry.title.contains(query, ignoreCase = true) ||
                entry.url.contains(query, ignoreCase = true)
            kindOk && queryOk
        }
    }

    val linkActive = playerState.mediaId?.startsWith("link:") == true

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(
                    text = "مرورگر لینک",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "لینک مستقیم آهنگ یا فیلم را بچسبان؛ همان‌جا درون برنامه پخش می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        error = null
                        probeInfo = null
                    },
                    placeholder = { Text("https://example.com/song.mp3") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        Row {
                            if (input.isNotBlank()) {
                                IconButton(onClick = {
                                    input = ""
                                    probeInfo = null
                                    error = null
                                }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "پاک کردن",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = {
                                val text = clipboard.getText()?.text.orEmpty().trim()
                                if (text.isNotEmpty()) {
                                    input = LinkEntry.withScheme(text)
                                    error = null
                                    probeInfo = null
                                } else {
                                    toast("چیزی در کلیپ‌بورد نیست")
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = "چسباندن",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (trimmed.isNotBlank() && !checking) play(trimmed)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "تشخیص: ${kindLabel(kind)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = LinkEntry.titleFor(LinkEntry.withScheme(trimmed)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                probeInfo?.let { info ->
                    val size = formatSize(info.sizeBytes)
                    if (size != null || info.finalUrl != LinkEntry.withScheme(trimmed)) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                append("بررسی لینک: ")
                                append(kindLabel(info.kind))
                                if (size != null) append(" · $size")
                                if (info.finalUrl != LinkEntry.withScheme(trimmed)) {
                                    append(" · تغییرمسیر به ${info.finalUrl}")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (trimmed.isBlank() || checking) {
                                    Brush.linearGradient(
                                        listOf(
                                            NavaColors.Teal.copy(alpha = 0.35f),
                                            NavaColors.Blue.copy(alpha = 0.35f)
                                        )
                                    )
                                } else {
                                    LocalNavaGradient.current
                                }
                            )
                            .clickable(enabled = trimmed.isNotBlank() && !checking) {
                                play(trimmed)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (checking) {
                                CircularProgressIndicator(
                                    color = LocalOnNavaGradient.current,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = LocalOnNavaGradient.current
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    checking -> "در حال بررسی لینک…"
                                    kind == LinkEntry.KIND_AUDIO -> "پخش صدا"
                                    else -> "پخش ویدیو"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = LocalOnNavaGradient.current,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    SquareAction(
                        icon = Icons.Filled.BookmarkAdd,
                        description = "ذخیره در لینک‌ها",
                        enabled = trimmed.isNotBlank(),
                        onClick = { save(trimmed) }
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallAction(
                        icon = Icons.Filled.OpenInBrowser,
                        label = "مرورگر",
                        enabled = trimmed.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = { openExternal(LinkEntry.withScheme(trimmed)) }
                    )
                    SmallAction(
                        icon = Icons.Filled.ContentCopy,
                        label = "کپی",
                        enabled = trimmed.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = { copy(LinkEntry.withScheme(trimmed)) }
                    )
                    SmallAction(
                        icon = Icons.Filled.Share,
                        label = "هم‌رسانی",
                        enabled = trimmed.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            share(
                                LinkEntry.withScheme(trimmed),
                                LinkEntry.titleFor(LinkEntry.withScheme(trimmed))
                            )
                        }
                    )
                }
            }
        }

        // ---------- in-browser audio bar ----------
        if (linkActive) {
            item {
                InlineAudioCard(
                    title = playerState.title.ifBlank { "پخش از لینک" },
                    isPlaying = playerState.isPlaying,
                    buffering = playerState.buffering,
                    durationMs = playerState.durationMs,
                    currentPosition = { player.currentPosition() },
                    onToggle = { player.togglePlayPause() },
                    onSeek = { player.seekTo(it) },
                    onOpenPlayer = onOpenPlayer
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { helpOpen = !helpOpen }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 18.dp)
                            .clip(RoundedCornerShape(50))
                            .background(NavaColors.Teal)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "چه لینکی کار می‌کند؟",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    val chevron by animateFloatAsState(if (helpOpen) 180f else 0f, label = "helpChevron")
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = if (helpOpen) "بستن راهنما" else "باز کردن راهنما",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(chevron)
                    )
                }
                AnimatedVisibility(
                    visible = helpOpen,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Text(
                        text = "لینک مستقیم فایل صوتی (MP3، M4A، FLAC، OGG، WAV) یا ویدیویی " +
                            "(MP4، MKV، WebM، MOV)، پخش‌های HLS با پسوند m3u8 یا DASH با پسوند mpd، " +
                            "و پلی‌لیست‌های رادیو با پسوند pls، xspf یا m3u. نوا پیش از پخش خودِ لینک را " +
                            "بررسی می‌کند، پس لینک‌های کوتاه‌شده و تغییرمسیرها هم درست تشخیص داده می‌شوند " +
                            "و آهنگ‌ها در همین صفحه و فیلم‌ها در پلیر داخلی همین مرورگر پخش می‌شوند. " +
                            "صفحه‌های وب معمولی مثل یوتیوب لینک مستقیم نیستند و پخش نمی‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 18.dp)
                        .clip(RoundedCornerShape(50))
                        .background(NavaColors.Blue)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "لینک‌های قبلی",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (links.isNotEmpty()) {
                    Text(
                        text = "${faDigits(links.size.toString())} لینک",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "پاک کردن همه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { confirmClear = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (links.isNotEmpty()) {
            item {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("جست‌وجو در لینک‌های قبلی") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "پاک کردن جست‌وجو",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        linkFilters.forEach { (value, label) ->
                            FilterChip(
                                selected = filter == value,
                                onClick = { filter = value },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        if (links.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 26.dp, horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "هنوز لینکی ذخیره نشده",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "هر لینکی را پخش کنی، خودکار همین‌جا ذخیره می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (filteredLinks.isEmpty()) {
            item {
                Text(
                    text = "لینکی با این فیلتر پیدا نشد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        items(filteredLinks, key = { it.url }) { entry ->
            LinkRow(
                entry = entry,
                onPlay = { play(entry.url, entry.title) },
                onPlayFull = { openFull(entry.url, entry.title, entry.kind, entry.mime) },
                onCopy = { copy(entry.url) },
                onShare = { share(entry.url, entry.title) },
                onOpenExternal = { openExternal(entry.url) },
                onDelete = { library.removeLink(entry.url) }
            )
        }
    }

    videoNow?.let { request ->
        InAppVideoDialog(
            request = request,
            onDismiss = { videoNow = null },
            onOpenFull = {
                openFull(request.url, request.title, request.kind, request.mime)
                videoNow = null
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("همهٔ لینک‌ها پاک شوند؟") },
            text = {
                Text(
                    "همهٔ لینک‌های ذخیره‌شده از این لیست حذف می‌شوند. فایل‌های گوشی دست‌نخورده می‌مانند.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    library.clearLinks()
                    confirmClear = false
                }) {
                    Text("پاک کن", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("انصراف") }
            }
        )
    }
}

/** Compact audio transport card shown in the browser while a link plays. */
@Composable
private fun InlineAudioCard(
    title: String,
    isPlaying: Boolean,
    buffering: Boolean,
    durationMs: Long,
    currentPosition: () -> Long,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenPlayer: () -> Unit
) {
    var position by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(isPlaying) {
        while (isActive) {
            if (!dragging) position = currentPosition()
            delay(500)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (buffering) "در حال آماده‌سازی…" else "پخش از لینک در مرورگر",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggle) {
                if (buffering && !isPlaying) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "توقف" else "پخش",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = onOpenPlayer) {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = "باز کردن در پلیر کامل",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Slider(
            value = position.toFloat().coerceAtMost((if (durationMs > 0) durationMs else 1L).toFloat()),
            onValueChange = {
                dragging = true
                position = it.toLong()
            },
            onValueChangeFinished = {
                dragging = false
                onSeek(position)
            },
            valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1f),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatTime(position),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (durationMs > 0) formatTime(durationMs) else "--:--",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Full-screen in-browser video player with simple touch controls. */
@Composable
private fun InAppVideoDialog(
    request: VideoRequest,
    onDismiss: () -> Unit,
    onOpenFull: () -> Unit
) {
    val context = LocalContext.current
    val exo = remember(request.url) {
        ExoPlayer.Builder(context)
            .setRenderersFactory(NavaRenderersFactory(context))
            .build()
    }
    var error by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                ended = playbackState == Player.STATE_ENDED
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(playbackError: PlaybackException) {
                buffering = false
                ended = false
                error = "پخش این لینک در مرورگر ممکن نشد. " +
                    "اتصال اینترنت و معتبر بودن لینک را بررسی کن."
            }
        }
        exo.addListener(listener)
        val builder = MediaItem.Builder()
            .setUri(request.url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(request.title).build())
        val mime = request.mime ?: mimeForKind(request.kind)
        if (!mime.isNullOrBlank()) builder.setMimeType(mime)
        exo.setMediaItem(builder.build())
        exo.prepare()
        exo.playWhenReady = true
        onDispose {
            exo.removeListener(listener)
            exo.release()
        }
    }

    LaunchedEffect(exo) {
        while (isActive) {
            if (exo.duration > 0L) duration = exo.duration
            if (!dragging) position = exo.currentPosition.coerceAtLeast(0L)
            delay(400)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { controls = !controls }
        ) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_video_player, null) as PlayerView).apply {
                        player = exo
                        keepScreenOn = true
                    }
                },
                update = { view -> view.player = exo },
                modifier = Modifier.fillMaxSize()
            )

            if (buffering && error == null && !ended) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (ended && error == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconButton(onClick = {
                        ended = false
                        exo.seekTo(0L)
                        exo.play()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Replay,
                            contentDescription = "پخش دوباره",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Text(
                        text = "پایان ویدیو — برای پخش دوباره بزن",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            error?.let { message ->
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = {
                            error = null
                            exo.prepare()
                            exo.play()
                        }) {
                            Text("تلاش دوباره", color = Color.White)
                        }
                        TextButton(onClick = onOpenFull) {
                            Text("باز کردن در پلیر کامل", color = Color.White)
                        }
                    }
                }
            }

            if (controls) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن", tint = Color.White)
                    }
                    Text(
                        text = request.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onOpenFull) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "باز کردن در پلیر کامل",
                            tint = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Slider(
                        value = position.toFloat().coerceAtMost(
                            (if (duration > 0L) duration else 1L).toFloat()
                        ),
                        onValueChange = {
                            dragging = true
                            position = it.toLong()
                        },
                        onValueChangeFinished = {
                            dragging = false
                            exo.seekTo(position)
                        },
                        valueRange = 0f..(if (duration > 0L) duration.toFloat() else 1f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            exo.seekTo((exo.currentPosition - 10_000L).coerceAtLeast(0L))
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = "۱۰ ثانیه عقب",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            if (exo.isPlaying) {
                                exo.pause()
                            } else {
                                if (ended) {
                                    ended = false
                                    exo.seekTo(0L)
                                }
                                exo.play()
                            }
                        }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "توقف" else "پخش",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(onClick = {
                            val limit = if (duration > 0L) duration else Long.MAX_VALUE
                            exo.seekTo((exo.currentPosition + 10_000L).coerceAtMost(limit))
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = "۱۰ ثانیه جلو",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = formatTime(position),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = " / ",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = if (duration > 0L) formatTime(duration) else "--:--",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = {
                            muted = !muted
                            exo.volume = if (muted) 0f else 1f
                        }) {
                            Icon(
                                imageVector = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (muted) "روشن کردن صدا" else "بی‌صدا",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkRow(
    entry: LinkEntry,
    onPlay: () -> Unit,
    onPlayFull: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onPlay() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (entry.isAudio) Icons.Filled.MusicNote
                else Icons.Filled.Videocam,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatSize(entry.sizeBytes)?.let { "${entry.url} · $it" } ?: entry.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = entry.kindLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "گزینه‌های لینک",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("پخش در مرورگر") },
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = {
                        menu = false
                        onPlay()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(if (entry.isAudio) "پخش در پلیر کامل" else "باز کردن در پلیر ویدیو")
                    },
                    leadingIcon = { Icon(Icons.Filled.Fullscreen, contentDescription = null) },
                    onClick = {
                        menu = false
                        onPlayFull()
                    }
                )
                DropdownMenuItem(
                    text = { Text("کپی لینک") },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                    onClick = {
                        menu = false
                        onCopy()
                    }
                )
                DropdownMenuItem(
                    text = { Text("هم‌رسانی") },
                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                    onClick = {
                        menu = false
                        onShare()
                    }
                )
                DropdownMenuItem(
                    text = { Text("باز کردن در مرورگر") },
                    leadingIcon = { Icon(Icons.Filled.OpenInBrowser, contentDescription = null) },
                    onClick = {
                        menu = false
                        onOpenExternal()
                    }
                )
                DropdownMenuItem(
                    text = { Text("حذف از لیست", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menu = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun SquareAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun SmallAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tint = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(enabled = enabled) { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    LinkEntry.KIND_AUDIO -> "فایل صوتی"
    LinkEntry.KIND_HLS -> "پخش زنده/چندتکه HLS"
    LinkEntry.KIND_DASH -> "پخش DASH"
    LinkProbe.KIND_HTML -> "صفحهٔ وب"
    else -> "فایل ویدیویی"
}

private fun mimeForKind(kind: String): String? = when (kind) {
    LinkEntry.KIND_HLS -> "application/x-mpegURL"
    LinkEntry.KIND_DASH -> "application/dash+xml"
    else -> null
}

private fun formatSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0L) return null
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        faDigits(String.format(Locale.US, "%.1f", mb)) + " مگابایت"
    } else {
        faDigits(String.format(Locale.US, "%.0f", bytes / 1024.0)) + " کیلوبایت"
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val minutes = total / 60L
    val seconds = total % 60L
    return faDigits(String.format(Locale.US, "%d:%02d", minutes, seconds))
}
