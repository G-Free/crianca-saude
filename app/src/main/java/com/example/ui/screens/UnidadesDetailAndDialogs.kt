package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.theme.*
import kotlin.math.hypot

fun openMapsDirections(context: Context, latitude: Double, longitude: Double, label: String) {
  try {
    val encodedLabel = Uri.encode(label)
    val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
    val intent = Intent(Intent.ACTION_VIEW, geoUri)
    context.startActivity(intent)
  } catch (e: Exception) {
    try {
      val webUri = Uri.parse("https://maps.google.com/?q=$latitude,$longitude")
      context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    } catch (_: Exception) {
      Toast.makeText(context, "Coordenadas GPS: $latitude, $longitude ($label)", Toast.LENGTH_LONG).show()
    }
  }
}

fun openWhatsAppChat(context: Context, rawPhone: String, facilityName: String) {
  val digits = rawPhone.filter { it.isDigit() }
  if (digits.isBlank()) {
    Toast.makeText(context, "Número de WhatsApp indisponível.", Toast.LENGTH_SHORT).show()
    return
  }
  try {
    val msg = Uri.encode("Olá! Gostaria de confirmar horários e serviços pediátricos em $facilityName (via Crescer+ Saúde).")
    val uri = Uri.parse("https://wa.me/$digits?text=$msg")
    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
  } catch (_: Exception) {
    Toast.makeText(context, "WhatsApp não encontrado. Use o telefone: $rawPhone", Toast.LENGTH_LONG).show()
  }
}

fun categoryPinColor(facility: HealthDirectoryFacility): Color = when {
  facility.hasPediatricEmergency || facility.category == "HOSPITAL" -> EmergencyRed
  facility.category == "VACCINATION_POST" || facility.category == "HEALTH_CENTER" -> Emerald600
  facility.category == "LAB" -> Teal600
  facility.category == "PHARMACY" -> Amber600
  else -> Blue600
}

fun categoryShortLabel(category: String): String = when (category) {
  "VACCINATION_POST" -> "Vacinação"
  "HEALTH_CENTER" -> "Centro de Saúde"
  "CLINIC" -> "Clínica"
  "HOSPITAL" -> "Hospital"
  "PEDIATRIC_EMERGENCY" -> "Urgência"
  "PEDIATRICIAN" -> "Pediatra"
  "LAB" -> "Laboratório"
  "PHARMACY" -> "Farmácia"
  else -> "Unidade"
}

@Composable
fun VerificationBadgeChip(status: FacilityVerificationStatus, isIllustrative: Boolean = false) {
  val (bg, fg, icon, text) = when {
    isIllustrative -> QuadInfo(Amber100, Amber700, Icons.Default.Info, "Modelo Ilustrativo")
    status == FacilityVerificationStatus.VERIFIED -> QuadInfo(Emerald100, Emerald800, Icons.Default.Verified, "Informação verificada")
    status == FacilityVerificationStatus.PENDING_VALIDATION -> QuadInfo(Sky100, Sky700, Icons.Default.HourglassTop, "Pendente de validação")
    status == FacilityVerificationStatus.OUTDATED -> QuadInfo(Amber100, Amber700, Icons.Default.Warning, "Desactualizada • Confirmar")
    else -> QuadInfo(EmergencyRedContainer, EmergencyRedText, Icons.Default.Block, "Inactiva")
  }
  Surface(shape = RoundedCornerShape(8.dp), color = bg) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
      Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
    }
  }
}

private data class QuadInfo(
  val bg: Color,
  val fg: Color,
  val icon: androidx.compose.ui.graphics.vector.ImageVector,
  val text: String
)

@Composable
fun UnidadesGeoMapView(
  facilities: List<HealthDirectoryFacility>,
  userReferencePoint: Pair<Double, Double>?,
  userReferenceLabel: String,
  favoriteIds: Set<String>,
  onOpenDetails: (HealthDirectoryFacility) -> Unit,
  onToggleFavorite: (String) -> Unit
) {
  val context = LocalContext.current
  var selectedFacilityId by remember(facilities) {
    mutableStateOf(facilities.firstOrNull()?.id)
  }
  val selectedFacility = facilities.firstOrNull { it.id == selectedFacilityId } ?: facilities.firstOrNull()
  var canvasSize by remember { mutableStateOf(IntSize.Zero) }

  // Compute bounding box from shown facilities + user point
  val pointsLat = facilities.map { it.latitude } + listOfNotNull(userReferencePoint?.first)
  val pointsLon = facilities.map { it.longitude } + listOfNotNull(userReferencePoint?.second)
  val minLat = (pointsLat.minOrNull() ?: -9.05) - 0.03
  val maxLat = (pointsLat.maxOrNull() ?: -8.75) + 0.03
  val minLon = (pointsLon.minOrNull() ?: 13.15) - 0.03
  val maxLon = (pointsLon.maxOrNull() ?: 13.40) + 0.03
  val latSpan = (maxLat - minLat).coerceAtLeast(0.05)
  val lonSpan = (maxLon - minLon).coerceAtLeast(0.05)

  fun toCanvasOffset(lat: Double, lon: Double, w: Float, h: Float): Offset {
    val pad = 44f
    val usableW = (w - pad * 2).coerceAtLeast(10f)
    val usableH = (h - pad * 2).coerceAtLeast(10f)
    val nx = ((lon - minLon) / lonSpan).toFloat().coerceIn(0f, 1f)
    val ny = (1f - ((lat - minLat) / latSpan).toFloat()).coerceIn(0f, 1f)
    return Offset(pad + nx * usableW, pad + ny * usableH)
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .height(310.dp)
        .testTag("unidades_map_canvas_card"),
      shape = RoundedCornerShape(18.dp),
      border = BorderStroke(1.dp, Blue100),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(facilities, canvasSize) {
              detectTapGestures { tapOffset ->
                val w = canvasSize.width.toFloat()
                val h = canvasSize.height.toFloat()
                if (w <= 0f || h <= 0f) return@detectTapGestures
                var bestId: String? = null
                var bestDist = Float.MAX_VALUE
                facilities.forEach { fac ->
                  val pos = toCanvasOffset(fac.latitude, fac.longitude, w, h)
                  val d = hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                  if (d < 64f && d < bestDist) {
                    bestDist = d
                    bestId = fac.id
                  }
                }
                if (bestId != null) {
                  selectedFacilityId = bestId
                }
              }
            }
        ) {
          val w = size.width
          val h = size.height
          // Soft map terrain gradient
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFEAF3FB), Color(0xFFF3F8F5), Color(0xFFEBF2FA))
            )
          )

          // Coastal accent on west edge (Atlantic ocean cue for Angola)
          drawRect(
            color = Color(0xFFBAE6FD).copy(alpha = 0.45f),
            topLeft = Offset.Zero,
            size = androidx.compose.ui.geometry.Size(w * 0.11f, h)
          )

          // Geographic grid lines
          val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
          for (i in 1..4) {
            val gx = w * (i / 5f)
            val gy = h * (i / 5f)
            drawLine(Slate300.copy(alpha = 0.55f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.5f, pathEffect = dash)
            drawLine(Slate300.copy(alpha = 0.55f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1.5f, pathEffect = dash)
          }

          // Proximity ring around user point
          if (userReferencePoint != null) {
            val uPos = toCanvasOffset(userReferencePoint.first, userReferencePoint.second, w, h)
            drawCircle(
              color = Blue500.copy(alpha = 0.12f),
              radius = 68f,
              center = uPos
            )
            drawCircle(
              color = Blue700.copy(alpha = 0.35f),
              radius = 68f,
              center = uPos,
              style = Stroke(width = 2f, pathEffect = dash)
            )
            // User marker
            drawCircle(color = Color.White, radius = 15f, center = uPos)
            drawCircle(color = Blue700, radius = 10f, center = uPos)
          }

          // Draw facility pins
          facilities.forEach { fac ->
            val pos = toCanvasOffset(fac.latitude, fac.longitude, w, h)
            val isSelected = fac.id == selectedFacility?.id
            val pinColor = categoryPinColor(fac)
            val pinRadius = if (isSelected) 22f else 15f
            if (isSelected) {
              drawCircle(color = pinColor.copy(alpha = 0.25f), radius = 34f, center = pos)
            }
            drawCircle(color = Color.White, radius = pinRadius + 4f, center = pos)
            drawCircle(color = pinColor, radius = pinRadius, center = pos)
            if (fac.id in favoriteIds) {
              drawCircle(color = Amber600, radius = 5f, center = Offset(pos.x + pinRadius * 0.7f, pos.y - pinRadius * 0.7f))
            }
          }
        }

        // Map top overlay header
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.White.copy(alpha = 0.92f),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(10.dp),
          shadowElevation = 2.dp
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Default.MyLocation, contentDescription = null, tint = Blue700, modifier = Modifier.size(14.dp))
            Text(
              text = "Ref: $userReferenceLabel (${facilities.size} unidades)",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = Slate900
            )
          }
        }

        // Legend pills
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.White.copy(alpha = 0.92f),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(10.dp),
          shadowElevation = 2.dp
        ) {
          Row(
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            LegendDot(Emerald600, "Vacinação/CS")
            LegendDot(EmergencyRed, "Hospital/Urg.")
            LegendDot(Blue600, "Clínica")
            LegendDot(Blue700, "Você")
          }
        }
      }
    }

    // Selected pin preview card
    if (selectedFacility != null) {
      val distKm = userReferencePoint?.let {
        calculateDistanceKm(it.first, it.second, selectedFacility.latitude, selectedFacility.longitude)
      }
      val isFav = selectedFacility.id in favoriteIds
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onOpenDetails(selectedFacility) }
          .testTag("map_selected_facility_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, categoryPinColor(selectedFacility).copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = selectedFacility.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Slate900
              )
              Text(
                text = "${selectedFacility.establishmentTypeLabel.ifBlank { categoryShortLabel(selectedFacility.category) }} • ${selectedFacility.provinceCity}",
                style = MaterialTheme.typography.labelSmall,
                color = Sky700
              )
            }
            if (distKm != null) {
              Surface(shape = RoundedCornerShape(8.dp), color = Blue50) {
                Text(
                  text = formatDistanceKm(distKm),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = Blue700,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            VerificationBadgeChip(selectedFacility.verificationStatus, selectedFacility.isIllustrative)
            Text(
              text = selectedFacility.hours,
              style = MaterialTheme.typography.labelSmall,
              color = Slate600,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = { dialPhoneNumber(context, selectedFacility.phone) },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Ligar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
              onClick = {
                openMapsDirections(context, selectedFacility.latitude, selectedFacility.longitude, selectedFacility.name)
              },
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Chegar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            IconButton(
              onClick = { onToggleFavorite(selectedFacility.id) },
              modifier = Modifier
                .size(38.dp)
                .background(if (isFav) Amber100 else Slate100, RoundedCornerShape(10.dp))
            ) {
              Icon(
                imageVector = if (isFav) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = "Guardar favorito",
                tint = if (isFav) Amber700 else Slate600
              )
            }

            FilledTonalButton(
              onClick = { onOpenDetails(selectedFacility) },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              shape = RoundedCornerShape(10.dp)
            ) {
              Text("Ficha", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
    Text(label, fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Medium)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityDetailModal(
  facility: HealthDirectoryFacility,
  isFavorite: Boolean,
  distanceKm: Double?,
  activeRole: UserRole,
  onDismiss: () -> Unit,
  onToggleFavorite: () -> Unit,
  onReportIncorrectInfo: (fieldReported: String, details: String) -> Unit,
  onUpdateVerificationStatus: (FacilityVerificationStatus, String) -> Unit
) {
  BackHandler { onDismiss() }
  val context = LocalContext.current
  var showReportDialog by remember { mutableStateOf(false) }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background
  ) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = {
            Column {
              Text(
                text = "Ficha da Unidade",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = facility.establishmentTypeLabel.ifBlank { categoryShortLabel(facility.category) },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          },
          navigationIcon = {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("facility_detail_back")
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
          },
          actions = {
            IconButton(
              onClick = onToggleFavorite,
              modifier = Modifier.testTag("facility_detail_favorite")
            ) {
              Icon(
                imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = "Guardar favorito",
                tint = if (isFavorite) Amber600 else Slate600
              )
            }
          }
        )
      }
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Header Identity Card
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, Blue100)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              VerificationBadgeChip(facility.verificationStatus, facility.isIllustrative)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (facility.sector == FacilitySector.PUBLIC) Blue50 else Teal100
              ) {
                Text(
                  text = facility.sector.labelPt,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (facility.sector == FacilitySector.PUBLIC) Blue700 else Teal800,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }

            Text(
              text = facility.name,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = Slate900
            )
            if (facility.description.isNotBlank()) {
              Text(facility.description, style = MaterialTheme.typography.bodySmall, color = Slate600)
            }

            if (facility.hasPediatricEmergency) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = EmergencyRedContainer
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(Icons.Default.Emergency, contentDescription = null, tint = EmergencyRedText, modifier = Modifier.size(16.dp))
                  Text(
                    text = "Urgência Pediátrica Disponível",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmergencyRedText
                  )
                }
              }
            }

            // Verification / Disclaimer Notice
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (facility.verificationStatus == FacilityVerificationStatus.OUTDATED || facility.isIllustrative) {
                Amber100
              } else Slate100
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = "Contactos e dados sujeitos a confirmação",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (facility.verificationStatus == FacilityVerificationStatus.OUTDATED || facility.isIllustrative) Amber700 else Slate800
                )
                Text(
                  text = "Última confirmação: ${facility.lastConfirmedDate} • Origem: ${facility.dataSource}",
                  fontSize = 10.sp,
                  color = Slate700
                )
                if (facility.verificationNote.isNotBlank()) {
                  Text(facility.verificationNote, fontSize = 10.sp, color = Amber700, fontWeight = FontWeight.Medium)
                }
              }
            }
          }
        }

        // 3+ Quick Actions Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = { dialPhoneNumber(context, facility.phone) },
            modifier = Modifier
              .weight(1f)
              .testTag("detail_action_call"),
            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ligar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }

          Button(
            onClick = { openMapsDirections(context, facility.latitude, facility.longitude, facility.name) },
            modifier = Modifier
              .weight(1f)
              .testTag("detail_action_directions"),
            colors = ButtonDefaults.buttonColors(containerColor = Blue600),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Como chegar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }

          OutlinedButton(
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("detail_action_favorite"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = if (isFavorite) Amber100 else Color.Transparent,
              contentColor = if (isFavorite) Amber700 else Slate700
            )
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
              contentDescription = "Favorito",
              modifier = Modifier.size(18.dp)
            )
          }
        }

        if (facility.whatsapp.isNotBlank()) {
          OutlinedButton(
            onClick = { openWhatsAppChat(context, facility.whatsapp, facility.name) },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("detail_action_whatsapp"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Emerald600)
          ) {
            Icon(Icons.Default.Chat, contentDescription = null, tint = Emerald700, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Confirmar via WhatsApp (${facility.whatsapp})", color = Emerald800, fontWeight = FontWeight.Bold)
          }
        }

        // Location & Contacts Card
        DetailInfoCard(title = "Localização e Contactos", icon = Icons.Default.LocationOn) {
          DetailRow("Província / Município", "${facility.province} • ${facility.municipality}")
          if (facility.neighborhood.isNotBlank()) {
            DetailRow("Bairro / Zona", facility.neighborhood)
          }
          DetailRow("Endereço completo", facility.address)
          DetailRow(
            "Localização GPS",
            String.format(java.util.Locale.US, "%.4f, %.4f", facility.latitude, facility.longitude) +
              (distanceKm?.let { " (${formatDistanceKm(it)} da referência)" } ?: "")
          )
          DetailRow("Telefone principal", facility.phone.ifBlank { "Não disponibilizado" })
          if (facility.altPhone.isNotBlank()) {
            DetailRow("Contacto alternativo", facility.altPhone)
          }
          if (facility.email.isNotBlank()) {
            DetailRow("E-mail", facility.email)
          }
        }

        // Schedules & Pediatrics Card
        DetailInfoCard(title = "Horários e Serviços Pediátricos", icon = Icons.Default.MedicalServices) {
          DetailRow("Horário geral", facility.hours)
          DetailRow("Atendimento", "${facility.sector.labelPt} • ${if (facility.acceptsInsurance) "Aceita seguros / convénios" else "Sem convénio de seguro"}")
          DetailRow("Urgência pediátrica", if (facility.hasPediatricEmergency) "Sim (24h / Banco de Urgência)" else "Não possui urgência pediátrica")
          if (facility.consultationDaysHours.isNotBlank()) {
            DetailRow("Dias e horários das consultas", facility.consultationDaysHours)
          }
          if (facility.services.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Serviços disponíveis:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate700)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              facility.services.forEach { srv ->
                AssistChip(
                  onClick = {},
                  label = { Text(srv, fontSize = 11.sp) }
                )
              }
            }
          }
          if (facility.serviceConditions.isNotBlank()) {
            DetailRow("Condições de atendimento", facility.serviceConditions)
          }
        }

        // Vaccination Sessions & Confirmed Vaccines
        if (facility.vaccinationDaysHours.isNotBlank() || facility.confirmedVaccines.isNotEmpty() || facility.vaccinationSessions.isNotEmpty()) {
          DetailInfoCard(title = "Sessões de Vacinação (PAV)", icon = Icons.Default.Vaccines) {
            if (facility.vaccinationDaysHours.isNotBlank()) {
              DetailRow("Dias e horários de vacinação", facility.vaccinationDaysHours)
            }
            if (facility.confirmedVaccines.isNotEmpty()) {
              Text(
                text = "Vacinas referenciadas (${if (facility.verificationStatus == FacilityVerificationStatus.VERIFIED && !facility.isIllustrative) "confirmar estoque diário" else "pendente de confirmação"}):",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Slate700
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                facility.confirmedVaccines.forEach { vac ->
                  Surface(shape = RoundedCornerShape(8.dp), color = Emerald50, border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f))) {
                    Text(vac, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald800, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                  }
                }
              }
            }
            facility.vaccinationSessions.forEach { session ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Sky100.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(session.vaccineNameOrCode, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sky700)
                  Text("${session.daysLabel} • ${session.hoursLabel}", fontSize = 11.sp, color = Slate900)
                  if (session.campaignNote.isNotBlank()) {
                    Text(session.campaignNote, fontSize = 10.sp, color = Slate600)
                  }
                }
              }
            }
          }
        }

        // Editorial Governance & Report Incorrect Info
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = { showReportDialog = true },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("report_incorrect_info_button"),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = Amber700)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Reportar informação incorrecta", color = Amber700, fontWeight = FontWeight.Bold)
            }

            if (activeRole == UserRole.ADMIN || activeRole == UserRole.PEDIATRICIAN || activeRole == UserRole.NURSE) {
              HorizontalDivider()
              Text(
                text = "Validação Editorial (${activeRole.titlePt})",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Slate800
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                FacilityVerificationStatus.entries.forEach { st ->
                  FilterChip(
                    selected = facility.verificationStatus == st,
                    onClick = { onUpdateVerificationStatus(st, "Actualizado por ${activeRole.titlePt}") },
                    label = { Text(st.labelPt, fontSize = 10.sp) }
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showReportDialog) {
    ReportIncorrectInfoDialog(
      facilityName = facility.name,
      onDismiss = { showReportDialog = false },
      onSubmit = { field, details ->
        onReportIncorrectInfo(field, details)
        showReportDialog = false
        Toast.makeText(context, "Reporte registado para revisão. Obrigado!", Toast.LENGTH_LONG).show()
      }
    )
  }
}

@Composable
private fun DetailInfoCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  content: @Composable ColumnScope.() -> Unit
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = Blue700, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Slate900)
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
      content()
    }
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate500)
    Text(value, fontSize = 13.sp, color = Slate900)
  }
}

@Composable
fun ReportIncorrectInfoDialog(
  facilityName: String,
  onDismiss: () -> Unit,
  onSubmit: (fieldReported: String, details: String) -> Unit
) {
  var selectedField by remember { mutableStateOf("Telefone / WhatsApp") }
  var details by remember { mutableStateOf("") }
  val fields = listOf("Telefone / WhatsApp", "Horário de atendimento", "Vacinas disponíveis", "Endereço / GPS", "Unidade encerrada")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Reportar Informação Incorrecta", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(facilityName, style = MaterialTheme.typography.labelMedium, color = Blue700)
        Text("Qual dado precisa de actualização?", style = MaterialTheme.typography.labelSmall)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          fields.forEach { f ->
            FilterChip(
              selected = selectedField == f,
              onClick = { selectedField = f },
              label = { Text(f, fontSize = 10.sp) }
            )
          }
        }
        OutlinedTextField(
          value = details,
          onValueChange = { details = it },
          label = { Text("Descreva a correcção observada") },
          placeholder = { Text("Ex: Novo número ou horário de vacinação") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSubmit(selectedField, details.ifBlank { "Solicitada revisão pela família." })
        }
      ) {
        Text("Enviar Reporte")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    }
  )
}

@Composable
fun AddHealthFacilityDialog(
  onDismiss: () -> Unit,
  onAdd: (HealthDirectoryFacility) -> Unit
) {
  var name by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("VACCINATION_POST") }
  var province by remember { mutableStateOf("Luanda") }
  var municipality by remember { mutableStateOf("Rangel") }
  var neighborhood by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("+244 923 ") }
  var whatsapp by remember { mutableStateOf("") }
  var vaccinationHours by remember { mutableStateOf("Seg–Sex 08:00–14:00") }
  var sector by remember { mutableStateOf(FacilitySector.PUBLIC) }
  var hasEmergency by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Registar Nova Unidade (Pendente)", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Novas unidades ficam com estado 'Pendente de validação' até confirmação editorial.",
          fontSize = 11.sp,
          color = Slate600
        )
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf(
            "VACCINATION_POST" to "Posto Vacinação",
            "HEALTH_CENTER" to "Centro Saúde",
            "CLINIC" to "Clínica",
            "HOSPITAL" to "Hospital",
            "LAB" to "Lab"
          ).forEach { (k, l) ->
            FilterChip(selected = category == k, onClick = { category = k }, label = { Text(l, fontSize = 10.sp) })
          }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome da Unidade") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(value = province, onValueChange = { province = it }, label = { Text("Província") }, singleLine = true, modifier = Modifier.weight(1f))
          OutlinedTextField(value = municipality, onValueChange = { municipality = it }, label = { Text("Município") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = neighborhood, onValueChange = { neighborhood = it }, label = { Text("Bairro") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Endereço") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Telefone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = vaccinationHours, onValueChange = { vaccinationHours = it }, label = { Text("Horário / Sessões de Vacinação") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(selected = sector == FacilitySector.PUBLIC, onClick = { sector = FacilitySector.PUBLIC }, label = { Text("Público", fontSize = 10.sp) })
          FilterChip(selected = sector == FacilitySector.PRIVATE, onClick = { sector = FacilitySector.PRIVATE }, label = { Text("Privado", fontSize = 10.sp) })
          FilterChip(selected = hasEmergency, onClick = { hasEmergency = !hasEmergency }, label = { Text("Urgência 24h", fontSize = 10.sp) })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank()) {
            val baseGeo = SeedDataAngola.ANGOLA_PROVINCE_CENTROIDS.entries
              .firstOrNull { it.key.contains(municipality, ignoreCase = true) || it.key.contains(province, ignoreCase = true) }
              ?.value ?: (-8.8383 to 13.2344)
            onAdd(
              HealthDirectoryFacility(
                name = name.trim(),
                category = category,
                establishmentTypeLabel = categoryShortLabel(category),
                province = province.trim().ifBlank { "Luanda" },
                municipality = municipality.trim().ifBlank { "Luanda" },
                neighborhood = neighborhood.trim(),
                provinceCity = "${province.trim()} • ${municipality.trim()}",
                address = address.trim().ifBlank { "${neighborhood.trim()}, ${municipality.trim()}" },
                latitude = baseGeo.first,
                longitude = baseGeo.second,
                phone = phone.trim(),
                whatsapp = whatsapp.trim(),
                hours = vaccinationHours.trim(),
                vaccinationDaysHours = if (category == "VACCINATION_POST" || category == "HEALTH_CENTER") vaccinationHours.trim() else "",
                services = buildList {
                  add("Pediatria")
                  if (category == "VACCINATION_POST" || category == "HEALTH_CENTER") add("Vacinação")
                  if (hasEmergency) add("Urgência pediátrica")
                },
                hasPediatrics = true,
                hasPediatricEmergency = hasEmergency,
                sector = sector,
                dataSource = "Submissão comunitária (Pendente)",
                verificationStatus = FacilityVerificationStatus.PENDING_VALIDATION,
                verified = false,
                acceptsInsurance = sector != FacilitySector.PUBLIC
              )
            )
            onDismiss()
          }
        }
      ) { Text("Registar") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    }
  )
}
