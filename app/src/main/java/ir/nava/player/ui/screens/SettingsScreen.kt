package ir.nava.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.nava.player.BuildConfig
import ir.nava.player.data.LibraryStore
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.EqualizerPanel

@Composable
fun SettingsScreen(library: LibraryViewModel) {
    val themeMode by library.themeMode.collectAsState()
    val tracks by library.tracks.collectAsState()
    val videos by library.videos.collectAsState()
    val loading by library.loading.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "تنظیمات",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "نوا، ساده و بی‌دردسر",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(20.dp))
        SettingsCard(title = "ظاهر برنامه") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip("سیستم", themeMode == LibraryStore.THEME_SYSTEM) {
                    library.setTheme(LibraryStore.THEME_SYSTEM)
                }
                ThemeChip("تیره", themeMode == LibraryStore.THEME_DARK) {
                    library.setTheme(LibraryStore.THEME_DARK)
                }
                ThemeChip("روشن", themeMode == LibraryStore.THEME_LIGHT) {
                    library.setTheme(LibraryStore.THEME_LIGHT)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "صدا") {
            EqualizerPanel()
        }

        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "کتابخانه") {
            Text(
                text = "${tracks.size} آهنگ و ${videos.size} ویدیو روی گوشی پیدا شد.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            ActionRow(
                icon = Icons.Filled.Refresh,
                label = if (loading) "در حال اسکن…" else "اسکن دوباره کتابخانه",
                onClick = { if (!loading) library.refresh() }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ActionRow(
                icon = Icons.Filled.History,
                label = "پاک کردن تاریخچه پخش",
                onClick = { library.clearHistory() }
            )
        }

        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "درباره نوا") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "نسخه ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "نوا پلیر بومی اندروید با موتور ExoPlayer است. همه‌چیز روی خود گوشی انجام می‌شود و هیچ فایلی جایی آپلود نمی‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "فرمت‌های پشتیبانی‌شده",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "صدا: MP3، M4A/AAC، FLAC، WAV، OGG/Opus، AMR\n" +
                    "ویدیو: MP4، MKV، WebM، MOV، 3GP، HLS، TS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "ساخته‌شده با ❤ برای گوش دادن بهتر",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(22.dp)
            )
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = 18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ir.nava.player.ui.theme.NavaColors.Teal)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) }
    )
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
