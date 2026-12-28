package com.example.ranking

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Exact 27-tier Natish Card Game ranking hierarchy.
 * Ordered strictly from lowest (Bronze I) to highest (Elite Master).
 */
enum class RankTier(
    val displayName: String,
    val groupName: String,
    val minRp: Int,
    val nextTierMinRp: Int?,
    val kFactor: Double
) {
    BRONZE_I("Bronze I", "Bronze", 0, 100, 40.0),
    BRONZE_II("Bronze II", "Bronze", 100, 200, 40.0),
    BRONZE_III("Bronze III", "Bronze", 200, 300, 40.0),

    SILVER_I("Silver I", "Silver", 300, 450, 38.0),
    SILVER_II("Silver II", "Silver", 450, 600, 38.0),
    SILVER_III("Silver III", "Silver", 600, 750, 36.0),
    SILVER_IV("Silver IV", "Silver", 750, 900, 36.0),

    GOLD_I("Gold I", "Gold", 900, 1100, 32.0),
    GOLD_II("Gold II", "Gold", 1100, 1300, 32.0),
    GOLD_III("Gold III", "Gold", 1300, 1500, 32.0),
    GOLD_IV("Gold IV", "Gold", 1500, 1700, 30.0),
    GOLD_V("Gold V", "Gold", 1700, 1900, 30.0),

    PLATINUM_I("Platinum I", "Platinum", 1900, 2150, 28.0),
    PLATINUM_II("Platinum II", "Platinum", 2150, 2400, 28.0),
    PLATINUM_III("Platinum III", "Platinum", 2400, 2650, 28.0),
    PLATINUM_IV("Platinum IV", "Platinum", 2650, 2900, 26.0),
    PLATINUM_V("Platinum V", "Platinum", 2900, 3150, 26.0),

    DIAMOND_I("Diamond I", "Diamond", 3150, 3450, 24.0),
    DIAMOND_II("Diamond II", "Diamond", 3450, 3750, 24.0),
    DIAMOND_III("Diamond III", "Diamond", 3750, 4050, 24.0),
    DIAMOND_IV("Diamond IV", "Diamond", 4050, 4350, 22.0),
    DIAMOND_V("Diamond V", "Diamond", 4350, 4650, 22.0),
    DIAMOND_VI("Diamond VI", "Diamond", 4650, 4950, 22.0),

    HEROIC("Heroic", "Heroic", 4950, 5700, 20.0),
    ELITE_HEROIC("Elite Heroic", "Elite Heroic", 5700, 6600, 18.0),
    MASTER("Master", "Master", 6600, 7600, 16.0),
    ELITE_MASTER("Elite Master", "Elite Master", 7600, null, 14.0);

    companion object {
        const val BOT_MATCH_MAX_RP = 1899 // Strictly caps bot-filled progression at Gold V

        fun fromRp(rp: Int): RankTier {
            val clamped = rp.coerceAtLeast(0)
            return entries.lastOrNull { clamped >= it.minRp } ?: BRONZE_I
        }

        fun progressFraction(rp: Int): Float {
            val tier = fromRp(rp)
            val nextMin = tier.nextTierMinRp ?: return 1f
            val span = (nextMin - tier.minRp).coerceAtLeast(1)
            return ((rp.coerceAtLeast(tier.minRp) - tier.minRp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

        fun rpToNextTier(rp: Int): Int? {
            val tier = fromRp(rp)
            val nextMin = tier.nextTierMinRp ?: return null
            return (nextMin - rp).coerceAtLeast(0)
        }
    }
}

data class FormatRating(
    val rp: Int = 0,
    val mmr: Double = 1000.0,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val demotionShieldActive: Boolean = false,
    val bestTierOrdinal: Int = 0
) {
    val tier: RankTier get() = RankTier.fromRp(rp)
    val winRate: Double get() = if (matchesPlayed > 0) wins.toDouble() / matchesPlayed else 0.0
}

data class MatchRankInput(
    val formatPlayerCount: Int, // 4 or 6
    val isPrivateRoom: Boolean,
    val botCount: Int,
    val matchDurationSeconds: Long,
    val handsPlayed: Int,
    val won: Boolean,
    val dominantTeamResult: Boolean, // Won convincingly or lost by wide margin
    val teamAvgMmr: Double,
    val opponentAvgMmr: Double,
    val tricksWonByPlayer: Int,
    val successfulBidsByPlayer: Int,
    val failedBidsByPlayer: Int,
    val disqualificationsByPlayer: Int,
    val repeatOpponentMatchesLast24h: Int
)

data class MatchRankResult(
    val updatedRating: FormatRating,
    val rpDelta: Int,
    val mmrDelta: Double,
    val previousTier: RankTier,
    val newTier: RankTier,
    val promoted: Boolean,
    val demoted: Boolean,
    val demotionShieldConsumed: Boolean,
    val botCapApplied: Boolean,
    val unrankedReason: String? = null
)

object RankingCalculator {

    const val MIN_RANKED_DURATION_SECONDS = 90L
    const val MIN_RANKED_HANDS = 2
    const val BOT_MAX_RP_GAIN_HEAVY = 12
    const val MAX_CONTRIBUTION_BONUS = 6.0
    const val MIN_CONTRIBUTION_PENALTY = -6.0

    fun botMultiplier(botCount: Int): Double = when {
        botCount <= 0 -> 1.00
        botCount == 1 -> 0.75
        botCount == 2 -> 0.50
        else -> 0.25
    }

    fun antiFarmMultiplier(repeatMatches24h: Int): Double = when {
        repeatMatches24h >= 5 -> 0.0
        repeatMatches24h >= 3 -> 0.5
        else -> 1.0
    }

    fun expectedWinScore(teamAvgMmr: Double, opponentAvgMmr: Double): Double =
        1.0 / (1.0 + 10.0.pow((opponentAvgMmr - teamAvgMmr) / 400.0))

    fun applyMatchResult(current: FormatRating, input: MatchRankInput): MatchRankResult {
        val prevTier = current.tier
        if (input.isPrivateRoom) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Private room matches are unranked")
        }
        if (input.matchDurationSeconds < MIN_RANKED_DURATION_SECONDS || input.handsPlayed < MIN_RANKED_HANDS) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Match too short for ranked progression")
        }
        val antiFarmMult = antiFarmMultiplier(input.repeatOpponentMatchesLast24h)
        if (antiFarmMult == 0.0) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Repeat-opponent daily limit reached")
        }

        val expected = expectedWinScore(input.teamAvgMmr, input.opponentAvgMmr)
        val resultScore = if (input.won) 1.0 else 0.0
        val k = prevTier.kFactor

        // Zero-sum Elo base
        val baseDelta = k * (resultScore - expected)

        // Mean-balanced contribution adjustment (zero-centered around expected tricks & bid delta)
        val playerCount = if (input.formatPlayerCount == 6) 6 else 4
        val hands = input.handsPlayed.coerceAtLeast(1)
        val expectedTricksPerHand = 8.0 / playerCount.toDouble()
        val actualTricksPerHand = input.tricksWonByPlayer.toDouble() / hands
        val trickComponent = ((actualTricksPerHand / expectedTricksPerHand) - 1.0) * 6.0
        val bidComponent = (input.successfulBidsByPlayer - input.failedBidsByPlayer) * 1.5
        val dqPenalty = input.disqualificationsByPlayer * 6.0
        val contribution = (trickComponent + bidComponent - dqPenalty)
            .coerceIn(MIN_CONTRIBUTION_PENALTY, MAX_CONTRIBUTION_BONUS)

        // Symmetric team margin adjustment to prevent systemic RP inflation
        val marginBonus = when {
            input.dominantTeamResult && input.won -> 3.0
            input.dominantTeamResult && !input.won -> -3.0
            else -> 0.0
        }

        val botMult = botMultiplier(input.botCount)
        var rawRpDelta = ((baseDelta + contribution + marginBonus) * botMult * antiFarmMult).roundToInt()

        // Heavy bot-filled matches cap per-match RP gain
        if (input.botCount >= 3 && rawRpDelta > BOT_MAX_RP_GAIN_HEAVY) {
            rawRpDelta = BOT_MAX_RP_GAIN_HEAVY
        }

        // Compute candidate RP & enforce Gold V cap when bots participated
        var candidateRp = (current.rp + rawRpDelta).coerceAtLeast(0)
        var botCapApplied = false
        if (input.botCount > 0 && rawRpDelta > 0 && candidateRp > RankTier.BOT_MATCH_MAX_RP) {
            if (current.rp <= RankTier.BOT_MATCH_MAX_RP) {
                candidateRp = RankTier.BOT_MATCH_MAX_RP
                botCapApplied = true
            } else {
                // Already above Gold V (from all-human matches): bot matches cannot boost RP further
                candidateRp = current.rp
                botCapApplied = true
            }
        }

        // One-match demotion shield immediately after promotion
        var nextShield = current.demotionShieldActive
        var shieldConsumed = false
        if (candidateRp < prevTier.minRp && prevTier != RankTier.BRONZE_I && current.demotionShieldActive) {
            candidateRp = prevTier.minRp
            nextShield = false
            shieldConsumed = true
        }

        val newTier = RankTier.fromRp(candidateRp)
        val promoted = newTier.ordinal > prevTier.ordinal
        val demoted = newTier.ordinal < prevTier.ordinal

        if (promoted) {
            // Grant one-match shield upon promotion to a higher tier
            nextShield = true
        } else if (rawRpDelta > 0 && candidateRp >= prevTier.minRp + 25) {
            // Retain shield while climbing comfortably in newly promoted tier
        } else if (demoted) {
            nextShield = false
        }

        val mmrK = if (input.botCount > 0) 20.0 * botMult * antiFarmMult else 24.0 * antiFarmMult
        val mmrDelta = mmrK * (resultScore - expected)
        val nextMmr = (current.mmr + mmrDelta).coerceIn(400.0, 3200.0)
        val appliedRpDelta = candidateRp - current.rp

        val updated = FormatRating(
            rp = candidateRp,
            mmr = nextMmr,
            matchesPlayed = current.matchesPlayed + 1,
            wins = current.wins + if (input.won) 1 else 0,
            losses = current.losses + if (input.won) 0 else 1,
            demotionShieldActive = nextShield,
            bestTierOrdinal = maxOf(current.bestTierOrdinal, newTier.ordinal)
        )

        return MatchRankResult(
            updatedRating = updated,
            rpDelta = appliedRpDelta,
            mmrDelta = mmrDelta,
            previousTier = prevTier,
            newTier = newTier,
            promoted = promoted,
            demoted = demoted,
            demotionShieldConsumed = shieldConsumed,
            botCapApplied = botCapApplied
        )
    }

    // ------------------------------------------------------------------
    // One-Hand Ranked Quick Match — Individual Bid-Performance RP System
    // ------------------------------------------------------------------

    const val DISCONNECT_PENALTY_RP = -28
    const val DISQUALIFIER_PENALTY_RP = -18
    const val MIN_SINGLE_HAND_DURATION_SECONDS = 35L

    /**
     * Rank-tier inflation control multipliers: (gainMult, lossMult).
     * Gently boosts early onboarding tiers and tightens gains / sharpens losses at elite tiers.
     */
    fun tierMultipliers(tier: RankTier): Pair<Double, Double> = when (tier.groupName) {
        "Bronze" -> 1.15 to 0.70
        "Silver" -> 1.05 to 0.90
        "Gold" -> 1.00 to 1.00
        "Platinum" -> 0.95 to 1.08
        "Diamond" -> 0.90 to 1.15
        "Heroic", "Elite Heroic" -> 0.85 to 1.22
        "Master", "Elite Master" -> 0.80 to 1.28
        else -> 1.00 to 1.00
    }

    /**
     * Bid difficulty base rewards & penalties: (successRp, failRp).
     * Higher successful bids strictly earn more; higher failed bids strictly lose more.
     */
    fun bidBaseRp(bidType: OneHandBidType): Pair<Int, Int> = when (bidType) {
        OneHandBidType.FIVE -> 18 to -14
        OneHandBidType.SIX -> 26 to -22
        OneHandBidType.SEVEN -> 36 to -32
        OneHandBidType.COURT -> 48 to -44
        OneHandBidType.NARESH_COURT -> 64 to -52
    }

    fun applyOneHandResult(current: FormatRating, input: OneHandRankInput): MatchRankResult {
        val prevTier = current.tier
        if (input.isPrivateRoom) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Private room matches are unranked")
        }
        if (!input.disconnected && !input.disqualifiedBySelf &&
            input.matchDurationSeconds < MIN_SINGLE_HAND_DURATION_SECONDS &&
            input.outcome != "BID_FAILED_EARLY" &&
            !input.outcome.startsWith("DISQUALIFIED_")
        ) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Match ended too quickly for ranked scoring")
        }

        // Disconnection: strict penalty, bypasses demotion shield (prevents rage-quit dodging)
        if (input.disconnected) {
            val candidateRp = (current.rp + DISCONNECT_PENALTY_RP).coerceAtLeast(0)
            val newTier = RankTier.fromRp(candidateRp)
            val demoted = newTier.ordinal < prevTier.ordinal
            val updated = FormatRating(
                rp = candidateRp,
                mmr = (current.mmr - 18.0).coerceIn(400.0, 3200.0),
                matchesPlayed = current.matchesPlayed + 1,
                wins = current.wins,
                losses = current.losses + 1,
                demotionShieldActive = if (demoted) false else current.demotionShieldActive,
                bestTierOrdinal = maxOf(current.bestTierOrdinal, newTier.ordinal)
            )
            return MatchRankResult(updated, candidateRp - current.rp, -18.0, prevTier, newTier, false, demoted, false, false, "Disconnected during ranked hand")
        }

        // Disqualification: disqualifier pays strict penalty bypassing shield; innocent players get 0 RP
        if (input.outcome.startsWith("DISQUALIFIED_")) {
            if (!input.disqualifiedBySelf) {
                return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Hand voided by disqualification")
            }
            val candidateRp = (current.rp + DISQUALIFIER_PENALTY_RP).coerceAtLeast(0)
            val newTier = RankTier.fromRp(candidateRp)
            val demoted = newTier.ordinal < prevTier.ordinal
            val updated = FormatRating(
                rp = candidateRp,
                mmr = (current.mmr - 12.0).coerceIn(400.0, 3200.0),
                matchesPlayed = current.matchesPlayed + 1,
                wins = current.wins,
                losses = current.losses + 1,
                demotionShieldActive = if (demoted) false else current.demotionShieldActive,
                bestTierOrdinal = maxOf(current.bestTierOrdinal, newTier.ordinal)
            )
            return MatchRankResult(updated, candidateRp - current.rp, -12.0, prevTier, newTier, false, demoted, false, false, "Disqualification penalty applied")
        }

        // Naresh Court teammates play 0 cards and are unaffected
        if (input.role == SeatRole.OBSERVER) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Naresh Court observer (no cards played)")
        }

        val antiFarmMult = antiFarmMultiplier(input.repeatOpponentMatchesLast24h)
        if (antiFarmMult == 0.0) {
            return MatchRankResult(current, 0, 0.0, prevTier, prevTier, false, false, false, false, "Repeat-opponent daily limit reached")
        }

        val playerCount = if (input.formatPlayerCount == 6) 6 else 4
        val expectedTricks = 8.0 / playerCount.toDouble()
        val (successBase, failBase) = bidBaseRp(input.bidType)
        val bidSucceeded = input.contractSucceeded
        val isOnWinningTeam = (input.role == SeatRole.BIDDER || input.role == SeatRole.PARTNER) == bidSucceeded
        val target = input.bidType.targetTricks
        val personalDeltaTricks = input.personalTricks - expectedTricks

        val rawRoleRp = when (input.role) {
            SeatRole.BIDDER -> {
                val base = if (bidSucceeded) successBase else failBase
                val margin = if (bidSucceeded) {
                    minOf(6, (input.biddingTeamTricks - target).coerceAtLeast(0) * 2)
                } else {
                    -minOf(8, (target - input.biddingTeamTricks).coerceAtLeast(0) * 2)
                }
                val personalPerf = (personalDeltaTricks * 2.0).roundToInt().coerceIn(-4, 6)
                val raiseAdj = if (input.midHandRaised) {
                    if (bidSucceeded) 3 else -4
                } else {
                    0
                }
                val throwPenalty = if (!bidSucceeded && input.biddingTeamTricks <= 1 &&
                    (input.bidType == OneHandBidType.SEVEN || input.bidType == OneHandBidType.COURT || input.bidType == OneHandBidType.NARESH_COURT)
                ) {
                    -6
                } else {
                    0
                }
                base + margin + personalPerf + raiseAdj + throwPenalty
            }

            SeatRole.PARTNER -> {
                val base = if (bidSucceeded) {
                    (successBase * 0.60).roundToInt()
                } else {
                    (failBase * 0.60).roundToInt()
                }
                val personalPerf = (personalDeltaTricks * 3.0).roundToInt().coerceIn(-6, 8)
                base + personalPerf
            }

            SeatRole.DEFENDER -> {
                if (!bidSucceeded) {
                    val base = (kotlin.math.abs(failBase) * 0.55).roundToInt().coerceIn(8, 32)
                    val personalPerf = (personalDeltaTricks * 3.0).roundToInt().coerceIn(-4, 8)
                    base + personalPerf
                } else {
                    val base = -(successBase * 0.55).roundToInt().coerceIn(8, 38)
                    val personalPerf = (personalDeltaTricks * 2.5).roundToInt().coerceIn(-3, 6)
                    base + personalPerf
                }
            }

            SeatRole.OBSERVER -> 0
        }

        // Individual performance must NEVER override the team result.
        val baseRoleRp = if (isOnWinningTeam) rawRoleRp.coerceAtLeast(1) else rawRoleRp.coerceAtMost(-1)

        // Apply rank-tier inflation control
        val (gainMult, lossMult) = tierMultipliers(prevTier)
        val tierAdjusted = if (isOnWinningTeam) baseRoleRp * gainMult else baseRoleRp * lossMult

        val botMult = botMultiplier(input.botCount)
        var rawRpDelta = (tierAdjusted * botMult * antiFarmMult).roundToInt()
        rawRpDelta = if (isOnWinningTeam) rawRpDelta.coerceAtLeast(1) else rawRpDelta.coerceAtMost(-1)

        // Heavy bot-filled matches cap per-match RP gain
        if (isOnWinningTeam && input.botCount >= 3 && rawRpDelta > BOT_MAX_RP_GAIN_HEAVY) {
            rawRpDelta = BOT_MAX_RP_GAIN_HEAVY
        }

        // Enforce Gold V ceiling when bots participated
        var candidateRp = (current.rp + rawRpDelta).coerceAtLeast(0)
        var botCapApplied = false
        if (input.botCount > 0 && rawRpDelta > 0 && candidateRp > RankTier.BOT_MATCH_MAX_RP) {
            if (current.rp <= RankTier.BOT_MATCH_MAX_RP) {
                candidateRp = RankTier.BOT_MATCH_MAX_RP
            } else {
                candidateRp = current.rp
            }
            botCapApplied = true
        }

        // One-match demotion shield after promotion
        var nextShield = current.demotionShieldActive
        var shieldConsumed = false
        if (candidateRp < prevTier.minRp && prevTier != RankTier.BRONZE_I && current.demotionShieldActive) {
            candidateRp = prevTier.minRp
            nextShield = false
            shieldConsumed = true
        }

        val newTier = RankTier.fromRp(candidateRp)
        val promoted = newTier.ordinal > prevTier.ordinal
        val demoted = newTier.ordinal < prevTier.ordinal
        if (promoted) {
            nextShield = true
        } else if (demoted) {
            nextShield = false
        }

        val didWinSeat = isOnWinningTeam
        val mmrDelta = (rawRpDelta * 0.5).coerceIn(-25.0, 25.0)
        val nextMmr = (current.mmr + mmrDelta).coerceIn(400.0, 3200.0)
        val appliedRpDelta = candidateRp - current.rp

        val updated = FormatRating(
            rp = candidateRp,
            mmr = nextMmr,
            matchesPlayed = current.matchesPlayed + 1,
            wins = current.wins + if (didWinSeat) 1 else 0,
            losses = current.losses + if (didWinSeat) 0 else 1,
            demotionShieldActive = nextShield,
            bestTierOrdinal = maxOf(current.bestTierOrdinal, newTier.ordinal)
        )

        val reason = when {
            botCapApplied -> "Bot-filled matches are capped at Gold V."
            antiFarmMult < 1.0 -> "Repeat-opponent protection applied (0.5x RP)."
            else -> null
        }

        return MatchRankResult(
            updatedRating = updated,
            rpDelta = appliedRpDelta,
            mmrDelta = mmrDelta,
            previousTier = prevTier,
            newTier = newTier,
            promoted = promoted,
            demoted = demoted,
            demotionShieldConsumed = shieldConsumed,
            botCapApplied = botCapApplied,
            unrankedReason = reason
        )
    }
}

enum class SeatRole {
    BIDDER,
    PARTNER,
    DEFENDER,
    OBSERVER
}

enum class OneHandBidType(val targetTricks: Int, val label: String) {
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    COURT(8, "Court"),
    NARESH_COURT(8, "Naresh Court");

    companion object {
        fun fromRaw(raw: String, nareshCourt: Boolean): OneHandBidType {
            if (nareshCourt) return NARESH_COURT
            return when (raw.uppercase()) {
                "FIVE", "5" -> FIVE
                "SIX", "6" -> SIX
                "SEVEN", "7" -> SEVEN
                "COURT", "8" -> COURT
                "NARESH_COURT" -> NARESH_COURT
                else -> FIVE
            }
        }
    }
}

data class OneHandRankInput(
    val formatPlayerCount: Int,
    val isPrivateRoom: Boolean,
    val botCount: Int,
    val matchDurationSeconds: Long,
    val role: SeatRole,
    val bidType: OneHandBidType,
    val contractSucceeded: Boolean,
    val biddingTeamTricks: Int,
    val personalTricks: Int,
    val midHandRaised: Boolean = false,
    val outcome: String = "",
    val disqualifiedBySelf: Boolean = false,
    val disconnected: Boolean = false,
    val repeatOpponentMatchesLast24h: Int = 0
)

