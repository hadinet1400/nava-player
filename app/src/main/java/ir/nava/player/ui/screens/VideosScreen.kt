package ir.nava.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.nava.player.data.VideoItem
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.EmptyState
import ir.nava.player.ui.components.VideoActionsHost
import ir.nava.player.ui.components.VideoCard

@Composable
fun VideosScreen(
    library: LibraryViewModel,
    onOpenVideo: (VideoItem) -> Unit
) {
    val videos by library.videos.collectAsState()
    var folder by remember { mutableStateOf<String?>(null) }
    var optionsVideo by remember { mutableStateOf<VideoItem?>(null) }

    val folders = remember(videos) { listOf("همه") + videos.map { it.folder }.distinct().sorted() }
    val filtered = remember(videos, folder) {
        if (folder == null) videos else videos.filter { it.folder == folder }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Column {
                Text(
                    text = "کتابخانهٔ ویدیو",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${videos.size} ویدیو در گوشی",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (folders.size > 2) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                folders.forEach { name ->
                    item {
                        FilterChip(
                            selected = (name == "همه" && folder == null) || folder == name,
                            onClick = { folder = if (name == "همه") null else name },
                            label = { Text(name) }
                        )
                    }
                }            }
            Spacer(Modifier.height(8.dp))
        }

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Videocam,
                title = "ویدیویی پیدا نشد",
                subtitle = "فایل‌های تصویری روی گوشی نیست. ویدیوها را در پوشه Movies بگذار و دوباره اسکن کن.",
                actionText = "اسکن دوباره",
                onAction = { library.refresh() }
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(filtered, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        onClick = { onOpenVideo(video) },
                        onMore = { optionsVideo = video }
                    )
                }
            }
        }
    }

    optionsVideo?.let { video ->
        VideoActionsHost(
            video = video,
            library = library,
            onDismiss = { optionsVideo = null },
            onPlay = onOpenVideo
        )
    }
}
