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

class CourtPieceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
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

    fun observeActiveRooms(userId: String): Flow<List<GameRoom>> = flow {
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

    suspend fun recordSignInSession(defaultName: String, avatarIndex: Int = 0): Result<UserProfile> {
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

    suspend fun ensureUserProfile(defaultName: String, avatarIndex: Int = 0): Result<UserProfile> {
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

    suspend fun updateUserProfile(displayName: String, avatarIndex: Int): Result<Unit> {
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

    suspend fun createRoom(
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

    suspend fun joinRoomByCode(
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

        // Compute full 8-card distribution from engineState.hands (first 5) + engineState.undealtDeck (next 3 anticlockwise)
        val fullHandsMutable = (0 until n).associateWith { engineState.handForSeat(it).toMutableList() }
        var cursor = 0
        repeat(3) {
            var seat = CourtPieceEngine.nextAnticlockwiseSeat(engineState.dealerSeatIndex, n)
            repeat(n) {
                fullHandsMutable.getValue(seat).add(engineState.undealtDeck[cursor++])
                seat = CourtPieceEngine.nextAnticlockwiseSeat(seat, n)
            }
        }

        val fullByUid = seats.associate { seat ->
            seat.uid to CourtPieceEngine.sortHandForDisplay(fullHandsMutable.getValue(seat.seatIndex))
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

        // Store full 8-card hands privately in host-only dealerPool until Step 5 dealing
        val poolRef = roomRef.collection("dealerPool").document(hostUid)
        batch.set(
            poolRef,
            mapOf(
                "roomId" to roomId,
                "hostUid" to hostUid,
                "remainingByUid" to fullByUid.mapValues { (_, list) -> list.map { it.toMap() } },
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
                "nareshCourt" to false,
                "normalPenaltyA" to normalPenaltyA,
                "normalPenaltyB" to normalPenaltyB,
                "courtPenaltyA" to courtPenaltyA,
                "courtPenaltyB" to courtPenaltyB,
                "teamATricks" to 0,
                "teamBTricks" to 0,
                "currentTrick" to emptyList<Map<String, Any>>(),
                "lastCompletedTrick" to emptyList<Map<String, Any>>(),
                "lastTrickWinnerSeatIndex" to -1,
                "winningTeam" to -1,
                "lastHandOutcome" to "",
                "lastHandMessage" to "",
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
                            tx.update(
                                roomRef,
                                mapOf(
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
                            )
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

            // Clear dealerPool immediately once all 8 cards are distributed privately
            batch.update(
                poolRef,
                mapOf(
                    "remainingByUid" to emptyMap<String, Any>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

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
            batch.commit().await()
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
                if (!myHand.hasJoker) {
                    throw IllegalStateException("Only the Joker holder can make the Naresh Court decision.")
                }

                val mySeat = room.seats.firstOrNull { it.uid == uid }
                    ?: throw IllegalStateException("Seat not found.")

                if (chooseNareshCourt) {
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
                val engineState = roomToEngineState(
                    room = room,
                    mySeatIndex = mySeat.seatIndex,
                    myCards = myHand.cards,
                    overrideHiddenTrump = hiddenOption
                )

                when (val result = CourtPieceEngine.revealTrump(engineState, mySeat.seatIndex)) {
                    is EngineResult.InvalidMove -> throw IllegalArgumentException(result.message)
                    is EngineResult.Success -> {
                        val next = result.state
                        tx.update(
                            roomRef,
                            mapOf(
                                "trumpSuit" to hiddenOption.name,
                                "trumpRevealed" to true,
                                "revealedThisTrickByCaller" to next.revealedThisTrickByCaller,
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

                val hiddenOption = if (shouldCheckSecret) {
                    val secretRef = roomRef.collection("trumpSecret").document(room.bidderUid)
                    val secret = tx.get(secretRef).toObject(
                        TrumpSecret::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    TrumpOption.fromRaw(secret?.trumpOption)
                } else {
                    TrumpOption.fromRaw(room.trumpSuit)
                }

                val engineState = roomToEngineState(
                    room = room,
                    mySeatIndex = mySeat.seatIndex,
                    myCards = myHand.cards,
                    overrideHiddenTrump = hiddenOption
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

                        tx.update(
                            handRef,
                            mapOf(
                                "cards" to updatedMyCards.map { it.toMap() },
                                "handCount" to updatedMyCards.size,
                                "hasJoker" to updatedMyCards.any { it.joker },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            roomRef,
                            mapOf(
                                "phase" to next.phase.name,
                                "seats" to updatedSeats,
                                "currentTurnSeatIndex" to next.currentTurnSeatIndex,
                                "currentTurnUid" to nextTurnUid,
                                "nextTrickLeaderSeatIndex" to next.nextTrickLeaderSeatIndex,
                                "trumpSuit" to publishedTrumpSuit,
                                "trumpRevealed" to next.trumpRevealed,
                                "revealedThisTrickByCaller" to next.revealedThisTrickByCaller,
                                "teamATricks" to next.teamATricks,
                                "teamBTricks" to next.teamBTricks,
                                "currentTrick" to next.currentTrick.map { it.toMap() },
                                "lastCompletedTrick" to next.lastCompletedTrick.map { it.toMap() },
                                "lastTrickWinnerSeatIndex" to (next.lastTrickWinnerSeatIndex ?: -1),
                                "normalPenaltyA" to next.normalPenaltyA,
                                "normalPenaltyB" to next.normalPenaltyB,
                                "courtPenaltyA" to next.courtPenaltyA,
                                "courtPenaltyB" to next.courtPenaltyB,
                                "winningTeam" to (next.winningTeam ?: -1),
                                "lastHandOutcome" to (next.lastHandSummary?.outcome?.name ?: room.lastHandOutcome),
                                "lastHandMessage" to (next.lastHandSummary?.message ?: room.lastHandMessage),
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

                if (room.phase != "TRICK_PLAYING" ||
                    room.currentTurnUid != uid ||
                    room.currentTrick.isNotEmpty() ||
                    (room.teamATricks + room.teamBTricks) != 7 ||
                    myHand.cards.size != 1 ||
                    !myHand.cards.first().joker
                ) {
                    return@runTransaction
                }

                val seatName = room.seats.firstOrNull { it.uid == uid }?.displayName ?: "Joker Holder"
                val msg = "Final-card Joker disqualification! $seatName held only the Joker to lead Trick 8. No points awarded."
                tx.update(
                    roomRef,
                    mapOf(
                        "phase" to GamePhase.HAND_FINISHED.name,
                        "lastHandOutcome" to HandOutcome.DISQUALIFIED_FINAL_JOKER.name,
                        "lastHandMessage" to msg,
                        "statusMessage" to msg,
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

                val engineState = roomToEngineState(room, mySeat.seatIndex, emptyList())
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
        overrideHiddenTrump: TrumpOption? = null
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
            isNareshCourt = room.nareshCourt,
            currentTrick = room.currentTrick,
            lastCompletedTrick = room.lastCompletedTrick,
            lastTrickWinnerSeatIndex = room.lastTrickWinnerSeatIndex.takeIf { it >= 0 },
            teamATricks = room.teamATricks,
            teamBTricks = room.teamBTricks,
            normalPenaltyA = room.normalPenaltyA,
            normalPenaltyB = room.normalPenaltyB,
            courtPenaltyA = room.courtPenaltyA,
            courtPenaltyB = room.courtPenaltyB,
            winningTeam = room.winningTeam.takeIf { it >= 0 },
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
