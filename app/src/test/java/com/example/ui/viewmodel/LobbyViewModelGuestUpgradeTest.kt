package com.example.ui.viewmodel

import com.example.data.auth.GuestUpgradeStorage
import com.example.data.model.GameRoom
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityStatusSource
import com.example.data.repository.LobbyDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LobbyViewModelGuestUpgradeTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeConnectivitySource(initialConnected: Boolean) : ConnectivityStatusSource {
        private val flow = MutableStateFlow(initialConnected)
        var connected: Boolean
            get() = flow.value
            set(value) {
                flow.value = value
            }

        override fun isCurrentlyConnected(): Boolean = flow.value
        override fun observeConnectivity(): Flow<Boolean> = flow
    }

    private class FakeGuestUpgradeStorage(
        initialName: String?,
        initialAvatar: Int?
    ) : GuestUpgradeStorage {
        var pendingName: String? = initialName
            private set
        var pendingAvatar: Int? = initialAvatar
            private set
        var completeCallCount = 0
            private set
        var clearAllCallCount = 0
            private set

        override suspend fun getPendingGoogleUpgrade(): Pair<String, Int>? {
            val name = pendingName
            val avatar = pendingAvatar
            return if (name != null && avatar != null) name to avatar else null
        }

        override suspend fun completePendingGoogleUpgrade() {
            completeCallCount++
            pendingName = null
            pendingAvatar = null
        }

        override suspend fun clearAll() {
            clearAllCallCount++
            pendingName = null
            pendingAvatar = null
        }
    }

    private class RecordingLobbyRepository : LobbyDataSource {
        val upgradeCalls = mutableListOf<Triple<String, Int, String>>()
        var regularSignInCalls = 0
            private set
        var upgradeHandler: suspend (String, Int, String) -> Result<UserProfile> = { guestName, guestAvatar, _ ->
            Result.success(
                UserProfile(
                    id = "uid_123",
                    userId = "uid_123",
                    displayName = guestName,
                    avatarIndex = guestAvatar
                )
            )
        }

        override fun observeUserProfile(userId: String): Flow<UserProfile?> = flowOf(null)
        override fun observeActiveRooms(userId: String): Flow<List<GameRoom>> = flowOf(emptyList())

        override suspend fun recordSignInSession(defaultName: String, avatarIndex: Int): Result<UserProfile> {
            regularSignInCalls++
            return Result.success(
                UserProfile(
                    id = "uid_123",
                    userId = "uid_123",
                    displayName = defaultName,
                    avatarIndex = avatarIndex
                )
            )
        }

        override suspend fun applyGuestUpgradeProfile(
            guestDisplayName: String,
            guestAvatarIndex: Int,
            fallbackDefaultName: String
        ): Result<UserProfile> {
            upgradeCalls.add(Triple(guestDisplayName, guestAvatarIndex, fallbackDefaultName))
            return upgradeHandler(guestDisplayName, guestAvatarIndex, fallbackDefaultName)
        }

        override suspend fun ensureUserProfile(defaultName: String, avatarIndex: Int): Result<UserProfile> =
            Result.success(UserProfile(id = "uid_123", userId = "uid_123", displayName = defaultName, avatarIndex = avatarIndex))

        override suspend fun updateUserProfile(displayName: String, avatarIndex: Int): Result<Unit> =
            Result.success(Unit)

        override suspend fun createRoom(roomName: String, playerCount: Int, hostDisplayName: String, hostAvatarIndex: Int): Result<String> =
            Result.success("room_1")

        override suspend fun joinRoomByCode(rawCode: String, displayName: String, avatarIndex: Int): Result<String> =
            Result.success("room_1")

        override suspend fun deleteUserAccountData(): Result<Unit> = Result.success(Unit)
    }

    @Test
    fun offlineFailurePreservesGuestUpgradeAndReconnectionCompletesItOnce() = runTest(testDispatcher) {
        val connectivity = FakeConnectivitySource(initialConnected = false)
        val storage = FakeGuestUpgradeStorage(initialName = "Raja Natish", initialAvatar = 8)
        val repo = RecordingLobbyRepository()

        val viewModel = LobbyViewModel(
            repository = repo,
            networkMonitor = connectivity,
            currentUserId = "uid_123",
            defaultDisplayName = "Google Default",
            guestProfileStore = storage
        )

        advanceUntilIdle()

        // While offline: pending upgrade must NOT be cleared and no remote write should have succeeded
        assertEquals("Raja Natish", storage.pendingName)
        assertEquals(8, storage.pendingAvatar)
        assertEquals(0, storage.completeCallCount)
        assertEquals(0, repo.upgradeCalls.size)
        assertEquals(0, repo.regularSignInCalls)

        val offlineState = viewModel.guestUpgradeState.value
        assertTrue(offlineState.hasPendingUpgrade)
        assertEquals("Raja Natish", offlineState.pendingDisplayName)
        assertEquals(8, offlineState.pendingAvatarIndex)
        assertFalse(offlineState.isSyncing)
        assertNotNull(offlineState.errorMessage)
        assertTrue(offlineState.errorMessage!!.contains("Offline", ignoreCase = true))

        // Repeated manual retry while still offline keeps guest profile preserved cleanly
        viewModel.retryGuestUpgrade()
        advanceUntilIdle()
        assertEquals("Raja Natish", storage.pendingName)
        assertEquals(8, storage.pendingAvatar)
        assertEquals(0, storage.completeCallCount)

        // Network reconnects -> automatic sync applies preserved guest profile exactly once
        connectivity.connected = true
        advanceUntilIdle()

        assertEquals(1, repo.upgradeCalls.size)
        assertEquals(Triple("Raja Natish", 8, "Google Default"), repo.upgradeCalls.single())
        assertEquals(1, storage.completeCallCount)
        assertNull(storage.pendingName)
        assertNull(storage.pendingAvatar)
        assertFalse(viewModel.guestUpgradeState.value.hasPendingUpgrade)
        assertNull(viewModel.guestUpgradeState.value.errorMessage)
        assertNull(viewModel.errorMessage.value)

        // Subsequent reconnection or retry calls must NOT trigger duplicate updates
        connectivity.connected = false
        advanceUntilIdle()
        connectivity.connected = true
        advanceUntilIdle()
        viewModel.retryGuestUpgrade()
        advanceUntilIdle()

        assertEquals(1, repo.upgradeCalls.size)
        assertEquals(0, repo.regularSignInCalls)
        assertEquals(1, storage.completeCallCount)
    }

    @Test
    fun firestoreFailureShowsRetryAndRepeatedInFlightRetriesDoNotDuplicateUpdates() = runTest(testDispatcher) {
        val connectivity = FakeConnectivitySource(initialConnected = true)
        val storage = FakeGuestUpgradeStorage(initialName = "Maharaja", initialAvatar = 5)
        val repo = RecordingLobbyRepository()
        var failNext = true
        val gate = CompletableDeferred<Unit>()
        var useGate = false

        repo.upgradeHandler = { name, avatar, _ ->
            if (useGate) {
                gate.await()
            }
            if (failNext) {
                Result.failure(IOException("Transient backend error"))
            } else {
                Result.success(UserProfile(id = "uid_123", userId = "uid_123", displayName = name, avatarIndex = avatar))
            }
        }

        val viewModel = LobbyViewModel(
            repository = repo,
            networkMonitor = connectivity,
            currentUserId = "uid_123",
            defaultDisplayName = "Google Default",
            guestProfileStore = storage
        )

        advanceUntilIdle()

        // Initial write failed -> pending profile still preserved and Retry UI exposed
        assertEquals(1, repo.upgradeCalls.size)
        assertEquals("Maharaja", storage.pendingName)
        assertEquals(5, storage.pendingAvatar)
        assertEquals(0, storage.completeCallCount)
        assertTrue(viewModel.guestUpgradeState.value.hasPendingUpgrade)
        assertFalse(viewModel.guestUpgradeState.value.isSyncing)
        assertNotNull(viewModel.guestUpgradeState.value.errorMessage)
        assertNotNull(viewModel.errorMessage.value)

        // Trigger multiple rapid retries while the Firestore call is in flight -> only 1 call runs
        failNext = false
        useGate = true
        viewModel.retryGuestUpgrade()
        viewModel.retryGuestUpgrade()
        viewModel.retryGuestUpgrade()
        testDispatcher.scheduler.runCurrent()

        assertEquals(2, repo.upgradeCalls.size)
        assertTrue(viewModel.guestUpgradeState.value.isSyncing)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(2, repo.upgradeCalls.size)
        assertEquals(1, storage.completeCallCount)
        assertNull(storage.pendingName)
        assertNull(storage.pendingAvatar)
        assertFalse(viewModel.guestUpgradeState.value.hasPendingUpgrade)
        assertFalse(viewModel.guestUpgradeState.value.isSyncing)
        assertNull(viewModel.guestUpgradeState.value.errorMessage)

        // Retrying again after completion does nothing
        viewModel.retryGuestUpgrade()
        advanceUntilIdle()
        assertEquals(2, repo.upgradeCalls.size)
        assertEquals(1, storage.completeCallCount)
    }
}
