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

test("User profiles: owner create/read/update succeed; cross-user read/write fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarIndex: 2,
      activeRoomId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Royal",
      activeRoomId: "room_1",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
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
});

