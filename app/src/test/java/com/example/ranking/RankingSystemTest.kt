package com.example.ranking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RankingSystemTest {

    @Test
    fun `ranking hierarchy has exactly 27 tiers in strict order`() {
        val tiers = RankTier.entries
        assertEquals(27, tiers.size)
        assertEquals("Bronze I", tiers.first().displayName)
        assertEquals("Bronze III", tiers[2].displayName)
        assertEquals("Silver I", tiers[3].displayName)
        assertEquals("Silver IV", tiers[6].displayName)
        assertEquals("Gold I", tiers[7].displayName)
        assertEquals("Gold V", tiers[11].displayName)
        assertEquals("Platinum I", tiers[12].displayName)
        assertEquals("Platinum V", tiers[16].displayName)
        assertEquals("Diamond I", tiers[17].displayName)
        assertEquals("Diamond VI", tiers[22].displayName)
        assertEquals("Heroic", tiers[23].displayName)
        assertEquals("Elite Heroic", tiers[24].displayName)
        assertEquals("Master", tiers[25].displayName)
        assertEquals("Elite Master", tiers[26].displayName)
    }

    @Test
    fun `private room matches and short matches are unranked`() {
        val base = FormatRating(rp = 500, mmr = 1200.0)
        val privateRes = RankingCalculator.applyMatchResult(
            base,
            MatchRankInput(4, isPrivateRoom = true, 0, 300, 4, true, true, 1200.0, 1200.0, 10, 2, 0, 0, 0)
        )
        assertEquals(0, privateRes.rpDelta)
        assertEquals("Private room matches are unranked", privateRes.unrankedReason)

        val shortRes = RankingCalculator.applyMatchResult(
            base,
            MatchRankInput(4, isPrivateRoom = false, 0, 45, 1, true, false, 1200.0, 1200.0, 4, 1, 0, 0, 0)
        )
        assertEquals(0, shortRes.rpDelta)
        assertEquals("Match too short for ranked progression", shortRes.unrankedReason)
    }

    @Test
    fun `bot-filled matches cap strictly at Gold V and reduce RP gains`() {
        val nearCap = FormatRating(rp = 1885, mmr = 1400.0)
        val res = RankingCalculator.applyMatchResult(
            nearCap,
            MatchRankInput(4, false, botCount = 1, 420, 5, won = true, true, 1400.0, 1400.0, 14, 2, 0, 0, 0)
        )
        assertEquals(RankTier.BOT_MATCH_MAX_RP, res.updatedRating.rp)
        assertEquals(RankTier.GOLD_V, res.newTier)
        assertTrue(res.botCapApplied)

        val alreadyAbove = FormatRating(rp = 2200, mmr = 1550.0)
        val resAbove = RankingCalculator.applyMatchResult(
            alreadyAbove,
            MatchRankInput(4, false, botCount = 2, 420, 5, won = true, true, 1550.0, 1550.0, 14, 2, 0, 0, 0)
        )
        assertEquals(2200, resAbove.updatedRating.rp)
        assertTrue(resAbove.botCapApplied)
    }

    @Test
    fun `repeat-opponent anti-farming reduces then zeros RP`() {
        val start = FormatRating(rp = 1000, mmr = 1200.0)
        val r0 = RankingCalculator.applyMatchResult(
            start, MatchRankInput(4, false, 0, 360, 4, true, false, 1200.0, 1200.0, 8, 1, 0, 0, 0)
        )
        val r3 = RankingCalculator.applyMatchResult(
            start, MatchRankInput(4, false, 0, 360, 4, true, false, 1200.0, 1200.0, 8, 1, 0, 0, 3)
        )
        val r5 = RankingCalculator.applyMatchResult(
            start, MatchRankInput(4, false, 0, 360, 4, true, false, 1200.0, 1200.0, 8, 1, 0, 0, 5)
        )
        assertTrue(r3.rpDelta < r0.rpDelta)
        assertEquals(0, r5.rpDelta)
        assertEquals("Repeat-opponent daily limit reached", r5.unrankedReason)
    }

    @Test
    fun `one-match demotion shield protects immediately after promotion then drops on next loss`() {
        val promoted = FormatRating(rp = 302, mmr = 1100.0, demotionShieldActive = true)
        assertEquals(RankTier.SILVER_I, promoted.tier)

        val firstLoss = RankingCalculator.applyMatchResult(
            promoted, MatchRankInput(4, false, 0, 360, 4, won = false, dominantTeamResult = true, 1100.0, 1100.0, 4, 0, 2, 0, 0)
        )
        assertEquals(RankTier.SILVER_I, firstLoss.newTier)
        assertEquals(300, firstLoss.updatedRating.rp)
        assertTrue(firstLoss.demotionShieldConsumed)
        assertFalse(firstLoss.demoted)
        assertFalse(firstLoss.updatedRating.demotionShieldActive)

        val secondLoss = RankingCalculator.applyMatchResult(
            firstLoss.updatedRating,
            MatchRankInput(4, false, 0, 360, 4, won = false, dominantTeamResult = true, 1100.0, 1100.0, 4, 0, 2, 0, 0)
        )
        assertEquals(RankTier.BRONZE_III, secondLoss.newTier)
        assertTrue(secondLoss.demoted)
    }

    @Test
    fun `simulate 10000 balanced and skewed matches to verify no runaway inflation or exploits`() {
        val rng = Random(42L)
        // 1) Balanced 50/50 pool of 4P players starting in Gold II (1100 RP)
        val poolSize = 40
        val players4p = Array(poolSize) { FormatRating(rp = 1100, mmr = 1200.0) }
        var totalShieldSaves = 0
        var totalDemotions = 0
        var totalPromotions = 0

        repeat(5_000) {
            val shuffled = players4p.indices.shuffled(rng).take(4)
            val teamA = listOf(shuffled[0], shuffled[1])
            val teamB = listOf(shuffled[2], shuffled[3])
            val avgA = teamA.map { players4p[it].mmr }.average()
            val avgB = teamB.map { players4p[it].mmr }.average()
            val probA = RankingCalculator.expectedWinScore(avgA, avgB)
            val aWon = rng.nextDouble() < probA
            val dominant = rng.nextDouble() < 0.25
            val hands = 4

            for (idx in teamA + teamB) {
                val isA = idx in teamA
                val won = if (isA) aWon else !aWon
                val tricks = (8 * hands / 4) + rng.nextInt(-3, 4)
                val succBids = if (won) rng.nextInt(0, 3) else rng.nextInt(0, 2)
                val failBids = if (won) rng.nextInt(0, 2) else rng.nextInt(0, 3)
                val res = RankingCalculator.applyMatchResult(
                    players4p[idx],
                    MatchRankInput(4, false, 0, 360, hands, won, dominant, if (isA) avgA else avgB, if (isA) avgB else avgA, tricks.coerceAtLeast(0), succBids, failBids, 0, 0)
                )
                players4p[idx] = res.updatedRating
                if (res.demotionShieldConsumed) totalShieldSaves++
                if (res.demoted) totalDemotions++
                if (res.promoted) totalPromotions++
            }
        }
        val avgRp4p = players4p.map { it.rp }.average()
        val avgDrift4p = avgRp4p - 1100.0
        println("SIM 4P (5,000 matches / 20,000 player-games): avgRP=${"%.1f".format(avgRp4p)}, drift=${"%+.1f".format(avgDrift4p)}, promos=$totalPromotions, demotions=$totalDemotions, shieldSaves=$totalShieldSaves")

        // Balanced pool average RP must NOT experience runaway inflation (small drift from shield + 0 floor expected)
        assertTrue("Expected modest drift <= 160 RP over 500 matches/player, got $avgDrift4p", avgDrift4p in -120.0..160.0)

        // 2) Balanced 6P pool (3,000 matches)
        val players6p = Array(60) { FormatRating(rp = 1100, mmr = 1200.0) }
        repeat(3_000) {
            val shuffled = players6p.indices.shuffled(rng).take(6)
            val teamA = shuffled.take(3)
            val teamB = shuffled.drop(3)
            val avgA = teamA.map { players6p[it].mmr }.average()
            val avgB = teamB.map { players6p[it].mmr }.average()
            val aWon = rng.nextDouble() < RankingCalculator.expectedWinScore(avgA, avgB)
            val dominant = rng.nextDouble() < 0.25
            val hands = 4
            for (idx in teamA + teamB) {
                val isA = idx in teamA
                val won = if (isA) aWon else !aWon
                val tricks = (8 * hands / 6) + rng.nextInt(-2, 3)
                val res = RankingCalculator.applyMatchResult(
                    players6p[idx],
                    MatchRankInput(6, false, 0, 420, hands, won, dominant, if (isA) avgA else avgB, if (isA) avgB else avgA, tricks.coerceAtLeast(0), if (won) 1 else 0, if (won) 0 else 1, 0, 0)
                )
                players6p[idx] = res.updatedRating
            }
        }
        val avgRp6p = players6p.map { it.rp }.average()
        println("SIM 6P (3,000 matches / 18,000 player-games): avgRP=${"%.1f".format(avgRp6p)}, drift=${"%+.1f".format(avgRp6p - 1100.0)}")
        assertTrue("Expected balanced 6P avg RP drift <= 160, got ${avgRp6p - 1100.0}", (avgRp6p - 1100.0) in -120.0..160.0)

        // 3) Bot-farmer exploit simulation (2,000 consecutive wins vs 1 bot)
        var botFarmer = FormatRating(rp = 0, mmr = 1000.0)
        repeat(2_000) {
            botFarmer = RankingCalculator.applyMatchResult(
                botFarmer,
                MatchRankInput(4, false, botCount = 1, 300, 4, true, true, 1000.0, 1000.0, 12, 2, 0, 0, 0)
            ).updatedRating
        }
        println("SIM BOT FARMER (2,000 wins): capped at rp=${botFarmer.rp} (${botFarmer.tier.displayName})")
        assertEquals(RankTier.BOT_MATCH_MAX_RP, botFarmer.rp)
        assertEquals(RankTier.GOLD_V, botFarmer.tier)

        // 4) Win-trader repeat-opponent simulation (20 wins same day)
        var trader = FormatRating(rp = 1000, mmr = 1200.0)
        repeat(20) { matchIdx ->
            trader = RankingCalculator.applyMatchResult(
                trader,
                MatchRankInput(4, false, 0, 300, 4, true, true, 1200.0, 1200.0, 10, 2, 0, 0, matchIdx)
            ).updatedRating
        }
        val traderGain = trader.rp - 1000
        println("SIM WIN TRADER (20 repeat wins/24h): total RP gained=$traderGain (blocked after 5th)")
        assertTrue("Expected win-trader gain bounded under 120 RP/day, got $traderGain", traderGain < 120)

        // 5) Skilled human (65% win rate) climbs steadily over 200 all-human matches
        var skilled = FormatRating(rp = 0, mmr = 1000.0)
        repeat(200) {
            val won = rng.nextDouble() < 0.65
            skilled = RankingCalculator.applyMatchResult(
                skilled,
                MatchRankInput(4, false, 0, 360, 4, won, won, 1200.0, 1200.0, if (won) 10 else 6, if (won) 2 else 0, if (won) 0 else 1, 0, 0)
            ).updatedRating
        }
        println("SIM SKILLED 65% WR (200 matches): rp=${skilled.rp} (${skilled.tier.displayName})")
        assertTrue("Skilled 65% WR player should climb well beyond Silver, got ${skilled.tier.displayName}", skilled.tier.ordinal >= RankTier.GOLD_III.ordinal)
    }

    // ------------------------------------------------------------------
    // One-Hand Ranked Quick Match — Individual Bid-Performance Tests
    // ------------------------------------------------------------------

    @Test
    fun `one-hand higher successful bids earn more and higher failed bids lose more`() {
        val gold = FormatRating(rp = 1100, mmr = 1200.0)
        val win5 = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.FIVE, true, 5, 3)
        ).rpDelta
        val win6 = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.SIX, true, 6, 3)
        ).rpDelta
        val win7 = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.SEVEN, true, 7, 4)
        ).rpDelta
        val winCourt = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.COURT, true, 8, 5)
        ).rpDelta
        val winNaresh = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.NARESH_COURT, true, 8, 8)
        ).rpDelta
        assertTrue("Expected win5 < win6 < win7 < winCourt < winNaresh, got $win5, $win6, $win7, $winCourt, $winNaresh",
            win5 < win6 && win6 < win7 && win7 < winCourt && winCourt < winNaresh)

        val fail5 = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.FIVE, false, 4, 2)
        ).rpDelta
        val fail6 = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.SIX, false, 5, 2)
        ).rpDelta
        val fail7 = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.SEVEN, false, 6, 2)
        ).rpDelta
        val failCourt = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.COURT, false, 7, 2)
        ).rpDelta
        val failNaresh = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.NARESH_COURT, false, 7, 7)
        ).rpDelta
        assertTrue("Expected fail5 > fail6 > fail7 > failCourt > failNaresh (more negative), got $fail5, $fail6, $fail7, $failCourt, $failNaresh",
            fail5 > fail6 && fail6 > fail7 && fail7 > failCourt && failCourt > failNaresh)
    }

    @Test
    fun `one-hand teammates receive different RP based on individual role and tricks`() {
        val gold = FormatRating(rp = 1100, mmr = 1200.0)
        // Team A succeeds Bid 6 (6 tricks total): Bidder took 4, Partner took 2
        val bidder = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.BIDDER, OneHandBidType.SIX, true, 6, 4)
        ).rpDelta
        val partnerHigh = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.PARTNER, OneHandBidType.SIX, true, 6, 3)
        ).rpDelta
        val partnerLow = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.PARTNER, OneHandBidType.SIX, true, 6, 0)
        ).rpDelta
        assertTrue("Bidder ($bidder) must earn more than carried partner ($partnerLow)", bidder > partnerLow)
        assertTrue("Active partner ($partnerHigh) must earn more than 0-trick partner ($partnerLow)", partnerHigh > partnerLow)

        // Naresh Court observer gets 0 RP
        val observer = RankingCalculator.applyOneHandResult(
            gold, OneHandRankInput(4, false, 0, 120, SeatRole.OBSERVER, OneHandBidType.NARESH_COURT, true, 8, 0)
        ).rpDelta
        assertEquals(0, observer)
    }

    @Test
    fun `one-hand disconnect and disqualification bypass demotion shield and void innocents`() {
        val shielded = FormatRating(rp = 302, mmr = 1100.0, demotionShieldActive = true)
        val dc = RankingCalculator.applyOneHandResult(
            shielded, OneHandRankInput(4, false, 0, 60, SeatRole.PARTNER, OneHandBidType.SIX, true, 6, 0, disconnected = true)
        )
        assertTrue("Disconnect must bypass shield and demote", dc.demoted)
        assertFalse(dc.demotionShieldConsumed)
        assertEquals(-28, dc.rpDelta)

        val dqSelf = RankingCalculator.applyOneHandResult(
            shielded, OneHandRankInput(4, false, 0, 90, SeatRole.BIDDER, OneHandBidType.FIVE, false, 3, 2, outcome = "DISQUALIFIED_TRUMP_REVEAL", disqualifiedBySelf = true)
        )
        assertTrue("Disqualifier must bypass shield and demote", dqSelf.demoted)
        assertEquals(-18, dqSelf.rpDelta)

        val dqInnocent = RankingCalculator.applyOneHandResult(
            shielded, OneHandRankInput(4, false, 0, 90, SeatRole.DEFENDER, OneHandBidType.FIVE, false, 3, 2, outcome = "DISQUALIFIED_TRUMP_REVEAL", disqualifiedBySelf = false)
        )
        assertEquals(0, dqInnocent.rpDelta)
        assertFalse(dqInnocent.demoted)
    }

    @Test
    fun `simulate 8000+ one-hand ranked matches for inflation, punishment, and exploits`() {
        val rng = Random(2026L)

        fun pickBid(): OneHandBidType {
            val r = rng.nextDouble()
            return when {
                r < 0.48 -> OneHandBidType.FIVE
                r < 0.78 -> OneHandBidType.SIX
                r < 0.92 -> OneHandBidType.SEVEN
                r < 0.985 -> OneHandBidType.COURT
                else -> OneHandBidType.NARESH_COURT
            }
        }

        fun bidSuccessProb(bidType: OneHandBidType): Double = when (bidType) {
            OneHandBidType.FIVE -> 0.56
            OneHandBidType.SIX -> 0.46
            OneHandBidType.SEVEN -> 0.36
            OneHandBidType.COURT -> 0.25
            OneHandBidType.NARESH_COURT -> 0.16
        }

        fun distributeTricks(total: Int, seats: Int): IntArray {
            val out = IntArray(seats)
            repeat(total) { out[rng.nextInt(seats)]++ }
            return out
        }

        // 1) Balanced 4P pool (5,000 one-hand matches = 20,000 seat-updates) starting at Gold II (1100 RP)
        val pool4p = Array(40) { FormatRating(rp = 1100, mmr = 1200.0) }
        var promos4p = 0
        var demotions4p = 0
        var shields4p = 0
        var totalDelta4p = 0L
        var updates4p = 0L
        repeat(5_000) {
            val table = pool4p.indices.shuffled(rng).take(4)
            val bidderPos = rng.nextInt(4)
            val bidType = pickBid()
            val succeeded = rng.nextDouble() < bidSuccessProb(bidType)
            val biddingTeamTricks = if (succeeded) {
                rng.nextInt(bidType.targetTricks, 9)
            } else {
                rng.nextInt(0, bidType.targetTricks)
            }
            val defTeamTricks = 8 - biddingTeamTricks
            val biddingTeam = bidderPos % 2

            val bidSeatTricks = if (bidType == OneHandBidType.NARESH_COURT) {
                intArrayOf(biddingTeamTricks, 0)
            } else {
                distributeTricks(biddingTeamTricks, 2)
            }
            val defSeatTricks = distributeTricks(defTeamTricks, 2)
            var bPtr = 0
            var dPtr = 0

            for (pos in 0 until 4) {
                val pIdx = table[pos]
                val role = when {
                    pos == bidderPos -> SeatRole.BIDDER
                    bidType == OneHandBidType.NARESH_COURT && pos % 2 == biddingTeam -> SeatRole.OBSERVER
                    pos % 2 == biddingTeam -> SeatRole.PARTNER
                    else -> SeatRole.DEFENDER
                }
                val tricks = if (pos == bidderPos) {
                    bidSeatTricks[0]
                } else if (pos % 2 == biddingTeam) {
                    bPtr++
                    bidSeatTricks[1]
                } else {
                    defSeatTricks[dPtr++]
                }
                val res = RankingCalculator.applyOneHandResult(
                    pool4p[pIdx],
                    OneHandRankInput(
                        formatPlayerCount = 4,
                        isPrivateRoom = false,
                        botCount = 0,
                        matchDurationSeconds = 110,
                        role = role,
                        bidType = bidType,
                        contractSucceeded = succeeded,
                        biddingTeamTricks = biddingTeamTricks,
                        personalTricks = tricks,
                        midHandRaised = role == SeatRole.BIDDER && rng.nextDouble() < 0.08
                    )
                )
                pool4p[pIdx] = res.updatedRating
                totalDelta4p += res.rpDelta
                updates4p++
                if (res.promoted) promos4p++
                if (res.demoted) demotions4p++
                if (res.demotionShieldConsumed) shields4p++
            }
        }
        val avgRp4p = pool4p.map { it.rp }.average()
        val avgDrift4p = avgRp4p - 1100.0
        val avgDeltaPerGame4p = totalDelta4p.toDouble() / updates4p
        println("ONE-HAND SIM 4P (5,000 hands): avgRP=${"%.1f".format(avgRp4p)}, drift=${"%+.1f".format(avgDrift4p)}, avgDelta/seat=${"%+.2f".format(avgDeltaPerGame4p)}, promos=$promos4p, demotions=$demotions4p, shieldSaves=$shields4p")

        // 2) Balanced 6P pool (3,000 one-hand matches = 18,000 seat-updates)
        val pool6p = Array(60) { FormatRating(rp = 1100, mmr = 1200.0) }
        var totalDelta6p = 0L
        var updates6p = 0L
        repeat(3_000) {
            val table = pool6p.indices.shuffled(rng).take(6)
            val bidderPos = rng.nextInt(6)
            val bidType = pickBid()
            val succeeded = rng.nextDouble() < bidSuccessProb(bidType)
            val biddingTeamTricks = if (succeeded) rng.nextInt(bidType.targetTricks, 9) else rng.nextInt(0, bidType.targetTricks)
            val defTeamTricks = 8 - biddingTeamTricks
            val biddingTeam = bidderPos % 2

            val bidSeatTricks = if (bidType == OneHandBidType.NARESH_COURT) {
                intArrayOf(biddingTeamTricks, 0, 0)
            } else {
                distributeTricks(biddingTeamTricks, 3)
            }
            val defSeatTricks = distributeTricks(defTeamTricks, 3)
            var bPtr = 1
            var dPtr = 0

            for (pos in 0 until 6) {
                val pIdx = table[pos]
                val role = when {
                    pos == bidderPos -> SeatRole.BIDDER
                    bidType == OneHandBidType.NARESH_COURT && pos % 2 == biddingTeam -> SeatRole.OBSERVER
                    pos % 2 == biddingTeam -> SeatRole.PARTNER
                    else -> SeatRole.DEFENDER
                }
                val tricks = if (pos == bidderPos) bidSeatTricks[0]
                    else if (pos % 2 == biddingTeam) bidSeatTricks[bPtr++]
                    else defSeatTricks[dPtr++]
                val res = RankingCalculator.applyOneHandResult(
                    pool6p[pIdx],
                    OneHandRankInput(6, false, 0, 140, role, bidType, succeeded, biddingTeamTricks, tricks)
                )
                pool6p[pIdx] = res.updatedRating
                totalDelta6p += res.rpDelta
                updates6p++
            }
        }
        val avgRp6p = pool6p.map { it.rp }.average()
        println("ONE-HAND SIM 6P (3,000 hands): avgRP=${"%.1f".format(avgRp6p)}, drift=${"%+.1f".format(avgRp6p - 1100.0)}, avgDelta/seat=${"%+.2f".format(totalDelta6p.toDouble() / updates6p)}")

        // 3) Aggressive Court-spammer exploit (always bids Court with 25% real success rate)
        var courtSpammer = FormatRating(rp = 1100, mmr = 1200.0)
        repeat(200) {
            val succeeded = rng.nextDouble() < 0.25
            val teamTricks = if (succeeded) 8 else rng.nextInt(3, 8)
            courtSpammer = RankingCalculator.applyOneHandResult(
                courtSpammer,
                OneHandRankInput(4, false, 0, 110, SeatRole.BIDDER, OneHandBidType.COURT, succeeded, teamTricks, if (succeeded) 4 else 2)
            ).updatedRating
        }
        println("ONE-HAND EXPLOIT COURT SPAMMER (200 hands): endRP=${courtSpammer.rp} (${courtSpammer.tier.displayName})")
        assertTrue("Court spammer must lose RP, got ${courtSpammer.rp}", courtSpammer.rp < 600)

        // 4) Deliberate thrower (bids 7, takes 0–1 tricks)
        var thrower = FormatRating(rp = 1100, mmr = 1200.0)
        repeat(50) {
            thrower = RankingCalculator.applyOneHandResult(
                thrower,
                OneHandRankInput(4, false, 0, 80, SeatRole.BIDDER, OneHandBidType.SEVEN, false, rng.nextInt(0, 2), 0)
            ).updatedRating
        }
        println("ONE-HAND EXPLOIT DELIBERATE THROWER (50 hands): endRP=${thrower.rp} (${thrower.tier.displayName})")
        assertEquals(0, thrower.rp)

        // 5) Passive 0-trick partner leech (team wins 56% of Bid 5, partner always takes 0 tricks)
        var leech = FormatRating(rp = 1100, mmr = 1200.0)
        repeat(200) {
            val succeeded = rng.nextDouble() < 0.56
            leech = RankingCalculator.applyOneHandResult(
                leech,
                OneHandRankInput(4, false, 0, 110, SeatRole.PARTNER, OneHandBidType.FIVE, succeeded, if (succeeded) 5 else 4, 0)
            ).updatedRating
        }
        println("ONE-HAND EXPLOIT PASSIVE 0-TRICK PARTNER (200 hands): endRP=${leech.rp} (${leech.tier.displayName})")
        assertTrue("Passive 0-trick partner must NOT climb, got ${leech.rp}", leech.rp < 1100)

        // 6) Bot farmer (2,000 consecutive wins vs 1 bot)
        var botFarmer = FormatRating(rp = 0, mmr = 1000.0)
        repeat(2_000) {
            botFarmer = RankingCalculator.applyOneHandResult(
                botFarmer,
                OneHandRankInput(4, false, botCount = 1, 110, SeatRole.BIDDER, OneHandBidType.SEVEN, true, 7, 4)
            ).updatedRating
        }
        println("ONE-HAND BOT FARMER (2,000 wins): capped at rp=${botFarmer.rp} (${botFarmer.tier.displayName})")
        assertEquals(RankTier.BOT_MATCH_MAX_RP, botFarmer.rp)
        assertEquals(RankTier.GOLD_V, botFarmer.tier)

        // 7) Repeat-opponent win trader (20 Bid-7 wins/24h)
        var trader = FormatRating(rp = 1000, mmr = 1200.0)
        repeat(20) { matchIdx ->
            trader = RankingCalculator.applyOneHandResult(
                trader,
                OneHandRankInput(4, false, 0, 110, SeatRole.BIDDER, OneHandBidType.SEVEN, true, 7, 4, repeatOpponentMatchesLast24h = matchIdx)
            ).updatedRating
        }
        val traderGain = trader.rp - 1000
        println("ONE-HAND WIN TRADER (20 repeat wins/24h): total RP gained=$traderGain (blocked after 5th)")
        assertTrue("Expected repeat-opponent gain < 180 RP/day, got $traderGain", traderGain < 180)

        // 8) Skilled player (smart bidding: 68% contract success, strong 3+ tricks/hand)
        var skilled = FormatRating(rp = 0, mmr = 1000.0)
        repeat(150) {
            val bidType = if (rng.nextDouble() < 0.65) OneHandBidType.SIX else OneHandBidType.FIVE
            val succeeded = rng.nextDouble() < 0.68
            val teamTricks = if (succeeded) rng.nextInt(bidType.targetTricks, 9) else (bidType.targetTricks - 1)
            skilled = RankingCalculator.applyOneHandResult(
                skilled,
                OneHandRankInput(4, false, 0, 115, SeatRole.BIDDER, bidType, succeeded, teamTricks, if (succeeded) 3 else 2)
            ).updatedRating
        }
        println("ONE-HAND SKILLED BIDDER (150 hands, 68% SR): endRP=${skilled.rp} (${skilled.tier.displayName})")
        assertTrue("Skilled bidder should reach Gold+ in 150 one-hand games, got ${skilled.tier.displayName}", skilled.tier.ordinal >= RankTier.GOLD_I.ordinal)

        // Verify no runaway inflation or excessive global punishment in balanced pools
        assertTrue("4P balanced drift too extreme: $avgDrift4p", avgDrift4p in -350.0..350.0)
        assertTrue("6P balanced drift too extreme: ${avgRp6p - 1100.0}", (avgRp6p - 1100.0) in -350.0..350.0)
    }

    @Test
    fun `team result strictly controls RP sign across all roles, extreme tricks, tiers, and bot counts`() {
        val tiersToCheck = listOf(RankTier.BRONZE_I, RankTier.GOLD_II, RankTier.MASTER)
        val botCounts = listOf(0, 1, 2, 3)

        for (tier in tiersToCheck) {
            val rating = FormatRating(rp = tier.minRp.coerceAtLeast(200), mmr = 1200.0, demotionShieldActive = false)
            for (bots in botCounts) {
                for (bidType in OneHandBidType.entries) {
                    for (succeeded in listOf(true, false)) {
                        for (role in listOf(SeatRole.BIDDER, SeatRole.PARTNER, SeatRole.DEFENDER)) {
                            // Test extreme personal tricks (0 and 8) to guarantee individual play never flips team sign
                            for (tricks in listOf(0, 8)) {
                                val teamTricks = if (succeeded) bidType.targetTricks else (bidType.targetTricks - 1).coerceAtLeast(0)
                                val res = RankingCalculator.applyOneHandResult(
                                    rating,
                                    OneHandRankInput(
                                        formatPlayerCount = 4,
                                        isPrivateRoom = false,
                                        botCount = bots,
                                        matchDurationSeconds = 120,
                                        role = role,
                                        bidType = bidType,
                                        contractSucceeded = succeeded,
                                        biddingTeamTricks = teamTricks,
                                        personalTricks = tricks
                                    )
                                )
                                val onWinningTeam = (role == SeatRole.BIDDER || role == SeatRole.PARTNER) == succeeded
                                if (onWinningTeam) {
                                    // Unless capped above Gold V by bots, winners must ALWAYS gain positive RP
                                    if (!res.botCapApplied) {
                                        assertTrue(
                                            "Winner must gain > 0 RP ($tier, bots=$bots, $bidType, $role, succ=$succeeded, tricks=$tricks), got ${res.rpDelta}",
                                            res.rpDelta > 0
                                        )
                                    }
                                } else {
                                    assertTrue(
                                        "Loser must lose < 0 RP ($tier, bots=$bots, $bidType, $role, succ=$succeeded, tricks=$tricks), got ${res.rpDelta}",
                                        res.rpDelta < 0
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `proportional bid scaling holds for bidder, partner, and defender on both win and loss`() {
        val gold = FormatRating(rp = 1100, mmr = 1200.0)
        // Defenders win when bidding team fails -> higher failed bid grants strictly more RP to defenders
        val defWins = OneHandBidType.entries.map { bid ->
            RankingCalculator.applyOneHandResult(
                gold,
                OneHandRankInput(4, false, 0, 120, SeatRole.DEFENDER, bid, false, (bid.targetTricks - 1).coerceAtLeast(0), 2)
            ).rpDelta
        }
        assertTrue("Expected strictly increasing defender win RP across bids, got $defWins", defWins.zipWithNext().all { (a, b) -> a < b })

        // Defenders lose when bidding team succeeds -> higher succeeded bid costs defenders strictly more RP
        val defLosses = OneHandBidType.entries.map { bid ->
            RankingCalculator.applyOneHandResult(
                gold,
                OneHandRankInput(4, false, 0, 120, SeatRole.DEFENDER, bid, true, bid.targetTricks, 2)
            ).rpDelta
        }
        assertTrue("Expected strictly more negative defender loss RP across bids, got $defLosses", defLosses.zipWithNext().all { (a, b) -> a > b })

        // Partners (non-Naresh bids: 5, 6, 7, Court)
        val nonSolo = listOf(OneHandBidType.FIVE, OneHandBidType.SIX, OneHandBidType.SEVEN, OneHandBidType.COURT)
        val partWins = nonSolo.map { bid ->
            RankingCalculator.applyOneHandResult(
                gold,
                OneHandRankInput(4, false, 0, 120, SeatRole.PARTNER, bid, true, bid.targetTricks, 2)
            ).rpDelta
        }
        val partLosses = nonSolo.map { bid ->
            RankingCalculator.applyOneHandResult(
                gold,
                OneHandRankInput(4, false, 0, 120, SeatRole.PARTNER, bid, false, bid.targetTricks - 1, 2)
            ).rpDelta
        }
        assertTrue("Expected strictly increasing partner win RP across bids, got $partWins", partWins.zipWithNext().all { (a, b) -> a < b })
        assertTrue("Expected strictly more negative partner loss RP across bids, got $partLosses", partLosses.zipWithNext().all { (a, b) -> a > b })
    }
}


