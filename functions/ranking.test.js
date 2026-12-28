const test = require("node:test");
const assert = require("node:assert/strict");

// Pure JS parity checks matching functions/src/ranking.ts & RankingSystem.kt
const BOT_MATCH_MAX_RP = 1899;

const TIERS = [
  ["BRONZE_I", 0], ["BRONZE_II", 100], ["BRONZE_III", 200],
  ["SILVER_I", 300], ["SILVER_II", 450], ["SILVER_III", 600], ["SILVER_IV", 750],
  ["GOLD_I", 900], ["GOLD_II", 1100], ["GOLD_III", 1300], ["GOLD_IV", 1500], ["GOLD_V", 1700],
  ["PLATINUM_I", 1900], ["PLATINUM_II", 2150], ["PLATINUM_III", 2400], ["PLATINUM_IV", 2650], ["PLATINUM_V", 2900],
  ["DIAMOND_I", 3150], ["DIAMOND_II", 3450], ["DIAMOND_III", 3750], ["DIAMOND_IV", 4050], ["DIAMOND_V", 4350], ["DIAMOND_VI", 4650],
  ["HEROIC", 4950], ["ELITE_HEROIC", 5700], ["MASTER", 6600], ["ELITE_MASTER", 7600],
];

function tierForRp(rp) {
  const safe = Math.max(0, rp);
  for (let i = TIERS.length - 1; i >= 0; i--) {
    if (safe >= TIERS[i][1]) return TIERS[i][0];
  }
  return "BRONZE_I";
}

function antiFarmMult(matches24h) {
  if (matches24h <= 2) return 1.0;
  if (matches24h <= 4) return 0.5;
  return 0.0;
}

test("27-tier ranking hierarchy parity", () => {
  assert.equal(TIERS.length, 27);
  assert.equal(tierForRp(0), "BRONZE_I");
  assert.equal(tierForRp(BOT_MATCH_MAX_RP), "GOLD_V");
  assert.equal(tierForRp(1900), "PLATINUM_I");
  assert.equal(tierForRp(9000), "ELITE_MASTER");
});

test("anti-farming multiplier curve", () => {
  assert.equal(antiFarmMult(0), 1.0);
  assert.equal(antiFarmMult(2), 1.0);
  assert.equal(antiFarmMult(3), 0.5);
  assert.equal(antiFarmMult(4), 0.5);
  assert.equal(antiFarmMult(5), 0.0);
});

test("Gold V ceiling check for bot matches", () => {
  const capped = Math.min(BOT_MATCH_MAX_RP, 1895 + 12);
  assert.equal(capped, BOT_MATCH_MAX_RP);
  assert.equal(tierForRp(capped), "GOLD_V");
});

function bidBaseRp(bidType) {
  switch (bidType) {
    case "FIVE": return [18, -14];
    case "SIX": return [26, -22];
    case "SEVEN": return [36, -32];
    case "COURT": return [48, -44];
    case "NARESH_COURT": return [64, -52];
    default: return [18, -14];
  }
}

function tierMult(rp) {
  const id = tierForRp(rp);
  if (id.startsWith("BRONZE")) return [1.15, 0.70];
  if (id.startsWith("SILVER")) return [1.05, 0.90];
  if (id.startsWith("GOLD")) return [1.00, 1.00];
  if (id.startsWith("PLATINUM")) return [0.95, 1.08];
  if (id.startsWith("DIAMOND")) return [0.90, 1.15];
  if (id === "HEROIC" || id === "ELITE_HEROIC") return [0.85, 1.22];
  return [0.80, 1.28];
}

function oneHandDelta({ rp, role, bidType, succeeded, teamTricks, personalTricks, playerCount = 4, target, botCount = 0, disconnected = false, disqualifiedBySelf = false, outcome = "" }) {
  if (disconnected) return -28;
  if (outcome.startsWith("DISQUALIFIED_")) return disqualifiedBySelf ? -18 : 0;
  if (role === "OBSERVER") return 0;
  const expected = 8.0 / playerCount;
  const [sBase, fBase] = bidBaseRp(bidType);
  const diff = personalTricks - expected;
  const isOnWinningTeam = (role === "BIDDER" || role === "PARTNER") === succeeded;
  let base = 0;
  if (role === "BIDDER") {
    base = succeeded ? sBase : fBase;
    base += succeeded ? Math.min(6, Math.max(0, teamTricks - target) * 2) : -Math.min(8, Math.max(0, target - teamTricks) * 2);
    base += Math.max(-4, Math.min(6, Math.round(diff * 2)));
  } else if (role === "PARTNER") {
    base = succeeded ? Math.round(sBase * 0.6) : Math.round(fBase * 0.6);
    base += Math.max(-6, Math.min(8, Math.round(diff * 3)));
  } else if (role === "DEFENDER") {
    base = !succeeded ? Math.max(8, Math.min(32, Math.round(Math.abs(fBase) * 0.55))) + Math.max(-4, Math.min(8, Math.round(diff * 3)))
      : -Math.max(8, Math.min(38, Math.round(sBase * 0.55))) + Math.max(-3, Math.min(6, Math.round(diff * 2.5)));
  }
  base = isOnWinningTeam ? Math.max(1, base) : Math.min(-1, base);
  const [g, l] = tierMult(rp);
  const botMult = botCount <= 0 ? 1.0 : botCount === 1 ? 0.75 : botCount === 2 ? 0.5 : 0.25;
  const delta = Math.round((isOnWinningTeam ? base * g : base * l) * botMult);
  return isOnWinningTeam ? Math.max(1, delta) : Math.min(-1, delta);
}

test("one-hand bid scaling and individual teammate differentiation", () => {
  const win5 = oneHandDelta({ rp: 1100, role: "BIDDER", bidType: "FIVE", succeeded: true, teamTricks: 5, personalTricks: 3, target: 5 });
  const win7 = oneHandDelta({ rp: 1100, role: "BIDDER", bidType: "SEVEN", succeeded: true, teamTricks: 7, personalTricks: 4, target: 7 });
  const fail5 = oneHandDelta({ rp: 1100, role: "BIDDER", bidType: "FIVE", succeeded: false, teamTricks: 4, personalTricks: 2, target: 5 });
  const fail7 = oneHandDelta({ rp: 1100, role: "BIDDER", bidType: "SEVEN", succeeded: false, teamTricks: 6, personalTricks: 2, target: 7 });
  assert.ok(win7 > win5);
  assert.ok(fail7 < fail5);

  const partnerActive = oneHandDelta({ rp: 1100, role: "PARTNER", bidType: "SIX", succeeded: true, teamTricks: 6, personalTricks: 3, target: 6 });
  const partnerIdle = oneHandDelta({ rp: 1100, role: "PARTNER", bidType: "SIX", succeeded: true, teamTricks: 6, personalTricks: 0, target: 6 });
  assert.ok(partnerActive > partnerIdle);

  assert.equal(oneHandDelta({ rp: 1100, role: "OBSERVER", bidType: "NARESH_COURT", succeeded: true, teamTricks: 8, personalTricks: 0, target: 8 }), 0);
  assert.equal(oneHandDelta({ rp: 1100, role: "PARTNER", bidType: "FIVE", succeeded: true, teamTricks: 5, personalTricks: 0, target: 5, disconnected: true }), -28);
  assert.equal(oneHandDelta({ rp: 1100, role: "BIDDER", bidType: "FIVE", succeeded: false, teamTricks: 2, personalTricks: 1, target: 5, outcome: "DISQUALIFIED_TRUMP_REVEAL", disqualifiedBySelf: true }), -18);
  assert.equal(oneHandDelta({ rp: 1100, role: "DEFENDER", bidType: "FIVE", succeeded: false, teamTricks: 2, personalTricks: 1, target: 5, outcome: "DISQUALIFIED_TRUMP_REVEAL", disqualifiedBySelf: false }), 0);
});

test("team result sign invariant and proportional defender scaling across all 5 bids", () => {
  // Losing partner with 4 tricks in 4P on heavy bot match MUST still lose < 0 RP
  assert.ok(oneHandDelta({ rp: 200, role: "PARTNER", bidType: "FIVE", succeeded: false, teamTricks: 4, personalTricks: 4, target: 5, botCount: 3 }) < 0);
  // Winning defender with 0 tricks in 4P on heavy bot match MUST still gain > 0 RP
  assert.ok(oneHandDelta({ rp: 7000, role: "DEFENDER", bidType: "FIVE", succeeded: false, teamTricks: 4, personalTricks: 0, target: 5, botCount: 3 }) > 0);

  const bids = [["FIVE", 5], ["SIX", 6], ["SEVEN", 7], ["COURT", 8], ["NARESH_COURT", 8]];
  const defWins = bids.map(([b, t]) => oneHandDelta({ rp: 1100, role: "DEFENDER", bidType: b, succeeded: false, teamTricks: t - 1, personalTricks: 2, target: t }));
  const defLosses = bids.map(([b, t]) => oneHandDelta({ rp: 1100, role: "DEFENDER", bidType: b, succeeded: true, teamTricks: t, personalTricks: 2, target: t }));
  for (let i = 1; i < bids.length; i++) {
    assert.ok(defWins[i] > defWins[i - 1], `Expected defWins strictly increasing: ${defWins}`);
    assert.ok(defLosses[i] < defLosses[i - 1], `Expected defLosses strictly more negative: ${defLosses}`);
  }
});


