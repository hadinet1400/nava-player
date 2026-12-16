package ir.nava.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.nava.player.data.AudioTrack
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsHost(
    track: AudioTrack,
    library: LibraryViewModel,
    player: PlayerViewModel,
    onDismiss: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenEditor: (AudioTrack) -> Unit
) {
    val playlists by library.playlists.collectAsState()
    val favorites by library.favorites.collectAsState()
    val isFavorite = favorites.contains(track.id)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleteMessage by remember { mutableStateOf<String?>(null) }
    var showLyrics by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var choosingFolder by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val deleteMedia = rememberMediaDeleter { removed ->
        deleteMessage = if (removed) "فایل از گوشی حذف شد." else "حذف انجام نشد."
        if (removed) {
            library.refresh()
        }
    }
    val moveMedia = rememberMediaMover { moved ->
        deleteMessage = if (moved) "آهنگ به پوشهٔ جدید منتقل شد." else "انتقال انجام نشد."
        if (moved) {
            library.refresh()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            if (choosingFolder) {
                MoveDestinationList(
                    isVideo = false,
                    title = track.title,
                    onCancel = { choosingFolder = false },
                    onMove = { path ->
                        choosingFolder = false
                        onDismiss()
                        moveMedia(track.uri, path)
                    }
                )
            } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArt(track.artworkUri.toString(), size = 56.dp, corner = 12.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            ActionRow(Icons.Filled.PlayArrow, "پخش") {
                player.playTrack(track)
                onDismiss()
                onOpenPlayer()
            }
            ActionRow(Icons.Filled.SkipNext, "پخش بعدی") {
                player.playNext(track)
                onDismiss()
            }
            ActionRow(Icons.Filled.QueueMusic, "افزودن به صف پخش") {
                player.addToQueue(track)
                onDismiss()
            }
            ActionRow(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها"
            ) {
                library.toggleFavorite(track.id)
            }
            ActionRow(Icons.Filled.Lyrics, "متن آهنگ") {
                showLyrics = true
            }
            ActionRow(Icons.Filled.Tag, "ویرایش تگ (عنوان، شماره ترک…)") {
                showTags = true
            }
            ActionRow(Icons.Filled.Edit, "ویرایش آهنگ") {
                onDismiss()
                onOpenEditor(track)
            }
            ActionRow(Icons.Filled.DriveFileMove, "انتقال به پوشه (مثلاً Music)") {
                choosingFolder = true
            }
            ActionRow(Icons.Filled.Share, "هم‌رسانی") {
                shareMedia(
                    context = context,
                    uri = track.uri,
                    mimeType = track.mimeType.ifBlank { "audio/*" },
                    title = track.title
                )
                onDismiss()
            }
            ActionRow(Icons.Filled.VisibilityOff, "پنهان کردن از کتابخانه") {
                library.hideTrack(track.id)
                onDismiss()
            }
            ActionRow(Icons.Filled.Delete, "حذف از گوشی", danger = true) {
                confirmDelete = true
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            Text(
                text = "افزودن به پلی‌لیست",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))

            playlists.forEach { playlist ->
                val contains = playlist.trackIds.contains(track.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (contains) {
                                library.removeFromPlaylist(playlist.name, track.id)
                            } else {
                                library.addToPlaylist(playlist.name, track.id)
                            }
                        }
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (contains) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (contains) Icons.Filled.Check else Icons.Filled.PlaylistAdd,
                            contentDescription = null,
                            tint = if (contains) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${playlist.trackIds.size} آهنگ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ActionRow(Icons.Filled.Add, "پلی‌لیست جدید") {
                newPlaylistName = ""
                showCreateDialog = true
            }

            if (deleteMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = deleteMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            }
        }
    }

    if (showTags) {
        TagEditorSheet(
            tracks = listOf(track),
            library = library,
            onDismiss = { showTags = false }
        )
    }

    if (showLyrics) {
        LyricsHost(
            track = track,
            library = library,
            player = player,
            onDismiss = { showLyrics = false }
        )
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("پلی‌لیست جدید") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("نام پلی‌لیست") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newPlaylistName.trim()
                        if (name.isNotEmpty() && library.createPlaylist(name)) {
                            library.addToPlaylist(name, track.id)
                        }
                        showCreateDialog = false
                    }
                ) { Text("ساختن") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف از گوشی") },
            text = {
                Text(
                    "فایل «${track.title}» از حافظهٔ گوشی حذف می‌شود و قابل بازگشت نیست. " +
                        "مطمئنی؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    deleteMedia(track.uri)
                    onDismiss()
                }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (danger) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (danger) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface
        )
    }
}
