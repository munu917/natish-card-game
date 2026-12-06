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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.SuitCrimson
import com.example.ui.theme.SuitObsidian

@Composable
fun PlayingCardFront(
    card: PlayingCard,
    modifier: Modifier = Modifier,
    width: Dp = 62.dp,
    height: Dp = 88.dp,
    selected: Boolean = false,
    liftAmount: Dp = (-13).dp,
    fanRotation: Float = 0f,
    isHovered: Boolean = false,
    isPressed: Boolean = false,
    isDragReadyToPlay: Boolean = false,
    isIllegalFeedback: Boolean = false,
    extraScale: Float = 1f,
    onClick: (() -> Unit)? = null
) {
    val targetLift = when {
        selected -> liftAmount
        isHovered -> (-5).dp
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
        isDragReadyToPlay -> 1.11f
        isPressed -> 0.97f
        selected -> 1.08f
        isHovered -> 1.03f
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
        targetValue = if (selected || isDragReadyToPlay) 0f else fanRotation,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cardTilt"
    )

    val suit = card.cardSuit()
    val inkColor = when {
        card.joker -> GoldAntique
        suit.isRed -> SuitCrimson
        else -> SuitObsidian
    }
    val isCourtCard = card.rank in setOf("K", "Q", "J")
    val isAce = card.rank == "A"

    val borderWidth = when {
        isIllegalFeedback -> 2.5.dp
        isDragReadyToPlay -> 2.6.dp
        selected -> 2.5.dp
        isHovered -> 1.6.dp
        else -> 1.dp
    }
    val borderColor = when {
        isIllegalFeedback -> SuitCrimson
        isDragReadyToPlay -> GoldChampagne
        selected -> GoldRoyal
        isHovered -> GoldChampagne.copy(alpha = 0.75f)
        else -> Color(0xFFD5C8AE)
    }
    val shadowColor = when {
        isIllegalFeedback -> SuitCrimson
        selected || isDragReadyToPlay -> GoldRoyal
        else -> Color.Black
    }

    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .offset(y = liftOffset)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = animatedRotation
            }
            .size(width = width, height = height)
            .shadow(
                elevation = if (selected || isDragReadyToPlay) 16.dp else if (isHovered) 10.dp else 7.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = IvoryCard,
        border = BorderStroke(
            width = borderWidth,
            color = borderColor
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFFDF8), IvoryCard, Color(0xFFF3E9D2))
                    )
                )
                .padding(4.dp)
        ) {
            if (card.joker) {
                // Ornate Gold & Crimson Joker Card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .border(1.dp, GoldRoyal.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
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
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "Joker card",
                            tint = GoldAntique,
                            modifier = Modifier.size((width.value * 0.42f).dp)
                        )
                        Text(
                            text = "JOKER",
                            color = SuitCrimson,
                            fontSize = (width.value * 0.14f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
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
                // Top-left corner index
                Column(
                    modifier = Modifier.align(Alignment.TopStart),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = card.rank,
                        color = inkColor,
                        fontSize = (width.value * 0.24f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = (width.value * 0.25f).sp
                    )
                    Text(
                        text = suit.symbol,
                        color = inkColor,
                        fontSize = (width.value * 0.20f).sp,
                        lineHeight = (width.value * 0.21f).sp
                    )
                }

                // Center Artwork (Royal Frame for Court Cards, Medallion for Ace, Pip Cluster for Numbers)
                when {
                    isCourtCard -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(width = width * 0.56f, height = height * 0.54f)
                                .border(
                                    width = 1.dp,
                                    color = GoldRoyal.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(5.dp)
                                )
                                .background(
                                    color = inkColor.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(5.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = "${card.rank} court emblem",
                                    tint = GoldAntique,
                                    modifier = Modifier.size((width.value * 0.24f).dp)
                                )
                                Text(
                                    text = "${card.rank}${suit.symbol}",
                                    color = inkColor,
                                    fontSize = (width.value * 0.22f).sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    isAce -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size((width.value * 0.52f).dp)
                                .border(
                                    width = 1.dp,
                                    color = GoldRoyal.copy(alpha = 0.55f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suit.symbol,
                                color = inkColor,
                                fontSize = (width.value * 0.42f).sp
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = suit.symbol,
                            color = inkColor,
                            fontSize = (width.value * 0.38f).sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Bottom-right inverted corner index
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .graphicsLayer { rotationZ = 180f },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = card.rank,
                        color = inkColor,
                        fontSize = (width.value * 0.20f).sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (width.value * 0.21f).sp
                    )
                    Text(
                        text = suit.symbol,
                        color = inkColor,
                        fontSize = (width.value * 0.17f).sp,
                        lineHeight = (width.value * 0.18f).sp
                    )
                }
            }
        }
    }
}

@Composable
fun PlayingCardBack(
    modifier: Modifier = Modifier,
    width: Dp = 44.dp,
    height: Dp = 64.dp
) {
    val shape = RoundedCornerShape(7.dp)
    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .shadow(4.dp, shape),
        shape = shape,
        color = IvoryCard,
        border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.9f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(RoundedCornerShape(5.dp))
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
    modifier: Modifier = Modifier
) {
    val visibleBacks = cardCount.coerceIn(0, 5)
    if (visibleBacks == 0) return

    Box(
        modifier = modifier.height(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy((-11).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(visibleBacks) { index ->
                val angle = (index - (visibleBacks - 1) / 2f) * 6f
                PlayingCardBack(
                    width = 17.dp,
                    height = 24.dp,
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
    val icons = listOf(
        Icons.Filled.WorkspacePremium,
        Icons.Filled.Star,
        Icons.Filled.Diamond,
        Icons.Filled.Shield,
        Icons.Filled.EmojiEvents,
        Icons.Filled.Favorite,
        Icons.Filled.MilitaryTech,
        Icons.Filled.AutoAwesome,
        Icons.Filled.Verified,
        Icons.Filled.LocalFireDepartment,
        Icons.Filled.FilterVintage,
        Icons.Filled.Casino
    )
    val icon = icons[avatarIndex.coerceIn(0, icons.lastIndex)]
    val accent = if (teamIndex == 0) GoldChampagne else Color(0xFFDDE5EE)
    val bg = if (teamIndex == 0) Color(0xFF1A4B35) else Color(0xFF123629)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Player avatar emblem",
            tint = accent,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

@Composable
fun SuitBadgeChip(
    suit: CardSuit,
    revealed: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = EmeraldAbyss.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.75f))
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
