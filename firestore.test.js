const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_0";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("access_requests").get());
  await assertFails(unauthDb.collection("handles").doc("alice").get());
  await assertFails(unauthDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice",
      role: "member",
      approvalStatus: "pending",
      notificationsEnabled: true,
      darkThemeEnabled: true,
      appLockEnabled: false,
      appLockPinHash: "",
      lockOnBackground: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Admin approval gate & email spoofing test", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: "divaratha702@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "divaratha702@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Alice cannot self-approve or claim admin role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice_dev",
      role: "admin",
      approvalStatus: "approved",
      notificationsEnabled: true,
      darkThemeEnabled: true,
      appLockEnabled: false,
      appLockPinHash: "",
      lockOnBackground: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid member creation starts pending
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice_dev",
      role: "member",
      approvalStatus: "pending",
      notificationsEnabled: true,
      darkThemeEnabled: true,
      appLockEnabled: false,
      appLockPinHash: "",
      lockOnBackground: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("access_requests").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice_dev",
      passcodeHash: "hash123",
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice cannot list access_requests or self-approve
  await assertFails(aliceDb.collection("access_requests").get());
  await assertFails(
    aliceDb.collection("access_requests").doc(ALICE_UID).update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unverified email spoof cannot act as admin
  await assertFails(spoofedAdminDb.collection("access_requests").get());
  await assertFails(
    spoofedAdminDb.collection("access_requests").doc(ALICE_UID).update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin can list requests and approve Alice
  await assertSucceeds(realAdminDb.collection("access_requests").get());
  await assertSucceeds(
    realAdminDb.collection("access_requests").doc(ALICE_UID).update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("users").doc(ALICE_UID).update({
      approvalStatus: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can configure App Lock PIN & per-chat wallpaper
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      appLockEnabled: true,
      appLockPinHash: "sha256_pin_hash",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_prefs").doc("cg-room01").set({
      chatId: "cg-room01",
      wallpaperId: "aurora",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public @id handle & Instagram-style online/last-seen presence", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("handles").doc("alice_dev").set({
      userId: ALICE_UID,
      handle: "alice_dev",
      displayName: "Alice",
      bio: "Royal Chatgram",
      statusText: "Active",
      avatarEmoji: "👑",
      accentIndex: 0,
      presenceStatus: "online",
      lastActiveAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("handles").doc("alice_dev").update({
      presenceStatus: "offline",
      lastActiveAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(bobDb.collection("handles").doc("alice_dev").get());
  await assertFails(bobDb.collection("handles").get());
});

test("Chats, WhatsApp-style message edit, reactions, clear all messages, and delete chat", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").set({
      title: "VIP Lounge",
      roomType: "group",
      createdBy: ALICE_UID,
      participantIds: [ALICE_UID],
      participantNames: { [ALICE_UID]: "Alice" },
      participantHandles: { [ALICE_UID]: "alice_dev" },
      joinableByCode: true,
      inviteCode: "cg-room01",
      subtitle: "Private",
      lastMessageText: "Welcome!",
      lastMessageSenderName: "Alice",
      lastMessageAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").update({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantHandles: { [ALICE_UID]: "alice_dev", [BOB_UID]: "bob_99" },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob sends a message (edited must start false)
  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_1").set({
      chatId: "cg-room01",
      senderId: BOB_UID,
      senderName: "Bob",
      senderEmoji: "🔥",
      text: "Hello typo!",
      edited: false,
      reactions: {},
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1500),
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Bob edits his message text (WhatsApp-style edit)
  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_1").update({
      text: "Hello fixed!",
      edited: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot edit Bob's message text, only reactions
  await assertFails(
    aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_1").update({
      reactions: { [ALICE_UID]: "❤️" },
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Charlie still blocked
  await assertFails(charlieDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_1").get());

  // Clear all messages & delete room
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_1").delete()
  );
  await assertSucceeds(aliceDb.collection("chats").doc("cg-room01").delete());
});
