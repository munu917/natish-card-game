package com.example.data.repository

import com.example.data.model.FriendEdge
import com.example.data.model.FriendRequest
import com.example.data.model.FriendRequestStatus
import com.example.data.model.InviteKind
import com.example.data.model.MatchmakingConstants
import com.example.data.model.PlayerCodeLookup
import com.example.data.model.PublicPlayerProfile
import com.example.data.model.ReportReason
import com.example.data.model.RoomInvite
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Handles player codes (`NT-XXXXXX`), presence, friend requests, friends list,
 * blocking, reporting, and room/party invitations.
 *
 * NOTE: Cross-user symmetric friend edge creation on ACCEPT is executed authoritatively
 * in `functions/src/index.ts` (`respondFriendRequest`) once deployed on Blaze billing.
 */
class SocialRepository(private val db: FirebaseFirestore) {

    private val publicProfiles = db.collection("publicProfiles")
    private val playerCodes = db.collection("playerCodes")
    private val friendRequests = db.collection("friendRequests")
    private val invites = db.collection("roomInvites")
    private val reports = db.collection("reports")
    private val users = db.collection("users")

    suspend fun ensurePublicProfile(
        uid: String,
        displayName: String,
        avatarIndex: Int,
        online: Boolean = true,
        currentMode: String = "LOBBY"
    ): Result<PublicPlayerProfile> = runCatching {
        val profileRef = publicProfiles.document(uid)
        val snap = profileRef.get().await()
        if (snap.exists()) {
            val existing = snap.toObject(PublicPlayerProfile::class.java)
            if (existing != null && existing.playerCode.isNotBlank()) {
                profileRef.update(
                    mapOf(
                        "displayName" to displayName.trim().take(40).ifBlank { existing.displayName },
                        "avatarIndex" to avatarIndex.coerceIn(0, 11),
                        "online" to online,
                        "currentMode" to currentMode,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return@runCatching existing.copy(
                    displayName = displayName.trim().take(40).ifBlank { existing.displayName },
                    avatarIndex = avatarIndex.coerceIn(0, 11),
                    online = online,
                    currentMode = currentMode
                )
            }
        }

        // Generate a collision-checked deterministic-preferred NT-XXXXXX code
        var chosenCode = MatchmakingConstants.generatePlayerCode(uid.hashCode())
        repeat(5) { attempt ->
            val lookupRef = playerCodes.document(chosenCode)
            val lookupSnap = lookupRef.get().await()
            if (!lookupSnap.exists()) {
                val batch = db.batch()
                batch.set(
                    lookupRef,
                    mapOf(
                        "uid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    profileRef,
                    mapOf(
                        "playerCode" to chosenCode,
                        "displayName" to displayName.trim().take(40).ifBlank { "Royal Player" },
                        "avatarIndex" to avatarIndex.coerceIn(0, 11),
                        "online" to online,
                        "currentMode" to currentMode,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                return@runCatching PublicPlayerProfile(
                    uid = uid,
                    playerCode = chosenCode,
                    displayName = displayName.trim().take(40).ifBlank { "Royal Player" },
                    avatarIndex = avatarIndex.coerceIn(0, 11),
                    online = online,
                    currentMode = currentMode
                )
            }
            chosenCode = MatchmakingConstants.generatePlayerCode(uid.hashCode() + attempt + 1)
        }
        error("Could not reserve a unique Player ID right now. Please try again.")
    }

    suspend fun updatePresence(uid: String, online: Boolean, currentMode: String): Result<Unit> = runCatching {
        publicProfiles.document(uid).update(
            mapOf(
                "online" to online,
                "currentMode" to currentMode,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun lookupByPlayerCode(rawCode: String): Result<PublicPlayerProfile?> = runCatching {
        val code = rawCode.trim().uppercase()
        require(MatchmakingConstants.isValidPlayerCode(code)) {
            "Enter a valid Player ID like NT-ABC234."
        }
        val lookup = playerCodes.document(code).get().await().toObject(PlayerCodeLookup::class.java)
            ?: return@runCatching null
        publicProfiles.document(lookup.uid).get().await().toObject(PublicPlayerProfile::class.java)
    }

    fun observeIncomingRequests(uid: String): Flow<List<FriendRequest>> = callbackFlow {
        val reg = friendRequests
            .whereEqualTo("toUid", uid)
            .whereEqualTo("status", FriendRequestStatus.PENDING.name)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(FriendRequest::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFriends(uid: String): Flow<List<FriendEdge>> = callbackFlow {
        val reg = users.document(uid).collection("friends").addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { it.toObject(FriendEdge::class.java) }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeBlockedUids(uid: String): Flow<Set<String>> = callbackFlow {
        val reg = users.document(uid).collection("blocks").addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptySet())
                return@addSnapshotListener
            }
            trySend(snap?.documents?.map { it.id }?.toSet().orEmpty())
        }
        awaitClose { reg.remove() }
    }

    fun observeIncomingInvites(uid: String): Flow<List<RoomInvite>> = callbackFlow {
        val reg = invites
            .whereEqualTo("toUid", uid)
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val now = Timestamp.now()
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(RoomInvite::class.java) }
                    ?.filter { it.expiresAt == null || it.expiresAt.seconds > now.seconds }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendFriendRequestByCode(
        fromProfile: PublicPlayerProfile,
        targetCode: String
    ): Result<String> = runCatching {
        val target = lookupByPlayerCode(targetCode).getOrThrow()
            ?: error("No player found with ID ${targetCode.trim().uppercase()}.")
        require(target.uid != fromProfile.uid) { "You cannot add yourself as a friend." }

        val requestId = MatchmakingConstants.deterministicRequestId(fromProfile.uid, target.uid)
        val reqRef = friendRequests.document(requestId)
        val existing = reqRef.get().await()
        if (existing.exists() && existing.getString("status") == FriendRequestStatus.PENDING.name) {
            error("Friend request already sent to ${target.displayName}.")
        }
        reqRef.set(
            mapOf(
                "fromUid" to fromProfile.uid,
                "toUid" to target.uid,
                "fromName" to fromProfile.displayName.take(40),
                "fromPlayerCode" to fromProfile.playerCode,
                "fromAvatarIndex" to fromProfile.avatarIndex.coerceIn(0, 11),
                "status" to FriendRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        target.displayName
    }

    suspend fun respondToFriendRequest(
        requestId: String,
        accept: Boolean
    ): Result<Unit> = runCatching {
        val nextStatus = if (accept) FriendRequestStatus.ACCEPTED else FriendRequestStatus.REJECTED
        friendRequests.document(requestId).update(
            mapOf(
                "status" to nextStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun removeFriend(uid: String, friendUid: String): Result<Unit> = runCatching {
        users.document(uid).collection("friends").document(friendUid).delete().await()
    }

    suspend fun blockPlayer(uid: String, blockedUid: String, blockedName: String = ""): Result<Unit> = runCatching {
        require(uid != blockedUid) { "You cannot block yourself." }
        val batch = db.batch()
        batch.set(
            users.document(uid).collection("blocks").document(blockedUid),
            mapOf(
                "blockedUid" to blockedUid,
                "displayName" to blockedName.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.delete(users.document(uid).collection("friends").document(blockedUid))
        batch.commit().await()
    }

    suspend fun unblockPlayer(uid: String, blockedUid: String): Result<Unit> = runCatching {
        users.document(uid).collection("blocks").document(blockedUid).delete().await()
    }

    suspend fun submitReport(
        reporterUid: String,
        reportedUid: String,
        reason: ReportReason,
        notes: String,
        roomId: String = ""
    ): Result<Unit> = runCatching {
        require(reporterUid != reportedUid) { "You cannot report yourself." }
        reports.document().set(
            mapOf(
                "reporterUid" to reporterUid,
                "reportedUid" to reportedUid,
                "reason" to reason.name,
                "notes" to notes.trim().take(300),
                "roomId" to roomId.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun sendInvite(
        fromUid: String,
        fromName: String,
        toUid: String,
        kind: InviteKind,
        targetId: String,
        playerCount: Int
    ): Result<Unit> = runCatching {
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + MatchmakingConstants.INVITE_EXPIRY_MINUTES * 60_000L))
        invites.document().set(
            mapOf(
                "fromUid" to fromUid,
                "fromName" to fromName.take(40),
                "toUid" to toUid,
                "kind" to kind.name,
                "targetId" to targetId.take(128),
                "playerCount" to if (playerCount == 6) 6 else 4,
                "status" to "PENDING",
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun respondToInvite(inviteId: String, accept: Boolean): Result<Unit> = runCatching {
        invites.document(inviteId).update(
            "status", if (accept) "ACCEPTED" else "DECLINED"
        ).await()
    }
}
