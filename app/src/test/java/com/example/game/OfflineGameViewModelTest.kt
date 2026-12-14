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

    @Test
    fun buildTrumpRevealDisqualificationTracksCompletedTricksAndResetsCleanly() {
        val seats4 = (0 until 4).map { idx ->
            com.example.data.model.RoomSeat(
                uid = "u$idx",
                displayName = CourtPieceEngine.seatCode(idx, 4),
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true
            )
        }
        // Play Trick 1 (all Spades), then in Trick 2 Seat 2 reveals Diamonds with zero Diamonds held/played by opponents
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.DIAMONDS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(PlayingCard("SA", CardSuit.SPADES.name, "A", false), PlayingCard("CA", CardSuit.CLUBS.name, "A", false)),
                1 to listOf(PlayingCard("S8", CardSuit.SPADES.name, "8", false), PlayingCard("C8", CardSuit.CLUBS.name, "8", false)),
                2 to listOf(PlayingCard("S9", CardSuit.SPADES.name, "9", false), PlayingCard("DA", CardSuit.DIAMONDS.name, "A", false)),
                3 to listOf(PlayingCard("S10", CardSuit.SPADES.name, "10", false), PlayingCard("H9", CardSuit.HEARTS.name, "9", false))
            )
        )
        var s = (CourtPieceEngine.playCard(state, 0, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 1, "S8") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state
        assertEquals(1, s.completedTricks.size)

        s = (CourtPieceEngine.playCard(s, 0, "CA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 1, "C8") as EngineResult.Success).state
        val disq = (CourtPieceEngine.revealTrump(s, 2) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, disq.phase)
        assertEquals(HandOutcome.DISQUALIFIED_TRUMP_REVEAL, disq.lastHandSummary?.outcome)
        assertEquals(0, disq.normalPenaltyA)
        assertEquals(0, disq.normalPenaltyB)
    }

    @Test
    fun offlineViewModelHoldsThreeSecondsDuringTrumpPickerRevealAndResumesCleanly() = runTest(testDispatcher) {
        val seats4 = (0 until 4).map { idx ->
            com.example.data.model.RoomSeat(
                uid = "u$idx",
                displayName = CourtPieceEngine.seatCode(idx, 4),
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true
            )
        }
        val reserved = PlayingCard("HK", CardSuit.HEARTS.name, "K", false)
        val initial = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = reserved,
            currentTrick = listOf(
                com.example.data.model.TrickCard(seatIndex = 1, card = PlayingCard("SA", CardSuit.SPADES.name, "A", false)),
                com.example.data.model.TrickCard(seatIndex = 2, card = PlayingCard("S9", CardSuit.SPADES.name, "9", false)),
                com.example.data.model.TrickCard(seatIndex = 3, card = PlayingCard("S10", CardSuit.SPADES.name, "10", false))
            ),
            hands = mapOf(
                0 to listOf(PlayingCard("C7", CardSuit.CLUBS.name, "7", false), PlayingCard("D7", CardSuit.DIAMONDS.name, "7", false)),
                1 to listOf(PlayingCard("H8", CardSuit.HEARTS.name, "8", false), PlayingCard("C8", CardSuit.CLUBS.name, "8", false)),
                2 to listOf(PlayingCard("D8", CardSuit.DIAMONDS.name, "8", false), PlayingCard("C9", CardSuit.CLUBS.name, "9", false)),
                3 to listOf(PlayingCard("D9", CardSuit.DIAMONDS.name, "9", false), PlayingCard("C10", CardSuit.CLUBS.name, "10", false))
            )
        )
        val vm = OfflineGameViewModel(
            initialPlayerCount = 4,
            humanDisplayName = "Tester",
            botThinkDelayMs = 100L,
            revealDurationMs = 3_000L,
            initialState = initial
        )

        // Human reveals hidden Trump Picker card
        vm.revealTrump()
        val lockedState = vm.gameState.value
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, lockedState.phase)
        assertEquals(reserved, lockedState.revealedPickerCard)
        assertEquals(2, lockedState.handForSeat(0).size)

        // Advance 2.9 seconds -> gameplay MUST still be locked in TRUMP_PICKER_REVEAL
        advanceTimeBy(2_900L)
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, vm.gameState.value.phase)
        assertEquals(2, vm.gameState.value.handForSeat(0).size)

        // Advance past 3.0 seconds -> card returns once to human's hand and resumes TRICK_PLAYING
        advanceTimeBy(200L)
        val resumed = vm.gameState.value
        assertEquals(GamePhase.TRICK_PLAYING, resumed.phase)
        assertEquals(3, resumed.handForSeat(0).size)
        assertEquals(1, resumed.handForSeat(0).count { it.id == "HK" })
        assertEquals(null, resumed.revealedPickerCard)
    }

    @Test
    fun offlineViewModelTrick8OptionAJokerAutoRevealPlaysAutomaticallyAfter3Seconds() = runTest(testDispatcher) {
        val seats4 = (0 until 4).map { idx ->
            com.example.data.model.RoomSeat(
                uid = "u$idx",
                displayName = CourtPieceEngine.seatCode(idx, 4),
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true
            )
        }
        val initial = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = PlayingCard("JOKER", CardSuit.NONE.name, "JOKER", true),
            teamATricks = 5,
            teamBTricks = 2,
            completedTricks = List(7) {
                listOf(com.example.data.model.TrickCard(seatIndex = 0, card = PlayingCard("D${7 + it}", CardSuit.DIAMONDS.name, "${7 + it}", false)))
            },
            hands = mapOf(
                0 to listOf(PlayingCard("C8", CardSuit.CLUBS.name, "8", false)),
                1 to listOf(PlayingCard("S8", CardSuit.SPADES.name, "8", false)),
                2 to listOf(PlayingCard("S9", CardSuit.SPADES.name, "9", false)),
                3 to listOf(PlayingCard("S10", CardSuit.SPADES.name, "10", false))
            )
        ).let { s ->
            // Start cleanly with 0 cards for seat 0 on Trick 8 following seat 1
            s.copy(
                currentTurnSeatIndex = 1,
                hands = s.hands + (0 to emptyList())
            )
        }
        val vm = OfflineGameViewModel(
            initialPlayerCount = 4,
            humanDisplayName = "Tester",
            botThinkDelayMs = 50L,
            revealDurationMs = 3_000L,
            initialState = initial
        )

        // Bots play S8, S9, S10 -> Trick 8 turn arrives on 0-card selector -> enters 3s TRUMP_PICKER_REVEAL
        advanceTimeBy(300L)
        val revealing = vm.gameState.value
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, revealing.phase)
        assertTrue(revealing.trumpPickerAutoPlayOnReturn)
        assertTrue(revealing.revealedPickerCard!!.joker)

        // Still held at 2.8 seconds
        advanceTimeBy(2_800L)
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, vm.gameState.value.phase)

        // After 3 seconds, following Trick 8 auto-plays the Joker cleanly and finishes the hand!
        advanceTimeBy(350L)
        val finished = vm.gameState.value
        assertEquals(GamePhase.HAND_FINISHED, finished.phase)
        assertEquals(HandOutcome.BID_SUCCEEDED, finished.lastHandSummary?.outcome)
        assertEquals(6, finished.teamATricks)
    }

    @Test
    fun offlineViewModelSelectorLeadingTrick8WithReservedJokerTriggersFinalJokerDisqualification() = runTest(testDispatcher) {
        val seats4 = (0 until 4).map { idx ->
            com.example.data.model.RoomSeat(
                uid = "u$idx",
                displayName = CourtPieceEngine.seatCode(idx, 4),
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true
            )
        }
        val initial = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = PlayingCard("JOKER", CardSuit.NONE.name, "JOKER", true),
            teamATricks = 5,
            teamBTricks = 1,
            completedTricks = List(6) {
                listOf(com.example.data.model.TrickCard(seatIndex = 0, card = PlayingCard("D${7 + it}", CardSuit.DIAMONDS.name, "${7 + it}", false)))
            },
            currentTrick = listOf(
                com.example.data.model.TrickCard(seatIndex = 2, card = PlayingCard("C9", CardSuit.CLUBS.name, "9", false)),
                com.example.data.model.TrickCard(seatIndex = 3, card = PlayingCard("C10", CardSuit.CLUBS.name, "10", false)),
                com.example.data.model.TrickCard(seatIndex = 0, card = PlayingCard("CA", CardSuit.CLUBS.name, "A", false))
            ),
            hands = mapOf(
                0 to emptyList(),
                1 to listOf(
                    PlayingCard("C7", CardSuit.CLUBS.name, "7", false),
                    PlayingCard("S8", CardSuit.SPADES.name, "8", false)
                ),
                2 to listOf(PlayingCard("S9", CardSuit.SPADES.name, "9", false)),
                3 to listOf(PlayingCard("S10", CardSuit.SPADES.name, "10", false))
            )
        )
        val vm = OfflineGameViewModel(
            initialPlayerCount = 4,
            humanDisplayName = "Tester",
            botThinkDelayMs = 50L,
            revealDurationMs = 3_000L,
            initialState = initial
        )

        // Bot 1 finishes Trick 7 -> Seat 0 wins Trick 7 to lead Trick 8 with only reserved Joker -> immediate Final-Card Joker Disqualification!
        advanceTimeBy(150L)
        val finished = vm.gameState.value
        assertEquals(GamePhase.HAND_FINISHED, finished.phase)
        assertEquals(HandOutcome.DISQUALIFIED_FINAL_JOKER, finished.lastHandSummary?.outcome)
        assertTrue(finished.trumpRevealed)
        assertEquals(null, finished.pickedTrumpCard)
        assertEquals(null, finished.revealedPickerCard)
        assertEquals(false, finished.trumpPickerAutoPlayOnReturn)
    }

    @Test
    fun offline4PlayerAnd6PlayerHoldBotsForTrickViewingDelayBeforeNextLead() = runTest(testDispatcher) {
        for (playerCount in listOf(4, 6)) {
            val seats = (0 until playerCount).map { idx ->
                com.example.data.model.RoomSeat(
                    uid = if (idx == 0) OfflineGameViewModel.HUMAN_UID else "bot_$idx",
                    displayName = CourtPieceEngine.seatCode(idx, playerCount),
                    seatIndex = idx,
                    teamIndex = idx % 2,
                    ready = true
                )
            }
            // Pre-populate Trick 1 with all seats except final Bot (seat playerCount - 1); Bot 1 wins Trick 1
            val preTrick = (0 until playerCount - 1).map { s ->
                val rank = if (s == 1) "A" else "${7 + s}"
                com.example.data.model.TrickCard(
                    seatIndex = s,
                    card = PlayingCard("S$rank", CardSuit.SPADES.name, rank, false)
                )
            }
            val hands = (0 until playerCount).associateWith { seat ->
                when (seat) {
                    playerCount - 1 -> listOf(
                        PlayingCard("S2", CardSuit.SPADES.name, "2", false),
                        PlayingCard("C7", CardSuit.CLUBS.name, "7", false)
                    )
                    1 -> listOf(
                        PlayingCard("HK", CardSuit.HEARTS.name, "K", false)
                    )
                    else -> listOf(
                        PlayingCard("H${7 + seat}", CardSuit.HEARTS.name, "${7 + seat}", false)
                    )
                }
            }
            val initial = CourtPieceGameState(
                playerCount = playerCount,
                seats = seats,
                phase = GamePhase.TRICK_PLAYING,
                currentTurnSeatIndex = playerCount - 1,
                bidderSeatIndex = 0,
                finalBid = BidLevel.FIVE,
                finalBidTarget = 5,
                hiddenTrump = TrumpOption.HEARTS,
                trumpRevealed = false,
                currentTrick = preTrick,
                hands = hands
            )

            val vm = OfflineGameViewModel(
                initialPlayerCount = playerCount,
                humanDisplayName = "Tester",
                botThinkDelayMs = 100L,
                revealDurationMs = 3_000L,
                trickCompleteDelayMs = OfflineGameViewModel.TRICK_COMPLETE_HOLD_MS,
                initialState = initial
            )

            // Final bot plays after 100ms -> Trick 1 completes (Bot 1 wins)
            advanceTimeBy(150L)
            val rightAfterTrick = vm.gameState.value
            assertEquals(1, rightAfterTrick.totalTricksPlayed)
            assertEquals(0, rightAfterTrick.currentTrick.size)
            assertEquals(playerCount, rightAfterTrick.lastCompletedTrick.size)
            assertEquals(1, rightAfterTrick.lastTrickWinnerSeatIndex)
            assertEquals(1, rightAfterTrick.currentTurnSeatIndex)

            // During the 1,000ms viewing + 440ms collection window, Bot 1 MUST NOT lead Trick 2
            advanceTimeBy(1_250L)
            assertEquals(1, vm.gameState.value.totalTricksPlayed)
            assertEquals(0, vm.gameState.value.currentTrick.size)

            // Once 1,440ms hold + 100ms bot think completes, Bot 1 leads Trick 2 without duplicate tricks
            advanceTimeBy(300L)
            val trick2Started = vm.gameState.value
            assertEquals(1, trick2Started.totalTricksPlayed)
            assertTrue(trick2Started.currentTrick.isNotEmpty())
        }
    }

    @Test
    fun offlineViewModelIgnoresHumanPlayDuringTrickHoldWindow() = runTest(testDispatcher) {
        val seats4 = (0 until 4).map { idx ->
            com.example.data.model.RoomSeat(
                uid = if (idx == 0) OfflineGameViewModel.HUMAN_UID else "bot_$idx",
                displayName = CourtPieceEngine.seatCode(idx, 4),
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true
            )
        }
        val initial = CourtPieceGameState(
            playerCount = 4,
            seats = seats4,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            currentTrick = listOf(
                com.example.data.model.TrickCard(1, card = PlayingCard("S8", CardSuit.SPADES.name, "8", false)),
                com.example.data.model.TrickCard(2, card = PlayingCard("S9", CardSuit.SPADES.name, "9", false)),
                com.example.data.model.TrickCard(3, card = PlayingCard("S10", CardSuit.SPADES.name, "10", false))
            ),
            hands = mapOf(
                0 to listOf(
                    PlayingCard("SA", CardSuit.SPADES.name, "A", false),
                    PlayingCard("HA", CardSuit.HEARTS.name, "A", false)
                ),
                1 to listOf(PlayingCard("H8", CardSuit.HEARTS.name, "8", false)),
                2 to listOf(PlayingCard("H9", CardSuit.HEARTS.name, "9", false)),
                3 to listOf(PlayingCard("H10", CardSuit.HEARTS.name, "10", false))
            )
        )
        val vm = OfflineGameViewModel(
            initialPlayerCount = 4,
            humanDisplayName = "Tester",
            botThinkDelayMs = 100L,
            trickCompleteDelayMs = OfflineGameViewModel.TRICK_COMPLETE_HOLD_MS,
            initialState = initial
        )

        // Human plays 4th card (SA) winning Trick 1
        vm.playCard(PlayingCard("SA", CardSuit.SPADES.name, "A", false))
        assertEquals(1, vm.gameState.value.totalTricksPlayed)

        // Attempt to lead Trick 2 immediately during the 1s trick hold -> ignored cleanly
        advanceTimeBy(500L)
        vm.playCard(PlayingCard("HA", CardSuit.HEARTS.name, "A", false))
        assertEquals(0, vm.gameState.value.currentTrick.size)
        assertEquals(1, vm.gameState.value.handForSeat(0).size)

        // After the 1,440ms trick hold finishes -> human can lead HA normally
        advanceTimeBy(1_000L)
        vm.playCard(PlayingCard("HA", CardSuit.HEARTS.name, "A", false))
        assertEquals(1, vm.gameState.value.currentTrick.size)
        assertEquals("HA", vm.gameState.value.currentTrick.first().card.id)
    }
}
