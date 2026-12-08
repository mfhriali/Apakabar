const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = () => new Date(Date.now() - 5000);
const recentTime = () => new Date(Date.now() - 1000);
const futureTime = () => new Date(Date.now() + 60000);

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users_public").where("discoverable", "==", true).get());
  await assertFails(unauth.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("statuses").where("active", "==", true).get());
  await assertFails(unauth.collection("calls").where("participantUids", "array-contains", ALICE_UID).get());
});

test("Private user profile enforces strict owner isolation and rejects PII leaks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      darkModeEnabled: false,
      readReceiptsEnabled: true,
      notificationsEnabled: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Bob cannot read or update Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: recentTime(),
    })
  );

  // Alice can update allowed preferences, but cannot mutate email or createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkModeEnabled: true,
      updatedAt: recentTime(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "spoof@example.com",
      updatedAt: recentTime(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: recentTime(),
      updatedAt: recentTime(),
    })
  );
});

test("Public directory profile allows filtered discovery and protects ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice",
      about: "Ada di Apakabar",
      avatarIndex: 2,
      onlineStatus: "online",
      discoverable: true,
      lastSeenAt: t,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Filtered discovery succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("users_public").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("users_public").get());

  // Bob cannot overwrite Alice's public profile
  await assertFails(
    bobDb.collection("users_public").doc(ALICE_UID).update({
      about: "Hijacked",
      updatedAt: recentTime(),
    })
  );

  // Reject ghost field `id` or future timestamp
  await assertFails(
    bobDb.collection("users_public").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob",
      about: "Hi",
      avatarIndex: 1,
      onlineStatus: "online",
      discoverable: true,
      lastSeenAt: t,
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertFails(
    bobDb.collection("users_public").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob",
      about: "Hi",
      avatarIndex: 1,
      onlineStatus: "online",
      discoverable: true,
      lastSeenAt: futureTime(),
      createdAt: t,
      updatedAt: t,
    })
  );
});

test("Chat threads & messages enforce membership, atomic batch creation, reactions, and soft delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const chatId = `dm_${ALICE_UID}_${BOB_UID}`;
  const t = pastTime();

  // Create chat thread
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      chatType: "direct",
      title: "",
      groupAbout: "",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      lastMessageType: "text",
      lastMessageAt: t,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      createdAt: t,
      updatedAt: t,
    })
  );

  // Member query succeeds; unfiltered query fails; Charlie denied
  await assertSucceeds(bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(bobDb.collection("chats").get());
  await assertFails(charlieDb.collection("chats").doc(chatId).get());

  // Atomic batch write: create message + update chat summary
  const batch = aliceDb.batch();
  const msgRef = aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_001");
  const chatRef = aliceDb.collection("chats").doc(chatId);
  const now = recentTime();
  batch.set(msgRef, {
    chatId,
    senderId: ALICE_UID,
    senderName: "Alice",
    memberUids: [ALICE_UID, BOB_UID],
    text: "Halo Bob, apa kabar?",
    messageType: "text",
    readBy: [ALICE_UID],
    reactions: {},
    deletedFlag: false,
    createdAt: now,
    updatedAt: now,
  });
  batch.update(chatRef, {
    lastMessageText: "Halo Bob, apa kabar?",
    lastMessageSenderId: ALICE_UID,
    lastMessageSenderName: "Alice",
    lastMessageType: "text",
    lastMessageAt: now,
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Member lists messages with filter; Charlie denied
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Bob marks read & reacts
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").update({
      readBy: [ALICE_UID, BOB_UID],
      reactions: { [BOB_UID]: "👍" },
      updatedAt: recentTime(),
    })
  );

  // Bob cannot soft-delete Alice's message; Alice can
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").update({
      deletedFlag: true,
      text: "Pesan ini telah dihapus",
      updatedAt: recentTime(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").update({
      deletedFlag: true,
      text: "Pesan ini telah dihapus",
      updatedAt: recentTime(),
    })
  );
});

test("Statuses and Call Logs enforce ownership, viewer updates, and participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const t = pastTime();

  // Status creation & viewing
  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorAvatarIndex: 0,
      caption: "Selamat pagi semuanya!",
      backgroundHex: "#075E54",
      viewedBy: [ALICE_UID],
      active: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(bobDb.collection("statuses").where("active", "==", true).get());
  await assertFails(bobDb.collection("statuses").get());
  await assertSucceeds(
    bobDb.collection("statuses").doc("status_1").update({
      viewedBy: [ALICE_UID, BOB_UID],
      updatedAt: recentTime(),
    })
  );
  await assertFails(
    bobDb.collection("statuses").doc("status_1").update({
      caption: "Edited by Bob",
      updatedAt: recentTime(),
    })
  );

  // Call logs
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "video",
      callState: "ringing",
      durationSeconds: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      callState: "ended",
      durationSeconds: 45,
      updatedAt: recentTime(),
    })
  );
});
