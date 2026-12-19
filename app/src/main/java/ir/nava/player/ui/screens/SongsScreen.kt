package ir.nava.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.nava.player.data.AudioTrack
import ir.nava.player.data.SortOrder
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.AlbumArt
import ir.nava.player.ui.components.EmptyState
import ir.nava.player.ui.components.NavaSearchField
import ir.nava.player.ui.components.TrackActionsHost
import ir.nava.player.ui.components.TagEditorSheet
import ir.nava.player.ui.components.TagMode
import ir.nava.player.ui.components.TrackRow

private enum class LibraryTab(val label: String, val icon: ImageVector) {
    ALL("همه", Icons.Filled.MusicNote),
    ALBUM("آلبوم", Icons.Filled.Album),
    ARTIST("خواننده", Icons.Filled.Person),
    FOLDER("پوشه", Icons.Filled.Folder)
}

@Composable
fun SongsScreen(
    library: LibraryViewModel,
    player: PlayerViewModel,
    onOpenPlayer: () -> Unit,
) {
    val tracks by library.tracks.collectAsState()
    val favorites by library.favorites.collectAsState()
    val sort by library.sortOrder.collectAsState()
    val playerState by player.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    var optionsTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var tab by remember { mutableStateOf(LibraryTab.ALL) }
    var openGroup by remember { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var tagTargets by remember { mutableStateOf<List<AudioTrack>?>(null) }
    var tagMode by remember { mutableStateOf(TagMode.EDIT) }

    val searched = remember(tracks, query) {
        if (query.isBlank()) {
            tracks
        } else {
            val q = query.trim().lowercase()
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
    }

    val sorted = remember(searched, sort) {
        when (sort) {
            SortOrder.TITLE -> searched.sortedBy { it.title }
            SortOrder.ARTIST -> searched.sortedWith(compareBy({ it.artist }, { it.title }))
            SortOrder.ALBUM -> searched.sortedWith(
                compareBy({ it.album }, { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }, { it.title })
            )
            // Sorting by track number is what car stereos and TVs do.
            SortOrder.TRACK -> searched.sortedWith(
                compareBy({ it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }, { it.title })
            )
            SortOrder.YEAR -> searched.sortedWith(
                compareBy({ it.year.takeIf { y -> y > 0 } ?: Int.MAX_VALUE }, { it.album }, { it.trackNumber })
            )
            SortOrder.GENRE -> searched.sortedWith(compareBy({ it.genre }, { it.artist }))
            SortOrder.FILE_NAME -> searched.sortedBy { it.fileName.lowercase() }
            SortOrder.NEWEST -> searched.sortedByDescending { it.dateAdded }
            SortOrder.DURATION -> searched.sortedByDescending { it.durationMs }
        }
    }

    val groups = remember(sorted, tab) {
        val key: (AudioTrack) -> String = when (tab) {
            LibraryTab.ALBUM -> { track -> track.album.ifBlank { "بدون آلبوم" } }
            LibraryTab.ARTIST -> { track -> track.artist.ifBlank { "ناشناس" } }
            LibraryTab.FOLDER -> { track -> track.folder.ifBlank { "بدون پوشه" } }
            LibraryTab.ALL -> { _ -> "" }
        }
        sorted.groupBy(key).toList().sortedBy { it.first }
            .map { (name, list) ->
                name to if (tab == LibraryTab.ALBUM) {
                    list.sortedBy { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }
                } else list
            }
    }

    val openGroupTracks = remember(sorted, openGroup) {
        openGroup?.let { name ->
            sorted.filter { track ->
                when (tab) {
                    LibraryTab.ALBUM -> track.album.ifBlank { "بدون آلبوم" } == name
                    LibraryTab.ARTIST -> track.artist.ifBlank { "ناشناس" } == name
                    LibraryTab.FOLDER -> track.folder.ifBlank { "بدون پوشه" } == name
                    LibraryTab.ALL -> true
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        NavaSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "جستجوی آهنگ، خواننده یا آلبوم",
            onClear = { query = "" },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        ScrollableTabRow(
            selectedTabIndex = tab.ordinal,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background,
            divider = {}
        ) {
            LibraryTab.entries.forEach { item ->
                Tab(
                    selected = tab == item,
                    onClick = {
                        tab = item
                        openGroup = null
                    },
                    text = { Text(item.label) },
                    icon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        val showingGroup = openGroup != null && tab != LibraryTab.ALL
        val list = if (showingGroup) openGroupTracks.orEmpty() else sorted

        if (selecting) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedIds.size} انتخاب‌شده",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                SelectionAction(
                    icon = Icons.Filled.Tag,
                    label = "تگ",
                    enabled = selectedIds.isNotEmpty()
                ) {
                    tagMode = TagMode.EDIT
                    tagTargets = list.filter { selectedIds.contains(it.id) }
                }
                SelectionAction(
                    icon = Icons.Filled.Numbers,
                    label = "شماره",
                    enabled = selectedIds.isNotEmpty()
                ) {
                    tagMode = TagMode.NUMBER
                    tagTargets = list.filter { selectedIds.contains(it.id) }
                }
                SelectionAction(
                    icon = Icons.Filled.Check,
                    label = "همه",
                    enabled = true
                ) {
                    selectedIds = if (selectedIds.size == list.size) {
                        emptySet()
                    } else {
                        list.map { it.id }.toSet()
                    }
                }
                SelectionAction(
                    icon = Icons.Filled.Close,
                    label = "بستن",
                    enabled = true
                ) {
                    selecting = false
                    selectedIds = emptySet()
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showingGroup) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { openGroup = null }
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "بازگشت",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = openGroup.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = if (showingGroup) "${list.size} آهنگ" else "${list.size} آهنگ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            AssistChip(
                onClick = { sortMenu = true },
                label = { Text(sort.label) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Sort,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                SortOrder.entries.forEach { order ->
                    DropdownMenuItem(
                        text = { Text(order.label) },
                        onClick = {
                            library.setSortOrder(order)
                            sortMenu = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            list.isEmpty() -> EmptyState(
                icon = Icons.Filled.MusicNote,
                title = if (query.isBlank()) "آهنگی پیدا نشد" else "نتیجه‌ای نیست",
                subtitle = if (query.isBlank()) {
                    "فایل‌های صوتی روی گوشی پیدا نشد."
                } else {
                    "عبارت دیگری را جستجو کن."
                }
            )

            tab != LibraryTab.ALL && !showingGroup -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(groups, key = { it.first }) { (name, groupTracks) ->
                    GroupRow(
                        name = name,
                        count = groupTracks.size,
                        artwork = groupTracks.firstOrNull()?.artworkUri?.toString(),
                        icon = when (tab) {
                            LibraryTab.ALBUM -> Icons.Filled.Album
                            LibraryTab.ARTIST -> Icons.Filled.Person
                            else -> Icons.Filled.Folder
                        },
                        onClick = {
                            openGroup = name
                            val index = sorted.indexOfFirst { it.id == groupTracks.first().id }
                            if (index >= 0) {
                                player.playTracks(sorted, index)
                            }
                        },
                        onPlayAll = {
                            player.playTracks(groupTracks, 0)
                            onOpenPlayer()
                        }
                    )
                }
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(list, key = { _, track -> track.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isFavorite = favorites.contains(track.id),
                        selectionMode = selecting,
                        selected = selectedIds.contains(track.id),
                        isCurrent = playerState.mediaId == track.id.toString(),
                        isPlaying = playerState.isPlaying,
                        onClick = {
                            if (selecting) {
                                selectedIds = if (selectedIds.contains(track.id)) {
                                    selectedIds - track.id
                                } else {
                                    selectedIds + track.id
                                }
                            } else {
                                player.playTracks(list, index)
                                onOpenPlayer()
                            }
                        },
                        onLongClick = {
                            selecting = true
                            selectedIds = selectedIds + track.id
                        },
                        onMore = { optionsTrack = track },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }

    tagTargets?.let { targets ->
        TagEditorSheet(
            tracks = targets,
            library = library,
            mode = tagMode,
            onDismiss = {
                tagTargets = null
                selecting = false
                selectedIds = emptySet()
            }
        )
    }

    optionsTrack?.let { track ->
        TrackActionsHost(
            track = track,
            library = library,
            player = player,
            onDismiss = { optionsTrack = null },
            onOpenPlayer = onOpenPlayer,
        )
    }
}

@Composable
private fun GroupRow(
    name: String,
    count: Int,
    artwork: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    onPlayAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (artwork.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            AlbumArt(artworkUri = artwork, size = 52.dp, corner = 12.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$count آهنگ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .clickable { onPlayAll() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = "پخش همه",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectionAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.4f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
