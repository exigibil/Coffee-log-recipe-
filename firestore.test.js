const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_barista";
const BOB_UID = "bob_barista";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sampleCoffee(id, extra = {}) {
  return {
    id,
    roaster: "Guido",
    name: "Aroresa",
    originCountry: "Ethiopia",
    originZone: "Sidama",
    origin: "Ethiopia · Sidama",
    process: "Washed",
    variety: "Heirloom",
    notes: "Papaya",
    digitalPassportUrl: "https://roaster.example.com/passport/aroresa?lot=2026",
    ...extra,
  };
}

function samplePublicRecipe(id, authorId, extra = {}) {
  return {
    id,
    authorId,
    authorName: "Alice",
    coffeeName: "Acalem",
    roaster: "Dropshoot",
    origin: "Ethiopia · Guji",
    dose: "18.2",
    yieldMl: "40",
    time: "28",
    isPublic: true,
    starCount: 0,
    createdAt: 1700000000000,
    updatedAt: 1700000000000,
    ...extra,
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

test("Unauthenticated caller is denied reading and writing coffees and public_recipes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("coffees").get()
  );
  await assertFails(
    unauthDb.collection("public_recipes").where("isPublic", "==", true).get()
  );
  await assertFails(
    unauthDb.collection("public_recipes").doc("r1").set(samplePublicRecipe("r1", ALICE_UID))
  );
});

test("User coffee accepts valid https digitalPassportUrl and rejects javascript URL", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("coffees")
      .doc("c1")
      .set(sampleCoffee("c1"))
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("coffees")
      .doc("c2")
      .set(sampleCoffee("c2", { digitalPassportUrl: "javascript:alert(1)" }))
  );

  // Cross-user isolation
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("coffees").doc("c1").get()
  );
});

test("Public recipe create must start at starCount 0 and matches query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Forging initial stars fails
  await assertFails(
    aliceDb
      .collection("public_recipes")
      .doc("rec_bad")
      .set(samplePublicRecipe("rec_bad", ALICE_UID, { starCount: 99 }))
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb
      .collection("public_recipes")
      .doc("rec_1")
      .set(samplePublicRecipe("rec_1", ALICE_UID, { starCount: 0 }))
  );

  // Query aligned with rule
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("public_recipes").where("isPublic", "==", true).get()
  );
});

test("Community recipe star enforces max 1 star per user via atomic batch and allows unstar", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("public_recipes")
      .doc("rec_star")
      .set(samplePublicRecipe("rec_star", ALICE_UID, { starCount: 0 }));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const recipeRef = bobDb.collection("public_recipes").doc("rec_star");
  const bobLikeRef = recipeRef.collection("likes").doc(BOB_UID);

  // Spoofing starCount without creating like fails
  await assertFails(recipeRef.update({ starCount: 1, updatedAt: 1700000000100 }));

  // Creating like without incrementing parent fails
  await assertFails(bobLikeRef.set({ userId: BOB_UID, createdAt: 1700000000100 }));

  // Atomic batch: create like + increment starCount by +1 succeeds
  const starBatch = bobDb.batch();
  starBatch.set(bobLikeRef, { userId: BOB_UID, createdAt: 1700000000100 });
  starBatch.update(recipeRef, { starCount: 1, updatedAt: 1700000000100 });
  await assertSucceeds(starBatch.commit());

  // Second star attempt by Bob fails (already liked)
  const doubleStarBatch = bobDb.batch();
  doubleStarBatch.set(bobLikeRef, { userId: BOB_UID, createdAt: 1700000000200 });
  doubleStarBatch.update(recipeRef, { starCount: 2, updatedAt: 1700000000200 });
  await assertFails(doubleStarBatch.commit());

  // Cannot star +1 while forging another user's like doc
  const aliceLikeRef = recipeRef.collection("likes").doc(ALICE_UID);
  const impersonateBatch = bobDb.batch();
  impersonateBatch.set(aliceLikeRef, { userId: ALICE_UID, createdAt: 1700000000300 });
  impersonateBatch.update(recipeRef, { starCount: 2, updatedAt: 1700000000300 });
  await assertFails(impersonateBatch.commit());

  // Atomic unstar batch: delete own like + decrement starCount by 1 succeeds
  const unstarBatch = bobDb.batch();
  unstarBatch.delete(bobLikeRef);
  unstarBatch.update(recipeRef, { starCount: 0, updatedAt: 1700000000400 });
  await assertSucceeds(unstarBatch.commit());
});

test("Non-owner cannot delete community public_recipe; owner can delete own", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("public_recipes")
      .doc("rec_owned")
      .set(samplePublicRecipe("rec_owned", ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("public_recipes").doc("rec_owned").delete());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("public_recipes").doc("rec_owned").delete());
});
