package com.example.game

import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OneHandEngineTest {

    private fun seats(count: Int): List<RoomSeat> =
        (0 until count).map { i ->
            RoomSeat(uid = "u$i", displayName = "P$i", seatIndex = i, teamIndex = i % 2, ready = true)
        }

    @Test
    fun `single-hand mode ends directly in MATCH_OVER after normal bid success and tracks personal tricks`() {
        val base = CourtPieceEngine.startNewMatch(
            seats = seats(4),
            initialDealerSeatIndex = 0,
            isSingleHandMode = true
        )
        val stateAfterDeal = base.copy(
            phase = GamePhase.TRICK_PLAYING,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            bidderSeatIndex = 1,
            hiddenTrump = TrumpOption.SPADES,
            trumpRevealed = true,
            teamATricks = 2,
            teamBTricks = 5,
            personalTricksWon = mapOf(0 to 1, 1 to 3, 2 to 1, 3 to 2),
            currentTurnSeatIndex = 1,
            currentTrick = listOf(
                TrickCard(seatIndex = 0, playerUid = "u0", playerName = "P0", card = PlayingCard("C7", "CLUBS", "7", false)),
                TrickCard(seatIndex = 2, playerUid = "u2", playerName = "P2", card = PlayingCard("C8", "CLUBS", "8", false)),
                TrickCard(seatIndex = 3, playerUid = "u3", playerName = "P3", card = PlayingCard("C9", "CLUBS", "9", false))
            ),
            hands = mapOf(
                0 to emptyList(),
                1 to listOf(PlayingCard("CA", "CLUBS", "A", false)),
                2 to emptyList(),
                3 to emptyList()
            ),
            completedTricks = List(7) { emptyList() }
        )
        val res = CourtPieceEngine.playCard(stateAfterDeal, seatIndex = 1, cardId = "CA")
        assertTrue(res is EngineResult.Success)
        val next = (res as EngineResult.Success).state
        assertEquals(GamePhase.MATCH_OVER, next.phase)
        assertEquals(HandOutcome.BID_SUCCEEDED, next.lastHandSummary?.outcome)
        assertEquals(1, next.winningTeam)
        assertEquals(4, next.personalTricksWon[1])
        assertEquals(8, next.personalTricksWon.values.sum())
    }

    @Test
    fun `single-hand mode ends directly in MATCH_OVER on early failure`() {
        val state = CourtPieceEngine.startNewMatch(
            seats = seats(4),
            initialDealerSeatIndex = 0,
            isSingleHandMode = true
        ).copy(
            phase = GamePhase.TRICK_PLAYING,
            finalBid = BidLevel.SEVEN,
            finalBidTarget = 7,
            bidderSeatIndex = 1,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = true,
            teamATricks = 1,
            teamBTricks = 0,
            currentTurnSeatIndex = 0,
            currentTrick = listOf(
                TrickCard(seatIndex = 1, playerUid = "u1", playerName = "P1", card = PlayingCard("C7", "CLUBS", "7", false)),
                TrickCard(seatIndex = 2, playerUid = "u2", playerName = "P2", card = PlayingCard("C8", "CLUBS", "8", false)),
                TrickCard(seatIndex = 3, playerUid = "u3", playerName = "P3", card = PlayingCard("C9", "CLUBS", "9", false))
            ),
            hands = mapOf(
                0 to listOf(PlayingCard("CA", "CLUBS", "A", false)),
                1 to listOf(PlayingCard("C10", "CLUBS", "10", false)),
                2 to listOf(PlayingCard("CJ", "CLUBS", "J", false)),
                3 to listOf(PlayingCard("CQ", "CLUBS", "Q", false))
            )
        )
        val res = CourtPieceEngine.playCard(state, seatIndex = 0, cardId = "CA")
        assertTrue(res is EngineResult.Success)
        val next = (res as EngineResult.Success).state
        assertEquals(GamePhase.MATCH_OVER, next.phase)
        assertEquals(HandOutcome.BID_FAILED_EARLY, next.lastHandSummary?.outcome)
        assertEquals(0, next.winningTeam)
    }

    @Test
    fun `single-hand mode records highestPersonalBidBySeat during auction`() {
        val state = CourtPieceEngine.startNewMatch(
            seats = seats(4),
            initialDealerSeatIndex = 0,
            isSingleHandMode = true
        ).copy(
            phase = GamePhase.NORMAL_AUCTION,
            currentTurnSeatIndex = 1,
            hands = (0 until 4).associateWith { listOf(PlayingCard("C7", "CLUBS", "7", false)) }
        )
        val res = CourtPieceEngine.submitAuctionBid(state, seatIndex = 1, bid = BidLevel.SIX) { CourtPieceEngine.buildDeck(4) }
        assertTrue(res is EngineResult.Success)
        val next = (res as EngineResult.Success).state
        assertEquals(BidLevel.SIX, next.highestPersonalBidBySeat[1])
    }

    @Test
    fun `traditional multi-hand mode still goes to HAND_FINISHED after one hand`() {
        val state = CourtPieceEngine.startNewMatch(
            seats = seats(4),
            initialDealerSeatIndex = 0,
            isSingleHandMode = false
        ).copy(
            phase = GamePhase.TRICK_PLAYING,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            bidderSeatIndex = 1,
            hiddenTrump = TrumpOption.SPADES,
            trumpRevealed = true,
            teamATricks = 2,
            teamBTricks = 5,
            currentTurnSeatIndex = 1,
            currentTrick = listOf(
                TrickCard(seatIndex = 0, playerUid = "u0", playerName = "P0", card = PlayingCard("C7", "CLUBS", "7", false)),
                TrickCard(seatIndex = 2, playerUid = "u2", playerName = "P2", card = PlayingCard("C8", "CLUBS", "8", false)),
                TrickCard(seatIndex = 3, playerUid = "u3", playerName = "P3", card = PlayingCard("C9", "CLUBS", "9", false))
            ),
            hands = mapOf(0 to emptyList(), 1 to listOf(PlayingCard("CA", "CLUBS", "A", false)), 2 to emptyList(), 3 to emptyList()),
            completedTricks = List(7) { emptyList() }
        )
        val res = CourtPieceEngine.playCard(state, seatIndex = 1, cardId = "CA")
        assertTrue(res is EngineResult.Success)
        val next = (res as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, next.phase)
        assertEquals(null, next.winningTeam)
    }
}
