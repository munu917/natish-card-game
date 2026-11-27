package com.example.game

import com.example.data.model.RoomSeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class CourtPieceBotAiTest {

    private fun makeSeats(count: Int): List<RoomSeat> = (0 until count).map { idx ->
        RoomSeat(
            uid = "bot_$idx",
            displayName = CourtPieceEngine.seatCode(idx, count),
            avatarIndex = idx,
            seatIndex = idx,
            teamIndex = idx % 2,
            ready = true
        )
    }

    @Test
    fun botAiCompletesFull4PlayerAnd6PlayerMatchesCleanly() {
        for (playerCount in listOf(4, 6)) {
            val rng = Random(42L + playerCount)
            var state = CourtPieceEngine.startNewMatch(
                seats = makeSeats(playerCount),
                initialDealerSeatIndex = 0,
                deck = CourtPieceEngine.shuffledDeck(playerCount, rng)
            )
            var safetySteps = 0
            var handsCompleted = 0

            while (state.phase != GamePhase.MATCH_OVER && handsCompleted < 25 && safetySteps < 5000) {
                safetySteps++
                if (state.phase == GamePhase.HAND_FINISHED) {
                    handsCompleted++
                    assertEquals(0, state.currentTrick.size)
                    val next = CourtPieceEngine.startNextHand(
                        state,
                        CourtPieceEngine.shuffledDeck(playerCount, rng)
                    ) as EngineResult.Success
                    state = next.state
                    continue
                }

                val seat = state.currentTurnSeatIndex
                val action = CourtPieceBotAi.decideNextAction(state, seat)
                val result = when (action) {
                    is BotAction.Bid -> CourtPieceEngine.submitAuctionBid(
                        state, seat, action.level
                    ) { CourtPieceEngine.shuffledDeck(playerCount, rng) }
                    is BotAction.SelectTrump -> CourtPieceEngine.selectNormalTrump(state, seat, action.option)
                    is BotAction.DecideNareshCourt -> CourtPieceEngine.decideNareshCourt(state, seat, action.declare)
                    is BotAction.RevealTrump -> CourtPieceEngine.revealTrump(state, seat)
                    is BotAction.PlayCard -> CourtPieceEngine.playCard(state, seat, action.cardId)
                    is BotAction.MidHandBid -> CourtPieceEngine.submitMidHandBid(state, seat, action.raised)
                }

                assertTrue("Illegal bot move in $playerCount-player game: $result", result is EngineResult.Success)
                state = (result as EngineResult.Success).state

                // Verify hand sizes invariant
                if (state.phase == GamePhase.TRICK_PLAYING) {
                    for (s in 0 until playerCount) {
                        assertTrue(state.handForSeat(s).size <= 8)
                    }
                }
            }

            assertTrue("Expected match or 25 hands to complete within step budget", safetySteps < 5000)
            assertTrue(
                state.phase == GamePhase.MATCH_OVER || handsCompleted >= 25
            )
            if (state.phase == GamePhase.MATCH_OVER) {
                assertTrue(state.normalPenaltyA >= 52 || state.normalPenaltyB >= 52)
            }
        }
    }
}
