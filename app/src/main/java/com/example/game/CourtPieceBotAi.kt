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

    fun decideNextAction(
        state: CourtPieceGameState,
        seatIndex: Int,
        difficulty: AiDifficulty = AiDifficulty.BALANCED,
        profile: AdaptiveAiProfile? = null
    ): BotAction {
        if (CourtPieceEngine.isSeatObserver(state, seatIndex)) {
            error("Observer seat $seatIndex cannot act during Naresh Court.")
        }
        return when (state.phase) {
            GamePhase.NORMAL_AUCTION -> BotAction.Bid(chooseAuctionBid(state, seatIndex, difficulty, profile))
            GamePhase.TRUMP_SELECTION -> chooseTrumpAction(state, seatIndex)
            GamePhase.TRUMP_PICKER_SELECTION -> BotAction.PickTrumpFromThree(chooseTrumpPickerIndex(state, seatIndex))
            GamePhase.NARESH_COURT_DECISION -> BotAction.DecideNareshCourt(chooseNareshCourt(state, seatIndex))
            GamePhase.MID_HAND_BIDDING -> BotAction.MidHandBid(chooseMidHandRaise(state, seatIndex, difficulty, profile))
            GamePhase.TRICK_PLAYING -> {
                if (shouldRevealTrump(state, seatIndex, difficulty, profile)) {
                    BotAction.RevealTrump
                } else {
                    BotAction.PlayCard(chooseCardToPlay(state, seatIndex, difficulty, profile).id)
                }
            }
            GamePhase.TRUMP_REVEAL_CHECK,
            GamePhase.TRUMP_PICKER_REVEAL,
            GamePhase.HAND_FINISHED,
            GamePhase.MATCH_OVER ->
                error("Bot cannot act in phase ${state.phase}")
        }
    }

    fun chooseAuctionBid(
        state: CourtPieceGameState,
        seatIndex: Int,
        difficulty: AiDifficulty = AiDifficulty.BALANCED,
        profile: AdaptiveAiProfile? = null
    ): BidLevel? {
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

        val skill = (profile ?: AdaptiveAiProfile()).effectiveSkill(difficulty)
        // Adaptive calibration gently tightens/loosens bidding based on observed opponent high-bid rate
        val cautionOffset = if (difficulty == AiDifficulty.ADAPTIVE && (profile?.observedHighBidRate ?: 0.3) > 0.55) 0.25 else 0.0
        val effectiveStrength = strength + (skill - 0.5) * 0.25 - cautionOffset

        val maxComfortValue = when {
            effectiveStrength >= 6.8 -> 8
            effectiveStrength >= 5.4 -> 7
            effectiveStrength >= 4.2 -> 6
            effectiveStrength >= 3.1 -> 5
            else -> 0
        }

        // Relaxed bots occasionally pass marginal 5-bids
        if (difficulty == AiDifficulty.RELAXED && maxComfortValue == 5 && effectiveStrength < 3.4) {
            return null
        }

        return validBids.firstOrNull { it.value <= maxComfortValue }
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

    fun chooseMidHandRaise(
        state: CourtPieceGameState,
        seatIndex: Int,
        difficulty: AiDifficulty = AiDifficulty.BALANCED,
        profile: AdaptiveAiProfile? = null
    ): BidLevel? {
        val raises = CourtPieceEngine.validMidHandRaises(state)
        if (raises.isEmpty()) return null
        val myTeam = CourtPieceEngine.teamForSeat(seatIndex)
        val currentTricks = if (myTeam == 0) state.teamATricks else state.teamBTricks
        val hand = state.handForSeat(seatIndex)

        // FAIRNESS FIX: Only know the trump suit if revealed publicly OR this bot is the bidder who called it!
        val canKnowTrump = state.trumpRevealed || seatIndex == state.bidderSeatIndex
        val knownTrumpSuit = if (!state.isNareshCourt && canKnowTrump) state.hiddenTrump.suit else CardSuit.NONE

        val skill = (profile ?: AdaptiveAiProfile()).effectiveSkill(difficulty)
        val sureWinners = hand.count { card ->
            card.joker ||
                card.rank == "A" ||
                (knownTrumpSuit != CardSuit.NONE &&
                    card.cardSuit() == knownTrumpSuit &&
                    CourtPieceEngine.rankStrength(card.rank) >= 12) ||
                (skill >= 0.65 && !card.joker &&
                    PublicCardTracker.isPubliclyHighestRemainingInSuit(card, state, hand))
        }
        val nextBid = raises.first()
        return if (currentTricks + sureWinners >= nextBid.value && nextBid != BidLevel.COURT) {
            nextBid
        } else {
            null
        }
    }

    private fun shouldRevealTrump(
        state: CourtPieceGameState,
        seatIndex: Int,
        difficulty: AiDifficulty = AiDifficulty.BALANCED,
        profile: AdaptiveAiProfile? = null
    ): Boolean {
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

        val skill = (profile ?: AdaptiveAiProfile()).effectiveSkill(difficulty)
        // Caller knows hidden trump and reveals when holding a trump suit card (or reserved picker card)
        if (seatIndex == state.bidderSeatIndex) {
            val hasTrump = state.hiddenTrump.suit != CardSuit.NONE && (
                hand.any { !it.joker && it.cardSuit() == state.hiddenTrump.suit } ||
                    (state.usedTrumpPicker &&
                        state.pickedTrumpCard != null &&
                        !state.pickedTrumpCard.joker &&
                        state.pickedTrumpCard.cardSuit() == state.hiddenTrump.suit)
                )
            if (!hasTrump) return false
            // Tactical/Expert callers preserve hidden trump on low-stakes trick 1 if opponent isn't threatening
            if (skill >= 0.70 && state.totalTricksPlayed == 0 && state.currentTrick.none { it.card.rank == "A" || it.card.rank == "K" }) {
                return false
            }
            return true
        }

        // Non-caller bot does not peek at hidden trump; reveal if trick isn't already lost to Joker
        return state.currentTrick.none { it.card.joker } && hand.isNotEmpty()
    }

    fun chooseCardToPlay(
        state: CourtPieceGameState,
        seatIndex: Int,
        difficulty: AiDifficulty = AiDifficulty.BALANCED,
        profile: AdaptiveAiProfile? = null
    ): PlayingCard {
        val legal = CourtPieceEngine.legalCardsToPlay(state, seatIndex)
        require(legal.isNotEmpty()) {
            "No legal cards available for seat $seatIndex in phase ${state.phase}"
        }
        if (legal.size == 1) return legal.first()

        val hand = state.handForSeat(seatIndex)
        val skill = (profile ?: AdaptiveAiProfile()).effectiveSkill(difficulty)
        val trumpKnown = !state.isNareshCourt && (state.trumpRevealed || seatIndex == state.bidderSeatIndex)
        val knownTrumpSuit = if (trumpKnown) state.hiddenTrump.suit else CardSuit.NONE
        val useCardTracking = skill >= 0.65

        // Leading
        if (state.currentTrick.isEmpty()) {
            val nonJokers = legal.filterNot { it.joker }
            val candidates = nonJokers.ifEmpty { legal }

            if (useCardTracking) {
                // Public-knowledge lead: prefer guaranteed highest remaining non-trump card first
                val nonTrumpWinners = candidates.filter { c ->
                    (knownTrumpSuit == CardSuit.NONE || c.cardSuit() != knownTrumpSuit) &&
                        PublicCardTracker.isPubliclyHighestRemainingInSuit(c, state, hand)
                }
                if (nonTrumpWinners.isNotEmpty()) {
                    // Prefer suit with fewer cards played so opponents are less likely to ruff
                    return nonTrumpWinners.minBy { PublicCardTracker.countPlayedInSuit(it.cardSuit(), state) }
                }
                // In late tricks, cash publicly known high trump if Joker already played
                if (knownTrumpSuit != CardSuit.NONE && state.totalTricksPlayed >= 5 && PublicCardTracker.hasJokerBeenPlayed(state)) {
                    val winningTrump = candidates.filter {
                        it.cardSuit() == knownTrumpSuit &&
                            PublicCardTracker.isPubliclyHighestRemainingInSuit(it, state, hand)
                    }
                    if (winningTrump.isNotEmpty()) return winningTrump.maxBy { CourtPieceEngine.rankStrength(it.rank) }
                }
                // Otherwise lead from longest non-trump suit, avoiding gifting Ace-less high cards
                val nonTrump = candidates.filter { knownTrumpSuit == CardSuit.NONE || it.cardSuit() != knownTrumpSuit }
                val pool = nonTrump.ifEmpty { candidates }
                val longestSuit = pool.groupBy { it.cardSuit() }.maxByOrNull { it.value.size }?.value ?: pool
                return longestSuit.minBy { CourtPieceEngine.rankStrength(it.rank) }
            }

            // Relaxed / Balanced default lead: Ace if held, otherwise mid-low card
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
            val pool = nonTrumpNonJoker.ifEmpty { legal }
            // Tactical/Expert players avoid discarding a lone high stopper (e.g., King when Ace hasn't been played)
            return if (useCardTracking) {
                pool.minBy { card ->
                    val base = if (card.joker) 100 else CourtPieceEngine.rankStrength(card.rank)
                    val isUnplayedAce = !card.joker && card.rank == "K" && !PublicCardTracker.hasAceBeenPlayed(card.cardSuit(), state)
                    if (isUnplayedAce) base + 20 else base
                }
            } else {
                pool.minBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
            }
        }

        // Opponent is winning: find cheapest card that takes the lead (using ONLY public state.trumpRevealed!)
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

        if (winningCards.isNotEmpty()) {
            // Relaxed bots occasionally conserve trump/Joker on early tricks
            if (difficulty == AiDifficulty.RELAXED && state.totalTricksPlayed < 3) {
                val cheapWin = winningCards.firstOrNull { !it.joker && it.rank != "A" }
                if (cheapWin != null) return cheapWin
            }
            // Tactical/Expert save Joker unless it's late or necessary
            val nonJokerWins = winningCards.filterNot { it.joker }
            val pickPool = if (useCardTracking && nonJokerWins.isNotEmpty()) nonJokerWins else winningCards
            return pickPool.minBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
        }

        return legal.minBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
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
