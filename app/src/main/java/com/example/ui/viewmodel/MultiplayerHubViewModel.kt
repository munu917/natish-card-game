package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FriendEdge
import com.example.data.model.FriendRequest
import com.example.data.model.InviteKind
import com.example.data.model.MatchParty
import com.example.data.model.MatchmakingConstants
import com.example.data.model.PlayerRankingDoc
import com.example.data.model.PublicPlayerProfile
import com.example.data.model.QuickMatchQueueEntry
import com.example.data.model.QueueStatus
import com.example.data.model.ReportReason
import com.example.data.model.RoomInvite
import com.example.data.network.NetworkMonitor
import com.example.data.repository.QuickMatchRepository
import com.example.data.repository.RankingRepository
import com.example.data.repository.SocialRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MultiplayerHubViewModel(
    private val currentUserId: String,
    private val quickMatchRepository: QuickMatchRepository,
    private val socialRepository: SocialRepository,
    rankingRepository: RankingRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.observeConnectivity()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), networkMonitor.isCurrentlyConnected())

    val rankingDoc: StateFlow<PlayerRankingDoc> = rankingRepository.observeRanking(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerRankingDoc(uid = currentUserId))

    val queueEntry: StateFlow<QuickMatchQueueEntry?> = quickMatchRepository.observeQueueEntry(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val incomingRequests: StateFlow<List<FriendRequest>> = socialRepository.observeIncomingRequests(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val friends: StateFlow<List<FriendEdge>> = socialRepository.observeFriends(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val blockedUids: StateFlow<Set<String>> = socialRepository.observeBlockedUids(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val incomingInvites: StateFlow<List<RoomInvite>> = socialRepository.observeIncomingInvites(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _publicProfile = MutableStateFlow<PublicPlayerProfile?>(null)
    val publicProfile: StateFlow<PublicPlayerProfile?> = _publicProfile.asStateFlow()

    private val _activeParty = MutableStateFlow<MatchParty?>(null)
    val activeParty: StateFlow<MatchParty?> = _activeParty.asStateFlow()

    private val _waitingSeconds = MutableStateFlow(0)
    val waitingSeconds: StateFlow<Int> = _waitingSeconds.asStateFlow()

    private val _hubMessage = MutableStateFlow<String?>(null)
    val hubMessage: StateFlow<String?> = _hubMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var timerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var partyObserverJob: Job? = null

    init {
        viewModelScope.launch {
            queueEntry.collect { entry ->
                val searching = entry != null && QueueStatus.fromRaw(entry.status) == QueueStatus.SEARCHING
                if (searching) {
                    startSearchTimers()
                } else {
                    stopSearchTimers()
                }
            }
        }
    }

    fun ensureProfileSynced(displayName: String, avatarIndex: Int) {
        if (!isOnline.value) return
        viewModelScope.launch {
            socialRepository.ensurePublicProfile(
                uid = currentUserId,
                displayName = displayName,
                avatarIndex = avatarIndex,
                online = true,
                currentMode = if (queueEntry.value?.status == QueueStatus.SEARCHING.name) "QUEUE" else "LOBBY"
            ).onSuccess { profile ->
                _publicProfile.value = profile
            }.onFailure {
                // Keep UI non-blocking when local rules are not yet deployed
            }
        }
    }

    fun startQuickMatch(playerCount: Int, displayName: String, avatarIndex: Int) {
        if (!isOnline.value) {
            _hubMessage.value = "You are offline. Reconnect to start Quick Match."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val party = _activeParty.value
            val ratingRp = rankingDoc.value.formatRating(playerCount).rp
            quickMatchRepository.joinQueue(
                uid = currentUserId,
                displayName = displayName,
                avatarIndex = avatarIndex,
                playerCount = playerCount,
                ratingSnapshotRp = ratingRp,
                partyId = party?.partyId.orEmpty(),
                partyMemberUids = party?.memberUids ?: listOf(currentUserId)
            ).onSuccess {
                _hubMessage.value = "Searching ${playerCount}P match. Bot-fill activates after ${MatchmakingConstants.DEFAULT_BOT_FILL_WAIT_SECONDS}s."
            }.onFailure { err ->
                _hubMessage.value = err.localizedMessage ?: "Quick Match queue is unavailable until backend deployment."
            }
            _isBusy.value = false
        }
    }

    fun cancelQuickMatch() {
        viewModelScope.launch {
            _isBusy.value = true
            quickMatchRepository.cancelQueue(currentUserId)
                .onSuccess { _hubMessage.value = "Matchmaking cancelled." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not cancel queue." }
            _isBusy.value = false
        }
    }

    fun createParty(playerCount: Int, displayName: String, avatarIndex: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            quickMatchRepository.createParty(currentUserId, displayName, avatarIndex, playerCount)
                .onSuccess { partyId ->
                    observeParty(partyId)
                    _hubMessage.value = "${playerCount}P party created! Invite friends to join."
                }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not create party." }
            _isBusy.value = false
        }
    }

    fun joinParty(partyId: String, displayName: String, avatarIndex: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            quickMatchRepository.joinParty(partyId, currentUserId, displayName, avatarIndex)
                .onSuccess {
                    observeParty(partyId)
                    _hubMessage.value = "Joined party."
                }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not join party." }
            _isBusy.value = false
        }
    }

    fun leaveParty() {
        val partyId = _activeParty.value?.partyId ?: return
        viewModelScope.launch {
            quickMatchRepository.leaveParty(partyId, currentUserId)
            partyObserverJob?.cancel()
            _activeParty.value = null
        }
    }

    private fun observeParty(partyId: String) {
        partyObserverJob?.cancel()
        partyObserverJob = viewModelScope.launch {
            quickMatchRepository.observeParty(partyId).collect { party ->
                _activeParty.value = party
            }
        }
    }

    fun sendFriendRequest(targetCode: String) {
        val me = _publicProfile.value
        if (me == null) {
            _hubMessage.value = "Your Player ID is syncing (requires live Firestore rules)."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            socialRepository.sendFriendRequestByCode(me, targetCode)
                .onSuccess { name -> _hubMessage.value = "Friend request sent to $name." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not send request." }
            _isBusy.value = false
        }
    }

    fun respondFriendRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            socialRepository.respondToFriendRequest(requestId, accept)
                .onSuccess {
                    _hubMessage.value = if (accept) {
                        "Accepted (friend list sync runs when Cloud Functions are live)."
                    } else {
                        "Request declined."
                    }
                }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not update request." }
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            socialRepository.removeFriend(currentUserId, friendUid)
                .onSuccess { _hubMessage.value = "Removed from your friends list." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not remove friend." }
        }
    }

    fun blockPlayer(targetUid: String, displayName: String) {
        viewModelScope.launch {
            socialRepository.blockPlayer(currentUserId, targetUid, displayName)
                .onSuccess { _hubMessage.value = "$displayName blocked." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not block player." }
        }
    }

    fun unblockPlayer(targetUid: String) {
        viewModelScope.launch {
            socialRepository.unblockPlayer(currentUserId, targetUid)
                .onSuccess { _hubMessage.value = "Player unblocked." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not unblock player." }
        }
    }

    fun submitReport(targetUid: String, reason: ReportReason, notes: String, roomId: String = "") {
        viewModelScope.launch {
            socialRepository.submitReport(currentUserId, targetUid, reason, notes, roomId)
                .onSuccess { _hubMessage.value = "Report submitted for review." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not submit report." }
        }
    }

    fun sendInvite(friendUid: String, fromName: String, kind: InviteKind, targetId: String, playerCount: Int) {
        viewModelScope.launch {
            socialRepository.sendInvite(currentUserId, fromName, friendUid, kind, targetId, playerCount)
                .onSuccess { _hubMessage.value = "Invitation sent." }
                .onFailure { _hubMessage.value = it.localizedMessage ?: "Could not send invite." }
        }
    }

    fun respondInvite(invite: RoomInvite, accept: Boolean, displayName: String, avatarIndex: Int, onJoinRoomCode: (String) -> Unit) {
        viewModelScope.launch {
            socialRepository.respondToInvite(invite.id, accept)
            if (accept) {
                when (InviteKind.fromRaw(invite.kind)) {
                    InviteKind.PRIVATE_ROOM -> onJoinRoomCode(invite.targetId)
                    InviteKind.QUICK_MATCH_PARTY -> joinParty(invite.targetId, displayName, avatarIndex)
                }
            }
        }
    }

    fun clearMessage() {
        _hubMessage.value = null
    }

    private fun startSearchTimers() {
        if (timerJob?.isActive == true) return
        _waitingSeconds.value = 0
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                _waitingSeconds.value += 1
            }
        }
        heartbeatJob = viewModelScope.launch {
            while (true) {
                delay(10_000L)
                if (isOnline.value) {
                    quickMatchRepository.sendQueueHeartbeat(currentUserId)
                }
            }
        }
    }

    private fun stopSearchTimers() {
        timerJob?.cancel()
        heartbeatJob?.cancel()
        timerJob = null
        heartbeatJob = null
        _waitingSeconds.value = 0
    }
}
