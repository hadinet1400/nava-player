package ir.nava.player.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.nava.player.data.VideoItem
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.util.formatDuration

/**
 * Bottom sheet for a video: play, edit, share, move to another folder or
 * delete the file from the phone. Deletion and moving ask for confirmation
 * first (the system dialog on Android 11 and newer).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoActionsHost(
    video: VideoItem,
    library: LibraryViewModel,
    onDismiss: () -> Unit,
    onPlay: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var choosingFolder by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val deleteMedia = rememberMediaDeleter { removed ->
        statusMessage = if (removed) "ویدیو از گوشی حذف شد." else "حذف انجام نشد."
        if (removed) library.refresh()
    }
    val moveMedia = rememberMediaMover { moved ->
        statusMessage = if (moved) "ویدیو به پوشهٔ جدید منتقل شد." else "انتقال انجام نشد."
        if (moved) library.refresh()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            if (choosingFolder) {
                MoveDestinationList(
                    isVideo = true,
                    title = video.title,
                    onCancel = { choosingFolder = false },
                    onMove = { path ->
                        choosingFolder = false
                        onDismiss()
                        moveMedia(video.uri, path)
                        statusMessage = "در حال انتقال ویدیو…"
                    }
                )
            } else {
                SheetTitle(
                    title = video.title,
                    subtitle = "${formatDuration(video.durationMs)} · ${video.folder}"
                )

                SheetOptionRow(
                    label = "پخش ویدیو",
                    selected = false,
                    onClick = {
                        onDismiss()
                        onPlay(video)
                    }
                )
                SheetOptionRow(
                    label = "ویرایش ویدیو",
                    selected = false,
                    onClick = {
                        onDismiss()
                        runCatching {
                            context.startActivity(
                                ir.nava.player.ui.editor.VideoEditorActivity.intent(
                                    context = context,
                                    uri = video.uri,
                                    title = video.title,
                                    durationMs = video.durationMs
                                )
                            )
                        }
                    }
                )
                SheetOptionRow(
                    label = "انتقال به پوشه (مثلاً Movies)",
                    selected = false,
                    onClick = { choosingFolder = true }
                )
                SheetOptionRow(
                    label = "هم‌رسانی",
                    selected = false,
                    onClick = {
                        shareMedia(
                            context = context,
                            uri = video.uri,
                            mimeType = "video/*",
                            title = video.title
                        )
                        onDismiss()
                    }
                )
                SheetOptionRow(
                    label = "حذف از گوشی",
                    selected = false,
                    danger = true,
                    onClick = { confirmDelete = true }
                )

                Spacer(Modifier.height(6.dp))
                Text(
                    text = statusMessage ?: "حذف، فایل را از حافظهٔ گوشی پاک می‌کند و قابل بازگشت نیست.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف از گوشی") },
            text = {
                Text(
                    "ویدیوی «${video.title}» از حافظهٔ گوشی حذف می‌شود و قابل بازگشت نیست. مطمئنی؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    deleteMedia(video.uri)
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
