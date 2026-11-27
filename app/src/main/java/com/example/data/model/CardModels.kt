package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CardSuit(val symbol: String, val label: String, val isRed: Boolean) {
    SPADES("\u2660", "Spades", false),
    HEARTS("\u2665", "Hearts", true),
    DIAMONDS("\u2666", "Diamonds", true),
    CLUBS("\u2663", "Clubs", false),
    NONE("", "None", false);

    companion object {
        fun fromRaw(raw: String?): CardSuit =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class PlayingCard(
    val id: String = "",
    val suit: String = CardSuit.SPADES.name,
    val rank: String = "A",
    val joker: Boolean = false
) {
    fun cardSuit(): CardSuit = CardSuit.fromRaw(suit)

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "suit" to suit,
        "rank" to rank,
        "joker" to joker
    )
}

@Keep
@IgnoreExtraProperties
data class TrickCard(
    val seatIndex: Int = 0,
    val playerUid: String = "",
    val playerName: String = "",
    val card: PlayingCard = PlayingCard()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "seatIndex" to seatIndex,
        "playerUid" to playerUid,
        "playerName" to playerName,
        "card" to card.toMap()
    )
}
