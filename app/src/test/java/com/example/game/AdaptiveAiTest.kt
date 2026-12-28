package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveAiTest {

    @Test
    fun `chooseMidHandRaise does NOT peek at unrevealed hidden trump for non-bidder bots`() {
        val seats = (0 until 4).map { idx ->
            RoomSeat(uid = "p$idx", displayName = "P$idx", seatIndex = idx, teamIndex = idx % 2)
        }
        val handWithHighSpades = listOf(
            PlayingCard("S_K", CardSuit.SPADES.name, "K"),
            PlayingCard("S_Q", CardSuit.SPADES.name, "Q"),
            PlayingCard("H_2", CardSuit.HEARTS.name, "2")
        )
        // Seat 0 is bidder with hidden Spades trump; Seat 2 (teammate) must NOT know Spades is trump!
        val stateHidden = CourtPieceGameState(
            playerCount = 4,
            seats = seats,
            phase = GamePhase.MID_HAND_BIDDING,
            bidderSeatIndex = 0,
            currentTurnSeatIndex = 2,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.SPADES,
            trumpRevealed = false,
            teamATricks = 4,
            hands = mapOf(2 to handWithHighSpades)
        )
        // Without peeking at hidden Spades, K/Q of Spades are NOT counted as sure winners (4 + 0 < 6)
        assertEquals(null, CourtPieceBotAi.chooseMidHandRaise(stateHidden, seatIndex = 2, difficulty = AiDifficulty.BALANCED))

        // When trump IS publicly revealed, Seat 2 MAY legally count K/Q of Spades (4 + 2 = 6 >= 6)
        val stateRevealed = stateHidden.copy(trumpRevealed = true)
        assertEquals(BidLevel.SIX, CourtPieceBotAi.chooseMidHandRaise(stateRevealed, seatIndex = 2, difficulty = AiDifficulty.BALANCED))
    }

    @Test
    fun `adaptive profile gently steers skill toward fair band and ignores extreme jumps`() {
        var profile = AdaptiveAiProfile()
        val initialSkill = profile.effectiveSkill(AiDifficulty.ADAPTIVE)
        repeat(10) {
            profile = profile.recordCompletedMatch(humanWon = true, humanLedAceRatio = 0.8, humanRevealedTrumpEarly = true)
        }
        assertTrue(profile.effectiveSkill(AiDifficulty.ADAPTIVE) > initialSkill)
        assertTrue(profile.effectiveSkill(AiDifficulty.ADAPTIVE) <= 0.88)

        repeat(20) {
            profile = profile.recordCompletedMatch(humanWon = false, humanLedAceRatio = 0.1, humanRevealedTrumpEarly = false)
        }
        assertTrue(profile.effectiveSkill(AiDifficulty.ADAPTIVE) >= 0.18)
        assertEquals(10, profile.recentResults.size)
        assertEquals(30, profile.matchesAnalyzed)
    }

    @Test
    fun `public card tracker counts only publicly played cards`() {
        val seats = (0 until 4).map { idx ->
            RoomSeat(uid = "p$idx", displayName = "P$idx", seatIndex = idx, teamIndex = idx % 2)
        }
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats,
            completedTricks = listOf(
                listOf(TrickCard(0, "p0", "P0", PlayingCard("S_A", CardSuit.SPADES.name, "A")))
            ),
            currentTrick = emptyList()
        )
        assertTrue(PublicCardTracker.hasAceBeenPlayed(CardSuit.SPADES, state))
        assertFalse(PublicCardTracker.hasAceBeenPlayed(CardSuit.HEARTS, state))
        assertTrue(
            PublicCardTracker.isPubliclyHighestRemainingInSuit(
                PlayingCard("S_K", CardSuit.SPADES.name, "K"),
                state,
                listOf(PlayingCard("S_K", CardSuit.SPADES.name, "K"))
            )
        )
    }
}
