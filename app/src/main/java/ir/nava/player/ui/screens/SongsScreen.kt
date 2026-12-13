package ir.nava.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ir.nava.player.data.AudioTrack
import ir.nava.player.data.SortOrder
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.EmptyState
import ir.nava.player.ui.components.TrackActionsHost
import ir.nava.player.ui.components.TrackRow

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

    val filtered = remember(tracks, query, sort) {
        val base = if (query.isBlank()) {
            tracks
        } else {
            val q = query.trim().lowercase()
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
        when (sort) {
            SortOrder.TITLE -> base.sortedBy { it.title }
            SortOrder.ARTIST -> base.sortedBy { it.artist }
            SortOrder.NEWEST -> base.sortedByDescending { it.dateAdded }
            SortOrder.DURATION -> base.sortedByDescending { it.durationMs }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("جستجوی آهنگ، خواننده یا آلبوم") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${filtered.size} آهنگ",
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
                        modifier = Modifier.height(16.dp)
                    )
                }
            )
            DropdownMenu(
                expanded = sortMenu,
                onDismissRequest = { sortMenu = false }
            ) {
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

        Spacer(Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.MusicNote,
                title = if (query.isBlank()) "آهنگی پیدا نشد" else "نتیجه‌ای نیست",
                subtitle = if (query.isBlank()) {
                    "فایل‌های صوتی روی گوشی پیدا نشد."
                } else {
                    "عبارت دیگری را جستجو کن."
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(filtered, key = { _, track -> track.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isFavorite = favorites.contains(track.id),
                        onClick = {
                            player.playTracks(filtered, index)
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
