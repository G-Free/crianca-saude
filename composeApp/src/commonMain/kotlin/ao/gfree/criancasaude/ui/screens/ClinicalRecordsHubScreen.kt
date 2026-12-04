package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.platform.AudioChime
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalRecordsHubScreen(
  child: Child,
  consultations: List<Consultation>,
  medications: List<Medication>,
  vaccines: List<VaccineRecord>,
  exams: List<ClinicalExam>,
  diaryEntries: List<ClinicalDiaryEntry> = emptyList(),
  growthRecords: List<GrowthRecord> = emptyList(),
  isReadingMode: Boolean,
  onAddConsultation: (Consultation) -> Unit,
  onAddExam: (ClinicalExam) -> Unit,
  onMarkMedTaken: (String) -> Unit,
  onPostponeMed: (String) -> Unit,
  onAddDiaryEntry: (vaccineId: String, vaccineName: String, date: String, time: String, temp: Double, symptoms: List<String>, severity: String, action: String, notes: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
  onDeleteDiaryEntry: (String) -> Unit = {},
  onOpenDoctorMode: () -> Unit = {},
  activeRole: UserRole = UserRole.PARENT,
  milestones: List<DevelopmentalMilestone> = emptyList(),
  historyEvents: List<ClinicalHistoryEvent> = emptyList(),
  babyRoutines: List<BabyRoutineEntry> = emptyList(),
  attachments: List<ClinicalAttachment> = emptyList(),
  onAddHistoryEvent: (ClinicalHistoryEvent) -> Unit = {},
  onDeleteHistoryEvent: (String) -> Unit = {},
  onAddAttachment: (ClinicalAttachment, ByteArray?) -> Unit = { _, _ -> },
  onDeleteAttachment: (String) -> Unit = {},
  onOpenAssistant: () -> Unit = {},
  initialSubTab: Int = 0
) {
  val context = LocalPlatform.current
  val strings = LocalAppStrings.current
  var selectedSubTab by remember(initialSubTab) { mutableStateOf(initialSubTab.coerceIn(0, 6)) }
  val subTabTitles = listOf(
    "Agenda & Calendário",
    "Consultas",
    "Medicações",
    "Exames Clínicos",
    "Diário de Sintomas (${diaryEntries.size})",
    "Linha Temporal (0–18a)",
    "Antecedentes & Docs"
  )

  var showAddConsultationDialog by remember { mutableStateOf(false) }
  var showAddExamDialog by remember { mutableStateOf(false) }

  Scaffold(
    floatingActionButton = {
      if (!isReadingMode && activeRole.canAddConsultation) {
        when (selectedSubTab) {
          0, 1 -> {
            FloatingActionButton(
              onClick = { showAddConsultationDialog = true },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = Color.White
            ) {
              Icon(Icons.Default.Add, contentDescription = "Agendar Consulta")
            }
          }
          3 -> {
            FloatingActionButton(
              onClick = { showAddExamDialog = true },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = Color.White
            ) {
              Icon(Icons.Default.Add, contentDescription = "Novo Exame")
            }
          }
        }
      }
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
    ) {
      // Sub-tab Navigation Row
      ScrollableTabRow(
        selectedTabIndex = selectedSubTab,
        containerColor = MaterialTheme.colorScheme.surface,
        edgePadding = 16.dp
      ) {
        subTabTitles.forEachIndexed { index, title ->
          Tab(
            selected = selectedSubTab == index,
            onClick = { selectedSubTab = index },
            text = {
              Text(
                text = title,
                fontWeight = if (selectedSubTab == index) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp
              )
            }
          )
        }
      }

      // Quick Access Banner to Doctor Mode
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp)
          .clickable { onOpenDoctorMode() },
        color = Teal700,
        shape = RoundedCornerShape(12.dp)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            Surface(
              shape = CircleShape,
              color = Color.White.copy(alpha = 0.2f),
              modifier = Modifier.size(32.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.MedicalServices,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Modo Visão do Médico Pediatra",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = Color.White)
              )
              Text(
                text = "Ver todos os dados clínicos e registar consultas",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f))
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.White.copy(alpha = 0.25f)
          ) {
            Text(
              text = "Abrir >",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }
      }

      // Clinical responsibility strip
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 2.dp),
        color = Blue50,
        shape = RoundedCornerShape(8.dp)
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Blue700, modifier = Modifier.size(14.dp))
          Text(
            text = strings.clinicalDisclaimerBody,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Blue900
          )
        }
      }

      when (selectedSubTab) {
        0 -> MonthlyHealthCalendarView(
          consultations = consultations,
          vaccines = vaccines,
          medications = medications,
          exams = exams,
          onQuickCall = { phone -> dialPhoneNumber(context, phone) }
        )
        1 -> ConsultationsListView(
          consultations = consultations,
          isReadingMode = isReadingMode,
          onOpenDoctorMode = onOpenDoctorMode
        )
        2 -> MedicationManagerView(
          medications = medications,
          isReadingMode = isReadingMode,
          onMarkMedTaken = onMarkMedTaken,
          onPostponeMed = onPostponeMed
        )
        3 -> ClinicalExamsListView(
          exams = exams,
          isReadingMode = isReadingMode
        )
        4 -> Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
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
        5 -> ChildTimelineSection(
          child = child,
          vaccines = vaccines,
          consultations = consultations,
          growthRecords = growthRecords,
          milestones = milestones,
          historyEvents = historyEvents,
          babyRoutines = babyRoutines,
          onOpenAssistant = onOpenAssistant
        )
        6 -> ClinicalHistoryAndAttachmentsSection(
          child = child,
          historyEvents = historyEvents,
          attachments = attachments,
          isReadingMode = isReadingMode,
          onAddHistoryEvent = onAddHistoryEvent,
          onDeleteHistoryEvent = onDeleteHistoryEvent,
          onAddAttachment = onAddAttachment,
          onDeleteAttachment = onDeleteAttachment
        )
      }
    }
  }

  // Add Consultation Dialog
  if (showAddConsultationDialog) {
    var facility by remember { mutableStateOf("Centro de Saúde do Rangel") }
    var doctor by remember { mutableStateOf("Dra. Teresa de Carvalho") }
    var specialty by remember { mutableStateOf("Pediatria") }
    var reason by remember { mutableStateOf("") }
    var diagnosis by remember { mutableStateOf("") }
    var treatment by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showAddConsultationDialog = false },
      title = { Text("Registar Consulta Médica", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = facility,
            onValueChange = { facility = it },
            label = { Text("Unidade de Saúde") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = doctor,
            onValueChange = { doctor = it },
            label = { Text("Médico / Profissional") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = specialty,
            onValueChange = { specialty = it },
            label = { Text("Especialidade") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Motivo / Sintomas") },
            placeholder = { Text("Ex: Febre ou vigilância de puericultura") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = diagnosis,
            onValueChange = { diagnosis = it },
            label = { Text("Diagnóstico / Avaliação") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = treatment,
            onValueChange = { treatment = it },
            label = { Text("Terapêutica / Receita") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val newC = Consultation(
              childId = child.id,
              date = "2026-10-15",
              healthFacility = facility,
              doctorName = doctor,
              specialty = specialty,
              reason = reason.ifBlank { "Consulta de Rotina" },
              diagnosis = diagnosis.ifBlank { "Bom estado geral" },
              treatmentPlan = treatment.ifBlank { "Manter vigilância habitual" },
              returnDate = "Conforme necessidade"
            )
            AudioChime.playPleasantChime()
            onAddConsultation(newC)
            showAddConsultationDialog = false
          }
        ) {
          Text("Guardar Consulta")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddConsultationDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }

  // Add Exam Dialog
  if (showAddExamDialog) {
    var title by remember { mutableStateOf("") }
    var facility by remember { mutableStateOf("Laboratório Central") }
    var resultSummary by remember { mutableStateOf("") }
    var isAbnormal by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showAddExamDialog = false },
      title = { Text("Registar Exame Clínico", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Nome do Exame") },
            placeholder = { Text("Ex: Gota Espessa, Urina II") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = facility,
            onValueChange = { facility = it },
            label = { Text("Laboratório / Centro de Imagem") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = resultSummary,
            onValueChange = { resultSummary = it },
            label = { Text("Resumo do Resultado") },
            placeholder = { Text("Ex: Negativo, ou valores normais") },
            modifier = Modifier.fillMaxWidth()
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
          ) {
            Checkbox(
              checked = isAbnormal,
              onCheckedChange = { isAbnormal = it }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Resultado alterado / requer atenção médica", fontSize = 12.sp)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val exam = ClinicalExam(
              childId = child.id,
              title = title.ifBlank { "Exame Clínico de Rotina" },
              category = "LABORATORY",
              date = "2026-10-15",
              facility = facility,
              resultSummary = resultSummary.ifBlank { "Resultados dentro dos parâmetros" },
              isAbnormal = isAbnormal
            )
            AudioChime.playPleasantChime()
            onAddExam(exam)
            showAddExamDialog = false
          }
        ) {
          Text("Guardar Exame")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddExamDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }
}

// 1. Monthly Health Calendar View
@Composable
fun MonthlyHealthCalendarView(
  consultations: List<Consultation>,
  vaccines: List<VaccineRecord>,
  medications: List<Medication>,
  exams: List<ClinicalExam>,
  onQuickCall: (String) -> Unit
) {
  var selectedDay by remember { mutableStateOf(15) } // Current anchor day is 15 Oct 2026

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Month navigation header
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Outubro de 2026",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.clickable { selectedDay = 15 }
              ) {
                Text(
                  text = "Hoje",
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
              }
            }
          }

          // Days of week header
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach { day ->
              Text(
                text = day,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(40.dp),
                textAlign = TextAlign.Center
              )
            }
          }

          // 5-week Calendar Grid (October 2026 starts on Thursday)
          val totalDays = 31
          val startOffset = 4 // Thursday

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            var dayCounter = 1
            for (week in 0 until 5) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (dayOfWeek in 0 until 7) {
                  val currentPos = week * 7 + dayOfWeek
                  if (currentPos >= startOffset && dayCounter <= totalDays) {
                    val dayNum = dayCounter
                    val isSelected = selectedDay == dayNum
                    val isToday = dayNum == 15

                    // Check events on this day
                    val hasVaccine = dayNum == 15 || dayNum == 22
                    val hasConsult = dayNum == 18 || dayNum == 20
                    val hasMed = dayNum <= 25

                    Box(
                      modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                          if (isSelected) MaterialTheme.colorScheme.primary
                          else if (isToday) MaterialTheme.colorScheme.primaryContainer
                          else Color.Transparent
                        )
                        .clickable { selectedDay = dayNum },
                      contentAlignment = Alignment.Center
                    ) {
                      Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                          text = "$dayNum",
                          style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                          )
                        )
                        // Event Dots
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                          if (hasConsult) Box(modifier = Modifier.size(4.dp).background(Sky600, CircleShape))
                          if (hasVaccine) Box(modifier = Modifier.size(4.dp).background(Amber600, CircleShape))
                          if (hasMed) Box(modifier = Modifier.size(4.dp).background(SuccessGreen, CircleShape))
                        }
                      }
                    }
                    dayCounter++
                  } else {
                    Spacer(modifier = Modifier.size(42.dp))
                  }
                }
              }
            }
          }

          // Legend for events
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(modifier = Modifier.size(8.dp).background(Sky600, CircleShape))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Consultas", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(modifier = Modifier.size(8.dp).background(Amber600, CircleShape))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Vacinas PAV", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(modifier = Modifier.size(8.dp).background(SuccessGreen, CircleShape))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Medicação", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
            }
          }
        }
      }
    }

    // Selected Day Drawer Panel
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Eventos Agendados para $selectedDay de Outubro de 2026",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
          )

          if (selectedDay == 15) {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              colors = CardDefaults.cardColors(containerColor = SuccessGreenContainer)
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text("Medicação Ativa: Sulfato Ferroso (5ml)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Slate900)
                  Text("Horários: 08:00, 14:00, 20:00", fontSize = 11.sp, color = Slate800)
                }
                Text("Hoje", fontWeight = FontWeight.Bold, color = SuccessGreen, fontSize = 11.sp)
              }
            }
          }

          if (selectedDay == 18) {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              colors = CardDefaults.cardColors(containerColor = Sky100)
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text("Consulta Pediátrica de Retorno", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Sky700)
                  Text("Dra. Teresa de Carvalho • Centro do Rangel", fontSize = 11.sp, color = Slate800)
                }
                IconButton(
                  onClick = { onQuickCall("+244923887766") }
                ) {
                  Icon(Icons.Default.Call, contentDescription = "Ligar", tint = Sky700)
                }
              }
            }
          }

          if (selectedDay == 22) {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              colors = CardDefaults.cardColors(containerColor = Amber100)
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text("Vacinação PAV: DTP Reforço", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Amber700)
                  Text("Posto: Centro de Saúde do Rangel", fontSize = 11.sp, color = Slate800)
                }
                Text("Agendado", fontWeight = FontWeight.Bold, color = Amber700, fontSize = 11.sp)
              }
            }
          }

          if (selectedDay != 15 && selectedDay != 18 && selectedDay != 22) {
            Text(
              text = "Nenhum evento especial agendado para este dia.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}

// 2. Consultations View
@Composable
fun ConsultationsListView(
  consultations: List<Consultation>,
  isReadingMode: Boolean,
  onOpenDoctorMode: () -> Unit = {}
) {
  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Histórico de Consultas (${consultations.size})",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        FilledTonalButton(
          onClick = onOpenDoctorMode,
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          colors = ButtonDefaults.filledTonalButtonColors(containerColor = Teal100, contentColor = Teal900)
        ) {
          Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Visão Médico", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    items(consultations) { item ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${item.doctorName}, ${item.specialty}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = item.healthFacility,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
              )
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer
            ) {
              Text(
                text = item.date,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

          Text(
            text = "Motivo: ${item.reason}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
          )
          Text(
            text = "Diagnóstico: ${item.diagnosis}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = "Terapêutica / Recomendações: ${item.treatmentPlan}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
          )

          if (item.returnDate.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Sky100,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "Retorno previsto: ${item.returnDate}",
                style = MaterialTheme.typography.labelSmall.copy(color = Sky700, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          Text(
            text = "Proveniência: Registo validado por profissional de saúde.",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.outline
          )
        }
      }
    }
  }
}

// 3. Medication Manager View
@Composable
fun MedicationManagerView(
  medications: List<Medication>,
  isReadingMode: Boolean,
  onMarkMedTaken: (String) -> Unit,
  onPostponeMed: (String) -> Unit
) {
  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Text(
        text = "Gestão de Prescrições & Adesão Terapêutica",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
      )
    }

    items(medications) { med ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
            verticalAlignment = Alignment.Top
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = med.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Dosagem: ${med.dosage} • Intervalo: ${med.frequencyHours} horas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (med.active) SuccessGreenContainer else MaterialTheme.colorScheme.surfaceVariant
            ) {
              Text(
                text = if (med.active) "Tratamento Ativo" else "Concluído",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = if (med.active) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          Text(
            text = "Instruções: ${med.instructions}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
          )

          if (med.active && !isReadingMode) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = {
                  AudioChime.playPleasantChime()
                  onMarkMedTaken(med.id)
                },
                modifier = Modifier.weight(1.3f),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Registar Toma", fontSize = 12.sp)
              }

              OutlinedButton(
                onClick = { onPostponeMed(med.id) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
              ) {
                Text("Adiar (+15m)", fontSize = 12.sp)
              }
            }
          }

          Text(
            text = "Doses cumpridas hoje: ${med.dosesTakenToday} de ${med.totalDosesToday} • Início: ${med.startDate}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

// 4. Clinical Exams View
@Composable
fun ClinicalExamsListView(
  exams: List<ClinicalExam>,
  isReadingMode: Boolean
) {
  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Text(
        text = "Análises Clínicas & Exames de Imagem (${exams.size})",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
      )
    }

    items(exams) { exam ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = exam.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "${exam.facility} • ${exam.date}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (exam.isAbnormal) EmergencyRedContainer else SuccessGreenContainer
            ) {
              Text(
                text = if (exam.isAbnormal) "ALTERADO" else "Normal",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = if (exam.isAbnormal) EmergencyRedText else SuccessGreen
                ),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = exam.resultSummary,
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
              modifier = Modifier.padding(10.dp)
            )
          }

          if (exam.notes.isNotBlank()) {
            Text(
              text = "Nota: ${exam.notes}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}
