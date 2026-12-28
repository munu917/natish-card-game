package com.example.data.model

import com.example.ranking.RankTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialAndMatchmakingModelsTest {

    @Test
    fun playerCode_generationAndValidation_conformToFormat() {
        val code = MatchmakingConstants.generatePlayerCode(seedHash = 42)
        assertTrue("Expected valid NT-XXXXXX code, got $code", MatchmakingConstants.isValidPlayerCode(code))
        assertFalse(MatchmakingConstants.isValidPlayerCode("NT-000000")) // 0 excluded for clarity
        assertFalse(MatchmakingConstants.isValidPlayerCode("ABC123"))
        assertFalse(MatchmakingConstants.isValidPlayerCode("NT-AB"))
    }

    @Test
    fun deterministicFriendRequestId_preventsDuplicates() {
        val a = MatchmakingConstants.deterministicRequestId("alice", "bob")
        val b = MatchmakingConstants.deterministicRequestId("alice", "bob")
        assertEquals(a, b)
        assertEquals("alice_bob", a)
    }

    @Test
    fun matchmakingConstants_respectApprovedDefaults() {
        assertEquals(30, MatchmakingConstants.DEFAULT_BOT_FILL_WAIT_SECONDS)
        assertEquals(45, MatchmakingConstants.DEFAULT_RECONNECT_GRACE_SECONDS)
        assertEquals(2, MatchmakingConstants.maxPartySizeFor(4))
        assertEquals(3, MatchmakingConstants.maxPartySizeFor(6))
    }

    @Test
    fun botReplacementGuard_neverReplacesActiveOrRecentlyDisconnectedHumans() {
        assertTrue(MatchmakingConstants.isHumanProtectedFromBotReplacement(isConnected = true, disconnectedSecondsAgo = 120))
        assertTrue(MatchmakingConstants.isHumanProtectedFromBotReplacement(isConnected = false, disconnectedSecondsAgo = 0))
        assertTrue(MatchmakingConstants.isHumanProtectedFromBotReplacement(isConnected = false, disconnectedSecondsAgo = 44))
        assertFalse(MatchmakingConstants.isHumanProtectedFromBotReplacement(isConnected = false, disconnectedSecondsAgo = 45))
        assertFalse(MatchmakingConstants.isHumanProtectedFromBotReplacement(isConnected = false, disconnectedSecondsAgo = 90))
    }

    @Test
    fun playerRankingDoc_keeps4pAnd6pRatingsSeparate() {
        val doc = PlayerRankingDoc(
            uid = "u1",
            rp4p = 1850,
            wins4p = 20,
            losses4p = 10,
            demotionShield4p = true,
            rp6p = 320,
            wins6p = 4,
            losses6p = 3,
            demotionShield6p = false
        )
        val r4 = doc.formatRating(4)
        val r6 = doc.formatRating(6)
        assertEquals(RankTier.GOLD_V, r4.tier)
        assertEquals(30, r4.matchesPlayed)
        assertTrue(r4.demotionShieldActive)
        assertEquals(RankTier.SILVER_I, r6.tier)
        assertEquals(7, r6.matchesPlayed)
        assertFalse(r6.demotionShieldActive)
    }

    @Test
    fun roomSeat_isBotDefaultsFalseAndSerializesConditionally() {
        val human = RoomSeat(uid = "h1", displayName = "Alice", seatIndex = 0, teamIndex = 0)
        assertFalse(human.toMap().containsKey("isBot"))

        val bot = RoomSeat(uid = "b1", displayName = "AI Bot", seatIndex = 1, teamIndex = 1, isBot = true, aiDifficulty = "Balanced")
        val map = bot.toMap()
        assertEquals(true, map["isBot"])
        assertEquals("Balanced", map["aiDifficulty"])
    }
}
