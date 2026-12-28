package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CardSuit
import com.example.data.model.GameRoom
import com.example.data.model.PlayerHand
import com.example.data.model.PlayingCard
import com.example.data.model.TrumpSecret
import com.example.data.model.UiState
import com.example.data.model.VoiceFrame
import com.example.data.model.VoiceStream
import com.example.data.network.NetworkMonitor
import com.example.data.repository.CourtPieceRepository
import com.example.game.BidLevel
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.HandOutcome
import com.example.game.HandSummary
import com.example.game.TrumpOption
import com.example.voice.RoomVoiceEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RoomViewModel(
    private val repository: CourtPieceRepository,
    networkMonitor: NetworkMonitor,
    private val voiceEngine: RoomVoiceEngine,
    val currentUserId: String,
    val roomId: String
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.observeConnectivity()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = networkMonitor.isCurrentlyConnected()
        )

    val roomState: StateFlow<UiState<GameRoom?>> = repository.observeRoom(roomId)
        .map<GameRoom?, UiState<GameRoom?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to sync room state"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val privateHandState: StateFlow<UiState<PlayerHand?>> =
        repository.observePrivateHand(roomId, currentUserId)
            .map<PlayerHand?, UiState<PlayerHand?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "Failed to sync private hand"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val trumpSecretState: StateFlow<TrumpSecret?> =
        repository.observeTrumpSecret(roomId, currentUserId)
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val gameState: StateFlow<CourtPieceGameState?> = combine(
        roomState,
        privateHandState,
        trumpSecretState
    ) { roomUi, handUi, secret ->
        val room = (roomUi as? UiState.Success)?.data ?: return@combine null
        if (room.status == "WAITING" || room.phase == "LOBBY") return@combine null
        val myHand = (handUi as? UiState.Success)?.data
        val mySeat = room.seats.firstOrNull { it.uid == currentUserId }
        val mySeatIndex = mySeat?.seatIndex ?: 0

        val handsMap = room.seats.associate { seat ->
            if (seat.uid == currentUserId && myHand != null) {
                seat.seatIndex to myHand.cards
            } else {
                seat.seatIndex to List(seat.handCount) { idx ->
                    PlayingCard(id = "HIDDEN_${seat.seatIndex}_$idx", suit = CardSuit.NONE.name, rank = "0", joker = false)
                }
            }
        }

        val resolvedHiddenTrump = if (room.trumpRevealed) {
            TrumpOption.fromRaw(room.trumpSuit)
        } else if (room.bidderUid == currentUserId && secret != null) {
            TrumpOption.fromRaw(secret.trumpOption)
        } else {
            TrumpOption.fromRaw(room.trumpSuit)
        }

        val resolvedPhase = when (room.phase) {
            "DEAL_REMAINING_3" -> GamePhase.TRUMP_SELECTION
            "REDEAL_NEEDED" -> GamePhase.NORMAL_AUCTION
            "NARESH_COURT_RESTORE",
            "TRICK_8_PICKER_AUTO_REVEAL" -> GamePhase.TRICK_PLAYING
            else -> GamePhase.fromRaw(room.phase)
        }

        val isPickerOwner = room.usedTrumpPicker && room.bidderUid == currentUserId
        val pickerCandidatesForMe = if (isPickerOwner && resolvedPhase == GamePhase.TRUMP_PICKER_SELECTION && secret != null) {
            secret.pickerCandidates
        } else {
            emptyList()
        }
        val pickedCardForMe = if (isPickerOwner && !room.trumpRevealed && secret != null) {
            secret.pickedCard
        } else {
            null
        }

        val jokerFirstFiveSeat = if (myHand?.jokerInFirstFive == true) mySeatIndex else -1
        val jokerHolderSeat = if (
            myHand?.hasJoker == true ||
            (isPickerOwner && secret?.pickedCardIsJoker == true)
        ) {
            mySeatIndex
        } else {
            -1
        }

        val summary = if (room.lastHandOutcome.isNotBlank()) {
            HandSummary(
                handNumber = room.handNumber,
                outcome = HandOutcome.entries.firstOrNull { it.name == room.lastHandOutcome } ?: HandOutcome.NONE,
                isNareshCourt = room.nareshCourt,
                bidLabel = if (room.nareshCourt) "Naresh Court" else (BidLevel.fromRaw(room.finalBid)?.label ?: "-"),
                biddingTeam = if (room.bidderSeatIndex >= 0) room.bidderSeatIndex % 2 else 0,
                teamATricks = room.teamATricks,
                teamBTricks = room.teamBTricks,
                normalPenaltyDeltaA = 0,
                normalPenaltyDeltaB = 0,
                courtPenaltyDeltaA = 0,
                courtPenaltyDeltaB = 0,
                message = room.lastHandMessage
            )
        } else {
            null
        }

        CourtPieceGameState(
            playerCount = room.playerCount,
            seats = room.seats.sortedBy { it.seatIndex },
            handNumber = room.handNumber,
            redealCount = room.redealCount,
            phase = resolvedPhase,
            dealerSeatIndex = room.dealerSeatIndex,
            currentTurnSeatIndex = room.currentTurnSeatIndex,
            nextTrickLeaderSeatIndex = room.nextTrickLeaderSeatIndex,
            hands = handsMap,
            jokerInFirstFiveSeatIndex = jokerFirstFiveSeat,
            jokerHolderSeatIndex = jokerHolderSeat,
            passedAuctionSeats = room.passedAuctionSeats.toSet(),
            highestBid = BidLevel.fromRaw(room.highestBid),
            highestBidderSeatIndex = room.highestBidderSeatIndex.takeIf { it >= 0 },
            finalBid = BidLevel.fromRaw(room.finalBid),
            finalBidTarget = room.finalBidTarget,
            bidderSeatIndex = room.bidderSeatIndex,
            hiddenTrump = resolvedHiddenTrump,
            trumpRevealed = room.trumpRevealed,
            revealedThisTrickByCaller = room.revealedThisTrickByCaller,
            usedTrumpPicker = room.usedTrumpPicker,
            trumpPickerCandidates = pickerCandidatesForMe,
            pickedTrumpCard = pickedCardForMe,
            revealedPickerCard = room.revealedPickerCard,
            trumpPickerAutoPlayOnReturn = room.trumpPickerAutoPlayOnReturn,
            isNareshCourt = room.nareshCourt,
            currentTrick = room.currentTrick,
            lastCompletedTrick = room.lastCompletedTrick,
            completedTricks = if (room.completedTrickCards.isNotEmpty()) {
                listOf(room.completedTrickCards)
            } else {
                emptyList()
            },
            lastTrickWinnerSeatIndex = room.lastTrickWinnerSeatIndex.takeIf { it >= 0 },
            teamATricks = room.teamATricks,
            teamBTricks = room.teamBTricks,
            normalPenaltyA = room.normalPenaltyA,
            normalPenaltyB = room.normalPenaltyB,
            courtPenaltyA = room.courtPenaltyA,
            courtPenaltyB = room.courtPenaltyB,
            winningTeam = room.winningTeam.takeIf { it >= 0 },
            lastHandSummary = summary,
            isSingleHandMode = room.isSingleHandMode,
            personalTricksWon = room.personalTricksByUid.mapNotNull { (uidKey, count) ->
                room.seats.firstOrNull { it.uid == uidKey }?.seatIndex?.let { it to count }
            }.toMap(),
            highestPersonalBidBySeat = room.personalHighestBidByUid.mapNotNull { (uidKey, bidName) ->
                val seatIdx = room.seats.firstOrNull { it.uid == uidKey }?.seatIndex
                val bidLevel = BidLevel.fromRaw(bidName)
                if (seatIdx != null && bidLevel != null) seatIdx to bidLevel else null
            }.toMap(),
            midHandRaised = room.midHandRaised,
            disqualifierSeatIndex = room.seats.firstOrNull { it.uid == room.disqualifierUid }?.seatIndex ?: -1,
            statusMessage = room.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val voiceStreams: StateFlow<Map<String, VoiceStream>> =
        repository.observeVoiceStreams(roomId)
            .catch { emit(emptyMap()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

    private val _micEnabled = MutableStateFlow(false)
    val micEnabled: StateFlow<Boolean> = _micEnabled.asStateFlow()

    private val _speakerMuted = MutableStateFlow(false)
    val speakerMuted: StateFlow<Boolean> = _speakerMuted.asStateFlow()

    private val _mutedPeerUids = MutableStateFlow<Set<String>>(emptySet())
    val mutedPeerUids: StateFlow<Set<String>> = _mutedPeerUids.asStateFlow()

    private val _localSpeaking = MutableStateFlow(false)
    val localSpeaking: StateFlow<Boolean> = _localSpeaking.asStateFlow()

    private val _localAudioLevel = MutableStateFlow(0.0)
    val localAudioLevel: StateFlow<Double> = _localAudioLevel.asStateFlow()

    private val _isActionLoading = MutableStateFlow(false)
    val isActionLoading: StateFlow<Boolean> = _isActionLoading.asStateFlow()

    private val _selectedCardId = MutableStateFlow<String?>(null)
    val selectedCardId: StateFlow<String?> = _selectedCardId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _illegalMoveCardId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val illegalMoveCardId: SharedFlow<String> = _illegalMoveCardId.asSharedFlow()

    private val _didLeaveRoom = MutableStateFlow(false)
    val didLeaveRoom: StateFlow<Boolean> = _didLeaveRoom.asStateFlow()

    private data class OutgoingVoiceSnapshot(
        val seq: Long,
        val audioLevel: Double,
        val speaking: Boolean,
        val frames: List<VoiceFrame>
    )

    private val voiceLock = Any()
    private val rollingFrames = ArrayDeque<VoiceFrame>(3)
    private var latestOutgoing: OutgoingVoiceSnapshot = OutgoingVoiceSnapshot(0L, 0.0, false, emptyList())
    private val outgoingVoiceSignal = Channel<Unit>(Channel.CONFLATED)

    init {
        startPresenceLoop()
        startHostAutomationLoop()
        startFinalJokerWatchLoop()
        startTrumpRevealCheckLoop()
        startTrumpPickerAutomationLoop()
        startVoicePlaybackSyncLoop()
        startVoicePublisherLoop()
    }

    private fun startPresenceLoop() {
        viewModelScope.launch {
            isOnline.collectLatest { connected ->
                if (connected) {
                    while (isActive) {
                        val currentRoom = (roomState.value as? UiState.Success)?.data
                        if (currentRoom != null &&
                            currentUserId in currentRoom.memberUids &&
                            currentRoom.status != "FINISHED"
                        ) {
                            repository.sendHeartbeat(roomId, online = true)
                        }
                        delay(HEARTBEAT_INTERVAL_MS)
                    }
                }
            }
        }
    }

    private fun startHostAutomationLoop() {
        viewModelScope.launch {
            roomState.collectLatest { ui ->
                val room = (ui as? UiState.Success)?.data ?: return@collectLatest
                if (room.hostUid == currentUserId) {
                    when (room.phase) {
                        "DEAL_REMAINING_3" -> repository.hostDealRemainingThree(roomId)
                        "REDEAL_NEEDED" -> repository.hostRedealFirstFive(roomId)
                    }
                }
            }
        }
    }

    private fun startFinalJokerWatchLoop() {
        viewModelScope.launch {
            combine(roomState, privateHandState) { rUi, hUi ->
                (rUi as? UiState.Success)?.data to (hUi as? UiState.Success)?.data
            }.collectLatest { (room, hand) ->
                if (room != null &&
                    hand != null &&
                    !room.nareshCourt &&
                    !(room.usedTrumpPicker && !room.trumpRevealed && room.bidderUid == currentUserId) &&
                    room.phase == "TRICK_PLAYING" &&
                    room.currentTurnUid == currentUserId &&
                    room.currentTrick.isEmpty() &&
                    (room.teamATricks + room.teamBTricks) == 7 &&
                    hand.cards.size == 1 &&
                    hand.cards.first().joker
                ) {
                    repository.declareFinalJokerDisqualification(roomId)
                }
            }
        }
    }

    private fun startTrumpPickerAutomationLoop() {
        viewModelScope.launch {
            roomState.collectLatest { ui ->
                val room = (ui as? UiState.Success)?.data ?: return@collectLatest
                when (room.phase) {
                    "NARESH_COURT_RESTORE" -> {
                        val pickerUid = room.seats.firstOrNull { it.seatIndex == room.trumpRevealerSeatIndex }?.uid
                        if (pickerUid == currentUserId) {
                            repository.completeNareshCourtPickerRestore(roomId)
                        } else if (room.hostUid == currentUserId && pickerUid != null) {
                            if (room.connectionStates[pickerUid] != "ONLINE") {
                                repository.completeNareshCourtPickerRestore(roomId)
                            } else {
                                delay(1_200L)
                                val latest = (roomState.value as? UiState.Success)?.data
                                if (latest?.phase == "NARESH_COURT_RESTORE") {
                                    repository.completeNareshCourtPickerRestore(roomId)
                                }
                            }
                        }
                    }
                    "TRICK_8_PICKER_AUTO_REVEAL" -> {
                        if (room.bidderUid == currentUserId) {
                            delay(1_440L)
                            val latest = (roomState.value as? UiState.Success)?.data
                            if (latest?.phase == "TRICK_8_PICKER_AUTO_REVEAL") {
                                repository.triggerTrick8PickerAutoReveal(roomId)
                            }
                        } else if (room.hostUid == currentUserId) {
                            if (room.connectionStates[room.bidderUid] != "ONLINE") {
                                delay(1_440L)
                                val latest = (roomState.value as? UiState.Success)?.data
                                if (latest?.phase == "TRICK_8_PICKER_AUTO_REVEAL") {
                                    repository.triggerTrick8PickerAutoReveal(roomId)
                                }
                            } else {
                                delay(2_940L)
                                val latest = (roomState.value as? UiState.Success)?.data
                                if (latest?.phase == "TRICK_8_PICKER_AUTO_REVEAL") {
                                    repository.triggerTrick8PickerAutoReveal(roomId)
                                }
                            }
                        }
                    }
                    GamePhase.TRUMP_PICKER_REVEAL.name -> {
                        if (room.bidderUid == currentUserId) {
                            delay(TRUMP_PICKER_REVEAL_DELAY_MS)
                            repository.completeTrumpPickerReveal(roomId)
                        } else if (room.hostUid == currentUserId && room.trumpPickerAutoPlayOnReturn) {
                            delay(TRUMP_PICKER_REVEAL_DELAY_MS + 800L)
                            val latest = (roomState.value as? UiState.Success)?.data
                            if (latest?.phase == GamePhase.TRUMP_PICKER_REVEAL.name) {
                                repository.completeTrumpPickerReveal(roomId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startTrumpRevealCheckLoop() {
        viewModelScope.launch {
            combine(roomState, privateHandState) { rUi, hUi ->
                (rUi as? UiState.Success)?.data to (hUi as? UiState.Success)?.data
            }.collectLatest { (room, hand) ->
                if (room == null || room.phase != GamePhase.TRUMP_REVEAL_CHECK.name) {
                    return@collectLatest
                }
                val revealerTeam = room.trumpRevealerSeatIndex.let { idx ->
                    if (idx >= 0) idx % 2 else -1
                }
                val mySeat = room.seats.firstOrNull { it.uid == currentUserId }
                if (hand != null &&
                    mySeat != null &&
                    revealerTeam >= 0 &&
                    mySeat.teamIndex != revealerTeam &&
                    !room.trumpRevealChecks.containsKey(currentUserId)
                ) {
                    repository.submitTrumpRevealCheck(roomId)
                }

                if (room.hostUid == currentUserId && revealerTeam >= 0) {
                    val pendingOpponents = room.seats.filter { seat ->
                        seat.teamIndex != revealerTeam && !room.trumpRevealChecks.containsKey(seat.uid)
                    }
                    // Resolve offline opponents immediately from host dealerPool
                    pendingOpponents
                        .filter { room.connectionStates[it.uid] != "ONLINE" }
                        .forEach { opp ->
                            repository.submitTrumpRevealCheck(roomId, offlineTargetUid = opp.uid)
                        }

                    // Fallback timeout in case an online opponent stalls mid-network
                    if (pendingOpponents.any { room.connectionStates[it.uid] == "ONLINE" }) {
                        delay(1_800L)
                        val latestRoom = (roomState.value as? UiState.Success)?.data
                        if (latestRoom != null && latestRoom.phase == GamePhase.TRUMP_REVEAL_CHECK.name) {
                            latestRoom.seats
                                .filter { it.teamIndex != revealerTeam && !latestRoom.trumpRevealChecks.containsKey(it.uid) }
                                .forEach { stalledOpp ->
                                    repository.submitTrumpRevealCheck(roomId, offlineTargetUid = stalledOpp.uid)
                                }
                        }
                    }
                }
            }
        }
    }

    private fun startVoicePlaybackSyncLoop() {
        viewModelScope.launch {
            combine(roomState, voiceStreams) { rUi, streams ->
                (rUi as? UiState.Success)?.data to streams
            }.collect { (room, streams) ->
                if (room != null &&
                    currentUserId in room.memberUids &&
                    room.status != "FINISHED"
                ) {
                    voiceEngine.startPlaybackIfNeeded()
                    streams.forEach { (speakerUid, stream) ->
                        if (speakerUid != currentUserId) {
                            if (stream.micEnabled && stream.frames.isNotEmpty()) {
                                voiceEngine.enqueueRemoteFrames(speakerUid, stream.frames)
                            } else if (!stream.micEnabled) {
                                voiceEngine.clearSpeakerState(speakerUid)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startVoicePublisherLoop() {
        viewModelScope.launch {
            for (signal in outgoingVoiceSignal) {
                if (!_micEnabled.value) continue
                val snapshot = synchronized(voiceLock) { latestOutgoing }
                repository.publishVoiceState(
                    roomId = roomId,
                    micEnabled = true,
                    speaking = snapshot.speaking,
                    audioLevel = snapshot.audioLevel,
                    seq = snapshot.seq,
                    frames = snapshot.frames
                )
            }
        }
    }

    fun setMicEnabled(enabled: Boolean) {
        if (!enabled) {
            stopMicrophone(publishState = true)
            return
        }
        if (!voiceEngine.hasMicPermission()) {
            _micEnabled.value = false
            _statusBanner.value = "Microphone permission is required to talk."
            return
        }
        if (_micEnabled.value) return

        _micEnabled.value = true
        voiceEngine.startPlaybackIfNeeded()

        val initialSeq = synchronized(voiceLock) {
            rollingFrames.clear()
            latestOutgoing.seq
        }
        viewModelScope.launch {
            repository.publishVoiceState(
                roomId = roomId,
                micEnabled = true,
                speaking = false,
                audioLevel = 0.0,
                seq = initialSeq,
                frames = emptyList()
            )
        }

        voiceEngine.startCapture(
            onLevelUpdate = { speaking, audioLevel ->
                _localSpeaking.value = speaking
                _localAudioLevel.value = audioLevel
            },
            onPacketReady = { seq, base64Data, audioLevel, speaking ->
                synchronized(voiceLock) {
                    if (base64Data.isNotBlank()) {
                        while (rollingFrames.size >= 3) {
                            rollingFrames.removeFirst()
                        }
                        rollingFrames.addLast(VoiceFrame(seq = seq, data = base64Data))
                    }
                    latestOutgoing = OutgoingVoiceSnapshot(
                        seq = seq,
                        audioLevel = audioLevel,
                        speaking = speaking,
                        frames = if (speaking) rollingFrames.toList() else emptyList()
                    )
                }
                outgoingVoiceSignal.trySend(Unit)
            },
            onCaptureError = { errorMsg ->
                _micEnabled.value = false
                _localSpeaking.value = false
                _localAudioLevel.value = 0.0
                _statusBanner.value = errorMsg
                viewModelScope.launch {
                    val seq = synchronized(voiceLock) { latestOutgoing.seq }
                    repository.publishVoiceState(
                        roomId = roomId,
                        micEnabled = false,
                        speaking = false,
                        audioLevel = 0.0,
                        seq = seq,
                        frames = emptyList()
                    )
                }
            }
        )
    }

    fun stopMicrophone(publishState: Boolean = true) {
        val wasEnabled = _micEnabled.value
        _micEnabled.value = false
        _localSpeaking.value = false
        _localAudioLevel.value = 0.0
        voiceEngine.stopCapture()

        if (publishState && wasEnabled) {
            val seq = synchronized(voiceLock) {
                rollingFrames.clear()
                latestOutgoing.seq
            }
            viewModelScope.launch {
                repository.publishVoiceState(
                    roomId = roomId,
                    micEnabled = false,
                    speaking = false,
                    audioLevel = 0.0,
                    seq = seq,
                    frames = emptyList()
                )
            }
        }
    }

    fun toggleSpeakerMuted() {
        val next = !_speakerMuted.value
        _speakerMuted.value = next
        voiceEngine.setSpeakerMuted(next)
    }

    fun togglePeerMuted(peerUid: String) {
        if (peerUid == currentUserId) return
        val updated = _mutedPeerUids.value.toMutableSet().apply {
            if (!add(peerUid)) remove(peerUid)
        }.toSet()
        _mutedPeerUids.value = updated
        voiceEngine.setMutedPeers(updated)
    }

    fun onVoicePermissionDenied() {
        _micEnabled.value = false
        _statusBanner.value = "Allow microphone permission to talk with players at the table."
    }

    fun toggleReady() {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.toggleReady(roomId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update ready state." }
            _isActionLoading.value = false
        }
    }

    fun swapSeat(targetSeatIndex: Int) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.swapSeat(roomId, targetSeatIndex)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to switch seat." }
            _isActionLoading.value = false
        }
    }

    fun startOnlineMatch(roomCode: String) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.startMatch(roomId, roomCode)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to start match." }
            _isActionLoading.value = false
        }
    }

    fun submitBid(bid: BidLevel?) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.submitAuctionBid(roomId, bid)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Invalid bid." }
            _isActionLoading.value = false
        }
    }

    fun selectNormalTrump(option: TrumpOption) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.selectNormalTrump(roomId, option)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to select trump." }
            _isActionLoading.value = false
        }
    }

    fun selectTrumpPickerMode() {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.startTrumpPickerMode(roomId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to start Trump Picker." }
            _isActionLoading.value = false
        }
    }

    fun pickTrumpFromThreeCards(candidateIndex: Int) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.pickTrumpFromThreeCards(roomId, candidateIndex)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to pick trump card." }
            _isActionLoading.value = false
        }
    }

    fun decideNareshCourt(declare: Boolean) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.decideNareshCourt(roomId, declare)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to submit Naresh Court decision." }
            _isActionLoading.value = false
        }
    }

    fun revealTrump() {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.revealTrump(roomId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Cannot reveal trump right now." }
            _isActionLoading.value = false
        }
    }

    fun selectCard(cardId: String) {
        _selectedCardId.value = if (_selectedCardId.value == cardId) null else cardId
    }

    fun playCard(card: PlayingCard) {
        if (_isActionLoading.value) return
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.playCard(roomId, card)
                .onSuccess { _selectedCardId.value = null }
                .onFailure { _illegalMoveCardId.tryEmit(card.id) }
            _isActionLoading.value = false
        }
    }

    fun submitMidHandBid(raisedBid: BidLevel?) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.submitMidHandBid(roomId, raisedBid)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Invalid mid-hand bid." }
            _isActionLoading.value = false
        }
    }

    fun startNextHand() {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.hostStartNextHand(roomId, resetScoresForNewMatch = false)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Only the host can start the next hand." }
            _isActionLoading.value = false
        }
    }

    fun restartMatch() {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.hostStartNextHand(roomId, resetScoresForNewMatch = true)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Only the host can restart the match." }
            _isActionLoading.value = false
        }
    }

    fun leaveRoom() {
        stopMicrophone(publishState = false)
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.leaveRoom(roomId)
                .onSuccess { _didLeaveRoom.value = true }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to leave room." }
            _isActionLoading.value = false
        }
    }

    fun closeRoom() {
        stopMicrophone(publishState = false)
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.closeRoom(roomId)
                .onSuccess { _didLeaveRoom.value = true }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to close room." }
            _isActionLoading.value = false
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val HEARTBEAT_INTERVAL_MS = 18_000L
        const val TRUMP_PICKER_REVEAL_DELAY_MS = 3_000L
    }
}
