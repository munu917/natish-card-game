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
                if (state.phase == GamePhase.TRUMP_PICKER_REVEAL) {
                    val completed = CourtPieceEngine.completeTrumpPickerReveal(state)
                    assertTrue("Failed to complete Trump Picker reveal: $completed", completed is EngineResult.Success)
                    state = (completed as EngineResult.Success).state
                    continue
                }

                val seat = state.currentTurnSeatIndex
                val action = CourtPieceBotAi.decideNextAction(state, seat)
                val result = when (action) {
                    is BotAction.Bid -> CourtPieceEngine.submitAuctionBid(
                        state, seat, action.level
                    ) { CourtPieceEngine.shuffledDeck(playerCount, rng) }
                    is BotAction.SelectTrump -> CourtPieceEngine.selectNormalTrump(state, seat, action.option)
                    is BotAction.SelectTrumpPicker -> CourtPieceEngine.startTrumpPickerSelection(state, seat)
                    is BotAction.PickTrumpFromThree -> CourtPieceEngine.pickTrumpFromThreeCards(state, seat, action.candidateIndex)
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

    @Test
    fun botAiCompletesNareshCourtIn4PAnd6PWithoutObserverTurns() {
        for (playerCount in listOf(4, 6)) {
            val deck = CourtPieceEngine.buildDeck(playerCount).filterNot { it.joker }
            val jokerCard = com.example.data.model.PlayingCard(
                id = "JOKER",
                suit = com.example.data.model.CardSuit.NONE.name,
                rank = "JOKER",
                joker = true
            )
            // Give seat 0 Joker + Aces/Kings so chooser is strong, distributed evenly
            val seat0Cards = listOf(jokerCard) + deck.take(7)
            val rest = deck.drop(7)
            val hands = mutableMapOf(0 to CourtPieceEngine.sortHandForDisplay(seat0Cards))
            var cursor = 0
            for (seat in 1 until playerCount) {
                hands[seat] = CourtPieceEngine.sortHandForDisplay(rest.subList(cursor, cursor + 8))
                cursor += 8
            }

            val base = CourtPieceGameState(
                playerCount = playerCount,
                seats = makeSeats(playerCount),
                phase = GamePhase.NARESH_COURT_DECISION,
                currentTurnSeatIndex = 0,
                jokerHolderSeatIndex = 0,
                bidderSeatIndex = 1,
                finalBid = BidLevel.FIVE,
                finalBidTarget = 5,
                hands = hands
            )
            var state = (CourtPieceEngine.decideNareshCourt(base, 0, chooseNareshCourt = true) as EngineResult.Success).state

            var steps = 0
            while (state.phase == GamePhase.TRICK_PLAYING && steps < 100) {
                steps++
                val seat = state.currentTurnSeatIndex
                assertTrue(!CourtPieceEngine.isSeatObserver(state, seat))
                val action = CourtPieceBotAi.decideNextAction(state, seat)
                assertTrue(action is BotAction.PlayCard)
                val cardId = (action as BotAction.PlayCard).cardId
                val res = CourtPieceEngine.playCard(state, seat, cardId)
                assertTrue("NC bot play failed in ${playerCount}P: $res", res is EngineResult.Success)
                state = (res as EngineResult.Success).state
            }

            assertEquals(GamePhase.HAND_FINISHED, state.phase)
            // Teammate observers on Team A (seats 2, 4) never played a card
            for (obs in 2 until playerCount step 2) {
                assertEquals(8, state.handForSeat(obs).size)
            }
        }
    }

    @Test
    fun botAiCompletesTrumpPickerHandsCleanlyIn4PAnd6P() {
        for (playerCount in listOf(4, 6)) {
            val rng = Random(1234L + playerCount)
            var state = CourtPieceEngine.startNewMatch(
                seats = makeSeats(playerCount),
                initialDealerSeatIndex = 0,
                deck = CourtPieceEngine.shuffledDeck(playerCount, rng)
            )
            var forcedPickerThisHand = false
            var steps = 0
            while (state.phase != GamePhase.HAND_FINISHED && state.phase != GamePhase.MATCH_OVER && steps < 300) {
                steps++
                if (state.phase == GamePhase.TRUMP_PICKER_REVEAL) {
                    val res = CourtPieceEngine.completeTrumpPickerReveal(state)
                    assertTrue("completeTrumpPickerReveal failed in ${playerCount}P: $res", res is EngineResult.Success)
                    state = (res as EngineResult.Success).state
                    continue
                }
                val seat = state.currentTurnSeatIndex
                val action = if (state.phase == GamePhase.TRUMP_SELECTION && !forcedPickerThisHand) {
                    forcedPickerThisHand = true
                    BotAction.SelectTrumpPicker
                } else {
                    CourtPieceBotAi.decideNextAction(state, seat)
                }
                val res = when (action) {
                    is BotAction.Bid -> CourtPieceEngine.submitAuctionBid(
                        state, seat, action.level
                    ) { CourtPieceEngine.shuffledDeck(playerCount, rng) }
                    is BotAction.SelectTrump -> CourtPieceEngine.selectNormalTrump(state, seat, action.option)
                    is BotAction.SelectTrumpPicker -> CourtPieceEngine.startTrumpPickerSelection(state, seat)
                    is BotAction.PickTrumpFromThree -> CourtPieceEngine.pickTrumpFromThreeCards(state, seat, action.candidateIndex)
                    is BotAction.DecideNareshCourt -> CourtPieceEngine.decideNareshCourt(state, seat, action.declare)
                    is BotAction.RevealTrump -> CourtPieceEngine.revealTrump(state, seat)
                    is BotAction.PlayCard -> CourtPieceEngine.playCard(state, seat, action.cardId)
                    is BotAction.MidHandBid -> CourtPieceEngine.submitMidHandBid(state, seat, action.raised)
                }
                assertTrue("Trump Picker bot step failed in ${playerCount}P at phase=${state.phase}: $res", res is EngineResult.Success)
                state = (res as EngineResult.Success).state
            }
            assertTrue(forcedPickerThisHand)
            assertTrue(state.phase == GamePhase.HAND_FINISHED || state.phase == GamePhase.MATCH_OVER)
            assertEquals(0, state.currentTrick.size)
        }
    }
}
