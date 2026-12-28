package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarIndex: Int = 0,
    val activeRoomId: String = "",
    val firstSignInAt: Timestamp? = null,
    @ServerTimestamp val lastSignInAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomSeat(
    val uid: String = "",
    val displayName: String = "",
    val avatarIndex: Int = 0,
    val seatIndex: Int = 0,
    val teamIndex: Int = 0,
    val ready: Boolean = false,
    val handCount: Int = 0,
    val isBot: Boolean = false,
    val aiDifficulty: String = ""
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("uid", uid)
        put("displayName", displayName)
        put("avatarIndex", avatarIndex)
        put("seatIndex", seatIndex)
        put("teamIndex", teamIndex)
        put("ready", ready)
        put("handCount", handCount)
        if (isBot) {
            put("isBot", true)
            if (aiDifficulty.isNotBlank()) put("aiDifficulty", aiDifficulty)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val playerCount: Int = 4,
    val status: String = "WAITING",
    val phase: String = "LOBBY",
    val direction: String = "ANTICLOCKWISE",
    val rulebookStatus: String = "COMPLETE_RULEBOOK_V1",
    val memberUids: List<String> = emptyList(),
    val seats: List<RoomSeat> = emptyList(),
    val connectionStates: Map<String, String> = emptyMap(),
    val heartbeats: Map<String, Timestamp> = emptyMap(),
    val handNumber: Int = 1,
    val redealCount: Int = 0,
    val dealerSeatIndex: Int = 0,
    val currentTurnSeatIndex: Int = 0,
    val currentTurnUid: String = "",
    val nextTrickLeaderSeatIndex: Int = 0,
    val passedAuctionSeats: List<Int> = emptyList(),
    val highestBid: String = "",
    val highestBidderSeatIndex: Int = -1,
    val finalBid: String = "",
    val finalBidTarget: Int = 0,
    val bidderSeatIndex: Int = -1,
    val bidderUid: String = "",
    val trumpSuit: String = "NONE",
    val trumpRevealed: Boolean = false,
    val revealedThisTrickByCaller: Boolean = false,
    val trumpRevealerSeatIndex: Int = -1,
    val trumpRevealChecks: Map<String, Boolean> = emptyMap(),
    val usedTrumpPicker: Boolean = false,
    val trumpPickerAutoPlayOnReturn: Boolean = false,
    val revealedPickerCard: PlayingCard? = null,
    val nareshCourt: Boolean = false,
    val teamAScore: Int = 0,
    val teamBScore: Int = 0,
    val normalPenaltyA: Int = 0,
    val normalPenaltyB: Int = 0,
    val courtPenaltyA: Int = 0,
    val courtPenaltyB: Int = 0,
    val teamATricks: Int = 0,
    val teamBTricks: Int = 0,
    val currentTrick: List<TrickCard> = emptyList(),
    val lastCompletedTrick: List<TrickCard> = emptyList(),
    val completedTrickCards: List<TrickCard> = emptyList(),
    val lastTrickWinnerSeatIndex: Int = -1,
    val winningTeam: Int = -1,
    val lastHandOutcome: String = "",
    val lastHandMessage: String = "",
    val statusMessage: String = "",
    val isQuickMatch: Boolean = false,
    val isSingleHandMode: Boolean = false,
    val botCount: Int = 0,
    val personalTricksByUid: Map<String, Int> = emptyMap(),
    val personalHighestBidByUid: Map<String, String> = emptyMap(),
    val midHandRaised: Boolean = false,
    val disqualifierUid: String = "",
    val disconnectedUids: List<String> = emptyList(),
    val rankingsFinalized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerHand(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val playerUid: String = "",
    val cards: List<PlayingCard> = emptyList(),
    val handCount: Int = 0,
    val jokerInFirstFive: Boolean = false,
    val hasJoker: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrumpSecret(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val callerUid: String = "",
    val trumpOption: String = "NONE",
    val pickerCandidates: List<PlayingCard> = emptyList(),
    val pickedCard: PlayingCard? = null,
    val pickedCardIsJoker: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DealerPool(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val hostUid: String = "",
    val remainingByUid: Map<String, List<PlayingCard>> = emptyMap(),
    val secondThreeByUid: Map<String, List<PlayingCard>> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomCodeLookup(
    @DocumentId val code: String = "",
    val roomId: String = "",
    val hostUid: String = "",
    val playerCount: Int = 4,
    val status: String = "WAITING"
)

@Keep
@IgnoreExtraProperties
data class VoiceFrame(
    val seq: Long = 0L,
    val data: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "seq" to seq,
        "data" to data
    )
}

@Keep
@IgnoreExtraProperties
data class VoiceStream(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val speakerUid: String = "",
    val micEnabled: Boolean = false,
    val speaking: Boolean = false,
    val audioLevel: Double = 0.0,
    val seq: Long = 0L,
    val sampleRate: Int = 8000,
    val frames: List<VoiceFrame> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)
