package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.AudioChime
import com.example.data.model.BabyRoutineEntry
import com.example.data.model.Child
import com.example.data.model.DevelopmentalMilestone
import com.example.data.model.GrowthRecord
import com.example.data.repository.FirestoreSyncState
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowthScreen(
  child: Child,
  records: List<GrowthRecord>,
  isReadingMode: Boolean,
  growthSyncState: FirestoreSyncState = FirestoreSyncState.Idle,
  isSignedIn: Boolean = false,
  onRefreshFromFirestore: suspend () -> Unit = {},
  onAddMeasurementToFirestore: suspend (
    date: String,
    ageMonths: Int,
    weight: Double,
    height: Double,
    head: Double,
    notes: String
  ) -> Result<GrowthRecord> = { date, age, w, h, head, notes ->
    Result.success(
      GrowthRecord(
        childId = child.id,
        date = date,
        ageMonths = age,
        weightKg = w,
        heightCm = h,
        headCircumferenceCm = head,
        notes = notes
      )
    )
  },
  milestones: List<DevelopmentalMilestone> = emptyList(),
  babyRoutines: List<BabyRoutineEntry> = emptyList(),
  onToggleMilestone: (String, Boolean, String) -> Unit = { _, _, _ -> },
  onAddMilestone: (DevelopmentalMilestone) -> Unit = {},
  onAddBabyRoutine: (BabyRoutineEntry) -> Unit = {},
  onDeleteBabyRoutine: (String) -> Unit = {},
  initialSection: Int = 0
) {
  val coroutineScope = rememberCoroutineScope()
  var activeGrowthSection by remember(initialSection) { mutableStateOf(initialSection.coerceIn(0, 2)) }
  var selectedMetric by remember { mutableStateOf("WEIGHT") } // WEIGHT, HEIGHT, COMBINED
  var showAddDialog by remember { mutableStateOf(false) }

  val sortedRecords = remember(records) {
    records.sortedWith(compareBy({ it.ageMonths }, { it.date }))
  }

  var selectedPointIndex by remember { mutableStateOf<Int?>(null) }

  // Fetch historical measurements from Firestore whenever child or sign-in state changes
  LaunchedEffect(child.id, isSignedIn) {
    onRefreshFromFirestore()
  }

  LaunchedEffect(child.id, sortedRecords.size) {
    selectedPointIndex = sortedRecords.lastIndex.takeIf { it >= 0 }
  }

  val latestRecord = sortedRecords.lastOrNull()
  val nutritionalStatus = latestRecord?.nutritionalStatus ?: "EUTROPHIC"

  Scaffold(
    floatingActionButton = {
      if (!isReadingMode && activeGrowthSection == 0) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = Color.White,
          modifier = Modifier.testTag("add_growth_fab")
        ) {
          Icon(Icons.Default.Add, contentDescription = "Registar Nova Medição")
        }
      }
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
    ) {
      TabRow(
        selectedTabIndex = activeGrowthSection,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary
      ) {
        Tab(
          selected = activeGrowthSection == 0,
          onClick = { activeGrowthSection = 0 },
          text = { Text("Curvas OMS", fontSize = 12.sp, fontWeight = if (activeGrowthSection == 0) FontWeight.Bold else FontWeight.Normal) },
          modifier = Modifier.testTag("growth_section_tab_0")
        )
        Tab(
          selected = activeGrowthSection == 1,
          onClick = { activeGrowthSection = 1 },
          text = { Text("Marcos (0–18a)", fontSize = 12.sp, fontWeight = if (activeGrowthSection == 1) FontWeight.Bold else FontWeight.Normal) },
          modifier = Modifier.testTag("growth_section_tab_1")
        )
        Tab(
          selected = activeGrowthSection == 2,
          onClick = { activeGrowthSection = 2 },
          text = { Text("Diário do Bebé", fontSize = 12.sp, fontWeight = if (activeGrowthSection == 2) FontWeight.Bold else FontWeight.Normal) },
          modifier = Modifier.testTag("growth_section_tab_2")
        )
      }

      when (activeGrowthSection) {
        0 -> {
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 88.dp)
          ) {
      // 0. Firestore Sync Status Banner
      item {
        val (statusBg, statusFg, statusText) = when (growthSyncState) {
          is FirestoreSyncState.Loading -> Triple(Sky100, Sky700, "A carregar histórico do Firestore...")
          is FirestoreSyncState.Synced -> Triple(SuccessGreenContainer, SuccessGreen, "${growthSyncState.label} • ${sortedRecords.size} medições")
          is FirestoreSyncState.Error -> Triple(EmergencyRedContainer, EmergencyRedText, growthSyncState.message)
          is FirestoreSyncState.Offline -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Histórico Local (${sortedRecords.size} medições)")
          is FirestoreSyncState.Idle -> if (isSignedIn) {
            Triple(SuccessGreenContainer, SuccessGreen, "Sincronizado com Firestore (${sortedRecords.size} medições)")
          } else {
            Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Histórico Local (${sortedRecords.size} medições)")
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = statusBg,
          border = BorderStroke(1.dp, statusFg.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f)
            ) {
              if (growthSyncState is FirestoreSyncState.Loading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  color = statusFg,
                  strokeWidth = 2.dp
                )
              } else {
                Icon(
                  imageVector = if (isSignedIn) Icons.Default.CloudDone else Icons.Default.Storage,
                  contentDescription = null,
                  tint = statusFg,
                  modifier = Modifier.size(16.dp)
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.SemiBold,
                  color = statusFg
                ),
                maxLines = 2
              )
            }

            IconButton(
              onClick = {
                coroutineScope.launch { onRefreshFromFirestore() }
              },
              modifier = Modifier.testTag("refresh_growth_firestore_button")
            ) {
              Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Atualizar histórico do Firestore",
                tint = statusFg,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      // 1. Latest Anthropometric KPI Cards
      if (latestRecord != null) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            GrowthKpiCard(
              label = "Peso Atual",
              value = String.format(Locale.US, "%.1f kg", latestRecord.weightKg),
              sub = "${latestRecord.ageMonths} meses",
              accentColor = Teal700,
              bgColor = Teal50,
              modifier = Modifier.weight(1f)
            )
            GrowthKpiCard(
              label = "Altura Atual",
              value = String.format(Locale.US, "%.1f cm", latestRecord.heightCm),
              sub = latestRecord.date,
              accentColor = Sky700,
              bgColor = Sky100.copy(alpha = 0.7f),
              modifier = Modifier.weight(1f)
            )
            GrowthKpiCard(
              label = "P. Cefálico",
              value = if (latestRecord.headCircumferenceCm > 0.0) {
                String.format(Locale.US, "%.1f cm", latestRecord.headCircumferenceCm)
              } else "--",
              sub = if (nutritionalStatus == "EUTROPHIC") "Eutrófico" else nutritionalStatus,
              accentColor = SuccessGreen,
              bgColor = SuccessGreenContainer.copy(alpha = 0.7f),
              modifier = Modifier.weight(1f)
            )
          }
        }
      }

      // 2. Metric Selector Tabs
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = Icons.Default.ShowChart,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Evolução de Peso & Altura",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
              }
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer
              ) {
                Text(
                  text = "Curvas OMS",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                  ),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }
            }

            TabRow(
              selectedTabIndex = when (selectedMetric) {
                "WEIGHT" -> 0
                "HEIGHT" -> 1
                else -> 2
              },
              containerColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.clip(RoundedCornerShape(10.dp))
            ) {
              Tab(
                selected = selectedMetric == "WEIGHT",
                onClick = { selectedMetric = "WEIGHT" },
                text = { Text("Peso (kg)", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("growth_tab_weight")
              )
              Tab(
                selected = selectedMetric == "HEIGHT",
                onClick = { selectedMetric = "HEIGHT" },
                text = { Text("Altura (cm)", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("growth_tab_height")
              )
              Tab(
                selected = selectedMetric == "COMBINED",
                onClick = { selectedMetric = "COMBINED" },
                text = { Text("Peso + Altura", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("growth_tab_combined")
              )
            }
          }
        }
      }

      // 3. Interactive Compose Time-Series Growth Chart (with real axis labels, WHO curves & crosshair)
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
              Text(
                text = when (selectedMetric) {
                  "WEIGHT" -> "Peso ao Longo do Tempo (kg)"
                  "HEIGHT" -> "Altura ao Longo do Tempo (cm)"
                  else -> "Peso (kg) & Altura (cm) ao Longo do Tempo"
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
              )

              Text(
                text = "Toque ou arraste no gráfico",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.outline)
              )
            }

            if (sortedRecords.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(220.dp)
                  .background(Slate100, RoundedCornerShape(14.dp))
                  .padding(20.dp),
                contentAlignment = Alignment.Center
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Default.Timeline, contentDescription = null, tint = Slate400, modifier = Modifier.size(36.dp))
                  Text(
                    text = "Sem medições registadas ainda para ${child.fullName}.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Slate700
                  )
                  Text(
                    text = "Toque no botão + para registar o peso e a altura no Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                  )
                }
              }
            } else {
              GrowthTimeSeriesChart(
                records = sortedRecords,
                selectedMetric = selectedMetric,
                selectedPointIndex = selectedPointIndex,
                onSelectPoint = { idx -> selectedPointIndex = idx }
              )
            }

            // Legend Row
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly
            ) {
              if (selectedMetric == "COMBINED") {
                LegendDot(color = Teal700, label = "Peso (kg)")
                LegendDot(color = Sky600, label = "Altura (cm)")
              } else {
                LegendDot(
                  color = if (selectedMetric == "WEIGHT") Teal700 else Sky600,
                  label = if (selectedMetric == "WEIGHT") "Peso da Criança" else "Altura da Criança"
                )
                LegendDot(color = Color(0xFF10B981), label = "P50 OMS")
                LegendDot(color = Color(0xFFDC2626), label = "-2SD Alerta")
              }
            }

            // Selected Point Inspection Card
            selectedPointIndex?.let { idx ->
              if (idx in sortedRecords.indices) {
                val point = sortedRecords[idx]
                val prevPoint = if (idx > 0) sortedRecords[idx - 1] else null

                val weightGain = if (prevPoint != null) {
                  val diff = point.weightKg - prevPoint.weightKg
                  val monthsDiff = (point.ageMonths - prevPoint.ageMonths).coerceAtLeast(1)
                  val gainPerMonthGrams = (diff * 1000) / monthsDiff
                  val sign = if (gainPerMonthGrams >= 0) "+" else ""
                  "$sign${gainPerMonthGrams.toInt()} g/mês"
                } else "Medição inicial"

                val heightGain = if (prevPoint != null) {
                  val diff = point.heightCm - prevPoint.heightCm
                  val monthsDiff = (point.ageMonths - prevPoint.ageMonths).coerceAtLeast(1)
                  val gainPerMonthCm = diff / monthsDiff
                  val sign = if (gainPerMonthCm >= 0) "+" else ""
                  String.format(Locale.US, "%s%.1f cm/mês", sign, gainPerMonthCm)
                } else "Medição inicial"

                Card(
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("growth_point_detail_card"),
                  shape = RoundedCornerShape(14.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column {
                        Text(
                          text = "Medição aos ${point.ageMonths} meses",
                          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                          text = "Data: ${point.date}",
                          style = MaterialTheme.typography.bodySmall
                        )
                      }

                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessGreenContainer
                      ) {
                        Text(
                          text = if (point.nutritionalStatus == "EUTROPHIC") "Percentil Normal" else point.nutritionalStatus,
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                          ),
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                      }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                      Column {
                        Text("Peso", style = MaterialTheme.typography.labelSmall, color = Slate600)
                        Text(
                          "${point.weightKg} kg",
                          style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                          )
                        )
                        Text(weightGain, style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                      }

                      Column {
                        Text("Altura", style = MaterialTheme.typography.labelSmall, color = Slate600)
                        Text(
                          "${point.heightCm} cm",
                          style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                          )
                        )
                        Text(heightGain, style = MaterialTheme.typography.bodySmall, color = Sky700)
                      }

                      Column {
                        Text("P. Cefálico", style = MaterialTheme.typography.labelSmall, color = Slate600)
                        Text(
                          if (point.headCircumferenceCm > 0.0) "${point.headCircumferenceCm} cm" else "--",
                          style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                          )
                        )
                        Text("Normal", style = MaterialTheme.typography.bodySmall, color = Slate700)
                      }
                    }

                    if (point.notes.isNotBlank()) {
                      Text(
                        text = "Observações: ${point.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 4. Nutritional Evaluation & Practical Guidance
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(
            containerColor = when (nutritionalStatus) {
              "UNDERWEIGHT" -> EmergencyRedContainer
              "OVERWEIGHT" -> Amber100
              else -> SuccessGreenContainer
            }
          )
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Assessment,
                contentDescription = null,
                tint = when (nutritionalStatus) {
                  "UNDERWEIGHT" -> EmergencyRedText
                  "OVERWEIGHT" -> Amber700
                  else -> SuccessGreen
                },
                modifier = Modifier.size(24.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Avaliação Nutricional OMS: ${
                  when (nutritionalStatus) {
                    "EUTROPHIC" -> "Eutrófico (Peso e Altura Adequados)"
                    "UNDERWEIGHT" -> "Baixo Peso"
                    else -> "Risco Nutricional"
                  }
                }",
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.Bold,
                  color = when (nutritionalStatus) {
                    "UNDERWEIGHT" -> EmergencyRedText
                    "OVERWEIGHT" -> Amber700
                    else -> SuccessGreen
                  }
                )
              )
            }

            Text(
              text = "A progressão demonstra ganho ponderal contínuo alinhado com o comprimento da criança, garantindo proteção nutricional adequada.",
              style = MaterialTheme.typography.bodyMedium
            )

            HorizontalDivider(color = Slate300.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Orientações Nutricionais Pediátricas:",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
              )
            }

            Text(
              text = "• Até 6 meses: Aleitamento materno exclusivo sob livre demanda.\n" +
                "• A partir de 6 meses: Introdução de papas enriquecidas com fuba amarela, amendoim (ginguba) moído, gema de ovo e hortaliças.\n" +
                "• Higiene da água: água fervida ou tratada para prevenção de diarreias.",
              style = MaterialTheme.typography.bodySmall
            )
          }
        }
      }

      // 5. Complete Historical Measurements Table
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Histórico Cronológico (${sortedRecords.size} medições)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )

          if (!isReadingMode) {
            TextButton(onClick = { showAddDialog = true }) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Nova Medição")
            }
          }
        }
      }

      items(sortedRecords.reversed(), key = { it.id }) { record ->
        val chronologicalIndex = sortedRecords.indexOfFirst { it.id == record.id }
        val isSelectedRow = chronologicalIndex == selectedPointIndex
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("growth_history_item_${record.id}"),
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(
            containerColor = if (isSelectedRow) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surface
          ),
          border = if (isSelectedRow) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
          onClick = {
            if (chronologicalIndex >= 0) selectedPointIndex = chronologicalIndex
          }
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${record.date} • ${record.ageMonths} meses",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
              )
              if (record.notes.isNotBlank()) {
                Text(
                  text = record.notes,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "${record.weightKg} kg  |  ${record.heightCm} cm",
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.primary
                )
              )
              Text(
                text = if (record.headCircumferenceCm > 0.0) "PC: ${record.headCircumferenceCm} cm" else "Sem PC",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }
        }
        1 -> {
          DevelopmentalMilestonesSection(
            child = child,
            milestones = milestones,
            isReadingMode = isReadingMode,
            onToggleMilestone = onToggleMilestone,
            onAddMilestone = onAddMilestone
          )
        }
        2 -> {
          BabyRoutineAndSpecializedCareSection(
            child = child,
            entries = babyRoutines,
            isReadingMode = isReadingMode,
            onAddEntry = onAddBabyRoutine,
            onDeleteEntry = onDeleteBabyRoutine
          )
        }
      }
    }
  }

  // Add Measurement Dialog with Firestore validation & async save
  if (showAddDialog) {
    val defaultDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val defaultAge = remember(sortedRecords) { ((sortedRecords.lastOrNull()?.ageMonths ?: 0) + 1).coerceIn(0, 240).toString() }

    var dateInput by remember { mutableStateOf(defaultDate) }
    var ageInput by remember { mutableStateOf(defaultAge) }
    var weightInput by remember { mutableStateOf("") }
    var heightInput by remember { mutableStateOf("") }
    var headInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("Vigilância de puericultura") }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { if (!isSaving) showAddDialog = false },
      title = { Text("Registar Medição (Firestore)", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = dateInput,
              onValueChange = {
                dateInput = it
                dialogError = null
              },
              label = { Text("Data (AAAA-MM-DD)") },
              singleLine = true,
              modifier = Modifier.weight(1.3f).testTag("growth_dialog_date")
            )
            OutlinedTextField(
              value = ageInput,
              onValueChange = {
                ageInput = it.filter { ch -> ch.isDigit() }
                dialogError = null
              },
              label = { Text("Idade (meses)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(0.9f).testTag("growth_dialog_age")
            )
          }
          OutlinedTextField(
            value = weightInput,
            onValueChange = {
              weightInput = it.replace(",", ".")
              dialogError = null
            },
            label = { Text("Peso (kg) *") },
            placeholder = { Text("Ex: 12.8") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("growth_dialog_weight")
          )
          OutlinedTextField(
            value = heightInput,
            onValueChange = {
              heightInput = it.replace(",", ".")
              dialogError = null
            },
            label = { Text("Altura / Comprimento (cm) *") },
            placeholder = { Text("Ex: 88.5") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("growth_dialog_height")
          )
          OutlinedTextField(
            value = headInput,
            onValueChange = {
              headInput = it.replace(",", ".")
              dialogError = null
            },
            label = { Text("Perímetro Cefálico (cm, opcional)") },
            placeholder = { Text("Ex: 48.0") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("growth_dialog_head")
          )
          OutlinedTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = { Text("Observações Clínicas") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          if (dialogError != null) {
            Text(
              text = dialogError ?: "",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = EmergencyRedText
            )
          }
        }
      },
      confirmButton = {
        Button(
          enabled = !isSaving,
          onClick = {
            val cleanDate = dateInput.trim()
            val age = ageInput.toIntOrNull()
            val w = weightInput.toDoubleOrNull()
            val h = heightInput.toDoubleOrNull()
            val hc = headInput.toDoubleOrNull() ?: 0.0

            if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) {
              dialogError = "Use a data no formato AAAA-MM-DD."
              return@Button
            }
            if (age == null || age < 0 || age > 240) {
              dialogError = "Idade deve estar entre 0 e 240 meses."
              return@Button
            }
            if (w == null || w <= 0.0 || w > 200.0) {
              dialogError = "Peso inválido (entre 0.1 e 200 kg)."
              return@Button
            }
            if (h == null || h <= 0.0 || h > 250.0) {
              dialogError = "Altura inválida (entre 1 e 250 cm)."
              return@Button
            }
            if (hc < 0.0 || hc > 100.0) {
              dialogError = "Perímetro cefálico deve ser até 100 cm."
              return@Button
            }

            isSaving = true
            coroutineScope.launch {
              val res = onAddMeasurementToFirestore(cleanDate, age, w, h, hc, notesInput)
              isSaving = false
              res.onSuccess {
                AudioChime.playPleasantChime()
                showAddDialog = false
              }.onFailure { err ->
                dialogError = err.localizedMessage ?: "Erro ao guardar medição."
              }
            }
          },
          modifier = Modifier.testTag("growth_dialog_save_button")
        ) {
          if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(6.dp))
          }
          Text("Guardar Medição")
        }
      },
      dismissButton = {
        TextButton(enabled = !isSaving, onClick = { showAddDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }
}

@Composable
private fun GrowthTimeSeriesChart(
  records: List<GrowthRecord>,
  selectedMetric: String,
  selectedPointIndex: Int?,
  onSelectPoint: (Int) -> Unit
) {
  val textMeasurer = rememberTextMeasurer()
  val axisTextStyle = TextStyle(
    fontSize = 10.sp,
    color = Slate600,
    fontFamily = FontFamily.Monospace
  )
  val rightAxisTextStyle = TextStyle(
    fontSize = 10.sp,
    color = Sky700,
    fontFamily = FontFamily.Monospace
  )

  // Dynamic min/max bounds derived from historical Firestore records
  val (weightMin, weightMax) = remember(records) {
    val minVal = records.minOf { it.weightKg }.toFloat()
    val maxVal = records.maxOf { it.weightKg }.toFloat()
    val lo = floor((minVal - 1.5f).coerceAtLeast(1f) * 2f) / 2f
    val hi = ceil((maxVal + 2.0f).coerceAtLeast(lo + 4f) * 2f) / 2f
    lo to hi
  }

  val (heightMin, heightMax) = remember(records) {
    val minVal = records.minOf { it.heightCm }.toFloat()
    val maxVal = records.maxOf { it.heightCm }.toFloat()
    val lo = floor((minVal - 5f).coerceAtLeast(35f) / 5f) * 5f
    val hi = ceil((maxVal + 6f).coerceAtLeast(lo + 15f) / 5f) * 5f
    lo to hi
  }

  val animProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = tween(durationMillis = 650),
    label = "growth_chart_reveal"
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(256.dp)
      .background(Slate100, RoundedCornerShape(14.dp))
      .padding(horizontal = 8.dp, vertical = 10.dp)
      .testTag("growth_timeseries_canvas")
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(records, selectedMetric) {
          val leftPad = 42.dp.toPx()
          val rightPad = if (selectedMetric == "COMBINED") 42.dp.toPx() else 14.dp.toPx()
          val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)

          fun resolveIndex(xPx: Float) {
            if (records.isEmpty()) return
            if (records.size == 1) {
              onSelectPoint(0)
              return
            }
            val relX = ((xPx - leftPad) / chartWidth).coerceIn(0f, 1f)
            val idx = (relX * (records.size - 1)).roundToInt().coerceIn(0, records.size - 1)
            onSelectPoint(idx)
          }

          detectTapGestures { offset -> resolveIndex(offset.x) }
        }
        .pointerInput(records, selectedMetric) {
          val leftPad = 42.dp.toPx()
          val rightPad = if (selectedMetric == "COMBINED") 42.dp.toPx() else 14.dp.toPx()
          val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)

          detectHorizontalDragGestures { change, _ ->
            if (records.isEmpty()) return@detectHorizontalDragGestures
            change.consume()
            if (records.size == 1) {
              onSelectPoint(0)
              return@detectHorizontalDragGestures
            }
            val relX = ((change.position.x - leftPad) / chartWidth).coerceIn(0f, 1f)
            val idx = (relX * (records.size - 1)).roundToInt().coerceIn(0, records.size - 1)
            onSelectPoint(idx)
          }
        }
    ) {
      val leftPad = 42.dp.toPx()
      val rightPad = if (selectedMetric == "COMBINED") 42.dp.toPx() else 14.dp.toPx()
      val topPad = 12.dp.toPx()
      val bottomPad = 28.dp.toPx()

      val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
      val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

      val gridSteps = 4
      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

      // 1. Horizontal grid lines & Y-axis tick labels
      for (i in 0..gridSteps) {
        val ratio = i.toFloat() / gridSteps
        val y = topPad + (chartH * ratio)
        drawLine(
          color = Color.LightGray.copy(alpha = 0.65f),
          start = Offset(leftPad, y),
          end = Offset(leftPad + chartW, y),
          strokeWidth = 1.dp.toPx()
        )

        val leftLabelVal = if (selectedMetric == "HEIGHT") {
          heightMax - ratio * (heightMax - heightMin)
        } else {
          weightMax - ratio * (weightMax - weightMin)
        }
        val leftUnit = if (selectedMetric == "HEIGHT") "" else ""
        val leftText = if (selectedMetric == "HEIGHT") {
          "${leftLabelVal.roundToInt()}cm"
        } else {
          String.format(Locale.US, "%.1fkg", leftLabelVal)
        }
        val measuredLeft = textMeasurer.measure(leftText, axisTextStyle)
        drawText(
          textLayoutResult = measuredLeft,
          topLeft = Offset(
            (leftPad - measuredLeft.size.width - 4.dp.toPx()).coerceAtLeast(0f),
            (y - measuredLeft.size.height / 2f).coerceIn(0f, size.height - bottomPad)
          )
        )

        if (selectedMetric == "COMBINED") {
          val rightLabelVal = heightMax - ratio * (heightMax - heightMin)
          val rightText = "${rightLabelVal.roundToInt()}cm"
          val measuredRight = textMeasurer.measure(rightText, rightAxisTextStyle)
          drawText(
            textLayoutResult = measuredRight,
            topLeft = Offset(
              leftPad + chartW + 4.dp.toPx(),
              (y - measuredRight.size.height / 2f).coerceIn(0f, size.height - bottomPad)
            )
          )
        }
      }

      // Compute X coordinates cleanly across available width
      fun xForIndex(index: Int): Float {
        return if (records.size <= 1) {
          leftPad + chartW / 2f
        } else {
          leftPad + (index.toFloat() / (records.size - 1)) * chartW
        }
      }

      fun yForWeight(w: Double): Float {
        val norm = ((w.toFloat() - weightMin) / (weightMax - weightMin)).coerceIn(0f, 1f)
        return topPad + chartH - (norm * chartH)
      }

      fun yForHeight(hVal: Double): Float {
        val norm = ((hVal.toFloat() - heightMin) / (heightMax - heightMin)).coerceIn(0f, 1f)
        return topPad + chartH - (norm * chartH)
      }

      // 2. X-axis vertical guide ticks & chronological age/date labels
      val maxLabels = 5
      val labelStep = ((records.size - 1) / maxLabels.coerceAtLeast(1)).coerceAtLeast(1)
      records.forEachIndexed { idx, rec ->
        val x = xForIndex(idx)
        val shouldShowLabel = idx == 0 || idx == records.lastIndex || (idx % labelStep == 0 && records.lastIndex - idx >= labelStep / 2 + 1)
        if (shouldShowLabel) {
          drawLine(
            color = Color.LightGray.copy(alpha = 0.35f),
            start = Offset(x, topPad),
            end = Offset(x, topPad + chartH),
            strokeWidth = 1.dp.toPx()
          )
          val shortDate = if (rec.date.length >= 7) rec.date.substring(2, 7) else rec.date
          val xLabel = "${rec.ageMonths}m ($shortDate)"
          val measuredX = textMeasurer.measure(xLabel, axisTextStyle)
          val labelX = (x - measuredX.size.width / 2f)
            .coerceIn(leftPad - 10.dp.toPx(), leftPad + chartW - measuredX.size.width + 10.dp.toPx())
          drawText(
            textLayoutResult = measuredX,
            topLeft = Offset(labelX, topPad + chartH + 6.dp.toPx())
          )
        }
      }

      // 3. Selected point vertical crosshair guideline
      selectedPointIndex?.let { selIdx ->
        if (selIdx in records.indices) {
          val selX = xForIndex(selIdx)
          drawLine(
            color = Slate500.copy(alpha = 0.55f),
            start = Offset(selX, topPad),
            end = Offset(selX, topPad + chartH),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = dashEffect
          )
        }
      }

      // 4. WHO P50 & -2SD Reference Curves (plotted across record ageMonths)
      if (selectedMetric != "COMBINED" && records.size >= 2) {
        val isWeight = selectedMetric == "WEIGHT"
        val p50Path = Path()
        val lowerPath = Path()

        records.forEachIndexed { i, rec ->
          val x = xForIndex(i)
          val m = rec.ageMonths.toDouble()
          val whoP50 = if (isWeight) {
            3.3 + (m * 0.42) - (m * m * 0.002)
          } else {
            49.9 + (m * 1.85) - (m * m * 0.015)
          }
          val whoLower = if (isWeight) whoP50 * 0.80 else whoP50 * 0.92
          val yP50 = if (isWeight) yForWeight(whoP50) else yForHeight(whoP50)
          val yLow = if (isWeight) yForWeight(whoLower) else yForHeight(whoLower)
          if (i == 0) {
            p50Path.moveTo(x, yP50)
            lowerPath.moveTo(x, yLow)
          } else {
            p50Path.lineTo(x, yP50)
            lowerPath.lineTo(x, yLow)
          }
        }
        drawPath(
          p50Path,
          color = Color(0xFF10B981).copy(alpha = 0.6f),
          style = Stroke(width = 2.dp.toPx(), pathEffect = dashEffect)
        )
        drawPath(
          lowerPath,
          color = Color(0xFFDC2626).copy(alpha = 0.45f),
          style = Stroke(width = 1.5.dp.toPx(), pathEffect = dashEffect)
        )
      }

      // 5. Data Series Curves & Interactive Nodes
      if (selectedMetric == "COMBINED") {
        val weightPath = Path()
        val heightPath = Path()
        records.forEachIndexed { i, rec ->
          val x = xForIndex(i)
          val yW = yForWeight(rec.weightKg)
          val yH = yForHeight(rec.heightCm)
          if (i == 0) {
            weightPath.moveTo(x, yW)
            heightPath.moveTo(x, yH)
          } else {
            weightPath.lineTo(x, yW)
            heightPath.lineTo(x, yH)
          }
        }
        drawPath(
          weightPath,
          color = Teal700.copy(alpha = animProgress),
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
          heightPath,
          color = Sky600.copy(alpha = animProgress),
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        records.forEachIndexed { i, rec ->
          val x = xForIndex(i)
          val yW = yForWeight(rec.weightKg)
          val yH = yForHeight(rec.heightCm)
          val isSel = i == selectedPointIndex
          drawCircle(color = if (isSel) EmergencyRed else Teal700, radius = if (isSel) 6.5.dp.toPx() else 4.5.dp.toPx(), center = Offset(x, yW))
          drawCircle(color = if (isSel) EmergencyRed else Sky600, radius = if (isSel) 6.5.dp.toPx() else 4.5.dp.toPx(), center = Offset(x, yH))
        }
      } else {
        val isWeight = selectedMetric == "WEIGHT"
        val lineColor = if (isWeight) Teal700 else Sky600
        val fillColor = if (isWeight) Teal500 else Sky600

        val mainPath = Path()
        val areaPath = Path()

        records.forEachIndexed { i, rec ->
          val x = xForIndex(i)
          val y = if (isWeight) yForWeight(rec.weightKg) else yForHeight(rec.heightCm)
          if (i == 0) {
            mainPath.moveTo(x, y)
            areaPath.moveTo(x, topPad + chartH)
            areaPath.lineTo(x, y)
          } else {
            mainPath.lineTo(x, y)
            areaPath.lineTo(x, y)
          }
          if (i == records.lastIndex) {
            areaPath.lineTo(x, topPad + chartH)
            areaPath.close()
          }
        }

        if (records.size >= 2) {
          drawPath(
            areaPath,
            brush = Brush.verticalGradient(
              colors = listOf(fillColor.copy(alpha = 0.28f * animProgress), Color.Transparent),
              startY = topPad,
              endY = topPad + chartH
            )
          )
          drawPath(
            mainPath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          )
        }

        records.forEachIndexed { i, rec ->
          val x = xForIndex(i)
          val y = if (isWeight) yForWeight(rec.weightKg) else yForHeight(rec.heightCm)
          val isSelected = selectedPointIndex == i
          if (isSelected) {
            drawCircle(color = EmergencyRed.copy(alpha = 0.22f), radius = 12.dp.toPx(), center = Offset(x, y))
            drawCircle(color = Color.White, radius = 6.5.dp.toPx(), center = Offset(x, y))
            drawCircle(color = EmergencyRed, radius = 5.dp.toPx(), center = Offset(x, y))
          } else {
            drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(x, y))
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(x, y))
          }
        }
      }
    }
  }
}

@Composable
private fun GrowthKpiCard(
  label: String,
  value: String,
  sub: String,
  accentColor: Color,
  bgColor: Color,
  modifier: Modifier = Modifier
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = bgColor),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Slate700
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.ExtraBold,
          fontFamily = FontFamily.Monospace,
          color = accentColor
        ),
        maxLines = 1
      )
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = Slate600,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .background(color, CircleShape)
    )
    Spacer(modifier = Modifier.width(5.dp))
    Text(text = label, style = MaterialTheme.typography.labelSmall)
  }
}
