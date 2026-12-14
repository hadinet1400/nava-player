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
    onOpenEditor: (AudioTrack) -> Unit
) {
    val tracks by library.tracks.collectAsState()
    val favorites by library.favorites.collectAsState()
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(SortOrder.TITLE) }
    var sortMenu by remember { mutableStateOf(false) }
    var optionsTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var tab by remember { mutableStateOf(LibraryTab.ALL) }
    var openGroup by remember { mutableStateOf<String?>(null) }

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
            SortOrder.ARTIST -> searched.sortedBy { it.artist }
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
                            sort = order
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
                        onClick = {
                            player.playTracks(list, index)
                            onOpenPlayer()
                        },
                        onLongClick = { optionsTrack = track },
                        onMore = { optionsTrack = track },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }

    optionsTrack?.let { track ->
        TrackActionsHost(
            track = track,
            library = library,
            player = player,
            onDismiss = { optionsTrack = null },
            onOpenPlayer = onOpenPlayer,
            onOpenEditor = onOpenEditor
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
