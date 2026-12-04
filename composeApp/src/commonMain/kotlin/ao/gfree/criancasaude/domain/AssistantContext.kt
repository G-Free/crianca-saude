package ao.gfree.criancasaude.domain

import ao.gfree.criancasaude.core.DateUtils

/**
 * Resumo clínico PSEUDONIMIZADO enviado ao assistente IA (minimização de dados):
 * sem nome, sem data de nascimento exata, sem contactos, sem unidade de saúde nem nomes de profissionais.
 */
object AssistantContextBuilder {
  fun build(
    child: Child,
    vaccines: List<VaccineRecord>,
    growth: List<GrowthRecord>,
    medications: List<Medication>,
    consultations: List<Consultation>,
    history: List<ClinicalHistoryEvent>,
    milestones: List<DevelopmentalMilestone>,
  ): String {
    val ageMonths = DateUtils.ageInMonths(child.birthDate)
    val completed = vaccines.count { it.status == "COMPLETED" }
    val overdue = vaccines.filter { it.status == "OVERDUE" }.joinToString { "${it.vaccineName} (${it.doseLabel})" }
    val upcoming = vaccines.filter { it.status == "UPCOMING" }.take(3).joinToString { "${it.vaccineName} (aos ${it.targetAgeMonths} meses)" }
    val lastGrowth = growth.maxWithOrNull(compareBy({ it.ageMonths }, { it.date }))
    val meds = medications.filter { it.active }.joinToString { "${it.name} (${it.dosage})" }
    val cons = consultations.take(3).joinToString(" | ") { "${it.specialty}: ${it.diagnosis.take(120)}" }
    val hist = history.take(8).joinToString(" | ") { "${it.type}: ${it.title.take(80)} (${it.severity})" }
    val pendingMilestones = milestones.count { !it.achieved && it.targetAgeMonths <= ageMonths }
    return buildString {
      appendLine("Criança: idade ${ageMonths} meses | Sexo: ${child.gender} | Grupo sanguíneo: ${child.bloodType.ifBlank { "desconhecido" }}")
      appendLine("Alergias: ${child.allergies.ifBlank { "não registadas" }} | Condições crónicas: ${child.chronicConditions.ifBlank { "não registadas" }}")
      appendLine("Vacinas PAV: $completed/${vaccines.size} administradas. Em atraso: ${overdue.ifBlank { "nenhuma" }}. Próximas: ${upcoming.ifBlank { "nenhuma" }}")
      if (lastGrowth != null) {
        appendLine("Última medição (${lastGrowth.ageMonths} meses): peso ${lastGrowth.weightKg} kg, altura ${lastGrowth.heightCm} cm, perímetro cefálico ${lastGrowth.headCircumferenceCm} cm")
      }
      appendLine("Medicação ativa: ${meds.ifBlank { "nenhuma" }}")
      appendLine("Consultas recentes: ${cons.ifBlank { "sem registo" }}")
      appendLine("Antecedentes: ${hist.ifBlank { "nenhum" }}")
      appendLine("Marcos de desenvolvimento por observar para a idade: $pendingMilestones")
    }.take(4000)
  }
}
