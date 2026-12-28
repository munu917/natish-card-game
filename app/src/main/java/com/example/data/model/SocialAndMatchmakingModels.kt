package com.example.data.model

import androidx.annotation.Keep
import com.example.ranking.FormatRating
import com.example.ranking.RankTier
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

object MatchmakingConstants {
    const val DEFAULT_BOT_FILL_WAIT_SECONDS = 30
    const val DEFAULT_RECONNECT_GRACE_SECONDS = 45
    const val MAX_PARTY_SIZE_4P = 2
    const val MAX_PARTY_SIZE_6P = 3
    const val INVITE_EXPIRY_MINUTES = 5L
    const val PLAYER_CODE_PREFIX = "NT-"
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generatePlayerCode(seedHash: Int? = null): String {
        val sb = StringBuilder(PLAYER_CODE_PREFIX)
        if (seedHash != null) {
            var value = seedHash.toUInt()
            repeat(6) {
                val idx = (value % CODE_ALPHABET.length.toUInt()).toInt()
                sb.append(CODE_ALPHABET[idx])
                value = (value / CODE_ALPHABET.length.toUInt()) xor (0x9E3779B9u shr it)
            }
        } else {
            repeat(6) {
                sb.append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
            }
        }
        return sb.toString()
    }

    fun isValidPlayerCode(raw: String): Boolean =
        raw.matches(Regex("^NT-[A-HJ-NP-Z2-9]{6}$"))

    fun deterministicRequestId(fromUid: String, toUid: String): String =
        "${fromUid}_${toUid}"

    fun maxPartySizeFor(playerCount: Int): Int =
        if (playerCount == 6) MAX_PARTY_SIZE_6P else MAX_PARTY_SIZE_4P

    fun isHumanProtectedFromBotReplacement(
        isConnected: Boolean,
        disconnectedSecondsAgo: Long,
        graceSeconds: Int = DEFAULT_RECONNECT_GRACE_SECONDS
    ): Boolean = isConnected || disconnectedSecondsAgo < graceSeconds
}

@Keep
@IgnoreExtraProperties
data class PublicPlayerProfile(
    @DocumentId val uid: String = "",
    val playerCode: String = "",
    val displayName: String = "",
    val avatarIndex: Int = 0,
    val online: Boolean = false,
    val currentMode: String = "LOBBY", // LOBBY, QUEUE, PLAYING, OFFLINE
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerCodeLookup(
    @DocumentId val code: String = "",
    val uid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Server-authoritative ranking document stored at `rankings/{uid}`.
 * Clients have read-only access (`allow write: if false`).
 */
@Keep
@IgnoreExtraProperties
data class PlayerRankingDoc(
    @DocumentId val uid: String = "",
    val rp4p: Int = 0,
    val tier4p: String = "BRONZE_I",
    val wins4p: Int = 0,
    val losses4p: Int = 0,
    val streak4p: Int = 0,
    val demotionShield4p: Boolean = false,
    val rp6p: Int = 0,
    val tier6p: String = "BRONZE_I",
    val wins6p: Int = 0,
    val losses6p: Int = 0,
    val streak6p: Int = 0,
    val demotionShield6p: Boolean = false,
    val recentOpponents: Map<String, Int> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formatRating(playerCount: Int): FormatRating = if (playerCount == 6) {
        val safeRp = rp6p.coerceAtLeast(0)
        FormatRating(
            rp = safeRp,
            matchesPlayed = wins6p + losses6p,
            wins = wins6p,
            losses = losses6p,
            demotionShieldActive = demotionShield6p,
            bestTierOrdinal = RankTier.fromRp(safeRp).ordinal
        )
    } else {
        val safeRp = rp4p.coerceAtLeast(0)
        FormatRating(
            rp = safeRp,
            matchesPlayed = wins4p + losses4p,
            wins = wins4p,
            losses = losses4p,
            demotionShieldActive = demotionShield4p,
            bestTierOrdinal = RankTier.fromRp(safeRp).ordinal
        )
    }
}

enum class QueueStatus {
    SEARCHING,
    MATCHED,
    CANCELLED,
    EXPIRED;

    companion object {
        fun fromRaw(raw: String?): QueueStatus =
            entries.firstOrNull { it.name == raw } ?: SEARCHING
    }
}

/**
 * Queue entry stored at `quickMatchQueue/{uid}` — keyed by uid to enforce one active entry per player.
 */
@Keep
@IgnoreExtraProperties
data class QuickMatchQueueEntry(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val avatarIndex: Int = 0,
    val playerCount: Int = 4,
    val partyId: String = "",
    val partyMemberUids: List<String> = emptyList(),
    val status: String = QueueStatus.SEARCHING.name,
    val matchedRoomId: String = "",
    val ratingSnapshotRp: Int = 0,
    val botFillWaitSeconds: Int = MatchmakingConstants.DEFAULT_BOT_FILL_WAIT_SECONDS,
    val reconnectGraceSeconds: Int = MatchmakingConstants.DEFAULT_RECONNECT_GRACE_SECONDS,
    @ServerTimestamp val queuedAt: Timestamp? = null,
    @ServerTimestamp val lastHeartbeatAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchParty(
    @DocumentId val partyId: String = "",
    val leaderUid: String = "",
    val playerCount: Int = 4,
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberAvatars: Map<String, Int> = emptyMap(),
    val status: String = "OPEN", // OPEN, QUEUED, MATCHED, CLOSED
    val matchedRoomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    CANCELLED;

    companion object {
        fun fromRaw(raw: String?): FriendRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromName: String = "",
    val fromPlayerCode: String = "",
    val fromAvatarIndex: Int = 0,
    val status: String = FriendRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEdge(
    @DocumentId val friendUid: String = "",
    val displayName: String = "",
    val playerCode: String = "",
    val avatarIndex: Int = 0,
    val online: Boolean = false,
    val currentMode: String = "LOBBY",
    @ServerTimestamp val since: Timestamp? = null
)

enum class InviteKind {
    PRIVATE_ROOM,
    QUICK_MATCH_PARTY;

    companion object {
        fun fromRaw(raw: String?): InviteKind =
            entries.firstOrNull { it.name == raw } ?: PRIVATE_ROOM
    }
}

@Keep
@IgnoreExtraProperties
data class RoomInvite(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val kind: String = InviteKind.PRIVATE_ROOM.name,
    val targetId: String = "", // roomCode or partyId
    val playerCount: Int = 4,
    val status: String = "PENDING", // PENDING, ACCEPTED, DECLINED, EXPIRED
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ReportReason(val label: String) {
    ABUSE("Abusive language / harassment"),
    CHEATING("Suspected cheating or collusion"),
    GRIEFING("Intentional throwing / AFK"),
    IMPERSONATION("Impersonation or inappropriate name"),
    OTHER("Other issue")
}

@Keep
@IgnoreExtraProperties
data class PlayerReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reportedUid: String = "",
    val reason: String = ReportReason.OTHER.name,
    val notes: String = "",
    val roomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
