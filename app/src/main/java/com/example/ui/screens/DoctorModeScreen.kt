package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.AudioChime
import com.example.data.model.*
import com.example.data.util.PdfReportGenerator
import com.example.ui.components.formatChildAge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorModeScreen(
  child: Child,
  allChildren: List<Child>,
  consultations: List<Consultation>,
  vaccines: List<VaccineRecord>,
  diaryEntries: List<ClinicalDiaryEntry>,
  growthRecords: List<GrowthRecord>,
  exams: List<ClinicalExam>,
  medications: List<Medication> = emptyList(),
  onSelectChild: (String) -> Unit,
  onAddConsultation: (Consultation) -> Unit,
  onAddGrowthRecord: (Double, Double, Double, String) -> Unit = { _, _, _, _ -> },
  onAddMedication: (Medication) -> Unit = {},
  onAddExam: (ClinicalExam) -> Unit = {},
  onUpdateVaccine: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
  onExitDoctorMode: () -> Unit,
  activeRole: UserRole = UserRole.PEDIATRICIAN,
  onSwitchRole: (UserRole) -> Unit = {}
) {
  val context = LocalContext.current
  var selectedTab by remember { mutableStateOf(0) }
  var showAddConsultationDialog by remember { mutableStateOf(false) }
  var showAddMedicationDialog by remember { mutableStateOf(false) }
  var showAddExamDialog by remember { mutableStateOf(false) }
  var showAddGrowthDialog by remember { mutableStateOf(false) }
  var vaccineToAdminister by remember { mutableStateOf<VaccineRecord?>(null) }

  BackHandler {
    onExitDoctorMode()
  }

  val completedVacs = vaccines.count { it.status == "COMPLETED" }
  val totalVacs = vaccines.size
  val coveragePercent = if (totalVacs > 0) (completedVacs * 100) / totalVacs else 0
  val latestGrowth = growthRecords.lastOrNull()
  val activeMeds = medications.count { it.active }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(24.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    Icons.Default.MedicalServices,
                    contentDescription = null,
                    tint = Teal900,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
                Text(
                text = when (activeRole) {
                  UserRole.NURSE -> "Portal do Enfermeiro"
                  UserRole.GUARDIAN -> "Visão Autorizada (Encarregado)"
                  UserRole.ADMIN -> "Portal Operacional (Admin)"
                  else -> "Portal do Médico Pediatra"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
              )
            }
            Text(
              text = when (activeRole) {
                UserRole.NURSE -> "Vacinação PAV e registo antropométrico (Room DB)"
                UserRole.GUARDIAN -> "Consulta autorizada de histórico clínico sem alteração médica"
                UserRole.ADMIN -> "Supervisão de registos e conformidade clínica"
                else -> "Visualização e registo clínico profissional (Room DB)"
              },
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
              color = Color.White.copy(alpha = 0.85f)
            )
          }
        },
        actions = {
          IconButton(
            onClick = {
              AudioChime.playNotification(context)
              PdfReportGenerator.generateAndSharePdf(
                context = context,
                child = child,
                vaccines = vaccines,
                diaryEntries = diaryEntries,
                growthRecords = growthRecords
              )
            }
          ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = "Gerar Relatório PDF", tint = Color.White)
          }

          FilledTonalButton(
            onClick = onExitDoctorMode,
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = Color.White.copy(alpha = 0.2f),
              contentColor = Color.White
            ),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.padding(end = 8.dp)
          ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Sair", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = if (activeRole == UserRole.NURSE) Emerald800 else Blue800,
          titleContentColor = Color.White
        )
      )
    },
    floatingActionButton = {
      if (activeRole.canAddConsultation) {
        ExtendedFloatingActionButton(
          onClick = { showAddConsultationDialog = true },
          containerColor = Blue700,
          contentColor = Color.White,
          icon = { Icon(Icons.Default.AddCircle, contentDescription = null) },
          text = { Text("Nova Consulta Médica", fontWeight = FontWeight.Bold) },
          modifier = Modifier.testTag("doctor_add_consultation_fab")
        )
      } else if (activeRole == UserRole.NURSE) {
        ExtendedFloatingActionButton(
          onClick = { showAddGrowthDialog = true },
          containerColor = Emerald700,
          contentColor = Color.White,
          icon = { Icon(Icons.Default.MonitorWeight, contentDescription = null) },
          text = { Text("Registar Crescimento", fontWeight = FontWeight.Bold) },
          modifier = Modifier.testTag("nurse_add_growth_fab")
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
      contentPadding = PaddingValues(top = 14.dp, bottom = 80.dp)
    ) {
      // 0. Clinical Responsibility & Authorship Banner
      item {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Blue50,
          border = BorderStroke(1.dp, Blue100),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("portal_clinical_notice")
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Blue700, modifier = Modifier.size(18.dp))
            Text(
              text = "Aviso Clínico: Registo com autoria, data e hora preservadas. Não gera diagnósticos ou prescrições automáticas.",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = Blue900
            )
          }
        }
      }
      // 1. Doctor Identification & Active Patient Header
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, Teal700.copy(alpha = 0.35f)),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Compact Role Switcher strip
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Perfil Profissional / Autorizado:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(UserRole.PEDIATRICIAN, UserRole.NURSE, UserRole.GUARDIAN).forEach { roleOption ->
                  val isRoleSelected = activeRole == roleOption
                  FilterChip(
                    selected = isRoleSelected,
                    onClick = { onSwitchRole(roleOption) },
                    label = {
                      Text(
                        text = roleOption.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = if (isRoleSelected) FontWeight.Bold else FontWeight.Normal
                      )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = if (roleOption == UserRole.NURSE) Emerald700 else Blue700,
                      selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("portal_role_chip_${roleOption.name}")
                  )
                }
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Patient selector row
            if (allChildren.size > 1) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Paciente em Atendimento:",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  allChildren.forEach { c ->
                    val isSelected = c.id == child.id
                    FilterChip(
                      selected = isSelected,
                      onClick = { onSelectChild(c.id) },
                      label = { Text(c.fullName.split(" ").first(), fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                      colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Teal700,
                        selectedLabelColor = Color.White
                      )
                    )
                  }
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            }

            // Child Profile Information
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = child.fullName,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "Idade: ${formatChildAge(child.birthDate)}  |  Nascimento: ${child.birthDate}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = "Filiação: ${child.emergencyContactName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = "Unidade de Saúde: ${child.healthCenter}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Teal800
                )
              }

              // Blood Type & Gender Badges
              Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = EmergencyRedContainer
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(Icons.Default.Bloodtype, contentDescription = null, tint = EmergencyRedText, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = child.bloodType,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = EmergencyRedText)
                    )
                  }
                }

                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (child.gender == "M") Sky100 else Color(0xFFFCE7F3)
                ) {
                  Text(
                    text = if (child.gender == "M") "Masculino" else "Feminino",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Medium,
                      color = if (child.gender == "M") Sky700 else Color(0xFFBE185D)
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                  )
                }
              }
            }

            // Allergies & Warnings Banner
            if (child.allergies.isNotBlank() && child.allergies != "Nenhuma conhecida") {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = EmergencyRedContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.Warning, contentDescription = null, tint = EmergencyRedText, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Alergias / Cuidados: ${child.allergies}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = EmergencyRedText)
                  )
                }
              }
            }
          }
        }
      }

      // 2. Clinical Vitals & Summary Indicators Row
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          // Consultas
          Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Consultas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("${consultations.size}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Teal800)
              Text(
                text = if (consultations.isNotEmpty()) "Última: ${consultations.first().date}" else "Sem visitas",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          // Vacinas
          Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Vacinas PAV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("$coveragePercent%", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (coveragePercent >= 80) SuccessGreen else Amber700)
              Text("$completedVacs de $totalVacs doses", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }

          // Último Peso
          Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Último Peso", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = if (latestGrowth != null) "${latestGrowth.weightKg} kg" else "--",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Teal800
              )
              Text(
                text = if (latestGrowth != null) "${latestGrowth.heightCm} cm" else "Sem medição",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          // Diário Pais
          Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Diário Pais", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("${diaryEntries.size} registos", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Slate900)
              val maxTemp = diaryEntries.maxOfOrNull { it.temperature } ?: 0.0
              Text(
                text = if (maxTemp > 0) "Máx: $maxTemp ºC" else "Sem febre",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (maxTemp >= 38.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      // 3. Sub-tabs Navigation Row for Doctor (All Data Categories)
      item {
        val doctorTabs = listOf(
          "Consultas (${consultations.size})",
          "Vacinas PAV ($completedVacs/$totalVacs)",
          "Diário Sintomas (${diaryEntries.size})",
          "Prescrições ($activeMeds)",
          "Exames (${exams.size})",
          "Antropometria (${growthRecords.size})",
          "Ficha Completa"
        )

        ScrollableTabRow(
          selectedTabIndex = selectedTab,
          containerColor = MaterialTheme.colorScheme.surface,
          contentColor = Teal700,
          edgePadding = 0.dp,
          modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
          doctorTabs.forEachIndexed { index, title ->
            Tab(
              selected = selectedTab == index,
              onClick = { selectedTab = index },
              text = {
                Text(
                  text = title,
                  fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                  fontSize = 12.sp
                )
              }
            )
          }
        }
      }

      // 4. Tab Contents
      when (selectedTab) {
        0 -> {
          // --- TAB 0: HISTÓRICO DE CONSULTAS & BOTÃO ADICIONAR ---
          if (activeRole.canAddConsultation) {
            item {
              Button(
                onClick = { showAddConsultationDialog = true },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("add_consultation_button_in_doctor_view"),
                colors = ButtonDefaults.buttonColors(containerColor = Blue700),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Adicionar Registo de Consulta do Paciente", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (consultations.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Default.EventNote, contentDescription = null, tint = Teal700, modifier = Modifier.size(40.dp))
                  Text("Nenhuma consulta registada ainda para ${child.fullName}", fontWeight = FontWeight.Bold)
                  Text("Clique no botão acima para registar a primeira consulta médica.", style = MaterialTheme.typography.bodySmall, color = Slate600)
                }
              }
            }
          } else {
            items(consultations) { consultation ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = consultation.reason.ifBlank { "Consulta Pediátrica" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                      )
                      Text(
                        text = "${consultation.date}  •  ${consultation.healthFacility}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }

                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = Teal100
                    ) {
                      Text(
                        text = consultation.specialty,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Teal900),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                      )
                    }
                  }

                  HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                  Text(
                    text = "Médico(a): ${consultation.doctorName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Teal800
                  )

                  if (consultation.diagnosis.isNotBlank()) {
                    Text(
                      text = "Diagnóstico: ${consultation.diagnosis}",
                      style = MaterialTheme.typography.bodySmall,
                      color = Slate900
                    )
                  }

                  if (consultation.treatmentPlan.isNotBlank()) {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                      modifier = Modifier.fillMaxWidth()
                    ) {
                      Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                          text = "Conduta e Prescrição Médica:",
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                          text = consultation.treatmentPlan,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface
                        )
                      }
                    }
                  }

                  if (consultation.notes.isNotBlank()) {
                    Text(
                      text = "Observações / Sinais Vitais:\n${consultation.notes}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }

                  if (consultation.returnDate.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Default.Event, contentDescription = null, tint = Sky600, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = "Data de Retorno: ${consultation.returnDate}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = Sky700
                      )
                    }
                  }

                  Text(
                    text = "✓ Registo Clínico persistido na base de dados Room Local",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = SuccessGreen)
                  )
                }
              }
            }
          }
        }

        1 -> {
          // --- TAB 1: VISÃO CLÍNICA DO CALENDÁRIO VACINAL (PAV) ---
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "PAV Angola: $completedVacs de $totalVacs doses administradas ($coveragePercent%)",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = Teal900
                )
              }
            }
          }

          items(vaccines) { vac ->
            val isCompleted = vac.status == "COMPLETED"
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, if (isCompleted) Color(0xFF16A34A).copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(vac.vaccineName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                  Text("${vac.doseLabel} • Idade: ${vac.targetAgeMonths} meses", style = MaterialTheme.typography.bodySmall, color = Slate600)
                  if (isCompleted) {
                    val fabSuffix = if (vac.manufacturer.isNotBlank()) " • Fab: ${vac.manufacturer}" else ""
                    Text("Admin: ${vac.administeredDate} • Lote: ${vac.batchNumber.ifBlank { "N/A" }}$fabSuffix", style = MaterialTheme.typography.labelSmall, color = Color(0xFF15803D))
                  } else {
                    Text("Previsão: ${vac.scheduledDate.ifBlank { "A agendar" }}", style = MaterialTheme.typography.labelSmall, color = Sky700)
                  }
                }

                if (isCompleted) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFDCFCE7)
                  ) {
                    Text(
                      text = "Administrada",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF15803D)
                      ),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                } else if (activeRole.canAdministerVaccine) {
                  Button(
                    onClick = { vaccineToAdminister = vac },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                  ) {
                    Text("Validar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                } else {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Amber100
                  ) {
                    Text(
                      text = "Prevista",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = Amber700
                      ),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
              }
            }
          }
        }

        2 -> {
          // --- TAB 2: DIÁRIO DE SINTOMAS & REAÇÕES REGISTADAS PELOS PAIS ---
          if (diaryEntries.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(36.dp))
                  Spacer(modifier = Modifier.height(8.dp))
                  Text("Nenhum sintoma ou reação adversa reportada pelos pais.", fontWeight = FontWeight.Bold)
                }
              }
            }
          } else {
            items(diaryEntries) { entry ->
              DiaryEntryCard(
                entry = entry,
                isReadingMode = true,
                onDelete = {}
              )
            }
          }
        }

        3 -> {
          // --- TAB 3: PRESCRIÇÕES & MEDICAMENTOS ---
          if (activeRole.canAddConsultation) {
            item {
              Button(
                onClick = { showAddMedicationDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Blue700),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Prescrever Novo Medicamento", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (medications.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Icon(Icons.Default.Medication, contentDescription = null, tint = Teal700, modifier = Modifier.size(36.dp))
                  Spacer(modifier = Modifier.height(8.dp))
                  Text("Sem medicações prescritas no momento.", fontWeight = FontWeight.Bold)
                }
              }
            }
          } else {
            items(medications) { med ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(med.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (med.active) Teal100 else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                      Text(
                        text = if (med.active) "Ativo" else "Concluído",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Bold,
                          color = if (med.active) Teal900 else Slate600
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                      )
                    }
                  }

                  Text("Dosagem: ${med.dosage} • Frequência: de ${med.frequencyHours}/${med.frequencyHours} horas", style = MaterialTheme.typography.bodySmall)
                  if (med.instructions.isNotBlank()) {
                    Text("Instruções: ${med.instructions}", style = MaterialTheme.typography.bodySmall, color = Slate600)
                  }
                  Text("Duração: ${med.durationDays} dias (Início: ${med.startDate.ifBlank { "Hoje" }})", style = MaterialTheme.typography.labelSmall, color = Slate500)
                }
              }
            }
          }
        }

        4 -> {
          // --- TAB 4: EXAMES COMPLEMENTARES ---
          if (activeRole.canAddConsultation) {
            item {
              Button(
                onClick = { showAddExamDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Blue700),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Registar Exame Laboratorial / Imagiologia", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (exams.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Icon(Icons.Default.Biotech, contentDescription = null, tint = Teal700, modifier = Modifier.size(36.dp))
                  Spacer(modifier = Modifier.height(8.dp))
                  Text("Sem exames complementares registados.", fontWeight = FontWeight.Bold)
                }
              }
            }
          } else {
            items(exams) { exam ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (exam.isAbnormal) EmergencyRed.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(exam.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (exam.isAbnormal) EmergencyRedContainer else SuccessGreenContainer
                    ) {
                      Text(
                        text = if (exam.isAbnormal) "Alterado" else "Normal",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Bold,
                          color = if (exam.isAbnormal) EmergencyRedText else SuccessGreen
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                      )
                    }
                  }

                  Text("Local: ${exam.facility} • Data: ${exam.date}", style = MaterialTheme.typography.bodySmall, color = Slate600)
                  Text("Resultado: ${exam.resultSummary}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                }
              }
            }
          }
        }

        5 -> {
          // --- TAB 5: ANTROPOMETRIA & CRESCIMENTO ---
          if (activeRole.canAddGrowth) {
            item {
              Button(
                onClick = { showAddGrowthDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = if (activeRole == UserRole.NURSE) Emerald700 else Blue700),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Registar Nova Medição Antropométrica", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (growthRecords.isEmpty()) {
            item {
              Text("Sem registos antropométricos para esta criança.")
            }
          } else {
            items(growthRecords) { record ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column {
                    Text("Aos ${record.ageMonths} meses (${record.date})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text("Peso: ${record.weightKg} kg  •  Altura: ${record.heightCm} cm", style = MaterialTheme.typography.bodySmall)
                    Text("Perímetro Cefálico: ${record.headCircumferenceCm} cm", style = MaterialTheme.typography.bodySmall, color = Slate600)
                    if (record.notes.isNotBlank()) {
                      Text("Nota: ${record.notes}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = Slate500)
                    }
                  }

                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when (record.nutritionalStatus) {
                      "EUTROPHIC" -> SuccessGreenContainer
                      "UNDERWEIGHT" -> Amber100
                      else -> EmergencyRedContainer
                    }
                  ) {
                    Text(
                      text = record.nutritionalStatus,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
              }
            }
          }
        }

        6 -> {
          // --- TAB 6: FICHA CLÍNICA COMPLETA ---
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, Teal700.copy(alpha = 0.3f))
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ficha Clínica Completa do Paciente", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Teal900)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Text("• Nome Completo: ${child.fullName}")
                Text("• Data de Nascimento: ${child.birthDate} (${formatChildAge(child.birthDate)})")
                Text("• Género: ${if (child.gender == "M") "Masculino" else "Feminino"}")
                Text("• Grupo Sanguíneo: ${child.bloodType}")
                Text("• Alergias Registadas: ${child.allergies}")
                Text("• Condições Crónicas: ${child.chronicConditions.ifBlank { "Nenhuma" }}")
                Text("• Centro de Saúde de Referência: ${child.healthCenter}")
                Text("• Contacto de Emergência: ${child.emergencyContactName} (${child.emergencyContactPhone})")
                Text("• Contacto Secundário: ${child.secondaryContactName} (${child.secondaryContactPhone})")

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                  onClick = {
                    PdfReportGenerator.generateAndSharePdf(
                      context = context,
                      child = child,
                      vaccines = vaccines,
                      diaryEntries = diaryEntries,
                      growthRecords = growthRecords
                    )
                  },
                  modifier = Modifier.fillMaxWidth(),
                  colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                  shape = RoundedCornerShape(10.dp)
                ) {
                  Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Exportar Histórico Completo em PDF")
                }
              }
            }
          }
        }
      }
    }
  }

  // Doctor: Add Patient Consultation Dialog
  if (showAddConsultationDialog) {
    DoctorAddConsultationDialog(
      child = child,
      onDismiss = { showAddConsultationDialog = false },
      onSave = { newConsultation, weight, height, head, newMed, newExam ->
        onAddConsultation(newConsultation)
        if (weight > 0 && height > 0) {
          onAddGrowthRecord(weight, height, head, "Medição em consulta: ${newConsultation.doctorName}")
        }
        if (newMed != null) {
          onAddMedication(newMed)
        }
        if (newExam != null) {
          onAddExam(newExam)
        }
        showAddConsultationDialog = false
        AudioChime.playSuccess(context)
        Toast.makeText(context, "Registo de consulta gravado na base de dados Room!", Toast.LENGTH_SHORT).show()
      }
    )
  }

  // Doctor: Add Medication Dialog
  if (showAddMedicationDialog) {
    var medName by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("5 ml (250 mg)") }
    var freq by remember { mutableStateOf("8") }
    var duration by remember { mutableStateOf("7") }
    var instructions by remember { mutableStateOf("Tomar após as refeições") }

    AlertDialog(
      onDismissRequest = { showAddMedicationDialog = false },
      title = { Text("Prescrever Medicamento", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = medName,
            onValueChange = { medName = it },
            label = { Text("Nome do Medicamento") },
            placeholder = { Text("Ex: Paracetamol Infantil, Amoxicilina") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = dosage,
            onValueChange = { dosage = it },
            label = { Text("Dosagem") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = freq,
              onValueChange = { freq = it },
              label = { Text("Horas (ex: 8)") },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = duration,
              onValueChange = { duration = it },
              label = { Text("Dias de uso") },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
          }
          OutlinedTextField(
            value = instructions,
            onValueChange = { instructions = it },
            label = { Text("Instruções") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (medName.isNotBlank()) {
              val med = Medication(
                id = UUID.randomUUID().toString(),
                childId = child.id,
                name = medName,
                dosage = dosage,
                frequencyHours = freq.toIntOrNull() ?: 8,
                durationDays = duration.toIntOrNull() ?: 7,
                instructions = instructions,
                active = true,
                startDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
              )
              onAddMedication(med)
              showAddMedicationDialog = false
              AudioChime.playSuccess(context)
              Toast.makeText(context, "Medicamento prescrito!", Toast.LENGTH_SHORT).show()
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Teal700)
        ) {
          Text("Prescrever")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddMedicationDialog = false }) { Text("Cancelar") }
      }
    )
  }

  // Doctor: Add Exam Dialog
  if (showAddExamDialog) {
    var examTitle by remember { mutableStateOf("Gota Espessa / Teste Rápido de Malária") }
    var examFacility by remember { mutableStateOf("Laboratório Central") }
    var resultSummary by remember { mutableStateOf("Negativo para Plasmodium falciparum") }
    var isAbnormal by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showAddExamDialog = false },
      title = { Text("Registar Exame Clínico", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = examTitle,
            onValueChange = { examTitle = it },
            label = { Text("Nome do Exame") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = examFacility,
            onValueChange = { examFacility = it },
            label = { Text("Laboratório / Unidade") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = resultSummary,
            onValueChange = { resultSummary = it },
            label = { Text("Resultado / Laudo") },
            modifier = Modifier.fillMaxWidth()
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = isAbnormal, onCheckedChange = { isAbnormal = it })
            Spacer(modifier = Modifier.width(6.dp))
            Text("Resultado alterado", fontSize = 12.sp)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val exam = ClinicalExam(
              id = UUID.randomUUID().toString(),
              childId = child.id,
              title = examTitle,
              category = "LABORATORY",
              date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
              facility = examFacility,
              resultSummary = resultSummary,
              isAbnormal = isAbnormal
            )
            onAddExam(exam)
            showAddExamDialog = false
            AudioChime.playSuccess(context)
            Toast.makeText(context, "Exame gravado na base de dados Room!", Toast.LENGTH_SHORT).show()
          },
          colors = ButtonDefaults.buttonColors(containerColor = Teal700)
        ) {
          Text("Gravar Exame")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddExamDialog = false }) { Text("Cancelar") }
      }
    )
  }

  // Doctor: Add Growth Record Dialog
  if (showAddGrowthDialog) {
    var weightVal by remember { mutableStateOf("9.4") }
    var heightVal by remember { mutableStateOf("74.0") }
    var headVal by remember { mutableStateOf("45.0") }
    var notesVal by remember { mutableStateOf("Consulta de rotina pediátrica") }

    AlertDialog(
      onDismissRequest = { showAddGrowthDialog = false },
      title = { Text("Registar Medição Antropométrica", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = weightVal,
            onValueChange = { weightVal = it },
            label = { Text("Peso (kg)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = heightVal,
            onValueChange = { heightVal = it },
            label = { Text("Altura (cm)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = headVal,
            onValueChange = { headVal = it },
            label = { Text("Perímetro Cefálico (cm)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = notesVal,
            onValueChange = { notesVal = it },
            label = { Text("Observações") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val w = weightVal.replace(",", ".").toDoubleOrNull() ?: 0.0
            val h = heightVal.replace(",", ".").toDoubleOrNull() ?: 0.0
            val hd = headVal.replace(",", ".").toDoubleOrNull() ?: 0.0
            if (w > 0 && h > 0) {
              onAddGrowthRecord(w, h, hd, notesVal)
              showAddGrowthDialog = false
              AudioChime.playSuccess(context)
              Toast.makeText(context, "Medição gravada na base de dados Room!", Toast.LENGTH_SHORT).show()
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Teal700)
        ) {
          Text("Gravar Medição")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddGrowthDialog = false }) { Text("Cancelar") }
      }
    )
  }

  // Doctor: Administer Vaccine Dialog
  vaccineToAdminister?.let { vac ->
    var batchNum by remember { mutableStateOf("LOTE-2026-A1") }
    var postName by remember { mutableStateOf(child.healthCenter) }
    var vaccName by remember { mutableStateOf("Enf. Graça Silva") }
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    AlertDialog(
      onDismissRequest = { vaccineToAdminister = null },
      title = { Text("Validar Administração de Vacina", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(vac.vaccineName, fontWeight = FontWeight.Bold, color = Teal900)
          Text("${vac.doseLabel} • Paciente: ${child.fullName}")
          OutlinedTextField(
            value = batchNum,
            onValueChange = { batchNum = it },
            label = { Text("Número do Lote") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = postName,
            onValueChange = { postName = it },
            label = { Text("Posto de Vacinação") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = vaccName,
            onValueChange = { vaccName = it },
            label = { Text("Profissional Vacinador") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateVaccine(vac.id, "COMPLETED", batchNum, postName, vaccName, today)
            vaccineToAdminister = null
            AudioChime.playSuccess(context)
            Toast.makeText(context, "Vacina registada no PAV (Room DB)!", Toast.LENGTH_SHORT).show()
          },
          colors = ButtonDefaults.buttonColors(containerColor = Teal700)
        ) {
          Text("Confirmar Administração")
        }
      },
      dismissButton = {
        TextButton(onClick = { vaccineToAdminister = null }) { Text("Cancelar") }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorAddConsultationDialog(
  child: Child,
  onDismiss: () -> Unit,
  onSave: (Consultation, weight: Double, height: Double, head: Double, newMed: Medication?, newExam: ClinicalExam?) -> Unit
) {
  val defaultDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

  var doctorName by remember { mutableStateOf("Dra. Teresa de Carvalho") }
  var specialty by remember { mutableStateOf("Pediatria Geral") }
  var facility by remember { mutableStateOf("Centro de Saúde do Rangel") }
  var dateStr by remember { mutableStateOf(defaultDate) }
  var reason by remember { mutableStateOf("Consulta de Puericultura / Rotina") }
  var diagnosis by remember { mutableStateOf("Criança com bom desenvolvimento e peso adequado") }
  var treatmentPlan by remember { mutableStateOf("Manter aleitamento, suplementação vitamínica e vacinas em dia") }
  var returnDateStr by remember { mutableStateOf("2026-11-15") }
  var notes by remember { mutableStateOf("Orientada a mãe sobre sinais de alarme e higiene alimentar.") }

  // Vital Signs measured by physician
  var weightStr by remember { mutableStateOf("9.4") }
  var heightStr by remember { mutableStateOf("74.0") }
  var headStr by remember { mutableStateOf("45.0") }
  var tempStr by remember { mutableStateOf("36.8") }
  var bpStr by remember { mutableStateOf("90/60") }
  var hrStr by remember { mutableStateOf("110") }

  // Optional direct prescription
  var prescribeMed by remember { mutableStateOf(false) }
  var medName by remember { mutableStateOf("Paracetamol Infantil (Xarope)") }
  var medDose by remember { mutableStateOf("10 gotas de 8/8h em caso de febre") }

  // Optional direct exam request
  var requestExam by remember { mutableStateOf(false) }
  var examName by remember { mutableStateOf("Gota Espessa / Teste Rápido de Malária") }

  val reasonPresets = listOf("Puericultura / Rotina", "Febre e Tosse", "Reação Pós-Vacinal", "Diarreia e Vómitos", "Controlo de Peso")
  val diagnosisPresets = listOf("Desenvolvimento adequado para a idade", "Infeção Respiratória Aguda (IRA)", "Gastroenterite Aguda Ligeira", "Reação Vacinal Comum")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.MedicalServices, contentDescription = null, tint = Teal700)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Adicionar Registo de Consulta do Paciente", fontWeight = FontWeight.Bold, fontSize = 16.sp)
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Teal100,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Paciente: ${child.fullName} • Nasc: ${child.birthDate} • Sangue: ${child.bloodType}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = Teal900),
            modifier = Modifier.padding(8.dp)
          )
        }

        // Doctor & Specialty
        OutlinedTextField(
          value = doctorName,
          onValueChange = { doctorName = it },
          label = { Text("Médico Pediatra") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = specialty,
            onValueChange = { specialty = it },
            label = { Text("Especialidade") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = dateStr,
            onValueChange = { dateStr = it },
            label = { Text("Data da Consulta") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        OutlinedTextField(
          value = facility,
          onValueChange = { facility = it },
          label = { Text("Unidade de Saúde / Hospital") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        // Reason & Motive
        Text("Motivo da Consulta:", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          reasonPresets.take(3).forEach { r ->
            FilterChip(
              selected = reason == r,
              onClick = { reason = r },
              label = { Text(r, fontSize = 10.sp) }
            )
          }
        }
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Descrição do Motivo / Queixa Principal") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        // Vital Signs
        Text(
          text = "Sinais Vitais Medidos na Consulta:",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = Teal800)
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OutlinedTextField(
            value = weightStr,
            onValueChange = { weightStr = it },
            label = { Text("Peso (kg)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = heightStr,
            onValueChange = { heightStr = it },
            label = { Text("Altura (cm)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = tempStr,
            onValueChange = { tempStr = it },
            label = { Text("Temp (ºC)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OutlinedTextField(
            value = headStr,
            onValueChange = { headStr = it },
            label = { Text("Perímetro Cefálico (cm)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = bpStr,
            onValueChange = { bpStr = it },
            label = { Text("TA (mmHg)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = hrStr,
            onValueChange = { hrStr = it },
            label = { Text("FC (bpm)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        // Diagnosis
        Text("Diagnóstico Clínico / Avaliação:", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          diagnosisPresets.take(2).forEach { d ->
            FilterChip(
              selected = diagnosis == d,
              onClick = { diagnosis = d },
              label = { Text(d.take(20) + "...", fontSize = 10.sp) }
            )
          }
        }
        OutlinedTextField(
          value = diagnosis,
          onValueChange = { diagnosis = it },
          label = { Text("Diagnóstico Clínico") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 2
        )

        // Conduct & Prescription
        OutlinedTextField(
          value = treatmentPlan,
          onValueChange = { treatmentPlan = it },
          label = { Text("Conduta Médica & Plano Terapêutico") },
          placeholder = { Text("Medicamentos, dosagens, hidratação e cuidados") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 2
        )

        // Integrated Medication Checkbox
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = prescribeMed, onCheckedChange = { prescribeMed = it })
              Spacer(modifier = Modifier.width(6.dp))
              Text("Prescrever medicamento direto para a ficha do paciente", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            if (prescribeMed) {
              OutlinedTextField(
                value = medName,
                onValueChange = { medName = it },
                label = { Text("Nome do Fármaco") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
              )
              Spacer(modifier = Modifier.height(4.dp))
              OutlinedTextField(
                value = medDose,
                onValueChange = { medDose = it },
                label = { Text("Posologia e Instruções") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
        }

        // Integrated Exam Checkbox
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = requestExam, onCheckedChange = { requestExam = it })
              Spacer(modifier = Modifier.width(6.dp))
              Text("Solicitar exame laboratorial complementar", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            if (requestExam) {
              OutlinedTextField(
                value = examName,
                onValueChange = { examName = it },
                label = { Text("Exame Solicitado") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
        }

        // Return Date
        OutlinedTextField(
          value = returnDateStr,
          onValueChange = { returnDateStr = it },
          label = { Text("Data de Retorno / Reavaliação (Opcional)") },
          placeholder = { Text("Ex: 2026-11-20") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        // Notes & Guidance for Parents
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Orientações e Recomendações aos Pais") },
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val weightVal = weightStr.replace(",", ".").toDoubleOrNull() ?: 0.0
          val heightVal = heightStr.replace(",", ".").toDoubleOrNull() ?: 0.0
          val headVal = headStr.replace(",", ".").toDoubleOrNull() ?: 0.0
          val tempVal = tempStr.replace(",", ".").toDoubleOrNull() ?: 0.0

          val vitalsSummary = "Peso: $weightVal kg • Altura: $heightVal cm • PC: $headVal cm • Temp: $tempVal ºC • TA: $bpStr • FC: $hrStr bpm"
          val finalNotes = if (notes.isNotBlank()) "$notes\n$vitalsSummary" else vitalsSummary

          val consultation = Consultation(
            id = UUID.randomUUID().toString(),
            childId = child.id,
            date = dateStr.ifBlank { defaultDate },
            healthFacility = facility,
            doctorName = doctorName,
            specialty = specialty,
            reason = reason,
            diagnosis = diagnosis,
            treatmentPlan = treatmentPlan,
            returnDate = returnDateStr,
            notes = finalNotes
          )

          val newMed = if (prescribeMed && medName.isNotBlank()) {
            Medication(
              id = UUID.randomUUID().toString(),
              childId = child.id,
              name = medName,
              dosage = medDose,
              frequencyHours = 8,
              startDate = dateStr.ifBlank { defaultDate },
              durationDays = 7,
              instructions = "Prescrito em consulta por $doctorName ($specialty)",
              active = true
            )
          } else null

          val newExam = if (requestExam && examName.isNotBlank()) {
            ClinicalExam(
              id = UUID.randomUUID().toString(),
              childId = child.id,
              title = examName,
              category = "LABORATORY",
              date = dateStr.ifBlank { defaultDate },
              facility = facility,
              resultSummary = "Solicitado por $doctorName em consulta. Aguardando realização.",
              isAbnormal = false
            )
          } else null

          onSave(consultation, weightVal, heightVal, headVal, newMed, newExam)
        },
        colors = ButtonDefaults.buttonColors(containerColor = Teal700)
      ) {
        Text("Gravar Consulta na Caderneta (Room)")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    }
  )
}
