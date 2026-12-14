package ir.nava.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.nava.player.data.LinkEntry
import ir.nava.player.data.StreamPlaylist
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.theme.LocalNavaGradient
import ir.nava.player.ui.theme.LocalOnNavaGradient
import ir.nava.player.ui.theme.NavaColors
import ir.nava.player.ui.video.VideoPlayerActivity
import kotlinx.coroutines.launch

private val linkFilters = listOf(
    "all" to "همه",
    LinkEntry.KIND_AUDIO to "صدا",
    LinkEntry.KIND_VIDEO to "ویدیو",
    LinkEntry.KIND_HLS to "پخش زنده",
    LinkEntry.KIND_DASH to "DASH"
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

    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var confirmClear by remember { mutableStateOf(false) }

    val trimmed = input.trim()
    val kind = remember(trimmed) {
        if (trimmed.isBlank()) null else LinkEntry.detectKind(trimmed)
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    val scope = rememberCoroutineScope()

    fun startStream(url: String, title: String, entryKind: String) {
        error = null
        val entry = LinkEntry(url = url, title = title, kind = entryKind)
        library.addLink(entry)
        if (entryKind == LinkEntry.KIND_AUDIO) {
            player.playUrl(url, title)
            onOpenPlayer()
        } else {
            context.startActivity(VideoPlayerActivity.intentForUrl(context, url, title))
        }
    }

    fun play(url: String, title: String, entryKind: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            error = "لینک باید با http یا https شروع شود."
            return
        }
        // Radio stations hand out a small .pls/.xspf/.m3u file; open it first.
        if (StreamPlaylist.isPlaylistFile(url)) {
            scope.launch {
                val resolved = StreamPlaylist.resolve(url)
                if (resolved == null) {
                    error = "این فایل پلی‌لیست خوانده نشد."
                } else {
                    startStream(
                        resolved,
                        LinkEntry.titleFor(resolved).ifBlank { title },
                        LinkEntry.detectKind(resolved)
                    )
                }
            }
            return
        }
        startStream(url, title, entryKind)
    }

    fun save(url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            error = "لینک باید با http یا https شروع شود."
            return
        }
        error = null
        library.addLink(
            LinkEntry(
                url = url,
                title = LinkEntry.titleFor(url),
                kind = kind ?: LinkEntry.detectKind(url)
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
                    text = "لینک مستقیم آهنگ یا فیلم را بچسبان و همان‌جا پخش کن.",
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
                                IconButton(onClick = { input = "" }) {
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
                                    input = text
                                    error = null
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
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
                            text = LinkEntry.titleFor(trimmed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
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
                                if (trimmed.isBlank()) {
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
                            .clickable(enabled = trimmed.isNotBlank()) {
                                play(
                                    url = trimmed,
                                    title = LinkEntry.titleFor(trimmed),
                                    entryKind = kind ?: LinkEntry.KIND_VIDEO
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = LocalOnNavaGradient.current
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (kind == LinkEntry.KIND_AUDIO) "پخش صدا" else "پخش ویدیو",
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
                        onClick = { openExternal(trimmed) }
                    )
                    SmallAction(
                        icon = Icons.Filled.ContentCopy,
                        label = "کپی",
                        enabled = trimmed.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = { copy(trimmed) }
                    )
                    SmallAction(
                        icon = Icons.Filled.Share,
                        label = "هم‌رسانی",
                        enabled = trimmed.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            share(trimmed, LinkEntry.titleFor(trimmed))
                        }
                    )
                }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "لینک مستقیم فایل صوتی (MP3، M4A، FLAC، OGG) یا ویدیویی (MP4، MKV، WebM، MOV)، پخش‌های HLS با پسوند m3u8 یا DASH با پسوند mpd، و پلی‌لیست‌های رادیو با پسوند pls، xspf یا m3u. لینک صفحه‌های وب مثل یوتیوب مستقیم نیست و پخش نمی‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        text = "${links.size} لینک",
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
                onPlay = { play(entry.url, entry.title, entry.kind) },
                onCopy = { copy(entry.url) },
                onShare = { share(entry.url, entry.title) },
                onOpenExternal = { openExternal(entry.url) },
                onDelete = { library.removeLink(entry.url) }
            )
        }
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

@Composable
private fun LinkRow(
    entry: LinkEntry,
    onPlay: () -> Unit,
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
                text = entry.url,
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
                    text = { Text("پخش") },
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = {
                        menu = false
                        onPlay()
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
    else -> "فایل ویدیویی"
}
