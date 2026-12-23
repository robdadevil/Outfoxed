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
