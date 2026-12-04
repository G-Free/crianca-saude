package com.example.data.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.Child
import com.example.data.model.ClinicalDiaryEntry
import com.example.data.model.GrowthRecord
import com.example.data.model.VaccineRecord
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

  fun generateAndSharePdf(
    context: Context,
    child: Child,
    vaccines: List<VaccineRecord>,
    diaryEntries: List<ClinicalDiaryEntry>,
    growthRecords: List<GrowthRecord> = emptyList(),
    openDirectly: Boolean = false
  ): File? {
    val document = PdfDocument()

    val pageNumber = 1
    val pageWidth = 595 // A4 width in pt
    val pageHeight = 842 // A4 height in pt

    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
    val page = document.startPage(pageInfo)
    val canvas = page.canvas

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Background - Clean pure white
    paint.color = Color.WHITE
    paint.style = Paint.Style.FILL
    canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), paint)

    // Top Header Banner (Medical Teal)
    paint.color = Color.rgb(0, 95, 107) // Teal700
    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 64f, paint)

    // Subtle accent gold line underneath header
    paint.color = Color.rgb(245, 158, 11) // Amber
    canvas.drawRect(0f, 64f, pageWidth.toFloat(), 67f, paint)

    // Header Title
    textPaint.color = Color.WHITE
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 13f
    canvas.drawText("REPÚBLICA DE ANGOLA • MINISTÉRIO DA SAÚDE", 24f, 26f, textPaint)

    textPaint.textSize = 16f
    canvas.drawText("Boletim Clínico e Diário de Vacinação Pediátrica (PAV)", 24f, 48f, textPaint)

    val todayFormatted = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
    textPaint.textSize = 8.5f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    canvas.drawText("Emitido em: $todayFormatted", (pageWidth - 140).toFloat(), 38f, textPaint)

    var currentY = 82f

    // 1. Child Profile Card
    paint.color = Color.rgb(248, 250, 252) // Slate 50 (clean soft card)
    paint.style = Paint.Style.FILL
    val profileRect = RectF(20f, currentY, (pageWidth - 20).toFloat(), currentY + 68f)
    canvas.drawRoundRect(profileRect, 8f, 8f, paint)

    paint.color = Color.rgb(203, 213, 225) // Slate 300 border
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1f
    canvas.drawRoundRect(profileRect, 8f, 8f, paint)

    // Child Data Text
    textPaint.color = Color.rgb(15, 23, 42) // Slate 900
    textPaint.textSize = 12f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("Criança: ${child.fullName}", 32f, currentY + 18f, textPaint)

    textPaint.color = Color.rgb(71, 85, 105) // Slate 600
    textPaint.textSize = 9.5f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    canvas.drawText("Data Nasc.: ${child.birthDate}  |  Sexo: ${if (child.gender == "M") "Masculino" else "Feminino"}  |  Grupo Sanguíneo: ${child.bloodType}", 32f, currentY + 34f, textPaint)
    canvas.drawText("Centro de Saúde: ${child.healthCenter}", 32f, currentY + 48f, textPaint)
    canvas.drawText("Alergias / Cuidados: ${child.allergies.ifBlank { "Nenhuma alergia conhecida" }}", 32f, currentY + 62f, textPaint)

    // Coverage Badge in profile card
    val totalVacs = vaccines.size
    val compVacs = vaccines.count { it.status == "COMPLETED" }
    val percent = if (totalVacs > 0) (compVacs * 100) / totalVacs else 0

    paint.style = Paint.Style.FILL
    paint.color = if (percent >= 80) Color.rgb(220, 252, 231) else Color.rgb(254, 243, 199)
    val badgeRect = RectF((pageWidth - 150).toFloat(), currentY + 14f, (pageWidth - 32).toFloat(), currentY + 44f)
    canvas.drawRoundRect(badgeRect, 6f, 6f, paint)

    textPaint.color = if (percent >= 80) Color.rgb(21, 128, 61) else Color.rgb(180, 83, 9)
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 10f
    canvas.drawText("COBERTURA: $percent%", (pageWidth - 140).toFloat(), currentY + 28f, textPaint)
    textPaint.textSize = 8f
    canvas.drawText("$compVacs de $totalVacs doses", (pageWidth - 132).toFloat(), currentY + 40f, textPaint)

    currentY += 82f

    // 2. Section: Diário Clínico & Reações Pós-Vacinais (Room Database)
    paint.color = Color.rgb(13, 148, 136) // Teal 600
    paint.style = Paint.Style.FILL
    canvas.drawRect(20f, currentY, (pageWidth - 20).toFloat(), currentY + 20f, paint)

    textPaint.color = Color.WHITE
    textPaint.textSize = 10.5f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("DIÁRIO CLÍNICO DE SINTOMAS & REAÇÕES PÓS-VACINAÇÃO (BASE ROOM LOCAL)", 28f, currentY + 14f, textPaint)

    currentY += 22f

    if (diaryEntries.isEmpty()) {
      textPaint.color = Color.rgb(100, 116, 139)
      textPaint.textSize = 9f
      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
      canvas.drawText("Nenhuma reação adversa ou sintoma pós-vacinal registado até à data.", 28f, currentY + 16f, textPaint)
      currentY += 26f
    } else {
      // Table header for diary
      paint.color = Color.rgb(241, 245, 249)
      paint.style = Paint.Style.FILL
      canvas.drawRect(20f, currentY, (pageWidth - 20).toFloat(), currentY + 16f, paint)

      textPaint.color = Color.rgb(30, 41, 59)
      textPaint.textSize = 8f
      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      canvas.drawText("Data/Hora", 26f, currentY + 11f, textPaint)
      canvas.drawText("Vacina Associada", 90f, currentY + 11f, textPaint)
      canvas.drawText("Temp.", 215f, currentY + 11f, textPaint)
      canvas.drawText("Sintomas & Reações Registadas", 255f, currentY + 11f, textPaint)
      canvas.drawText("Medidas Tomadas / Medicação", 430f, currentY + 11f, textPaint)

      currentY += 17f

      // Render diary rows (up to 4 entries to fit on page 1 cleanly)
      val entriesToShow = diaryEntries.take(4)
      for (entry in entriesToShow) {
        paint.color = Color.rgb(255, 255, 255)
        paint.style = Paint.Style.FILL
        canvas.drawRect(20f, currentY, (pageWidth - 20).toFloat(), currentY + 28f, paint)

        // Light bottom divider
        paint.color = Color.rgb(226, 232, 240)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.5f
        canvas.drawLine(20f, currentY + 28f, (pageWidth - 20).toFloat(), currentY + 28f, paint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 7.5f
        textPaint.color = Color.rgb(51, 65, 85)
        canvas.drawText("${entry.date} ${entry.time}", 26f, currentY + 12f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val vacNameTrunc = if (entry.vaccineName.length > 22) entry.vaccineName.take(20) + "..." else entry.vaccineName
        canvas.drawText(vacNameTrunc.ifBlank { "Geral / Pós-vacinal" }, 90f, currentY + 12f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val tempStr = if (entry.temperature > 0) "${entry.temperature}ºC" else "--"
        if (entry.temperature >= 38.0) {
          textPaint.color = Color.rgb(220, 38, 38)
          textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        } else {
          textPaint.color = Color.rgb(51, 65, 85)
        }
        canvas.drawText(tempStr, 215f, currentY + 12f, textPaint)

        textPaint.color = Color.rgb(51, 65, 85)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val symptomsStr = entry.symptoms.joinToString(", ")
        val sympTrunc = if (symptomsStr.length > 34) symptomsStr.take(32) + "..." else symptomsStr
        canvas.drawText(sympTrunc.ifBlank { "Nenhum" }, 255f, currentY + 12f, textPaint)

        val actionTrunc = if (entry.actionTaken.length > 30) entry.actionTaken.take(28) + "..." else entry.actionTaken
        canvas.drawText(actionTrunc.ifBlank { entry.notes.take(28) }, 430f, currentY + 12f, textPaint)

        // Subline with observation if any
        if (entry.notes.isNotBlank()) {
          textPaint.textSize = 6.5f
          textPaint.color = Color.rgb(100, 116, 139)
          val obsTrunc = if (entry.notes.length > 60) entry.notes.take(58) + "..." else entry.notes
          canvas.drawText("Obs: $obsTrunc", 255f, currentY + 22f, textPaint)
        }

        currentY += 28f
      }
    }

    currentY += 6f

    // 3. Section: Cronograma e Histórico de Vacinas Administradas (PAV Angola)
    paint.color = Color.rgb(2, 132, 199) // Sky 600
    paint.style = Paint.Style.FILL
    canvas.drawRect(20f, currentY, (pageWidth - 20).toFloat(), currentY + 20f, paint)

    textPaint.color = Color.WHITE
    textPaint.textSize = 10.5f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("HISTÓRICO E CALENDÁRIO VACINAL NACIONAL (PAV ANGOLA)", 28f, currentY + 14f, textPaint)

    currentY += 22f

    // Table Header for Vaccines
    paint.color = Color.rgb(241, 245, 249)
    paint.style = Paint.Style.FILL
    canvas.drawRect(20f, currentY, (pageWidth - 20).toFloat(), currentY + 16f, paint)

    textPaint.color = Color.rgb(30, 41, 59)
    textPaint.textSize = 8f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("Vacina / Antigénio", 26f, currentY + 11f, textPaint)
    canvas.drawText("Dose / Idade", 160f, currentY + 11f, textPaint)
    canvas.drawText("Estado", 240f, currentY + 11f, textPaint)
    canvas.drawText("Data Admin.", 315f, currentY + 11f, textPaint)
    canvas.drawText("Lote", 390f, currentY + 11f, textPaint)
    canvas.drawText("Posto de Vacinação", 450f, currentY + 11f, textPaint)

    currentY += 17f

    // Render up to 10 key vaccines
    val vaccinesToShow = vaccines.take(11)
    for (vac in vaccinesToShow) {
      paint.color = Color.WHITE
      paint.style = Paint.Style.FILL
      canvas.drawRect(20f, currentY, (pageWidth - 20).toFloat(), currentY + 18f, paint)

      // Light bottom line
      paint.color = Color.rgb(241, 245, 249)
      paint.style = Paint.Style.STROKE
      paint.strokeWidth = 0.5f
      canvas.drawLine(20f, currentY + 18f, (pageWidth - 20).toFloat(), currentY + 18f, paint)

      textPaint.color = Color.rgb(15, 23, 42)
      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textPaint.textSize = 7.5f
      val vacName = if (vac.vaccineName.length > 25) vac.vaccineName.take(23) + "..." else vac.vaccineName
      canvas.drawText(vacName, 26f, currentY + 12f, textPaint)

      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      textPaint.color = Color.rgb(71, 85, 105)
      canvas.drawText("${vac.doseLabel} (${vac.targetAgeMonths}m)", 160f, currentY + 12f, textPaint)

      if (vac.status == "COMPLETED") {
        textPaint.color = Color.rgb(22, 163, 74) // Green
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Administrada", 240f, currentY + 12f, textPaint)

        textPaint.color = Color.rgb(51, 65, 85)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(vac.administeredDate.ifBlank { "--" }, 315f, currentY + 12f, textPaint)
      } else {
        textPaint.color = Color.rgb(2, 132, 199) // Sky
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Agendada", 240f, currentY + 12f, textPaint)

        textPaint.color = Color.rgb(100, 116, 139)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Prev: ${vac.scheduledDate.ifBlank { "Breve" }}", 315f, currentY + 12f, textPaint)
      }

      textPaint.color = Color.rgb(100, 116, 139)
      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      canvas.drawText(vac.batchNumber.ifBlank { "--" }, 390f, currentY + 12f, textPaint)

      val postTrunc = if (vac.healthPost.length > 20) vac.healthPost.take(18) + "..." else vac.healthPost
      canvas.drawText(postTrunc.ifBlank { "C.S. Rangel" }, 450f, currentY + 12f, textPaint)

      currentY += 18f
    }

    currentY += 8f

    // 4. Section: Medidas de Crescimento e Desenvolvimento (if available)
    if (growthRecords.isNotEmpty()) {
      val latestGrowth = growthRecords.last()
      paint.color = Color.rgb(248, 250, 252)
      paint.style = Paint.Style.FILL
      val growthRect = RectF(20f, currentY, (pageWidth - 20).toFloat(), currentY + 28f)
      canvas.drawRoundRect(growthRect, 6f, 6f, paint)

      paint.color = Color.rgb(226, 232, 240)
      paint.style = Paint.Style.STROKE
      paint.strokeWidth = 0.5f
      canvas.drawRoundRect(growthRect, 6f, 6f, paint)

      textPaint.color = Color.rgb(30, 41, 59)
      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textPaint.textSize = 8.5f
      canvas.drawText("Última Medição Antropométrica:", 28f, currentY + 12f, textPaint)

      textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      textPaint.color = Color.rgb(71, 85, 105)
      canvas.drawText("Data: ${latestGrowth.date}  |  Peso: ${latestGrowth.weightKg} kg  |  Altura: ${latestGrowth.heightCm} cm  |  Perímetro Cefálico: ${latestGrowth.headCircumferenceCm} cm  |  Nutrição: ${latestGrowth.nutritionalStatus}", 28f, currentY + 23f, textPaint)

      currentY += 34f
    }

    // 5. Pediatrician Notes Box & Validation
    val bottomBoxTop = (pageHeight - 110).toFloat()
    paint.color = Color.rgb(248, 250, 252)
    paint.style = Paint.Style.FILL
    val notesRect = RectF(20f, bottomBoxTop, (pageWidth - 20).toFloat(), bottomBoxTop + 80f)
    canvas.drawRoundRect(notesRect, 6f, 6f, paint)

    paint.color = Color.rgb(203, 213, 225)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 0.8f
    canvas.drawRoundRect(notesRect, 6f, 6f, paint)

    textPaint.color = Color.rgb(15, 23, 42)
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 9f
    canvas.drawText("Observações Médicas & Recomendações do Pediatra:", 28f, bottomBoxTop + 14f, textPaint)

    // Dotted lines for physician notes
    paint.color = Color.rgb(226, 232, 240)
    paint.strokeWidth = 0.8f
    canvas.drawLine(28f, bottomBoxTop + 30f, 320f, bottomBoxTop + 30f, paint)
    canvas.drawLine(28f, bottomBoxTop + 45f, 320f, bottomBoxTop + 45f, paint)
    canvas.drawLine(28f, bottomBoxTop + 60f, 320f, bottomBoxTop + 60f, paint)

    // Doctor signature & stamp box on the right
    canvas.drawLine(360f, bottomBoxTop + 54f, (pageWidth - 36).toFloat(), bottomBoxTop + 54f, paint)
    textPaint.color = Color.rgb(100, 116, 139)
    textPaint.textSize = 7.5f
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    canvas.drawText("Carimbo e Assinatura do Médico Pediatra", 380f, bottomBoxTop + 68f, textPaint)

    // Footer notice
    textPaint.color = Color.rgb(148, 163, 184)
    textPaint.textSize = 7f
    canvas.drawText("Documento gerado pela aplicação CriançaSaúde • Dados persistidos com segurança no dispositivo (Room SQLite).", 20f, (pageHeight - 12).toFloat(), textPaint)

    document.finishPage(page)

    // Save PDF to cache dir
    val pdfDir = File(context.cacheDir, "pdfs")
    if (!pdfDir.exists()) {
      pdfDir.mkdirs()
    }

    val childCleanName = child.fullName.replace(" ", "_").lowercase(Locale.ROOT)
    val pdfFile = File(pdfDir, "boletim_clinico_${childCleanName}.pdf")

    try {
      val outputStream = FileOutputStream(pdfFile)
      document.writeTo(outputStream)
      outputStream.close()
      document.close()

      // Share or open PDF
      val authority = "${context.packageName}.fileprovider"
      val fileUri: Uri = FileProvider.getUriForFile(context, authority, pdfFile)

      if (openDirectly) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(fileUri, "application/pdf")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(viewIntent, "Abrir Relatório Pediátrico em PDF")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
      } else {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, fileUri)
          putExtra(Intent.EXTRA_SUBJECT, "Relatório Pediátrico & Diário Vacinal - ${child.fullName}")
          putExtra(Intent.EXTRA_TEXT, "Exmo(a). Pediatra,\n\nSegue em anexo o relatório clínico de vacinação e o diário de sintomas pós-vacinais de ${child.fullName}, gerado a partir do registo nacional PAV.\n\nCom os melhores cumprimentos,\nFamília de ${child.fullName}")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Partilhar Relatório com o Pediatra (PDF)")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
      }

      Toast.makeText(context, "PDF gerado com sucesso! Pronto a partilhar com o Pediatra.", Toast.LENGTH_SHORT).show()
      return pdfFile
    } catch (e: Exception) {
      document.close()
      e.printStackTrace()
      Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
      return null
    }
  }
}
