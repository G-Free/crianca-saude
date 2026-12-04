package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.audio.AudioChime
import com.example.data.model.*
import com.example.ui.components.formatChildAge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChildTimelineSection(
  child: Child,
  vaccines: List<VaccineRecord>,
  consultations: List<Consultation>,
  growthRecords: List<GrowthRecord>,
  milestones: List<DevelopmentalMilestone>,
  historyEvents: List<ClinicalHistoryEvent>,
  babyRoutines: List<BabyRoutineEntry>,
  onOpenAssistant: () -> Unit = {}
) {
  var selectedCategory by remember { mutableStateOf("ALL") }

  val allEvents = remember(
    child, vaccines, consultations, growthRecords, milestones, historyEvents, babyRoutines
  ) {
    buildChildTimeline(
      child = child,
      vaccines = vaccines,
      consultations = consultations,
      growthRecords = growthRecords,
      milestones = milestones,
      historyEvents = historyEvents,
      babyRoutines = babyRoutines
    )
  }

  val filteredEvents = remember(allEvents, selectedCategory) {
    if (selectedCategory == "ALL") allEvents else allEvents.filter { it.category == selectedCategory }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp)
  ) {
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Blue50),
        border = BorderStroke(1.dp, Blue100)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Linha Temporal (0–18 Anos)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Blue900
              )
              Text(
                text = "${child.fullName} • ${formatChildAge(child.birthDate)} • ${allEvents.size} marcos clínicos",
                style = MaterialTheme.typography.bodySmall,
                color = Blue700
              )
            }
            FilledTonalButton(
              onClick = onOpenAssistant,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White, contentColor = Blue700)
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Resumir IA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val cats = listOf(
              "ALL" to "Tudo (${allEvents.size})",
              "VACCINE" to "Vacinas",
              "CONSULTATION" to "Consultas",
              "GROWTH" to "Crescimento",
              "MILESTONE" to "Marcos",
              "HISTORY" to "Antecedentes",
              "SPECIALIZED" to "Oral/Visão"
            )
            cats.forEach { (code, label) ->
              FilterChip(
                selected = selectedCategory == code,
                onClick = { selectedCategory = code },
                label = { Text(label, fontSize = 11.sp) }
              )
            }
          }
        }
      }
    }

    // Age-18 Adult Transition Horizon Banner
    item {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Emerald50,
        border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(Icons.Default.School, contentDescription = null, tint = Emerald700, modifier = Modifier.size(20.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Horizonte Longitudinal até aos 18 Anos",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = Emerald900)
            )
            Text(
              text = "Todo o percurso desde o nascimento até à transição médica para a idade adulta permanece organizado neste diário.",
              style = MaterialTheme.typography.labelSmall,
              color = Emerald800
            )
          }
        }
      }
    }

    items(filteredEvents, key = { it.id }) { event ->
      val accent = when {
        event.isUrgent -> EmergencyRed
        event.category == "VACCINE" -> Emerald600
        event.category == "CONSULTATION" -> Blue700
        event.category == "GROWTH" -> Sky600
        event.category == "MILESTONE" -> Amber600
        else -> Slate600
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("timeline_event_${event.id}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(top = 6.dp)
        ) {
          Box(
            modifier = Modifier
              .size(12.dp)
              .clip(CircleShape)
              .background(accent)
          )
          Box(
            modifier = Modifier
              .width(2.dp)
              .height(54.dp)
              .background(Slate200)
          )
        }

        Card(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = event.date,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = accent
                )
              )
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent.copy(alpha = 0.14f)
              ) {
                Text(
                  text = event.badge,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                  color = accent,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
              }
            }
            Text(
              text = event.title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = event.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}

@Composable
fun ClinicalHistoryAndAttachmentsSection(
  child: Child,
  historyEvents: List<ClinicalHistoryEvent>,
  attachments: List<ClinicalAttachment>,
  isReadingMode: Boolean,
  onAddHistoryEvent: (ClinicalHistoryEvent) -> Unit,
  onDeleteHistoryEvent: (String) -> Unit,
  onAddAttachment: (ClinicalAttachment) -> Unit,
  onDeleteAttachment: (String) -> Unit
) {
  val context = LocalContext.current
  var showAddHistoryDialog by remember { mutableStateOf(false) }
  var pendingAttachmentUri by remember { mutableStateOf<Uri?>(null) }
  var selectedTypeFilter by remember { mutableStateOf("ALL") }

  // Play-policy compliant Android Photo Picker (Zero permissions required)
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pendingAttachmentUri = uri
    }
  }

  val filteredHistory = remember(historyEvents, selectedTypeFilter) {
    if (selectedTypeFilter == "ALL") historyEvents else historyEvents.filter { it.type == selectedTypeFilter }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp)
  ) {
    // 1. Header + Action Buttons
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Slate200)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Antecedentes Clínicos & Ficheiros",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
          Text(
            text = "Alergias, doenças crónicas, internamentos, cirurgias, intolerâncias e fotos de exames/receitas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          if (!isReadingMode) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = { showAddHistoryDialog = true },
                modifier = Modifier
                  .weight(1f)
                  .testTag("add_history_event_button"),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Antecedente", fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }

              OutlinedButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("attach_clinical_photo_button"),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Anexar Foto", fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val types = listOf(
              "ALL" to "Todos",
              "ALLERGY" to "Alergias",
              "CHRONIC" to "Crónicas",
              "HOSPITALIZATION" to "Internamentos",
              "SURGERY" to "Cirurgias",
              "INTOLERANCE" to "Intolerâncias"
            )
            types.forEach { (code, label) ->
              FilterChip(
                selected = selectedTypeFilter == code,
                onClick = { selectedTypeFilter = code },
                label = { Text(label, fontSize = 11.sp) }
              )
            }
          }
        }
      }
    }

    // 2. Clinical History Events
    items(filteredHistory, key = { it.id }) { event ->
      val isSevere = event.severity.equals("GRAVE", ignoreCase = true)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
          containerColor = if (isSevere) EmergencyRedContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (isSevere) EmergencyRed.copy(alpha = 0.35f) else Slate200)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (isSevere) EmergencyRed else Blue50
            ) {
              Text(
                text = when (event.type) {
                  "ALLERGY" -> "ALERGIA"
                  "CHRONIC" -> "DOENÇA CRÓNICA"
                  "HOSPITALIZATION" -> "INTERNAMENTO"
                  "SURGERY" -> "CIRURGIA"
                  "INTOLERANCE" -> "INTOLERÂNCIA"
                  else -> event.type
                },
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSevere) Color.White else Blue800
                ),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }
            Text(
              text = "${event.date} • ${event.severity}",
              style = MaterialTheme.typography.labelSmall,
              color = if (isSevere) EmergencyRedText else Slate600
            )
          }
          Text(event.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
          if (event.facilityOrDoctor.isNotBlank()) {
            Text(
              text = "Unidade / Profissional: ${event.facilityOrDoctor}",
              style = MaterialTheme.typography.bodySmall,
              color = Blue700
            )
          }
          if (event.notes.isNotBlank()) {
            Text(event.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          if (!isReadingMode) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(
                onClick = { onDeleteHistoryEvent(event.id) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
              ) {
                Text("Remover", fontSize = 11.sp, color = EmergencyRedText)
              }
            }
          }
        }
      }
    }

    // 3. Clinical Documents & Photos Section
    item {
      Text(
        text = "Documentos & Fotografias Clínicas (${attachments.size})",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
      )
    }

    if (attachments.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Slate100,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Nenhum documento fotografado ainda. Use 'Anexar Foto' para guardar receitas, exames ou cartões físicos via seletor seguro do sistema.",
            style = MaterialTheme.typography.bodySmall,
            color = Slate600,
            modifier = Modifier.padding(14.dp)
          )
        }
      }
    } else {
      items(attachments, key = { it.id }) { doc ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, Slate200)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            AsyncImage(
              model = Uri.parse(doc.uriString),
              contentDescription = doc.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Slate100)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(doc.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Text("${doc.category} • ${doc.date}", style = MaterialTheme.typography.labelSmall, color = Blue700)
              if (doc.notes.isNotBlank()) {
                Text(doc.notes, style = MaterialTheme.typography.bodySmall, color = Slate600)
              }
            }
            if (!isReadingMode) {
              IconButton(onClick = { onDeleteAttachment(doc.id) }) {
                Icon(Icons.Default.Delete, contentDescription = "Remover documento", tint = EmergencyRedText)
              }
            }
          }
        }
      }
    }
  }

  // Add History Event Dialog
  if (showAddHistoryDialog) {
    var selectedType by remember { mutableStateOf("HOSPITALIZATION") }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var facility by remember { mutableStateOf(child.healthCenter) }
    var severity by remember { mutableStateOf("MODERADA") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showAddHistoryDialog = false },
      title = { Text("Novo Antecedente Clínico", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf(
              "ALLERGY" to "Alergia",
              "CHRONIC" to "Crónica",
              "HOSPITALIZATION" to "Internamento",
              "SURGERY" to "Cirurgia",
              "INTOLERANCE" to "Intolerância"
            ).forEach { (code, label) ->
              FilterChip(
                selected = selectedType == code,
                onClick = { selectedType = code },
                label = { Text(label, fontSize = 11.sp) }
              )
            }
          }
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Descrição / Evento *") },
            placeholder = { Text("Ex: Cirurgia de hérnia umbilical") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Data (AAAA-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = facility,
            onValueChange = { facility = it },
            label = { Text("Hospital / Médico") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("LEVE", "MODERADA", "GRAVE").forEach { sev ->
              FilterChip(
                selected = severity == sev,
                onClick = { severity = sev },
                label = { Text(sev, fontSize = 11.sp) }
              )
            }
          }
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Observações & Cuidados") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (title.isNotBlank()) {
              onAddHistoryEvent(
                ClinicalHistoryEvent(
                  childId = child.id,
                  type = selectedType,
                  title = title.trim(),
                  date = date.trim(),
                  facilityOrDoctor = facility.trim(),
                  severity = severity,
                  notes = notes.trim()
                )
              )
              AudioChime.playSuccess(context)
              showAddHistoryDialog = false
            }
          }
        ) { Text("Guardar") }
      },
      dismissButton = {
        TextButton(onClick = { showAddHistoryDialog = false }) { Text("Cancelar") }
      }
    )
  }

  // Pending Attachment Metadata Dialog after Photo Picker returns
  pendingAttachmentUri?.let { uri ->
    var docTitle by remember { mutableStateOf("") }
    var docCat by remember { mutableStateOf("EXAME") }
    var docNotes by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { pendingAttachmentUri = null },
      title = { Text("Guardar Documento Clínico", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("EXAME", "RECEITA", "CARTAO", "DOCUMENTO").forEach { cat ->
              FilterChip(
                selected = docCat == cat,
                onClick = { docCat = cat },
                label = { Text(cat, fontSize = 10.sp) }
              )
            }
          }
          OutlinedTextField(
            value = docTitle,
            onValueChange = { docTitle = it },
            label = { Text("Título do Documento") },
            placeholder = { Text("Ex: Hemograma Outubro 2026") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = docNotes,
            onValueChange = { docNotes = it },
            label = { Text("Notas (Opcional)") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            onAddAttachment(
              ClinicalAttachment(
                childId = child.id,
                title = docTitle.ifBlank { "Documento $docCat ($today)" },
                category = docCat,
                date = today,
                uriString = uri.toString(),
                notes = docNotes
              )
            )
            AudioChime.playSuccess(context)
            Toast.makeText(context, "Documento clínico arquivado!", Toast.LENGTH_SHORT).show()
            pendingAttachmentUri = null
          }
        ) { Text("Arquivar") }
      },
      dismissButton = {
        TextButton(onClick = { pendingAttachmentUri = null }) { Text("Cancelar") }
      }
    )
  }
}
