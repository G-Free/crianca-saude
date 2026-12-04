/** Configuração partilhada com a app (AppConfig em AppContainer.kt). */
export const REGION = "europe-west1";
/** Base Firestore nomeada do projeto (a mesma da app). */
export const DATABASE_ID = "ai-studio-android-crianasa-fde88001-930e-4fb5-aa17-f6ad6a1096f1";
/** Coleções com registos clínicos sob users/{uid}. */
export const DATA_COLLECTIONS = [
  "children", "vaccines", "growth", "medications", "consultations", "exams", "diary",
  "goals", "doctors", "milestones", "routines", "history", "consents",
] as const;
export const CHILD_BOUND = ["vaccines", "growth", "medications", "consultations", "exams", "diary", "goals", "milestones", "routines", "history"] as const;
