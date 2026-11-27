const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_traveler_1";
const BOB_UID = "bob_traveler_2";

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

test("Unauthenticated users cannot read or write any TourMate collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("groupTrips").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("communityTips").where("moderationStatus", "==", "VISIBLE").get());
  await assertFails(unauthDb.collection("placeCapacity").where("city", "==", "Coimbatore").where("maxCapacity", ">=", 1).get());
});

test("UserProfile: owner can create, update, and delete; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ananya",
      preferredLanguage: "ta",
      budgetTier: "BUDGET",
      hometown: "Coimbatore",
      interests: ["Nature", "Food"],
      personalizationConsent: true,
      seniorFriendlyMode: false,
      largeTextMode: false,
      wheelchairOnlyFilter: false,
      lowBandwidthMode: false,
      voiceEnabled: true,
      onboardingDone: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "hi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner delete succeeds ("Delete My Data")
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("SavedTrip: owner subcollection CRUD & query succeed; cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_cbe_1").set({
      userId: ALICE_UID,
      title: "Coimbatore 6h Layover",
      origin: "RS Puram",
      destination: "Coimbatore",
      destinationLocalName: "கோயம்புத்தூர்",
      mode: "FREE_TIME",
      durationLabel: "6 hours",
      budgetInr: 1200,
      estimatedSpendInr: 850,
      groupSize: 1,
      mustReturnByLabel: "7:15 PM",
      safetyScore: 92,
      summaryText: "Marudhamalai + Annapoorna before night bus",
      stopsSummary: ["Marudhamalai Temple", "Annapoorna Filter Coffee"],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
});

test("GroupTrip & Expenses: member access, voting, terminal lock, and filtered queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("groupTrips").doc("grp_kodai_1").set({
      ownerId: ALICE_UID,
      title: "Kodaikanal Weekend",
      destination: "Kodaikanal",
      inviteCode: "KODAI9",
      commonBudgetInr: 12000,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: ["Ananya", "Karthik"],
      candidatePlaces: ["Coaker's Walk", "Poombarai"],
      candidateVotesSummary: ["Coaker's Walk|1", "Poombarai|0"],
      status: "PLANNING",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered member query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("groupTrips").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("groupTrips").get());

  // Member Bob can vote
  await assertSucceeds(
    bobDb.collection("groupTrips").doc("grp_kodai_1").update({
      candidateVotesSummary: ["Coaker's Walk|1", "Poombarai|1"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can add an expense inside the group
  await assertSucceeds(
    bobDb.collection("groupTrips").doc("grp_kodai_1").collection("expenses").doc("exp_1").set({
      groupTripId: "grp_kodai_1",
      paidByUid: BOB_UID,
      paidByName: "Karthik",
      title: "TNSTC Bus Tickets",
      category: "TRANSPORT",
      amountInr: 900,
      splitCount: 2,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered expenses query succeeds
  await assertSucceeds(
    aliceDb.collection("groupTrips").doc("grp_kodai_1").collection("expenses")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Owner locks group to COMPLETED; subsequent member vote fails
  await assertSucceeds(
    aliceDb.collection("groupTrips").doc("grp_kodai_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("groupTrips").doc("grp_kodai_1").update({
      candidateVotesSummary: ["Coaker's Walk|2"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("PlaceCapacity & CommunityTips: controlled counters and moderated queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("placeCapacity").doc("pollachi_stay_1").set({
      placeId: "pollachi_stay_1",
      city: "Coimbatore",
      placeName: "Pollachi Eco Homestay",
      activeVisitorsCount: 1,
      maxCapacity: 20,
      lastReporterUid: ALICE_UID,
      updatedAt: past,
    })
  );

  // Controlled +1 capacity update succeeds; +5 jump fails
  await assertSucceeds(
    bobDb.collection("placeCapacity").doc("pollachi_stay_1").update({
      activeVisitorsCount: 2,
      lastReporterUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("placeCapacity").doc("pollachi_stay_1").update({
      activeVisitorsCount: 10,
      lastReporterUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Community tip create + helpful upvote + visible query
  await assertSucceeds(
    aliceDb.collection("communityTips").doc("tip_1").set({
      authorUid: ALICE_UID,
      authorName: "Ananya",
      city: "Madurai",
      placeName: "Jigarthanda Stall",
      tipText: "Visit before 8 PM for fresh almond gum batch.",
      helpfulCount: 0,
      reportCount: 0,
      moderationStatus: "VISIBLE",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("communityTips").where("moderationStatus", "==", "VISIBLE").get()
  );
  await assertFails(bobDb.collection("communityTips").get());
  await assertSucceeds(
    bobDb.collection("communityTips").doc("tip_1").update({
      helpfulCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
