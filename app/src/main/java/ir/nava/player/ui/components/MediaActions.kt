package ir.nava.player.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Opens the system share sheet for a song or video. */
fun shareMedia(context: Context, uri: Uri, mimeType: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "هم‌رسانی"))
    }
}

/**
 * Returns a function that deletes a media file from the phone.
 *
 * Android 11 and newer requires the user to confirm the deletion through a
 * system dialog, so the call may complete asynchronously. [onResult] tells
 * whether the file was actually removed.
 */
@Composable
fun rememberMediaDeleter(onResult: (Boolean) -> Unit): (Uri) -> Unit {
    val context = LocalContext.current
    val resolver = context.contentResolver
    var pending by remember { mutableStateOf<Uri?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val uri = pending
        pending = null
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            // Some devices report success without deleting; verify.
            val stillThere = runCatching {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)
                    ?.use { it.count > 0 } ?: false
            }.getOrDefault(false)
            onResult(!stillThere)
        } else {
            onResult(false)
        }
    }

    return { uri: Uri ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = runCatching {
                MediaStore.createDeleteRequest(resolver, listOf(uri))
            }.getOrNull()
            if (request != null) {
                pending = uri
                launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } else {
                onResult(false)
            }
        } else {
            val removed = runCatching { resolver.delete(uri, null, null) > 0 }
                .getOrDefault(false)
            onResult(removed)
        }
    }
}
