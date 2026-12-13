package ir.nava.player.ui.screens

import android.content.Intent
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.nava.player.BuildConfig
import ir.nava.player.data.LibraryStore
import ir.nava.player.security.AppLock
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.components.EqualizerPanel
import ir.nava.player.ui.components.SheetOptionRow
import ir.nava.player.ui.theme.PlayerStyle
import ir.nava.player.ui.theme.NavaAccents
import ir.nava.player.ui.theme.NavaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(library: LibraryViewModel, onOpenPrivacy: () -> Unit = {}) {
    val context = LocalContext.current
    val themeMode by library.themeMode.collectAsState()
    val accentId by library.accentId.collectAsState()
    val playerStyleId by library.playerStyle.collectAsState()
    val tracks by library.tracks.collectAsState()
    val videos by library.videos.collectAsState()
    val loading by library.loading.collectAsState()

    val lock = remember { AppLock(context) }
    var lockEnabled by remember { mutableStateOf(lock.isEnabled) }
    var biometricEnabled by remember { mutableStateOf(lock.biometricEnabled) }
    var autoLockSeconds by remember { mutableIntStateOf(lock.autoLockSeconds) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var enableAfterPin by remember { mutableStateOf(false) }
    var pinFirst by remember { mutableStateOf("") }
    var pinSecond by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember {
        BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "تنظیمات برنامه",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "ظاهر، صدا، حریم خصوصی و پشتیبانی",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "ظاهر برنامه") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

            Spacer(Modifier.height(14.dp))
            Text(
                text = "رنگ برنامه",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NavaAccents.forEach { accent ->
                    val selected = accent.id == accentId
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.primary, accent.secondary)
                                )
                            )
                            .clickable { library.setAccent(accent.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = accent.name,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = NavaAccents.firstOrNull { it.id == accentId }?.name ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))
            Text(
                text = "سبک پخش",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            PlayerStyle.entries.forEach { option ->
                SheetOptionRow(
                    label = option.label,
                    selected = playerStyleId == option.id,
                    onClick = { library.setPlayerStyle(option.id) }
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = PlayerStyle.fromId(playerStyleId).description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "حریم خصوصی") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "قفل برنامه",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (lockEnabled) "برای ورود، رمز یا اثر انگشت لازم است"
                        else "بدون قفل باز می‌شود",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = lockEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (lock.hasPin) {
                                lock.setEnabled(true)
                                lockEnabled = true
                            } else {
                                enableAfterPin = true
                                pinFirst = ""
                                pinSecond = ""
                                pinError = null
                                showPinDialog = true
                            }
                        } else {
                            lock.setEnabled(false)
                            lockEnabled = false
                        }
                    }
                )
            }

            if (lockEnabled) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "قفل اثر انگشت",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (biometricAvailable) {
                                "با انگشت یا چهره هم باز می‌شود"
                            } else {
                                "این گوشی حسگر اثر انگشت ثبت‌شده ندارد"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = biometricEnabled && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = {
                            biometricEnabled = it
                            lock.biometricEnabled = it
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "قفل دوباره پس از",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "فوری", 15 to "۱۵ ثانیه", 60 to "۱ دقیقه", 300 to "۵ دقیقه")
                        .forEach { (seconds, label) ->
                            FilterChip(
                                selected = autoLockSeconds == seconds,
                                onClick = {
                                    autoLockSeconds = seconds
                                    lock.autoLockSeconds = seconds
                                },
                                label = { Text(label) }
                            )
                        }
                }

                Spacer(Modifier.height(8.dp))
                ActionRow(
                    icon = Icons.Filled.Lock,
                    label = "تغییر رمز چهاررقمی",
                    onClick = {
                        enableAfterPin = false
                        pinFirst = ""
                        pinSecond = ""
                        pinError = null
                        showPinDialog = true
                    }
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "رمز فقط به‌صورت هش‌شده روی همین گوشی ذخیره می‌شود و جایی ارسال نمی‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            ActionRow(
                icon = Icons.Filled.PrivacyTip,
                label = "سیاست حریم خصوصی",
                onClick = onOpenPrivacy
            )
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
        SettingsCard(title = "درباره و پشتیبانی") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(
                            ir.nava.player.R.drawable.nava_logo
                        ),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "نوا پلیر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "نسخه ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "نوا پلیر یک پخش‌کنندهٔ ساده و سریع برای آهنگ و فیلم است. " +
                    "همه‌چیز روی گوشی خودت انجام می‌شود؛ هیچ فایلی جایی فرستاده نمی‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AboutButton(
                    icon = Icons.Filled.Info,
                    label = "درباره ما",
                    filled = false,
                    modifier = Modifier.weight(1f),
                    onClick = { showAbout = true }
                )
                AboutButton(
                    icon = Icons.Filled.SupportAgent,
                    label = "پشتیبانی",
                    filled = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            android.net.Uri.parse(SUPPORT_URL)
                        )
                        runCatching { context.startActivity(intent) }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "پشتیبانی در پیام‌رسان بله: ble.ir/majaziwc",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "ساخته‌شده با ❤ برای گوش دادن بهتر",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            icon = {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(
                        ir.nava.player.R.drawable.nava_logo
                    ),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(56.dp)
                )
            },
            title = { Text("نوا پلیر") },
            text = {
                Column {
                    Text(
                        text = "پخش‌کنندهٔ آهنگ و فیلم برای اندروید.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "نسخه ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "کارهایی که با نوا می‌توانی بکنی:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    listOf(
                        "گوش دادن به همهٔ آهنگ‌های گوشی، با اکولایزر و تایمر خواب",
                        "دیدن فیلم با زیرنویس، تغییر سرعت و تصویر در تصویر",
                        "برش آهنگ و تبدیل آن به MP3 یا M4A",
                        "پخش مستقیم از لینک، بدون دانلود",
                        "قفل برنامه با رمز و اثر انگشت"
                    ).forEach { line ->
                        Text(
                            text = "•  $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("باشه") }
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = {
                showPinDialog = false
                enableAfterPin = false
            },
            title = {
                Text(if (enableAfterPin) "ساختن رمز قفل" else "تغییر رمز قفل")
            },
            text = {
                Column {
                    Text(
                        text = "یک رمز چهاررقمی انتخاب کن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pinFirst,
                        onValueChange = { value ->
                            pinFirst = value.filter { it.isDigit() }.take(4)
                            pinError = null
                        },
                        label = { Text("رمز") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pinSecond,
                        onValueChange = { value ->
                            pinSecond = value.filter { it.isDigit() }.take(4)
                            pinError = null
                        },
                        label = { Text("تکرار رمز") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = pinError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        pinFirst.length != 4 -> pinError = "رمز باید چهار رقم باشد."
                        pinFirst != pinSecond -> pinError = "دو رمز یکسان نیستند."
                        else -> {
                            lock.setPin(pinFirst)
                            lock.setEnabled(true)
                            lockEnabled = true
                            showPinDialog = false
                            enableAfterPin = false
                        }
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPinDialog = false
                    enableAfterPin = false
                }) { Text("انصراف") }
            }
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
                    .background(NavaColors.Teal)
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

private const val SUPPORT_URL = "https://ble.ir/majaziwc"

@Composable
private fun AboutButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (filled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest
            )
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}
