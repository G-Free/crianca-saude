package ao.gfree.criancasaude.ui.i18n

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val code: String, val displayName: String) {
  PT("pt", "Português (AO)"),
  EN("en", "English"),
  FR("fr", "Français")
}

data class AppStrings(
  val language: AppLanguage,
  val brandTitle: String,
  val slogan: String,
  val tabHome: String,
  val tabVaccines: String,
  val tabHealth: String,
  val tabFacilities: String,
  val tabGrowth: String,
  val tabRecords: String,
  val tabMore: String,
  val greetingMorning: String,
  val greetingAfternoon: String,
  val greetingEvening: String,
  val demoDataBadge: String,
  val clinicalDisclaimerTitle: String,
  val clinicalDisclaimerBody: String,
  val quickLinksTitle: String,
  val notificationsTitle: String,
  val consentsTitle: String,
  val auditTitle: String,
  val offlineSyncTitle: String,
  val profileRegisterLabel: String,
  val assistantTitle: String,
  val assistantShort: String,
  val timelineTitle: String,
  val milestonesTitle: String,
  val babyDiaryTitle: String,
  val directoryTitle: String,
  val plansTitle: String
)

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
  AppLanguage.PT -> AppStrings(
    language = AppLanguage.PT,
    brandTitle = "Crescer+ Saúde",
    slogan = "Cada etapa do crescimento merece ser acompanhada.",
    tabHome = "Início",
    tabVaccines = "Vacinas",
    tabHealth = "Saúde",
    tabFacilities = "Unidades",
    tabGrowth = "Crescimento",
    tabRecords = "Registos",
    tabMore = "Mais",
    greetingMorning = "Bom dia",
    greetingAfternoon = "Boa tarde",
    greetingEvening = "Boa noite",
    demoDataBadge = "Dados de Demonstração",
    clinicalDisclaimerTitle = "Aviso Clínico Responsável",
    clinicalDisclaimerBody = "Esta aplicação é uma ferramenta de registo e acompanhamento infantil e não substitui avaliação médica presencial. Não gera diagnósticos nem recomenda doses automaticamente.",
    quickLinksTitle = "Links Rápidos para Registos Clínicos",
    notificationsTitle = "Notificações e Lembretes",
    consentsTitle = "Gestão de Consentimentos",
    auditTitle = "Registo de Auditoria Clínica",
    offlineSyncTitle = "Estado Offline & Sincronização",
    profileRegisterLabel = "Perfil & Registo",
    assistantTitle = "Crescer+ Assistente (IA)",
    assistantShort = "Assistente IA",
    timelineTitle = "Linha Temporal (0–18 Anos)",
    milestonesTitle = "Desenvolvimento Infantil",
    babyDiaryTitle = "Diário do Bebé & Saúde Especializada",
    directoryTitle = "Unidades de Saúde (Angola)",
    plansTitle = "Planos Crescer+ Saúde"
  )
  AppLanguage.EN -> AppStrings(
    language = AppLanguage.EN,
    brandTitle = "Crescer+ Health",
    slogan = "Every stage of growth deserves to be followed.",
    tabHome = "Home",
    tabVaccines = "Vaccines",
    tabHealth = "Health",
    tabFacilities = "Facilities",
    tabGrowth = "Growth",
    tabRecords = "Records",
    tabMore = "More",
    greetingMorning = "Good morning",
    greetingAfternoon = "Good afternoon",
    greetingEvening = "Good evening",
    demoDataBadge = "Demo Data",
    clinicalDisclaimerTitle = "Clinical Responsibility Notice",
    clinicalDisclaimerBody = "This app is a pediatric tracking and recording tool and does not replace professional medical evaluation. It does not generate automated diagnoses or prescriptions.",
    quickLinksTitle = "Quick Links to Clinical Records",
    notificationsTitle = "Notifications & Reminders",
    consentsTitle = "Consent Management",
    auditTitle = "Clinical Audit Log",
    offlineSyncTitle = "Offline & Sync Status",
    profileRegisterLabel = "Profile & Register",
    assistantTitle = "Crescer+ Assistant (AI)",
    assistantShort = "AI Assistant",
    timelineTitle = "Child Timeline (0–18 Years)",
    milestonesTitle = "Child Development",
    babyDiaryTitle = "Baby Diary & Specialized Care",
    directoryTitle = "Angola Health Facilities",
    plansTitle = "Crescer+ Plans"
  )
  AppLanguage.FR -> AppStrings(
    language = AppLanguage.FR,
    brandTitle = "Crescer+ Santé",
    slogan = "Chaque étape de la croissance mérite d'être accompagnée.",
    tabHome = "Accueil",
    tabVaccines = "Vaccins",
    tabHealth = "Santé",
    tabFacilities = "Unités",
    tabGrowth = "Croissance",
    tabRecords = "Dossiers",
    tabMore = "Plus",
    greetingMorning = "Bonjour",
    greetingAfternoon = "Bon après-midi",
    greetingEvening = "Bonsoir",
    demoDataBadge = "Données de Démonstration",
    clinicalDisclaimerTitle = "Avis de Responsabilité Clinique",
    clinicalDisclaimerBody = "Cette application est un outil de suivi pédiatrique et ne remplace pas une consultation médicale. Elle ne génère ni diagnostic ni prescription automatique.",
    quickLinksTitle = "Accès Rapides aux Dossiers Cliniques",
    notificationsTitle = "Notifications et Rappels",
    consentsTitle = "Gestion des Consentements",
    auditTitle = "Journal d'Audit Clinique",
    offlineSyncTitle = "État Hors-Ligne & Synchronisation",
    profileRegisterLabel = "Profil & Inscription",
    assistantTitle = "Assistant Crescer+ (IA)",
    assistantShort = "Assistant IA",
    timelineTitle = "Chronologie (0–18 Ans)",
    milestonesTitle = "Développement de l'Enfant",
    babyDiaryTitle = "Journal Bébé & Soins Spécialisés",
    directoryTitle = "Unités de Santé Angola",
    plansTitle = "Formules Crescer+"
  )
}

val LocalAppStrings = compositionLocalOf { stringsFor(AppLanguage.PT) }
