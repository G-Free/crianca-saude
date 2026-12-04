import { test } from "node:test";
import assert from "node:assert/strict";
import { generateToken, hashToken, isWellFormedToken, normalizeToken, tokenHint } from "../src/tokens";
import { ValidationError, buildProfessionalRecord, childForProfessional, pseudonymize, roleFromClaims, sanitizeModules } from "../src/validation";

test("tokens têm 120 bits, formato válido e são únicos", () => {
  const seen = new Set<string>();
  for (let i = 0; i < 2000; i++) {
    const t = generateToken();
    assert.equal(t.length, 24);
    assert.ok(isWellFormedToken(t));
    seen.add(t);
  }
  assert.equal(seen.size, 2000);
});

test("normalização aceita o formato apresentado na app", () => {
  const t = generateToken();
  const shown = "CS-" + t.match(/.{1,4}/g)!.join("-");
  assert.equal(normalizeToken(shown), t);
  assert.equal(normalizeToken(shown.toLowerCase()), t);
  assert.equal(normalizeToken(42), "");
  assert.ok(!isWellFormedToken(normalizeToken("CS-8924")));
});

test("hash é determinístico e a pista não revela o código", () => {
  const t = generateToken();
  assert.equal(hashToken(t), hashToken(t));
  assert.notEqual(hashToken(t), hashToken(generateToken()));
  assert.equal(tokenHint(t), `CS-…${t.slice(-4)}`);
});

test("papéis só vêm de claims válidos", () => {
  assert.equal(roleFromClaims({ role: "pediatrician" }), "pediatrician");
  assert.equal(roleFromClaims({ role: "superuser" }), "parent");
  assert.equal(roleFromClaims(undefined), "parent");
});

test("módulos desconhecidos são descartados", () => {
  assert.deepEqual(sanitizeModules(["vacinas", "hack", "vacinas", 3]), ["vacinas"]);
  assert.deepEqual(sanitizeModules("vacinas"), []);
});

test("registos de profissionais só aceitam campos permitidos e limites", () => {
  const r = buildProfessionalRecord("consultation", { diagnosis: "x".repeat(900), userId: "attacker", extra: 1 }, "2026-01-01");
  assert.equal((r.diagnosis as string).length, 500);
  assert.equal(r.date, "2026-01-01");
  assert.ok(!("userId" in r) && !("extra" in r));
  assert.throws(() => buildProfessionalRecord("growth", { weightKg: 900, heightCm: 80 }, "2026-01-01"), ValidationError);
  assert.throws(() => buildProfessionalRecord("vaccine", { status: "HACKED" }, "2026-01-01"), ValidationError);
  assert.throws(() => buildProfessionalRecord("unknown", {}, "2026-01-01"), ValidationError);
  const v = buildProfessionalRecord("vaccine", { status: "COMPLETED", administeredDate: "bad" }, "2026-02-02");
  assert.equal(v.administeredDate, "2026-02-02");
});

test("pseudonimização remove nomes, telefones e e-mails", () => {
  const out = pseudonymize("A Kafuxi Paulo tem febre. Ligar +244 923 456 789 ou mae@exemplo.ao. kafuxi dorme mal", ["Kafuxi Paulo"]);
  assert.ok(!/kafuxi/i.test(out));
  assert.ok(!/paulo/i.test(out));
  assert.ok(!out.includes("923"));
  assert.ok(!out.includes("@"));
});

test("profissional só vê contactos com o módulo de emergência", () => {
  const child = { id: "c1", fullName: "X", emergencyContactPhone: "+244 900", secondaryContactPhone: "+244 901" };
  assert.equal(childForProfessional(child, ["vacinas"]).emergencyContactPhone, "");
  assert.equal(childForProfessional(child, ["vacinas", "emergencia"]).emergencyContactPhone, "+244 900");
});
