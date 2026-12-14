package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonCarpet
import com.example.ui.theme.CrimsonVelvet
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MahoganyDeep
import com.example.ui.theme.MahoganyRich
import com.example.ui.theme.PalaceDuskHorizon
import com.example.ui.theme.PalaceNightSky
import com.example.ui.theme.PalaceStoneDark
import com.example.ui.theme.PalaceStoneMid
import com.example.ui.theme.TorchAmber

/**
 * Luxury royal palace card-room architectural backdrop rendered procedurally on Canvas.
 * Combines a twilight balcony vista, carved stone colonnade with warm golden torch sconces,
 * and a rich crimson-and-gold velvet carpet floor.
 */
@Composable
fun PalaceCardRoomBackground(
    modifier: Modifier = Modifier,
    dimmedForMenus: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MahoganyDeep)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.43f

            // 1. Twilight Royal Sky & Balcony Vista across upper wall
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(PalaceNightSky, PalaceDuskHorizon, Color(0xFF284B6E)),
                    startY = 0f,
                    endY = horizonY
                ),
                topLeft = Offset.Zero,
                size = Size(w, horizonY)
            )

            // Distant palace skyline & spires silhouette
            val skyline = Path().apply {
                moveTo(w * 0.24f, horizonY)
                lineTo(w * 0.24f, horizonY * 0.56f)
                lineTo(w * 0.28f, horizonY * 0.42f)
                lineTo(w * 0.32f, horizonY * 0.56f)
                lineTo(w * 0.36f, horizonY * 0.56f)
                lineTo(w * 0.38f, horizonY * 0.46f)
                lineTo(w * 0.41f, horizonY * 0.56f)
                lineTo(w * 0.46f, horizonY * 0.52f)
                lineTo(w * 0.50f, horizonY * 0.30f)
                lineTo(w * 0.54f, horizonY * 0.52f)
                lineTo(w * 0.60f, horizonY * 0.57f)
                lineTo(w * 0.64f, horizonY * 0.44f)
                lineTo(w * 0.68f, horizonY * 0.57f)
                lineTo(w * 0.74f, horizonY * 0.50f)
                lineTo(w * 0.76f, horizonY)
                close()
            }
            drawPath(
                path = skyline,
                color = Color(0xFF0E2137).copy(alpha = 0.65f)
            )

            // Subtle distant twilight mist + starry accents
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xFF6FA0C7).copy(alpha = 0.16f)),
                    startY = horizonY * 0.48f,
                    endY = horizonY
                ),
                topLeft = Offset(w * 0.20f, horizonY * 0.48f),
                size = Size(w * 0.60f, horizonY * 0.52f)
            )
            val starCoords = listOf(
                0.31f to 0.14f, 0.39f to 0.21f, 0.46f to 0.11f,
                0.55f to 0.16f, 0.63f to 0.22f, 0.69f to 0.12f
            )
            starCoords.forEach { (sx, sy) ->
                drawCircle(
                    color = GoldChampagne.copy(alpha = 0.42f),
                    radius = 1.6.dp.toPx(),
                    center = Offset(w * sx, h * sy)
                )
            }

            // Side Palace Walls
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(MahoganyDeep, PalaceStoneDark, Color.Transparent),
                    startX = 0f,
                    endX = w * 0.28f
                ),
                topLeft = Offset.Zero,
                size = Size(w * 0.28f, horizonY)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, PalaceStoneDark, MahoganyDeep),
                    startX = w * 0.72f,
                    endX = w
                ),
                topLeft = Offset(w * 0.72f, 0f),
                size = Size(w * 0.28f, horizonY)
            )

            // Balcony Stone Balustrade along Horizon
            val railHeight = 14.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(PalaceStoneMid, PalaceStoneDark)
                ),
                topLeft = Offset(0f, horizonY - railHeight),
                size = Size(w, railHeight)
            )
            drawLine(
                color = GoldRoyal.copy(alpha = 0.35f),
                start = Offset(0f, horizonY - railHeight),
                end = Offset(w, horizonY - railHeight),
                strokeWidth = 1.4.dp.toPx()
            )

            // 2. Crimson Velvet Palace Floor with Perspective Gold Inlay
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(CrimsonVelvet, CrimsonCarpet, MahoganyDeep),
                    startY = horizonY,
                    endY = h
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )

            // Perspective carpet runner lines toward horizon
            val runnerPath = Path().apply {
                moveTo(w * 0.22f, horizonY)
                lineTo(w * 0.78f, horizonY)
                lineTo(w * 0.96f, h)
                lineTo(w * 0.04f, h)
                close()
            }
            drawPath(
                path = runnerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF6E1722).copy(alpha = 0.55f),
                        CrimsonCarpet.copy(alpha = 0.85f)
                    ),
                    startY = horizonY,
                    endY = h
                )
            )
            drawPath(
                path = runnerPath,
                color = GoldRoyal.copy(alpha = 0.28f),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Subtle crimson stair steps on left & right wings
            for (step in 0 until 4) {
                val yStep = horizonY + step * 7.dp.toPx()
                val stepW = w * (0.17f - step * 0.014f)
                drawRect(
                    color = GoldRoyal.copy(alpha = 0.14f),
                    topLeft = Offset(0f, yStep),
                    size = Size(stepW, 2.dp.toPx())
                )
                drawRect(
                    color = GoldRoyal.copy(alpha = 0.14f),
                    topLeft = Offset(w - stepW, yStep),
                    size = Size(stepW, 2.dp.toPx())
                )
            }

            // 3. Carved Architectural Columns & Glowing Golden Sconces
            val pillarPositions = listOf(0.08f, 0.25f, 0.75f, 0.92f)
            pillarPositions.forEachIndexed { idx, xFrac ->
                val isOuter = idx == 0 || idx == 3
                val pillarW = (if (isOuter) 34.dp else 24.dp).toPx()
                val pillarX = w * xFrac - pillarW / 2f
                val pillarBottom = horizonY + (if (isOuter) 10.dp else 2.dp).toPx()

                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            PalaceStoneDark,
                            PalaceStoneMid,
                            PalaceStoneDark
                        ),
                        startX = pillarX,
                        endX = pillarX + pillarW
                    ),
                    topLeft = Offset(pillarX, 0f),
                    size = Size(pillarW, pillarBottom),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                // Gold column capital & base trim
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(GoldAntique, GoldChampagne, GoldAntique),
                        startX = pillarX - 4.dp.toPx(),
                        endX = pillarX + pillarW + 4.dp.toPx()
                    ),
                    topLeft = Offset(pillarX - 4.dp.toPx(), 6.dp.toPx()),
                    size = Size(pillarW + 8.dp.toPx(), 6.dp.toPx())
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(GoldAntique, GoldRoyal, GoldAntique),
                        startX = pillarX - 5.dp.toPx(),
                        endX = pillarX + pillarW + 5.dp.toPx()
                    ),
                    topLeft = Offset(pillarX - 5.dp.toPx(), pillarBottom - 8.dp.toPx()),
                    size = Size(pillarW + 10.dp.toPx(), 8.dp.toPx())
                )

                // Warm amber torch glow on inner columns
                if (!isOuter) {
                    val torchCenter = Offset(w * xFrac, horizonY * 0.42f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                TorchAmber.copy(alpha = 0.58f),
                                GoldRoyal.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = torchCenter,
                            radius = 52.dp.toPx()
                        ),
                        center = torchCenter,
                        radius = 52.dp.toPx()
                    )
                    // Torch bowl & flame
                    drawRoundRect(
                        color = GoldRoyal,
                        topLeft = Offset(torchCenter.x - 5.dp.toPx(), torchCenter.y),
                        size = Size(10.dp.toPx(), 7.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFFFFE082),
                        radius = 3.8.dp.toPx(),
                        center = Offset(torchCenter.x, torchCenter.y - 3.dp.toPx())
                    )
                }
            }

            // 4. Overhead Palace Arch Trim & Soft Spotlight over the Center Table
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GoldChampagne.copy(alpha = 0.14f),
                        MahoganyRich.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.48f),
                    radius = w * 0.45f
                ),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = w * 0.45f
            )

            // Outer atmospheric vignette so UI elements stay high-contrast
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        EmeraldAbyss.copy(alpha = if (dimmedForMenus) 0.72f else 0.46f)
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.68f
                )
            )
            if (dimmedForMenus) {
                drawRect(color = EmeraldAbyss.copy(alpha = 0.36f))
            }
        }
    }
}
