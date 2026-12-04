import { createHash, randomBytes } from "node:crypto";

/** Alfabeto Crockford base32 (sem I, L, O, U) para códigos legíveis e sem ambiguidade. */
const ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

/** Gera um código de partilha com 120 bits de entropia (24 caracteres base32). */
export function generateToken(): string {
  const bytes = randomBytes(15);
  let bits = 0;
  let value = 0;
  let out = "";
  for (const b of bytes) {
    value = (value << 8) | b;
    bits += 8;
    while (bits >= 5) {
      out += ALPHABET[(value >>> (bits - 5)) & 31];
      bits -= 5;
    }
  }
  return out;
}

/** Normaliza o que o profissional escreve: remove prefixo CS, hífens, espaços; maiúsculas. */
export function normalizeToken(raw: unknown): string {
  if (typeof raw !== "string") return "";
  let t = raw.toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (t.startsWith("CS") && t.length === 26) t = t.slice(2);
  return t.replace(/O/g, "0").replace(/[IL]/g, "1");
}

export function isWellFormedToken(t: string): boolean {
  return t.length === 24 && [...t].every((c) => ALPHABET.includes(c));
}

/** Só o hash SHA-256 é guardado; o código em claro nunca é persistido. */
export function hashToken(token: string): string {
  return createHash("sha256").update(`cs-share:${token}`).digest("hex");
}

export function tokenHint(token: string): string {
  return `CS-…${token.slice(-4)}`;
}
