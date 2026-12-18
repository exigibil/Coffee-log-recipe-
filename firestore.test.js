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
    grinder: "Mignon",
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

const googleClaims = { firebase: { sign_in_provider: "google.com" } };
const anonClaims = { firebase: { sign_in_provider: "anonymous" } };

function authedDb(uid) {
  return testEnv.authenticatedContext(uid, googleClaims).firestore();
}

test("Unauthenticated and anonymous callers are denied reading and writing coffees and public_recipes", async () => {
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

  // Anonymous auth must also be rejected everywhere (Item 11)
  const anonDb = testEnv.authenticatedContext("anon_user_1", anonClaims).firestore();
  await assertFails(
    anonDb.collection("public_recipes").where("isPublic", "==", true).get()
  );
  await assertFails(
    anonDb.collection("public_recipes").doc("r_anon").set(samplePublicRecipe("r_anon", "anon_user_1"))
  );
  await assertFails(
    anonDb.collection("users").doc("anon_user_1").collection("coffees").doc("c1").set(sampleCoffee("c1"))
  );
});

test("User coffee accepts valid https digitalPassportUrl and rejects javascript URL", async () => {
  const aliceDb = authedDb(ALICE_UID);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("coffees")
      .doc("c1")
      .set(sampleCoffee("c1", { roastLevel: "Medium", roastDate: "22.09.2026" }))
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
  const bobDb = authedDb(BOB_UID);
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("coffees").doc("c1").get()
  );
});

test("User custom_regions enforces ownership and valid place-name constraints", async () => {
  const aliceDb = authedDb(ALICE_UID);
  const bobDb = authedDb(BOB_UID);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_regions").doc("rwanda__gisagara").set({
      id: "rwanda__gisagara",
      countryCanonical: "Rwanda",
      regionCanonical: "Gisagara",
      isCustom: true,
      createdAt: 1700000000000,
    })
  );

  // Reject too-short / non-custom entries
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_regions").doc("bad").set({
      id: "bad",
      countryCanonical: "Rwanda",
      regionCanonical: "X",
      isCustom: true,
      createdAt: 1700000000000,
    })
  );

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("custom_regions").get()
  );
});

test("Public recipe create must start at starCount 0, enforce authorId == uid, and match query", async () => {
  const aliceDb = authedDb(ALICE_UID);

  // Author spoofing fails
  await assertFails(
    aliceDb
      .collection("public_recipes")
      .doc("rec_spoof")
      .set(samplePublicRecipe("rec_spoof", BOB_UID, { starCount: 0 }))
  );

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

  // Missing required fields (dose, yield, time, grinder) must fail
  await assertFails(
    aliceDb.collection("public_recipes").doc("rec_no_dose").set(samplePublicRecipe("rec_no_dose", ALICE_UID, { dose: "" }))
  );
  await assertFails(
    aliceDb.collection("public_recipes").doc("rec_no_yield").set(samplePublicRecipe("rec_no_yield", ALICE_UID, { yieldMl: "", targetWaterMl: "" }))
  );
  await assertFails(
    aliceDb.collection("public_recipes").doc("rec_no_time").set(samplePublicRecipe("rec_no_time", ALICE_UID, { time: "" }))
  );
  await assertFails(
    aliceDb.collection("public_recipes").doc("rec_no_grinder").set(samplePublicRecipe("rec_no_grinder", ALICE_UID, { grinder: "" }))
  );
  // Brew recipe with targetWaterMl and empty yieldMl succeeds
  await assertSucceeds(
    aliceDb.collection("public_recipes").doc("rec_brew_ok").set(
      samplePublicRecipe("rec_brew_ok", ALICE_UID, { yieldMl: "", targetWaterMl: "250", recipeType: "BREW", brewMethod: "V60" })
    )
  );

  // Query aligned with rule
  const bobDb = authedDb(BOB_UID);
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

  const bobDb = authedDb(BOB_UID);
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

  const bobDb = authedDb(BOB_UID);
  await assertFails(bobDb.collection("public_recipes").doc("rec_owned").delete());

  const aliceDb = authedDb(ALICE_UID);
  await assertSucceeds(aliceDb.collection("public_recipes").doc("rec_owned").delete());
});

test("Optional waterPpm accepts numeric text up to 6 chars (0-1000, max 1 decimal) and rejects non-numeric/too-long values", async () => {
  const aliceDb = authedDb(ALICE_UID);

  // Valid missing, empty, integer, and 1-decimal values on private recipe
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_legacy").set({
      id: "r_legacy",
      coffeeId: "c1",
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_ppm_dec").set({
      id: "r_ppm_dec",
      coffeeId: "c1",
      waterPpm: "120.5",
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_ppm_max").set({
      id: "r_ppm_max",
      coffeeId: "c1",
      waterPpm: "1000.0",
    })
  );

  // Reject invalid values on private recipe & public_recipes
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_bad_alpha").set({
      id: "r_bad_alpha",
      coffeeId: "c1",
      waterPpm: "120ppm",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_bad_len").set({
      id: "r_bad_len",
      coffeeId: "c1",
      waterPpm: "1234567",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_bad_num").set({
      id: "r_bad_num",
      coffeeId: "c1",
      waterPpm: 120,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("public_recipes")
      .doc("pub_ppm_ok")
      .set(samplePublicRecipe("pub_ppm_ok", ALICE_UID, { waterPpm: "135.5" }))
  );
  await assertFails(
    aliceDb
      .collection("public_recipes")
      .doc("pub_ppm_bad")
      .set(samplePublicRecipe("pub_ppm_bad", ALICE_UID, { waterPpm: "99.99" }))
  );
});

test("Private grinder_settings enforces owner-only access, validates schema, and stays excluded from public_recipes", async () => {
  const aliceDb = authedDb(ALICE_UID);
  const bobDb = authedDb(BOB_UID);

  const validGrinderDoc = {
    grinderKey: "niche zero",
    grinderName: "Niche Zero",
    secondsPerGrindUnit: -10.5,
    sampleCount: 5,
    grindStep: 0.25,
    minGrind: 0.0,
    maxGrind: 30.0,
    linesBetweenWholeNumbers: 3,
    numbersPerTurn: 20,
    directionOverride: "",
    lastUpdated: 1700000000000,
    baseSecondsPerGrindUnit: null,
    baseSampleCount: 0,
    activeSessionKey: "coffee1|niche zero",
    activeSessionLastTimestamp: 1700000000000,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("niche zero").set(validGrinderDoc)
  );

  // Valid upgraded burrs with signed zeroPointOffset
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("df64").set({
      ...validGrinderDoc,
      grinderKey: "df64",
      grinderName: "DF64",
      grinderType: "Upgrade",
      grinderUpgrade: "SSP HU burrs",
      zeroPointOffset: 0.5,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("df64_neg").set({
      ...validGrinderDoc,
      grinderKey: "df64_neg",
      grinderName: "DF64",
      grinderType: "Other",
      grinderUpgrade: "Aligned DLC",
      zeroPointOffset: -1.5,
    })
  );

  // Owner can read & delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("niche zero").get()
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("niche zero").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("niche zero").set(validGrinderDoc)
  );

  // Invalid negative sampleCount, directionOverride, grinderType, and out-of-range zeroPointOffset denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("bad").set({
      ...validGrinderDoc,
      sampleCount: -1,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("bad_dir").set({
      ...validGrinderDoc,
      directionOverride: "invalid_mode",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("bad_type").set({
      ...validGrinderDoc,
      grinderType: "CustomMod",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("grinder_settings").doc("bad_offset").set({
      ...validGrinderDoc,
      grinderType: "Upgrade",
      zeroPointOffset: 75.0,
    })
  );

  // Learned grinder fields must never be published to public_recipes
  await assertFails(
    aliceDb.collection("public_recipes").doc("pub_leak").set(
      samplePublicRecipe("pub_leak", ALICE_UID, { secondsPerGrindUnit: -10.0 })
    )
  );
  await assertFails(
    aliceDb.collection("public_recipes").doc("pub_leak_dir").set(
      samplePublicRecipe("pub_leak_dir", ALICE_UID, { directionOverride: "higher_coarser" })
    )
  );
  await assertFails(
    aliceDb.collection("public_recipes").doc("pub_leak_zero").set(
      samplePublicRecipe("pub_leak_zero", ALICE_UID, { zeroPointOffset: 0.5 })
    )
  );
});

test("Hardened rules enforce user root schema, ghost-field blocking, private likes, and paginated public query", async () => {
  const aliceDb = authedDb(ALICE_UID);
  const bobDb = authedDb(BOB_UID);

  // User root document allows only equipment defaults and denies listing
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      preferredGrinder: "DF64",
      preferredMachine: "Lelit Bianca",
      equipmentUpdatedAt: 1700000000000,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      preferredGrinder: "DF64",
      isAdmin: true,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Ghost fields and mismatched document IDs are rejected on user subcollections
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("coffees").doc("c_ghost").set(
      sampleCoffee("c_ghost", { role: "admin" })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("coffees").doc("c_one").set(
      sampleCoffee("c_two")
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_ghost").set({
      id: "r_ghost",
      coffeeId: "c1",
      extraField: "nope",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("recipes").doc("r_bad_id!").set({
      id: "r_bad_id!",
      coffeeId: "c1",
    })
  );

  // Author cannot change createdAt on public_recipes update
  await assertSucceeds(
    aliceDb.collection("public_recipes").doc("rec_pag_1").set(
      samplePublicRecipe("rec_pag_1", ALICE_UID, { createdAt: 1700000000000, updatedAt: 1700000000500 })
    )
  );
  await assertFails(
    aliceDb.collection("public_recipes").doc("rec_pag_1").update({
      createdAt: 1700009999999,
      updatedAt: 1700000000600,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_recipes").doc("rec_pag_1").update({
      notes: "Updated notes",
      updatedAt: 1700000000700,
    })
  );

  // Paginated public_recipes query ordered by updatedAt DESC succeeds
  await assertSucceeds(
    bobDb.collection("public_recipes")
      .where("isPublic", "==", true)
      .orderBy("updatedAt", "desc")
      .limit(25)
      .get()
  );

  // Likes are private: owner can get own like marker, cross-user get and list are denied
  const starBatch = bobDb.batch();
  const recRef = bobDb.collection("public_recipes").doc("rec_pag_1");
  const bobLikeRef = recRef.collection("likes").doc(BOB_UID);
  starBatch.set(bobLikeRef, { userId: BOB_UID, createdAt: 1700000000800 });
  starBatch.update(recRef, { starCount: 1, updatedAt: 1700000000800 });
  await assertSucceeds(starBatch.commit());

  await assertSucceeds(bobLikeRef.get());
  await assertFails(aliceDb.collection("public_recipes").doc("rec_pag_1").collection("likes").doc(BOB_UID).get());
  await assertFails(bobDb.collection("public_recipes").doc("rec_pag_1").collection("likes").get());
  await assertFails(aliceDb.collection("public_recipes").doc("rec_pag_1").collection("likes").get());
});


