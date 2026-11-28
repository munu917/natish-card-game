package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.GameRoom
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.network.NetworkMonitor
import com.example.data.repository.CourtPieceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LobbyViewModel(
    private val repository: CourtPieceRepository,
    networkMonitor: NetworkMonitor,
    private val currentUserId: String,
    private val defaultDisplayName: String
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.observeConnectivity()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = networkMonitor.isCurrentlyConnected()
        )

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load player profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeRoomsState: StateFlow<UiState<List<GameRoom>>> = repository.observeActiveRooms(currentUserId)
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load active rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _isActionLoading = MutableStateFlow(false)
    val isActionLoading: StateFlow<Boolean> = _isActionLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _navigateToRoomId = MutableStateFlow<String?>(null)
    val navigateToRoomId: StateFlow<String?> = _navigateToRoomId.asStateFlow()

    private var signInRecordedForSession = false
    private var signInSyncInFlight = false

    init {
        recordSignInSession()
        viewModelScope.launch {
            isOnline.drop(1).collect { connected ->
                if (connected && !signInRecordedForSession && !signInSyncInFlight) {
                    recordSignInSession()
                }
            }
        }
    }

    fun recordSignInSession() {
        if (signInRecordedForSession || signInSyncInFlight) return
        signInSyncInFlight = true
        viewModelScope.launch {
            try {
                repository.recordSignInSession(defaultDisplayName, 0)
                    .onSuccess {
                        signInRecordedForSession = true
                    }
                    .onFailure { err ->
                        val fsError = generateSequence(err) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError?.code != FirebaseFirestoreException.Code.UNAVAILABLE) {
                            _errorMessage.value = err.localizedMessage ?: "Unable to initialize player profile."
                        }
                    }
            } finally {
                signInSyncInFlight = false
            }
        }
    }

    fun updateProfile(displayName: String, avatarIndex: Int) {
        val clean = displayName.trim()
        if (clean.isEmpty()) {
            _errorMessage.value = "Display name cannot be empty."
            return
        }
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.updateUserProfile(clean, avatarIndex)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to update profile."
                }
            _isActionLoading.value = false
        }
    }

    fun createRoom(roomName: String, playerCount: Int, hostName: String, hostAvatarIndex: Int) {
        viewModelScope.launch {
            _isActionLoading.value = true
            _errorMessage.value = null
            repository.ensureUserProfile(hostName, hostAvatarIndex)
            repository.createRoom(roomName, playerCount, hostName, hostAvatarIndex)
                .onSuccess { roomId ->
                    _navigateToRoomId.value = roomId
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to create room."
                }
            _isActionLoading.value = false
        }
    }

    fun joinRoomByCode(roomCode: String, displayName: String, avatarIndex: Int) {
        val normalized = roomCode.trim().uppercase()
        if (!normalized.matches(Regex("^[A-Z0-9]{6}$"))) {
            _errorMessage.value = "Please enter a 6-character room code."
            return
        }
        viewModelScope.launch {
            _isActionLoading.value = true
            _errorMessage.value = null
            repository.ensureUserProfile(displayName, avatarIndex)
            repository.joinRoomByCode(normalized, displayName, avatarIndex)
                .onSuccess { roomId ->
                    _navigateToRoomId.value = roomId
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Unable to join room."
                }
            _isActionLoading.value = false
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun consumeNavigation() {
        _navigateToRoomId.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
