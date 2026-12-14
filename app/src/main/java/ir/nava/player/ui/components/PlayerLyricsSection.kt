package ir.nava.player.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.nava.player.data.AudioTrack
import ir.nava.player.ui.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The lyrics block that lives inside the player, under the track title:
 * a single row that opens and closes, like the MIUI player. When there is
 * no text yet it offers "افزودن"; otherwise it shows the lyrics, highlights
 * the line being sung and allows editing right there.
 */
@Composable
fun PlayerLyricsSection(
    track: AudioTrack?,
    library: LibraryViewModel,
    positionMs: Long,
    onColor: Color,
    mutedColor: Color,
    panelColor: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var expanded by remember(track?.id) { mutableStateOf(false) }
    var loading by remember(track?.id) { mutableStateOf(false) }
    var custom by remember(track?.id) { mutableStateOf(track?.let { library.lyricsFor(it) }) }
    var embedded by remember(track?.id) { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(track?.id) {
        val current = track ?: return@LaunchedEffect
        if (custom != null) return@LaunchedEffect
        loading = true
        embedded = withContext(Dispatchers.IO) { LyricsReader.read(context, current.uri) }
        loading = false
    }

    val shown = custom ?: embedded
    val lines = remember(shown) { shown?.let { parseLyrics(it) }.orEmpty() }
    val synced = lines.any { it.timeMs != null }
    val activeIndex = if (synced) activeLyricIndex(lines, positionMs) else -1
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "lyricsChevron")

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val current = track ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull()
        if (!text.isNullOrBlank()) {
            library.saveLyrics(current.id, text)
            custom = library.lyricsFor(current)
            expanded = true
        }
    }

    fun openEditor() {
        draft = shown.orEmpty()
        editing = true
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Collapsed header row, centred like the reference player.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = track != null) { expanded = !expanded }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    track == null -> "متن ترانه‌ای برای این آهنگ نیست"
                    loading -> "در حال خواندن متن…"
                    lines.isEmpty() -> "بدون متن ترانه"
                    else -> "متن ترانه"
                },
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            if (lines.isEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.18f))
                        .clickable(enabled = track != null) { openEditor() }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "افزودن",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.ExpandLess,
                    contentDescription = if (expanded) "بستن متن" else "باز کردن متن",
                    tint = mutedColor,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevron)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded && track != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(panelColor)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (custom != null) "متن نوشتهٔ تو" else "متن داخل فایل",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { openEditor() }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "ویرایش متن",
                            tint = onColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { importer.launch(arrayOf("text/plain", "*/*")) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileOpen,
                            contentDescription = "افزودن از فایل",
                            tint = onColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else if (lines.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "برای این آهنگ متنی نیست",
                            style = MaterialTheme.typography.bodySmall,
                            color = onColor
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "بنویس یا فایل .lrc اضافه کن",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        lines.forEachIndexed { index, line ->
                            val active = synced && index == activeIndex
                            Text(
                                text = line.text.ifBlank { " " },
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    active -> accent
                                    synced -> onColor.copy(alpha = 0.55f)
                                    else -> onColor
                                },
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(if (shown == null) "نوشتن متن آهنگ" else "ویرایش متن آهنگ") },
            text = {
                Column {
                    Text(
                        text = "برای هم‌خوانی خودکار، هر خط را با زمان شروع مثل [01:23.45] آغاز کن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("متن آهنگ…") },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val current = track ?: return@TextButton
                    library.saveLyrics(current.id, draft)
                    custom = library.lyricsFor(current)
                    editing = false
                    expanded = true
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text("انصراف") }
            }
        )
    }
}
