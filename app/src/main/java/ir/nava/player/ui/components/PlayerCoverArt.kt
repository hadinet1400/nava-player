package ir.nava.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import ir.nava.player.ui.theme.PlayerStyle

/**
 * Draws the album art the way each player skin presents it:
 * a glowing card, a vinyl record with a tonearm, a cassette shell or a
 * compact-disc unit. The same composable is used in the player and in the
 * style gallery so the preview always matches the real thing.
 */
@Composable
fun PlayerCoverArt(
    style: PlayerStyle,
    artworkUri: String?,
    accent: Color,
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp
) {
    when (style) {
        PlayerStyle.GLOW -> GlowArt(artworkUri, accent, modifier, corner)
        PlayerStyle.VINYL -> VinylArt(artworkUri, accent, modifier)
        PlayerStyle.CASSETTE -> CassetteArt(artworkUri, accent, modifier)
        PlayerStyle.COMPACT -> CompactArt(artworkUri, accent, modifier)
    }
}

@Composable
private fun ArtImage(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    placeholderTint: Color = Color.White.copy(alpha = 0.45f),
    placeholder: Brush = Brush.linearGradient(
        listOf(Color(0xFF2A2140), Color(0xFF123240))
    )
) {
    val context = LocalContext.current
    Box(
        modifier = modifier.background(placeholder),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = placeholderTint,
            modifier = Modifier.fillMaxSize(0.32f)
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/* ---------------- glow ---------------- */

@Composable
private fun GlowArt(artworkUri: String?, accent: Color, modifier: Modifier, corner: Dp) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.minDimension * 0.62f
                ),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width / 2f, size.height / 2f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .shadow(20.dp, RoundedCornerShape(corner))
                .clip(RoundedCornerShape(corner))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.9f), Color(0xFF23262E))
                    )
                )
        ) {
            ArtImage(
                artworkUri = artworkUri,
                modifier = Modifier.fillMaxSize(),
                placeholder = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.55f), Color(0xFF23262E))
                )
            )
        }
    }
}

/* ---------------- vinyl ---------------- */

@Composable
private fun VinylArt(artworkUri: String?, accent: Color, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            drawCircle(Color(0xFF101216), radius, center)
            var r = radius * 0.97f
            while (r > radius * 0.40f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1f)
                )
                r -= radius * 0.035f
            }
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = radius * 0.995f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Sheen across the record
            drawArc(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent)
                ),
                startAngle = 200f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.9f, center.y - radius * 0.9f),
                size = Size(radius * 1.8f, radius * 1.8f),
                style = Stroke(width = radius * 0.18f, cap = StrokeCap.Round)
            )

            // Tonearm
            val pivot = Offset(size.width * 0.90f, size.height * 0.10f)
            drawCircle(Color(0xFFE6E8EC), radius * 0.055f, pivot)
            val armEnd = Offset(center.x + radius * 0.42f, center.y - radius * 0.30f)
            drawLine(
                color = Color(0xFFE6E8EC),
                start = pivot,
                end = armEnd,
                strokeWidth = radius * 0.028f,
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFFB9BDC4), radius * 0.03f, armEnd)
        }

        // Label with the cover
        Box(
            modifier = Modifier
                .fillMaxSize(0.52f)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.35f))
        ) {
            ArtImage(
                artworkUri = artworkUri,
                modifier = Modifier.fillMaxSize(),
                placeholder = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.5f), Color(0xFF1A1D24))
                )
            )
        }
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(0xFF0A0B0E))
        )
    }
}

/* ---------------- cassette ---------------- */

@Composable
private fun CassetteArt(artworkUri: String?, accent: Color, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF34373C))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Shell highlights
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.10f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
                // Screws
                listOf(
                    Offset(size.width * 0.08f, size.height * 0.08f),
                    Offset(size.width * 0.92f, size.height * 0.08f),
                    Offset(size.width * 0.08f, size.height * 0.72f),
                    Offset(size.width * 0.92f, size.height * 0.72f)
                ).forEach { p ->
                    drawCircle(Color(0xFF23252A), size.minDimension * 0.022f, p)
                    drawLine(
                        color = Color(0xFF4A4E55),
                        start = Offset(p.x - size.minDimension * 0.014f, p.y),
                        end = Offset(p.x + size.minDimension * 0.014f, p.y),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            // Tape window with the cover
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.dp)
                    .fillMaxSize()
                    .padding(horizontal = 26.dp, vertical = 34.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1B1D21))
            ) {
                ArtImage(
                    artworkUri = artworkUri,
                    modifier = Modifier.fillMaxSize(),
                    placeholder = Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.45f), Color(0xFF1B1D21))
                    )
                )

                // Reels on top of the artwork
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val reelY = size.height * 0.56f
                    listOf(size.width * 0.27f, size.width * 0.73f).forEach { x ->
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.55f),
                            radius = size.minDimension * 0.115f,
                            center = Offset(x, reelY)
                        )
                        drawCircle(
                            color = Color(0xFFB9BDC4),
                            radius = size.minDimension * 0.10f,
                            center = Offset(x, reelY),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        repeat(6) { i ->
                            val angle = Math.toRadians((i * 60).toDouble())
                            drawLine(
                                color = Color(0xFFB9BDC4),
                                start = Offset(x, reelY),
                                end = Offset(
                                    x + (size.minDimension * 0.10f * Math.cos(angle)).toFloat(),
                                    reelY + (size.minDimension * 0.10f * Math.sin(angle)).toFloat()
                                ),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                        drawCircle(Color(0xFF8A9098), size.minDimension * 0.02f, Offset(x, reelY))
                    }
                    // Tape ribbon
                    drawLine(
                        color = accent.copy(alpha = 0.85f),
                        start = Offset(size.width * 0.27f, reelY),
                        end = Offset(size.width * 0.73f, reelY),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // Bottom label plate
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .fillMaxSize(0.42f)
                    .background(Color(0xFF23252A), RoundedCornerShape(50))
            )
        }
    }
}

/* ---------------- compact disc ---------------- */

@Composable
private fun CompactArt(artworkUri: String?, accent: Color, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF2A2D36), Color(0xFF1C1F26))
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val discCenter = Offset(size.width / 2f, size.height * 0.46f)
                val discRadius = size.minDimension * 0.38f

                // Speaker grilles
                val dotRadius = size.minDimension * 0.008f
                listOf(size.width * 0.07f, size.width * 0.93f).forEach { x ->
                    var y = size.height * 0.30f
                    while (y < size.height * 0.62f) {
                        drawCircle(Color.White.copy(alpha = 0.18f), dotRadius, Offset(x, y))
                        y += dotRadius * 3.4f
                    }
                }

                // Disc bed
                drawCircle(Color(0xFF0E1014), discRadius * 1.12f, discCenter)
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = discRadius * 1.12f,
                    center = discCenter,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                        center = discCenter,
                        radius = discRadius
                    ),
                    radius = discRadius,
                    center = discCenter
                )

                // Volume knob
                drawCircle(
                    color = Color(0xFF3A3E47),
                    size.minDimension * 0.075f,
                    Offset(size.width * 0.84f, size.height * 0.78f)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.8f),
                    size.minDimension * 0.02f,
                    Offset(size.width * 0.855f, size.height * 0.755f)
                )
            }

            // Cover inside the disc window
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.dp)
                    .fillMaxSize()
                    .padding(horizontal = 0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.62f)
                        .align(Alignment.Center)
                        .padding(bottom = 0.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0E1014))
                ) {
                    ArtImage(
                        artworkUri = artworkUri,
                        modifier = Modifier.fillMaxSize(),
                        placeholder = Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.4f), Color(0xFF0E1014))
                        )
                    )
                }
            }

            // Status strip on the left
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 22.dp, bottom = 22.dp)
                    .size(width = 10.dp, height = 54.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = 10.dp, height = 26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
            }
        }
    }
}
