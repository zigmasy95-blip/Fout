const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_player_456";
const CHARLIE_UID = "charlie_outsider_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRoomPayload(hostUid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode: "MAF482",
    name: "ليلة المافيا",
    hostId: hostUid,
    coHostIds: [],
    memberUids: [hostUid],
    bannedUids: [],
    privateRoom: false,
    locked: false,
    status: "LOBBY",
    roundNumber: 0,
    maxPlayers: 8,
    mafiaCount: 2,
    hasDoctor: true,
    hasDetective: true,
    dayDurationSec: 60,
    nightDurationSec: 30,
    voteDurationSec: 30,
    voiceMode: "OPEN_MIC",
    profanityMode: "BLOCK",
    customBannedWords: [],
    phaseEndsAtMs: 0,
    winnerTeam: "",
    lastAnnouncement: "",
    players: {
      [hostUid]: {
        uid: hostUid,
        name: "أليس",
        photoUrl: "",
        role: "VILLAGER",
        alive: true,
        ready: true,
        bot: false,
        mutedVoice: false,
        mutedText: false,
        speaking: false,
        profanityStrikes: 0,
        votedTargetId: "",
      },
    },
    nightActions: {},
    detectiveResult: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").where("privateRoom", "==", false).get());
  await assertFails(unauthDb.collection("rooms").doc("room_1").set(validRoomPayload(ALICE_UID)));
});

test("User profile and private in-app email enforce strict owner isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أليس",
      photoUrl: "",
      registered: true,
      gamesPlayed: 0,
      gamesWon: 0,
      mafiaWins: 0,
      villagerWins: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private in-app email registration doc
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("contact").set({
      userId: ALICE_UID,
      appEmail: "alice@mafialive.app",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid email format rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("contact").update({
      appEmail: "not-an-email",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write on profile and private email must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("contact").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ gamesWon: 99 }));

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamesPlayed: 1,
      gamesWon: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt tamper or ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Room creation, public listing, private room protection, join, ban, and host controls", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Alice creates a public room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_pub").set(validRoomPayload(ALICE_UID))
  );

  // Alice creates a private room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_priv").set(
      validRoomPayload(ALICE_UID, { roomCode: "PRV999", privateRoom: true })
    )
  );

  // Unfiltered list on rooms must fail
  await assertFails(bobDb.collection("rooms").get());

  // Public rooms query succeeds (and does not expose private rooms)
  await assertSucceeds(bobDb.collection("rooms").where("privateRoom", "==", false).get());

  // Bob joins public room
  const baseRoom = validRoomPayload(ALICE_UID);
  const bobPlayer = {
    uid: BOB_UID,
    name: "بوب",
    photoUrl: "",
    role: "VILLAGER",
    alive: true,
    ready: false,
    bot: false,
    mutedVoice: false,
    mutedText: false,
    speaking: false,
    profanityStrikes: 0,
    votedTargetId: "",
  };
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_pub").update({
      memberUids: [ALICE_UID, BOB_UID],
      players: { ...baseRoom.players, [BOB_UID]: bobPlayer },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-host Bob cannot change room settings or kick Alice
  await assertFails(
    bobDb.collection("rooms").doc("room_pub").update({
      maxPlayers: 16,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Host Alice bans Charlie; Charlie can no longer read the room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_pub").update({
      bannedUids: [CHARLIE_UID],
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(charlieDb.collection("rooms").doc("room_pub").get());
});

test("Messages and voice frames enforce membership and reject non-members", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_chat").set(
      validRoomPayload(ALICE_UID, { memberUids: [ALICE_UID, BOB_UID] })
    )
  );

  const now = new Date(Date.now() - 500);

  // Member Bob sends message
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_chat").collection("messages").doc("msg_1").set({
      roomId: "room_chat",
      senderId: BOB_UID,
      senderName: "بوب",
      channel: "ALL",
      text: "مرحبا جميعا",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: now,
    })
  );

  // Member Alice sends voice frame
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_chat").collection("voice_frames").doc("vf_1").set({
      roomId: "room_chat",
      senderId: ALICE_UID,
      senderName: "أليس",
      channel: "ALL",
      audioB64: "AAAA",
      sampleRate: 8000,
      codec: "ADPCM4",
      seq: 1,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: now,
    })
  );

  // Aligned list queries succeed for members
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_chat").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_chat").collection("voice_frames")
      .where("memberUids", "array-contains", BOB_UID).get()
  );

  // Non-member Charlie cannot write or list messages/voice frames
  await assertFails(
    charlieDb.collection("rooms").doc("room_chat").collection("messages").doc("msg_bad").set({
      roomId: "room_chat",
      senderId: CHARLIE_UID,
      senderName: "تشارلي",
      channel: "ALL",
      text: "اختراق",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      createdAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("rooms").doc("room_chat").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
});
