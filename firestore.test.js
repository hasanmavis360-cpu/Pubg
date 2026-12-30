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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, overrides = {}) {
  const ts = new Date(Date.now() - 1000);
  return {
    userId: uid,
    name: "M416 6x Pro",
    globalReductionPct: 12,
    tppReductionPct: 18,
    fppReductionPct: 26,
    scopeReductionPct: 30,
    recoilBalancePct: 24,
    gyroBoost500: true,
    gyroBoostTarget: 500,
    targetHz: 120,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validPrefs(uid, overrides = {}) {
  return {
    userId: uid,
    targetHz: 120,
    lockRefreshRate: true,
    sustainedPerformance: true,
    performanceHintEnabled: true,
    thermalGuardEnabled: true,
    updatedAt: new Date(Date.now() - 1000),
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write profiles or prefs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profiles").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").set(validProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").set(validPrefs(ALICE_UID))
  );
});

test("Owner can create, read, list, update, and delete own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1");

  await assertSucceeds(ref.set(validProfile(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("profiles").get());
  await assertSucceeds(
    ref.update({
      name: "FPP Rush",
      targetHz: 90,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(ref.delete());
});

test("Cross-user isolation: Bob cannot read, update, or delete Alice's profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").set(validProfile(ALICE_UID));
  });
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = bobDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1");
  await assertFails(ref.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profiles").get());
  await assertFails(ref.update({ name: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(ref.delete());
});

test("Validation rejects spoofed userId, extra id key, out-of-range gyro, and future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("profiles");

  await assertFails(col.doc("p_spoof").set(validProfile(BOB_UID)));
  await assertFails(col.doc("p_extra").set({ ...validProfile(ALICE_UID), id: "p_extra" }));
  await assertFails(col.doc("p_gyro").set(validProfile(ALICE_UID, { gyroBoostTarget: 900 })));
  await assertFails(col.doc("p_future").set(validProfile(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));
});

test("Immutable createdAt cannot be mutated on update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_imm");
  await assertSucceeds(ref.set(validProfile(ALICE_UID)));
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can save preferences only at settings doc", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").set(validPrefs(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("other").set(validPrefs(ALICE_UID))
  );
});
