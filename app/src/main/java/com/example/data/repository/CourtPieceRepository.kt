package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CardSuit
import com.example.data.model.DealerPool
import com.example.data.model.GameRoom
import com.example.data.model.PlayerHand
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrumpSecret
import com.example.data.model.UserProfile
import com.example.data.model.VoiceFrame
import com.example.data.model.VoiceStream
import com.example.data.network.OperationType
import com.example.data.network.handleFirestoreError
import com.example.game.BidLevel
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.EngineResult
import com.example.game.GamePhase
import com.example.game.HandOutcome
import com.example.game.TrumpOption
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

interface LobbyDataSource {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeActiveRooms(userId: String): Flow<List<GameRoom>>
    suspend fun recordSignInSession(defaultName: String, avatarIndex: Int = 0): Result<UserProfile>
    suspend fun applyGuestUpgradeProfile(
        guestDisplayName: String,
        guestAvatarIndex: Int,
        fallbackDefaultName: String
    ): Result<UserProfile>
    suspend fun ensureUserProfile(defaultName: String, avatarIndex: Int = 0): Result<UserProfile>
    suspend fun updateUserProfile(displayName: String, avatarIndex: Int): Result<Unit>
    suspend fun createRoom(
        roomName: String,
        playerCount: Int,
        hostDisplayName: String,
        hostAvatarIndex: Int
    ): Result<String>
    suspend fun joinRoomByCode(
        rawCode: String,
        displayName: String,
        avatarIndex: Int
    ): Result<String>
    suspend fun deleteUserAccountData(): Result<Unit>
}

class CourtPieceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : LobbyDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val random = SecureRandom()

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override fun observeActiveRooms(userId: String): Flow<List<GameRoom>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GameRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status != "FINISHED" }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<GameRoom?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || roomId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            GameRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observePrivateHand(roomId: String, playerUid: String): Flow<PlayerHand?> = flow {
        if (roomId.isBlank() || playerUid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "rooms/$roomId/playerHands/$playerUid"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("playerHands").document(playerUid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PlayerHand::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, playerUid)
                    throw error
                }
        )
    }

    fun observeTrumpSecret(roomId: String, playerUid: String): Flow<TrumpSecret?> = flow {
        if (roomId.isBlank() || playerUid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "rooms/$roomId/trumpSecret/$playerUid"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("trumpSecret").document(playerUid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            TrumpSecret::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, playerUid)
                    throw error
                }
        )
    }

    fun observeVoiceStreams(roomId: String): Flow<Map<String, VoiceStream>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || roomId.isBlank()) {
            emit(emptyMap())
            return@flow
        }
        val path = "rooms/$roomId/voiceStreams"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("voiceStreams")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            VoiceStream::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { stream ->
                            val key = stream.speakerUid.ifBlank { doc.id }
                            key to stream
                        }
                    }.toMap()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun publishVoiceState(
        roomId: String,
        micEnabled: Boolean,
        speaking: Boolean,
        audioLevel: Double,
        seq: Long,
        frames: List<VoiceFrame>
    ): Result<Unit> {
        var path = "rooms/$roomId/voiceStreams"
        return try {
            val uid = requireUserId()
            path = "rooms/$roomId/voiceStreams/$uid"
            val clampedFrames = frames.takeLast(3).map { it.toMap() }
            val payload = mapOf(
                "roomId" to roomId,
                "speakerUid" to uid,
                "micEnabled" to micEnabled,
                "speaking" to speaking,
                "audioLevel" to audioLevel.coerceIn(0.0, 1.0),
                "seq" to seq.coerceAtLeast(0L),
                "sampleRate" to 8000,
                "frames" to clampedFrames,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomId)
                .collection("voiceStreams").document(uid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordSignInSession(defaultName: String, avatarIndex: Int): Result<UserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val safeName = sanitizeName(defaultName)
            val safeAvatar = avatarIndex.coerceIn(0, 11)

            val profile = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "avatarIndex" to safeAvatar,
                        "activeRoomId" to "",
                        "firstSignInAt" to FieldValue.serverTimestamp(),
                        "lastSignInAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(docRef, payload)
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        avatarIndex = safeAvatar,
                        activeRoomId = ""
                    )
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "lastSignInAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (snap.getString("userId") != uid) {
                        updates["userId"] = uid
                    }
                    val existingName = snap.getString("displayName")?.trim().orEmpty()
                    if (existingName.isEmpty() || existingName.length > 40) {
                        updates["displayName"] = safeName
                    }
                    val existingAvatar = snap.getLong("avatarIndex")
                    if (existingAvatar == null || existingAvatar !in 0L..11L) {
                        updates["avatarIndex"] = safeAvatar
                    }
                    if (snap.getString("activeRoomId") == null) {
                        updates["activeRoomId"] = ""
                    }
                    if (snap.getTimestamp("createdAt") == null) {
                        updates["createdAt"] = FieldValue.serverTimestamp()
                    }
                    if (snap.getTimestamp("firstSignInAt") == null) {
                        updates["firstSignInAt"] = FieldValue.serverTimestamp()
                    }
                    tx.update(docRef, updates)
                    snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(id = uid, userId = uid, displayName = safeName)
                }
            }.await()

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun ensureUserProfile(defaultName: String, avatarIndex: Int): Result<UserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val needsRepair = !snap.exists() ||
                snap.getString("userId") != uid ||
                snap.getString("displayName")?.trim().isNullOrEmpty() ||
                snap.getLong("avatarIndex") == null ||
                snap.getString("activeRoomId") == null ||
                snap.getTimestamp("createdAt") == null ||
                snap.getTimestamp("firstSignInAt") == null
            if (!needsRepair) {
                val existing = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, userId = uid, displayName = sanitizeName(defaultName))
                Result.success(existing)
            } else {
                recordSignInSession(defaultName, avatarIndex)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(displayName: String, avatarIndex: Int): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val safeName = sanitizeName(displayName)
            val safeAvatar = avatarIndex.coerceIn(0, 11)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "avatarIndex" to safeAvatar,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun applyGuestUpgradeProfile(
        guestDisplayName: String,
        guestAvatarIndex: Int,
        fallbackDefaultName: String
    ): Result<UserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val trimmedGuest = guestDisplayName.trim()
            val hasCustomGuestName = trimmedGuest.isNotBlank() &&
                !trimmedGuest.equals("Guest Player", ignoreCase = true)
            val safeAvatar = guestAvatarIndex.coerceIn(0, 11)
            val chosenInitialName = if (hasCustomGuestName) {
                sanitizeName(trimmedGuest)
            } else {
                sanitizeName(fallbackDefaultName)
            }

            val profile = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "displayName" to chosenInitialName,
                        "avatarIndex" to safeAvatar,
                        "activeRoomId" to "",
                        "firstSignInAt" to FieldValue.serverTimestamp(),
                        "lastSignInAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(docRef, payload)
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = chosenInitialName,
                        avatarIndex = safeAvatar,
                        activeRoomId = ""
                    )
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "lastSignInAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (hasCustomGuestName) {
                        updates["displayName"] = sanitizeName(trimmedGuest)
                    }
                    if (safeAvatar != 0 || snap.getLong("avatarIndex") == null) {
                        updates["avatarIndex"] = safeAvatar
                    }
                    if (snap.getTimestamp("createdAt") == null) {
                        updates["createdAt"] = FieldValue.serverTimestamp()
                    }
                    if (snap.getTimestamp("firstSignInAt") == null) {
                        updates["firstSignInAt"] = FieldValue.serverTimestamp()
                    }
                    if (snap.getString("activeRoomId") == null) {
                        updates["activeRoomId"] = ""
                    }
                    if (snap.getString("userId") != uid) {
                        updates["userId"] = uid
                    }
                    tx.update(docRef, updates)
                    val existing = snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(id = uid, userId = uid)
                    existing.copy(
                        displayName = if (hasCustomGuestName) sanitizeName(trimmedGuest) else existing.displayName,
                        avatarIndex = if (safeAvatar != 0) safeAvatar else existing.avatarIndex
                    )
                }
            }.await()

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteUserAccountData(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "rooms"
            val cleanupErrors = mutableListOf<String>()

            suspend fun runCleanupStep(label: String, block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                    if (e.code != com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                        cleanupErrors.add("$label (${e.code.name})")
                    }
                } catch (e: Exception) {
                    cleanupErrors.add("$label (${e.message ?: e::class.java.simpleName})")
                }
            }

            // Clean up user memberships, private room subcollections, and solo-hosted rooms
            val memberRooms = db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()

            for (doc in memberRooms.documents) {
                val roomId = doc.id
                val room = doc.toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: continue
                val roomRef = db.collection("rooms").document(roomId)

                runCleanupStep("voiceStreams/$roomId") {
                    roomRef.collection("voiceStreams").document(uid).delete().await()
                }
                runCleanupStep("playerHands/$roomId") {
                    roomRef.collection("playerHands").document(uid).delete().await()
                }
                runCleanupStep("trumpSecret/$roomId") {
                    roomRef.collection("trumpSecret").document(uid).delete().await()
                }
                if (room.hostUid == uid) {
                    runCleanupStep("dealerPool/$roomId") {
                        roomRef.collection("dealerPool").document(uid).delete().await()
                    }
                }

                if (room.hostUid == uid) {
                    val codeRef = db.collection("roomCodes").document(room.roomCode)
                    if (room.memberUids.size <= 1) {
                        runCleanupStep("deleteRoom/$roomId") {
                            val batch = db.batch()
                            batch.delete(roomRef)
                            if (room.roomCode.isNotBlank()) {
                                batch.delete(codeRef)
                            }
                            batch.commit().await()
                        }
                    } else if (room.status != "FINISHED") {
                        runCleanupStep("closeRoom/$roomId") {
                            val batch = db.batch()
                            batch.update(
                                roomRef,
                                mapOf(
                                    "status" to "FINISHED",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            if (room.roomCode.isNotBlank()) {
                                batch.update(
                                    codeRef,
                                    mapOf(
                                        "status" to "CLOSED",
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            batch.commit().await()
                        }
                    }
                } else if (room.status == "WAITING") {
                    runCleanupStep("leaveRoom/$roomId") {
                        db.runTransaction { tx ->
                            val latest = tx.get(roomRef).toObject(
                                GameRoom::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ) ?: return@runTransaction
                            val remainingMembers = latest.memberUids.filterNot { it == uid }
                            val remainingSeats = latest.seats.filterNot { it.uid == uid }.map { it.toMap() }
                            val remainingStates = latest.connectionStates.filterKeys { it != uid }
                            val remainingHeartbeats = latest.heartbeats.filterKeys { it != uid }
                            tx.update(
                                roomRef,
                                mapOf(
                                    "memberUids" to remainingMembers,
                                    "seats" to remainingSeats,
                                    "connectionStates" to remainingStates,
                                    "heartbeats" to remainingHeartbeats,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }.await()
                    }
                } else if (room.status == "PLAYING") {
                    runCleanupStep("markOffline/$roomId") {
                        roomRef.update(
                            mapOf(
                                "connectionStates.$uid" to "OFFLINE",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            if (cleanupErrors.isNotEmpty()) {
                val summary = cleanupErrors.take(3).joinToString(", ")
                val error = IllegalStateException(
                    "Could not finish removing all room data ($summary). Please check your connection and try again."
                )
                handleFirestoreError(error, OperationType.DELETE, path)
                return Result.failure(error)
            }

            path = "users/$uid"
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createRoom(
        roomName: String,
        playerCount: Int,
        hostDisplayName: String,
        hostAvatarIndex: Int
    ): Result<String> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            require(playerCount == 4 || playerCount == 6) {
                "Court Piece supports 4-player or 6-player tables."
            }
            val safeRoomName = roomName.trim().ifBlank { "Royal Emerald Table" }.take(40)
            val safeHostName = sanitizeName(hostDisplayName)
            val safeAvatar = hostAvatarIndex.coerceIn(0, 11)

            var chosenCode = generateRoomCode()
            for (attempt in 0 until 5) {
                val existingCode = db.collection("roomCodes").document(chosenCode).get().await()
                if (!existingCode.exists()) break
                chosenCode = generateRoomCode()
            }

            val roomRef = db.collection("rooms").document()
            val roomId = roomRef.id
            path = "rooms/$roomId"
            val codeRef = db.collection("roomCodes").document(chosenCode)
            val userRef = db.collection("users").document(uid)

            val hostSeat = RoomSeat(
                uid = uid,
                displayName = safeHostName,
                avatarIndex = safeAvatar,
                seatIndex = 0,
                teamIndex = 0,
                ready = true,
                handCount = 0
            )

            val roomPayload = mapOf(
                "roomCode" to chosenCode,
                "roomName" to safeRoomName,
                "hostUid" to uid,
                "playerCount" to playerCount,
                "status" to "WAITING",
                "phase" to "LOBBY",
                "direction" to "ANTICLOCKWISE",
                "rulebookStatus" to "COMPLETE_RULEBOOK_V1",
                "memberUids" to listOf(uid),
                "seats" to listOf(hostSeat.toMap()),
                "connectionStates" to mapOf(uid to "ONLINE"),
                "heartbeats" to mapOf(uid to FieldValue.serverTimestamp()),
                "handNumber" to 1,
                "redealCount" to 0,
                "dealerSeatIndex" to 0,
                "currentTurnSeatIndex" to 0,
                "currentTurnUid" to uid,
                "nextTrickLeaderSeatIndex" to 0,
                "passedAuctionSeats" to emptyList<Int>(),
                "highestBid" to "",
                "highestBidderSeatIndex" to -1,
                "finalBid" to "",
                "finalBidTarget" to 0,
                "bidderSeatIndex" to -1,
                "bidderUid" to "",
                "trumpSuit" to CardSuit.NONE.name,
                "trumpRevealed" to false,
                "revealedThisTrickByCaller" to false,
                "trumpRevealerSeatIndex" to -1,
                "trumpRevealChecks" to emptyMap<String, Boolean>(),
                "usedTrumpPicker" to false,
                "trumpPickerAutoPlayOnReturn" to false,
                "revealedPickerCard" to null,
                "nareshCourt" to false,
                "teamAScore" to 0,
                "teamBScore" to 0,
                "normalPenaltyA" to 0,
                "normalPenaltyB" to 0,
                "courtPenaltyA" to 0,
                "courtPenaltyB" to 0,
                "teamATricks" to 0,
                "teamBTricks" to 0,
                "currentTrick" to emptyList<Map<String, Any>>(),
                "lastCompletedTrick" to emptyList<Map<String, Any>>(),
                "completedTrickCards" to emptyList<Map<String, Any>>(),
                "lastTrickWinnerSeatIndex" to -1,
                "winningTeam" to -1,
                "lastHandOutcome" to "",
                "lastHandMessage" to "",
                "statusMessage" to "Waiting for players...",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val codePayload = mapOf(
                "roomId" to roomId,
                "hostUid" to uid,
                "playerCount" to playerCount,
                "status" to "WAITING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(roomRef, roomPayload)
            batch.set(codeRef, codePayload)
            batch.update(
                userRef,
                mapOf(
                    "activeRoomId" to roomId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinRoomByCode(
        rawCode: String,
        displayName: String,
        avatarIndex: Int
    ): Result<String> {
        var path = "roomCodes"
        return try {
            val uid = requireUserId()
            val normalizedCode = rawCode.trim().uppercase()
            require(normalizedCode.matches(Regex("^[A-Z0-9]{6}$"))) {
                "Enter a valid 6-character room code."
            }
            path = "roomCodes/$normalizedCode"
            val codeDoc = db.collection("roomCodes").document(normalizedCode).get().await()
            if (!codeDoc.exists()) {
                return Result.failure(IllegalArgumentException("No room found with code $normalizedCode."))
            }
            val roomId = codeDoc.getString("roomId")
                ?: return Result.failure(IllegalStateException("Invalid room code record."))

            path = "rooms/$roomId"
            val roomRef = db.collection("rooms").document(roomId)
            val safeName = sanitizeName(displayName)
            val safeAvatar = avatarIndex.coerceIn(0, 11)

            db.runTransaction { tx ->
                val snapshot = tx.get(roomRef)
                val room = snapshot.toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room no longer exists.")

                if (room.status == "FINISHED") {
                    throw IllegalStateException("This room has already closed.")
                }

                if (uid in room.memberUids) {
                    tx.update(
                        roomRef,
                        mapOf(
                            "connectionStates.$uid" to "ONLINE",
                            "heartbeats.$uid" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }

                if (room.status != "WAITING") {
                    throw IllegalStateException("Game already in progress. Only seated players can reconnect.")
                }

                if (room.memberUids.size >= room.playerCount) {
                    throw IllegalStateException("This ${room.playerCount}-player room is already full.")
                }

                val takenSeats = room.seats.map { it.seatIndex }.toSet()
                val nextSeatIndex = (0 until room.playerCount).firstOrNull { it !in takenSeats }
                    ?: throw IllegalStateException("No open seats remaining.")

                val newSeat = RoomSeat(
                    uid = uid,
                    displayName = safeName,
                    avatarIndex = safeAvatar,
                    seatIndex = nextSeatIndex,
                    teamIndex = nextSeatIndex % 2,
                    ready = false,
                    handCount = 0
                )

                val updatedSeats = (room.seats + newSeat)
                    .sortedBy { it.seatIndex }
                    .map { it.toMap() }
                val updatedMembers = room.memberUids + uid

                tx.update(
                    roomRef,
                    mapOf(
                        "memberUids" to updatedMembers,
                        "seats" to updatedSeats,
                        "connectionStates.$uid" to "ONLINE",
                        "heartbeats.$uid" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            db.collection("users").document(uid).update(
                mapOf(
                    "activeRoomId" to roomId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReady(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")

                val updatedSeats = room.seats.map { seat ->
                    if (seat.uid == uid) seat.copy(ready = !seat.ready) else seat
                }.map { it.toMap() }

                tx.update(
                    roomRef,
                    mapOf(
                        "seats" to updatedSeats,
                        "connectionStates.$uid" to "ONLINE",
                        "heartbeats.$uid" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun swapSeat(roomId: String, targetSeatIndex: Int): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")

                if (room.status != "WAITING") {
                    throw IllegalStateException("Seats can only be changed while waiting in the lobby.")
                }
                require(targetSeatIndex in 0 until room.playerCount) {
                    "Invalid seat index."
                }
                if (room.seats.any { it.seatIndex == targetSeatIndex }) {
                    throw IllegalStateException("That seat is already occupied.")
                }

                val updatedSeats = room.seats.map { seat ->
                    if (seat.uid == uid) {
                        seat.copy(
                            seatIndex = targetSeatIndex,
                            teamIndex = targetSeatIndex % 2
                        )
                    } else {
                        seat
                    }
                }.sortedBy { it.seatIndex }.map { it.toMap() }

                tx.update(
                    roomRef,
                    mapOf(
                        "seats" to updatedSeats,
                        "connectionStates.$uid" to "ONLINE",
                        "heartbeats.$uid" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startMatch(roomId: String, roomCode: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val room = roomRef.get().await().toObject(
                GameRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: throw IllegalStateException("Room not found.")

            if (room.hostUid != uid) {
                throw IllegalStateException("Only the host can start the match.")
            }
            if (room.seats.size != room.playerCount) {
                throw IllegalStateException("All ${room.playerCount} seats must be filled before dealing cards.")
            }

            val sortedSeats = room.seats.sortedBy { it.seatIndex }
            val engineState = CourtPieceEngine.startNewMatch(sortedSeats, initialDealerSeatIndex = 0)
            commitDealtFirstFiveBatch(
                roomId = roomId,
                roomCode = roomCode,
                hostUid = uid,
                seats = sortedSeats,
                engineState = engineState,
                handNumber = 1,
                redealCount = 0,
                normalPenaltyA = 0,
                normalPenaltyB = 0,
                courtPenaltyA = 0,
                courtPenaltyB = 0,
                updateRoomCodePlaying = true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun hostRedealFirstFive(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val room = roomRef.get().await().toObject(
                GameRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(Unit)

            if (room.hostUid != uid || room.phase != "REDEAL_NEEDED") {
                return Result.success(Unit)
            }

            val sortedSeats = room.seats.sortedBy { it.seatIndex }
            val engineBase = CourtPieceGameState(
                playerCount = room.playerCount,
                seats = sortedSeats,
                handNumber = room.handNumber,
                redealCount = room.redealCount,
                dealerSeatIndex = room.dealerSeatIndex,
                normalPenaltyA = room.normalPenaltyA,
                normalPenaltyB = room.normalPenaltyB,
                courtPenaltyA = room.courtPenaltyA,
                courtPenaltyB = room.courtPenaltyB
            )
            val dealt = CourtPieceEngine.dealFirstFive(engineBase)
            commitDealtFirstFiveBatch(
                roomId = roomId,
                roomCode = room.roomCode,
                hostUid = uid,
                seats = sortedSeats,
                engineState = dealt.copy(
                    statusMessage = "All players passed. Same dealer redealt."
                ),
                handNumber = room.handNumber,
                redealCount = room.redealCount,
                normalPenaltyA = room.normalPenaltyA,
                normalPenaltyB = room.normalPenaltyB,
                courtPenaltyA = room.courtPenaltyA,
                courtPenaltyB = room.courtPenaltyB,
                updateRoomCodePlaying = false
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun hostStartNextHand(roomId: String, resetScoresForNewMatch: Boolean = false): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val room = roomRef.get().await().toObject(
                GameRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: throw IllegalStateException("Room not found.")

            if (room.hostUid != uid) {
                throw IllegalStateException("Only the host can start the next hand.")
            }

            val sortedSeats = room.seats.sortedBy { it.seatIndex }
            val nextDealer = if (resetScoresForNewMatch) {
                0
            } else {
                CourtPieceEngine.nextAnticlockwiseSeat(room.dealerSeatIndex, room.playerCount)
            }
            val nextHandNumber = if (resetScoresForNewMatch) 1 else room.handNumber + 1
            val normA = if (resetScoresForNewMatch) 0 else room.normalPenaltyA
            val normB = if (resetScoresForNewMatch) 0 else room.normalPenaltyB
            val courtA = if (resetScoresForNewMatch) 0 else room.courtPenaltyA
            val courtB = if (resetScoresForNewMatch) 0 else room.courtPenaltyB

            val base = CourtPieceGameState(
                playerCount = room.playerCount,
                seats = sortedSeats,
                handNumber = nextHandNumber,
                dealerSeatIndex = nextDealer,
                normalPenaltyA = normA,
                normalPenaltyB = normB,
                courtPenaltyA = courtA,
                courtPenaltyB = courtB
            )
            val dealt = CourtPieceEngine.dealFirstFive(base)
            commitDealtFirstFiveBatch(
                roomId = roomId,
                roomCode = room.roomCode,
                hostUid = uid,
                seats = sortedSeats,
                engineState = dealt,
                handNumber = nextHandNumber,
                redealCount = 0,
                normalPenaltyA = normA,
                normalPenaltyB = normB,
                courtPenaltyA = courtA,
                courtPenaltyB = courtB,
                updateRoomCodePlaying = false
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun commitDealtFirstFiveBatch(
        roomId: String,
        roomCode: String,
        hostUid: String,
        seats: List<RoomSeat>,
        engineState: CourtPieceGameState,
        handNumber: Int,
        redealCount: Int,
        normalPenaltyA: Int,
        normalPenaltyB: Int,
        courtPenaltyA: Int,
        courtPenaltyB: Int,
        updateRoomCodePlaying: Boolean
    ) {
        val roomRef = db.collection("rooms").document(roomId)
        val batch = db.batch()
        val n = engineState.playerCount

        // Compute full 8-card distribution and exact 3-card second distribution from engineState
        val fullHandsMutable = (0 until n).associateWith { engineState.handForSeat(it).toMutableList() }
        val secondThreeMutable = (0 until n).associateWith { mutableListOf<PlayingCard>() }
        var cursor = 0
        repeat(3) {
            var seat = CourtPieceEngine.nextAnticlockwiseSeat(engineState.dealerSeatIndex, n)
            repeat(n) {
                val card = engineState.undealtDeck[cursor++]
                fullHandsMutable.getValue(seat).add(card)
                secondThreeMutable.getValue(seat).add(card)
                seat = CourtPieceEngine.nextAnticlockwiseSeat(seat, n)
            }
        }

        val fullByUid = seats.associate { seat ->
            seat.uid to CourtPieceEngine.sortHandForDisplay(fullHandsMutable.getValue(seat.seatIndex))
        }
        val secondThreeByUid = seats.associate { seat ->
            seat.uid to secondThreeMutable.getValue(seat.seatIndex).toList()
        }

        seats.forEach { seat ->
            val first5 = engineState.handForSeat(seat.seatIndex)
            val handRef = roomRef.collection("playerHands").document(seat.uid)
            batch.set(
                handRef,
                mapOf(
                    "roomId" to roomId,
                    "playerUid" to seat.uid,
                    "cards" to first5.map { it.toMap() },
                    "handCount" to first5.size,
                    "jokerInFirstFive" to first5.any { it.joker },
                    "hasJoker" to first5.any { it.joker },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        // Store full 8-card hands & 3-card second distribution privately in host-only dealerPool
        val poolRef = roomRef.collection("dealerPool").document(hostUid)
        batch.set(
            poolRef,
            mapOf(
                "roomId" to roomId,
                "hostUid" to hostUid,
                "remainingByUid" to fullByUid.mapValues { (_, list) -> list.map { it.toMap() } },
                "secondThreeByUid" to secondThreeByUid.mapValues { (_, list) -> list.map { it.toMap() } },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val updatedSeats = seats.map { it.copy(handCount = 5).toMap() }
        val turnSeat = engineState.currentTurnSeatIndex
        val turnUid = seats.firstOrNull { it.seatIndex == turnSeat }?.uid.orEmpty()

        batch.update(
            roomRef,
            mapOf(
                "status" to "PLAYING",
                "phase" to "NORMAL_AUCTION",
                "handNumber" to handNumber,
                "redealCount" to redealCount,
                "dealerSeatIndex" to engineState.dealerSeatIndex,
                "currentTurnSeatIndex" to turnSeat,
                "currentTurnUid" to turnUid,
                "nextTrickLeaderSeatIndex" to turnSeat,
                "passedAuctionSeats" to emptyList<Int>(),
                "highestBid" to "",
                "highestBidderSeatIndex" to -1,
                "finalBid" to "",
                "finalBidTarget" to 0,
                "bidderSeatIndex" to -1,
                "bidderUid" to "",
                "trumpSuit" to CardSuit.NONE.name,
                "trumpRevealed" to false,
                "revealedThisTrickByCaller" to false,
                "trumpRevealerSeatIndex" to -1,
                "trumpRevealChecks" to emptyMap<String, Boolean>(),
                "usedTrumpPicker" to false,
                "trumpPickerAutoPlayOnReturn" to false,
                "revealedPickerCard" to null,
                "nareshCourt" to false,
                "normalPenaltyA" to normalPenaltyA,
                "normalPenaltyB" to normalPenaltyB,
                "courtPenaltyA" to courtPenaltyA,
                "courtPenaltyB" to courtPenaltyB,
                "teamATricks" to 0,
                "teamBTricks" to 0,
                "currentTrick" to emptyList<Map<String, Any>>(),
                "lastCompletedTrick" to emptyList<Map<String, Any>>(),
                "completedTrickCards" to emptyList<Map<String, Any>>(),
                "lastTrickWinnerSeatIndex" to -1,
                "winningTeam" to -1,
                "lastHandOutcome" to "",
                "lastHandMessage" to "",
                "personalTricksByUid" to emptyMap<String, Int>(),
                "personalHighestBidByUid" to emptyMap<String, String>(),
                "midHandRaised" to false,
                "disqualifierUid" to "",
                "seats" to updatedSeats,
                "statusMessage" to engineState.statusMessage,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        if (updateRoomCodePlaying) {
            batch.update(
                db.collection("roomCodes").document(roomCode),
                mapOf(
                    "status" to "PLAYING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun submitAuctionBid(roomId: String, bid: BidLevel?): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")

                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                val engineState = roomToEngineState(room, mySeat.seatIndex, emptyList())
                val dummyDeck = CourtPieceEngine.buildDeck(room.playerCount)

                when (val result = CourtPieceEngine.submitAuctionBid(engineState, mySeat.seatIndex, bid) { dummyDeck }) {
                    is EngineResult.InvalidMove -> throw IllegalArgumentException(result.message)
                    is EngineResult.Success -> {
                        val next = result.state
                        val allPassedRedeal = next.redealCount > engineState.redealCount
                        if (allPassedRedeal) {
                            tx.update(
                                roomRef,
                                mapOf(
                                    "phase" to "REDEAL_NEEDED",
                                    "redealCount" to room.redealCount + 1,
                                    "passedAuctionSeats" to emptyList<Int>(),
                                    "highestBid" to "",
                                    "highestBidderSeatIndex" to -1,
                                    "statusMessage" to "All players passed. Redealing with same dealer...",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            val nextTurnUid = room.seats.firstOrNull { it.seatIndex == next.currentTurnSeatIndex }?.uid.orEmpty()
                            val bidderUid = next.highestBidderSeatIndex?.let { bSeat ->
                                room.seats.firstOrNull { it.seatIndex == bSeat }?.uid.orEmpty()
                            }.orEmpty()
                            val auctionUpdates = mutableMapOf<String, Any?>(
                                "phase" to next.phase.name,
                                "passedAuctionSeats" to next.passedAuctionSeats.toList(),
                                "highestBid" to (next.highestBid?.name ?: ""),
                                "highestBidderSeatIndex" to (next.highestBidderSeatIndex ?: -1),
                                "bidderSeatIndex" to (next.highestBidderSeatIndex ?: -1),
                                "bidderUid" to bidderUid,
                                "currentTurnSeatIndex" to next.currentTurnSeatIndex,
                                "currentTurnUid" to nextTurnUid,
                                "statusMessage" to next.statusMessage,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (bid != null) {
                                val nextPersonalBids = room.personalHighestBidByUid.toMutableMap()
                                nextPersonalBids[uid] = bid.name
                                auctionUpdates["personalHighestBidByUid"] = nextPersonalBids
                            }
                            tx.update(roomRef, auctionUpdates)
                        }
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun selectNormalTrump(roomId: String, option: TrumpOption): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(option != TrumpOption.NONE) { "Please select a valid trump option." }

            val roomRef = db.collection("rooms").document(roomId)
            val handRef = roomRef.collection("playerHands").document(uid)
            val secretRef = roomRef.collection("trumpSecret").document(uid)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")
                val myHand = tx.get(handRef).toObject(
                    PlayerHand::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Private hand missing.")

                if (room.phase != "TRUMP_SELECTION") {
                    throw IllegalStateException("Trump selection is not active.")
                }
                if (room.bidderUid != uid) {
                    throw IllegalStateException("Only the winning normal bidder can select trump.")
                }
                if (option == TrumpOption.JOKER && !myHand.jokerInFirstFive) {
                    throw IllegalArgumentException("Joker trump is only eligible if you held the Joker in your first 5 cards.")
                }

                val bid = BidLevel.fromRaw(room.highestBid) ?: BidLevel.FIVE
                tx.set(
                    secretRef,
                    mapOf(
                        "roomId" to roomId,
                        "callerUid" to uid,
                        "trumpOption" to option.name,
                        "pickerCandidates" to emptyList<Map<String, Any>>(),
                        "pickedCard" to null,
                        "pickedCardIsJoker" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "phase" to "DEAL_REMAINING_3",
                        "finalBid" to bid.name,
                        "finalBidTarget" to bid.value,
                        "trumpSuit" to CardSuit.NONE.name,
                        "trumpRevealed" to false,
                        "usedTrumpPicker" to false,
                        "trumpPickerAutoPlayOnReturn" to false,
                        "revealedPickerCard" to null,
                        "statusMessage" to "Hidden trump chosen. Dealing remaining 3 cards...",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startTrumpPickerMode(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")

                if (room.phase != "TRUMP_SELECTION") {
                    throw IllegalStateException("Trump selection is not active.")
                }
                if (room.bidderUid != uid) {
                    throw IllegalStateException("Only the winning normal bidder can choose Trump Picker.")
                }

                val bid = BidLevel.fromRaw(room.highestBid) ?: BidLevel.FIVE
                val callerName = room.seats.firstOrNull { it.uid == uid }?.displayName ?: "Bidder"
                tx.update(
                    roomRef,
                    mapOf(
                        "phase" to "DEAL_REMAINING_3",
                        "finalBid" to bid.name,
                        "finalBidTarget" to bid.value,
                        "trumpSuit" to CardSuit.NONE.name,
                        "trumpRevealed" to false,
                        "usedTrumpPicker" to true,
                        "trumpPickerAutoPlayOnReturn" to false,
                        "revealedPickerCard" to null,
                        "statusMessage" to "$callerName chose TRUMP – PICK FROM 3 CARDS. Dealing...",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun hostDealRemainingThree(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val poolRef = roomRef.collection("dealerPool").document(uid)

            val room = roomRef.get().await().toObject(
                GameRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(Unit)
            if (room.hostUid != uid || room.phase != "DEAL_REMAINING_3") {
                return Result.success(Unit)
            }

            val pool = poolRef.get().await().toObject(
                DealerPool::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: throw IllegalStateException("Dealer pool missing for Step 5.")

            val batch = db.batch()
            if (room.usedTrumpPicker && room.bidderUid.isNotBlank()) {
                val bidderUid = room.bidderUid
                val bidderThree = pool.secondThreeByUid[bidderUid].orEmpty()
                if (bidderThree.size != 3) {
                    throw IllegalStateException("Trump Picker 3-card second distribution missing.")
                }

                room.seats.forEach { seat ->
                    if (seat.uid != bidderUid) {
                        val full8 = pool.remainingByUid[seat.uid].orEmpty()
                        val hasJoker = full8.any { it.joker }
                        val handRef = roomRef.collection("playerHands").document(seat.uid)
                        batch.update(
                            handRef,
                            mapOf(
                                "cards" to full8.map { it.toMap() },
                                "handCount" to full8.size,
                                "hasJoker" to hasJoker,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val secretRef = roomRef.collection("trumpSecret").document(bidderUid)
                batch.set(
                    secretRef,
                    mapOf(
                        "roomId" to roomId,
                        "callerUid" to bidderUid,
                        "trumpOption" to TrumpOption.NONE.name,
                        "pickerCandidates" to bidderThree.map { it.toMap() },
                        "pickedCard" to null,
                        "pickedCardIsJoker" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val updatedSeats = room.seats.map { seat ->
                    if (seat.uid == bidderUid) seat.copy(handCount = 5) else seat.copy(handCount = 8)
                }.map { it.toMap() }
                val bidderName = room.seats.firstOrNull { it.uid == bidderUid }?.displayName ?: "Bidder"
                batch.update(
                    roomRef,
                    mapOf(
                        "phase" to GamePhase.TRUMP_PICKER_SELECTION.name,
                        "seats" to updatedSeats,
                        "currentTurnSeatIndex" to room.bidderSeatIndex,
                        "currentTurnUid" to bidderUid,
                        "statusMessage" to "$bidderName is picking hidden trump from 3 face-down cards...",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                var jokerSeatIndex = 0
                room.seats.forEach { seat ->
                    val full8 = pool.remainingByUid[seat.uid].orEmpty()
                    val hasJoker = full8.any { it.joker }
                    if (hasJoker) jokerSeatIndex = seat.seatIndex

                    val handRef = roomRef.collection("playerHands").document(seat.uid)
                    batch.update(
                        handRef,
                        mapOf(
                            "cards" to full8.map { it.toMap() },
                            "handCount" to full8.size,
                            "hasJoker" to hasJoker,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val updatedSeats = room.seats.map { it.copy(handCount = 8).toMap() }
                batch.update(
                    roomRef,
                    mapOf(
                        "phase" to "NARESH_COURT_DECISION",
                        "seats" to updatedSeats,
                        // Keep currentTurnUid blank during NARESH_COURT_DECISION so Joker holder identity remains secret unless declared
                        "currentTurnSeatIndex" to jokerSeatIndex,
                        "currentTurnUid" to "",
                        "statusMessage" to "All 8 cards dealt. Joker holder privately deciding Naresh Court or Pass...",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pickTrumpFromThreeCards(roomId: String, candidateIndex: Int): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val handRef = roomRef.collection("playerHands").document(uid)
            val secretRef = roomRef.collection("trumpSecret").document(uid)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")
                val myHand = tx.get(handRef).toObject(
                    PlayerHand::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Private hand missing.")
                val secret = tx.get(secretRef).toObject(
                    TrumpSecret::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Trump Picker candidates missing.")

                if (room.phase != GamePhase.TRUMP_PICKER_SELECTION.name) {
                    throw IllegalStateException("Trump Picker selection is not active.")
                }
                if (room.bidderUid != uid) {
                    throw IllegalStateException("Only the winning bidder can pick hidden trump.")
                }
                val candidates = secret.pickerCandidates
                if (candidates.size != 3 || candidateIndex !in candidates.indices) {
                    throw IllegalArgumentException("Please select one of the 3 face-down cards.")
                }

                val picked = candidates[candidateIndex]
                val kept = candidates.filterIndexed { index, _ -> index != candidateIndex }
                val updatedCards = CourtPieceEngine.sortHandForDisplay(myHand.cards + kept)
                val chosenOption = if (picked.joker) TrumpOption.JOKER else TrumpOption.fromRaw(picked.suit)
                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                val updatedSeats = room.seats.map { seat ->
                    if (seat.uid == uid) seat.copy(handCount = updatedCards.size) else seat
                }.map { it.toMap() }

                tx.update(
                    handRef,
                    mapOf(
                        "cards" to updatedCards.map { it.toMap() },
                        "handCount" to updatedCards.size,
                        "hasJoker" to updatedCards.any { it.joker },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    secretRef,
                    mapOf(
                        "trumpOption" to chosenOption.name,
                        "pickerCandidates" to emptyList<Map<String, Any>>(),
                        "pickedCard" to picked.toMap(),
                        "pickedCardIsJoker" to picked.joker,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "phase" to "NARESH_COURT_DECISION",
                        "seats" to updatedSeats,
                        // Keep currentTurnUid blank during NARESH_COURT_DECISION so Joker holder identity remains secret unless declared
                        "currentTurnSeatIndex" to if (picked.joker) mySeat.seatIndex else room.dealerSeatIndex,
                        "currentTurnUid" to "",
                        "statusMessage" to "Hidden trump card placed. Joker holder privately deciding Naresh Court or Pass...",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun decideNareshCourt(roomId: String, chooseNareshCourt: Boolean): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val handRef = roomRef.collection("playerHands").document(uid)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")
                val myHand = tx.get(handRef).toObject(
                    PlayerHand::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Private hand missing.")

                if (room.phase != "NARESH_COURT_DECISION") {
                    throw IllegalStateException("Naresh Court decision phase is not active.")
                }

                val isCallerSameAsPicker = room.usedTrumpPicker && room.bidderUid == uid
                val mySecret = if (isCallerSameAsPicker) {
                    tx.get(roomRef.collection("trumpSecret").document(uid)).toObject(
                        TrumpSecret::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
                val hasJokerInPickerSecret = isCallerSameAsPicker && mySecret?.pickedCardIsJoker == true
                if (!myHand.hasJoker && !hasJokerInPickerSecret) {
                    throw IllegalStateException("Only the Joker holder can make the Naresh Court decision.")
                }

                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                if (chooseNareshCourt) {
                    if (isCallerSameAsPicker && mySecret?.pickedCard != null) {
                        val restoredCard = mySecret.pickedCard
                        val restoredCards = if (myHand.cards.any { it.id == restoredCard.id }) {
                            myHand.cards
                        } else {
                            CourtPieceEngine.sortHandForDisplay(myHand.cards + restoredCard)
                        }
                        val updatedSeats = room.seats.map { seat ->
                            if (seat.uid == uid) seat.copy(handCount = restoredCards.size) else seat
                        }.map { it.toMap() }

                        tx.update(
                            handRef,
                            mapOf(
                                "cards" to restoredCards.map { it.toMap() },
                                "handCount" to restoredCards.size,
                                "hasJoker" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            roomRef.collection("trumpSecret").document(uid),
                            mapOf(
                                "trumpOption" to TrumpOption.NONE.name,
                                "pickedCard" to null,
                                "pickedCardIsJoker" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            roomRef,
                            mapOf(
                                "phase" to "TRICK_PLAYING",
                                "seats" to updatedSeats,
                                "usedTrumpPicker" to false,
                                "nareshCourt" to true,
                                "finalBid" to "",
                                "finalBidTarget" to 8,
                                "bidderSeatIndex" to mySeat.seatIndex,
                                "bidderUid" to uid,
                                "trumpSuit" to CardSuit.NONE.name,
                                "trumpRevealed" to false,
                                "revealedThisTrickByCaller" to false,
                                "currentTurnSeatIndex" to mySeat.seatIndex,
                                "currentTurnUid" to uid,
                                "statusMessage" to "${mySeat.displayName} declared Naresh Court (solo vs opponents)! Must lead Trick 1 with the Joker.",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else if (room.usedTrumpPicker && room.bidderUid.isNotBlank()) {
                        // Another player with Joker declared Naresh Court while original bidder reserved a suit card.
                        // Temporarily enter NARESH_COURT_RESTORE so original picker restores their reserved card privately.
                        tx.update(
                            roomRef,
                            mapOf(
                                "phase" to "NARESH_COURT_RESTORE",
                                "nareshCourt" to true,
                                "finalBid" to "",
                                "finalBidTarget" to 8,
                                "trumpRevealerSeatIndex" to room.bidderSeatIndex,
                                "bidderSeatIndex" to mySeat.seatIndex,
                                "bidderUid" to uid,
                                "trumpSuit" to CardSuit.NONE.name,
                                "trumpRevealed" to false,
                                "revealedThisTrickByCaller" to false,
                                "currentTurnSeatIndex" to mySeat.seatIndex,
                                "currentTurnUid" to uid,
                                "statusMessage" to "${mySeat.displayName} declared Naresh Court! Returning reserved card...",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(
                            roomRef,
                            mapOf(
                                "phase" to "TRICK_PLAYING",
                                "nareshCourt" to true,
                                "finalBid" to "",
                                "finalBidTarget" to 8,
                                "bidderSeatIndex" to mySeat.seatIndex,
                                "bidderUid" to uid,
                                "trumpSuit" to CardSuit.NONE.name,
                                "trumpRevealed" to false,
                                "revealedThisTrickByCaller" to false,
                                "currentTurnSeatIndex" to mySeat.seatIndex,
                                "currentTurnUid" to uid,
                                "statusMessage" to "${mySeat.displayName} declared Naresh Court (solo vs opponents)! Must lead Trick 1 with the Joker.",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    val firstLeaderSeat = CourtPieceEngine.nextAnticlockwiseSeat(room.bidderSeatIndex, room.playerCount)
                    val firstLeaderUid = room.seats.firstOrNull { it.seatIndex == firstLeaderSeat }?.uid.orEmpty()
                    val firstLeaderName = room.seats.firstOrNull { it.seatIndex == firstLeaderSeat }?.displayName ?: "Player"
                    tx.update(
                        roomRef,
                        mapOf(
                            "phase" to "TRICK_PLAYING",
                            "nareshCourt" to false,
                            "currentTurnSeatIndex" to firstLeaderSeat,
                            "currentTurnUid" to firstLeaderUid,
                            "statusMessage" to "Naresh Court passed. $firstLeaderName leads Trick 1.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeNareshCourtPickerRestore(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction
                if (room.phase != "NARESH_COURT_RESTORE") return@runTransaction

                val pickerSeatIndex = room.trumpRevealerSeatIndex
                val pickerSeat = room.seats.firstOrNull { it.seatIndex == pickerSeatIndex } ?: return@runTransaction
                val pickerUid = pickerSeat.uid
                if (uid != pickerUid && uid != room.hostUid) return@runTransaction

                val pickerHandRef = roomRef.collection("playerHands").document(pickerUid)
                val restoredCards = if (uid == pickerUid) {
                    val pickerHand = tx.get(pickerHandRef).toObject(
                        PlayerHand::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@runTransaction
                    val secretRef = roomRef.collection("trumpSecret").document(pickerUid)
                    val secret = tx.get(secretRef).toObject(
                        TrumpSecret::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val card = secret?.pickedCard
                    if (card != null && pickerHand.cards.none { it.id == card.id }) {
                        CourtPieceEngine.sortHandForDisplay(pickerHand.cards + card)
                    } else {
                        pickerHand.cards
                    }
                } else {
                    // Host fallback using host's dealerPool if original picker went offline (no get on pickerHandRef needed)
                    val pool = tx.get(roomRef.collection("dealerPool").document(room.hostUid)).toObject(
                        DealerPool::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    pool?.remainingByUid?.get(pickerUid).orEmpty()
                }
                if (restoredCards.isEmpty()) return@runTransaction

                val updatedSeats = room.seats.map { seat ->
                    if (seat.uid == pickerUid) seat.copy(handCount = restoredCards.size) else seat
                }.map { it.toMap() }

                tx.update(
                    pickerHandRef,
                    mapOf(
                        "cards" to restoredCards.map { it.toMap() },
                        "handCount" to restoredCards.size,
                        "jokerInFirstFive" to restoredCards.any { it.joker },
                        "hasJoker" to restoredCards.any { it.joker },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "phase" to GamePhase.TRICK_PLAYING.name,
                        "seats" to updatedSeats,
                        "usedTrumpPicker" to false,
                        "trumpRevealerSeatIndex" to -1,
                        "statusMessage" to "${room.seats.firstOrNull { it.uid == room.bidderUid }?.displayName ?: "Joker Holder"} declared Naresh Court! Must lead Trick 1 with the Joker.",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revealTrump(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val handRef = roomRef.collection("playerHands").document(uid)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")
                val myHand = tx.get(handRef).toObject(
                    PlayerHand::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Private hand missing.")

                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                val preCheckState = roomToEngineState(
                    room = room,
                    mySeatIndex = mySeat.seatIndex,
                    myCards = myHand.cards,
                    overrideHiddenTrump = TrumpOption.NONE
                )
                if (!CourtPieceEngine.canRevealTrump(preCheckState, mySeat.seatIndex)) {
                    throw IllegalArgumentException(
                        "Trump can only be revealed on your turn when unable to follow the led suit."
                    )
                }

                val callerUid = room.bidderUid.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Trump caller is missing for this hand.")
                val secretRef = roomRef.collection("trumpSecret").document(callerUid)
                val secret = tx.get(secretRef).toObject(
                    TrumpSecret::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Trump secret not found.")

                val hiddenOption = TrumpOption.fromRaw(secret.trumpOption)
                val reservedPickerCard = secret.pickedCard
                val engineState = roomToEngineState(
                    room = room,
                    mySeatIndex = mySeat.seatIndex,
                    myCards = myHand.cards,
                    overrideHiddenTrump = hiddenOption,
                    overridePickedTrumpCard = reservedPickerCard
                )

                when (val result = CourtPieceEngine.revealTrump(engineState, mySeat.seatIndex)) {
                    is EngineResult.InvalidMove -> throw IllegalArgumentException(result.message)
                    is EngineResult.Success -> {
                        val next = result.state
                        // Rule 1 strict scope: completedTrickCards ONLY (NEVER currentTrick)
                        val playedCards = room.completedTrickCards
                        val bidderTeamHoldsReservedSuit = room.usedTrumpPicker &&
                            CourtPieceEngine.teamForSeat(room.bidderSeatIndex) != mySeat.teamIndex &&
                            reservedPickerCard != null &&
                            !reservedPickerCard.joker &&
                            reservedPickerCard.cardSuit() == hiddenOption.suit
                        val checkRequired = CourtPieceEngine.isTrumpSuitDisqualificationEligible(
                            hiddenTrump = hiddenOption,
                            isNareshCourt = room.nareshCourt
                        ) && !CourtPieceEngine.hasOpponentPlayedTrumpSuit(
                            playedCards = playedCards,
                            revealerSeatIndex = mySeat.seatIndex,
                            trumpSuit = hiddenOption.suit
                        ) && !bidderTeamHoldsReservedSuit

                        val updates = if (checkRequired) {
                            mapOf(
                                "phase" to GamePhase.TRUMP_REVEAL_CHECK.name,
                                "trumpSuit" to hiddenOption.name,
                                "trumpRevealed" to true,
                                "revealedThisTrickByCaller" to true,
                                "trumpRevealerSeatIndex" to mySeat.seatIndex,
                                "trumpRevealChecks" to emptyMap<String, Boolean>(),
                                "revealedPickerCard" to reservedPickerCard?.toMap(),
                                "trumpPickerAutoPlayOnReturn" to false,
                                "statusMessage" to "${mySeat.displayName} revealed trump: ${hiddenOption.label}! Verifying opponent hands...",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        } else if (room.usedTrumpPicker && reservedPickerCard != null) {
                            mapOf(
                                "phase" to GamePhase.TRUMP_PICKER_REVEAL.name,
                                "trumpSuit" to hiddenOption.name,
                                "trumpRevealed" to true,
                                "revealedThisTrickByCaller" to true,
                                "trumpRevealerSeatIndex" to mySeat.seatIndex,
                                "trumpRevealChecks" to emptyMap<String, Boolean>(),
                                "revealedPickerCard" to reservedPickerCard.toMap(),
                                "trumpPickerAutoPlayOnReturn" to false,
                                "statusMessage" to next.statusMessage,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        } else {
                            mapOf(
                                "trumpSuit" to hiddenOption.name,
                                "trumpRevealed" to true,
                                "revealedThisTrickByCaller" to next.revealedThisTrickByCaller,
                                "trumpRevealerSeatIndex" to mySeat.seatIndex,
                                "trumpRevealChecks" to emptyMap<String, Boolean>(),
                                "statusMessage" to next.statusMessage,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        tx.update(roomRef, updates)
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitTrumpRevealCheck(
        roomId: String,
        offlineTargetUid: String? = null
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val checkUid = offlineTargetUid ?: uid
            val handRef = if (offlineTargetUid == null) {
                roomRef.collection("playerHands").document(uid)
            } else {
                null
            }
            val poolRef = if (offlineTargetUid != null) {
                roomRef.collection("dealerPool").document(uid)
            } else {
                null
            }

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction

                if (room.phase != GamePhase.TRUMP_REVEAL_CHECK.name) {
                    return@runTransaction
                }

                val revealedOption = TrumpOption.fromRaw(room.trumpSuit)
                val revealerSeatIndex = room.trumpRevealerSeatIndex
                val afterContinuePhase = if (room.usedTrumpPicker && room.revealedPickerCard != null) {
                    GamePhase.TRUMP_PICKER_REVEAL.name
                } else {
                    GamePhase.TRICK_PLAYING.name
                }
                if (!CourtPieceEngine.isTrumpSuitDisqualificationEligible(revealedOption, room.nareshCourt) ||
                    revealerSeatIndex !in 0 until room.playerCount
                ) {
                    tx.update(
                        roomRef,
                        mapOf(
                            "phase" to afterContinuePhase,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }

                val revealerTeam = CourtPieceEngine.teamForSeat(revealerSeatIndex)
                val checkSeat = room.seats.firstOrNull { it.uid == checkUid } ?: return@runTransaction
                if (checkSeat.teamIndex == revealerTeam) {
                    return@runTransaction
                }

                val hasTrumpInHand = if (offlineTargetUid != null) {
                    if (room.hostUid != uid) return@runTransaction
                    val pool = poolRef?.let {
                        tx.get(it).toObject(
                            DealerPool::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } ?: return@runTransaction
                    val initialCards = pool.remainingByUid[checkUid].orEmpty()
                    val playedIds = (room.completedTrickCards + room.currentTrick).map { tc -> tc.card.id }.toSet()
                    val currentCards = initialCards.filterNot { card -> card.id in playedIds }
                    currentCards.any { card -> !card.joker && card.cardSuit() == revealedOption.suit }
                } else {
                    val myHand = handRef?.let {
                        tx.get(it).toObject(
                            PlayerHand::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } ?: return@runTransaction
                    myHand.cards.any { card -> !card.joker && card.cardSuit() == revealedOption.suit }
                }

                val updatedChecks = room.trumpRevealChecks + (checkUid to hasTrumpInHand)
                // Rule 1 strict scope: completedTrickCards ONLY (NEVER currentTrick)
                val opponentPlayedEarlier = CourtPieceEngine.hasOpponentPlayedTrumpSuit(
                    playedCards = room.completedTrickCards,
                    revealerSeatIndex = revealerSeatIndex,
                    trumpSuit = revealedOption.suit
                )
                val bidderReservedCountsForOpponent = room.usedTrumpPicker &&
                    room.bidderSeatIndex >= 0 &&
                    (room.bidderSeatIndex % 2) != revealerTeam &&
                    room.revealedPickerCard != null &&
                    !room.revealedPickerCard.joker &&
                    room.revealedPickerCard.cardSuit() == revealedOption.suit
                val revealerName = room.seats.firstOrNull { it.seatIndex == revealerSeatIndex }
                    ?.displayName
                    ?.ifBlank { CourtPieceEngine.seatCode(revealerSeatIndex, room.playerCount) }
                    ?: CourtPieceEngine.seatCode(revealerSeatIndex, room.playerCount)
                val opponentSeats = room.seats.filter { it.teamIndex != revealerTeam }

                if (hasTrumpInHand || opponentPlayedEarlier || bidderReservedCountsForOpponent || updatedChecks.values.any { it }) {
                    tx.update(
                        roomRef,
                        mapOf(
                            "phase" to afterContinuePhase,
                            "trumpRevealChecks" to updatedChecks,
                            "statusMessage" to "$revealerName revealed trump: ${revealedOption.label}!",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (opponentSeats.isNotEmpty() && opponentSeats.all { updatedChecks[it.uid] == false }) {
                    val msg = "Trump Disqualification! $revealerName revealed ${revealedOption.label}, and no opponent holds or has played any ${revealedOption.label} cards. No points awarded."
                    val revealerUid = room.seats.firstOrNull { it.seatIndex == revealerSeatIndex }?.uid.orEmpty()
                    val dqUpdates = mutableMapOf<String, Any?>(
                        "phase" to if (room.isSingleHandMode) GamePhase.MATCH_OVER.name else GamePhase.HAND_FINISHED.name,
                        "revealedThisTrickByCaller" to false,
                        "trumpPickerAutoPlayOnReturn" to false,
                        "trumpRevealChecks" to updatedChecks,
                        "lastHandOutcome" to HandOutcome.DISQUALIFIED_TRUMP_REVEAL.name,
                        "lastHandMessage" to msg,
                        "statusMessage" to msg,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (room.isSingleHandMode) {
                        dqUpdates["disqualifierUid"] = revealerUid
                        dqUpdates["winningTeam"] = 1 - revealerTeam
                    }
                    tx.update(roomRef, dqUpdates)
                } else {
                    tx.update(
                        roomRef,
                        mapOf(
                            "trumpRevealChecks" to updatedChecks,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun playCard(roomId: String, card: PlayingCard): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val handRef = roomRef.collection("playerHands").document(uid)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")
                val myHand = tx.get(handRef).toObject(
                    PlayerHand::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Private hand missing.")

                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                val shouldCheckSecret = !room.nareshCourt &&
                    !room.trumpRevealed &&
                    room.bidderUid.isNotBlank() &&
                    (room.bidderUid == uid ||
                        (card.joker && room.currentTrick.isNotEmpty() && room.currentTurnUid == uid))

                val secret = if (shouldCheckSecret) {
                    val secretRef = roomRef.collection("trumpSecret").document(room.bidderUid)
                    tx.get(secretRef).toObject(
                        TrumpSecret::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
                val hiddenOption = if (secret != null) {
                    TrumpOption.fromRaw(secret.trumpOption)
                } else {
                    TrumpOption.fromRaw(room.trumpSuit)
                }

                // If another player is playing and Trump Picker is still unrevealed, supply a non-null
                // placeholder so CourtPieceEngine suppresses early failure & final-joker disqualification
                // without peeking at the secret card identity.
                val reservedPickerForEngine = when {
                    !room.usedTrumpPicker || room.nareshCourt || room.trumpRevealed -> null
                    room.bidderUid == uid -> secret?.pickedCard
                    else -> PlayingCard(id = "RESERVED_PICKER_PLACEHOLDER", suit = CardSuit.NONE.name, rank = "?", joker = false)
                }

                val engineState = roomToEngineState(
                    room = room,
                    mySeatIndex = mySeat.seatIndex,
                    myCards = myHand.cards,
                    overrideHiddenTrump = hiddenOption,
                    overridePickedTrumpCard = reservedPickerForEngine
                )

                when (val result = CourtPieceEngine.playCard(engineState, mySeat.seatIndex, card.id)) {
                    is EngineResult.InvalidMove -> throw IllegalArgumentException(result.message)
                    is EngineResult.Success -> {
                        val next = result.state
                        val updatedMyCards = next.handForSeat(mySeat.seatIndex)
                        val updatedSeats = room.seats.map { seat ->
                            if (seat.uid == uid) seat.copy(handCount = updatedMyCards.size) else seat
                        }.map { it.toMap() }

                        val nextTurnUid = room.seats.firstOrNull { it.seatIndex == next.currentTurnSeatIndex }?.uid.orEmpty()
                        val publishedTrumpSuit = if (next.trumpRevealed && hiddenOption != TrumpOption.NONE) {
                            hiddenOption.name
                        } else {
                            room.trumpSuit
                        }

                        // If engine auto-triggered Trick 8 reveal when turn arrived on 0-card selector:
                        val engineHitTrick8Auto = room.usedTrumpPicker &&
                            !room.nareshCourt &&
                            !room.trumpRevealed &&
                            (next.phase == GamePhase.TRUMP_PICKER_REVEAL ||
                                (next.phase == GamePhase.HAND_FINISHED &&
                                    next.lastHandSummary?.outcome == HandOutcome.DISQUALIFIED_TRUMP_REVEAL))

                        val finalUpdates = mutableMapOf<String, Any?>(
                            "phase" to next.phase.name,
                            "seats" to updatedSeats,
                            "currentTurnSeatIndex" to next.currentTurnSeatIndex,
                            "currentTurnUid" to nextTurnUid,
                            "nextTrickLeaderSeatIndex" to next.nextTrickLeaderSeatIndex,
                            "trumpSuit" to publishedTrumpSuit,
                            "trumpRevealed" to next.trumpRevealed,
                            "revealedThisTrickByCaller" to next.revealedThisTrickByCaller,
                            "revealedPickerCard" to next.revealedPickerCard?.toMap(),
                            "trumpPickerAutoPlayOnReturn" to next.trumpPickerAutoPlayOnReturn,
                            "teamATricks" to next.teamATricks,
                            "teamBTricks" to next.teamBTricks,
                            "currentTrick" to next.currentTrick.map { it.toMap() },
                            "lastCompletedTrick" to next.lastCompletedTrick.map { it.toMap() },
                            "completedTrickCards" to next.completedTricks.flatten().map { it.toMap() },
                            "lastTrickWinnerSeatIndex" to (next.lastTrickWinnerSeatIndex ?: -1),
                            "normalPenaltyA" to next.normalPenaltyA,
                            "normalPenaltyB" to next.normalPenaltyB,
                            "courtPenaltyA" to next.courtPenaltyA,
                            "courtPenaltyB" to next.courtPenaltyB,
                            "winningTeam" to (next.winningTeam ?: -1),
                            "lastHandOutcome" to (next.lastHandSummary?.outcome?.name ?: room.lastHandOutcome),
                            "lastHandMessage" to (next.lastHandSummary?.message ?: room.lastHandMessage),
                            "personalTricksByUid" to next.personalTricksWon.mapNotNull { (seatIdx, count) ->
                                room.seats.firstOrNull { it.seatIndex == seatIdx }?.uid?.let { it to count }
                            }.toMap(),
                            "disqualifierUid" to (if (next.disqualifierSeatIndex >= 0) {
                                room.seats.firstOrNull { it.seatIndex == next.disqualifierSeatIndex }?.uid.orEmpty()
                            } else room.disqualifierUid),
                            "statusMessage" to next.statusMessage,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )

                        if (engineHitTrick8Auto) {
                            if (room.bidderUid == uid && secret?.pickedCard != null) {
                                // Selector themselves played card 7 and led Trick 8 with 0 cards left.
                                val picked = secret.pickedCard
                                val isSuitTrump = CourtPieceEngine.isTrumpSuitDisqualificationEligible(hiddenOption, false)
                                val playedEarlier = CourtPieceEngine.hasOpponentPlayedTrumpSuit(
                                    playedCards = next.completedTricks.flatten(),
                                    revealerSeatIndex = room.bidderSeatIndex,
                                    trumpSuit = hiddenOption.suit
                                )
                                finalUpdates["revealedPickerCard"] = picked.toMap()
                                finalUpdates["trumpPickerAutoPlayOnReturn"] = true
                                finalUpdates["trumpSuit"] = hiddenOption.name
                                finalUpdates["trumpRevealed"] = true
                                finalUpdates["revealedThisTrickByCaller"] = false
                                finalUpdates["trumpRevealerSeatIndex"] = room.bidderSeatIndex
                                if (isSuitTrump && !playedEarlier) {
                                    // Verify online opponent hands before concluding Rule 1!
                                    finalUpdates["phase"] = GamePhase.TRUMP_REVEAL_CHECK.name
                                    finalUpdates["trumpRevealChecks"] = emptyMap<String, Boolean>()
                                    finalUpdates["lastHandOutcome"] = ""
                                    finalUpdates["lastHandMessage"] = ""
                                    finalUpdates["statusMessage"] = "Final trick! Revealing ${picked.rank}${picked.cardSuit().symbol} and checking opponent hands..."
                                } else {
                                    finalUpdates["phase"] = GamePhase.TRUMP_PICKER_REVEAL.name
                                }
                            } else {
                                // Another player ended Turn 7 or played Trick 8 leading up to 0-card selector -> defer reading secret to Trick 8 auto-reveal phase!
                                finalUpdates["phase"] = "TRICK_8_PICKER_AUTO_REVEAL"
                                finalUpdates["trumpRevealed"] = false
                                finalUpdates["revealedThisTrickByCaller"] = false
                                finalUpdates["lastHandOutcome"] = ""
                                finalUpdates["lastHandMessage"] = ""
                                finalUpdates["statusMessage"] = "Final trick! Waiting to auto-reveal hidden trump card..."
                            }
                        }

                        tx.update(
                            handRef,
                            mapOf(
                                "cards" to updatedMyCards.map { it.toMap() },
                                "handCount" to updatedMyCards.size,
                                "hasJoker" to updatedMyCards.any { it.joker },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(roomRef, finalUpdates)
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun triggerTrick8PickerAutoReveal(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction
                if (room.phase != "TRICK_8_PICKER_AUTO_REVEAL") return@runTransaction
                if (uid != room.bidderUid && uid != room.hostUid) return@runTransaction

                val secret = tx.get(roomRef.collection("trumpSecret").document(room.bidderUid)).toObject(
                    TrumpSecret::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction
                val picked = secret.pickedCard ?: return@runTransaction
                val hiddenOption = TrumpOption.fromRaw(secret.trumpOption)
                val isSuitTrump = CourtPieceEngine.isTrumpSuitDisqualificationEligible(hiddenOption, room.nareshCourt)
                // Rule 1 strict scope: completedTrickCards ONLY (NEVER currentTrick)
                val opponentPlayedEarlier = isSuitTrump && CourtPieceEngine.hasOpponentPlayedTrumpSuit(
                    playedCards = room.completedTrickCards,
                    revealerSeatIndex = room.bidderSeatIndex,
                    trumpSuit = hiddenOption.suit
                )
                val bidderName = room.seats.firstOrNull { it.uid == room.bidderUid }?.displayName ?: "Bidder"

                if (!room.nareshCourt && room.currentTrick.isEmpty() && picked.joker) {
                    val msg = "Final-card Joker disqualification! $bidderName held only the Joker to lead Trick 8. No points awarded."
                    val bidderTeam = if (room.bidderSeatIndex >= 0) room.bidderSeatIndex % 2 else 0
                    val dqUpdates = mutableMapOf<String, Any?>(
                        "phase" to if (room.isSingleHandMode) GamePhase.MATCH_OVER.name else GamePhase.HAND_FINISHED.name,
                        "trumpSuit" to TrumpOption.JOKER.name,
                        "trumpRevealed" to true,
                        "revealedThisTrickByCaller" to false,
                        "trumpRevealerSeatIndex" to room.bidderSeatIndex,
                        "revealedPickerCard" to null,
                        "trumpPickerAutoPlayOnReturn" to false,
                        "lastHandOutcome" to HandOutcome.DISQUALIFIED_FINAL_JOKER.name,
                        "lastHandMessage" to msg,
                        "statusMessage" to msg,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (room.isSingleHandMode) {
                        dqUpdates["disqualifierUid"] = room.bidderUid
                        dqUpdates["winningTeam"] = 1 - bidderTeam
                    }
                    tx.update(roomRef, dqUpdates)
                } else if (isSuitTrump && !opponentPlayedEarlier) {
                    tx.update(
                        roomRef,
                        mapOf(
                            "phase" to GamePhase.TRUMP_REVEAL_CHECK.name,
                            "trumpSuit" to hiddenOption.name,
                            "trumpRevealed" to true,
                            "revealedThisTrickByCaller" to false,
                            "trumpRevealerSeatIndex" to room.bidderSeatIndex,
                            "trumpRevealChecks" to emptyMap<String, Boolean>(),
                            "revealedPickerCard" to picked.toMap(),
                            "trumpPickerAutoPlayOnReturn" to true,
                            "statusMessage" to "Final trick! $bidderName revealed ${hiddenOption.label}. Verifying opponent hands...",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val cardLabel = if (picked.joker) "Joker" else "${picked.rank}${picked.cardSuit().symbol} (${hiddenOption.label})"
                    tx.update(
                        roomRef,
                        mapOf(
                            "phase" to GamePhase.TRUMP_PICKER_REVEAL.name,
                            "trumpSuit" to hiddenOption.name,
                            "trumpRevealed" to true,
                            "revealedThisTrickByCaller" to false,
                            "trumpRevealerSeatIndex" to room.bidderSeatIndex,
                            "revealedPickerCard" to picked.toMap(),
                            "trumpPickerAutoPlayOnReturn" to true,
                            "statusMessage" to "Final trick! $bidderName automatically reveals $cardLabel.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeTrumpPickerReveal(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction
                if (room.phase != GamePhase.TRUMP_PICKER_REVEAL.name) return@runTransaction
                if (uid != room.bidderUid && uid != room.hostUid) return@runTransaction

                val card = room.revealedPickerCard ?: return@runTransaction
                val bidderUid = room.bidderUid
                val bidderSeatIndex = room.bidderSeatIndex
                if (uid != bidderUid && !(uid == room.hostUid && room.trumpPickerAutoPlayOnReturn)) {
                    return@runTransaction
                }

                val bidderHandRef = roomRef.collection("playerHands").document(bidderUid)
                val currentBidderCards = if (uid == bidderUid) {
                    val bidderHand = tx.get(bidderHandRef).toObject(
                        PlayerHand::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@runTransaction
                    bidderHand.cards
                } else {
                    // On Trick 8 auto-play fallback by host, bidder has 0 cards remaining
                    emptyList()
                }

                val hiddenOption = TrumpOption.fromRaw(room.trumpSuit)
                val engineState = roomToEngineState(
                    room = room,
                    mySeatIndex = bidderSeatIndex,
                    myCards = currentBidderCards,
                    overrideHiddenTrump = hiddenOption
                ).copy(
                    phase = GamePhase.TRUMP_PICKER_REVEAL,
                    revealedPickerCard = card,
                    trumpPickerAutoPlayOnReturn = room.trumpPickerAutoPlayOnReturn
                )

                when (val result = CourtPieceEngine.completeTrumpPickerReveal(engineState)) {
                    is EngineResult.InvalidMove -> throw IllegalArgumentException(result.message)
                    is EngineResult.Success -> {
                        val next = result.state
                        val updatedBidderCards = next.handForSeat(bidderSeatIndex)
                        val updatedSeats = room.seats.map { seat ->
                            if (seat.uid == bidderUid) seat.copy(handCount = updatedBidderCards.size) else seat
                        }.map { it.toMap() }
                        val nextTurnUid = room.seats.firstOrNull { it.seatIndex == next.currentTurnSeatIndex }?.uid.orEmpty()

                        if (uid == bidderUid) {
                            tx.update(
                                bidderHandRef,
                                mapOf(
                                    "cards" to updatedBidderCards.map { it.toMap() },
                                    "handCount" to updatedBidderCards.size,
                                    "hasJoker" to updatedBidderCards.any { it.joker },
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        tx.update(
                            roomRef,
                            mapOf(
                                "phase" to next.phase.name,
                                "seats" to updatedSeats,
                                "currentTurnSeatIndex" to next.currentTurnSeatIndex,
                                "currentTurnUid" to nextTurnUid,
                                "nextTrickLeaderSeatIndex" to next.nextTrickLeaderSeatIndex,
                                "revealedThisTrickByCaller" to next.revealedThisTrickByCaller,
                                "revealedPickerCard" to null,
                                "trumpPickerAutoPlayOnReturn" to false,
                                "teamATricks" to next.teamATricks,
                                "teamBTricks" to next.teamBTricks,
                                "currentTrick" to next.currentTrick.map { it.toMap() },
                                "lastCompletedTrick" to next.lastCompletedTrick.map { it.toMap() },
                                "completedTrickCards" to next.completedTricks.flatten().map { it.toMap() },
                                "lastTrickWinnerSeatIndex" to (next.lastTrickWinnerSeatIndex ?: -1),
                                "normalPenaltyA" to next.normalPenaltyA,
                                "normalPenaltyB" to next.normalPenaltyB,
                                "courtPenaltyA" to next.courtPenaltyA,
                                "courtPenaltyB" to next.courtPenaltyB,
                                "winningTeam" to (next.winningTeam ?: -1),
                                "lastHandOutcome" to (next.lastHandSummary?.outcome?.name ?: room.lastHandOutcome),
                                "lastHandMessage" to (next.lastHandSummary?.message ?: room.lastHandMessage),
                                "personalTricksByUid" to next.personalTricksWon.mapNotNull { (seatIdx, count) ->
                                    room.seats.firstOrNull { it.seatIndex == seatIdx }?.uid?.let { it to count }
                                }.toMap(),
                                "disqualifierUid" to (if (next.disqualifierSeatIndex >= 0) {
                                    room.seats.firstOrNull { it.seatIndex == next.disqualifierSeatIndex }?.uid.orEmpty()
                                } else room.disqualifierUid),
                                "statusMessage" to next.statusMessage,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declareFinalJokerDisqualification(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val handRef = roomRef.collection("playerHands").document(uid)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction
                val myHand = tx.get(handRef).toObject(
                    PlayerHand::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction

                // Reserved Trump Picker card transitions through TRICK_8_PICKER_AUTO_REVEAL for the bidder
                if (room.usedTrumpPicker && !room.trumpRevealed && room.bidderUid == uid) {
                    return@runTransaction
                }

                if (room.phase != "TRICK_PLAYING" ||
                    room.currentTurnUid != uid ||
                    room.currentTrick.isNotEmpty() ||
                    (room.teamATricks + room.teamBTricks) != 7 ||
                    myHand.cards.size != 1 ||
                    !myHand.cards.first().joker
                ) {
                    return@runTransaction
                }

                val seatObj = room.seats.firstOrNull { it.uid == uid }
                val seatName = seatObj?.displayName ?: "Joker Holder"
                val seatTeam = seatObj?.teamIndex ?: 0
                val msg = "Final-card Joker disqualification! $seatName held only the Joker to lead Trick 8. No points awarded."
                val dqUpdates = mutableMapOf<String, Any?>(
                    "phase" to if (room.isSingleHandMode) GamePhase.MATCH_OVER.name else GamePhase.HAND_FINISHED.name,
                    "lastHandOutcome" to HandOutcome.DISQUALIFIED_FINAL_JOKER.name,
                    "lastHandMessage" to msg,
                    "statusMessage" to msg,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (room.isSingleHandMode) {
                    dqUpdates["disqualifierUid"] = uid
                    dqUpdates["winningTeam"] = 1 - seatTeam
                }
                tx.update(roomRef, dqUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMidHandBid(roomId: String, raisedBid: BidLevel?): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)

            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(
                    GameRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room not found.")

                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                val reservedPlaceholder = if (room.usedTrumpPicker && !room.nareshCourt && !room.trumpRevealed) {
                    PlayingCard(id = "RESERVED_PICKER_PLACEHOLDER", suit = CardSuit.NONE.name, rank = "?", joker = false)
                } else {
                    null
                }
                val engineState = roomToEngineState(
                    room = room,
                    mySeatIndex = mySeat.seatIndex,
                    myCards = emptyList(),
                    overridePickedTrumpCard = reservedPlaceholder
                )
                when (val result = CourtPieceEngine.submitMidHandBid(engineState, mySeat.seatIndex, raisedBid)) {
                    is EngineResult.InvalidMove -> throw IllegalArgumentException(result.message)
                    is EngineResult.Success -> {
                        val next = result.state
                        val nextTurnUid = room.seats.firstOrNull { it.seatIndex == next.currentTurnSeatIndex }?.uid.orEmpty()
                        tx.update(
                            roomRef,
                            mapOf(
                                "phase" to next.phase.name,
                                "finalBid" to (next.finalBid?.name ?: ""),
                                "finalBidTarget" to next.finalBidTarget,
                                "currentTurnSeatIndex" to next.currentTurnSeatIndex,
                                "currentTurnUid" to nextTurnUid,
                                "normalPenaltyA" to next.normalPenaltyA,
                                "normalPenaltyB" to next.normalPenaltyB,
                                "courtPenaltyA" to next.courtPenaltyA,
                                "courtPenaltyB" to next.courtPenaltyB,
                                "winningTeam" to (next.winningTeam ?: -1),
                                "lastHandOutcome" to (next.lastHandSummary?.outcome?.name ?: room.lastHandOutcome),
                                "lastHandMessage" to (next.lastHandSummary?.message ?: room.lastHandMessage),
                                "midHandRaised" to next.midHandRaised,
                                "personalHighestBidByUid" to next.highestPersonalBidBySeat.mapNotNull { (seatIdx, b) ->
                                    room.seats.firstOrNull { it.seatIndex == seatIdx }?.uid?.let { it to b.name }
                                }.toMap(),
                                "statusMessage" to next.statusMessage,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendHeartbeat(roomId: String, online: Boolean): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val status = if (online) "ONLINE" else "OFFLINE"
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "connectionStates.$uid" to status,
                    "heartbeats.$uid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val userRef = db.collection("users").document(uid)

            val roomSnap = roomRef.get().await()
            val room = roomSnap.toObject(
                GameRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            if (room != null) {
                try {
                    roomRef.collection("voiceStreams").document(uid).delete().await()
                } catch (_: Exception) {
                }
                if (room.hostUid == uid && room.memberUids.size <= 1) {
                    val codeRef = db.collection("roomCodes").document(room.roomCode)
                    val batch = db.batch()
                    batch.delete(roomRef)
                    batch.delete(codeRef)
                    batch.update(
                        userRef,
                        mapOf(
                            "activeRoomId" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                } else if (room.status == "WAITING" && room.hostUid != uid) {
                    db.runTransaction { tx ->
                        val latest = tx.get(roomRef).toObject(
                            GameRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@runTransaction
                        val remainingMembers = latest.memberUids.filterNot { it == uid }
                        val remainingSeats = latest.seats.filterNot { it.uid == uid }.map { it.toMap() }
                        val remainingStates = latest.connectionStates.filterKeys { it != uid }
                        val remainingHeartbeats = latest.heartbeats.filterKeys { it != uid }
                        tx.update(
                            roomRef,
                            mapOf(
                                "memberUids" to remainingMembers,
                                "seats" to remainingSeats,
                                "connectionStates" to remainingStates,
                                "heartbeats" to remainingHeartbeats,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }.await()
                    userRef.update(
                        mapOf(
                            "activeRoomId" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    roomRef.update(
                        mapOf(
                            "connectionStates.$uid" to "OFFLINE",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closeRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val snap = roomRef.get().await()
            val room = snap.toObject(
                GameRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(Unit)

            if (room.hostUid != uid) {
                return Result.failure(IllegalStateException("Only the host can close the table."))
            }

            val codeRef = db.collection("roomCodes").document(room.roomCode)
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "status" to "FINISHED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                codeRef,
                mapOf(
                    "status" to "CLOSED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "activeRoomId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun roomToEngineState(
        room: GameRoom,
        mySeatIndex: Int,
        myCards: List<PlayingCard>,
        overrideHiddenTrump: TrumpOption? = null,
        overridePickedTrumpCard: PlayingCard? = null
    ): CourtPieceGameState {
        val handsMap = room.seats.associate { seat ->
            if (seat.seatIndex == mySeatIndex) {
                seat.seatIndex to myCards
            } else {
                // Placeholder count for other players without ever exposing their real cards
                seat.seatIndex to List(seat.handCount) { idx ->
                    PlayingCard(id = "HIDDEN_${seat.seatIndex}_$idx", suit = CardSuit.NONE.name, rank = "0", joker = false)
                }
            }
        }
        val trump = overrideHiddenTrump ?: TrumpOption.fromRaw(room.trumpSuit)
        return CourtPieceGameState(
            playerCount = room.playerCount,
            seats = room.seats.sortedBy { it.seatIndex },
            handNumber = room.handNumber,
            redealCount = room.redealCount,
            phase = GamePhase.fromRaw(room.phase),
            dealerSeatIndex = room.dealerSeatIndex,
            currentTurnSeatIndex = room.currentTurnSeatIndex,
            nextTrickLeaderSeatIndex = room.nextTrickLeaderSeatIndex,
            hands = handsMap,
            passedAuctionSeats = room.passedAuctionSeats.toSet(),
            highestBid = BidLevel.fromRaw(room.highestBid),
            highestBidderSeatIndex = room.highestBidderSeatIndex.takeIf { it >= 0 },
            finalBid = BidLevel.fromRaw(room.finalBid),
            finalBidTarget = room.finalBidTarget,
            bidderSeatIndex = room.bidderSeatIndex,
            hiddenTrump = trump,
            trumpRevealed = room.trumpRevealed,
            revealedThisTrickByCaller = room.revealedThisTrickByCaller,
            usedTrumpPicker = room.usedTrumpPicker,
            pickedTrumpCard = overridePickedTrumpCard,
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
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().ifBlank { "Player" }.take(40)

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
