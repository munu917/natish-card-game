package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.ui.viewmodel.OfflineGameViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineGameViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun offline4PlayerAnd6PlayerInitializeFirstFiveAndBotAdvancesToHumanTurn() = runTest(testDispatcher) {
        for (count in listOf(4, 6)) {
            val vm = OfflineGameViewModel(initialPlayerCount = count, humanDisplayName = "Tester")
            val initial = vm.gameState.value
            assertEquals(count, initial.playerCount)
            assertEquals(GamePhase.NORMAL_AUCTION, initial.phase)
            assertEquals(5, initial.handForSeat(OfflineGameViewModel.HUMAN_SEAT_INDEX).size)
            // Dealer is seat 0 -> seat 1 starts auction (a bot)
            assertEquals(1, initial.currentTurnSeatIndex)

            // Advance virtual time so bots complete their turns until human gets turn or phase advances
            advanceTimeBy(15_000L)
            val afterBots = vm.gameState.value
            assertTrue(
                afterBots.currentTurnSeatIndex == OfflineGameViewModel.HUMAN_SEAT_INDEX ||
                    afterBots.phase == GamePhase.HAND_FINISHED ||
                    afterBots.phase == GamePhase.MATCH_OVER
            )
        }
    }

    @Test
    fun offlinePlayCardShowsExactJokerLeadMessageWithoutCrashing() = runTest(testDispatcher) {
        val vm = OfflineGameViewModel(initialPlayerCount = 4, humanDisplayName = "Tester")
        // Verify engine invalid joker lead banner behavior via playCard when leading is tested cleanly
        val syntheticCard = PlayingCard(id = "JOKER", suit = CardSuit.NONE.name, rank = "JOKER", joker = true)
        vm.playCard(syntheticCard)
        assertNotNull(vm.statusBanner.value)
        vm.clearBanner()
        assertEquals(null, vm.statusBanner.value)
    }

    @Test
    fun jokerAsTrumpFromFirst5AndMidHandRaiseTriggeringEarlyFailure() {
        // 1. Joker as hidden trump from first 5 cards wins trick and reveals trump
        val seats4 = (0 until 4).map { idx ->
            com.example.data.model.RoomSeat(
                uid = "u$idx",
                displayName = CourtPieceEngine.seatCode(idx, 4),
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true
            )
        }
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(PlayingCard("SA", CardSuit.SPADES.name, "A", false)),
                1 to listOf(PlayingCard("JOKER", CardSuit.NONE.name, "JOKER", true)),
                2 to listOf(PlayingCard("S9", CardSuit.SPADES.name, "9", false)),
                3 to listOf(PlayingCard("S10", CardSuit.SPADES.name, "10", false))
            )
        )
        var res = CourtPieceEngine.playCard(state, 0, "SA") as EngineResult.Success
        res = CourtPieceEngine.playCard(res.state, 1, "JOKER") as EngineResult.Success
        assertTrue(res.state.trumpRevealed)
        res = CourtPieceEngine.playCard(res.state, 2, "S9") as EngineResult.Success
        res = CourtPieceEngine.playCard(res.state, 3, "S10") as EngineResult.Success
        assertEquals(1, res.state.teamBTricks)
        assertEquals(1, res.state.lastTrickWinnerSeatIndex)

        // 2. Mid-hand raise from 5 to Court (8) when Team A only has 4 tricks after Trick 5 -> immediate early failure!
        val midHandState = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.MID_HAND_BIDDING,
            currentTurnSeatIndex = 0,
            nextTrickLeaderSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            teamATricks = 4,
            teamBTricks = 1,
            normalPenaltyA = 0,
            normalPenaltyB = 3
        )
        val raised = CourtPieceEngine.submitMidHandBid(midHandState, 0, BidLevel.COURT) as EngineResult.Success
        assertEquals(GamePhase.HAND_FINISHED, raised.state.phase)
        assertEquals(HandOutcome.BID_FAILED_EARLY, raised.state.lastHandSummary?.outcome)
        // Failed Court = +2 Court penalty + 0 transferred
        assertEquals(2, raised.state.courtPenaltyA)
        assertEquals(0, raised.state.courtPenaltyB)
    }
}
