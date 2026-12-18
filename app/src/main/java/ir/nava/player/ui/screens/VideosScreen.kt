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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.nava.player.data.VideoItem
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.EmptyState
import ir.nava.player.ui.components.VideoActionsHost
import ir.nava.player.ui.components.VideoCard
import ir.nava.player.ui.video.faDigits

@Composable
fun VideosScreen(
    library: LibraryViewModel,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val videos by library.videos.collectAsState()
    var folder by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var optionsVideo by remember { mutableStateOf<VideoItem?>(null) }

    val folders = remember(videos) { videos.map { it.folder }.distinct().sorted() }
    val filtered = remember(videos, folder, query) {
        val q = query.trim()
        videos.filter { video ->
            (folder == null || video.folder == folder) &&
                (q.isEmpty() || video.title.contains(q, ignoreCase = true) ||
                    video.folder.contains(q, ignoreCase = true))
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "کتابخانهٔ ویدیو",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${faDigits(videos.size.toString())} ویدیو در گوشی",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { library.refresh() },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("اسکن", style = MaterialTheme.typography.labelMedium)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("جست‌وجوی نام یا پوشه…") },
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "پاک کردن جست‌وجو"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))

        if (folders.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = folder == null,
                        onClick = { folder = null },
                        label = { Text("همه") }
                    )
                }
                folders.forEach { name ->
                    item {
                        FilterChip(
                            selected = folder == name,
                            onClick = { folder = if (folder == name) null else name },
                            label = { Text(name) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (filtered.isEmpty()) {
            if (videos.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Videocam,
                    title = "ویدیویی پیدا نشد",
                    subtitle = "فایل‌های تصویری روی گوشی نیست. ویدیوها را در پوشه Movies بگذار و دوباره اسکن کن.",
                    actionText = "اسکن دوباره",
                    onAction = { library.refresh() }
                )
            } else {
                EmptyState(
                    icon = Icons.Filled.Search,
                    title = "نتیجه‌ای پیدا نشد",
                    subtitle = "نام دیگری را جست‌وجو کن یا پوشهٔ «همه» را انتخاب کن.",
                    actionText = "پاک کردن فیلترها",
                    onAction = {
                        query = ""
                        folder = null
                    }
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        onClick = { onOpenVideo(video, filtered) },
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
            onPlay = { video -> onOpenVideo(video, filtered) }
        )
    }
}
