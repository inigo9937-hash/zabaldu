const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validCampaignPayload(ownerId = ALICE_UID, overrides = {}) {
  const now = pastTime();
  return {
    ownerId,
    ownerName: "Ainhoa Etxebarria",
    title: "Despensa solidaria de Santutxu",
    summary: "Cestas semanales de alimentos frescos sin comisiones para 45 familias.",
    story: "Organizamos compras directas a baserritarras locales para garantizar alimentos frescos cada semana en nuestro barrio sin ningún tipo de comisión.",
    category: "COMUNIDAD",
    location: "Bilbao",
    coverPreset: "COMMUNITY",
    goalCents: 150000,
    raisedCents: 0,
    supportersCount: 0,
    visibility: "PUBLIC",
    status: "ACTIVE",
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

test("Unauthenticated user: cannot read or write profiles, campaigns, or donations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("campaigns").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("campaigns").doc("camp_1").set(validCampaignPayload(ALICE_UID))
  );
});

test("User profile: owner can create and update own profile; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ainhoa E.",
      bio: "Impulsando redes vecinales",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Apoyo comunitario sin comisiones",
      updatedAt: pastTime(1000),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );
  // Ghost field / immutable createdAt must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );
});

test("Campaigns: create, public query, owner query, owner edit, and reject ghost/id fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice creates public campaign
  await assertSucceeds(
    aliceDb.collection("campaigns").doc("camp_public").set(validCampaignPayload(ALICE_UID))
  );

  // Bob creates paused (private to owner) campaign
  await assertSucceeds(
    bobDb.collection("campaigns").doc("camp_paused").set(
      validCampaignPayload(BOB_UID, { visibility: "PAUSED" })
    )
  );

  // Reject @DocumentId `id` inside body
  await assertFails(
    aliceDb.collection("campaigns").doc("camp_bad_id").set(
      validCampaignPayload(ALICE_UID, { id: "camp_bad_id" })
    )
  );

  // Reject non-zero initial raisedCents
  await assertFails(
    aliceDb.collection("campaigns").doc("camp_spoof").set(
      validCampaignPayload(ALICE_UID, { raisedCents: 5000 })
    )
  );

  // Query alignment: public feed succeeds; Bob's paused campaign excluded; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("campaigns").where("visibility", "==", "PUBLIC").get()
  );
  await assertSucceeds(
    bobDb.collection("campaigns").where("ownerId", "==", BOB_UID).get()
  );
  await assertFails(aliceDb.collection("campaigns").get());
  await assertFails(aliceDb.collection("campaigns").doc("camp_paused").get());

  // Owner edit succeeds; non-owner edit fails
  await assertSucceeds(
    aliceDb.collection("campaigns").doc("camp_public").update({
      title: "Despensa solidaria ampliada",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    bobDb.collection("campaigns").doc("camp_public").update({
      title: "Cambio no autorizado",
      updatedAt: pastTime(500),
    })
  );
});

test("Atomic solidarity donation batch: updates campaign, creates donation & user contribution with 0 fee", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("campaigns").doc("camp_1").set(validCampaignPayload(ALICE_UID))
  );

  // Bob donates 25.00 EUR (2500 cents) atomically across all 3 documents
  const now = pastTime(500);
  const batch = bobDb.batch();
  batch.update(bobDb.collection("campaigns").doc("camp_1"), {
    raisedCents: 2500,
    supportersCount: 1,
    updatedAt: now,
  });
  batch.set(
    bobDb.collection("campaigns").doc("camp_1").collection("donations").doc("don_1"),
    {
      campaignId: "camp_1",
      campaignTitle: "Despensa solidaria de Santutxu",
      donorId: BOB_UID,
      donorName: "Jon Ander",
      anonymousDonor: false,
      amountCents: 2500,
      platformFeeCents: 0,
      message: "Eskerrik asko por esta iniciativa!",
      campaignVisibility: "PUBLIC",
      createdAt: now,
    }
  );
  batch.set(
    bobDb.collection("users").doc(BOB_UID).collection("contributions").doc("don_1"),
    {
      userId: BOB_UID,
      campaignId: "camp_1",
      campaignTitle: "Despensa solidaria de Santutxu",
      amountCents: 2500,
      platformFeeCents: 0,
      message: "Eskerrik asko por esta iniciativa!",
      anonymousDonor: false,
      createdAt: now,
    }
  );
  await assertSucceeds(batch.commit());

  // Query donations aligned with rule
  await assertSucceeds(
    aliceDb
      .collection("campaigns")
      .doc("camp_1")
      .collection("donations")
      .where("campaignVisibility", "==", "PUBLIC")
      .get()
  );

  // Bob queries own contributions
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("contributions").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("contributions").get()
  );

  // Non-zero platformFeeCents must be rejected
  const feeBatch = bobDb.batch();
  feeBatch.update(bobDb.collection("campaigns").doc("camp_1"), {
    raisedCents: 3500,
    supportersCount: 2,
    updatedAt: pastTime(200),
  });
  feeBatch.set(
    bobDb.collection("campaigns").doc("camp_1").collection("donations").doc("don_fee"),
    {
      campaignId: "camp_1",
      campaignTitle: "Despensa solidaria de Santutxu",
      donorId: BOB_UID,
      donorName: "Jon Ander",
      anonymousDonor: false,
      amountCents: 1000,
      platformFeeCents: 50,
      campaignVisibility: "PUBLIC",
      createdAt: pastTime(200),
    }
  );
  await assertFails(feeBatch.commit());

  // Orphaned donation without matching campaign raisedCents increment must fail
  await assertFails(
    bobDb.collection("campaigns").doc("camp_1").collection("donations").doc("don_orphan").set({
      campaignId: "camp_1",
      campaignTitle: "Despensa solidaria de Santutxu",
      donorId: BOB_UID,
      donorName: "Jon Ander",
      anonymousDonor: false,
      amountCents: 1000,
      platformFeeCents: 0,
      campaignVisibility: "PUBLIC",
      createdAt: pastTime(200),
    })
  );

  // Deleting a campaign with donations (> 0 raisedCents) must fail
  await assertFails(aliceDb.collection("campaigns").doc("camp_1").delete());
});

test("Closed campaign: terminal state blocks further edits or donations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("campaigns").doc("camp_close").set(validCampaignPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("campaigns").doc("camp_close").update({
      status: "CLOSED",
      updatedAt: pastTime(400),
    })
  );

  // Reopening or donating to CLOSED campaign must fail
  await assertFails(
    aliceDb.collection("campaigns").doc("camp_close").update({
      status: "ACTIVE",
      updatedAt: pastTime(200),
    })
  );
  await assertFails(
    bobDb.collection("campaigns").doc("camp_close").update({
      raisedCents: 1000,
      supportersCount: 1,
      updatedAt: pastTime(200),
    })
  );
});
