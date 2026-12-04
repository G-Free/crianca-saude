// Testes das regras Firestore (correm no emulador: npm test nesta pasta).
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, setDoc, getDoc, deleteDoc, serverTimestamp, Timestamp } = require("firebase/firestore");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

let env;
const ALICE = "alice_123";
const BOB = "bob_456";

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-crianca-saude",
    firestore: { rules: fs.readFileSync(path.join(__dirname, "firestore.rules"), "utf8"), host: "127.0.0.1", port: 8085 },
  });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

const verified = (uid) => env.authenticatedContext(uid, { email_verified: true }).firestore();
const unverified = (uid) => env.authenticatedContext(uid, { email_verified: false }).firestore();

function child(uid, id = "child-1", extra = {}) {
  return {
    id, userId: uid, fullName: "Criança Teste", birthDate: "2025-01-15", gender: "F", bloodType: "",
    allergies: "", chronicConditions: "", emergencyContactName: "", emergencyContactPhone: "",
    secondaryContactName: "", secondaryContactPhone: "", healthCenter: "", photoUri: "",
    updatedAt: serverTimestamp(), ...extra,
  };
}

function vaccine(uid, childId = "child-1", id = "vac-1", extra = {}) {
  return {
    id, userId: uid, childId, vaccineCode: "BCG", vaccineName: "BCG", doseLabel: "Dose única", targetAgeMonths: 0,
    status: "UPCOMING", scheduledDate: "2025-01-15", administeredDate: "", batchNumber: "", manufacturer: "",
    healthPost: "", vaccinatorName: "", notes: "", updatedAt: serverTimestamp(), ...extra,
  };
}

test("dono verificado cria e lê a sua criança", async () => {
  const db = verified(ALICE);
  await assertSucceeds(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(ALICE)));
  await assertSucceeds(getDoc(doc(db, `users/${ALICE}/children/child-1`)));
});

test("outro utilizador não lê nem escreve dados alheios", async () => {
  await assertSucceeds(setDoc(doc(verified(ALICE), `users/${ALICE}/children/child-1`), child(ALICE)));
  const bob = verified(BOB);
  await assertFails(getDoc(doc(bob, `users/${ALICE}/children/child-1`)));
  await assertFails(setDoc(doc(bob, `users/${ALICE}/children/child-2`), child(ALICE, "child-2")));
});

test("e-mail não verificado não escreve na nuvem", async () => {
  await assertFails(setDoc(doc(unverified(ALICE), `users/${ALICE}/children/child-1`), child(ALICE)));
});

test("contas por telemóvel e Microsoft escrevem sem e-mail verificado", async () => {
  const phone = env.authenticatedContext(ALICE, { firebase: { sign_in_provider: "phone" } }).firestore();
  await assertSucceeds(setDoc(doc(phone, `users/${ALICE}/children/child-1`), child(ALICE)));
  const ms = env.authenticatedContext(BOB, { firebase: { sign_in_provider: "microsoft.com" } }).firestore();
  await assertSucceeds(setDoc(doc(ms, `users/${BOB}/children/child-1`), child(BOB)));
  const pwd = env.authenticatedContext(BOB, { email_verified: false, firebase: { sign_in_provider: "password" } }).firestore();
  await assertFails(setDoc(doc(pwd, `users/${BOB}/children/child-2`), child(BOB, "child-2")));
});

test("campos desconhecidos são rejeitados (hasOnly)", async () => {
  await assertFails(setDoc(doc(verified(ALICE), `users/${ALICE}/children/child-1`), child(ALICE, "child-1", { isAdmin: true })));
});

test("userId e id têm de corresponder ao caminho", async () => {
  const db = verified(ALICE);
  await assertFails(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(BOB)));
  await assertFails(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(ALICE, "outro-id")));
});

test("updatedAt tem de ser o carimbo do servidor", async () => {
  const db = verified(ALICE);
  await assertFails(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(ALICE, "child-1", { updatedAt: Timestamp.fromMillis(0) })));
});

test("datas e enumerações são validadas", async () => {
  const db = verified(ALICE);
  await assertFails(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(ALICE, "child-1", { birthDate: "15/01/2025" })));
  await assertFails(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(ALICE, "child-1", { gender: "X" })));
});

test("registo de vacina exige que a criança exista", async () => {
  const db = verified(ALICE);
  await assertFails(setDoc(doc(db, `users/${ALICE}/vaccines/vac-1`), vaccine(ALICE)));
  await assertSucceeds(setDoc(doc(db, `users/${ALICE}/children/child-1`), child(ALICE)));
  await assertSucceeds(setDoc(doc(db, `users/${ALICE}/vaccines/vac-1`), vaccine(ALICE)));
  await assertFails(setDoc(doc(db, `users/${ALICE}/vaccines/vac-2`), vaccine(ALICE, "child-1", "vac-2", { status: "HACKED" })));
});

test("partilhas, auditoria e coleções internas não são graváveis pelo cliente", async () => {
  const db = verified(ALICE);
  await assertFails(setDoc(doc(db, `users/${ALICE}/shares/s1`), { revoked: false }));
  await assertFails(setDoc(doc(db, `users/${ALICE}/auditLogs/a1`), { action: "x" }));
  await assertFails(setDoc(doc(db, "shares/abc"), { ownerUid: ALICE }));
  await assertFails(getDoc(doc(db, "shares/abc")));
  await assertFails(setDoc(doc(db, "rateLimits/x"), { count: 0 }));
  await assertSucceeds(getDoc(doc(db, `users/${ALICE}/shares/s1`)));
});

test("eliminação só pelo dono", async () => {
  await assertSucceeds(setDoc(doc(verified(ALICE), `users/${ALICE}/children/child-1`), child(ALICE)));
  await assertFails(deleteDoc(doc(verified(BOB), `users/${ALICE}/children/child-1`)));
  await assertSucceeds(deleteDoc(doc(verified(ALICE), `users/${ALICE}/children/child-1`)));
});

test("utilizador anónimo não acede a nada", async () => {
  const anon = env.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(anon, `users/${ALICE}/children/child-1`)));
});
