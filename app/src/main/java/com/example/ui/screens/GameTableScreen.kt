package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.AudioSettings
import com.example.audio.AudioSettingsStore
import com.example.audio.GameAudioManager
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
import com.example.ui.components.HapticFeedbackHelper
import com.example.ui.components.PlayingCardFront
import com.example.ui.components.SeatVoiceIndicator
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Stable
private class TableAudioController(
    val settings: AudioSettings,
    val setMusicEnabled: (Boolean) -> Unit,
    val setMusicVolume: (Float) -> Unit,
    val setSfxEnabled: (Boolean) -> Unit,
    val setSfxVolume: (Float) -> Unit,
    val setIllegalMoveSoundEnabled: (Boolean) -> Unit,
    val playIllegalMoveError: () -> Unit,
    val stopGameplayAudio: () -> Unit
)

@Composable
private fun rememberTableAudioController(
    isGameplayActive: Boolean
): TableAudioController {
    val context = LocalContext.current
    val settingsStore = remember(context) { AudioSettingsStore(context) }
    val audioManager = remember(context) { GameAudioManager(context) }
    val audioSettings by settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AudioSettings())
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(audioSettings) {
        audioManager.updateSettings(audioSettings)
    }

    LaunchedEffect(isGameplayActive) {
        audioManager.setGameplayActive(isGameplayActive)
    }

    DisposableEffect(lifecycleOwner, audioManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> audioManager.setLifecyclePaused(true)
                Lifecycle.Event.ON_RESUME -> audioManager.setLifecyclePaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(audioManager) {
        onDispose {
            audioManager.release()
        }
    }

    return remember(audioSettings, audioManager, settingsStore, coroutineScope) {
        TableAudioController(
            settings = audioSettings,
            setMusicEnabled = { enabled -> coroutineScope.launch { settingsStore.setMusicEnabled(enabled) } },
            setMusicVolume = { volume -> coroutineScope.launch { settingsStore.setMusicVolume(volume) } },
            setSfxEnabled = { },
            setSfxVolume = { },
            setIllegalMoveSoundEnabled = { enabled ->
                coroutineScope.launch { settingsStore.setIllegalMoveSoundEnabled(enabled) }
            },
            playIllegalMoveError = { audioManager.playIllegalMoveError() },
            stopGameplayAudio = { audioManager.setGameplayActive(false) }
        )
    }
}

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
    val didLeaveRoom by viewModel.didLeaveRoom.collectAsStateWithLifecycle()
    val voiceStreams by viewModel.voiceStreams.collectAsStateWithLifecycle()
    val micEnabled by viewModel.micEnabled.collectAsStateWithLifecycle()
    val speakerMuted by viewModel.speakerMuted.collectAsStateWithLifecycle()
    val mutedPeerUids by viewModel.mutedPeerUids.collectAsStateWithLifecycle()
    val localSpeaking by viewModel.localSpeaking.collectAsStateWithLifecycle()
    val localAudioLevel by viewModel.localAudioLevel.collectAsStateWithLifecycle()

    var showRulebookDialog by remember { mutableStateOf(false) }
    var showScoreboardDialog by remember { mutableStateOf(false) }
    var showAudioSettingsDialog by remember { mutableStateOf(false) }

    val onlineRoom = (roomState as? UiState.Success)?.data
    val isGameplayActive = onlineRoom != null && gameState != null
    val audioController = rememberTableAudioController(
        isGameplayActive = isGameplayActive
    )

    val exitTable: () -> Unit = {
        audioController.stopGameplayAudio()
        viewModel.stopMicrophone(publishState = true)
        onNavigateBackToLobby()
    }

    BackHandler {
        exitTable()
    }

    LaunchedEffect(didLeaveRoom) {
        if (didLeaveRoom) {
            audioController.stopGameplayAudio()
            onNavigateBackToLobby()
        }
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
                        Button(onClick = exitTable) {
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
                            Button(onClick = exitTable) { Text("Back to Lobby") }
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
                            externalIllegalCardIdFlow = viewModel.illegalMoveCardId,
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
                            isAudioMuted = !audioController.settings.musicEnabled,
                            onBack = exitTable,
                            onOpenAudioSettings = { showAudioSettingsDialog = true },
                            onOpenRulebook = { showRulebookDialog = true },
                            onOpenScoreboard = { showScoreboardDialog = true },
                            onSelectCard = { cardId -> viewModel.selectCard(cardId) },
                            onPlaySelectedCard = { viewModel.playCard(it) },
                            onPlayIllegalMoveError = audioController.playIllegalMoveError,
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

    if (showAudioSettingsDialog) {
        AudioSettingsDialog(
            settings = audioController.settings,
            onToggleMusic = audioController.setMusicEnabled,
            onChangeMusicVolume = audioController.setMusicVolume,
            onToggleSfx = audioController.setSfxEnabled,
            onChangeSfxVolume = audioController.setSfxVolume,
            onToggleIllegalMoveSound = audioController.setIllegalMoveSoundEnabled,
            onDismiss = { showAudioSettingsDialog = false }
        )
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
    val isBotThinking by offlineViewModel.isBotThinking.collectAsStateWithLifecycle()

    var showRulebookDialog by remember { mutableStateOf(false) }
    var showScoreboardDialog by remember { mutableStateOf(false) }
    var showAudioSettingsDialog by remember { mutableStateOf(false) }

    val audioController = rememberTableAudioController(
        isGameplayActive = true
    )

    val exitOfflineGame: () -> Unit = {
        audioController.stopGameplayAudio()
        onNavigateBack()
    }

    BackHandler {
        exitOfflineGame()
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
                isAudioMuted = !audioController.settings.musicEnabled,
                onBack = exitOfflineGame,
                onOpenAudioSettings = { showAudioSettingsDialog = true },
                onOpenRulebook = { showRulebookDialog = true },
                onOpenScoreboard = { showScoreboardDialog = true },
                onSelectCard = { cardId -> offlineViewModel.selectCard(cardId) },
                onPlaySelectedCard = { offlineViewModel.playCard(it) },
                onPlayIllegalMoveError = audioController.playIllegalMoveError,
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

    if (showAudioSettingsDialog) {
        AudioSettingsDialog(
            settings = audioController.settings,
            onToggleMusic = audioController.setMusicEnabled,
            onChangeMusicVolume = audioController.setMusicVolume,
            onToggleSfx = audioController.setSfxEnabled,
            onChangeSfxVolume = audioController.setSfxVolume,
            onToggleIllegalMoveSound = audioController.setIllegalMoveSoundEnabled,
            onDismiss = { showAudioSettingsDialog = false }
        )
    }

    if (showRulebookDialog) {
        RulebookReferenceDialog(onDismiss = { showRulebookDialog = false })
    }
}

private val OvalTableShape = GenericShape { size, _ ->
    addOval(Rect(0f, 0f, size.width, size.height))
}

private data class CardLayoutSnapshot(
    val centerInRoot: Offset,
    val widthPx: Float,
    val heightPx: Float,
    val widthDp: Dp,
    val heightDp: Dp
)

private data class FlyingCardAnimationState(
    val card: PlayingCard,
    val startCenterInRoot: Offset,
    val targetCenterInRoot: Offset,
    val startWidthDp: Dp,
    val startHeightDp: Dp,
    val startWidthPx: Float,
    val targetWidthPx: Float,
    val initialRotation: Float
)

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
    externalIllegalCardIdFlow: SharedFlow<String>? = null,
    localUid: String = "",
    voiceStreams: Map<String, VoiceStream> = emptyMap(),
    localMicEnabled: Boolean = false,
    localSpeaking: Boolean = false,
    mutedPeerUids: Set<String> = emptySet(),
    voiceHudSlot: (@Composable () -> Unit)? = null,
    isAudioMuted: Boolean = false,
    onBack: () -> Unit,
    onOpenAudioSettings: (() -> Unit)? = null,
    onOpenRulebook: () -> Unit,
    onOpenScoreboard: () -> Unit,
    onSelectCard: (String) -> Unit,
    onPlaySelectedCard: (PlayingCard) -> Unit,
    onPlayIllegalMoveError: () -> Unit = {},
    onSubmitBid: (BidLevel?) -> Unit,
    onSelectTrump: (TrumpOption) -> Unit,
    onDecideNareshCourt: (Boolean) -> Unit,
    onRevealTrump: () -> Unit,
    onSubmitMidHandBid: (BidLevel?) -> Unit,
    onNextHand: () -> Unit,
    onNewMatch: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val myCards = gameState.handForSeat(mySeatIndex)
    val selectedCard = myCards.firstOrNull { it.id == selectedCardId }
    val isObserver = CourtPieceEngine.isSeatObserver(gameState, mySeatIndex)
    val isMyTurn = !isObserver && gameState.currentTurnSeatIndex == mySeatIndex
    val canRevealTrumpNow = !isDealingTransition && !isObserver && CourtPieceEngine.canRevealTrump(gameState, mySeatIndex)

    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val cardLayouts = remember { mutableStateMapOf<String, CardLayoutSnapshot>() }
    var tableSlotCenterInRoot by remember { mutableStateOf<Offset?>(null) }
    var trickSlotWidthPx by remember { mutableFloatStateOf(0f) }
    var trickSlotHeightPx by remember { mutableFloatStateOf(0f) }

    var flyingCard by remember { mutableStateOf<FlyingCardAnimationState?>(null) }
    val flightProgress = remember { Animatable(0f) }
    var justLandedCardId by remember { mutableStateOf<String?>(null) }
    var shakeCardId by remember { mutableStateOf<String?>(null) }
    var shakePulse by remember { mutableIntStateOf(0) }
    var lastIllegalFeedbackCardId by remember { mutableStateOf<String?>(null) }
    var lastIllegalFeedbackMs by remember { mutableLongStateOf(0L) }

    val latestGameState by rememberUpdatedState(gameState)
    val latestIsDealing by rememberUpdatedState(isDealingTransition)
    val latestIsActionLoading by rememberUpdatedState(isActionLoading)
    val latestOnPlaySelectedCard by rememberUpdatedState(onPlaySelectedCard)
    val latestOnPlayIllegalMoveError by rememberUpdatedState(onPlayIllegalMoveError)
    val latestFlyingCard by rememberUpdatedState(flyingCard)

    val triggerIllegalMoveFeedback: (String) -> Unit = { cardId ->
        val nowMs = System.nanoTime() / 1_000_000L
        val withinCooldown = lastIllegalFeedbackCardId == cardId &&
            lastIllegalFeedbackMs > 0L &&
            (nowMs - lastIllegalFeedbackMs) < 260L
        if (!withinCooldown) {
            lastIllegalFeedbackCardId = cardId
            lastIllegalFeedbackMs = nowMs
            shakeCardId = cardId
            shakePulse += 1
            HapticFeedbackHelper.triggerIllegalMoveVibration(context)
            latestOnPlayIllegalMoveError()
        }
    }

    LaunchedEffect(externalIllegalCardIdFlow) {
        externalIllegalCardIdFlow?.collect { failedCardId ->
            triggerIllegalMoveFeedback(failedCardId)
        }
    }

    LaunchedEffect(shakePulse) {
        if (shakePulse > 0) {
            delay(420L)
            shakeCardId = null
        }
    }

    LaunchedEffect(flyingCard?.card?.id) {
        val active = flyingCard ?: return@LaunchedEffect
        flightProgress.snapTo(0f)
        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        )
        justLandedCardId = active.card.id
        latestOnPlaySelectedCard(active.card)

        // Hold flying card seamlessly until currentTrick/lastCompletedTrick updates (prevents flicker)
        val deadlineMs = 1500L
        var elapsed = 0L
        while (elapsed < deadlineMs) {
            val gs = latestGameState
            val appeared = gs.currentTrick.any { it.card.id == active.card.id } ||
                gs.lastCompletedTrick.any { it.card.id == active.card.id }
            if (appeared || (!latestIsActionLoading && elapsed >= 120L)) {
                break
            }
            delay(16L)
            elapsed += 16L
        }
        flyingCard = null
    }

    LaunchedEffect(gameState.currentTrick, justLandedCardId) {
        val landed = justLandedCardId ?: return@LaunchedEffect
        if (gameState.currentTrick.none { it.card.id == landed }) {
            delay(250L)
            if (justLandedCardId == landed) {
                justLandedCardId = null
            }
        }
    }

    val attemptPlayCard: (PlayingCard, Offset, Float) -> Boolean = { card, _, initialRotation ->
        if (latestFlyingCard != null || latestIsActionLoading || latestIsDealing) {
            false
        } else {
            val current = latestGameState
            val validationError = CourtPieceEngine.validateCardPlay(current, mySeatIndex, card)
            if (validationError != null) {
                triggerIllegalMoveFeedback(card.id)
                false
            } else {
                val snapshot = cardLayouts[card.id]
                val targetCenter = tableSlotCenterInRoot
                if (snapshot != null && targetCenter != null && trickSlotWidthPx > 0f && trickSlotHeightPx > 0f) {
                    val selectedLiftPx = if (selectedCardId == card.id) {
                        with(density) { (-13).dp.toPx() }
                    } else {
                        0f
                    }
                    flyingCard = FlyingCardAnimationState(
                        card = card,
                        startCenterInRoot = snapshot.centerInRoot + Offset(0f, selectedLiftPx),
                        targetCenterInRoot = targetCenter,
                        startWidthDp = snapshot.widthDp,
                        startHeightDp = snapshot.heightDp,
                        startWidthPx = snapshot.widthPx,
                        targetWidthPx = trickSlotWidthPx,
                        initialRotation = initialRotation
                    )
                } else {
                    justLandedCardId = card.id
                    latestOnPlaySelectedCard(card)
                }
                true
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1200.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .onGloballyPositioned { coords ->
                rootOriginInRoot = coords.positionInRoot()
            }
    ) {
        val rightRailWidth = (maxWidth * 0.16f).coerceIn(114.dp, 128.dp)
        val handTrayHeight = (maxHeight * 0.255f).coerceIn(82.dp, 102.dp)

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Main Left-Center Arena: Minimal Top Bar + Large Hero Oval Table + Clean Bottom Hand
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MinimalTableTopBar(
                    gameState = gameState,
                    tableTag = tableTag,
                    isOfflineMode = isOfflineMode,
                    isOnline = isOnline,
                    voiceHudSlot = voiceHudSlot,
                    isAudioMuted = isAudioMuted,
                    onBack = onBack,
                    onOpenAudioSettings = onOpenAudioSettings,
                    onOpenScoreboard = onOpenScoreboard,
                    onOpenRulebook = onOpenRulebook
                )

                // Slim Reconnection Alert
                AnimatedVisibility(
                    visible = !isOfflineMode && !isOnline,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StatusReconnecting.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "Offline",
                            tint = StatusReconnecting,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Reconnecting automatically — seat & hand preserved.",
                            style = MaterialTheme.typography.labelSmall,
                            color = CreamText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Hero Central Oval Playing Table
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
                        justLandedCardId = justLandedCardId,
                        onReportMyTrickSlot = { centerInRoot, slotW, slotH ->
                            tableSlotCenterInRoot = centerInRoot
                            trickSlotWidthPx = slotW
                            trickSlotHeightPx = slotH
                        },
                        localUid = localUid,
                        voiceStreams = voiceStreams,
                        localMicEnabled = localMicEnabled,
                        localSpeaking = localSpeaking,
                        mutedPeerUids = mutedPeerUids
                    )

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
                    } else if (gameState.phase == GamePhase.NARESH_COURT_DECISION && !isDealingTransition) {
                        if (gameState.jokerHolderSeatIndex == mySeatIndex) {
                            NareshCourtPrivateModal(
                                isActionLoading = isActionLoading,
                                onDecide = onDecideNareshCourt,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 12.dp)
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldAbyss.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f)),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Text(
                                    text = "Joker holder deciding Naresh Court...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldChampagne,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                if (isObserver && gameState.phase == GamePhase.TRICK_PLAYING) {
                    val chooserName = gameState.seats
                        .firstOrNull { it.seatIndex == gameState.bidderSeatIndex }
                        ?.displayName
                        ?.ifBlank { CourtPieceEngine.seatCode(gameState.bidderSeatIndex, gameState.playerCount) }
                        ?: CourtPieceEngine.seatCode(gameState.bidderSeatIndex, gameState.playerCount)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmeraldCardSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("nc_observer_banner")
                    ) {
                        Text(
                            text = "Observer — $chooserName is playing Naresh Court solo",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldChampagne,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Bottom Open Player Hand
                PlayableBottomHandTray(
                    myCards = myCards,
                    selectedCardId = selectedCardId,
                    hiddenFlyingCardId = flyingCard?.card?.id,
                    shakeCardId = shakeCardId,
                    shakePulse = shakePulse,
                    onSelectCard = onSelectCard,
                    onEnsureSelected = { cardId ->
                        if (selectedCardId != cardId) {
                            onSelectCard(cardId)
                        }
                    },
                    onAttemptPlayCard = attemptPlayCard,
                    onReportCardLayout = { cardId, snapshot ->
                        cardLayouts[cardId] = snapshot
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(handTrayHeight)
                )
            }

            // Narrow Minimal Right Information Panel
            PlayableRightControlRail(
                gameState = gameState,
                mySeatIndex = mySeatIndex,
                selectedCard = selectedCard,
                isMyTurn = isMyTurn && !isDealingTransition,
                canRevealTrump = canRevealTrumpNow,
                isActionLoading = isActionLoading || flyingCard != null,
                onRevealTrump = onRevealTrump,
                onPlaySelectedCard = { card -> attemptPlayCard(card, Offset.Zero, 0f) },
                modifier = Modifier
                    .width(rightRailWidth)
                    .fillMaxHeight()
            )
        }

        // Smooth Flying Card Overlay from Hand to Center Trick Slot
        val activeFlight = flyingCard
        if (activeFlight != null) {
            val t = flightProgress.value
            val currentCenterInRoot = androidx.compose.ui.geometry.lerp(
                activeFlight.startCenterInRoot,
                activeFlight.targetCenterInRoot,
                t
            )
            val arcLiftPx = -sin(t * PI).toFloat() * with(density) { 16.dp.toPx() }
            val topLeftInOverlay = currentCenterInRoot - rootOriginInRoot + Offset(
                x = -activeFlight.startWidthPx / 2f,
                y = -(with(density) { activeFlight.startHeightDp.toPx() }) / 2f + arcLiftPx
            )
            val targetScale = (activeFlight.targetWidthPx / activeFlight.startWidthPx).coerceIn(0.55f, 1.15f)
            val currentScale = androidx.compose.ui.util.lerp(1f, targetScale, t)
            val currentRotation = androidx.compose.ui.util.lerp(activeFlight.initialRotation, 0f, t)

            PlayingCardFront(
                card = activeFlight.card,
                width = activeFlight.startWidthDp,
                height = activeFlight.startHeightDp,
                selected = false,
                extraScale = currentScale,
                fanRotation = currentRotation,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = topLeftInOverlay.x.roundToInt(),
                            y = topLeftInOverlay.y.roundToInt()
                        )
                    }
                    .zIndex(20f)
            )
        }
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
private fun MinimalTableTopBar(
    gameState: CourtPieceGameState,
    tableTag: String,
    isOfflineMode: Boolean,
    isOnline: Boolean,
    voiceHudSlot: (@Composable () -> Unit)? = null,
    trailingControlSlot: (@Composable () -> Unit)? = null,
    isAudioMuted: Boolean = false,
    onBack: () -> Unit,
    onOpenAudioSettings: (() -> Unit)? = null,
    onOpenScoreboard: () -> Unit,
    onOpenRulebook: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                    tint = GoldChampagne.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp)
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
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ContractCompactLabel(
                gameState = gameState,
                modifier = Modifier.widthIn(max = 110.dp)
            )

            trailingControlSlot?.invoke()
            voiceHudSlot?.invoke()

            if (onOpenAudioSettings != null) {
                IconButton(
                    onClick = onOpenAudioSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("audio_settings_button")
                ) {
                    Icon(
                        imageVector = if (isAudioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Music and sound settings",
                        tint = if (isAudioMuted) MutedSage else GoldChampagne.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            IconButton(
                onClick = onOpenScoreboard,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("scoreboard_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Open Scoreboard",
                    tint = GoldChampagne.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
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
                    tint = GoldChampagne.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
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
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(50))
            .background(EmeraldDeep.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("dual_scoreboard_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = when {
                isOfflineMode -> Icons.Filled.SmartToy
                isOnline -> Icons.Filled.Wifi
                else -> Icons.Filled.WifiOff
            },
            contentDescription = if (isOfflineMode) "Offline vs AI" else if (isOnline) "Online" else "Reconnecting",
            tint = if (isOnline || isOfflineMode) StatusOnline else StatusReconnecting,
            modifier = Modifier.size(13.dp)
        )

        Text(
            text = "$tableTag · ${gameState.playerCount}P",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSage,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )

        Text(
            text = "A ${gameState.normalPenaltyA}–${gameState.normalPenaltyB} B",
            style = MaterialTheme.typography.labelSmall,
            color = CreamText,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )

        Text(
            text = "Crt ${gameState.courtPenaltyA}–${gameState.courtPenaltyB}",
            style = MaterialTheme.typography.labelSmall,
            color = GoldChampagne,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ContractCompactLabel(
    gameState: CourtPieceGameState,
    modifier: Modifier = Modifier
) {
    val label = when {
        gameState.isNareshCourt -> "Naresh Court"
        gameState.finalBid != null ->
            "Bid ${gameState.finalBid.label} · ${CourtPieceEngine.seatCode(gameState.bidderSeatIndex, gameState.playerCount)}"
        gameState.highestBid != null -> "High ${gameState.highestBid.label}"
        else -> "Hand #${gameState.handNumber}"
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = GoldChampagne.copy(alpha = 0.9f),
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun PlayableTableArena(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    connectionStates: Map<String, String>,
    isBotThinking: Boolean,
    justLandedCardId: String? = null,
    onReportMyTrickSlot: ((Offset, Float, Float) -> Unit)? = null,
    localUid: String = "",
    voiceStreams: Map<String, VoiceStream> = emptyMap(),
    localMicEnabled: Boolean = false,
    localSpeaking: Boolean = false,
    mutedPeerUids: Set<String> = emptySet()
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        // Spacious Central Oval Felt Table
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .shadow(14.dp, OvalTableShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(OvalTableShape)
                .background(Brush.radialGradient(listOf(EmeraldFeltBright, EmeraldFelt, EmeraldDeep)))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Subtle woven felt texture
                val stripeStep = 14.dp.toPx()
                var yPos = 0f
                while (yPos < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.015f),
                        start = Offset(0f, yPos),
                        end = Offset(size.width, yPos),
                        strokeWidth = 1.dp.toPx()
                    )
                    yPos += stripeStep
                }

                // Subtle outer & inner gold rim along the oval
                val outerPad = 2.dp.toPx()
                drawOval(
                    brush = Brush.linearGradient(
                        listOf(
                            GoldRoyal.copy(alpha = 0.78f),
                            GoldChampagne.copy(alpha = 0.9f),
                            GoldAntique.copy(alpha = 0.78f)
                        )
                    ),
                    topLeft = Offset(outerPad, outerPad),
                    size = Size(size.width - outerPad * 2, size.height - outerPad * 2),
                    style = Stroke(width = 1.4.dp.toPx())
                )

                val innerPad = 9.dp.toPx()
                drawOval(
                    color = GoldRoyal.copy(alpha = 0.24f),
                    topLeft = Offset(innerPad, innerPad),
                    size = Size(size.width - innerPad * 2, size.height - innerPad * 2),
                    style = Stroke(width = 0.8.dp.toPx())
                )

                // Quiet center anticlockwise trick ring
                val ringRadius = minOf(size.width, size.height) * 0.24f
                drawCircle(
                    color = GoldRoyal.copy(alpha = 0.16f),
                    radius = ringRadius,
                    style = Stroke(
                        width = 1.1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 9f))
                    )
                )
                val tip = Offset(center.x + ringRadius, center.y - 4.dp.toPx())
                val arrow = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tip.x - 4.dp.toPx(), tip.y + 7.dp.toPx())
                    lineTo(tip.x + 4.dp.toPx(), tip.y + 7.dp.toPx())
                    close()
                }
                drawPath(arrow, GoldChampagne.copy(alpha = 0.35f))
            }
        }

        val anchors = if (gameState.playerCount == 6) {
            listOf(
                0.50f to 0.92f,
                0.865f to 0.72f,
                0.855f to 0.23f,
                0.50f to 0.085f,
                0.145f to 0.23f,
                0.135f to 0.72f
            )
        } else {
            listOf(
                0.50f to 0.92f,
                0.89f to 0.50f,
                0.50f to 0.085f,
                0.11f to 0.50f
            )
        }

        // Played Cards in the Center of the Oval
        val trickCardW = (maxHeight * 0.195f).coerceIn(36.dp, 50.dp)
        val trickCardH = trickCardW * 1.42f
        val centerRadiusXDp = (maxWidth * 0.15f).coerceIn(38.dp, 92.dp)
        val centerRadiusYDp = (maxHeight * 0.14f).coerceIn(20.dp, 46.dp)
        val myTrickOffsetYPx = with(density) { (0.84f * centerRadiusYDp.toPx()) - 7.dp.toPx() }
        val trickCardWPx = with(density) { trickCardW.toPx() }
        val trickCardHPx = with(density) { trickCardH.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (onReportMyTrickSlot != null) {
                        val centerInRoot = coords.positionInRoot() + Offset(
                            x = coords.size.width / 2f,
                            y = coords.size.height / 2f + myTrickOffsetYPx
                        )
                        onReportMyTrickSlot(centerInRoot, trickCardWPx, trickCardHPx)
                    }
                },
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
                            Text(
                                text = "Last won by $winnerCode",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne.copy(alpha = 0.8f),
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "TRICK ${gameState.totalTricksPlayed + 1} OF 8",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (isBotThinking) "Thinking..." else gameState.statusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 260.dp)
                        )
                    }
                } else {
                    gameState.currentTrick.forEachIndexed { orderIdx, trickCard ->
                        key(trickCard.card.id) {
                            val relStep = (trickCard.seatIndex - mySeatIndex + gameState.playerCount) % gameState.playerCount
                            val (ax, ay) = anchors[relStep]
                            val dirX = (ax - 0.5f) * 2f
                            val dirY = (ay - 0.5f) * 2f
                            val tilt = ((orderIdx % 3) - 1) * 3.2f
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
        }

        // Players Arranged Naturally Around the Oval Rim
        val oppPodW = (maxWidth * if (gameState.playerCount == 6) 0.205f else 0.22f).coerceIn(90.dp, 124.dp)
        val oppPodH = (maxHeight * 0.18f).coerceIn(34.dp, 44.dp)
        val youPodW = (maxWidth * 0.28f).coerceIn(136.dp, 182.dp)
        val youPodH = 26.dp

        for (seatIdx in 0 until gameState.playerCount) {
            val relativeStep = (seatIdx - mySeatIndex + gameState.playerCount) % gameState.playerCount
            val (ax, ay) = anchors[relativeStep]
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
                    isTurn = !isSeatObserver &&
                        gameState.currentTurnSeatIndex == seatIdx &&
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
        0.55f
    }

    val borderColor = when {
        isTurn -> GoldChampagne.copy(alpha = turnAlpha)
        isTalkingHighlight -> StatusOnline
        else -> teamColor.copy(alpha = 0.4f)
    }

    val podShape = if (isYou) RoundedCornerShape(50) else RoundedCornerShape(12.dp)
    Surface(
        shape = podShape,
        color = EmeraldAbyss.copy(alpha = 0.84f),
        border = BorderStroke(if (isTurn || isTalkingHighlight) 1.6.dp else 0.8.dp, borderColor),
        modifier = Modifier
            .fillMaxSize()
            .shadow(if (isTurn) 8.dp else 2.dp, podShape, spotColor = GoldRoyal)
            .testTag("seat_pod_$seatIndex")
    ) {
        val online = connectionState == "ONLINE"
        if (isYou) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (online) StatusOnline else StatusReconnecting)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isTurn) "YOU ($seatCode) • TURN" else "YOU ($seatCode)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isTurn) GoldChampagne else CreamText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(5.dp))
                TeamBadgeChip(label = if (teamIndex == 0) "A" else "B", color = teamColor)
                if (isDealer) {
                    Spacer(modifier = Modifier.width(3.dp))
                    TeamBadgeChip(label = "D", color = GoldRoyal)
                }
                if (roleBadge != null && roleBadge != "D") {
                    Spacer(modifier = Modifier.width(3.dp))
                    TeamBadgeChip(
                        label = roleBadge,
                        color = if (roleBadge == "OBS" || roleBadge == "PASS") MutedSage else StatusOnline
                    )
                }
                if (micEnabled || isLocallyMuted) {
                    Spacer(modifier = Modifier.width(4.dp))
                    SeatVoiceIndicator(
                        micEnabled = micEnabled,
                        speaking = speaking,
                        isLocallyMuted = isLocallyMuted
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (online) StatusOnline else StatusReconnecting)
                    )
                    Text(
                        text = seat?.displayName?.ifBlank { seatCode } ?: seatCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTurn) GoldChampagne else CreamText,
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
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TeamBadgeChip(label = if (teamIndex == 0) "A" else "B", color = teamColor)
                    val cardCount = seat?.handCount ?: 0
                    if (cardCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(1.5.dp),
                                color = EmeraldCardSurface,
                                border = BorderStroke(0.7.dp, GoldRoyal.copy(alpha = 0.7f)),
                                modifier = Modifier.size(width = 7.dp, height = 10.dp)
                            ) {}
                            Text(
                                text = "$cardCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage,
                                fontSize = 10.sp
                            )
                        }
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
}

@Composable
private fun PlayableBottomHandTray(
    myCards: List<PlayingCard>,
    selectedCardId: String?,
    hiddenFlyingCardId: String? = null,
    shakeCardId: String? = null,
    shakePulse: Int = 0,
    onSelectCard: (String) -> Unit,
    onEnsureSelected: (String) -> Unit = { if (selectedCardId != it) onSelectCard(it) },
    onAttemptPlayCard: (PlayingCard, Offset, Float) -> Boolean = { _, _, _ -> false },
    onReportCardLayout: (String, CardLayoutSnapshot) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val playThresholdPx = with(density) { 40.dp.toPx() }
    val flickVelocityThresholdPx = with(density) { 550.dp.toPx() }

    var lastTapCardId by remember { mutableStateOf<String?>(null) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }

    val latestSelectedCardId by rememberUpdatedState(selectedCardId)
    val latestHiddenFlyingCardId by rememberUpdatedState(hiddenFlyingCardId)
    val latestOnSelectCard by rememberUpdatedState(onSelectCard)
    val latestOnEnsureSelected by rememberUpdatedState(onEnsureSelected)
    val latestOnAttemptPlayCard by rememberUpdatedState(onAttemptPlayCard)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        if (myCards.isEmpty()) {
            Text(
                text = "All cards played this hand",
                style = MaterialTheme.typography.labelMedium,
                color = MutedSage,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            val cardH = (maxHeight - 16.dp).coerceIn(66.dp, 86.dp)
            val cardW = (cardH * 0.70f).coerceIn(46.dp, 61.dp)
            val cardCount = myCards.size
            val usableW = (maxWidth - 16.dp).coerceAtLeast(160.dp)
            val gapDp = if (cardCount <= 1) {
                0.dp
            } else {
                val rawGap = (usableW - (cardW * cardCount)) / (cardCount - 1)
                rawGap.coerceIn((-10).dp, 8.dp)
            }
            val centerIndex = (cardCount - 1) / 2f

            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 14.dp, bottom = 2.dp, start = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(gapDp),
                verticalAlignment = Alignment.Bottom
            ) {
                myCards.forEachIndexed { idx, card ->
                    key(card.id) {
                        val offsetFromCenter = idx - centerIndex
                        val fanAngle = (offsetFromCenter * 1.1f).coerceIn(-4f, 4f)
                        val archDropDp = (abs(offsetFromCenter) * 0.55f).coerceAtMost(3f).dp

                        val dealProgress = remember(card.id) { Animatable(0f) }
                        LaunchedEffect(card.id) {
                            delay((idx.coerceAtMost(8) * 24L))
                            dealProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }

                        val dragOffsetX = remember(card.id) { Animatable(0f) }
                        val dragOffsetY = remember(card.id) { Animatable(0f) }
                        val shakeOffsetX = remember(card.id) { Animatable(0f) }
                        var isDragging by remember(card.id) { mutableStateOf(false) }
                        var isPressed by remember(card.id) { mutableStateOf(false) }
                        var isHovered by remember(card.id) { mutableStateOf(false) }

                        val isShakingCard = shakeCardId == card.id
                        LaunchedEffect(isShakingCard, shakePulse) {
                            if (isShakingCard && shakePulse > 0) {
                                val stepPx = with(density) { 9.dp.toPx() }
                                val steps = listOf(-stepPx, stepPx, -stepPx * 0.65f, stepPx * 0.65f, -stepPx * 0.3f, 0f)
                                for (target in steps) {
                                    shakeOffsetX.animateTo(
                                        targetValue = target,
                                        animationSpec = tween(durationMillis = 42, easing = FastOutSlowInEasing)
                                    )
                                }
                            } else if (shakeOffsetX.value != 0f) {
                                shakeOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing)
                                )
                            }
                        }

                        val isSelected = card.id == latestSelectedCardId
                        val isHiddenForFlight = card.id == latestHiddenFlyingCardId
                        val isDragReady = isDragging && dragOffsetY.value <= -playThresholdPx
                        val effectiveFanRotation = if (isDragging) 0f else fanAngle
                        val dealSlideYPx = (1f - dealProgress.value) * with(density) { 18.dp.toPx() }

                        Box(
                            modifier = Modifier
                                .zIndex(
                                    when {
                                        isDragging -> 3f
                                        isSelected -> 2f
                                        isHovered -> 1f
                                        else -> 0f
                                    }
                                )
                                .offset(y = archDropDp)
                                .offset {
                                    IntOffset(
                                        x = (dragOffsetX.value + shakeOffsetX.value).roundToInt(),
                                        y = (dragOffsetY.value + dealSlideYPx).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    alpha = if (isHiddenForFlight) 0f else dealProgress.value
                                }
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    onReportCardLayout(
                                        card.id,
                                        CardLayoutSnapshot(
                                            centerInRoot = pos + Offset(coords.size.width / 2f, coords.size.height / 2f),
                                            widthPx = coords.size.width.toFloat(),
                                            heightPx = coords.size.height.toFloat(),
                                            widthDp = cardW,
                                            heightDp = cardH
                                        )
                                    )
                                }
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    contentDescription = if (card.joker) {
                                        "Joker card"
                                    } else {
                                        "${card.rank} of ${card.cardSuit().label}"
                                    }
                                    onClick {
                                        latestOnSelectCard(card.id)
                                        true
                                    }
                                }
                                .pointerInput(card.id) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            when (event.type) {
                                                PointerEventType.Enter -> isHovered = true
                                                PointerEventType.Exit -> isHovered = false
                                            }
                                        }
                                    }
                                }
                                .pointerInput(card.id) {
                                    val touchSlop = viewConfiguration.touchSlop
                                    val doubleTapTimeoutMs = 340L
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (latestHiddenFlyingCardId == card.id) return@awaitEachGesture
                                        isPressed = true
                                        val velocityTracker = VelocityTracker()
                                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                                        var totalDx = 0f
                                        var totalDy = 0f
                                        var dragMode = 0 // 0=undecided, 1=vertical card drag, -1=horizontal scroll
                                        var gestureHandled = false

                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: event.changes.firstOrNull()
                                                if (change == null || !change.pressed) {
                                                    if (dragMode == 1) {
                                                        val velocityY = velocityTracker.calculateVelocity().y
                                                        val currentDy = dragOffsetY.value
                                                        val currentDx = dragOffsetX.value
                                                        val crossedDistance = currentDy <= -playThresholdPx
                                                        val isUpwardFlick = velocityY <= -flickVelocityThresholdPx &&
                                                            currentDy <= -(playThresholdPx * 0.35f)
                                                        isDragging = false
                                                        if (!gestureHandled && (crossedDistance || isUpwardFlick)) {
                                                            gestureHandled = true
                                                            val triggeredPlay = latestOnAttemptPlayCard(
                                                                card,
                                                                Offset(currentDx, currentDy),
                                                                0f
                                                            )
                                                            if (triggeredPlay) {
                                                                coroutineScope.launch {
                                                                    dragOffsetX.snapTo(0f)
                                                                    dragOffsetY.snapTo(0f)
                                                                }
                                                            } else {
                                                                coroutineScope.launch {
                                                                    dragOffsetX.animateTo(
                                                                        0f,
                                                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                                                    )
                                                                }
                                                                coroutineScope.launch {
                                                                    dragOffsetY.animateTo(
                                                                        0f,
                                                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            coroutineScope.launch {
                                                                dragOffsetX.animateTo(
                                                                    0f,
                                                                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                                )
                                                            }
                                                            coroutineScope.launch {
                                                                dragOffsetY.animateTo(
                                                                    0f,
                                                                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                                )
                                                            }
                                                        }
                                                    } else if (dragMode == 0 && !gestureHandled && change != null && !change.isConsumed) {
                                                        gestureHandled = true
                                                        change.consume()
                                                        val now = android.os.SystemClock.uptimeMillis()
                                                        val isDoubleTap = lastTapCardId == card.id &&
                                                            (now - lastTapTimeMs) <= doubleTapTimeoutMs
                                                        if (isDoubleTap) {
                                                            lastTapTimeMs = 0L
                                                            lastTapCardId = null
                                                            latestOnAttemptPlayCard(card, Offset.Zero, effectiveFanRotation)
                                                        } else {
                                                            lastTapCardId = card.id
                                                            lastTapTimeMs = now
                                                            latestOnSelectCard(card.id)
                                                        }
                                                    }
                                                    break
                                                }

                                                if (change.isConsumed && dragMode == 0) {
                                                    dragMode = -1
                                                    break
                                                }

                                                val delta = change.position - change.previousPosition
                                                totalDx += delta.x
                                                totalDy += delta.y
                                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                                if (dragMode == 0) {
                                                    val distSq = totalDx * totalDx + totalDy * totalDy
                                                    if (distSq > touchSlop * touchSlop) {
                                                        if (abs(totalDy) > abs(totalDx) * 1.05f && totalDy < 0f) {
                                                            dragMode = 1
                                                            isDragging = true
                                                            change.consume()
                                                            latestOnEnsureSelected(card.id)
                                                            val clampedY = totalDy.coerceAtMost(0f)
                                                            coroutineScope.launch {
                                                                dragOffsetY.snapTo(clampedY)
                                                                dragOffsetX.snapTo((totalDx * 0.22f).coerceIn(-60f, 60f))
                                                            }
                                                        } else {
                                                            dragMode = -1
                                                            break
                                                        }
                                                    }
                                                } else if (dragMode == 1) {
                                                    change.consume()
                                                    val nextY = (dragOffsetY.value + delta.y).coerceAtMost(18f)
                                                    val nextX = (dragOffsetX.value + delta.x * 0.22f).coerceIn(-60f, 60f)
                                                    coroutineScope.launch {
                                                        dragOffsetY.snapTo(nextY)
                                                        dragOffsetX.snapTo(nextX)
                                                    }
                                                }
                                            }
                                        } finally {
                                            isPressed = false
                                            if (isDragging) {
                                                isDragging = false
                                                if (dragOffsetY.value != 0f || dragOffsetX.value != 0f) {
                                                    coroutineScope.launch {
                                                        dragOffsetX.animateTo(
                                                            0f,
                                                            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                        )
                                                    }
                                                    coroutineScope.launch {
                                                        dragOffsetY.animateTo(
                                                            0f,
                                                            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                .testTag("hand_card_${card.id}")
                        ) {
                            PlayingCardFront(
                                card = card,
                                width = cardW,
                                height = cardH,
                                selected = isSelected || isDragging,
                                liftAmount = (-13).dp,
                                fanRotation = effectiveFanRotation,
                                isHovered = isHovered,
                                isPressed = isPressed,
                                isDragReadyToPlay = isDragReady,
                                isIllegalFeedback = isShakingCard,
                                onClick = null
                            )
                        }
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
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier) {
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .padding(vertical = 8.dp)
                .background(GoldRoyal.copy(alpha = 0.18f))
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top: Compact Trump Suit & Reveal Status
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (gameState.isNareshCourt) "NO TRUMP" else "TRUMP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp
                )

                when {
                    gameState.isNareshCourt -> {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EmeraldCardSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "★",
                                color = GoldChampagne,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Naresh Court",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    gameState.trumpRevealed -> {
                        val isJokerTrump = gameState.hiddenTrump == TrumpOption.JOKER
                        val suit = gameState.hiddenTrump.suit
                        val symbol = if (isJokerTrump) "★" else suit.symbol
                        val symbolColor = when {
                            isJokerTrump -> GoldChampagne
                            suit.isRed -> Color(0xFFFF7B7B)
                            else -> GoldChampagne
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EmeraldCardSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = symbol,
                                color = symbolColor,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (isJokerTrump) "Joker" else suit.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = CreamText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Revealed",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusOnline,
                            fontSize = 10.sp
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EmeraldCardSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Trump hidden",
                                tint = GoldChampagne.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldChampagne,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (mySeatIndex == gameState.bidderSeatIndex && gameState.hiddenTrump != TrumpOption.NONE) {
                            Text(
                                text = "You: ${gameState.hiddenTrump.suit.symbol.ifBlank { "★" }} ${gameState.hiddenTrump.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusOnline,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Middle: Team Tricks, Target & Reveal Trigger
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(1.dp)
                        .background(GoldRoyal.copy(alpha = 0.16f))
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "TRICKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "A ${gameState.teamATricks}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TeamAGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSage
                    )
                    Text(
                        text = "${gameState.teamBTricks} B",
                        style = MaterialTheme.typography.titleSmall,
                        color = TeamBSilver,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (gameState.finalBidTarget > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (gameState.isNareshCourt) "Target 8 · NC" else "Target ${gameState.finalBidTarget}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldChampagne,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRevealTrump,
                    enabled = canRevealTrump && !isActionLoading,
                    border = BorderStroke(
                        if (canRevealTrump) 1.5.dp else 1.dp,
                        if (canRevealTrump) GoldRoyal else EmeraldBorder.copy(alpha = 0.45f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (canRevealTrump) GoldChampagne else Color.Transparent,
                        contentColor = if (canRevealTrump) EmeraldAbyss else GoldChampagne,
                        disabledContentColor = MutedSage.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reveal_trump_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = if (gameState.trumpRevealed) "Trump already revealed" else "Reveal hidden trump",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            gameState.trumpRevealed -> "Shown"
                            canRevealTrump -> "Reveal Trump"
                            else -> "Reveal"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (canRevealTrump) FontWeight.ExtraBold else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canRevealTrump && gameState.ledSuit != CardSuit.NONE) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Void in ${gameState.ledSuit.label} (Optional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldChampagne,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom Thumb Zone: Play Selected Card CTA + Rule Cue
            val isObserver = CourtPieceEngine.isSeatObserver(gameState, mySeatIndex)
            val isNcFirstTrickAfterJoker = gameState.phase == GamePhase.TRICK_PLAYING &&
                isMyTurn &&
                !isObserver &&
                gameState.isNareshCourt &&
                gameState.totalTricksPlayed == 0 &&
                gameState.currentTrick.firstOrNull()?.card?.joker == true
            val hasSpadesForNc = isNcFirstTrickAfterJoker &&
                gameState.handForSeat(mySeatIndex).any { !it.joker && it.cardSuit() == CardSuit.SPADES }
            val validationError = if (gameState.phase == GamePhase.TRICK_PLAYING &&
                selectedCard != null &&
                (isMyTurn || isObserver)
            ) {
                CourtPieceEngine.validateCardPlay(gameState, mySeatIndex, selectedCard)
            } else {
                null
            }
            val canAttemptPlay = gameState.phase == GamePhase.TRICK_PLAYING &&
                (isMyTurn || isObserver) &&
                selectedCard != null &&
                !isActionLoading

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isNcFirstTrickAfterJoker) {
                    Text(
                        text = if (hasSpadesForNc) "NC: Follow ♠" else "Void ♠: Any card",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldChampagne,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                } else if (validationError != null) {
                    Text(
                        text = if (isObserver) "Observer only" else "Illegal move",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusReconnecting,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                if (selectedCard != null) {
                    Button(
                        onClick = { onPlaySelectedCard(selectedCard) },
                        enabled = canAttemptPlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (validationError != null) EmeraldCardSurface else GoldRoyal,
                            contentColor = if (validationError != null) StatusReconnecting else EmeraldAbyss,
                            disabledContainerColor = EmeraldCardSurface,
                            disabledContentColor = MutedSage.copy(alpha = 0.55f)
                        ),
                        border = if (validationError != null) BorderStroke(1.dp, StatusReconnecting.copy(alpha = 0.7f)) else null,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("play_selected_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play selected card",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (selectedCard.joker) "Joker" else "${selectedCard.rank}${selectedCard.cardSuit().symbol}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                gameState.phase != GamePhase.TRICK_PLAYING ->
                                    gameState.phase.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                                isObserver -> "Observer\n(NC Solo)"
                                isMyTurn -> if (gameState.isNareshCourt && gameState.totalTricksPlayed == 0 && gameState.currentTrick.isEmpty()) {
                                    "Lead Joker"
                                } else {
                                    "Tap a card"
                                }
                                else -> "Wait turn"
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
            statusMessage = "Showcase Sandbox"
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1200.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        val rightRailWidth = (maxWidth * 0.16f).coerceIn(114.dp, 128.dp)
        val handTrayHeight = (maxHeight * 0.255f).coerceIn(82.dp, 102.dp)

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MinimalTableTopBar(
                    gameState = sampleState,
                    tableTag = "SANDBOX",
                    isOfflineMode = true,
                    isOnline = true,
                    trailingControlSlot = {
                        ShowcasePlayerTogglePill(
                            playerCount = room.playerCount,
                            onSelectCount = onSwitchShowcasePlayerCount
                        )
                    },
                    onBack = onBackToLobby,
                    onOpenScoreboard = onOpenScoreboard,
                    onOpenRulebook = onOpenRulebookInfo
                )

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    PlayableTableArena(
                        gameState = sampleState,
                        mySeatIndex = 0,
                        connectionStates = room.connectionStates,
                        isBotThinking = false
                    )
                }

                PlayableBottomHandTray(
                    myCards = myCards,
                    selectedCardId = selectedCardId,
                    onSelectCard = onSelectCard,
                    onAttemptPlayCard = { card, _, _ ->
                        onPlaySelectedCard(card)
                        true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(handTrayHeight)
                )
            }

            Row(
                modifier = Modifier
                    .width(rightRailWidth)
                    .fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp)
                        .background(GoldRoyal.copy(alpha = 0.18f))
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleShowcaseTrump)
                            .padding(4.dp)
                            .testTag("showcase_trump_toggle")
                    ) {
                        Text(
                            text = "TRUMP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage,
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp
                        )
                        AnimatedContent(
                            targetState = room.trumpRevealed,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "trumpCardSwap"
                        ) { revealed ->
                            val trumpSuit = CardSuit.fromRaw(room.trumpSuit)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldCardSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (revealed) {
                                    Text(
                                        text = trumpSuit.symbol,
                                        color = if (trumpSuit.isRed) Color(0xFFFF7B7B) else GoldChampagne,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Trump hidden",
                                        tint = GoldChampagne,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (room.trumpRevealed) CardSuit.fromRaw(room.trumpSuit).label else "Hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (room.trumpRevealed) StatusOnline else GoldChampagne
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedButton(
                            onClick = onNextShowcaseTurn,
                            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("showcase_next_turn_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Next Turn", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Turn", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onToggleShowcaseTrump,
                            border = BorderStroke(1.dp, EmeraldBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("showcase_reveal_trump_button")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = "Toggle trump", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(if (room.trumpRevealed) "Hide" else "Show", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (room.currentTrick.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearTrick,
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_trick_button")
                            ) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = "Clear", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Clear", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }

                        when {
                            selectedCard != null -> {
                                Button(
                                    onClick = { onPlaySelectedCard(selectedCard) },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("play_selected_card_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play card", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (selectedCard.joker) "Joker" else "${selectedCard.rank}${selectedCard.cardSuit().symbol}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            myCards.isEmpty() -> {
                                Button(
                                    onClick = onResetShowcase,
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = EmeraldAbyss),
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("reset_showcase_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Reset", modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Reset", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Tap a card", style = MaterialTheme.typography.labelSmall, color = MutedSage)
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
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(EmeraldDeep.copy(alpha = 0.65f))
            .padding(2.dp),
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
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun TrickSlotCard(
    trickCard: TrickCard,
    teamIndex: Int,
    tiltDegrees: Float,
    cardWidth: Dp = 46.dp,
    cardHeight: Dp = 66.dp,
    animateEntrance: Boolean = true,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(!animateEntrance) }
    LaunchedEffect(trickCard.card.id, animateEntrance) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.78f,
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
            Text(
                text = trickCard.playerName.take(8),
                style = MaterialTheme.typography.labelSmall,
                color = if (teamIndex == 0) TeamAGold else TeamBSilver,
                fontSize = 9.sp,
                modifier = Modifier
                    .background(EmeraldAbyss.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun TeamBadgeChip(label: String, color: Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

