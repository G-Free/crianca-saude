package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.model.BabyRoutineEntry
import com.example.data.model.Child
import com.example.data.model.DevelopmentalMilestone
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DevelopmentalMilestonesSection(
  child: Child,
  milestones: List<DevelopmentalMilestone>,
  isReadingMode: Boolean,
  onToggleMilestone: (String, Boolean, String) -> Unit,
  onAddMilestone: (DevelopmentalMilestone) -> Unit
) {
  val context = LocalContext.current
  var selectedDomain by remember { mutableStateOf("ALL") }
  var showAddMilestoneDialog by remember { mutableStateOf(false) }

  val filtered = remember(milestones, selectedDomain) {
    val base = if (selectedDomain == "ALL") milestones else milestones.filter { it.domain == selectedDomain }
    base.sortedBy { it.targetAgeMonths }
  }
  val achievedCount = milestones.count { it.achieved }
  val progress = if (milestones.isNotEmpty()) achievedCount.toFloat() / milestones.size else 0f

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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Blue100)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Marcos do Desenvolvimento (0–18a)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "$achievedCount de ${milestones.size} marcos observados em ${child.fullName}",
                style = MaterialTheme.typography.bodySmall,
                color = Blue700
              )
            }
            if (!isReadingMode) {
              FilledTonalButton(
                onClick = { showAddMilestoneDialog = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("add_milestone_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Registar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(4.dp)),
            color = Emerald600,
            trackColor = Slate100
          )

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Amber100,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Acompanhamento observacional: cada criança tem o seu ritmo; alterações ou dúvidas devem ser partilhadas com o pediatra (não substitui avaliação clínica).",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = Slate800,
              modifier = Modifier.padding(8.dp)
            )
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val domains = listOf(
              "ALL" to "Todos",
              "MOTOR" to "Motor",
              "LANGUAGE" to "Linguagem",
              "COGNITIVE" to "Cognitivo",
              "SOCIAL" to "Social",
              "EMOTIONAL" to "Emocional"
            )
            domains.forEach { (code, label) ->
              FilterChip(
                selected = selectedDomain == code,
                onClick = { selectedDomain = code },
                label = { Text(label, fontSize = 11.sp) }
              )
            }
          }
        }
      }
    }

    items(filtered, key = { it.id }) { m ->
      val ageLabel = if (m.targetAgeMonths >= 24) "${m.targetAgeMonths / 12} anos" else "${m.targetAgeMonths} meses"
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("milestone_card_${m.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
          containerColor = if (m.achieved) Emerald50.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (m.achieved) Emerald500.copy(alpha = 0.4f) else Slate200)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Checkbox(
            checked = m.achieved,
            onCheckedChange = if (!isReadingMode) {
              { checked ->
                onToggleMilestone(m.id, checked, m.notes)
                AudioChime.playPleasantChime()
              }
            } else null,
            modifier = Modifier.testTag("milestone_checkbox_${m.id}")
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = Blue50
              ) {
                Text(
                  text = "${domainLabelPt(m.domain)} • $ageLabel",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                  color = Blue800,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
              }
              if (m.achieved && m.achievedDate.isNotBlank()) {
                Text(
                  text = m.achievedDate,
                  style = MaterialTheme.typography.labelSmall,
                  color = Emerald700,
                  fontWeight = FontWeight.Bold
                )
              }
            }
            Text(
              text = m.title,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            )
            if (m.notes.isNotBlank()) {
              Text(
                text = "Observação (${m.observerRole}): ${m.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }
  }

  if (showAddMilestoneDialog) {
    var domain by remember { mutableStateOf("MOTOR") }
    var title by remember { mutableStateOf("") }
    var ageMonthsStr by remember { mutableStateOf("12") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showAddMilestoneDialog = false },
      title = { Text("Nova Observação de Marco", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf("MOTOR", "LANGUAGE", "COGNITIVE", "SOCIAL", "EMOTIONAL").forEach { d ->
              FilterChip(
                selected = domain == d,
                onClick = { domain = d },
                label = { Text(domainLabelPt(d), fontSize = 10.sp) }
              )
            }
          }
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Marco / Comportamento Observado") },
            placeholder = { Text("Ex: Deu os primeiros passos sem apoio") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = ageMonthsStr,
            onValueChange = { ageMonthsStr = it.filter { ch -> ch.isDigit() } },
            label = { Text("Idade de Referência (meses)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notas dos Pais / Pediatra") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (title.isNotBlank()) {
              val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
              onAddMilestone(
                DevelopmentalMilestone(
                  childId = child.id,
                  domain = domain,
                  title = title.trim(),
                  targetAgeMonths = ageMonthsStr.toIntOrNull() ?: 12,
                  achieved = true,
                  achievedDate = today,
                  notes = notes.trim()
                )
              )
              AudioChime.playSuccess(context)
              showAddMilestoneDialog = false
            }
          }
        ) { Text("Guardar") }
      },
      dismissButton = {
        TextButton(onClick = { showAddMilestoneDialog = false }) { Text("Cancelar") }
      }
    )
  }
}

@Composable
fun BabyRoutineAndSpecializedCareSection(
  child: Child,
  entries: List<BabyRoutineEntry>,
  isReadingMode: Boolean,
  onAddEntry: (BabyRoutineEntry) -> Unit,
  onDeleteEntry: (String) -> Unit
) {
  val context = LocalContext.current
  var selectedCat by remember { mutableStateOf("ALL") }
  var showAddDialog by remember { mutableStateOf(false) }

  val filtered = remember(entries, selectedCat) {
    if (selectedCat == "ALL") entries else entries.filter { it.category == selectedCat }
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Emerald100)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Diário do Bebé & Saúde Especializada",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Sono, amamentação, alimentação, saúde oral/dentes e rastreios visuais/auditivos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            if (!isReadingMode) {
              Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("add_baby_routine_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Registar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val cats = listOf(
              "ALL" to "Tudo",
              "SLEEP" to "Sono",
              "BREASTFEEDING" to "Amamentação",
              "FOOD_INTRO" to "Alimentação",
              "DENTAL" to "Saúde Oral",
              "VISION_HEARING" to "Visão & Audição"
            )
            cats.forEach { (code, label) ->
              FilterChip(
                selected = selectedCat == code,
                onClick = { selectedCat = code },
                label = { Text(label, fontSize = 11.sp) }
              )
            }
          }
        }
      }
    }

    items(filtered, key = { it.id }) { entry ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Slate200)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(shape = RoundedCornerShape(6.dp), color = Teal50) {
              Text(
                text = routineCategoryLabelPt(entry.category),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = Teal800,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }
            Text(
              text = "${entry.date} • ${entry.time}",
              style = MaterialTheme.typography.labelSmall,
              color = Slate600
            )
          }
          Text(entry.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
          Text(entry.detail, style = MaterialTheme.typography.bodySmall)
          if (entry.reactionNotes.isNotBlank()) {
            Text(
              text = "Reacção / Nota: ${entry.reactionNotes}",
              style = MaterialTheme.typography.labelSmall,
              color = Emerald700
            )
          }
          if (!isReadingMode) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(
                onClick = { onDeleteEntry(entry.id) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
              ) {
                Text("Remover", fontSize = 11.sp, color = EmergencyRedText)
              }
            }
          }
        }
      }
    }
  }

  if (showAddDialog) {
    var category by remember { mutableStateOf("FOOD_INTRO") }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var reaction by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showAddDialog = false },
      title = { Text("Novo Registo de Rotina / Especialidade", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf("SLEEP", "BREASTFEEDING", "FOOD_INTRO", "DENTAL", "VISION_HEARING").forEach { c ->
              FilterChip(
                selected = category == c,
                onClick = { category = c },
                label = { Text(routineCategoryLabelPt(c), fontSize = 10.sp) }
              )
            }
          }
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Título *") },
            placeholder = { Text("Ex: Primeiro molar ou Sesta da tarde") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = detail,
            onValueChange = { detail = it },
            label = { Text("Detalhes") },
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = reaction,
            onValueChange = { reaction = it },
            label = { Text("Reacções / Observações") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (title.isNotBlank()) {
              val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
              val nowTime = SimpleDateFormat("HH:mm", Locale.US).format(Date())
              onAddEntry(
                BabyRoutineEntry(
                  childId = child.id,
                  category = category,
                  title = title.trim(),
                  detail = detail.ifBlank { "Registo diário acompanhado pelos pais." },
                  date = today,
                  time = nowTime,
                  reactionNotes = reaction.trim()
                )
              )
              AudioChime.playSuccess(context)
              Toast.makeText(context, "Registo guardado na caderneta!", Toast.LENGTH_SHORT).show()
              showAddDialog = false
            }
          }
        ) { Text("Guardar") }
      },
      dismissButton = {
        TextButton(onClick = { showAddDialog = false }) { Text("Cancelar") }
      }
    )
  }
}

private fun domainLabelPt(domain: String): String = when (domain) {
  "MOTOR" -> "Motor"
  "LANGUAGE" -> "Linguagem"
  "COGNITIVE" -> "Cognitivo"
  "SOCIAL" -> "Social"
  "EMOTIONAL" -> "Emocional"
  else -> domain
}

private fun routineCategoryLabelPt(category: String): String = when (category) {
  "SLEEP" -> "Sono"
  "BREASTFEEDING" -> "Amamentação"
  "FEEDING" -> "Alimentação"
  "FOOD_INTRO" -> "Introdução Alimentar"
  "DENTAL" -> "Saúde Oral & Dentes"
  "VISION_HEARING" -> "Saúde Visual & Auditiva"
  else -> category
}
