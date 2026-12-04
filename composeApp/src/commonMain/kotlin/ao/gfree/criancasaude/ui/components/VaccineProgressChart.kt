package ao.gfree.criancasaude.ui.components

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.domain.VaccineRecord
import ao.gfree.criancasaude.ui.theme.*

data class AgeCohortProgress(
  val ageMonths: Int,
  val label: String,
  val totalVaccines: Int,
  val completedVaccines: Int,
  val vaccines: List<VaccineRecord>
) {
  val completionRate: Float = if (totalVaccines > 0) completedVaccines.toFloat() / totalVaccines else 0f
  val percentageInt: Int = (completionRate * 100).toInt()
}

@Composable
fun VaccineProgressChart(
  vaccines: List<VaccineRecord>,
  modifier: Modifier = Modifier
) {
  var selectedCohortAge by remember { mutableStateOf<Int?>(null) }
  var chartMode by remember { mutableStateOf(0) } // 0: Barras por Idade, 1: Curva Cumulativa

  // Group vaccines into standard PAV milestones: 0, 2, 3, 4, 9, 12, 15, 18 months
  val milestoneAges = listOf(
    0 to "0m (Nasc.)",
    2 to "2 meses",
    3 to "3 meses",
    4 to "4 meses",
    9 to "9 meses",
    12 to "12 meses",
    15 to "15 meses",
    18 to "18 meses"
  )

  val cohorts = remember(vaccines) {
    milestoneAges.map { (age, label) ->
      val matchingVacs = vaccines.filter { it.targetAgeMonths == age }
      val completed = matchingVacs.count { it.status == "COMPLETED" }
      AgeCohortProgress(
        ageMonths = age,
        label = label,
        totalVaccines = matchingVacs.size,
        completedVaccines = completed,
        vaccines = matchingVacs
      )
    }
  }

  val totalCompleted = vaccines.count { it.status == "COMPLETED" }
  val totalAll = vaccines.size
  val totalPercent = if (totalAll > 0) (totalCompleted * 100) / totalAll else 0

  val selectedCohort = cohorts.find { it.ageMonths == selectedCohortAge }

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header with title and mode toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = CircleShape,
            color = Teal700,
            modifier = Modifier.size(34.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                Icons.Default.BarChart,
                contentDescription = "Gráfico",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "Progresso Gráfico das Vacinas",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = "Histórico e adesão por mês/idade (PAV)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (totalPercent >= 80) SuccessGreenContainer else Teal100
        ) {
          Text(
            text = "$totalPercent% Total",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              color = if (totalPercent >= 80) SuccessGreen else Teal900
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }
      }

      // Mode Switcher: Barras vs Curva Cumulativa
      TabRow(
        selectedTabIndex = chartMode,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        contentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
      ) {
        Tab(
          selected = chartMode == 0,
          onClick = { chartMode = 0 },
          text = { Text("Barras por Idade", fontSize = 12.sp, fontWeight = if (chartMode == 0) FontWeight.Bold else FontWeight.Normal) }
        )
        Tab(
          selected = chartMode == 1,
          onClick = { chartMode = 1 },
          text = { Text("Curva Cumulativa", fontSize = 12.sp, fontWeight = if (chartMode == 1) FontWeight.Bold else FontWeight.Normal) }
        )
      }

      if (chartMode == 0) {
        // 1. Interactive Bar Chart (D3 / Recharts equivalent in native Compose)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Toque numa barra para ver os detalhes da idade:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          // Bar Chart Canvas
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(170.dp)
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
              .padding(horizontal = 8.dp, vertical = 12.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val width = size.width
              val height = size.height
              val bottomY = height - 26f
              val chartHeight = bottomY - 20f

              // Draw horizontal guideline at 100% and 50%
              drawLine(
                color = Color.LightGray.copy(alpha = 0.5f),
                start = Offset(0f, 20f),
                end = Offset(width, 20f),
                strokeWidth = 1f
              )
              drawLine(
                color = Color.LightGray.copy(alpha = 0.35f),
                start = Offset(0f, 20f + chartHeight / 2f),
                end = Offset(width, 20f + chartHeight / 2f),
                strokeWidth = 1f
              )

              val count = cohorts.size
              val barGroupWidth = width / count
              val barWidth = (barGroupWidth * 0.52f).coerceAtMost(28f)

              cohorts.forEachIndexed { index, cohort ->
                val centerX = barGroupWidth * index + barGroupWidth / 2f
                val left = centerX - barWidth / 2f

                val isSelected = cohort.ageMonths == selectedCohortAge

                // Background track for 100%
                drawRoundRect(
                  color = if (isSelected) Teal100 else Color(0xFFE2E8F0),
                  topLeft = Offset(left, 20f),
                  size = Size(barWidth, chartHeight),
                  cornerRadius = CornerRadius(6f, 6f)
                )

                // Fill bar for completed rate
                val fillHeight = chartHeight * cohort.completionRate
                val fillTop = bottomY - fillHeight

                if (cohort.totalVaccines > 0) {
                  val barColor = when {
                    cohort.completionRate >= 1.0f -> Color(0xFF16A34A) // Green 600
                    cohort.completionRate > 0f -> Color(0xFF0D9488) // Teal 600
                    else -> Color(0xFF94A3B8) // Slate 400
                  }

                  drawRoundRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(barColor.copy(alpha = 0.85f), barColor)
                    ),
                    topLeft = Offset(left, fillTop),
                    size = Size(barWidth, fillHeight),
                    cornerRadius = CornerRadius(6f, 6f)
                  )

                  // Selection halo
                  if (isSelected) {
                    drawRoundRect(
                      color = Teal800,
                      topLeft = Offset(left - 2f, 18f),
                      size = Size(barWidth + 4f, chartHeight + 4f),
                      cornerRadius = CornerRadius(8f, 8f),
                      style = Stroke(width = 2.5f)
                    )
                  }
                }
              }
            }

            // Interactive Clickable Columns Overlay
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              cohorts.forEach { cohort ->
                val isSelected = cohort.ageMonths == selectedCohortAge
                Column(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable {
                      selectedCohortAge = if (selectedCohortAge == cohort.ageMonths) null else cohort.ageMonths
                    },
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.SpaceBetween
                ) {
                  // Percentage top label
                  Text(
                    text = "${cohort.percentageInt}%",
                    fontSize = 9.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (cohort.percentageInt >= 100) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurfaceVariant
                  )

                  Spacer(modifier = Modifier.weight(1f))

                  // Age label at bottom
                  Text(
                    text = "${cohort.ageMonths}m",
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                  )
                }
              }
            }
          }
        }
      } else {
        // 2. Cumulative Coverage Area Curve (Recharts/D3 spline equivalent)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Evolução percentual acumulada ao longo do crescimento:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(170.dp)
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
              .padding(horizontal = 14.dp, vertical = 12.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val width = size.width
              val height = size.height
              val bottomY = height - 20f
              val chartHeight = bottomY - 20f

              // Grid lines at 100%, 75%, 50%, 25%
              listOf(1.0f, 0.75f, 0.5f, 0.25f).forEach { fraction ->
                val y = bottomY - chartHeight * fraction
                drawLine(
                  color = Color.LightGray.copy(alpha = 0.35f),
                  start = Offset(0f, y),
                  end = Offset(width, y),
                  strokeWidth = 1f
                )
              }

              // Compute cumulative progress points
              var cumCompleted = 0
              var cumTotal = 0
              val points = cohorts.mapIndexed { index, c ->
                cumCompleted += c.completedVaccines
                cumTotal += c.totalVaccines
                val rate = if (cumTotal > 0) cumCompleted.toFloat() / cumTotal else 0f
                val x = if (cohorts.size > 1) (width / (cohorts.size - 1)) * index else 0f
                val y = bottomY - (chartHeight * rate)
                Offset(x, y)
              }

              // Draw filled area gradient below curve
              if (points.isNotEmpty()) {
                val areaPath = Path().apply {
                  moveTo(points.first().x, bottomY)
                  points.forEach { lineTo(it.x, it.y) }
                  lineTo(points.last().x, bottomY)
                  close()
                }

                drawPath(
                  path = areaPath,
                  brush = Brush.verticalGradient(
                    colors = listOf(Teal700.copy(alpha = 0.3f), Teal700.copy(alpha = 0.02f)),
                    startY = 20f,
                    endY = bottomY
                  )
                )

                // Draw curve stroke
                val strokePath = Path().apply {
                  moveTo(points.first().x, points.first().y)
                  points.drop(1).forEach { lineTo(it.x, it.y) }
                }

                drawPath(
                  path = strokePath,
                  color = Teal700,
                  style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Draw dots at data points
                points.forEachIndexed { i, pt ->
                  val isDone = cohorts[i].completionRate >= 1.0f
                  drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = pt
                  )
                  drawCircle(
                    color = if (isDone) Color(0xFF16A34A) else Teal700,
                    radius = 3.5.dp.toPx(),
                    center = pt
                  )
                }
              }
            }
          }
        }
      }

      // Selected Age Cohort Drill-Down Card
      if (selectedCohort != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Teal100.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, Teal700.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Vacinas aos ${selectedCohort.label}:",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Teal900
              )
              Text(
                text = "${selectedCohort.completedVaccines} de ${selectedCohort.totalVaccines} administradas (${selectedCohort.percentageInt}%)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selectedCohort.percentageInt == 100) Color(0xFF15803D) else Teal800
              )
            }

            if (selectedCohort.vaccines.isEmpty()) {
              Text("Nenhuma vacina agendada para esta idade.", style = MaterialTheme.typography.bodySmall, color = Slate600)
            } else {
              selectedCohort.vaccines.forEach { vac ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                  ) {
                    Icon(
                      imageVector = if (vac.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Default.Schedule,
                      contentDescription = null,
                      tint = if (vac.status == "COMPLETED") Color(0xFF16A34A) else Sky600,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = "${vac.vaccineName} (${vac.doseLabel})",
                      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                      color = Slate900
                    )
                  }

                  Text(
                    text = if (vac.status == "COMPLETED") "Admin: ${vac.administeredDate}" else "Prev: ${vac.scheduledDate.ifBlank { "A agendar" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (vac.status == "COMPLETED") Color(0xFF15803D) else Slate600
                  )
                }
              }
            }
          }
        }
      }

      // Legend Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(10.dp).background(Color(0xFF16A34A), CircleShape))
          Spacer(modifier = Modifier.width(4.dp))
          Text("100% Concluído", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(10.dp).background(Teal700, CircleShape))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Em Progresso", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(10.dp).background(Color(0xFFE2E8F0), CircleShape))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Próximas Doses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}
