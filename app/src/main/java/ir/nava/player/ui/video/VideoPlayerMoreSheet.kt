package ir.nava.player.ui.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ir.nava.player.util.formatSpeed
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Quick control centre for the video player: sleep timer, repeat mode, skip
 * interval, picture mirroring, common tools and a fast speed picker. Longer
 * settings stay in the full settings sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VideoPlayerMoreSheet(
    accent: Color,
    sleepMinutes: Int,
    sleepRemaining: Int,
    sleepAtEnd: Boolean,
    onPickSleep: (minutes: Int, atEnd: Boolean) -> Unit,
    repeatOne: Boolean,
    onRepeatOne: (Boolean) -> Unit,
    skipMs: Int,
    onSkipMs: (Int) -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    mirrorH: Boolean,
    mirrorV: Boolean,
    onMirrorH: (Boolean) -> Unit,
    onMirrorV: (Boolean) -> Unit,
    onResetPicture: () -> Unit,
    onCapture: () -> Unit,
    onInfo: () -> Unit,
    onPip: () -> Unit,
    onEditor: () -> Unit,
    onOpenWith: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1A1F2A)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "امکانات بیشتر",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(Modifier.height(14.dp))

            // ---------- sleep timer ----------
            MoreLabel("تایمر خواب")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0 to "خاموش", 15 to "۱۵ دقیقه", 30 to "۳۰ دقیقه", 60 to "۶۰ دقیقه", 90 to "۹۰ دقیقه")) { (minutes, label) ->
                    FilterChip(
                        selected = !sleepAtEnd && sleepMinutes == minutes,
                        onClick = { onPickSleep(minutes, false) },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = sleepAtEnd,
                    onClick = { onPickSleep(0, true) },
                    label = { Text("پایان ویدیو") }
                )
                when {
                    sleepAtEnd -> Text(
                        text = "با تمام شدن ویدیو پخش متوقف می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    sleepRemaining > 0 -> Text(
                        text = "باقی‌مانده: " + faDigits(
                            String.format(Locale.US, "%02d:%02d", sleepRemaining / 60, sleepRemaining % 60)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = accent
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            MoreDivider()
            Spacer(Modifier.height(14.dp))

            // ---------- repeat ----------
            MoreLabel("تکرار")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !repeatOne,
                    onClick = { onRepeatOne(false) },
                    label = { Text("بدون تکرار") }
                )
                FilterChip(
                    selected = repeatOne,
                    onClick = { onRepeatOne(true) },
                    label = { Text("تکرار همین ویدیو") }
                )
            }

            Spacer(Modifier.height(14.dp))
            MoreLabel("پرش زمانی (دو لمس و دکمه‌های جلو/عقب)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(5_000 to "۵ ثانیه", 10_000 to "۱۰ ثانیه", 15_000 to "۱۵ ثانیه", 30_000 to "۳۰ ثانیه", 60_000 to "۶۰ ثانیه")) { (ms, label) ->
                    FilterChip(
                        selected = skipMs == ms,
                        onClick = { onSkipMs(ms) },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            MoreDivider()
            Spacer(Modifier.height(14.dp))

            // ---------- speed ----------
            MoreLabel("سرعت پخش")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)) { option ->
                    FilterChip(
                        selected = speed == option,
                        onClick = { onSpeed(option) },
                        label = { Text(formatSpeed(option)) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            MoreDivider()
            Spacer(Modifier.height(14.dp))

            // ---------- picture ----------
            MoreLabel("تصویر")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mirrorH,
                    onClick = { onMirrorH(!mirrorH) },
                    label = { Text("قرینهٔ افقی") }
                )
                FilterChip(
                    selected = mirrorV,
                    onClick = { onMirrorV(!mirrorV) },
                    label = { Text("قرینهٔ عمودی") }
                )
                FilterChip(
                    selected = false,
                    onClick = onResetPicture,
                    label = { Text("بازنشانی") }
                )
            }

            Spacer(Modifier.height(16.dp))
            MoreDivider()
            Spacer(Modifier.height(14.dp))

            // ---------- tools ----------
            MoreLabel("ابزارها")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = onCapture,
                    label = { Text("عکس از فریم") }
                )
                FilterChip(
                    selected = false,
                    onClick = onInfo,
                    label = { Text("اطلاعات ویدیو") }
                )
                FilterChip(
                    selected = false,
                    onClick = onPip,
                    label = { Text("تصویر در تصویر") }
                )
                FilterChip(
                    selected = false,
                    onClick = onEditor,
                    label = { Text("ویرایش ویدیو") }
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenWith,
                    label = { Text("باز کردن با برنامهٔ دیگر") }
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenSettings,
                    label = { Text("تنظیمات کامل") }
                )
            }
        }
    }
}

@Composable
private fun MoreLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun MoreDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.10f))
    )
}
