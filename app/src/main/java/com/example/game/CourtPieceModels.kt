package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard

enum class BidLevel(val value: Int, val label: String, val isCourt: Boolean) {
    FIVE(5, "5", false),
    SIX(6, "6", false),
    SEVEN(7, "7", false),
    COURT(8, "Court", true);

    companion object {
        fun fromRaw(raw: String?): BidLevel? =
            entries.firstOrNull { it.name == raw || it.label.equals(raw, ignoreCase = true) }
    }
}

enum class TrumpOption(val suit: CardSuit, val label: String) {
    SPADES(CardSuit.SPADES, "Spades"),
    HEARTS(CardSuit.HEARTS, "Hearts"),
    DIAMONDS(CardSuit.DIAMONDS, "Diamonds"),
    CLUBS(CardSuit.CLUBS, "Clubs"),
    JOKER(CardSuit.NONE, "Joker"),
    NONE(CardSuit.NONE, "None");

    companion object {
        fun fromRaw(raw: String?): TrumpOption =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class GamePhase {
    NORMAL_AUCTION,
    TRUMP_SELECTION,
    TRUMP_PICKER_SELECTION,
    NARESH_COURT_DECISION,
    TRICK_PLAYING,
    TRUMP_REVEAL_CHECK,
    TRUMP_PICKER_REVEAL,
    MID_HAND_BIDDING,
    HAND_FINISHED,
    MATCH_OVER;

    companion object {
        fun fromRaw(raw: String?): GamePhase =
            entries.firstOrNull { it.name == raw } ?: NORMAL_AUCTION
    }
}

enum class HandOutcome {
    NONE,
    BID_SUCCEEDED,
    BID_FAILED,
    BID_FAILED_EARLY,
    DISQUALIFIED_FINAL_JOKER,
    DISQUALIFIED_TRUMP_REVEAL
}

data class HandSummary(
    val handNumber: Int,
    val outcome: HandOutcome,
    val isNareshCourt: Boolean,
    val bidLabel: String,
    val biddingTeam: Int,
    val teamATricks: Int,
    val teamBTricks: Int,
    val normalPenaltyDeltaA: Int,
    val normalPenaltyDeltaB: Int,
    val courtPenaltyDeltaA: Int,
    val courtPenaltyDeltaB: Int,
    val message: String
)

data class CourtPieceGameState(
    val playerCount: Int,
    val seats: List<RoomSeat>,
    val handNumber: Int = 1,
    val redealCount: Int = 0,
    val phase: GamePhase = GamePhase.NORMAL_AUCTION,
    val dealerSeatIndex: Int = 0,
    val currentTurnSeatIndex: Int = 1,
    val nextTrickLeaderSeatIndex: Int = 1,
    val hands: Map<Int, List<PlayingCard>> = emptyMap(),
    val undealtDeck: List<PlayingCard> = emptyList(),
    val jokerInFirstFiveSeatIndex: Int = -1,
    val jokerHolderSeatIndex: Int = -1,
    val passedAuctionSeats: Set<Int> = emptySet(),
    val highestBid: BidLevel? = null,
    val highestBidderSeatIndex: Int? = null,
    val finalBid: BidLevel? = null,
    val finalBidTarget: Int = 0,
    val bidderSeatIndex: Int = -1,
    val hiddenTrump: TrumpOption = TrumpOption.NONE,
    val trumpRevealed: Boolean = false,
    val revealedThisTrickByCaller: Boolean = false,
    val usedTrumpPicker: Boolean = false,
    val trumpPickerCandidates: List<PlayingCard> = emptyList(),
    val pickedTrumpCard: PlayingCard? = null,
    val revealedPickerCard: PlayingCard? = null,
    val trumpPickerAutoPlayOnReturn: Boolean = false,
    val isNareshCourt: Boolean = false,
    val currentTrick: List<TrickCard> = emptyList(),
    val lastCompletedTrick: List<TrickCard> = emptyList(),
    val completedTricks: List<List<TrickCard>> = emptyList(),
    val lastTrickWinnerSeatIndex: Int? = null,
    val teamATricks: Int = 0,
    val teamBTricks: Int = 0,
    val normalPenaltyA: Int = 0,
    val normalPenaltyB: Int = 0,
    val courtPenaltyA: Int = 0,
    val courtPenaltyB: Int = 0,
    val winningTeam: Int? = null,
    val lastHandSummary: HandSummary? = null,
    val statusMessage: String = "",
    val isSingleHandMode: Boolean = false,
    val personalTricksWon: Map<Int, Int> = emptyMap(),
    val highestPersonalBidBySeat: Map<Int, BidLevel> = emptyMap(),
    val midHandRaised: Boolean = false,
    val disqualifierSeatIndex: Int = -1
) {
    val totalTricksPlayed: Int
        get() = teamATricks + teamBTricks

    val ledSuit: CardSuit
        get() = currentTrick.firstOrNull()?.card?.cardSuit() ?: CardSuit.NONE

    fun handForSeat(seatIndex: Int): List<PlayingCard> = hands[seatIndex].orEmpty()
}

sealed interface EngineResult {
    data class Success(val state: CourtPieceGameState) : EngineResult
    data class InvalidMove(val message: String) : EngineResult
}
