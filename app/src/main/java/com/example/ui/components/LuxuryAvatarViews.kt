package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonVelvet
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldFelt
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MahoganyDeep
import com.example.ui.theme.MahoganyRich
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AvatarPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val cloak: Color,
    val skin: Color,
    val accent: Color,
    val motifKind: Int
)

private val RoyalAvatarPalettes = listOf(
    AvatarPalette(Color(0xFF1B3A5C), Color(0xFF0A192C), Color(0xFF8A1C24), Color(0xFFE0B48F), GoldChampagne, 0), // Sovereign King
    AvatarPalette(Color(0xFF4A1936), Color(0xFF1D0916), Color(0xFF6B2D5C), Color(0xFFEBC5A8), GoldHighlight, 1), // Royal Queen
    AvatarPalette(Color(0xFF154734), Color(0xFF071F16), Color(0xFF1F6A4D), Color(0xFFD9A77C), GoldChampagne, 2), // Emerald Knight
    AvatarPalette(Color(0xFF541C16), Color(0xFF240906), Color(0xFF8E2424), Color(0xFFE7BD99), Color(0xFFFFD166), 3), // Crimson Ace Duke
    AvatarPalette(Color(0xFF28204E), Color(0xFF110D28), Color(0xFF4A3B89), Color(0xFFD2A47E), Color(0xFF80DEEA), 4), // Sapphire Starlord
    AvatarPalette(Color(0xFF4B2E12), Color(0xFF211205), Color(0xFF7D4E1D), Color(0xFFE4B894), GoldChampagne, 5), // Golden Vizier
    AvatarPalette(Color(0xFF0E3F42), Color(0xFF061E20), Color(0xFF196E72), Color(0xFFD6A077), Color(0xFFFFCA62), 6), // Jade Strategist
    AvatarPalette(Color(0xFF47122B), Color(0xFF1F0712), Color(0xFF801D4C), Color(0xFFEBC8AE), Color(0xFFF48FB1), 7), // Ruby Empress
    AvatarPalette(Color(0xFF1F2D3D), Color(0xFF0C141D), Color(0xFF34495E), Color(0xFFDCAC88), GoldRoyal, 8),     // Shadow Baron
    AvatarPalette(Color(0xFF4F220B), Color(0xFF240D03), Color(0xFF9C4215), Color(0xFFE2B590), Color(0xFFFFB74D), 9), // Phoenix Guard
    AvatarPalette(Color(0xFF2F1B41), Color(0xFF140B1D), Color(0xFF6A1B9A), Color(0xFFE7C2A3), GoldChampagne, 10), // Royal Jester
    AvatarPalette(Color(0xFF183D2B), Color(0xFF091A11), Color(0xFF9A6D1F), Color(0xFFD49D72), GoldHighlight, 11) // Grand Maharaja
)

/**
 * Circular golden-framed player avatar portrait with optional pulsing turn halo
 * and trick-win celebratory shimmer.
 */
@Composable
fun FramedRoyalAvatar(
    avatarIndex: Int,
    teamIndex: Int,
    size: Dp = 44.dp,
    isActiveTurn: Boolean = false,
    isTrickWinner: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = RoyalAvatarPalettes[((avatarIndex % RoyalAvatarPalettes.size) + RoyalAvatarPalettes.size) % RoyalAvatarPalettes.size]
    val frameColors = if (teamIndex == 0) {
        listOf(GoldAntique, GoldChampagne, GoldHighlight, GoldRoyal, GoldAntique)
    } else {
        listOf(Color(0xFF6E7F91), TeamBSilver, Color(0xFFF1F5F9), TeamBSilver, Color(0xFF5E6E7E))
    }

    val haloAlpha = if (isActiveTurn || isTrickWinner) {
        val transition = rememberInfiniteTransition(label = "avatarHalo")
        val pulse by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(680, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "avatarHaloAlpha"
        )
        pulse
    } else {
        0f
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Player royal avatar" },
        contentAlignment = Alignment.Center
    ) {
        // Outer active turn / trick winner golden halo
        if (isActiveTurn || isTrickWinner) {
            val glowColor = if (isTrickWinner) GoldHighlight else GoldChampagne
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = haloAlpha * 0.7f),
                            GoldRoyal.copy(alpha = haloAlpha * 0.3f),
                            Color.Transparent
                        )
                    ),
                    radius = this.size.minDimension * 0.68f
                )
            }
        }

        // Beveled Metallic Gold / Platinum Circular Frame
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (isActiveTurn) 10.dp else 4.dp,
                    shape = CircleShape,
                    spotColor = if (teamIndex == 0) GoldRoyal else TeamBSilver
                )
                .clip(CircleShape)
                .background(Brush.sweepGradient(frameColors))
                .padding((size * 0.075f).coerceAtLeast(2.dp))
                .clip(CircleShape)
                .background(MahoganyDeep)
                .padding((size * 0.025f).coerceAtLeast(1.dp))
                .clip(CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f

                // Rich portrait backdrop
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.bgTop, palette.bgBottom)
                    )
                )

                // Subtle radial aura behind portrait bust
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.25f), Color.Transparent),
                        center = Offset(cx, cy * 0.8f),
                        radius = w * 0.48f
                    ),
                    center = Offset(cx, cy * 0.8f),
                    radius = w * 0.48f
                )

                // Shoulders / Royal Robe
                val robe = Path().apply {
                    moveTo(w * 0.14f, h * 1.04f)
                    quadraticTo(w * 0.22f, h * 0.68f, cx, h * 0.65f)
                    quadraticTo(w * 0.78f, h * 0.68f, w * 0.86f, h * 1.04f)
                    close()
                }
                drawPath(path = robe, color = palette.cloak)
                drawPath(
                    path = robe,
                    color = palette.accent.copy(alpha = 0.65f),
                    style = Stroke(width = w * 0.032f)
                )

                // Collar / Royal Medallion V-trim
                val lapel = Path().apply {
                    moveTo(w * 0.37f, h * 0.67f)
                    lineTo(cx, h * 0.84f)
                    lineTo(w * 0.63f, h * 0.67f)
                }
                drawPath(
                    path = lapel,
                    color = palette.accent,
                    style = Stroke(width = w * 0.03f)
                )

                // Face / Head
                drawCircle(
                    color = palette.skin,
                    radius = w * 0.185f,
                    center = Offset(cx, h * 0.48f)
                )

                // Hair / Beard / Veil accent per character index
                when (palette.motifKind % 4) {
                    0 -> {
                        // Royal beard & mustache
                        val beard = Path().apply {
                            moveTo(w * 0.34f, h * 0.50f)
                            quadraticTo(cx, h * 0.72f, w * 0.66f, h * 0.50f)
                            quadraticTo(cx, h * 0.63f, w * 0.34f, h * 0.50f)
                            close()
                        }
                        drawPath(beard, Color(0xFF2B1D16))
                    }
                    1 -> {
                        // Flowing hair silhouette for queen/empress
                        val hair = Path().apply {
                            moveTo(w * 0.28f, h * 0.56f)
                            quadraticTo(w * 0.29f, h * 0.27f, cx, h * 0.26f)
                            quadraticTo(w * 0.71f, h * 0.27f, w * 0.72f, h * 0.56f)
                            quadraticTo(w * 0.64f, h * 0.40f, cx, h * 0.37f)
                            quadraticTo(w * 0.36f, h * 0.40f, w * 0.28f, h * 0.56f)
                            close()
                        }
                        drawPath(hair, Color(0xFF1F120E))
                    }
                    2 -> {
                        // Visor / Knight brow band
                        drawLine(
                            color = Color(0xFF263238),
                            start = Offset(w * 0.32f, h * 0.42f),
                            end = Offset(w * 0.68f, h * 0.42f),
                            strokeWidth = w * 0.055f
                        )
                    }
                    else -> {
                        // Sleek dark hair
                        val cap = Path().apply {
                            moveTo(w * 0.31f, h * 0.45f)
                            quadraticTo(cx, h * 0.24f, w * 0.69f, h * 0.45f)
                            close()
                        }
                        drawPath(cap, Color(0xFF1C1821))
                    }
                }

                // Crisp eyes
                val eyeColor = Color(0xFF1B1411)
                drawCircle(eyeColor, radius = w * 0.022f, center = Offset(w * 0.43f, h * 0.48f))
                drawCircle(eyeColor, radius = w * 0.022f, center = Offset(w * 0.57f, h * 0.48f))

                // Royal Crown / Diadem / Crest atop head
                val crown = Path().apply {
                    moveTo(w * 0.32f, h * 0.32f)
                    lineTo(w * 0.35f, h * 0.16f)
                    lineTo(w * 0.44f, h * 0.25f)
                    lineTo(cx, h * 0.12f)
                    lineTo(w * 0.56f, h * 0.25f)
                    lineTo(w * 0.65f, h * 0.16f)
                    lineTo(w * 0.68f, h * 0.32f)
                    close()
                }
                drawPath(path = crown, color = palette.accent)
                drawCircle(
                    color = CrimsonVelvet,
                    radius = w * 0.026f,
                    center = Offset(cx, h * 0.26f)
                )

                // Celebratory star sparkles if trick winner
                if (isTrickWinner) {
                    for (i in 0 until 6) {
                        val angle = (i * 60.0) * PI / 180.0
                        val sx = cx + (w * 0.38f * cos(angle)).toFloat()
                        val sy = cy + (h * 0.38f * sin(angle)).toFloat()
                        drawCircle(
                            color = GoldHighlight.copy(alpha = haloAlpha),
                            radius = w * 0.036f,
                            center = Offset(sx, sy)
                        )
                    }
                }

                // Subtle glossy glass reflection on upper rim
                drawArc(
                    color = Color.White.copy(alpha = 0.22f),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(w * 0.08f, h * 0.06f),
                    size = Size(w * 0.84f, h * 0.84f),
                    style = Stroke(width = w * 0.03f)
                )
            }
        }
    }
}
