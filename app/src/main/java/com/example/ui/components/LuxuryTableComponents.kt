package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CrimsonVelvet
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldFelt
import com.example.ui.theme.EmeraldFeltBright
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldBurnished
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MahoganyDeep
import com.example.ui.theme.MahoganyRich
import com.example.ui.theme.MahoganyWarm
import com.example.ui.theme.WoodTrimHighlight

val RoyalOvalTableShape = GenericShape { size, _ ->
    addOval(Rect(0f, 0f, size.width, size.height))
}

/**
 * 3D beveled mahogany & gold oval Court Piece table with rich emerald felt,
 * elevated camera perspective, subtle NATISH royal crest watermark, and gold centerpiece ornament.
 */
@Composable
fun LuxuryOvalCardTable(
    modifier: Modifier = Modifier,
    showAnticlockwiseRing: Boolean = true,
    showCenterWatermark: Boolean = true
) {
    val density = LocalDensity.current.density
    val woodBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                WoodTrimHighlight,
                MahoganyWarm,
                MahoganyRich,
                MahoganyDeep,
                Color(0xFF140704)
            )
        )
    }
    val goldBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                GoldAntique,
                GoldChampagne,
                GoldHighlight,
                GoldRoyal,
                GoldBurnished,
                GoldAntique
            )
        )
    }
    val feltBrush = remember {
        Brush.radialGradient(
            colors = listOf(
                EmeraldFeltBright,
                EmeraldFelt,
                EmeraldDeep,
                EmeraldAbyss
            )
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            rotationX = 7.5f
            cameraDistance = 18f * density
        }
    ) {
        // 3D Wood & Gold Outer Bezel + Sculpted Lower Skirt & Deep Floor Shadow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = 26.dp,
                    shape = RoyalOvalTableShape,
                    ambientColor = Color.Black,
                    spotColor = Color.Black
                )
                .clip(RoyalOvalTableShape)
                .background(woodBrush)
                .padding(start = 7.dp, end = 7.dp, top = 5.dp, bottom = 11.dp)
                .clip(RoyalOvalTableShape)
                .background(goldBrush)
                .padding(3.5.dp)
                .clip(RoyalOvalTableShape)
                .background(feltBrush)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val lampCenter = Offset(center.x, center.y * 0.85f)
                        val lampRadius = (size.width * 0.42f).coerceAtLeast(1f)
                        val lampBrush = Brush.radialGradient(
                            colors = listOf(
                                GoldChampagne.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = lampCenter,
                            radius = lampRadius
                        )
                        val stripeStep = 12.dp.toPx()
                        val stripeStroke = 1.dp.toPx()
                        val stripeColor = Color.White.copy(alpha = 0.018f)
                        val innerShadowBrush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Transparent,
                                GoldChampagne.copy(alpha = 0.14f)
                            )
                        )
                        val innerShadowStroke = Stroke(width = 4.dp.toPx())
                        val inlayPad = 11.dp.toPx()
                        val inlayBrush = Brush.linearGradient(
                            listOf(
                                GoldRoyal.copy(alpha = 0.45f),
                                GoldChampagne.copy(alpha = 0.65f),
                                GoldAntique.copy(alpha = 0.45f)
                            )
                        )
                        val inlayStroke = Stroke(width = 1.2.dp.toPx())
                        val innerInlayPad = 15.dp.toPx()
                        val innerInlayStroke = Stroke(width = 0.8.dp.toPx())

                        val crestR = minOf(size.width, size.height) * 0.13f
                        val diamond = Path().apply {
                            moveTo(center.x, center.y - crestR)
                            lineTo(center.x + crestR * 0.85f, center.y)
                            lineTo(center.x, center.y + crestR)
                            lineTo(center.x - crestR * 0.85f, center.y)
                            close()
                        }
                        val diamondStroke = Stroke(width = 1.5.dp.toPx())

                        val ringRadius = minOf(size.width, size.height) * 0.25f
                        val ringStroke = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f))
                        )
                        val tip = Offset(center.x + ringRadius, center.y - 5.dp.toPx())
                        val arrow = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(tip.x - 4.5.dp.toPx(), tip.y + 8.dp.toPx())
                            lineTo(tip.x + 4.5.dp.toPx(), tip.y + 8.dp.toPx())
                            close()
                        }

                        onDrawBehind {
                            drawCircle(brush = lampBrush, center = lampCenter, radius = lampRadius)

                            var yPos = 0f
                            while (yPos < size.height) {
                                drawLine(
                                    color = stripeColor,
                                    start = Offset(0f, yPos),
                                    end = Offset(size.width, yPos),
                                    strokeWidth = stripeStroke
                                )
                                yPos += stripeStep
                            }

                            drawOval(
                                brush = innerShadowBrush,
                                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                                style = innerShadowStroke
                            )
                            drawOval(
                                brush = inlayBrush,
                                topLeft = Offset(inlayPad, inlayPad),
                                size = Size(size.width - inlayPad * 2, size.height - inlayPad * 2),
                                style = inlayStroke
                            )
                            drawOval(
                                color = GoldRoyal.copy(alpha = 0.18f),
                                topLeft = Offset(innerInlayPad, innerInlayPad),
                                size = Size(size.width - innerInlayPad * 2, size.height - innerInlayPad * 2),
                                style = innerInlayStroke
                            )
                            drawPath(
                                path = diamond,
                                color = GoldChampagne.copy(alpha = 0.08f),
                                style = diamondStroke
                            )

                            if (showAnticlockwiseRing) {
                                drawCircle(
                                    color = GoldRoyal.copy(alpha = 0.18f),
                                    radius = ringRadius,
                                    style = ringStroke
                                )
                                drawPath(arrow, GoldChampagne.copy(alpha = 0.36f))
                            }
                        }
                    }
            )

            if (showCenterWatermark) {
                // Subtle embossed NATISH felt watermark
                Text(
                    text = "NATISH",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        letterSpacing = 7.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = GoldChampagne.copy(alpha = 0.11f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Bottom Sculpted Royal Gold Ornament Crest (inspired by luxury card room rail)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = 112.dp, height = 20.dp)
                .drawWithCache {
                    val cx = size.width / 2f
                    val cy = size.height * 0.56f
                    val wings = Path().apply {
                        moveTo(0f, cy - 2.dp.toPx())
                        quadraticTo(cx * 0.45f, 1.dp.toPx(), cx, cy + 4.dp.toPx())
                        quadraticTo(cx * 1.55f, 1.dp.toPx(), size.width, cy - 2.dp.toPx())
                        quadraticTo(cx * 1.48f, size.height * 0.88f, cx, size.height)
                        quadraticTo(cx * 0.52f, size.height * 0.88f, 0f, cy - 2.dp.toPx())
                        close()
                    }
                    val wingsBrush = Brush.horizontalGradient(
                        colors = listOf(GoldAntique, GoldChampagne, GoldHighlight, GoldChampagne, GoldAntique)
                    )
                    val wingsStroke = Stroke(width = 1.dp.toPx())
                    val bezelCenter = Offset(cx, cy + 1.dp.toPx())
                    val outerJewelRadius = 6.5.dp.toPx()
                    val innerJewelRadius = 4.6.dp.toPx()
                    val jewelBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFF6B6B), CrimsonVelvet),
                        center = bezelCenter,
                        radius = innerJewelRadius
                    )

                    onDrawBehind {
                        drawPath(path = wings, brush = wingsBrush)
                        drawPath(
                            path = wings,
                            color = MahoganyDeep.copy(alpha = 0.7f),
                            style = wingsStroke
                        )
                        drawCircle(
                            color = GoldHighlight,
                            radius = outerJewelRadius,
                            center = bezelCenter
                        )
                        drawCircle(
                            brush = jewelBrush,
                            radius = innerJewelRadius,
                            center = bezelCenter
                        )
                    }
                }
        )
    }
}

/**
 * Animated glowing royal pill indicating the local user's active turn on the table.
 */
@Composable
fun YourTurnTablePill(
    visible: Boolean,
    label: String = "Your Turn",
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(initialScale = 0.86f) + fadeIn(tween(180)),
        exit = scaleOut(targetScale = 0.9f) + fadeOut(tween(150)),
        modifier = modifier
    ) {
        val transition = rememberInfiniteTransition(label = "yourTurnGlow")
        val glowAlpha by transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "yourTurnGlowAlpha"
        )

        Surface(
            shape = RoundedCornerShape(50),
            color = EmeraldCardSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.6.dp, GoldChampagne.copy(alpha = glowAlpha)),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = GoldChampagne,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldHighlight,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}
