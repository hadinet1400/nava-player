package ir.nava.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import ir.nava.player.data.AudioTrack
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.AlbumArt
import ir.nava.player.ui.components.EqualizerPanel
import ir.nava.player.ui.components.PlayerOptionsSheet
import ir.nava.player.ui.components.SheetOptionRow
import ir.nava.player.ui.components.SheetTitle
import ir.nava.player.ui.components.rememberPlaybackPosition
import ir.nava.player.ui.theme.LocalNavaGradient
import ir.nava.player.ui.theme.PlayerStyle
import ir.nava.player.ui.theme.cinematicBackdrop
import ir.nava.player.ui.theme.layoutFor
import ir.nava.player.ui.theme.NavaColors
import ir.nava.player.util.formatDuration
import ir.nava.player.util.formatSpeed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    player: PlayerViewModel,
    library: LibraryViewModel,
    onBack: () -> Unit,
    onOpenEditor: (AudioTrack) -> Unit
) {
    val state by player.state.collectAsState()
    val position = rememberPlaybackPosition(player, state.isPlaying, state.mediaId)
    val sleepRemaining by player.sleepRemaining.collectAsState()
    val favorites by library.favorites.collectAsState()
    val queue by player.queue.collectAsState()
    val styleId by library.playerStyle.collectAsState()
    val style = PlayerStyle.fromId(styleId)
    val layout = layoutFor(style)
    val currentId = state.mediaId?.toLongOrNull()
    val allTracks by library.tracks.collectAsState()
    val currentTrack = remember(allTracks, currentId) {
        currentId?.let { id -> allTracks.firstOrNull { it.id == id } }
    }

    var showSpeed by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showArt by remember { mutableStateOf(false) }
    var coverMessage by remember { mutableStateOf<String?>(null) }

    val coverPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val track = currentTrack
        if (uri != null && track != null) {
            library.setCustomArtwork(track.id, uri)
            coverMessage = "کاور تغییر کرد."
        }
    }

    LaunchedEffect(coverMessage) {
        if (coverMessage != null) {
            kotlinx.coroutines.delay(2_000)
            coverMessage = null
        }
    }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    BackHandler(onBack = onBack)

    val bgColor = MaterialTheme.colorScheme.background
    val backdrop = when (style) {
        PlayerStyle.CINEMATIC -> cinematicBackdrop()
        PlayerStyle.MINIMAL -> Brush.verticalGradient(listOf(bgColor, bgColor))
        else -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                bgColor,
                bgColor
            )
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop)
    ) {
        if (layout.blurBackground && !state.artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(state.artworkUri)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (style == PlayerStyle.CINEMATIC) 0.4f else 0.22f,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(if (style == PlayerStyle.CINEMATIC) 40.dp else 70.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                bgColor.copy(alpha = layout.scrimAlpha),
                                bgColor.copy(alpha = (layout.scrimAlpha + 0.4f).coerceAtMost(0.95f)),
                                bgColor
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = "بستن",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "در حال پخش",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (state.queueSize > 1) "${state.queueSize} آهنگ در صف" else "نوا",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(
                    onClick = {
                        if (currentTrack == null) {
                            coverMessage = "اول یک آهنگ پخش کن."
                        } else {
                            coverPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    androidx.activity.result.contract.ActivityResultContracts
                                        .PickVisualMedia.ImageOnly
                                )
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Checkroom,
                        contentDescription = "تغییر کاور",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = { showMore = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "بیشتر",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth(layout.coverWidthFraction)
                    .aspectRatio(1f)
                    .align(Alignment.CenterHorizontally)
                    .shadow(
                        if (style == PlayerStyle.MINIMAL) 4.dp else 28.dp,
                        RoundedCornerShape(layout.coverCorner)
                    )
                    .clip(RoundedCornerShape(layout.coverCorner))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF2A2140), Color(0xFF123240))
                        )
                    )
                    .clickable(enabled = !state.artworkUri.isNullOrBlank()) {
                        showArt = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size(72.dp)
                )
                if (!state.artworkUri.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(state.artworkUri)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(enabled = currentTrack != null) {
                                coverPicker.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        androidx.activity.result.contract.ActivityResultContracts
                                            .PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Checkroom,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "افزودن کاور",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(30.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { "چیزی برای پخش نیست" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.artist.ifBlank { "نوا" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                currentId?.let { id ->
                    IconButton(onClick = { library.toggleFavorite(id) }) {
                        Icon(
                            imageVector = if (favorites.contains(id)) Icons.Filled.Favorite
                            else Icons.Filled.FavoriteBorder,
                            contentDescription = "علاقه‌مندی",
                            tint = if (favorites.contains(id)) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            val duration = state.durationMs.coerceAtLeast(1L)
            val shownPosition = if (dragging) dragValue.toLong() else position
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column {
                    Slider(
                        value = shownPosition.toFloat().coerceIn(0f, duration.toFloat()),
                        onValueChange = {
                            dragging = true
                            dragValue = it
                        },
                        onValueChangeFinished = {
                            player.seekTo(dragValue.toLong())
                            dragging = false
                        },
                        valueRange = 0f..duration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = formatDuration(shownPosition),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatDuration(state.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { player.setShuffle(!state.shuffle) }) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "تصادفی",
                        tint = if (state.shuffle) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { player.previous() }) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "قبلی",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(LocalNavaGradient.current)
                        .clickable { player.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause
                        else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) "توقف" else "پخش",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = { player.next() }) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "بعدی",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = { player.cycleRepeat() }) {
                    Icon(
                        imageVector = if (state.repeatMode == 2) Icons.Filled.RepeatOne
                        else Icons.Filled.Repeat,
                        contentDescription = "تکرار",
                        tint = if (state.repeatMode != 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                item {
                    PlayerChip(
                        icon = Icons.Filled.Speed,
                        label = formatSpeed(state.speed),
                        active = state.speed != 1f,
                        onClick = { showSpeed = true }
                    )
                }
                item {
                    PlayerChip(
                        icon = Icons.Filled.Timer,
                        label = if (sleepRemaining > 0) {
                            "${sleepRemaining / 60}:${(sleepRemaining % 60).toString().padStart(2, '0')}"
                        } else {
                            "تایمر خواب"
                        },
                        active = sleepRemaining > 0,
                        onClick = { showSleep = true }
                    )
                }
                item {
                    PlayerChip(
                        icon = Icons.Filled.Tune,
                        label = "اکولایزر",
                        active = false,
                        onClick = { showEq = true }
                    )
                }
                item {
                    PlayerChip(
                        icon = Icons.Filled.QueueMusic,
                        label = "صف",
                        active = false,
                        onClick = { showQueue = true }
                    )
                }
                item {
                    PlayerChip(
                        icon = Icons.Filled.Edit,
                        label = "ویرایش",
                        active = false,
                        enabled = currentTrack != null,
                        onClick = {
                            currentTrack?.let { onOpenEditor(it) }
                        }
                    )
                }
            }

            Spacer(Modifier.weight(0.7f))
        }
    }

    if (coverMessage != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 120.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Text(
                text = coverMessage!!,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }

    if (showArt && !state.artworkUri.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { showArt = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable { showArt = false }
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(state.artworkUri)
                    .crossfade(true)
                    .build(),
                contentDescription = "کاور آلبوم",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth()
            )
            IconButton(
                onClick = { showArt = false },
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = "بستن کاور",
                    tint = Color.White
                )
            }
        }
        }
    }

    if (showSpeed) {
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
        ModalBottomSheet(
            onDismissRequest = { showSpeed = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding()
            ) {
                SheetTitle("سرعت پخش")
                speeds.forEach { speed ->
                    SheetOptionRow(
                        label = when (speed) {
                            0.5f -> "نیم برابر"
                            0.75f -> "سه‌چهارم"
                            1f -> "عادی"
                            1.25f -> "۱٫۲۵ برابر"
                            1.5f -> "یک‌ونیم برابر"
                            1.75f -> "۱٫۷۵ برابر"
                            else -> "دو برابر"
                        },
                        trailing = formatSpeed(speed),
                        selected = state.speed == speed,
                        onClick = {
                            player.setSpeed(speed)
                            showSpeed = false
                        }
                    )
                }
            }
        }
    }

    if (showSleep) {
        val options = listOf(5, 10, 15, 30, 45, 60)
        ModalBottomSheet(
            onDismissRequest = { showSleep = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding()
            ) {
                SheetTitle(
                    title = "تایمر خواب",
                    subtitle = "پخش بعد از مدت انتخابی خودکار متوقف می‌شود."
                )
                SheetOptionRow(
                    label = "خاموش",
                    trailing = null,
                    selected = sleepRemaining == 0,
                    onClick = {
                        player.setSleepTimer(0)
                        showSleep = false
                    }
                )
                options.forEach { minutes ->
                    val label = when (minutes) {
                        5 -> "۵ دقیقه"
                        10 -> "۱۰ دقیقه"
                        15 -> "۱۵ دقیقه"
                        30 -> "۳۰ دقیقه"
                        45 -> "۴۵ دقیقه"
                        else -> "۱ ساعت"
                    }
                    SheetOptionRow(
                        label = label,
                        trailing = if (sleepRemaining > 0) {
                            "${sleepRemaining / 60}:${(sleepRemaining % 60).toString().padStart(2, '0')}"
                        } else null,
                        selected = false,
                        onClick = {
                            player.setSleepTimer(minutes)
                            showSleep = false
                        }
                    )
                }
            }
        }
    }

    if (showEq) {
        ModalBottomSheet(
            onDismissRequest = { showEq = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
                    .navigationBarsPadding()
            ) {
                SheetTitle(
                    title = "اکولایزر",
                    subtitle = "پریست آماده یا تنظیم دستی باندها"
                )
                EqualizerPanel()
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
                    .navigationBarsPadding()
            ) {
                SheetTitle(
                    title = "صف پخش",
                    subtitle = if (queue.isEmpty()) "صف خالی است" else "${queue.size} آهنگ"
                )
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    itemsIndexed(queue) { index, item ->
                        val metadata = item.mediaMetadata
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    player.playQueueItem(index)
                                    showQueue = false
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = metadata?.title?.toString().orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = metadata?.artist?.toString().orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMore) {
        PlayerOptionsSheet(
            track = currentTrack,
            player = player,
            library = library,
            onDismiss = { showMore = false },
            onOpenEditor = { track ->
                showMore = false
                onOpenEditor(track)
            },
            onOpenSpeed = {
                showMore = false
                showSpeed = true
            },
            onOpenSleep = {
                showMore = false
                showSleep = true
            },
            onOpenEq = {
                showMore = false
                showEq = true
            },
            onOpenQueue = {
                showMore = false
                showQueue = true
            }
        )
    }
}

@Composable
private fun PlayerChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
