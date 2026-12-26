const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const P1 = "player_1";
const P2 = "player_2";
const P3 = "player_3";
const P4 = "player_4";
const OUTSIDER = "outsider_99";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeDeck52() {
  const suits = ["SPADES", "HEARTS", "DIAMONDS", "CLUBS"];
  const ranks = ["TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT", "NINE", "TEN", "JACK", "QUEEN", "KING", "ACE"];
  const deck = [];
  for (const s of suits) for (const r of ranks) deck.push(`${s}_${r}`);
  return deck;
}

function makeWaitingRoom(hostUid, created) {
  return {
    hostUid,
    status: "waiting",
    playerUids: [hostUid],
    playerNames: { [hostUid]: "Player 1" },
    playerInitials: { [hostUid]: "P" },
    roundNumber: 1,
    dealtDeck: [],
    readyUids: [],
    arrangedHands: {},
    scores: { [hostUid]: 0 },
    createdAt: created,
    updatedAt: created,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or create pro_rooms", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("pro_rooms").where("status", "==", "waiting").get());
  await assertFails(unauth.collection("pro_rooms").doc("room_1").set(makeWaitingRoom(P1, now)));
});

test("Full 4-player join flow transitions status to playing with 52-card deck", async () => {
  const created = new Date(Date.now() - 10000);
  const db1 = testEnv.authenticatedContext(P1).firestore();
  const db2 = testEnv.authenticatedContext(P2).firestore();
  const db3 = testEnv.authenticatedContext(P3).firestore();
  const db4 = testEnv.authenticatedContext(P4).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER).firestore();

  // P1 creates waiting room
  await assertSucceeds(db1.collection("pro_rooms").doc("room_match").set(makeWaitingRoom(P1, created)));

  // Waiting rooms query matches Kotlin client filter
  await assertSucceeds(db2.collection("pro_rooms").where("status", "==", "waiting").get());
  // Unfiltered list must fail
  await assertFails(db2.collection("pro_rooms").get());

  // P2 joins
  await assertSucceeds(
    db2.collection("pro_rooms").doc("room_match").update({
      playerUids: [P1, P2],
      playerNames: { [P1]: "Player 1", [P2]: "Player 2" },
      playerInitials: { [P1]: "P", [P2]: "P" },
      scores: { [P1]: 0, [P2]: 0 },
      updatedAt: new Date(Date.now() - 8000),
    })
  );

  // P3 joins
  await assertSucceeds(
    db3.collection("pro_rooms").doc("room_match").update({
      playerUids: [P1, P2, P3],
      playerNames: { [P1]: "Player 1", [P2]: "Player 2", [P3]: "Player 3" },
      playerInitials: { [P1]: "P", [P2]: "P", [P3]: "P" },
      scores: { [P1]: 0, [P2]: 0, [P3]: 0 },
      updatedAt: new Date(Date.now() - 6000),
    })
  );

  // P4 joins and starts the game atomically
  await assertSucceeds(
    db4.collection("pro_rooms").doc("room_match").update({
      playerUids: [P1, P2, P3, P4],
      playerNames: { [P1]: "Player 1", [P2]: "Player 2", [P3]: "Player 3", [P4]: "Player 4" },
      playerInitials: { [P1]: "P", [P2]: "P", [P3]: "P", [P4]: "P" },
      scores: { [P1]: 0, [P2]: 0, [P3]: 0, [P4]: 0 },
      status: "playing",
      dealtDeck: makeDeck52(),
      readyUids: [],
      arrangedHands: {},
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Outsider cannot read or tamper once playing
  await assertFails(outsiderDb.collection("pro_rooms").doc("room_match").get());
  await assertFails(
    outsiderDb.collection("pro_rooms").doc("room_match").update({
      readyUids: [OUTSIDER],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member submits READY hand
  const hand13 = makeDeck52().slice(0, 13);
  await assertSucceeds(
    db2.collection("pro_rooms").doc("room_match").update({
      readyUids: [P2],
      arrangedHands: { [P2]: hand13 },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Non-host cannot advance round
  await assertFails(
    db2.collection("pro_rooms").doc("room_match").update({
      roundNumber: 2,
      dealtDeck: makeDeck52(),
      readyUids: [],
      arrangedHands: {},
      scores: { [P1]: 100, [P2]: 80, [P3]: 90, [P4]: 90 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host finishes match (terminal state locked afterwards)
  await assertSucceeds(
    db1.collection("pro_rooms").doc("room_match").update({
      status: "finished",
      championUid: P1,
      scores: { [P1]: 1010, [P2]: 800, [P3]: 700, [P4]: 600 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    db1.collection("pro_rooms").doc("room_match").update({
      roundNumber: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Betting room supports roomType/betUsdt, blocks tampering, and fills 3/4 -> 4/4", async () => {
  const created = new Date(Date.now() - 10000);
  const db1 = testEnv.authenticatedContext(P1).firestore();
  const db2 = testEnv.authenticatedContext(P2).firestore();
  const db3 = testEnv.authenticatedContext(P3).firestore();
  const db4 = testEnv.authenticatedContext(P4).firestore();

  const betRoom = {
    ...makeWaitingRoom(P1, created),
    roomType: "bet",
    betUsdt: 1.0,
  };

  // Valid bet room creation succeeds (including $0.25) and explicit free room succeeds
  await assertSucceeds(db1.collection("pro_rooms").doc("bet_room_1").set(betRoom));
  await assertSucceeds(db1.collection("pro_rooms").doc("bet_room_quarter").set({ ...betRoom, betUsdt: 0.25 }));
  await assertSucceeds(db1.collection("pro_rooms").doc("free_room_1").set({ ...makeWaitingRoom(P1, created), roomType: "free", betUsdt: 0 }));

  // Invalid roomType or betUsdt > 10 fails
  await assertFails(
    db1.collection("pro_rooms").doc("bad_type").set({ ...betRoom, roomType: "vip" })
  );
  await assertFails(
    db1.collection("pro_rooms").doc("bad_stake").set({ ...betRoom, betUsdt: 50 })
  );

  // Tampering with betUsdt after creation fails
  await assertFails(
    db2.collection("pro_rooms").doc("bet_room_1").update({
      betUsdt: 0.5,
      updatedAt: new Date(Date.now() - 8000),
    })
  );

  // P2 and P3 join, P4 fills 3/4 -> 4/4 and transitions to playing
  await assertSucceeds(
    db2.collection("pro_rooms").doc("bet_room_1").update({
      playerUids: [P1, P2],
      playerNames: { [P1]: "Player 1", [P2]: "Player 2" },
      playerInitials: { [P1]: "P", [P2]: "P" },
      scores: { [P1]: 0, [P2]: 0 },
      updatedAt: new Date(Date.now() - 7000),
    })
  );
  await assertSucceeds(
    db3.collection("pro_rooms").doc("bet_room_1").update({
      playerUids: [P1, P2, P3],
      playerNames: { [P1]: "Player 1", [P2]: "Player 2", [P3]: "Player 3" },
      playerInitials: { [P1]: "P", [P2]: "P", [P3]: "P" },
      scores: { [P1]: 0, [P2]: 0, [P3]: 0 },
      updatedAt: new Date(Date.now() - 6000),
    })
  );
  await assertSucceeds(
    db4.collection("pro_rooms").doc("bet_room_1").update({
      playerUids: [P1, P2, P3, P4],
      playerNames: { [P1]: "Player 1", [P2]: "Player 2", [P3]: "Player 3", [P4]: "Player 4" },
      playerInitials: { [P1]: "P", [P2]: "P", [P3]: "P", [P4]: "P" },
      scores: { [P1]: 0, [P2]: 0, [P3]: 0, [P4]: 0 },
      status: "playing",
      dealtDeck: makeDeck52(),
      readyUids: [],
      arrangedHands: {},
      updatedAt: new Date(Date.now() - 4000),
    })
  );
});

test("Lobby notice is readable by signed-in players and writable only by verified admin", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const playerDb = testEnv.authenticatedContext(P1, {
    email: "player1@gmail.com",
    email_verified: true,
  }).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("admin_unverified", {
    email: "amirakash8@gmail.com",
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "amirakash8@gmail.com",
    email_verified: true,
  }).firestore();

  const noticePayload = {
    text: "আজ রাত ৯টায় টুর্নামেন্ট শুরু হবে!",
    updatedBy: "admin_uid",
    updatedAt: new Date(Date.now() - 2000),
  };

  // Non-admin & unverified admin cannot publish notice
  await assertFails(unauth.collection("app_config").doc("lobby_notice").set(noticePayload));
  await assertFails(playerDb.collection("app_config").doc("lobby_notice").set({ ...noticePayload, updatedBy: P1 }));
  await assertFails(unverifiedAdminDb.collection("app_config").doc("lobby_notice").set({ ...noticePayload, updatedBy: "admin_unverified" }));

  // Verified admin can publish valid notice, cannot exceed 200 chars
  await assertFails(adminDb.collection("app_config").doc("lobby_notice").set({ ...noticePayload, text: "a".repeat(201) }));
  await assertSucceeds(adminDb.collection("app_config").doc("lobby_notice").set(noticePayload));

  // Signed-in player can get lobby_notice, unauthenticated cannot, list disallowed
  await assertSucceeds(playerDb.collection("app_config").doc("lobby_notice").get());
  await assertFails(unauth.collection("app_config").doc("lobby_notice").get());
  await assertFails(playerDb.collection("app_config").get());

  // Verified admin can clear notice with empty string
  await assertSucceeds(
    adminDb.collection("app_config").doc("lobby_notice").update({
      text: "",
      updatedBy: "admin_uid",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Delete is blocked
  await assertFails(adminDb.collection("app_config").doc("lobby_notice").delete());
});

test("Room chat messages are readable/creatable only by room members and strictly validated", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("pro_rooms").doc("chat_room_1").set({
      ...makeWaitingRoom(P1, created),
      status: "playing",
      playerUids: [P1, P2, P3, P4],
      playerNames: { [P1]: "P1", [P2]: "P2", [P3]: "P3", [P4]: "P4" },
      playerInitials: { [P1]: "P", [P2]: "P", [P3]: "P", [P4]: "P" },
      scores: { [P1]: 0, [P2]: 0, [P3]: 0, [P4]: 0 },
      dealtDeck: makeDeck52(),
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  const db1 = testEnv.authenticatedContext(P1).firestore();
  const db2 = testEnv.authenticatedContext(P2).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER).firestore();

  const msgCol1 = db1.collection("pro_rooms").doc("chat_room_1").collection("messages");
  const msgCol2 = db2.collection("pro_rooms").doc("chat_room_1").collection("messages");
  const outsiderCol = outsiderDb.collection("pro_rooms").doc("chat_room_1").collection("messages");
  const unauthCol = unauth.collection("pro_rooms").doc("chat_room_1").collection("messages");

  const validMsg = {
    senderUid: P1,
    senderName: "Player 1",
    text: "সবাইকে শুভকামনা!",
    createdAt: new Date(Date.now() - 2000),
  };

  // Room members can query empty messages subcollection and send valid message
  await assertSucceeds(msgCol1.orderBy("createdAt", "desc").limit(50).get());
  await assertSucceeds(msgCol1.doc("msg_1").set(validMsg));
  await assertSucceeds(msgCol2.orderBy("createdAt", "desc").limit(50).get());

  // Unauthenticated and outsiders cannot read or send messages
  await assertFails(unauthCol.get());
  await assertFails(unauthCol.doc("msg_unauth").set(validMsg));
  await assertFails(outsiderCol.get());
  await assertFails(outsiderCol.doc("msg_out").set({ ...validMsg, senderUid: OUTSIDER }));

  // Spoofed senderUid, empty text, oversized text, extra keys, future timestamp rejected
  await assertFails(msgCol2.doc("msg_spoof").set({ ...validMsg, senderUid: P1 }));
  await assertFails(msgCol1.doc("msg_empty").set({ ...validMsg, text: "" }));
  await assertFails(msgCol1.doc("msg_long").set({ ...validMsg, text: "x".repeat(161) }));
  await assertFails(msgCol1.doc("msg_extra").set({ ...validMsg, id: "msg_extra" }));
  await assertFails(msgCol1.doc("msg_future").set({ ...validMsg, createdAt: new Date(Date.now() + 60000) }));

  // Messages are immutable (no update or delete)
  await assertFails(msgCol1.doc("msg_1").update({ text: "Edited" }));
  await assertFails(msgCol1.doc("msg_1").delete());
});
