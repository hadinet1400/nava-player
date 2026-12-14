package ir.nava.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.nava.player.data.AudioTrack
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.EmptyState
import ir.nava.player.ui.components.TrackActionsHost
import ir.nava.player.ui.components.TrackRow

@Composable
fun PlaylistScreen(
    name: String,
    library: LibraryViewModel,
    player: PlayerViewModel,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenEditor: (AudioTrack) -> Unit
) {
    val playlists by library.playlists.collectAsState()
    val favorites by library.favorites.collectAsState()
    val playlist = remember(playlists, name) { playlists.firstOrNull { it.name == name } }
    val tracks = remember(playlist, library) {
        playlist?.let { library.playlistTracks(it) } ?: emptyList()
    }
    var optionsTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val playlistNow = playlists.firstOrNull { it.name == name }
        val body = playlistNow?.let { library.exportM3u(it) }.orEmpty()
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(body.toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
        exportMessage = if (ok) "پلی‌لیست با فرمت M3U ذخیره شد" else "ذخیره ناموفق بود"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        exportMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowForward,
                    contentDescription = "بازگشت"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${tracks.size} آهنگ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    if (tracks.isNotEmpty()) {
                        player.playTracks(tracks, 0)
                        onOpenPlayer()
                    }
                },
                enabled = tracks.isNotEmpty()
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "پخش همه",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(onClick = { exportLauncher.launch("$name.m3u") }) {
                Icon(
                    imageVector = Icons.Filled.IosShare,
                    contentDescription = "خروجی M3U"
                )
            }
            IconButton(onClick = { showDeleteDialog = true }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "حذف پلی‌لیست",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (tracks.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.QueueMusic,
                title = "این پلی‌لیست خالی است",
                subtitle = "از منوی هر آهنگ، «افزودن به پلی‌لیست» را انتخاب کن."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isFavorite = favorites.contains(track.id),
                        onClick = {
                            player.playTracks(tracks, index)
                            onOpenPlayer()
                        },
                        onLongClick = { optionsTrack = track },
                        onMore = { optionsTrack = track },
                        modifier = Modifier.padding(horizontal = 12.dp)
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

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("حذف پلی‌لیست") },
            text = { Text("پلی‌لیست «$name» حذف شود؟ آهنگ‌ها روی گوشی می‌مانند.") },
            confirmButton = {
                TextButton(onClick = {
                    library.deletePlaylist(name)
                    showDeleteDialog = false
                    onBack()
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("انصراف") }
            }
        )
    }
}
