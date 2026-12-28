package com.example.ui.viewmodel

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.GuestUpgradeStorage
import com.example.data.auth.deleteCurrentUserAccount
import com.example.data.model.GameRoom
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityStatusSource
import com.example.data.repository.LobbyDataSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GuestUpgradeUiState(
    val hasPendingUpgrade: Boolean = false,
    val pendingDisplayName: String? = null,
    val pendingAvatarIndex: Int? = null,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null
)

class LobbyViewModel(
    private val repository: LobbyDataSource,
    private val networkMonitor: ConnectivityStatusSource,
    private val currentUserId: String,
    private val defaultDisplayName: String,
    private val guestProfileStore: GuestUpgradeStorage? = null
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

    private val _guestUpgradeState = MutableStateFlow(GuestUpgradeUiState())
    val guestUpgradeState: StateFlow<GuestUpgradeUiState> = _guestUpgradeState.asStateFlow()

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
            var wasConnected = networkMonitor.isCurrentlyConnected()
            networkMonitor.observeConnectivity().collect { connected ->
                if (connected && !wasConnected && !signInRecordedForSession && !signInSyncInFlight) {
                    recordSignInSession()
                }
                wasConnected = connected
            }
        }
    }

    fun recordSignInSession() {
        if (signInRecordedForSession || signInSyncInFlight) return
        signInSyncInFlight = true
        viewModelScope.launch {
            try {
                // Read pending guest upgrade WITHOUT clearing it yet so name & avatar stay safe on failure/offline.
                val pendingUpgrade = guestProfileStore?.getPendingGoogleUpgrade()
                if (pendingUpgrade != null) {
                    val (guestName, guestAvatar) = pendingUpgrade
                    _guestUpgradeState.value = GuestUpgradeUiState(
                        hasPendingUpgrade = true,
                        pendingDisplayName = guestName,
                        pendingAvatarIndex = guestAvatar,
                        isSyncing = true,
                        errorMessage = null
                    )
                    if (!networkMonitor.isCurrentlyConnected()) {
                        _guestUpgradeState.value = GuestUpgradeUiState(
                            hasPendingUpgrade = true,
                            pendingDisplayName = guestName,
                            pendingAvatarIndex = guestAvatar,
                            isSyncing = false,
                            errorMessage = "Offline: Your guest profile ($guestName) is saved locally and will sync automatically when you reconnect, or tap Retry."
                        )
                        return@launch
                    }

                    val upgradeResult = repository.applyGuestUpgradeProfile(
                        guestDisplayName = guestName,
                        guestAvatarIndex = guestAvatar,
                        fallbackDefaultName = defaultDisplayName
                    )
                    upgradeResult
                        .onSuccess {
                            guestProfileStore.completePendingGoogleUpgrade()
                            signInRecordedForSession = true
                            _guestUpgradeState.value = GuestUpgradeUiState()
                            _errorMessage.value = null
                        }
                        .onFailure { err ->
                            val fsError = generateSequence(err) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            val isUnavailable = fsError != null &&
                                fsError.code == FirebaseFirestoreException.Code.UNAVAILABLE
                            val message = if (isUnavailable || !networkMonitor.isCurrentlyConnected()) {
                                "Offline: Your guest profile ($guestName) is saved locally and will sync automatically when you reconnect, or tap Retry."
                            } else {
                                val detail = err.localizedMessage?.takeIf { it.isNotBlank() }
                                    ?: "Unable to sync your guest profile."
                                "Guest profile upgrade paused for $guestName ($detail). Tap Retry to try again."
                            }
                            _guestUpgradeState.value = GuestUpgradeUiState(
                                hasPendingUpgrade = true,
                                pendingDisplayName = guestName,
                                pendingAvatarIndex = guestAvatar,
                                isSyncing = false,
                                errorMessage = message
                            )
                            if (!isUnavailable) {
                                _errorMessage.value = message
                            }
                        }
                } else {
                    if (!networkMonitor.isCurrentlyConnected()) {
                        return@launch
                    }
                    repository.recordSignInSession(defaultDisplayName, 0)
                        .onSuccess {
                            signInRecordedForSession = true
                        }
                        .onFailure { err ->
                            val fsError = generateSequence(err) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            val isUnavailable = fsError != null &&
                                fsError.code == FirebaseFirestoreException.Code.UNAVAILABLE
                            if (!isUnavailable) {
                                _errorMessage.value = err.localizedMessage ?: "Unable to initialize player profile."
                            }
                        }
                }
            } finally {
                signInSyncInFlight = false
            }
        }
    }

    fun retryGuestUpgrade() {
        if (signInRecordedForSession || signInSyncInFlight) return
        recordSignInSession()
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

    fun deleteAccount(
        context: Context,
        credentialManager: CredentialManager,
        auth: FirebaseAuth,
        onDeleted: () -> Unit = {}
    ) {
        if (_isActionLoading.value) return
        viewModelScope.launch {
            _isActionLoading.value = true
            _errorMessage.value = null
            val result = deleteCurrentUserAccount(
                context = context,
                credentialManager = credentialManager,
                auth = auth,
                onCleanupFirestoreData = { repository.deleteUserAccountData() },
                onClearLocalData = { guestProfileStore?.clearAll() }
            )
            _isActionLoading.value = false
            result.onSuccess {
                onDeleted()
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Unable to delete account."
            }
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
