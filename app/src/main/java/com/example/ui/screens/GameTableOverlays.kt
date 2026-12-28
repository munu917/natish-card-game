package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.audio.AudioSettings
import com.example.data.model.RoomSeat
import com.example.game.BidLevel
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.HandOutcome
import com.example.game.TrumpOption
import com.example.ui.components.PlayingCardBack
import com.example.ui.components.PlayingCardFront
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

@Composable
private fun CompactLowDimDialog(
    onDismissRequest: () -> Unit,
    dimAmount: Float = 0.18f,
    bottomReservePadding: Dp = 90.dp,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            if (window != null) {
                window.setDimAmount(dimAmount)
                val controller = WindowCompat.getInsetsController(window, dialogView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = bottomReservePadding),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
                exit = fadeOut(tween(100))
            ) {
                content()
            }
        }
    }
}

@Composable
fun AuctionFloatingBar(
    gameState: CourtPieceGameState,
    isMyTurn: Boolean,
    isActionLoading: Boolean,
    onSubmitBid: (BidLevel?) -> Unit,
    modifier: Modifier = Modifier
) {
    val validBids = CourtPieceEngine.validNormalBids(gameState)
    val highestText = gameState.highestBid?.let { bid ->
        val bidderName = gameState.highestBidderSeatIndex
            ?.let { idx -> gameState.seats.firstOrNull { it.seatIndex == idx }?.displayName }
            ?: ""
        "High: ${bid.label} ($bidderName)"
    } ?: "Opening Bid"

    Column(
        modifier = modifier
            .widthIn(max = 480.dp)
            .testTag("auction_floating_bar"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Crowned Gold Pill Header (inspired by luxury card-room modal headers)
        Surface(
            shape = RoundedCornerShape(50),
            color = EmeraldCardSurface,
            border = BorderStroke(1.5.dp, GoldChampagne),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = "Normal auction",
                    tint = GoldHighlight,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isMyTurn) "YOUR AUCTION · $highestText" else highestText,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldHighlight,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isMyTurn) {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldDeep.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, GoldRoyal),
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BidLevel.entries.forEach { level ->
                        val enabled = level in validBids && !isActionLoading
                        Button(
                            onClick = { onSubmitBid(level) },
                            enabled = enabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (level == BidLevel.COURT) GoldHighlight else GoldRoyal,
                                contentColor = EmeraldAbyss,
                                disabledContainerColor = EmeraldCardSurface.copy(alpha = 0.55f),
                                disabledContentColor = MutedSage.copy(alpha = 0.35f)
                            ),
                            border = if (enabled) BorderStroke(1.dp, GoldHighlight) else null,
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("bid_button_${level.name.lowercase()}")
                        ) {
                            Text(
                                text = level.label,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onSubmitBid(null) },
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = EmeraldCardSurface.copy(alpha = 0.7f),
                            contentColor = CreamText
                        ),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bid_pass_button")
                    ) {
                        Text("Pass", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TrumpSelectionModal(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    isActionLoading: Boolean,
    onSelectTrump: (TrumpOption) -> Unit,
    onSelectTrumpPicker: (() -> Unit)? = null
) {
    val jokerEligible = gameState.jokerInFirstFiveSeatIndex == mySeatIndex
    val bidLabel = gameState.highestBid?.label ?: "Bid"

    CompactLowDimDialog(
        onDismissRequest = {},
        dimAmount = 0.18f,
        bottomReservePadding = 96.dp
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = EmeraldDeep.copy(alpha = 0.96f),
            border = BorderStroke(1.6.dp, GoldRoyal),
            shadowElevation = 14.dp,
            modifier = Modifier
                .widthIn(min = 310.dp, max = 420.dp)
                .testTag("trump_selection_modal")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Hidden trump",
                        tint = GoldChampagne,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Select Hidden Trump ($bidLabel)",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Only you see this trump until any player reveals when void.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamText.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TrumpOption.SPADES,
                        TrumpOption.HEARTS,
                        TrumpOption.DIAMONDS,
                        TrumpOption.CLUBS
                    ).forEach { option ->
                        val isRed = option.suit.isRed
                        Button(
                            onClick = { onSelectTrump(option) },
                            enabled = !isActionLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldCardSurface,
                                contentColor = if (isRed) Color(0xFFFF7B7B) else GoldChampagne
                            ),
                            border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.8f)),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("trump_option_${option.name.lowercase()}")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = option.suit.symbol,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (jokerEligible) {
                    Button(
                        onClick = { onSelectTrump(TrumpOption.JOKER) },
                        enabled = !isActionLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldRoyal,
                            contentColor = EmeraldAbyss
                        ),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("trump_option_joker")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "Joker trump",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Joker Trump (Eligible — in First 5)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (onSelectTrumpPicker != null) {
                    HorizontalDivider(color = GoldRoyal.copy(alpha = 0.25f))
                    OutlinedButton(
                        onClick = onSelectTrumpPicker,
                        enabled = !isActionLoading,
                        border = BorderStroke(1.2.dp, GoldChampagne.copy(alpha = 0.9f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = EmeraldCardSurface.copy(alpha = 0.9f),
                            contentColor = GoldChampagne
                        ),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("trump_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Style,
                            contentDescription = "Trump Pick from 3 Cards",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.trump_picker_button),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrumpPickerSelectionOverlay(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    isActionLoading: Boolean,
    onPickCandidate: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelector = gameState.bidderSeatIndex == mySeatIndex
    val bidderName = gameState.seats
        .firstOrNull { it.seatIndex == gameState.bidderSeatIndex }
        ?.displayName
        ?.ifBlank { CourtPieceEngine.seatCode(gameState.bidderSeatIndex, gameState.playerCount) }
        ?: CourtPieceEngine.seatCode(gameState.bidderSeatIndex, gameState.playerCount)

    if (!isSelector) {
        Column(
            modifier = modifier.testTag("trump_picker_waiting_overlay"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (-1..1).forEach { slotOffset ->
                    PlayingCardBack(
                        width = 44.dp,
                        height = 64.dp,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = slotOffset * 7f
                        }
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = EmeraldDeep.copy(alpha = 0.92f),
                border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.8f)),
                shadowElevation = 8.dp
            ) {
                Text(
                    text = stringResource(R.string.trump_picker_waiting, bidderName),
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldChampagne,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
        return
    }

    val density = LocalDensity.current
    var pickedIndex by remember(
        gameState.handNumber,
        gameState.redealCount,
        gameState.trumpPickerCandidates
    ) {
        mutableIntStateOf(-1)
    }
    var hasSubmitted by remember(
        gameState.handNumber,
        gameState.redealCount,
        gameState.trumpPickerCandidates
    ) {
        mutableStateOf(false)
    }

    val dealProgress = remember(gameState.handNumber, gameState.redealCount) { Animatable(0f) }
    val flipProgress = remember(gameState.handNumber, gameState.redealCount) { Animatable(0f) }
    val glideProgress = remember(gameState.handNumber, gameState.redealCount) { Animatable(0f) }

    LaunchedEffect(gameState.handNumber, gameState.redealCount) {
        dealProgress.snapTo(0f)
        dealProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    LaunchedEffect(pickedIndex) {
        if (pickedIndex in 0..2 && !hasSubmitted) {
            flipProgress.snapTo(0f)
            glideProgress.snapTo(0f)
            flipProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
            delay(540L)
            glideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
            if (!hasSubmitted) {
                hasSubmitted = true
                onPickCandidate(pickedIndex)
            }
        }
    }

    val chosenCard = gameState.trumpPickerCandidates.getOrNull(pickedIndex)
    val chosenLabel = chosenCard?.let { card ->
        if (card.joker) "Joker (Joker Trump)"
        else "${card.rank}${card.cardSuit().symbol} (${card.cardSuit().label} Trump)"
    }

    Column(
        modifier = modifier.testTag("trump_picker_selection_overlay"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact floating instruction pill on felt (no popup box)
        Surface(
            shape = RoundedCornerShape(50),
            color = EmeraldDeep.copy(alpha = 0.92f),
            border = BorderStroke(1.3.dp, if (chosenCard != null) StatusOnline else GoldChampagne),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Style,
                    contentDescription = "Trump Picker",
                    tint = if (chosenCard != null) StatusOnline else GoldHighlight,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (chosenLabel != null) {
                        "Reserved privately: $chosenLabel"
                    } else {
                        "Tap 1 of 3 cards for Hidden Trump (2 enter your hand)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (chosenCard != null) StatusOnline else GoldChampagne,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Direct on-table 3-card fan with single-tap flip & glide
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            (0 until 3).forEach { index ->
                val isPicked = pickedIndex == index
                val hasSelection = pickedIndex != -1
                val dealScale = lerp(0.55f, 1f, dealProgress.value)
                val dealDropPx = with(density) { lerp(-24.dp.toPx(), 0f, dealProgress.value) }
                val fanAngle = (index - 1) * 7f

                val glideT = glideProgress.value
                val glideX = with(density) {
                    when {
                        !hasSelection -> 0f
                        isPicked -> lerp(0f, 165.dp.toPx(), glideT)
                        else -> lerp(0f, ((index - 1) * -12).dp.toPx(), glideT)
                    }
                }
                val glideY = with(density) {
                    when {
                        !hasSelection -> 0f
                        isPicked -> lerp(0f, 74.dp.toPx(), glideT)
                        else -> lerp(0f, 88.dp.toPx(), glideT)
                    }
                }
                val cardAlpha = if (hasSelection) lerp(1f, 0f, glideT) else dealProgress.value.coerceIn(0f, 1f)
                val finalScale = dealScale * if (hasSelection) {
                    if (isPicked) lerp(1.06f, 0.56f, glideT) else lerp(0.95f, 0.72f, glideT)
                } else {
                    1f
                }

                val flipT = if (isPicked) flipProgress.value else 0f
                val flipScaleX = if (isPicked) abs(cos(flipT * PI)).toFloat().coerceAtLeast(0.06f) else 1f
                val showFace = isPicked && flipT >= 0.5f && chosenCard != null

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .graphicsLayer {
                            translationX = glideX
                            translationY = dealDropPx + glideY
                            scaleX = finalScale * flipScaleX
                            scaleY = finalScale
                            rotationZ = if (isPicked) lerp(fanAngle, 0f, flipT) else fanAngle
                            alpha = cardAlpha
                        }
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(
                            enabled = !isActionLoading && pickedIndex == -1 && !hasSubmitted
                        ) {
                            pickedIndex = index
                        }
                        .testTag("trump_picker_card_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    if (showFace && chosenCard != null) {
                        PlayingCardFront(
                            card = chosenCard,
                            width = 64.dp,
                            height = 92.dp,
                            selected = true
                        )
                    } else {
                        PlayingCardBack(
                            width = 64.dp,
                            height = 92.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NareshCourtPrivateModal(
    isActionLoading: Boolean,
    onDecide: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldDeep.copy(alpha = 0.96f),
        border = BorderStroke(1.6.dp, GoldChampagne),
        shadowElevation = 14.dp,
        modifier = modifier
            .widthIn(min = 250.dp, max = 330.dp)
            .testTag("naresh_court_private_modal")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Private Joker Holder Choice",
                    tint = GoldHighlight,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Private Choice: Naresh Court",
                    style = MaterialTheme.typography.titleSmall,
                    color = GoldHighlight,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "Only you, holding the Joker, can see this choice.",
                style = MaterialTheme.typography.bodySmall,
                color = CreamText,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onDecide(false) },
                    enabled = !isActionLoading,
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = EmeraldCardSurface.copy(alpha = 0.7f),
                        contentColor = CreamText
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("naresh_court_pass_button")
                ) {
                    Text("Pass", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = { onDecide(true) },
                    enabled = !isActionLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldRoyal,
                        contentColor = EmeraldAbyss
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("naresh_court_declare_button")
                ) {
                    Text("Naresh Court", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun MidHandBidModal(
    gameState: CourtPieceGameState,
    isActionLoading: Boolean,
    onSubmitMidHandBid: (BidLevel?) -> Unit
) {
    val currentBid = gameState.finalBid ?: BidLevel.FIVE
    val validRaises = CourtPieceEngine.validMidHandRaises(gameState)

    CompactLowDimDialog(
        onDismissRequest = {},
        dimAmount = 0.18f,
        bottomReservePadding = 96.dp
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = EmeraldDeep.copy(alpha = 0.96f),
            border = BorderStroke(1.6.dp, GoldRoyal),
            shadowElevation = 14.dp,
            modifier = Modifier
                .widthIn(min = 300.dp, max = 400.dp)
                .testTag("mid_hand_bid_modal")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Mid-Hand Bid (3 Cards Left)",
                    style = MaterialTheme.typography.titleSmall,
                    color = GoldHighlight,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Bid: ${currentBid.label} (Need ${gameState.finalBidTarget} · A ${gameState.teamATricks}–${gameState.teamBTricks} B). Raise or Pass?",
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamText,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    validRaises.forEach { level ->
                        Button(
                            onClick = { onSubmitMidHandBid(level) },
                            enabled = !isActionLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldRoyal,
                                contentColor = EmeraldAbyss
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("mid_hand_raise_${level.name.lowercase()}")
                        ) {
                            Text("Raise ${level.label}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { onSubmitMidHandBid(null) },
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mid_hand_pass_button")
                    ) {
                        Text("Pass", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun HandFinishedModal(
    gameState: CourtPieceGameState,
    canControlMatch: Boolean,
    isActionLoading: Boolean,
    onNextHand: () -> Unit,
    onNewMatch: () -> Unit,
    onReturnToLobby: () -> Unit
) {
    val summary = gameState.lastHandSummary
    val isMatchOver = gameState.phase == GamePhase.MATCH_OVER
    val isSingleHand = gameState.isSingleHandMode
    val winningTeamName = if (gameState.winningTeam == 0) "Team A" else if (gameState.winningTeam == 1) "Team B" else ""
    val winTeamLabel = if (isSingleHand) {
        when (summary?.outcome) {
            HandOutcome.DISQUALIFIED_FINAL_JOKER -> "Quick Match Voided: Final Joker DQ"
            HandOutcome.DISQUALIFIED_TRUMP_REVEAL -> "Quick Match Voided: Trump DQ"
            HandOutcome.BID_SUCCEEDED -> if (winningTeamName.isNotEmpty()) "$winningTeamName Wins • Bid Succeeded" else "Quick Match: Bid Succeeded"
            HandOutcome.BID_FAILED, HandOutcome.BID_FAILED_EARLY -> if (winningTeamName.isNotEmpty()) "$winningTeamName Wins • Bid Failed" else "Quick Match: Bid Failed"
            else -> "Quick Match Complete"
        }
    } else if (gameState.winningTeam == 0) {
        "TEAM A WINS MATCH"
    } else {
        "TEAM B WINS MATCH"
    }

    val titleText = when {
        isMatchOver -> winTeamLabel
        summary?.outcome == HandOutcome.BID_SUCCEEDED -> "Hand #${gameState.handNumber}: Bid Succeeded"
        summary?.outcome == HandOutcome.BID_FAILED_EARLY -> "Hand #${gameState.handNumber}: Early Failure"
        summary?.outcome == HandOutcome.DISQUALIFIED_FINAL_JOKER -> "Hand #${gameState.handNumber}: Final Joker Disqualification"
        summary?.outcome == HandOutcome.DISQUALIFIED_TRUMP_REVEAL -> "Hand #${gameState.handNumber}: Trump Disqualification"
        else -> "Hand #${gameState.handNumber}: Hand Complete"
    }

    CompactLowDimDialog(
        onDismissRequest = {},
        dimAmount = 0.34f,
        bottomReservePadding = 16.dp
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldDeep.copy(alpha = 0.97f),
            border = BorderStroke(1.8.dp, if (isMatchOver) GoldHighlight else GoldRoyal),
            shadowElevation = 20.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 480.dp)
                .testTag("hand_finished_modal")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Hand summary",
                        tint = if (summary?.outcome == HandOutcome.BID_SUCCEEDED || isMatchOver) GoldChampagne else StatusOffline
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = summary?.message?.ifBlank { gameState.statusMessage } ?: gameState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamText
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Contract: ${summary?.bidLabel ?: "-"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldRoyal
                            )
                            Text(
                                text = "Tricks: A ${gameState.teamATricks} – ${gameState.teamBTricks} B",
                                style = MaterialTheme.typography.labelLarge,
                                color = CreamText
                            )
                        }
                        HorizontalDivider(color = GoldRoyal.copy(alpha = 0.25f))
                        if (isSingleHand) {
                            Text(
                                text = "One-Hand Ranked • Team result decides RP sign; individual play adjusts magnitude",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                gameState.seats.sortedBy { it.seatIndex }.forEach { seat ->
                                    val tricks = gameState.personalTricksWon[seat.seatIndex] ?: 0
                                    val roleLabel = when {
                                        seat.seatIndex == gameState.bidderSeatIndex -> "Bidder"
                                        gameState.isNareshCourt && seat.teamIndex == (gameState.bidderSeatIndex % 2) -> "Observer"
                                        seat.teamIndex == (gameState.bidderSeatIndex % 2) -> "Partner"
                                        else -> "Defender"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${seat.displayName} ($roleLabel)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (seat.seatIndex == gameState.disqualifierSeatIndex) StatusOffline else CreamText
                                        )
                                        Text(
                                            text = "$tricks trick${if (tricks == 1) "" else "s"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GoldChampagne,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Normal Penalties (/ 52)", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                    Text(
                                        text = "Team A: ${gameState.normalPenaltyA}   |   Team B: ${gameState.normalPenaltyB}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CreamText,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Court Penalties", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                    Text(
                                        text = "Team A: ${gameState.courtPenaltyA}   |   Team B: ${gameState.courtPenaltyB}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GoldChampagne,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isSingleHand) {
                        Button(
                            onClick = onReturnToLobby,
                            enabled = !isActionLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldRoyal,
                                contentColor = EmeraldAbyss
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("hand_summary_lobby_button")
                        ) {
                            Text("Return to Lobby", fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onReturnToLobby,
                            enabled = !isActionLoading,
                            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = EmeraldCardSurface.copy(alpha = 0.65f),
                                contentColor = CreamText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("hand_summary_lobby_button")
                        ) {
                            Text("Lobby", fontWeight = FontWeight.SemiBold)
                        }

                        if (canControlMatch) {
                            if (isMatchOver) {
                                Button(
                                    onClick = onNewMatch,
                                    enabled = !isActionLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldRoyal,
                                        contentColor = EmeraldAbyss
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .heightIn(min = 48.dp)
                                        .testTag("new_match_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "New match", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play New Match", fontWeight = FontWeight.ExtraBold)
                                }
                            } else {
                                Button(
                                    onClick = onNextHand,
                                    enabled = !isActionLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldRoyal,
                                        contentColor = EmeraldAbyss
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .heightIn(min = 48.dp)
                                        .testTag("next_hand_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Next hand", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Deal Next Hand", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldCardSurface,
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(
                                        text = if (isMatchOver) "Waiting for host..." else "Host deals next hand...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldChampagne,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DualScoreboardDialog(
    gameState: CourtPieceGameState,
    onDismiss: () -> Unit
) {
    val teamAPlayers = gameState.seats.filter { it.teamIndex == 0 }.sortedBy { it.seatIndex }
    val teamBPlayers = gameState.seats.filter { it.teamIndex == 1 }.sortedBy { it.seatIndex }

    CompactLowDimDialog(
        onDismissRequest = onDismiss,
        dimAmount = 0.32f,
        bottomReservePadding = 12.dp
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldDeep.copy(alpha = 0.97f),
            border = BorderStroke(1.8.dp, GoldRoyal),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 500.dp)
                .testTag("dual_scoreboard_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = "Scoreboard", tint = GoldRoyal)
                    Text(
                        text = "Match Scoreboard • Hand #${gameState.handNumber} (${gameState.playerCount}P)",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (gameState.isSingleHandMode) {
                        "One-Hand Ranked Quick Match. Individual RP is calculated from bid difficulty, contract outcome, and tricks won — no 52-point penalty format."
                    } else {
                        "Lower penalty is better. Reaching 52+ Normal Penalties loses the match. Court & Naresh Court penalties track separately."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSage
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DualTeamScoreColumn(
                        teamTitle = "Team A",
                        normalPenalty = gameState.normalPenaltyA,
                        courtPenalty = gameState.courtPenaltyA,
                        tricks = gameState.teamATricks,
                        accent = TeamAGold,
                        players = teamAPlayers,
                        modifier = Modifier.weight(1f)
                    )
                    DualTeamScoreColumn(
                        teamTitle = "Team B",
                        normalPenalty = gameState.normalPenaltyB,
                        courtPenalty = gameState.courtPenaltyB,
                        tricks = gameState.teamBTricks,
                        accent = TeamBSilver,
                        players = teamBPlayers,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DualTeamScoreColumn(
    teamTitle: String,
    normalPenalty: Int,
    courtPenalty: Int,
    tricks: Int,
    accent: Color,
    players: List<RoomSeat>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = EmeraldCardSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = teamTitle,
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Normal: $normalPenalty / 52",
                style = MaterialTheme.typography.labelLarge,
                color = CreamText,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Court: $courtPenalty pts",
                style = MaterialTheme.typography.labelMedium,
                color = GoldChampagne,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Hand Tricks: $tricks",
                style = MaterialTheme.typography.labelSmall,
                color = StatusOnline
            )
            HorizontalDivider(color = GoldRoyal.copy(alpha = 0.25f))
            players.forEach { seat ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoyalAvatarBadge(
                        avatarIndex = seat.avatarIndex,
                        teamIndex = seat.teamIndex,
                        size = 18.dp
                    )
                    Text(
                        text = seat.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RulebookReferenceDialog(onDismiss: () -> Unit) {
    CompactLowDimDialog(
        onDismissRequest = onDismiss,
        dimAmount = 0.34f,
        bottomReservePadding = 12.dp
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldDeep.copy(alpha = 0.97f),
            border = BorderStroke(1.8.dp, GoldRoyal),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 520.dp)
                .testTag("rulebook_reference_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AutoStories, contentDescription = "Rulebook", tint = GoldRoyal)
                    Text(
                        text = "Court Piece Complete Rules",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RuleSummarySection(
                        title = "1. Decks & Anticlockwise Dealing (5 + 3)",
                        body = "4P uses 32 cards (A–7 minus 7♠ + Joker). 6P uses 48 cards (A–3 minus 3♠ + Joker). Deal 5 cards anticlockwise, run normal auction, pick hidden trump, then deal 3 more cards."
                    )
                    RuleSummarySection(
                        title = "2. Auction, Hidden Trump & Trump Picker",
                        body = "Bids: 5, 6, 7, Court (8). Must raise strictly; self-raise allowed; pass locks you out. All pass = same dealer redeals. Choose a suit, Joker Trump (if held in first 5), or TRUMP – PICK FROM 3 CARDS: keep 1 of your 3 second-distribution cards face-down as hidden trump while the other 2 enter your hand (7 cards in hand). On Trick 8, if unrevealed when selector's turn arrives, it auto-reveals and auto-plays (except Joker can never lead Trick 8—leading with reserved Joker triggers Final-Card Joker Disqualification)."
                    )
                    RuleSummarySection(
                        title = "3. Normal Court Piece — Reveal, Disqualification & Joker",
                        body = "• The Joker can be played in any trick except as the lead card, even when holding cards of the led suit.\n" +
                            "• If you reveal or declare Trump during a trick, you cannot play the Joker in that same trick (and must play the revealed trump suit if held).\n" +
                            "• Trump Picker Reveal: Shows the reserved card publicly on the Trump Deck for 3 seconds before returning it to the selector's hand.\n" +
                            "• Trump Disqualification: Immediately when any player legally reveals a hidden trump suit (excluding Joker trump), if NO opponent currently holds that suit AND no opponent has played that suit in completed tricks, the hand ends immediately with 0 points awarded.\n" +
                            "• If Trick 8 leaves the leader with only the Joker to lead (including a reserved Joker in Trump Picker), the hand disqualifies with 0 points. If another player leads Trick 8 first, a reserved Joker auto-reveals and plays on the selector's turn."
                    )
                    RuleSummarySection(
                        title = "4. Naresh Court (Solo Hand)",
                        body = "After all 8 cards are dealt, the Joker holder privately chooses Naresh Court (No Trump, value 4 Courts: −4 on win, +8 on failure, must win all 8 tricks) or Pass:\n" +
                            "• The NC chooser plays alone for their team.\n" +
                            "• The NC chooser's teammates are observers and cannot play cards during that hand.\n" +
                            "• Opponents play normally for their own team.\n" +
                            "• Joker must be led on the first trick (takes priority over normal Joker restrictions).\n" +
                            "• When Joker is led on Trick 1, every other active player must play Spades (♠) if they have any Spades.\n" +
                            "• Active players without Spades may play any other suit."
                    )
                    RuleSummarySection(
                        title = "5. Mid-Hand Bidding, Early Failure & Penalties",
                        body = "At 3 cards left in a normal hand (< Court), the bidder may raise or pass. If tricks won + tricks left < target, early failure scores immediately once. Success subtracts from opponent penalty / transfers excess; failure adds 2×bid (or 2 Court / 8 NC) and transfers existing penalties. 52+ Normal Penalties loses the match."
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RuleSummarySection(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EmeraldCardSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = CreamText)
        }
    }
}

@Composable
fun AudioSettingsDialog(
    settings: AudioSettings,
    onToggleMusic: (Boolean) -> Unit,
    onChangeMusicVolume: (Float) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onChangeSfxVolume: (Float) -> Unit,
    onToggleIllegalMoveSound: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    CompactLowDimDialog(
        onDismissRequest = onDismiss,
        dimAmount = 0.34f,
        bottomReservePadding = 12.dp
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldDeep.copy(alpha = 0.97f),
            border = BorderStroke(1.8.dp, GoldRoyal),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 320.dp, max = 450.dp)
                .testTag("audio_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Audio Settings",
                        tint = GoldChampagne
                    )
                    Text(
                        text = "Table Audio Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Background Music Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (settings.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                                    contentDescription = "Background Music",
                                    tint = if (settings.musicEnabled) GoldChampagne else MutedSage,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Background Music",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CreamText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Royal card-room lounge ambiance",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }
                            Switch(
                                checked = settings.musicEnabled,
                                onCheckedChange = onToggleMusic,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = EmeraldAbyss,
                                    checkedTrackColor = GoldRoyal,
                                    uncheckedThumbColor = MutedSage,
                                    uncheckedTrackColor = EmeraldAbyss
                                ),
                                modifier = Modifier.testTag("music_toggle_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Vol",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Slider(
                                value = settings.musicVolume,
                                onValueChange = onChangeMusicVolume,
                                enabled = settings.musicEnabled,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = GoldChampagne,
                                    activeTrackColor = GoldRoyal,
                                    inactiveTrackColor = GoldRoyal.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("music_volume_slider")
                            )
                            Text(
                                text = "${(settings.musicVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.musicEnabled) GoldChampagne else MutedSage,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // Card & Table Sound Effects Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = "Card and table sound effects",
                                    tint = if (settings.sfxEnabled) GoldChampagne else MutedSage,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Card & Table Sound Effects",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CreamText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Card taps, deals, trick wins & trump chimes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }
                            Switch(
                                checked = settings.sfxEnabled,
                                onCheckedChange = onToggleSfx,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = EmeraldAbyss,
                                    checkedTrackColor = GoldRoyal,
                                    uncheckedThumbColor = MutedSage,
                                    uncheckedTrackColor = EmeraldAbyss
                                ),
                                modifier = Modifier.testTag("sfx_toggle_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Vol",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Slider(
                                value = settings.sfxVolume,
                                onValueChange = onChangeSfxVolume,
                                enabled = settings.sfxEnabled,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = GoldChampagne,
                                    activeTrackColor = GoldRoyal,
                                    inactiveTrackColor = GoldRoyal.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sfx_volume_slider")
                            )
                            Text(
                                text = "${(settings.sfxVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.sfxEnabled) GoldChampagne else MutedSage,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // Illegal-Move Feedback Tone Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (settings.illegalMoveSoundEnabled) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = "Illegal-Move Tone",
                                tint = if (settings.illegalMoveSoundEnabled) GoldChampagne else MutedSage,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Illegal-Move Tone",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CreamText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Soft low-volume chime + subtle vibration on invalid play",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage
                                )
                            }
                        }
                        Switch(
                            checked = settings.illegalMoveSoundEnabled,
                            onCheckedChange = onToggleIllegalMoveSound,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = EmeraldAbyss,
                                checkedTrackColor = GoldRoyal,
                                uncheckedThumbColor = MutedSage,
                                uncheckedTrackColor = EmeraldAbyss
                            ),
                            modifier = Modifier.testTag("illegal_move_sound_switch")
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldRoyal,
                        contentColor = EmeraldAbyss
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("audio_settings_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
