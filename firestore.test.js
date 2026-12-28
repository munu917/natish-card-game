const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function makeSeat(uid, displayName, seatIndex, teamIndex, ready = false) {
  return {
    uid,
    displayName,
    avatarIndex: seatIndex % 12,
    seatIndex,
    teamIndex,
    ready,
    handCount: 0,
  };
}

function makeRoomPayload(roomId, roomCode, hostUid, playerCount = 4, ts = pastDate(5000)) {
  return {
    roomCode,
    roomName: "Royal Emerald Table",
    hostUid,
    playerCount,
    status: "WAITING",
    phase: "LOBBY",
    direction: "ANTICLOCKWISE",
    rulebookStatus: "COMPLETE_RULEBOOK_V1",
    memberUids: [hostUid],
    seats: [makeSeat(hostUid, "Alice", 0, 0, true)],
    connectionStates: { [hostUid]: "ONLINE" },
    heartbeats: { [hostUid]: ts },
    handNumber: 1,
    redealCount: 0,
    dealerSeatIndex: 0,
    currentTurnSeatIndex: 0,
    currentTurnUid: hostUid,
    nextTrickLeaderSeatIndex: 0,
    passedAuctionSeats: [],
    highestBid: "",
    highestBidderSeatIndex: -1,
    finalBid: "",
    finalBidTarget: 0,
    bidderSeatIndex: -1,
    bidderUid: "",
    trumpSuit: "NONE",
    trumpRevealed: false,
    revealedThisTrickByCaller: false,
    trumpRevealerSeatIndex: -1,
    trumpRevealChecks: {},
    usedTrumpPicker: false,
    trumpPickerAutoPlayOnReturn: false,
    revealedPickerCard: null,
    nareshCourt: false,
    teamAScore: 0,
    teamBScore: 0,
    normalPenaltyA: 0,
    normalPenaltyB: 0,
    courtPenaltyA: 0,
    courtPenaltyB: 0,
    teamATricks: 0,
    teamBTricks: 0,
    currentTrick: [],
    lastCompletedTrick: [],
    completedTrickCards: [],
    lastTrickWinnerSeatIndex: -1,
    winningTeam: -1,
    lastHandOutcome: "",
    lastHandMessage: "",
    statusMessage: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeRoomCodePayload(roomId, hostUid, playerCount = 4, ts = pastDate(5000)) {
  return {
    roomId,
    hostUid,
    playerCount,
    status: "WAITING",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied access to users, roomCodes, rooms, and playerHands", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("roomCodes").doc("ABC123").get());
  await assertFails(unauthDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("rooms").doc("room_1").collection("playerHands").doc(ALICE_UID).get()
  );
});

test("User profiles: owner create/read/update succeed; firstSignInAt immutable; cross-user read/write fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Creating without firstSignInAt or lastSignInAt must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarIndex: 2,
      activeRoomId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create with firstSignInAt and lastSignInAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarIndex: 2,
      activeRoomId: "",
      firstSignInAt: ts,
      lastSignInAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Updating profile & lastSignInAt without modifying firstSignInAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Royal",
      activeRoomId: "room_1",
      lastSignInAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Attempting to overwrite firstSignInAt once set MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      firstSignInAt: pastDate(500),
      lastSignInAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp spoofing must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastSignInAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(200),
    })
  );

  // Legacy profile without firstSignInAt allows normal partial profile updates AND one-time backfill, then becomes immutable
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      avatarIndex: 1,
      activeRoomId: "",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      displayName: "Bob Updated",
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      firstSignInAt: pastDate(2000),
      lastSignInAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      firstSignInAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Incomplete legacy profile missing createdAt/activeRoomId/avatarIndex/firstSignInAt can be repaired once, then createdAt & firstSignInAt stay immutable
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(CHARLIE_UID).set({
      displayName: "Charlie",
      updatedAt: ts,
    });
  });
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).update({
      userId: CHARLIE_UID,
      avatarIndex: 0,
      activeRoomId: "",
      createdAt: pastDate(1800),
      firstSignInAt: pastDate(1800),
      lastSignInAt: pastDate(1800),
      updatedAt: pastDate(1800),
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(CHARLIE_UID).update({
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(CHARLIE_UID).update({
      firstSignInAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Cross-user isolation & self-delete
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Room creation & roomCode lookup: atomic batch succeeds; unfiltered room list fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_4p"), makeRoomPayload("room_4p", "EMR429", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("EMR429"), makeRoomCodePayload("room_4p", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(bobDb.collection("roomCodes").doc("EMR429").get());
  await assertFails(bobDb.collection("roomCodes").get());
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("rooms").get());
});

test("Multiplayer join, turn enforcement, Naresh Court Joker check, and trump secret isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_game"), makeRoomPayload("room_game", "CRT404", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("CRT404"), makeRoomCodePayload("room_game", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_game").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [makeSeat(ALICE_UID, "Alice", 0, 0, true), makeSeat(BOB_UID, "Bob", 1, 1, true)],
      connectionStates: { [ALICE_UID]: "ONLINE", [BOB_UID]: "ONLINE" },
      heartbeats: { [ALICE_UID]: ts, [BOB_UID]: pastDate(2000) },
      updatedAt: pastDate(2000),
    })
  );

  // Host starts game in NORMAL_AUCTION with Bob's turn
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_game").update({
      status: "PLAYING",
      phase: "NORMAL_AUCTION",
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(1500),
    })
  );

  // Deal hands: Bob holds Joker, Alice does not
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_game").collection("playerHands").doc(ALICE_UID).set({
      roomId: "room_game",
      playerUid: ALICE_UID,
      cards: [{ id: "SA", suit: "SPADES", rank: "A", joker: false }],
      handCount: 1,
      jokerInFirstFive: false,
      hasJoker: false,
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_game").collection("playerHands").doc(BOB_UID).set({
      roomId: "room_game",
      playerUid: BOB_UID,
      cards: [{ id: "JOKER", suit: "NONE", rank: "JOKER", joker: true }],
      handCount: 1,
      jokerInFirstFive: true,
      hasJoker: true,
      updatedAt: pastDate(1200),
    })
  );

  // Strict privacy: Host Alice CANNOT read Bob's hand; Bob CANNOT read Alice's hand
  await assertFails(aliceDb.collection("rooms").doc("room_game").collection("playerHands").doc(BOB_UID).get());
  await assertFails(bobDb.collection("rooms").doc("room_game").collection("playerHands").doc(ALICE_UID).get());

  // Bob submits bid on his turn -> succeeds
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_game").update({
      phase: "TRUMP_SELECTION",
      highestBid: "COURT",
      highestBidderSeatIndex: 1,
      bidderSeatIndex: 1,
      bidderUid: BOB_UID,
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Bob writes hidden trumpSecret -> Alice CANNOT read Bob's trumpSecret
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_game").collection("trumpSecret").doc(BOB_UID).set({
      roomId: "room_game",
      callerUid: BOB_UID,
      trumpOption: "HEARTS",
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("room_game").collection("trumpSecret").doc(BOB_UID).get()
  );

  // Bob moves room to DEAL_REMAINING_3 after writing trumpSecret
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_game").update({
      phase: "DEAL_REMAINING_3",
      updatedAt: pastDate(850),
    })
  );

  // Host Alice deals remaining 3 cards and moves to NARESH_COURT_DECISION
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_game").update({
      phase: "NARESH_COURT_DECISION",
      updatedAt: pastDate(800),
    })
  );

  // Bob (verified hasJoker == true) CAN declare Naresh Court
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_game").update({
      phase: "TRICK_PLAYING",
      nareshCourt: true,
      finalBid: "",
      finalBidTarget: 8,
      bidderSeatIndex: 1,
      bidderUid: BOB_UID,
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(700),
    })
  );

  // Alice CANNOT play out of turn when currentTurnUid == BOB_UID
  await assertFails(
    aliceDb.collection("rooms").doc("room_game").update({
      currentTrick: [{ seatIndex: 0, playerUid: ALICE_UID, playerName: "Alice", card: { id: "SA", suit: "SPADES", rank: "A", joker: false } }],
      updatedAt: pastDate(600),
    })
  );
});

test("Trump reveal by any eligible turn player: secret stays hidden until mid-trick turn and prevents repeated reveals", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_reveal"), makeRoomPayload("room_reveal", "TRV999", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("TRV999"), makeRoomCodePayload("room_reveal", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_reveal").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [makeSeat(ALICE_UID, "Alice", 0, 0, true), makeSeat(BOB_UID, "Bob", 1, 1, true)],
      connectionStates: { [ALICE_UID]: "ONLINE", [BOB_UID]: "ONLINE" },
      heartbeats: { [ALICE_UID]: ts, [BOB_UID]: pastDate(2000) },
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_reveal").update({
      status: "PLAYING",
      phase: "TRUMP_SELECTION",
      highestBid: "FIVE",
      highestBidderSeatIndex: 1,
      bidderSeatIndex: 1,
      bidderUid: BOB_UID,
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(1500),
    })
  );

  // Bob (bidder) writes trumpSecret and moves room to DEAL_REMAINING_3
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_reveal").collection("trumpSecret").doc(BOB_UID).set({
      roomId: "room_reveal",
      callerUid: BOB_UID,
      trumpOption: "SPADES",
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_reveal").update({
      phase: "DEAL_REMAINING_3",
      updatedAt: pastDate(1100),
    })
  );

  // Host Alice moves to TRICK_PLAYING with Bob leading (trick empty)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_reveal").update({
      phase: "TRICK_PLAYING",
      finalBid: "FIVE",
      finalBidTarget: 5,
      trumpSuit: "NONE",
      trumpRevealed: false,
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Alice CANNOT peek at Bob's trumpSecret when it is not Alice's turn / trick is empty
  await assertFails(aliceDb.collection("rooms").doc("room_reveal").collection("trumpSecret").doc(BOB_UID).get());
  // Outsider Charlie cannot read either
  await assertFails(charlieDb.collection("rooms").doc("room_reveal").collection("trumpSecret").doc(BOB_UID).get());

  // Bob leads a Heart -> turn passes to Alice (currentTrick.size() == 1)
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_reveal").update({
      currentTrick: [{ seatIndex: 1, playerUid: BOB_UID, playerName: "Bob", card: { id: "HA", suit: "HEARTS", rank: "A", joker: false } }],
      currentTurnSeatIndex: 0,
      currentTurnUid: ALICE_UID,
      updatedAt: pastDate(800),
    })
  );

  // Now on Alice's mid-trick turn, Alice CAN read trumpSecret/{BOB_UID} and reveal trump for everyone
  await assertSucceeds(aliceDb.collection("rooms").doc("room_reveal").collection("trumpSecret").doc(BOB_UID).get());
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_reveal").update({
      trumpSuit: "SPADES",
      trumpRevealed: true,
      revealedThisTrickByCaller: true,
      statusMessage: "Alice revealed trump: Spades!",
      updatedAt: pastDate(600),
    })
  );

  // Repeated reveal or tampering with revealed trump MUST fail
  await assertFails(
    aliceDb.collection("rooms").doc("room_reveal").update({
      trumpSuit: "HEARTS",
      trumpRevealed: true,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("room_reveal").update({
      trumpRevealed: false,
      updatedAt: pastDate(300),
    })
  );
});

test("Voice chat streams: seated members read/write own stream; spoofing, invalid schema, and outsiders denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_voice"), makeRoomPayload("room_voice", "VOC888", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("VOC888"), makeRoomCodePayload("room_voice", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_voice").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [makeSeat(ALICE_UID, "Alice", 0, 0, true), makeSeat(BOB_UID, "Bob", 1, 1, false)],
      connectionStates: { [ALICE_UID]: "ONLINE", [BOB_UID]: "ONLINE" },
      heartbeats: { [ALICE_UID]: ts, [BOB_UID]: pastDate(2000) },
      updatedAt: pastDate(2000),
    })
  );

  // Both Alice and Bob can publish to their own voiceStreams docs simultaneously
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.72,
      seq: 1,
      sampleRate: 8000,
      frames: [{ seq: 1, data: "AQIDBA==" }],
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(BOB_UID).set({
      roomId: "room_voice",
      speakerUid: BOB_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.54,
      seq: 3,
      sampleRate: 8000,
      frames: [
        { seq: 1, data: "AAAA" },
        { seq: 2, data: "BBBB" },
        { seq: 3, data: "CCCC" },
      ],
      updatedAt: pastDate(900),
    })
  );

  // Seated members can list/get voiceStreams in the room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).get()
  );

  // Non-member Charlie and unauthenticated users cannot read or write voiceStreams
  await assertFails(
    charlieDb.collection("rooms").doc("room_voice").collection("voiceStreams").get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(CHARLIE_UID).set({
      roomId: "room_voice",
      speakerUid: CHARLIE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.5,
      seq: 1,
      sampleRate: 8000,
      frames: [],
      updatedAt: pastDate(800),
    })
  );
  await assertFails(
    unauthDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).get()
  );

  // Bob CANNOT spoof Alice's voice stream document
  await assertFails(
    bobDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: false,
      speaking: false,
      audioLevel: 0.0,
      seq: 2,
      sampleRate: 8000,
      frames: [],
      updatedAt: pastDate(800),
    })
  );

  // Invalid sampleRate or >3 frames rejected
  await assertFails(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.4,
      seq: 4,
      sampleRate: 16000,
      frames: [],
      updatedAt: pastDate(700),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.4,
      seq: 4,
      sampleRate: 8000,
      frames: [
        { seq: 1, data: "A" },
        { seq: 2, data: "B" },
        { seq: 3, data: "C" },
        { seq: 4, data: "D" },
      ],
      updatedAt: pastDate(700),
    })
  );

  // Oversized frame (>4096 chars), negative seq, or extra field rejected
  await assertFails(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.4,
      seq: 5,
      sampleRate: 8000,
      frames: [{ seq: 5, data: "A".repeat(4097) }],
      updatedAt: pastDate(600),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.4,
      seq: 6,
      sampleRate: 8000,
      frames: [{ seq: -1, data: "AAAA" }],
      updatedAt: pastDate(600),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.4,
      seq: 7,
      sampleRate: 8000,
      frames: [{ seq: 7, data: "AAAA", extra: "bad" }],
      updatedAt: pastDate(600),
    })
  );
  // Valid full-size frame (<=4096 chars) succeeds
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_voice").collection("voiceStreams").doc(ALICE_UID).set({
      roomId: "room_voice",
      speakerUid: ALICE_UID,
      micEnabled: true,
      speaking: true,
      audioLevel: 0.4,
      seq: 8,
      sampleRate: 8000,
      frames: [{ seq: 8, data: "A".repeat(2560) }],
      updatedAt: pastDate(600),
    })
  );
});

test("TRUMP_REVEAL_CHECK phase: opponents report only own check key, cannot tamper scores or other UIDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_trc"), makeRoomPayload("room_trc", "TRC202", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("TRC202"), makeRoomCodePayload("room_trc", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_trc").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [makeSeat(ALICE_UID, "Alice", 0, 0, true), makeSeat(BOB_UID, "Bob", 1, 1, true)],
      connectionStates: { [ALICE_UID]: "ONLINE", [BOB_UID]: "ONLINE" },
      heartbeats: { [ALICE_UID]: ts, [BOB_UID]: pastDate(2000) },
      updatedAt: pastDate(2000),
    })
  );

  // Host Alice enters TRUMP_REVEAL_CHECK after revealing Spades
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_trc").update({
      status: "PLAYING",
      phase: "TRUMP_REVEAL_CHECK",
      trumpSuit: "SPADES",
      trumpRevealed: true,
      revealedThisTrickByCaller: true,
      trumpRevealerSeatIndex: 0,
      trumpRevealChecks: {},
      currentTurnSeatIndex: 0,
      currentTurnUid: ALICE_UID,
      updatedAt: pastDate(1500),
    })
  );

  // Opponent Bob CANNOT forge another user's check key or modify normalPenaltyA
  await assertFails(
    bobDb.collection("rooms").doc("room_trc").update({
      trumpRevealChecks: { [CHARLIE_UID]: false },
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("room_trc").update({
      trumpRevealChecks: { [BOB_UID]: false },
      normalPenaltyA: 10,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("room_trc").update({
      phase: "HAND_FINISHED",
      lastHandOutcome: "BID_SUCCEEDED",
      trumpRevealChecks: { [BOB_UID]: false },
      updatedAt: pastDate(1000),
    })
  );

  // Non-member Charlie is denied
  await assertFails(
    charlieDb.collection("rooms").doc("room_trc").update({
      trumpRevealChecks: { [CHARLIE_UID]: false },
      updatedAt: pastDate(1000),
    })
  );

  // Opponent Bob CAN write his own check key and finalize DISQUALIFIED_TRUMP_REVEAL
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_trc").update({
      phase: "HAND_FINISHED",
      revealedThisTrickByCaller: false,
      trumpRevealChecks: { [BOB_UID]: false },
      lastHandOutcome: "DISQUALIFIED_TRUMP_REVEAL",
      lastHandMessage: "Trump Disqualification!",
      statusMessage: "Trump Disqualification!",
      updatedAt: pastDate(900),
    })
  );
});

test("Trump Picker: candidate & secret privacy enforced, Joker in reserved secret unlocks Naresh Court, and TRUMP_REVEAL_CHECK transitions to TRUMP_PICKER_REVEAL", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_picker"), makeRoomPayload("room_picker", "PKR303", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("PKR303"), makeRoomCodePayload("room_picker", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_picker").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [makeSeat(ALICE_UID, "Alice", 0, 0, true), makeSeat(BOB_UID, "Bob", 1, 1, true)],
      connectionStates: { [ALICE_UID]: "ONLINE", [BOB_UID]: "ONLINE" },
      heartbeats: { [ALICE_UID]: ts, [BOB_UID]: pastDate(2000) },
      updatedAt: pastDate(2000),
    })
  );

  // Deal empty-joker hands initially (Joker will be in Bob's 3-card second distribution)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_picker").collection("playerHands").doc(BOB_UID).set({
      roomId: "room_picker",
      playerUid: BOB_UID,
      cards: [{ id: "H10", suit: "HEARTS", rank: "10", joker: false }],
      handCount: 1,
      jokerInFirstFive: false,
      hasJoker: false,
      updatedAt: pastDate(1800),
    })
  );

  // Host sets PLAYING / TRUMP_SELECTION with Bob as winning bidder
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_picker").update({
      status: "PLAYING",
      phase: "TRUMP_SELECTION",
      highestBid: "SIX",
      highestBidderSeatIndex: 1,
      bidderSeatIndex: 1,
      bidderUid: BOB_UID,
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(1600),
    })
  );

  // Bob selects Trump Picker mode -> DEAL_REMAINING_3
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_picker").update({
      phase: "DEAL_REMAINING_3",
      usedTrumpPicker: true,
      finalBid: "SIX",
      finalBidTarget: 6,
      updatedAt: pastDate(1500),
    })
  );

  // Host Alice writes Bob's 3-card pickerCandidates to trumpSecret/{BOB_UID} during DEAL_REMAINING_3 -> allowed
  const candidates = [
    { id: "DK", suit: "DIAMONDS", rank: "K", joker: false },
    { id: "JOKER", suit: "NONE", rank: "JOKER", joker: true },
    { id: "C9", suit: "CLUBS", rank: "9", joker: false },
  ];
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_picker").collection("trumpSecret").doc(BOB_UID).set({
      roomId: "room_picker",
      callerUid: BOB_UID,
      trumpOption: "NONE",
      pickerCandidates: candidates,
      pickedCard: null,
      pickedCardIsJoker: false,
      updatedAt: pastDate(1400),
    })
  );

  // Host cannot tamper with pickedCard during DEAL_REMAINING_3
  await assertFails(
    aliceDb.collection("rooms").doc("room_picker").collection("trumpSecret").doc(BOB_UID).set({
      roomId: "room_picker",
      callerUid: BOB_UID,
      trumpOption: "JOKER",
      pickerCandidates: [],
      pickedCard: { id: "JOKER", suit: "NONE", rank: "JOKER", joker: true },
      pickedCardIsJoker: true,
      updatedAt: pastDate(1350),
    })
  );

  // Host moves room to TRUMP_PICKER_SELECTION
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_picker").update({
      phase: "TRUMP_PICKER_SELECTION",
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      updatedAt: pastDate(1300),
    })
  );

  // Host Alice still CANNOT read Bob's trumpSecret during TRUMP_PICKER_SELECTION
  await assertFails(
    aliceDb.collection("rooms").doc("room_picker").collection("trumpSecret").doc(BOB_UID).get()
  );

  // Bob picks the Joker as reserved Trump Picker card and enters NARESH_COURT_DECISION
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_picker").collection("trumpSecret").doc(BOB_UID).update({
      trumpOption: "JOKER",
      pickerCandidates: [],
      pickedCard: { id: "JOKER", suit: "NONE", rank: "JOKER", joker: true },
      pickedCardIsJoker: true,
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_picker").update({
      phase: "NARESH_COURT_DECISION",
      currentTurnUid: "",
      updatedAt: pastDate(1150),
    })
  );

  // Host Alice still CANNOT read Bob's trumpSecret during NARESH_COURT_DECISION
  await assertFails(
    aliceDb.collection("rooms").doc("room_picker").collection("trumpSecret").doc(BOB_UID).get()
  );

  // Bob (whose Joker is in trumpSecret.pickedCardIsJoker, NOT playerHands.hasJoker) CAN pass or declare Naresh Court
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_picker").update({
      phase: "TRICK_PLAYING",
      nareshCourt: false,
      currentTurnSeatIndex: 0,
      currentTurnUid: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Alice leads TRUMP_REVEAL_CHECK with a revealed suit card and opponent Bob transitions into TRUMP_PICKER_REVEAL
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_picker").update({
      phase: "TRUMP_REVEAL_CHECK",
      trumpSuit: "HEARTS",
      trumpRevealed: true,
      revealedThisTrickByCaller: true,
      trumpRevealerSeatIndex: 0,
      trumpRevealChecks: {},
      revealedPickerCard: { id: "H7", suit: "HEARTS", rank: "7", joker: false },
      trumpPickerAutoPlayOnReturn: false,
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_picker").update({
      phase: "TRUMP_PICKER_REVEAL",
      trumpRevealChecks: { [BOB_UID]: true },
      statusMessage: "Alice revealed trump: Hearts!",
      updatedAt: pastDate(800),
    })
  );
});

test("TRICK_8_PICKER_AUTO_REVEAL: leading Trick 8 with reserved Joker transitions to DISQUALIFIED_FINAL_JOKER while forged outcomes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rooms").doc("room_t8_joker"), makeRoomPayload("room_t8_joker", "T8J404", ALICE_UID, 4, ts));
  batch.set(aliceDb.collection("roomCodes").doc("T8J404"), makeRoomCodePayload("room_t8_joker", ALICE_UID, 4, ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_t8_joker").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [makeSeat(ALICE_UID, "Alice", 0, 0, true), makeSeat(BOB_UID, "Bob", 1, 1, true)],
      connectionStates: { [ALICE_UID]: "ONLINE", [BOB_UID]: "ONLINE" },
      heartbeats: { [ALICE_UID]: ts, [BOB_UID]: pastDate(2000) },
      updatedAt: pastDate(2000),
    })
  );

  // Move to TRICK_PLAYING with Alice as turn owner, Bob as bidder with unrevealed Joker
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_t8_joker").update({
      status: "PLAYING",
      phase: "TRICK_PLAYING",
      usedTrumpPicker: true,
      trumpRevealed: false,
      trumpSuit: "NONE",
      bidderSeatIndex: 1,
      bidderUid: BOB_UID,
      currentTurnSeatIndex: 0,
      currentTurnUid: ALICE_UID,
      teamATricks: 4,
      teamBTricks: 2,
      updatedAt: pastDate(1500),
    })
  );

  // Alice finishes Trick 7 and hands lead to 0-card Bob via TRICK_8_PICKER_AUTO_REVEAL
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_t8_joker").update({
      phase: "TRICK_8_PICKER_AUTO_REVEAL",
      teamATricks: 4,
      teamBTricks: 3,
      currentTurnSeatIndex: 1,
      currentTurnUid: BOB_UID,
      currentTrick: [],
      trumpRevealed: false,
      revealedPickerCard: null,
      trumpPickerAutoPlayOnReturn: false,
      updatedAt: pastDate(1200),
    })
  );

  // Bogus outcomes like BID_SUCCEEDED from TRICK_8_PICKER_AUTO_REVEAL are rejected
  await assertFails(
    bobDb.collection("rooms").doc("room_t8_joker").update({
      phase: "HAND_FINISHED",
      lastHandOutcome: "BID_SUCCEEDED",
      updatedAt: pastDate(1100),
    })
  );

  // Bidder Bob (or host) can finalize DISQUALIFIED_FINAL_JOKER cleanly when leading Trick 8 with reserved Joker
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_t8_joker").update({
      phase: "HAND_FINISHED",
      trumpSuit: "JOKER",
      trumpRevealed: true,
      revealedThisTrickByCaller: false,
      trumpRevealerSeatIndex: 1,
      revealedPickerCard: null,
      trumpPickerAutoPlayOnReturn: false,
      lastHandOutcome: "DISQUALIFIED_FINAL_JOKER",
      lastHandMessage: "Final-card Joker disqualification! Bob held only the Joker to lead Trick 8. No points awarded.",
      statusMessage: "Final-card Joker disqualification! Bob held only the Joker to lead Trick 8. No points awarded.",
      updatedAt: pastDate(1000),
    })
  );
});

test("Rankings are strictly server-authoritative: clients can read but never write RP or tiers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rankings").doc(ALICE_UID).set({
      rp4p: 1200,
      tier4p: "GOLD_I",
      rp6p: 450,
      tier6p: "SILVER_II",
    });
  });

  await assertSucceeds(aliceDb.collection("rankings").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("rankings").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("rankings").get());
  await assertFails(aliceDb.collection("rankings").doc(ALICE_UID).update({ rp4p: 9999 }));
  await assertFails(aliceDb.collection("rankings").doc(ALICE_UID).set({ rp4p: 9999 }));
  await assertFails(aliceDb.collection("rankings").doc(ALICE_UID).delete());
});

test("Quick Match queue: uid-keyed uniqueness, 30s/45s enforcement, and heartbeat updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("quickMatchQueue").doc(ALICE_UID).set({
      displayName: "Alice",
      avatarIndex: 0,
      playerCount: 4,
      partyId: "",
      partyMemberUids: [ALICE_UID],
      status: "SEARCHING",
      matchedRoomId: "",
      ratingSnapshotRp: 300,
      botFillWaitSeconds: 30,
      reconnectGraceSeconds: 45,
      queuedAt: ts,
      lastHeartbeatAt: ts,
    })
  );

  // Bob cannot overwrite or read Alice's queue doc
  await assertFails(bobDb.collection("quickMatchQueue").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("quickMatchQueue").doc(ALICE_UID).delete());

  // Unfiltered queue listing denied
  await assertFails(aliceDb.collection("quickMatchQueue").get());

  // Wrong wait/grace times rejected
  await assertFails(
    bobDb.collection("quickMatchQueue").doc(BOB_UID).set({
      displayName: "Bob",
      avatarIndex: 1,
      playerCount: 4,
      partyId: "",
      partyMemberUids: [BOB_UID],
      status: "SEARCHING",
      matchedRoomId: "",
      ratingSnapshotRp: 0,
      botFillWaitSeconds: 5,
      reconnectGraceSeconds: 45,
      queuedAt: ts,
      lastHeartbeatAt: ts,
    })
  );

  // Owner can update heartbeat & cancel/delete
  await assertSucceeds(
    aliceDb.collection("quickMatchQueue").doc(ALICE_UID).update({
      lastHeartbeatAt: pastDate(500),
      status: "CANCELLED",
    })
  );
  await assertSucceeds(aliceDb.collection("quickMatchQueue").doc(ALICE_UID).delete());
});

test("Public profiles, playerCodes, friendRequests, blocks, reports, and roomInvites security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  // Public profile & immutable NT-XXXXXX code
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      playerCode: "NT-ABC234",
      displayName: "Alice",
      avatarIndex: 0,
      online: true,
      currentMode: "LOBBY",
      lastSeenAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("playerCodes").doc("NT-ABC234").set({
      uid: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      playerCode: "NT-XYZ999",
      lastSeenAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("playerCodes").get());
  await assertSucceeds(bobDb.collection("playerCodes").doc("NT-ABC234").get());

  // Self friend request rejected
  await assertFails(
    aliceDb.collection("friendRequests").doc(`${ALICE_UID}_${ALICE_UID}`).set({
      fromUid: ALICE_UID,
      toUid: ALICE_UID,
      fromName: "Alice",
      fromPlayerCode: "NT-ABC234",
      fromAvatarIndex: 0,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid request succeeds; recipient can accept/reject
  const reqId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(reqId).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromName: "Alice",
      fromPlayerCode: "NT-ABC234",
      fromAvatarIndex: 0,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("friendRequests").doc(reqId).update({
      status: "ACCEPTED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("friendRequests").doc(reqId).update({
      status: "ACCEPTED",
      updatedAt: pastDate(500),
    })
  );

  // Clients cannot write friend edges directly (server-only on ACCEPT)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      displayName: "Bob",
    })
  );

  // Invites require friendship and no block
  const futureExpiry = new Date(Date.now() + 5 * 60_000);
  await assertFails(
    aliceDb.collection("roomInvites").doc("inv_not_friends").set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      toUid: BOB_UID,
      kind: "PRIVATE_ROOM",
      targetId: "EMR429",
      playerCount: 4,
      status: "PENDING",
      expiresAt: futureExpiry,
      createdAt: ts,
    })
  );

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      displayName: "Bob",
    });
  });
  await assertSucceeds(
    aliceDb.collection("roomInvites").doc("inv_ok").set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      toUid: BOB_UID,
      kind: "PRIVATE_ROOM",
      targetId: "EMR429",
      playerCount: 4,
      status: "PENDING",
      expiresAt: futureExpiry,
      createdAt: ts,
    })
  );

  // Bob blocks Alice -> subsequent requests & invites fail
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("blocks").doc(ALICE_UID).set({
      blockedUid: ALICE_UID,
      displayName: "Alice",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("roomInvites").doc("inv_blocked").set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      toUid: BOB_UID,
      kind: "PRIVATE_ROOM",
      targetId: "EMR429",
      playerCount: 4,
      status: "PENDING",
      expiresAt: futureExpiry,
      createdAt: ts,
    })
  );

  // Reports are create-only & private
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reportedUid: BOB_UID,
      reason: "ABUSE",
      notes: "Rude chat",
      roomId: "room_1",
      createdAt: ts,
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
});

test("Quick Match anti-tampering: clients cannot forge ranked, single-hand, botCount, or disconnectedUids flags", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(5000);

  // Creating a private room forged as a ranked Quick Match MUST fail
  const forgedBatch = aliceDb.batch();
  forgedBatch.set(aliceDb.collection("rooms").doc("room_forged_qm"), {
    ...makeRoomPayload("room_forged_qm", "FRG111", ALICE_UID, 4, ts),
    isQuickMatch: true,
    isSingleHandMode: true,
  });
  forgedBatch.set(aliceDb.collection("roomCodes").doc("FRG111"), makeRoomCodePayload("room_forged_qm", ALICE_UID, 4, ts));
  await assertFails(forgedBatch.commit());

  // Creating a legitimate private room works
  const okBatch = aliceDb.batch();
  okBatch.set(aliceDb.collection("rooms").doc("room_priv_ok"), makeRoomPayload("room_priv_ok", "PRV222", ALICE_UID, 4, ts));
  okBatch.set(aliceDb.collection("roomCodes").doc("PRV222"), makeRoomCodePayload("room_priv_ok", ALICE_UID, 4, ts));
  await assertSucceeds(okBatch.commit());

  // Host cannot flip a private room into ranked Quick Match or spoof rankingsFinalized / disconnectedUids
  await assertFails(aliceDb.collection("rooms").doc("room_priv_ok").update({ isQuickMatch: true, updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("rooms").doc("room_priv_ok").update({ isSingleHandMode: true, updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("rooms").doc("room_priv_ok").update({ botCount: 2, updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("rooms").doc("room_priv_ok").update({ rankingsFinalized: true, updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("rooms").doc("room_priv_ok").update({ disconnectedUids: [BOB_UID], updatedAt: pastDate(1000) }));
});

