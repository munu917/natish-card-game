package com.example.data.model

object SampleTableData {

    fun samplePlayers(playerCount: Int, localUid: String = "local_sample_user"): List<RoomSeat> {
        val names = listOf(
            "You" to 0,
            "Zoya" to 3,
            "Kabir" to 1,
            "Meera" to 5,
            "Rohan" to 4,
            "Nisha" to 7
        )
        return (0 until playerCount).map { idx ->
            val (name, avatar) = names[idx]
            RoomSeat(
                uid = if (idx == 0) localUid else "sample_bot_$idx",
                displayName = name,
                avatarIndex = avatar,
                seatIndex = idx,
                teamIndex = idx % 2,
                ready = true,
                handCount = if (idx == 0) sampleHand().size else 9
            )
        }
    }

    fun sampleHand(): List<PlayingCard> = listOf(
        PlayingCard("SA", CardSuit.SPADES.name, "A", false),
        PlayingCard("SK", CardSuit.SPADES.name, "K", false),
        PlayingCard("S10", CardSuit.SPADES.name, "10", false),
        PlayingCard("HQ", CardSuit.HEARTS.name, "Q", false),
        PlayingCard("H9", CardSuit.HEARTS.name, "9", false),
        PlayingCard("H5", CardSuit.HEARTS.name, "5", false),
        PlayingCard("DJ", CardSuit.DIAMONDS.name, "J", false),
        PlayingCard("D8", CardSuit.DIAMONDS.name, "8", false),
        PlayingCard("C7", CardSuit.CLUBS.name, "7", false),
        PlayingCard("C4", CardSuit.CLUBS.name, "4", false),
        PlayingCard("JKR1", CardSuit.NONE.name, "JOKER", true)
    )

    fun sampleCenterTrick(playerCount: Int): List<TrickCard> {
        val seats = samplePlayers(playerCount)
        return if (playerCount == 6) {
            listOf(
                TrickCard(
                    seatIndex = 1,
                    playerUid = seats[1].uid,
                    playerName = seats[1].displayName,
                    card = PlayingCard("HK", CardSuit.HEARTS.name, "K", false)
                ),
                TrickCard(
                    seatIndex = 2,
                    playerUid = seats[2].uid,
                    playerName = seats[2].displayName,
                    card = PlayingCard("H10", CardSuit.HEARTS.name, "10", false)
                ),
                TrickCard(
                    seatIndex = 3,
                    playerUid = seats[3].uid,
                    playerName = seats[3].displayName,
                    card = PlayingCard("HA", CardSuit.HEARTS.name, "A", false)
                )
            )
        } else {
            listOf(
                TrickCard(
                    seatIndex = 1,
                    playerUid = seats[1].uid,
                    playerName = seats[1].displayName,
                    card = PlayingCard("DK", CardSuit.DIAMONDS.name, "K", false)
                ),
                TrickCard(
                    seatIndex = 2,
                    playerUid = seats[2].uid,
                    playerName = seats[2].displayName,
                    card = PlayingCard("D10", CardSuit.DIAMONDS.name, "10", false)
                )
            )
        }
    }

    fun sampleRoom(
        playerCount: Int,
        localUid: String = "local_sample_user",
        turnSeatIndex: Int = 0,
        trumpRevealed: Boolean = true,
        trick: List<TrickCard> = sampleCenterTrick(playerCount)
    ): GameRoom {
        val seats = samplePlayers(playerCount, localUid)
        return GameRoom(
            id = "sample_showcase_$playerCount",
            roomCode = if (playerCount == 6) "SHW606" else "SHW404",
            roomName = "Royal Emerald Table",
            hostUid = localUid,
            playerCount = playerCount,
            status = "PLAYING",
            phase = "TABLE_PREVIEW",
            direction = "ANTICLOCKWISE",
            rulebookStatus = "PENDING_USER_RULEBOOK",
            memberUids = seats.map { it.uid },
            seats = seats,
            connectionStates = seats.associate { it.uid to "ONLINE" },
            dealerSeatIndex = 0,
            currentTurnSeatIndex = turnSeatIndex,
            trumpSuit = CardSuit.SPADES.name,
            trumpRevealed = trumpRevealed,
            teamAScore = 42,
            teamBScore = 35,
            teamATricks = 4,
            teamBTricks = 3,
            currentTrick = trick
        )
    }
}
