package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.MascotId

@Composable
fun MascotAvatar(
    mascot: MascotId,
    size: Dp = 56.dp,
    locked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = mascotColors(mascot)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.first)
            .semantics { contentDescription = mascot.displayName },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.14f)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // Ears or Crown depending on mascot
            when (mascot) {
                MascotId.TEAL_FOX, MascotId.STAR_CAT, MascotId.CORGI_ARTIST -> {
                    val leftEar = Path().apply {
                        moveTo(w * 0.16f, h * 0.36f)
                        lineTo(w * 0.24f, h * 0.06f)
                        lineTo(w * 0.42f, h * 0.24f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(w * 0.84f, h * 0.36f)
                        lineTo(w * 0.76f, h * 0.06f)
                        lineTo(w * 0.58f, h * 0.24f)
                        close()
                    }
                    drawPath(leftEar, palette.second)
                    drawPath(rightEar, palette.second)
                }
                MascotId.MINT_PANDA, MascotId.INK_FROG -> {
                    drawCircle(palette.second, radius = w * 0.14f, center = Offset(w * 0.22f, h * 0.2f))
                    drawCircle(palette.second, radius = w * 0.14f, center = Offset(w * 0.78f, h * 0.2f))
                }
                MascotId.ROBO_NIB -> {
                    drawLine(
                        color = palette.third,
                        start = Offset(cx, h * 0.16f),
                        end = Offset(cx, 0f),
                        strokeWidth = w * 0.07f
                    )
                    drawCircle(palette.third, radius = w * 0.08f, center = Offset(cx, h * 0.04f))
                }
                MascotId.DRAGON_BRUSH, MascotId.GOLD_PHOENIX -> {
                    val crest = Path().apply {
                        moveTo(w * 0.3f, h * 0.24f)
                        lineTo(w * 0.5f, h * 0.02f)
                        lineTo(w * 0.7f, h * 0.24f)
                        close()
                    }
                    drawPath(crest, palette.third)
                }
                else -> {
                    drawCircle(palette.second.copy(alpha = 0.6f), radius = w * 0.12f, center = Offset(w * 0.24f, h * 0.22f))
                    drawCircle(palette.second.copy(alpha = 0.6f), radius = w * 0.12f, center = Offset(w * 0.76f, h * 0.22f))
                }
            }

            // Head
            drawCircle(
                color = palette.second,
                radius = w * 0.34f,
                center = Offset(cx, cy + h * 0.06f)
            )

            // Cheek / Nib accent
            drawOval(
                color = Color.White.copy(alpha = 0.86f),
                topLeft = Offset(cx - w * 0.2f, cy + h * 0.08f),
                size = Size(w * 0.4f, h * 0.24f)
            )

            // Eyes
            val eyeColor = Color(0xFF0F2433)
            drawCircle(eyeColor, radius = w * 0.055f, center = Offset(cx - w * 0.13f, cy - h * 0.01f))
            drawCircle(eyeColor, radius = w * 0.055f, center = Offset(cx + w * 0.13f, cy - h * 0.01f))
            drawCircle(Color.White, radius = w * 0.02f, center = Offset(cx - w * 0.145f, cy - h * 0.025f))
            drawCircle(Color.White, radius = w * 0.02f, center = Offset(cx + w * 0.115f, cy - h * 0.025f))

            // Cute nose / smile
            drawCircle(palette.third, radius = w * 0.045f, center = Offset(cx, cy + h * 0.13f))
            drawArc(
                color = eyeColor,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.1f, cy + h * 0.13f),
                size = Size(w * 0.2f, h * 0.12f),
                style = Stroke(width = w * 0.045f)
            )
        }

        if (locked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x990F2433)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Premium mascot",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.36f)
                )
            }
        }
    }
}

private fun mascotColors(mascot: MascotId): Triple<Color, Color, Color> = when (mascot) {
    MascotId.TEAL_FOX -> Triple(Color(0xFFD5F0F3), Color(0xFF0B6E7A), Color(0xFFFF6E4E))
    MascotId.CLOUD_OWL -> Triple(Color(0xFFE0F2FE), Color(0xFF3B82F6), Color(0xFFF59E0B))
    MascotId.INK_FROG -> Triple(Color(0xFFDCFCE7), Color(0xFF10B981), Color(0xFF0F2433))
    MascotId.MINT_PANDA -> Triple(Color(0xFFE2F5F1), Color(0xFF1E293B), Color(0xFF0B6E7A))
    MascotId.STAR_CAT -> Triple(Color(0xFFFEF3C7), Color(0xFF8B5CF6), Color(0xFFF59E0B))
    MascotId.ROBO_NIB -> Triple(Color(0xFFDBEAFE), Color(0xFF0284C7), Color(0xFF22D3EE))
    MascotId.ASTRO_DUCK -> Triple(Color(0xFFE0E7FF), Color(0xFFF59E0B), Color(0xFF4F46E5))
    MascotId.DRAGON_BRUSH -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), Color(0xFFFBBF24))
    MascotId.CYBER_KOI -> Triple(Color(0xFFFCE7F3), Color(0xFFDB2777), Color(0xFF06B6D4))
    MascotId.CORGI_ARTIST -> Triple(Color(0xFFFFEDD5), Color(0xFFEA580C), Color(0xFF0B6E7A))
    MascotId.CRYSTAL_AXOLOTL -> Triple(Color(0xFFF3E8FF), Color(0xFFA855F7), Color(0xFFEC4899))
    MascotId.GOLD_PHOENIX -> Triple(Color(0xFFFEF9C3), Color(0xFFD97706), Color(0xFFEF4444))
}
