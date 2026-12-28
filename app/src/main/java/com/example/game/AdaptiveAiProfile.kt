package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard

/**
 * Independent AI difficulty setting. Explicitly decoupled from the player's competitive rank.
 */
enum class AiDifficulty(val label: String, val description: String) {
    RELAXED("Relaxed", "Forgiving play, great for learning Court Piece"),
    BALANCED("Balanced", "Fair, thoughtful everyday opponent"),
    TACTICAL("Tactical", "Tracks played cards and defends partner tricks"),
    EXPERT("Expert", "Sharp trump management and disciplined bidding"),
    ADAPTIVE("Adaptive", "Gently adapts to your recent match results (fair info only)")
}

/**
 * Publicly observable strategy statistics gathered ONLY from completed matches and public plays.
 * Never records hidden hands, undealt cards, or unrevealed trump.
 */
data class AdaptiveAiProfile(
    val matchesAnalyzed: Int = 0,
    val recentResults: List<Boolean> = emptyList(), // true = human won (capped at last 10)
    val observedAceLeadRate: Double = 0.35,         // 0.0..1.0 how often human leads Aces
    val observedEarlyTrumpRevealRate: Double = 0.45,// 0.0..1.0 how often human reveals trump by trick 3
    val observedHighBidRate: Double = 0.30,         // 0.0..1.0 how often human bids 7+
    val observedBidSuccessRate: Double = 0.55,      // 0.0..1.0 human bid win ratio
    val adaptiveSkillLevel: Double = 0.50           // 0.15..0.90 smoothly steered by recent human win rate
) {
    val recentHumanWinRate: Double
        get() = if (recentResults.isEmpty()) 0.50 else recentResults.count { it }.toDouble() / recentResults.size

    fun effectiveSkill(difficulty: AiDifficulty): Double = when (difficulty) {
        AiDifficulty.RELAXED -> 0.22
        AiDifficulty.BALANCED -> 0.48
        AiDifficulty.TACTICAL -> 0.72
        AiDifficulty.EXPERT -> 0.92
        AiDifficulty.ADAPTIVE -> adaptiveSkillLevel.coerceIn(0.18, 0.88)
    }

    /**
     * Smoothly updates the adaptive profile after a completed match using public observations only.
     * Targets a fair ~45%-55% win-rate band without rigging cards or peeking at hidden info.
     */
    fun recordCompletedMatch(
        humanWon: Boolean,
        humanLedAceRatio: Double? = null,
        humanRevealedTrumpEarly: Boolean? = null,
        humanBidHigh: Boolean? = null,
        humanBidSucceeded: Boolean? = null
    ): AdaptiveAiProfile {
        val alpha = 0.22
        val updatedResults = (recentResults + humanWon).takeLast(10)
        val winRate = updatedResults.count { it }.toDouble() / updatedResults.size

        // Adjust gently toward balanced competition (never jumps wildly from 1 game or player rank)
        val delta = when {
            updatedResults.size < 2 -> if (humanWon) 0.03 else -0.02
            winRate > 0.60 -> 0.06
            winRate > 0.55 -> 0.03
            winRate < 0.40 -> -0.06
            winRate < 0.45 -> -0.03
            else -> 0.0
        }

        return copy(
            matchesAnalyzed = matchesAnalyzed + 1,
            recentResults = updatedResults,
            observedAceLeadRate = humanLedAceRatio?.let { ema(observedAceLeadRate, it.coerceIn(0.0, 1.0), alpha) } ?: observedAceLeadRate,
            observedEarlyTrumpRevealRate = humanRevealedTrumpEarly?.let { ema(observedEarlyTrumpRevealRate, if (it) 1.0 else 0.0, alpha) } ?: observedEarlyTrumpRevealRate,
            observedHighBidRate = humanBidHigh?.let { ema(observedHighBidRate, if (it) 1.0 else 0.0, alpha) } ?: observedHighBidRate,
            observedBidSuccessRate = humanBidSucceeded?.let { ema(observedBidSuccessRate, if (it) 1.0 else 0.0, alpha) } ?: observedBidSuccessRate,
            adaptiveSkillLevel = (adaptiveSkillLevel + delta).coerceIn(0.18, 0.88)
        )
    }

    companion object {
        private fun ema(prev: Double, next: Double, alpha: Double): Double =
            (prev * (1.0 - alpha) + next * alpha).coerceIn(0.0, 1.0)
    }
}

/**
 * Tracks ONLY publicly visible cards that have already been played to the center table.
 * Used by Tactical, Expert, and Adaptive bots to count remaining high cards legally.
 */
object PublicCardTracker {
    fun playedCardIds(state: CourtPieceGameState): Set<String> {
        val ids = HashSet<String>(state.completedTricks.size * state.playerCount + state.currentTrick.size)
        for (trick in state.completedTricks) {
            for (tc in trick) ids.add(tc.card.id)
        }
        for (tc in state.currentTrick) ids.add(tc.card.id)
        return ids
    }

    fun hasAceBeenPlayed(suit: CardSuit, state: CourtPieceGameState): Boolean {
        if (suit == CardSuit.NONE) return false
        for (trick in state.completedTricks) {
            if (trick.any { !it.card.joker && it.card.cardSuit() == suit && it.card.rank == "A" }) return true
        }
        return state.currentTrick.any { !it.card.joker && it.card.cardSuit() == suit && it.card.rank == "A" }
    }

    fun hasJokerBeenPlayed(state: CourtPieceGameState): Boolean {
        for (trick in state.completedTricks) {
            if (trick.any { it.card.joker }) return true
        }
        return state.currentTrick.any { it.card.joker }
    }

    fun countPlayedInSuit(suit: CardSuit, state: CourtPieceGameState): Int {
        if (suit == CardSuit.NONE) return 0
        var count = 0
        for (trick in state.completedTricks) {
            count += trick.count { !it.card.joker && it.card.cardSuit() == suit }
        }
        count += state.currentTrick.count { !it.card.joker && it.card.cardSuit() == suit }
        return count
    }

    fun isPubliclyHighestRemainingInSuit(card: PlayingCard, state: CourtPieceGameState, myHand: List<PlayingCard>): Boolean {
        if (card.joker) return true
        val suit = card.cardSuit()
        val myStrength = CourtPieceEngine.rankStrength(card.rank)
        val seen = HashSet<String>()
        for (trick in state.completedTricks) for (tc in trick) if (!tc.card.joker && tc.card.cardSuit() == suit) seen.add(tc.card.rank)
        for (tc in state.currentTrick) if (!tc.card.joker && tc.card.cardSuit() == suit) seen.add(tc.card.rank)
        for (hc in myHand) if (!hc.joker && hc.cardSuit() == suit) seen.add(hc.rank)

        val higherRanks = listOf("A", "K", "Q", "J", "10", "9", "8", "7", "6", "5", "4", "3", "2")
        for (rank in higherRanks) {
            if (CourtPieceEngine.rankStrength(rank) <= myStrength) break
            if (rank !in seen) return false
        }
        return true
    }
}
