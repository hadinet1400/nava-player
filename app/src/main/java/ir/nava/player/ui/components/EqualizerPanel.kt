package ir.nava.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.nava.player.playback.EqualizerController
import ir.nava.player.ui.theme.NavaColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ten-band style equalizer: preset chips on top, vertical band sliders
 * below and two knobs for quick bass / treble shaping.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerPanel(modifier: Modifier = Modifier) {
    var snapshot by remember { mutableStateOf(EqualizerController.snapshot()) }
    var bands by remember { mutableStateOf(snapshot.bands) }
    var presetIndex by remember { mutableStateOf(snapshot.presetIndex) }
    var enabled by remember { mutableStateOf(snapshot.enabled) }
    var bass by remember { mutableFloatStateOf(snapshot.bassStrength.toFloat()) }
    var width by remember { mutableFloatStateOf(snapshot.virtualizerStrength.toFloat()) }
    var loudness by remember { mutableFloatStateOf(snapshot.loudnessGainMb.toFloat()) }

    LaunchedEffect(snapshot) {
        if (snapshot.available) {
            bands = snapshot.bands
            presetIndex = snapshot.presetIndex
            enabled = snapshot.enabled
            bass = snapshot.bassStrength.toFloat()
            width = snapshot.virtualizerStrength.toFloat()
            loudness = snapshot.loudnessGainMb.toFloat()
        }
    }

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
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "پریست آماده یا تنظیم دستی باندها",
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
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                snapshot.presetNames.forEachIndexed { index, name ->
                    FilterChip(
                        selected = presetIndex == index,
                        onClick = {
                            presetIndex = index
                            EqualizerController.setPreset(index)
                            bands = EqualizerController.snapshot().bands
                        },
                        label = { Text(name) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "تنظیم دستی",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            bands.forEach { band ->
                BandColumn(
                    label = bandLabel(band.centerHz),
                    value = band.level,
                    min = snapshot.minLevel,
                    max = snapshot.maxLevel,
                    onChange = { level ->
                        bands = bands.map {
                            if (it.index == band.index) it.copy(level = level) else it
                        }
                        EqualizerController.setBandLevel(band.index, level)
                        presetIndex = -1
                    }
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "تنظیم سریع",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "گردونه‌ها را بالا و پایین بکش تا بیس و تِربل تنظیم شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        val bassBand = bands.firstOrNull()
        val trebleBand = bands.lastOrNull()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            if (bassBand != null) {
                KnobControl(
                    title = "بیس",
                    level = bassBand.level,
                    max = snapshot.maxLevel,
                    accent = NavaColors.Teal,
                    onChange = { level ->
                        bands = bands.map {
                            if (it.index == bassBand.index) it.copy(level = level) else it
                        }
                        EqualizerController.setBandLevel(bassBand.index, level)
                        presetIndex = -1
                    }
                )
            }
            if (trebleBand != null && trebleBand.index != bassBand?.index) {
                KnobControl(
                    title = "تربل",
                    level = trebleBand.level,
                    max = snapshot.maxLevel,
                    accent = NavaColors.Blue,
                    onChange = { level ->
                        bands = bands.map {
                            if (it.index == trebleBand.index) it.copy(level = level) else it
                        }
                        EqualizerController.setBandLevel(trebleBand.index, level)
                        presetIndex = -1
                    }
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "افکت‌های اضافه",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "بازنشانی همه",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        EqualizerController.resetAll()
                        bands = EqualizerController.snapshot().bands
                        presetIndex = -1
                        bass = 0f
                        width = 0f
                        loudness = 0f
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(6.dp))

        EffectSlider(
            label = "بوست بیس",
            value = bass,
            max = 1000f,
            onChange = {
                bass = it
                EqualizerController.setBassStrength(it.toInt().toShort())
            }
        )
        EffectSlider(
            label = "پهنای صدا",
            value = width,
            max = 1000f,
            onChange = {
                width = it
                EqualizerController.setVirtualizerStrength(it.toInt().toShort())
            }
        )
        EffectSlider(
            label = "بلندی صدا",
            value = loudness,
            max = 1000f,
            onChange = {
                loudness = it
                EqualizerController.setLoudnessGain(it.toInt())
            }
        )
        Text(
            text = "این افکت‌ها روی بعضی گوشی‌ها در دسترس نیستند.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EffectSlider(
    label: String,
    value: Float,
    max: Float,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(92.dp)
        )
        Slider(
            value = value.coerceIn(0f, max),
            onValueChange = onChange,
            valueRange = 0f..max,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${(value / max * 100).toInt()}٪",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(40.dp)
        )
    }
}

private fun bandLabel(centerHz: Int): String = when {
    centerHz >= 1000 -> {
        val k = centerHz / 1000f
        if (k == k.toInt().toFloat()) "${k.toInt()}kHz" else String.format("%.1fkHz", k)
    }
    else -> "${centerHz}Hz"
}

@Composable
private fun BandColumn(
    label: String,
    value: Short,
    min: Short,
    max: Short,
    onChange: (Short) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(58.dp)
    ) {
        Text(
            text = formatLevel(value),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .height(150.dp)
                .width(52.dp),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = value.toFloat(),
                onValueChange = { onChange(it.toInt().toShort()) },
                valueRange = min.toFloat()..max.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier
                    .width(150.dp)
                    .rotate(-90f)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private fun formatLevel(level: Short): String {
    val value = level / 100f
    return if (value > 0) "+${value.toInt()}" else "${value.toInt()}"
}

@Composable
private fun KnobControl(
    title: String,
    level: Short,
    max: Short,
    accent: Color,
    onChange: (Short) -> Unit
) {
    var normalized by remember {
        mutableFloatStateOf((level.toFloat() / max.toFloat()).coerceIn(-1f, 1f))
    }

    // Follow presets or external changes without fighting an active drag.
    LaunchedEffect(level, max) {
        val target = (level.toFloat() / max.toFloat()).coerceIn(-1f, 1f)
        if (kotlin.math.abs(target - normalized) > 0.02f) normalized = target
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .pointerInput(max) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        normalized = (normalized - dragAmount.y / 220f).coerceIn(-1f, 1f)
                        onChange((normalized * max).toInt().toShort())
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(112.dp)) {
                val stroke = 10.dp.toPx()
                val inset = stroke / 2 + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = arcSize.width / 2f

                // dotted scale
                val dots = 32
                for (i in 0 until dots) {
                    val angle = (135f + 270f * i / (dots - 1)) * PI.toFloat() / 180f
                    val dx = center.x + radius * cos(angle)
                    val dy = center.y + radius * sin(angle)
                    drawCircle(
                        color = trackColor,
                        radius = 1.8.dp.toPx(),
                        center = Offset(dx, dy)
                    )
                }

                drawArc(
                    color = trackColor,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )

                val progress = (normalized + 1f) / 2f
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )

                val handleAngle = (135f + 270f * progress) * PI.toFloat() / 180f
                drawCircle(
                    color = accent,
                    radius = 6.dp.toPx(),
                    center = Offset(
                        center.x + radius * cos(handleAngle),
                        center.y + radius * sin(handleAngle)
                    )
                )
            }

            Text(
                text = formatLevel((normalized * max).toInt().toShort()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor
        )
    }
}
