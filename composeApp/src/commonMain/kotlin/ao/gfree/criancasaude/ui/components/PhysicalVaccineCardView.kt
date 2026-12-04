package ao.gfree.criancasaude.ui.components

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.platform.AudioChime
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.domain.VaccineRecord
import ao.gfree.criancasaude.data.pdf.PdfReportGenerator
import ao.gfree.criancasaude.ui.theme.*

// Authentic Paper and Ink Stamp colors for Cartão de Saúde
private val PaperCream = Color(0xFFFFFDF5)
private val PaperBorderColor = Color(0xFFCBB98E)
private val OfficialBlueStamp = Color(0xFF1D4ED8)
private val OfficialGreenStamp = Color(0xFF15803D)
private val OfficialRedNotice = Color(0xFFB91C1C)
private val GridBorderColor = Color(0xFFCBD5E1)

@Composable
fun PhysicalVaccineCardView(
  child: Child,
  vaccines: List<VaccineRecord>,
  isReadingMode: Boolean,
  onAdministerVaccine: (VaccineRecord) -> Unit,
  onViewVaccineDetails: (VaccineRecord) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalPlatform.current
  val completedCount = vaccines.count { it.status == "COMPLETED" }
  val totalCount = vaccines.size
  val coveragePercent = if (totalCount > 0) (completedCount * 100) / totalCount else 0

  val nextUrgentVaccine = remember(vaccines) {
    vaccines.firstOrNull { it.status == "OVERDUE" }
      ?: vaccines.filter { it.status == "UPCOMING" }.minByOrNull { it.targetAgeMonths }
  }

  val ageCohorts = remember(vaccines) {
    val standardLabels = mapOf(
      0 to "À Nascença (0 meses)",
      2 to "Aos 2 Meses",
      3 to "Aos 3 Meses",
      4 to "Aos 4 Meses",
      6 to "Aos 6 Meses",
      9 to "Aos 9 Meses",
      12 to "Aos 12 Meses",
      15 to "Aos 15 Meses",
      18 to "Aos 18 Meses (Reforço)"
    )
    vaccines
      .map { it.targetAgeMonths }
      .distinct()
      .sorted()
      .map { age -> age to (standardLabels[age] ?: "Aos $age Meses") }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("cartao_de_saude_view"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Official Cartão de Saúde Booklet Card
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      colors = CardDefaults.cardColors(containerColor = PaperCream),
      border = BorderStroke(2.dp, PaperBorderColor),
      elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // 1. Official Cartão de Saúde Cover / Masthead
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.5.dp, Teal800.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .background(Color.White)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(Teal800)
              .padding(horizontal = 12.dp, vertical = 10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.2f),
                  modifier = Modifier.size(30.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.VerifiedUser,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "CARTÃO DE SAÚDE DA CRIANÇA",
                    style = MaterialTheme.typography.titleSmall.copy(
                      fontWeight = FontWeight.Black,
                      letterSpacing = 0.5.sp,
                      color = Color.White
                    )
                  )
                  Text(
                    text = "REPÚBLICA DE ANGOLA • MINSA • PAV",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color.White.copy(alpha = 0.9f)
                    )
                  )
                }
              }

              Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White.copy(alpha = 0.18f)
              ) {
                Text(
                  text = "ANG-${child.id.take(6).uppercase()}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 10.sp
                  ),
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
              }
            }
          }

          // 2. Child Identification Grid on the Cartão de Saúde
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "NOME DA CRIANÇA",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                  color = Slate500
                )
                Text(
                  text = child.fullName.uppercase(),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Slate900
                )
              }

              Surface(
                shape = RoundedCornerShape(8.dp),
                color = EmergencyRedContainer,
                border = BorderStroke(1.dp, OfficialRedNotice.copy(alpha = 0.45f))
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = "SANGUE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = OfficialRedNotice
                  )
                  Text(
                    text = child.bloodType,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                    color = OfficialRedNotice
                  )
                }
              }
            }

            HorizontalDivider(thickness = 0.5.dp, color = GridBorderColor)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "NASCIMENTO",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                  color = Slate500
                )
                Text(
                  text = child.birthDate,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                  color = Slate900
                )
              }
              Column(modifier = Modifier.weight(0.7f)) {
                Text(
                  text = "SEXO",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                  color = Slate500
                )
                Text(
                  text = if (child.gender == "M") "MASCULINO" else "FEMININO",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = Slate900
                )
              }
              Column(modifier = Modifier.weight(1.1f)) {
                Text(
                  text = "UNIDADE SANITÁRIA",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                  color = Slate500
                )
                Text(
                  text = child.healthCenter,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = Teal800,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }

            if (child.allergies.isNotBlank() && child.allergies != "Nenhuma conhecida" && child.allergies != "Nenhuma alergia conhecida") {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = EmergencyRedContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = "ALERTA ALERGIA: ${child.allergies}",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = OfficialRedNotice),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }
        }

        // 3. Próxima Vacina no Cartão Callout
        if (nextUrgentVaccine != null) {
          val isOverdue = nextUrgentVaccine.status == "OVERDUE"
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isOverdue) EmergencyRedContainer else Sky100,
            border = BorderStroke(1.dp, if (isOverdue) OfficialRedNotice.copy(alpha = 0.5f) else Sky600.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (isOverdue) "VACINA EM ATRASO NO CARTÃO" else "PRÓXIMA VACINA NO CARTÃO",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    color = if (isOverdue) OfficialRedNotice else Sky700
                  )
                )
                Text(
                  text = "${nextUrgentVaccine.vaccineName} • ${nextUrgentVaccine.doseLabel}",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = Slate900
                )
                Text(
                  text = "Data prevista: ${nextUrgentVaccine.scheduledDate.ifBlank { "Conforme idade" }}",
                  style = MaterialTheme.typography.labelSmall,
                  color = Slate600
                )
              }

              if (!isReadingMode) {
                Button(
                  onClick = { onAdministerVaccine(nextUrgentVaccine) },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = if (isOverdue) OfficialRedNotice else Teal700,
                    contentColor = Color.White
                  ),
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("cartao_stamp_next_button")
                ) {
                  Icon(Icons.Default.Approval, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Carimbar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        // 4. Summary Bar & Print
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Verified, contentDescription = null, tint = OfficialGreenStamp, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "$completedCount de $totalCount doses carimbadas ($coveragePercent%)",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Slate800
            )
          }

          TextButton(
            onClick = {
              AudioChime.playNotification(context)
              PdfReportGenerator.generateAndSharePdf(
                context = context,
                child = child,
                vaccines = vaccines,
                diaryEntries = emptyList(),
                growthRecords = emptyList()
              )
            },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Imprimir Cartão", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }

        // 5. Physical Cartão de Saúde Age Cohort Grids (2-Row Spacious Cells)
        Text(
          text = "QUADRO OFICIAL DE REGISTO VACINAL (PAV)",
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            color = Slate800,
            letterSpacing = 0.5.sp
          )
        )

        ageCohorts.forEach { (age, ageLabel) ->
          val cohortVaccines = vaccines.filter { it.targetAgeMonths == age }
          if (cohortVaccines.isNotEmpty()) {
            PhysicalAgeCohortCard(
              cohortLabel = ageLabel,
              vaccines = cohortVaccines,
              isReadingMode = isReadingMode,
              onAdminister = onAdministerVaccine,
              onViewDetails = onViewVaccineDetails
            )
          }
        }

        // 6. Official MINSA Validation Stamp Footer
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, PaperBorderColor, RoundedCornerShape(10.dp))
            .background(Color.White, RoundedCornerShape(10.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "VALIDAÇÃO DO POSTO DE VACINAÇÃO",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Slate700)
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(72.dp)
                .border(2.dp, OfficialBlueStamp, CircleShape)
                .padding(4.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
              ) {
                Text(
                  text = "MINSA • PAV",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    color = OfficialBlueStamp
                  )
                )
                Text(
                  text = "ANGOLA",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = OfficialBlueStamp
                  )
                )
                Text(
                  text = "VALIDADO",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    color = OfficialGreenStamp
                  )
                )
              }
            }

            Column(
              modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                text = "Unidade: ${child.healthCenter}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = Slate800
              )
              Text(
                text = "Responsável Técnico PAV: ____________________",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Slate500
              )
              Text(
                text = "Apresente este Cartão de Saúde em todas as consultas e campanhas de vacinação.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontStyle = FontStyle.Italic),
                color = Slate600
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PhysicalAgeCohortCard(
  cohortLabel: String,
  vaccines: List<VaccineRecord>,
  isReadingMode: Boolean,
  onAdminister: (VaccineRecord) -> Unit,
  onViewDetails: (VaccineRecord) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .border(1.dp, GridBorderColor, RoundedCornerShape(10.dp))
      .background(Color.White)
  ) {
    val cohortCompleted = vaccines.count { it.status == "COMPLETED" }
    val allDone = cohortCompleted == vaccines.size

    Surface(
      color = if (allDone) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = cohortLabel.uppercase(),
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            color = if (allDone) OfficialGreenStamp else Slate800,
            letterSpacing = 0.4.sp
          )
        )
        Text(
          text = "$cohortCompleted/${vaccines.size} Carimbadas",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = if (allDone) OfficialGreenStamp else Amber700
          )
        )
      }
    }

    HorizontalDivider(thickness = 1.dp, color = GridBorderColor)

    vaccines.forEachIndexed { index, vac ->
      val isCompleted = vac.status == "COMPLETED"
      val isOverdue = vac.status == "OVERDUE"

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clickable {
            if (isCompleted || isReadingMode) onViewDetails(vac) else onAdminister(vac)
          }
          .background(if (index % 2 == 1) Color(0xFFFAFAFA) else Color.White)
          .padding(10.dp)
          .testTag("cartao_vaccine_cell_${vac.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Row 1: Antigen badge + Name + Ink Stamp
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (isCompleted) Teal50 else if (isOverdue) EmergencyRedContainer else Slate100,
              border = BorderStroke(
                1.dp,
                if (isCompleted) Teal700.copy(alpha = 0.35f)
                else if (isOverdue) OfficialRedNotice.copy(alpha = 0.4f)
                else GridBorderColor
              )
            ) {
              Text(
                text = vac.vaccineCode.ifBlank { "PAV" },
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Black,
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  color = if (isCompleted) Teal800 else if (isOverdue) OfficialRedNotice else Slate700
                ),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = vac.vaccineName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = Slate900
              )
              Text(
                text = vac.doseLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = Slate500
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          // Physical Ink Stamp / Action Badge
          when {
            isCompleted -> {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFDCFCE7),
                border = BorderStroke(1.5.dp, OfficialGreenStamp)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    Icons.Default.Check,
                    contentDescription = "Administrada",
                    tint = OfficialGreenStamp,
                    modifier = Modifier.size(12.dp)
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = "ADMINISTRADA",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Black,
                      color = OfficialGreenStamp
                    )
                  )
                }
              }
            }
            isOverdue -> {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = EmergencyRedContainer,
                border = BorderStroke(1.5.dp, OfficialRedNotice),
                modifier = Modifier
                  .clickable(enabled = !isReadingMode) { onAdminister(vac) }
                  .testTag("stamp_vaccine_${vac.id}")
              ) {
                Text(
                  text = if (isReadingMode) "EM ATRASO" else "REGULARIZAR",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    color = OfficialRedNotice
                  ),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
              }
            }
            else -> {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = Amber100,
                border = BorderStroke(1.dp, Amber600),
                modifier = Modifier
                  .clickable(enabled = !isReadingMode) { onAdminister(vac) }
                  .testTag("stamp_vaccine_${vac.id}")
              ) {
                Text(
                  text = if (isReadingMode) "PREVISTA" else "CARIMBAR",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Amber700
                  ),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
              }
            }
          }
        }

        // Row 2: Bordered physical card cells (DATA | LOTE | POSTO)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          CartaoFieldBox(
            label = if (isCompleted) "DATA ADMIN." else "DATA PREV.",
            value = if (isCompleted) vac.administeredDate.ifBlank { "Registada" } else vac.scheduledDate.ifBlank { "--" },
            valueColor = if (isCompleted) OfficialGreenStamp else Slate600,
            isMonospace = true,
            modifier = Modifier.weight(1f)
          )
          CartaoFieldBox(
            label = "LOTE / FAB.",
            value = if (isCompleted) {
              val lotText = vac.batchNumber.ifBlank { "MINSA-01" }
              if (vac.manufacturer.isNotBlank()) "$lotText • ${vac.manufacturer}" else lotText
            } else {
              "A preencher"
            },
            valueColor = if (isCompleted) Slate800 else Slate400,
            isMonospace = true,
            modifier = Modifier.weight(0.95f)
          )
          CartaoFieldBox(
            label = "POSTO / VACINADOR",
            value = if (isCompleted) {
              vac.vaccinatorName.ifBlank { vac.healthPost }.ifBlank { "Unidade PAV" }
            } else {
              vac.healthPost.ifBlank { "Centro de Saúde" }
            },
            valueColor = if (isCompleted) Slate800 else Slate500,
            isMonospace = false,
            modifier = Modifier.weight(1.25f)
          )
        }
      }

      if (index < vaccines.size - 1) {
        HorizontalDivider(thickness = 1.dp, color = GridBorderColor.copy(alpha = 0.7f))
      }
    }
  }
}

@Composable
private fun CartaoFieldBox(
  label: String,
  value: String,
  valueColor: Color,
  isMonospace: Boolean,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .border(0.75.dp, GridBorderColor, RoundedCornerShape(6.dp))
      .background(Color(0xFFF8FAFC), RoundedCornerShape(6.dp))
      .padding(horizontal = 7.dp, vertical = 5.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
      color = Slate500,
      maxLines = 1
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default,
        color = valueColor
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
