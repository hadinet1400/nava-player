package ir.nava.player.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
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
 * Bottom sheet for a video: play, share with another app, or delete the
 * file from the phone. Deletion asks for confirmation first.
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

    val deleteMedia = rememberMediaDeleter { removed ->
        if (removed) library.refresh()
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
                text = "حذف، فایل را از حافظهٔ گوشی پاک می‌کند و قابل بازگشت نیست.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
