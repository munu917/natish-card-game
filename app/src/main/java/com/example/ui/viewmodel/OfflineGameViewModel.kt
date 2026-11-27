package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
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
    humanDisplayName: String = "You"
) : ViewModel() {

    companion object {
        const val HUMAN_UID = "local_human"
        const val HUMAN_SEAT_INDEX = 0
        private const val BOT_THINK_DELAY_MS = 650L
    }

    private val _gameState = MutableStateFlow(
        createInitialMatch(
            playerCount = if (initialPlayerCount == 6) 6 else 4,
            humanName = humanDisplayName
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
    private val playerName = humanDisplayName.ifBlank { "You" }

    init {
        scheduleBotTurnIfNeeded()
    }

    fun startNewMatch(playerCount: Int = _gameState.value.playerCount) {
        botLoopJob?.cancel()
        _selectedCardId.value = null
        _statusBanner.value = null
        _gameState.value = createInitialMatch(
            playerCount = if (playerCount == 6) 6 else 4,
            humanName = playerName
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
        val current = _gameState.value
        when (val res = CourtPieceEngine.revealTrump(current, HUMAN_SEAT_INDEX)) {
            is EngineResult.InvalidMove -> _statusBanner.value = res.message
            is EngineResult.Success -> {
                _gameState.value = res.state
                _statusBanner.value = res.state.statusMessage
            }
        }
    }

    fun playCard(card: PlayingCard) {
        val current = _gameState.value
        when (val res = CourtPieceEngine.playCard(current, HUMAN_SEAT_INDEX, card.id)) {
            is EngineResult.InvalidMove -> {
                _statusBanner.value = res.message
            }
            is EngineResult.Success -> {
                _selectedCardId.value = null
                _gameState.value = res.state
                scheduleBotTurnIfNeeded()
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

    private fun scheduleBotTurnIfNeeded() {
        botLoopJob?.cancel()
        botLoopJob = viewModelScope.launch {
            while (true) {
                val state = _gameState.value
                val isInteractivePhase = state.phase != GamePhase.HAND_FINISHED &&
                    state.phase != GamePhase.MATCH_OVER
                if (!isInteractivePhase || state.currentTurnSeatIndex == HUMAN_SEAT_INDEX) {
                    _isBotThinking.value = false
                    break
                }

                _isBotThinking.value = true
                delay(BOT_THINK_DELAY_MS)

                val latest = _gameState.value
                if (latest.phase == GamePhase.HAND_FINISHED ||
                    latest.phase == GamePhase.MATCH_OVER ||
                    latest.currentTurnSeatIndex == HUMAN_SEAT_INDEX
                ) {
                    _isBotThinking.value = false
                    break
                }

                val botSeat = latest.currentTurnSeatIndex
                val action = CourtPieceBotAi.decideNextAction(latest, botSeat)
                val result = when (action) {
                    is BotAction.Bid -> CourtPieceEngine.submitAuctionBid(latest, botSeat, action.level)
                    is BotAction.SelectTrump -> CourtPieceEngine.selectNormalTrump(latest, botSeat, action.option)
                    is BotAction.DecideNareshCourt -> CourtPieceEngine.decideNareshCourt(latest, botSeat, action.declare)
                    is BotAction.RevealTrump -> CourtPieceEngine.revealTrump(latest, botSeat)
                    is BotAction.PlayCard -> CourtPieceEngine.playCard(latest, botSeat, action.cardId)
                    is BotAction.MidHandBid -> CourtPieceEngine.submitMidHandBid(latest, botSeat, action.raised)
                }

                if (result is EngineResult.Success) {
                    _gameState.value = result.state
                    if (action is BotAction.RevealTrump) {
                        _statusBanner.value = result.state.statusMessage
                    }
                } else {
                    _isBotThinking.value = false
                    break
                }
            }
        }
    }

    private fun createInitialMatch(playerCount: Int, humanName: String): CourtPieceGameState {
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
                    avatarIndex = 0,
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
                    ready = true
                )
            }
        }
        return CourtPieceEngine.startNewMatch(seats = seats, initialDealerSeatIndex = 0)
    }
}
