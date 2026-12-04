const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ALICE_UID = "alice_uid_002";
const BOB_UID = "bob_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function userPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: "Player " + uid,
    gamerTag: "RTX_" + uid.slice(0, 6),
    email: uid + "@example.com",
    coinBalance: 25,
    totalEarnedCoins: 0,
    wins: 0,
    losses: 0,
    matchesPlayed: 0,
    role: "PLAYER",
    lastPayoutMatchId: "",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function matchPayload(overrides = {}) {
  const ts = pastDate(5000);
  return {
    publicListing: true,
    tournamentId: "tour_1",
    tournamentTitle: "RTX Arena Cup",
    gameTitle: "BGMI",
    roundName: "Grand Final",
    player1Uid: ALICE_UID,
    player1Name: "Alice",
    player2Uid: BOB_UID,
    player2Name: "Bob",
    player1Score: 0,
    player2Score: 0,
    entryFeeCoins: 50,
    prizeCoins: 250,
    status: "LIVE",
    winnerUid: "",
    winnerName: "",
    endedAtMillis: 0,
    autoPublishAtMillis: 0,
    autoPublishDelaySeconds: 15,
    payoutProcessed: false,
    payoutTransactionId: "",
    paidWinnerUid: "",
    paidCoins: 0,
    payoutVersion: 0,
    verifiedByAdminUid: "",
    correctionNote: "",
    createdAt: ts,
    updatedAt: ts,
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
  await assertFails(unauthDb.collection("tournaments").where("publicListing", "==", true).get());
  await assertFails(unauthDb.collection("matches").where("publicListing", "==", true).get());
  await assertFails(unauthDb.collection("coinTransactions").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("esportsTournaments").get());
});

test("Email spoofing with email_verified=false does not grant admin", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "adevasanta16@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("users").get());
});

test("Player profile creation, PII isolation, and self-minting prevention", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid welcome signup
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(userPayload(ALICE_UID)));

  // Reject self-assigned ADMIN role or inflated coinBalance
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(userPayload(BOB_UID, { role: "ADMIN" }))
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(userPayload(BOB_UID, { coinBalance: 99999 }))
  );

  // Reject cross-user profile read (PII protection)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Reject self coin minting via direct update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 5000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Atomic match end -> auto-publish -> winner coin payout & duplicate prevention", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(userPayload(ALICE_UID, { coinBalance: 500 }));
    await db.collection("users").doc(BOB_UID).set(userPayload(BOB_UID, { coinBalance: 500 }));
    await db.collection("matches").doc("match_1").set(matchPayload());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Participant ends match -> ENDED_PENDING_RESULT
  const now = Date.now();
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").update({
      status: "ENDED_PENDING_RESULT",
      player1Score: 16,
      player2Score: 11,
      winnerUid: ALICE_UID,
      winnerName: "Alice",
      endedAtMillis: now,
      autoPublishAtMillis: now + 15000,
      updatedAt: pastDate(500),
    })
  );

  // Atomic auto-publish + winner coin transfer + ledger entry
  const batch = bobDb.batch();
  batch.update(bobDb.collection("matches").doc("match_1"), {
    status: "RESULT_PUBLISHED",
    winnerUid: ALICE_UID,
    winnerName: "Alice",
    payoutProcessed: true,
    payoutTransactionId: "payout_match_1",
    paidWinnerUid: ALICE_UID,
    paidCoins: 250,
    publishedAt: pastDate(200),
    updatedAt: pastDate(200),
  });
  batch.update(bobDb.collection("users").doc(ALICE_UID), {
    coinBalance: 750,
    totalEarnedCoins: 250,
    wins: 1,
    lastPayoutMatchId: "match_1",
    updatedAt: pastDate(200),
  });
  batch.set(bobDb.collection("coinTransactions").doc("payout_match_1"), {
    userId: ALICE_UID,
    userName: "Alice",
    type: "MATCH_WIN",
    direction: "CREDIT",
    amount: 250,
    balanceAfter: 750,
    matchId: "match_1",
    tournamentId: "tour_1",
    reason: "Auto-payout for RTX Arena Cup",
    performedByUid: BOB_UID,
    idempotencyKey: "payout_match_1",
    createdAt: pastDate(200),
  });
  await assertSucceeds(batch.commit());

  // Duplicate payout attempt MUST FAIL
  const dupBatch = aliceDb.batch();
  dupBatch.update(aliceDb.collection("matches").doc("match_1"), {
    status: "RESULT_PUBLISHED",
    payoutProcessed: true,
    updatedAt: pastDate(100),
  });
  dupBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    coinBalance: 1000,
    totalEarnedCoins: 500,
    wins: 2,
    lastPayoutMatchId: "match_1",
    updatedAt: pastDate(100),
  });
  await assertFails(dupBatch.commit());

  // Non-admin cannot alter published match
  await assertFails(
    aliceDb.collection("matches").doc("match_1").update({
      player2Score: 99,
      updatedAt: pastDate(100),
    })
  );
});

test("Admin coin management, result verification/correction, and immutable ledger", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      email: "admin@rtxbattle.gg",
      grantedAt: pastDate(10000),
    });
    await db.collection("users").doc(ALICE_UID).set(userPayload(ALICE_UID, { coinBalance: 500 }));
    await db.collection("matches").doc("match_2").set(matchPayload({ status: "RESULT_PUBLISHED", winnerUid: ALICE_UID, winnerName: "Alice", payoutProcessed: true, paidWinnerUid: ALICE_UID, paidCoins: 250 }));
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Admin lists all user balances
  await assertSucceeds(adminDb.collection("users").get());
  // Non-admin cannot list all users
  await assertFails(aliceDb.collection("users").get());

  // Admin adds coins + creates immutable ledger entry
  const addBatch = adminDb.batch();
  addBatch.update(adminDb.collection("users").doc(ALICE_UID), {
    coinBalance: 800,
    updatedAt: pastDate(300),
  });
  addBatch.set(adminDb.collection("coinTransactions").doc("adm_credit_1"), {
    userId: ALICE_UID,
    userName: "Alice",
    type: "ADMIN_CREDIT",
    direction: "CREDIT",
    amount: 300,
    balanceAfter: 800,
    matchId: "",
    tournamentId: "",
    reason: "Admin tournament bonus",
    performedByUid: ADMIN_UID,
    idempotencyKey: "adm_credit_1",
    createdAt: pastDate(300),
  });
  await assertSucceeds(addBatch.commit());

  // Admin lists all coin transactions; player lists only their own
  await assertSucceeds(adminDb.collection("coinTransactions").get());
  await assertSucceeds(aliceDb.collection("coinTransactions").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("coinTransactions").get());

  // Admin verifies match result
  await assertSucceeds(
    adminDb.collection("matches").doc("match_2").update({
      status: "VERIFIED",
      verifiedByAdminUid: ADMIN_UID,
      correctionNote: "Verified final scoreboard",
      verifiedAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Coin transactions are strictly immutable
  await assertFails(
    adminDb.collection("coinTransactions").doc("adm_credit_1").update({ amount: 999 })
  );
  await assertFails(
    adminDb.collection("coinTransactions").doc("adm_credit_1").delete()
  );
});

test("Client query alignment: public tournaments & matches", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("tournaments").doc("t1").set({
      publicListing: true,
      title: "Valorant Mobile Cup",
      gameTitle: "Valorant Mobile",
      format: "1v1 Duel",
      entryFeeCoins: 50,
      prizePoolCoins: 250,
      maxPlayers: 16,
      registeredCount: 1,
      participantUids: [ALICE_UID],
      status: "OPEN",
      autoPublishSeconds: 15,
      createdByUid: ADMIN_UID,
      startsAtMillis: Date.now() + 60000,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("tournaments").where("publicListing", "==", true).get());
  await assertFails(bobDb.collection("tournaments").get());
  await assertSucceeds(bobDb.collection("matches").where("publicListing", "==", true).get());
  await assertFails(bobDb.collection("matches").get());
});

test("Multi-map Free Fire MAX tournament: only Admin can publish results & distribute TOURNAMENT_WIN coins", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      email: "admin@rtxbattle.gg",
      grantedAt: pastDate(10000),
    });
    await db.collection("users").doc(ALICE_UID).set(userPayload(ALICE_UID, { coinBalance: 500 }));
    await db.collection("tournaments").doc("ff_tour_1").set({
      publicListing: true,
      title: "Free Fire MAX Series",
      gameTitle: "Free Fire MAX",
      format: "Squad",
      mode: "Squad",
      selectedMaps: ["Solara", "Bermuda", "NexTerra"],
      mapConfigs: [
        { mapName: "Solara", orderIndex: 0, roomId: "991100", roomPassword: "RTX1", resultsEntered: false, entries: [] },
        { mapName: "Bermuda", orderIndex: 1, roomId: "991101", roomPassword: "RTX2", resultsEntered: false, entries: [] },
        { mapName: "NexTerra", orderIndex: 2, roomId: "991102", roomPassword: "RTX3", resultsEntered: false, entries: [] }
      ],
      leaderboard: [],
      participantNames: { [ALICE_UID]: "Alice" },
      resultsPublished: false,
      resultsPublishedAtMillis: 0,
      rewardDistributionStatus: "NOT_STARTED",
      paidWinnerUids: [],
      rewardVerifiedAtMillis: 0,
      entryFeeCoins: 50,
      prizePoolCoins: 1000,
      maxPlayers: 12,
      registeredCount: 1,
      participantUids: [ALICE_UID],
      status: "OPEN",
      autoPublishSeconds: 15,
      createdByUid: ADMIN_UID,
      startsAtMillis: Date.now() + 60000,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Non-admin CANNOT publish tournament results or forge TOURNAMENT_WIN transaction
  await assertFails(
    aliceDb.collection("tournaments").doc("ff_tour_1").update({
      resultsPublished: true,
      status: "COMPLETED",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    aliceDb.collection("coinTransactions").doc("tour_payout_ff_tour_1_" + ALICE_UID).set({
      userId: ALICE_UID,
      userName: "Alice",
      type: "TOURNAMENT_WIN",
      direction: "CREDIT",
      amount: 1000,
      balanceAfter: 1500,
      matchId: "",
      tournamentId: "ff_tour_1",
      reason: "Forged tournament win",
      performedByUid: ALICE_UID,
      idempotencyKey: "tour_payout_ff_tour_1_" + ALICE_UID,
      createdAt: pastDate(200),
    })
  );

  // Admin CAN publish results & atomically distribute TOURNAMENT_WIN coins
  await assertSucceeds(
    adminDb.collection("tournaments").doc("ff_tour_1").update({
      status: "COMPLETED",
      resultsPublished: true,
      resultsPublishedAtMillis: Date.now(),
      rewardDistributionStatus: "VERIFIED_COMPLETED",
      paidWinnerUids: [ALICE_UID],
      rewardVerifiedAtMillis: Date.now(),
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    adminDb.collection("coinTransactions").doc("tour_payout_ff_tour_1_" + ALICE_UID).set({
      userId: ALICE_UID,
      userName: "Alice",
      type: "TOURNAMENT_WIN",
      direction: "CREDIT",
      amount: 1000,
      balanceAfter: 1500,
      matchId: "",
      tournamentId: "ff_tour_1",
      reason: "Rank #1 reward for Free Fire MAX Series",
      performedByUid: ADMIN_UID,
      idempotencyKey: "tour_payout_ff_tour_1_" + ALICE_UID,
      createdAt: pastDate(100),
    })
  );
});

test("Registration bonus is 25 coins once per user and unpublished/deleted tournaments are hidden from players", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      email: "admin@rtxbattle.gg",
      grantedAt: pastDate(10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Player receives 25-coin welcome transaction once; duplicate/inflated bonus fails
  await assertSucceeds(
    aliceDb.collection("coinTransactions").doc("welcome_" + ALICE_UID).set({
      userId: ALICE_UID,
      userName: "Alice",
      type: "WELCOME_BONUS",
      direction: "CREDIT",
      amount: 25,
      balanceAfter: 25,
      matchId: "",
      tournamentId: "",
      reason: "Registration Bonus",
      performedByUid: ALICE_UID,
      idempotencyKey: "welcome_" + ALICE_UID,
      createdAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("coinTransactions").doc("welcome_" + ALICE_UID).set({
      userId: ALICE_UID,
      userName: "Alice",
      type: "WELCOME_BONUS",
      direction: "CREDIT",
      amount: 25,
      balanceAfter: 50,
      matchId: "",
      tournamentId: "",
      reason: "Registration Bonus",
      performedByUid: ALICE_UID,
      idempotencyKey: "welcome_" + ALICE_UID,
      createdAt: pastDate(200),
    })
  );

  // Non-admin CANNOT create tournaments
  await assertFails(
    aliceDb.collection("tournaments").doc("rogue_t1").set({
      publicListing: true,
      title: "Player Rogue Cup",
      gameTitle: "Free Fire MAX",
      format: "Solo",
      entryFeeCoins: 0,
      prizePoolCoins: 100,
      maxPlayers: 16,
      registeredCount: 0,
      participantUids: [],
      status: "OPEN",
      autoPublishSeconds: 15,
      createdByUid: ALICE_UID,
      startsAtMillis: Date.now() + 60000,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Admin creates an UNPUBLISHED draft tournament (publicListing: false)
  await assertSucceeds(
    adminDb.collection("tournaments").doc("draft_t1").set({
      publicListing: false,
      title: "Admin Draft Cup",
      gameTitle: "Free Fire MAX",
      format: "Squad",
      mode: "Squad",
      selectedMaps: ["Solara", "Bermuda"],
      entryFeeCoins: 25,
      prizePoolCoins: 500,
      maxPlayers: 16,
      registeredCount: 0,
      participantUids: [],
      status: "OPEN",
      autoPublishSeconds: 15,
      createdByUid: ADMIN_UID,
      startsAtMillis: Date.now() + 60000,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Player CANNOT read unpublished draft; Admin CAN list it
  await assertFails(aliceDb.collection("tournaments").doc("draft_t1").get());
  await assertSucceeds(adminDb.collection("tournaments").get());

  // Admin publishes tournament -> player can list it; Admin unpublishes/deletes -> hidden again
  await assertSucceeds(
    adminDb.collection("tournaments").doc("draft_t1").update({
      publicListing: true,
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(aliceDb.collection("tournaments").doc("draft_t1").get());
  await assertSucceeds(adminDb.collection("tournaments").doc("draft_t1").delete());
});

test("Esports tournaments: only Admin can create/edit/update status/publish scores; players can read", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      email: "admin@rtxbattle.gg",
      grantedAt: pastDate(10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const esportsPayload = {
    tournamentName: "RTX Esports Major",
    team1Name: "Team Phoenix",
    team2Name: "Cyber Wolves",
    team1Logo: "crest:phoenix",
    team2Logo: "crest:wolf",
    matchFormat: "BO3",
    selectedMap: "Bermuda",
    matchDate: "2026-12-12",
    matchTime: "8:00 PM IST",
    entryDetails: "Pro Invite • Free Entry",
    prizePool: "5,000 Coins",
    status: "UPCOMING",
    team1Score: 0,
    team2Score: 0,
    winnerTeamName: "",
    resultsPublished: false,
    createdByUid: ADMIN_UID,
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  };

  // Non-admin CANNOT create esports match
  await assertFails(
    aliceDb.collection("esportsTournaments").doc("esp_1").set({
      ...esportsPayload,
      createdByUid: ALICE_UID,
    })
  );

  // Admin creates esports match
  await assertSucceeds(adminDb.collection("esportsTournaments").doc("esp_1").set(esportsPayload));

  // Signed-in player CAN read and list esports matches
  await assertSucceeds(aliceDb.collection("esportsTournaments").get());
  await assertSucceeds(aliceDb.collection("esportsTournaments").doc("esp_1").get());

  // Non-admin CANNOT update status, scores, or delete
  await assertFails(
    aliceDb.collection("esportsTournaments").doc("esp_1").update({
      status: "LIVE",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(adminDb.collection("esportsTournaments").doc("esp_1").update({ matchFormat: "BO9" }));
  await assertFails(aliceDb.collection("esportsTournaments").doc("esp_1").delete());

  // Admin updates teams, status -> LIVE, then enters final scores, winner, and publishes results
  await assertSucceeds(
    adminDb.collection("esportsTournaments").doc("esp_1").update({
      status: "LIVE",
      team2Name: "Shadow Vipers",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb.collection("esportsTournaments").doc("esp_1").update({
      status: "COMPLETED",
      team1Score: 2,
      team2Score: 1,
      winnerTeamName: "Team Phoenix",
      resultsPublished: true,
      updatedAt: pastDate(100),
    })
  );

  // Admin can delete esports match
  await assertSucceeds(adminDb.collection("esportsTournaments").doc("esp_1").delete());
});
