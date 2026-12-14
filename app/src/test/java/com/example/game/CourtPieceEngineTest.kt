package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CourtPieceEngineTest {

    private fun seats4(): List<RoomSeat> = (0 until 4).map { idx ->
        RoomSeat(
            uid = "u$idx",
            displayName = CourtPieceEngine.seatCode(idx, 4),
            seatIndex = idx,
            teamIndex = idx % 2,
            ready = true
        )
    }

    private fun seats6(): List<RoomSeat> = (0 until 6).map { idx ->
        RoomSeat(
            uid = "u$idx",
            displayName = CourtPieceEngine.seatCode(idx, 6),
            seatIndex = idx,
            teamIndex = idx % 2,
            ready = true
        )
    }

    private fun card(suit: CardSuit, rank: String): PlayingCard =
        PlayingCard(id = "${suit.name.first()}$rank", suit = suit.name, rank = rank, joker = false)

    private fun joker(): PlayingCard =
        PlayingCard(id = "JOKER", suit = CardSuit.NONE.name, rank = "JOKER", joker = true)

    @Test
    fun deckComposition4PAnd6PAreExact() {
        val deck4 = CourtPieceEngine.buildDeck(4)
        assertEquals(32, deck4.size)
        assertEquals(32, deck4.map { it.id }.toSet().size)
        assertFalse(deck4.any { it.suit == CardSuit.SPADES.name && it.rank == "7" })
        assertEquals(1, deck4.count { it.joker })

        val deck6 = CourtPieceEngine.buildDeck(6)
        assertEquals(48, deck6.size)
        assertEquals(48, deck6.map { it.id }.toSet().size)
        assertFalse(deck6.any { it.suit == CardSuit.SPADES.name && it.rank == "3" })
        assertEquals(1, deck6.count { it.joker })
    }

    @Test
    fun seatCodesAndTeamsMatchAnticlockwiseRulebook() {
        assertEquals("P1", CourtPieceEngine.seatCode(0, 4))
        assertEquals("P4", CourtPieceEngine.seatCode(1, 4))
        assertEquals("P3", CourtPieceEngine.seatCode(2, 4))
        assertEquals("P2", CourtPieceEngine.seatCode(3, 4))
        assertEquals(0, CourtPieceEngine.teamForSeat(0)) // P1 Team A
        assertEquals(1, CourtPieceEngine.teamForSeat(1)) // P4 Team B
        assertEquals(0, CourtPieceEngine.teamForSeat(2)) // P3 Team A
        assertEquals(1, CourtPieceEngine.teamForSeat(3)) // P2 Team B

        assertEquals("P1", CourtPieceEngine.seatCode(0, 6))
        assertEquals("P6", CourtPieceEngine.seatCode(1, 6))
        assertEquals("P5", CourtPieceEngine.seatCode(2, 6))
        assertEquals("P4", CourtPieceEngine.seatCode(3, 6))
        assertEquals("P3", CourtPieceEngine.seatCode(4, 6))
        assertEquals("P2", CourtPieceEngine.seatCode(5, 6))
    }

    @Test
    fun dealing5Plus3AndJokerTrumpEligibilityFromFirst5Only() {
        // Put Joker in seat 1's *second* deal (cards 20..31), NOT in first 20 cards
        val ordered = CourtPieceEngine.buildDeck(4).filterNot { it.joker } + joker()
        val state = CourtPieceEngine.startNewMatch(seats4(), initialDealerSeatIndex = 0, deck = ordered)

        assertEquals(GamePhase.NORMAL_AUCTION, state.phase)
        // Dealer is 0 -> starter is 1 (immediately anticlockwise)
        assertEquals(1, state.currentTurnSeatIndex)
        for (s in 0 until 4) {
            assertEquals(5, state.handForSeat(s).size)
        }
        assertEquals(-1, state.jokerInFirstFiveSeatIndex)

        // Seat 1 bids 5, others pass
        var res = CourtPieceEngine.submitAuctionBid(state, 1, BidLevel.FIVE) as EngineResult.Success
        res = CourtPieceEngine.submitAuctionBid(res.state, 2, null) as EngineResult.Success
        res = CourtPieceEngine.submitAuctionBid(res.state, 3, null) as EngineResult.Success
        res = CourtPieceEngine.submitAuctionBid(res.state, 0, null) as EngineResult.Success
        assertEquals(GamePhase.TRUMP_SELECTION, res.state.phase)

        // Seat 1 didn't have Joker in first 5 -> cannot select Joker trump
        assertFalse(TrumpOption.JOKER in CourtPieceEngine.eligibleTrumpOptions(res.state, 1))
        val badTrump = CourtPieceEngine.selectNormalTrump(res.state, 1, TrumpOption.JOKER)
        assertTrue(badTrump is EngineResult.InvalidMove)

        val goodTrump = CourtPieceEngine.selectNormalTrump(res.state, 1, TrumpOption.HEARTS) as EngineResult.Success
        assertEquals(GamePhase.NARESH_COURT_DECISION, goodTrump.state.phase)
        for (s in 0 until 4) {
            assertEquals(8, goodTrump.state.handForSeat(s).size)
        }
        assertTrue(goodTrump.state.jokerHolderSeatIndex in 0..3)
    }

    @Test
    fun normalAuctionAllPassRedealsWithSameDealer() {
        val state = CourtPieceEngine.startNewMatch(seats4(), initialDealerSeatIndex = 2)
        assertEquals(3, state.currentTurnSeatIndex)
        var s = state
        s = (CourtPieceEngine.submitAuctionBid(s, 3, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 0, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 1, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 2, null) as EngineResult.Success).state

        assertEquals(1, s.redealCount)
        assertEquals(2, s.dealerSeatIndex)
        assertEquals(3, s.currentTurnSeatIndex)
        assertEquals(0, s.normalPenaltyA)
        assertEquals(0, s.normalPenaltyB)
        assertEquals(GamePhase.NORMAL_AUCTION, s.phase)
    }

    @Test
    fun normalAuctionAllowsSelfRaiseAndRejectsEqualBid() {
        var s = CourtPieceEngine.startNewMatch(seats4(), initialDealerSeatIndex = 0)
        // Seat 1 bids 5
        s = (CourtPieceEngine.submitAuctionBid(s, 1, BidLevel.FIVE) as EngineResult.Success).state
        // Seat 2 cannot bid equal 5
        assertTrue(CourtPieceEngine.submitAuctionBid(s, 2, BidLevel.FIVE) is EngineResult.InvalidMove)
        // Seat 2, 3 pass, seat 0 bids 6
        s = (CourtPieceEngine.submitAuctionBid(s, 2, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 3, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 0, BidLevel.SIX) as EngineResult.Success).state
        // Seat 1 raises own earlier bid to 7
        s = (CourtPieceEngine.submitAuctionBid(s, 1, BidLevel.SEVEN) as EngineResult.Success).state
        // Seat 0 passes -> Seat 1 wins
        s = (CourtPieceEngine.submitAuctionBid(s, 0, null) as EngineResult.Success).state
        assertEquals(GamePhase.TRUMP_SELECTION, s.phase)
        assertEquals(1, s.highestBidderSeatIndex)
        assertEquals(BidLevel.SEVEN, s.highestBid)
    }

    @Test
    fun jokerLeadRejectedWithExactMessageInNormalHand() {
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 3,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            isNareshCourt = false,
            hands = mapOf(
                0 to listOf(joker(), card(CardSuit.SPADES, "A")),
                1 to listOf(card(CardSuit.SPADES, "K")),
                2 to listOf(card(CardSuit.SPADES, "Q")),
                3 to listOf(card(CardSuit.SPADES, "J"))
            )
        )

        val result = CourtPieceEngine.playCard(state, 0, "JOKER")
        assertTrue(result is EngineResult.InvalidMove)
        assertEquals(
            "You cannot lead with Joker. Please select another card.",
            (result as EngineResult.InvalidMove).message
        )
    }

    @Test
    fun hiddenTrumpHasNoPowerBeforeRevealAndMandatoryPlayOnRevealTrick() {
        // Hidden trump is HEARTS, bidder is seat 1. Seat 0 leads SPADES A.
        // Seat 1 is void in SPADES and holds HEARTS 8 + CLUBS K + JOKER.
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            isNareshCourt = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.HEARTS, "7")),
                1 to listOf(card(CardSuit.HEARTS, "8"), card(CardSuit.CLUBS, "K"), joker()),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "8")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "9"))
            )
        )

        // Seat 0 leads SA
        var s = (CourtPieceEngine.playCard(base, 0, "SA") as EngineResult.Success).state
        assertTrue(CourtPieceEngine.canRevealTrump(s, 1))

        // Seat 1 reveals trump
        s = (CourtPieceEngine.revealTrump(s, 1) as EngineResult.Success).state
        assertTrue(s.trumpRevealed)
        assertTrue(s.revealedThisTrickByCaller)

        // Seat 1 cannot play Joker or Clubs K because they hold Hearts 8
        assertTrue(CourtPieceEngine.playCard(s, 1, "JOKER") is EngineResult.InvalidMove)
        assertTrue(CourtPieceEngine.playCard(s, 1, "CK") is EngineResult.InvalidMove)

        // Seat 1 plays Hearts 8 -> wins trick even though SA was led!
        s = (CourtPieceEngine.playCard(s, 1, "H8") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state

        assertEquals(1, s.teamBTricks) // Seat 1 is Team B
        assertEquals(1, s.lastTrickWinnerSeatIndex)
        assertFalse(s.revealedThisTrickByCaller)
    }

    @Test
    fun callerWithoutTrumpSuitCannotPlayJokerOnRevealTrick() {
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.HEARTS, "7")),
                1 to listOf(card(CardSuit.CLUBS, "K"), joker()),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "8")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "9"))
            )
        )
        var s = (CourtPieceEngine.playCard(base, 0, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.revealTrump(s, 1) as EngineResult.Success).state
        assertTrue(CourtPieceEngine.playCard(s, 1, "JOKER") is EngineResult.InvalidMove)
        assertTrue(CourtPieceEngine.playCard(s, 1, "CK") is EngineResult.Success)
    }

    @Test
    fun nareshCourtCancelsNormalBidRequiresJokerLeadAndScoresMinus4Plus8() {
        val deck = listOf(joker()) + CourtPieceEngine.buildDeck(4).filterNot { it.joker }
        var s = CourtPieceEngine.startNewMatch(seats4(), initialDealerSeatIndex = 0, deck = deck)
        // Joker went to seat 1 (first card dealt anticlockwise from dealer 0)
        assertEquals(1, s.jokerInFirstFiveSeatIndex)

        s = (CourtPieceEngine.submitAuctionBid(s, 1, BidLevel.FIVE) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 2, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 3, null) as EngineResult.Success).state
        s = (CourtPieceEngine.submitAuctionBid(s, 0, null) as EngineResult.Success).state
        assertTrue(TrumpOption.JOKER in CourtPieceEngine.eligibleTrumpOptions(s, 1))
        s = (CourtPieceEngine.selectNormalTrump(s, 1, TrumpOption.SPADES) as EngineResult.Success).state

        // Joker holder (seat 1) chooses Naresh Court
        s = (CourtPieceEngine.decideNareshCourt(s, 1, chooseNareshCourt = true) as EngineResult.Success).state
        assertTrue(s.isNareshCourt)
        assertEquals(TrumpOption.NONE, s.hiddenTrump)
        assertEquals(8, s.finalBidTarget)
        assertEquals(1, s.currentTurnSeatIndex)

        // Cannot lead non-Joker on Trick 1 of Naresh Court
        val nonJoker = s.handForSeat(1).first { !it.joker }
        assertTrue(CourtPieceEngine.playCard(s, 1, nonJoker.id) is EngineResult.InvalidMove)
        // Must lead Joker
        assertTrue(CourtPieceEngine.playCard(s, 1, "JOKER") is EngineResult.Success)
    }

    @Test
    fun earlyFailureEndsHandImmediatelyAndScoresOnce() {
        // Team A (seat 0) bid 6 (needs 6). Currently 3 tricks played: Team A = 0, Team B = 3 (5 remaining -> 0+5=5 < 6).
        // Play Trick 4: if Team B wins Trick 4 (total played 4, Team A = 0, 4 left -> 0+4=4 < 6), triggers Early Failure!
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.SIX,
            finalBidTarget = 6,
            teamATricks = 1,
            teamBTricks = 3, // 4 tricks played; Team A has 1, 4 left -> 1+4=5 < 6 if Team B wins next!
            normalPenaltyA = 2,
            normalPenaltyB = 5,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "8"), card(CardSuit.CLUBS, "7"), card(CardSuit.CLUBS, "8"), card(CardSuit.CLUBS, "9")),
                1 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.DIAMONDS, "7"), card(CardSuit.DIAMONDS, "8"), card(CardSuit.DIAMONDS, "9")),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.HEARTS, "7"), card(CardSuit.HEARTS, "8"), card(CardSuit.HEARTS, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.HEARTS, "10"), card(CardSuit.DIAMONDS, "10"), card(CardSuit.CLUBS, "10"))
            )
        )
        var s = (CourtPieceEngine.playCard(state, 1, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 0, "S8") as EngineResult.Success).state

        assertEquals(GamePhase.HAND_FINISHED, s.phase)
        assertEquals(HandOutcome.BID_FAILED_EARLY, s.lastHandSummary?.outcome)
        // Team A failed 6: own 2 + Team B's 5 + 12 = 19, Team B = 0
        assertEquals(19, s.normalPenaltyA)
        assertEquals(0, s.normalPenaltyB)
    }

    @Test
    fun midHandBiddingTriggersAt3CardsRemaining() {
        // 4 tricks already played (4 cards left each). Play Trick 5 -> 3 cards remaining -> MID_HAND_BIDDING!
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            teamATricks = 3,
            teamBTricks = 1,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.CLUBS, "7"), card(CardSuit.CLUBS, "8"), card(CardSuit.CLUBS, "9")),
                1 to listOf(card(CardSuit.SPADES, "8"), card(CardSuit.DIAMONDS, "7"), card(CardSuit.DIAMONDS, "8"), card(CardSuit.DIAMONDS, "9")),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.HEARTS, "7"), card(CardSuit.HEARTS, "8"), card(CardSuit.HEARTS, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.HEARTS, "10"), card(CardSuit.DIAMONDS, "10"), card(CardSuit.CLUBS, "10"))
            )
        )
        var s = (CourtPieceEngine.playCard(state, 0, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 1, "S8") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state

        assertEquals(GamePhase.MID_HAND_BIDDING, s.phase)
        assertEquals(0, s.currentTurnSeatIndex)
        assertEquals(listOf(BidLevel.SIX, BidLevel.SEVEN, BidLevel.COURT), CourtPieceEngine.validMidHandRaises(s))

        s = (CourtPieceEngine.submitMidHandBid(s, 0, BidLevel.SIX) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, s.phase)
        assertEquals(BidLevel.SIX, s.finalBid)
        assertEquals(6, s.finalBidTarget)
    }

    @Test
    fun finalCardJokerDisqualificationAwardsZeroPoints() {
        // 6 tricks played, Trick 7 being completed so seat 1 wins Trick 7 and is left with ONLY Joker for Trick 8!
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            teamATricks = 4,
            teamBTricks = 2,
            normalPenaltyA = 4,
            normalPenaltyB = 8,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "8"), card(CardSuit.CLUBS, "7")),
                1 to listOf(card(CardSuit.SPADES, "A"), joker()),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.HEARTS, "7")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "7"))
            )
        )
        var s = (CourtPieceEngine.playCard(state, 1, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 0, "S8") as EngineResult.Success).state

        assertEquals(GamePhase.HAND_FINISHED, s.phase)
        assertEquals(HandOutcome.DISQUALIFIED_FINAL_JOKER, s.lastHandSummary?.outcome)
        assertEquals(4, s.normalPenaltyA)
        assertEquals(8, s.normalPenaltyB)
    }

    @Test
    fun penaltyTransfersAnd52PointMatchLimitWorkProperly() {
        // Normal success: Team A = 0, Team B = 0, Team A succeeds 5 -> A=0, B=5
        val (a1, b1) = CourtPieceEngine.applyPenaltyChange(0, 0, biddingTeam = 0, succeeded = true, successAmount = 5, failureAmount = 10)
        assertEquals(0, a1)
        assertEquals(5, b1)

        // Team B succeeds 6 -> subtracts from B's 5, excess 1 transfers to A -> A=1, B=0
        val (a2, b2) = CourtPieceEngine.applyPenaltyChange(a1, b1, biddingTeam = 1, succeeded = true, successAmount = 6, failureAmount = 12)
        assertEquals(1, a2)
        assertEquals(0, b2)

        // Court failure: Team A = 1, Team B fails Court -> A=0, B=3
        val (ca1, cb1) = CourtPieceEngine.applyPenaltyChange(1, 0, biddingTeam = 1, succeeded = false, successAmount = 1, failureAmount = 2)
        assertEquals(0, ca1)
        assertEquals(3, cb1)

        // Naresh Court success (-4) and failure (+8)
        val (nca1, ncb1) = CourtPieceEngine.applyPenaltyChange(0, 2, biddingTeam = 0, succeeded = true, successAmount = 4, failureAmount = 8)
        assertEquals(0, nca1)
        assertEquals(6, ncb1) // A was 0, excess 4 transferred to B (2+4=6)

        val (nca2, ncb2) = CourtPieceEngine.applyPenaltyChange(nca1, ncb1, biddingTeam = 1, succeeded = false, successAmount = 4, failureAmount = 8)
        assertEquals(0, nca2)
        assertEquals(14, ncb2) // B failed NC: absorbs A(0) + B(6) + 8 = 14

        // 52+ normal penalty ends match immediately
        val endState = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.SEVEN,
            finalBidTarget = 7,
            teamATricks = 0,
            teamBTricks = 7,
            normalPenaltyA = 35,
            normalPenaltyB = 5,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "8")),
                1 to listOf(card(CardSuit.SPADES, "A")),
                2 to listOf(card(CardSuit.SPADES, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"))
            )
        )
        var m = (CourtPieceEngine.playCard(endState, 0, "S8") as EngineResult.Success).state
        m = (CourtPieceEngine.playCard(m, 1, "SA") as EngineResult.Success).state
        m = (CourtPieceEngine.playCard(m, 2, "S9") as EngineResult.Success).state
        m = (CourtPieceEngine.playCard(m, 3, "S10") as EngineResult.Success).state

        assertEquals(GamePhase.MATCH_OVER, m.phase)
        assertEquals(1, m.winningTeam) // Team A hit 35 + 5 + 14 = 54 >= 52 -> Team B wins!
        assertEquals(54, m.normalPenaltyA)
        assertEquals(0, m.normalPenaltyB)
    }

    @Test
    fun nonCallerIn4PCanOptionallyRevealTrumpAndMustPlayTrumpWhileNextPlayerIsUnrestricted() {
        // Bidder is seat 0, hidden trump is HEARTS.
        // Seat 1 leads SPADES A.
        // Seat 2 (caller's partner, NOT the caller!) is void in SPADES and holds HEARTS 8 + CLUBS K + JOKER.
        // Seat 3 is also void in SPADES and holds HEARTS 9 + CLUBS Q.
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            isNareshCourt = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "7")),
                1 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.DIAMONDS, "8")),
                2 to listOf(card(CardSuit.HEARTS, "8"), card(CardSuit.CLUBS, "K"), joker()),
                3 to listOf(card(CardSuit.HEARTS, "9"), card(CardSuit.CLUBS, "Q"))
            )
        )

        // Seat 1 leads SA -> cannot reveal on lead (trick empty)
        assertFalse(CourtPieceEngine.canRevealTrump(base, 1))
        var s = (CourtPieceEngine.playCard(base, 1, "SA") as EngineResult.Success).state

        // Now Seat 2's turn and Seat 2 has no SPADES -> Seat 2 CAN reveal, others cannot
        assertTrue(CourtPieceEngine.canRevealTrump(s, 2))
        assertFalse(CourtPieceEngine.canRevealTrump(s, 0))

        // Reveal remains optional: Seat 2 could play CK without revealing
        assertTrue(CourtPieceEngine.playCard(s, 2, "CK") is EngineResult.Success)

        // Seat 2 chooses to reveal hidden trump
        s = (CourtPieceEngine.revealTrump(s, 2) as EngineResult.Success).state
        assertTrue(s.trumpRevealed)
        assertEquals(TrumpOption.HEARTS, s.hiddenTrump)
        // Repeated reveal is blocked for everyone
        assertFalse(CourtPieceEngine.canRevealTrump(s, 2))
        assertTrue(CourtPieceEngine.revealTrump(s, 2) is EngineResult.InvalidMove)

        // Revealer (Seat 2) must play HEARTS and cannot play CLUBS or JOKER
        assertTrue(CourtPieceEngine.playCard(s, 2, "CK") is EngineResult.InvalidMove)
        assertTrue(CourtPieceEngine.playCard(s, 2, "JOKER") is EngineResult.InvalidMove)
        s = (CourtPieceEngine.playCard(s, 2, "H8") as EngineResult.Success).state

        // Once revealer played, revealedThisTrickByCaller clears so Seat 3 is free to sluff CQ instead of H9!
        assertFalse(s.revealedThisTrickByCaller)
        s = (CourtPieceEngine.playCard(s, 3, "CQ") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 0, "S9") as EngineResult.Success).state

        assertEquals(1, s.teamATricks)
        assertEquals(2, s.lastTrickWinnerSeatIndex)
    }

    @Test
    fun nonCallerIn6PCanRevealHiddenTrumpWhenVoidInLedSuit() {
        val base = CourtPieceGameState(
            playerCount = 6,
            seats = seats6(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.CLUBS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A")),
                1 to listOf(card(CardSuit.CLUBS, "A")), // void in Spades
                2 to listOf(card(CardSuit.SPADES, "K"), card(CardSuit.CLUBS, "7")),
                3 to listOf(card(CardSuit.SPADES, "Q")),
                4 to listOf(card(CardSuit.SPADES, "J")),
                5 to listOf(card(CardSuit.SPADES, "10"))
            )
        )

        var s = (CourtPieceEngine.playCard(base, 0, "SA") as EngineResult.Success).state
        assertTrue(CourtPieceEngine.canRevealTrump(s, 1))
        s = (CourtPieceEngine.revealTrump(s, 1) as EngineResult.Success).state
        assertTrue(s.trumpRevealed)
        assertFalse(CourtPieceEngine.canRevealTrump(s, 1))
        s = (CourtPieceEngine.playCard(s, 1, "CA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "SK") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "SQ") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 4, "SJ") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 5, "S10") as EngineResult.Success).state

        assertEquals(1, s.teamBTricks)
        assertEquals(1, s.lastTrickWinnerSeatIndex)
    }

    @Test
    fun jokerAllowedInNormalNonLeadTrickWhenNotRevealingTrump() {
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.CLUBS, "7")),
                1 to listOf(joker(), card(CardSuit.DIAMONDS, "8")),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.CLUBS, "8"))
            )
        )
        var s = (CourtPieceEngine.playCard(state, 0, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 1, "JOKER") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state

        assertEquals(1, s.teamBTricks)
        assertEquals(1, s.lastTrickWinnerSeatIndex)
    }

    @Test
    fun jokerTrumpRevealerCannotPlayJokerInRevealTrickWithExactMessage() {
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.DIAMONDS, "7")),
                1 to listOf(card(CardSuit.CLUBS, "K"), joker()),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "8")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "9"))
            )
        )

        var s = (CourtPieceEngine.playCard(base, 0, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.revealTrump(s, 1) as EngineResult.Success).state

        val badJoker = CourtPieceEngine.playCard(s, 1, "JOKER")
        assertTrue(badJoker is EngineResult.InvalidMove)
        assertEquals(
            CourtPieceEngine.INVALID_JOKER_REVEAL_TRICK_MESSAGE,
            (badJoker as EngineResult.InvalidMove).message
        )
        assertTrue(CourtPieceEngine.playCard(s, 1, "CK") is EngineResult.Success)
    }

    @Test
    fun nareshCourt4PTeammateIsObserverSkippedAndOpponentsFollowSpadesOrSluffWhenVoid() {
        // 4P: seat 0 = P1 (Team A), seat 1 = P4 (Team B), seat 2 = P3 (Team A), seat 3 = P2 (Team B)
        // Seat 1 declares Naresh Court -> Seat 3 (Team B teammate) becomes observer!
        // Active players: 1 (NC chooser), 2 (Team A), 0 (Team A).
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.NARESH_COURT_DECISION,
            currentTurnSeatIndex = 1,
            jokerHolderSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hands = mapOf(
                0 to listOf(card(CardSuit.HEARTS, "A"), card(CardSuit.DIAMONDS, "K")), // Void in Spades
                1 to listOf(joker(), card(CardSuit.SPADES, "A")),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.HEARTS, "K")),  // Holds Spades
                3 to listOf(card(CardSuit.SPADES, "K"), card(CardSuit.CLUBS, "Q"))    // Observer teammate
            )
        )

        var s = (CourtPieceEngine.decideNareshCourt(base, 1, chooseNareshCourt = true) as EngineResult.Success).state
        assertTrue(s.isNareshCourt)
        assertEquals(1, s.currentTurnSeatIndex)
        assertTrue(CourtPieceEngine.isSeatObserver(s, 3))
        assertFalse(CourtPieceEngine.isSeatObserver(s, 1))
        assertFalse(CourtPieceEngine.isSeatObserver(s, 0))
        assertFalse(CourtPieceEngine.isSeatObserver(s, 2))
        assertTrue(CourtPieceEngine.legalCardsToPlay(s, 3).isEmpty())

        // Observer teammate cannot play any card
        val observerAttempt = CourtPieceEngine.playCard(s, 3, "SK")
        assertTrue(observerAttempt is EngineResult.InvalidMove)
        assertEquals(CourtPieceEngine.INVALID_NC_OBSERVER_MESSAGE, (observerAttempt as EngineResult.InvalidMove).message)

        // Chooser must lead Joker on Trick 1 (non-Joker blocked)
        val nonJokerLead = CourtPieceEngine.playCard(s, 1, "SA")
        assertTrue(nonJokerLead is EngineResult.InvalidMove)
        assertEquals(CourtPieceEngine.INVALID_NC_JOKER_LEAD_MESSAGE, (nonJokerLead as EngineResult.InvalidMove).message)

        s = (CourtPieceEngine.playCard(s, 1, "JOKER") as EngineResult.Success).state
        // Next active anticlockwise seat is 2
        assertEquals(2, s.currentTurnSeatIndex)

        // Seat 2 holds S9 + HK -> must play Spade!
        val nonSpadeAttempt = CourtPieceEngine.playCard(s, 2, "HK")
        assertTrue(nonSpadeAttempt is EngineResult.InvalidMove)
        assertEquals(CourtPieceEngine.INVALID_NC_FOLLOW_SPADES_MESSAGE, (nonSpadeAttempt as EngineResult.InvalidMove).message)
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state

        // Seat 3 is observer -> skipped straight to Seat 0!
        assertEquals(0, s.currentTurnSeatIndex)

        // Seat 0 has NO Spades -> can play any suit (e.g., Diamonds K)
        s = (CourtPieceEngine.playCard(s, 0, "DK") as EngineResult.Success).state

        // Trick 1 complete with 3 cards (active players only), won by Seat 1 (Joker)
        assertEquals(1, s.teamBTricks)
        assertEquals(1, s.lastTrickWinnerSeatIndex)
        assertEquals(1, s.currentTurnSeatIndex)
        // Observer still has untouched cards
        assertEquals(2, s.handForSeat(3).size)
    }

    @Test
    fun nareshCourt6PCompletesAll8TricksWith4ActivePlayersAnd2Observers() {
        // 6P: seats 0, 2, 4 = Team A; seats 1, 3, 5 = Team B.
        // Seat 0 declares NC -> seats 2 and 4 are observers! Active seats = 0, 1, 3, 5.
        val deck = CourtPieceEngine.buildDeck(6).filterNot { it.joker }
        val teamA0 = listOf(joker()) + deck.filter { it.cardSuit() == CardSuit.SPADES }.take(7)
        val remaining = deck.filterNot { c -> teamA0.any { it.id == c.id } }

        val hands = mapOf(
            0 to teamA0,
            1 to remaining.subList(0, 8),
            2 to remaining.subList(8, 16),  // Observer
            3 to remaining.subList(16, 24),
            4 to remaining.subList(24, 32), // Observer
            5 to remaining.subList(32, 40)
        )

        var s = CourtPieceGameState(
            playerCount = 6,
            seats = seats6(),
            phase = GamePhase.NARESH_COURT_DECISION,
            currentTurnSeatIndex = 0,
            jokerHolderSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hands = hands
        )

        s = (CourtPieceEngine.decideNareshCourt(s, 0, chooseNareshCourt = true) as EngineResult.Success).state
        assertEquals(4, CourtPieceEngine.activeTrickSeatsCount(s))
        assertTrue(CourtPieceEngine.isSeatObserver(s, 2))
        assertTrue(CourtPieceEngine.isSeatObserver(s, 4))

        var safety = 0
        while (s.phase == GamePhase.TRICK_PLAYING && safety < 60) {
            safety++
            val turn = s.currentTurnSeatIndex
            assertFalse("Observer seat $turn should never receive a turn", CourtPieceEngine.isSeatObserver(s, turn))
            val legal = CourtPieceEngine.legalCardsToPlay(s, turn)
            assertTrue("Active seat $turn should always have legal cards", legal.isNotEmpty())
            val picked = legal.maxBy { if (it.joker) 100 else CourtPieceEngine.rankStrength(it.rank) }
            s = (CourtPieceEngine.playCard(s, turn, picked.id) as EngineResult.Success).state
        }

        assertEquals(GamePhase.HAND_FINISHED, s.phase)
        assertEquals(8, s.handForSeat(2).size)
        assertEquals(8, s.handForSeat(4).size)
    }

    @Test
    fun jokerIsPlayableEvenWhenPlayerHoldsLedSuitWhileNormalOffSuitCardsRemainBlocked() {
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.CLUBS, "7")),
                1 to listOf(card(CardSuit.SPADES, "K"), card(CardSuit.HEARTS, "9"), joker()),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.CLUBS, "8"))
            )
        )

        val afterLead = (CourtPieceEngine.playCard(state, 0, "SA") as EngineResult.Success).state

        // Seat 1 holds Spades (SK), Hearts (H9), and Joker.
        val jokerCard = joker()
        val offSuitCard = card(CardSuit.HEARTS, "9")
        val ledSuitCard = card(CardSuit.SPADES, "K")

        // Joker must pass validation and be included in legalCardsToPlay even while holding Spades.
        assertEquals(null, CourtPieceEngine.validateCardPlay(afterLead, 1, jokerCard))
        assertEquals(null, CourtPieceEngine.validateCardPlay(afterLead, 1, ledSuitCard))
        assertEquals(
            "You must follow the led suit (Spades).",
            CourtPieceEngine.validateCardPlay(afterLead, 1, offSuitCard)
        )

        val legalIds = CourtPieceEngine.legalCardsToPlay(afterLead, 1).map { it.id }.toSet()
        assertEquals(setOf("SK", "JOKER"), legalIds)

        // Playing an off-suit normal card is still rejected.
        val invalidOffSuit = CourtPieceEngine.playCard(afterLead, 1, "H9")
        assertTrue(invalidOffSuit is EngineResult.InvalidMove)
        assertEquals("You must follow the led suit (Spades).", (invalidOffSuit as EngineResult.InvalidMove).message)

        // Playing the Joker succeeds and wins the trick.
        var s = (CourtPieceEngine.playCard(afterLead, 1, "JOKER") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state

        assertEquals(1, s.teamBTricks)
        assertEquals(1, s.lastTrickWinnerSeatIndex)
    }

    @Test
    fun jokerStillCannotLeadNormalHandAndRevealerStillBlockedInSameTrickWhileLaterFollowerHoldingLedSuitCanPlayJoker() {
        val state = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.HEARTS, "7")),
                1 to listOf(card(CardSuit.HEARTS, "K"), card(CardSuit.DIAMONDS, "8")), // Void in Spades
                2 to listOf(card(CardSuit.SPADES, "9"), joker()),                     // Holds Spades + Joker
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.CLUBS, "8"))
            )
        )

        // Normal hand: Joker still cannot lead
        val badLead = CourtPieceEngine.validateCardPlay(
            state.copy(hands = state.hands + (0 to listOf(joker(), card(CardSuit.SPADES, "A")))),
            0,
            joker()
        )
        assertEquals(CourtPieceEngine.INVALID_JOKER_LEAD_MESSAGE, badLead)

        // Seat 0 leads Spades A
        var s = (CourtPieceEngine.playCard(state, 0, "SA") as EngineResult.Success).state
        // Seat 1 is void in Spades and reveals trump (Hearts)
        s = (CourtPieceEngine.revealTrump(s, 1) as EngineResult.Success).state
        // Revealer cannot play Joker in the reveal trick (checked before normal follow-suit)
        assertEquals(
            CourtPieceEngine.INVALID_JOKER_REVEAL_TRICK_MESSAGE,
            CourtPieceEngine.validateCardPlay(
                s.copy(hands = s.hands + (1 to listOf(card(CardSuit.HEARTS, "K"), joker()))),
                1,
                joker()
            )
        )
        // Seat 1 plays revealed trump HK
        s = (CourtPieceEngine.playCard(s, 1, "HK") as EngineResult.Success).state

        // Seat 2 (NOT the revealer) holds Spades + Joker and can legally play Joker over the revealed trump!
        assertEquals(null, CourtPieceEngine.validateCardPlay(s, 2, joker()))
        s = (CourtPieceEngine.playCard(s, 2, "JOKER") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state

        assertEquals(1, s.teamATricks)
        assertEquals(2, s.lastTrickWinnerSeatIndex)
    }

    @Test
    fun trumpRevealDisqualifies4PHandWhenNoOpponentHoldsOrPlayedRevealedSuitEvenIfTeammateHoldsIt() {
        // 4P: Seats 0 & 2 = Team A, Seats 1 & 3 = Team B.
        // Revealer can be bidder (Seat 0), partner (Seat 2), or opponent (Seat 1).
        // Test Seat 2 (partner of bidder Seat 0) revealing HEARTS while Seat 0 holds HEARTS,
        // and opponents Seat 1 & Seat 3 hold ONLY non-Hearts + JOKER.
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            dealerSeatIndex = 1,
            handNumber = 2,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.SIX,
            finalBidTarget = 6,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            normalPenaltyA = 4,
            normalPenaltyB = 7,
            courtPenaltyA = 1,
            courtPenaltyB = 2,
            hands = mapOf(
                0 to listOf(card(CardSuit.HEARTS, "A"), card(CardSuit.HEARTS, "K")),
                1 to listOf(card(CardSuit.SPADES, "A"), joker()),
                2 to listOf(card(CardSuit.HEARTS, "8"), card(CardSuit.CLUBS, "K")), // Void in Spades
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "9"))
            )
        )

        // Seat 1 leads Spades A; now Seat 2's turn and Seat 2 has no Spades
        val afterLead = (CourtPieceEngine.playCard(base, 1, "SA") as EngineResult.Success).state
        assertTrue(CourtPieceEngine.canRevealTrump(afterLead, 2))

        val revealed = (CourtPieceEngine.revealTrump(afterLead, 2) as EngineResult.Success).state

        // Hand must end immediately with DISQUALIFIED_TRUMP_REVEAL and 0 points awarded
        assertEquals(GamePhase.HAND_FINISHED, revealed.phase)
        assertTrue(revealed.trumpRevealed)
        assertFalse(revealed.revealedThisTrickByCaller)
        assertEquals(HandOutcome.DISQUALIFIED_TRUMP_REVEAL, revealed.lastHandSummary?.outcome)
        assertEquals(0, revealed.lastHandSummary?.normalPenaltyDeltaA)
        assertEquals(0, revealed.lastHandSummary?.normalPenaltyDeltaB)
        assertEquals(0, revealed.lastHandSummary?.courtPenaltyDeltaA)
        assertEquals(0, revealed.lastHandSummary?.courtPenaltyDeltaB)
        assertEquals(4, revealed.normalPenaltyA)
        assertEquals(7, revealed.normalPenaltyB)
        assertEquals(1, revealed.courtPenaltyA)
        assertEquals(2, revealed.courtPenaltyB)
        assertEquals(0, revealed.teamATricks)
        assertEquals(0, revealed.teamBTricks)

        // No further moves or duplicate scoring allowed
        assertTrue(CourtPieceEngine.playCard(revealed, 2, "H8") is EngineResult.InvalidMove)
        assertTrue(CourtPieceEngine.revealTrump(revealed, 2) is EngineResult.InvalidMove)

        // Starting next hand works and preserves dealer rotation (1 -> 2)
        val nextHand = (CourtPieceEngine.startNextHand(revealed) as EngineResult.Success).state
        assertEquals(3, nextHand.handNumber)
        assertEquals(2, nextHand.dealerSeatIndex)
        assertEquals(GamePhase.NORMAL_AUCTION, nextHand.phase)
        assertTrue(nextHand.completedTricks.isEmpty())
    }

    @Test
    fun trumpRevealDisqualifies6POnlyWhenAllThreeOpponentsHaveZeroRevealedSuitCards() {
        // 6P: Seats 0, 2, 4 = Team A; Seats 1, 3, 5 = Team B.
        // Case A: Opponent Team B (Seat 1) reveals CLUBS when Seats 0, 2, 4 all have 0 CLUBS (while Seat 3 & 5 hold CLUBS).
        val baseDisq = CourtPieceGameState(
            playerCount = 6,
            seats = seats6(),
            dealerSeatIndex = 0,
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.CLUBS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.DIAMONDS, "8")),
                1 to listOf(card(CardSuit.CLUBS, "A"), card(CardSuit.HEARTS, "9")), // Void in Spades
                2 to listOf(card(CardSuit.SPADES, "K"), joker()),
                3 to listOf(card(CardSuit.SPADES, "Q"), card(CardSuit.CLUBS, "K")),
                4 to listOf(card(CardSuit.SPADES, "J"), card(CardSuit.HEARTS, "10")),
                5 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.CLUBS, "Q"))
            )
        )
        val leadDisq = (CourtPieceEngine.playCard(baseDisq, 0, "SA") as EngineResult.Success).state
        val revDisq = (CourtPieceEngine.revealTrump(leadDisq, 1) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, revDisq.phase)
        assertEquals(HandOutcome.DISQUALIFIED_TRUMP_REVEAL, revDisq.lastHandSummary?.outcome)

        // Case B: 2 opponents (Seats 0, 2) hold 0 CLUBS, but 1 opponent (Seat 4) holds 1 CLUB -> continues!
        val baseContinue = baseDisq.copy(
            hands = baseDisq.hands + (4 to listOf(card(CardSuit.SPADES, "J"), card(CardSuit.CLUBS, "9")))
        )
        val leadCont = (CourtPieceEngine.playCard(baseContinue, 0, "SA") as EngineResult.Success).state
        val revCont = (CourtPieceEngine.revealTrump(leadCont, 1) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, revCont.phase)
        assertTrue(revCont.trumpRevealed)
        assertTrue(revCont.revealedThisTrickByCaller)
        assertNull(revCont.lastHandSummary)
    }

    @Test
    fun trumpRevealChecksCompletedTricksAndCurrentHandsAndExcludesCurrentTrick() {
        // Subcase 1: Opponents hold 0 HEARTS now, but an opponent played H9 in a completed trick earlier -> hand continues!
        val stateWithCompletedTrickHistory = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            teamATricks = 1,
            completedTricks = listOf(
                listOf(
                    TrickCard(seatIndex = 0, card = card(CardSuit.DIAMONDS, "A")),
                    TrickCard(seatIndex = 1, card = card(CardSuit.HEARTS, "9")), // Opponent played Hearts in completed trick
                    TrickCard(seatIndex = 2, card = card(CardSuit.DIAMONDS, "8")),
                    TrickCard(seatIndex = 3, card = card(CardSuit.DIAMONDS, "7"))
                )
            ),
            hands = mapOf(
                0 to listOf(card(CardSuit.HEARTS, "K"), card(CardSuit.CLUBS, "7")), // Void in Spades
                1 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.CLUBS, "8")),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.CLUBS, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "10"))
            )
        )
        var s1 = (CourtPieceEngine.playCard(stateWithCompletedTrickHistory, 1, "SA") as EngineResult.Success).state
        s1 = (CourtPieceEngine.playCard(s1, 2, "S9") as EngineResult.Success).state
        s1 = (CourtPieceEngine.playCard(s1, 3, "S10") as EngineResult.Success).state
        val rev1 = (CourtPieceEngine.revealTrump(s1, 0) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, rev1.phase)
        assertTrue(rev1.trumpRevealed)

        // Subcase 2: Opponent led HEARTS A in the unfinished currentTrick and holds no more HEARTS
        // and played zero Hearts in completedTricks -> currentTrick is excluded so hand disqualifies!
        val stateWithCurrentTrickHistory = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            normalPenaltyA = 3,
            normalPenaltyB = 5,
            hands = mapOf(
                0 to listOf(card(CardSuit.CLUBS, "A"), card(CardSuit.SPADES, "7")), // Void in Hearts
                1 to listOf(card(CardSuit.HEARTS, "A"), card(CardSuit.SPADES, "8")), // Opponent's last Heart played in currentTrick
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "9")),
                3 to listOf(card(CardSuit.DIAMONDS, "10"), card(CardSuit.CLUBS, "8"))
            )
        )
        var s2 = (CourtPieceEngine.playCard(stateWithCurrentTrickHistory, 1, "HA") as EngineResult.Success).state
        s2 = (CourtPieceEngine.playCard(s2, 2, "D9") as EngineResult.Success).state
        s2 = (CourtPieceEngine.playCard(s2, 3, "D10") as EngineResult.Success).state
        val rev2 = (CourtPieceEngine.revealTrump(s2, 0) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, rev2.phase)
        assertEquals(HandOutcome.DISQUALIFIED_TRUMP_REVEAL, rev2.lastHandSummary?.outcome)
        assertEquals(3, rev2.normalPenaltyA)
        assertEquals(5, rev2.normalPenaltyB)
        assertEquals(0, rev2.lastHandSummary?.normalPenaltyDeltaA)
        assertEquals(0, rev2.lastHandSummary?.normalPenaltyDeltaB)
    }

    @Test
    fun jokerTrumpIsExcludedFromDisqualificationAndHiddenOpponentHandsDeferCheck() {
        // 1. Revealing Joker as hidden trump MUST NOT trigger Trump Disqualification
        val jokerTrumpState = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.DIAMONDS, "7")),
                1 to listOf(card(CardSuit.CLUBS, "K"), joker()),
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "8")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "9"))
            )
        )
        val afterLead = (CourtPieceEngine.playCard(jokerTrumpState, 0, "SA") as EngineResult.Success).state
        val jokerRevealed = (CourtPieceEngine.revealTrump(afterLead, 1) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, jokerRevealed.phase)
        assertTrue(jokerRevealed.trumpRevealed)
        assertNull(jokerRevealed.lastHandSummary)

        // 2. When opponent hands contain HIDDEN_* placeholder cards (online sanitized view),
        // revealTrump does not falsely disqualify locally.
        val maskedOpponentState = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 0,
            bidderSeatIndex = 1,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            hands = mapOf(
                0 to listOf(card(CardSuit.SPADES, "A"), PlayingCard(id = "HIDDEN_0_0", suit = CardSuit.NONE.name, rank = "?", joker = false)),
                1 to listOf(card(CardSuit.CLUBS, "K"), card(CardSuit.HEARTS, "9")),
                2 to listOf(card(CardSuit.SPADES, "9"), PlayingCard(id = "HIDDEN_2_0", suit = CardSuit.NONE.name, rank = "?", joker = false)),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "9"))
            )
        )
        val afterMaskedLead = (CourtPieceEngine.playCard(maskedOpponentState, 0, "SA") as EngineResult.Success).state
        val maskedRevealed = (CourtPieceEngine.revealTrump(afterMaskedLead, 1) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, maskedRevealed.phase)
        assertTrue(maskedRevealed.trumpRevealed)
        assertNull(maskedRevealed.lastHandSummary)
    }

    @Test
    fun trumpPickerUsesSecondDistributionThreeCardsAndReservesPickedCardFor4PAnd6P() {
        for (playerCount in listOf(4, 6)) {
            val seats = if (playerCount == 4) seats4() else seats6()
            val deck = CourtPieceEngine.buildDeck(playerCount)
            var state = CourtPieceEngine.startNewMatch(seats, initialDealerSeatIndex = 0, deck = deck)

            // Seat 1 bids 5; others pass -> TRUMP_SELECTION on Seat 1
            state = (CourtPieceEngine.submitAuctionBid(state, 1, BidLevel.FIVE) as EngineResult.Success).state
            for (offset in 1 until playerCount) {
                val seat = (1 + offset) % playerCount
                state = (CourtPieceEngine.submitAuctionBid(state, seat, null) as EngineResult.Success).state
            }
            assertEquals(GamePhase.TRUMP_SELECTION, state.phase)
            assertEquals(1, state.highestBidderSeatIndex)

            // Compute expected 3-card second distribution for seat 1 (first round-robin slot after dealer 0)
            val expectedSecondThree = listOf(
                state.undealtDeck[0],
                state.undealtDeck[playerCount],
                state.undealtDeck[playerCount * 2]
            )

            // Selector picks "TRUMP - PICK FROM 3 CARDS"
            state = (CourtPieceEngine.startTrumpPickerSelection(state, 1) as EngineResult.Success).state
            assertEquals(GamePhase.TRUMP_PICKER_SELECTION, state.phase)
            assertEquals(1, state.bidderSeatIndex)
            assertTrue(state.usedTrumpPicker)
            assertEquals(1, state.currentTurnSeatIndex)
            assertEquals(5, state.handForSeat(1).size)
            assertEquals(expectedSecondThree, state.trumpPickerCandidates)
            for (s in 0 until playerCount) {
                if (s != 1) assertEquals(8, state.handForSeat(s).size)
            }

            // Pick index 1 card -> reserved as pickedTrumpCard; other 2 cards enter selector's hand (7 cards)
            val chosen = expectedSecondThree[1]
            state = (CourtPieceEngine.pickTrumpFromThreeCards(state, 1, 1) as EngineResult.Success).state
            assertEquals(GamePhase.NARESH_COURT_DECISION, state.phase)
            assertEquals(7, state.handForSeat(1).size)
            assertEquals(chosen, state.pickedTrumpCard)
            assertTrue(state.trumpPickerCandidates.isEmpty())
            assertFalse(state.handForSeat(1).any { it.id == chosen.id })
            assertTrue(state.handForSeat(1).any { it.id == expectedSecondThree[0].id })
            assertTrue(state.handForSeat(1).any { it.id == expectedSecondThree[2].id })
            val expectedTrump = if (chosen.joker) TrumpOption.JOKER else TrumpOption.fromRaw(chosen.suit)
            assertEquals(expectedTrump, state.hiddenTrump)
        }
    }

    @Test
    fun trumpPickerJokerCountsForNareshCourtReturnsCardOnNcOrReservesOnPass() {
        // Put Joker in seat 1's second distribution (at deck index 20, first card dealt in round 6)
        val nonJokerDeck = CourtPieceEngine.buildDeck(4).filterNot { it.joker }
        val orderedDeck = nonJokerDeck.take(20) + joker() + nonJokerDeck.drop(20)
        var state = CourtPieceEngine.startNewMatch(seats4(), initialDealerSeatIndex = 0, deck = orderedDeck)

        // Seat 1 bids 5; others pass
        state = (CourtPieceEngine.submitAuctionBid(state, 1, BidLevel.FIVE) as EngineResult.Success).state
        state = (CourtPieceEngine.submitAuctionBid(state, 2, null) as EngineResult.Success).state
        state = (CourtPieceEngine.submitAuctionBid(state, 3, null) as EngineResult.Success).state
        state = (CourtPieceEngine.submitAuctionBid(state, 0, null) as EngineResult.Success).state

        state = (CourtPieceEngine.startTrumpPickerSelection(state, 1) as EngineResult.Success).state
        assertTrue(state.trumpPickerCandidates[0].joker)

        // Seat 1 picks the Joker (candidate 0)
        val pickedJokerState = (CourtPieceEngine.pickTrumpFromThreeCards(state, 1, 0) as EngineResult.Success).state
        assertEquals(GamePhase.NARESH_COURT_DECISION, pickedJokerState.phase)
        assertEquals(1, pickedJokerState.jokerHolderSeatIndex)
        assertEquals(7, pickedJokerState.handForSeat(1).size)
        assertEquals(TrumpOption.JOKER, pickedJokerState.hiddenTrump)

        // Case A: Choosing Naresh Court returns Joker back to selector's hand (8 cards) & cancels Trump Picker
        val ncDeclared = (CourtPieceEngine.decideNareshCourt(pickedJokerState, 1, chooseNareshCourt = true) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, ncDeclared.phase)
        assertTrue(ncDeclared.isNareshCourt)
        assertFalse(ncDeclared.usedTrumpPicker)
        assertNull(ncDeclared.pickedTrumpCard)
        assertEquals(TrumpOption.NONE, ncDeclared.hiddenTrump)
        assertEquals(8, ncDeclared.handForSeat(1).size)
        assertTrue(ncDeclared.handForSeat(1).any { it.joker })

        // Case B: Choosing Pass keeps Joker reserved in Trump deck as Joker Trump
        val ncPassed = (CourtPieceEngine.decideNareshCourt(pickedJokerState, 1, chooseNareshCourt = false) as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, ncPassed.phase)
        assertFalse(ncPassed.isNareshCourt)
        assertTrue(ncPassed.usedTrumpPicker)
        assertNotNull(ncPassed.pickedTrumpCard)
        assertTrue(ncPassed.pickedTrumpCard!!.joker)
        assertEquals(TrumpOption.JOKER, ncPassed.hiddenTrump)
        assertEquals(7, ncPassed.handForSeat(1).size)
        assertFalse(ncPassed.handForSeat(1).any { it.joker })

        // Case C: Non-selector Joker holder choosing NC returns selector's suit card back to 8 cards too
        val nonCollidingCandidates = nonJokerDeck.filter { c ->
            state.handForSeat(1).none { it.id == c.id }
        }.take(3)
        val nonJokerCardPicked = (CourtPieceEngine.pickTrumpFromThreeCards(
            state.copy(
                trumpPickerCandidates = nonCollidingCandidates,
                hands = state.hands + (2 to (state.handForSeat(2).dropLast(1) + joker()))
            ),
            1,
            0
        ) as EngineResult.Success).state
        assertEquals(2, nonJokerCardPicked.jokerHolderSeatIndex)
        assertEquals(7, nonJokerCardPicked.handForSeat(1).size)
        val otherDeclaredNc = (CourtPieceEngine.decideNareshCourt(nonJokerCardPicked, 2, chooseNareshCourt = true) as EngineResult.Success).state
        assertEquals(8, otherDeclaredNc.handForSeat(1).size)
        assertTrue(otherDeclaredNc.handForSeat(1).any { it.id == nonCollidingCandidates[0].id })
        assertFalse(otherDeclaredNc.usedTrumpPicker)
        assertNull(otherDeclaredNc.pickedTrumpCard)
    }

    @Test
    fun trumpPickerManualRevealEvaluatesRule1ReturnsCardOnceAndEvaluatesDeferredEarlyFailure() {
        val reserved = card(CardSuit.HEARTS, "Q")
        // Seat 0 Team A bid 5, needs 5 tricks. Currently Team B already has 4 tricks -> target 5 is impossible!
        // Early failure MUST stay suppressed while Trump Picker is unrevealed.
        val base = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = reserved,
            teamATricks = 0,
            teamBTricks = 4,
            completedTricks = List(4) {
                listOf(
                    TrickCard(seatIndex = 0, card = card(CardSuit.CLUBS, "${7 + it}")),
                    TrickCard(seatIndex = 1, card = card(CardSuit.CLUBS, "${10 - it}".let { r -> if (r == "10") "K" else "A" }))
                )
            },
            hands = mapOf(
                0 to listOf(card(CardSuit.DIAMONDS, "7"), card(CardSuit.DIAMONDS, "8")), // Void in Spades; currently 2 cards, +1 reserved = 3 remaining
                1 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.HEARTS, "10"), card(CardSuit.CLUBS, "A")), // Holds H10 -> Rule 1 passes
                2 to listOf(card(CardSuit.SPADES, "9"), card(CardSuit.DIAMONDS, "9"), card(CardSuit.CLUBS, "Q")),
                3 to listOf(card(CardSuit.SPADES, "10"), card(CardSuit.DIAMONDS, "10"), card(CardSuit.CLUBS, "J"))
            )
        )
        var s = (CourtPieceEngine.playCard(base, 1, "SA") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 2, "S9") as EngineResult.Success).state
        s = (CourtPieceEngine.playCard(s, 3, "S10") as EngineResult.Success).state
        assertEquals(GamePhase.TRICK_PLAYING, s.phase)

        // Manual reveal by void Seat 0 -> enters 2-second TRUMP_PICKER_REVEAL lock, card still NOT in hand yet
        val revealing = (CourtPieceEngine.revealTrump(s, 0) as EngineResult.Success).state
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, revealing.phase)
        assertTrue(revealing.trumpRevealed)
        assertEquals(reserved, revealing.revealedPickerCard)
        assertEquals(2, revealing.handForSeat(0).size)
        assertTrue(CourtPieceEngine.playCard(revealing, 0, "D7") is EngineResult.InvalidMove)

        // Complete 2-second reveal -> card returns to Seat 0 once (3 cards) AND deferred early failure now fires cleanly!
        val completed = (CourtPieceEngine.completeTrumpPickerReveal(revealing) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, completed.phase)
        assertEquals(HandOutcome.BID_FAILED_EARLY, completed.lastHandSummary?.outcome)
        assertEquals(3, completed.handForSeat(0).size)
        assertEquals(1, completed.handForSeat(0).count { it.id == reserved.id })
        assertNull(completed.revealedPickerCard)
        assertNull(completed.pickedTrumpCard)

        // Calling completeTrumpPickerReveal a second time cannot duplicate the card
        assertTrue(CourtPieceEngine.completeTrumpPickerReveal(completed) is EngineResult.InvalidMove)

        // Also verify disqualification preserves revealedPickerCard without returning it to hand
        val disqState = base.copy(
            hands = base.hands + (1 to listOf(card(CardSuit.SPADES, "A"), card(CardSuit.CLUBS, "K"), card(CardSuit.CLUBS, "A")))
        )
        var d = (CourtPieceEngine.playCard(disqState, 1, "SA") as EngineResult.Success).state
        d = (CourtPieceEngine.playCard(d, 2, "S9") as EngineResult.Success).state
        d = (CourtPieceEngine.playCard(d, 3, "S10") as EngineResult.Success).state
        val disqRev = (CourtPieceEngine.revealTrump(d, 0) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, disqRev.phase)
        assertEquals(HandOutcome.DISQUALIFIED_TRUMP_REVEAL, disqRev.lastHandSummary?.outcome)
        assertEquals(reserved, disqRev.revealedPickerCard)
        assertEquals(2, disqRev.handForSeat(0).size)
        assertFalse(disqRev.handForSeat(0).any { it.id == reserved.id })
    }

    @Test
    fun trick8JokerNeverLeadsAppliesFinalJokerDisqualificationWhileFollowAutoPlaysCleanly() {
        // Case A: Selector Seat 0 has 0 cards remaining and reserved Joker -> wins Trick 7 to LEAD Trick 8.
        // Joker can NEVER be led: do NOT auto-lead Joker; apply Final-Card Joker Disqualification immediately!
        val leadBase = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = joker(),
            teamATricks = 5,
            teamBTricks = 1,
            normalPenaltyA = 2,
            normalPenaltyB = 4,
            completedTricks = List(6) {
                listOf(TrickCard(seatIndex = 0, card = card(CardSuit.DIAMONDS, "${7 + it}")))
            },
            currentTrick = listOf(
                TrickCard(seatIndex = 2, card = card(CardSuit.CLUBS, "9")),
                TrickCard(seatIndex = 3, card = card(CardSuit.CLUBS, "10")),
                TrickCard(seatIndex = 0, card = card(CardSuit.CLUBS, "A"))
            ),
            hands = mapOf(
                0 to emptyList(), // Selector just played 7th card (CA) to win Trick 7
                1 to listOf(card(CardSuit.CLUBS, "7"), card(CardSuit.SPADES, "8")),
                2 to listOf(card(CardSuit.SPADES, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"))
            )
        )
        val afterTrick7 = (CourtPieceEngine.playCard(leadBase, 1, "C7") as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, afterTrick7.phase)
        assertEquals(HandOutcome.DISQUALIFIED_FINAL_JOKER, afterTrick7.lastHandSummary?.outcome)
        assertTrue(afterTrick7.trumpRevealed)
        assertNull(afterTrick7.pickedTrumpCard)
        assertNull(afterTrick7.revealedPickerCard)
        assertFalse(afterTrick7.trumpPickerAutoPlayOnReturn)
        assertEquals(2, afterTrick7.normalPenaltyA)
        assertEquals(4, afterTrick7.normalPenaltyB)

        // Direct validation must also reject leading Trick 8 with Joker even when allowForcedTrick8AutoPlay = true
        val hypotheticalLead = leadBase.copy(
            currentTrick = emptyList(),
            currentTurnSeatIndex = 0,
            hands = leadBase.hands + (0 to listOf(joker()))
        )
        assertEquals(
            CourtPieceEngine.INVALID_JOKER_LEAD_MESSAGE,
            CourtPieceEngine.validateCardPlay(hypotheticalLead, 0, joker(), allowForcedTrick8AutoPlay = true)
        )

        // Case B: Another player leads Trick 8 before 0-card selector's turn -> auto-reveals and auto-plays
        // reserved Joker when selector's turn arrives, exempt from normal Joker-reveal restriction.
        val followBase = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.JOKER,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = joker(),
            teamATricks = 5,
            teamBTricks = 2,
            completedTricks = List(7) {
                listOf(TrickCard(seatIndex = 1, card = card(CardSuit.DIAMONDS, "${7 + it}")))
            },
            hands = mapOf(
                0 to emptyList(),
                1 to listOf(card(CardSuit.SPADES, "A")),
                2 to listOf(card(CardSuit.SPADES, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"))
            )
        )
        var f = (CourtPieceEngine.playCard(followBase, 1, "SA") as EngineResult.Success).state
        f = (CourtPieceEngine.playCard(f, 2, "S9") as EngineResult.Success).state
        f = (CourtPieceEngine.playCard(f, 3, "S10") as EngineResult.Success).state
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, f.phase)
        assertTrue(f.trumpPickerAutoPlayOnReturn)
        assertTrue(f.revealedPickerCard!!.joker)

        val finishedFollow = (CourtPieceEngine.completeTrumpPickerReveal(f) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, finishedFollow.phase)
        assertEquals(HandOutcome.BID_SUCCEEDED, finishedFollow.lastHandSummary?.outcome)
        assertEquals(6, finishedFollow.teamATricks)

        // Case C: Non-selector Seat 1 holds only Joker to lead Trick 8 while Seat 0 still has hidden suit Trump Picker card
        val nonSelectorJokerLeadBase = leadBase.copy(
            hiddenTrump = TrumpOption.HEARTS,
            pickedTrumpCard = card(CardSuit.HEARTS, "K"),
            currentTrick = listOf(
                TrickCard(seatIndex = 2, card = card(CardSuit.CLUBS, "9")),
                TrickCard(seatIndex = 3, card = card(CardSuit.CLUBS, "10")),
                TrickCard(seatIndex = 0, card = card(CardSuit.CLUBS, "7"))
            ),
            hands = mapOf(
                0 to emptyList(),
                1 to listOf(card(CardSuit.CLUBS, "A"), joker()), // Seat 1 wins Trick 7, leaving only [Joker] to lead Trick 8
                2 to listOf(card(CardSuit.SPADES, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"))
            )
        )
        val afterNonSelectorTrick7 = (CourtPieceEngine.playCard(nonSelectorJokerLeadBase, 1, "CA") as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, afterNonSelectorTrick7.phase)
        assertEquals(HandOutcome.DISQUALIFIED_FINAL_JOKER, afterNonSelectorTrick7.lastHandSummary?.outcome)
        assertEquals(1, afterNonSelectorTrick7.currentTurnSeatIndex)
    }

    @Test
    fun trick8AutoRevealNormalSuitEvaluatesRule1AndExcludesTrick8CurrentTrick() {
        val reserved = card(CardSuit.HEARTS, "K")
        // Trick 8: Opponent Seat 1 plays their ONLY Heart (HA) in Trick 8 currentTrick, and no Hearts were in completedTricks!
        // Rule 1 must exclude currentTrick -> disqualify on auto-reveal with 0 points, preserving HK for 2s display!
        val disqTrick8 = CourtPieceGameState(
            playerCount = 4,
            seats = seats4(),
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = 1,
            bidderSeatIndex = 0,
            finalBid = BidLevel.FIVE,
            finalBidTarget = 5,
            hiddenTrump = TrumpOption.HEARTS,
            trumpRevealed = false,
            usedTrumpPicker = true,
            pickedTrumpCard = reserved,
            teamATricks = 5,
            teamBTricks = 2,
            normalPenaltyA = 2,
            normalPenaltyB = 4,
            completedTricks = List(7) {
                listOf(TrickCard(seatIndex = 1, card = card(CardSuit.CLUBS, "${7 + it}")))
            },
            hands = mapOf(
                0 to emptyList(),
                1 to listOf(card(CardSuit.HEARTS, "A")), // Last Heart played in unfinished Trick 8!
                2 to listOf(card(CardSuit.SPADES, "9")),
                3 to listOf(card(CardSuit.SPADES, "10"))
            )
        )
        var d = (CourtPieceEngine.playCard(disqTrick8, 1, "HA") as EngineResult.Success).state
        d = (CourtPieceEngine.playCard(d, 2, "S9") as EngineResult.Success).state
        d = (CourtPieceEngine.playCard(d, 3, "S10") as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, d.phase)
        assertEquals(HandOutcome.DISQUALIFIED_TRUMP_REVEAL, d.lastHandSummary?.outcome)
        assertEquals(reserved, d.revealedPickerCard)
        assertEquals(2, d.normalPenaltyA)
        assertEquals(4, d.normalPenaltyB)
        assertEquals(3, d.currentTrick.size) // HK was never played into Trick 8

        // Conversely, if opponent Seat 3 played a Heart in completedTricks -> Trick 8 auto-reveal continues and plays HK cleanly!
        val passTrick8 = disqTrick8.copy(
            completedTricks = listOf(
                listOf(TrickCard(seatIndex = 3, card = card(CardSuit.HEARTS, "9")))
            ) + disqTrick8.completedTricks.drop(1),
            hands = disqTrick8.hands + (1 to listOf(card(CardSuit.HEARTS, "7")))
        )
        var p = (CourtPieceEngine.playCard(passTrick8, 1, "H7") as EngineResult.Success).state
        p = (CourtPieceEngine.playCard(p, 2, "S9") as EngineResult.Success).state
        p = (CourtPieceEngine.playCard(p, 3, "S10") as EngineResult.Success).state
        assertEquals(GamePhase.TRUMP_PICKER_REVEAL, p.phase)
        assertTrue(p.trumpPickerAutoPlayOnReturn)
        val completedPass = (CourtPieceEngine.completeTrumpPickerReveal(p) as EngineResult.Success).state
        assertEquals(GamePhase.HAND_FINISHED, completedPass.phase)
        assertEquals(HandOutcome.BID_SUCCEEDED, completedPass.lastHandSummary?.outcome)
        assertEquals(6, completedPass.teamATricks) // HK trumps H7!
    }
}
