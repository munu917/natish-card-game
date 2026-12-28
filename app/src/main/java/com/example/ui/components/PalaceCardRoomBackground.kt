package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
 * Luxury royal palace card-room architectural backdrop rendered procedurally with cached draw paths.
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
            .drawWithCache {
                val w = size.width
                val h = size.height
                val horizonY = h * 0.43f

                val skyBrush = Brush.verticalGradient(
                    colors = listOf(PalaceNightSky, PalaceDuskHorizon, Color(0xFF284B6E)),
                    startY = 0f,
                    endY = horizonY
                )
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
                val skylineColor = Color(0xFF0E2137).copy(alpha = 0.65f)
                val mistBrush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xFF6FA0C7).copy(alpha = 0.16f)),
                    startY = horizonY * 0.48f,
                    endY = horizonY
                )
                val starOffsets = listOf(
                    Offset(w * 0.31f, h * 0.14f),
                    Offset(w * 0.39f, h * 0.21f),
                    Offset(w * 0.46f, h * 0.11f),
                    Offset(w * 0.55f, h * 0.16f),
                    Offset(w * 0.63f, h * 0.22f),
                    Offset(w * 0.69f, h * 0.12f)
                )
                val starColor = GoldChampagne.copy(alpha = 0.42f)
                val starRadius = 1.6.dp.toPx()

                val leftWallBrush = Brush.horizontalGradient(
                    colors = listOf(MahoganyDeep, PalaceStoneDark, Color.Transparent),
                    startX = 0f,
                    endX = w * 0.28f
                )
                val rightWallBrush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, PalaceStoneDark, MahoganyDeep),
                    startX = w * 0.72f,
                    endX = w
                )
                val railHeight = 14.dp.toPx()
                val railBrush = Brush.verticalGradient(
                    colors = listOf(PalaceStoneMid, PalaceStoneDark),
                    startY = horizonY - railHeight,
                    endY = horizonY
                )
                val floorBrush = Brush.verticalGradient(
                    colors = listOf(CrimsonVelvet, CrimsonCarpet, MahoganyDeep),
                    startY = horizonY,
                    endY = h
                )
                val runnerPath = Path().apply {
                    moveTo(w * 0.22f, horizonY)
                    lineTo(w * 0.78f, horizonY)
                    lineTo(w * 0.96f, h)
                    lineTo(w * 0.04f, h)
                    close()
                }
                val runnerBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF6E1722).copy(alpha = 0.55f),
                        CrimsonCarpet.copy(alpha = 0.85f)
                    ),
                    startY = horizonY,
                    endY = h
                )
                val runnerStroke = Stroke(width = 1.6.dp.toPx())

                val pillarPositions = listOf(0.08f, 0.25f, 0.75f, 0.92f)
                val pillarCorner = CornerRadius(3.dp.toPx())
                val torchCorner = CornerRadius(2.dp.toPx())
                val railStrokeW = 1.4.dp.toPx()
                val stepUnitY = 7.dp.toPx()
                val stepH = 2.dp.toPx()
                val stepColor = GoldRoyal.copy(alpha = 0.14f)
                val torchFlameColor = Color(0xFFFFE082)
                val torchBracketW = 10.dp.toPx()
                val torchBracketH = 7.dp.toPx()
                val torchBracketHalfW = 5.dp.toPx()
                val torchFlameOffsetY = 3.dp.toPx()
                val torchFlameR = 3.8.dp.toPx()

                data class CachedPillar(
                    val bodyTopLeft: Offset,
                    val bodySize: Size,
                    val bodyBrush: Brush,
                    val topCapTopLeft: Offset,
                    val topCapSize: Size,
                    val topCapBrush: Brush,
                    val baseCapTopLeft: Offset,
                    val baseCapSize: Size,
                    val baseCapBrush: Brush,
                    val torchCenter: Offset?,
                    val torchRadius: Float,
                    val torchBrush: Brush?
                )

                val cachedPillars = pillarPositions.mapIndexed { idx, xFrac ->
                    val isOuter = idx == 0 || idx == 3
                    val pillarW = (if (isOuter) 34.dp else 24.dp).toPx()
                    val pillarX = w * xFrac - pillarW / 2f
                    val pillarBottom = horizonY + (if (isOuter) 10.dp else 2.dp).toPx()
                    val cap4 = 4.dp.toPx()
                    val cap5 = 5.dp.toPx()
                    val cap6 = 6.dp.toPx()
                    val cap8 = 8.dp.toPx()
                    val torchCenter = if (!isOuter) Offset(w * xFrac, horizonY * 0.42f) else null
                    val torchRadius = 52.dp.toPx()
                    CachedPillar(
                        bodyTopLeft = Offset(pillarX, 0f),
                        bodySize = Size(pillarW, pillarBottom),
                        bodyBrush = Brush.horizontalGradient(
                            colors = listOf(PalaceStoneDark, PalaceStoneMid, PalaceStoneDark),
                            startX = pillarX,
                            endX = pillarX + pillarW
                        ),
                        topCapTopLeft = Offset(pillarX - cap4, cap6),
                        topCapSize = Size(pillarW + cap4 * 2f, cap6),
                        topCapBrush = Brush.horizontalGradient(
                            colors = listOf(GoldAntique, GoldChampagne, GoldAntique),
                            startX = pillarX - cap4,
                            endX = pillarX + pillarW + cap4
                        ),
                        baseCapTopLeft = Offset(pillarX - cap5, pillarBottom - cap8),
                        baseCapSize = Size(pillarW + cap5 * 2f, cap8),
                        baseCapBrush = Brush.horizontalGradient(
                            colors = listOf(GoldAntique, GoldRoyal, GoldAntique),
                            startX = pillarX - cap5,
                            endX = pillarX + pillarW + cap5
                        ),
                        torchCenter = torchCenter,
                        torchRadius = torchRadius,
                        torchBrush = torchCenter?.let { center ->
                            Brush.radialGradient(
                                colors = listOf(
                                    TorchAmber.copy(alpha = 0.58f),
                                    GoldRoyal.copy(alpha = 0.22f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = torchRadius
                            )
                        }
                    )
                }

                val spotlightCenter = Offset(w * 0.5f, h * 0.48f)
                val spotlightRadius = (w * 0.45f).coerceAtLeast(1f)
                val spotlightBrush = Brush.radialGradient(
                    colors = listOf(
                        GoldChampagne.copy(alpha = 0.14f),
                        MahoganyRich.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = spotlightCenter,
                    radius = spotlightRadius
                )
                val vignetteRadius = (maxOf(w, h) * 0.68f).coerceAtLeast(1f)
                val vignetteBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        EmeraldAbyss.copy(alpha = if (dimmedForMenus) 0.72f else 0.46f)
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = vignetteRadius
                )
                val menuDimColor = EmeraldAbyss.copy(alpha = 0.36f)
                val railGoldColor = GoldRoyal.copy(alpha = 0.35f)
                val runnerGoldColor = GoldRoyal.copy(alpha = 0.28f)

                onDrawBehind {
                    drawRect(
                        brush = skyBrush,
                        topLeft = Offset.Zero,
                        size = Size(w, horizonY)
                    )
                    drawPath(path = skyline, color = skylineColor)
                    drawRect(
                        brush = mistBrush,
                        topLeft = Offset(w * 0.20f, horizonY * 0.48f),
                        size = Size(w * 0.60f, horizonY * 0.52f)
                    )
                    for (star in starOffsets) {
                        drawCircle(color = starColor, radius = starRadius, center = star)
                    }
                    drawRect(
                        brush = leftWallBrush,
                        topLeft = Offset.Zero,
                        size = Size(w * 0.28f, horizonY)
                    )
                    drawRect(
                        brush = rightWallBrush,
                        topLeft = Offset(w * 0.72f, 0f),
                        size = Size(w * 0.28f, horizonY)
                    )
                    drawRect(
                        brush = railBrush,
                        topLeft = Offset(0f, horizonY - railHeight),
                        size = Size(w, railHeight)
                    )
                    drawLine(
                        color = railGoldColor,
                        start = Offset(0f, horizonY - railHeight),
                        end = Offset(w, horizonY - railHeight),
                        strokeWidth = railStrokeW
                    )
                    drawRect(
                        brush = floorBrush,
                        topLeft = Offset(0f, horizonY),
                        size = Size(w, h - horizonY)
                    )
                    drawPath(path = runnerPath, brush = runnerBrush)
                    drawPath(
                        path = runnerPath,
                        color = runnerGoldColor,
                        style = runnerStroke
                    )

                    for (step in 0 until 4) {
                        val yStep = horizonY + step * stepUnitY
                        val stepW = w * (0.17f - step * 0.014f)
                        drawRect(
                            color = stepColor,
                            topLeft = Offset(0f, yStep),
                            size = Size(stepW, stepH)
                        )
                        drawRect(
                            color = stepColor,
                            topLeft = Offset(w - stepW, yStep),
                            size = Size(stepW, stepH)
                        )
                    }

                    for (p in cachedPillars) {
                        drawRoundRect(
                            brush = p.bodyBrush,
                            topLeft = p.bodyTopLeft,
                            size = p.bodySize,
                            cornerRadius = pillarCorner
                        )
                        drawRect(
                            brush = p.topCapBrush,
                            topLeft = p.topCapTopLeft,
                            size = p.topCapSize
                        )
                        drawRect(
                            brush = p.baseCapBrush,
                            topLeft = p.baseCapTopLeft,
                            size = p.baseCapSize
                        )
                        val torchCenter = p.torchCenter
                        val torchBrush = p.torchBrush
                        if (torchCenter != null && torchBrush != null) {
                            drawCircle(
                                brush = torchBrush,
                                center = torchCenter,
                                radius = p.torchRadius
                            )
                            drawRoundRect(
                                color = GoldRoyal,
                                topLeft = Offset(torchCenter.x - torchBracketHalfW, torchCenter.y),
                                size = Size(torchBracketW, torchBracketH),
                                cornerRadius = torchCorner
                            )
                            drawCircle(
                                color = torchFlameColor,
                                radius = torchFlameR,
                                center = Offset(torchCenter.x, torchCenter.y - torchFlameOffsetY)
                            )
                        }
                    }

                    drawCircle(
                        brush = spotlightBrush,
                        center = spotlightCenter,
                        radius = spotlightRadius
                    )
                    drawRect(brush = vignetteBrush)
                    if (dimmedForMenus) {
                        drawRect(color = menuDimColor)
                    }
                }
            }
    )
}
