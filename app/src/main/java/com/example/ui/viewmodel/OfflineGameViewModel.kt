package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.game.AdaptiveAiProfile
import com.example.game.AdaptiveAiStore
import com.example.game.AiDifficulty
import com.example.game.BidLevel
import com.example.game.BotAction
import com.example.game.CourtPieceBotAi
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.EngineResult
import com.example.game.GamePhase
import com.example.game.TrumpOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OfflineGameViewModel(
    initialPlayerCount: Int = 4,
    humanDisplayName: String = "You",
    humanAvatarIndex: Int = 0,
    private val botThinkDelayMs: Long = BOT_THINK_DELAY_MS,
    private val revealDurationMs: Long = TRUMP_PICKER_REVEAL_DURATION_MS,
    private val trickCompleteDelayMs: Long = TRICK_COMPLETE_HOLD_MS,
    initialState: CourtPieceGameState? = null,
    private val adaptiveAiStore: AdaptiveAiStore? = null,
    initialDifficulty: AiDifficulty = AiDifficulty.BALANCED
) : ViewModel() {

    companion object {
        const val HUMAN_UID = "local_human"
        const val HUMAN_SEAT_INDEX = 0
        private const val BOT_THINK_DELAY_MS = 650L
        const val TRUMP_PICKER_REVEAL_DURATION_MS = 3_000L
        const val TRICK_COMPLETE_HOLD_MS = 1_440L
    }

    private val humanAvatar = humanAvatarIndex.coerceIn(0, 11)

    private val _aiDifficulty = MutableStateFlow(initialDifficulty)
    val aiDifficulty: StateFlow<AiDifficulty> = _aiDifficulty.asStateFlow()

    private val _adaptiveProfile = MutableStateFlow(AdaptiveAiProfile())
    val adaptiveProfile: StateFlow<AdaptiveAiProfile> = _adaptiveProfile.asStateFlow()

    private val _gameState = MutableStateFlow(
        initialState ?: createInitialMatch(
            playerCount = if (initialPlayerCount == 6) 6 else 4,
            humanName = humanDisplayName,
            humanAvatarIndex = humanAvatar
        )
    )
    val gameState: StateFlow<CourtPieceGameState> = _gameState.asStateFlow()

    private val _selectedCardId = MutableStateFlow<String?>(null)
    val selectedCardId: StateFlow<String?> = _selectedCardId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBotThinking = MutableStateFlow(false)
    val isBotThinking: StateFlow<Boolean> = _isBotThinking.asStateFlow()

    private var botLoopJob: Job? = null
    @Volatile
    private var isTrickTransitionHoldActive: Boolean = false
    private val playerName = humanDisplayName.ifBlank { "You" }

    // Public-only match telemetry for adaptive learning (reset every match)
    private var matchRecordedForHandKey: String = ""
    private var humanLeadCount: Int = 0
    private var humanAceLeadCount: Int = 0
    private var humanRevealedTrumpEarly: Boolean? = null
    private var humanBidHigh: Boolean? = null
    private var humanBidSucceeded: Boolean? = null

    init {
        adaptiveAiStore?.let { store ->
            viewModelScope.launch {
                store.difficultyFlow.collect { _aiDifficulty.value = it }
            }
            viewModelScope.launch {
                store.profileFlow.collect { _adaptiveProfile.value = it }
            }
        }
        scheduleBotTurnIfNeeded()
    }

    fun setAiDifficulty(difficulty: AiDifficulty) {
        _aiDifficulty.value = difficulty
        adaptiveAiStore?.let { store ->
            viewModelScope.launch { store.setDifficulty(difficulty) }
        }
    }

    private fun resetPublicTelemetry() {
        matchRecordedForHandKey = ""
        humanLeadCount = 0
        humanAceLeadCount = 0
        humanRevealedTrumpEarly = null
        humanBidHigh = null
        humanBidSucceeded = null
    }

    private fun observePublicPlay(before: CourtPieceGameState, after: CourtPieceGameState) {
        if (before.currentTrick.isEmpty() && after.currentTrick.size == 1) {
            val lead = after.currentTrick.first()
            if (lead.seatIndex == HUMAN_SEAT_INDEX) {
                humanLeadCount++
                if (!lead.card.joker && lead.card.rank == "A") {
                    humanAceLeadCount++
                }
            }
        }
        if (!before.trumpRevealed && after.trumpRevealed && after.currentTurnSeatIndex == HUMAN_SEAT_INDEX) {
            humanRevealedTrumpEarly = after.totalTricksPlayed < 3
        }
        if (after.phase == GamePhase.HAND_FINISHED || after.phase == GamePhase.MATCH_OVER) {
            val summary = after.lastHandSummary
            if (summary != null && after.bidderSeatIndex == HUMAN_SEAT_INDEX) {
                val bidVal = after.finalBid?.value ?: 0
                humanBidHigh = bidVal >= 7
                humanBidSucceeded = summary.outcome == com.example.game.HandOutcome.BID_SUCCEEDED
            }
        }
        if (after.phase == GamePhase.MATCH_OVER) {
            val key = "${after.handNumber}_${after.winningTeam}_${after.normalPenaltyA}_${after.normalPenaltyB}"
            if (key != matchRecordedForHandKey) {
                matchRecordedForHandKey = key
                val humanWon = after.winningTeam == 0
                val aceRatio = if (humanLeadCount > 0) humanAceLeadCount.toDouble() / humanLeadCount else null
                val updated = _adaptiveProfile.value.recordCompletedMatch(
                    humanWon = humanWon,
                    humanLedAceRatio = aceRatio,
                    humanRevealedTrumpEarly = humanRevealedTrumpEarly,
                    humanBidHigh = humanBidHigh,
                    humanBidSucceeded = humanBidSucceeded
                )
                _adaptiveProfile.value = updated
                adaptiveAiStore?.let { store ->
                    viewModelScope.launch { store.saveProfile(updated) }
                }
            }
        }
    }

    fun startNewMatch(playerCount: Int = _gameState.value.playerCount) {
        botLoopJob?.cancel()
        isTrickTransitionHoldActive = false
        _selectedCardId.value = null
        _statusBanner.value = null
        resetPublicTelemetry()
        _gameState.value = createInitialMatch(
            playerCount = if (playerCount == 6) 6 else 4,
            humanName = playerName,
            humanAvatarIndex = humanAvatar
        )
        scheduleBotTurnIfNeeded()
    }

    fun selectCard(cardId: String) {
        _selectedCardId.value = if (_selectedCardId.value == cardId) null else cardId
    }

    fun submitBid(bid: BidLevel?) {
        val current = _gameState.value
        when (val res = CourtPieceEngine.submitAuctionBid(current, HUMAN_SEAT_INDEX, bid)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun selectTrump(option: TrumpOption) {
        val current = _gameState.value
        when (val res = CourtPieceEngine.selectNormalTrump(current, HUMAN_SEAT_INDEX, option)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun selectTrumpPickerMode() {
        val current = _gameState.value
        when (val res = CourtPieceEngine.startTrumpPickerSelection(current, HUMAN_SEAT_INDEX)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun pickTrumpFromThreeCards(candidateIndex: Int) {
        val current = _gameState.value
        when (val res = CourtPieceEngine.pickTrumpFromThreeCards(current, HUMAN_SEAT_INDEX, candidateIndex)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun decideNareshCourt(declare: Boolean) {
        val current = _gameState.value
        when (val res = CourtPieceEngine.decideNareshCourt(current, HUMAN_SEAT_INDEX, declare)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun revealTrump() {
        if (isTrickTransitionHoldActive) return
        val current = _gameState.value
        when (val res = CourtPieceEngine.revealTrump(current, HUMAN_SEAT_INDEX)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                observePublicPlay(current, res.state)
                _statusBanner.value = res.state.statusMessage
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun playCard(card: PlayingCard) {
        if (isTrickTransitionHoldActive) return
        val current = _gameState.value
        when (val res = CourtPieceEngine.playCard(current, HUMAN_SEAT_INDEX, card.id)) {
            is EngineResult.InvalidMove -> {
                _statusBanner.value = res.message
            }
            is EngineResult.Success -> {
                _selectedCardId.value = null
                val trickCompletedAndContinues =
                    res.state.totalTricksPlayed > current.totalTricksPlayed &&
                        res.state.phase != GamePhase.HAND_FINISHED &&
                        res.state.phase != GamePhase.MATCH_OVER
                _gameState.value = res.state
                observePublicPlay(current, res.state)
                scheduleBotTurnIfNeeded(afterTrickCompletion = trickCompletedAndContinues)
            }
        }
    }

    fun submitMidHandBid(raisedBid: BidLevel?) {
        val current = _gameState.value
        when (val res = CourtPieceEngine.submitMidHandBid(current, HUMAN_SEAT_INDEX, raisedBid)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun startNextHand() {
        botLoopJob?.cancel()
        isTrickTransitionHoldActive = false
        val current = _gameState.value
        when (val res = CourtPieceEngine.startNextHand(current)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _selectedCardId.value = null
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun scheduleBotTurnIfNeeded(afterTrickCompletion: Boolean = false) {
        botLoopJob?.cancel()
        botLoopJob = viewModelScope.launch {
            try {
                if (afterTrickCompletion && trickCompleteDelayMs > 0L) {
                    isTrickTransitionHoldActive = true
                    _isBotThinking.value = false
                    delay(trickCompleteDelayMs)
                    isTrickTransitionHoldActive = false
                }
                while (true) {
                    val state = _gameState.value
                    if (state.phase == GamePhase.TRUMP_PICKER_REVEAL) {
                        _isBotThinking.value = true
                        delay(revealDurationMs)
                        val latestReveal = _gameState.value
                        if (latestReveal.phase != GamePhase.TRUMP_PICKER_REVEAL) continue
                        when (val completeRes = CourtPieceEngine.completeTrumpPickerReveal(latestReveal)) {
                            is EngineResult.Success -> {
                                _gameState.value = completeRes.state
                            }
                            is EngineResult.InvalidMove -> {
                                _statusBanner.value = completeRes.message
                                _isBotThinking.value = false
                                break
                            }
                        }
                        continue
                    }

                    val isInteractivePhase = state.phase != GamePhase.HAND_FINISHED &&
                        state.phase != GamePhase.MATCH_OVER &&
                        state.phase != GamePhase.TRUMP_REVEAL_CHECK
                    if (!isInteractivePhase || state.currentTurnSeatIndex == HUMAN_SEAT_INDEX) {
                        _isBotThinking.value = false
                        break
                    }

                    _isBotThinking.value = true
                    delay(botThinkDelayMs)

                    val latest = _gameState.value
                    if (latest.phase == GamePhase.TRUMP_PICKER_REVEAL) {
                        continue
                    }
                    if (latest.phase == GamePhase.HAND_FINISHED ||
                        latest.phase == GamePhase.MATCH_OVER ||
                        latest.phase == GamePhase.TRUMP_REVEAL_CHECK ||
                        latest.currentTurnSeatIndex == HUMAN_SEAT_INDEX
                    ) {
                        _isBotThinking.value = false
                        break
                    }

                    val botSeat = latest.currentTurnSeatIndex
                    val action = CourtPieceBotAi.decideNextAction(
                        state = latest,
                        seatIndex = botSeat,
                        difficulty = _aiDifficulty.value,
                        profile = _adaptiveProfile.value
                    )
                    val result = when (action) {
                        is BotAction.Bid -> CourtPieceEngine.submitAuctionBid(latest, botSeat, action.level)
                        is BotAction.SelectTrump -> CourtPieceEngine.selectNormalTrump(latest, botSeat, action.option)
                        is BotAction.SelectTrumpPicker -> CourtPieceEngine.startTrumpPickerSelection(latest, botSeat)
                        is BotAction.PickTrumpFromThree -> CourtPieceEngine.pickTrumpFromThreeCards(latest, botSeat, action.candidateIndex)
                        is BotAction.DecideNareshCourt -> CourtPieceEngine.decideNareshCourt(latest, botSeat, action.declare)
                        is BotAction.RevealTrump -> CourtPieceEngine.revealTrump(latest, botSeat)
                        is BotAction.PlayCard -> CourtPieceEngine.playCard(latest, botSeat, action.cardId)
                        is BotAction.MidHandBid -> CourtPieceEngine.submitMidHandBid(latest, botSeat, action.raised)
                    }

                    if (result is EngineResult.Success) {
                        val trickCompletedAndContinues =
                            result.state.totalTricksPlayed > latest.totalTricksPlayed &&
                                result.state.phase != GamePhase.HAND_FINISHED &&
                                result.state.phase != GamePhase.MATCH_OVER
                        _gameState.value = result.state
                        observePublicPlay(latest, result.state)
                        if (action is BotAction.RevealTrump) {
                            _statusBanner.value = result.state.statusMessage
                        }
                        if (trickCompletedAndContinues && trickCompleteDelayMs > 0L) {
                            isTrickTransitionHoldActive = true
                            _isBotThinking.value = false
                            delay(trickCompleteDelayMs)
                            isTrickTransitionHoldActive = false
                        }
                    } else {
                        _isBotThinking.value = false
                        break
                    }
                }
            } finally {
                isTrickTransitionHoldActive = false
            }
        }
    }

    private fun createInitialMatch(
        playerCount: Int,
        humanName: String,
        humanAvatarIndex: Int = 0
    ): CourtPieceGameState {
        val botProfiles = listOf(
            "Zoya" to 3,
            "Kabir" to 1,
            "Meera" to 5,
            "Rohan" to 4,
            "Nisha" to 7
        )
        val seats = (0 until playerCount).map { idx ->
            if (idx == HUMAN_SEAT_INDEX) {
                RoomSeat(
                    uid = HUMAN_UID,
                    displayName = humanName,
                    avatarIndex = humanAvatarIndex.coerceIn(0, 11),
                    seatIndex = idx,
                    teamIndex = idx % 2,
                    ready = true
                )
            } else {
                val (botName, avatar) = botProfiles[idx - 1]
                RoomSeat(
                    uid = "bot_$idx",
                    displayName = "$botName (${CourtPieceEngine.seatCode(idx, playerCount)})",
                    avatarIndex = avatar,
                    seatIndex = idx,
                    teamIndex = idx % 2,
                    ready = true,
                    isBot = true,
                    aiDifficulty = _aiDifficulty.value.label
                )
            }
        }
        return CourtPieceEngine.startNewMatch(seats = seats, initialDealerSeatIndex = 0)
    }
}
