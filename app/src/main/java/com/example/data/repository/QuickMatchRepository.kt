package com.example.data.repository

import com.example.data.model.MatchParty
import com.example.data.model.MatchmakingConstants
import com.example.data.model.QuickMatchQueueEntry
import com.example.data.model.QueueStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Manages Quick Match queue entries and friend parties in Firestore.
 *
 * NOTE: Live cross-player pairing, 30-second bot-fill room creation, and 45-second
 * disconnect-to-bot takeover are implemented in `functions/src/index.ts` and require
 * Blaze billing + manual Cloud Functions deployment before going live.
 */
class QuickMatchRepository(private val db: FirebaseFirestore) {

    private val queueCol = db.collection("quickMatchQueue")
    private val partiesCol = db.collection("parties")

    fun observeQueueEntry(uid: String): Flow<QuickMatchQueueEntry?> = callbackFlow {
        val reg = queueCol.document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(QuickMatchQueueEntry::class.java))
        }
        awaitClose { reg.remove() }
    }

    suspend fun joinQueue(
        uid: String,
        displayName: String,
        avatarIndex: Int,
        playerCount: Int,
        ratingSnapshotRp: Int,
        partyId: String = "",
        partyMemberUids: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        require(playerCount == 4 || playerCount == 6) { "Player count must be 4 or 6." }
        val docRef = queueCol.document(uid)
        db.runTransaction { tx ->
            val existing = tx.get(docRef)
            if (existing.exists() && existing.getString("status") == QueueStatus.SEARCHING.name) {
                // Prevent duplicate active queue entries for the same player
                tx.update(docRef, "lastHeartbeatAt", FieldValue.serverTimestamp())
            } else {
                val data = mapOf(
                    "displayName" to displayName.trim().take(40).ifBlank { "Royal Player" },
                    "avatarIndex" to avatarIndex.coerceIn(0, 11),
                    "playerCount" to playerCount,
                    "partyId" to partyId,
                    "partyMemberUids" to partyMemberUids.distinct().take(MatchmakingConstants.maxPartySizeFor(playerCount)),
                    "status" to QueueStatus.SEARCHING.name,
                    "matchedRoomId" to "",
                    "ratingSnapshotRp" to ratingSnapshotRp.coerceAtLeast(0),
                    "botFillWaitSeconds" to MatchmakingConstants.DEFAULT_BOT_FILL_WAIT_SECONDS,
                    "reconnectGraceSeconds" to MatchmakingConstants.DEFAULT_RECONNECT_GRACE_SECONDS,
                    "queuedAt" to FieldValue.serverTimestamp(),
                    "lastHeartbeatAt" to FieldValue.serverTimestamp()
                )
                tx.set(docRef, data)
            }
        }.await()
    }

    suspend fun sendQueueHeartbeat(uid: String): Result<Unit> = runCatching {
        queueCol.document(uid).update("lastHeartbeatAt", FieldValue.serverTimestamp()).await()
    }

    suspend fun cancelQueue(uid: String): Result<Unit> = runCatching {
        queueCol.document(uid).delete().await()
    }

    fun observeParty(partyId: String): Flow<MatchParty?> = callbackFlow {
        if (partyId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = partiesCol.document(partyId).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(MatchParty::class.java))
        }
        awaitClose { reg.remove() }
    }

    suspend fun createParty(
        leaderUid: String,
        leaderName: String,
        leaderAvatarIndex: Int,
        playerCount: Int
    ): Result<String> = runCatching {
        require(playerCount == 4 || playerCount == 6) { "Player count must be 4 or 6." }
        val docRef = partiesCol.document()
        val data = mapOf(
            "leaderUid" to leaderUid,
            "playerCount" to playerCount,
            "memberUids" to listOf(leaderUid),
            "memberNames" to mapOf(leaderUid to leaderName.trim().take(40).ifBlank { "Player" }),
            "memberAvatars" to mapOf(leaderUid to leaderAvatarIndex.coerceIn(0, 11)),
            "status" to "OPEN",
            "matchedRoomId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(data).await()
        docRef.id
    }

    suspend fun joinParty(
        partyId: String,
        uid: String,
        displayName: String,
        avatarIndex: Int
    ): Result<Unit> = runCatching {
        val docRef = partiesCol.document(partyId)
        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            check(snap.exists()) { "Party no longer exists." }
            val playerCount = (snap.getLong("playerCount") ?: 4L).toInt()
            val maxSize = MatchmakingConstants.maxPartySizeFor(playerCount)
            @Suppress("UNCHECKED_CAST")
            val members = (snap.get("memberUids") as? List<String>).orEmpty()
            if (uid in members) return@runTransaction
            check(members.size < maxSize) { "Party is full (max $maxSize for ${playerCount}P)." }
            check(snap.getString("status") == "OPEN") { "Party is already queued or matched." }
            tx.update(
                docRef,
                mapOf(
                    "memberUids" to (members + uid),
                    "memberNames.$uid" to displayName.trim().take(40).ifBlank { "Player" },
                    "memberAvatars.$uid" to avatarIndex.coerceIn(0, 11),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    suspend fun leaveParty(partyId: String, uid: String): Result<Unit> = runCatching {
        val docRef = partiesCol.document(partyId)
        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            if (!snap.exists()) return@runTransaction
            @Suppress("UNCHECKED_CAST")
            val members = (snap.get("memberUids") as? List<String>).orEmpty()
            val remaining = members.filterNot { it == uid }
            if (remaining.isEmpty()) {
                tx.delete(docRef)
            } else {
                val leader = snap.getString("leaderUid")
                val nextLeader = if (leader == uid) remaining.first() else leader.orEmpty()
                tx.update(
                    docRef,
                    mapOf(
                        "memberUids" to remaining,
                        "leaderUid" to nextLeader,
                        "status" to "OPEN",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()
    }
}
