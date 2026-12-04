/** Validação e higienização de dados recebidos pelas Cloud Functions (funções puras, testáveis). */

export type Role = "parent" | "pediatrician" | "nurse" | "admin";

export const MODULES = ["vacinas", "crescimento", "consultas", "medicacao", "exames", "diario", "antecedentes", "emergencia"] as const;
export type Module = (typeof MODULES)[number];

/** Tipo de registo → (coleção, módulo exigido, papéis autorizados). */
export const PROFESSIONAL_KINDS: Record<string, { collection: string; module: Module; roles: Role[] }> = {
  consultation: { collection: "consultations", module: "consultas", roles: ["pediatrician"] },
  medication: { collection: "medications", module: "medicacao", roles: ["pediatrician"] },
  exam: { collection: "exams", module: "exames", roles: ["pediatrician"] },
  vaccine: { collection: "vaccines", module: "vacinas", roles: ["pediatrician", "nurse"] },
  growth: { collection: "growth", module: "crescimento", roles: ["pediatrician", "nurse"] },
};

export function roleFromClaims(claims: Record<string, unknown> | undefined): Role {
  const r = claims?.role;
  return r === "pediatrician" || r === "nurse" || r === "admin" ? r : "parent";
}

export function isProfessional(role: Role): boolean {
  return role === "pediatrician" || role === "nurse";
}

export function sanitizeModules(input: unknown): Module[] {
  if (!Array.isArray(input)) return [];
  const set = new Set<Module>();
  for (const m of input) if (typeof m === "string" && (MODULES as readonly string[]).includes(m)) set.add(m as Module);
  return [...set];
}

const DATE = /^\d{4}-\d{2}-\d{2}$/;
const ID = /^[a-zA-Z0-9_-]{1,128}$/;

export function isValidId(v: unknown): v is string {
  return typeof v === "string" && ID.test(v);
}

function str(v: unknown, max: number): string {
  return typeof v === "string" ? v.trim().slice(0, max) : "";
}
function int(v: unknown, lo: number, hi: number, dflt = 0): number {
  const n = typeof v === "number" && Number.isFinite(v) ? Math.round(v) : dflt;
  return Math.min(hi, Math.max(lo, n));
}
function num(v: unknown, lo: number, hi: number): number | null {
  return typeof v === "number" && Number.isFinite(v) && v >= lo && v <= hi ? v : null;
}
function date(v: unknown, fallback: string): string {
  return typeof v === "string" && DATE.test(v) ? v : fallback;
}

export class ValidationError extends Error {}

/**
 * Constrói o documento a gravar a partir do JSON enviado por um profissional.
 * Só os campos permitidos passam (equivalente às listas hasOnly das regras).
 */
export function buildProfessionalRecord(kind: string, raw: Record<string, unknown>, today: string): Record<string, unknown> {
  switch (kind) {
    case "consultation":
      return {
        date: date(raw.date, today), healthFacility: str(raw.healthFacility, 150), doctorName: str(raw.doctorName, 120),
        specialty: str(raw.specialty, 80) || "Pediatria", reason: str(raw.reason, 500), diagnosis: str(raw.diagnosis, 500),
        treatmentPlan: str(raw.treatmentPlan, 500), returnDate: str(raw.returnDate, 30), notes: str(raw.notes, 500),
      };
    case "medication": {
      const name = str(raw.name, 100);
      if (name.length < 2) throw new ValidationError("Nome do medicamento inválido.");
      const freq = int(raw.frequencyHours, 1, 72, 8);
      return {
        name, dosage: str(raw.dosage, 50), frequencyHours: freq, startDate: date(raw.startDate, today),
        durationDays: int(raw.durationDays, 0, 365, 7), instructions: str(raw.instructions, 500), active: raw.active !== false,
        nextDoseTime: str(raw.nextDoseTime, 20), dosesTakenToday: 0, totalDosesToday: Math.max(1, Math.floor(24 / freq)), lastTakenTimestamp: "",
      };
    }
    case "exam": {
      const title = str(raw.title, 150);
      if (!title) throw new ValidationError("Título do exame em falta.");
      const cat = ["LABORATORY", "IMAGING", "CARDIOLOGY", "OTHER"].includes(raw.category as string) ? raw.category : "OTHER";
      return {
        title, category: cat, date: date(raw.date, today), facility: str(raw.facility, 150),
        resultSummary: str(raw.resultSummary, 1000), isAbnormal: raw.isAbnormal === true, notes: str(raw.notes, 500),
      };
    }
    case "growth": {
      const w = num(raw.weightKg, 0.1, 200);
      const h = num(raw.heightCm, 1, 250);
      if (w === null || h === null) throw new ValidationError("Peso ou altura fora dos limites.");
      return {
        date: date(raw.date, today), ageMonths: int(raw.ageMonths, 0, 240), weightKg: w, heightCm: h,
        headCircumferenceCm: num(raw.headCircumferenceCm, 0, 100) ?? 0, nutritionalStatus: "NOT_ASSESSED", notes: str(raw.notes, 500),
      };
    }
    case "vaccine": {
      const status = ["COMPLETED", "UPCOMING", "OVERDUE"].includes(raw.status as string) ? (raw.status as string) : null;
      if (!status) throw new ValidationError("Estado de vacina inválido.");
      return {
        status, administeredDate: status === "COMPLETED" ? date(raw.administeredDate, today) : "",
        batchNumber: str(raw.batchNumber, 50), healthPost: str(raw.healthPost, 150), vaccinatorName: str(raw.vaccinatorName, 100),
      };
    }
    default:
      throw new ValidationError("Tipo de registo não suportado.");
  }
}

/** Remove nomes da criança do texto enviado ao modelo de IA (defesa em profundidade). */
export function pseudonymize(text: string, names: string[]): string {
  let out = text;
  const parts = names.flatMap((n) => [n, ...n.split(/\s+/).filter((p) => p.length >= 3)]).filter(Boolean).sort((a, b) => b.length - a.length);
  for (const p of parts) {
    out = out.replace(new RegExp(p.replace(/[.*+?^${}()|[\]\\]/g, "\\$&"), "gi"), "a criança");
  }
  // Números de telefone e e-mails.
  out = out.replace(/\+?\d[\d\s-]{7,}\d/g, "[número removido]").replace(/[\w.+-]+@[\w-]+\.[\w.]+/g, "[e-mail removido]");
  return out;
}

/** Dados da criança visíveis ao profissional (sem contactos dos pais salvo módulo "emergencia"). */
export function childForProfessional(child: Record<string, unknown>, modules: Module[]): Record<string, unknown> {
  const base: Record<string, unknown> = {
    id: child.id, userId: "", fullName: child.fullName, birthDate: child.birthDate, gender: child.gender,
    bloodType: child.bloodType, allergies: child.allergies, chronicConditions: child.chronicConditions,
    healthCenter: child.healthCenter, photoUri: "", updatedAt: 0,
    emergencyContactName: "", emergencyContactPhone: "", secondaryContactName: "", secondaryContactPhone: "",
  };
  if (modules.includes("emergencia")) {
    base.emergencyContactName = child.emergencyContactName ?? "";
    base.emergencyContactPhone = child.emergencyContactPhone ?? "";
    base.secondaryContactName = child.secondaryContactName ?? "";
    base.secondaryContactPhone = child.secondaryContactPhone ?? "";
  }
  return base;
}
