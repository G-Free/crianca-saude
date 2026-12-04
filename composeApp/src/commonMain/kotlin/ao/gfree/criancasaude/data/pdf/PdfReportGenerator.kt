package ao.gfree.criancasaude.data.pdf

import ao.gfree.criancasaude.core.DateUtils
import ao.gfree.criancasaude.core.formatDecimal
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.domain.ClinicalDiaryEntry
import ao.gfree.criancasaude.domain.GrowthRecord
import ao.gfree.criancasaude.domain.VaccineRecord
import ao.gfree.criancasaude.platform.PlatformActions

/**
 * Boletim clínico em PDF (multi-página). Identifica-se claramente como registo familiar da app,
 * sem imitar documentos oficiais.
 */
object PdfReportGenerator {
  private val TEAL = PdfWriter.Rgb(0, 95, 107)
  private val AMBER = PdfWriter.Rgb(245, 158, 11)
  private val SLATE50 = PdfWriter.Rgb(248, 250, 252)
  private val SLATE200 = PdfWriter.Rgb(226, 232, 240)
  private val SLATE600 = PdfWriter.Rgb(71, 85, 105)
  private val GREEN = PdfWriter.Rgb(21, 128, 61)
  private val RED = PdfWriter.Rgb(185, 28, 28)
  private val BLUE = PdfWriter.Rgb(29, 78, 216)

  fun build(
    child: Child,
    vaccines: List<VaccineRecord>,
    diaryEntries: List<ClinicalDiaryEntry>,
    growthRecords: List<GrowthRecord> = emptyList(),
  ): ByteArray {
    val pdf = PdfWriter()
    val w = pdf.pageWidth
    val margin = 20f
    var y = 0f

    fun header() {
      pdf.rect(0f, 0f, w, 60f, TEAL)
      pdf.rect(0f, 60f, w, 3f, AMBER)
      pdf.text(24f, 26f, "CRESCER+ SAÚDE • REGISTO FAMILIAR", 12f, true, PdfWriter.WHITE)
      pdf.text(24f, 46f, "Boletim clínico e diário de vacinação pediátrica", 14f, true, PdfWriter.WHITE)
      pdf.text(w - 150f, 26f, "Emitido: ${DateUtils.nowLabel()}", 8f, false, PdfWriter.WHITE)
      pdf.text(w - 150f, 40f, "Página ${pdf.pageCount}", 8f, false, PdfWriter.WHITE)
      y = 80f
    }

    fun ensure(space: Float) {
      if (y + space > pdf.pageHeight - 50f) {
        footer(pdf)
        pdf.newPage()
        header()
      }
    }

    fun section(title: String) {
      ensure(40f)
      pdf.rect(margin, y, w - 2 * margin, 20f, TEAL)
      pdf.text(28f, y + 14f, title, 10f, true, PdfWriter.WHITE)
      y += 26f
    }

    header()

    // Ficha da criança
    pdf.rect(margin, y, w - 2 * margin, 72f, SLATE50)
    pdf.text(32f, y + 18f, pdf.fit("Criança: ${child.fullName}", 12f, 360f, true), 12f, true)
    pdf.text(32f, y + 34f, "Nascimento: ${child.birthDate}  |  Sexo: ${if (child.gender == "M") "Masculino" else "Feminino"}  |  Grupo sanguíneo: ${child.bloodType.ifBlank { "—" }}", 9f)
    pdf.text(32f, y + 48f, pdf.fit("Unidade de referência: ${child.healthCenter.ifBlank { "—" }}", 9f, 360f), 9f)
    pdf.text(32f, y + 62f, pdf.fit("Alergias: ${child.allergies.ifBlank { "Não registadas" }}", 9f, 360f), 9f, false, RED)
    val total = vaccines.size
    val done = vaccines.count { it.status == "COMPLETED" }
    val pct = if (total > 0) done * 100 / total else 0
    pdf.rect(w - 150f, y + 10f, 120f, 50f, TEAL)
    pdf.text(w - 140f, y + 30f, "COBERTURA: $pct%", 11f, true, PdfWriter.WHITE)
    pdf.text(w - 140f, y + 46f, "$done de $total doses", 9f, false, PdfWriter.WHITE)
    y += 86f

    // Calendário vacinal
    section("CALENDÁRIO VACINAL (PAV)")
    val cols = floatArrayOf(26f, 170f, 265f, 335f, 405f, 470f)
    fun vacHeader() {
      pdf.rect(margin, y, w - 2 * margin, 16f, SLATE200)
      listOf("Vacina", "Dose / Idade", "Estado", "Data", "Lote", "Posto").forEachIndexed { i, t -> pdf.text(cols[i], y + 11f, t, 8f, true, SLATE600) }
      y += 18f
    }
    vacHeader()
    vaccines.forEach { v ->
      ensure(18f)
      if (y < 100f) vacHeader()
      pdf.text(cols[0], y + 11f, pdf.fit(v.vaccineName, 8f, 140f), 8f, true)
      pdf.text(cols[1], y + 11f, pdf.fit("${v.doseLabel}", 8f, 92f), 8f)
      val (label, color) = when (v.status) {
        "COMPLETED" -> "Administrada" to GREEN
        "OVERDUE" -> "Em atraso" to RED
        else -> "Prevista" to BLUE
      }
      pdf.text(cols[2], y + 11f, label, 8f, true, color)
      pdf.text(cols[3], y + 11f, (if (v.status == "COMPLETED") v.administeredDate else v.scheduledDate).ifBlank { "—" }, 8f)
      pdf.text(cols[4], y + 11f, pdf.fit(v.batchNumber.ifBlank { "—" }, 8f, 60f), 8f)
      pdf.text(cols[5], y + 11f, pdf.fit(v.healthPost.ifBlank { "—" }, 8f, w - margin - cols[5] - 4f), 8f)
      pdf.line(margin, y + 16f, w - margin, y + 16f, SLATE200)
      y += 17f
    }
    if (vaccines.isEmpty()) { pdf.text(28f, y + 12f, "Sem registos de vacinação.", 9f); y += 20f }
    y += 8f

    // Diário de sintomas
    section("DIÁRIO DE SINTOMAS E REAÇÕES PÓS-VACINAÇÃO")
    if (diaryEntries.isEmpty()) {
      pdf.text(28f, y + 10f, "Nenhuma reação ou sintoma registado.", 9f, false, SLATE600)
      y += 22f
    } else {
      diaryEntries.forEach { e ->
        val details = buildString {
          append(e.symptoms.joinToString(", ").ifBlank { "Sem sintomas" })
          if (e.temperature > 0) append(" • ${formatDecimal(e.temperature, 1)} °C")
          if (e.actionTaken.isNotBlank()) append(" • Medida: ${e.actionTaken}")
          if (e.notes.isNotBlank()) append(" • Obs.: ${e.notes}")
        }
        val lines = pdf.wrap(details, 8f, w - 2 * margin - 150f)
        ensure(14f + lines.size * 11f)
        pdf.text(26f, y + 10f, "${e.date} ${e.time}", 8f, true)
        pdf.text(26f, y + 21f, pdf.fit(e.vaccineName.ifBlank { "Geral" }, 8f, 120f), 8f, false, SLATE600)
        lines.forEachIndexed { i, l -> pdf.text(170f, y + 10f + i * 11f, l, 8f) }
        y += maxOf(28f, 6f + lines.size * 11f)
        pdf.line(margin, y, w - margin, y, SLATE200)
        y += 4f
      }
    }
    y += 8f

    // Crescimento
    if (growthRecords.isNotEmpty()) {
      section("CRESCIMENTO (ANTROPOMETRIA)")
      pdf.rect(margin, y, w - 2 * margin, 16f, SLATE200)
      listOf("Data" to 26f, "Idade" to 110f, "Peso" to 180f, "Altura" to 250f, "P. cefálico" to 320f, "Notas" to 400f)
        .forEach { (t, x) -> pdf.text(x, y + 11f, t, 8f, true, SLATE600) }
      y += 18f
      growthRecords.sortedBy { it.date }.forEach { g ->
        ensure(16f)
        pdf.text(26f, y + 11f, g.date, 8f)
        pdf.text(110f, y + 11f, "${g.ageMonths} meses", 8f)
        pdf.text(180f, y + 11f, "${formatDecimal(g.weightKg, 1)} kg", 8f)
        pdf.text(250f, y + 11f, "${formatDecimal(g.heightCm, 1)} cm", 8f)
        pdf.text(320f, y + 11f, if (g.headCircumferenceCm > 0) "${formatDecimal(g.headCircumferenceCm, 1)} cm" else "—", 8f)
        pdf.text(400f, y + 11f, pdf.fit(g.notes.ifBlank { "—" }, 8f, w - margin - 404f), 8f)
        y += 16f
      }
    }

    footer(pdf)
    return pdf.build()
  }

  private fun footer(pdf: PdfWriter) {
    val y = pdf.pageHeight - 28f
    pdf.line(20f, y - 10f, pdf.pageWidth - 20f, y - 10f, SLATE200)
    pdf.text(24f, y, "Documento gerado pela app Crescer+ Saúde a partir de registos introduzidos pela família.", 7f, false, SLATE600)
    pdf.text(24f, y + 10f, "Não substitui o Cartão de Saúde da Criança oficial nem a avaliação médica. Contém dados de saúde: partilhe apenas com profissionais de confiança.", 7f, false, SLATE600)
  }

  /** Mantém a assinatura usada pelos ecrãs: gera e abre a folha de partilha do sistema. */
  fun generateAndSharePdf(
    context: PlatformActions,
    child: Child,
    vaccines: List<VaccineRecord>,
    diaryEntries: List<ClinicalDiaryEntry>,
    growthRecords: List<GrowthRecord> = emptyList(),
    @Suppress("UNUSED_PARAMETER") openDirectly: Boolean = false,
  ) {
    val bytes = build(child, vaccines, diaryEntries, growthRecords)
    val safeName = child.fullName.lowercase().map { if (it in 'a'..'z' || it in '0'..'9') it else '_' }.joinToString("").take(40).ifBlank { "crianca" }
    context.shareFile(bytes, "boletim_${safeName}.pdf", "application/pdf")
  }
}
