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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.ui.AspectRatioFrameLayout
import ir.nava.player.util.formatSpeed
import java.util.Locale

/**
 * Quick control centre for the video player: sleep timer, repeat mode, skip
 * interval, speed, picture controls (mirror, rotation, crop, zoom), common
 * tools and a link to the full settings sheet. Every group wraps to the next
 * line instead of scrolling sideways, so nothing is cut off at the edges.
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
    autoNext: Boolean,
    onAutoNext: (Boolean) -> Unit,
    hasNext: Boolean,
    hasPrevious: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    queueIndex: Int,
    queueSize: Int,
    skipMs: Int,
    onSkipMs: (Int) -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    mirrorH: Boolean,
    mirrorV: Boolean,
    onMirrorH: (Boolean) -> Unit,
    onMirrorV: (Boolean) -> Unit,
    rotation: Int,
    onRotation: (Int) -> Unit,
    resizeMode: Int,
    onResizeMode: (Int) -> Unit,
    zoom: Float,
    onZoom: (Float) -> Unit,
    onResetPicture: () -> Unit,
    onCapture: () -> Unit,
    onInfo: () -> Unit,
    onPip: () -> Unit,
    onEditor: () -> Unit,
    onOpenWith: () -> Unit,
    castActiveName: String?,
    onCast: () -> Unit,
    onScreenCast: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "امکانات بیشتر",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(14.dp))

            // ---------- sleep timer ----------
            MoreLabel("تایمر خواب")
            ChipFlow {
                listOf(
                    0 to "خاموش",
                    15 to "۱۵ دقیقه",
                    30 to "۳۰ دقیقه",
                    60 to "۶۰ دقیقه",
                    90 to "۹۰ دقیقه"
                ).forEach { (minutes, label) ->
                    MoreChip(
                        label = label,
                        selected = !sleepAtEnd && sleepMinutes == minutes,
                        onClick = { onPickSleep(minutes, false) }
                    )
                }
                MoreChip(
                    label = "پایان ویدیو",
                    selected = sleepAtEnd,
                    onClick = { onPickSleep(0, true) }
                )
            }
            when {
                sleepAtEnd -> MoreStatus("با تمام شدن ویدیو پخش متوقف می‌شود.")
                sleepRemaining > 0 -> Text(
                    text = "باقی‌مانده: " + faDigits(
                        String.format(Locale.US, "%02d:%02d", sleepRemaining / 60, sleepRemaining % 60)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            MoreDivider()

            // ---------- repeat + next video ----------
            MoreLabel(
                "تکرار و ویدیوی بعدی",
                trailing = if (queueSize > 1) {
                    "${faDigits((queueIndex + 1).toString())} از ${faDigits(queueSize.toString())}"
                } else null
            )
            ChipFlow {
                MoreChip(
                    label = "بدون تکرار",
                    selected = !repeatOne,
                    onClick = { onRepeatOne(false) }
                )
                MoreChip(
                    label = "تکرار همین ویدیو",
                    selected = repeatOne,
                    onClick = { onRepeatOne(true) }
                )
                MoreChip(
                    label = "پخش خودکار ویدیوی بعدی",
                    selected = autoNext,
                    onClick = { onAutoNext(!autoNext) }
                )
            }
            if (queueSize > 1) {
                Spacer(Modifier.height(8.dp))
                ChipFlow {
                    MoreChip(
                        label = "ویدیوی قبلی",
                        selected = false,
                        onClick = onPrevious
                    )
                    MoreChip(
                        label = "ویدیوی بعدی",
                        selected = false,
                        onClick = onNext
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            MoreLabel("پرش زمانی (دو لمس و دکمه‌های جلو/عقب)")
            ChipFlow {
                listOf(
                    5_000 to "۵ ثانیه",
                    10_000 to "۱۰ ثانیه",
                    15_000 to "۱۵ ثانیه",
                    30_000 to "۳۰ ثانیه",
                    60_000 to "۶۰ ثانیه"
                ).forEach { (ms, label) ->
                    MoreChip(
                        label = label,
                        selected = skipMs == ms,
                        onClick = { onSkipMs(ms) }
                    )
                }
            }

            MoreDivider()

            // ---------- speed ----------
            MoreLabel("سرعت پخش", trailing = formatSpeed(speed))
            ChipFlow {
                listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f).forEach { option ->
                    MoreChip(
                        label = formatSpeed(option),
                        selected = speed == option,
                        onClick = { onSpeed(option) }
                    )
                }
            }

            MoreDivider()

            // ---------- picture ----------
            MoreLabel("تصویر")
            PanelLabel("آینه")
            ChipFlow {
                MoreChip(
                    label = "قرینهٔ افقی",
                    selected = mirrorH,
                    onClick = { onMirrorH(!mirrorH) }
                )
                MoreChip(
                    label = "قرینهٔ عمودی",
                    selected = mirrorV,
                    onClick = { onMirrorV(!mirrorV) }
                )
            }
            Spacer(Modifier.height(10.dp))
            PanelLabel("چرخش")
            ChipFlow {
                listOf(
                    0 to "۰°",
                    90 to "۹۰°",
                    180 to "۱۸۰°",
                    270 to "۲۷۰°"
                ).forEach { (degrees, label) ->
                    MoreChip(
                        label = label,
                        selected = rotation == degrees,
                        onClick = { onRotation(degrees) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            PanelLabel("نسبت تصویر")
            ChipFlow {
                listOf(
                    AspectRatioFrameLayout.RESIZE_MODE_FIT to "اصلی",
                    AspectRatioFrameLayout.RESIZE_MODE_FILL to "پر کردن",
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "برش"
                ).forEach { (mode, label) ->
                    MoreChip(
                        label = label,
                        selected = resizeMode == mode,
                        onClick = { onResizeMode(mode) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            PanelLabel("بزرگ‌نمایی")
            ChipFlow {
                listOf(1f, 1.25f, 1.5f, 2f).forEach { option ->
                    MoreChip(
                        label = formatSpeed(option),
                        selected = zoom == option,
                        onClick = { onZoom(option) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            ChipFlow {
                MoreChip(
                    label = "بازنشانی تصویر",
                    selected = false,
                    onClick = onResetPicture
                )
            }

            MoreDivider()

            // ---------- tools ----------
            MoreLabel("ابزارها")
            ChipFlow {
                if (hasNext) ToolChip("ویدیوی بعدی", Icons.Filled.SkipNext, onNext)
                if (hasPrevious) ToolChip("ویدیوی قبلی", Icons.Filled.SkipPrevious, onPrevious)
                ToolChip("عکس از فریم", Icons.Filled.CameraAlt, onCapture)
                ToolChip("اطلاعات ویدیو", Icons.Filled.Info, onInfo)
                ToolChip("تصویر در تصویر", Icons.Filled.PictureInPictureAlt, onPip)
                ToolChip("ویرایش ویدیو", Icons.Filled.Edit, onEditor)
                ToolChip(
                    if (castActiveName != null) "ارسال به تلویزیون (فعال: $castActiveName)"
                    else "ارسال به تلویزیون (Wi‑Fi)",
                    Icons.Filled.Cast,
                    onCast
                )
                ToolChip("بازتاب صفحه (Smart View)", Icons.Filled.ScreenShare, onScreenCast)
                ToolChip("باز کردن با برنامهٔ دیگر", Icons.Filled.OpenInNew, onOpenWith)
                ToolChip("تنظیمات کامل", Icons.Filled.Settings, onOpenSettings)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        content()
    }
}

@Composable
private fun MoreChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    )
}

@Composable
private fun ToolChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    )
}

@Composable
private fun MoreLabel(text: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PanelLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun MoreStatus(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun MoreDivider() {
    Spacer(Modifier.height(16.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    )
    Spacer(Modifier.height(14.dp))
}
