package ir.nava.player.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.nava.player.ui.theme.NavaColors
import ir.nava.player.ui.theme.PlayerStyle
import ir.nava.player.ui.theme.backdropFor

/**
 * "Player styles" gallery: every skin is drawn as a small live preview so
 * the user can see what the player will look like before choosing.
 */
@Composable
fun PlayerStylesScreen(
    currentStyleId: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit
) {
    val background = MaterialTheme.colorScheme.background

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowForward,
                    contentDescription = "بازگشت"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "سبک‌های پخش",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "یکی را انتخاب کن؛ ظاهر پلیر همان لحظه عوض می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(PlayerStyle.entries) { style ->
                StylePreviewCard(
                    style = style,
                    selected = style.id == currentStyleId,
                    accent = accent,
                    background = background,
                    onSelect = { onSelect(style.id) }
                )
            }
        }
    }
}

@Composable
private fun StylePreviewCard(
    style: PlayerStyle,
    selected: Boolean,
    accent: Color,
    background: Color,
    onSelect: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onSelect() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.62f)
                .clip(RoundedCornerShape(18.dp))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            StylePreview(style = style, accent = accent, background = background)

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = style.label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) accent else MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = style.description,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

/** Draws a miniature player for the given skin. */
@Composable
private fun StylePreview(style: PlayerStyle, accent: Color, background: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropFor(style, accent, background))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))

            when (style) {
                PlayerStyle.GLOW -> GlowCover(accent)
                PlayerStyle.VINYL -> VinylCover(accent)
                PlayerStyle.CASSETTE -> CassetteCover(accent)
                PlayerStyle.COMPACT -> CompactCover(accent)
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = "Enjoy Music",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = "Every melody is a story",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1
            )

            Spacer(Modifier.height(8.dp))

            // Tiny progress line
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.35f)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accent)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun CoverPlaceholder(
    modifier: Modifier,
    shape: RoundedCornerShape,
    brush: Brush
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
private fun GlowCover(accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.82f)
            .aspectRatio(1f)
            .shadow(18.dp, RoundedCornerShape(16.dp))
    ) {
        CoverPlaceholder(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            brush = Brush.linearGradient(
                listOf(accent, accent.copy(alpha = 0.55f), Color(0xFF2F6FED))
            )
        )
    }
}

@Composable
private fun VinylCover(accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.86f)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            val maxRadius = size.minDimension / 2
            drawCircle(Color(0xFF16181D), maxRadius, center)
            var radius = maxRadius
            while (radius > maxRadius * 0.42f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = radius,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1f)
                )
                radius -= 3.dp.toPx()
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent, accent.copy(alpha = 0.6f)),
                    center = center,
                    radius = maxRadius * 0.4f
                ),
                radius = maxRadius * 0.38f,
                center = center
            )
            drawCircle(Color(0xFF0C0D10), maxRadius * 0.05f, center)
        }
    }
}

@Composable
private fun CassetteCover(accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .aspectRatio(1.45f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF23262C))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                accent.copy(alpha = 0.15f),
                                accent.copy(alpha = 0.75f),
                                accent.copy(alpha = 0.15f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(0.6f),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0E1013))
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF15171B))
            )
        }
    }
}

@Composable
private fun CompactCover(accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.82f)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            val radius = size.minDimension / 2
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.55f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color(0xFF1A1C22),
                radius = radius * 0.62f,
                center = center
            )
            drawCircle(
                color = accent.copy(alpha = 0.85f),
                radius = radius * 0.62f,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent, Color(0xFF2A1A33)),
                    center = center,
                    radius = radius * 0.42f
                ),
                radius = radius * 0.4f,
                center = center
            )
        }
    }
}
