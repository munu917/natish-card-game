package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.AudioSettings
import com.example.audio.AudioSettingsStore
import com.example.audio.GameAudioEventTracker
import com.example.audio.GameAudioManager
import com.example.audio.GameSoundEffect
import com.example.data.model.CardSuit
import com.example.data.model.GameRoom
import com.example.data.model.PlayingCard
import com.example.data.model.SampleTableData
import com.example.data.model.TrickCard
import com.example.data.model.UiState
import com.example.data.model.VoiceStream
import com.example.game.BidLevel
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.HandOutcome
import com.example.game.TrumpOption
import com.example.ui.components.HapticFeedbackHelper
import com.example.ui.components.PalaceCardRoomBackground
import com.example.ui.components.PlayingCardFront
import com.example.ui.components.VoiceChatControlPill
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.viewmodel.OfflineGameViewModel
import com.example.ui.viewmodel.RoomViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TRICK_VIEW_HOLD_MS = 1_000L
private const val TRICK_COLLECT_ANIM_HOLD_MS = 440L

private fun trickCompletionSignature(state: CourtPieceGameState): String {
    if (state.totalTricksPlayed <= 0 || state.lastCompletedTrick.isEmpty()) return ""
    return "${state.handNumber}_${state.redealCount}_${state.lastTrickWinnerSeatIndex}_" +
        state.lastCompletedTrick.joinToString(",") { it.card.id }
}

@Stable
private class TableAudioController(
    val settings: AudioSettings,
    val setMusicEnabled: (Boolean) -> Unit,
    val setMusicVolume: (Float) -> Unit,
    val setSfxEnabled: (Boolean) -> Unit,
    val setSfxVolume: (Float) -> Unit,
    val setIllegalMoveSoundEnabled: (Boolean) -> Unit,
    val playSfx: (GameSoundEffect) -> Unit,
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
            setSfxEnabled = { enabled -> coroutineScope.launch { settingsStore.setSfxEnabled(enabled) } },
            setSfxVolume = { volume -> coroutineScope.launch { settingsStore.setSfxVolume(volume) } },
            setIllegalMoveSoundEnabled = { enabled ->
                coroutineScope.launch { settingsStore.setIllegalMoveSoundEnabled(enabled) }
            },
            playSfx = { effect -> audioManager.playSfx(effect) },
            playIllegalMoveError = { audioManager.playIllegalMoveError() },
            stopGameplayAudio = { audioManager.setGameplayActive(false) }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun GameplaySystemUiEffect(active: Boolean = true) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context, view, lifecycleOwner, active) {
        val window = context.findActivity()?.window
        if (window == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, view)
            fun applyImmersive() {
                if (active) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    view.keepScreenOn = true
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
            applyImmersive()
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    applyImmersive()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                view.keepScreenOn = false
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

@Composable
fun GameTableScreen(
    viewModel: RoomViewModel,
    onNavigateBackToLobby: () -> Unit
) {
    GameplaySystemUiEffect(active = true)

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
        contentWindowInsets = WindowInsets.displayCutout
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            PalaceCardRoomBackground(dimmedForMenus = false)

            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                                isAudioMuted = !audioController.settings.musicEnabled && !audioController.settings.sfxEnabled,
                                onBack = exitTable,
                                onOpenAudioSettings = { showAudioSettingsDialog = true },
                                onOpenRulebook = { showRulebookDialog = true },
                                onOpenScoreboard = { showScoreboardDialog = true },
                                onSelectCard = { cardId -> viewModel.selectCard(cardId) },
                                onPlaySelectedCard = { viewModel.playCard(it) },
                                onPlaySfx = audioController.playSfx,
                                onPlayIllegalMoveError = audioController.playIllegalMoveError,
                                onSubmitBid = { viewModel.submitBid(it) },
                                onSelectTrump = { viewModel.selectNormalTrump(it) },
                                onSelectTrumpPicker = { viewModel.selectTrumpPickerMode() },
                                onPickTrumpFromThree = { viewModel.pickTrumpFromThreeCards(it) },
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
    humanAvatarIndex: Int = 0,
    onNavigateBack: () -> Unit
) {
    GameplaySystemUiEffect(active = true)

    val safeCount = if (playerCount == 6) 6 else 4
    val context = androidx.compose.ui.platform.LocalContext.current
    val aiStore = remember(context) { com.example.game.AdaptiveAiStore(context) }
    val offlineViewModel: OfflineGameViewModel = viewModel(
        key = "offline_${safeCount}_${humanDisplayName}_$humanAvatarIndex",
        factory = viewModelFactory {
            initializer {
                OfflineGameViewModel(
                    initialPlayerCount = safeCount,
                    humanDisplayName = humanDisplayName,
                    humanAvatarIndex = humanAvatarIndex,
                    adaptiveAiStore = aiStore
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
        contentWindowInsets = WindowInsets.displayCutout
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            PalaceCardRoomBackground(dimmedForMenus = false)

            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                    isAudioMuted = !audioController.settings.musicEnabled && !audioController.settings.sfxEnabled,
                    onBack = exitOfflineGame,
                    onOpenAudioSettings = { showAudioSettingsDialog = true },
                    onOpenRulebook = { showRulebookDialog = true },
                    onOpenScoreboard = { showScoreboardDialog = true },
                    onSelectCard = { cardId -> offlineViewModel.selectCard(cardId) },
                    onPlaySelectedCard = { offlineViewModel.playCard(it) },
                    onPlaySfx = audioController.playSfx,
                    onPlayIllegalMoveError = audioController.playIllegalMoveError,
                    onSubmitBid = { offlineViewModel.submitBid(it) },
                    onSelectTrump = { offlineViewModel.selectTrump(it) },
                    onSelectTrumpPicker = { offlineViewModel.selectTrumpPickerMode() },
                    onPickTrumpFromThree = { offlineViewModel.pickTrumpFromThreeCards(it) },
                    onDecideNareshCourt = { offlineViewModel.decideNareshCourt(it) },
                    onRevealTrump = { offlineViewModel.revealTrump() },
                    onSubmitMidHandBid = { offlineViewModel.submitMidHandBid(it) },
                    onNextHand = { offlineViewModel.startNextHand() },
                    onNewMatch = { offlineViewModel.startNewMatch(safeCount) }
                )
            }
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
    onPlaySfx: (GameSoundEffect) -> Unit = {},
    onPlayIllegalMoveError: () -> Unit = {},
    onSubmitBid: (BidLevel?) -> Unit,
    onSelectTrump: (TrumpOption) -> Unit,
    onSelectTrumpPicker: () -> Unit = {},
    onPickTrumpFromThree: (Int) -> Unit = {},
    onDecideNareshCourt: (Boolean) -> Unit,
    onRevealTrump: () -> Unit,
    onSubmitMidHandBid: (BidLevel?) -> Unit,
    onNextHand: () -> Unit,
    onNewMatch: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var presentedGameState by remember { mutableStateOf(gameState) }
    var isTrickHoldOrCollecting by remember { mutableStateOf(false) }
    val latestRawGameState by rememberUpdatedState(gameState)
    val stateQueue = remember { Channel<CourtPieceGameState>(Channel.UNLIMITED) }

    var flyingCard by remember { mutableStateOf<FlyingCardAnimationState?>(null) }
    val flightProgress = remember { Animatable(0f) }
    var justLandedCardId by remember { mutableStateOf<String?>(null) }
    var shakeCardId by remember { mutableStateOf<String?>(null) }
    var shakePulse by remember { mutableIntStateOf(0) }
    var lastIllegalFeedbackCardId by remember { mutableStateOf<String?>(null) }
    var lastIllegalFeedbackMs by remember { mutableLongStateOf(0L) }

    val latestIsDealing by rememberUpdatedState(isDealingTransition)
    val latestIsActionLoading by rememberUpdatedState(isActionLoading)
    val latestOnPlaySelectedCard by rememberUpdatedState(onPlaySelectedCard)
    val latestOnPlaySfx by rememberUpdatedState(onPlaySfx)
    val latestOnPlayIllegalMoveError by rememberUpdatedState(onPlayIllegalMoveError)
    val latestFlyingCard by rememberUpdatedState(flyingCard)

    LaunchedEffect(gameState) {
        stateQueue.trySend(gameState)
    }

    LaunchedEffect(Unit) {
        var lastProcessedTrickSig = trickCompletionSignature(presentedGameState)
        for (firstQueued in stateQueue) {
            // Drain coalesced updates without skipping an unprocessed trick completion
            var candidate = firstQueued
            while (true) {
                val candSig = trickCompletionSignature(candidate)
                if (candSig.isNotEmpty() && candSig != lastProcessedTrickSig) {
                    break
                }
                val next = stateQueue.tryReceive().getOrNull() ?: break
                candidate = next
            }

            val currentPresented = presentedGameState
            val isNewHandOrReset =
                candidate.handNumber != currentPresented.handNumber ||
                    candidate.redealCount != currentPresented.redealCount ||
                    (candidate.totalTricksPlayed == 0 && currentPresented.totalTricksPlayed > 0)

            if (isNewHandOrReset) {
                lastProcessedTrickSig = trickCompletionSignature(candidate)
                isTrickHoldOrCollecting = false
                presentedGameState = candidate
                continue
            }

            val candidateTrickSig = trickCompletionSignature(candidate)
            val completedNewTrick =
                candidate.totalTricksPlayed > currentPresented.totalTricksPlayed &&
                    candidateTrickSig.isNotEmpty() &&
                    candidateTrickSig != lastProcessedTrickSig

            if (completedNewTrick) {
                lastProcessedTrickSig = candidateTrickSig
                isTrickHoldOrCollecting = true

                // Wait if local player's final card is still gliding from hand to center
                while (latestFlyingCard != null) {
                    delay(16L)
                }

                // 1. Hold every completed trick card centered on the table for 1 second (score held)
                presentedGameState = candidate.copy(
                    phase = GamePhase.TRICK_PLAYING,
                    currentTrick = candidate.lastCompletedTrick,
                    lastCompletedTrick = currentPresented.lastCompletedTrick,
                    lastTrickWinnerSeatIndex = currentPresented.lastTrickWinnerSeatIndex,
                    teamATricks = currentPresented.teamATricks,
                    teamBTricks = currentPresented.teamBTricks,
                    normalPenaltyA = currentPresented.normalPenaltyA,
                    normalPenaltyB = currentPresented.normalPenaltyB,
                    courtPenaltyA = currentPresented.courtPenaltyA,
                    courtPenaltyB = currentPresented.courtPenaltyB,
                    winningTeam = null,
                    lastHandSummary = null
                )
                delay(TRICK_VIEW_HOLD_MS)

                // 2. Smoothly collect cards toward the winner while still holding the previous score
                val postViewRaw = latestRawGameState
                val sameHandAfterView = postViewRaw.handNumber == candidate.handNumber &&
                    postViewRaw.redealCount == candidate.redealCount
                if (sameHandAfterView) {
                    val heldScore = presentedGameState
                    presentedGameState = candidate.copy(
                        phase = GamePhase.TRICK_PLAYING,
                        currentTrick = emptyList(),
                        lastCompletedTrick = candidate.lastCompletedTrick,
                        lastTrickWinnerSeatIndex = candidate.lastTrickWinnerSeatIndex,
                        teamATricks = heldScore.teamATricks,
                        teamBTricks = heldScore.teamBTricks,
                        normalPenaltyA = heldScore.normalPenaltyA,
                        normalPenaltyB = heldScore.normalPenaltyB,
                        courtPenaltyA = heldScore.courtPenaltyA,
                        courtPenaltyB = heldScore.courtPenaltyB,
                        winningTeam = null,
                        lastHandSummary = null
                    )
                    delay(TRICK_COLLECT_ANIM_HOLD_MS)
                }

                // 3. Apply the updated trick score and proceed to the next trick or phase
                isTrickHoldOrCollecting = false
                presentedGameState = latestRawGameState
            } else {
                presentedGameState = candidate
            }
        }
    }

    val displayState = presentedGameState
    val myCards = displayState.handForSeat(mySeatIndex)
    val isObserver = CourtPieceEngine.isSeatObserver(displayState, mySeatIndex)
    val isMyTurn = !isObserver && !isTrickHoldOrCollecting && displayState.currentTurnSeatIndex == mySeatIndex

    val isDisqualifiedPickerReveal = displayState.phase == GamePhase.HAND_FINISHED &&
        displayState.lastHandSummary?.outcome == HandOutcome.DISQUALIFIED_TRUMP_REVEAL &&
        displayState.revealedPickerCard != null
    var disqualificationRevealFinished by remember(
        displayState.handNumber,
        displayState.redealCount,
        displayState.phase,
        displayState.revealedPickerCard?.id
    ) { mutableStateOf(false) }

    LaunchedEffect(isDisqualifiedPickerReveal, displayState.revealedPickerCard?.id) {
        if (isDisqualifiedPickerReveal) {
            disqualificationRevealFinished = false
            delay(3_000L)
            disqualificationRevealFinished = true
        }
    }

    val isRevealLocked = displayState.phase == GamePhase.TRUMP_PICKER_REVEAL ||
        displayState.phase == GamePhase.TRUMP_REVEAL_CHECK ||
        (isDisqualifiedPickerReveal && !disqualificationRevealFinished)
    val canRevealTrumpNow = !isDealingTransition &&
        !isRevealLocked &&
        !isTrickHoldOrCollecting &&
        !isObserver &&
        CourtPieceEngine.canRevealTrump(displayState, mySeatIndex)
    val illegalCardIds = remember(
        displayState,
        mySeatIndex,
        isMyTurn,
        isObserver,
        isDealingTransition,
        isRevealLocked,
        isTrickHoldOrCollecting
    ) {
        if (displayState.phase == GamePhase.TRICK_PLAYING &&
            isMyTurn &&
            !isObserver &&
            !isDealingTransition &&
            !isRevealLocked &&
            !isTrickHoldOrCollecting
        ) {
            myCards.filter { card ->
                CourtPieceEngine.validateCardPlay(displayState, mySeatIndex, card) != null
            }.map { it.id }.toSet()
        } else {
            emptySet()
        }
    }

    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val cardLayouts = remember { mutableStateMapOf<String, CardLayoutSnapshot>() }
    var tableSlotCenterInRoot by remember { mutableStateOf<Offset?>(null) }
    var trickSlotWidthPx by remember { mutableFloatStateOf(0f) }
    var trickSlotHeightPx by remember { mutableFloatStateOf(0f) }

    val audioEventTracker = remember { GameAudioEventTracker() }

    LaunchedEffect(displayState, mySeatIndex) {
        val effects = audioEventTracker.onStateChanged(displayState, mySeatIndex)
        effects.forEach { effect ->
            latestOnPlaySfx(effect)
            if (effect == GameSoundEffect.TRICK_WIN || effect == GameSoundEffect.MATCH_WIN) {
                HapticFeedbackHelper.triggerTrickWinHaptic(context)
            }
        }
    }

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
            val gs = latestRawGameState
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

    LaunchedEffect(displayState.currentTrick, justLandedCardId) {
        val landed = justLandedCardId ?: return@LaunchedEffect
        if (displayState.currentTrick.none { it.card.id == landed }) {
            delay(250L)
            if (justLandedCardId == landed) {
                justLandedCardId = null
            }
        }
    }

    val attemptPlayCard: (PlayingCard, Offset, Float) -> Boolean = { card, _, initialRotation ->
        if (latestFlyingCard != null ||
            latestIsActionLoading ||
            latestIsDealing ||
            isRevealLocked ||
            isTrickHoldOrCollecting
        ) {
            false
        } else {
            val current = latestRawGameState
            val validationError = CourtPieceEngine.validateCardPlay(current, mySeatIndex, card)
            if (validationError != null) {
                triggerIllegalMoveFeedback(card.id)
                false
            } else {
                val snapshot = cardLayouts[card.id]
                val targetCenter = tableSlotCenterInRoot
                if (snapshot != null && targetCenter != null && trickSlotWidthPx > 0f && trickSlotHeightPx > 0f) {
                    val selectedLiftPx = if (selectedCardId == card.id) {
                        with(density) { (-15).dp.toPx() }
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
            .widthIn(max = 1280.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .onGloballyPositioned { coords ->
                rootOriginInRoot = coords.positionInRoot()
            }
    ) {
        val handTrayHeight = (maxHeight * 0.285f).coerceIn(92.dp, 124.dp)

        // Full-Width Arena: Compact Top HUD + 3D Palace Oval Table & Trump Deck + Smooth Curved Hand Fan
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MinimalTableTopBar(
                gameState = displayState,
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

            AnimatedVisibility(
                visible = !isOfflineMode && !isOnline,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StatusReconnecting.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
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

            // Hero Central 3D Oval Table + Felt-Seated Trump Deck
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                PlayableTableArena(
                    gameState = displayState,
                    mySeatIndex = mySeatIndex,
                    connectionStates = connectionStates,
                    isBotThinking = isBotThinking && !isTrickHoldOrCollecting,
                    canRevealTrumpNow = canRevealTrumpNow,
                    isRevealLocked = isRevealLocked,
                    isTrickTransitionLocked = isTrickHoldOrCollecting,
                    isDisqualifiedPickerReveal = isDisqualifiedPickerReveal,
                    disqualificationRevealFinished = disqualificationRevealFinished,
                    isActionLoading = isActionLoading || isRevealLocked || isTrickHoldOrCollecting || flyingCard != null,
                    onRevealTrump = onRevealTrump,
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

                if (displayState.phase == GamePhase.NORMAL_AUCTION && !isDealingTransition) {
                    AuctionFloatingBar(
                        gameState = displayState,
                        isMyTurn = isMyTurn,
                        isActionLoading = isActionLoading,
                        onSubmitBid = onSubmitBid,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 12.dp)
                    )
                } else if (displayState.phase == GamePhase.TRUMP_PICKER_SELECTION && !isDealingTransition) {
                    TrumpPickerSelectionOverlay(
                        gameState = displayState,
                        mySeatIndex = mySeatIndex,
                        isActionLoading = isActionLoading,
                        onPickCandidate = onPickTrumpFromThree,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 12.dp)
                    )
                } else if (displayState.phase == GamePhase.NARESH_COURT_DECISION && !isDealingTransition) {
                    if (displayState.jokerHolderSeatIndex == mySeatIndex) {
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
                            color = EmeraldCardSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.7f)),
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

            if (isObserver && displayState.phase == GamePhase.TRICK_PLAYING) {
                val chooserName = displayState.seats
                    .firstOrNull { it.seatIndex == displayState.bidderSeatIndex }
                    ?.displayName
                    ?.ifBlank { CourtPieceEngine.seatCode(displayState.bidderSeatIndex, displayState.playerCount) }
                    ?: CourtPieceEngine.seatCode(displayState.bidderSeatIndex, displayState.playerCount)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldCardSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.7f)),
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

            // Bottom Curved Card Fan (Illegal cards smoothly dimmed in grey)
            PlayableBottomHandTray(
                myCards = myCards,
                selectedCardId = selectedCardId,
                illegalCardIds = illegalCardIds,
                hiddenFlyingCardId = flyingCard?.card?.id,
                shakeCardId = shakeCardId,
                shakePulse = shakePulse,
                onSelectCard = { cardId ->
                    HapticFeedbackHelper.triggerCardTapHaptic(context)
                    latestOnPlaySfx(GameSoundEffect.CARD_SELECT)
                    onSelectCard(cardId)
                },
                onEnsureSelected = { cardId ->
                    if (selectedCardId != cardId) {
                        HapticFeedbackHelper.triggerCardTapHaptic(context)
                        latestOnPlaySfx(GameSoundEffect.CARD_SELECT)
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

        // Smooth Arc Flying Card Overlay from Hand to Center Trick Slot
        val activeFlight = flyingCard
        if (activeFlight != null) {
            val t = flightProgress.value
            val currentCenterInRoot = androidx.compose.ui.geometry.lerp(
                activeFlight.startCenterInRoot,
                activeFlight.targetCenterInRoot,
                t
            )
            val arcLiftPx = -sin(t * PI).toFloat() * with(density) { 18.dp.toPx() }
            val topLeftInOverlay = currentCenterInRoot - rootOriginInRoot + Offset(
                x = -activeFlight.startWidthPx / 2f,
                y = -(with(density) { activeFlight.startHeightDp.toPx() }) / 2f + arcLiftPx
            )
            val targetScale = (activeFlight.targetWidthPx / activeFlight.startWidthPx).coerceIn(0.55f, 1.15f)
            val currentScale = lerp(1f, targetScale, t)
            val currentRotation = lerp(activeFlight.initialRotation, 0f, t)

            PlayingCardFront(
                card = activeFlight.card,
                width = activeFlight.startWidthDp,
                height = activeFlight.startHeightDp,
                selected = false,
                extraScale = currentScale,
                fanRotation = currentRotation,
                modifier = Modifier
                    .graphicsLayer {
                        translationX = topLeftInOverlay.x
                        translationY = topLeftInOverlay.y
                    }
                    .zIndex(20f)
            )
        }
    }

    // Modal overlays scoped strictly to their authorized player & phase
    if (displayState.phase == GamePhase.TRUMP_SELECTION && isMyTurn && !isDealingTransition) {
        TrumpSelectionModal(
            gameState = displayState,
            mySeatIndex = mySeatIndex,
            isActionLoading = isActionLoading,
            onSelectTrump = onSelectTrump,
            onSelectTrumpPicker = onSelectTrumpPicker
        )
    }

    if (displayState.phase == GamePhase.MID_HAND_BIDDING &&
        displayState.bidderSeatIndex == mySeatIndex &&
        !isDealingTransition
    ) {
        MidHandBidModal(
            gameState = displayState,
            isActionLoading = isActionLoading,
            onSubmitMidHandBid = onSubmitMidHandBid
        )
    }

    if ((displayState.phase == GamePhase.HAND_FINISHED || displayState.phase == GamePhase.MATCH_OVER) &&
        (!isDisqualifiedPickerReveal || disqualificationRevealFinished)
    ) {
        HandFinishedModal(
            gameState = displayState,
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
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = EmeraldDeep.copy(alpha = 0.92f),
                border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.7f)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("table_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Return",
                        tint = GoldChampagne,
                        modifier = Modifier.size(20.dp)
                    )
                }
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
            TricksHudChip(
                teamATricks = gameState.teamATricks,
                teamBTricks = gameState.teamBTricks
            )

            ContractCompactLabel(
                gameState = gameState,
                modifier = Modifier.widthIn(max = 114.dp)
            )

            trailingControlSlot?.invoke()
            voiceHudSlot?.invoke()

            if (onOpenAudioSettings != null) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldDeep.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onOpenAudioSettings,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("audio_settings_button")
                    ) {
                        Icon(
                            imageVector = if (isAudioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Music and sound settings",
                            tint = if (isAudioMuted) MutedSage else GoldChampagne,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = EmeraldDeep.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onOpenScoreboard,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("scoreboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Open Scoreboard",
                        tint = GoldChampagne,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = EmeraldDeep.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onOpenRulebook,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("rulebook_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoStories,
                        contentDescription = "Open Court Piece Rules",
                        tint = GoldChampagne,
                        modifier = Modifier.size(19.dp)
                    )
                }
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
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldDeep.copy(alpha = 0.92f),
        border = BorderStroke(1.1.dp, GoldRoyal.copy(alpha = 0.6f)),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("dual_scoreboard_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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
                fontWeight = FontWeight.SemiBold,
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
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldDeep.copy(alpha = 0.90f),
        border = BorderStroke(0.9.dp, GoldRoyal.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GoldChampagne,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TricksHudChip(
    teamATricks: Int,
    teamBTricks: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = EmeraldDeep.copy(alpha = 0.90f),
        border = BorderStroke(0.9.dp, GoldRoyal.copy(alpha = 0.55f)),
        modifier = modifier.testTag("hud_tricks_chip")
    ) {
        Text(
            text = "Tricks A $teamATricks : $teamBTricks B",
            style = MaterialTheme.typography.labelSmall,
            color = CreamText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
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
    GameplaySystemUiEffect(active = true)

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
        contentWindowInsets = WindowInsets.displayCutout
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            PalaceCardRoomBackground(dimmedForMenus = false)

            Box(
                modifier = Modifier
                    .fillMaxSize()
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
            .widthIn(max = 1280.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        val handTrayHeight = (maxHeight * 0.285f).coerceIn(92.dp, 124.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MinimalTableTopBar(
                gameState = sampleState,
                tableTag = "SANDBOX",
                isOfflineMode = true,
                isOnline = true,
                trailingControlSlot = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ShowcasePlayerTogglePill(
                            playerCount = room.playerCount,
                            onSelectCount = onSwitchShowcasePlayerCount
                        )
                        ShowcaseTopControls(
                            trumpRevealed = room.trumpRevealed,
                            hasTrickCards = room.currentTrick.isNotEmpty(),
                            hasCards = myCards.isNotEmpty(),
                            onNextTurn = onNextShowcaseTurn,
                            onToggleTrump = onToggleShowcaseTrump,
                            onClearTrick = onClearTrick,
                            onReset = onResetShowcase
                        )
                    }
                },
                onBack = onBackToLobby,
                onOpenScoreboard = onOpenScoreboard,
                onOpenRulebook = onOpenRulebookInfo
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                PlayableTableArena(
                    gameState = sampleState,
                    mySeatIndex = 0,
                    connectionStates = room.connectionStates,
                    isBotThinking = false,
                    canRevealTrumpNow = !room.trumpRevealed,
                    onRevealTrump = onToggleShowcaseTrump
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
    }
}

@Composable
private fun ShowcaseTopControls(
    trumpRevealed: Boolean,
    hasTrickCards: Boolean,
    hasCards: Boolean,
    onNextTurn: () -> Unit,
    onToggleTrump: () -> Unit,
    onClearTrick: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = EmeraldDeep.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
            modifier = Modifier.size(48.dp)
        ) {
            IconButton(
                onClick = onNextTurn,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("showcase_next_turn_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                    contentDescription = "Next Turn",
                    tint = GoldChampagne,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = EmeraldDeep.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
            modifier = Modifier.size(48.dp)
        ) {
            IconButton(
                onClick = onToggleTrump,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("showcase_reveal_trump_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = if (trumpRevealed) "Hide Trump" else "Show Trump",
                    tint = if (trumpRevealed) StatusOnline else GoldChampagne,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (hasTrickCards) {
            Surface(
                shape = CircleShape,
                color = EmeraldDeep.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onClearTrick,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("clear_trick_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CleaningServices,
                        contentDescription = "Clear Trick",
                        tint = GoldChampagne,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (!hasCards) {
            Surface(
                shape = CircleShape,
                color = GoldRoyal,
                border = BorderStroke(1.dp, GoldChampagne),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onReset,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("reset_showcase_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reset Showcase",
                        tint = EmeraldAbyss,
                        modifier = Modifier.size(18.dp)
                    )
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
            .background(EmeraldDeep.copy(alpha = 0.90f))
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
