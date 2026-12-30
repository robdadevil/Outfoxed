const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice";
const PEER_UID = "peer_bob";
const OUTSIDER_UID = "outsider_eve";
const ROOM_CODE = "FOX482";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validRoomPayload(hostUid, created) {
  return {
    hostId: hostUid,
    status: "WAITING",
    difficulty: "STANDARD",
    maxPlayers: 4,
    memberUids: [hostUid],
    players: [{ uid: hostUid, displayName: "Alice", seatIndex: 0 }],
    currentSeatUid: hostUid,
    createdAt: created,
    updatedAt: created,
  };
}

test("Unauthenticated users cannot read, list, or create rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).set(validRoomPayload(HOST_UID, now)));
});

test("Host creates valid room; rejects bad code, ghost field, and future timestamp", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(hostDb.collection("rooms").doc(ROOM_CODE).set(validRoomPayload(HOST_UID, past)));

  // Reject lowercase/short room code
  await assertFails(hostDb.collection("rooms").doc("bad1").set(validRoomPayload(HOST_UID, past)));

  // Reject extra ghost field
  await assertFails(
    hostDb.collection("rooms").doc("FOX483").set({
      ...validRoomPayload(HOST_UID, past),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    hostDb.collection("rooms").doc("FOX484").set(validRoomPayload(HOST_UID, new Date(Date.now() + 60000)))
  );
});

test("Peer joins open WAITING room; outsider cannot hijack host or list rooms", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const peerDb = testEnv.authenticatedContext(PEER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(hostDb.collection("rooms").doc(ROOM_CODE).set(validRoomPayload(HOST_UID, created)));

  // Peer reads waiting room by code and joins
  await assertSucceeds(peerDb.collection("rooms").doc(ROOM_CODE).get());
  await assertSucceeds(
    peerDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [HOST_UID, PEER_UID],
      players: [
        { uid: HOST_UID, displayName: "Alice", seatIndex: 0 },
        { uid: PEER_UID, displayName: "Bob", seatIndex: 1 },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered list query matches client repository (.whereArrayContains("memberUids", uid))
  await assertSucceeds(
    peerDb.collection("rooms").where("memberUids", "array-contains", PEER_UID).get()
  );

  // Unfiltered list query MUST fail
  await assertFails(eveDb.collection("rooms").get());

  // Outsider cannot hijack hostId
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).update({
      hostId: OUTSIDER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Host starts match, peer submits action, host publishes FINISHED which locks room", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const peerDb = testEnv.authenticatedContext(PEER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(hostDb.collection("rooms").doc(ROOM_CODE).set(validRoomPayload(HOST_UID, created)));
  await assertSucceeds(
    peerDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [HOST_UID, PEER_UID],
      players: [
        { uid: HOST_UID, displayName: "Alice", seatIndex: 0 },
        { uid: PEER_UID, displayName: "Bob", seatIndex: 1 },
      ],
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Host starts match
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).update({
      status: "PLAYING",
      currentSeatUid: HOST_UID,
      gameState: { turnNumber: 1, foxPosition: 0 },
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Peer submits valid action
  await assertSucceeds(
    peerDb.collection("rooms").doc(ROOM_CODE).collection("actions").doc("act_1").set({
      userId: PEER_UID,
      memberUids: [HOST_UID, PEER_UID],
      actionType: "ROLL_DICE",
      createdAt: new Date(Date.now() - 2000),
    })
  );

  // Outsider cannot submit action
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).collection("actions").doc("act_2").set({
      userId: OUTSIDER_UID,
      memberUids: [HOST_UID, PEER_UID, OUTSIDER_UID],
      actionType: "ROLL_DICE",
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // Host transitions room to FINISHED
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).update({
      status: "FINISHED",
      currentSeatUid: HOST_UID,
      gameState: { turnNumber: 5, outcome: "WON" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: no further updates allowed
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User achievements enforce owner isolation, valid IDs, and monotonic updates", async () => {
  const aliceDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const bobDb = testEnv.authenticatedContext(PEER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const achRef = aliceDb.collection("users").doc(HOST_UID).collection("achievements").doc("OUTFOXED_THE_FOX");

  // Unauthenticated and cross-user reads/writes denied
  await assertFails(unauthDb.collection("users").doc(HOST_UID).collection("achievements").doc("OUTFOXED_THE_FOX").get());
  await assertFails(bobDb.collection("users").doc(HOST_UID).collection("achievements").doc("OUTFOXED_THE_FOX").get());
  await assertFails(bobDb.collection("users").doc(HOST_UID).collection("achievements").get());

  // Invalid achievement ID rejected
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).collection("achievements").doc("FAKE_BADGE").set({
      userId: HOST_UID,
      unlocked: true,
      timesUnlocked: 1,
      bestProgress: 0,
      unlockedAtMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    achRef.set({
      userId: HOST_UID,
      unlocked: true,
      timesUnlocked: 1,
      bestProgress: 0,
      unlockedAtMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can read/list own achievements
  await assertSucceeds(aliceDb.collection("users").doc(HOST_UID).collection("achievements").get());

  // Monotonic update succeeds
  await assertSucceeds(
    achRef.update({
      unlocked: true,
      timesUnlocked: 2,
      bestProgress: 0,
      unlockedAtMillis: Date.now() - 5000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reverting unlocked or decrementing timesUnlocked fails
  await assertFails(
    achRef.update({
      unlocked: false,
      timesUnlocked: 2,
      bestProgress: 0,
      unlockedAtMillis: Date.now() - 5000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    achRef.update({
      unlocked: true,
      timesUnlocked: 1,
      bestProgress: 0,
      unlockedAtMillis: Date.now() - 5000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete denied
  await assertFails(achRef.delete());
});

test("Leaderboard enforces owner writes, monotonic stats, period rollover, and filtered list queries", async () => {
  const aliceDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const bobDb = testEnv.authenticatedContext(PEER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const aliceRef = aliceDb.collection("leaderboard").doc(HOST_UID);

  const validEntry = (uid, overrides = {}) => ({
    userId: uid,
    displayName: "Inspector Alice",
    gamesPlayed: 5,
    wins: 3,
    losses: 2,
    weeklyWins: 2,
    weekKey: "2026-W52",
    monthlyWins: 3,
    monthKey: "2026-12",
    publicVisible: true,
    createdAt: created,
    updatedAt: created,
    ...overrides,
  });

  // Unauthenticated read/list/write denied
  await assertFails(unauthDb.collection("leaderboard").doc(HOST_UID).get());
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("leaderboard").doc(HOST_UID).set(validEntry(HOST_UID)));

  // Reject ghost fields, PII fields, invalid week/month keys, or impossible win totals
  await assertFails(aliceRef.set(validEntry(HOST_UID, { email: "alice@example.com" })));
  await assertFails(aliceRef.set(validEntry(HOST_UID, { weekKey: "2026-52" })));
  await assertFails(aliceRef.set(validEntry(HOST_UID, { gamesPlayed: 2, wins: 3, losses: 2 })));
  await assertFails(aliceRef.set(validEntry(HOST_UID, { weeklyWins: 4, wins: 3 })));
  await assertFails(aliceRef.set(validEntry(HOST_UID, { publicVisible: false })));

  // Cross-user create denied
  await assertFails(bobDb.collection("leaderboard").doc(HOST_UID).set(validEntry(HOST_UID)));

  // Valid owner create succeeds
  await assertSucceeds(aliceRef.set(validEntry(HOST_UID)));

  // Filtered query matching Kotlin repository succeeds; unfiltered list fails
  await assertSucceeds(bobDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(bobDb.collection("leaderboard").get());

  // Cross-user update and delete denied
  await assertFails(
    bobDb.collection("leaderboard").doc(HOST_UID).update({
      wins: 99,
      gamesPlayed: 101,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceRef.delete());

  // Same-week monotonic update succeeds
  await assertSucceeds(
    aliceRef.update({
      displayName: "Detective Alice",
      gamesPlayed: 6,
      wins: 4,
      losses: 2,
      weeklyWins: 3,
      weekKey: "2026-W52",
      monthlyWins: 4,
      monthKey: "2026-12",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Decrementing wins or weeklyWins within same week fails
  await assertFails(
    aliceRef.update({
      wins: 3,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertFails(
    aliceRef.update({
      weeklyWins: 1,
      weekKey: "2026-W52",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Advancing to a newer UTC week/month allows resetting weeklyWins/monthlyWins
  await assertSucceeds(
    aliceRef.update({
      gamesPlayed: 7,
      wins: 5,
      losses: 2,
      weeklyWins: 1,
      weekKey: "2027-W01",
      monthlyWins: 1,
      monthKey: "2027-01",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regressing period key fails
  await assertFails(
    aliceRef.update({
      weekKey: "2026-W52",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
