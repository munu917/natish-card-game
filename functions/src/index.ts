/**
 * Natish Card Game — Cloud Functions v2 (LOCAL SOURCE ONLY — NOT DEPLOYED)
 *
 * Requires upgrading Firebase project `gen-lang-client-0308319179` to the Blaze
 * billing plan and manual deployment via `firebase deploy --only functions`.
 */
import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { computeOneHandRankResult, parseBidType, SeatRole, tierForRp } from "./ranking";

admin.initializeApp();
const db = admin.firestore();

export const BOT_FILL_WAIT_SECONDS = 30;
export const RECONNECT_GRACE_SECONDS = 45;

/**
 * Scheduled matchmaker (every 10s when deployed):
 * Pairs searching Quick Match players of matching format (4P or 6P), respecting parties.
 * After 30 seconds of waiting, fills empty seats with AI opponents marked `isBot: true`.
 */
export const processQuickMatchQueue = onSchedule("every 10 seconds", async () => {
  const nowMs = Date.now();
  for (const playerCount of [4, 6] as const) {
    const snap = await db
      .collection("quickMatchQueue")
      .where("playerCount", "==", playerCount)
      .where("status", "==", "SEARCHING")
      .orderBy("queuedAt", "asc")
      .limit(24)
      .get();

    if (snap.empty) continue;
    const entries = snap.docs.map((doc) => ({ id: doc.id, data: doc.data() }));

    while (entries.length >= playerCount) {
      const group = entries.splice(0, playerCount);
      await createQuickMatchRoom(group, playerCount, 0);
    }

    // Fill remaining groups that have waited >= 30 seconds with AI bots
    const oldest = entries[0];
    if (oldest) {
      const queuedMs = oldest.data.queuedAt?.toMillis?.() ?? nowMs;
      if ((nowMs - queuedMs) / 1000 >= BOT_FILL_WAIT_SECONDS) {
        const humans = entries.splice(0, Math.min(entries.length, playerCount));
        await createQuickMatchRoom(humans, playerCount, playerCount - humans.length);
      }
    }
  }
});

async function createQuickMatchRoom(
  humans: Array<{ id: string; data: FirebaseFirestore.DocumentData }>,
  playerCount: number,
  botCount: number
) {
  const roomRef = db.collection("rooms").doc();
  const roomCode = generateCode();
  const now = admin.firestore.FieldValue.serverTimestamp();
  const memberUids = humans.map((h) => h.id);
  const seats = humans.map((h, idx) => ({
    uid: h.id,
    displayName: String(h.data.displayName || "Player"),
    avatarIndex: Number(h.data.avatarIndex || 0),
    seatIndex: idx,
    teamIndex: idx % 2,
    ready: true,
    handCount: 0,
    isBot: false,
  }));

  for (let i = 0; i < botCount; i++) {
    const seatIndex = humans.length + i;
    seats.push({
      uid: `bot_${seatIndex}_${roomRef.id.slice(0, 6)}`,
      displayName: `AI Bot ${i + 1}`,
      avatarIndex: seatIndex % 12,
      seatIndex,
      teamIndex: seatIndex % 2,
      ready: true,
      handCount: 0,
      isBot: true,
      // Keep AI difficulty strictly independent of player rank
    } as never);
  }

  const batch = db.batch();
  batch.set(roomRef, {
    roomCode,
    roomName: `Quick Match ${playerCount}P`,
    hostUid: memberUids[0],
    playerCount,
    isQuickMatch: true,
    isSingleHandMode: true,
    botCount,
    personalTricksByUid: {},
    personalHighestBidByUid: {},
    midHandRaised: false,
    disqualifierUid: "",
    disconnectedUids: [],
    rankingsFinalized: false,
    status: "WAITING",
    phase: "LOBBY",
    direction: "ANTICLOCKWISE",
    memberUids,
    seats,
    connectionStates: Object.fromEntries(memberUids.map((u) => [u, "ONLINE"])),
    heartbeats: Object.fromEntries(memberUids.map((u) => [u, now])),
    createdAt: now,
    updatedAt: now,
  });
  for (const h of humans) {
    batch.update(db.collection("quickMatchQueue").doc(h.id), {
      status: "MATCHED",
      matchedRoomId: roomRef.id,
    });
  }
  await batch.commit();
}

/**
 * Reconnection safety guard: NEVER replace an active or recently disconnected human player.
 * A bot may take over a seat ONLY after `RECONNECT_GRACE_SECONDS` (45s) offline.
 */
export const checkSeatReconnectGrace = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Google Sign-In required.");
  const { roomId, targetUid } = request.data || {};
  if (!roomId || !targetUid) throw new HttpsError("invalid-argument", "roomId and targetUid required.");

  const roomSnap = await db.collection("rooms").doc(String(roomId)).get();
  if (!roomSnap.exists) throw new HttpsError("not-found", "Room not found.");
  const room = roomSnap.data()!;
  const state = room.connectionStates?.[targetUid] ?? "ONLINE";
  const lastBeatMs = room.heartbeats?.[targetUid]?.toMillis?.() ?? Date.now();
  const elapsedSec = (Date.now() - lastBeatMs) / 1000;

  const eligibleForBotTakeover = state !== "ONLINE" && elapsedSec >= RECONNECT_GRACE_SECONDS;
  return { eligibleForBotTakeover, elapsedSec, graceSeconds: RECONNECT_GRACE_SECONDS };
});

/**
 * Server-authoritative rank update invoked ONLY after a public Quick Match finishes.
 * Enforces anti-farming, 1-match demotion shield, and the Gold V ceiling on bot-filled matches.
 */
export const finalizeRankedMatch = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Google Sign-In required.");
  const { roomId } = request.data || {};
  if (!roomId) throw new HttpsError("invalid-argument", "roomId is required.");

  const roomRef = db.collection("rooms").doc(String(roomId));
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(roomRef);
    if (!snap.exists) throw new HttpsError("not-found", "Room not found.");
    const room = snap.data()!;
    if (!room.isQuickMatch) return; // Private rooms are strictly unranked
    if (room.rankingsFinalized === true) return; // Idempotency guard
    if (room.phase !== "MATCH_OVER" || room.winningTeam === -1) return;

    const playerCount = Number(room.playerCount || 4);
    const prefix = playerCount === 6 ? "6p" : "4p";
    const botCount = Number(room.botCount || 0);
    const durationSeconds = Number(room.durationSeconds || 0);
    const winningTeam = Number(room.winningTeam);
    const seats: Array<{ uid: string; teamIndex: number; seatIndex?: number; isBot?: boolean }> = room.seats || [];
    const bidderUid = String(room.bidderUid || "");
    const bidderSeat = seats.find((s) => s.uid === bidderUid);
    const biddingTeam = bidderSeat ? Number(bidderSeat.teamIndex) : (Number(room.bidderSeatIndex || 0) % 2);
    const nareshCourt = Boolean(room.nareshCourt);
    const bidType = parseBidType(String(room.finalBid || room.highestBid || "FIVE"), nareshCourt);
    const midHandRaised = Boolean(room.midHandRaised);
    const outcome = String(room.lastHandOutcome || "");
    const disqualifierUid = String(room.disqualifierUid || "");
    const disconnectedUids = new Set<string>(Array.isArray(room.disconnectedUids) ? room.disconnectedUids : []);
    const personalTricksByUid: Record<string, number> = room.personalTricksByUid || {};
    const teamATricks = Number(room.teamATricks || 0);
    const teamBTricks = Number(room.teamBTricks || 0);
    const biddingTeamTricks = biddingTeam === 0 ? teamATricks : teamBTricks;
    const contractSucceeded = outcome === "BID_SUCCEEDED" || (outcome === "" && winningTeam === biddingTeam);

    const humanSeats = seats.filter((s) => !s.isBot);
    const rankRefs = humanSeats.map((s) => db.collection("rankings").doc(s.uid));
    const rankSnaps = await Promise.all(rankRefs.map((r) => tx.get(r)));

    humanSeats.forEach((seat, idx) => {
      const cur = rankSnaps[idx].data() || {};
      const currentRp = Number(cur[`rp${prefix}`] || 0);
      const shield = Boolean(cur[`demotionShield${prefix}`] || false);
      const recentOpponents: Record<string, number> = cur.recentOpponents || {};
      const oppMax = Math.max(
        0,
        ...humanSeats
          .filter((o) => o.teamIndex !== seat.teamIndex)
          .map((o) => Number(recentOpponents[o.uid] || 0))
      );

      let role: SeatRole;
      if (seat.uid === bidderUid) {
        role = "BIDDER";
      } else if (nareshCourt && seat.teamIndex === biddingTeam) {
        role = "OBSERVER";
      } else if (seat.teamIndex === biddingTeam) {
        role = "PARTNER";
      } else {
        role = "DEFENDER";
      }

      const disconnected = disconnectedUids.has(seat.uid);
      const disqualifiedBySelf = outcome.startsWith("DISQUALIFIED_") && disqualifierUid === seat.uid;
      const personalTricks = Number(personalTricksByUid[seat.uid] || 0);

      const res = computeOneHandRankResult({
        currentRp,
        demotionShieldActive: shield,
        playerCount,
        isRankedPublicMatch: true,
        botCount,
        durationSeconds,
        role,
        bidType,
        contractSucceeded,
        biddingTeamTricks,
        personalTricks,
        midHandRaised,
        outcome,
        disqualifiedBySelf,
        disconnected,
        matchesVsSameOpponent24h: oppMax,
      });

      const seatWon =
        !disconnected &&
        !outcome.startsWith("DISQUALIFIED_") &&
        role !== "OBSERVER" &&
        ((role === "BIDDER" || role === "PARTNER") === contractSucceeded);
      const seatLost =
        disconnected ||
        disqualifiedBySelf ||
        (!outcome.startsWith("DISQUALIFIED_") && role !== "OBSERVER" && !seatWon);

      const wins = Number(cur[`wins${prefix}`] || 0) + (seatWon ? 1 : 0);
      const losses = Number(cur[`losses${prefix}`] || 0) + (seatLost ? 1 : 0);
      const nextStreak = seatWon
        ? Math.max(0, Number(cur[`streak${prefix}`] || 0)) + 1
        : seatLost
        ? Math.min(0, Number(cur[`streak${prefix}`] || 0)) - 1
        : Number(cur[`streak${prefix}`] || 0);

      const nextOpponents = { ...recentOpponents };
      for (const o of humanSeats) {
        if (o.teamIndex !== seat.teamIndex) {
          nextOpponents[o.uid] = Number(nextOpponents[o.uid] || 0) + 1;
        }
      }

      tx.set(
        rankRefs[idx],
        {
          [`rp${prefix}`]: res.newRp,
          [`tier${prefix}`]: res.newTier.id,
          [`wins${prefix}`]: wins,
          [`losses${prefix}`]: losses,
          [`streak${prefix}`]: nextStreak,
          [`demotionShield${prefix}`]: res.shieldGranted ? true : res.shieldConsumed ? false : (res.demoted ? false : shield),
          recentOpponents: nextOpponents,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    });

    tx.update(roomRef, { rankingsFinalized: true });
  });

  return { ok: true, tierExample: tierForRp(0).id };
});

/**
 * Creates symmetric friend edges atomically when a recipient accepts a friend request.
 */
export const onFriendRequestUpdated = onDocumentUpdated("friendRequests/{requestId}", async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after) return;
  if (before.status === "PENDING" && after.status === "ACCEPTED") {
    const { fromUid, toUid } = after;
    const [fromSnap, toSnap] = await Promise.all([
      db.collection("publicProfiles").doc(fromUid).get(),
      db.collection("publicProfiles").doc(toUid).get(),
    ]);
    const now = admin.firestore.FieldValue.serverTimestamp();
    const batch = db.batch();
    batch.set(db.collection("users").doc(fromUid).collection("friends").doc(toUid), {
      displayName: toSnap.data()?.displayName || "Player",
      playerCode: toSnap.data()?.playerCode || "",
      avatarIndex: toSnap.data()?.avatarIndex || 0,
      online: Boolean(toSnap.data()?.online),
      since: now,
    });
    batch.set(db.collection("users").doc(toUid).collection("friends").doc(fromUid), {
      displayName: fromSnap.data()?.displayName || after.fromName || "Player",
      playerCode: fromSnap.data()?.playerCode || after.fromPlayerCode || "",
      avatarIndex: fromSnap.data()?.avatarIndex || after.fromAvatarIndex || 0,
      online: Boolean(fromSnap.data()?.online),
      since: now,
    });
    await batch.commit();
  }
});

function generateCode(): string {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let out = "";
  for (let i = 0; i < 6; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}
