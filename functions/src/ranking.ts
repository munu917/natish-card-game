export interface RankTier {
  id: string;
  label: string;
  minRp: number;
  maxRp: number | null;
}

/**
 * Exact 27-tier Natish ranking hierarchy (must stay in sync with RankingSystem.kt).
 */
export const RANK_TIERS: RankTier[] = [
  { id: "BRONZE_I", label: "Bronze I", minRp: 0, maxRp: 99 },
  { id: "BRONZE_II", label: "Bronze II", minRp: 100, maxRp: 199 },
  { id: "BRONZE_III", label: "Bronze III", minRp: 200, maxRp: 299 },
  { id: "SILVER_I", label: "Silver I", minRp: 300, maxRp: 449 },
  { id: "SILVER_II", label: "Silver II", minRp: 450, maxRp: 599 },
  { id: "SILVER_III", label: "Silver III", minRp: 600, maxRp: 749 },
  { id: "SILVER_IV", label: "Silver IV", minRp: 750, maxRp: 899 },
  { id: "GOLD_I", label: "Gold I", minRp: 900, maxRp: 1099 },
  { id: "GOLD_II", label: "Gold II", minRp: 1100, maxRp: 1299 },
  { id: "GOLD_III", label: "Gold III", minRp: 1300, maxRp: 1499 },
  { id: "GOLD_IV", label: "Gold IV", minRp: 1500, maxRp: 1699 },
  { id: "GOLD_V", label: "Gold V", minRp: 1700, maxRp: 1899 },
  { id: "PLATINUM_I", label: "Platinum I", minRp: 1900, maxRp: 2149 },
  { id: "PLATINUM_II", label: "Platinum II", minRp: 2150, maxRp: 2399 },
  { id: "PLATINUM_III", label: "Platinum III", minRp: 2400, maxRp: 2649 },
  { id: "PLATINUM_IV", label: "Platinum IV", minRp: 2650, maxRp: 2899 },
  { id: "PLATINUM_V", label: "Platinum V", minRp: 2900, maxRp: 3149 },
  { id: "DIAMOND_I", label: "Diamond I", minRp: 3150, maxRp: 3449 },
  { id: "DIAMOND_II", label: "Diamond II", minRp: 3450, maxRp: 3749 },
  { id: "DIAMOND_III", label: "Diamond III", minRp: 3750, maxRp: 4049 },
  { id: "DIAMOND_IV", label: "Diamond IV", minRp: 4050, maxRp: 4349 },
  { id: "DIAMOND_V", label: "Diamond V", minRp: 4350, maxRp: 4649 },
  { id: "DIAMOND_VI", label: "Diamond VI", minRp: 4650, maxRp: 4949 },
  { id: "HEROIC", label: "Heroic", minRp: 4950, maxRp: 5699 },
  { id: "ELITE_HEROIC", label: "Elite Heroic", minRp: 5700, maxRp: 6599 },
  { id: "MASTER", label: "Master", minRp: 6600, maxRp: 7599 },
  { id: "ELITE_MASTER", label: "Elite Master", minRp: 7600, maxRp: null },
];

export const BOT_MATCH_MAX_RP = 1899; // Gold V ceiling
export const BOT_MAX_RP_GAIN_HEAVY = 12;
export const MIN_RANKED_DURATION_SECONDS = 90;
export const MIN_RANKED_HANDS_PLAYED = 2;

export function tierForRp(rp: number): RankTier {
  const safe = Math.max(0, rp);
  for (let i = RANK_TIERS.length - 1; i >= 0; i--) {
    if (safe >= RANK_TIERS[i].minRp) return RANK_TIERS[i];
  }
  return RANK_TIERS[0];
}

export function botRewardMultiplier(botCount: number, playerCount: number): number {
  const safePlayers = playerCount === 6 ? 6 : 4;
  const ratio = Math.min(1, Math.max(0, botCount / safePlayers));
  if (ratio <= 0) return 1.0;
  if (ratio <= 0.25) return 0.75;
  if (ratio <= 0.5) return 0.5;
  return 0.25;
}

export function repeatOpponentMultiplier(matchesInLast24h: number): number {
  if (matchesInLast24h <= 2) return 1.0;
  if (matchesInLast24h <= 4) return 0.5;
  return 0.0;
}

export interface MatchRankInput {
  currentRp: number;
  demotionShieldActive: boolean;
  playerCount: number;
  isRankedPublicMatch: boolean;
  didWin: boolean;
  opponentAvgRp: number;
  teamAvgRp: number;
  botCount: number;
  teamScoreMargin: number;
  personalContribution: number; // -1..+1
  matchesVsSameOpponent24h: number;
  durationSeconds: number;
  handsPlayed: number;
}

export interface MatchRankResult {
  newRp: number;
  deltaRp: number;
  newTier: RankTier;
  promoted: boolean;
  demoted: boolean;
  shieldConsumed: boolean;
  shieldGranted: boolean;
  botCapApplied: boolean;
  antiFarmMultiplier: number;
  reason: string;
}

export function computeMatchRankResult(input: MatchRankInput): MatchRankResult {
  const oldTier = tierForRp(input.currentRp);
  if (!input.isRankedPublicMatch) {
    return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Private room matches are unranked.");
  }
  if (input.durationSeconds < MIN_RANKED_DURATION_SECONDS || input.handsPlayed < MIN_RANKED_HANDS_PLAYED) {
    return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Match too short for ranked scoring.");
  }

  const expected = 1 / (1 + Math.pow(10, (input.opponentAvgRp - input.teamAvgRp) / 800));
  const outcome = input.didWin ? 1 : 0;
  const k = 44;
  const eloDelta = k * (outcome - expected);
  const contributionDelta = Math.max(-6, Math.min(6, Math.round(input.personalContribution * 6)));
  const marginBonus = Math.max(-3, Math.min(3, Math.round(input.teamScoreMargin * (input.didWin ? 1 : -1))));

  const rawDelta = Math.round(eloDelta + contributionDelta + marginBonus);
  const botMult = botRewardMultiplier(input.botCount, input.playerCount);
  const antiFarmMult = repeatOpponentMultiplier(input.matchesVsSameOpponent24h);

  let adjustedDelta = Math.round(rawDelta * botMult * antiFarmMult);
  if (input.didWin && input.botCount >= Math.floor(input.playerCount / 2) && adjustedDelta > BOT_MAX_RP_GAIN_HEAVY) {
    adjustedDelta = BOT_MAX_RP_GAIN_HEAVY;
  }

  let botCapApplied = false;
  let candidateRp = Math.max(0, input.currentRp + adjustedDelta);
  if (input.botCount > 0 && candidateRp > BOT_MATCH_MAX_RP) {
    if (input.currentRp >= BOT_MATCH_MAX_RP && input.didWin) {
      candidateRp = input.currentRp;
    } else if (input.currentRp < BOT_MATCH_MAX_RP) {
      candidateRp = BOT_MATCH_MAX_RP;
    }
    botCapApplied = true;
  }

  const candidateTier = tierForRp(candidateRp);
  const oldIdx = RANK_TIERS.findIndex((t) => t.id === oldTier.id);
  const newIdx = RANK_TIERS.findIndex((t) => t.id === candidateTier.id);

  let shieldConsumed = false;
  let shieldGranted = false;
  let finalRp = candidateRp;
  let finalTier = candidateTier;
  let promoted = false;
  let demoted = false;

  if (newIdx > oldIdx) {
    promoted = true;
    shieldGranted = true;
  } else if (newIdx < oldIdx) {
    if (input.demotionShieldActive) {
      shieldConsumed = true;
      finalRp = oldTier.minRp;
      finalTier = oldTier;
    } else {
      demoted = true;
    }
  }

  return {
    newRp: finalRp,
    deltaRp: finalRp - input.currentRp,
    newTier: finalTier,
    promoted,
    demoted,
    shieldConsumed,
    shieldGranted,
    botCapApplied,
    antiFarmMultiplier: antiFarmMult,
    reason: botCapApplied
      ? "Bot-filled matches are capped at Gold V."
      : antiFarmMult === 0
      ? "Repeat opponent daily limit reached (0x RP)."
      : antiFarmMult < 1
      ? "Repeat opponent protection applied (0.5x RP)."
      : "Ranked match updated.",
  };
}

function noChange(rp: number, tier: RankTier, shield: boolean, reason: string): MatchRankResult {
  return {
    newRp: rp,
    deltaRp: 0,
    newTier: tier,
    promoted: false,
    demoted: false,
    shieldConsumed: false,
    shieldGranted: false,
    botCapApplied: false,
    antiFarmMultiplier: 1,
    reason,
  };
}

// ------------------------------------------------------------------
// One-Hand Ranked Quick Match — Individual Bid-Performance RP System
// ------------------------------------------------------------------

export type SeatRole = "BIDDER" | "PARTNER" | "DEFENDER" | "OBSERVER";
export type OneHandBidType = "FIVE" | "SIX" | "SEVEN" | "COURT" | "NARESH_COURT";

export const DISCONNECT_PENALTY_RP = -28;
export const DISQUALIFIER_PENALTY_RP = -18;
export const MIN_SINGLE_HAND_DURATION_SECONDS = 35;

export function parseBidType(raw: string, nareshCourt: boolean): OneHandBidType {
  if (nareshCourt) return "NARESH_COURT";
  switch (String(raw || "").toUpperCase()) {
    case "FIVE":
    case "5":
      return "FIVE";
    case "SIX":
    case "6":
      return "SIX";
    case "SEVEN":
    case "7":
      return "SEVEN";
    case "COURT":
    case "8":
      return "COURT";
    case "NARESH_COURT":
      return "NARESH_COURT";
    default:
      return "FIVE";
  }
}

export function bidTargetTricks(bidType: OneHandBidType): number {
  switch (bidType) {
    case "FIVE":
      return 5;
    case "SIX":
      return 6;
    case "SEVEN":
      return 7;
    case "COURT":
    case "NARESH_COURT":
      return 8;
  }
}

export function bidBaseRp(bidType: OneHandBidType): [number, number] {
  switch (bidType) {
    case "FIVE":
      return [18, -14];
    case "SIX":
      return [26, -22];
    case "SEVEN":
      return [36, -32];
    case "COURT":
      return [48, -44];
    case "NARESH_COURT":
      return [64, -52];
  }
}

export function tierMultipliers(tier: RankTier): [number, number] {
  if (tier.id.startsWith("BRONZE")) return [1.15, 0.70];
  if (tier.id.startsWith("SILVER")) return [1.05, 0.90];
  if (tier.id.startsWith("GOLD")) return [1.00, 1.00];
  if (tier.id.startsWith("PLATINUM")) return [0.95, 1.08];
  if (tier.id.startsWith("DIAMOND")) return [0.90, 1.15];
  if (tier.id === "HEROIC" || tier.id === "ELITE_HEROIC") return [0.85, 1.22];
  if (tier.id === "MASTER" || tier.id === "ELITE_MASTER") return [0.80, 1.28];
  return [1.00, 1.00];
}

export function botMultiplierByCount(botCount: number): number {
  if (botCount <= 0) return 1.0;
  if (botCount === 1) return 0.75;
  if (botCount === 2) return 0.5;
  return 0.25;
}

export interface OneHandRankInput {
  currentRp: number;
  demotionShieldActive: boolean;
  playerCount: number;
  isRankedPublicMatch: boolean;
  botCount: number;
  durationSeconds: number;
  role: SeatRole;
  bidType: OneHandBidType;
  contractSucceeded: boolean;
  biddingTeamTricks: number;
  personalTricks: number;
  midHandRaised?: boolean;
  outcome?: string;
  disqualifiedBySelf?: boolean;
  disconnected?: boolean;
  matchesVsSameOpponent24h?: number;
}

export function computeOneHandRankResult(input: OneHandRankInput): MatchRankResult {
  const oldTier = tierForRp(input.currentRp);
  const outcome = input.outcome || "";
  if (!input.isRankedPublicMatch) {
    return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Private room matches are unranked.");
  }
  if (
    !input.disconnected &&
    !input.disqualifiedBySelf &&
    input.durationSeconds < MIN_SINGLE_HAND_DURATION_SECONDS &&
    outcome !== "BID_FAILED_EARLY" &&
    !outcome.startsWith("DISQUALIFIED_")
  ) {
    return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Match ended too quickly for ranked scoring.");
  }

  // Disconnection: strict penalty, bypasses demotion shield
  if (input.disconnected) {
    const finalRp = Math.max(0, input.currentRp + DISCONNECT_PENALTY_RP);
    const finalTier = tierForRp(finalRp);
    const oldIdx = RANK_TIERS.findIndex((t) => t.id === oldTier.id);
    const newIdx = RANK_TIERS.findIndex((t) => t.id === finalTier.id);
    return {
      newRp: finalRp,
      deltaRp: finalRp - input.currentRp,
      newTier: finalTier,
      promoted: false,
      demoted: newIdx < oldIdx,
      shieldConsumed: false,
      shieldGranted: false,
      botCapApplied: false,
      antiFarmMultiplier: 1,
      reason: "Disconnected during ranked hand.",
    };
  }

  // Disqualification: disqualifier penalized (bypasses shield); innocent players 0 RP
  if (outcome.startsWith("DISQUALIFIED_")) {
    if (!input.disqualifiedBySelf) {
      return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Hand voided by disqualification.");
    }
    const finalRp = Math.max(0, input.currentRp + DISQUALIFIER_PENALTY_RP);
    const finalTier = tierForRp(finalRp);
    const oldIdx = RANK_TIERS.findIndex((t) => t.id === oldTier.id);
    const newIdx = RANK_TIERS.findIndex((t) => t.id === finalTier.id);
    return {
      newRp: finalRp,
      deltaRp: finalRp - input.currentRp,
      newTier: finalTier,
      promoted: false,
      demoted: newIdx < oldIdx,
      shieldConsumed: false,
      shieldGranted: false,
      botCapApplied: false,
      antiFarmMultiplier: 1,
      reason: "Disqualification penalty applied.",
    };
  }

  if (input.role === "OBSERVER") {
    return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Naresh Court observer (no cards played).");
  }

  const antiFarmMult = repeatOpponentMultiplier(input.matchesVsSameOpponent24h || 0);
  if (antiFarmMult === 0) {
    return noChange(input.currentRp, oldTier, input.demotionShieldActive, "Repeat opponent daily limit reached (0x RP).");
  }

  const safePlayers = input.playerCount === 6 ? 6 : 4;
  const expectedTricks = 8.0 / safePlayers;
  const [successBase, failBase] = bidBaseRp(input.bidType);
  const target = bidTargetTricks(input.bidType);
  const personalDeltaTricks = input.personalTricks - expectedTricks;
  const isOnWinningTeam = (input.role === "BIDDER" || input.role === "PARTNER") === input.contractSucceeded;

  let rawRoleRp = 0;
  if (input.role === "BIDDER") {
    const base = input.contractSucceeded ? successBase : failBase;
    const margin = input.contractSucceeded
      ? Math.min(6, Math.max(0, input.biddingTeamTricks - target) * 2)
      : -Math.min(8, Math.max(0, target - input.biddingTeamTricks) * 2);
    const personalPerf = Math.max(-4, Math.min(6, Math.round(personalDeltaTricks * 2.0)));
    const raiseAdj = input.midHandRaised ? (input.contractSucceeded ? 3 : -4) : 0;
    const throwPenalty =
      !input.contractSucceeded &&
      input.biddingTeamTricks <= 1 &&
      (input.bidType === "SEVEN" || input.bidType === "COURT" || input.bidType === "NARESH_COURT")
        ? -6
        : 0;
    rawRoleRp = base + margin + personalPerf + raiseAdj + throwPenalty;
  } else if (input.role === "PARTNER") {
    const base = input.contractSucceeded ? Math.round(successBase * 0.60) : Math.round(failBase * 0.60);
    const personalPerf = Math.max(-6, Math.min(8, Math.round(personalDeltaTricks * 3.0)));
    rawRoleRp = base + personalPerf;
  } else if (input.role === "DEFENDER") {
    if (!input.contractSucceeded) {
      const base = Math.max(8, Math.min(32, Math.round(Math.abs(failBase) * 0.55)));
      const personalPerf = Math.max(-4, Math.min(8, Math.round(personalDeltaTricks * 3.0)));
      rawRoleRp = base + personalPerf;
    } else {
      const base = -Math.max(8, Math.min(38, Math.round(successBase * 0.55)));
      const personalPerf = Math.max(-3, Math.min(6, Math.round(personalDeltaTricks * 2.5)));
      rawRoleRp = base + personalPerf;
    }
  }

  // Individual performance must NEVER override the team result.
  const baseRoleRp = isOnWinningTeam ? Math.max(1, rawRoleRp) : Math.min(-1, rawRoleRp);

  const [gainMult, lossMult] = tierMultipliers(oldTier);
  const tierAdjusted = isOnWinningTeam ? baseRoleRp * gainMult : baseRoleRp * lossMult;
  const botMult = botMultiplierByCount(input.botCount);
  let rawRpDelta = Math.round(tierAdjusted * botMult * antiFarmMult);
  rawRpDelta = isOnWinningTeam ? Math.max(1, rawRpDelta) : Math.min(-1, rawRpDelta);

  if (isOnWinningTeam && input.botCount >= 3 && rawRpDelta > BOT_MAX_RP_GAIN_HEAVY) {
    rawRpDelta = BOT_MAX_RP_GAIN_HEAVY;
  }

  let candidateRp = Math.max(0, input.currentRp + rawRpDelta);
  let botCapApplied = false;
  if (input.botCount > 0 && rawRpDelta > 0 && candidateRp > BOT_MATCH_MAX_RP) {
    if (input.currentRp <= BOT_MATCH_MAX_RP) {
      candidateRp = BOT_MATCH_MAX_RP;
    } else {
      candidateRp = input.currentRp;
    }
    botCapApplied = true;
  }

  const oldIdx = RANK_TIERS.findIndex((t) => t.id === oldTier.id);
  let shieldConsumed = false;
  let shieldGranted = false;
  let finalRp = candidateRp;
  if (candidateRp < oldTier.minRp && oldTier.id !== "BRONZE_I" && input.demotionShieldActive) {
    finalRp = oldTier.minRp;
    shieldConsumed = true;
  }

  const finalTier = tierForRp(finalRp);
  const newIdx = RANK_TIERS.findIndex((t) => t.id === finalTier.id);
  const promoted = newIdx > oldIdx;
  const demoted = newIdx < oldIdx;
  if (promoted) {
    shieldGranted = true;
  }

  return {
    newRp: finalRp,
    deltaRp: finalRp - input.currentRp,
    newTier: finalTier,
    promoted,
    demoted,
    shieldConsumed,
    shieldGranted,
    botCapApplied,
    antiFarmMultiplier: antiFarmMult,
    reason: botCapApplied
      ? "Bot-filled matches are capped at Gold V."
      : antiFarmMult < 1
      ? "Repeat opponent protection applied (0.5x RP)."
      : "One-hand ranked match updated.",
  };
}

