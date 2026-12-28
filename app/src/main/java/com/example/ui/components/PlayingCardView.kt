package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.tween
import com.example.R
import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.ui.theme.CrimsonVelvet
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldBurnished
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.IvoryEdgeShadow
import com.example.ui.theme.IvoryLaminated
import com.example.ui.theme.SuitCrimson
import com.example.ui.theme.SuitObsidian

private val CardFrontShape = RoundedCornerShape(9.dp)
private val CardInnerFrameShape = RoundedCornerShape(6.dp)
private val CourtFrameShape = RoundedCornerShape(5.dp)
private val CardBackShape = RoundedCornerShape(6.dp)
private val CardBackInnerShape = RoundedCornerShape(4.dp)
private val SuitBadgeShape = RoundedCornerShape(50)
private val JokerCrownBrush = Brush.verticalGradient(listOf(GoldHighlight, GoldRoyal, GoldAntique))
private val CourtHeadgearBrush = Brush.verticalGradient(listOf(GoldChampagne, GoldBurnished))
private val CardSheenBaseColor = Color.White
private val CardDimOverlayColor = Color(0xFF1A201D)
private val MutedGoldBorderColor = Color(0xFF6B706E)
private val CardDefaultBorderColor = Color(0xFFD2C3A3)
private val CardDisabledBorderColor = Color(0xFF9AA3A0)
private val CardDisabledTargetBorderColor = Color(0xFF6B726F)
private val MutedRedInk = Color(0xFF7D4848)
private val MutedBlackInk = Color(0xFF3F4543)
private val MutedTopSurface = Color(0xFFB3B9B6)
private val MutedMidSurface = Color(0xFF9EA5A2)
private val MutedBottomSurface = Color(0xFF838987)

@Composable
fun PlayingCardFront(
    card: PlayingCard,
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 94.dp,
    selected: Boolean = false,
    liftAmount: Dp = (-14).dp,
    fanRotation: Float = 0f,
    isHovered: Boolean = false,
    isPressed: Boolean = false,
    isDragReadyToPlay: Boolean = false,
    isIllegalPlay: Boolean = false,
    isIllegalFeedback: Boolean = false,
    extraScale: Float = 1f,
    onClick: (() -> Unit)? = null
) {
    val effectiveLift = if (isIllegalPlay && selected) (-6).dp else liftAmount
    val targetLift = when {
        selected -> effectiveLift
        isHovered && !isIllegalPlay -> (-5).dp
        else -> 0.dp
    }
    val liftOffset by animateDpAsState(
        targetValue = targetLift,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cardLift"
    )
    val targetScale = when {
        isDragReadyToPlay && !isIllegalPlay -> 1.12f
        isPressed -> 0.97f
        selected && !isIllegalPlay -> 1.09f
        selected -> 1.03f
        isHovered && !isIllegalPlay -> 1.04f
        else -> 1f
    } * extraScale
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cardScale"
    )
    val animatedRotation by animateFloatAsState(
        targetValue = if (selected || (isDragReadyToPlay && !isIllegalPlay)) 0f else fanRotation,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cardTilt"
    )
    val greyFactorState = animateFloatAsState(
        targetValue = if (isIllegalPlay) 1f else 0f,
        animationSpec = tween(durationMillis = 190),
        label = "illegalCardGrey"
    )
    val greyFactor = greyFactorState.value

    val suit = card.cardSuit()
    val rawInkColor = when {
        card.joker -> GoldAntique
        suit.isRed -> SuitCrimson
        else -> SuitObsidian
    }
    val mutedInk = if (suit.isRed) MutedRedInk else MutedBlackInk
    val inkColor = lerp(rawInkColor, mutedInk, greyFactor)
    val isCourtCard = card.rank == "K" || card.rank == "Q" || card.rank == "J"
    val isAce = card.rank == "A"

    val borderWidth = when {
        isIllegalFeedback -> 2.4.dp
        isDragReadyToPlay && !isIllegalPlay -> 2.6.dp
        selected && !isIllegalPlay -> 2.4.dp
        selected -> 1.6.dp
        isHovered && !isIllegalPlay -> 1.6.dp
        else -> 1.1.dp
    }
    val baseBorderColor = when {
        isIllegalFeedback -> SuitCrimson
        isDragReadyToPlay && !isIllegalPlay -> GoldHighlight
        selected && !isIllegalPlay -> GoldChampagne
        selected -> CardDisabledBorderColor
        isHovered && !isIllegalPlay -> GoldChampagne.copy(alpha = 0.8f)
        else -> CardDefaultBorderColor
    }
    val borderColor = if (isIllegalFeedback) {
        SuitCrimson
    } else {
        lerp(baseBorderColor, CardDisabledTargetBorderColor, greyFactor * 0.85f)
    }
    val shadowColor = when {
        isIllegalFeedback -> SuitCrimson
        (selected || isDragReadyToPlay) && !isIllegalPlay -> GoldRoyal
        else -> Color.Black
    }

    val topSurface = lerp(IvoryLaminated, MutedTopSurface, greyFactor)
    val midSurface = lerp(IvoryCard, MutedMidSurface, greyFactor)
    val bottomSurface = lerp(IvoryEdgeShadow, MutedBottomSurface, greyFactor)

    Surface(
        modifier = modifier
            .graphicsLayer {
                translationY = liftOffset.toPx()
                scaleX = scale
                scaleY = scale
                rotationZ = animatedRotation
            }
            .size(width = width, height = height)
            .shadow(
                elevation = when {
                    isIllegalPlay -> 4.dp
                    selected || isDragReadyToPlay -> 18.dp
                    isHovered -> 11.dp
                    else -> 8.dp
                },
                shape = CardFrontShape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(CardFrontShape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = CardFrontShape,
        color = midSurface,
        border = BorderStroke(
            width = borderWidth,
            color = borderColor
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val gradient = Brush.verticalGradient(
                        listOf(topSurface, midSurface, bottomSurface)
                    )
                    val start = Offset(3.dp.toPx(), 1.dp.toPx())
                    val end = Offset(size.width - 3.dp.toPx(), 1.dp.toPx())
                    val strokeW = 1.2.dp.toPx()
                    onDrawBehind {
                        drawRect(brush = gradient)
                        val g = greyFactorState.value
                        drawLine(
                            color = CardSheenBaseColor.copy(alpha = 0.75f * (1f - g * 0.7f)),
                            start = start,
                            end = end,
                            strokeWidth = strokeW
                        )
                    }
                }
        ) {
            if (card.joker) {
                // Ornate Royal Crowned Joker Card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .border(
                            1.2.dp,
                            lerp(GoldRoyal.copy(alpha = 0.85f), MutedGoldBorderColor, greyFactor),
                            CardInnerFrameShape
                        )
                        .drawWithCache {
                            val radial = Brush.radialGradient(
                                listOf(
                                    GoldChampagne.copy(alpha = 0.16f * (1f - greyFactor * 0.75f)),
                                    Color.Transparent
                                )
                            )
                            onDrawBehind {
                                drawRect(brush = radial)
                            }
                        }
                        .padding(3.dp)
                ) {
                    Text(
                        text = "★",
                        color = SuitCrimson,
                        fontSize = (width.value * 0.17f).sp,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size((width.value * 0.42f).dp)
                                .drawWithCache {
                                    val w = size.width
                                    val h = size.height
                                    val crown = Path().apply {
                                        moveTo(w * 0.14f, h * 0.76f)
                                        lineTo(w * 0.10f, h * 0.34f)
                                        lineTo(w * 0.34f, h * 0.52f)
                                        lineTo(w * 0.50f, h * 0.18f)
                                        lineTo(w * 0.66f, h * 0.52f)
                                        lineTo(w * 0.90f, h * 0.34f)
                                        lineTo(w * 0.86f, h * 0.76f)
                                        close()
                                    }
                                    val crownStroke = Stroke(width = 1.dp.toPx())
                                    onDrawBehind {
                                        drawPath(path = crown, brush = JokerCrownBrush)
                                        drawPath(path = crown, color = CrimsonVelvet, style = crownStroke)
                                        drawCircle(SuitCrimson, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.18f))
                                        drawCircle(GoldChampagne, radius = w * 0.07f, center = Offset(w * 0.10f, h * 0.32f))
                                        drawCircle(GoldChampagne, radius = w * 0.07f, center = Offset(w * 0.90f, h * 0.32f))
                                    }
                                }
                        )
                        Text(
                            text = "JOKER",
                            color = SuitCrimson,
                            fontSize = (width.value * 0.145f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            letterSpacing = 0.6.sp
                        )
                    }
                    Text(
                        text = "★",
                        color = SuitCrimson,
                        fontSize = (width.value * 0.17f).sp,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
            } else {
                // Top-left crisp index
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 4.dp, top = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = card.rank,
                        color = inkColor,
                        fontSize = (width.value * 0.255f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = (width.value * 0.26f).sp
                    )
                    Text(
                        text = suit.symbol,
                        color = inkColor,
                        fontSize = (width.value * 0.22f).sp,
                        lineHeight = (width.value * 0.22f).sp
                    )
                }

                // Center Artwork: Ornate Royal Court Portrait, Ace Medallion, or Pip Composition
                when {
                    isCourtCard -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(width = width * 0.56f, height = height * 0.56f)
                                .border(
                                    width = 1.dp,
                                    color = GoldRoyal.copy(alpha = 0.85f),
                                    shape = CourtFrameShape
                                )
                                .drawWithCache {
                                    val courtBrush = Brush.verticalGradient(
                                        listOf(
                                            GoldRoyal.copy(alpha = 0.14f),
                                            inkColor.copy(alpha = 0.07f),
                                            GoldRoyal.copy(alpha = 0.14f)
                                        )
                                    )
                                    onDrawBehind {
                                        drawRect(brush = courtBrush)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size((width.value * 0.28f).dp, (width.value * 0.21f).dp)
                                        .drawWithCache {
                                            val w = size.width
                                            val h = size.height
                                            val headgear = Path().apply {
                                                when (card.rank) {
                                                    "K" -> {
                                                        moveTo(w * 0.12f, h * 0.86f)
                                                        lineTo(w * 0.10f, h * 0.28f)
                                                        lineTo(w * 0.34f, h * 0.52f)
                                                        lineTo(w * 0.50f, h * 0.14f)
                                                        lineTo(w * 0.66f, h * 0.52f)
                                                        lineTo(w * 0.90f, h * 0.28f)
                                                        lineTo(w * 0.88f, h * 0.86f)
                                                        close()
                                                    }
                                                    "Q" -> {
                                                        moveTo(w * 0.16f, h * 0.86f)
                                                        quadraticTo(w * 0.24f, h * 0.32f, w * 0.38f, h * 0.48f)
                                                        lineTo(w * 0.50f, h * 0.16f)
                                                        lineTo(w * 0.62f, h * 0.48f)
                                                        quadraticTo(w * 0.76f, h * 0.32f, w * 0.84f, h * 0.86f)
                                                        close()
                                                    }
                                                    else -> {
                                                        moveTo(w * 0.20f, h * 0.86f)
                                                        lineTo(w * 0.26f, h * 0.42f)
                                                        lineTo(w * 0.50f, h * 0.18f)
                                                        lineTo(w * 0.74f, h * 0.42f)
                                                        lineTo(w * 0.80f, h * 0.86f)
                                                        close()
                                                    }
                                                }
                                            }
                                            onDrawBehind {
                                                drawPath(path = headgear, brush = CourtHeadgearBrush)
                                                drawCircle(inkColor, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.56f))
                                            }
                                        }
                                )
                                Text(
                                    text = "${card.rank}${suit.symbol}",
                                    color = inkColor,
                                    fontSize = (width.value * 0.24f).sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    isAce -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size((width.value * 0.56f).dp)
                                .border(
                                    width = 1.2.dp,
                                    color = GoldRoyal.copy(alpha = 0.75f),
                                    shape = CircleShape
                                )
                                .background(
                                    GoldRoyal.copy(alpha = 0.08f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suit.symbol,
                                color = inkColor,
                                fontSize = (width.value * 0.44f).sp
                            )
                        }
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(width = width * 0.58f, height = height * 0.52f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suit.symbol,
                                color = inkColor.copy(alpha = 0.13f),
                                fontSize = (width.value * 0.46f).sp
                            )
                            Text(
                                text = suit.symbol,
                                color = inkColor,
                                fontSize = (width.value * 0.36f).sp
                            )
                        }
                    }
                }

                // Bottom-right inverted corner index
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 4.dp, bottom = 2.dp)
                        .graphicsLayer { rotationZ = 180f },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = card.rank,
                        color = inkColor,
                        fontSize = (width.value * 0.21f).sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (width.value * 0.22f).sp
                    )
                    Text(
                        text = suit.symbol,
                        color = inkColor,
                        fontSize = (width.value * 0.18f).sp,
                        lineHeight = (width.value * 0.19f).sp
                    )
                }
            }

            if (greyFactor > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = greyFactor }
                        .background(CardDimOverlayColor.copy(alpha = 0.24f))
                )
            }
        }
    }
}

@Composable
fun PlayingCardBack(
    modifier: Modifier = Modifier,
    width: Dp = 44.dp,
    height: Dp = 64.dp,
    enableShadow: Boolean = true
) {
    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .then(if (enableShadow) Modifier.shadow(4.dp, CardBackShape) else Modifier),
        shape = CardBackShape,
        color = IvoryCard,
        border = BorderStroke(1.1.dp, GoldRoyal.copy(alpha = 0.92f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(1.8.dp)
                .clip(CardBackInnerShape)
                .background(EmeraldDeep)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_card_back_1795791876699),
                contentDescription = "Face-down playing card",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun MiniCardBackFan(
    cardCount: Int,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 18.dp,
    cardHeight: Dp = 26.dp
) {
    val visibleBacks = cardCount.coerceIn(0, 6)
    if (visibleBacks == 0) return

    Box(
        modifier = modifier.height(cardHeight + 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(-(cardWidth * 0.68f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(visibleBacks) { index ->
                val angle = (index - (visibleBacks - 1) / 2f) * 6.5f
                PlayingCardBack(
                    width = cardWidth,
                    height = cardHeight,
                    enableShadow = false,
                    modifier = Modifier.graphicsLayer { rotationZ = angle }
                )
            }
        }
    }
}

@Composable
fun RoyalAvatarBadge(
    avatarIndex: Int,
    teamIndex: Int,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    FramedRoyalAvatar(
        avatarIndex = avatarIndex,
        teamIndex = teamIndex,
        size = size,
        modifier = modifier
    )
}

@Composable
fun SuitBadgeChip(
    suit: CardSuit,
    revealed: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = SuitBadgeShape,
        color = EmeraldAbyss.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (revealed && suit != CardSuit.NONE) {
                Text(
                    text = suit.symbol,
                    color = if (suit.isRed) SuitCrimson else GoldChampagne,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = suit.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldChampagne,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = "Trump card hidden",
                    tint = GoldRoyal,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "TRUMP HIDDEN",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldChampagne
                )
            }
        }
    }
}
