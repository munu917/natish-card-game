package com.example.audio

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard
import com.example.game.BidLevel
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.TrumpOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameAudioEventTrackerTest {

    private fun seats4(): List<RoomSeat> = (0 until 4).map { idx ->
        RoomSeat(uid = "u$idx", displayName = "P$idx", seatIndex = idx, teamIndex = idx % 2, ready = true)
    }

    private fun trickCard(seat: Int, id: String, suit: CardSuit, rank: String): TrickCard =
        TrickCard(
            seatIndex = seat,
            playerUid = "u$seat",
            playerName = "P$seat",
            card = PlayingCard(id = id, suit = suit.name, rank = rank, joker = false)
        )

    @Test
    fun initialSnapshotAndIdenticalRecompositionEmitZeroSounds() {
        val tracker = GameAudioEventTracker()
        val initial = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTrick = listOf(trickCard(1, "SA", CardSuit.SPADES, "A"))
        )

        assertTrue(tracker.onStateChanged(initial, mySeatIndex = 0).isEmpty())
        assertTrue(tracker.onStateChanged(initial.copy(), mySeatIndex = 0).isEmpty())
        assertTrue(tracker.onStateChanged(initial.copy(statusMessage = "Wait turn"), mySeatIndex = 0).isEmpty())
    }

    @Test
    fun cardPlayAndTrumpRevealEmitExpectedEffects() {
        val tracker = GameAudioEventTracker()
        val s0 = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            trumpRevealed = false,
            hiddenTrump = TrumpOption.HEARTS
        )
        assertTrue(tracker.onStateChanged(s0, mySeatIndex = 0).isEmpty())

        val s1 = s0.copy(currentTrick = listOf(trickCard(0, "SA", CardSuit.SPADES, "A")))
        assertEquals(listOf(GameSoundEffect.CARD_PLAY), tracker.onStateChanged(s1, mySeatIndex = 0))

        val s2 = s1.copy(trumpRevealed = true)
        assertEquals(listOf(GameSoundEffect.TRUMP_REVEAL), tracker.onStateChanged(s2, mySeatIndex = 0))
    }

    @Test
    fun trickWinAndTrickLoseEmitCardPlayThenOutcome() {
        val tracker = GameAudioEventTracker()
        val trickInProgress = listOf(
            trickCard(0, "SA", CardSuit.SPADES, "A"),
            trickCard(1, "S8", CardSuit.SPADES, "8"),
            trickCard(2, "S9", CardSuit.SPADES, "9")
        )
        val s0 = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTrick = trickInProgress,
            teamATricks = 0,
            teamBTricks = 0
        )
        tracker.onStateChanged(s0, mySeatIndex = 0) // Seat 0 = Team A

        // Team A wins Trick 1
        val completedA = trickInProgress + trickCard(3, "S10", CardSuit.SPADES, "10")
        val s1 = s0.copy(
            currentTrick = emptyList(),
            lastCompletedTrick = completedA,
            lastTrickWinnerSeatIndex = 0,
            teamATricks = 1,
            teamBTricks = 0
        )
        assertEquals(
            listOf(GameSoundEffect.CARD_PLAY, GameSoundEffect.TRICK_WIN),
            tracker.onStateChanged(s1, mySeatIndex = 0)
        )
        // Viewing same transition from Team B perspective -> TRICK_LOSE
        val trackerB = GameAudioEventTracker()
        trackerB.onStateChanged(s0, mySeatIndex = 1)
        assertEquals(
            listOf(GameSoundEffect.CARD_PLAY, GameSoundEffect.TRICK_LOSE),
            trackerB.onStateChanged(s1, mySeatIndex = 1)
        )
    }

    @Test
    fun matchOverEmitsMatchWinOrLoseWithoutExtraTrickSound() {
        val tracker = GameAudioEventTracker()
        val s0 = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            currentTrick = listOf(trickCard(0, "SA", CardSuit.SPADES, "A")),
            teamATricks = 4,
            teamBTricks = 3
        )
        tracker.onStateChanged(s0, mySeatIndex = 0)

        val completed = s0.currentTrick + trickCard(1, "S8", CardSuit.SPADES, "8")
        val matchEnd = s0.copy(
            phase = GamePhase.MATCH_OVER,
            currentTrick = emptyList(),
            lastCompletedTrick = completed,
            lastTrickWinnerSeatIndex = 0,
            teamATricks = 5,
            winningTeam = 0
        )
        assertEquals(
            listOf(GameSoundEffect.CARD_PLAY, GameSoundEffect.MATCH_WIN),
            tracker.onStateChanged(matchEnd, mySeatIndex = 0)
        )

        val trackerLoser = GameAudioEventTracker()
        trackerLoser.onStateChanged(s0, mySeatIndex = 1)
        assertEquals(
            listOf(GameSoundEffect.CARD_PLAY, GameSoundEffect.MATCH_LOSE),
            trackerLoser.onStateChanged(matchEnd, mySeatIndex = 1)
        )
    }

    @Test
    fun handTransitionResetsBaselineCleanly() {
        val tracker = GameAudioEventTracker()
        val hand1Done = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            handNumber = 1,
            phase = GamePhase.HAND_FINISHED,
            teamATricks = 5,
            teamBTricks = 3,
            trumpRevealed = true
        )
        tracker.onStateChanged(hand1Done, mySeatIndex = 0)

        val hand2Start = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            handNumber = 2,
            phase = GamePhase.NORMAL_AUCTION,
            teamATricks = 0,
            teamBTricks = 0,
            trumpRevealed = false
        )
        assertTrue(tracker.onStateChanged(hand2Start, mySeatIndex = 0).isEmpty())
    }

    @Test
    fun stagedOneSecondViewAndCollectionEmitsCardPlayThenSingleTrickOutcome() {
        val tracker = GameAudioEventTracker()
        val trick3 = listOf(
            trickCard(0, "SA", CardSuit.SPADES, "A"),
            trickCard(1, "S8", CardSuit.SPADES, "8"),
            trickCard(2, "S9", CardSuit.SPADES, "9")
        )
        val trick4 = trick3 + trickCard(3, "S10", CardSuit.SPADES, "10")
        val s0 = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTrick = trick3,
            teamATricks = 0,
            teamBTricks = 0
        )
        tracker.onStateChanged(s0, mySeatIndex = 0)

        // Phase 1: All 4 cards stay centered for 1s, score still 0-0
        val phase1View = s0.copy(currentTrick = trick4)
        assertEquals(listOf(GameSoundEffect.CARD_PLAY), tracker.onStateChanged(phase1View, mySeatIndex = 0))

        // Phase 2: Collection animation runs with currentTrick cleared, score still 0-0
        val phase2Collect = phase1View.copy(
            currentTrick = emptyList(),
            lastCompletedTrick = trick4,
            lastTrickWinnerSeatIndex = 0
        )
        assertTrue(tracker.onStateChanged(phase2Collect, mySeatIndex = 0).isEmpty())

        // Phase 3: Score increments -> emits ONLY TRICK_WIN (no duplicate CARD_PLAY)
        val phase3Scored = phase2Collect.copy(teamATricks = 1)
        assertEquals(listOf(GameSoundEffect.TRICK_WIN), tracker.onStateChanged(phase3Scored, mySeatIndex = 0))
    }
}
