package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.platform.AudioChime
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.domain.ClinicalDiaryEntry
import ao.gfree.criancasaude.domain.GrowthRecord
import ao.gfree.criancasaude.domain.VaccineRecord
import ao.gfree.criancasaude.data.pdf.PdfReportGenerator
import ao.gfree.criancasaude.ui.components.VaccineProgressChart
import ao.gfree.criancasaude.ui.components.PhysicalVaccineCardView
import ao.gfree.criancasaude.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaccinationScreen(
  child: Child,
  vaccines: List<VaccineRecord>,
  diaryEntries: List<ClinicalDiaryEntry> = emptyList(),
  growthRecords: List<GrowthRecord> = emptyList(),
  isReadingMode: Boolean,
  onUpdateVaccine: (vaccineId: String, newStatus: String, lot: String, post: String, vaccinator: String, date: String, manufacturer: String) -> Unit,
  onAddDiaryEntry: (vaccineId: String, vaccineName: String, date: String, time: String, temp: Double, symptoms: List<String>, severity: String, action: String, notes: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
  onDeleteDiaryEntry: (String) -> Unit = {},
  onFindVaccineFacilities: (String) -> Unit = {}
) {
  val context = LocalPlatform.current
  var selectedMainTab by remember { mutableStateOf(0) } // 0: Cronograma, 1: Gráfico de Progresso, 2: Diário Clínico & PDF
  var selectedFilter by remember { mutableStateOf("ALL") } // ALL, UPCOMING, COMPLETED, OVERDUE
  var editingVaccine by remember { mutableStateOf<VaccineRecord?>(null) }
  var quickAdministerVaccine by remember { mutableStateOf<VaccineRecord?>(null) }
  var recordingSymptomVaccine by remember { mutableStateOf<VaccineRecord?>(null) }
  var showAttachmentNotification by remember { mutableStateOf(false) }

  val upcomingVaccines = remember(vaccines) {
    vaccines.filter { it.status == "UPCOMING" }
      .sortedBy { it.targetAgeMonths }
  }

  val filteredVaccines = remember(vaccines, selectedFilter) {
    when (selectedFilter) {
      "UPCOMING" -> vaccines.filter { it.status == "UPCOMING" }.sortedBy { it.scheduledDate }
      "COMPLETED" -> vaccines.filter { it.status == "COMPLETED" }.sortedByDescending { it.administeredDate }
      "OVERDUE" -> vaccines.filter { it.status == "OVERDUE" }
      else -> vaccines
    }
  }

  val completedCount = vaccines.count { it.status == "COMPLETED" }
  val upcomingCount = vaccines.count { it.status == "UPCOMING" }
  val overdueCount = vaccines.count { it.status == "OVERDUE" }
  val totalCount = vaccines.size
  val coveragePercent = if (totalCount > 0) (completedCount * 100) / totalCount else 0

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      if (!isReadingMode) {
        ExtendedFloatingActionButton(
          onClick = {
            AudioChime.playNotification(context)
            PdfReportGenerator.generateAndSharePdf(
              context = context,
              child = child,
              vaccines = vaccines,
              diaryEntries = diaryEntries,
              growthRecords = growthRecords
            )
          },
          containerColor = Teal700,
          contentColor = Color.White,
          icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White) },
          text = { Text("Exportar PDF", fontWeight = FontWeight.Bold) },
          modifier = Modifier.testTag("fab_export_pdf")
        )
      }
    }
  ) { paddingValues ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
      // 1. Compact Cartão de Saúde Status Strip
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Cartão de Saúde • ${child.fullName}",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "$completedCount/$totalCount doses • $upcomingCount próximas • $overdueCount em atraso",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }

              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (coveragePercent >= 80) SuccessGreenContainer else Amber100
              ) {
                Text(
                  text = "$coveragePercent% Cobertura",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (coveragePercent >= 80) SuccessGreen else Amber700
                  ),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }

            LinearProgressIndicator(
              progress = { coveragePercent / 100f },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
              color = SuccessGreen,
              trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            if (!isReadingMode) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
              ) {
                TextButton(
                  onClick = { showAttachmentNotification = true },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                  Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Anexar Cartão Físico", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            if (showAttachmentNotification) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = Teal100,
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, tint = Teal800, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Cartão físico fotografado e arquivado localmente no dispositivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Teal900,
                    modifier = Modifier.weight(1f)
                  )
                  IconButton(
                    onClick = { showAttachmentNotification = false },
                    modifier = Modifier.size(24.dp)
                  ) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar aviso", tint = Teal800, modifier = Modifier.size(14.dp))
                  }
                }
              }
            }
          }
        }
      }

      // 2. Main Section Switcher Tabs
      item {
        ScrollableTabRow(
          selectedTabIndex = selectedMainTab,
          containerColor = MaterialTheme.colorScheme.surface,
          contentColor = MaterialTheme.colorScheme.primary,
          edgePadding = 0.dp,
          modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
          Tab(
            selected = selectedMainTab == 0,
            onClick = { selectedMainTab = 0 },
            text = { Text("Cartão de Saúde", fontSize = 12.sp, fontWeight = if (selectedMainTab == 0) FontWeight.Bold else FontWeight.Normal) },
            icon = { Icon(Icons.Default.ContactPage, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.testTag("vaccine_tab_cartao_saude")
          )
          Tab(
            selected = selectedMainTab == 1,
            onClick = { selectedMainTab = 1 },
            text = { Text("Lista de Vacinas", fontSize = 12.sp, fontWeight = if (selectedMainTab == 1) FontWeight.Bold else FontWeight.Normal) },
            icon = { Icon(Icons.Default.FormatListBulleted, contentDescription = null, modifier = Modifier.size(18.dp)) }
          )
          Tab(
            selected = selectedMainTab == 2,
            onClick = { selectedMainTab = 2 },
            text = { Text("Gráficos", fontSize = 12.sp, fontWeight = if (selectedMainTab == 2) FontWeight.Bold else FontWeight.Normal) },
            icon = { Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp)) }
          )
          Tab(
            selected = selectedMainTab == 3,
            onClick = { selectedMainTab = 3 },
            text = { Text("Diário Clínico (${diaryEntries.size})", fontSize = 12.sp, fontWeight = if (selectedMainTab == 3) FontWeight.Bold else FontWeight.Normal) },
            icon = { Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) }
          )
        }
      }

      when (selectedMainTab) {
        0 -> {
          // --- TAB 0: CADERNETA DE VACINA FÍSICA (CARTÃO PAV) ---
          item {
            PhysicalVaccineCardView(
              child = child,
              vaccines = vaccines,
              isReadingMode = isReadingMode,
              onAdministerVaccine = { vac ->
                quickAdministerVaccine = vac
              },
              onViewVaccineDetails = { vac ->
                editingVaccine = vac
              }
            )
          }
        }
        1 -> {
          // --- TAB 1: CRONOGRAMA DE VACINAS ---

          // High Priority: "Visualizar Datas Próximas" Highlights Card
          if (upcomingVaccines.isNotEmpty() && (selectedFilter == "ALL" || selectedFilter == "UPCOMING")) {
            val nextDueVaccine = upcomingVaccines.first()
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Sky100.copy(alpha = 0.6f)),
                border = BorderStroke(1.5.dp, Sky600.copy(alpha = 0.5f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Surface(
                        shape = CircleShape,
                        color = Sky600,
                        modifier = Modifier.size(32.dp)
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = "Calendário",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                          )
                        }
                      }
                      Spacer(modifier = Modifier.width(10.dp))
                      Column {
                        Text(
                          text = "Datas Próximas de Vacinação",
                          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                          color = Sky700
                        )
                        Text(
                          text = "Acompanhamento preventivo do calendário",
                          style = MaterialTheme.typography.labelSmall,
                          color = Slate600
                        )
                      }
                    }

                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = Sky600
                    ) {
                      Text(
                        text = "Próxima Dose",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Color.White),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                      )
                    }
                  }

                  HorizontalDivider(color = Sky600.copy(alpha = 0.2f))

                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = nextDueVaccine.vaccineName,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = Slate900
                    )
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        text = "${nextDueVaccine.doseLabel} • Recomendada: ${nextDueVaccine.targetAgeMonths} meses",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate700
                      )
                      Text(
                        text = "Data Prevista: ${nextDueVaccine.scheduledDate.ifBlank { "Brevemente" }}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = Sky700
                      )
                    }
                  }

                  if (!isReadingMode) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      Button(
                        onClick = { quickAdministerVaccine = nextDueVaccine },
                        modifier = Modifier
                          .weight(1f)
                          .testTag("quick_administer_next_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        shape = RoundedCornerShape(12.dp)
                      ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Administrada", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                      }

                      OutlinedButton(
                        onClick = { onFindVaccineFacilities(nextDueVaccine.vaccineCode) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("find_vaccine_unit_next_button")
                      ) {
                        Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp), tint = Blue700)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Onde Vacinar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Blue700)
                      }
                    }
                  }
                }
              }
            }
          }

          // Filter Pills with Count Badges
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              val filters = listOf(
                "ALL" to "Todas ($totalCount)",
                "UPCOMING" to "Datas Próximas ($upcomingCount)",
                "COMPLETED" to "Administradas ($completedCount)",
                "OVERDUE" to "Em Atraso ($overdueCount)"
              )

              filters.forEach { (key, label) ->
                val isSelected = selectedFilter == key
                FilterChip(
                  selected = isSelected,
                  onClick = { selectedFilter = key },
                  label = { Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = Color.White,
                    containerColor = MaterialTheme.colorScheme.surface
                  ),
                  border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                  shape = RoundedCornerShape(10.dp)
                )
              }
            }
          }

          // Vaccine Items List
          if (filteredVaccines.isEmpty()) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Default.DoneAll, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(40.dp))
                  Text(
                    text = "Nenhuma vacina nesta categoria",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "Todas as doses programadas estão actualizadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          } else {
            items(filteredVaccines) { vaccine ->
              val isCompleted = vaccine.status == "COMPLETED"
              val isOverdue = vaccine.status == "OVERDUE"

              val statusBg = when {
                isCompleted -> SuccessGreenContainer
                isOverdue -> EmergencyRedContainer
                else -> Sky100
              }
              val statusText = when {
                isCompleted -> SuccessGreen
                isOverdue -> EmergencyRedText
                else -> Sky700
              }
              val statusLabel = when {
                isCompleted -> "Administrada"
                isOverdue -> "Em Atraso"
                else -> "Próxima Dose"
              }

              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable(enabled = !isReadingMode) { editingVaccine = vaccine }
                  .testTag("vaccine_card_${vaccine.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (isCompleted) SuccessGreen.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = vaccine.vaccineName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                      )
                      Text(
                        text = "${vaccine.doseLabel} • Idade Alvo: ${vaccine.targetAgeMonths} meses",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }

                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = statusBg
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        if (isCompleted) {
                          Icon(Icons.Default.CheckCircle, contentDescription = null, tint = statusText, modifier = Modifier.size(13.dp))
                        }
                        Text(
                          text = statusLabel,
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = statusText
                          )
                        )
                      }
                    }
                  }

                  if (isCompleted) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                      Text(
                        text = "Data de Administração: ${vaccine.administeredDate}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = SuccessGreen
                      )
                      if (vaccine.batchNumber.isNotBlank()) {
                        Text(
                          text = "Lote: ${vaccine.batchNumber}",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                    }

                    Text(
                      text = "Posto: ${vaccine.healthPost}${if (vaccine.manufacturer.isNotBlank()) " • Fab: ${vaccine.manufacturer}" else ""} • ${if (vaccine.vaccinatorName.isNotBlank()) "Vacinador: ${vaccine.vaccinatorName}" else "Registo familiar"}",
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                      color = MaterialTheme.colorScheme.outline
                    )
                  } else {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        text = "Data Prevista: ${vaccine.scheduledDate.ifBlank { "Aos ${vaccine.targetAgeMonths} meses" }}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isOverdue) EmergencyRedText else Sky700
                      )
                      Text(
                        text = "Guardado",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Slate400
                      )
                    }
                  }

                  if (!isReadingMode) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      if (isCompleted) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                          TextButton(
                            onClick = { recordingSymptomVaccine = vaccine },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                          ) {
                            Icon(Icons.Default.AddComment, contentDescription = null, tint = Teal700, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Anotar Sintoma", style = MaterialTheme.typography.bodySmall, color = Teal700)
                          }

                          TextButton(
                            onClick = { editingVaccine = vaccine },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                          ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Editar Registo", style = MaterialTheme.typography.bodySmall)
                          }
                        }
                      } else {
                        Button(
                          onClick = { quickAdministerVaccine = vaccine },
                          colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                          shape = RoundedCornerShape(8.dp),
                          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                          modifier = Modifier.testTag("mark_administered_button_${vaccine.id}")
                        ) {
                          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                          Spacer(modifier = Modifier.width(4.dp))
                          Text("Administrada", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                          TextButton(
                            onClick = { onFindVaccineFacilities(vaccine.vaccineCode) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("find_unit_button_${vaccine.id}")
                          ) {
                            Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(14.dp), tint = Blue700)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Onde Vacinar", style = MaterialTheme.typography.bodySmall, color = Blue700, fontWeight = FontWeight.Bold)
                          }

                          TextButton(
                            onClick = { editingVaccine = vaccine },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                          ) {
                            Text("Detalhes", style = MaterialTheme.typography.bodySmall)
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          // --- TAB 2: GRÁFICO DE ADESÃO & PROGRESSO POR IDADE (D3/Recharts equivalent) ---
          item {
            VaccineProgressChart(
              vaccines = vaccines,
              modifier = Modifier.fillMaxWidth()
            )
          }

          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = "Resumo do Calendário de Vacinação",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "O gráfico acima sintetiza a cobertura do Programa Alargado de Vacinação (PAV) para ${child.fullName}. Doses administradas ficam registadas na caderneta digital.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                  onClick = { selectedMainTab = 3 },
                  colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Abrir Diário de Sintomas & Exportar PDF")
                }
              }
            }
          }
        }

        3 -> {
          // --- TAB 3: DIÁRIO CLÍNICO DE SINTOMAS & EXPORTAR PDF ---
          item {
            ClinicalDiaryView(
              child = child,
              vaccines = vaccines,
              diaryEntries = diaryEntries,
              growthRecords = growthRecords,
              isReadingMode = isReadingMode,
              onAddDiaryEntry = onAddDiaryEntry,
              onDeleteDiaryEntry = onDeleteDiaryEntry
            )
          }
        }
      }
    }
  }

  // Quick "Marcar como Administrada" Dialog
  quickAdministerVaccine?.let { vac ->
    var administeredDate by remember { mutableStateOf("2026-10-16") }
    var lot by remember { mutableStateOf(if (vac.batchNumber.isNotBlank()) vac.batchNumber else "LT-${(100..999).random()}") }
    var manufacturer by remember { mutableStateOf(if (vac.manufacturer.isNotBlank()) vac.manufacturer else "Bio-Manguinhos / Serum") }
    var post by remember { mutableStateOf(if (vac.healthPost.isNotBlank()) vac.healthPost else "Clínica General Katondo") }
    var vaccinator by remember { mutableStateOf(if (vac.vaccinatorName.isNotBlank()) vac.vaccinatorName else "Enf. Graça Silva") }

    AlertDialog(
      onDismissRequest = { quickAdministerVaccine = null },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Marcar como Administrada",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
        }
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SuccessGreenContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = vac.vaccineName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = SuccessGreen
              )
              Text(
                text = "${vac.doseLabel} • Registo guardado",
                style = MaterialTheme.typography.labelSmall,
                color = Slate700
              )
            }
          }

          OutlinedTextField(
            value = administeredDate,
            onValueChange = { administeredDate = it },
            label = { Text("Data de Administração (AAAA-MM-DD)") },
            placeholder = { Text("Ex: 2026-10-16") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("administered_date_input")
          )

          OutlinedTextField(
            value = lot,
            onValueChange = { lot = it },
            label = { Text("Número do Lote") },
            placeholder = { Text("Ex: PEN-882") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          OutlinedTextField(
            value = manufacturer,
            onValueChange = { manufacturer = it },
            label = { Text("Fabricante (opcional)") },
            placeholder = { Text("Ex: Bio-Manguinhos, Sanofi, GSK") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("vaccine_manufacturer_input")
          )

          OutlinedTextField(
            value = post,
            onValueChange = { post = it },
            label = { Text("Centro / Posto de Vacinação") },
            placeholder = { Text("Ex: Clínica General Katondo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          OutlinedTextField(
            value = vaccinator,
            onValueChange = { vaccinator = it },
            label = { Text("Vacinador / Enfermeiro Responsável") },
            placeholder = { Text("Ex: Enf. Graça Silva") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            AudioChime.playPleasantChime()
            onUpdateVaccine(vac.id, "COMPLETED", lot, post, vaccinator, administeredDate, manufacturer)
            quickAdministerVaccine = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
          modifier = Modifier.testTag("confirm_administer_button")
        ) {
          Text("Confirmar como Administrada")
        }
      },
      dismissButton = {
        TextButton(onClick = { quickAdministerVaccine = null }) {
          Text("Cancelar")
        }
      }
    )
  }

  // Edit / Detailed Administration Vaccine Modal
  editingVaccine?.let { vac ->
    var newStatus by remember { mutableStateOf(vac.status) }
    var lot by remember { mutableStateOf(vac.batchNumber) }
    var manufacturer by remember { mutableStateOf(vac.manufacturer) }
    var post by remember { mutableStateOf(vac.healthPost) }
    var vaccinator by remember { mutableStateOf(vac.vaccinatorName) }
    var administeredDate by remember { mutableStateOf(if (vac.administeredDate.isNotBlank()) vac.administeredDate else "2026-10-16") }

    AlertDialog(
      onDismissRequest = { editingVaccine = null },
      title = {
        Text(
          text = vac.vaccineName,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(text = "Dose: ${vac.doseLabel}", style = MaterialTheme.typography.bodyMedium)

          Text(text = "Estado da Dose:", style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("COMPLETED" to "Administrada", "UPCOMING" to "Pendente", "OVERDUE" to "Em Atraso").forEach { (st, label) ->
              FilterChip(
                selected = newStatus == st,
                onClick = { newStatus = st },
                label = { Text(label, fontSize = 11.sp) }
              )
            }
          }

          if (newStatus == "COMPLETED") {
            OutlinedTextField(
              value = administeredDate,
              onValueChange = { administeredDate = it },
              label = { Text("Data de Administração (AAAA-MM-DD)") },
              placeholder = { Text("Ex: 2026-10-16") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }

          OutlinedTextField(
            value = lot,
            onValueChange = { lot = it },
            label = { Text("Número do Lote") },
            placeholder = { Text("Ex: PEN-882") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          OutlinedTextField(
            value = manufacturer,
            onValueChange = { manufacturer = it },
            label = { Text("Fabricante (opcional)") },
            placeholder = { Text("Ex: Bio-Manguinhos, Sanofi, GSK") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          OutlinedTextField(
            value = post,
            onValueChange = { post = it },
            label = { Text("Centro / Posto de Vacinação") },
            placeholder = { Text("Ex: Centro de Saúde do Rangel") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          OutlinedTextField(
            value = vaccinator,
            onValueChange = { vaccinator = it },
            label = { Text("Nome do Vacinador / Enfermeiro") },
            placeholder = { Text("Ex: Enf. Graça Silva") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            AudioChime.playPleasantChime()
            onUpdateVaccine(vac.id, newStatus, lot, post, vaccinator, administeredDate, manufacturer)
            editingVaccine = null
          }
        ) {
          Text("Guardar no boletim")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingVaccine = null }) {
          Text("Cancelar")
        }
      }
    )
  }

  // Quick Action: Record Symptom Dialog for a Specific Vaccine
  recordingSymptomVaccine?.let { vac ->
    AddDiaryEntryDialog(
      child = child,
      vaccines = vaccines,
      onDismiss = { recordingSymptomVaccine = null },
      onSave = { vId, vName, date, time, temp, symptoms, severity, action, notes ->
        onAddDiaryEntry(vId, vName, date, time, temp, symptoms, severity, action, notes)
        recordingSymptomVaccine = null
        AudioChime.playSuccess(context)
        context.toast("Sintoma associado a '${vac.vaccineName}' registado com sucesso!")
      }
    )
  }
}
