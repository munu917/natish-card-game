package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard

sealed interface BotAction {
    data class Bid(val level: BidLevel?) : BotAction
    data class SelectTrump(val option: TrumpOption) : BotAction
    data object SelectTrumpPicker : BotAction
    data class PickTrumpFromThree(val candidateIndex: Int) : BotAction
    data class DecideNareshCourt(val declare: Boolean) : BotAction
    data object RevealTrump : BotAction
    data class PlayCard(val cardId: String) : BotAction
    data class MidHandBid(val raised: BidLevel?) : BotAction
}

object CourtPieceBotAi {

    fun decideNextAction(state: CourtPieceGameState, seatIndex: Int): BotAction {
        if (CourtPieceEngine.isSeatObserver(state, seatIndex)) {
            error("Observer seat $seatIndex cannot act during Naresh Court.")
        }
        return when (state.phase) {
            GamePhase.NORMAL_AUCTION -> BotAction.Bid(chooseAuctionBid(state, seatIndex))
            GamePhase.TRUMP_SELECTION -> chooseTrumpAction(state, seatIndex)
            GamePhase.TRUMP_PICKER_SELECTION -> BotAction.PickTrumpFromThree(chooseTrumpPickerIndex(state, seatIndex))
            GamePhase.NARESH_COURT_DECISION -> BotAction.DecideNareshCourt(chooseNareshCourt(state, seatIndex))
            GamePhase.MID_HAND_BIDDING -> BotAction.MidHandBid(chooseMidHandRaise(state, seatIndex))
            GamePhase.TRICK_PLAYING -> {
                if (shouldRevealTrump(state, seatIndex)) {
                    BotAction.RevealTrump
                } else {
                    BotAction.PlayCard(chooseCardToPlay(state, seatIndex).id)
                }
            }
            GamePhase.TRUMP_REVEAL_CHECK,
            GamePhase.TRUMP_PICKER_REVEAL,
            GamePhase.HAND_FINISHED,
            GamePhase.MATCH_OVER ->
                error("Bot cannot act in phase ${state.phase}")
        }
    }

    fun chooseAuctionBid(state: CourtPieceGameState, seatIndex: Int): BidLevel? {
        val hand = state.handForSeat(seatIndex)
        val strength = evaluateFiveCardStrength(hand)
        val validBids = CourtPieceEngine.validNormalBids(state)
        if (validBids.isEmpty()) return null

        val myTeam = CourtPieceEngine.teamForSeat(seatIndex)
        val highestBidder = state.highestBidderSeatIndex
        val partnerHoldingBid = highestBidder != null &&
            CourtPieceEngine.teamForSeat(highestBidder) == myTeam

        // Don't outbid teammate unless hand is dominant
        if (partnerHoldingBid && strength < 5.6) return null

        val maxComfortValue = when {
            strength >= 6.8 -> 8
            strength >= 5.4 -> 7
            strength >= 4.2 -> 6
            strength >= 3.1 -> 5
            else -> 0
        }

        // If nobody has bid yet and bot is dealer's team or decent hand, allow cautious 5
        val targetBid = validBids.firstOrNull { it.value <= maxComfortValue }
        return targetBid
    }

    fun chooseTrumpAction(state: CourtPieceGameState, seatIndex: Int): BotAction {
        val hand = state.handForSeat(seatIndex)
        val eligible = CourtPieceEngine.eligibleTrumpOptions(state, seatIndex)
        val suitScores = listOf(
            TrumpOption.SPADES,
            TrumpOption.HEARTS,
            TrumpOption.DIAMONDS,
            TrumpOption.CLUBS
        ).associateWith { option ->
            val suitCards = hand.filter { !it.joker && it.cardSuit() == option.suit }
            suitCards.size * 2.0 + suitCards.sumOf { CourtPieceEngine.rankStrength(it.rank) / 14.0 }
        }
        val bestSuitEntry = suitScores.maxByOrNull { it.value }
        if (TrumpOption.JOKER in eligible && (bestSuitEntry == null || bestSuitEntry.value < 4.5)) {
            return BotAction.SelectTrump(TrumpOption.JOKER)
        }
        // If first 5 cards lack any decent suit, bots may choose TRUMP – PICK FROM 3 CARDS
        if ((bestSuitEntry?.value ?: 0.0) < 3.6 && state.undealtDeck.size == state.playerCount * 3) {
            return BotAction.SelectTrumpPicker
        }
        return BotAction.SelectTrump(bestSuitEntry?.key ?: TrumpOption.SPADES)
    }

    fun chooseTrumpPickerIndex(state: CourtPieceGameState, seatIndex: Int): Int {
        val count = state.trumpPickerCandidates.size.coerceAtLeast(1)
        return ((state.handNumber + seatIndex) % count).coerceIn(0, count - 1)
    }

    fun chooseTrump(state: CourtPieceGameState, seatIndex: Int): TrumpOption {
        val hand = state.handForSeat(seatIndex)
        val eligible = CourtPieceEngine.eligibleTrumpOptions(state, seatIndex)
        val suitScores = listOf(
            TrumpOption.SPADES,
            TrumpOption.HEARTS,
            TrumpOption.DIAMONDS,
            TrumpOption.CLUBS
        ).associateWith { option ->
            val suitCards = hand.filter { !it.joker && it.cardSuit() == option.suit }
            suitCards.size * 2.0 + suitCards.sumOf { CourtPieceEngine.rankStrength(it.rank) / 14.0 }
        }

        val bestSuitEntry = suitScores.maxByOrNull { it.value }
        if (TrumpOption.JOKER in eligible && (bestSuitEntry == null || bestSuitEntry.value < 4.5)) {
            return TrumpOption.JOKER
        }
        return bestSuitEntry?.key ?: TrumpOption.SPADES
    }

    fun chooseNareshCourt(state: CourtPieceGameState, seatIndex: Int): Boolean {
        val hand = state.handForSeat(seatIndex)
        val aces = hand.count { !it.joker && it.rank == "A" }
        val kings = hand.count { !it.joker && it.rank == "K" }
        val hasJoker = hand.any { it.joker } ||
            (state.usedTrumpPicker && state.bidderSeatIndex == seatIndex && state.pickedTrumpCard?.joker == true)
        // Naresh Court requires all 8 tricks — only declare with an extraordinary monster hand
        return hasJoker && aces >= 3 && (aces + kings) >= 5
    }

    fun chooseMidHandRaise(state: CourtPieceGameState, seatIndex: Int): BidLevel? {
        val raises = CourtPieceEngine.validMidHandRaises(state)
        if (raises.isEmpty()) return null
        val myTeam = CourtPieceEngine.teamForSeat(seatIndex)
        val currentTricks = if (myTeam == 0) state.teamATricks else state.teamBTricks
        val hand = state.handForSeat(seatIndex)
        val sureWinners = hand.count {
            it.joker || it.rank == "A" ||
                (!state.isNareshCourt && it.cardSuit() == state.hiddenTrump.suit && CourtPieceEngine.rankStrength(it.rank) >= 12)
        }
        val nextBid = raises.first()
        return if (currentTricks + sureWinners >= nextBid.value && nextBid != BidLevel.COURT) {
            nextBid
        } else {
            null
        }
    }

    private fun shouldRevealTrump(state: CourtPieceGameState, seatIndex: Int): Boolean {
        if (!CourtPieceEngine.canRevealTrump(state, seatIndex)) return false
        val hand = state.handForSeat(seatIndex)
        val myTeam = CourtPieceEngine.teamForSeat(seatIndex)
        val currentWinnerSeat = if (state.currentTrick.isNotEmpty()) {
            CourtPieceEngine.determineTrickWinnerSeat(
                trick = state.currentTrick,
                isNareshCourt = state.isNareshCourt,
                hiddenTrump = state.hiddenTrump,
                trumpRevealed = false
            )
        } else {
            -1
        }
        val partnerWinning = currentWinnerSeat != -1 &&
            CourtPieceEngine.teamForSeat(currentWinnerSeat) == myTeam
        if (partnerWinning) return false

        // Caller knows hidden trump and reveals when holding a trump suit card (or reserved picker card)
        if (seatIndex == state.bidderSeatIndex) {
            return state.hiddenTrump.suit != CardSuit.NONE && (
                hand.any { !it.joker && it.cardSuit() == state.hiddenTrump.suit } ||
                    (state.usedTrumpPicker &&
                        state.pickedTrumpCard != null &&
                        !state.pickedTrumpCard.joker &&
                        state.pickedTrumpCard.cardSuit() == state.hiddenTrump.suit)
                )
        }

        // Non-caller bot does not peek at hidden trump; reveal if trick isn't already lost to Joker
        return state.currentTrick.none { it.card.joker } && hand.isNotEmpty()
    }

    fun chooseCardToPlay(state: CourtPieceGameState, seatIndex: Int): PlayingCard {
        val legal = CourtPieceEngine.legalCardsToPlay(state, seatIndex)
        require(legal.isNotEmpty()) {
            "No legal cards available for seat $seatIndex in phase ${state.phase}"
        }
        if (legal.size == 1) return legal.first()

        // Leading
        if (state.currentTrick.isEmpty()) {
            val nonJokers = legal.filterNot { it.joker }
            val candidates = nonJokers.ifEmpty { legal }
            // Lead an Ace if held, otherwise mid-low card
            return candidates.firstOrNull { it.rank == "A" }
                ?: candidates.minBy { CourtPieceEngine.rankStrength(it.rank) }
        }

        // Following
        val myTeam = CourtPieceEngine.teamForSeat(seatIndex)
        val currentWinnerSeat = CourtPieceEngine.determineTrickWinnerSeat(
            trick = state.currentTrick,
            isNareshCourt = state.isNareshCourt,
            hiddenTrump = state.hiddenTrump,
            trumpRevealed = state.trumpRevealed
        )
        val partnerWinning = CourtPieceEngine.teamForSeat(currentWinnerSeat) == myTeam

        if (partnerWinning) {
            // Slough lowest non-Joker, non-trump card if possible
            val nonTrumpNonJoker = legal.filter {
                !it.joker && (state.isNareshCourt || !state.trumpRevealed || it.cardSuit() != state.hiddenTrump.suit)
            }
            return (nonTrumpNonJoker.ifEmpty { legal })
                .minBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
        }

        // Opponent is winning: find cheapest card that takes the lead
        val winningCards = legal.filter { candidate ->
            val simulated = state.currentTrick + com.example.data.model.TrickCard(
                seatIndex = seatIndex,
                playerUid = "sim",
                playerName = "sim",
                card = candidate
            )
            CourtPieceEngine.determineTrickWinnerSeat(
                trick = simulated,
                isNareshCourt = state.isNareshCourt,
                hiddenTrump = state.hiddenTrump,
                trumpRevealed = state.trumpRevealed
            ) == seatIndex
        }

        return if (winningCards.isNotEmpty()) {
            winningCards.minBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
        } else {
            legal.minBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
        }
    }

    private fun evaluateFiveCardStrength(cards: List<PlayingCard>): Double {
        var score = 0.0
        for (c in cards) {
            score += when {
                c.joker -> 2.4
                c.rank == "A" -> 1.35
                c.rank == "K" -> 0.85
                c.rank == "Q" -> 0.45
                c.rank == "J" -> 0.25
                else -> 0.05
            }
        }
        val maxSuitCount = cards.filterNot { it.joker }
            .groupBy { it.cardSuit() }
            .values
            .maxOfOrNull { it.size } ?: 0
        if (maxSuitCount >= 3) score += (maxSuitCount - 2) * 0.7
        return score
    }
}
