package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CardSuit
import com.example.data.model.GameRoom
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.SampleTableData
import com.example.data.model.TrickCard
import com.example.data.model.UiState
import com.example.data.model.VoiceStream
import com.example.game.BidLevel
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.TrumpOption
import com.example.ui.components.MiniCardBackFan
import com.example.ui.components.PlayingCardBack
import com.example.ui.components.PlayingCardFront
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.components.SeatVoiceIndicator
import com.example.ui.components.SuitBadgeChip
import com.example.ui.components.VoiceChatControlPill
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldFelt
import com.example.ui.theme.EmeraldFeltBright
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver
import com.example.ui.viewmodel.OfflineGameViewModel
import com.example.ui.viewmodel.RoomViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun GameTableScreen(
    viewModel: RoomViewModel,
    onNavigateBackToLobby: () -> Unit
) {
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isActionLoading by viewModel.isActionLoading.collectAsStateWithLifecycle()
    val selectedCardId by viewModel.selectedCardId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val didLeaveRoom by viewModel.didLeaveRoom.collectAsStateWithLifecycle()
    val voiceStreams by viewModel.voiceStreams.collectAsStateWithLifecycle()
    val micEnabled by viewModel.micEnabled.collectAsStateWithLifecycle()
    val speakerMuted by viewModel.speakerMuted.collectAsStateWithLifecycle()
    val mutedPeerUids by viewModel.mutedPeerUids.collectAsStateWithLifecycle()
    val localSpeaking by viewModel.localSpeaking.collectAsStateWithLifecycle()
    val localAudioLevel by viewModel.localAudioLevel.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showRulebookDialog by remember { mutableStateOf(false) }
    var showScoreboardDialog by remember { mutableStateOf(false) }

    val exitTable: () -> Unit = {
        viewModel.stopMicrophone(publishState = true)
        onNavigateBackToLobby()
    }

    BackHandler {
        exitTable()
    }

    LaunchedEffect(didLeaveRoom) {
        if (didLeaveRoom) onNavigateBackToLobby()
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    Scaffold(
        containerColor = EmeraldAbyss,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(EmeraldAbyss, EmeraldDeep, EmeraldAbyss)))
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when (val state = roomState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(color = GoldRoyal)
                }
                is UiState.Error -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = state.message, color = CreamText)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onNavigateBackToLobby) {
                            Text("Back to Lobby")
                        }
                    }
                }
                is UiState.Success -> {
                    val room = state.data
                    val activeGameState = gameState
                    if (room == null) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Table closed.", color = CreamText)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onNavigateBackToLobby) { Text("Back to Lobby") }
                        }
                    } else if (activeGameState == null) {
                        CircularProgressIndicator(color = GoldRoyal)
                    } else {
                        val mySeatIndex = room.seats.firstOrNull { it.uid == viewModel.currentUserId }?.seatIndex ?: 0
                        val isHost = room.hostUid == viewModel.currentUserId
                        val isDealingRemaining = room.phase == "DEAL_REMAINING_3" || room.phase == "REDEAL_NEEDED"

                        PlayableCourtPieceTableContent(
                            gameState = activeGameState,
                            tableTag = room.roomCode,
                            mySeatIndex = mySeatIndex,
                            connectionStates = room.connectionStates,
                            isOnline = isOnline,
                            isOfflineMode = false,
                            isHostOrOffline = isHost,
                            isDealingTransition = isDealingRemaining,
                            isActionLoading = isActionLoading,
                            isBotThinking = false,
                            selectedCardId = selectedCardId,
                            localUid = viewModel.currentUserId,
                            voiceStreams = voiceStreams,
                            localMicEnabled = micEnabled,
                            localSpeaking = localSpeaking,
                            mutedPeerUids = mutedPeerUids,
                            voiceHudSlot = {
                                VoiceChatControlPill(
                                    seats = room.seats,
                                    currentUserId = viewModel.currentUserId,
                                    voiceStreams = voiceStreams,
                                    micEnabled = micEnabled,
                                    speakerMuted = speakerMuted,
                                    mutedPeerUids = mutedPeerUids,
                                    localSpeaking = localSpeaking,
                                    localAudioLevel = localAudioLevel,
                                    compact = true,
                                    onToggleMic = { viewModel.setMicEnabled(it) },
                                    onToggleSpeakerMute = { viewModel.toggleSpeakerMuted() },
                                    onTogglePeerMute = { viewModel.togglePeerMuted(it) },
                                    onPermissionDenied = { viewModel.onVoicePermissionDenied() }
                                )
                            },
                            onBack = exitTable,
                            onOpenRulebook = { showRulebookDialog = true },
                            onOpenScoreboard = { showScoreboardDialog = true },
                            onSelectCard = { viewModel.selectCard(it) },
                            onPlaySelectedCard = { viewModel.playCard(it) },
                            onSubmitBid = { viewModel.submitBid(it) },
                            onSelectTrump = { viewModel.selectNormalTrump(it) },
                            onDecideNareshCourt = { viewModel.decideNareshCourt(it) },
                            onRevealTrump = { viewModel.revealTrump() },
                            onSubmitMidHandBid = { viewModel.submitMidHandBid(it) },
                            onNextHand = { viewModel.startNextHand() },
                            onNewMatch = { viewModel.restartMatch() }
                        )

                        if (showScoreboardDialog) {
                            DualScoreboardDialog(
                                gameState = activeGameState,
                                onDismiss = { showScoreboardDialog = false }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRulebookDialog) {
        RulebookReferenceDialog(onDismiss = { showRulebookDialog = false })
    }
}

@Composable
fun OfflineGameTableScreen(
    playerCount: Int,
    humanDisplayName: String = "You",
    onNavigateBack: () -> Unit
) {
    val safeCount = if (playerCount == 6) 6 else 4
    val offlineViewModel: OfflineGameViewModel = viewModel(
        key = "offline_${safeCount}_$humanDisplayName",
        factory = viewModelFactory {
            initializer {
                OfflineGameViewModel(
                    initialPlayerCount = safeCount,
                    humanDisplayName = humanDisplayName
                )
            }
        }
    )

    val gameState by offlineViewModel.gameState.collectAsStateWithLifecycle()
    val selectedCardId by offlineViewModel.selectedCardId.collectAsStateWithLifecycle()
    val statusBanner by offlineViewModel.statusBanner.collectAsStateWithLifecycle()
    val isBotThinking by offlineViewModel.isBotThinking.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showRulebookDialog by remember { mutableStateOf(false) }
    var showScoreboardDialog by remember { mutableStateOf(false) }

    BackHandler {
        onNavigateBack()
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            offlineViewModel.clearBanner()
        }
    }

    Scaffold(
        containerColor = EmeraldAbyss,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(EmeraldAbyss, EmeraldDeep, EmeraldAbyss)))
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            val connections = remember(gameState.seats) {
                gameState.seats.associate { it.uid to "ONLINE" }
            }

            PlayableCourtPieceTableContent(
                gameState = gameState,
                tableTag = "VS AI",
                mySeatIndex = OfflineGameViewModel.HUMAN_SEAT_INDEX,
                connectionStates = connections,
                isOnline = true,
                isOfflineMode = true,
                isHostOrOffline = true,
                isDealingTransition = false,
                isActionLoading = false,
                isBotThinking = isBotThinking,
                selectedCardId = selectedCardId,
                onBack = onNavigateBack,
                onOpenRulebook = { showRulebookDialog = true },
                onOpenScoreboard = { showScoreboardDialog = true },
                onSelectCard = { offlineViewModel.selectCard(it) },
                onPlaySelectedCard = { offlineViewModel.playCard(it) },
                onSubmitBid = { offlineViewModel.submitBid(it) },
                onSelectTrump = { offlineViewModel.selectTrump(it) },
                onDecideNareshCourt = { offlineViewModel.decideNareshCourt(it) },
                onRevealTrump = { offlineViewModel.revealTrump() },
                onSubmitMidHandBid = { offlineViewModel.submitMidHandBid(it) },
                onNextHand = { offlineViewModel.startNextHand() },
                onNewMatch = { offlineViewModel.startNewMatch(safeCount) }
            )
        }
    }

    if (showScoreboardDialog) {
        DualScoreboardDialog(
            gameState = gameState,
            onDismiss = { showScoreboardDialog = false }
        )
    }

    if (showRulebookDialog) {
        RulebookReferenceDialog(onDismiss = { showRulebookDialog = false })
    }
}

@Composable
private fun PlayableCourtPieceTableContent(
    gameState: CourtPieceGameState,
    tableTag: String,
    mySeatIndex: Int,
    connectionStates: Map<String, String>,
    isOnline: Boolean,
    isOfflineMode: Boolean,
    isHostOrOffline: Boolean,
    isDealingTransition: Boolean,
    isActionLoading: Boolean,
    isBotThinking: Boolean,
    selectedCardId: String?,
    localUid: String = "",
    voiceStreams: Map<String, VoiceStream> = emptyMap(),
    localMicEnabled: Boolean = false,
    localSpeaking: Boolean = false,
    mutedPeerUids: Set<String> = emptySet(),
    voiceHudSlot: (@Composable () -> Unit)? = null,
    onBack: () -> Unit,
    onOpenRulebook: () -> Unit,
    onOpenScoreboard: () -> Unit,
    onSelectCard: (String) -> Unit,
    onPlaySelectedCard: (PlayingCard) -> Unit,
    onSubmitBid: (BidLevel?) -> Unit,
    onSelectTrump: (TrumpOption) -> Unit,
    onDecideNareshCourt: (Boolean) -> Unit,
    onRevealTrump: () -> Unit,
    onSubmitMidHandBid: (BidLevel?) -> Unit,
    onNextHand: () -> Unit,
    onNewMatch: () -> Unit
) {
    val myCards = gameState.handForSeat(mySeatIndex)
    val selectedCard = myCards.firstOrNull { it.id == selectedCardId }
    val isMyTurn = gameState.currentTurnSeatIndex == mySeatIndex
    val canRevealTrumpNow = !isDealingTransition && CourtPieceEngine.canRevealTrump(gameState, mySeatIndex)
    val legalCards = remember(gameState, mySeatIndex) {
        if (gameState.phase == GamePhase.TRICK_PLAYING && isMyTurn) {
            CourtPieceEngine.legalCardsToPlay(gameState, mySeatIndex)
        } else {
            emptyList()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1160.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Primary Left-Center Playfield: Top Dual Scoreboard HUD + Felt Table + Bottom Hand
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Top Landscape HUD Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("table_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Return",
                            tint = GoldChampagne
                        )
                    }

                    DualScoreboardPill(
                        gameState = gameState,
                        tableTag = tableTag,
                        isOfflineMode = isOfflineMode,
                        isOnline = isOnline,
                        onClick = onOpenScoreboard
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    voiceHudSlot?.invoke()

                    ContractBadgeChip(gameState = gameState)

                    IconButton(
                        onClick = onOpenScoreboard,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scoreboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Open Scoreboard",
                            tint = GoldChampagne
                        )
                    }

                    IconButton(
                        onClick = onOpenRulebook,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rulebook_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoStories,
                            contentDescription = "Open Court Piece Rules",
                            tint = GoldChampagne
                        )
                    }
                }
            }

            // Reconnection Banner when internet drops during online match
            AnimatedVisibility(
                visible = !isOfflineMode && !isOnline,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusReconnecting.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, StatusReconnecting),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "Offline",
                            tint = StatusReconnecting,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Connection dropped — Reconnecting automatically. Seat & private hand preserved.",
                            style = MaterialTheme.typography.labelSmall,
                            color = CreamText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Felt Arena + Phase Floating Controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                PlayableTableArena(
                    gameState = gameState,
                    mySeatIndex = mySeatIndex,
                    connectionStates = connectionStates,
                    isBotThinking = isBotThinking,
                    localUid = localUid,
                    voiceStreams = voiceStreams,
                    localMicEnabled = localMicEnabled,
                    localSpeaking = localSpeaking,
                    mutedPeerUids = mutedPeerUids
                )

                // Auction Action Bar floats cleanly near top-center so first 5 cards at bottom remain visible
                if (gameState.phase == GamePhase.NORMAL_AUCTION && !isDealingTransition) {
                    AuctionFloatingBar(
                        gameState = gameState,
                        isMyTurn = isMyTurn,
                        isActionLoading = isActionLoading,
                        onSubmitBid = onSubmitBid,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 12.dp)
                    )
                } else if (gameState.phase == GamePhase.NARESH_COURT_DECISION && gameState.jokerHolderSeatIndex != mySeatIndex) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmeraldAbyss.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = "All 8 cards dealt • Joker holder choosing Naresh Court or Pass...",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldChampagne,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Bottom Private Arched Hand Strip
            PlayableBottomHandTray(
                gameState = gameState,
                mySeatIndex = mySeatIndex,
                myCards = myCards,
                legalCount = legalCards.size,
                selectedCardId = selectedCardId,
                onSelectCard = onSelectCard
            )
        }

        // Right Thumb Control Rail (Trump Slot, Trick Counter, Reveal Trump, Play Card CTA)
        PlayableRightControlRail(
            gameState = gameState,
            mySeatIndex = mySeatIndex,
            selectedCard = selectedCard,
            isMyTurn = isMyTurn && !isDealingTransition,
            canRevealTrump = canRevealTrumpNow,
            isActionLoading = isActionLoading,
            onRevealTrump = onRevealTrump,
            onPlaySelectedCard = onPlaySelectedCard,
            onOpenRulebook = onOpenRulebook
        )
    }

    // Modal overlays scoped strictly to their authorized player & phase
    if (gameState.phase == GamePhase.TRUMP_SELECTION && isMyTurn && !isDealingTransition) {
        TrumpSelectionModal(
            gameState = gameState,
            mySeatIndex = mySeatIndex,
            isActionLoading = isActionLoading,
            onSelectTrump = onSelectTrump
        )
    }

    if (gameState.phase == GamePhase.NARESH_COURT_DECISION &&
        gameState.jokerHolderSeatIndex == mySeatIndex &&
        !isDealingTransition
    ) {
        NareshCourtPrivateModal(
            isActionLoading = isActionLoading,
            onDecide = onDecideNareshCourt
        )
    }

    if (gameState.phase == GamePhase.MID_HAND_BIDDING &&
        gameState.bidderSeatIndex == mySeatIndex &&
        !isDealingTransition
    ) {
        MidHandBidModal(
            gameState = gameState,
            isActionLoading = isActionLoading,
            onSubmitMidHandBid = onSubmitMidHandBid
        )
    }

    if (gameState.phase == GamePhase.HAND_FINISHED || gameState.phase == GamePhase.MATCH_OVER) {
        HandFinishedModal(
            gameState = gameState,
            canControlMatch = isHostOrOffline,
            isActionLoading = isActionLoading,
            onNextHand = onNextHand,
            onNewMatch = onNewMatch,
            onReturnToLobby = onBack
        )
    }
}

@Composable
private fun DualScoreboardPill(
    gameState: CourtPieceGameState,
    tableTag: String,
    isOfflineMode: Boolean,
    isOnline: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldCardSurface,
        border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.72f)),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("dual_scoreboard_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = "$tableTag • ${gameState.playerCount}P",
                style = MaterialTheme.typography.labelSmall,
                color = GoldRoyal,
                fontWeight = FontWeight.Bold
            )

            Text(text = "|", color = EmeraldBorder)

            // Normal Penalties (/ 52)
            Text(
                text = "NORM A ${gameState.normalPenaltyA}–${gameState.normalPenaltyB} B",
                style = MaterialTheme.typography.labelSmall,
                color = CreamText,
                fontWeight = FontWeight.Bold
            )

            Text(text = "|", color = EmeraldBorder)

            // Court Penalties
            Text(
                text = "CRT A ${gameState.courtPenaltyA}–${gameState.courtPenaltyB} B",
                style = MaterialTheme.typography.labelSmall,
                color = GoldChampagne,
                fontWeight = FontWeight.Bold
            )

            Icon(
                imageVector = when {
                    isOfflineMode -> Icons.Filled.SmartToy
                    isOnline -> Icons.Filled.Wifi
                    else -> Icons.Filled.WifiOff
                },
                contentDescription = if (isOfflineMode) "Offline vs AI" else if (isOnline) "Online" else "Reconnecting",
                tint = if (isOnline || isOfflineMode) StatusOnline else StatusReconnecting,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ContractBadgeChip(gameState: CourtPieceGameState) {
    val label = when {
        gameState.isNareshCourt -> "NARESH COURT (8)"
        gameState.finalBid != null -> "BID ${gameState.finalBid.label} (${CourtPieceEngine.seatCode(gameState.bidderSeatIndex, gameState.playerCount)})"
        gameState.highestBid != null -> "HIGH ${gameState.highestBid.label}"
        else -> "HAND #${gameState.handNumber}"
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldFelt,
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GoldChampagne,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun PlayableTableArena(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    connectionStates: Map<String, String>,
    isBotThinking: Boolean,
    localUid: String = "",
    voiceStreams: Map<String, VoiceStream> = emptyMap(),
    localMicEnabled: Boolean = false,
    localSpeaking: Boolean = false,
    mutedPeerUids: Set<String> = emptySet()
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .shadow(12.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1A2820), Color(0xFF0A1610))))
            .padding(6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.radialGradient(listOf(EmeraldFeltBright, EmeraldFelt, EmeraldDeep)))
    ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeStep = 14.dp.toPx()
            var yPos = 0f
            while (yPos < size.height) {
                drawLine(
                    color = Color.White.copy(alpha = 0.018f),
                    start = Offset(0f, yPos),
                    end = Offset(size.width, yPos),
                    strokeWidth = 1.dp.toPx()
                )
                yPos += stripeStep
            }

            val inset1 = 5.dp.toPx()
            val inset2 = 10.dp.toPx()
            drawRoundRect(
                brush = Brush.linearGradient(listOf(GoldRoyal, GoldChampagne, GoldAntique, GoldRoyal)),
                topLeft = Offset(inset1, inset1),
                size = Size(size.width - inset1 * 2, size.height - inset1 * 2),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawRoundRect(
                color = GoldRoyal.copy(alpha = 0.32f),
                topLeft = Offset(inset2, inset2),
                size = Size(size.width - inset2 * 2, size.height - inset2 * 2),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = 0.9.dp.toPx())
            )

            val ringRadius = minOf(size.width, size.height) * 0.25f
            drawCircle(
                color = GoldRoyal.copy(alpha = 0.24f),
                radius = ringRadius,
                style = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
            )
            val tip = Offset(center.x + ringRadius, center.y - 5.dp.toPx())
            val arrow = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(tip.x - 5.dp.toPx(), tip.y + 8.dp.toPx())
                lineTo(tip.x + 5.dp.toPx(), tip.y + 8.dp.toPx())
                close()
            }
            drawPath(arrow, GoldChampagne.copy(alpha = 0.55f))
        }

        val anchors = if (gameState.playerCount == 6) {
            listOf(
                0.50f to 0.88f,
                0.86f to 0.74f,
                0.86f to 0.23f,
                0.50f to 0.12f,
                0.14f to 0.23f,
                0.14f to 0.74f
            )
        } else {
            listOf(
                0.50f to 0.88f,
                0.87f to 0.50f,
                0.50f to 0.12f,
                0.13f to 0.50f
            )
        }

        // Spatial Center Trick Display + Live Status Hint
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (gameState.phase == GamePhase.TRICK_PLAYING || gameState.phase == GamePhase.MID_HAND_BIDDING) {
                if (gameState.currentTrick.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        gameState.lastTrickWinnerSeatIndex?.let { winnerIdx ->
                            val winnerCode = CourtPieceEngine.seatCode(winnerIdx, gameState.playerCount)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldAbyss.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "Last trick won by $winnerCode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldChampagne,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "TRICK ${gameState.totalTricksPlayed + 1} OF 8",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBotThinking) "Thinking..." else gameState.statusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    val centerRadiusX = (wPx * 0.14f).coerceAtMost(140f)
                    val centerRadiusY = (hPx * 0.14f).coerceAtMost(72f)
                    gameState.currentTrick.forEachIndexed { orderIdx, trickCard ->
                        key(trickCard.card.id) {
                            val relStep = (trickCard.seatIndex - mySeatIndex + gameState.playerCount) % gameState.playerCount
                            val (ax, ay) = anchors[relStep]
                            val dirX = (ax - 0.5f) * 2f
                            val dirY = (ay - 0.5f) * 2f
                            val tilt = ((orderIdx % 3) - 1) * 4f
                            TrickSlotCard(
                                trickCard = trickCard,
                                teamIndex = trickCard.seatIndex % 2,
                                tiltDegrees = tilt,
                                modifier = Modifier.offset {
                                    IntOffset(
                                        x = (dirX * centerRadiusX).roundToInt(),
                                        y = (dirY * centerRadiusY).roundToInt()
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Render Players Around the Perimeter
        for (seatIdx in 0 until gameState.playerCount) {
            val relativeStep = (seatIdx - mySeatIndex + gameState.playerCount) % gameState.playerCount
            val (ax, ay) = anchors[relativeStep]
            val sx = wPx * ax
            val sy = hPx * ay

            val seat = gameState.seats.firstOrNull { it.seatIndex == seatIdx }
            val isYou = seatIdx == mySeatIndex
            val handSize = gameState.handForSeat(seatIdx).size
            val seatWithCount = seat?.copy(handCount = handSize)
            val podW = if (isYou) 186.dp else 134.dp
            val podH = if (isYou) 36.dp else 64.dp

            val roleBadge = when {
                gameState.phase == GamePhase.NORMAL_AUCTION && seatIdx in gameState.passedAuctionSeats -> "PASS"
                gameState.phase == GamePhase.NORMAL_AUCTION && gameState.highestBidderSeatIndex == seatIdx ->
                    "BID ${gameState.highestBid?.label.orEmpty()}"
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
                    .size(width = podW, height = podH),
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
                    isTurn = gameState.currentTurnSeatIndex == seatIdx &&
                        gameState.phase != GamePhase.NARESH_COURT_DECISION &&
                        gameState.phase != GamePhase.HAND_FINISHED &&
                        gameState.phase != GamePhase.MATCH_OVER,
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
private fun PlayableSeatPod(
    seatIndex: Int,
    playerCount: Int,
    seat: RoomSeat?,
    isTurn: Boolean,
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

    val turnAlpha = if (isTurn) {
        val infiniteTransition = rememberInfiniteTransition(label = "turnPulse")
        val pulse by infiniteTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "turnAlpha"
        )
        pulse
    } else {
        0.7f
    }

    val borderColor = when {
        isTurn -> GoldChampagne.copy(alpha = turnAlpha)
        isTalkingHighlight -> StatusOnline
        else -> teamColor.copy(alpha = 0.65f)
    }

    Surface(
        shape = RoundedCornerShape(13.dp),
        color = EmeraldAbyss.copy(alpha = 0.91f),
        border = BorderStroke(if (isTurn || isTalkingHighlight) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxSize()
            .shadow(if (isTurn) 10.dp else 3.dp, RoundedCornerShape(13.dp), spotColor = GoldRoyal)
            .testTag("seat_pod_$seatIndex")
    ) {
        val online = connectionState == "ONLINE"
        if (isYou) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (online) StatusOnline else StatusReconnecting)
                )
                Text(
                    text = if (isTurn) "YOU ($seatCode) • TURN" else "YOU ($seatCode)",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldChampagne,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                TeamBadgeChip(label = if (teamIndex == 0) "A" else "B", color = teamColor)
                if (isDealer) {
                    TeamBadgeChip(label = "D", color = GoldRoyal)
                }
                if (roleBadge != null && roleBadge != "D") {
                    TeamBadgeChip(label = roleBadge, color = StatusOnline)
                }
                SeatVoiceIndicator(
                    micEnabled = micEnabled,
                    speaking = speaking,
                    isLocallyMuted = isLocallyMuted
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RoyalAvatarBadge(
                        avatarIndex = seat?.avatarIndex ?: seatIndex,
                        teamIndex = teamIndex,
                        size = 19.dp
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (online) StatusOnline else StatusReconnecting)
                    )
                    Text(
                        text = seat?.displayName?.ifBlank { seatCode } ?: seatCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    SeatVoiceIndicator(
                        micEnabled = micEnabled,
                        speaking = speaking,
                        isLocallyMuted = isLocallyMuted
                    )
                    TeamBadgeChip(label = if (teamIndex == 0) "A" else "B", color = teamColor)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val cardCount = seat?.handCount ?: 0
                    if (cardCount > 0) {
                        MiniCardBackFan(cardCount = cardCount)
                        Text(
                            text = "$cardCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage,
                            fontSize = 10.sp
                        )
                    }
                    if (isDealer && roleBadge != "D") {
                        TeamBadgeChip(label = "D", color = GoldRoyal)
                    }
                    if (roleBadge != null) {
                        TeamBadgeChip(
                            label = roleBadge,
                            color = if (roleBadge == "PASS") MutedSage else GoldChampagne
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayableBottomHandTray(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    myCards: List<PlayingCard>,
    legalCount: Int,
    selectedCardId: String?,
    onSelectCard: (String) -> Unit
) {
    val isMyPlayTurn = gameState.phase == GamePhase.TRICK_PLAYING && gameState.currentTurnSeatIndex == mySeatIndex

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EmeraldCardSurface.copy(alpha = 0.95f),
        border = BorderStroke(
            width = if (isMyPlayTurn) 1.6.dp else 1.dp,
            color = if (isMyPlayTurn) GoldChampagne else GoldRoyal.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(106.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(92.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Private hand",
                        tint = StatusOnline,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "YOUR HAND",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${myCards.size} cards",
                    style = MaterialTheme.typography.labelMedium,
                    color = CreamText
                )
                Text(
                    text = when {
                        isMyPlayTurn && selectedCardId != null -> "Tap Play ->"
                        isMyPlayTurn -> "$legalCount legal • Your turn"
                        gameState.phase == GamePhase.NORMAL_AUCTION -> "First 5 cards"
                        else -> "Wait turn"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMyPlayTurn) StatusOnline else MutedSage,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (myCards.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = "All cards played this hand.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSage
                    )
                }
            } else {
                val centerIndex = (myCards.size - 1) / 2f
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 14.dp, bottom = 2.dp, start = 8.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy((-10).dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    myCards.forEachIndexed { idx, card ->
                        val offsetFromCenter = idx - centerIndex
                        val fanAngle = (offsetFromCenter * 1.5f).coerceIn(-7.5f, 7.5f)
                        val archDropDp = (abs(offsetFromCenter) * 0.9f).coerceAtMost(6f).dp
                        PlayingCardFront(
                            card = card,
                            width = 58.dp,
                            height = 82.dp,
                            selected = card.id == selectedCardId,
                            liftAmount = (-14).dp,
                            fanRotation = fanAngle,
                            onClick = { onSelectCard(card.id) },
                            modifier = Modifier
                                .offset(y = archDropDp)
                                .testTag("hand_card_${card.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayableRightControlRail(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    selectedCard: PlayingCard?,
    isMyTurn: Boolean,
    canRevealTrump: Boolean,
    isActionLoading: Boolean,
    onRevealTrump: () -> Unit,
    onPlaySelectedCard: (PlayingCard) -> Unit,
    onOpenRulebook: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldCardSurface,
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.55f)),
        modifier = Modifier
            .width(160.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Slot: Trump Card State (Hidden, Private Caller Hint, Revealed, or No Trump in NC)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when {
                    gameState.isNareshCourt -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = EmeraldAbyss,
                            border = BorderStroke(1.dp, GoldChampagne)
                        ) {
                            Text(
                                text = "NO TRUMP (NC)",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        PlayingCardFront(
                            card = PlayingCard(id = "NC_JOKER", suit = CardSuit.NONE.name, rank = "JOKER", joker = true),
                            width = 38.dp,
                            height = 54.dp
                        )
                    }
                    gameState.trumpRevealed -> {
                        val isJokerTrump = gameState.hiddenTrump == TrumpOption.JOKER
                        if (isJokerTrump) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldAbyss,
                                border = BorderStroke(1.dp, GoldRoyal)
                            ) {
                                Text(
                                    text = "TRUMP: JOKER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldChampagne,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            PlayingCardFront(
                                card = PlayingCard(id = "TRUMP_JOKER", suit = CardSuit.NONE.name, rank = "JOKER", joker = true),
                                width = 38.dp,
                                height = 54.dp
                            )
                        } else {
                            val trumpSuit = gameState.hiddenTrump.suit
                            SuitBadgeChip(suit = trumpSuit, revealed = true)
                            PlayingCardFront(
                                card = PlayingCard(id = "TRUMP_${trumpSuit.name}", suit = trumpSuit.name, rank = "A", joker = false),
                                width = 38.dp,
                                height = 54.dp
                            )
                        }
                    }
                    else -> {
                        SuitBadgeChip(suit = CardSuit.NONE, revealed = false)
                        PlayingCardBack(width = 38.dp, height = 54.dp)
                        if (mySeatIndex == gameState.bidderSeatIndex && gameState.hiddenTrump != TrumpOption.NONE) {
                            Text(
                                text = "Secret: ${gameState.hiddenTrump.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusOnline,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Middle Rail: Trick Score Card + Reveal Trump Action
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldDeep,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("HAND TRICKS", style = MaterialTheme.typography.labelSmall, color = MutedSage, fontSize = 10.sp)
                        Text(
                            text = "A ${gameState.teamATricks} – ${gameState.teamBTricks} B",
                            style = MaterialTheme.typography.titleSmall,
                            color = CreamText,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (gameState.finalBidTarget > 0) {
                            Text(
                                text = "Target: ${gameState.finalBidTarget}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Button(
                    onClick = onRevealTrump,
                    enabled = canRevealTrump && !isActionLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldChampagne,
                        contentColor = EmeraldAbyss,
                        disabledContainerColor = EmeraldDeep,
                        disabledContentColor = MutedSage.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reveal_trump_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = "Reveal hidden trump",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (gameState.trumpRevealed) "Revealed" else "Reveal",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onOpenRulebook,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MutedSage),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("right_rulebook_button")
                ) {
                    Text("Rules", style = MaterialTheme.typography.labelSmall)
                }
            }

            // Bottom Thumb Zone: Play Card CTA
            val canPlayNow = gameState.phase == GamePhase.TRICK_PLAYING && isMyTurn && selectedCard != null && !isActionLoading
            if (selectedCard != null) {
                Button(
                    onClick = { onPlaySelectedCard(selectedCard) },
                    enabled = canPlayNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldRoyal,
                        contentColor = EmeraldAbyss,
                        disabledContainerColor = EmeraldDeep,
                        disabledContentColor = MutedSage.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("play_selected_card_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play selected card",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (selectedCard.joker) "Play Joker" else "Play ${selectedCard.rank}${selectedCard.cardSuit().symbol}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldDeep,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = when {
                                gameState.phase != GamePhase.TRICK_PLAYING -> gameState.phase.name.replace('_', ' ')
                                isMyTurn -> "Select Card"
                                else -> "Wait Turn"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMyTurn) GoldChampagne else MutedSage,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive Landscape Gameplay Table Showcase using sample players & cards.
 * Preserved for Lobby's "Table UI Sandbox (4P / 6P)".
 */
@Composable
fun GameTableShowcaseScreen(
    initialPlayerCount: Int = 4,
    onNavigateBackToLobby: () -> Unit
) {
    val localUid = "local_sample_user"
    var playerCount by remember { mutableIntStateOf(if (initialPlayerCount == 6) 6 else 4) }
    var turnSeatIndex by remember { mutableIntStateOf(0) }
    var trumpRevealed by remember { mutableStateOf(true) }
    var sampleHandCards by remember { mutableStateOf(SampleTableData.sampleHand()) }
    var sampleTrick by remember { mutableStateOf(SampleTableData.sampleCenterTrick(if (initialPlayerCount == 6) 6 else 4)) }
    var selectedCardId by remember { mutableStateOf<String?>(sampleHandCards.firstOrNull()?.id) }
    var showRulebookDialog by remember { mutableStateOf(false) }
    var showScoreboardDialog by remember { mutableStateOf(false) }

    val baseRoom = remember(playerCount, turnSeatIndex, trumpRevealed, sampleTrick, sampleHandCards.size) {
        val generated = SampleTableData.sampleRoom(
            playerCount = playerCount,
            localUid = localUid,
            turnSeatIndex = turnSeatIndex,
            trumpRevealed = trumpRevealed,
            trick = sampleTrick
        )
        generated.copy(
            seats = generated.seats.map { seat ->
                if (seat.uid == localUid) seat.copy(handCount = sampleHandCards.size) else seat
            }
        )
    }

    BackHandler {
        onNavigateBackToLobby()
    }

    Scaffold(
        containerColor = EmeraldAbyss,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(EmeraldAbyss, EmeraldDeep, EmeraldAbyss)))
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            ShowcaseTableContent(
                room = baseRoom,
                myCards = sampleHandCards,
                currentUserId = localUid,
                selectedCardId = selectedCardId,
                onBackToLobby = onNavigateBackToLobby,
                onOpenRulebookInfo = { showRulebookDialog = true },
                onOpenScoreboard = { showScoreboardDialog = true },
                onSelectCard = { id ->
                    selectedCardId = if (selectedCardId == id) null else id
                },
                onPlaySelectedCard = { card ->
                    val filteredTrick = sampleTrick.filterNot { it.playerUid == localUid }
                    sampleTrick = (filteredTrick + TrickCard(
                        seatIndex = 0,
                        playerUid = localUid,
                        playerName = "You",
                        card = card
                    )).takeLast(playerCount)
                    sampleHandCards = sampleHandCards.filterNot { it.id == card.id }
                    selectedCardId = sampleHandCards.firstOrNull()?.id
                    turnSeatIndex = (turnSeatIndex + 1) % playerCount
                },
                onClearTrick = { sampleTrick = emptyList() },
                onSwitchShowcasePlayerCount = { newCount ->
                    playerCount = newCount
                    turnSeatIndex = 0
                    sampleHandCards = SampleTableData.sampleHand()
                    sampleTrick = SampleTableData.sampleCenterTrick(newCount)
                    selectedCardId = sampleHandCards.firstOrNull()?.id
                },
                onNextShowcaseTurn = { turnSeatIndex = (turnSeatIndex + 1) % playerCount },
                onToggleShowcaseTrump = { trumpRevealed = !trumpRevealed },
                onResetShowcase = {
                    turnSeatIndex = 0
                    trumpRevealed = true
                    sampleHandCards = SampleTableData.sampleHand()
                    sampleTrick = SampleTableData.sampleCenterTrick(playerCount)
                    selectedCardId = sampleHandCards.firstOrNull()?.id
                }
            )
        }
    }

    if (showScoreboardDialog) {
        val sampleState = remember(baseRoom) {
            CourtPieceGameState(
                playerCount = baseRoom.playerCount,
                seats = baseRoom.seats,
                normalPenaltyA = baseRoom.teamAScore,
                normalPenaltyB = baseRoom.teamBScore,
                teamATricks = baseRoom.teamATricks,
                teamBTricks = baseRoom.teamBTricks
            )
        }
        DualScoreboardDialog(
            gameState = sampleState,
            onDismiss = { showScoreboardDialog = false }
        )
    }

    if (showRulebookDialog) {
        RulebookReferenceDialog(onDismiss = { showRulebookDialog = false })
    }
}

@Composable
private fun ShowcaseTableContent(
    room: GameRoom,
    myCards: List<PlayingCard>,
    currentUserId: String,
    selectedCardId: String?,
    onBackToLobby: () -> Unit,
    onOpenRulebookInfo: () -> Unit,
    onOpenScoreboard: () -> Unit,
    onSelectCard: (String) -> Unit,
    onPlaySelectedCard: (PlayingCard) -> Unit,
    onClearTrick: () -> Unit,
    onSwitchShowcasePlayerCount: (Int) -> Unit,
    onNextShowcaseTurn: () -> Unit,
    onToggleShowcaseTrump: () -> Unit,
    onResetShowcase: () -> Unit
) {
    val selectedCard = myCards.firstOrNull { it.id == selectedCardId }
    val sampleState = remember(room, myCards) {
        CourtPieceGameState(
            playerCount = room.playerCount,
            seats = room.seats,
            phase = GamePhase.TRICK_PLAYING,
            dealerSeatIndex = 0,
            currentTurnSeatIndex = room.currentTurnSeatIndex,
            hands = room.seats.associate { seat ->
                if (seat.uid == currentUserId) seat.seatIndex to myCards
                else seat.seatIndex to List(seat.handCount) { idx ->
                    PlayingCard(id = "S_${seat.seatIndex}_$idx", suit = CardSuit.NONE.name, rank = "0", joker = false)
                }
            },
            hiddenTrump = TrumpOption.fromRaw(room.trumpSuit),
            trumpRevealed = room.trumpRevealed,
            currentTrick = room.currentTrick,
            teamATricks = room.teamATricks,
            teamBTricks = room.teamBTricks,
            normalPenaltyA = room.teamAScore,
            normalPenaltyB = room.teamBScore,
            statusMessage = "Showcase Sandbox Mode"
        )
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1140.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBackToLobby,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("table_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Return to lobby",
                            tint = GoldChampagne
                        )
                    }
                    DualScoreboardPill(
                        gameState = sampleState,
                        tableTag = "SANDBOX",
                        isOfflineMode = true,
                        isOnline = true,
                        onClick = onOpenScoreboard
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ShowcasePlayerTogglePill(
                        playerCount = room.playerCount,
                        onSelectCount = onSwitchShowcasePlayerCount
                    )
                    IconButton(
                        onClick = onOpenScoreboard,
                        modifier = Modifier.size(48.dp).testTag("scoreboard_button")
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = "Open Scoreboard", tint = GoldChampagne)
                    }
                    IconButton(
                        onClick = onOpenRulebookInfo,
                        modifier = Modifier.size(48.dp).testTag("rulebook_info_button")
                    ) {
                        Icon(Icons.Filled.AutoStories, contentDescription = "Rules", tint = GoldChampagne)
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                PlayableTableArena(
                    gameState = sampleState,
                    mySeatIndex = 0,
                    connectionStates = room.connectionStates,
                    isBotThinking = false
                )
            }

            PlayableBottomHandTray(
                gameState = sampleState,
                mySeatIndex = 0,
                myCards = myCards,
                legalCount = myCards.size,
                selectedCardId = selectedCardId,
                onSelectCard = onSelectCard
            )
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = EmeraldCardSurface,
            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.55f)),
            modifier = Modifier
                .width(156.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleShowcaseTrump)
                        .padding(2.dp)
                        .testTag("showcase_trump_toggle")
                ) {
                    SuitBadgeChip(suit = CardSuit.fromRaw(room.trumpSuit), revealed = room.trumpRevealed)
                    AnimatedContent(
                        targetState = room.trumpRevealed,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "trumpCardSwap"
                    ) { revealed ->
                        if (revealed) {
                            val trumpSuit = CardSuit.fromRaw(room.trumpSuit)
                            PlayingCardFront(
                                card = PlayingCard("TRUMP_${trumpSuit.name}", trumpSuit.name, "A", false),
                                width = 38.dp,
                                height = 54.dp
                            )
                        } else {
                            PlayingCardBack(width = 38.dp, height = 54.dp)
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    OutlinedButton(
                        onClick = onNextShowcaseTurn,
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("showcase_next_turn_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Next Turn", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Next Turn", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onToggleShowcaseTrump,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("showcase_reveal_trump_button")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Toggle trump", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (room.trumpRevealed) "Hide Trump" else "Show Trump", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    if (room.currentTrick.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearTrick,
                            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("clear_trick_button")
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = "Clear", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    when {
                        selectedCard != null -> {
                            Button(
                                onClick = { onPlaySelectedCard(selectedCard) },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("play_selected_card_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play card", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (selectedCard.joker) "Joker" else "${selectedCard.rank}${selectedCard.cardSuit().symbol}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        myCards.isEmpty() -> {
                            Button(
                                onClick = onResetShowcase,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = EmeraldAbyss),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reset_showcase_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldDeep,
                                border = BorderStroke(1.dp, EmeraldBorder),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("Select Card", style = MaterialTheme.typography.labelSmall, color = MutedSage)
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
private fun ShowcasePlayerTogglePill(
    playerCount: Int,
    onSelectCount: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldCardSurface,
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(4, 6).forEach { count ->
                val selected = playerCount == count
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) GoldRoyal else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectCount(count) }
                        .testTag("showcase_toggle_${count}p")
                ) {
                    Text(
                        text = "${count}P",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) EmeraldAbyss else GoldChampagne,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrickSlotCard(
    trickCard: TrickCard,
    teamIndex: Int,
    tiltDegrees: Float,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(trickCard.card.id) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(initialScale = 0.65f) + fadeIn(),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PlayingCardFront(
                card = trickCard.card,
                width = 48.dp,
                height = 68.dp,
                fanRotation = tiltDegrees
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = EmeraldAbyss.copy(alpha = 0.85f),
                border = BorderStroke(
                    0.8.dp,
                    if (teamIndex == 0) TeamAGold.copy(alpha = 0.7f) else TeamBSilver.copy(alpha = 0.7f)
                )
            ) {
                Text(
                    text = trickCard.playerName.take(8),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (teamIndex == 0) TeamAGold else TeamBSilver,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun TeamBadgeChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.7f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}
