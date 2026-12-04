package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.AudioChime
import com.example.data.model.Child
import com.example.data.model.ClinicalDiaryEntry
import com.example.data.model.GrowthRecord
import com.example.data.model.VaccineRecord
import com.example.data.util.PdfReportGenerator
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalDiaryView(
  child: Child,
  vaccines: List<VaccineRecord>,
  diaryEntries: List<ClinicalDiaryEntry>,
  growthRecords: List<GrowthRecord> = emptyList(),
  isReadingMode: Boolean,
  onAddDiaryEntry: (
    vaccineId: String,
    vaccineName: String,
    date: String,
    time: String,
    temperature: Double,
    symptoms: List<String>,
    severity: String,
    actionTaken: String,
    notes: String
  ) -> Unit,
  onDeleteDiaryEntry: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var showAddDialog by remember { mutableStateOf(false) }
  var entryToDelete by remember { mutableStateOf<ClinicalDiaryEntry?>(null) }
  var selectedVaccineFilter by remember { mutableStateOf("ALL") }

  val filteredEntries = remember(diaryEntries, selectedVaccineFilter) {
    if (selectedVaccineFilter == "ALL") {
      diaryEntries
    } else {
      diaryEntries.filter { it.vaccineName == selectedVaccineFilter }
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // 1. Banner Card: Clinical Diary & PDF Export Actions
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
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
              shape = CircleShape,
              color = Teal700,
              modifier = Modifier.size(36.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.MenuBook,
                  contentDescription = "Diário Clínico",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Diário Clínico Pós-Vacinação",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Registo de reações, febre e sintomas (Room DB Local)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Teal100
          ) {
            Text(
              text = "${diaryEntries.size} registos",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Teal900),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }

        Text(
          text = "Registe febres, dor ou reações após as vacinas de ${child.fullName}. Todos os dados são guardados localmente com segurança no dispositivo e podem ser exportados em PDF para partilhar com o Pediatra.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Action Buttons: Nova Reação + Exportar PDF
        if (!isReadingMode) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Button(
              onClick = { showAddDialog = true },
              modifier = Modifier
                .weight(1f)
                .testTag("add_diary_entry_button"),
              colors = ButtonDefaults.buttonColors(containerColor = Teal700),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Registar Sintoma", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            OutlinedButton(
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
              modifier = Modifier
                .weight(1f)
                .testTag("export_pdf_button"),
              colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Teal800
              ),
              border = BorderStroke(1.5.dp, Teal700),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFFDC2626))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Exportar PDF", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
        }
      }
    }

    // 2. Entries List Header & Filter
    if (diaryEntries.isNotEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Histórico de Registos do Diário",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )

        Text(
          text = "Persistido em SQLite (Room)",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary
        )
      }
    }

    // 3. Render Diary Entries Cards
    if (filteredEntries.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            Icons.Default.AssignmentLate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            modifier = Modifier.size(36.dp)
          )
          Text(
            text = "Nenhum registo no diário ainda",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Quando a criança tomar uma vacina, clique em 'Registar Sintoma' para anotar febres, reações no local ou indisposição.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
          )
        }
      }
    } else {
      filteredEntries.forEach { entry ->
        DiaryEntryCard(
          entry = entry,
          isReadingMode = isReadingMode,
          onDelete = { entryToDelete = entry }
        )
      }
    }
  }

  // Add Diary Entry Dialog
  if (showAddDialog) {
    AddDiaryEntryDialog(
      child = child,
      vaccines = vaccines,
      onDismiss = { showAddDialog = false },
      onSave = { vacId, vacName, date, time, temp, symptoms, severity, action, notes ->
        onAddDiaryEntry(vacId, vacName, date, time, temp, symptoms, severity, action, notes)
        showAddDialog = false
        AudioChime.playSuccess(context)
        Toast.makeText(context, "Sintoma registado com sucesso na base Room!", Toast.LENGTH_SHORT).show()
      }
    )
  }

  // Delete Confirmation Dialog
  if (entryToDelete != null) {
    val toDelete = entryToDelete!!
    AlertDialog(
      onDismissRequest = { entryToDelete = null },
      title = { Text("Eliminar Registo do Diário?") },
      text = { Text("Tem a certeza de que deseja apagar o registo de sintomas de ${toDelete.date} associado a '${toDelete.vaccineName}'?") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteDiaryEntry(toDelete.id)
            entryToDelete = null
            Toast.makeText(context, "Registo eliminado", Toast.LENGTH_SHORT).show()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Eliminar")
        }
      },
      dismissButton = {
        TextButton(onClick = { entryToDelete = null }) {
          Text("Cancelar")
        }
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryEntryCard(
  entry: ClinicalDiaryEntry,
  isReadingMode: Boolean,
  onDelete: () -> Unit
) {
  val isHighFever = entry.temperature >= 38.5
  val isMildFever = entry.temperature in 37.5..38.4

  val severityColor = when (entry.severity) {
    "GRAVE" -> MaterialTheme.colorScheme.error
    "MODERADA" -> Amber700
    else -> Color(0xFF15803D)
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(
      1.dp,
      if (isHighFever) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
      else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // Top row: Vaccine name + Date/Time + Severity tag
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = entry.vaccineName.ifBlank { "Reação Pós-Vacinal Geral" },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Data: ${entry.date} às ${entry.time}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = severityColor.copy(alpha = 0.12f)
        ) {
          Text(
            text = when (entry.severity) {
              "GRAVE" -> "Requer Atenção"
              "MODERADA" -> "Moderada"
              else -> "Leve"
            },
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              color = severityColor
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

      // Temperature row (if recorded)
      if (entry.temperature > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            Icons.Default.Thermostat,
            contentDescription = "Temperatura",
            tint = if (isHighFever) MaterialTheme.colorScheme.error else if (isMildFever) Amber700 else Color(0xFF15803D),
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = "Temperatura: ${entry.temperature} ºC",
            style = MaterialTheme.typography.bodyMedium.copy(
              fontWeight = FontWeight.Bold,
              color = if (isHighFever) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
          )
          if (isHighFever) {
            Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.errorContainer) {
              Text(
                text = "Febre Alta",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
        }
      }

      // Symptoms tags
      if (entry.symptoms.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Sintomas observados:",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              entry.symptoms.forEach { symptom ->
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                  Text(
                    text = symptom,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
                }
              }
            }
          }
        }
      }

      // Action taken / Medicação
      if (entry.actionTaken.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Teal100.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Medication, contentDescription = null, tint = Teal800, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Conduta: ${entry.actionTaken}",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = Teal900
            )
          }
        }
      }

      // Notes
      if (entry.notes.isNotBlank()) {
        Text(
          text = "Obs: ${entry.notes}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      // Bottom Row with delete action
      if (!isReadingMode) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(
            onClick = onDelete,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Slate500, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Eliminar", color = Slate500, fontSize = 11.sp)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddDiaryEntryDialog(
  child: Child,
  vaccines: List<VaccineRecord>,
  onDismiss: () -> Unit,
  onSave: (
    vaccineId: String,
    vaccineName: String,
    date: String,
    time: String,
    temp: Double,
    symptoms: List<String>,
    severity: String,
    action: String,
    notes: String
  ) -> Unit
) {
  val defaultDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
  val defaultTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

  var selectedVaccine by remember {
    mutableStateOf(vaccines.firstOrNull { it.status == "COMPLETED" } ?: vaccines.firstOrNull())
  }
  var dateStr by remember { mutableStateOf(defaultDate) }
  var timeStr by remember { mutableStateOf(defaultTime) }
  var tempStr by remember { mutableStateOf("37.8") }
  var severity by remember { mutableStateOf("LEVE") } // LEVE, MODERADA, GRAVE
  var actionTaken by remember { mutableStateOf("Compressa fria e Paracetamol infantil") }
  var notes by remember { mutableStateOf("") }

  val presetSymptoms = listOf(
    "Febre ligeira / moderada",
    "Dor no local da injeção",
    "Inchaço / Vermelhidão",
    "Irritabilidade / Choro",
    "Sonolência excessiva",
    "Falta de apetite",
    "Manchas / Erupção cutânea",
    "Diarreia ligeira"
  )

  val selectedSymptoms = remember { mutableStateListOf<String>("Febre ligeira / moderada", "Dor no local da injeção") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = Teal700)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Registar Sintoma Pós-Vacinal", fontWeight = FontWeight.Bold, fontSize = 17.sp)
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Registo armazenado localmente na base Room para ${child.fullName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Vaccine Selector
        Text("Vacina Administrada:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        var vaccineExpanded by remember { mutableStateOf(false) }

        ExposedDropdownMenuBox(
          expanded = vaccineExpanded,
          onExpandedChange = { vaccineExpanded = !vaccineExpanded }
        ) {
          OutlinedTextField(
            value = selectedVaccine?.vaccineName ?: "Geral / Reação Pós-Vacina",
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vaccineExpanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
          )
          ExposedDropdownMenu(
            expanded = vaccineExpanded,
            onDismissRequest = { vaccineExpanded = false }
          ) {
            vaccines.forEach { vac ->
              DropdownMenuItem(
                text = { Text("${vac.vaccineName} (${vac.doseLabel})") },
                onClick = {
                  selectedVaccine = vac
                  vaccineExpanded = false
                }
              )
            }
          }
        }

        // Date and Time Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = dateStr,
            onValueChange = { dateStr = it },
            label = { Text("Data (AAAA-MM-DD)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = timeStr,
            onValueChange = { timeStr = it },
            label = { Text("Hora (HH:mm)") },
            singleLine = true,
            modifier = Modifier.weight(0.7f)
          )
        }

        // Temperature input
        OutlinedTextField(
          value = tempStr,
          onValueChange = { tempStr = it },
          label = { Text("Temperatura Corporal (ºC)") },
          placeholder = { Text("Ex: 38.2") },
          leadingIcon = { Icon(Icons.Default.Thermostat, contentDescription = null, tint = Amber700) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        // Symptoms Multi-select Chips
        Text("Sintomas & Reações Observadas:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          presetSymptoms.forEach { symptom ->
            val isChecked = selectedSymptoms.contains(symptom)
            FilterChip(
              selected = isChecked,
              onClick = {
                if (isChecked) selectedSymptoms.remove(symptom) else selectedSymptoms.add(symptom)
              },
              label = { Text(symptom, fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Teal700,
                selectedLabelColor = Color.White
              )
            )
          }
        }

        // Severity Selector
        Text("Nível de Gravidade:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf("LEVE" to "Leve", "MODERADA" to "Moderada", "GRAVE" to "Atenção").forEach { (code, label) ->
            val isSelected = severity == code
            FilterChip(
              selected = isSelected,
              onClick = { severity = code },
              label = { Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
              modifier = Modifier.weight(1f),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = if (code == "GRAVE") MaterialTheme.colorScheme.error else Teal700,
                selectedLabelColor = Color.White
              )
            )
          }
        }

        // Action Taken
        OutlinedTextField(
          value = actionTaken,
          onValueChange = { actionTaken = it },
          label = { Text("Medidas / Medicação Tomada") },
          placeholder = { Text("Ex: Compressa fria, Paracetamol 10 gotas") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        // Notes
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Observações adicionais para o Pediatra") },
          placeholder = { Text("Ex: Febre cedeu 2 horas depois, alimentou-se bem.") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 2
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val tempVal = tempStr.replace(",", ".").toDoubleOrNull() ?: 0.0
          val vacId = selectedVaccine?.id ?: ""
          val vacName = selectedVaccine?.vaccineName ?: "Reação Geral Pós-Vacinal"
          onSave(
            vacId,
            vacName,
            dateStr.ifBlank { defaultDate },
            timeStr.ifBlank { defaultTime },
            tempVal,
            selectedSymptoms.toList(),
            severity,
            actionTaken,
            notes
          )
        },
        colors = ButtonDefaults.buttonColors(containerColor = Teal700)
      ) {
        Text("Guardar no Diário (Room)")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    }
  )
}
