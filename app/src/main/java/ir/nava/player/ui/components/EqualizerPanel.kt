package ir.nava.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import ir.nava.player.playback.EqualizerController
import kotlinx.coroutines.delay

@Composable
fun EqualizerPanel(modifier: Modifier = Modifier) {
    var snapshot by remember { mutableStateOf(EqualizerController.snapshot()) }
    var bands by remember { mutableStateOf(snapshot.bands) }
    var presetIndex by remember { mutableStateOf(snapshot.presetIndex) }
    var enabled by remember { mutableStateOf(snapshot.enabled) }

    LaunchedEffect(snapshot.available) {
        if (!snapshot.available) {
            repeat(20) {
                delay(1_500)
                val fresh = EqualizerController.snapshot()
                if (fresh.available) {
                    snapshot = fresh
                    bands = fresh.bands
                    presetIndex = fresh.presetIndex
                    enabled = fresh.enabled
                    return@LaunchedEffect
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "اکولایزر",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "۱۰ باند، تنظیم دقیق صدا",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    EqualizerController.setEnabled(it)
                }
            )
        }

        if (!snapshot.available) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "برای فعال شدن اکولایزر، اول یک آهنگ پخش کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        if (snapshot.presetNames.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(snapshot.presetNames) { index, name ->
                    FilterChip(
                        selected = presetIndex == index,
                        onClick = {
                            presetIndex = index
                            EqualizerController.setPreset(index)
                            bands = EqualizerController.snapshot().bands
                        },
                        label = { Text(name) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            bands.forEach { band ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (band.centerHz >= 1000) {
                            "${band.centerHz / 1000}k"
                        } else {
                            "${band.centerHz}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(38.dp)
                    )
                    Slider(
                        value = band.level.toFloat(),
                        onValueChange = { value ->
                            val level = value.toInt().toShort()
                            bands = bands.map {
                                if (it.index == band.index) it.copy(level = level) else it
                            }
                            EqualizerController.setBandLevel(band.index, level)
                            presetIndex = -1
                        },
                        valueRange = snapshot.minLevel.toFloat()..snapshot.maxLevel.toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${band.level / 100}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(32.dp)
                    )
                }
            }
        }
    }
}
