package com.example.game

import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.data.model.RoomSeat
import com.example.data.model.TrickCard
import java.security.SecureRandom

object CourtPieceEngine {

    const val INVALID_JOKER_LEAD_MESSAGE =
        "You cannot lead with Joker. Please select another card."

    const val INVALID_JOKER_REVEAL_TRICK_MESSAGE =
        "You cannot play the Joker on the trick where you revealed trump."

    const val INVALID_NC_JOKER_LEAD_MESSAGE =
        "In Naresh Court, you must lead the first trick with the Joker."

    const val INVALID_NC_FOLLOW_SPADES_MESSAGE =
        "In Naresh Court Trick 1 after Joker is led, you must play a Spade (♠)."

    const val INVALID_NC_OBSERVER_MESSAGE =
        "Teammates of the Naresh Court chooser are observers and cannot play cards this hand."

    const val NORMAL_PENALTY_GAME_OVER_LIMIT = 52

    private val suitsOrder = listOf(
        CardSuit.SPADES,
        CardSuit.HEARTS,
        CardSuit.DIAMONDS,
        CardSuit.CLUBS
    )

    private val ranks4Player = listOf("A", "K", "Q", "J", "10", "9", "8", "7")
    private val ranks6Player = listOf("A", "K", "Q", "J", "10", "9", "8", "7", "6", "5", "4", "3")

    fun teamForSeat(seatIndex: Int): Int = seatIndex % 2

    fun nextAnticlockwiseSeat(seatIndex: Int, playerCount: Int): Int =
        ((seatIndex + 1) % playerCount + playerCount) % playerCount

    fun seatCode(seatIndex: Int, playerCount: Int): String =
        if (seatIndex == 0) "P1" else "P${playerCount + 1 - seatIndex}"

    fun isSeatObserver(state: CourtPieceGameState, seatIndex: Int): Boolean =
        state.isNareshCourt &&
            state.bidderSeatIndex in 0 until state.playerCount &&
            seatIndex in 0 until state.playerCount &&
            seatIndex != state.bidderSeatIndex &&
            teamForSeat(seatIndex) == teamForSeat(state.bidderSeatIndex)

    fun isSeatActiveInHand(state: CourtPieceGameState, seatIndex: Int): Boolean =
        seatIndex in 0 until state.playerCount && !isSeatObserver(state, seatIndex)

    fun activeTrickSeatsCount(state: CourtPieceGameState): Int =
        (0 until state.playerCount).count { isSeatActiveInHand(state, it) }

    fun nextActiveTrickSeat(state: CourtPieceGameState, fromSeat: Int): Int {
        var candidate = nextAnticlockwiseSeat(fromSeat, state.playerCount)
        repeat(state.playerCount) {
            if (isSeatActiveInHand(state, candidate)) return candidate
            candidate = nextAnticlockwiseSeat(candidate, state.playerCount)
        }
        return fromSeat
    }

    fun rankStrength(rank: String): Int = when (rank) {
        "A" -> 14
        "K" -> 13
        "Q" -> 12
        "J" -> 11
        "10" -> 10
        "9" -> 9
        "8" -> 8
        "7" -> 7
        "6" -> 6
        "5" -> 5
        "4" -> 4
        "3" -> 3
        else -> 0
    }

    fun buildDeck(playerCount: Int): List<PlayingCard> {
        require(playerCount == 4 || playerCount == 6) {
            "Court Piece supports only 4-player or 6-player decks."
        }
        val ranks = if (playerCount == 4) ranks4Player else ranks6Player
        val removedRank = if (playerCount == 4) "7" else "3"
        val cards = mutableListOf<PlayingCard>()

        for (suit in suitsOrder) {
            for (rank in ranks) {
                if (suit == CardSuit.SPADES && rank == removedRank) continue
                cards += PlayingCard(
                    id = "${suit.name.first()}$rank",
                    suit = suit.name,
                    rank = rank,
                    joker = false
                )
            }
        }
        cards += PlayingCard(
            id = "JOKER",
            suit = CardSuit.NONE.name,
            rank = "JOKER",
            joker = true
        )
        return cards
    }

    fun shuffledDeck(playerCount: Int, random: java.util.Random = SecureRandom()): List<PlayingCard> {
        val deck = buildDeck(playerCount).toMutableList()
        deck.shuffle(random)
        return deck
    }

    fun sortHandForDisplay(cards: List<PlayingCard>): List<PlayingCard> {
        val suitOrder = mapOf(
            CardSuit.SPADES to 0,
            CardSuit.HEARTS to 1,
            CardSuit.CLUBS to 2,
            CardSuit.DIAMONDS to 3,
            CardSuit.NONE to 4
        )
        return cards.sortedWith(
            compareBy<PlayingCard> { it.joker }
                .thenBy { suitOrder[it.cardSuit()] ?: 9 }
                .thenByDescending { rankStrength(it.rank) }
        )
    }

    fun startNewMatch(
        seats: List<RoomSeat>,
        initialDealerSeatIndex: Int = 0,
        deck: List<PlayingCard> = shuffledDeck(seats.size),
        isSingleHandMode: Boolean = false
    ): CourtPieceGameState {
        val playerCount = seats.size
        require(playerCount == 4 || playerCount == 6) {
            "Court Piece requires 4 or 6 seated players."
        }
        val baseState = CourtPieceGameState(
            playerCount = playerCount,
            seats = seats.sortedBy { it.seatIndex },
            handNumber = 1,
            dealerSeatIndex = initialDealerSeatIndex.coerceIn(0, playerCount - 1),
            isSingleHandMode = isSingleHandMode
        )
        return dealFirstFive(baseState, deck)
    }

    fun dealFirstFive(
        state: CourtPieceGameState,
        deck: List<PlayingCard> = shuffledDeck(state.playerCount)
    ): CourtPieceGameState {
        val n = state.playerCount
        require(deck.size == n * 8) {
            "Deck size ${deck.size} does not match ${n * 8} cards for $n players."
        }

        val firstFiveMap = (0 until n).associateWith { mutableListOf<PlayingCard>() }
        var cursor = 0
        // Deal 5 cards per player anticlockwise starting from player immediately anticlockwise from dealer
        repeat(5) {
            var seat = nextAnticlockwiseSeat(state.dealerSeatIndex, n)
            repeat(n) {
                firstFiveMap.getValue(seat).add(deck[cursor++])
                seat = nextAnticlockwiseSeat(seat, n)
            }
        }

        val sortedHands = firstFiveMap.mapValues { (_, list) -> sortHandForDisplay(list) }
        val jokerFirstFiveSeat = sortedHands.entries
            .firstOrNull { (_, cards) -> cards.any { it.joker } }
            ?.key ?: -1

        val undealt = deck.subList(cursor, deck.size).toList()
        val starter = nextAnticlockwiseSeat(state.dealerSeatIndex, n)

        return state.copy(
            phase = GamePhase.NORMAL_AUCTION,
            currentTurnSeatIndex = starter,
            nextTrickLeaderSeatIndex = starter,
            hands = sortedHands,
            undealtDeck = undealt,
            jokerInFirstFiveSeatIndex = jokerFirstFiveSeat,
            jokerHolderSeatIndex = -1,
            passedAuctionSeats = emptySet(),
            highestBid = null,
            highestBidderSeatIndex = null,
            finalBid = null,
            finalBidTarget = 0,
            bidderSeatIndex = -1,
            hiddenTrump = TrumpOption.NONE,
            trumpRevealed = false,
            revealedThisTrickByCaller = false,
            usedTrumpPicker = false,
            trumpPickerCandidates = emptyList(),
            pickedTrumpCard = null,
            revealedPickerCard = null,
            trumpPickerAutoPlayOnReturn = false,
            isNareshCourt = false,
            currentTrick = emptyList(),
            lastCompletedTrick = emptyList(),
            completedTricks = emptyList(),
            lastTrickWinnerSeatIndex = null,
            teamATricks = 0,
            teamBTricks = 0,
            personalTricksWon = emptyMap(),
            highestPersonalBidBySeat = emptyMap(),
            midHandRaised = false,
            disqualifierSeatIndex = -1,
            lastHandSummary = null,
            statusMessage = "First 5 cards dealt. ${seatLabel(state, starter)} opens the auction."
        )
    }

    fun validNormalBids(state: CourtPieceGameState): List<BidLevel> {
        val current = state.highestBid ?: return BidLevel.entries
        return BidLevel.entries.filter { it.value > current.value }
    }

    fun submitAuctionBid(
        state: CourtPieceGameState,
        seatIndex: Int,
        bid: BidLevel?,
        redealDeckProvider: (() -> List<PlayingCard>)? = null
    ): EngineResult {
        if (state.phase != GamePhase.NORMAL_AUCTION) {
            return EngineResult.InvalidMove("Normal auction is not active.")
        }
        if (seatIndex != state.currentTurnSeatIndex) {
            return EngineResult.InvalidMove("It is not ${seatLabel(state, seatIndex)}'s turn to bid.")
        }
        if (seatIndex in state.passedAuctionSeats) {
            return EngineResult.InvalidMove("Players who passed cannot re-enter the auction.")
        }

        val n = state.playerCount

        if (bid != null) {
            val highest = state.highestBid
            if (highest != null && bid.value <= highest.value) {
                return EngineResult.InvalidMove("Bid must be strictly higher than ${highest.label}.")
            }

            val updatedHighest = bid
            val updatedBidder = seatIndex
            val updatedPersonalBids = state.highestPersonalBidBySeat + (seatIndex to bid)
            val activeBidders = (0 until n).filter { it !in state.passedAuctionSeats }

            // Court is the maximum bid, OR all other players have already passed
            if (bid == BidLevel.COURT || activeBidders.size <= 1) {
                return EngineResult.Success(
                    state.copy(
                        highestBid = updatedHighest,
                        highestBidderSeatIndex = updatedBidder,
                        highestPersonalBidBySeat = updatedPersonalBids,
                        phase = GamePhase.TRUMP_SELECTION,
                        currentTurnSeatIndex = updatedBidder,
                        statusMessage = "${seatLabel(state, updatedBidder)} won the bid (${updatedHighest.label})! Select hidden trump."
                    )
                )
            }

            val nextTurn = nextActiveAuctionSeat(seatIndex, n, state.passedAuctionSeats)
            return EngineResult.Success(
                state.copy(
                    highestBid = updatedHighest,
                    highestBidderSeatIndex = updatedBidder,
                    highestPersonalBidBySeat = updatedPersonalBids,
                    currentTurnSeatIndex = nextTurn,
                    statusMessage = "${seatLabel(state, updatedBidder)} bid ${updatedHighest.label}. ${seatLabel(state, nextTurn)}'s turn."
                )
            )
        } else {
            val newPassed = state.passedAuctionSeats + seatIndex
            if (newPassed.size >= n) {
                // Every player passed -> same dealer redeals without scoring
                val redealDeck = redealDeckProvider?.invoke() ?: shuffledDeck(n)
                val redealt = dealFirstFive(
                    state.copy(redealCount = state.redealCount + 1),
                    redealDeck
                )
                return EngineResult.Success(
                    redealt.copy(
                        statusMessage = "All players passed. Same dealer (${seatLabel(state, state.dealerSeatIndex)}) redealt."
                    )
                )
            }

            val activeRemaining = (0 until n).filter { it !in newPassed }
            val currentWinner = state.highestBidderSeatIndex
            if (currentWinner != null && activeRemaining.size == 1 && activeRemaining.first() == currentWinner) {
                return EngineResult.Success(
                    state.copy(
                        passedAuctionSeats = newPassed,
                        phase = GamePhase.TRUMP_SELECTION,
                        currentTurnSeatIndex = currentWinner,
                        statusMessage = "${seatLabel(state, currentWinner)} won the bid (${state.highestBid?.label})! Select hidden trump."
                    )
                )
            }

            val nextTurn = nextActiveAuctionSeat(seatIndex, n, newPassed)
            return EngineResult.Success(
                state.copy(
                    passedAuctionSeats = newPassed,
                    currentTurnSeatIndex = nextTurn,
                    statusMessage = "${seatLabel(state, seatIndex)} passed. ${seatLabel(state, nextTurn)}'s turn."
                )
            )
        }
    }

    fun eligibleTrumpOptions(state: CourtPieceGameState, seatIndex: Int): List<TrumpOption> {
        val suits = listOf(
            TrumpOption.SPADES,
            TrumpOption.HEARTS,
            TrumpOption.DIAMONDS,
            TrumpOption.CLUBS
        )
        return if (state.jokerInFirstFiveSeatIndex == seatIndex) {
            suits + TrumpOption.JOKER
        } else {
            suits
        }
    }

    fun selectNormalTrump(
        state: CourtPieceGameState,
        seatIndex: Int,
        option: TrumpOption
    ): EngineResult {
        if (state.phase != GamePhase.TRUMP_SELECTION) {
            return EngineResult.InvalidMove("Trump selection is not active.")
        }
        if (seatIndex != state.highestBidderSeatIndex) {
            return EngineResult.InvalidMove("Only the winning bidder can select trump.")
        }
        if (option == TrumpOption.NONE) {
            return EngineResult.InvalidMove("Please select a valid trump option.")
        }
        if (option == TrumpOption.JOKER && state.jokerInFirstFiveSeatIndex != seatIndex) {
            return EngineResult.InvalidMove("Joker trump is only eligible if you held the Joker in your first 5 cards.")
        }

        // Step 5: Deal 3 additional cards to every player anticlockwise
        val n = state.playerCount
        val remaining = state.undealtDeck
        if (remaining.size != n * 3) {
            return EngineResult.InvalidMove("Invalid remaining deck count for 3-card deal.")
        }

        val updatedHandsMutable = (0 until n).associateWith { state.handForSeat(it).toMutableList() }
        var cursor = 0
        repeat(3) {
            var seat = nextAnticlockwiseSeat(state.dealerSeatIndex, n)
            repeat(n) {
                updatedHandsMutable.getValue(seat).add(remaining[cursor++])
                seat = nextAnticlockwiseSeat(seat, n)
            }
        }

        val fullHands = updatedHandsMutable.mapValues { (_, list) -> sortHandForDisplay(list) }
        val jokerHolder = fullHands.entries
            .firstOrNull { (_, cards) -> cards.any { it.joker } }
            ?.key ?: -1

        if (jokerHolder == -1) {
            return EngineResult.InvalidMove("Joker was not found after dealing all 8 cards.")
        }

        val bid = state.highestBid ?: BidLevel.FIVE
        return EngineResult.Success(
            state.copy(
                phase = GamePhase.NARESH_COURT_DECISION,
                hands = fullHands,
                undealtDeck = emptyList(),
                jokerHolderSeatIndex = jokerHolder,
                currentTurnSeatIndex = jokerHolder,
                hiddenTrump = option,
                trumpRevealed = false,
                finalBid = bid,
                finalBidTarget = bid.value,
                bidderSeatIndex = seatIndex,
                statusMessage = "All 8 cards dealt. Waiting on Joker holder for Naresh Court decision."
            )
        )
    }

    fun startTrumpPickerSelection(
        state: CourtPieceGameState,
        seatIndex: Int
    ): EngineResult {
        if (state.phase != GamePhase.TRUMP_SELECTION) {
            return EngineResult.InvalidMove("Trump selection is not active.")
        }
        if (seatIndex != state.highestBidderSeatIndex) {
            return EngineResult.InvalidMove("Only the winning bidder can choose Trump Picker.")
        }
        val n = state.playerCount
        val remaining = state.undealtDeck
        if (remaining.size != n * 3) {
            return EngineResult.InvalidMove("Invalid remaining deck count for 3-card deal.")
        }

        val otherHandsMutable = (0 until n)
            .filter { it != seatIndex }
            .associateWith { state.handForSeat(it).toMutableList() }
        val bidderPickerCandidates = mutableListOf<PlayingCard>()

        var cursor = 0
        repeat(3) {
            var seat = nextAnticlockwiseSeat(state.dealerSeatIndex, n)
            repeat(n) {
                val card = remaining[cursor++]
                if (seat == seatIndex) {
                    bidderPickerCandidates.add(card)
                } else {
                    otherHandsMutable.getValue(seat).add(card)
                }
                seat = nextAnticlockwiseSeat(seat, n)
            }
        }

        if (bidderPickerCandidates.size != 3) {
            return EngineResult.InvalidMove("Expected 3 second-distribution cards for Trump Picker.")
        }

        val updatedHands = buildMap<Int, List<PlayingCard>> {
            for (s in 0 until n) {
                if (s == seatIndex) {
                    put(s, sortHandForDisplay(state.handForSeat(s)))
                } else {
                    put(s, sortHandForDisplay(otherHandsMutable.getValue(s)))
                }
            }
        }

        val bid = state.highestBid ?: BidLevel.FIVE
        return EngineResult.Success(
            state.copy(
                phase = GamePhase.TRUMP_PICKER_SELECTION,
                hands = updatedHands,
                undealtDeck = emptyList(),
                jokerHolderSeatIndex = -1,
                currentTurnSeatIndex = seatIndex,
                hiddenTrump = TrumpOption.NONE,
                trumpRevealed = false,
                revealedThisTrickByCaller = false,
                usedTrumpPicker = true,
                trumpPickerCandidates = bidderPickerCandidates,
                pickedTrumpCard = null,
                revealedPickerCard = null,
                trumpPickerAutoPlayOnReturn = false,
                finalBid = bid,
                finalBidTarget = bid.value,
                bidderSeatIndex = seatIndex,
                statusMessage = "${seatLabel(state, seatIndex)} chose TRUMP – PICK FROM 3 CARDS. Pick 1 face-down card."
            )
        )
    }

    fun pickTrumpFromThreeCards(
        state: CourtPieceGameState,
        seatIndex: Int,
        candidateIndex: Int
    ): EngineResult {
        if (state.phase != GamePhase.TRUMP_PICKER_SELECTION) {
            return EngineResult.InvalidMove("Trump Picker selection is not active.")
        }
        if (seatIndex != state.bidderSeatIndex) {
            return EngineResult.InvalidMove("Only the winning bidder can pick the hidden trump card.")
        }
        val candidates = state.trumpPickerCandidates
        if (candidates.size != 3 || candidateIndex !in candidates.indices) {
            return EngineResult.InvalidMove("Please pick one of the 3 face-down cards.")
        }

        val picked = candidates[candidateIndex]
        val returnedToHand = candidates.filterIndexed { index, _ -> index != candidateIndex }
        val updatedBidderHand = sortHandForDisplay(state.handForSeat(seatIndex) + returnedToHand)
        val updatedHands = state.hands + (seatIndex to updatedBidderHand)

        val chosenOption = if (picked.joker) {
            TrumpOption.JOKER
        } else {
            TrumpOption.fromRaw(picked.suit)
        }
        if (chosenOption == TrumpOption.NONE) {
            return EngineResult.InvalidMove("Picked card has an invalid trump suit.")
        }

        val jokerHolder = if (picked.joker) {
            seatIndex
        } else {
            updatedHands.entries
                .firstOrNull { (_, cards) -> cards.any { it.joker } }
                ?.key ?: -1
        }
        if (jokerHolder == -1) {
            return EngineResult.InvalidMove("Joker was not found after Trump Picker distribution.")
        }

        return EngineResult.Success(
            state.copy(
                phase = GamePhase.NARESH_COURT_DECISION,
                hands = updatedHands,
                jokerHolderSeatIndex = jokerHolder,
                currentTurnSeatIndex = jokerHolder,
                hiddenTrump = chosenOption,
                trumpRevealed = false,
                usedTrumpPicker = true,
                trumpPickerCandidates = emptyList(),
                pickedTrumpCard = picked,
                revealedPickerCard = null,
                trumpPickerAutoPlayOnReturn = false,
                statusMessage = "${seatLabel(state, seatIndex)} placed 1 hidden trump card and took 2 cards. Waiting on Joker holder for Naresh Court decision."
            )
        )
    }

    fun decideNareshCourt(
        state: CourtPieceGameState,
        seatIndex: Int,
        chooseNareshCourt: Boolean
    ): EngineResult {
        if (state.phase != GamePhase.NARESH_COURT_DECISION) {
            return EngineResult.InvalidMove("Naresh Court decision phase is not active.")
        }
        if (seatIndex != state.jokerHolderSeatIndex) {
            return EngineResult.InvalidMove("Only the Joker holder can make the Naresh Court decision.")
        }

        val nextState = if (chooseNareshCourt) {
            val pickedReserved = state.pickedTrumpCard
            val updatedHands = if (state.usedTrumpPicker && pickedReserved != null && state.bidderSeatIndex in 0 until state.playerCount) {
                val bidderHand = state.handForSeat(state.bidderSeatIndex)
                val restored = if (bidderHand.any { it.id == pickedReserved.id }) {
                    bidderHand
                } else {
                    sortHandForDisplay(bidderHand + pickedReserved)
                }
                state.hands + (state.bidderSeatIndex to restored)
            } else {
                state.hands
            }
            state.copy(
                phase = GamePhase.TRICK_PLAYING,
                hands = updatedHands,
                isNareshCourt = true,
                finalBid = null,
                finalBidTarget = 8,
                bidderSeatIndex = seatIndex,
                hiddenTrump = TrumpOption.NONE,
                trumpRevealed = false,
                revealedThisTrickByCaller = false,
                usedTrumpPicker = false,
                trumpPickerCandidates = emptyList(),
                pickedTrumpCard = null,
                revealedPickerCard = null,
                trumpPickerAutoPlayOnReturn = false,
                currentTurnSeatIndex = seatIndex,
                statusMessage = "${seatLabel(state, seatIndex)} declared Naresh Court (solo vs opponents)! Must lead Trick 1 with the Joker and win all 8 tricks."
            )
        } else {
            val normalBidder = state.highestBidderSeatIndex ?: 0
            val firstLeader = nextAnticlockwiseSeat(normalBidder, state.playerCount)
            state.copy(
                phase = GamePhase.TRICK_PLAYING,
                isNareshCourt = false,
                currentTurnSeatIndex = firstLeader,
                statusMessage = "Naresh Court passed. ${seatLabel(state, firstLeader)} leads Trick 1."
            )
        }
        return EngineResult.Success(nextState)
    }

    fun canRevealTrump(state: CourtPieceGameState, seatIndex: Int): Boolean {
        if (state.phase != GamePhase.TRICK_PLAYING) return false
        if (state.isNareshCourt || state.trumpRevealed) return false
        if (seatIndex !in 0 until state.playerCount || seatIndex != state.currentTurnSeatIndex) return false
        if (state.currentTrick.isEmpty()) return false
        val led = state.ledSuit
        if (led == CardSuit.NONE) return false
        val hand = state.handForSeat(seatIndex)
        return hand.any { !it.joker } && hand.none { !it.joker && it.cardSuit() == led }
    }

    fun isTrumpSuitDisqualificationEligible(
        hiddenTrump: TrumpOption,
        isNareshCourt: Boolean
    ): Boolean = !isNareshCourt &&
        hiddenTrump != TrumpOption.JOKER &&
        hiddenTrump.suit != CardSuit.NONE

    fun hasOpponentPlayedTrumpSuit(
        playedCards: List<TrickCard>,
        revealerSeatIndex: Int,
        trumpSuit: CardSuit
    ): Boolean {
        if (trumpSuit == CardSuit.NONE) return false
        val revealerTeam = teamForSeat(revealerSeatIndex)
        return playedCards.any { tc ->
            teamForSeat(tc.seatIndex) != revealerTeam &&
                !tc.card.joker &&
                tc.card.cardSuit() == trumpSuit
        }
    }

    fun hasOpponentHeldTrumpSuit(
        state: CourtPieceGameState,
        revealerSeatIndex: Int,
        trumpSuit: CardSuit
    ): Boolean {
        if (trumpSuit == CardSuit.NONE) return false
        val revealerTeam = teamForSeat(revealerSeatIndex)
        val reservedPickerCard = state.pickedTrumpCard ?: state.revealedPickerCard
        return (0 until state.playerCount).any { seat ->
            teamForSeat(seat) != revealerTeam && (
                state.handForSeat(seat).any { !it.joker && it.cardSuit() == trumpSuit } ||
                    (state.usedTrumpPicker &&
                        seat == state.bidderSeatIndex &&
                        reservedPickerCard != null &&
                        !reservedPickerCard.joker &&
                        reservedPickerCard.cardSuit() == trumpSuit)
                )
        }
    }

    fun hasUnknownOpponentHands(
        state: CourtPieceGameState,
        revealerSeatIndex: Int
    ): Boolean {
        val revealerTeam = teamForSeat(revealerSeatIndex)
        return (0 until state.playerCount).any { seat ->
            teamForSeat(seat) != revealerTeam &&
                state.handForSeat(seat).any { it.id.startsWith("HIDDEN_") }
        }
    }

    fun buildTrumpRevealDisqualificationState(
        state: CourtPieceGameState,
        revealerSeatIndex: Int
    ): CourtPieceGameState {
        val bidLabel = if (state.isNareshCourt) "Naresh Court" else (state.finalBid?.label ?: "-")
        val trumpLabel = state.hiddenTrump.label
        val exposedPickerCard = state.revealedPickerCard ?: state.pickedTrumpCard
        val summary = HandSummary(
            handNumber = state.handNumber,
            outcome = HandOutcome.DISQUALIFIED_TRUMP_REVEAL,
            isNareshCourt = false,
            bidLabel = bidLabel,
            biddingTeam = teamForSeat(state.bidderSeatIndex),
            teamATricks = state.teamATricks,
            teamBTricks = state.teamBTricks,
            normalPenaltyDeltaA = 0,
            normalPenaltyDeltaB = 0,
            courtPenaltyDeltaA = 0,
            courtPenaltyDeltaB = 0,
            message = "Trump Disqualification! ${seatLabel(state, revealerSeatIndex)} revealed $trumpLabel, and no opponent holds or has played any $trumpLabel cards. No points awarded."
        )
        val nextPhase = if (state.isSingleHandMode) GamePhase.MATCH_OVER else GamePhase.HAND_FINISHED
        val dqWinningTeam = if (state.isSingleHandMode) 1 - teamForSeat(revealerSeatIndex) else state.winningTeam
        return state.copy(
            phase = nextPhase,
            winningTeam = dqWinningTeam,
            disqualifierSeatIndex = revealerSeatIndex,
            trumpRevealed = true,
            revealedThisTrickByCaller = false,
            pickedTrumpCard = null,
            revealedPickerCard = exposedPickerCard,
            trumpPickerAutoPlayOnReturn = false,
            lastHandSummary = summary,
            statusMessage = summary.message
        )
    }

    fun revealTrump(state: CourtPieceGameState, seatIndex: Int): EngineResult {
        if (!canRevealTrump(state, seatIndex)) {
            return EngineResult.InvalidMove(
                "Trump can only be revealed on your turn when unable to follow the led suit."
            )
        }
        val isSuitTrump = isTrumpSuitDisqualificationEligible(state.hiddenTrump, state.isNareshCourt)
        if (isSuitTrump && !hasUnknownOpponentHands(state, seatIndex)) {
            val trumpSuit = state.hiddenTrump.suit
            // Rule 1 strict scope: completedTricks + opponents' current hands only (NEVER currentTrick)
            val playedCards = state.completedTricks.flatten()
            val opponentPlayed = hasOpponentPlayedTrumpSuit(playedCards, seatIndex, trumpSuit)
            val opponentHolds = hasOpponentHeldTrumpSuit(state, seatIndex, trumpSuit)
            if (!opponentPlayed && !opponentHolds) {
                return EngineResult.Success(
                    buildTrumpRevealDisqualificationState(state, seatIndex)
                )
            }
        }
        val msg = if (isSuitTrump) {
            "${seatLabel(state, seatIndex)} revealed trump: ${state.hiddenTrump.label}!"
        } else {
            "${seatLabel(state, seatIndex)} revealed trump: Joker!"
        }
        val reservedPickerCard = state.pickedTrumpCard
        if (state.usedTrumpPicker && reservedPickerCard != null) {
            return EngineResult.Success(
                state.copy(
                    phase = GamePhase.TRUMP_PICKER_REVEAL,
                    trumpRevealed = true,
                    revealedThisTrickByCaller = true,
                    pickedTrumpCard = null,
                    revealedPickerCard = reservedPickerCard,
                    trumpPickerAutoPlayOnReturn = false,
                    statusMessage = msg
                )
            )
        }
        return EngineResult.Success(
            state.copy(
                trumpRevealed = true,
                revealedThisTrickByCaller = true,
                statusMessage = msg
            )
        )
    }

    fun completeTrumpPickerReveal(state: CourtPieceGameState): EngineResult {
        if (state.phase != GamePhase.TRUMP_PICKER_REVEAL) {
            return EngineResult.InvalidMove("Trump Picker reveal is not active.")
        }
        val card = state.revealedPickerCard
            ?: return EngineResult.InvalidMove("No revealed Trump Picker card to return.")
        val bidderSeat = state.bidderSeatIndex
        if (bidderSeat !in 0 until state.playerCount) {
            return EngineResult.InvalidMove("Invalid bidder seat for Trump Picker return.")
        }

        val currentBidderHand = state.handForSeat(bidderSeat)
        val restoredBidderHand = if (currentBidderHand.any { it.id == card.id }) {
            currentBidderHand
        } else {
            sortHandForDisplay(currentBidderHand + card)
        }
        val autoPlayOnReturn = state.trumpPickerAutoPlayOnReturn
        val resumedState = state.copy(
            phase = GamePhase.TRICK_PLAYING,
            hands = state.hands + (bidderSeat to restoredBidderHand),
            pickedTrumpCard = null,
            revealedPickerCard = null,
            trumpPickerAutoPlayOnReturn = false,
            statusMessage = if (autoPlayOnReturn) {
                "Trick 8 Auto-Reveal complete! Playing ${cardDisplayName(card)} for ${seatLabel(state, bidderSeat)}."
            } else {
                "Trump revealed: ${state.hiddenTrump.label}. ${cardDisplayName(card)} returned to ${seatLabel(state, bidderSeat)}'s hand."
            }
        )

        if (autoPlayOnReturn) {
            return playCard(
                state = resumedState,
                seatIndex = bidderSeat,
                cardId = card.id,
                allowForcedTrick8AutoPlay = true
            )
        }

        val deferredEarlyFailure = checkAndApplyEarlyFailure(resumedState)
        if (deferredEarlyFailure != null) {
            return EngineResult.Success(deferredEarlyFailure)
        }
        return EngineResult.Success(resumedState)
    }

    fun legalCardsToPlay(state: CourtPieceGameState, seatIndex: Int): List<PlayingCard> {
        if (state.phase != GamePhase.TRICK_PLAYING ||
            isSeatObserver(state, seatIndex) ||
            seatIndex != state.currentTurnSeatIndex
        ) {
            return emptyList()
        }
        val hand = state.handForSeat(seatIndex)
        return hand.filter { validateCardPlay(state, seatIndex, it) == null }
    }

    fun validateCardPlay(
        state: CourtPieceGameState,
        seatIndex: Int,
        card: PlayingCard,
        allowForcedTrick8AutoPlay: Boolean = false
    ): String? {
        if (state.phase != GamePhase.TRICK_PLAYING) {
            return "Cards cannot be played right now."
        }
        if (isSeatObserver(state, seatIndex)) {
            return INVALID_NC_OBSERVER_MESSAGE
        }
        if (seatIndex != state.currentTurnSeatIndex) {
            return "It is not ${seatLabel(state, seatIndex)}'s turn."
        }
        val hand = state.handForSeat(seatIndex)
        if (hand.none { it.id == card.id }) {
            return "That card is not in your hand."
        }

        val isLeading = state.currentTrick.isEmpty()

        // Naresh Court Trick 1 special rules take priority over normal Joker restrictions
        if (state.isNareshCourt && state.totalTricksPlayed == 0) {
            if (isLeading) {
                if (!card.joker) {
                    return INVALID_NC_JOKER_LEAD_MESSAGE
                }
                return null
            }
            if (state.currentTrick.firstOrNull()?.card?.joker == true) {
                val hasSpades = hand.any { !it.joker && it.cardSuit() == CardSuit.SPADES }
                if (hasSpades) {
                    if (card.joker || card.cardSuit() != CardSuit.SPADES) {
                        return INVALID_NC_FOLLOW_SPADES_MESSAGE
                    }
                }
                return null
            }
        }

        // Normal hand Joker lead restriction: Joker can NEVER be led in a non-Naresh-Court hand,
        // including during Trump Picker's Trick 8 automatic reveal.
        if (!state.isNareshCourt && isLeading && card.joker) {
            return INVALID_JOKER_LEAD_MESSAGE
        }

        if (allowForcedTrick8AutoPlay) {
            return null
        }

        // Revealer cannot play Joker on the trick where they revealed/declared trump,
        // and must play the revealed trump suit if held.
        if (state.revealedThisTrickByCaller && seatIndex == state.currentTurnSeatIndex) {
            if (card.joker) {
                return INVALID_JOKER_REVEAL_TRICK_MESSAGE
            }
            val trumpSuit = state.hiddenTrump.suit
            if (trumpSuit != CardSuit.NONE) {
                val hasTrumpCard = hand.any { !it.joker && it.cardSuit() == trumpSuit }
                if (hasTrumpCard && card.cardSuit() != trumpSuit) {
                    return "You revealed ${trumpSuit.label} trump and hold trump cards — you must play a ${trumpSuit.label} card."
                }
            }
            return null
        }

        // Following suit when a normal suit has been led (Joker is exempt from following suit)
        if (!isLeading && !card.joker) {
            val led = state.ledSuit
            if (led != CardSuit.NONE) {
                val hasLedSuit = hand.any { !it.joker && it.cardSuit() == led }
                if (hasLedSuit && card.cardSuit() != led) {
                    return "You must follow the led suit (${led.label})."
                }
            }
        }

        return null
    }

    fun playCard(
        state: CourtPieceGameState,
        seatIndex: Int,
        cardId: String,
        allowForcedTrick8AutoPlay: Boolean = false
    ): EngineResult {
        val hand = state.handForSeat(seatIndex)
        val card = hand.firstOrNull { it.id == cardId }
            ?: return EngineResult.InvalidMove("Selected card was not found in your hand.")

        val error = validateCardPlay(state, seatIndex, card, allowForcedTrick8AutoPlay)
        if (error != null) {
            return EngineResult.InvalidMove(error)
        }

        val seat = state.seats.firstOrNull { it.seatIndex == seatIndex }
        val playedTrickCard = TrickCard(
            seatIndex = seatIndex,
            playerUid = seat?.uid ?: "seat_$seatIndex",
            playerName = seat?.displayName ?: seatLabel(state, seatIndex),
            card = card
        )

        val updatedHands = state.hands.toMutableMap().apply {
            put(seatIndex, hand.filterNot { it.id == card.id })
        }
        val updatedTrick = state.currentTrick + playedTrickCard

        // If Joker is chosen as hidden trump and played off-suit, expose that Joker was trump
        val updatedTrumpRevealed = if (!state.isNareshCourt &&
            state.hiddenTrump == TrumpOption.JOKER &&
            card.joker
        ) {
            true
        } else {
            state.trumpRevealed
        }

        // Trick not yet complete -> advance turn anticlockwise across active seats and clear reveal-turn lock
        val requiredTrickCards = activeTrickSeatsCount(state)
        if (updatedTrick.size < requiredTrickCards) {
            val nextSeat = nextActiveTrickSeat(state, seatIndex)
            val midTrickState = state.copy(
                hands = updatedHands,
                currentTrick = updatedTrick,
                trumpRevealed = updatedTrumpRevealed,
                revealedThisTrickByCaller = false,
                currentTurnSeatIndex = nextSeat,
                statusMessage = "${seatLabel(state, seatIndex)} played ${cardDisplayName(card)}. ${seatLabel(state, nextSeat)}'s turn."
            )
            if (shouldAutoRevealTrick8Picker(midTrickState, nextSeat)) {
                return EngineResult.Success(triggerTrick8TrumpPickerAutoReveal(midTrickState))
            }
            return EngineResult.Success(midTrickState)
        }

        // Trick complete -> resolve trick winner
        val winnerSeat = determineTrickWinnerSeat(
            trick = updatedTrick,
            isNareshCourt = state.isNareshCourt,
            hiddenTrump = state.hiddenTrump,
            trumpRevealed = updatedTrumpRevealed
        )
        val winnerTeam = teamForSeat(winnerSeat)
        val newTeamATricks = state.teamATricks + if (winnerTeam == 0) 1 else 0
        val newTeamBTricks = state.teamBTricks + if (winnerTeam == 1) 1 else 0
        val newPersonalTricks = state.personalTricksWon + (winnerSeat to ((state.personalTricksWon[winnerSeat] ?: 0) + 1))
        val totalTricksPlayed = newTeamATricks + newTeamBTricks

        val postTrickState = state.copy(
            hands = updatedHands,
            currentTrick = emptyList(),
            lastCompletedTrick = updatedTrick,
            completedTricks = state.completedTricks + listOf(updatedTrick),
            lastTrickWinnerSeatIndex = winnerSeat,
            trumpRevealed = updatedTrumpRevealed,
            revealedThisTrickByCaller = false,
            teamATricks = newTeamATricks,
            teamBTricks = newTeamBTricks,
            personalTricksWon = newPersonalTricks
        )

        // Check Early Failure (Section 9)
        val earlyFailureCheck = checkAndApplyEarlyFailure(postTrickState)
        if (earlyFailureCheck != null) {
            return EngineResult.Success(earlyFailureCheck)
        }

        // Check End of Hand (all 8 tricks played)
        if (totalTricksPlayed >= 8) {
            return EngineResult.Success(finalizeNormalEndOfHand(postTrickState))
        }

        // Check Mid-Hand Bidding (Section 8): when every player has exactly 3 cards remaining (5 tricks played)
        if (totalTricksPlayed == 5 &&
            !postTrickState.isNareshCourt &&
            postTrickState.finalBid != BidLevel.COURT
        ) {
            return EngineResult.Success(
                postTrickState.copy(
                    phase = GamePhase.MID_HAND_BIDDING,
                    nextTrickLeaderSeatIndex = winnerSeat,
                    currentTurnSeatIndex = postTrickState.bidderSeatIndex,
                    statusMessage = "${seatLabel(postTrickState, winnerSeat)} won Trick 5. ${seatLabel(postTrickState, postTrickState.bidderSeatIndex)} may raise the bid or pass."
                )
            )
        }

        // Continue to next trick & check Final-Card Joker Disqualification (Section 10)
        return EngineResult.Success(
            advanceToNextTrickOrDisqualify(
                state = postTrickState,
                leaderSeat = winnerSeat,
                statusPrefix = "${seatLabel(postTrickState, winnerSeat)} won Trick $totalTricksPlayed."
            )
        )
    }

    fun validMidHandRaises(state: CourtPieceGameState): List<BidLevel> {
        val current = state.finalBid ?: return emptyList()
        return BidLevel.entries.filter { it.value > current.value }
    }

    fun submitMidHandBid(
        state: CourtPieceGameState,
        seatIndex: Int,
        raisedBid: BidLevel?
    ): EngineResult {
        if (state.phase != GamePhase.MID_HAND_BIDDING) {
            return EngineResult.InvalidMove("Mid-hand bidding is not active.")
        }
        if (seatIndex != state.bidderSeatIndex) {
            return EngineResult.InvalidMove("Only the original normal bidder can raise or pass mid-hand.")
        }

        val current = state.finalBid
            ?: return EngineResult.InvalidMove("No active normal bid found.")

        val updatedState = if (raisedBid != null) {
            if (raisedBid.value <= current.value) {
                return EngineResult.InvalidMove("Raised bid must be higher than ${current.label}.")
            }
            state.copy(
                finalBid = raisedBid,
                finalBidTarget = raisedBid.value,
                highestPersonalBidBySeat = state.highestPersonalBidBySeat + (seatIndex to raisedBid),
                midHandRaised = true
            )
        } else {
            state
        }

        // Re-check early failure immediately in case raising made the bid unreachable
        val earlyFail = checkAndApplyEarlyFailure(updatedState)
        if (earlyFail != null) {
            return EngineResult.Success(earlyFail)
        }

        val prefix = if (raisedBid != null) {
            "${seatLabel(updatedState, seatIndex)} raised bid to ${raisedBid.label}!"
        } else {
            "${seatLabel(updatedState, seatIndex)} kept bid at ${current.label}."
        }

        return EngineResult.Success(
            advanceToNextTrickOrDisqualify(
                state = updatedState.copy(phase = GamePhase.TRICK_PLAYING),
                leaderSeat = updatedState.nextTrickLeaderSeatIndex,
                statusPrefix = prefix
            )
        )
    }

    fun startNextHand(
        state: CourtPieceGameState,
        deck: List<PlayingCard> = shuffledDeck(state.playerCount)
    ): EngineResult {
        if (state.phase == GamePhase.MATCH_OVER) {
            return EngineResult.InvalidMove("The match is already over (${if (state.winningTeam == 0) "Team A" else "Team B"} won).")
        }
        if (state.phase != GamePhase.HAND_FINISHED) {
            return EngineResult.InvalidMove("Current hand has not finished yet.")
        }
        val nextDealer = nextAnticlockwiseSeat(state.dealerSeatIndex, state.playerCount)
        val nextBase = state.copy(
            handNumber = state.handNumber + 1,
            dealerSeatIndex = nextDealer
        )
        return EngineResult.Success(dealFirstFive(nextBase, deck))
    }

    fun determineTrickWinnerSeat(
        trick: List<TrickCard>,
        isNareshCourt: Boolean,
        hiddenTrump: TrumpOption,
        trumpRevealed: Boolean
    ): Int {
        require(trick.isNotEmpty()) { "Cannot determine winner of an empty trick." }

        // Joker beats every normal card
        trick.firstOrNull { it.card.joker }?.let { return it.seatIndex }

        // Revealed suit trump beats non-trump suits
        if (!isNareshCourt && trumpRevealed && hiddenTrump.suit != CardSuit.NONE) {
            val trumpSuit = hiddenTrump.suit
            val trumpCards = trick.filter { it.card.cardSuit() == trumpSuit }
            if (trumpCards.isNotEmpty()) {
                return trumpCards.maxBy { rankStrength(it.card.rank) }.seatIndex
            }
        }

        // Highest card of the led suit wins
        val ledSuit = trick.first().card.cardSuit()
        return trick
            .filter { it.card.cardSuit() == ledSuit }
            .maxBy { rankStrength(it.card.rank) }
            .seatIndex
    }

    private fun shouldAutoRevealTrick8Picker(
        state: CourtPieceGameState,
        turnSeat: Int
    ): Boolean =
        state.usedTrumpPicker &&
            !state.isNareshCourt &&
            !state.trumpRevealed &&
            state.pickedTrumpCard != null &&
            turnSeat == state.bidderSeatIndex &&
            state.handForSeat(turnSeat).isEmpty()

    private fun triggerTrick8TrumpPickerAutoReveal(state: CourtPieceGameState): CourtPieceGameState {
        val picked = state.pickedTrumpCard ?: return state
        val revealerSeat = state.bidderSeatIndex
        if (!state.isNareshCourt && state.currentTrick.isEmpty() && picked.joker) {
            return buildFinalJokerDisqualificationState(state, revealerSeat)
        }
        val isSuitTrump = isTrumpSuitDisqualificationEligible(state.hiddenTrump, state.isNareshCourt)
        if (isSuitTrump && !hasUnknownOpponentHands(state, revealerSeat)) {
            val trumpSuit = state.hiddenTrump.suit
            // Rule 1 strict scope: completedTricks + opponents' current hands only (NEVER currentTrick)
            val playedCards = state.completedTricks.flatten()
            val opponentPlayed = hasOpponentPlayedTrumpSuit(playedCards, revealerSeat, trumpSuit)
            val opponentHolds = hasOpponentHeldTrumpSuit(state, revealerSeat, trumpSuit)
            if (!opponentPlayed && !opponentHolds) {
                return buildTrumpRevealDisqualificationState(
                    state = state.copy(
                        pickedTrumpCard = null,
                        revealedPickerCard = picked,
                        trumpPickerAutoPlayOnReturn = false
                    ),
                    revealerSeatIndex = revealerSeat
                )
            }
        }
        val desc = if (picked.joker) "Joker" else "${cardDisplayName(picked)} (${state.hiddenTrump.label})"
        return state.copy(
            phase = GamePhase.TRUMP_PICKER_REVEAL,
            trumpRevealed = true,
            revealedThisTrickByCaller = false,
            pickedTrumpCard = null,
            revealedPickerCard = picked,
            trumpPickerAutoPlayOnReturn = true,
            statusMessage = "Final trick! ${seatLabel(state, revealerSeat)} automatically reveals $desc."
        )
    }

    private fun buildFinalJokerDisqualificationState(
        state: CourtPieceGameState,
        leaderSeat: Int
    ): CourtPieceGameState {
        val wasReservedJoker = state.usedTrumpPicker &&
            !state.isNareshCourt &&
            !state.trumpRevealed &&
            leaderSeat == state.bidderSeatIndex &&
            state.pickedTrumpCard?.joker == true
        val bidLabel = if (state.isNareshCourt) "Naresh Court" else (state.finalBid?.label ?: "-")
        val summary = HandSummary(
            handNumber = state.handNumber,
            outcome = HandOutcome.DISQUALIFIED_FINAL_JOKER,
            isNareshCourt = state.isNareshCourt,
            bidLabel = bidLabel,
            biddingTeam = teamForSeat(state.bidderSeatIndex),
            teamATricks = state.teamATricks,
            teamBTricks = state.teamBTricks,
            normalPenaltyDeltaA = 0,
            normalPenaltyDeltaB = 0,
            courtPenaltyDeltaA = 0,
            courtPenaltyDeltaB = 0,
            message = "Final-card Joker disqualification! ${seatLabel(state, leaderSeat)} held only the Joker to lead Trick 8. No points awarded."
        )
        val nextPhase = if (state.isSingleHandMode) GamePhase.MATCH_OVER else GamePhase.HAND_FINISHED
        val dqWinningTeam = if (state.isSingleHandMode) 1 - teamForSeat(leaderSeat) else state.winningTeam
        return state.copy(
            phase = nextPhase,
            winningTeam = dqWinningTeam,
            disqualifierSeatIndex = leaderSeat,
            currentTurnSeatIndex = leaderSeat,
            trumpRevealed = if (wasReservedJoker) true else state.trumpRevealed,
            revealedThisTrickByCaller = false,
            pickedTrumpCard = if (wasReservedJoker) null else state.pickedTrumpCard,
            revealedPickerCard = null,
            trumpPickerAutoPlayOnReturn = false,
            lastHandSummary = summary,
            statusMessage = summary.message
        )
    }

    private fun advanceToNextTrickOrDisqualify(
        state: CourtPieceGameState,
        leaderSeat: Int,
        statusPrefix: String
    ): CourtPieceGameState {
        val pickerStillHiddenForTrick8 = state.usedTrumpPicker &&
            !state.isNareshCourt &&
            !state.trumpRevealed &&
            state.pickedTrumpCard != null

        // Section 10 (+ confirmed rule for Naresh Court & Trump Picker reserved Joker):
        // The Joker can NEVER be led on Trick 8 (except NC Trick 1). If every active player has
        // 1 effective card left and the Trick 8 leader has only the Joker (in hand or reserved
        // via Trump Picker), immediately apply Final-Card Joker Disqualification (0 points).
        val activeSeats = (0 until state.playerCount).filter { isSeatActiveInHand(state, it) }
        val allHaveOneEffectiveCard = activeSeats.isNotEmpty() && activeSeats.all { seat ->
            val reservedCount = if (pickerStillHiddenForTrick8 && seat == state.bidderSeatIndex) 1 else 0
            state.handForSeat(seat).size + reservedCount == 1
        }
        val leaderHand = state.handForSeat(leaderSeat)
        val leaderOnlyHandJoker = leaderHand.size == 1 && leaderHand.first().joker
        val leaderOnlyReservedJoker = pickerStillHiddenForTrick8 &&
            leaderSeat == state.bidderSeatIndex &&
            leaderHand.isEmpty() &&
            state.pickedTrumpCard?.joker == true

        if (allHaveOneEffectiveCard && (leaderOnlyHandJoker || leaderOnlyReservedJoker)) {
            return buildFinalJokerDisqualificationState(state, leaderSeat)
        }

        val nextTrickState = state.copy(
            phase = GamePhase.TRICK_PLAYING,
            currentTurnSeatIndex = leaderSeat,
            nextTrickLeaderSeatIndex = leaderSeat,
            statusMessage = "$statusPrefix ${seatLabel(state, leaderSeat)} leads Trick ${state.totalTricksPlayed + 1}."
        )
        if (shouldAutoRevealTrick8Picker(nextTrickState, leaderSeat)) {
            return triggerTrick8TrumpPickerAutoReveal(nextTrickState)
        }
        return nextTrickState
    }

    private fun checkAndApplyEarlyFailure(state: CourtPieceGameState): CourtPieceGameState? {
        // Defer early-failure termination until Trump Picker card is revealed (or Trick 8 resolves).
        if (state.usedTrumpPicker && !state.isNareshCourt && !state.trumpRevealed) {
            return null
        }
        val biddingTeam = teamForSeat(state.bidderSeatIndex)
        val biddingTricks = if (biddingTeam == 0) state.teamATricks else state.teamBTricks
        val tricksRemaining = 8 - state.totalTricksPlayed
        if (biddingTricks + tricksRemaining < state.finalBidTarget) {
            return applyScoredHandResult(
                state = state,
                succeeded = false,
                earlyFailure = true
            )
        }
        return null
    }

    private fun finalizeNormalEndOfHand(state: CourtPieceGameState): CourtPieceGameState {
        val biddingTeam = teamForSeat(state.bidderSeatIndex)
        val biddingTricks = if (biddingTeam == 0) state.teamATricks else state.teamBTricks
        val succeeded = biddingTricks >= state.finalBidTarget
        return applyScoredHandResult(
            state = state,
            succeeded = succeeded,
            earlyFailure = false
        )
    }

    private fun applyScoredHandResult(
        state: CourtPieceGameState,
        succeeded: Boolean,
        earlyFailure: Boolean
    ): CourtPieceGameState {
        val biddingTeam = teamForSeat(state.bidderSeatIndex)
        var newNormA = state.normalPenaltyA
        var newNormB = state.normalPenaltyB
        var newCourtA = state.courtPenaltyA
        var newCourtB = state.courtPenaltyB

        val bidLabel: String
        val outcome = when {
            succeeded -> HandOutcome.BID_SUCCEEDED
            earlyFailure -> HandOutcome.BID_FAILED_EARLY
            else -> HandOutcome.BID_FAILED
        }

        if (state.isNareshCourt) {
            bidLabel = "Naresh Court"
            val (nextCA, nextCB) = applyPenaltyChange(
                currentA = newCourtA,
                currentB = newCourtB,
                biddingTeam = biddingTeam,
                succeeded = succeeded,
                successAmount = 4,
                failureAmount = 8
            )
            newCourtA = nextCA
            newCourtB = nextCB
        } else if (state.finalBid == BidLevel.COURT) {
            bidLabel = "Court"
            val (nextCA, nextCB) = applyPenaltyChange(
                currentA = newCourtA,
                currentB = newCourtB,
                biddingTeam = biddingTeam,
                succeeded = succeeded,
                successAmount = 1,
                failureAmount = 2
            )
            newCourtA = nextCA
            newCourtB = nextCB
        } else {
            val bidVal = state.finalBid?.value ?: 5
            bidLabel = bidVal.toString()
            val (nextNA, nextNB) = applyPenaltyChange(
                currentA = newNormA,
                currentB = newNormB,
                biddingTeam = biddingTeam,
                succeeded = succeeded,
                successAmount = bidVal,
                failureAmount = bidVal * 2
            )
            newNormA = nextNA
            newNormB = nextNB
        }

        val teamName = if (biddingTeam == 0) "Team A" else "Team B"
        val message = when (outcome) {
            HandOutcome.BID_SUCCEEDED -> "$teamName succeeded $bidLabel (${if (biddingTeam == 0) state.teamATricks else state.teamBTricks}/8 tricks)!"
            HandOutcome.BID_FAILED_EARLY -> "Early Failure! $teamName cannot reach $bidLabel (${if (biddingTeam == 0) state.teamATricks else state.teamBTricks} won, ${8 - state.totalTricksPlayed} left)."
            HandOutcome.BID_FAILED -> "$teamName failed $bidLabel."
            else -> ""
        }

        val summary = HandSummary(
            handNumber = state.handNumber,
            outcome = outcome,
            isNareshCourt = state.isNareshCourt,
            bidLabel = bidLabel,
            biddingTeam = biddingTeam,
            teamATricks = state.teamATricks,
            teamBTricks = state.teamBTricks,
            normalPenaltyDeltaA = newNormA - state.normalPenaltyA,
            normalPenaltyDeltaB = newNormB - state.normalPenaltyB,
            courtPenaltyDeltaA = newCourtA - state.courtPenaltyA,
            courtPenaltyDeltaB = newCourtB - state.courtPenaltyB,
            message = message
        )

        val winningTeam = if (state.isSingleHandMode) {
            if (succeeded) biddingTeam else (1 - biddingTeam)
        } else {
            when {
                newNormA >= NORMAL_PENALTY_GAME_OVER_LIMIT -> 1
                newNormB >= NORMAL_PENALTY_GAME_OVER_LIMIT -> 0
                else -> null
            }
        }

        val nextPhase = if (winningTeam != null) GamePhase.MATCH_OVER else GamePhase.HAND_FINISHED
        val finalMessage = if (state.isSingleHandMode) {
            "$message Single-hand Quick Match complete!"
        } else if (winningTeam != null) {
            val loserName = if (winningTeam == 1) "Team A" else "Team B"
            val winnerName = if (winningTeam == 0) "Team A" else "Team B"
            "$message $loserName reached $NORMAL_PENALTY_GAME_OVER_LIMIT+ normal penalties — $winnerName wins the match!"
        } else {
            message
        }

        return state.copy(
            phase = nextPhase,
            normalPenaltyA = newNormA,
            normalPenaltyB = newNormB,
            courtPenaltyA = newCourtA,
            courtPenaltyB = newCourtB,
            winningTeam = winningTeam,
            lastHandSummary = summary,
            statusMessage = finalMessage
        )
    }

    /**
     * Consistent penalty-transfer counter:
     * - On Success: reduce bidding team's own penalty by [successAmount]; transfer any excess below 0 to opposing team.
     * - On Failure: transfer opposing team's existing penalty to failing team (opponent becomes 0) + add [failureAmount] to failing team.
     */
    fun applyPenaltyChange(
        currentA: Int,
        currentB: Int,
        biddingTeam: Int,
        succeeded: Boolean,
        successAmount: Int,
        failureAmount: Int
    ): Pair<Int, Int> {
        return if (biddingTeam == 0) {
            if (succeeded) {
                if (currentA >= successAmount) {
                    (currentA - successAmount) to currentB
                } else {
                    val excess = successAmount - currentA
                    0 to (currentB + excess)
                }
            } else {
                (currentA + currentB + failureAmount) to 0
            }
        } else {
            if (succeeded) {
                if (currentB >= successAmount) {
                    currentA to (currentB - successAmount)
                } else {
                    val excess = successAmount - currentB
                    (currentA + excess) to 0
                }
            } else {
                0 to (currentB + currentA + failureAmount)
            }
        }
    }

    private fun nextActiveAuctionSeat(
        fromSeat: Int,
        playerCount: Int,
        passedSeats: Set<Int>
    ): Int {
        var candidate = nextAnticlockwiseSeat(fromSeat, playerCount)
        repeat(playerCount) {
            if (candidate !in passedSeats) return candidate
            candidate = nextAnticlockwiseSeat(candidate, playerCount)
        }
        return fromSeat
    }

    private fun seatLabel(state: CourtPieceGameState, seatIndex: Int): String {
        val seat = state.seats.firstOrNull { it.seatIndex == seatIndex }
        return seat?.displayName?.takeIf { it.isNotBlank() }
            ?: seatCode(seatIndex, state.playerCount)
    }

    private fun cardDisplayName(card: PlayingCard): String =
        if (card.joker) "Joker" else "${card.rank}${card.cardSuit().symbol}"
}
