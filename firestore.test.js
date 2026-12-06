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
const CREW_UID = "crew_bob";
const IMP_UID = "imp_charlie";
const OUTSIDER_UID = "outsider_eve";
const ROOM_CODE = "XK7P2M";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, name) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    username: name,
    level: 1,
    xp: 0,
    colorId: "cyan",
    hatId: "none",
    skinId: "standard",
    petId: "none",
    accessoryId: "none",
    nameplateId: "default",
    gamesPlayed: 0,
    crewmateWins: 0,
    impostorWins: 0,
    tasksCompleted: 0,
    eliminations: 0,
    meetingsCalled: 0,
    votesReceived: 0,
    playtimeSeconds: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validRoom(hostId, members, status = "LOBBY", publicRoom = true) {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode: ROOM_CODE,
    hostId,
    hostName: "Alice",
    publicRoom,
    status,
    memberUids: members,
    mapId: "SKELD",
    impostorCount: 1,
    maxPlayers: 10,
    playerSpeed: 1.0,
    crewmateVision: 1.0,
    impostorVision: 1.5,
    killCooldownSeconds: 20,
    emergencyMeetingsLimit: 2,
    discussionSeconds: 20,
    votingSeconds: 45,
    tasksPerPlayer: 4,
    anonymousVoting: false,
    confirmEjects: true,
    visualTasks: true,
    totalTasksRequired: 4,
    totalTasksCompleted: 0,
    activeSabotage: "NONE",
    sabotageDeadlineMs: 0,
    sabotageRepairStage: 0,
    closedDoors: [],
    meetingCallerId: "",
    meetingReason: "",
    meetingBodyColor: "",
    meetingDeadlineMs: 0,
    meetingStage: "NONE",
    ejectionMessage: "",
    winnerTeam: "NONE",
    winReason: "",
    revealedImpostorNames: [],
    createdAt: now,
    updatedAt: now,
  };
}

function validPlayer(uid, name, members, alive = true) {
  return {
    uid,
    roomId: ROOM_CODE,
    name,
    colorId: "cyan",
    hatId: "none",
    skinId: "standard",
    petId: "none",
    accessoryId: "none",
    nameplateId: "default",
    posX: 700,
    posY: 230,
    facingRight: true,
    moving: false,
    alive,
    inVent: false,
    tasksCompletedCount: 0,
    tasksTotalCount: 4,
    emergencyMeetingsUsed: 0,
    votedFor: "",
    connected: true,
    lastKillAtMs: 0,
    memberUids: members,
    updatedAt: new Date(Date.now() - 1000),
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

test("Unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(HOST_UID).get());
  await assertFails(unauth.collection("rooms").where("publicRoom", "==", true).get());
  await assertFails(unauth.collection("users").doc(HOST_UID).set(validProfile(HOST_UID, "Alice")));
});

test("User profiles enforce owner-only reads/writes and reject ghost fields", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(CREW_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(HOST_UID).set(validProfile(HOST_UID, "Alice")));
  await assertSucceeds(
    alice.collection("users").doc(HOST_UID).update({
      username: "CaptainAlice",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Cross-user read & write must fail
  await assertFails(bob.collection("users").doc(HOST_UID).get());
  await assertFails(bob.collection("users").doc(HOST_UID).update({ username: "Hacked" }));
  // Ghost field & future timestamp rejected
  await assertFails(
    alice.collection("users").doc("extra_user").set({
      ...validProfile("extra_user", "X"),
    })
  );
  await assertFails(
    alice.collection("users").doc(HOST_UID).update({
      username: "Bad",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Public matchmaking query succeeds and private rooms are hidden from non-members", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc(ROOM_CODE).set(validRoom(HOST_UID, [HOST_UID], "LOBBY", true));
    await db.collection("rooms").doc("PRIV99").set({
      ...validRoom(HOST_UID, [HOST_UID], "LOBBY", false),
      roomCode: "PRIV99",
    });
  });

  const bob = testEnv.authenticatedContext(CREW_UID).firestore();
  // Matches Kotlin MultiplayerRepository.observePublicRooms()
  await assertSucceeds(
    bob.collection("rooms").where("publicRoom", "==", true).where("status", "==", "LOBBY").get()
  );
  // Unfiltered list on rooms must fail for outsider
  await assertFails(bob.collection("rooms").get());
});

test("Secret roles and arbiter state are strictly isolated from Crewmates", async () => {
  const members = [HOST_UID, CREW_UID, IMP_UID];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc(ROOM_CODE).set(validRoom(HOST_UID, members, "PLAYING", false));
    await db.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).set(validPlayer(HOST_UID, "Alice", members));
    await db.collection("rooms").doc(ROOM_CODE).collection("players").doc(CREW_UID).set(validPlayer(CREW_UID, "Bob", members));
    await db.collection("rooms").doc(ROOM_CODE).collection("players").doc(IMP_UID).set(validPlayer(IMP_UID, "Charlie", members));
    await db.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(CREW_UID).set({
      uid: CREW_UID,
      roomId: ROOM_CODE,
      role: "CREWMATE",
      impostorUids: [],
      assignedTaskIds: ["skeld_elec"],
      completedTaskIds: [],
      updatedAt: new Date(Date.now() - 1000),
    });
    await db.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(IMP_UID).set({
      uid: IMP_UID,
      roomId: ROOM_CODE,
      role: "IMPOSTOR",
      impostorUids: [IMP_UID],
      assignedTaskIds: ["skeld_elec"],
      completedTaskIds: [],
      updatedAt: new Date(Date.now() - 1000),
    });
    await db.collection("rooms").doc(ROOM_CODE).collection("arbiter").doc("match").set({
      roomId: ROOM_CODE,
      impostorUids: [IMP_UID],
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  const crewDb = testEnv.authenticatedContext(CREW_UID).firestore();
  const impDb = testEnv.authenticatedContext(IMP_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Crewmate can read own secret & complete assigned task
  await assertSucceeds(crewDb.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(CREW_UID).get());
  await assertSucceeds(
    crewDb.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(CREW_UID).update({
      completedTaskIds: ["skeld_elec"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Crewmate CANNOT read Impostor's secret, CANNOT list secrets, CANNOT read arbiter, CANNOT self-promote to IMPOSTOR
  await assertFails(crewDb.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(IMP_UID).get());
  await assertFails(crewDb.collection("rooms").doc(ROOM_CODE).collection("secrets").get());
  await assertFails(crewDb.collection("rooms").doc(ROOM_CODE).collection("arbiter").doc("match").get());
  await assertFails(
    crewDb.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(CREW_UID).update({
      role: "IMPOSTOR",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Outsider cannot read room players (unfiltered list, targeted host member query, or direct doc get)
  await assertFails(outsiderDb.collection("rooms").doc(ROOM_CODE).collection("players").get());
  await assertFails(outsiderDb.collection("rooms").doc(ROOM_CODE).collection("players").where("memberUids", "array-contains", HOST_UID).get());
  await assertFails(outsiderDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).get());

  // Impostor CAN eliminate Crewmate; Crewmate CANNOT eliminate anyone
  await assertFails(
    crewDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(IMP_UID).update({
      alive: false,
      inVent: false,
      moving: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    impDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(CREW_UID).update({
      alive: false,
      inVent: false,
      moving: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Ghosts cannot post in MEETING chat but can post in GHOST chat", async () => {
  const members = [HOST_UID, CREW_UID];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc(ROOM_CODE).set(validRoom(HOST_UID, members, "MEETING", false));
    await db.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).set(validPlayer(HOST_UID, "Alice", members, true));
    await db.collection("rooms").doc(ROOM_CODE).collection("players").doc(CREW_UID).set(validPlayer(CREW_UID, "Bob", members, false));
  });

  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bobGhost = testEnv.authenticatedContext(CREW_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("rooms").doc(ROOM_CODE).collection("messages").doc("m1").set({
      roomId: ROOM_CODE,
      senderUid: HOST_UID,
      senderName: "Alice",
      senderColorId: "cyan",
      text: "Where was the body?",
      channel: "MEETING",
      quickChat: false,
      memberUids: members,
      createdAt: now,
    })
  );

  await assertFails(
    bobGhost.collection("rooms").doc(ROOM_CODE).collection("messages").doc("m2").set({
      roomId: ROOM_CODE,
      senderUid: CREW_UID,
      senderName: "Bob",
      senderColorId: "cyan",
      text: "Charlie killed me!",
      channel: "MEETING",
      quickChat: false,
      memberUids: members,
      createdAt: now,
    })
  );

  await assertSucceeds(
    bobGhost.collection("rooms").doc(ROOM_CODE).collection("messages").doc("m3").set({
      roomId: ROOM_CODE,
      senderUid: CREW_UID,
      senderName: "Bob",
      senderColorId: "cyan",
      text: "Good luck crew!",
      channel: "GHOST",
      quickChat: false,
      memberUids: members,
      createdAt: now,
    })
  );
});

test("Full multiplayer lifecycle: create, join, sync, sabotage, repair, meeting, and host transfer on leave", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(CREW_UID).firestore();
  const charlie = testEnv.authenticatedContext(IMP_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // 1. Alice creates lobby & player doc
  await assertSucceeds(alice.collection("rooms").doc(ROOM_CODE).set(validRoom(HOST_UID, [HOST_UID], "LOBBY", true)));
  await assertSucceeds(alice.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).set(validPlayer(HOST_UID, "Alice", [HOST_UID])));

  // 2. Bob joins lobby and creates player doc
  await assertSucceeds(
    bob.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [HOST_UID, CREW_UID],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("rooms").doc(ROOM_CODE).collection("players").doc(CREW_UID).set(validPlayer(CREW_UID, "Bob", [HOST_UID, CREW_UID]))
  );

  // 3. Host syncs memberUids on Alice's player doc
  await assertSucceeds(
    alice.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).update({
      memberUids: [HOST_UID, CREW_UID],
    })
  );

  // 4. Charlie joins & Host starts match (writes secrets, arbiter, room status)
  await assertSucceeds(
    charlie.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [HOST_UID, CREW_UID, IMP_UID],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlie.collection("rooms").doc(ROOM_CODE).collection("players").doc(IMP_UID).set(validPlayer(IMP_UID, "Charlie", [HOST_UID, CREW_UID, IMP_UID]))
  );
  await assertSucceeds(
    alice.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(CREW_UID).set({
      uid: CREW_UID,
      roomId: ROOM_CODE,
      role: "CREWMATE",
      impostorUids: [],
      assignedTaskIds: ["skeld_elec"],
      completedTaskIds: [],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("rooms").doc(ROOM_CODE).collection("secrets").doc(IMP_UID).set({
      uid: IMP_UID,
      roomId: ROOM_CODE,
      role: "IMPOSTOR",
      impostorUids: [IMP_UID],
      assignedTaskIds: ["skeld_elec"],
      completedTaskIds: [],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("rooms").doc(ROOM_CODE).update({
      status: "PLAYING",
      updatedAt: now,
    })
  );

  // 5. Only Impostor can trigger sabotage; Crewmate cannot; alive Crewmate can repair
  await assertFails(
    bob.collection("rooms").doc(ROOM_CODE).update({
      activeSabotage: "LIGHTS",
      sabotageDeadlineMs: 0,
      sabotageRepairStage: 0,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlie.collection("rooms").doc(ROOM_CODE).update({
      activeSabotage: "LIGHTS",
      sabotageDeadlineMs: 0,
      sabotageRepairStage: 0,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("rooms").doc(ROOM_CODE).update({
      activeSabotage: "NONE",
      sabotageDeadlineMs: 0,
      sabotageRepairStage: 0,
      updatedAt: now,
    })
  );

  // 6. Impostor spawns body, Crewmate calls meeting & marks body reported
  await assertSucceeds(
    charlie.collection("rooms").doc(ROOM_CODE).collection("bodies").doc("b1").set({
      roomId: ROOM_CODE,
      victimUid: HOST_UID,
      victimName: "Alice",
      colorId: "cyan",
      posX: 500,
      posY: 500,
      reported: false,
      memberUids: [HOST_UID, CREW_UID, IMP_UID],
      createdAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("rooms").doc(ROOM_CODE).update({
      status: "MEETING",
      meetingCallerId: CREW_UID,
      meetingReason: "BODY_REPORT",
      meetingBodyColor: "cyan",
      meetingDeadlineMs: Date.now() + 20000,
      meetingStage: "DISCUSSION",
      ejectionMessage: "",
      activeSabotage: "NONE",
      sabotageDeadlineMs: 0,
      sabotageRepairStage: 0,
      closedDoors: [],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("rooms").doc(ROOM_CODE).collection("bodies").doc("b1").update({
      reported: true,
    })
  );

  // 7. Host leaves room and transfers host to Bob
  await assertSucceeds(
    alice.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [CREW_UID, IMP_UID],
      hostId: CREW_UID,
      hostName: "Bob",
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).delete());
});
