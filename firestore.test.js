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

test("Unauthenticated user: cannot read child records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("children").get());
});

test("Authenticated user: cannot read another user's child", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("children").doc("child_bob").set({
      id: "child_bob",
      userId: BOB_UID,
      fullName: "Bob Child",
      birthDate: "2024-01-01",
      gender: "M",
      bloodType: "O+",
      createdAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("children").doc("child_bob").get());
});

test("Authenticated user: can create child with valid payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("children").doc("child_1").set({
      id: "child_1",
      userId: ALICE_UID,
      fullName: "Kafuxi Paulo",
      birthDate: "2024-07-15",
      gender: "M",
      bloodType: "O+",
      allergies: "Nenhuma conhecida",
      chronicConditions: "Nenhuma",
      emergencyContactName: "Teresa Paulo",
      emergencyContactPhone: "+244923000000",
      healthCenter: "Centro de Saúde do Rangel",
      createdAt: new Date(),
    })
  );
});

test("Authenticated user: cannot create child with invalid gender", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("children").doc("child_invalid").set({
      id: "child_invalid",
      userId: ALICE_UID,
      fullName: "Invalid Child",
      birthDate: "2024-07-15",
      gender: "X", // Invalid enum
      bloodType: "O+",
      createdAt: new Date(),
    })
  );
});

test("Authenticated user: can partially update child preserving createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const childRef = aliceDb.collection("users").doc(ALICE_UID).collection("children").doc("child_update_1");
  await assertSucceeds(
    childRef.set({
      id: "child_update_1",
      userId: ALICE_UID,
      fullName: "Lueji Paulo",
      birthDate: "2025-06-15",
      gender: "F",
      bloodType: "A+",
      createdAt: new Date(),
    })
  );

  await assertSucceeds(
    childRef.update({
      bloodType: "O+",
      allergies: "Nenhuma conhecida",
    })
  );
});

test("Authenticated user: can create and query growth measurements by childId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const growthRef = aliceDb.collection("users").doc(ALICE_UID).collection("growth").doc("growth_1");
  await assertSucceeds(
    growthRef.set({
      id: "growth_1",
      userId: ALICE_UID,
      childId: "child_1",
      date: "2026-07-15",
      ageMonths: 24,
      weightKg: 12.4,
      heightCm: 87.5,
      nutritionalStatus: "EUTROPHIC",
      notes: "Registo de rotina",
      createdAt: new Date(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("growth").where("childId", "==", "child_1").get()
  );
});

