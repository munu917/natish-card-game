package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard
import com.example.data.model.VoiceStream
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.TrumpOption
import com.example.ui.components.AiSeatChip
import com.example.ui.components.FramedRoyalAvatar
import com.example.ui.components.LuxuryOvalCardTable
import com.example.ui.components.MiniCardBackFan
import com.example.ui.components.PlayingCardBack
import com.example.ui.components.PlayingCardFront
import com.example.ui.components.SeatVoiceIndicator
import com.example.ui.components.YourTurnTablePill
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.IvoryEdgeShadow
import com.example.ui.theme.IvoryLaminated
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.theme.SuitCrimson
import com.example.ui.theme.SuitObsidian
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private data class TrickCollectAnimation(
    val cards: List<TrickCard>,
    val winnerSeatIndex: Int
)

@Composable
internal fun PlayableTableArena(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    connectionStates: Map<String, String>,
    isBotThinking: Boolean,
    canRevealTrumpNow: Boolean = false,
    isRevealLocked: Boolean = false,
    isTrickTransitionLocked: Boolean = false,
    isDisqualifiedPickerReveal: Boolean = false,
    disqualificationRevealFinished: Boolean = false,
    isActionLoading: Boolean = false,
    onRevealTrump: (() -> Unit)? = null,
    justLandedCardId: String? = null,
    onReportMyTrickSlot: ((Offset, Float, Float) -> Unit)? = null,
    localUid: String = "",
    voiceStreams: Map<String, VoiceStream> = emptyMap(),
    localMicEnabled: Boolean = false,
    localSpeaking: Boolean = false,
    mutedPeerUids: Set<String> = emptySet()
) {
    val density = LocalDensity.current

    // Track completed tricks to trigger smooth winner-collection flights
    var initializedTrickSignature by remember(gameState.handNumber, gameState.redealCount) {
        mutableStateOf<String?>(null)
    }
    var collectingTrick by remember { mutableStateOf<TrickCollectAnimation?>(null) }
    var recentTrickWinnerSeat by remember { mutableStateOf<Int?>(null) }
    val collectProgress = remember { Animatable(0f) }

    val currentLastTrickSig = remember(
        gameState.handNumber,
        gameState.redealCount,
        gameState.lastCompletedTrick,
        gameState.lastTrickWinnerSeatIndex
    ) {
        if (gameState.lastCompletedTrick.isEmpty() || gameState.lastTrickWinnerSeatIndex == null) {
            ""
        } else {
            "${gameState.handNumber}_${gameState.redealCount}_${gameState.lastTrickWinnerSeatIndex}_" +
                gameState.lastCompletedTrick.joinToString(",") { it.card.id }
        }
    }

    LaunchedEffect(currentLastTrickSig) {
        if (initializedTrickSignature == null) {
            initializedTrickSignature = currentLastTrickSig
            return@LaunchedEffect
        }
        if (currentLastTrickSig.isNotEmpty() && currentLastTrickSig != initializedTrickSignature) {
            initializedTrickSignature = currentLastTrickSig
            val winnerIdx = gameState.lastTrickWinnerSeatIndex
            if (winnerIdx != null && gameState.lastCompletedTrick.isNotEmpty()) {
                recentTrickWinnerSeat = winnerIdx
                collectingTrick = TrickCollectAnimation(
                    cards = gameState.lastCompletedTrick,
                    winnerSeatIndex = winnerIdx
                )
                collectProgress.snapTo(0f)
                collectProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
                )
                collectingTrick = null
                delay(520L)
                if (recentTrickWinnerSeat == winnerIdx) {
                    recentTrickWinnerSeat = null
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        // Full-Width 3D Beveled Mahogany & Gold Oval Felt Table
        LuxuryOvalCardTable(
            showAnticlockwiseRing = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Trick card center-cross direction anchors (one per seat relative to local player at bottom)
        val trickAnchors = if (gameState.playerCount == 6) {
            listOf(
                0.50f to 0.90f,
                0.865f to 0.72f,
                0.855f to 0.24f,
                0.50f to 0.10f,
                0.145f to 0.24f,
                0.135f to 0.72f
            )
        } else {
            listOf(
                0.50f to 0.90f,
                0.89f to 0.50f,
                0.50f to 0.10f,
                0.11f to 0.50f
            )
        }

        // Player avatar pod anchors along the golden rim (places "You" at bottom-left, leaving lower-right green felt open for Trump Deck)
        val seatAnchors = if (gameState.playerCount == 6) {
            listOf(
                0.12f to 0.88f,
                0.89f to 0.54f,
                0.85f to 0.19f,
                0.50f to 0.08f,
                0.15f to 0.19f,
                0.11f to 0.54f
            )
        } else {
            listOf(
                0.10f to 0.87f,
                0.905f to 0.45f,
                0.50f to 0.08f,
                0.095f to 0.45f
            )
        }

        val trickCardW = (maxHeight * 0.245f).coerceIn(44.dp, 64.dp)
        val trickCardH = trickCardW * 1.42f
        val centerRadiusXDp = (maxWidth * 0.14f).coerceIn(46.dp, 108.dp)
        val centerRadiusYDp = (maxHeight * 0.14f).coerceIn(22.dp, 48.dp)
        val myTrickOffsetYPx = with(density) { (0.80f * centerRadiusYDp.toPx()) - 6.dp.toPx() }
        val trickCardWPx = with(density) { trickCardW.toPx() }
        val trickCardHPx = with(density) { trickCardH.toPx() }

        var lastReportedSlotCenter by remember { mutableStateOf<Offset?>(null) }

        // Center Trick Display & Trick Collection Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (onReportMyTrickSlot != null) {
                        val centerInRoot = coords.positionInRoot() + Offset(
                            x = coords.size.width / 2f,
                            y = coords.size.height / 2f + myTrickOffsetYPx
                        )
                        val prev = lastReportedSlotCenter
                        if (prev == null ||
                            kotlin.math.abs(prev.x - centerInRoot.x) > 0.5f ||
                            kotlin.math.abs(prev.y - centerInRoot.y) > 0.5f
                        ) {
                            lastReportedSlotCenter = centerInRoot
                            onReportMyTrickSlot(centerInRoot, trickCardWPx, trickCardHPx)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (gameState.phase == GamePhase.TRICK_PLAYING ||
                gameState.phase == GamePhase.MID_HAND_BIDDING ||
                gameState.phase == GamePhase.TRUMP_REVEAL_CHECK
            ) {
                if (!isTrickTransitionLocked && gameState.currentTrick.isEmpty() && collectingTrick == null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldAbyss.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.34f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            gameState.lastTrickWinnerSeatIndex?.let { winnerIdx ->
                                val winnerName = gameState.seats
                                    .firstOrNull { it.seatIndex == winnerIdx }
                                    ?.displayName
                                    ?.ifBlank { CourtPieceEngine.seatCode(winnerIdx, gameState.playerCount) }
                                    ?: CourtPieceEngine.seatCode(winnerIdx, gameState.playerCount)
                                Text(
                                    text = "Last trick: $winnerName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldChampagne.copy(alpha = 0.88f),
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = "TRICK ${gameState.totalTricksPlayed + 1} OF 8",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldHighlight,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = if (isBotThinking) "Thinking..." else gameState.statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 280.dp)
                            )
                        }
                    }
                } else {
                    gameState.currentTrick.forEachIndexed { orderIdx, trickCard ->
                        key(trickCard.card.id) {
                            val relStep = (trickCard.seatIndex - mySeatIndex + gameState.playerCount) % gameState.playerCount
                            val (ax, ay) = trickAnchors[relStep]
                            val dirX = (ax - 0.5f) * 2f
                            val dirY = (ay - 0.5f) * 2f
                            val tilt = ((orderIdx % 3) - 1) * 3.5f
                            TrickSlotCard(
                                trickCard = trickCard,
                                teamIndex = trickCard.seatIndex % 2,
                                tiltDegrees = tilt,
                                cardWidth = trickCardW,
                                cardHeight = trickCardH,
                                animateEntrance = trickCard.card.id != justLandedCardId,
                                modifier = Modifier.offset {
                                    IntOffset(
                                        x = (dirX * centerRadiusXDp.toPx()).roundToInt(),
                                        y = (dirY * centerRadiusYDp.toPx()).roundToInt()
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Winning Trick Collection Glide Overlay (animated purely in graphicsLayer phase)
            val activeCollect = collectingTrick
            if (activeCollect != null) {
                val winnerRelStep = (activeCollect.winnerSeatIndex - mySeatIndex + gameState.playerCount) % gameState.playerCount
                val (winAx, winAy) = seatAnchors[winnerRelStep]
                val winnerTargetOffsetX = (winAx - 0.5f) * wPx * 0.92f
                val winnerTargetOffsetY = (winAy - 0.5f) * hPx * 0.92f
                val centerRadiusXPx = with(density) { centerRadiusXDp.toPx() }
                val centerRadiusYPx = with(density) { centerRadiusYDp.toPx() }

                activeCollect.cards.forEachIndexed { orderIdx, trickCard ->
                    val relStep = (trickCard.seatIndex - mySeatIndex + gameState.playerCount) % gameState.playerCount
                    val (ax, ay) = trickAnchors[relStep]
                    val startOffsetX = (ax - 0.5f) * 2f * centerRadiusXPx
                    val startOffsetY = (ay - 0.5f) * 2f * centerRadiusYPx
                    val startTilt = ((orderIdx % 3) - 1) * 3.5f

                    PlayingCardFront(
                        card = trickCard.card,
                        width = trickCardW,
                        height = trickCardH,
                        modifier = Modifier
                            .zIndex(15f)
                            .graphicsLayer {
                                val t = collectProgress.value
                                val s = lerp(1f, 0.34f, t)
                                translationX = lerp(startOffsetX, winnerTargetOffsetX, t)
                                translationY = lerp(startOffsetY, winnerTargetOffsetY, t)
                                scaleX = s
                                scaleY = s
                                rotationZ = lerp(startTilt, 0f, t)
                                alpha = if (t < 0.72f) 1f else lerp(1f, 0f, (t - 0.72f) / 0.28f)
                            }
                    )
                }
            }
        }

        // Active "Your Turn" Glowing Royal Pill along lower rim of the table
        val isObserver = CourtPieceEngine.isSeatObserver(gameState, mySeatIndex)
        val isLocalTurn = !isObserver &&
            !isRevealLocked &&
            !isTrickTransitionLocked &&
            gameState.currentTurnSeatIndex == mySeatIndex &&
            (gameState.phase == GamePhase.TRICK_PLAYING || gameState.phase == GamePhase.NORMAL_AUCTION)
        YourTurnTablePill(
            visible = isLocalTurn,
            label = if (gameState.phase == GamePhase.NORMAL_AUCTION) "Your Bid" else "Your Turn",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .zIndex(5f)
        )

        // Physical Trump Deck Seated Flat on the Green Felt (Bottom-Right Pocket Inside Gold Inlay)
        if (gameState.phase != GamePhase.NORMAL_AUCTION && gameState.phase != GamePhase.TRUMP_SELECTION) {
            val deckCardW = (maxHeight * 0.21f).coerceIn(38.dp, 46.dp)
            val deckCardH = deckCardW * 1.42f
            val deckSlotW = 104.dp
            val deckSlotH = deckCardH + 34.dp
            val deckAnchorX = wPx * 0.76f
            val deckAnchorY = hPx * 0.725f

            TableTrumpDeckWidget(
                gameState = gameState,
                mySeatIndex = mySeatIndex,
                cardWidth = deckCardW,
                cardHeight = deckCardH,
                canRevealTrumpNow = canRevealTrumpNow,
                isRevealLocked = isRevealLocked,
                isDisqualifiedPickerReveal = isDisqualifiedPickerReveal,
                disqualificationRevealFinished = disqualificationRevealFinished,
                isActionLoading = isActionLoading,
                onRevealTrump = onRevealTrump,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (deckAnchorX - deckSlotW.toPx() / 2f).roundToInt(),
                            y = (deckAnchorY - deckSlotH.toPx() / 2f).roundToInt()
                        )
                    }
                    .size(width = deckSlotW, height = deckSlotH)
                    .zIndex(6f)
            )
        }

        // Players Arranged Naturally Around the Golden Rim with Circular Avatars & Mini Card Fans
        val oppPodW = (maxWidth * if (gameState.playerCount == 6) 0.19f else 0.21f).coerceIn(104.dp, 146.dp)
        val oppPodH = (maxHeight * 0.24f).coerceIn(54.dp, 68.dp)
        val youPodW = (maxWidth * 0.195f).coerceIn(100.dp, 132.dp)
        val youPodH = (maxHeight * 0.22f).coerceIn(52.dp, 64.dp)

        for (seatIdx in 0 until gameState.playerCount) {
            val relativeStep = (seatIdx - mySeatIndex + gameState.playerCount) % gameState.playerCount
            val (ax, ay) = seatAnchors[relativeStep]
            val sx = wPx * ax
            val sy = hPx * ay

            val seat = gameState.seats.firstOrNull { it.seatIndex == seatIdx }
            val isYou = seatIdx == mySeatIndex
            val handSize = gameState.handForSeat(seatIdx).size
            val seatWithCount = seat?.copy(handCount = handSize)
            val podW = if (isYou) youPodW else oppPodW
            val podH = if (isYou) youPodH else oppPodH

            val isSeatObserver = CourtPieceEngine.isSeatObserver(gameState, seatIdx)
            val roleBadge = when {
                gameState.phase == GamePhase.NORMAL_AUCTION && seatIdx in gameState.passedAuctionSeats -> "PASS"
                gameState.phase == GamePhase.NORMAL_AUCTION && gameState.highestBidderSeatIndex == seatIdx ->
                    "BID ${gameState.highestBid?.label.orEmpty()}"
                isSeatObserver -> "OBS"
                gameState.isNareshCourt && gameState.bidderSeatIndex == seatIdx -> "NC"
                !gameState.isNareshCourt && gameState.bidderSeatIndex == seatIdx ->
                    "BID ${gameState.finalBid?.label.orEmpty()}"
                gameState.dealerSeatIndex == seatIdx -> "D"
                else -> null
            }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (sx - podW.toPx() / 2f).roundToInt(),
                            y = (sy - podH.toPx() / 2f).roundToInt()
                        )
                    }
                    .size(width = podW, height = podH)
                    .zIndex(4f),
                contentAlignment = Alignment.Center
            ) {
                val seatUid = seat?.uid
                val isSelfVoice = isYou || (localUid.isNotBlank() && seatUid == localUid)
                val stream = seatUid?.let { voiceStreams[it] }
                val seatMicEnabled = if (isSelfVoice) localMicEnabled else (stream?.micEnabled == true)
                val seatSpeaking = if (isSelfVoice) localSpeaking else (stream?.speaking == true)
                val seatLocallyMuted = !isSelfVoice && seatUid != null && seatUid in mutedPeerUids

                PlayableSeatPod(
                    seatIndex = seatIdx,
                    playerCount = gameState.playerCount,
                    seat = seatWithCount,
                    isTurn = !isSeatObserver &&
                        !isRevealLocked &&
                        !isTrickTransitionLocked &&
                        gameState.currentTurnSeatIndex == seatIdx &&
                        gameState.phase != GamePhase.NARESH_COURT_DECISION &&
                        gameState.phase != GamePhase.HAND_FINISHED &&
                        gameState.phase != GamePhase.MATCH_OVER,
                    isTrickWinner = recentTrickWinnerSeat == seatIdx,
                    isYou = isYou,
                    isDealer = gameState.dealerSeatIndex == seatIdx,
                    roleBadge = roleBadge,
                    connectionState = seat?.let { connectionStates[it.uid] } ?: "OFFLINE",
                    micEnabled = seatMicEnabled,
                    speaking = seatSpeaking,
                    isLocallyMuted = seatLocallyMuted
                )
            }
        }
    }
}

@Composable
private fun TableTrumpDeckWidget(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    cardWidth: Dp,
    cardHeight: Dp,
    canRevealTrumpNow: Boolean,
    isRevealLocked: Boolean,
    isDisqualifiedPickerReveal: Boolean,
    disqualificationRevealFinished: Boolean,
    isActionLoading: Boolean,
    onRevealTrump: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val activePickerRevealCard = gameState.revealedPickerCard?.takeIf {
        gameState.phase == GamePhase.TRUMP_PICKER_REVEAL ||
            gameState.phase == GamePhase.TRUMP_REVEAL_CHECK ||
            (isDisqualifiedPickerReveal && !disqualificationRevealFinished)
    }
    val showFaceUpOnFelt = activePickerRevealCard != null || gameState.trumpRevealed

    // Smooth flip/slide transition on the exact same tabletop position when Trump is revealed
    val flipAnim = remember(gameState.handNumber, gameState.redealCount) {
        Animatable(if (showFaceUpOnFelt) 1f else 0f)
    }
    LaunchedEffect(showFaceUpOnFelt, activePickerRevealCard?.id, gameState.trumpRevealed) {
        val target = if (showFaceUpOnFelt) 1f else 0f
        if (flipAnim.value != target) {
            flipAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
            )
        }
    }

    val revealPulse = if (canRevealTrumpNow || activePickerRevealCard != null) {
        val transition = rememberInfiniteTransition(label = "trumpDeckGlow")
        val alpha by transition.animateFloat(
            initialValue = 0.68f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(780, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "trumpDeckGlowAlpha"
        )
        alpha
    } else {
        0.78f
    }

    val flipProgress = flipAnim.value
    val showBackSide = flipProgress < 0.5f && !gameState.isNareshCourt
    val cardFlipAngleY = if (showBackSide) flipProgress * 180f else (flipProgress - 1f) * 180f
    val flipHopLiftPx = with(density) { (-sin(flipProgress * PI).toFloat() * 8f).dp.toPx() }
    val showDeckThickness = !gameState.isNareshCourt && (showBackSide || !gameState.trumpRevealed || activePickerRevealCard != null)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Seated tabletop felt dealer mat + card stack / revealed card in the same physical spot
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-6).dp)
        ) {
            // 1. Subtle recessed green felt mat outline anchored onto the baize
            val padW = cardWidth + 14.dp
            val padH = cardHeight + 12.dp
            Box(
                modifier = Modifier
                    .size(width = padW, height = padH)
                    .graphicsLayer {
                        rotationX = 12f
                        cameraDistance = 18f * density.density
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val corner = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                    // Soft felt recess / stitched deck spot directly on green table
                    drawRoundRect(
                        color = EmeraldAbyss.copy(alpha = 0.42f),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = GoldRoyal.copy(alpha = 0.30f),
                        cornerRadius = corner,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    // Tight grounded contact shadow directly beneath the resting card/deck
                    val shadowLeft = 5.5.dp.toPx()
                    val shadowTop = 5.5.dp.toPx()
                    val shadowW = cardWidth.toPx() + 3.dp.toPx()
                    val shadowH = cardHeight.toPx() + 3.dp.toPx()
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.30f),
                        topLeft = Offset(shadowLeft - 1.dp.toPx(), shadowTop - 0.5.dp.toPx()),
                        size = Size(shadowW + 3.dp.toPx(), shadowH + 3.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.58f),
                        topLeft = Offset(shadowLeft + 1.5.dp.toPx(), shadowTop + 2.dp.toPx()),
                        size = Size(cardWidth.toPx(), cardHeight.toPx()),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                }
            }

            // 2. Physical Card / Deck Resting Flat on the Felt Mat (Same Position Hidden -> Revealed)
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        rotationX = 12f
                        cameraDistance = 18f * density.density
                    }
                    .then(
                        if (!showFaceUpOnFelt && canRevealTrumpNow && onRevealTrump != null) {
                            Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = !isActionLoading && !isRevealLocked) {
                                    onRevealTrump()
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Physical ivory card-stock thickness beneath the top card
                if (showDeckThickness) {
                    val thicknessDpX = if (activePickerRevealCard == null && !gameState.trumpRevealed) 3.5.dp else 1.8.dp
                    val thicknessDpY = if (activePickerRevealCard == null && !gameState.trumpRevealed) 4.2.dp else 2.0.dp
                    Canvas(
                        modifier = Modifier
                            .size(width = cardWidth + thicknessDpX, height = cardHeight + thicknessDpY)
                            .offset(x = thicknessDpX * 0.45f, y = thicknessDpY * 0.48f)
                    ) {
                        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color(0xFFD9CFBA),
                                    Color(0xFFA89B7F),
                                    Color(0xFF7B6E55)
                                )
                            ),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = Color(0xFF3E3524).copy(alpha = 0.55f),
                            cornerRadius = corner,
                            style = Stroke(width = 0.8.dp.toPx())
                        )
                        if (activePickerRevealCard == null && !gameState.trumpRevealed) {
                            // Subtle layered card-stock striations along bottom edge
                            val lineY1 = size.height - 2.6.dp.toPx()
                            val lineY2 = size.height - 1.3.dp.toPx()
                            drawLine(
                                color = Color(0xFF564B38).copy(alpha = 0.45f),
                                start = Offset(3.dp.toPx(), lineY1),
                                end = Offset(size.width - 2.dp.toPx(), lineY1),
                                strokeWidth = 0.6.dp.toPx()
                            )
                            drawLine(
                                color = Color(0xFF564B38).copy(alpha = 0.45f),
                                start = Offset(3.dp.toPx(), lineY2),
                                end = Offset(size.width - 2.dp.toPx(), lineY2),
                                strokeWidth = 0.6.dp.toPx()
                            )
                        }
                    }
                }

                // Animated Card Body (Back -> 3D Y Flip -> Face-Up on Exact Same Tabletop Spot)
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            rotationY = cardFlipAngleY
                            translationY = flipHopLiftPx
                            cameraDistance = 14f * density.density
                        }
                        .then(
                            if (activePickerRevealCard != null) {
                                Modifier.testTag("trump_picker_reveal_overlay")
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        gameState.isNareshCourt -> {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = EmeraldCardSurface.copy(alpha = 0.96f),
                                border = BorderStroke(1.3.dp, GoldChampagne),
                                modifier = Modifier.size(width = cardWidth, height = cardHeight)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "★",
                                        color = GoldHighlight,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "NC",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldChampagne,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        showBackSide -> {
                            Box(contentAlignment = Alignment.Center) {
                                PlayingCardBack(
                                    width = cardWidth,
                                    height = cardHeight
                                )
                                if (!canRevealTrumpNow) {
                                    Surface(
                                        shape = CircleShape,
                                        color = EmeraldAbyss.copy(alpha = 0.86f),
                                        border = BorderStroke(0.9.dp, GoldRoyal.copy(alpha = 0.78f)),
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = "Trump hidden",
                                                tint = GoldChampagne,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        activePickerRevealCard != null -> {
                            PlayingCardFront(
                                card = activePickerRevealCard,
                                width = cardWidth,
                                height = cardHeight,
                                selected = true,
                                liftAmount = 0.dp,
                                isIllegalFeedback = isDisqualifiedPickerReveal
                            )
                        }

                        gameState.trumpRevealed -> {
                            RevealedTableTrumpCard(
                                hiddenTrump = gameState.hiddenTrump,
                                width = cardWidth,
                                height = cardHeight
                            )
                        }
                    }
                }
            }
        }

        // 3. Top Reveal Action / Status Badge Positioned Cleanly Above the Felt Deck
        if (activePickerRevealCard != null) {
            val statusLabel = when {
                isDisqualifiedPickerReveal -> "DISQUALIFIED"
                gameState.trumpPickerAutoPlayOnReturn -> "FINAL REVEAL"
                else -> "TRUMP SHOWN"
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isDisqualifiedPickerReveal) StatusOffline else GoldChampagne,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-4).dp)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldAbyss,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                )
            }
        } else if (!gameState.trumpRevealed && !gameState.isNareshCourt && canRevealTrumpNow && onRevealTrump != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = GoldChampagne.copy(alpha = revealPulse),
                border = BorderStroke(1.1.dp, GoldHighlight),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !isActionLoading && !isRevealLocked) {
                        onRevealTrump()
                    }
                    .testTag("reveal_trump_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = "Reveal hidden trump",
                        tint = EmeraldAbyss,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Reveal",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldAbyss,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // 4. Compact Felt Label Pill Tucked Directly Under the Tabletop Deck
        val myPicked = gameState.pickedTrumpCard
        val captionLabel: String
        val captionAccent: Color
        when {
            gameState.isNareshCourt -> {
                captionLabel = "NO TRUMP"
                captionAccent = GoldChampagne
            }
            activePickerRevealCard != null -> {
                captionLabel = if (activePickerRevealCard.joker) {
                    "TRUMP ★"
                } else {
                    "TRUMP ${activePickerRevealCard.rank}${activePickerRevealCard.cardSuit().symbol}"
                }
                captionAccent = GoldHighlight
            }
            gameState.trumpRevealed -> {
                val isJokerTrump = gameState.hiddenTrump == TrumpOption.JOKER
                captionLabel = if (isJokerTrump) "TRUMP ★" else "TRUMP ${gameState.hiddenTrump.suit.symbol}"
                captionAccent = GoldChampagne
            }
            else -> {
                val privateHint = when {
                    mySeatIndex != gameState.bidderSeatIndex -> null
                    gameState.usedTrumpPicker && myPicked != null -> {
                        if (myPicked.joker) "You: ★" else "You: ${myPicked.rank}${myPicked.cardSuit().symbol}"
                    }
                    gameState.hiddenTrump != TrumpOption.NONE -> {
                        if (gameState.hiddenTrump == TrumpOption.JOKER) "You: ★" else "You: ${gameState.hiddenTrump.suit.symbol}"
                    }
                    else -> null
                }
                captionLabel = privateHint ?: "TRUMP"
                captionAccent = if (privateHint != null) StatusOnline else GoldChampagne
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 1.dp)
        ) {
            DeckCaptionPill(
                label = captionLabel,
                accentColor = captionAccent
            )
        }
    }
}

@Composable
private fun RevealedTableTrumpCard(
    hiddenTrump: TrumpOption,
    width: Dp,
    height: Dp
) {
    if (hiddenTrump == TrumpOption.JOKER) {
        PlayingCardFront(
            card = PlayingCard(id = "TRUMP_JOKER_DISPLAY", suit = CardSuit.NONE.name, rank = "JOKER", joker = true),
            width = width,
            height = height,
            selected = false
        )
        return
    }

    val suit = hiddenTrump.suit
    val inkColor = if (suit.isRed) SuitCrimson else SuitObsidian
    val shape = RoundedCornerShape(7.dp)
    Surface(
        shape = shape,
        color = IvoryCard,
        border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.88f)),
        modifier = Modifier.size(width = width, height = height)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(IvoryLaminated, IvoryCard, IvoryEdgeShadow)))
                .padding(3.dp)
        ) {
            Text(
                text = suit.symbol,
                color = inkColor,
                fontSize = (width.value * 0.24f).sp,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = suit.symbol,
                    color = inkColor,
                    fontSize = (width.value * 0.48f).sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = suit.label.uppercase(),
                    color = inkColor,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
            Text(
                text = suit.symbol,
                color = inkColor,
                fontSize = (width.value * 0.22f).sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .graphicsLayer { rotationZ = 180f }
            )
        }
    }
}

@Composable
private fun DeckCaptionPill(
    label: String,
    accentColor: Color = GoldChampagne
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldAbyss.copy(alpha = 0.90f),
        border = BorderStroke(0.9.dp, GoldRoyal.copy(alpha = 0.65f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PlayableSeatPod(
    seatIndex: Int,
    playerCount: Int,
    seat: RoomSeat?,
    isTurn: Boolean,
    isTrickWinner: Boolean,
    isYou: Boolean,
    isDealer: Boolean,
    roleBadge: String?,
    connectionState: String,
    micEnabled: Boolean,
    speaking: Boolean,
    isLocallyMuted: Boolean
) {
    val teamIndex = seat?.teamIndex ?: (seatIndex % 2)
    val teamColor = if (teamIndex == 0) TeamAGold else TeamBSilver
    val seatCode = CourtPieceEngine.seatCode(seatIndex, playerCount)
    val isTalkingHighlight = micEnabled && speaking && !isLocallyMuted
    val online = connectionState == "ONLINE"
    val cardCount = seat?.handCount ?: 0

    val turnPulseState = if (isTurn || isTrickWinner) {
        val infiniteTransition = rememberInfiniteTransition(label = "turnPulse")
        infiniteTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(760, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "turnAlpha"
        )
    } else {
        null
    }
    val turnAlpha = turnPulseState?.value ?: 0.55f

    val plaqueBorder = when {
        isTrickWinner -> GoldHighlight
        isTurn -> GoldChampagne.copy(alpha = turnAlpha)
        isTalkingHighlight -> StatusOnline
        else -> teamColor.copy(alpha = 0.65f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("seat_pod_$seatIndex")
    ) {
        // Upper Cluster: Circular Framed Avatar + Optional Opponent Mini Card Fan + Status Badges
        Box(contentAlignment = Alignment.Center) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    FramedRoyalAvatar(
                        avatarIndex = seat?.avatarIndex ?: seatIndex,
                        teamIndex = teamIndex,
                        size = if (isYou) 36.dp else 38.dp,
                        isActiveTurn = isTurn,
                        isTrickWinner = isTrickWinner,
                        externalPulseAlpha = turnPulseState?.let { state -> { state.value } }
                    )
                    // Online indicator dot on bottom-left of avatar
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (online) StatusOnline else StatusReconnecting)
                    )
                    // Voice indicator badge on top-right
                    if (micEnabled || isLocallyMuted) {
                        SeatVoiceIndicator(
                            micEnabled = micEnabled,
                            speaking = speaking,
                            isLocallyMuted = isLocallyMuted,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                }

                if (!isYou && cardCount > 0) {
                    MiniCardBackFan(
                        cardCount = cardCount,
                        cardWidth = 15.dp,
                        cardHeight = 22.dp
                    )
                }
            }

            if (isTrickWinner) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GoldChampagne,
                    shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Text(
                        text = "+1 WIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldAbyss,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // Dark-Green & Gold Name + Team/Count Plaque
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = EmeraldDeep.copy(alpha = 0.94f),
            border = BorderStroke(if (isTurn || isTrickWinner) 1.4.dp else 0.9.dp, plaqueBorder),
            modifier = Modifier.shadow(if (isTurn) 6.dp else 2.dp, RoundedCornerShape(8.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (isYou) "You" else (seat?.displayName?.ifBlank { seatCode } ?: seatCode),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isTurn || isTrickWinner) GoldHighlight else CreamText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 64.dp)
                )
                if (!isYou && seat?.isBot == true) {
                    AiSeatChip(label = "AI")
                }
                TeamBadgeChip(label = if (teamIndex == 0) "A" else "B", color = teamColor)
                if (!isYou && cardCount > 0) {
                    Text(
                        text = "$cardCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isDealer && roleBadge != "D") {
                    TeamBadgeChip(label = "D", color = GoldRoyal)
                }
                if (roleBadge != null) {
                    TeamBadgeChip(
                        label = roleBadge,
                        color = if (roleBadge == "PASS" || roleBadge == "OBS") MutedSage else GoldChampagne
                    )
                }
            }
        }
    }
}

@Composable
internal fun TrickSlotCard(
    trickCard: TrickCard,
    teamIndex: Int,
    tiltDegrees: Float,
    cardWidth: Dp = 48.dp,
    cardHeight: Dp = 68.dp,
    animateEntrance: Boolean = true,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(!animateEntrance) }
    LaunchedEffect(trickCard.card.id, animateEntrance) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.72f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(180)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PlayingCardFront(
                card = trickCard.card,
                width = cardWidth,
                height = cardHeight,
                fanRotation = tiltDegrees
            )
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = EmeraldDeep.copy(alpha = 0.90f),
                border = BorderStroke(0.7.dp, (if (teamIndex == 0) TeamAGold else TeamBSilver).copy(alpha = 0.65f))
            ) {
                Text(
                    text = trickCard.playerName.take(8),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (teamIndex == 0) TeamAGold else TeamBSilver,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
internal fun TeamBadgeChip(label: String, color: Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .background(color.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
    )
}
