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
  await assertFails(unauthDb.collection("profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("calls").where("participantIds", "array-contains", ALICE_UID).get());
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

test("Admin approval gate, blocking, pin/mute prefs, and email spoofing", async () => {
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

  await assertFails(aliceDb.collection("access_requests").get());
  await assertFails(spoofedAdminDb.collection("access_requests").get());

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

  // Alice updates blockedUserIds, App Lock PIN, biometricEnabled, themeColorIndex, and pin/mute/locked/wallpaper chat_prefs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      blockedUserIds: [CHARLIE_UID],
      themeColorIndex: 9,
      appLockEnabled: true,
      biometricEnabled: true,
      appLockPinHash: "sha256_pin_hash",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeColorIndex: 10,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_prefs").doc("cg-room01").set({
      chatId: "cg-room01",
      wallpaperId: "aurora",
      pinned: true,
      muted: true,
      locked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public @id handle, profile photo, and online/last-seen presence", async () => {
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
      avatarImageBase64: "dGVzdF9waG90bw==",
      accentIndex: 0,
      presenceStatus: "online",
      lastActiveAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bobDb.collection("handles").doc("alice_dev").get());
  await assertFails(bobDb.collection("handles").get());

  // UID-indexed live public profile (survives handle renames)
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      handle: "alice_dev",
      displayName: "Alice",
      bio: "Royal Chatgram",
      statusText: "Active",
      avatarEmoji: "👑",
      avatarImageBase64: "dGVzdF9waG90bw==",
      accentIndex: 0,
      presenceStatus: "online",
      lastActiveAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      handle: "alice_royal",
      displayName: "Alice Royal",
      avatarImageBase64: "bmV3X3Bob3Rv",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(bobDb.collection("profiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("profiles").get());
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Chats, media/voice/forward messages, typing, read receipts, group tools, and moments", async () => {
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
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Creator Alice adds Bob to group
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").update({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantHandles: { [ALICE_UID]: "alice_dev", [BOB_UID]: "bob_99" },
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Bob updates typing indicator and sends an audio/image forwarded message
  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").update({
      typingMap: { [BOB_UID]: `Bob|${Date.now()}` },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_voice").set({
      chatId: "cg-room01",
      senderId: BOB_UID,
      senderName: "Bob",
      senderEmoji: "🔥",
      text: "Voice note (0:08)",
      messageType: "audio",
      mediaBase64: "QUFBQQ==",
      fileName: "voice_note.m4a",
      mimeType: "audio/mp4",
      mediaDurationSec: 8,
      forwarded: true,
      edited: false,
      reactions: {},
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1500),
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Alice updates read receipt and clears her unreadCount
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").update({
      lastReadAtByUser: { [ALICE_UID]: new Date(Date.now() - 1000) },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice sets disappearingHours=24, Bob creates a poll with expiresAt, Alice votes & stars
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").update({
      disappearingHours: 24,
      updatedAt: new Date(Date.now() - 950),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_poll").set({
      chatId: "cg-room01",
      senderId: BOB_UID,
      senderName: "Bob",
      senderEmoji: "🔥",
      text: "Weekend meetup time?",
      messageType: "poll",
      pollOptions: ["Saturday 5 PM", "Sunday 11 AM"],
      pollVotes: {},
      starredBy: [],
      expiresAt: new Date(Date.now() + 86400000),
      edited: false,
      reactions: {},
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 900),
      updatedAt: new Date(Date.now() - 900),
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_poll").update({
      pollVotes: { [ALICE_UID]: 1 },
      starredBy: [ALICE_UID],
      hiddenBy: [ALICE_UID],
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Alice sends a view-once photo and a scheduled message; Bob marks view-once viewed
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_vo").set({
      chatId: "cg-room01",
      senderId: ALICE_UID,
      senderName: "Alice",
      senderEmoji: "👑",
      text: "View Once Photo",
      messageType: "image",
      mediaBase64: "QUFBQQ==",
      viewOnce: true,
      viewedBy: [],
      edited: false,
      reactions: {},
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 790),
      updatedAt: new Date(Date.now() - 790),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_vo").update({
      viewedBy: [BOB_UID],
      updatedAt: new Date(Date.now() - 780),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_sched").set({
      chatId: "cg-room01",
      senderId: ALICE_UID,
      senderName: "Alice",
      senderEmoji: "👑",
      text: "Happy morning!",
      messageType: "text",
      scheduledAt: new Date(Date.now() + 3600000),
      edited: false,
      reactions: {},
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 770),
      updatedAt: new Date(Date.now() - 770),
    })
  );

  // Bob edits message text
  await assertSucceeds(
    bobDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_voice").update({
      text: "Voice note fixed",
      edited: true,
      updatedAt: new Date(Date.now() - 750),
    })
  );

  // Photo Moment
  await assertSucceeds(
    aliceDb.collection("moments").doc("mom_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_dev",
      authorEmoji: "👑",
      caption: "Sunset coding",
      moodTag: "Building",
      gradientIndex: 2,
      photoBase64: "aW1hZ2VfZGF0YQ==",
      viewerIds: [ALICE_UID, BOB_UID],
      likedBy: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(charlieDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_voice").get());
  await assertSucceeds(aliceDb.collection("chats").doc("cg-room01").collection("messages").doc("msg_voice").delete());
  await assertSucceeds(aliceDb.collection("chats").doc("cg-room01").delete());
});

test("Voice & Video Call signaling security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      chatId: "dm_alice_bob",
      callerId: ALICE_UID,
      callerName: "Alice",
      callerHandle: "alice_dev",
      calleeId: BOB_UID,
      calleeName: "Bob",
      callType: "video",
      status: "ringing",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Charlie cannot read or hijack the call
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertFails(
    charlieDb.collection("calls").doc("call_1").update({
      status: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice writes WebRTC offer SDP and ICE candidate; Bob answers with SDP + candidate
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").set({
      senderId: ALICE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.2 50000 typ host",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1400),
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").get()
  );

  // Bob answers call, then ends it
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "active",
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      startedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      endedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin Broadcast Announcements: admin-only write, signed-in read", async () => {
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "divaratha702@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(
    aliceDb.collection("announcements").doc("ann_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Fake broadcast",
      body: "Hello",
      priority: "urgent",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("announcements").doc("ann_1").set({
      authorId: ADMIN_UID,
      authorName: "Diva Admin",
      title: "Maintenance Complete",
      body: "Voice & Polls are now live for everyone!",
      priority: "urgent",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("announcements").get());
  await assertFails(unauthDb.collection("announcements").get());
  await assertFails(aliceDb.collection("announcements").doc("ann_1").delete());
  await assertSucceeds(realAdminDb.collection("announcements").doc("ann_1").delete());
});
